package com.sahalos.sboard.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Tes panjang grafem terakhir (v1.0.49 Bag.1).
 *
 * Latar belakang: backspace lama menghapus 1 unit UTF-16, membelah
 * surrogate pair emoji dan menyisakan kotak tofu. Helper ini yang
 * menentukan berapa unit yang harus dihapus supaya satu grafem utuh
 * hilang. Karakter tak terlihat (ZWJ, variation selector, combining
 * mark) ditulis sebagai escape supaya maksud tesnya eksplisit.
 */
class TextEditUtilsTest {

    @Test
    fun lastGraphemeLength_emptyIsZero() {
        assertEquals(0, TextEditUtils.lastGraphemeLength(""))
    }

    @Test
    fun lastGraphemeLength_asciiIsOne() {
        assertEquals(1, TextEditUtils.lastGraphemeLength("a"))
        assertEquals(1, TextEditUtils.lastGraphemeLength("halo"))
        assertEquals(1, TextEditUtils.lastGraphemeLength("halo "))
    }

    @Test
    fun lastGraphemeLength_emojiSurrogatePairIsTwo() {
        // 🤣 U+1F923: surrogate pair, kasus laporan user.
        assertEquals(2, TextEditUtils.lastGraphemeLength("🤣"))
        assertEquals(2, TextEditUtils.lastGraphemeLength("halo🤣"))
        assertEquals(2, TextEditUtils.lastGraphemeLength("🤣🤣"))
    }

    @Test
    fun lastGraphemeLength_skinToneModifierJoinsBase() {
        // 👍 + skin tone U+1F3FD: dua surrogate pair, satu grafem.
        assertEquals(4, TextEditUtils.lastGraphemeLength("👍🏽"))
        assertEquals(4, TextEditUtils.lastGraphemeLength("ok👍🏽"))
    }

    @Test
    fun lastGraphemeLength_zwjFamilyIsOneGrapheme() {
        // 👨 ZWJ 👩 ZWJ 👧: 2+1+2+1+2 unit.
        assertEquals(8, TextEditUtils.lastGraphemeLength("👨‍👩‍👧"))
        assertEquals(8, TextEditUtils.lastGraphemeLength("keluarga 👨‍👩‍👧"))
    }

    @Test
    fun lastGraphemeLength_zwjWithSkinToneIsOneGrapheme() {
        // 👨 + skin tone + ZWJ + 👩: 2+2+1+2 unit.
        assertEquals(7, TextEditUtils.lastGraphemeLength("👨🏽‍👩"))
    }

    @Test
    fun lastGraphemeLength_flagRegionalIndicatorsPairUp() {
        // 🇮🇩: dua regional indicator, satu bendera.
        assertEquals(4, TextEditUtils.lastGraphemeLength("🇮🇩"))
        // Dua bendera berurutan: grafem terakhir bendera kedua saja.
        assertEquals(4, TextEditUtils.lastGraphemeLength("🇮🇩🇲🇾"))
        // RI tunggal (ganjil) berdiri sendiri.
        assertEquals(2, TextEditUtils.lastGraphemeLength("\uD83C\uDDEE"))
        // Tiga RI: pasangan pertama bendera, RI terakhir sendiri.
        assertEquals(2, TextEditUtils.lastGraphemeLength("🇮🇩\uD83C\uDDF2"))
    }

    @Test
    fun lastGraphemeLength_keycapSequenceIsOneGrapheme() {
        // "1" + variation selector U+FE0F + combining keycap U+20E3.
        assertEquals(3, TextEditUtils.lastGraphemeLength("1️⃣"))
    }

    @Test
    fun lastGraphemeLength_combiningAccentJoinsBase() {
        // e + combining acute U+0301.
        assertEquals(2, TextEditUtils.lastGraphemeLength("é"))
        assertEquals(2, TextEditUtils.lastGraphemeLength("café"))
        // Huruf sesudah aksen adalah grafem sendiri.
        assertEquals(1, TextEditUtils.lastGraphemeLength("éx"))
    }

