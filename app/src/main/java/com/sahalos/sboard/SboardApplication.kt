package com.sahalos.sboard

import android.app.Application
import com.sahalos.sboard.core.PassiveSuggestionEngine

/**
 * Application Sboard: inisialisasi sekali per proses.
 *
 * Fitur sinkronisasi clipboard cloud dihapus di v1.0.50 atas keputusan
 * user — tidak pernah terbukti jalan antar-perangkat. Yang tersisa di
 * sini hanya init engine kamus/pintasan.
 */
class SboardApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        // v1.0.45: init engine kamus/pintasan di Application — dulu hanya dari
        // SboardIME, jadi Settings yang dibuka sebelum keyboard pernah jalan
        // menyimpan ke dbHelper null (no-op diam-diam). Init di sini jalan
        // per proses, sebelum pemakaian pertama di mana pun.
        PassiveSuggestionEngine.init(this)
    }
}
