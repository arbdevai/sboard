package com.sahalos.sboard.model

/**
 * Label stabil tombol untuk pemetaan per tombol di data tema
 * (`keyIconMap`, `keyColorMap`, `keyTextColorMap`, `keyGradientMap`).
 *
 * Tombol karakter memakai label tampilnya huruf kecil (mis. "q").
 * Tombol fungsi memakai label peran yang stabil di bawah ini, karena
 * label tampilnya berubah antar mode layout ("?123" menjadi "ABC",
 * backspace tampil "DEL", enter bisa berlabel IME seperti "Kirim"):
 *
 * - "shift"     : tombol Shift (termasuk keadaan Caps Lock)
 * - "backspace" : tombol hapus
 * - "sym"       : tombol pindah halaman simbol/angka ("?123", "ABC",
 *                 "123", dan halaman simbol kedua)
 * - "emoji"     : tombol emoji
 * - "enter"     : tombol enter/action; "action" diterima sebagai alias,
 *                 dan "enter" menang bila keduanya terisi
 *
 * Spasi tidak memakai label peta: stikernya lewat `spaceIconAsset` dan
 * gradasinya lewat field gradasi spasi yang sudah ada. Label asing di
 * peta tema tidak ditolak saat import (pola lama: label bebas), hanya
 * tidak pernah cocok dengan tombol mana pun sehingga aman diabaikan.
 */
object ThemeKeyLabels {

    /** Label fungsi yang dikenal, termasuk alias "action". */
    val FUNCTION_LABELS: Set<String> = setOf(
        "shift", "backspace", "sym", "emoji", "enter", "action"
    )

    /** Label peran stabil untuk tombol fungsi; null untuk jenis lain. */
    fun functionLabel(type: KeyType): String? = when (type) {
        KeyType.SHIFT -> "shift"
        KeyType.BACKSPACE -> "backspace"
        KeyType.SYM, KeyType.SYM_PAGE_2 -> "sym"
        KeyType.EMOJI -> "emoji"
        KeyType.ACTION -> "enter"
        else -> null
    }

    /**
     * Label peta untuk sebuah tombol: karakter memakai label tampil
     * huruf kecil, tombol fungsi memakai label peran stabil, jenis lain
     * (spasi, spacer, modifier bilah saran) tidak punya label peta.
     */
    fun lookupLabel(type: KeyType, primaryLabel: String): String? = when (type) {
        KeyType.CHARACTER -> primaryLabel.lowercase()
        else -> functionLabel(type)
    }

    /**
     * Nilai peta per tombol untuk sebuah tombol. [lowercasedMap] adalah
     * peta tema yang kuncinya sudah dihurufkecilkan pemanggil (di-cache
     * dengan remember di jalur render, jadi tidak ada biaya per ketikan).
     * Enter jatuh ke alias "action" bila "enter" tidak terisi.
     */
    fun <T> mapValue(
        lowercasedMap: Map<String, T>,
        type: KeyType,
        primaryLabel: String
    ): T? {
        val label = lookupLabel(type, primaryLabel) ?: return null
        lowercasedMap[label]?.let { return it }
        if (type == KeyType.ACTION) return lowercasedMap["action"]
        return null
    }

    /** True bila tema memakai label fungsi di peta per tombol mana pun. */
    fun usesFunctionLabels(theme: SboardTheme): Boolean {
        fun hasFunctionLabel(labels: Set<String>): Boolean =
            labels.any { it.lowercase() in FUNCTION_LABELS }
        return hasFunctionLabel(theme.keyIconMap.keys) ||
            hasFunctionLabel(theme.keyColorMap.keys) ||
            hasFunctionLabel(theme.keyTextColorMap.keys) ||
            hasFunctionLabel(theme.keyGradientMap.keys)
    }
}
