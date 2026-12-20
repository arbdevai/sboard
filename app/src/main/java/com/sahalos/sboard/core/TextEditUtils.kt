package com.sahalos.sboard.core

/**
 * Helper murni pengeditan teks untuk IME (v1.0.49).
 *
 * Semua fungsi di sini bebas Android framework supaya bisa di-unit-test
 * di JVM biasa (pola yang sama dengan SyncUtils).
 *
 * Latar belakang: `InputConnection.deleteSurroundingText` menghitung
 * panjang dalam unit UTF-16, BUKAN grafem. Emoji di luar BMP (mis. 🤣
 * U+1F923) adalah surrogate pair (2 unit) — backspace yang menghapus
 * 1 unit menyisakan lone surrogate yang dirender sebagai kotak tofu.
 * Karena itu backspace harus menghapus satu grafem utuh.
 *
 * Implementasi grafem ditulis manual (bukan `java.text.BreakIterator`)
 * supaya perilakunya identik di unit test JVM dan di semua API Android:
 * ICU di API 21-22 sudah tua dan pengelompokan ZWJ/modifier-nya bisa
 * berbeda dari JVM, sedangkan pasangan surrogate tidak boleh terbelah
 * di API mana pun. Aturan yang dicakup mengikuti UAX #29 untuk kasus
 * yang relevan dengan keyboard: Extend (combining mark, variation
 * selector, emoji modifier/skin tone, keycap, tag), ZWJ sequence,
 * pasangan regional indicator (bendera), Hangul Jamo, dan CRLF.
 */
object TextEditUtils {

    private const val ZWJ = 0x200D
    private const val ZWNJ = 0x200C

    /**
     * Panjang (dalam unit UTF-16) grafem terakhir di [text] — yaitu
     * grafem yang menempel di kursor bila [text] adalah teks sebelum
     * kursor. Mengembalikan 0 bila [text] kosong.
     *
     * Teks yang sudah rusak (lone surrogate sisa bug lama) diperlakukan
     * sebagai grafem 1 unit, jadi backspace bisa membersihkan kotak
     * tofu yang sudah terlanjur ada satu per satu.
     */
    fun lastGraphemeLength(text: CharSequence): Int {
        if (text.isEmpty()) return 0

        // Pecah jadi code point + panjang unit masing-masing.
        val codePoints = ArrayList<Int>()
        val unitLengths = ArrayList<Int>()
        var i = 0
        while (i < text.length) {
            val cp = Character.codePointAt(text, i)
            val len = Character.charCount(cp)
            codePoints.add(cp)
            unitLengths.add(len)
            i += len
        }
        var start = codePoints.size - 1

        // CRLF adalah satu grafem (GB3).
        if (codePoints[start] == '\n'.code && start > 0 && codePoints[start - 1] == '\r'.code) {
            return unitLengths[start] + unitLengths[start - 1]
        }

        // Regional indicator (bendera) berpasangan (GB12/GB13): dari
        // rentetan RI di akhir teks, grafem terakhir berisi 2 RI bila
        // jumlahnya genap, 1 RI bila ganjil.
        if (isRegionalIndicator(codePoints[start])) {
            var count = 0
            var j = start
            while (j >= 0 && isRegionalIndicator(codePoints[j])) {
                count++
                j--
            }
            val take = if (count % 2 == 0) 2 else 1
            var total = 0
            for (k in 0 until take) total += unitLengths[start - k]
            return total
        }

        // Jalan mundur menggabungkan cluster: Extend menempel ke base
        // sebelumnya, ZWJ menggabungkan cluster sebelum dan sesudahnya.
        while (start > 0) {
            val cur = codePoints[start]
            val prev = codePoints[start - 1]
            when {
                // Combining mark / variation selector / skin tone /
                // keycap / tag menempel ke code point sebelumnya (GB9/GB9a).
                isExtend(cur) -> start--
                // ZWJ di akhir teks menempel ke sebelumnya (GB9).
                cur == ZWJ -> start--
                // ZWJ sebelum grafem ini menggabungkannya dengan cluster
                // sebelumnya (GB11, disederhanakan untuk urutan emoji):
                // ambil ZWJ + satu code point sebelumnya, lalu lanjut —
                // modifier/base cluster itu ditangani iterasi berikut.
                prev == ZWJ -> start = if (start >= 2) start - 2 else start - 1
                // Urutan Hangul Jamo (GB6-GB8).
                isHangulJoin(prev, cur) -> start--
                else -> break
            }
        }

        var total = 0
        for (k in start until codePoints.size) total += unitLengths[k]
        return total
    }

