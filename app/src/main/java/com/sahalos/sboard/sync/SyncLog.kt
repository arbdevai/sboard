package com.sahalos.sboard.sync

import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Satu baris log sinkronisasi — hanya metadata, TIDAK PERNAH isi klip. */
@Serializable
data class SyncLogEvent(
    val timestamp: Long,
    val tag: String,
    val message: String
)

/**
 * Log sinkronisasi di aplikasi (v1.0.39).
 *
 * Pengganti satu baris status yang mudah terlewat: semua event penting
 * (sign-in, room, invite, kirim/terima klip, error) tercatat dengan
 * timestamp di ring buffer memori (maks 200 entri) supaya user bisa
 * melihatnya di Pengaturan tanpa adb. Isi klip TIDAK PERNAH dicatat —
 * hanya metadata (arah, ukuran byte, hasil).
 */
object SyncLog {

    const val MAX_ENTRIES: Int = 200

    /** Berkas persistensi (satu JSON per baris) — supaya log tidak hilang saat proses restart. */
    private const val FILE_NAME = "sboard_sync_log.jsonl"

    private val lock = Any()
    private val eventsDeque = ArrayDeque<SyncLogEvent>()
    private var persistFile: File? = null
    private val json = Json { ignoreUnknownKeys = true }

    private val _events = MutableStateFlow<List<SyncLogEvent>>(emptyList())
    val events: StateFlow<List<SyncLogEvent>> = _events.asStateFlow()

    /**
     * Aktifkan persistensi ke berkas (v1.0.40 bag. 3). Dipanggil sekali dari
     * SboardApplication.onCreate. Memuat ulang entri yang tersimpan supaya
     * riwayat tetap ada setelah restart. Tanpa init, log hanya di memori.
     */
    fun init(filesDir: File) {
        synchronized(lock) {
            persistFile = File(filesDir, FILE_NAME)
            eventsDeque.clear()
            loadFromFileLocked()
            _events.value = eventsDeque.toList()
        }
    }

    fun log(tag: String, message: String, now: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            eventsDeque.addLast(SyncLogEvent(now, tag, message))
            var trimmed = false
            while (eventsDeque.size > MAX_ENTRIES) {
                eventsDeque.removeFirst()
                trimmed = true
            }
            _events.value = eventsDeque.toList()
            // Persistensi best-effort: log tidak boleh mematikan aplikasi.
            persistFile?.let { file ->
                try {
                    if (trimmed) rewriteFileLocked(file)
                    else file.appendText(encode(eventsDeque.last()) + "\n")
                } catch (_: Exception) {
                    // Abaikan — log di memori tetap jalan.
                }
            }
        }
    }

    fun clear() {
        synchronized(lock) {
            eventsDeque.clear()
            _events.value = emptyList()
            persistFile?.let { file ->
                try {
                    if (file.exists()) file.delete()
                } catch (_: Exception) {
                    // Abaikan.
                }
            }
        }
    }

    fun snapshot(): List<SyncLogEvent> {
        synchronized(lock) {
            return eventsDeque.toList()
        }
    }

    private fun encode(event: SyncLogEvent): String = json.encodeToString(event)

    private fun decode(line: String): SyncLogEvent? =
        runCatching { json.decodeFromString<SyncLogEvent>(line) }.getOrNull()

    private fun loadFromFileLocked() {
        val file = persistFile ?: return
        if (!file.exists()) return
        try {
            file.readLines().forEach { line ->
                decode(line)?.let { eventsDeque.addLast(it) }
            }
            while (eventsDeque.size > MAX_ENTRIES) eventsDeque.removeFirst()
        } catch (_: Exception) {
            // Berkas rusak — mulai dari log kosong.
            eventsDeque.clear()
        }
    }

    private fun rewriteFileLocked(file: File) {
        try {
            val text = eventsDeque.joinToString("\n") { encode(it) }
            file.writeText(if (text.isEmpty()) "" else text + "\n")
        } catch (_: Exception) {
            // Abaikan.
        }
    }

    /** Teks log untuk disalin/dibagikan (format: [HH:mm:ss] TAG: pesan). */
    fun shareText(now: Long = System.currentTimeMillis()): String {
        val lines = snapshot().map { event ->
            "[${formatTime(event.timestamp)}] ${event.tag}: ${event.message}"
        }
        val header = "Log Sinkronisasi Sboard — ${formatDate(now)}"
        return (listOf(header) + lines).joinToString("\n")
    }

    fun formatTime(timestamp: Long): String {
        if (timestamp <= 0L) return "-"
        return SimpleDateFormat("HH:mm:ss", Locale("id", "ID")).format(Date(timestamp))
    }

    private fun formatDate(timestamp: Long): String {
        return SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID")).format(Date(timestamp))
    }
}
