package com.sahalos.sboard.core

/**
 * Hasil tekan lama untuk angka sekunder (v1.0.61).
 *
 * User mengklarifikasi dengan contoh bahwa angka hasil tekan lama harus
 * terkirim sebagai angka kecil superscript (¹ ² ³), bukan angka normal.
 * Pemetaan ini dipakai bersama oleh label tombol, gelembung pratinjau, dan
 * commit supaya yang terlihat selalu sama dengan yang terkirim.
 *
 * Hanya secondaryLabel satu digit ASCII yang diubah. Simbol lain
 * (! @ # dan sebagainya) selalu diteruskan apa adanya, dan saklar mati
 * mengembalikan perilaku lama persis.
 */
object LongPressDigit {

    private val superscriptByDigit = mapOf(
        "0" to "⁰",
        "1" to "¹",
        "2" to "²",
        "3" to "³",
        "4" to "⁴",
        "5" to "⁵",
        "6" to "⁶",
        "7" to "⁷",
        "8" to "⁸",
        "9" to "⁹"
    )

    fun resolve(secondaryLabel: String?, smallDigitsEnabled: Boolean): String? {
        if (secondaryLabel == null || !smallDigitsEnabled) return secondaryLabel
        return superscriptByDigit[secondaryLabel] ?: secondaryLabel
    }
}
