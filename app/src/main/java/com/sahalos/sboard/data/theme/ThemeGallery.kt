package com.sahalos.sboard.data.theme

import java.net.URI
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * Katalog galeri tema di dalam aplikasi (v1.0.56).
 *
 * Katalog adalah satu berkas JSON statis di GitHub Pages
 * (`docs/themes/catalog.json`). Menambah tema galeri cukup menambah
 * entri katalog + berkas tema/pratinjau di folder yang sama, tanpa
 * update APK — tema adalah data, katalog juga data.
 *
 * Keamanan: entri katalog hanya boleh menyebut NAMA BERKAS polos di
 * folder galeri, bukan URL bebas. Aplikasi yang menyusun URL-nya ke
 * host resmi, jadi katalog tidak bisa menunjuk unduhan ke host asing.
 * Entri yang melanggar (URL, path, ukuran tidak wajar, versi format
 * tidak dikenal) ditolak seluruhnya dengan pesan yang jelas.
 */
@Serializable
data class ThemeGalleryEntry(
    val id: String,
    val name: String,
    val author: String = "",
    val description: String = "",
    val previewFile: String,
    val themeFile: String,
    val sizeBytes: Long,
    val minAppVersion: String = ""
)

@Serializable
data class ThemeGalleryCatalog(
    val formatVersion: Int,
    val themes: List<ThemeGalleryEntry> = emptyList()
)

class ThemeGalleryException(message: String) : IllegalArgumentException(message)

object ThemeGalleryCatalogCodec {
    const val CURRENT_FORMAT_VERSION = 1

    /** Host satu-satunya yang boleh melayani katalog, pratinjau, dan berkas tema. */
    const val GALLERY_HOST = "arbdevai.github.io"
    const val GALLERY_BASE_URL = "https://$GALLERY_HOST/sboard/themes/"
    const val CATALOG_URL = GALLERY_BASE_URL + "catalog.json"

    const val MAX_CATALOG_BYTES = 256 * 1024
    const val MAX_PREVIEW_BYTES = 2 * 1024 * 1024
    private const val MAX_ENTRIES = 200

    private val idPattern = Regex("[A-Za-z0-9_-]{1,80}")
    // Nama berkas polos: tanpa garis miring, tanpa "..", tanpa skema URL.
    private val fileNamePattern = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,119}")
    private val versionPattern = Regex("\\d{1,4}\\.\\d{1,4}\\.\\d{1,4}")
    private val previewExtensions = setOf("png", "webp", "jpg", "jpeg")

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    /** Parse + validasi katalog. Semua entri harus sah, tidak ada yang lolos diam-diam. */
    fun parse(text: String): ThemeGalleryCatalog {
        val catalog = try {
            json.decodeFromString<ThemeGalleryCatalog>(text)
        } catch (e: Exception) {
            throw ThemeGalleryException("Katalog tema rusak dan tidak bisa dibaca.")
        }
        validate(catalog)
        return catalog
    }

    fun validate(catalog: ThemeGalleryCatalog) {
        if (catalog.formatVersion != CURRENT_FORMAT_VERSION) {
            throw ThemeGalleryException(
                "Versi katalog tema tidak dikenal (versi ${catalog.formatVersion}). " +
                    "Perbarui Sboard lalu coba lagi."
            )
        }
        if (catalog.themes.size > MAX_ENTRIES) {
            throw ThemeGalleryException("Katalog tema berisi terlalu banyak tema.")
        }
        val seenIds = mutableSetOf<String>()
        catalog.themes.forEach { entry ->
            if (!idPattern.matches(entry.id)) {
                throw ThemeGalleryException("Katalog tema rusak: id tema tidak valid.")
            }
            if (!seenIds.add(entry.id)) {
                throw ThemeGalleryException("Katalog tema rusak: id tema ganda: ${entry.id}")
            }
            if (entry.name.isBlank() || entry.name.length > 80 ||
                entry.name.any { it.isISOControl() }
            ) {
                throw ThemeGalleryException("Katalog tema rusak: nama tema tidak valid.")
            }
            if (entry.author.length > 80 || entry.author.any { it.isISOControl() } ||
                entry.description.length > 300 ||
                entry.description.any { it.isISOControl() }
            ) {
                throw ThemeGalleryException("Katalog tema rusak: keterangan tema tidak valid.")
            }
            validateFileName(entry.previewFile, "pratinjau")
            val previewExtension = entry.previewFile.substringAfterLast('.', "").lowercase()
            if (previewExtension !in previewExtensions) {
                throw ThemeGalleryException(
                    "Katalog tema rusak: format pratinjau tidak didukung: ${entry.previewFile}"
                )
            }
            validateFileName(entry.themeFile, "tema")
            if (!entry.themeFile.lowercase().endsWith(".${ThemePackageCodec.FILE_EXTENSION}")) {
                throw ThemeGalleryException(
                    "Katalog tema rusak: berkas tema harus .${ThemePackageCodec.FILE_EXTENSION}: " +
                        entry.themeFile
                )
            }
            if (entry.sizeBytes <= 0 || entry.sizeBytes > ThemePackageCodec.MAX_PACKAGE_BYTES) {
                throw ThemeGalleryException(
                    "Katalog tema rusak: ukuran berkas tema tidak wajar: ${entry.name}"
                )
            }
            val declared = entry.minAppVersion.trim()
            if (declared.isNotEmpty() && !versionPattern.matches(declared)) {
                throw ThemeGalleryException(
                    "Katalog tema rusak: versi aplikasi minimum tidak valid: ${entry.name}"
                )
            }
        }
    }

    private fun validateFileName(fileName: String, kind: String) {
        // Nama berkas polos saja. URL ("https://host-asing/..."), path
        // ("../"), dan garis miring apa pun ditolak di sini, jadi entri
        // katalog tidak pernah bisa menunjuk keluar folder galeri resmi.
        if (!fileNamePattern.matches(fileName) || fileName.contains("..")) {
            throw ThemeGalleryException("Katalog tema rusak: nama berkas $kind tidak valid.")
        }
    }

    /** URL resmi sebuah berkas galeri. Nama berkas divalidasi dulu. */
    fun fileUrl(fileName: String): String {
        validateFileName(fileName, "galeri")
        return GALLERY_BASE_URL + fileName
    }

    /**
     * True hanya untuk HTTPS ke host galeri resmi di folder galeri.
     * Dipakai memeriksa katalog dan setiap redirect unduhan.
     */
    fun isAllowedGalleryUrl(url: String): Boolean {
        val uri = try {
            URI(url)
        } catch (e: Exception) {
            return false
        }
        if (!"https".equals(uri.scheme, ignoreCase = true)) return false
        if (!GALLERY_HOST.equals(uri.host, ignoreCase = true)) return false
        val path = uri.path ?: return false
        if (!path.startsWith("/sboard/themes/")) return false
        val rest = path.removePrefix("/sboard/themes/")
        return rest.isNotEmpty() && !rest.contains("/") && !rest.contains("..")
    }

    /** True bila entri katalog butuh aplikasi lebih baru dari [currentVersion]. */
    fun needsNewerApp(entry: ThemeGalleryEntry, currentVersion: String): Boolean {
        val declared = entry.minAppVersion.trim()
        return declared.isNotEmpty() &&
            ThemePackageCodec.compareVersions(currentVersion, declared) < 0
    }
}
