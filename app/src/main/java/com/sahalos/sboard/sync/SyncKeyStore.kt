package com.sahalos.sboard.sync

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Penyimpanan kunci sinkronisasi di Android Keystore + SharedPreferences (v1.0.38).
 *
 * - Kunci privat RSA perangkat (`sboard_sync_rsa`): tidak pernah keluar dari
 *   Keystore. Kunci publiknya dibagikan lewat join request supaya owner bisa
 *   mengirimi perangkat ini kunci ruangan terenkripsi.
 * - Kunci master AES (`sboard_sync_master`): mengenkripsi kunci-kunci ruangan
 *   yang disimpan di SharedPreferences (envelope encryption) — kunci ruangan
 *   harus bisa diekspor (untuk dikirim ke anggota baru), jadi tidak disimpan
 *   langsung sebagai kunci Keystore.
 *
 * Semua kegagalan Keystore mengembalikan null/false dan dicatat di log,
 * tidak pernah melempar ke pemanggil (sync boleh mati, aplikasi tidak).
 */
class SyncKeyStore(context: Context) {

    companion object {
        private const val TAG = "SyncKeyStore"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val MASTER_KEY_ALIAS = "sboard_sync_master"
        private const val RSA_KEY_ALIAS = "sboard_sync_rsa"
        private const val PREFS_NAME = "sboard_sync_keys"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
    }

    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun loadKeyStore(): KeyStore? {
        return try {
            KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        } catch (e: Exception) {
            Log.e(TAG, "KeyStore tidak bisa dibuka: ${e.message}")
            null
        }
    }

    // ---- Kunci master AES (envelope) ----

    private fun getOrCreateMasterKey(): SecretKey? {
        return try {
            val keyStore = loadKeyStore() ?: return null
            if (keyStore.containsAlias(MASTER_KEY_ALIAS)) {
                return keyStore.getKey(MASTER_KEY_ALIAS, null) as? SecretKey
            }
            val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            generator.init(
                KeyGenParameterSpec.Builder(
                    MASTER_KEY_ALIAS,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                )
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setRandomizedEncryptionRequired(true)
                    .build()
            )
            generator.generateKey()
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuat kunci master: ${e.message}")
            null
        }
    }

    // ---- Pasangan kunci RSA perangkat ----

    /** Pasangan kunci RSA perangkat; dibuat sekali, dipakai selamanya. */
    fun getOrCreateDeviceKeyPair(): java.security.KeyPair? {
        return try {
            val keyStore = loadKeyStore() ?: return null
            if (!keyStore.containsAlias(RSA_KEY_ALIAS)) {
                val generator = java.security.KeyPairGenerator.getInstance(
                    KeyProperties.KEY_ALGORITHM_RSA,
                    ANDROID_KEYSTORE
                )
                generator.initialize(
                    KeyGenParameterSpec.Builder(
                        RSA_KEY_ALIAS,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setDigests(KeyProperties.DIGEST_SHA256)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_RSA_OAEP)
                        .build()
                )
                generator.generateKeyPair()
            }
            val cert = keyStore.getCertificate(RSA_KEY_ALIAS) ?: return null
            val entry = keyStore.getEntry(RSA_KEY_ALIAS, null) as? KeyStore.PrivateKeyEntry
                ?: return null
            java.security.KeyPair(cert.publicKey, entry.privateKey)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuat kunci RSA perangkat: ${e.message}")
            null
        }
    }

    /** Kunci publik RSA perangkat (base64) untuk dikirim di join request. */
    fun getDevicePublicKeyB64(): String? {
        val pair = getOrCreateDeviceKeyPair() ?: return null
        return ClipboardCrypto.encodeBase64(pair.public.encoded)
    }

    /** Kunci privat RSA perangkat (untuk mendekripsi kunci ruangan). */
    fun getDevicePrivateKey(): java.security.PrivateKey? {
        return getOrCreateDeviceKeyPair()?.private
    }

    // ---- Kunci ruangan (envelope: AES-GCM master key + SharedPreferences) ----

    /** Simpan kunci ruangan (32 byte) terenkripsi kunci master. */
    fun storeRoomKey(roomId: String, roomKey: ByteArray): Boolean {
        return try {
            val masterKey = getOrCreateMasterKey() ?: return false
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(roomKey)
            val stored = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, stored, 0, iv.size)
            System.arraycopy(cipherBytes, 0, stored, iv.size, cipherBytes.size)
            prefs.edit().putString(roomKeyPref(roomId), ClipboardCrypto.encodeBase64(stored)).apply()
            true
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menyimpan kunci ruangan $roomId: ${e.message}")
            false
        }
    }

    /** Ambil kunci ruangan; null kalau belum pernah disimpan / gagal dekripsi. */
    fun getRoomKey(roomId: String): ByteArray? {
        return try {
            val masterKey = getOrCreateMasterKey() ?: return null
            val storedB64 = prefs.getString(roomKeyPref(roomId), null) ?: return null
            val stored = ClipboardCrypto.decodeBase64(storedB64)
            if (stored.size <= GCM_IV_BYTES) return null
            val iv = stored.copyOfRange(0, GCM_IV_BYTES)
            val cipherBytes = stored.copyOfRange(GCM_IV_BYTES, stored.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(cipherBytes)
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membaca kunci ruangan $roomId: ${e.message}")
            null
        }
    }

    /** Hapus kunci ruangan lokal (dipakai saat keluar dari room). */
    fun deleteRoomKey(roomId: String) {
        prefs.edit().remove(roomKeyPref(roomId)).apply()
    }

    private fun roomKeyPref(roomId: String): String = "room_key_" + roomId
}
