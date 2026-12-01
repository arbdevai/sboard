package com.sahalos.sboard.sync

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.util.Base64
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
 *   perangkatnya (OAEP SHA-256), server tidak pernah melihat kunci plaintext.
 *
 * Kelas ini murni JCE + java.util.Base64 (tanpa API Android) supaya bisa
 * di-unit-test di JVM biasa. Penyimpanan kunci (Android Keystore) ada di
 * [SyncKeyStore], bukan di sini.
 */
object ClipboardCrypto {

    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val RSA_TRANSFORMATION = "RSA/ECB/OAEPWithSHA-256AndMGF1Padding"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12
    private const val ROOM_KEY_BYTES = 32

    data class EncryptedClip(val cipherB64: String, val ivB64: String)

    private val b64Encoder: Base64.Encoder = Base64.getEncoder()
    private val b64Decoder: Base64.Decoder = Base64.getDecoder()

    fun encodeBase64(bytes: ByteArray): String = b64Encoder.encodeToString(bytes)

    fun decodeBase64(text: String): ByteArray = b64Decoder.decode(text)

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

    /** Enkripsi kunci ruangan dengan kunci publik RSA anggota. */
    fun encryptRoomKeyForMember(roomKey: ByteArray, memberPublicKey: PublicKey): String {
        val cipher = Cipher.getInstance(RSA_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, memberPublicKey)
        return encodeBase64(cipher.doFinal(roomKey))
    }

    /** Dekripsi kunci ruangan dengan kunci privat RSA perangkat ini. */
    fun decryptRoomKey(encryptedB64: String, devicePrivateKey: PrivateKey): ByteArray {
        val cipher = Cipher.getInstance(RSA_TRANSFORMATION)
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
