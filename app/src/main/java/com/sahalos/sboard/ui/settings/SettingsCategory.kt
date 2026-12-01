package com.sahalos.sboard.ui.settings

/**
 * Kategori halaman Pengaturan (v1.0.40 bag. 3).
 *
 * Pengaturan bukan lagi satu halaman scroll panjang — tiap kategori punya
 * halamannya sendiri (pilih dari daftar di halaman utama). `id` dipakai
 * sebagai kunci navigasi yang disimpan di rememberSaveable.
 */
enum class SettingsCategory(val id: String, val title: String, val subtitle: String) {
    DISPLAY(
        "display",
        "Tampilan & Tata Letak",
        "Tema, tinggi keyboard, jarak bawah, pratinjau huruf"
    ),
    TYPING(
        "typing",
        "Pengetikan & Gestur",
        "Kursor spasi, getar, saran kata, baris angka, simbol"
    ),
    SHORTCUTS(
        "shortcuts",
        "Pintasan Teks & Template",
        "Pengganti kata otomatis"
    ),
    CLIPBOARD(
        "clipboard",
        "Papan Klip",
        "Riwayat klip dan pembersihan"
    ),
    SYNC(
        "sync",
        "Sinkronisasi Multi-Perangkat",
        "Akun Google, room, invite, anggota"
    ),
    UPDATE(
        "update",
        "Pembaruan Aplikasi",
        "Periksa dan pasang versi terbaru"
    ),
    BACKUP(
        "backup",
        "Cadangan & Pulihkan",
        "Ekspor dan impor pengaturan, kamus, klip"
    ),
    LOG(
        "log",
        "Log",
        "Log sinkronisasi dan log crash di HP ini"
    );

    companion object {
        fun fromId(id: String?): SettingsCategory? =
            entries.firstOrNull { it.id == id }
    }
}
