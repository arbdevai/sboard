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
    val isDark: Boolean = true,
    // --- Fondasi tema bergambar (siap import/export: semua data serializable) ---
    // Pemetaan label tombol -> nama aset ikon, mis. "q" -> "theme_weather_sun".
    // Kosong = tema warna biasa, tombol hanya teks.
    val keyIconMap: Map<String, String> = emptyMap(),
    // Gradasi vertikal opsional; 0 = tidak dipakai (warna solid di atas yang berlaku).
    val keyGradientTopColor: Long = 0,
    val keyGradientBottomColor: Long = 0,
    val actionGradientTopColor: Long = 0,
    val actionGradientBottomColor: Long = 0,
    val backgroundGradientTopColor: Long = 0,
    val backgroundGradientBottomColor: Long = 0,
    val spaceGradientTopColor: Long = 0,
    val spaceGradientBottomColor: Long = 0,
    // Awan putih sederhana digambar di tombol spasi (pasangan gradasi spasi).
    val spaceClouds: Boolean = false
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

        val MaterialLight = SboardTheme(
            id = "material_light",
            name = "Material Light",
            backgroundColor = 0xFFF1F3F4,
            surfaceColor = 0xFFE8EAED,
            keyBackgroundColor = 0xFFFFFFFF,
            keyActionColor = 0xFF1A73E8,
            keyTextColor = 0xFF202124,
            keySecondaryTextColor = 0xFF5F6368,
            accentColor = 0xFF1A73E8,
            keyCornerRadiusDp = 8,
            isDark = false
        )

        val Cuaca3D = SboardTheme(
            id = "cuaca_3d",
            name = "Cuaca 3D",
            backgroundColor = 0xFFD8F0FF,
            surfaceColor = 0xFFCDEBFF,
            keyBackgroundColor = 0xFFD9EDFF,
            keyActionColor = 0xFF5AA9EC,
            keyTextColor = 0xFF2E6DA8,
            keySecondaryTextColor = 0xFF7FB2DD,
            accentColor = 0xFF2E8FE0,
            keyCornerRadiusDp = 14,
            keyElevationDp = 2,
            isDark = false,
            keyIconMap = mapOf(
                "q" to "theme_weather_sun",
                "w" to "theme_weather_sun_cloud",
                "e" to "theme_weather_cloud",
                "r" to "theme_weather_rain",
                "t" to "theme_weather_storm",
                "y" to "theme_weather_tornado",
                "u" to "theme_weather_umbrella",
                "i" to "theme_weather_rainbow",
                "o" to "theme_weather_moon",
                "p" to "theme_weather_snow",
                "a" to "theme_weather_snow",
                "s" to "theme_weather_rain",
                "d" to "theme_weather_storm",
                "f" to "theme_weather_wind",
                "g" to "theme_weather_snow",
                "h" to "theme_weather_sun_cloud",
                "j" to "theme_weather_rain",
                "k" to "theme_weather_moon",
                "l" to "theme_weather_rain",
                "z" to "theme_weather_snow",
                "x" to "theme_weather_tornado",
                "c" to "theme_weather_moon",
                "v" to "theme_weather_cloud_stars",
                "b" to "theme_weather_rain",
                "n" to "theme_weather_cloud",
                "m" to "theme_weather_storm"
            ),
            keyGradientTopColor = 0xFFFFFFFF,
            keyGradientBottomColor = 0xFFD9EDFF,
            actionGradientTopColor = 0xFF8CC8F8,
            actionGradientBottomColor = 0xFF5AA9EC,
            backgroundGradientTopColor = 0xFFBFE3FF,
            backgroundGradientBottomColor = 0xFFEAF7FF,
            spaceGradientTopColor = 0xFF7EC3F7,
            spaceGradientBottomColor = 0xFFA9DCFF,
            spaceClouds = true
        )

        val AvailableThemes = listOf(OledBlack, MaterialLight, Cuaca3D)
    }
}
