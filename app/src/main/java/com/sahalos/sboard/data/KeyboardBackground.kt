package com.sahalos.sboard.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Cara gambar pribadi dipasang ke area keyboard. */
enum class KeyboardBackgroundFit(val storageValue: String) {
    FILL("fill"),
    FIT("fit");

    companion object {
        fun fromStorage(value: String?): KeyboardBackgroundFit =
            entries.firstOrNull { it.storageValue == value } ?: FILL
    }
}

/**
 * Pengaturan lapisan latar pribadi (v1.0.59).
 *
 * Lapisan ini berada di atas latar tema apa pun, tetapi tidak mengubah
 * data tema. Tanpa [hasImage], render keyboard harus persis seperti
 * sebelum fitur ini ada. Persen disimpan sebagai bilangan bulat supaya
 * slider, cadangan, dan test memakai nilai yang sama persis.
 */
data class KeyboardBackgroundSettings(
    val hasImage: Boolean = false,
    val imageVersion: Long = 0L,
    val imageOpacityPercent: Int = DEFAULT_IMAGE_OPACITY_PERCENT,
    val keyTransparencyPercent: Int = DEFAULT_KEY_TRANSPARENCY_PERCENT,
    val dimPercent: Int = DEFAULT_DIM_PERCENT,
    val fit: KeyboardBackgroundFit = KeyboardBackgroundFit.FILL,
    val configured: Boolean = false
) {
    fun sanitized(): KeyboardBackgroundSettings = copy(
        imageOpacityPercent = imageOpacityPercent.coerceIn(
            MIN_IMAGE_OPACITY_PERCENT,
            MAX_IMAGE_OPACITY_PERCENT
        ),
        keyTransparencyPercent = keyTransparencyPercent.coerceIn(
            MIN_KEY_TRANSPARENCY_PERCENT,
            MAX_KEY_TRANSPARENCY_PERCENT
        ),
        dimPercent = dimPercent.coerceIn(MIN_DIM_PERCENT, MAX_DIM_PERCENT)
    )

    val imageAlpha: Float
        get() = sanitized().imageOpacityPercent / 100f

    val dimAlpha: Float
        get() = sanitized().dimPercent / 100f

    /**
     * Pengali alpha permukaan tombol. Transparansi 0% = pengali 1
     * (pekat seperti tema), 45% = pengali 0,55, 90% = pengali 0,10.
     * Teks, ikon, dan stiker tidak memakai pengali ini.
     */
    val keyAlphaMultiplier: Float
        get() = keyAlphaMultiplier(sanitized().keyTransparencyPercent)

    companion object {
        const val DEFAULT_IMAGE_OPACITY_PERCENT = 90
        const val DEFAULT_KEY_TRANSPARENCY_PERCENT = 45
        const val DEFAULT_DIM_PERCENT = 20

        const val MIN_IMAGE_OPACITY_PERCENT = 10
        const val MAX_IMAGE_OPACITY_PERCENT = 100
        const val MIN_KEY_TRANSPARENCY_PERCENT = 0
        const val MAX_KEY_TRANSPARENCY_PERCENT = 90
        const val MIN_DIM_PERCENT = 0
        const val MAX_DIM_PERCENT = 70
    }
}

fun keyAlphaMultiplier(keyTransparencyPercent: Int): Float =
    1f - keyTransparencyPercent.coerceIn(
        KeyboardBackgroundSettings.MIN_KEY_TRANSPARENCY_PERCENT,
        KeyboardBackgroundSettings.MAX_KEY_TRANSPARENCY_PERCENT
    ) / 100f

/** Kalikan kanal alpha warna ARGB tanpa mengubah RGB-nya. */
fun multiplyArgbAlpha(argb: Long, multiplier: Float): Long {
    val safeMultiplier = multiplier.coerceIn(0f, 1f)
    val alpha = ((argb ushr 24) and 0xFFL).toInt()
    val multipliedAlpha = (alpha * safeMultiplier).roundToInt().coerceIn(0, 255)
    return (argb and 0x00FFFFFFL) or (multipliedAlpha.toLong() shl 24)
}

/** Sample size pangkat dua terkecil agar kedua sisi tidak melewati batas. */
fun keyboardBackgroundSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
    var sampleSize = 1
    while (width / (sampleSize * 2) >= 1 &&
        height / (sampleSize * 2) >= 1 &&
        (width / (sampleSize * 2) > maxDimension ||
            height / (sampleSize * 2) > maxDimension)
    ) {
        sampleSize *= 2
    }
    // Satu langkah terakhir bila hasil bagi saat ini masih melewati batas
    // tetapi langkah berikutnya membuat sisi kecil menjadi nol pada
    // gambar panorama ekstrem.
    if (max(width / sampleSize, height / sampleSize) > maxDimension &&
        width / (sampleSize * 2) >= 1 && height / (sampleSize * 2) >= 1
    ) {
        sampleSize *= 2
    }
    return sampleSize
}

