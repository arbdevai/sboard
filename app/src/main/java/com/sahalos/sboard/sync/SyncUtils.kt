package com.sahalos.sboard.sync

import java.security.SecureRandom

/**
 * Konstanta dan helper murni untuk sinkronisasi clipboard (v1.0.38).
 * Semua fungsi di sini bebas Android framework supaya bisa di-unit-test
 * di JVM biasa.
 */
object SyncUtils {

    /** Clip teks terbesar yang dikirim ke cloud (PRD awal 10 KB, dinaikkan ke ~100 KB). */
    const val MAX_CLIP_BYTES: Int = 100 * 1024

    /** Umur clip di cloud: 1 jam, lalu dihapus client saat sync. */
    const val CLIP_TTL_MS: Long = 3_600_000L

    /** Umur kode invite: 24 jam, sekali pakai. */
    const val INVITE_TTL_MS: Long = 24 * 3_600_000L

    /** Panjang kode invite (8 karakter, tanpa huruf/angka yang ambigu). */
    const val INVITE_CODE_LENGTH: Int = 8

    /** Alfabet kode invite: tanpa 0/O, 1/I/L supaya tidak salah baca. */
    const val INVITE_CODE_ALPHABET: String = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** Prefix id ruang pribadi: satu akun = satu ruang pribadi. */
    const val PERSONAL_ROOM_PREFIX: String = "personal_"

    /** Nama ruang pribadi yang dibuat otomatis saat pertama masuk. */
    const val PERSONAL_ROOM_NAME: String = "Ruang Utama"

    /** Batas riwayat sync yang di-download saat pertama kali (PRD §5). */
    const val SYNC_HISTORY_LIMIT: Long = 50

    fun personalRoomId(uid: String): String = PERSONAL_ROOM_PREFIX + uid

    /** Kode invite acak 8 karakter dari alfabet yang tidak ambigu. */
    fun generateInviteCode(random: SecureRandom = SecureRandom()): String {
        val alphabet = INVITE_CODE_ALPHABET
        val builder = StringBuilder(INVITE_CODE_LENGTH)
        repeat(INVITE_CODE_LENGTH) {
            builder.append(alphabet[random.nextInt(alphabet.length)])
        }
        return builder.toString()
    }

    /** Invite bisa dipakai kalau belum dipakai dan belum kedaluwarsa. */
    fun isInviteUsable(expiresAt: Long, used: Boolean, now: Long = System.currentTimeMillis()): Boolean {
        return !used && now < expiresAt
    }

    /** Clip sudah kedaluwarsa (lebih tua dari 1 jam). */
    fun isClipExpired(timestamp: Long, now: Long = System.currentTimeMillis()): Boolean {
        return now - timestamp > CLIP_TTL_MS
    }
}