    @Test
    fun lastGraphemeLength_variationSelectorJoinsBase() {
        // ❤ U+2764 + variation selector U+FE0F.
        assertEquals(2, TextEditUtils.lastGraphemeLength("❤️"))
    }

    @Test
    fun lastGraphemeLength_subdivisionFlagTagsJoinBase() {
        // Bendera Inggris: U+1F3F4 + tag g,b,e,n,g + cancel tag.
        val england = "\uD83C\uDFF4" +
            "\uDB40\uDC67\uDB40\uDC62\uDB40\uDC65" +
            "\uDB40\uDC6E\uDB40\uDC67\uDB40\uDC7F"
        assertEquals(14, TextEditUtils.lastGraphemeLength(england))
    }

    @Test
    fun lastGraphemeLength_crlfIsOneGrapheme() {
        assertEquals(2, TextEditUtils.lastGraphemeLength("a\r\n"))
        assertEquals(1, TextEditUtils.lastGraphemeLength("a\n"))
    }

    @Test
    fun lastGraphemeLength_loneSurrogateIsOneUnit() {
        // Sisa kerusakan bug lama (kotak tofu): harus bisa dihapus.
        assertEquals(1, TextEditUtils.lastGraphemeLength("a\uD83E"))
    }

    @Test
    fun lastGraphemeLength_hangulJamoJoins() {
        // ᄀ U+1100 + ᅡ U+1161, lalu + ᆨ U+11A8.
        assertEquals(2, TextEditUtils.lastGraphemeLength("가"))
        assertEquals(3, TextEditUtils.lastGraphemeLength("각"))
    }

    // ---- wordBeforeCursor (v1.0.49 Bag.2) ----
    // Rekonstruksi kata di depan kursor setelah backspace, supaya saran
    // teks muncul lagi saat menghapus masuk ke kata yang pelacakan
    // composing-nya sudah dikosongkan (spasi / pilih saran / pindah
    // kursor). Hasil harus suffix persis teks sebelum kursor.

    @Test
    fun wordBeforeCursor_wordAtCursor() {
        assertEquals("halo", TextEditUtils.wordBeforeCursor("halo"))
        assertEquals("dunia", TextEditUtils.wordBeforeCursor("halo dunia"))
        assertEquals("dunia", TextEditUtils.wordBeforeCursor("halo, dunia"))
    }

    @Test
    fun wordBeforeCursor_emptyAfterSpaceOrPunctuation() {
        assertEquals("", TextEditUtils.wordBeforeCursor(""))
        assertEquals("", TextEditUtils.wordBeforeCursor("halo "))
        assertEquals("", TextEditUtils.wordBeforeCursor("halo."))
        assertEquals("", TextEditUtils.wordBeforeCursor("halo,"))
    }

    @Test
    fun wordBeforeCursor_apostropheInsideWord() {
        assertEquals("don't", TextEditUtils.wordBeforeCursor("don't"))
        assertEquals("don't", TextEditUtils.wordBeforeCursor("i don't"))
        // Batas kata sama dengan handler spasi: apostrof ikut kata.
        assertEquals("don'", TextEditUtils.wordBeforeCursor("don'"))
    }

    @Test
    fun wordBeforeCursor_newlineBoundary() {
        assertEquals("halo", TextEditUtils.wordBeforeCursor("\nhalo"))
        assertEquals("dunia", TextEditUtils.wordBeforeCursor("halo\ndunia"))
        assertEquals("", TextEditUtils.wordBeforeCursor("halo\n"))
    }

    @Test
    fun wordBeforeCursor_digitsBreakWord() {
        // Sama seperti jalur mengetik: digit mengakhiri composing word.
        assertEquals("", TextEditUtils.wordBeforeCursor("abc123"))
        assertEquals("abc", TextEditUtils.wordBeforeCursor("123abc"))
    }
}
