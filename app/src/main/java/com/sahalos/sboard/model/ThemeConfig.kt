package com.sahalos.sboard.model

import kotlinx.serialization.Serializable

@Serializable
data class SboardTheme(
    val id: String = "nord_dark",
    val name: String = "Nord Dark",
    val backgroundColor: Long = 0xFF2E3440,
    val surfaceColor: Long = 0xFF3B4252,
    val keyBackgroundColor: Long = 0xFF434C5E,
    val keyActionColor: Long = 0xFF88C0D0,
    val keyTextColor: Long = 0xFFECEFF4,
    val keySecondaryTextColor: Long = 0xFFD8DEE9,
    val accentColor: Long = 0xFF81A1C1,
    val keyCornerRadiusDp: Int = 8,
    val keyElevationDp: Int = 2,
    val isDark: Boolean = true
) {
    companion object {
        val OledBlack = SboardTheme(
            id = "oled_black",
            name = "OLED Black",
            backgroundColor = 0xFF000000,
            surfaceColor = 0xFF121212,
            keyBackgroundColor = 0xFF1E1E1E,
            keyActionColor = 0xFF3B82F6,
            keyTextColor = 0xFFFFFFFF,
            keySecondaryTextColor = 0xFF9CA3AF,
            accentColor = 0xFF60A5FA,
            keyCornerRadiusDp = 8,
            isDark = true
        )

        // v1.0.36: Sboard hanya punya SATU identitas visual — OLED Black.
        // Tema terang dihapus: keyboard harus selalu tampil sama (gelap,
        // dengan baris CTRL/SHIFT/FN khas Sboard), tidak boleh berubah
        // jadi keyboard terang generik. Preferensi lama "material_light"
        // otomatis jatuh ke OledBlack lewat fallback yang sudah ada di IME.
        val AvailableThemes = listOf(OledBlack)
    }
}
