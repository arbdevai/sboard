package com.sahalos.sboard.data.theme

import android.content.Context
import com.sahalos.sboard.R

/**
 * Aset ikon tema bawaan. Pemetaan eksplisit (bukan getIdentifier) supaya
 * resource tidak hilang oleh shrinker dan export bisa mengambil byte ikon
 * yang sama persis dengan yang dirender keyboard.
 */
object BuiltInThemeAssets {
    fun resId(assetName: String): Int? = when (assetName) {
        "theme_weather_sun" -> R.drawable.theme_weather_sun
        "theme_weather_sun_cloud" -> R.drawable.theme_weather_sun_cloud
        "theme_weather_cloud" -> R.drawable.theme_weather_cloud
        "theme_weather_rain" -> R.drawable.theme_weather_rain
        "theme_weather_storm" -> R.drawable.theme_weather_storm
        "theme_weather_tornado" -> R.drawable.theme_weather_tornado
        "theme_weather_umbrella" -> R.drawable.theme_weather_umbrella
        "theme_weather_rainbow" -> R.drawable.theme_weather_rainbow
        "theme_weather_moon" -> R.drawable.theme_weather_moon
        "theme_weather_snow" -> R.drawable.theme_weather_snow
        "theme_weather_wind" -> R.drawable.theme_weather_wind
        "theme_weather_cloud_stars" -> R.drawable.theme_weather_cloud_stars
        else -> null
    }

    fun read(context: Context, assetName: String): ThemeIconData? {
        val resId = resId(assetName) ?: return null
        val bytes = context.resources.openRawResource(resId).use { it.readBytes() }
        return ThemeIconData(extension = "webp", bytes = bytes)
    }
}
