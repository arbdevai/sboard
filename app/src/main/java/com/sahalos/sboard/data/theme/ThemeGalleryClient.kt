package com.sahalos.sboard.data.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.sahalos.sboard.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * Unduhan galeri tema di dalam aplikasi (v1.0.56).
 *
 * Semua unduhan hanya terjadi saat user membuka galeri (katalog +
 * pratinjau) atau mengetuk Pasang (berkas tema). Tidak ada unduhan
 * latar. Hanya HTTPS ke host galeri resmi; redirect diperiksa satu
 * per satu dan ditolak bila keluar host/folder galeri. Batas ukuran
 * sama dengan batas import manual, dan berkas tema hasil unduhan
 * melewati validasi yang sama persis sebelum dialog konfirmasi.
 */
object ThemeGalleryClient {

    private const val CONNECT_TIMEOUT_MS = 10_000
    private const val READ_TIMEOUT_MS = 15_000
    private const val MAX_REDIRECTS = 3
    private const val MAX_PREVIEW_DIMENSION = 720

    /** Katalog terakhir yang berhasil diunduh, untuk membuka galeri tanpa menunggu. */
    suspend fun loadCachedCatalog(context: Context): ThemeGalleryCatalog? =
        withContext(Dispatchers.IO) {
            val file = catalogCacheFile(context)
            if (!file.isFile) return@withContext null
            runCatching {
                if (file.length() > ThemeGalleryCatalogCodec.MAX_CATALOG_BYTES) {
                    return@runCatching null
                }
                ThemeGalleryCatalogCodec.parse(file.readText(Charsets.UTF_8))
            }.getOrNull()
        }

    /** Unduh katalog segar, validasi, lalu simpan sebagai cache. */
    suspend fun fetchCatalog(context: Context): ThemeGalleryCatalog =
        withContext(Dispatchers.IO) {
            val bytes = downloadBytes(
                url = ThemeGalleryCatalogCodec.CATALOG_URL,
                maxBytes = ThemeGalleryCatalogCodec.MAX_CATALOG_BYTES,
                tooLargeMessage = "Katalog tema terlalu besar."
            )
            val text = bytes.toString(Charsets.UTF_8)
            val catalog = ThemeGalleryCatalogCodec.parse(text)
            runCatching {
                val file = catalogCacheFile(context)
                file.parentFile?.mkdirs()
                val temp = File(file.parentFile, "catalog.json.tmp")
                temp.writeText(text, Charsets.UTF_8)
                if (!temp.renameTo(file)) {
                    temp.delete()
                }
            }
            catalog
        }

