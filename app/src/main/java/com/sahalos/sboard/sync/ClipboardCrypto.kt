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
 *   perangkatnya (OAEP SHA-256 untuk perangkat modern; PKCS#1 v1.5 untuk
 *   perangkat legacy API < 23 — lihat [encryptRoomKeyForMember]), server
 *   tidak pernah melihat kunci plaintext.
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
     * v1.0.48: PKCS#1 v1.5 HANYA untuk perangkat legacy (API < 23).
     *
     * KOREKSI atas klaim v1.0.43 ("Keystore di API 21-22 hanya mendukung
     * OAEP-SHA1") — klaim itu SALAH, dibuktikan log J1 Ace 2026-12-02
     * ("private exponent cannot be extracted") + sumber AOSP
     * android-5.1.1_r38:
     * - `AndroidKeyStoreProvider` API 22 TIDAK mendaftarkan Cipher sama
     *   sekali (hanya KeyStore + KeyPairGenerator) — jadi
     *   `Cipher.getInstance(x, "AndroidKeyStore")` melempar
     *   NoSuchAlgorithmException di API 22; provider JANGAN dispesifikasi.
     * - Conscrypt (`AndroidOpenSSL`) API 22 hanya mendaftarkan
     *   `RSA/ECB/NoPadding` dan `RSA/ECB/PKCS1Padding` — TIDAK ADA OAEP.
     *   Maka `Cipher.getInstance(OAEP-SHA1)` tanpa provider jatuh ke
     *   BouncyCastle, yang butuh private exponent — dan Keystore menolak
     *   mengekspornya (`OpenSSLRSAPrivateKey.getPrivateExponent()` throw
     *   bila key engine-based).
     * - `OpenSSLCipherRSA` Conscrypt memakai `OpenSSLKey` dari kunci
     *   Keystore secara langsung (tanpa ekstraksi exponent) bila kuncinya
     *   `OpenSSLRSAPrivateKey` — dan `AndroidKeyStore.engineGetKey`
     *   mengembalikan persis tipe itu (via OpenSSL ENGINE "keystore").
     *   Jadi dekripsi PKCS1 tanpa provider JALAN di API 22: operasi
     *   privat diteruskan ke keystore daemon (keymaster 0.x, PKCS#1 v1.5).
     *
     * Penurunan keamanan eksplisit: PKCS#1 v1.5 lebih lemah dari OAEP
     * (Bleichenbacher) — tapi ini satu-satunya padding yang bisa dipakai
     * kunci privat Keystore di API 21-22, dan yang dibungkus hanyalah
     * kunci ruangan acak 32 byte. Perangkat modern TIDAK tersentuh (tetap
     * OAEP-SHA256).
     */
    private const val RSA_TRANSFORMATION_PKCS1 = "RSA/ECB/PKCS1Padding"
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
     * Transformasi RSA untuk MENGENKRIPSI kunci ruangan bagi satu anggota.
     * Murni pemilihan string (bisa di-unit-test): anggota legacy (API < 23)
     * → PKCS#1 v1.5; anggota modern → OAEP-SHA256.
     */
    fun rsaEncryptTransformation(isLegacyMember: Boolean): String =
        if (isLegacyMember) RSA_TRANSFORMATION_PKCS1 else RSA_TRANSFORMATION

    /**
     * Transformasi RSA untuk MENDEKRIPSI kunci ruangan di perangkat ini.
     * Murni pemilihan string (bisa di-unit-test): perangkat legacy (API < 23)
     * → PKCS#1 v1.5; perangkat modern → OAEP-SHA256.
     */
    fun rsaDecryptTransformation(isLegacyDevice: Boolean): String =
        if (isLegacyDevice) RSA_TRANSFORMATION_PKCS1 else RSA_TRANSFORMATION

    /**
     * Enkripsi kunci ruangan dengan kunci publik RSA anggota.
     * @param isLegacyMember true HANYA bila anggota adalah perangkat legacy
     * (API < 23) — dekripsinya hanya bisa PKCS#1 v1.5 (lihat KDoc
     * [RSA_TRANSFORMATION_PKCS1]). Enkripsi memakai kunci PUBLIK, jadi
     * software cipher biasa cukup; provider TIDAK dispesifikasi.
     * Default false: perangkat modern tetap OAEP-SHA256, tidak berubah.
     */
    fun encryptRoomKeyForMember(roomKey: ByteArray, memberPublicKey: PublicKey, isLegacyMember: Boolean = false): String {
        val cipher = Cipher.getInstance(rsaEncryptTransformation(isLegacyMember))
        cipher.init(Cipher.ENCRYPT_MODE, memberPublicKey)
        return encodeBase64(cipher.doFinal(roomKey))
    }

    /**
     * Dekripsi kunci ruangan dengan kunci privat RSA perangkat ini.
     * @param isLegacyDevice true HANYA di perangkat legacy (API < 23) —
     * dekripsi memakai PKCS#1 v1.5 (lihat KDoc [RSA_TRANSFORMATION_PKCS1]).
     * Provider SENGAJA tidak dispesifikasi: di API 21-22 panggilan ini
     * harus jatuh ke Conscrypt (`AndroidOpenSSL`), yang meneruskan operasi
     * privat ke Keystore via OpenSSL ENGINE tanpa mengekstrak exponent;
     * memaksa provider "AndroidKeyStore" justru melempar
     * NoSuchAlgorithmException karena provider itu tidak mendaftarkan
     * Cipher di API 22. Default false (modern, OAEP-SHA256).
     */
    fun decryptRoomKey(encryptedB64: String, devicePrivateKey: PrivateKey, isLegacyDevice: Boolean = false): ByteArray {
        val cipher = Cipher.getInstance(rsaDecryptTransformation(isLegacyDevice))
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
