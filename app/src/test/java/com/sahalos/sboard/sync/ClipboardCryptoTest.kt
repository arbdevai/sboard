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
}