data class KeyboardBackgroundOrientationTransform(
    val rotationDegrees: Float = 0f,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false
)

/** Pemetaan orientasi EXIF ke transformasi bitmap, dipisah agar bisa diuji. */
fun keyboardBackgroundOrientationTransform(
    exifOrientation: Int
): KeyboardBackgroundOrientationTransform = when (exifOrientation) {
    ExifInterface.ORIENTATION_FLIP_HORIZONTAL ->
        KeyboardBackgroundOrientationTransform(flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_180 ->
        KeyboardBackgroundOrientationTransform(rotationDegrees = 180f)
    ExifInterface.ORIENTATION_FLIP_VERTICAL ->
        KeyboardBackgroundOrientationTransform(flipVertical = true)
    ExifInterface.ORIENTATION_TRANSPOSE ->
        KeyboardBackgroundOrientationTransform(rotationDegrees = 90f, flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_90 ->
        KeyboardBackgroundOrientationTransform(rotationDegrees = 90f)
    ExifInterface.ORIENTATION_TRANSVERSE ->
        KeyboardBackgroundOrientationTransform(rotationDegrees = 270f, flipHorizontal = true)
    ExifInterface.ORIENTATION_ROTATE_270 ->
        KeyboardBackgroundOrientationTransform(rotationDegrees = 270f)
    else -> KeyboardBackgroundOrientationTransform()
}

class KeyboardBackgroundException(message: String) : Exception(message)

/**
 * Penyimpanan gambar latar pribadi di filesDir aplikasi.
 *
 * Gambar pilihan pengguna disalin sekali, dibatasi ukurannya, di-downsample,
 * dikoreksi orientasi EXIF-nya, lalu dikompresi ulang. Render keyboard hanya
 * membaca bitmap hasil akhir dari cache; tidak ada decode/blur per frame.
 * Kegagalan pada gambar baru tidak menyentuh gambar lama sampai berkas
 * pengganti selesai dibuat dan terverifikasi bisa di-decode.
 */
object KeyboardBackgroundStore {
    private const val MAX_SOURCE_BYTES = 25L * 1024L * 1024L
    private const val MAX_SOURCE_PIXELS = 80_000_000L
    private const val MAX_STORED_DIMENSION = 1600
    private const val MAX_STORED_BYTES = 6L * 1024L * 1024L

    private var cachedKey: String? = null
    private var cachedBitmap: ImageBitmap? = null

    fun imageFile(context: Context): File =
        File(File(context.filesDir, "keyboard_background"), "custom_background.img")

    fun hasStoredImage(context: Context): Boolean = imageFile(context).isFile

    /**
     * Pasang gambar dari SAF dan kembalikan versi baru untuk memicu
     * pemuatan ulang di Pengaturan/IME. Panggil dari Dispatchers.IO.
     */
    @Synchronized
    fun installFromUri(context: Context, uri: Uri): Long {
        val directory = File(context.filesDir, "keyboard_background")
        if (!directory.exists() && !directory.mkdirs()) {
            throw KeyboardBackgroundException("Penyimpanan latar tidak bisa dibuat.")
        }
        val sourceTemp = File(directory, ".source-${System.nanoTime()}.tmp")
        val outputTemp = File(directory, ".output-${System.nanoTime()}.tmp")
        var decoded: Bitmap? = null
        var transformed: Bitmap? = null
        try {
            copySource(context, uri, sourceTemp)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourceTemp.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0 ||
                bounds.outMimeType?.startsWith("image/") != true
            ) {
                throw KeyboardBackgroundException(
                    "Berkas itu bukan gambar yang bisa dibaca. Latar lama tidak berubah."
                )
            }
            val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
            if (pixels > MAX_SOURCE_PIXELS) {
                throw KeyboardBackgroundException(
                    "Gambar terlalu besar untuk diproses. Pilih gambar lain; latar lama tidak berubah."
                )
            }

            val sampleSize = keyboardBackgroundSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                MAX_STORED_DIMENSION
            )
            val options = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            decoded = BitmapFactory.decodeFile(sourceTemp.absolutePath, options)
                ?: throw KeyboardBackgroundException(
                    "Gambar tidak bisa dibaca. Latar lama tidak berubah."
                )
            transformed = orientAndBound(decoded, sourceTemp)
            if (transformed !== decoded) {
                decoded.recycle()
                decoded = null
            }

            FileOutputStream(outputTemp).use { output ->
                val compressed = transformed.compress(
                    Bitmap.CompressFormat.WEBP,
                    82,
                    output
                )
                if (!compressed) {
                    throw KeyboardBackgroundException(
                        "Gambar gagal disimpan. Latar lama tidak berubah."
                    )
                }
            }
            if (outputTemp.length() <= 0L || outputTemp.length() > MAX_STORED_BYTES) {
                throw KeyboardBackgroundException(
                    "Gambar hasil proses terlalu besar. Pilih gambar lain; latar lama tidak berubah."
                )
            }
            val verifyBounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(outputTemp.absolutePath, verifyBounds)
            if (verifyBounds.outWidth <= 0 || verifyBounds.outHeight <= 0) {
                throw KeyboardBackgroundException(
                    "Gambar gagal diverifikasi. Latar lama tidak berubah."
                )
            }

            replaceAtomically(outputTemp, imageFile(context))
            clearCache()
            return System.currentTimeMillis()
        } catch (e: KeyboardBackgroundException) {
            throw e
        } catch (e: Exception) {
            throw KeyboardBackgroundException(
                "Gambar gagal dipasang: ${e.message ?: "berkas tidak bisa dibaca"}. " +
                    "Latar lama tidak berubah."
            )
        } finally {
            sourceTemp.delete()
            outputTemp.delete()
            transformed?.recycle()
            decoded?.recycle()
        }
    }

    /** Bitmap latar terpasang dari cache; null bila tidak ada/rusak. */
    @Synchronized
    fun loadBitmap(context: Context, imageVersion: Long): ImageBitmap? {
        val file = imageFile(context)
        if (!file.isFile) {
            clearCache()
            return null
        }
        val key = "$imageVersion|${file.length()}|${file.lastModified()}"
        if (cachedKey == key) return cachedBitmap

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            clearCache()
            return null
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = keyboardBackgroundSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                MAX_STORED_DIMENSION
            )
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = BitmapFactory.decodeFile(file.absolutePath, options) ?: run {
            clearCache()
            return null
        }
        val imageBitmap = bitmap.asImageBitmap()
        cachedKey = key
        cachedBitmap = imageBitmap
        return imageBitmap
    }

    @Synchronized
    fun delete(context: Context): Boolean {
        val deleted = imageFile(context).delete()
        clearCache()
        return deleted || !imageFile(context).exists()
    }

    private fun copySource(context: Context, uri: Uri, target: File) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw KeyboardBackgroundException(
                "Gambar tidak bisa dibuka. Latar lama tidak berubah."
            )
        input.use { stream ->
            FileOutputStream(target).use { output ->
                val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
                var total = 0L
                while (true) {
                    val read = stream.read(buffer)
                    if (read < 0) break
                    total += read
                    if (total > MAX_SOURCE_BYTES) {
                        throw KeyboardBackgroundException(
                            "Gambar lebih dari 25 MB. Pilih gambar yang lebih kecil; " +
                                "latar lama tidak berubah."
                        )
                    }
                    output.write(buffer, 0, read)
                }
            }
        }
        if (target.length() <= 0L) {
            throw KeyboardBackgroundException(
                "Gambar kosong atau tidak bisa dibaca. Latar lama tidak berubah."
            )
        }
    }

    private fun orientAndBound(bitmap: Bitmap, sourceFile: File): Bitmap {
        val orientation = try {
            ExifInterface(sourceFile.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (e: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val transform = keyboardBackgroundOrientationTransform(orientation)
        val largestSide = max(bitmap.width, bitmap.height)
        val scale = if (largestSide > MAX_STORED_DIMENSION) {
            MAX_STORED_DIMENSION.toFloat() / largestSide.toFloat()
        } else {
            1f
        }
        if (transform == KeyboardBackgroundOrientationTransform() && scale == 1f) {
            return bitmap
        }
        val matrix = Matrix().apply {
            if (transform.flipHorizontal) postScale(-1f, 1f)
            if (transform.flipVertical) postScale(1f, -1f)
            if (transform.rotationDegrees != 0f) postRotate(transform.rotationDegrees)
            if (scale != 1f) postScale(scale, scale)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }

    private fun replaceAtomically(temp: File, target: File) {
        val backup = File(target.parentFile, ".previous-${System.nanoTime()}.tmp")
        var movedOld = false
        try {
            if (target.exists()) {
                if (!target.renameTo(backup)) {
                    throw KeyboardBackgroundException(
                        "Latar lama tidak bisa diganti. Latar lama tidak berubah."
                    )
                }
                movedOld = true
            }
            if (!temp.renameTo(target)) {
                if (movedOld) backup.renameTo(target)
                throw KeyboardBackgroundException(
                    "Gambar gagal disimpan. Latar lama tidak berubah."
                )
            }
            backup.delete()
        } catch (e: KeyboardBackgroundException) {
            throw e
        } catch (e: Exception) {
            if (movedOld && !target.exists()) backup.renameTo(target)
            throw KeyboardBackgroundException(
                "Gambar gagal disimpan. Latar lama tidak berubah."
            )
        }
    }

    private fun clearCache() {
        cachedKey = null
        cachedBitmap = null
    }
}
