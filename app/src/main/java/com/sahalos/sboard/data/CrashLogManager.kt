package com.sahalos.sboard.data

import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import com.sahalos.sboard.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.system.exitProcess

/**
 * Log crash lokal (v1.0.35): tanpa server, tanpa SDK pihak ketiga, tanpa
 * network. Kalau ada exception yang tidak tertangkap, rinciannya ditulis ke
 * berkas di penyimpanan internal lalu diteruskan ke handler bawaan supaya
 * sistem tetap mematikan proses seperti biasa. Pengguna bisa melihat,
 * membagikan, atau menghapus log dari Pengaturan.
 */
@Serializable
data class CrashEntry(
    val time: Long,
    val appVersion: String,
    val androidSdk: Int,
    val thread: String,
    val exception: String,
    val stack: String
)

object CrashLogManager {
    private const val TAG = "CrashLog"
    private const val FILE_NAME = "sboard_crash_log.json"
    private const val MAX_ENTRIES = 50

    private val installed = AtomicBoolean(false)
    private val json = Json { ignoreUnknownKeys = true }

    fun install(context: Context) {
        if (!installed.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                appendEntry(appContext, thread, throwable)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal menulis log crash: ${e.message}")
            }
            // Teruskan ke handler bawaan supaya proses tetap dimatikan seperti biasa.
            if (previous != null) {
                previous.uncaughtException(thread, throwable)
            } else {
                Process.killProcess(Process.myPid())
                exitProcess(10)
            }
        }
    }

    fun getEntries(context: Context): List<CrashEntry> {
        return try {
            val file = File(context.filesDir, FILE_NAME)
            if (!file.exists()) return emptyList()
            json.decodeFromString<List<CrashEntry>>(file.readText())
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membaca log crash: ${e.message}")
            emptyList()
        }
    }

    fun clear(context: Context) {
        try {
            File(context.filesDir, FILE_NAME).delete()
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menghapus log crash: ${e.message}")
        }
    }

    fun shareText(context: Context): String {
        val entries = getEntries(context)
        if (entries.isEmpty()) return "Belum ada crash tercatat di Sboard."
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        return buildString {
            appendLine("Log Crash Sboard v${BuildConfig.VERSION_NAME} (${entries.size} entri)")
            for (entry in entries) {
                appendLine("---")
                appendLine("Waktu: ${dateFormat.format(Date(entry.time))}")
                appendLine("Versi: ${entry.appVersion} • SDK ${entry.androidSdk} • Thread: ${entry.thread}")
                appendLine("Error: ${entry.exception}")
                append(entry.stack)
                appendLine()
            }
        }
    }

    private fun appendEntry(context: Context, thread: Thread, throwable: Throwable) {
        val root = generateSequence(throwable) { it.cause }.last()
        val entry = CrashEntry(
            time = System.currentTimeMillis(),
            appVersion = BuildConfig.VERSION_NAME,
            androidSdk = Build.VERSION.SDK_INT,
            thread = thread.name,
            exception = "${throwable.javaClass.simpleName}: ${throwable.message}",
            stack = throwable.stackTrace.take(40).joinToString("\n") { it.toString() } +
                if (root !== throwable) "\nCaused by: ${root.javaClass.simpleName}: ${root.message}" else ""
        )
        val file = File(context.filesDir, FILE_NAME)
        val existing = getEntries(context)
        val updated = (listOf(entry) + existing).take(MAX_ENTRIES)
        // Tulis atomik: berkas sementara lalu ganti nama, supaya log tidak rusak
        // kalau proses mati di tengah tulis.
        val tmp = File(context.filesDir, "$FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(updated))
        if (!tmp.renameTo(file)) {
            file.writeText(json.encodeToString(updated))
        }
    }
}
