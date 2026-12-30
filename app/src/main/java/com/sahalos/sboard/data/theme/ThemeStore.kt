package com.sahalos.sboard.data.theme

import android.content.Context
import com.sahalos.sboard.model.SboardTheme
import java.io.File

/**
 * Tema yang terpasang di aplikasi. [theme] adalah data yang dirender dan
 * id-nya yang disimpan di preferensi. [originalTheme] adalah data kanonis
 * untuk export; pada tema hasil import id terpasang dibuat unik supaya
 * tidak menimpa tema bawaan, tetapi export mengembalikan id aslinya.
 */
data class InstalledTheme(
    val theme: SboardTheme,
    val isBuiltIn: Boolean,
    val author: String = "",
    val directory: File? = null,
    val originalTheme: SboardTheme = theme
)

object ThemeStore {
    fun builtInThemes(): List<InstalledTheme> =
        SboardTheme.AvailableThemes.map { theme ->
            InstalledTheme(theme = theme, isBuiltIn = true)
        }

    fun installedThemes(context: Context): List<InstalledTheme> {
        // Bagian import menambahkan tema dari filesDir/themes ke daftar ini.
        return builtInThemes()
    }

    fun findTheme(context: Context, themeId: String): InstalledTheme? =
        installedThemes(context).firstOrNull { it.theme.id == themeId }

    /**
     * Buat berkas `.sboard-theme` untuk tema terpasang apa pun. Ikon tema
     * bawaan diambil dari resources; ikon tema import diambil dari folder
     * tema di penyimpanan aplikasi.
     */
    fun exportPackage(context: Context, installedTheme: InstalledTheme): ByteArray {
        val exportTheme = installedTheme.originalTheme
        val icons = linkedMapOf<String, ThemeIconData>()
        exportTheme.keyIconMap.values.toSet().sorted().forEach { assetName ->
            val icon = readInstalledIcon(context, installedTheme, assetName)
                ?: throw ThemePackageException("Ikon tema tidak ditemukan: $assetName")
            icons[assetName] = icon
        }
        return ThemePackageCodec.encode(
            theme = exportTheme,
            author = installedTheme.author,
            icons = icons
        )
    }

    private fun readInstalledIcon(
        context: Context,
        installedTheme: InstalledTheme,
        assetName: String
    ): ThemeIconData? {
        val directory = installedTheme.directory
        if (directory != null) {
            listOf("webp", "png").forEach { extension ->
                val file = File(directory, "icons/$assetName.$extension")
                if (file.isFile) {
                    return ThemeIconData(extension = extension, bytes = file.readBytes())
                }
            }
            return null
        }
        return BuiltInThemeAssets.read(context, assetName)
    }
}
