package com.sahalos.sboard.sync

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SyncLogTest {

    @Before
    fun clearLog() {
        SyncLog.clear()
    }

    @Test
    fun log_appendsInOrder() {
        SyncLog.log("Masuk", "Memulai sign-in Google...", 1_000L)
        SyncLog.log("Masuk", "Masuk berhasil.", 2_000L)
        val events = SyncLog.snapshot()
        assertEquals(2, events.size)
        assertEquals("Masuk", events[0].tag)
        assertEquals("Memulai sign-in Google...", events[0].message)
        assertEquals(1_000L, events[0].timestamp)
        assertEquals("Masuk berhasil.", events[1].message)
    }

    @Test
    fun log_capsAt200Entries() {
        repeat(205) { index ->
            SyncLog.log("Tes", "event $index", 1_000L + index)
        }
        val events = SyncLog.snapshot()
        assertEquals(SyncLog.MAX_ENTRIES, events.size)
        // Entri tertua dibuang: yang pertama tersisa adalah event ke-5.
        assertEquals("event 5", events.first().message)
        assertEquals("event 204", events.last().message)
    }

    @Test
    fun clear_emptiesLog() {
        SyncLog.log("Masuk", "tes", 1_000L)
        assertEquals(1, SyncLog.snapshot().size)
        SyncLog.clear()
        assertTrue(SyncLog.snapshot().isEmpty())
    }

    @Test
    fun shareText_containsHeaderAndTimestampedLines() {
        SyncLog.log("Masuk", "Masuk berhasil.", 1_700_000_000_000L)
        SyncLog.log("Kirim", "Klip 12 B terkirim ke cloud.", 1_700_000_001_000L)
        val text = SyncLog.shareText(1_700_000_002_000L)
        assertTrue(text.startsWith("Log Sinkronisasi Sboard"))
        assertTrue(text.contains("Masuk: Masuk berhasil."))
        assertTrue(text.contains("Kirim: Klip 12 B terkirim ke cloud."))
        // Format tiap baris: [HH:mm:ss] TAG: pesan.
        assertTrue(text.contains("["))
        assertTrue(text.contains("]"))
    }

    @Test
    fun formatTime_zeroReturnsDash() {
        assertEquals("-", SyncLog.formatTime(0L))
        assertEquals("-", SyncLog.formatTime(-5L))
    }

    // v1.0.40 bag. 3: log dipersist ke file supaya riwayat tidak hilang
    // saat proses restart (dulu hanya di memori).
    @Test
    fun persistence_roundTripThroughFile() {
        val dir = Files.createTempDirectory("synclog-test").toFile()
        try {
            SyncLog.init(dir)
            SyncLog.log("Masuk", "Memulai sign-in Google...", 1_000L)
            SyncLog.log("Masuk", "Masuk berhasil.", 2_000L)
            // Simulasi restart proses: init ulang memuat dari file.
            SyncLog.init(dir)
            val events = SyncLog.snapshot()
            assertEquals(2, events.size)
            assertEquals("Memulai sign-in Google...", events[0].message)
            assertEquals("Masuk berhasil.", events[1].message)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun persistence_clearDeletesFile() {
        val dir = Files.createTempDirectory("synclog-test").toFile()
        try {
            SyncLog.init(dir)
            SyncLog.log("Tes", "event", 1_000L)
            assertTrue(File(dir, "sboard_sync_log.jsonl").exists())
            SyncLog.clear()
            assertFalse(File(dir, "sboard_sync_log.jsonl").exists())
            assertTrue(SyncLog.snapshot().isEmpty())
        } finally {
            dir.deleteRecursively()
        }
    }
}
