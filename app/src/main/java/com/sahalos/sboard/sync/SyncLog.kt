package com.sahalos.sboard.sync

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Satu baris log sinkronisasi — hanya metadata, TIDAK PERNAH isi klip. */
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

    private val lock = Any()
    private val eventsDeque = ArrayDeque<SyncLogEvent>()

    private val _events = MutableStateFlow<List<SyncLogEvent>>(emptyList())
    val events: StateFlow<List<SyncLogEvent>> = _events.asStateFlow()

    fun log(tag: String, message: String, now: Long = System.currentTimeMillis()) {
        synchronized(lock) {
            eventsDeque.addLast(SyncLogEvent(now, tag, message))
            while (eventsDeque.size > MAX_ENTRIES) eventsDeque.removeFirst()
            _events.value = eventsDeque.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            eventsDeque.clear()
            _events.value = emptyList()
        }
    }

    fun snapshot(): List<SyncLogEvent> {
        synchronized(lock) {
            return eventsDeque.toList()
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
