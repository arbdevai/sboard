package com.sahalos.sboard.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader

data class WordRecord(
    val word: String,
    val frequency: Int,
    val lastUsed: Long
)

data class CustomShortcut(
    val shortcut: String,
    val expansion: String,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Helper SQLite kamus pengguna + pintasan teks (v1.0.45).
 *
 * LARANGAN SINTAKS UPSERT: jangan pernah memakai `INSERT ... ON CONFLICT
 * (...) DO UPDATE SET ...` di file ini. UPSERT butuh SQLite >= 3.24,
 * sedangkan Android API <= 29 membundel SQLite 3.22 (API 29 = 3.22) —
 * statement itu melempar `near "ON": syntax error` dan dulu ditelan
 * try/catch, sehingga pintasan teks/template tidak pernah tersimpan di
 * Android 10 ke bawah (laporan user 2026-12-02, padahal di Android 14
 * normal). Semua tulis pakai `insertWithOnConflict(CONFLICT_REPLACE)`
 * yang jalan di semua versi SQLite; semantik gabung (akumulasi / nilai
 * terbesar) dikerjakan dengan baca-dulu-lalu-tulis di Kotlin.
 *
 * Semua metode tulis mengembalikan Boolean (true = tersimpan) — jangan
 * telan kegagalan diam-diam; pemanggil wajib mencatat / menampilkan
 * kegagalan ke pengguna.
 */
class UserDictionaryDbHelper(private val context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val TAG = "UserDictionaryDb"
        private const val DATABASE_NAME = "sboard_user_dict.db"
        private const val DATABASE_VERSION = 2

        const val TABLE_WORDS = "user_words"
        const val COL_WORD = "word"
        const val COL_FREQUENCY = "frequency"
        const val COL_LAST_USED = "last_used"

        const val TABLE_SHORTCUTS = "custom_shortcuts"
        const val COL_SHORTCUT = "shortcut"
        const val COL_EXPANSION = "expansion"
        const val COL_CREATED_AT = "created_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_WORDS (
                $COL_WORD TEXT PRIMARY KEY COLLATE NOCASE,
                $COL_FREQUENCY INTEGER NOT NULL DEFAULT 1,
                $COL_LAST_USED INTEGER NOT NULL
            );
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_word_prefix ON $TABLE_WORDS($COL_WORD);")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_word_rank ON $TABLE_WORDS($COL_FREQUENCY DESC, $COL_LAST_USED DESC);")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SHORTCUTS (
                $COL_SHORTCUT TEXT PRIMARY KEY COLLATE NOCASE,
                $COL_EXPANSION TEXT NOT NULL,
                $COL_CREATED_AT INTEGER NOT NULL
            );
            """.trimIndent()
        )

        seedInitialVocabulary(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS $TABLE_SHORTCUTS (
                    $COL_SHORTCUT TEXT PRIMARY KEY COLLATE NOCASE,
                    $COL_EXPANSION TEXT NOT NULL,
                    $COL_CREATED_AT INTEGER NOT NULL
                );
                """.trimIndent()
            )
        }
    }

    private fun seedInitialVocabulary(db: SQLiteDatabase) {
        try {
            context.assets.open("id_seed_vocabulary.txt").use { stream ->
                val reader = BufferedReader(InputStreamReader(stream, "UTF-8"))
                val now = System.currentTimeMillis()
                db.beginTransaction()
                try {
                    val stmt = db.compileStatement(
                        "INSERT OR IGNORE INTO $TABLE_WORDS ($COL_WORD, $COL_FREQUENCY, $COL_LAST_USED) VALUES (?, ?, ?)"
                    )
                    var line: String?
                    // Seed words have base frequency = 5, allowing personal typed words to naturally overtake them
                    while (reader.readLine().also { line = it } != null) {
                        val word = line?.trim()?.lowercase() ?: continue
                        if (word.length >= 2) {
                            stmt.bindString(1, word)
                            stmt.bindLong(2, 5L)
                            stmt.bindLong(3, now)
                            stmt.executeInsert()
                        }
                    }
                    db.setTransactionSuccessful()
                    Log.i(TAG, "Successfully seeded Indonesian seed vocabulary into UserDictionary database")
                } finally {
                    db.endTransaction()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed seeding initial vocabulary: ${e.message}")
        }
    }

    fun learnWord(word: String, boost: Int = 1): Boolean {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.any { !it.isLetter() }) return false

        val db = writableDatabase
        val now = System.currentTimeMillis()
        return try {
            // v1.0.45: tanpa UPSERT (SQLite 3.22 di API <= 29 tidak bisa) —
            // baca frekuensi lama, lalu REPLACE dengan frekuensi terakumulasi.
            val existingFreq = queryWordFrequency(clean)
            val values = ContentValues().apply {
                put(COL_WORD, clean)
                put(COL_FREQUENCY, (existingFreq ?: 0) + boost)
                put(COL_LAST_USED, now)
            }
            db.insertWithOnConflict(TABLE_WORDS, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
        } catch (e: Exception) {
            Log.e(TAG, "Error learning word '$clean': ${e.message}")
            false
        }
    }

    /** Frekuensi kata yang tersimpan, null kalau kata belum ada. */
    private fun queryWordFrequency(word: String): Int? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_FREQUENCY FROM $TABLE_WORDS WHERE $COL_WORD = ? LIMIT 1",
            arrayOf(word)
        )
        cursor.use { c ->
            if (c.moveToNext()) return c.getInt(0)
        }
        return null
    }

    /** Baris kata yang tersimpan (frekuensi + waktu terakhir), null kalau belum ada. */
    private fun queryWord(word: String): WordRecord? {
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_WORD, $COL_FREQUENCY, $COL_LAST_USED FROM $TABLE_WORDS WHERE $COL_WORD = ? LIMIT 1",
            arrayOf(word)
        )
        cursor.use { c ->
            if (c.moveToNext()) {
                return WordRecord(
                    word = c.getString(0),
                    frequency = c.getInt(1),
                    lastUsed = c.getLong(2)
                )
            }
        }
        return null
    }

    /**
     * Impor satu kata dengan frekuensi & waktu terakhir persis seperti di cadangan.
     * Berbeda dari learnWord (yang menambah frekuensi), ini mengambil nilai
     * TERBESAR antara yang ada dan yang diimpor supaya impor tidak pernah
     * menurunkan data yang sudah ada.
     */
    fun importWord(word: String, frequency: Int, lastUsed: Long): Boolean {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.any { !it.isLetter() }) return false

        val db = writableDatabase
        return try {
            // v1.0.45: tanpa UPSERT — nilai terbesar menang, dihitung di Kotlin.
            val existing = queryWord(clean)
            val values = ContentValues().apply {
                put(COL_WORD, clean)
                put(COL_FREQUENCY, maxOf(existing?.frequency ?: 0, frequency.coerceAtLeast(1)))
                put(COL_LAST_USED, maxOf(existing?.lastUsed ?: 0L, lastUsed))
            }
            db.insertWithOnConflict(TABLE_WORDS, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
        } catch (e: Exception) {
            Log.e(TAG, "Error importing word '$clean': ${e.message}")
            false
        }
    }

    fun loadAllActiveWords(limit: Int = 5000): List<WordRecord> {
        val result = mutableListOf<WordRecord>()
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_WORD, $COL_FREQUENCY, $COL_LAST_USED FROM $TABLE_WORDS ORDER BY $COL_FREQUENCY DESC, $COL_LAST_USED DESC LIMIT ?",
            arrayOf(limit.toString())
        )
        cursor.use { c ->
            val colWord = c.getColumnIndexOrThrow(COL_WORD)
            val colFreq = c.getColumnIndexOrThrow(COL_FREQUENCY)
            val colLast = c.getColumnIndexOrThrow(COL_LAST_USED)
            while (c.moveToNext()) {
                result.add(
                    WordRecord(
                        word = c.getString(colWord),
                        frequency = c.getInt(colFreq),
                        lastUsed = c.getLong(colLast)
                    )
                )
            }
        }
        return result
    }

    fun searchPrefix(prefix: String, limit: Int = 5): List<WordRecord> {
        val clean = prefix.trim().lowercase()
        if (clean.isEmpty()) return emptyList()

        val result = mutableListOf<WordRecord>()
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_WORD, $COL_FREQUENCY, $COL_LAST_USED FROM $TABLE_WORDS WHERE $COL_WORD LIKE ? ORDER BY $COL_FREQUENCY DESC, $COL_LAST_USED DESC LIMIT ?",
            arrayOf("$clean%", limit.toString())
        )
        cursor.use { c ->
            val colWord = c.getColumnIndexOrThrow(COL_WORD)
            val colFreq = c.getColumnIndexOrThrow(COL_FREQUENCY)
            val colLast = c.getColumnIndexOrThrow(COL_LAST_USED)
            while (c.moveToNext()) {
                result.add(
                    WordRecord(
                        word = c.getString(colWord),
                        frequency = c.getInt(colFreq),
                        lastUsed = c.getLong(colLast)
                    )
                )
            }
        }
        return result
    }

    fun addOrUpdateShortcut(shortcut: String, expansion: String): Boolean {
        val cleanShortcut = shortcut.trim().lowercase()
        val cleanExpansion = expansion.trim()
        if (cleanShortcut.isEmpty() || cleanExpansion.isEmpty()) return false
        val db = writableDatabase
        val now = System.currentTimeMillis()
        return try {
            // v1.0.45: tanpa UPSERT — REPLACE menimpa baris dengan shortcut
            // yang sama (shortcut adalah PRIMARY KEY, kolom lain cuma
            // expansion + created_at, jadi hasilnya identik dengan DO UPDATE).
            val values = ContentValues().apply {
                put(COL_SHORTCUT, cleanShortcut)
                put(COL_EXPANSION, cleanExpansion)
                put(COL_CREATED_AT, now)
            }
            db.insertWithOnConflict(TABLE_SHORTCUTS, null, values, SQLiteDatabase.CONFLICT_REPLACE) != -1L
        } catch (e: Exception) {
            Log.e(TAG, "Error adding shortcut '$cleanShortcut': ${e.message}")
            false
        }
    }

    fun deleteShortcut(shortcut: String): Boolean {
        val cleanShortcut = shortcut.trim().lowercase()
        val db = writableDatabase
        return try {
            db.delete(TABLE_SHORTCUTS, "$COL_SHORTCUT = ?", arrayOf(cleanShortcut))
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting shortcut '$cleanShortcut': ${e.message}")
            false
        }
    }

    fun getAllShortcuts(): List<CustomShortcut> {
        val list = mutableListOf<CustomShortcut>()
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_SHORTCUT, $COL_EXPANSION, $COL_CREATED_AT FROM $TABLE_SHORTCUTS ORDER BY $COL_CREATED_AT DESC",
            null
        )
        cursor.use { c ->
            val colS = c.getColumnIndexOrThrow(COL_SHORTCUT)
            val colE = c.getColumnIndexOrThrow(COL_EXPANSION)
            val colC = c.getColumnIndexOrThrow(COL_CREATED_AT)
            while (c.moveToNext()) {
                list.add(CustomShortcut(c.getString(colS), c.getString(colE), c.getLong(colC)))
            }
        }
        return list
    }

    fun getShortcutExpansion(shortcut: String): String? {
        val clean = shortcut.trim().lowercase()
        val db = readableDatabase
        val cursor = db.rawQuery(
            "SELECT $COL_EXPANSION FROM $TABLE_SHORTCUTS WHERE $COL_SHORTCUT = ? LIMIT 1",
            arrayOf(clean)
        )
        cursor.use { c ->
            if (c.moveToNext()) {
                return c.getString(0)
            }
        }
        return null
    }
}
