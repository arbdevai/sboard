package com.sahalos.sboard.sync

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Enkripsi end-to-end untuk clipboard sync (v1.0.38).
 *
 * - Isi clip: AES-256-GCM, kunci ruangan 256-bit, IV acak 12 byte per clip.
 *   Server hanya melihat ciphertext + IV (base64), tidak pernah plaintext.
 * - Kunci ruangan: dibagikan ke anggota terenkripsi kunci publik RSA
 *   perangkatnya (OAEP SHA-256; OAEP SHA-1 untuk perangkat legacy API < 23
 *   — Keystore di API 21-22 hanya mendukung OAEP-SHA1, lihat
 *   [encryptRoomKeyForMember]), server tidak pernah melihat kunci plaintext.
 *
 * Kelas ini murni JCE + Base64 tulisan sendiri (tanpa API Android) supaya
 * bisa di-unit-test di JVM biasa. Base64 sengaja TIDAK pakai
 * `java.util.Base64` (baru ada API 26 — di API 21-22 class-nya tidak ada,
 * [ClipboardCrypto] gagal load) dan bukan `android.util.Base64` (tidak ada
 * di JVM, unit test pecah). Implementasi di bawah byte-identik dengan
 * `java.util.Base64.getEncoder()` standar (alfabet + padding '=', tanpa
 * line wrap) supaya data lama yang sudah tersimpan tetap terbaca.
 */
object ClipboardCrypto {

    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val RSA_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    /**
     * v1.0.43 Bag.3: OAEP-SHA1 HANYA untuk perangkat legacy (API < 23).
     * Keystore di API 21-22 hanya mendukung OAEP dengan SHA-1; OAEP-SHA256
     * baru ada API 23. Penurunan keamanan eksplisit: SHA-1 di OAEP masih
     * dianggap aman untuk enkripsi RSA (bukan signature), dan ini satu-satunya
     * jalan supaya sync jalan di API 21-22 tanpa menyimpan kunci privat di
     * luar Keystore. Perangkat modern TIDAK tersentuh (tetap SHA-256).
     */
    private const val RSA_TRANSFORMATION_SHA1 = "RSA/ECB/OAEPWithSHA-1AndMGF1Padding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val ROOM_KEY_BYTES = 32

    data class EncryptedClip(val cipherB64: String, val ivB64: String)

    // ---- Base64 standar (RFC 4648), murni Kotlin — tanpa java.util.Base64 ----

    private val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray()
    private val B64_DECODE_TABLE = IntArray(128) { -1 }.also { table ->
        for (i in B64_ALPHABET.indices) table[B64_ALPHABET[i].code] = i
    }

    fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i + 3 <= bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = bytes[i + 1].toInt() and 0xFF
            val b2 = bytes[i + 2].toInt() and 0xFF
            out.append(B64_ALPHABET[b0 ushr 2])
            out.append(B64_ALPHABET[(b0 and 0x03 shl 4) or (b1 ushr 4)])
            out.append(B64_ALPHABET[(b1 and 0x0F shl 2) or (b2 ushr 6)])
            out.append(B64_ALPHABET[b2 and 0x3F])
            i += 3
        }
        when (bytes.size - i) {
            1 -> {
                val b0 = bytes[i].toInt() and 0xFF
                out.append(B64_ALPHABET[b0 ushr 2])
                out.append(B64_ALPHABET[b0 and 0x03 shl 4])
                out.append("==")
            }
            2 -> {
                val b0 = bytes[i].toInt() and 0xFF
                val b1 = bytes[i + 1].toInt() and 0xFF
                out.append(B64_ALPHABET[b0 ushr 2])
                out.append(B64_ALPHABET[(b0 and 0x03 shl 4) or (b1 ushr 4)])
                out.append(B64_ALPHABET[b1 and 0x0F shl 2])
                out.append('=')
            }
        }
        return out.toString()
    }

    fun decodeBase64(text: String): ByteArray {
        require(text.length % 4 == 0) { "Panjang Base64 bukan kelipatan 4: ${text.length}" }
        val pad = when {
            text.endsWith("==") -> 2
            text.endsWith("=") -> 1
            else -> 0
        }
        val out = ByteArray(text.length / 4 * 3 - pad)
        var o = 0
        var i = 0
        while (i < text.length) {
            val c0 = decodeBase64Char(text[i])
            val c1 = decodeBase64Char(text[i + 1])
            val c2 = if (text[i + 2] == '=') 0 else decodeBase64Char(text[i + 2])
            val c3 = if (text[i + 3] == '=') 0 else decodeBase64Char(text[i + 3])
            out[o++] = ((c0 shl 2) or (c1 ushr 4)).toByte()
            if (o < out.size) out[o++] = (((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte()
            if (o < out.size) out[o++] = (((c2 and 0x03) shl 6) or c3).toByte()
            i += 4
        }
        return out
    }

    private fun decodeBase64Char(c: Char): Int {
        val v = if (c.code < 128) B64_DECODE_TABLE[c.code] else -1
        require(v >= 0) { "Karakter Base64 tidak valid: $c" }
        return v
    }

    /** Kunci ruangan baru: 32 byte acak (AES-256). */
    fun generateRoomKey(): ByteArray {
        val key = ByteArray(ROOM_KEY_BYTES)
        SecureRandom().nextBytes(key)
        return key
    }

    /** Enkripsi teks clip dengan kunci ruangan. IV baru tiap clip. */
    fun encryptClip(plainText: String, roomKey: ByteArray): EncryptedClip {
        val iv = ByteArray(GCM_IV_BYTES)
        SecureRandom().nextBytes(iv)
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(roomKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        return EncryptedClip(
            cipherB64 = encodeBase64(cipherBytes),
            ivB64 = encodeBase64(iv)
        )
    }

    /**
     * Dekripsi clip. Melempar [AEADBadTagException] kalau ciphertext/IV
     * diubah (tamper) atau kunci salah — pemanggil wajib menangkap dan
     * membuang clip itu tanpa crash.
     */
    fun decryptClip(encrypted: EncryptedClip, roomKey: ByteArray): String {
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(roomKey, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, decodeBase64(encrypted.ivB64))
        )
        val plainBytes = cipher.doFinal(decodeBase64(encrypted.cipherB64))
        return plainBytes.toString(Charsets.UTF_8)
    }

    /**
     * Enkripsi kunci ruangan dengan kunci publik RSA anggota.
     * @param useSha1 true HANYA bila anggota adalah perangkat legacy
     * (API < 23) — Keystore-nya tidak bisa dekripsi OAEP-SHA256.
     * Default false: perangkat modern tetap OAEP-SHA256, tidak berubah.
     */
    fun encryptRoomKeyForMember(roomKey: ByteArray, memberPublicKey: PublicKey, useSha1: Boolean = false): String {
        val cipher = Cipher.getInstance(if (useSha1) RSA_TRANSFORMATION_SHA1 else RSA_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, memberPublicKey)
        return encodeBase64(cipher.doFinal(roomKey))
    }

    /**
     * Dekripsi kunci ruangan dengan kunci privat RSA perangkat ini.
     * @param useSha1 true HANYA di perangkat legacy (API < 23) — kunci
     * privat Keystore-nya hanya bisa OAEP-SHA1. Default false.
     */
    fun decryptRoomKey(encryptedB64: String, devicePrivateKey: PrivateKey, useSha1: Boolean = false): ByteArray {
        val cipher = Cipher.getInstance(if (useSha1) RSA_TRANSFORMATION_SHA1 else RSA_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, devicePrivateKey)
        return cipher.doFinal(decodeBase64(encryptedB64))
    }

    /** Pasangan kunci RSA 2048-bit efemeral (untuk unit test). */
    fun generateRsaKeyPair(): KeyPair {
        val generator = KeyPairGenerator.getInstance("RSA")
        generator.initialize(2048, SecureRandom())
        return generator.generateKeyPair()
    }
}
