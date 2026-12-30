# Sboard — Keyboard Android Ringan

[![Rilis terbaru](https://img.shields.io/github/v/release/arbdevai/sboard)](https://github.com/arbdevai/sboard/releases/latest)
[![Build](https://github.com/arbdevai/sboard/actions/workflows/build-apk.yml/badge.svg)](https://github.com/arbdevai/sboard/actions/workflows/build-apk.yml)

Keyboard Android berbahasa Indonesia yang ringan, cepat, dan menghormati
privasi. Tanpa akun, tanpa iklan, tanpa pelacakan — semua data (kamus,
pintasan, klip) tersimpan di HP pengguna.

## Unduh

Setiap rilis menyediakan **dua APK** — pilih sesuai Android di HP:

| Varian | Android | Berkas |
| ------ | ------- | ------ |
| Modern | Android 10 (API 29) ke atas | `Sboard-vX.Y.Z.apk` |
| Legacy | Android 5.0 (API 21) – Android 9 (API 28) | `Sboard-vX.Y.Z-legacy.apk` |

**Unduh versi terbaru:** [Releases](https://github.com/arbdevai/sboard/releases/latest)

**Halaman web:** https://arbdevai.github.io/sboard/ (sumber di `docs/index.html`,
tombol unduhnya mengambil rilis terbaru dari GitHub API secara async dan
memilih APK yang cocok dengan Android pengunjung).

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
- **Tema** — beberapa palet bawaan, termasuk OLED Black yang hemat baterai,
  Cuaca 3D bergambar ikon cuaca clay di tiap tombol, dan Cyber Mecha gaya
  gaming (sudut tombol terpotong, WASD oranye, garis hazard). Tema bisa diekspor
  dan diimpor sebagai satu berkas `.sboardtheme` berisi data tema + ikon; berkas
  tema menyatakan versi aplikasi minimumnya, dan efek tema (garis tepi, glow,
  warna per tombol, gambar latar) adalah data, jadi tema baru tidak butuh
  update APK. Halaman Tema di Pengaturan menampilkan grid kartu dengan
  pratinjau keyboard mini, dan tombol Unduh tema lain membuka galeri tema
  di dalam aplikasi — ketuk Pasang, tema langsung terunduh dan dipakai,
  tanpa browser atau file manager. Galeri kini berisi Cyber Mecha, RGB Neon,
  Pita Hitam, dan Pita Susu (dua tema kaca hitam-pink kawaii berstiker,
  butuh Sboard 1.0.57 ke atas). Galeri yang sama juga ada di web:
  [galeri tema](https://arbdevai.github.io/sboard/themes/).
- **Pembaruan dalam aplikasi** — cek dan pasang rilis baru dari Pengaturan.
  APK diverifikasi (nama paket + tanda tangan) sebelum dipasang.
- **Log crash lokal** — kalau keyboard crash, rinciannya tersimpan di HP
  dan bisa dilihat / dibagikan / dihapus dari Pengaturan. Tidak dikirim
  ke mana pun.
- **Ringan** — APK modern ±3,9 MB, legacy ±2,1 MB (R8 + shrink resources aktif).

## Varian Legacy (Android 5–9)

Sejak v1.0.43, setiap rilis juga menerbitkan varian **legacy** untuk HP lama
yang tidak bisa memakai varian modern (mis. Samsung Galaxy J1 Ace,
Android 5.1.1).

- **Berkas:** `Sboard-vX.Y.Z-legacy.apk` di halaman Releases yang sama.
- **Dukungan:** Android 5.0 (API 21) sampai Android 9 (API 28). Secara teknis
  APK legacy juga bisa dipasang di Android 10 ke atas, tapi HP Android 10+
  sebaiknya memakai varian modern (library lebih baru).
- **Fitur sama** dengan varian modern. Bedanya ada di library yang dipakai
  (Compose 1.8.1, yang masih mendukung API 21).
- **Paket dan tanda tangan sama** (`com.sahalos.sboard`, sertifikat rilis yang
  sama), jadi data dan pengaturan terbawa. `versionCode` legacy = modern
  + 50000, supaya pembaruan dalam aplikasi tidak tertukar antar varian.
- **Prosesor 32-bit didukung** (armeabi-v7a) sejak v1.0.44 — sebelumnya APK
  hanya berisi library 64-bit dan ditolak installer di HP 32-bit.
- **Pembaruan dalam aplikasi** mengikuti varian yang terpasang: HP dengan
  varian legacy hanya ditawari APK legacy, begitu pula sebaliknya.
- **Batasan yang diketahui:** deteksi klip sensitif tidak bekerja di
  API 21–23, jadi klip dari password manager masih bisa terekam di
  Android 5–6.

## Persyaratan

- Varian modern: Android 10 (API 29) ke atas.
- Varian legacy: Android 5.0 (API 21) ke atas.
- Tidak butuh Play Services, kecuali sekali untuk mengunduh font emoji
  (gagal diam-diam dan memakai emoji sistem kalau tidak ada).

## Instalasi

1. Unduh APK yang sesuai dari
   [Releases](https://github.com/arbdevai/sboard/releases/latest)
   (`Sboard-vX.Y.Z.apk` untuk Android 10+, `Sboard-vX.Y.Z-legacy.apk`
   untuk Android 5–9).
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
Setiap commit berpesan `Release vX.Y.Z` otomatis membangun kedua varian APK
rilis yang ditandatangani dan menerbitkannya ke
[Releases](https://github.com/arbdevai/sboard/releases).

```text
git commit -m "Release v1.0.44"
```

Workflow: `.github/workflows/build-apk.yml` — menjalankan unit test
per varian (`testModernDebugUnitTest`, `testLegacyDebugUnitTest`),
Android lint, build Rust native core (arm64-v8a, armeabi-v7a, x86_64),
lalu `assembleModernRelease` + `assembleLegacyRelease`.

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

Varian modern dan legacy didefinisikan sebagai product flavor di
`app/build.gradle.kts` (`dimension = "api"`); dependensi per flavor
(Compose BOM, activity-compose, lifecycle) diatur di
`gradle/libs.versions.toml`.

## Riwayat versi

Lihat [Releases](https://github.com/arbdevai/sboard/releases) dan
`docs/STATE.md` untuk catatan perubahan tiap versi.
