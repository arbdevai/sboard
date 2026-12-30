package com.sahalos.sboard.data.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.sahalos.sboard.model.SboardTheme
import java.io.File
import java.security.MessageDigest
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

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
    val originalTheme: SboardTheme = theme,
    val sourceHash: String = ""
)

@Serializable
private data class StoredThemeMetadata(
    val installedTheme: SboardTheme,
    val originalTheme: SboardTheme,
    val author: String = "",
    val sourceHash: String,
    val importedAt: Long
)

object ThemeStore {
    private const val MAX_CACHED_ICONS = 48
    private const val MAX_DECODED_ICON_DIMENSION = 256
    private const val MAX_DECODED_BACKGROUND_DIMENSION = 1024

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    // Cache bitmap ikon hasil import. Decode hanya saat tema dipilih/dibuka,
    // tidak pernah di jalur ketikan. Batas entri mencegah cache tumbuh liar.
    private val bitmapCache = LinkedHashMap<String, ImageBitmap>()

    fun builtInThemes(): List<InstalledTheme> =
        SboardTheme.AvailableThemes.map { theme ->
            InstalledTheme(theme = theme, isBuiltIn = true)
        }

    fun installedThemes(context: Context): List<InstalledTheme> =
        builtInThemes() + importedThemes(context)

    fun findTheme(context: Context, themeId: String): InstalledTheme? =
        installedThemes(context).firstOrNull { it.theme.id == themeId }

    /**
     * Validasi ikon hasil decode paket: dimensi dibatasi dan gambar harus
     * benar-benar bisa di-decode Android, bukan hanya magic byte-nya cocok.
     */
    fun validateDecodedPackage(decoded: DecodedThemePackage) {
        decoded.icons.forEach { (assetName, icon) ->
            val bitmap = if (assetName == decoded.manifest.theme.backgroundImageAsset) {
                decodeBitmap(icon.bytes, assetName, isBackground = true)
            } else {
                decodeIconBitmap(icon.bytes, assetName)
            }
            bitmap.recycle()
        }
    }

    /**
     * Pasang tema hasil import ke filesDir/themes/<id-unik>/.
     *
     * Id terpasang selalu berawalan `imported_` + slug id asli + hash isi,
     * jadi tema import tidak pernah menimpa tema bawaan. Import berkas yang
     * sama persis menghasilkan id yang sama dan tidak membuat duplikat;
     * isi berbeda dengan id asli sama menjadi tema terpisah.
     */
    fun installPackage(context: Context, decoded: DecodedThemePackage): InstalledTheme {
        validateDecodedPackage(decoded)

        val originalTheme = decoded.manifest.theme
        // Berkas yang sama persis tidak membuat duplikat, walau hash kanonis
        // berubah antarversi aplikasi (mis. field minAppVersion baru).
        importedThemes(context).firstOrNull { existing ->
            existing.originalTheme == originalTheme &&
                existing.directory != null &&
                decoded.icons.all { (assetName, icon) ->
                    val file = iconFile(existing.directory, assetName)
                    file != null && file.extension.lowercase() == icon.extension &&
                        file.readBytes().contentEquals(icon.bytes)
                } &&
                bundledAssetNames(existing.directory) == decoded.icons.keys
        }?.let { return it }
        val canonicalBytes = ThemePackageCodec.encode(
            theme = originalTheme,
            author = decoded.manifest.author,
            icons = decoded.icons
        )
        val sourceHash = sha256Hex(canonicalBytes)
        val slug = originalTheme.id.lowercase().take(48).trim('-', '_').ifEmpty { "tema" }
        val installedId = "imported_${slug}_${sourceHash.take(10)}"
        val installedTheme = originalTheme.copy(id = installedId)

        val root = themesRoot(context)
        if (!root.exists() && !root.mkdirs()) {
            throw ThemePackageException("Penyimpanan tema tidak bisa dibuat.")
        }
        val target = File(root, installedId)
        if (target.exists()) {
            readStoredTheme(target)?.let { existing ->
                if (existing.sourceHash == sourceHash) return existing
            }
            // Folder sisa/rusak dengan id yang sama: bersihkan lalu pasang ulang.
            target.deleteRecursively()
            clearBitmapCacheFor(target)
        }

        val temp = File(root, ".tmp-$installedId-${System.nanoTime()}")
        try {
            val iconsDir = File(temp, "icons")
            if (!iconsDir.mkdirs()) {
                throw ThemePackageException("Penyimpanan tema tidak bisa dibuat.")
            }
            decoded.icons.forEach { (assetName, icon) ->
                File(iconsDir, "$assetName.${icon.extension}").writeBytes(icon.bytes)
            }
            val metadata = StoredThemeMetadata(
                installedTheme = installedTheme,
                originalTheme = originalTheme,
                author = decoded.manifest.author,
                sourceHash = sourceHash,
                importedAt = System.currentTimeMillis()
            )
            File(temp, "metadata.json").writeText(json.encodeToString(metadata), Charsets.UTF_8)

            if (!temp.renameTo(target)) {
                throw ThemePackageException("Tema gagal dipasang: penyimpanan tidak bisa ditulis.")
            }
        } catch (e: ThemePackageException) {
            temp.deleteRecursively()
            throw e
        } catch (e: Exception) {
            temp.deleteRecursively()
            throw ThemePackageException("Tema gagal dipasang: ${e.message ?: "penyimpanan tidak bisa ditulis"}")
        }

        return InstalledTheme(
            theme = installedTheme,
            isBuiltIn = false,
            author = decoded.manifest.author,
            directory = target,
            originalTheme = originalTheme,
            sourceHash = sourceHash
        )
    }

