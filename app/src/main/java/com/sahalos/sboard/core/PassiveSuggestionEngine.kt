package com.sahalos.sboard.core

import android.content.Context
import android.util.Log
import com.sahalos.sboard.data.CustomShortcut
import com.sahalos.sboard.data.UserDictionaryDbHelper
import com.sahalos.sboard.data.WordRecord
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

object PassiveSuggestionEngine {
    private const val TAG = "AdaptiveSuggestionEngine"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var dbHelper: UserDictionaryDbHelper? = null

    // Production-grade Trie data structure for O(L) instant prefix and fuzzy queries
    private val trie = TrieTree()

    // In-memory cache for instant text expansion shortcut lookups
    private val shortcutsMap = ConcurrentHashMap<String, String>()

    @Volatile
    private var isInitialized = false

    fun init(context: Context) {
        if (isInitialized && dbHelper != null) return

        synchronized(this) {
            if (isInitialized && dbHelper != null) return
            val helper = UserDictionaryDbHelper(context.applicationContext)
            dbHelper = helper

            scope.launch {
                try {
                    val words = helper.loadAllActiveWords(limit = 4000)
                    for (w in words) {
                        trie.insert(w, accumulate = false)
                    }
                    val shortcuts = helper.getAllShortcuts()
                    shortcutsMap.clear()
                    for (s in shortcuts) {
                        shortcutsMap[s.shortcut.lowercase()] = s.expansion
                    }
                    isInitialized = true
                    Log.i(TAG, "Adaptive suggestion engine initialized with ${words.size} words and ${shortcuts.size} shortcuts")
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to load words into Trie: ${e.message}")
                }
            }
        }
    }

    fun reloadShortcuts() {
        scope.launch {
            val list = dbHelper?.getAllShortcuts() ?: emptyList()
            shortcutsMap.clear()
            for (item in list) {
                shortcutsMap[item.shortcut.lowercase()] = item.expansion
            }
        }
    }

    fun getShortcutExpansion(shortcut: String): String? {
        val clean = shortcut.trim().lowercase()
        return shortcutsMap[clean] ?: dbHelper?.getShortcutExpansion(clean)
    }

    fun getAllShortcuts(): List<CustomShortcut> {
        return dbHelper?.getAllShortcuts() ?: emptyList()
    }

    /** Semua kata yang dipelajari (untuk ekspor cadangan). */
    fun getAllWords(limit: Int = 100000): List<WordRecord> {
        return try {
            dbHelper?.loadAllActiveWords(limit) ?: emptyList()
        } catch (e: Exception) {
            Log.e(TAG, "Error loading all words: ${e.message}")
            emptyList()
        }
    }

