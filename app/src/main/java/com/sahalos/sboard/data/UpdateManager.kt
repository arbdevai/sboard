package com.sahalos.sboard.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.sahalos.sboard.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseInfo(
    val tagName: String,
    val versionName: String,
    val changelog: String,
    val downloadUrl: String,
    val publishedAt: String
)

sealed class UpdateUiState {
    object Idle : UpdateUiState()
    object Checking : UpdateUiState()
    data class UpdateAvailable(val info: ReleaseInfo) : UpdateUiState()
    data class UpToDate(val currentVersion: String) : UpdateUiState()
    data class Downloading(val progress: Float) : UpdateUiState()
    data class Downloaded(val apkFile: File, val info: ReleaseInfo?) : UpdateUiState()
    data class Error(val message: String) : UpdateUiState()
}

class UpdateManager(private val context: Context) {

    companion object {
        private const val GITHUB_API_URL = "https://api.github.com/repos/arbdevai/sboard/releases/latest"
    }

    suspend fun checkForUpdates(): UpdateUiState = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val url = URL(GITHUB_API_URL)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10000
                readTimeout = 10000
                setRequestProperty("Accept", "application/vnd.github.v3+json")
                setRequestProperty("User-Agent", "Sboard-Android/${BuildConfig.VERSION_NAME}")
            }

            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                return@withContext UpdateUiState.Error("Server merespons kode: ${connection.responseCode}")
            }

            val jsonString = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(jsonString)

            val tagName = json.optString("tag_name", "")
            val body = json.optString("body", "Pembaruan rilis baru tersedia.")
            val publishedAt = json.optString("published_at", "")

            // v1.0.43 Bag.4: dua aset APK per rilis — pilih sesuai flavor
            // yang TERPASANG (legacy <-> modern), BUKAN berdasarkan SDK_INT
            // semata. SDK_INT hanya proxy; flavor adalah track persis
            // aplikasi ini. Bedanya nyata kalau APK legacy di-sideload di
            // HP API >= 29: pilihan SDK akan mengambil APK modern
            // (versionCode 10043 < 60043 → installer menolak sebagai
            // downgrade), pilihan flavor mengambil legacy (benar). Untuk
            // dua perangkat target (API 22 legacy, API 29 modern) hasilnya
            // sama. Bila tidak ada aset yang cocok, apkUrl tetap null →
            // UpToDate (jangan tawarkan APK yang tidak bisa diinstal).
            var apkUrl: String? = null
            val assetsArray = json.optJSONArray("assets")
            if (assetsArray != null) {
                for (i in 0 until assetsArray.length()) {
                    val asset = assetsArray.getJSONObject(i)
                    val assetName = asset.optString("name", "")
                    if (isMatchingApkAsset(assetName)) {
                        apkUrl = asset.optString("browser_download_url")
                        break
                    }
                }
            }

            val cleanRemoteVersion = tagName.removePrefix("v").trim()
            val cleanCurrentVersion = BuildConfig.VERSION_NAME.removePrefix("v").trim()

            if (isNewerVersion(cleanRemoteVersion, cleanCurrentVersion) && !apkUrl.isNullOrEmpty()) {
                val releaseInfo = ReleaseInfo(
                    tagName = tagName,
                    versionName = cleanRemoteVersion,
                    changelog = body,
                    downloadUrl = apkUrl,
                    publishedAt = publishedAt
                )
                UpdateUiState.UpdateAvailable(releaseInfo)
            } else {
                UpdateUiState.UpToDate(BuildConfig.VERSION_NAME)
            }
        } catch (e: Exception) {
            UpdateUiState.Error(e.message ?: "Gagal memeriksa pembaruan.")
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val updateDir = File(context.cacheDir, "updates")
            if (!updateDir.exists()) {
                updateDir.mkdirs()
            }
            val partFile = File(updateDir, "Sboard-Update.apk.part")
            val apkFile = File(updateDir, "Sboard-Update.apk")
            if (partFile.exists()) {
                partFile.delete()
            }

            val url = URL(downloadUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15000
                readTimeout = 30000
                setRequestProperty("User-Agent", "Sboard-Android/${BuildConfig.VERSION_NAME}")
            }

            // Handle HTTP 302 redirects if not auto-followed
            var targetConnection = connection
            if (connection.responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                connection.responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                connection.responseCode == 307 || connection.responseCode == 308) {
                val redirectUrl = connection.getHeaderField("Location")
                if (!redirectUrl.isNullOrEmpty()) {
                    targetConnection = (URL(redirectUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 15000
                        readTimeout = 30000
                        setRequestProperty("User-Agent", "Sboard-Android/${BuildConfig.VERSION_NAME}")
                    }
                }
            }

            // v1.0.43 Bag.4b: getContentLengthLong() baru ada API 24 — di
            // API 21-23 pakai getContentLength() (Int, -1 kalau tidak
            // diketahui; -1.toLong() = -1, cek `contentLength > 0` di bawah
            // tetap benar untuk panjang yang tidak diketahui).
            val contentLength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                targetConnection.contentLengthLong
            } else {
                targetConnection.contentLength.toLong()
            }
            var totalRead = 0L
            targetConnection.inputStream.use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var bytesRead: Int

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        if (contentLength > 0) {
                            val progress = (totalRead.toFloat() / contentLength.toFloat()).coerceIn(0f, 1f)
                            withContext(Dispatchers.Main) {
                                onProgress(progress)
                            }
                        }
                    }
                    output.flush()
                    output.fd.sync()
                }
            }

            if (contentLength > 0 && totalRead != contentLength) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Unduhan APK terputus ($totalRead / $contentLength byte). Silakan ulangi.")
                )
            }

            // Verify ZIP / DEX archive integrity before atomic rename
            try {
                java.util.zip.ZipFile(partFile).use { zip ->
                    val entries = zip.entries()
                    val verifyBuf = ByteArray(32 * 1024)
                    while (entries.hasMoreElements()) {
                        val entry = entries.nextElement()
                        if (!entry.isDirectory) {
                            zip.getInputStream(entry).use { zis ->
                                while (zis.read(verifyBuf) != -1) {
                                    // ZipInputStream/ZipFile verifies CRC32 on read
                                }
                            }
                        }
                    }
                }
            } catch (zipErr: Exception) {
                partFile.delete()
                return@withContext Result.failure(
                    IllegalStateException("Berkas APK korup saat diunduh (${zipErr.message}). Silakan unduh ulang.")
                )
            }

            if (apkFile.exists()) {
                apkFile.delete()
            }
            if (!partFile.renameTo(apkFile)) {
                partFile.copyTo(apkFile, overwrite = true)
                partFile.delete()
            }

            Result.success(apkFile)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            connection?.disconnect()
        }
    }

    suspend fun downloadAndInstallApk(
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> {
        val result = downloadApk(downloadUrl, onProgress)
        if (result.isSuccess) {
            val file = result.getOrThrow()
            launchApkInstaller(file)
            return Result.success(file)
        }
        return result
    }

    fun launchApkInstaller(apkFile: File): Result<Unit> {
        return try {
            if (!apkFile.exists()) {
                return Result.failure(IllegalStateException("File APK tidak ditemukan."))
            }
            // Never hand the installer an APK for another package: a wrong
            // file would either fail confusingly or, on a fresh install,
            // install something that is not Sboard. CRC only proves the
            // download is intact, not that it is ours.
            val archiveInfo = try {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, 0)
            } catch (e: Exception) {
                null
            }
            if (archiveInfo?.packageName != context.packageName) {
                return Result.failure(IllegalStateException("Berkas APK bukan Sboard (package name tidak cocok). Unduhan dibatalkan."))
            }
            // v1.0.35: verifikasi tanda tangan. Nama paket saja tidak cukup:
            // APK dengan package yang sama tapi signer berbeda tidak bisa
            // meng-update instalasi ini (installer Android akan menolak),
            // tapi pada fresh install ia bisa memasang aplikasi tiruan.
            // Jadi bandingkan sidik jari SHA-256 sertifikat penandatangan
            // APK unduhan dengan yang terpasang sekarang.
            if (!isSignedBySameKey(apkFile)) {
                return Result.failure(IllegalStateException("Berkas APK tidak ditandatangani dengan kunci yang sama dengan Sboard yang terpasang. Unduhan dibatalkan."))
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val permissionIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permissionIntent)
                    return Result.failure(IllegalStateException("Beri izin instalasi 'Sumber tidak dikenal' untuk Sboard lalu ketuk tombol Pasang kembali."))
                }
            }
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * True kalau APK di [apkFile] ditandatangani dengan kunci yang sama dengan
     * aplikasi yang sedang berjalan. False kalau sertifikat tidak bisa dibaca
     * dari salah satu sisi — gagal tertutup, instalasi dibatalkan.
     */
    private fun isSignedBySameKey(apkFile: File): Boolean {
        return try {
            val installedSigners = signerFingerprints(null)
            val archiveSigners = signerFingerprints(apkFile)
            installedSigners.isNotEmpty() && installedSigners == archiveSigners
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Sidik jari SHA-256 sertifikat penandatangan — aplikasi terpasang
     * ([apkFile] null) atau APK dari berkas.
     * v1.0.43 Bag.4b: `PackageInfo.signingInfo` baru ada API 28 — di
     * API 21-27 pakai `signatures` (deprecated tapi tetap jalan) + flag
     * GET_SIGNATURES.
     */
    private fun signerFingerprints(apkFile: File?): Set<String> {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                @Suppress("DEPRECATION")
                val info = if (apkFile == null) {
                    context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
                } else {
                    context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
                }
                info?.signingInfo?.apkContentsSigners?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
            } else {
                @Suppress("DEPRECATION")
                val info = if (apkFile == null) {
                    context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
                } else {
                    context.packageManager.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
                }
                info?.signatures?.map { sha256(it.toByteArray()) }?.toSet().orEmpty()
            }
        } catch (e: Exception) {
            emptySet()
        }
    }

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }

    /**
     * True bila [assetName] adalah APK untuk flavor yang terpasang.
     * Modern: `Sboard-vX.Y.Z.apk`; legacy: `Sboard-vX.Y.Z-legacy.apk`.
     */
    private fun isMatchingApkAsset(assetName: String): Boolean {
        if (!assetName.endsWith(".apk", ignoreCase = true)) return false
        val isLegacyAsset = assetName.contains("-legacy.apk", ignoreCase = true)
        return if (BuildConfig.FLAVOR == "legacy") isLegacyAsset else !isLegacyAsset
    }

    private fun isNewerVersion(remote: String, current: String): Boolean {
        try {
            val remoteParts = remote.split(".").map { it.filter { char -> char.isDigit() }.toIntOrNull() ?: 0 }
            val currentParts = current.split(".").map { it.filter { char -> char.isDigit() }.toIntOrNull() ?: 0 }

            val maxLen = maxOf(remoteParts.size, currentParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val c = currentParts.getOrElse(i) { 0 }
                if (r > c) return true
                if (r < c) return false
            }
            return false
        } catch (e: Exception) {
            return remote != current
        }
    }
}
