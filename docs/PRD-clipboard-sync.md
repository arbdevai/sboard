# PRD — Clipboard Multi-Perangkat Sboard (Firebase)

Tanggal: 2026-12-01. Status: diterapkan di v1.0.38 (2026-12-01). Lihat
`docs/STATE.md` entri 18 untuk penyimpangan dari PRD ini (QR pairing
ditunda, batas clip 100 KB).
Keputusan user 2026-12-01: pakai Firebase. Syarat: API tidak bocor, latensi dioptimasi.
Tanpa kartu kredit (user tidak punya): semua harus jalan di paket gratis Spark.

## 1. Tujuan

Clipboard ala iOS Universal Clipboard: copy di satu perangkat, paste di perangkat
lain secara real-time. v1 untuk perangkat sendiri (satu akun). v2 tambah invite
antar akun (ide awal user: akun yang diundang dan diizinkan bisa melihat
clipboard / copy-paste real-time).

Kenapa Sboard bisa: Sboard adalah keyboard (IME), jadi boleh membaca clipboard
sistem seperti Gboard — aplikasi biasa dibatasi Android 10+. Riwayat clipboard
unlimited sudah ada di Sboard; fitur ini hanya menambah sinkronisasi.

## 2. Scope

### v1 — Langsung dengan invite (keputusan user 2026-12-01)
- Satu akun Google = satu ruang pribadi (semua perangkat sendiri ikut).
- Plus ruang bersama: owner buat kode invite (8 karakter, berlaku 24 jam,
  sekali pakai) → invitee masukin kode → muncul sebagai permintaan gabung →
  owner approve → invitee masuk members.
- Kunci ruangan: tiap ruang punya kunci AES sendiri. Kunci dikirim ke invitee
  terenkripsi dengan public key invitee (dibuat di perangkatnya) — server
  tidak pernah melihat kunci plaintext. Alternatif kunci-dari-kode DITOLAK:
  kalau kode bocor, aksesnya permanen sampai rotate manual.
- Revoke: owner hapus member → kunci ruangan di-rotate (kunci baru dikirim
  ke member tersisa). Member yang dihapus tidak bisa membaca clip baru.
- Sync teks saja (bukan gambar/file).
- Pasang perangkat baru (akun sendiri) lewat QR (transfer kunci lokal).
- On/off per perangkat, daftar perangkat + members, "hapus semua clip cloud".
- Clip sensitif (password/OTP) TIDAK pernah di-sync — sama seperti sekarang
  clip sensitif tidak pernah direkam.

### Bukan scope
- Sync gambar/file, sync riwayat kamus/pengaturan (itu urusan backup, sudah ada).
- Mode LAN-only / P2P (v1 wajib internet).
- Cloud Functions (butuh paket Blaze = kartu kredit — tidak dipakai).

## 3. Arsitektur

```
Perangkat A (Sboard)                Firebase (Spark, gratis)         Perangkat B
ClipboardManager                    Realtime Database                SyncManager
  clip baru ──> enkripsi (AES-256-GCM) ──> /users/{uid}/clips/{id} ──> listener
  (ciphertext + metadata)              (hanya ciphertext)              ──> dekripsi
                                                                            ──> clipboard lokal
Auth: Google Sign-In (akun yang sama di semua perangkat)
App Check: Play Integrity (gratis) — tolak traffic dari APK modifikasi
```

Komponen baru di aplikasi:
- `data/ClipboardSyncManager.kt` — push clip terenkripsi, listener RTDB,
  antrean offline, hapus clip kedaluwarsa.
- `data/ClipboardCrypto.kt` — AES-256-GCM, kunci per akun di Android Keystore,
  QR pairing antar perangkat (transfer kunci lokal, tidak lewat server).
- `ui/settings/ClipboardSyncSection` — on/off, perangkat, QR, hapus cloud.
- Dependensi: `firebase-database`, `firebase-auth`,
  `play-services-auth` (Google Sign-In), `firebase-appcheck-playintegrity`.
  Catatan: artifact `-ktx` sudah dihentikan Firebase (BoM 35.2.0 tidak
  memuatnya) — pakai artifact utama, ekstensi Kotlin ada di dalamnya.
  Catatan: menambah ukuran APK (estimasi +1–2 MB setelah R8); cek ulang
  setelah build pertama.