    /** Hapus tema hasil import. Tema bawaan selalu ditolak. */
    fun deleteImportedTheme(context: Context, themeId: String): Boolean {
        if (SboardTheme.AvailableThemes.any { it.id == themeId }) return false
        if (!themeId.startsWith("imported_")) return false
        val root = themesRoot(context)
        val target = File(root, themeId)
        val rootPath = root.canonicalPath
        val targetPath = target.canonicalPath
        if (!targetPath.startsWith(rootPath + File.separator)) return false
        if (!target.exists()) return false
        val deleted = target.deleteRecursively()
        if (deleted) clearBitmapCacheFor(target)
        return deleted
    }

    /**
     * Buat berkas `.sboardtheme` untuk tema terpasang apa pun. Ikon tema
     * bawaan diambil dari resources; ikon tema import diambil dari folder
     * tema di penyimpanan aplikasi.
     */
    fun exportPackage(context: Context, installedTheme: InstalledTheme): ByteArray {
        val exportTheme = installedTheme.originalTheme
        val icons = linkedMapOf<String, ThemeIconData>()
        ThemePackageCodec.referencedAssetNames(exportTheme).sorted().forEach { assetName ->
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

    /**
     * Bitmap semua ikon tema import untuk render keyboard (di-cache):
     * ikon tombol karakter + fungsi, stiker spasi, dan strip saran.
     * Gambar latar tidak ikut di sini; jalurnya loadBackgroundBitmap.
     * Aset yang merujuk nama bawaan APK tidak punya berkas di folder tema
     * dan dirender dari resources, jadi dilewati di sini.
     */
    fun loadIconBitmaps(installedTheme: InstalledTheme): Map<String, ImageBitmap> {
        val directory = installedTheme.directory ?: return emptyMap()
        val result = linkedMapOf<String, ImageBitmap>()
        val assetNames = ThemePackageCodec.referencedAssetNames(installedTheme.theme) -
            installedTheme.theme.backgroundImageAsset
        assetNames.forEach { assetName ->
            val file = iconFile(directory, assetName) ?: return@forEach
            loadIconBitmap(file, assetName)?.let { result[assetName] = it }
        }
        return result
    }

    /** Satu bitmap ikon untuk pratinjau di Pengaturan (tema import saja). */
    fun loadPreviewIconBitmap(installedTheme: InstalledTheme): ImageBitmap? {
        val directory = installedTheme.directory ?: return null
        val assetName = installedTheme.theme.keyIconMap["q"]
            ?: installedTheme.theme.keyIconMap.values.firstOrNull()
            ?: return null
        val file = iconFile(directory, assetName) ?: return null
        return loadIconBitmap(file, assetName)
    }

    /**
     * Bitmap gambar latar tema (decode sekali, di-sample terbatas, di-cache).
     * Sumbernya berkas di folder tema import, atau aset bawaan APK bila tema
     * merujuk nama bawaan (hybrid). Null bila tema tanpa gambar latar.
     */
    fun loadBackgroundBitmap(context: Context, installedTheme: InstalledTheme): ImageBitmap? {
        val assetName = installedTheme.theme.backgroundImageAsset
        if (assetName.isEmpty()) return null
        val directory = installedTheme.directory
        val file = directory?.let { iconFile(it, assetName) }
        if (file != null) return loadBitmapFile(file, assetName, isBackground = true)
        val builtIn = BuiltInThemeAssets.read(context, assetName) ?: return null
        val key = "builtin-background|$assetName"
        synchronized(this) {
            bitmapCache[key]?.let { return it }
            val bitmap = try {
                decodeBitmap(builtIn.bytes, assetName, isBackground = true)
            } catch (e: Exception) {
                return null
            }
            val imageBitmap = bitmap.asImageBitmap()
            bitmapCache[key] = imageBitmap
            while (bitmapCache.size > MAX_CACHED_ICONS) {
                val eldest = bitmapCache.keys.firstOrNull() ?: break
                bitmapCache.remove(eldest)
            }
            return imageBitmap
        }
    }

    private fun bundledAssetNames(directory: File): Set<String> {
        val iconsDir = File(directory, "icons")
        val files = iconsDir.listFiles { file -> file.isFile } ?: return emptySet()
        return files.map { it.nameWithoutExtension }.toSet()
    }

    private fun themesRoot(context: Context): File = File(context.filesDir, "themes")

    private fun importedThemes(context: Context): List<InstalledTheme> {
        val root = themesRoot(context)
        val dirs = root.listFiles { file -> file.isDirectory && !file.name.startsWith(".") }
            ?: return emptyList()
        return dirs.mapNotNull { readStoredTheme(it) }
            .sortedWith(compareBy({ it.theme.name.lowercase() }, { it.theme.id }))
    }

    private fun readStoredTheme(directory: File): InstalledTheme? {
        return try {
            val metadataFile = File(directory, "metadata.json")
            if (!metadataFile.isFile) return null
            val metadata = json.decodeFromString<StoredThemeMetadata>(
                metadataFile.readText(Charsets.UTF_8)
            )
            if (metadata.installedTheme.id != directory.name) return null
            if (!metadata.installedTheme.id.startsWith("imported_")) return null
            // Hybrid: rujukan aset bawaan APK tidak punya berkas di folder tema.
            val iconsComplete = ThemePackageCodec.referencedAssetNames(metadata.installedTheme)
                .all { assetName ->
                    iconFile(directory, assetName) != null ||
                        assetName in ThemePackageCodec.BUILT_IN_ASSET_NAMES
                }
            if (!iconsComplete) return null
            InstalledTheme(
                theme = metadata.installedTheme,
                isBuiltIn = false,
                author = metadata.author,
                directory = directory,
                originalTheme = metadata.originalTheme,
                sourceHash = metadata.sourceHash
            )
        } catch (e: Exception) {
            // Tema import yang rusak dilewati, bukan membuat Pengaturan crash.
            null
        }
    }

    private fun iconFile(directory: File, assetName: String): File? {
        listOf("webp", "png").forEach { extension ->
            val file = File(directory, "icons/$assetName.$extension")
            if (file.isFile) return file
        }
        return null
    }

    private fun readInstalledIcon(
        context: Context,
        installedTheme: InstalledTheme,
        assetName: String
    ): ThemeIconData? {
        val directory = installedTheme.directory
        if (directory != null) {
            val file = iconFile(directory, assetName)
            if (file != null) {
                return ThemeIconData(
                    extension = file.extension.lowercase(),
                    bytes = file.readBytes()
                )
            }
            // Hybrid: tema impor yang merujuk aset bawaan APK tidak punya
            // berkas di foldernya; export mengambilnya dari resources.
        }
        return BuiltInThemeAssets.read(context, assetName)
    }

    private fun loadIconBitmap(file: File, assetName: String): ImageBitmap? =
        loadBitmapFile(file, assetName, isBackground = false)

    @Synchronized
    private fun loadBitmapFile(file: File, assetName: String, isBackground: Boolean): ImageBitmap? {
        val key = "${file.absolutePath}|${file.length()}|${file.lastModified()}"
        bitmapCache[key]?.let { return it }
        val bitmap = try {
            decodeBitmap(file.readBytes(), assetName, isBackground)
        } catch (e: Exception) {
            return null
        }
        val imageBitmap = bitmap.asImageBitmap()
        bitmapCache[key] = imageBitmap
        while (bitmapCache.size > MAX_CACHED_ICONS) {
            val eldest = bitmapCache.keys.firstOrNull() ?: break
            bitmapCache.remove(eldest)
        }
        return imageBitmap
    }

    @Synchronized
    private fun clearBitmapCacheFor(directory: File) {
        val prefix = directory.absolutePath + File.separator
        bitmapCache.keys.removeAll { it.startsWith(prefix) }
    }

    private fun decodeIconBitmap(bytes: ByteArray, assetName: String): Bitmap =
        decodeBitmap(bytes, assetName, isBackground = false)

    private fun decodeBitmap(bytes: ByteArray, assetName: String, isBackground: Boolean): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (isBackground) {
            ThemePackageCodec.validateBackgroundDimensions(assetName, bounds.outWidth, bounds.outHeight)
        } else {
            ThemePackageCodec.validateIconDimensions(assetName, bounds.outWidth, bounds.outHeight)
        }
        val maxDecoded = if (isBackground) MAX_DECODED_BACKGROUND_DIMENSION else MAX_DECODED_ICON_DIMENSION

        var sampleSize = 1
        while (
            bounds.outWidth / (sampleSize * 2) >= maxDecoded ||
            bounds.outHeight / (sampleSize * 2) >= maxDecoded
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?: throw ThemePackageException("Ikon tema tidak bisa dibaca: $assetName")
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { byte -> "%02x".format(byte) }
    }
}