    /**
     * Pratinjau tema galeri: dari cache bila ada, selain itu diunduh
     * sekali lalu di-cache. Decode di-sample supaya hemat memori.
     * Null bila pratinjau gagal dimuat — kartu tetap bisa dipasang.
     */
    suspend fun loadPreviewBitmap(
        context: Context,
        entry: ThemeGalleryEntry
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        val cacheFile = previewCacheFile(context, entry)
        if (cacheFile.isFile) {
            decodePreview(cacheFile.readBytes())?.let { return@withContext it }
            cacheFile.delete()
        }
        val bytes = try {
            downloadBytes(
                url = ThemeGalleryCatalogCodec.fileUrl(entry.previewFile),
                maxBytes = ThemeGalleryCatalogCodec.MAX_PREVIEW_BYTES,
                tooLargeMessage = "Pratinjau tema terlalu besar."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return@withContext null
        }
        if (!hasValidPreviewMagic(bytes)) return@withContext null
        val bitmap = decodePreview(bytes) ?: return@withContext null
        runCatching {
            cacheFile.parentFile?.mkdirs()
            val temp = File(cacheFile.parentFile, entry.previewFile + ".tmp")
            temp.writeBytes(bytes)
            if (!temp.renameTo(cacheFile)) {
                temp.delete()
            }
        }
        bitmap
    }

    /**
     * Unduh berkas tema galeri dan validasi seperti import manual.
     * [onProgress] menerima byte terunduh dan total byte bila diketahui
     * server (null bila tidak). Pembatalan coroutine menghentikan
     * unduhan dan tidak meninggalkan tema setengah terpasang, karena
     * pemasangan baru terjadi sesudah dialog konfirmasi user.
     */
    suspend fun downloadThemePackage(
        entry: ThemeGalleryEntry,
        onProgress: (downloadedBytes: Long, totalBytes: Long?) -> Unit
    ): DecodedThemePackage = withContext(Dispatchers.IO) {
        val bytes = downloadBytes(
            url = ThemeGalleryCatalogCodec.fileUrl(entry.themeFile),
            maxBytes = ThemePackageCodec.MAX_PACKAGE_BYTES,
            tooLargeMessage = "Berkas tema terlalu besar (maksimal 5 MB).",
            onProgress = onProgress
        )
        val decoded = ThemePackageCodec.decode(bytes)
        ThemeStore.validateDecodedPackage(decoded)
        decoded
    }

    private suspend fun downloadBytes(
        url: String,
        maxBytes: Int,
        tooLargeMessage: String,
        onProgress: ((Long, Long?) -> Unit)? = null
    ): ByteArray {
        var currentUrl = url
        var redirects = 0
        while (true) {
            if (!ThemeGalleryCatalogCodec.isAllowedGalleryUrl(currentUrl)) {
                throw ThemeGalleryException(
                    "Alamat unduhan tema tidak dikenal. Unduhan dibatalkan demi keamanan."
                )
            }
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Sboard-Android/${BuildConfig.VERSION_NAME}")
                    setRequestProperty("Accept", "*/*")
                }
                when (val code = connection.responseCode) {
                    HttpURLConnection.HTTP_OK -> {
                        // contentLength (bukan contentLengthLong yang baru
                        // ada di API 24) supaya legacy minSdk 21 aman.
                        val total = connection.contentLength.toLong().takeIf { it > 0 }
                        if (total != null && total > maxBytes) {
                            throw ThemeGalleryException(tooLargeMessage)
                        }
                        val output = ByteArrayOutputStream()
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        connection.inputStream.use { input ->
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                downloaded += read
                                if (downloaded > maxBytes) {
                                    throw ThemeGalleryException(tooLargeMessage)
                                }
                                output.write(buffer, 0, read)
                                onProgress?.invoke(downloaded, total)
                            }
                        }
                        if (downloaded == 0L) {
                            throw ThemeGalleryException(
                                "Server galeri mengirim berkas kosong. Coba lagi nanti."
                            )
                        }
                        return output.toByteArray()
                    }
                    HttpURLConnection.HTTP_MOVED_PERM,
                    HttpURLConnection.HTTP_MOVED_TEMP,
                    HttpURLConnection.HTTP_SEE_OTHER,
                    307, 308 -> {
                        redirects++
                        if (redirects > MAX_REDIRECTS) {
                            throw ThemeGalleryException(
                                "Server galeri mengalihkan unduhan terlalu banyak. Coba lagi nanti."
                            )
                        }
                        val location = connection.getHeaderField("Location")
                            ?: throw ThemeGalleryException(
                                "Server galeri mengalihkan unduhan tanpa alamat tujuan."
                            )
                        // Redirect relatif diselesaikan terhadap URL saat ini,
                        // lalu tetap wajib lolos pemeriksaan host resmi di
                        // putaran berikutnya.
                        currentUrl = URL(URL(currentUrl), location).toString()
                    }
                    else -> throw ThemeGalleryException(
                        "Server galeri merespons kode $code. Coba lagi nanti."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ThemeGalleryException) {
                throw e
            } catch (e: IOException) {
                throw ThemeGalleryException(
                    "Tidak bisa terhubung ke galeri tema. " +
                        "Periksa internet kamu lalu coba lagi."
                )
            } finally {
                connection?.disconnect()
            }
        }
    }

    private fun decodePreview(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= MAX_PREVIEW_DIMENSION ||
            bounds.outHeight / (sampleSize * 2) >= MAX_PREVIEW_DIMENSION
        ) {
            sampleSize *= 2
        }
        val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
            ?.asImageBitmap()
    }

    private fun hasValidPreviewMagic(bytes: ByteArray): Boolean {
        val isPng = bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        val isWebp = bytes.size >= 12 &&
            bytes.copyOfRange(0, 4).contentEquals("RIFF".toByteArray(Charsets.US_ASCII)) &&
            bytes.copyOfRange(8, 12).contentEquals("WEBP".toByteArray(Charsets.US_ASCII))
        val isJpeg = bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        return isPng || isWebp || isJpeg
    }

    private fun galleryCacheDir(context: Context): File =
        File(context.filesDir, "theme-gallery")

    private fun catalogCacheFile(context: Context): File =
        File(galleryCacheDir(context), "catalog.json")

    private fun previewCacheFile(context: Context, entry: ThemeGalleryEntry): File =
        File(File(galleryCacheDir(context), "previews"), entry.previewFile)
}