## 4. Keamanan — "API tidak bocor"

Fakta yang harus diluruskan dulu: **API key Firebase bukan rahasia.**
`google-services.json` berisi API key yang memang dirancang publik — itu
cuma identifier project, bukan password. Yang mengamankan data adalah
Security Rules + Auth + App Check. Yang TIDAK BOLEH bocor (dan tidak akan
pernah masuk APK/repo): service account key dan database secret.

Yang diterapkan:
1. **google-services.json TIDAK di-commit ke repo.** Disimpan sebagai GitHub
   Secret (base64, seperti keystore) dan di-inject saat CI build. Jadi tidak
   ada kunci apa pun di repo publik.
2. **Restriksi API key** di Google Cloud Console: hanya boleh dipakai aplikasi
   Android dengan package `com.sahalos.sboard` + SHA-1 sertifikat signing
   (debug dan release). Key yang bocor ke tangan orang lain tetap tidak bisa
   dipakai dari aplikasi lain.
3. **Security Rules (RTDB)** — deny by default:
   - Baca/tulis hanya jika `auth != null` dan hanya node milik `auth.uid`
     sendiri. Tidak ada akses silang antar user.
   - Validasi: clip harus string, maks 10 KB, `timestamp` angka, `deviceId`
     string. Selain itu ditolak.
   - Node `devices/{uid}/{deviceId}` hanya ditulis perangkat itu sendiri.
   - Node `rooms/{roomId}` hanya untuk uid yang terdaftar di
     `rooms/{roomId}/members` (owner + invitee yang sudah di-approve).
     Join request hanya bisa ditulis pemilik uid itu sendiri; invite hanya
     bisa dibuat owner.
4. **App Check (Play Integrity, gratis)** — RTDB menolak request dari APK
   yang tidak lolos Play Integrity (APK modifikasi / emulator abal-abal).
5. **Enkripsi end-to-end (AES-256-GCM)** — Firebase hanya melihat ciphertext
   + metadata (timestamp, nama perangkat). Google pun tidak bisa membaca isi
   clip. Kunci dibuat di perangkat, disimpan di Android Keystore, pindah
   antar perangkat via QR (lokal, tidak lewat server).
6. **Auto-expire** — clip di cloud hidup maks 1 jam, lalu dihapus oleh client
   saat sync (tidak ada Cloud Functions, karena butuh Blaze). Paste sekali
   tidak menghapus — clip tetap ada sampai expire, sama seperti riwayat lokal.
7. **Audit** — tidak ada log isi clip di mana pun. Log hanya: waktu sync,
   jumlah byte, deviceId.

## 5. Latensi — target p95 < 1 detik antar perangkat (koneksi normal)

1. **Region `asia-southeast1` (Singapura)** — paling dekat dari Indonesia.
   Dipilih saat pertama kali membuat RTDB instance; tidak bisa pindah, jadi
   harus benar dari awal.
2. **Pakai Realtime Database, bukan Firestore.** RTDB memakai websocket
   persisten (push), Firestore memakai request/response per listener — untuk
   pola "clip masuk → langsung muncul di perangkat lain", RTDB lebih cepat.
3. **Payload kecil.** Per clip: id, ciphertext, timestamp, deviceId. Maks
   10 KB. Teks saja di v1.
4. **Satu listener per perangkat** di `/users/{uid}/clips`, event
   `child_added` saja. Tanpa polling, tanpa listener per clip.
5. **Offline persistence aktif** (disk cache RTDB). Copy saat offline masuk
   antrean lokal, terkirim otomatis saat online. Tanpa reconnect manual —
   websocket RTDB sudah keep-alive sendiri.
6. **Batasi riwayat sync: 50 clip terbaru** (`limitToLast(50)`). Yang lebih
   lama tidak di-download ulang — hemat bandwidth dan waktu sync pertama.
7. **Tanpa gambar/file di v1** — itu yang paling bikin lambat dan boros kuota.
8. **Ukur, bukan asumsi.** Uji: copy di HP A → muncul di HP B, catat waktu
   (target < 1 s di WiFi, < 2 s di data seluler). Kalau lewat, cek dulu
   region dan ukuran payload sebelum menyalahkan jaringan.

## 6. Model data (RTDB)

