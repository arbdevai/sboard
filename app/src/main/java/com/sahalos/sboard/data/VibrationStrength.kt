package com.sahalos.sboard.data

/**
 * Kekuatan getar tombol (v1.0.60).
 *
 * Audit sebelum fitur ini: getar sebenarnya sudah ada dan default menyala,
 * tetapi hanya 18 ms dengan amplitudo bawaan sistem dan tanpa pilihan
 * kekuatan — di banyak HP nyaris tidak terasa, sehingga pengguna baru
 * mengira getar tidak ada. Tiga tingkat ini memberi pilihan nyata tanpa
 * mengubah perilaku saklar yang sudah ada.
 *
 * Default SEDANG (25 ms): cukup terasa untuk pengguna baru tanpa menggali
 * pengaturan, tetapi tidak melonjak jauh dari 18 ms lama sehingga pengguna
 * lama tidak kaget. Amplitudo hanya dipakai di API 26+ pada perangkat yang
 * mendukung kontrol amplitudo; selain itu durasi saja yang membedakan.
 */
object VibrationStrength {
    const val LEMBUT = 0
    const val SEDANG = 1
    const val KUAT = 2
    const val DEFAULT = SEDANG

    val labels = listOf("Lembut", "Sedang", "Kuat")

    fun sanitize(level: Int): Int = level.coerceIn(LEMBUT, KUAT)

    /** Durasi getar satu ketukan dalam milidetik. */
    fun durationMs(level: Int): Long = when (sanitize(level)) {
        LEMBUT -> 12L
        KUAT -> 40L
        else -> 25L
    }

    /** Amplitudo 1..255 untuk VibrationEffect di API 26+. */
    fun amplitude(level: Int): Int = when (sanitize(level)) {
        LEMBUT -> 80
        KUAT -> 255
        else -> 170
    }
}
