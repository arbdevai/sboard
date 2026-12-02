package com.sahalos.sboard.sync

import javax.crypto.AEADBadTagException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardCryptoTest {

    @Test
    fun encryptDecrypt_roundTrip() {
        val key = ClipboardCrypto.generateRoomKey()
        val plain = "Halo, ini klip rahasia 123! @#\$%^&*"
        val encrypted = ClipboardCrypto.encryptClip(plain, key)
        assertEquals(plain, ClipboardCrypto.decryptClip(encrypted, key))
    }

    @Test
    fun encrypt_producesDifferentCiphertextEachTime() {
        val key = ClipboardCrypto.generateRoomKey()
        val first = ClipboardCrypto.encryptClip("teks yang sama", key)
        val second = ClipboardCrypto.encryptClip("teks yang sama", key)
        assertNotEquals(first.cipherB64, second.cipherB64)
        assertNotEquals(first.ivB64, second.ivB64)
    }

    @Test
    fun decrypt_withWrongKey_fails() {
        val key = ClipboardCrypto.generateRoomKey()
        val otherKey = ClipboardCrypto.generateRoomKey()
        val encrypted = ClipboardCrypto.encryptClip("teks rahasia", key)
        assertThrows(AEADBadTagException::class.java) {
            ClipboardCrypto.decryptClip(encrypted, otherKey)
        }
    }

    @Test
    fun decrypt_tamperedCiphertext_fails() {
        val key = ClipboardCrypto.generateRoomKey()
        val encrypted = ClipboardCrypto.encryptClip("teks rahasia", key)
        val cipherBytes = ClipboardCrypto.decodeBase64(encrypted.cipherB64)
        cipherBytes[0] = (cipherBytes[0].toInt() xor 0x01).toByte()
        val tampered = ClipboardCrypto.EncryptedClip(
            ClipboardCrypto.encodeBase64(cipherBytes),
            encrypted.ivB64
        )
        assertThrows(AEADBadTagException::class.java) {
            ClipboardCrypto.decryptClip(tampered, key)
        }
    }

    @Test
    fun decrypt_tamperedIv_fails() {
        val key = ClipboardCrypto.generateRoomKey()
        val encrypted = ClipboardCrypto.encryptClip("teks rahasia", key)
        val ivBytes = ClipboardCrypto.decodeBase64(encrypted.ivB64)
        ivBytes[0] = (ivBytes[0].toInt() xor 0x01).toByte()
        val tampered = ClipboardCrypto.EncryptedClip(
            encrypted.cipherB64,
            ClipboardCrypto.encodeBase64(ivBytes)
        )
        assertThrows(Exception::class.java) {
            ClipboardCrypto.decryptClip(tampered, key)
        }
    }

    @Test
    fun roomKey_sharedViaRsa_roundTrip() {
        val roomKey = ClipboardCrypto.generateRoomKey()
        val memberKeys = ClipboardCrypto.generateRsaKeyPair()
        val encrypted = ClipboardCrypto.encryptRoomKeyForMember(roomKey, memberKeys.public)
        val decrypted = ClipboardCrypto.decryptRoomKey(encrypted, memberKeys.private)
        assertTrue(roomKey.contentEquals(decrypted))
    }

    @Test
    fun roomKey_decryptedWithWrongPrivateKey_fails() {
        val roomKey = ClipboardCrypto.generateRoomKey()
        val memberKeys = ClipboardCrypto.generateRsaKeyPair()
        val otherKeys = ClipboardCrypto.generateRsaKeyPair()
        val encrypted = ClipboardCrypto.encryptRoomKeyForMember(roomKey, memberKeys.public)
        assertThrows(Exception::class.java) {
            ClipboardCrypto.decryptRoomKey(encrypted, otherKeys.private)
        }
    }

    @Test
    fun emptyText_roundTrip() {
        val key = ClipboardCrypto.generateRoomKey()
        val encrypted = ClipboardCrypto.encryptClip("", key)
        assertEquals("", ClipboardCrypto.decryptClip(encrypted, key))
    }

    @Test
    fun longText_roundTrip() {
        val key = ClipboardCrypto.generateRoomKey()
        val plain = "a".repeat(100 * 1024)
        val encrypted = ClipboardCrypto.encryptClip(plain, key)
        assertEquals(plain, ClipboardCrypto.decryptClip(encrypted, key))
    }

    // v1.0.43 Bag.3: Base64 murni Kotlin (pengganti java.util.Base64 yang
    // baru ada API 26) — vektor RFC 4648 + bandingkan dengan
    // java.util.Base64 (test jalan di JVM, jadi boleh memakainya sebagai
    // pembanding) + round-trip acak.
    @Test
    fun base64_rfc4648Vectors() {
        assertEquals("", ClipboardCrypto.encodeBase64(byteArrayOf()))
        assertEquals("Zg==", ClipboardCrypto.encodeBase64("f".toByteArray(Charsets.UTF_8)))
        assertEquals("Zm8=", ClipboardCrypto.encodeBase64("fo".toByteArray(Charsets.UTF_8)))
        assertEquals("Zm9v", ClipboardCrypto.encodeBase64("foo".toByteArray(Charsets.UTF_8)))
        assertEquals("Zm9vYg==", ClipboardCrypto.encodeBase64("foob".toByteArray(Charsets.UTF_8)))
        assertEquals("Zm9vYmE=", ClipboardCrypto.encodeBase64("fooba".toByteArray(Charsets.UTF_8)))
        assertEquals("Zm9vYmFy", ClipboardCrypto.encodeBase64("foobar".toByteArray(Charsets.UTF_8)))
        assertEquals("foob", ClipboardCrypto.decodeBase64("Zm9vYg==").toString(Charsets.UTF_8))
        assertEquals("foobar", ClipboardCrypto.decodeBase64("Zm9vYmFy").toString(Charsets.UTF_8))
    }

    @Test
    fun base64_matchesJavaUtilBase64() {
        val javaEncoder = java.util.Base64.getEncoder()
        val javaDecoder = java.util.Base64.getDecoder()
        val random = java.security.SecureRandom()
        for (len in listOf(0, 1, 2, 3, 4, 5, 31, 32, 33, 64, 100, 256)) {
            val bytes = ByteArray(len).also { random.nextBytes(it) }
            val encoded = ClipboardCrypto.encodeBase64(bytes)
            assertEquals(javaEncoder.encodeToString(bytes), encoded)
            assertTrue(javaDecoder.decode(encoded).contentEquals(bytes))
            assertTrue(ClipboardCrypto.decodeBase64(encoded).contentEquals(bytes))
            // Decode hasil Java harus sama dengan decode kita (data lama).
            assertTrue(ClipboardCrypto.decodeBase64(javaEncoder.encodeToString(bytes)).contentEquals(bytes))
        }
    }

    @Test
    fun base64_invalidInput_throws() {
        assertThrows(IllegalArgumentException::class.java) {
            ClipboardCrypto.decodeBase64("abc")
        }
        assertThrows(IllegalArgumentException::class.java) {
            ClipboardCrypto.decodeBase64("Zm!v")
        }
    }

    // v1.0.48: PKCS#1 v1.5 (legacy API < 23) — round-trip + dekripsi
    // dengan padding yang salah harus gagal. Catatan jujur: tes ini jalan
    // di JVM dengan keypair software (SunJCE) — perilaku Keystore di
    // perangkat (Conscrypt + OpenSSL ENGINE) tidak bisa diuji di sini;
    // yang ditangkap adalah pemilihan transformasi + round-trip PKCS1.
    @Test
    fun rsaTransformation_legacy_isPkcs1_modern_isOaepSha256() {
        assertEquals("RSA/ECB/PKCS1Padding", ClipboardCrypto.rsaEncryptTransformation(true))
        assertEquals("RSA/ECB/OAEPWithSHA-256AndMGF1Padding", ClipboardCrypto.rsaEncryptTransformation(false))
        assertEquals("RSA/ECB/PKCS1Padding", ClipboardCrypto.rsaDecryptTransformation(true))
        assertEquals("RSA/ECB/OAEPWithSHA-256AndMGF1Padding", ClipboardCrypto.rsaDecryptTransformation(false))
    }

    @Test
    fun roomKey_sharedViaRsaPkcs1_roundTrip() {
        val roomKey = ClipboardCrypto.generateRoomKey()
        val memberKeys = ClipboardCrypto.generateRsaKeyPair()
        val encrypted = ClipboardCrypto.encryptRoomKeyForMember(roomKey, memberKeys.public, isLegacyMember = true)
        val decrypted = ClipboardCrypto.decryptRoomKey(encrypted, memberKeys.private, isLegacyDevice = true)
        assertTrue(roomKey.contentEquals(decrypted))
    }

    @Test
    fun roomKey_pkcs1Encrypted_oaepDecrypted_fails() {
        val roomKey = ClipboardCrypto.generateRoomKey()
        val memberKeys = ClipboardCrypto.generateRsaKeyPair()
        val encrypted = ClipboardCrypto.encryptRoomKeyForMember(roomKey, memberKeys.public, isLegacyMember = true)
        assertThrows(Exception::class.java) {
            ClipboardCrypto.decryptRoomKey(encrypted, memberKeys.private, isLegacyDevice = false)
        }
    }

    @Test
    fun roomKey_oaepEncrypted_pkcs1Decrypted_fails() {
        val roomKey = ClipboardCrypto.generateRoomKey()
        val memberKeys = ClipboardCrypto.generateRsaKeyPair()
        val encrypted = ClipboardCrypto.encryptRoomKeyForMember(roomKey, memberKeys.public, isLegacyMember = false)
        assertThrows(Exception::class.java) {
            ClipboardCrypto.decryptRoomKey(encrypted, memberKeys.private, isLegacyDevice = true)
        }
    }
}
