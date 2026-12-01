# Sboard — Keyboard Android Ringan

Keyboard Android berbahasa Indonesia yang ringan, cepat, dan menghormati privasi.
Tanpa akun, tanpa iklan, tanpa pelacakan — semua data (kamus, pintasan, klip)
tersimpan di HP pengguna.

**Unduh versi terbaru:** [Releases](https://github.com/arbdevai/sboard/releases/latest)
— berkas rilis bernama `Sboard-vX.Y.Z.apk`.

**Halaman web:** https://arbdevai.github.io/sboard/ (sumber di `docs/index.html`,
tombol unduhnya mengambil rilis terbaru dari GitHub API secara async).

## Fitur

- **Saran kata adaptif** — kamus seed Bahasa Indonesia + kata yang dipelajari
  dari ketikan pengguna. Kata yang baru diketik sekali tidak langsung jadi
  saran (harus diketik dua kali dulu), supaya typo tidak mencemari saran.
- **Papan klip tanpa batas** — riwayat salinan tidak dibatasi jumlahnya.
  Klip sensitif (mis. dari password manager) tidak pernah dicatat.
- **Tata letak lengkap** — baris angka opsional (karakter spesial jadi
  long-press di baris `qwertyuiop` saat baris angka aktif, angka `1-0` saat
  mati), halaman simbol lengkap termasuk `=`, numpad, dan baris Fn.
- **Ukuran per orientasi** — tinggi keyboard dan jarak bawah disimpan
  terpisah untuk potret dan lanskap; ubah ukuran di lanskap tanpa
  mengecilkan potret.
- **Cadangan & pulihkan** — kamus, pintasan teks, klip, dan semua pengaturan
  diekspor ke satu berkas JSON. Impor bersifat gabung (merge), bukan nimpa.
- **Pintasan teks** — ketik singkatan, tekan spasi, teks panjang langsung
  mengembang (mis. `akunpro` → alamat email).
- **Tema** — beberapa palet bawaan, termasuk OLED Black yang hemat baterai.
- **Sinkronisasi clipboard multi-perangkat** — salin di satu perangkat,
  tempel di perangkat lain secara real-time (Firebase, teks saja, enkripsi
  end-to-end AES-256-GCM, kedaluwarsa 1 jam). Masuk dengan Google, buat
  ruang pribadi otomatis, undang akun lain dengan kode invite 8 karakter.
- **Pembaruan dalam aplikasi** — cek dan pasang rilis baru dari Pengaturan.
  APK diverifikasi (nama paket + tanda tangan) sebelum dipasang.
- **Log crash lokal** — kalau keyboard crash, rinciannya tersimpan di HP
  dan bisa dilihat / dibagikan / dihapus dari Pengaturan. Tidak dikirim
  ke mana pun.
- **Ringan** — APK rilis ±3,2 MB (R8 + shrink resources aktif).

## Persyaratan

- Android 11 (API 30) ke atas.
- Tidak butuh Play Services, kecuali sekali untuk mengunduh font emoji
  (gagal diam-diam dan memakai emoji sistem kalau tidak ada).

## Instalasi

1. Unduh `Sboard-vX.Y.Z.apk` dari [Releases](https://github.com/arbdevai/sboard/releases/latest).
2. Pasang APK (izinkan "Sumber tidak dikenal" untuk Sboard bila diminta).
3. Buka aplikasi Sboard → **Aktifkan** → pilih Sboard di daftar keyboard,
   lalu **Pilih Default**.
4. Selesai. Pengaturan ukuran, tema, dan fitur lain ada di aplikasi Sboard.

## Privasi

- Keyboard bekerja offline. Tidak ada data ketikan yang keluar dari HP.
- Satu-satunya koneksi jaringan adalah saat pengguna menekan
  **Periksa Pembaruan** di Pengaturan (ke GitHub API), dan sekali unduh
  font emoji via Play Services saat pertama kali dibuka.
- Tidak ada akun, iklan, analitik, atau crash reporting pihak ketiga.

## Membangun dari source

Build hanya lewat GitHub Actions (tidak ada build Gradle lokal).
Setiap commit berpesan `Release vX.Y.Z` otomatis membangun APK rilis
yang ditandatangani dan menerbitkannya ke
[Releases](https://github.com/arbdevai/sboard/releases).

```text
git commit -m "Release v1.0.36"
```

Workflow: `.github/workflows/build-apk.yml` — menjalankan unit test
(`testDebugUnitTest`), Android lint, build Rust native core, lalu
`assembleRelease`.

## Struktur

```text
app/src/main/java/com/sahalos/sboard/
├── service/      SboardIME (InputMethodService, Compose)
├── ui/keyboard/  Tata letak tombol, saran, emoji, clipboard, resize
├── ui/settings/  Layar Pengaturan (tema, ukuran, cadangan, log crash)
├── ui/theme/     Tema & warna
├── core/         Trie saran, layout keyboard, mesin saran pasif
├── data/         Preferensi, kamus SQLite, updater, cadangan, log crash
├── clipboard/    Manajer riwayat klip
└── model/        KeyModel, ClipItem, tema
sboard-core/      Native core (Rust): pemrosesan spasial + bigram
docs/STATE.md     Catatan perubahan per versi
```

## Riwayat versi

Lihat [Releases](https://github.com/arbdevai/sboard/releases) dan
`docs/STATE.md` untuk catatan perubahan tiap versi.