    /**
     * Impor satu kata dari cadangan: langsung masuk Trie (saran langsung jalan)
     * dan SQLite di background. Nilai terbesar menang (lihat importWord di helper).
     */
    fun importWord(word: String, frequency: Int, lastUsed: Long) {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.any { !it.isLetter() }) return
        trie.insert(WordRecord(word = clean, frequency = frequency.coerceAtLeast(1), lastUsed = lastUsed))
        scope.launch {
            try {
                val ok = dbHelper?.importWord(clean, frequency, lastUsed) ?: false
                if (!ok) Log.e(TAG, "Failed to persist imported word '$clean'")
            } catch (e: Exception) {
                Log.e(TAG, "Error importing word '$clean': ${e.message}")
            }
        }
    }

    /**
     * Simpan pintasan, kembalikan true kalau benar-benar tersimpan di SQLite.
     * v1.0.45: cache in-memory HANYA diisi kalau tulis DB berhasil — dulu
     * cache selalu diisi walau tulis gagal (bug Android 10: pintasan seolah
     * jalan di sesi itu tapi hilang saat aplikasi dibuka lagi).
     */
    fun addOrUpdateShortcut(shortcut: String, expansion: String): Boolean {
        val saved = try {
            dbHelper?.addOrUpdateShortcut(shortcut, expansion) ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Error saving shortcut: ${e.message}")
            false
        }
        if (saved) {
            shortcutsMap[shortcut.trim().lowercase()] = expansion.trim()
        } else {
            Log.e(TAG, "Shortcut '${shortcut.trim().lowercase()}' NOT persisted (engine belum init atau tulis DB gagal)")
        }
        return saved
    }

    fun deleteShortcut(shortcut: String): Boolean {
        val deleted = try {
            dbHelper?.deleteShortcut(shortcut) ?: false
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting shortcut: ${e.message}")
            false
        }
        shortcutsMap.remove(shortcut.trim().lowercase())
        return deleted
    }

    // A word typed once is learned with frequency 1 only: it must be typed
    // a second time before it can be suggested (getSuggestions requires
    // minFrequency = 2). Otherwise every one-off typo immediately becomes
    // a suggestion and pollutes the suggestion bar.
    fun learnWord(word: String, boost: Int = 1) {
        val clean = word.trim().lowercase()
        if (clean.length < 2 || clean.any { !it.isLetter() }) return

        val now = System.currentTimeMillis()
        val record = WordRecord(word = clean, frequency = boost, lastUsed = now)
        trie.insert(record, accumulate = true)

        // Persist to SQLite asynchronously in background
        scope.launch {
            try {
                val ok = dbHelper?.learnWord(clean, boost) ?: false
                if (!ok) Log.e(TAG, "Failed to persist learned word '$clean'")
            } catch (e: Exception) {
                Log.e(TAG, "Error persisting learned word '$clean': ${e.message}")
            }
        }
    }

    fun hasPrefixMatch(prefix: String): Boolean {
        if (prefix.isEmpty()) return false
        return trie.searchPrefix(prefix, maxCount = 1, minFrequency = 1).isNotEmpty() ||
            trie.getWordFrequency(prefix) >= 1
    }

    fun getSuggestions(composingWord: String, maxCount: Int = 3): List<String> {
        val trimmed = composingWord.trim()
        if (trimmed.isEmpty()) return emptyList()

        val isFirstCharUpper = trimmed.first().isUpperCase()
        val queryLower = trimmed.lowercase()
        val results = mutableListOf<String>()

        // 1. Check custom text shortcuts first
        val exactExpansion = shortcutsMap[queryLower]
        if (exactExpansion != null) {
            results.add(exactExpansion)
        } else {
            val matchingShortcut = shortcutsMap.entries.firstOrNull { it.key.startsWith(queryLower) }
            if (matchingShortcut != null) {
                results.add(matchingShortcut.value)
            }
        }

        // 2. O(L) instant prefix match from Trie (minFrequency = 2 so a word
        // typed only once — usually a typo — never fills a suggestion slot;
        // the 3000-word seed ships with frequency 5 and is unaffected)
        val prefixRecords = trie.searchPrefix(queryLower, maxCount = maxCount + 2, minFrequency = 2)
        val now = System.currentTimeMillis()

        // Score prefix candidates by frequency + recency bonus (words used in last 48 hours get boosted)
        val scoredPrefix = prefixRecords
            .filter { it.word != queryLower && it.word !in results.map { r -> r.lowercase() } }
            .map { rec ->
                val hoursSinceUsed = ((now - rec.lastUsed) / (1000 * 3600)).coerceAtLeast(0)
                val recencyBonus = if (hoursSinceUsed < 48) (48 - hoursSinceUsed) / 3f else 0f
                val finalScore = (rec.frequency * 1.5f) + recencyBonus
                Pair(rec, finalScore)
            }
            .sortedByDescending { it.second }

        for (pair in scoredPrefix) {
            results.add(formatWordCase(pair.first.word, isFirstCharUpper))
            if (results.size >= maxCount) break
        }

        // 3. Branch-pruned Trie fuzzy search if prefix candidates are fewer than maxCount
        if (results.size < maxCount && queryLower.length >= 2) {
            val needed = maxCount - results.size
            val fuzzyRecords = trie.searchFuzzy(queryLower, maxCount = needed * 3, minFrequency = 2)

            val scoredFuzzy = fuzzyRecords
                .filter { it.word !in results.map { r -> r.lowercase() } && it.word != queryLower }
                .map { rec ->
                    val bigramBonus = if (rec.word.length >= 2) {
                        NativeCoreBridge.getBigramScore(rec.word[0], rec.word[1])
                    } else {
                        0.5f
                    }
                    val firstCharBonus = if (rec.word.firstOrNull() == queryLower.firstOrNull()) 15f else 0f
                    val hoursSinceUsed = ((now - rec.lastUsed) / (1000 * 3600)).coerceAtLeast(0)
                    val recencyBonus = if (hoursSinceUsed < 48) (48 - hoursSinceUsed) / 3f else 0f
                    val finalScore = (rec.frequency * 1.2f) + (bigramBonus * 10f) + firstCharBonus + recencyBonus
                    Pair(rec, finalScore)
                }
                .sortedByDescending { it.second }

            for (pair in scoredFuzzy.take(needed)) {
                val formatted = formatWordCase(pair.first.word, isFirstCharUpper)
                if (formatted !in results) {
                    results.add(formatted)
                }
            }
        }

        return results.take(maxCount)
    }

    private fun formatWordCase(word: String, isFirstCharUpper: Boolean): String {
        return if (isFirstCharUpper) {
            word.replaceFirstChar { it.uppercase() }
        } else {
            word
        }
    }
}
