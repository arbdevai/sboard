package com.sahalos.sboard.core

import com.sahalos.sboard.data.WordRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TrieTreeTest {

    private lateinit var trie: TrieTree

    @Before
    fun setUp() {
        trie = TrieTree()
    }

    private fun word(word: String, frequency: Int, lastUsed: Long = 1L) =
        WordRecord(word = word, frequency = frequency, lastUsed = lastUsed)

    @Test
    fun searchPrefix_returnsWordsWithMinFrequency() {
        trie.insert(word("halo", 5))
        trie.insert(word("halaman", 5))
        trie.insert(word("hal", 1)) // frekuensi 1: belum boleh disarankan
        val results = trie.searchPrefix("hal")
        assertEquals(listOf("halo", "halaman"), results.map { it.word })
    }

    @Test
    fun searchPrefix_returnsEmptyForUnknownPrefix() {
        trie.insert(word("halo", 5))
        assertTrue(trie.searchPrefix("xyz").isEmpty())
    }

    @Test
    fun searchPrefix_sortsByFrequencyThenRecency() {
        trie.insert(word("halo", 2, lastUsed = 10L))
        trie.insert(word("halaman", 5, lastUsed = 1L))
        trie.insert(word("hallo", 5, lastUsed = 20L))
        val results = trie.searchPrefix("hal")
        assertEquals(listOf("hallo", "halaman", "halo"), results.map { it.word })
    }

    @Test
    fun searchFuzzy_findsOneEditAway() {
        trie.insert(word("halo", 5))
        val results = trie.searchFuzzy("hlo")
        assertTrue(results.any { it.word == "halo" })
    }

    @Test
    fun getWordFrequency_returnsInsertedFrequency() {
        trie.insert(word("halo", 5))
        assertEquals(5, trie.getWordFrequency("halo"))
        assertEquals(0, trie.getWordFrequency("tidakada"))
    }

    @Test
    fun insert_accumulate_addsFrequencies() {
        trie.insert(word("halo", 2), accumulate = true)
        trie.insert(word("halo", 3), accumulate = true)
        assertEquals(5, trie.getWordFrequency("halo"))
    }

    @Test
    fun clear_emptiesTrie() {
        trie.insert(word("halo", 5))
        trie.clear()
        assertTrue(trie.searchPrefix("hal").isEmpty())
    }
}