    private fun isRegionalIndicator(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    /**
     * Kata yang menempel di kursor: rentetan huruf (dan apostrof) di
     * akhir [text], dengan [text] adalah teks sebelum kursor.
     * Mengembalikan "" bila teks berakhir spasi, tanda baca, digit,
     * atau kosong.
     *
     * Batas kata disamakan dengan handler spasi di SboardIME (huruf
     * atau apostrof), dan hasilnya selalu suffix persis dari [text] —
     * penting supaya jalur tap saran yang menghapus
     * `currentComposingWord.length` unit sebelum kursor tidak memakan
     * huruf yang salah.
     */
    fun wordBeforeCursor(text: CharSequence): String {
        var start = text.length
        while (start > 0) {
            val c = text[start - 1]
            if (c.isLetter() || c == '\'') start-- else break
        }
        return text.subSequence(start, text.length).toString()
    }

    /**
     * Code point kelas Extend (UAX #29 GB9/GB9a): menempel ke grafem
     * sebelumnya. Rentang eksplisit dipakai untuk karakter yang kategori
     * Unicode-nya mungkin belum dikenal Android lama (API 21-22), supaya
     * perilaku tidak bergantung pada versi Unicode perangkat.
     */
    private fun isExtend(cp: Int): Boolean {
        if (cp == ZWNJ) return true
        if (cp in 0x1F3FB..0x1F3FF) return true // emoji modifier (skin tone)
        if (cp in 0xFE00..0xFE0F) return true // variation selector
        if (cp in 0xE0100..0xE01EF) return true // variation selector supplement
        if (cp in 0xE0020..0xE007F) return true // tag (bendera subdivisi)
        return when (Character.getType(cp)) {
            Character.NON_SPACING_MARK.toInt(),
            Character.COMBINING_SPACING_MARK.toInt(),
            Character.ENCLOSING_MARK.toInt() -> true
            else -> false
        }
    }

    /** Aturan gabung Hangul Jamo (UAX #29 GB6-GB8). */
    private fun isHangulJoin(prev: Int, cur: Int): Boolean {
        val prevClass = hangulClass(prev)
        val curClass = hangulClass(cur)
        return when (prevClass) {
            Hangul.L -> curClass == Hangul.L || curClass == Hangul.V ||
                curClass == Hangul.LV || curClass == Hangul.LVT
            Hangul.LV, Hangul.V -> curClass == Hangul.V || curClass == Hangul.T
            Hangul.LVT, Hangul.T -> curClass == Hangul.T
            else -> false
        }
    }

    private enum class Hangul { L, V, T, LV, LVT, OTHER }

    private fun hangulClass(cp: Int): Hangul = when {
        cp in 0x1100..0x115F || cp in 0xA960..0xA97C -> Hangul.L
        cp in 0x1160..0x11A7 || cp in 0xD7B0..0xD7C6 -> Hangul.V
        cp in 0x11A8..0x11FF || cp in 0xD7FB..0xD7FF -> Hangul.T
        cp in 0xAC00..0xD7A3 -> if ((cp - 0xAC00) % 28 == 0) Hangul.LV else Hangul.LVT
        else -> Hangul.OTHER
    }
}
