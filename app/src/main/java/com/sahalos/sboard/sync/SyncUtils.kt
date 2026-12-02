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
    const val SYNC_HISTORY_LIMIT: Int = 50

    fun personalRoomId(uid: String): String = PERSONAL_ROOM_PREFIX + uid

    /** Apakah roomId adalah ruang pribadi milik uid ini. */
    fun isPersonalRoom(roomId: String, uid: String): Boolean = roomId == personalRoomId(uid)

    /**
     * Apakah ruang pribadi perlu di-repair dari kunci lokal (v1.0.47).
     * Repair hanya bila mapping server SUDAH DIKETAHUI tidak ada
     * (mappingExists == false). Bila mapping ada (true) atau belum diketahui
     * (null — mis. server sesaat tak terjangkau), jangan repair: aktivasi
     * lokal tetap jalan dan repair dicoba lagi di kesempatan berikut.
     */
    fun shouldRepairPersonalRoom(localKeyExists: Boolean, mappingExists: Boolean?): Boolean =
        localKeyExists && mappingExists == false

    /**
     * Kode error RTDB untuk PERMISSION_DENIED (DatabaseError.PERMISSION_DENIED).
     * Ditulis sebagai literal supaya file ini tetap bebas dependensi SDK Firebase
     * dan bisa di-unit-test di JVM biasa; kesamaannya dengan konstanta SDK
     * dibuktikan oleh tes.
     */
    const val RTDB_PERMISSION_DENIED_CODE: Int = -3

    /**
     * Apakah kode error RTDB adalah PERMISSION_DENIED.
     * Dipakai di rantai pembuatan room (v1.0.47): langkah owner dilanjutkan
     * walau ditolak PERMISSION_DENIED (owner mungkin sudah ada milik sendiri
     * sementara Rules live belum diperbarui). Satu-satunya cara mendeteksi
     * dengan pasti adalah kode error dari DatabaseError (API callback
     * setValue mengembalikannya; API Task hanya memberi DatabaseException
     * yang pesannya tidak membawa kode — DatabaseError.fromException selalu
     * mengembalikan USER_CODE_EXCEPTION, diverifikasi dari sumber SDK
     * firebase-android-sdk).
     */
    fun isPermissionDeniedCode(code: Int): Boolean = code == RTDB_PERMISSION_DENIED_CODE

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

    /** Nilai android.app.Activity.RESULT_OK / RESULT_CANCELED — ditulis
     * eksplisit supaya fungsi di bawah tetap bebas framework Android dan
     * bisa di-unit-test di JVM biasa. */
    const val ACTIVITY_RESULT_OK: Int = -1
    const val ACTIVITY_RESULT_CANCELED: Int = 0

    /**
     * Keputusan dari hasil activity sign-in (v1.0.40 bag. 2) — fungsi murni.
     * Aturan: kalau Intent hasil ADA, datanya SELALU diproses (error asli
     * ApiException ada di Intent, apa pun resultCode-nya — Play Services
     * sering finish dengan CANCELED saat gagal di tengah jalan). Hanya
     * kalau Intent TIDAK ADA dan resultCode CANCELED, baru disimpulkan
     * user membatalkan. Dulu CANCELED langsung dianggap "dibatalkan"
     * tanpa membaca Intent (laporan user 2026-12-01 16:55 WIB).
     */
    enum class SignInResultAction { PROCESS_DATA, USER_CANCELLED, FAILED }

    fun resolveSignInAction(resultCode: Int, hasData: Boolean): SignInResultAction {
        if (hasData) return SignInResultAction.PROCESS_DATA
        return if (resultCode == ACTIVITY_RESULT_CANCELED) SignInResultAction.USER_CANCELLED
        else SignInResultAction.FAILED
    }

    /**
     * Pesan sign-in Google yang bisa dibaca user dari kode status ApiException
     * (v1.0.39 — sebelumnya pesan mentah ditelan / hanya muncul sebagai satu
     * baris status). Kode: 10 = konfigurasi (SHA-1 / OAuth client),
     * 12500 = sign-in gagal, 12501 = dibatalkan user, 12502 = sedang berjalan,
     * 7 = tidak ada koneksi, 8 = Play Services bermasalah.
     */
    fun signInErrorMessage(statusCode: Int, detail: String?): String {
        return when (statusCode) {
            10 -> "Sign-in Google gagal (kode 10): konfigurasi tidak cocok. " +
                "Periksa SHA-1 dan OAuth client di Firebase."
            12501 -> "Sign-in dibatalkan."
            12500 -> "Google Sign-In gagal (kode 12500). Coba lagi."
            12502 -> "Sign-in sedang berjalan. Tunggu sebentar lalu coba lagi."
            7 -> "Tidak ada koneksi internet (kode 7)."
            8 -> "Layanan Google Play bermasalah (kode 8). Coba lagi."
            15 -> "Sign-in kehabisan waktu (kode 15). Coba lagi."
            else -> if (detail.isNullOrBlank()) {
                "Sign-in gagal (kode $statusCode)."
            } else {
                "Sign-in gagal: $detail (kode $statusCode)."
            }
        }
    }
}
