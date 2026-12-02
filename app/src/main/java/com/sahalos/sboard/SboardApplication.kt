package com.sahalos.sboard

import android.app.Application
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory
import com.google.firebase.database.FirebaseDatabase
import com.sahalos.sboard.core.PassiveSuggestionEngine
import com.sahalos.sboard.sync.SyncLog

/**
 * Application Sboard (v1.0.38): inisialisasi Firebase sekali per proses.
 *
 * - App Check (Play Integrity): menolak traffic dari APK modifikasi.
 *   Factory WAJIB dipasang sebelum pemakaian Firebase pertama — karena itu
 *   di sini, bukan di Activity/Service.
 * - Realtime Database persistence: antrean offline (copy saat offline
 *   terkirim otomatis saat online). Juga wajib sebelum pemakaian pertama.
 */
class SboardApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // v1.0.45: init engine kamus/pintasan di Application — dulu hanya dari
        // SboardIME, jadi Settings yang dibuka sebelum keyboard pernah jalan
        // menyimpan ke dbHelper null (no-op diam-diam). Init di sini jalan
        // per proses, sebelum pemakaian pertama di mana pun.
        PassiveSuggestionEngine.init(this)
        // v1.0.40 bag. 3: aktifkan persistensi log sinkronisasi sebelum
        // pemakaian pertama — tanpa ini log hanya hidup di memori.
        SyncLog.init(filesDir)
        if (FirebaseApp.getApps(this).isEmpty()) return
        // v1.0.43 Bag.3: App Check dilewati di flavor legacy — Play Integrity
        // di HP API 21-22 dengan Play Services purba tidak andal mengambil
        // token, dan enforcement RTDB sedang nonaktif sehingga melewatinya
        // tidak membuka celah baru. Varian modern tidak berubah.
        if (BuildConfig.FLAVOR != "legacy") {
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
        FirebaseDatabase.getInstance().setPersistenceEnabled(true)
        // v1.0.45: catat URL instance RTDB saat startup — memastikan aplikasi
        // bicara ke instance yang benar (sboard-clipboard-default-rtdb,
        // asia-southeast1). Dipakai mendiagnosis bug invite yang menggantung
        // tanpa jawaban server.
        SyncLog.log("Firebase", "RTDB: ${FirebaseDatabase.getInstance().reference}")
    }
}