```json
{
  "users": {
    "{uid}": {
      "devices": { "{deviceId}": { "name": "Pixel 9 Pro XL", "lastSeen": 0 } },
      "rooms": { "{roomId}": true }
    }
  },
  "rooms": {
    "{roomId}": {
      "name": "Ruang Utama",
      "owner": "{uid}",
      "members": { "{uid}": { "joinedAt": 0 } },
      "invites": {
        "{code}": { "createdBy": "{uid}", "expiresAt": 0, "used": false }
      },
      "joinRequests": {
        "{uid}": { "pubKey": "<base64>", "requestedAt": 0 }
      },
      "keys": {
        "{uid}": "<kunci ruangan, terenkripsi public key member>"
      },
      "clips": {
        "{clipId}": {
          "cipher": "<base64 AES-GCM>",
          "ts": 0,
          "device": "{deviceId}"
        }
      }
    }
  }
}
```

Tidak ada plaintext clip di server. Tidak ada node lain di v1. Ruang pribadi
owner = room dengan members hanya owner sendiri.

## 7. Biaya (Spark — gratis, tanpa kartu)

- Realtime Database: 1 GB storage, 100 koneksi simultan, 10 GB download/bulan.
- Auth (Google Sign-In): gratis tanpa batas wajar. App Check: gratis.
- Estimasi pemakaian pribadi (beberapa perangkat, ratusan clip/hari, teks KB-an):
  jauh di bawah semua kuota. Yang bisa bikin jebol cuma sync gambar/file —
  makanya tidak ada di v1.
- Kalau suatu hari kuota mepet, yang naik duluan adalah download — mitigasi:
  `limitToLast(50)` + expire 1 jam sudah menahannya.

## 8. Setup Firebase (butuh login Google user — via browser)

1. Buat project di Firebase Console (Spark, gratis, tanpa kartu).
2. Daftarkan aplikasi Android `com.sahalos.sboard` (+ SHA-1 debug & release).
3. Buat Realtime Database di region `asia-southeast1`, mode locked.
4. Aktifkan Google Sign-In di Auth, dan App Check (Play Integrity).
5. Tempel Security Rules dari bagian 4.
6. `google-services.json` → GitHub Secret, di-inject CI (jangan commit).
7. Tambah dependensi Firebase (bagian 3), build, uji 2 perangkat.

## 9. Risiko & batasan

- Wajib internet di v1. Mati lampu di satu perangkat = clip antre sampai online.
- Wajib akun Google yang sama di semua perangkat (v1).
- Clip teks saja. Gambar/file butuh Storage (tetap gratis 5 GB, tapi v2).
- Firebase bisa berubah kebijakan free tier — mitigasi: data model sederhana,
  pindah ke DevBox self-host tetap mungkin tanpa ubah enkripsi.
  **Supabase DITOLAK sebagai alternatif** (pengalaman user 2026-12-01): paket
  gratis auto-sleep — project pause setelah 7 hari tidak aktif dan harus
  di-resume manual. Tidak cocok untuk sync yang harus selalu nyala.
- Risiko utama bukan teknis: clip adalah data paling sensitif di HP. Karena
  itu enkripsi + expire + no-log di atas bukan fitur tambahan — itu syarat.

## 10. Tahapan

1. Setup Firebase (bagian 8) — butuh user login Google di browser.
2. Dependensi + `google-services.json` via CI secret + build hijau.
3. `ClipboardCrypto` (AES-GCM + keypair per perangkat + QR pairing) +
   `ClipboardSyncManager` + invite flow (kode → join request → approve →
   kirim kunci ruangan terenkripsi) + Settings (perangkat, members, revoke).
4. Security Rules + App Check + uji 2 akun (owner + invitee — user punya
   2 Gmail, bisa dipakai untuk tes) + ukur latensi (bagian 5).
5. Rilis sebagai v1.0.38 (atau minor berikutnya) — changelog: clipboard
   multi-perangkat + invite (teks, E2E, expire 1 jam).
6. v2: sync gambar/file.

## 11. Keputusan (semua sudah diputuskan)

- Scope v1 — DIPUTUSKAN 2026-12-01: langsung dengan invite.
- Akun Google untuk project Firebase: **sahal.mahfudh.id@gmail.com**
  (diputuskan user 2026-12-01).
