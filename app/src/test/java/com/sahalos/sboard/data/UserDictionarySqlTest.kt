package com.sahalos.sboard.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Penjaga regresi bug v1.0.45: pintasan teks/template tidak tersimpan di
 * Android 10 (API 29) padahal di Android 14 normal.
 *
 * Penyebab: `UserDictionaryDbHelper` memakai sintaks UPSERT
 * (`INSERT ... ON CONFLICT(...) DO UPDATE SET ...`) yang butuh SQLite
 * >= 3.24, sedangkan Android API <= 29 membundel SQLite 3.22
 * (API 29 = 3.22). Statement itu melempar `near "ON": syntax error`
 * yang ditelan try/catch, jadi simpan gagal diam-diam.
 *
 * Kenapa tesnya memeriksa TEKS SUMBER, bukan menjalankan SQLite:
 * unit test JVM biasa tidak punya runtime SQLite Android, dan
 * Robolectric pun memakai SQLite modern (>= 3.24) sehingga tes
 * round-trip di sana akan LOLOS walau kodenya masih UPSERT — bug ini
 * hanya muncul di SQLite 3.22 perangkat lama. Yang bisa ditangkap
 * di CI adalah sintaksnya sendiri: bila UPSERT kembali masuk ke
 * codebase, tes ini gagal. Perilaku tulis-baca di perangkat
 * diverifikasi lewat smoke test di HP Android 10 (lihat STATE.md).
 */
class UserDictionarySqlTest {

    /** Regex sintaks UPSERT SQLite: ON CONFLICT(<kolom>) DO UPDATE/NOTHING. */
    private val upsertRegex =
        Regex("ON\\s+CONFLICT\\s*\\([^)]*\\)\\s*DO\\s+(UPDATE|NOTHING)", RegexOption.IGNORE_CASE)

    /** Cari root `src/main/java` dari working dir unit test (direktori modul). */
    private fun findSourceRoot(): File {
        val candidates = listOf(
            File("src/main/java"),
            File("app/src/main/java"),
            File(System.getProperty("user.dir") ?: ".", "src/main/java"),
            File(System.getProperty("user.dir") ?: ".", "app/src/main/java")
        )
        return candidates.firstOrNull { it.isDirectory }
            ?: error("src/main/java tidak ditemukan dari ${System.getProperty("user.dir")}")
    }

    @Test
    fun noUpsertSyntax_anywhereInMainSource() {
        val root = findSourceRoot()
        val offenders = root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { upsertRegex.containsMatchIn(it.readText()) }
            .map { it.name }
            .toList()
        assertTrue(
            "Sintaks UPSERT (ON CONFLICT DO UPDATE) ditemukan di: $offenders. " +
                "UPSERT butuh SQLite >= 3.24, sedangkan Android <= 29 membundel SQLite 3.22 — " +
                "pakai insertWithOnConflict(CONFLICT_REPLACE). Lihat UserDictionaryDbHelper.",
            offenders.isEmpty()
        )
    }

    @Test
    fun dictionaryWrites_useInsertWithOnConflictReplace() {
        val helper = File(findSourceRoot(), "com/sahalos/sboard/data/UserDictionaryDbHelper.kt")
        assertTrue("UserDictionaryDbHelper.kt tidak ditemukan", helper.isFile)
        val source = helper.readText()
        assertTrue(
            "Tulis kamus harus memakai insertWithOnConflict (aman di SQLite 3.22)",
            source.contains("insertWithOnConflict")
        )
        assertTrue(
            "Tulis kamus harus memakai CONFLICT_REPLACE",
            source.contains("CONFLICT_REPLACE")
        )
        assertFalse(
            "Sisa sintaks UPSERT di UserDictionaryDbHelper",
            upsertRegex.containsMatchIn(source)
        )
    }

    @Test
    fun dictionaryWrites_reportSuccess() {
        val helper = File(findSourceRoot(), "com/sahalos/sboard/data/UserDictionaryDbHelper.kt")
        val source = helper.readText()
        // Tulis yang gagal tidak boleh hilang diam-diam: ketiganya harus
        // mengembalikan Boolean supaya pemanggil bisa mencatat / menampilkan.
        assertTrue(source.contains("fun learnWord(word: String, boost: Int = 1): Boolean"))
        assertTrue(source.contains("fun importWord(word: String, frequency: Int, lastUsed: Long): Boolean"))
        assertTrue(source.contains("fun addOrUpdateShortcut(shortcut: String, expansion: String): Boolean"))
    }
}
