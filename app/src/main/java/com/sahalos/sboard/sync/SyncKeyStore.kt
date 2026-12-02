package com.sahalos.sboard.sync

import android.content.Context
import android.os.Build
import android.security.KeyPairGeneratorSpec
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import java.math.BigInteger
import java.security.KeyStore
import java.security.SecureRandom
import java.util.Calendar
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import javax.security.auth.x500.X500Principal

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
 * v1.0.43 Bag.3 — LEGACY (API 21-22):
 * - `KeyGenParameterSpec` + `KeyProperties` baru ada API 23 — di API 21-22
 *   class-nya tidak ada, jadi pasangan kunci RSA dibuat lewat
 *   `KeyPairGeneratorSpec` (API 18+) dan kunci master AES TIDAK bisa
 *   disimpan di Keystore (kunci AES Keystore baru API 23). Sebagai gantinya
 *   kunci AES-256 acak dibuat di memori lalu DIBUNGKUS kunci publik RSA
 *   perangkat (RSA/ECB/PKCS1Padding) dan hasil bungkusannya disimpan di
 *   SharedPreferences.
 * - Penurunan keamanan eksplisit di legacy: kunci master tidak lagi
 *   non-exportable di Keystore (hanya terbungkus RSA Keystore — kunci
 *   privat RSA-nya tetap tidak pernah keluar), dan pembungkusnya
 *   PKCS#1 v1.5, bukan OAEP-SHA256. Ini satu-satunya jalan supaya sync jalan
 *   di API 21-22 tanpa menyimpan kunci privat di luar Keystore.
 * - v1.0.48 KOREKSI: versi 1.0.43-47 membungkus dengan OAEP-SHA1 atas
 *   klaim "Keystore di API 21-22 hanya mendukung OAEP-SHA1" — klaim itu
 *   SALAH (lihat KDoc [RSA_PKCS1]): OAEP tanpa provider jatuh ke
 *   BouncyCastle yang butuh private exponent, dan Keystore menolak
 *   mengekspornya ("private exponent cannot be extracted", log J1 Ace
 *   2026-12-02). Pembungkus legacy sekarang PKCS#1 v1.5 tanpa provider
 *   (Conscrypt, operasi privat via OpenSSL ENGINE).
 * - Cabang legacy TIDAK BOLEH mereferensikan `KeyProperties` /
 *   `KeyGenParameterSpec` (class tidak ada di API 21-22 — referensi saja
 *   sudah NoClassDefFoundError); pakai literal "RSA"/"AES".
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
        private const val MASTER_KEY_WRAPPED_PREF = "master_key_wrapped"
        private const val GCM_TAG_BITS = 128
        private const val GCM_IV_BYTES = 12
        /**
         * v1.0.48: pembungkus RSA legacy (API 21-22) adalah PKCS#1 v1.5 TANPA
         * provider — lihat KDoc RSA_TRANSFORMATION_PKCS1 di ClipboardCrypto
         * untuk bukti AOSP-nya. JANGAN ganti ke OAEP dan JANGAN memaksa
         * provider "AndroidKeyStore" (tidak mendaftarkan Cipher di API 22).
         */
        private const val RSA_PKCS1 = "RSA/ECB/PKCS1Padding"
    }

    private val appContext: Context = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** true di API < 23 — jalur kripto legacy (RSA KeyPairGeneratorSpec + PKCS#1 v1.5). */
    internal fun isLegacyCrypto(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.M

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
            // v1.0.43 Bag.3: kunci AES Keystore baru ada API 23.
            if (isLegacyCrypto()) return getOrCreateLegacyMasterKey()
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

    /**
     * Kunci master legacy (API 21-22): kunci AES-256 acak yang dibungkus
     * kunci publik RSA perangkat (PKCS#1 v1.5) dan disimpan di
     * SharedPreferences. Kunci privat RSA-nya tetap di Keystore dan tidak
     * pernah keluar — yang disimpan di luar Keystore hanyalah kunci AES
     * dalam keadaan terenkripsi. Lihat KDoc class untuk penurunan keamanan.
     *
     * v1.0.48 migrasi: blob lama ber-OAEP-SHA1 (v1.0.43-47) TIDAK BISA
     * dibuka dengan PKCS1 — bila unwrap gagal, blob dibuang dan master key
     * BARU digenerate (re-wrap PKCS1). Tidak ada kehilangan data: tidak ada
     * perangkat legacy yang pernah berhasil unwrap (OAEP tanpa provider
     * selalu gagal dengan "private exponent cannot be extracted"), jadi
     * tidak ada kunci ruangan yang pernah tersimpan di bawah master lama
     * di perangkat legacy mana pun.
     */
    private fun getOrCreateLegacyMasterKey(): SecretKey? {
        val pair = getOrCreateDeviceKeyPair() ?: return null
        val wrappedB64 = prefs.getString(MASTER_KEY_WRAPPED_PREF, null)
        if (wrappedB64 != null) {
            try {
                val cipher = Cipher.getInstance(RSA_PKCS1)
                cipher.init(Cipher.DECRYPT_MODE, pair.private)
                val raw = cipher.doFinal(ClipboardCrypto.decodeBase64(wrappedB64))
                return SecretKeySpec(raw, "AES")
            } catch (e: Exception) {
                // Blob lama (OAEP-SHA1) atau Keystore terkunci sesaat: buang
                // dan generate baru di bawah (jangan return null — master
                // key yang tidak bisa dibuka sama dengan tidak ada).
                Log.w(TAG, "Blob master key legacy tidak bisa dibuka, membuat baru: ${e.message}")
                prefs.edit().remove(MASTER_KEY_WRAPPED_PREF).apply()
            }
        }
        val raw = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return try {
            val cipher = Cipher.getInstance(RSA_PKCS1)
            cipher.init(Cipher.ENCRYPT_MODE, pair.public)
            val wrapped = cipher.doFinal(raw)
            prefs.edit().putString(MASTER_KEY_WRAPPED_PREF, ClipboardCrypto.encodeBase64(wrapped)).apply()
            SecretKeySpec(raw, "AES")
        } catch (e: Exception) {
            Log.e(TAG, "Gagal membuat kunci master legacy: ${e.message}")
            null
        }
    }

    // ---- Pasangan kunci RSA perangkat ----

    /** Pasangan kunci RSA perangkat; dibuat sekali, dipakai selamanya. */
    fun getOrCreateDeviceKeyPair(): java.security.KeyPair? {
        return try {
            val keyStore = loadKeyStore() ?: return null
            if (!keyStore.containsAlias(RSA_KEY_ALIAS)) {
                if (isLegacyCrypto()) {
                    createLegacyDeviceKeyPair()
                } else {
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

    /**
     * Pasangan kunci RSA legacy (API 21-22): `KeyGenParameterSpec` baru ada
     * API 23, jadi pakai `KeyPairGeneratorSpec` (API 18+). Kunci privatnya
     * hanya bisa dipakai lewat PKCS#1 v1.5 tanpa provider (Conscrypt,
     * operasi privat via OpenSSL ENGINE) — lihat KDoc RSA_PKCS1 di atas.
     * Cabang ini TIDAK mereferensikan `KeyProperties` (class tidak ada di
     * API 21-22).
     */
    private fun createLegacyDeviceKeyPair() {
        val start = Calendar.getInstance()
        val end = Calendar.getInstance().apply { add(Calendar.YEAR, 25) }
        val generator = java.security.KeyPairGenerator.getInstance("RSA", ANDROID_KEYSTORE)
        generator.initialize(
            KeyPairGeneratorSpec.Builder(appContext)
                .setAlias(RSA_KEY_ALIAS)
                .setSubject(X500Principal("CN=$RSA_KEY_ALIAS"))
                .setSerialNumber(BigInteger.ONE)
                .setStartDate(start.time)
                .setEndDate(end.time)
                .setKeySize(2048)
                .build()
        )
        generator.generateKeyPair()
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
