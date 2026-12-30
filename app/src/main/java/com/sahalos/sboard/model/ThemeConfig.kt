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
    val spaceClouds: Boolean = false,
    // --- Efek bentuk/aksen tema (v1.0.53, semua default = perilaku lama) ---
    // Bentuk tombol: "rounded" (radius keyCornerRadiusDp), "clipped"
    // (sudut kanan-atas + kiri-bawah terpotong miring sebesar keyClipSizeDp),
    // "pill" (radius penuh) atau "sharp" (sudut tajam, v1.0.54).
    val keyShape: String = "rounded",
    val keyClipSizeDp: Int = 0,
    // Label tombol huruf yang dicat warna aksen penuh (mis. WASD gaming).
    // Dicocokkan tanpa peduli besar/kecil huruf. Kosong = tidak ada.
    val accentKeyLabels: List<String> = emptyList(),
    // Warna teks tombol aksen; 0 = pakai keyTextColor.
    val accentKeyTextColor: Long = 0,
    // Warna khusus tombol enter/action; 0 = pakai keyActionColor lama.
    val actionKeyColor: Long = 0,
    // Garis dekoratif tepi atas keyboard: "" = tidak ada, "hazard" =
    // garis miring dua warna bergantian setinggi topStripeHeightDp.
    val topStripeStyle: String = "",
    val topStripeColor: Long = 0,
    val topStripeAltColor: Long = 0,
    val topStripeHeightDp: Int = 0,
    // Saran kata tengah dicat warna aksen.
    val highlightMiddleSuggestion: Boolean = false,
    // --- Efek generik sebagai data (v1.0.54, semua default = perilaku lama) ---
    // Tujuannya tema masa depan cukup berkas data, tanpa update APK lagi.
    // Garis tepi tombol: warna solid atau gradasi horizontal bila daftar
    // warna gradasi terisi (>= 2 warna). Lebar 0 = tanpa garis tepi.
    val keyBorderColor: Long = 0,
    val keyBorderWidthDp: Int = 0,
    val keyBorderGradientColors: List<Long> = emptyList(),
    // Glow statis: bayangan berwarna di sekeliling tombol.
    val keyGlowColor: Long = 0,
    val keyGlowStrengthDp: Int = 0,
    // Warna latar per tombol (label -> warna) dan warna teks per tombol.
    // Menggeneralisasi accentKeyLabels; label dicocokkan tanpa peduli
    // besar/kecil huruf.
    val keyColorMap: Map<String, Long> = emptyMap(),
    val keyTextColorMap: Map<String, Long> = emptyMap(),
    // Gradasi horizontal per tombol (label -> daftar warna >= 2).
    val keyGradientMap: Map<String, List<Long>> = emptyMap(),
    // Gradasi horizontal khusus tombol enter; kosong = perilaku lama.
    val enterGradientColors: List<Long> = emptyList(),
    // Nama aset gambar latar keyboard. Aset boleh ter-bundle di berkas tema
    // (folder icons/) atau merujuk nama aset bawaan APK (hybrid).
    val backgroundImageAsset: String = "",
    // Gaya teks tombol: "" (biasa), "bold", "italic", "bold_italic".
    val keyTextStyle: String = "",
    // --- Stiker spasi, tombol fungsi, strip saran (v1.0.57) ---
    // Nama aset stiker tombol spasi, sama seperti nilai keyIconMap: boleh
    // ter-bundle di berkas tema atau merujuk aset bawaan APK (hybrid).
    // Kosong = perilaku lama (teks "Sboard" + awan bila spaceClouds).
    // Bila ikon terpasang dan bisa digambar, ikon tampil di tengah spasi
    // dan teks + awan disembunyikan supaya tidak bertabrakan.
    val spaceIconAsset: String = "",
    // Nama aset dekoratif strip saran (maksimal 12, boleh berulang),
    // digambar berderet di tengah bilah saran HANYA saat tidak ada saran
    // kata dan tidak ada teks terseleksi. Begitu ada saran, saran tampil
    // penuh seperti biasa; strip tidak pernah mengurangi saran.
    val suggestionStripIcons: List<String> = emptyList()
    // Tombol fungsi (shift/backspace/sym/emoji/enter) memakai label
    // peran stabil di keyIconMap/keyColorMap/keyTextColorMap/
    // keyGradientMap yang sudah ada; lihat ThemeKeyLabels.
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

        val CyberMecha = SboardTheme(
            id = "cyber_mecha",
            name = "Cyber Mecha",
            backgroundColor = 0xFF14161C,
            surfaceColor = 0xFF1A1E28,
            keyBackgroundColor = 0xFF232833,
            keyActionColor = 0xFF1A1E28,
            keyTextColor = 0xFFE8EEF7,
            keySecondaryTextColor = 0xFF7E8CA3,
            accentColor = 0xFFFF7A1A,
            keyCornerRadiusDp = 0,
            keyElevationDp = 1,
            isDark = true,
            actionGradientTopColor = 0xFF1A1E28,
            actionGradientBottomColor = 0xFF1A1E28,
            keyShape = "clipped",
            keyClipSizeDp = 7,
            accentKeyLabels = listOf("w", "a", "s", "d"),
            accentKeyTextColor = 0xFF161006,
            actionKeyColor = 0xFFFF7A1A,
            topStripeStyle = "hazard",
            topStripeColor = 0xFFFF7A1A,
            topStripeAltColor = 0xFF14161C,
            topStripeHeightDp = 5,
            highlightMiddleSuggestion = true
        )

        val AvailableThemes = listOf(OledBlack, MaterialLight, Cuaca3D, CyberMecha)
    }
}
