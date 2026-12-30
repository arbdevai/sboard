# Sboard Project State & Evolution Log

## Current Status (v1.0.33 - Double-Paste Fix & No Silent Key Swap Edition)
- **Active Version:** `1.0.33` (`versionCode = 10033`)
- **Git Branch:** `main`
- **NDK Architectures:** `arm64-v8a`, `x86_64`
- **Target Android SDK:** 36 (Min SDK: 30)

---

## Logika & Modul yang Telah Beroperasi Penuh

1. **Perbaikan Paste Ganda Ctrl+V & Undo Ganda (v1.0.33):**
   - File: `SboardIME.kt` (`handleCtrlShortcut`).
   - Penyebab: shortcut Ctrl+A/C/V/X/Z/Y mengeksekusi `performContextMenuAction` DAN `sendCtrlKeyEvent` tanpa syarat; field EditText native merespons keduanya, jadi paste masuk 2x dan undo jalan 2 langkah.
   - Fix: `performContextMenuAction` dulu, `sendCtrlKeyEvent` hanya sebagai fallback kalau return value-nya false (field Chrome/WebView yang tidak merespons context-menu action). Terminal tidak berubah (Ctrl+V tetap satu karakter `\u0016`).

2. **Penghapusan Silent Key Swap dari Cek Prefix Kamus (v1.0.33):**
   - File: `SboardKeyboardView.kt` (`resolveSpatialAndBigramKey`).
   - Penyebab typo: sentuhan di zona tepi tombol (16% kiri/kanan) langsung diganti huruf tetangga kalau hanya tetangga yang membentuk prefix kata dikenal — tanpa cek jarak. Kata di luar kamus seed 3000 kata + kata terpelajar (nama, slang, istilah Inggris) paling sering kena.
   - Fix: langkah prefix kamus dihapus; resolusi huruf sepenuhnya dari Rust Gaussian + bigram (`lib.rs`, sigma 26), bigram hanya pemutus seri di garis batas. Autocorrect saat Spasi sudah tidak ada sejak v1.0.31, jadi bukan penyebab typo.

3. **Penghapusan Total Mesin Autocorrect Berat (Lag-Free Spacebar Typing):**
   - File: `SboardIME.kt`, `PassiveSuggestionEngine.kt`, `SboardPreferences.kt`, `SettingsScreen.kt`.
   - Menghapus eksekusi sinkron Trie DFS fuzzy Levenshtein distance pada saat tombol Spasi ditekan.
   - Pengetikan spasi murni seketika tanpa lag atau pergantian kata paksa.
   - Custom Text Expansion (shortcuts) dan Saran Kata Pasif di SuggestionsBar tetap berjalan cepat dan stabil.

2. **Perbaikan Tuntas Email & Domain Autocomplete (`@gmail.com` / `gmail.com`):**
   - File: `SboardIME.kt`.
   - Memisahkan secara tegas antara alamat email utuh (tersimpan) vs saran domain (`@gmail.com` / `gmail.com`).
   - Teks awalan (username) dijamin utuh dan tidak terhapus saat pengguna memilih saran domain email.
   - Menangani token dengan/tanpa `@` serta penggantian prefix domain parsial (misal `user@gm` -> `user@gmail.com`).

3. **Seleksi Teks Ujung ke Ujung Presisi (Dual-Endpoint Selection Glide - Opsi 1):**
   - File: `KeyModel.kt`, `SboardIME.kt`, `SuggestionsBar.kt`, `FnRowView.kt`, `SboardKeyboardView.kt`.
   - **Pemilih Handle Batas Seleksi (`[◀ Awal]` & `[Akhir ▶]`):**
     - Ketika ada teks terseleksi (`hasActiveSelection` via `onUpdateSelection` Android atau Shift aktif), bilah alat tengah otomatis bertransformasi menjadi **Dual-Endpoint Boundary Switcher**.
     - Tombol **`[◀ Awal]`**: Mengunci ujung akhir teks di posisinya, dan mengalihkan kontrol geser ke ujung kiri/awal. Menyeret Spacebar atau menekan tombol panah secara independen mengubah batas awal seleksi (`selectionStartPos`) tanpa mengubah batas akhir.
     - Tombol **`[Akhir ▶]`**: Mengunci ujung awal teks di posisinya, dan mengalihkan kontrol geser ke ujung kanan/akhir (`selectionEndPos`).
     - Tombol **`[Lepas]`**: Melepas blok seleksi seketika dan mereset kursor ke posisi normal.
   - **Pembersihan Toolbar:** Menghapus tombol `[SEL]` redundan dan tombol aksi copy/cut yang memenuhi toolbar. Alur kerja copy/cut tetap bersih dan otentik ala PC menggunakan shortcut `Ctrl+C`, `Ctrl+X`, `Ctrl+V`, `Ctrl+A`.

2. **Mesin Real PC Keyboard (Kombinasi Ctrl Lengkap & Shift Mandiri):**
   - File: `KeyModel.kt`, `KeyLayoutProvider.kt`, `SboardIME.kt`, `SuggestionsBar.kt`, `FnRowView.kt`, `KeyView.kt`, `SboardKeyboardView.kt`.
   - **Kombinasi Ctrl PC Lengkap:**
     - Menangani `Ctrl+A` (Select All), `Ctrl+C` (Copy), `Ctrl+V` (Paste), `Ctrl+X` (Cut), `Ctrl+Z` (Undo), `Ctrl+Y` (Redo), `Ctrl+Shift+Z` (Redo PC), `Ctrl+W` (Close / kill word), `Ctrl+F` (Find), `Ctrl+S` (Save), `Ctrl+D` (Bookmark/Delete), `Ctrl+T` (New Tab), `Ctrl+N` (New Window), `Ctrl+P` (Quick Open/Print), `Ctrl+R` (Reload/Reverse Search), `Ctrl+K/B/I/U/O/L/G/E/H/J/Q`.
     - **Navigasi & Penghapusan Kata (Word-Level Editing):** `Ctrl+Backspace` menghapus kata sebelumnya ke batas kata (space/newline/punctuation) di Android EditText dan terminal (`\u0017`). `Ctrl + Panah ←/→` melompat kata demi kata.
   - **Tombol Shift Mandiri & Tri-State Latching:**
     - State machine: `OFF` -> `LATCHED` (aktif 1x lalu auto-unlatch setelah 1 karakter diketik) -> `LOCKED` (double-tap untuk Caps Lock permanen).
     - **Transformasi Simbol Baris Angka:** Saat Shift aktif, baris angka `1-0` bertransformasi seketika menjadi simbol PC `! @ # $ % ^ & * ( )`. Tanda baca `,` dan `.` bertransformasi menjadi `<` dan `>`.
     - Tombol `[SHIFT]` mandiri tersedia di baris 3 QWERTY dan bilah alat atas (`SuggestionsBar`).

2. **Penguncian Tinggi Keyboard Konstan (Lock Frame Height Antara QWERTY & Simbol):**
   - File: `app/src/main/java/com/sahalos/sboard/service/SboardIME.kt` dan `SboardKeyboardView.kt`.
   - Mengunci total tinggi jendela keyboard (`totalKeyboardHeightDp`) agar tidak pernah berubah/melompat saat pengguna beralih antara QWERTY dan Simbol `?123` / `=\<`.
   - Mengisi ruang area tombol secara proporsional: saat 5 baris tiap baris berukuran 42dp, dan saat 4 baris simbol tiap baris otomatis membesar ke 52.5dp sehingga ketinggian jendela keyboard di layar tetap stabil dan presisi seperti Gboard/FlorisBoard.

2. **Stabilitas Sesi Riwayat Emoji (Session-Stable Recent Emojis Anti-Dancing Grid):**
   - File: `app/src/main/java/com/sahalos/sboard/ui/keyboard/EmojiScreen.kt`.
   - Membekukan tata letak kisi (*grid*) riwayat emoji selama layar emoji dibuka dengan `stableRecentList`.
   - Mengizinkan pengguna melakukan spam pengetikan emoji berulang kali di koordinat yang sama tanpa ada emoji yang melompat ke posisi indeks 0 secara mendadak. Pembaruan urutan riwayat tetap tersimpan di DataStore dan baru diaplikasikan pada sesi baru berikutnya.

3. **Pemulihan & Stabilisasi Backspace Repeat (Anti Infinite-Delete Loop):**
   - File: `app/src/main/java/com/sahalos/sboard/ui/keyboard/SboardKeyboardView.kt` dan `SboardIME.kt`.
   - Menggantikan `coroutineScope.launch` di dalam `detectTapGestures` yang rentan suspension hang dengan siklus pointer `awaitEachGesture` yang terhubung langsung ke `startBackspaceRepeat()` dan `stopBackspaceRepeat()`.
   - Menambahkan pembersihan mutlak di `onWindowHidden()`, `onFinishInputView()`, dan `onDestroy()` pada `SboardIME` serta `DisposableEffect(Unit)` di Compose sehingga repeat backspace tidak akan pernah bocor (*leak*) atau nyangkut saat berpindah aplikasi.

2. **Sinkronisasi ImeAction & Multiline Real-Time:**
   - File: `app/src/main/java/com/sahalos/sboard/service/SboardIME.kt`.
   - Mengimplementasikan `onStartInput()` agar setiap pergantian fokus kolom teks (meskipun keyboard tetap terbuka) langsung memperbarui ikon dan aksi tombol.
   - Mendeteksi flag `IME_FLAG_NO_ENTER_ACTION` dan `TYPE_TEXT_FLAG_MULTI_LINE` agar kolom catatan atau chat multiline berfungsi murni sebagai baris baru (`KEYCODE_ENTER`), bukan aksi submit.

3. **Inisialisasi Bersih Layer QWERTY Alfabet (Anti-Stuck Simbol):**
   - File: `app/src/main/java/com/sahalos/sboard/service/SboardIME.kt`.
   - Mereset penuh `modifierState` (`isSymActive = false`, `isSymPage2Active = false`, `isShifted = false`, `isCapsLock = false`) pada `onStartInputView()`, `onFinishInputView()`, dan `onWindowHidden()`. Keyboard dijamin selalu terbuka pada tampilan huruf QWERTY standar.

4. **Dedicated Number Row (Baris Angka 1-0) dengan Sakelar Pengaturan:**
   - File: `KeyLayoutProvider.kt`, `SboardPreferences.kt`, `SettingsScreen.kt`, `SboardKeyboardView.kt`, dan `SboardIME.kt`.
   - Menyediakan baris angka mandiri (`1 2 3 4 5 6 7 8 9 0`) di atas baris `qwertyuiop`.
   - Dilengkapi toggle `Baris Angka` di menu Pengaturan (*Tata Letak & Mengetik*) dengan penyimpanan DataStore.
   - Menyesuaikan proporsi tinggi keyboard secara dinamis (42dp per baris untuk 5-row) agar tetap proporsional dan tidak memakan layar berlebihan.

5. **Dukungan Form Input Angka Murni (Numpad 3x4 & Phone Pad):**
   - File: `KeyLayoutProvider.kt`, `SboardIME.kt`, dan `SboardKeyboardView.kt`.
   - Deteksi otomatis `InputType.TYPE_CLASS_NUMBER`, `InputType.TYPE_CLASS_PHONE`, `InputType.TYPE_CLASS_DATETIME`, flag desimal (`TYPE_NUMBER_FLAG_DECIMAL`), dan signed (`TYPE_NUMBER_FLAG_SIGNED`).
   - Menyajikan papan angka 4x4 kalkulator/PIN/telepon dengan tombol `DEL` dan `ENTER` yang presisi.
   - Tombol `ABC` di sudut kiri bawah memungkinkan pengguna beralih dengan mudah ke keyboard huruf alfabet QWERTY penuh kapan saja jika diperlukan.
   - Mode password numerik (`TYPE_NUMBER_VARIATION_PASSWORD`) otomatis mematikan bilah saran kata dan mencegah perekaman ke kamus pembelajaran kata.

6. **Zero Dead-Zone Hitbox, Multi-Touch Rollover & Top-Row Slide Tolerance:**
   - File: `app/src/main/java/com/sahalos/sboard/ui/keyboard/KeyView.kt` dan `SboardKeyboardView.kt`.
   - `pointerInput` ditempatkan pada `Box` terluar sebelum padding (0dp dead-zone di seluruh celah antar tombol).
   - Menggantikan `detectTapGestures` yang kaku dengan pipeline `awaitEachGesture` kustom yang memiliki toleransi geser vertikal 145% pada baris teratas (`qwertyuiop`) serta `KeyRolloverController` yang otomatis mengeksekusi tombol sebelumnya saat jempol kedua menekan huruf baru atau Spasi/Backspace.

2. **Koreksi Spasial & Bigram Native Rust + Filter Anti-Typo Trie:**
   - File: `sboard-core/src/lib.rs`, `Trie.kt`, `PassiveSuggestionEngine.kt`, dan `SboardKeyboardView.kt`.
   - Sentuhan di tepi tombol (`normX < 0.16f` atau `normX > 0.84f`) dikoreksi menggunakan kombinasi probabilitas spasial Gaussian dan frekuensi transisi bigram Bahasa Indonesia (`libsboard_core.so`) serta pengecekan prefix kamus (`hasPrefixMatch`).
   - `Trie.insert` mengakumulasi frekuensi kata dan menyaring kata dengan `frequency < 2` agar salah ketik 1 kali tidak pernah mengotori saran kata.

3. **Mesin Saran Kata (Trie Tree O(L) + Bigram Rust):**
   - File: `app/src/main/java/com/sahalos/sboard/core/Trie.kt` dan `PassiveSuggestionEngine.kt`.
   - Menggantikan flat linear loop dengan Prefix Tree in-memory terindeks frekuensi.
   - Fuzzy distance 1 didukung algoritma rekursif berpemangkasan cabang (*branch pruning*).
   - Skoring kandidat diperkuat probabilitas bigram dari `libsboard_core.so`.
   - Pembelajaran kata real-time saat Space/Enter ke database SQLite lokal (`UserDictionaryDbHelper.kt`).

4. **Penyimpanan Permanen Clipboard Bebas Lag:**
   - File: `app/src/main/java/com/sahalos/sboard/clipboard/SboardClipboardManager.kt`.
   - I/O non-blocking di `Dispatchers.IO` saat startup; pembacaan file tidak memblokir Main Thread IME.
   - Klip yang disematkan (*pinned*) kebal terhadap pembersihan (*clear all*) dan kebal duplikasi.

5. **Katalog Emoji Lengkap Unicode 15.1 + Search Grid:**
   - File: `app/src/main/assets/emojis_catalog.json` & `app/src/main/java/com/sahalos/sboard/core/EmojiProvider.kt`.
   - 1.898 emoji + 269 bendera teranotasi CLDR ID/EN.
   - Tokenized word matching menghilangkan false positive (misal: wortel vs mobil).
   - Grid 8-kolom vertikal scrollable di `EmojiSearchToolbar.kt` di atas QWERTY keyboard.

6. **Toolbar Ergonomis & Terminal Developer Deck (`CTRL`, `ALT`, `FN`):**
   - File: `SuggestionsBar.kt`, `FnRowView.kt`, `KeyLayoutProvider.kt`, dan `SboardIME.kt`.
   - Tombol `[CTRL]` dan `[FN]` di sisi kiri dengan proteksi transisi 350ms (`lastModeSwitchTimeMs`) serta `[Clipboard]`, `[Resize]`, dan `[Settings]` di sisi kanan.
   - Deteksi otomatis konteks terminal (`isTerminalField` untuk DevBox, Termux, ConnectBot, JuiceSSH):
     - `CTRL + [A–Z]` mengirimkan karakter kontrol ASCII murni (`0x01`–`0x1A`, termasuk `Ctrl+C` `SIGINT`, `Ctrl+D` `EOF`, `Ctrl+Z` `SIGTSTP`, `Ctrl+L` clear, `Ctrl+X/O/W/K/U` nano, serta `Ctrl+Enter` / `Shift+Enter` protokol Kitty).
     - `FnRowView` menampilkan **2-Row Developer & Terminal Deck**: Baris 1 (`ESC, TAB, ALT, ←, ↓, ↑, →, HOME, END, PGUP, PGDN, DEL` dengan hold-to-repeat pada panah & DEL) dan Baris 2 (`F1`–`F12` dengan pengiriman urutan escape ANSI/VT100 `\u001BOP`..`\u001B[24~` serta dukungan kombinasi modifier `Ctrl/Alt/Shift + Panah/Fn`).
   - Pada mode non-terminal (Web/Browser/Aplikasi biasa), menggunakan **dual-dispatch**: `performContextMenuAction` DAN `sendKeyEvent(META_CTRL_ON)` secara bersamaan untuk jaminan kompatibilitas maksimum di Chrome, WebView, dan semua aplikasi Android.

7. **Kompatibilitas Form Login/Register & Field Spesial:**
   - File: `SboardIME.kt`.
   - **Deteksi Field Email:** `TYPE_TEXT_VARIATION_EMAIL_ADDRESS` dan `TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS` otomatis menonaktifkan word composing dan saran kata (mencegah autocorrect mengganggu alamat email).
   - **Deteksi Field URI:** `TYPE_TEXT_VARIATION_URI` menonaktifkan saran kata sehingga URL tidak terkontaminasi autocorrect.
   - **Password Field Presisi:** `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD` hanya dianggap password jika bukan terminal field, mencegah bentrokan deteksi terminal vs password.
   - **Pembelajaran Kata Aman:** Word learning di `PassiveSuggestionEngine` dinonaktifkan sepenuhnya untuk field password, email, dan URI — mencegah bocornya kredensial ke kamus pengguna.

8. **Backspace Repeat Speed Tinggi & Anti-Stuck:**
   - File: `SboardIME.kt`.
   - **Initial delay:** 170ms (sebelumnya 350ms) — 2x lebih responsif saat mulai menahan tombol hapus.
   - **Repeat interval:** 28ms (sebelumnya 45ms) — ~36 karakter/detik, mendekati kecepatan PC keyboard repeat rate.
   - **Safety cleanup:** `stopBackspaceRepeat()` dipanggil di `onStartInput()`, `onStartInputView()`, `onWindowHidden()`, `onFinishInputView()`, `onDestroy()`, dan `DisposableEffect(Unit)` di Compose — total 6 titik pembersihan untuk jaminan anti-stuck.

9. **Saran Domain Email & Suffix URL Ala Gboard:**
   - File: `SboardIME.kt`, `SuggestionsBar.kt`, `SboardPreferences.kt`.
   - **Email Domain Pills:** Pada field email, toolbar saran otomatis menampilkan pill domain cepat `@gmail.com`, `@yahoo.com`, `@outlook.com`.
   - **Prefix Matching Dinamis:** Jika pengguna mengetik `@g`, pill menyaring menjadi `gmail.com`. Mengetuk pill mengganti prefix tanpa spasi trailing.
   - **Saved Account Autofill:** Email yang pernah diinput otomatis tersimpan aman di DataStore dan ditawarkan di posisi pill pertama saat membuka field email.
   - **URI Suffix Pills:** Pada field URL/URI, toolbar menawarkan `.com`, `.id`, `.co.id`, `.org`, `.net` dengan penggantian suffix otomatis.

10. **Autocorrect Typo Otomatis, Custom Text Expansion & Layout Anti-Clutter:**
   - File: `KeyLayoutProvider.kt`, `SboardKeyboardView.kt`, `SuggestionsBar.kt`, `UserDictionaryDbHelper.kt`, `PassiveSuggestionEngine.kt`, `SboardPreferences.kt`, `SettingsScreen.kt`, `SboardIME.kt`.
   - **Pembersihan Simbol Baris Angka (Anti-Clutter):** Saat `Baris Angka` aktif, angka sekunder `1-0` di baris `qwertyuiop` otomatis dihapus sehingga alfabet tampil bersih. Simbol sekunder baris tengah otomatis diganti dengan karakter kurung siku dan kurawal (`[ ] { } \ | - + /`) tanpa menduplikasi simbol Shift baris angka.
   - **Kotak / Container Saran Tegas:** Seluruh pill saran kata di toolbar kini dibungkus kontainer kotak berbingkai dengan warna latar tombol yang kontras dan nyaman ditekan.
   - **Koneksi On/Off Autosuggest:** Preference `enablePassiveSuggestions` kini tersambung langsung ke service IME untuk mematikan saran kata secara total saat dinonaktifkan.
   - **Pembelajaran Kosakata Harian Cepat:** Mengubah `minFrequency = 1` dan menambahkan bobot *recency* 48 jam sehingga kata baru yang diketik pengguna langsung dipelajari dan disarankan di sesi berikutnya.
   - **Autocorrect Typo Otomatis:** Deteksi typo berbasis Trie fuzzy search saat Spasi ditekan dengan sakelar ON/OFF di Pengaturan.
   - **Pintasan Teks (Custom Template Expansion):** Tabel SQLite `custom_shortcuts` persisten di `/data/data/com.sahalos.sboard/` (kebal update APK). Dilengkapi menu Tambah, Edit, Hapus di Pengaturan dan auto-expansion saat spasi ditekan.

11. **Isolasi Terminal Mutlak & Boundary Presisi Single-Word Autocorrect:**
   - File: `PassiveSuggestionEngine.kt`, `SboardIME.kt`.
   - **Isolasi Terminal 100%:** Pada emulator terminal (Termux / DevBox), proses pengumpulan kata (*composing word*), saran kata, autocorrect, dan manipulasi teks pada Spasi **dinonaktifkan secara mutlak**. Menekan tombol karakter dan Spasi di terminal beroperasi murni sebagai raw byte pass-through (`0x20`, `\u0000`, `\u001B `) tanpa merusak atau menghapus perintah shell.
   - **Pemindaian Batas Kata Aktual (Anti-Makan Banyak Kata):** Autocorrect dan template expansion tidak lagi bergantung pada variabel in-memory `currentComposingWord.length`. Sistem kini memindai langsung karakter teks sesungguhnya di depan kursor via `getTextBeforeCursor(64)` untuk mengekstrak `lastWord` murni. Penghapusan teks kini dijamin terkunci secara matematis hanya sepanjang `lastWord.length` tanpa pernah memakan spasi atau kata sebelumnya.
   - **Filter Typo Berkualitas Tinggi:** Autocorrect hanya aktif pada kata dengan panjang minimal 4 huruf (`length >= 4`), wajib mempertahankan huruf pertama yang sama, perbedaan panjang maksimal 1 karakter, dan frekuensi kamus $\ge 3$. Kata pendek 1-3 huruf (`di`, `ke`, `ya`, `ga`, `ok`, `sh`, `cd`, `rm`) kebal terhadap pergantian otomatis.
   - **Pembersihan State saat Kursor Bergeser:** State composing word otomatis di-reset saat kursor berpindah posisi atau pengguna mengetuk area teks lain di `onUpdateSelection` dan `moveCursor`.

12. **Gesture & Animasi:**
   - Spacebar cursor glide (`KEYCODE_DPAD_LEFT`/`RIGHT`).
   - Spring physics bubble preview pada `KeyView.kt`.
   - Resize keyboard real-time overlay.

13. **v1.0.34 — Perbaikan Saran, Layout Baris Angka, `=` & Ringan:**
    - File: `SboardIME.kt`, `PassiveSuggestionEngine.kt`, `KeyLayoutProvider.kt`, `SboardKeyboardView.kt`, `SboardClipboardManager.kt`, `UpdateManager.kt`, `app/build.gradle.kts`, `gradle/libs.versions.toml`, `app/proguard-rules.pro`.
    - **Saran tidak lagi kehapus sendiri (bug `onUpdateSelection`):** `onUpdateSelection` dulu ngereset `currentComposingWord` di *setiap* perubahan seleksi, termasuk echo dari `commitText` keyboard sendiri — jadi kata yang lagi diketik hilang di antara ketikan dan saran kehitung dari 1 huruf terakhir (kelihatan "gak nyambung"). Sekarang IME mencatat posisi kursor yang diharapkan dari editnya sendiri (`pendingSelfSelections`) dan echo itu dilewati; hanya perpindahan kursor asli (ketukan user / aplikasi) yang ngereset kata. Dicatat di 2 titik: commit karakter dan backspace.
    - **Typo tidak langsung jadi saran:** `learnWord` boost 3 → 1 dan `getSuggestions` `minFrequency` 1 → 2 (prefix & fuzzy). Kata yang baru diketik sekali (biasanya typo) harus diketik kedua kali dulu sebelum bisa muncul sebagai saran; kamus seed (frekuensi 5) tidak terpengaruh. Saran yang diterima user via ketukan tetap dipelajari kuat (`boost = 5`).
    - **Layout Baris Angka sesuai harapan user:** Saat Baris Angka aktif, karakter spesial `! @ # $ % ^ & * ( )` pindah jadi secondary (long-press) di baris `qwertyuiop`; baris angka jadi angka murni tanpa secondary. Saat Baris Angka mati, secondary `qwertyuiop` tetap `1-0` seperti sebelumnya.
    - **Tanda `=` akhirnya ada:** ditambahkan sebagai tombol utama di halaman simbol (`?123`), di antara `-` dan `+`. Sebelumnya `=` tidak ada di keyboard sama sekali.
    - **Clip tanpa batas:** batas 40 clip unpinned (`MAX_UNPINNED_CLIPS`) dihapus — pinned sudah tanpa batas sejak dulu. Klip sensitif (`IS_SENSITIVE`, mis. dari password manager) kini tidak pernah dicatat sama sekali (tidak di memori, tidak di disk JSON); teksnya tetap bisa di-paste dari clipboard sistem.
    - **R8 aktif + dependensi mati dibuang:** `isMinifyEnabled = true` + `isShrinkResources = true` di release; `material-icons-extended`, `emoji2-views`, dan `lifecycle-viewmodel-compose` dihapus (0 referensi di kode). Keep-rule ditambahkan untuk kotlinx-serialization (`ClipItem`, `ThemeConfig`) dan method native `NativeCoreBridge` supaya R8 tidak memecahkan clipboard JSON atau panggilan JNI.
    - **Perf kecil:** layout keyboard (`KeyLayoutProvider`) kini di-`remember()` — tidak lagi dibangun ulang tiap recomposition; `SboardClipboardManager.ioScope` di-cancel di `destroy()`; updater memverifikasi package name APK sebelum memanggil installer (sebelumnya hanya CRC32).

14. **v1.0.35 — Ukuran Per-Orientasi, Cadangan, Log Crash, Test & Lint:**
    - File: `SboardPreferences.kt`, `SboardIME.kt`, `ResizeOverlayView.kt`, `SettingsScreen.kt`, `BackupManager.kt` (baru), `CrashLogManager.kt` (baru), `UserDictionaryDbHelper.kt`, `PassiveSuggestionEngine.kt`, `SboardClipboardManager.kt`, `UpdateManager.kt`, `MainActivity.kt`, `app/build.gradle.kts`, `.github/workflows/build-apk.yml`, `app/src/test/**` (baru).
    - **Akar bug ukuran lanskap (temuan audit 2026-11-30):** tinggi keyboard = `42 + (210|192) × ratio + bottomPadding` dp absolut, dengan SATU key `keyboard_height_ratio` untuk kedua orientasi dan nol pengecekan orientasi di mana pun — resize di lanskap menimpa nilai potret. Sekarang potret & lanskap disimpan di key terpisah (`keyboard_height_ratio_landscape`, `bottom_padding_dp_landscape`); nilai lanskap yang belum pernah disimpan jatuh kembali ke nilai potret (migrasi: nilai lama langsung berlaku untuk keduanya sampai salah satunya diubah). Overlay resize dan slider Pengaturan menampilkan label orientasi yang sedang diedit (Potret/Lanskap).
    - **Cadangan & pulihkan (JSON, lokal):** `BackupManager` mengekspor kamus yang dipelajari, pintasan teks, klip (tanpa klip sensitif), dan semua pengaturan ke satu berkas JSON lewat Storage Access Framework; impor bersifat gabung (merge) — frekuensi kata mengambil nilai terbesar, klip diimpor dari yang terlama supaya urutannya sama. Menu "Cadangan & Pulihkan" ada di Pengaturan. `UserDictionaryDbHelper.importWord` + `PassiveSuggestionEngine.getAllWords/importWord` ditambahkan untuk ini; `SboardClipboardManager.addClip` mendapat parameter opsional `timestamp` supaya impor mempertahankan waktu klip.
    - **Log crash lokal (tanpa server/SDK pihak ketiga):** `CrashLogManager` memasang `UncaughtExceptionHandler` di `SboardIME.onCreate` dan `MainActivity.onCreate` (sekali per proses, `AtomicBoolean`), menulis maksimal 50 entri ke `sboard_crash_log.json` secara atomik lalu meneruskan ke handler bawaan. Pengaturan punya seksi "Log Crash" (lihat / bagikan / hapus); log tidak dikirim ke mana pun.
    - **Test & lint di CI:** unit test pertama (`TrieTreeTest`, `KeyLayoutProviderTest`, `BackupDataTest` — murni JVM, tanpa Robolectric) dan langkah `testDebugUnitTest` + `lintRelease` di workflow; laporan lint diunggah sebagai artifact. `lint { abortOnError = false }` supaya temuan lint lama tidak memblokir rilis.
    - **Updater: verifikasi tanda tangan:** `launchApkInstaller` kini membandingkan sidik jari SHA-256 sertifikat penandatangan APK unduhan dengan aplikasi yang terpasang (selain cek package name dari v1.0.34); gagal tertutup kalau sertifikat tidak bisa dibaca.
    - **Clipboard tidak diubah** (keputusan user 2026-11-30: sudah nyaman dipakai lama, tanpa keluhan) — hanya parameter `timestamp` opsional di `addClip` untuk keperluan impor; perilaku normal tidak berubah.

15. **v1.0.36 — Tema Dikunci ke OLED Black:**
    - File: `ThemeConfig.kt`, `README.md`, `app/build.gradle.kts`.
    - **Alasan:** user melaporkan keyboard tiba-tiba tampil terang (Material Light) padahal miliknya gelap — bedanya cuma tema, layout 100% sama. Keyboard Sboard tidak mengikuti mode gelap sistem; tema hanya bisa berubah lewat pilihan di Pengaturan atau impor cadangan. Keputusan user 2026-11-30: bentuk keyboard harus selalu sama seperti miliknya, karena Sboard punya ciri khas (baris CTRL/SHIFT/FN, dsb).
    - **Perubahan:** objek tema `MaterialLight` dihapus dari `SboardTheme`; `AvailableThemes` kini hanya berisi `OledBlack`. Preferensi lama `material_light` yang masih tersimpan otomatis jatuh ke `OledBlack` lewat fallback yang sudah ada di `SboardIME` — HP yang sedang terang langsung kembali gelap begitu update terpasang, tanpa perlu setting ulang. Pengaturan kini hanya menampilkan satu kartu tema. (Tema terang aplikasi Pengaturan sendiri tidak diubah — itu mengikuti mode gelap sistem dan bukan bagian keyboard.)

16. **v1.0.37 — REVERT v1.0.36, Tema Terang Dikembalikan:**
    - File: `ThemeConfig.kt`, `README.md`, `app/build.gradle.kts`.
    - **Alasan:** salah paham. Keluhan user soal "keyboard beda jauh" ternyata soal **demo keyboard di halaman web**, bukan soal aplikasi: demo di web tampil terang beraksen emas tanpa baris CTRL, jauh dari keyboard asli user (gambar 1-2). Kedua tema (OLED Black & Material Light) di aplikasi adalah keyboard asli user dan harus tetap ada. Maka v1.0.36 dibatalkan: objek tema `MaterialLight` dikembalikan persis seperti semula dan `AvailableThemes` kembali berisi keduanya; README kembali ke redaksi dua tema. v1.0.36 sempat terbit (CI sukses, `Sboard-v1.0.36.apk`) tapi jangan dipakai — v1.0.37 ini yang benar.

17. **PRD Clipboard Multi-Perangkat (Firebase) — 2026-12-01:**
    - File: `docs/PRD-clipboard-sync.md`. Belum ada kode.
    - Ide user: ekosistem ala iOS — clipboard multi-device, akun yang diundang
      dan diizinkan bisa melihat clipboard / copy-paste real-time. Keputusan:
      pakai Firebase (Spark/gratis, tanpa kartu kredit). Syarat user: API
      tidak bocor + latensi dioptimasi.
    - Poin kunci PRD: API key Firebase bukan rahasia (yang melindungi adalah
      Rules + Auth + App Check); `google-services.json` TIDAK di-commit,
      lewat GitHub Secret + inject CI; kunci API direstriksi ke package +
      SHA-1; E2E AES-256-GCM + kunci via QR; expire 1 jam; RTDB region
      `asia-southeast1`, satu listener, `limitToLast(50)`, teks saja, target
      p95 < 1 detik. Tanpa Cloud Functions (butuh Blaze = kartu).
    - Menunggu keputusan user: scope v1 (A) perangkat sendiri saja
      (direkomendasikan) atau (B) langsung dengan invite; dan akun Google
      mana untuk project Firebase.
    - Koreksi 2026-12-01: Supabase DITOLAK sebagai alternatif — paket gratis
      auto-sleep (project pause setelah 7 hari tidak aktif, resume manual),
      dari pengalaman user sendiri. Firebase tidak punya masalah ini (RTDB
      Spark selalu nyala).

18. **v1.0.38 — Sinkronisasi Clipboard Multi-Perangkat + Invite (Firebase):**
    - File: `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`,
      `.github/workflows/build-apk.yml`, `app/src/main/AndroidManifest.xml`,
      `SboardApplication.kt` (baru), `sync/ClipboardCrypto.kt` (baru),
      `sync/SyncKeyStore.kt` (baru), `sync/SyncUtils.kt` (baru),
      `sync/ClipboardSyncManager.kt` (baru),
      `ui/settings/ClipboardSyncSection.kt` (baru),
      `SboardPreferences.kt`, `SboardClipboardManager.kt`, `SboardIME.kt`,
      `MainActivity.kt`, `SettingsScreen.kt`, `firebase-database-rules.json`
      (baru), `app/src/test/**/sync/*Test.kt` (baru), `.gitignore`, `README.md`.
    - **Firebase (setup console selesai 2026-12-01):** project "Sboard Clipboard"
      (`sboard-clipboard`), Spark gratis, RTDB `asia-southeast1` (locked mode),
      Auth Google Enabled, App Check Play Integrity Registered, secret repo
      `GOOGLE_SERVICES_JSON` sudah ada (base64, sealed-box). CI decode secret
      ke `app/google-services.json` sebelum langkah Gradle pertama; gagal keras
      kalau secret belum ada. `app/google-services.json` masuk `.gitignore`.
    - **Dependensi:** Firebase BoM 35.2.0 (database, auth,
      appcheck-playintegrity), play-services-auth 22.0.0 (Google Sign-In),
      google-services plugin 4.6.0. Versi dicek ke Google Maven metadata
      2026-12-01 (bukan asumsi). KOREKSI 2026-12-01: artifact `-ktx` sudah
      dihentikan — BoM 35.2.0 tidak memuat `firebase-database-ktx` /
      `firebase-auth-ktx`; pakai artifact utama (lihat entri 19).
    - **Kripto (E2E):** AES-256-GCM per clip (IV acak 12 byte), kunci ruangan
      32 byte; kunci ruangan dibagikan terenkripsi kunci publik RSA-2048
      perangkat anggota (OAEP SHA-256). Kunci privat RSA + kunci master AES
      di Android Keystore; kunci ruangan disimpan envelope-encrypted di
      SharedPreferences. `ClipboardCrypto` murni JCE (java.util.Base64) supaya
      bisa di-unit-test JVM; `SyncKeyStore` membungkus Keystore.
    - **Alur:** Google Sign-In (id token `default_web_client_id`) → ruang
      pribadi `personal_{uid}` dibuat otomatis (meta dulu, baru members/keys —
      Rules mengecek owner terhadap state sebelum tulis) → kunci ruangan
      diambil dari `keys/{uid}` atau dibuat baru. Invite: kode 8 karakter
      (alfabet tanpa 0/O/1/I/L, 24 jam, sekali pakai) di `invites/{code}` +
      `rooms/{id}/invites/{code}` → join request berisi pubKey → owner approve
      → kunci ruangan dikirim terenkripsi → anggota masuk. Revoke: hapus
      member + rotate kunci ruangan (dienkripsi ulang untuk anggota tersisa).
      Perangkat kedua dengan akun yang sama di-auto-approve oleh perangkat
      owner yang online (kalau tidak, perangkat kedua tidak bisa masuk ruang
      pribadinya sendiri).
    - **Sync:** satu `ChildEventListener` di `clips` (`limitToLast(50)`,
      `orderByChild("ts")`), teks saja, maks ~100 KB (aturan PRD awal 10 KB
      dinaikkan atas instruksi koordinator — Rules memvalidasi cipher
      ≤ 140.000 karakter base64). Clip remote ditulis ke clipboard sistem
      (riwayat lokal ikut tercatat lewat listener yang sudah ada); guard
      `lastInjectedText` 10 detik mencegah push-balik (loop). Clip sensitif
      tidak pernah sampai ke SyncManager (return lebih awal di
      `SboardClipboardManager`). Expire 1 jam: prune client-side (maks 1x per
      5 menit). Offline persistence RTDB aktif. Satu room aktif dalam satu
      waktu (pribadi default; pindah room lewat daftar room di Pengaturan).
    - **Rules (`firebase-database-rules.json`):** deny by default. `users/{uid}`
      hanya uid sendiri. `rooms/$roomId` TIDAK punya `.read` di level room
      (supaya `keys/{uid}` tidak bisa dibaca anggota lain) — client memakai
      listener per node (members/joinRequests/owner) dan get() per node
      (name/owner/members). `keys/{uid}` hanya dibaca uid itu sendiri, ditulis
      owner (atau uid sendiri saat keluar). `members/{uid}` ditulis owner
      (atau uid sendiri saat keluar/hapus). `clips` baca/tulis member +
      validasi bentuk (cipher/iv/ts/device). `joinRequests` ditulis pemohon
      atau owner, dibaca owner. `invites/{code}` dibaca semua user login
      (untuk redeem), ditulis owner room. **HARUS diterapkan di console
      (Realtime Database > Rules > Publish) sebelum fitur bisa jalan — saat
      ini console masih locked mode, jadi sync akan permission-denied sampai
      Rules diterapkan.** App Check enforcement untuk RTDB juga diaktifkan
      setelah rilis (App Check > Realtime Database > Enforce).
    - **Dibatasi / ditunda (keputusan koordinator, dicatat di sini):**
      QR pairing perangkat sendiri (PRD §2) DITUNDA ke v1.0.39 — diganti
      auto-approve perangkat sendiri saat perangkat owner online; tanpa itu
      perlu kamera + pustaka QR. Batas clip 100 KB (bukan 10 KB PRD).
    - **Test:** `ClipboardCryptoTest` (round-trip, IV acak, kunci salah,
      tamper cipher/IV, RSA room-key round-trip + kunci salah, teks kosong &
      100 KB) dan `SyncUtilsTest` (format kode invite, expiry, TTL clip).
      Murni JVM, jalan di `testDebugUnitTest` CI.
    - **Catatan integrasi:** `SboardApplication` baru (App Check Play Integrity
      + persistence di `onCreate`, sebelum pemakaian Firebase pertama);
      `ClipboardSyncManager` singleton + refcount start/stop dipakai
      MainActivity dan SboardIME bersama. Debug build (`.debug`) TIDAK bisa
      Google Sign-In (package tidak ada di `google-services.json`) — uji
      sync hanya di APK release.
    - **Pola gagal CI (2026-12-01, run 46606623810):** langkah `Run unit tests`
      (`testDebugUnitTest`) gagal — plugin google-services menjalankan
      `processDebugGoogleServices` dan tidak menemukan client untuk
      `com.sahalos.sboard.debug` ("No matching client found for package name").
      Perbaikan: workflow membuat `app/src/debug/google-services.json` dari
      client release (package_name + ".debug") saat CI, TIDAK di-commit.
      Alternatif yang DITOLAK: mendaftarkan aplikasi debug di console (butuh
      browser + secret baru) dan mengganti test ke `testReleaseUnitTest`
      (meninggalkan varian debug rusak).

  - **Entri 19 — Fix CI: BoM 35.2.0 tidak berisi artifact -ktx (2026-12-01):**
    - **Pola gagal CI (run 46606623810 dan 46608787351, job 142508326063):**
      langkah `Run unit tests` (`testDebugUnitTest`) gagal di
      `:app:checkDebugAarMetadata` — `Could not find
      com.google.firebase:firebase-database-ktx:.` dan `Could not find
      com.google.firebase:firebase-auth-ktx:.` (versi kosong). Bukan unit
      test yang gagal, melainkan resolusi dependensi.
    - **Penyebab pasti (terverifikasi dari POM BoM di Google Maven):**
      Firebase BoM 35.2.0 hanya memuat `firebase-auth` 25.0.0,
      `firebase-database` 23.0.0, `firebase-appcheck-playintegrity` 20.1.0 —
      TIDAK ADA `firebase-database-ktx` / `firebase-auth-ktx`. Artifact
      `-ktx` sudah dihentikan Firebase; ekstensi Kotlin kini di artifact
      utama (terverifikasi dari AAR: `DatabaseKt.class` di
      `com.google.firebase.database`, `AuthKt.class` di
      `com.google.firebase.auth`).
    - **Perbaikan:** `libs.versions.toml` + `app/build.gradle.kts` ganti
      `firebase-database-ktx` → `firebase-database` dan `firebase-auth-ktx`
      → `firebase-auth` (platform BoM tetap). Kode .kt TIDAK diubah — semua
      import Firebase non-ktx, kode memakai `getInstance()`.
    - **Aturan permanen:** JANGAN pakai artifact Firebase `-ktx` lagi;
      selalu cek isi POM BoM di Google Maven sebelum menambah dependensi
      Firebase baru.
    - **Lanjutan 2026-12-01 (run 46609690125, job 142511411917):** setelah
      fix -ktx, CI gagal di `:app:compileDebugKotlin` (15 error, semua di
      `ClipboardSyncManager.kt` + 1 error metadata). Penyebab terverifikasi
      dari log + inspeksi AAR di Google Maven:
      (a) `firebase-auth-25.0.0-api.jar` dikompilasi dengan Kotlin 2.4.0,
      proyek masih Kotlin 2.2.20 ("binary version of its metadata is 2.4.0,
      expected 2.2.0") → naikkan Kotlin ke **2.4.0** (terverifikasi ada di
      Maven Central; AGP 8.13.0, tanpa Hilt/KSP/Room di proyek ini).
      (b) `play-services-auth` **22.0.0 menghapus `GoogleSignIn` /
      `GoogleSignInClient`** (terverifikasi: classes.jar 22.0.0 tidak
      memuatnya) → turunkan ke **21.3.0** (versi yang dipakai docs Firebase
      untuk legacy Google Sign-In). `GoogleSignInOptions` /
      `GoogleSignInAccount` bukan di artifact itu, melainkan di transitive
      `play-services-base` 18.5.0 (terverifikasi dari AAR).
      (c) `SYNC_HISTORY_LIMIT: Long` → `Int` (`limitToLast` minta Int).
      (d) `endAt(Long)` tidak ada overload-nya → `.toDouble()`. Error
      `idToken: Any` dan blok 883-889 adalah cascade dari (b) + (d).
    - **Lanjutan 2026-12-01 (run 46610651535, job 142514718795):** Kotlin
      2.4.0 menjadikan `kotlinOptions.jvmTarget` error keras ("Using
      'jvmTarget: String' is an error. Please migrate to the compilerOptions
      DSL") → migrasi `app/build.gradle.kts` ke `compilerOptions {
      jvmTarget.set(JvmTarget.JVM_17) }`. Peringatan "Gradle 8.13
      deprecated, minimum 8.14.4 di Kotlin 2.5.0" hanya warning di 2.4.0 —
      tidak di-upgrade (perubahan minimal).
    - **Lanjutan 2026-12-01 (run 46611124507, job 142516337560):**
      `compilerOptions` di DALAM blok `android {}` tidak dikenali AGP 8.13
      ("Unresolved reference: compilerOptions") → pindah ke blok top-level
      `kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }`
      setelah blok `android`.
    - **Lanjutan 2026-12-01 (run 46611575917, job 142517880059):** Kotlin
      2.4.0 menjadikan inferensi reified ke intersection type sebagai
      ERROR (dulu warning): `arrayOf(clean, boost, now, ...)` di
      `UserDictionaryDbHelper.kt` (String+Int+Long → `Comparable<*> &
      Serializable`) → beri type argument eksplisit `arrayOf<Any?>(...)`
      di 3 tempat (baris 128, 155, 228). Aturan: `arrayOf` dengan elemen
      bertipe campuran WAJIB pakai type argument eksplisit.

  - **Entri 20 — v1.0.38 RILIS (2026-12-01):**
    - **CI hijau setelah 5 run gagal:** run 46612006847 (commit ee00797)
      conclusion success, job 142519376280. Rantai perbaikan: BoM 35.2.0
      tanpa -ktx → Kotlin 2.4.0 (metadata firebase-auth) → play-services-auth
      21.3.0 (GoogleSignIn dihapus di 22.0.0) → compilerOptions DSL →
      arrayOf<Any?> eksplisit. Semua pola dicatat di entri 19.
    - **Rilis:** versionCode 10038, versionName 1.0.38, commit
      "Release v1.0.38" memicu workflow "Publish tagged release".
      TERVERIFIKASI 2026-12-01 ~16:11 WIB: CI rilis run 46612981240
      success (job 142522666641); release terbit
      https://github.com/arbdevai/sboard/releases/tag/v1.0.38,
      asset Sboard-v1.0.38.apk 5.078.825 byte (4,84 MB) — naik dari
      ~3,2 MB v1.0.37 (+1,6 MB Firebase, sesuai estimasi PRD +1–2 MB).
    - **Masih pending (butuh browser, di luar jangkauan koordinator):**
      (1) terapkan `firebase-database-rules.json` di console (Realtime
      Database > Rules > Publish) — sampai Rules diterapkan, sync
      permission-denied (locked mode); (2) setelah rilis terbit, aktifkan
      App Check enforcement untuk RTDB (App Check > Realtime Database >
      Enforce).
    - **Belum terverifikasi:** smoke test sync 2 HP, latensi p95 <1s,
      App Check enforcement.

  - **Entri 21 — v1.0.39 DIAGNOSIS sign-in bisu + Settings berantakan (2026-12-01, sebelum perbaikan):**
    - **Laporan user (16:17 WIB, setelah instal v1.0.38):** (1) UI/UX Pengaturan
      berantakan, minta di-redesain; (2) setelah pilih akun Gmail di sign-in,
      APK tidak merespons sama sekali — tidak tahu sudah terhubung atau belum,
      log tidak menampilkan apa-apa.
    - **(a) TERBUKTI — ClipboardSyncSection.kt:72-80:** callback launcher
      HANYA menangani `resultCode == Activity.RESULT_OK`. CANCELED / error /
      data null → tidak ada status, toast, atau log sama sekali. Juga
      `getSignInIntent() == null` → UI diam (baris ~95, `if (intent != null)`
      tanpa else). Ini jalur bisu utama kalau pemilih akun dibatalkan/gagal.
    - **(b) TERBUKTI — ClipboardSyncManager.kt handleSignInResult:** `busy`
      TIDAK PERNAH di-set selama round-trip Google → Firebase; tidak ada
      indikator loading saat sign-in.
    - **(c) TERBUKTI — sukses hanya via AuthStateListener:** handleSignInResult
      sukses hanya memanggil `postDone(onDone, true)` + Toast; `signedIn` /
      `email` di uiState hanya di-update `onAuthChanged`. Kalau rantai setelah
      listener macet, UI tetap menampilkan tombol "Masuk dengan Google".
    - **(f) PENYEBAB UTAMA BARU (terverifikasi dari kode + Rules yang
      ter-deploy) — ClipboardSyncManager.kt ensurePersonalRoom:** pengecekan
      keberadaan room memakai `.get()` pada `rooms/$roomId`. Rules yang
      ter-deploy (`firebase-database-rules.json`) TIDAK memberi `.read` di
      level `rooms/$roomId` (hanya per-node di bawahnya, dan semuanya
      mensyaratkan keanggotaan) → untuk ruang pribadi yang BARU (user belum
      anggota) read itu SELALU PERMISSION_DENIED → `createPersonalRoom` tidak
      pernah jalan → room/kunci tidak pernah dibuat → sinkronisasi tidak
      pernah aktif. Satu-satunya jejak: satu baris status kecil
      "Gagal memuat ruang sync: ..." yang mudah terlewat. Perbaikan: cek
      keberadaan room lewat `users/$uid/rooms/$roomId` (node milik sendiri,
      boleh dibaca) — ada → `fetchOwnRoomKey`, tidak ada →
      `createPersonalRoom`. Read lain di path sign-in sudah diperiksa dan
      AMAN: `invites/$code` (.read: auth != null), `keys/$uid` (self),
      `users/$uid/...` (self), `rooms/$roomId/{name,owner,members}` (member).
    - **(g) TERBUKTI — onAuthChanged cabang uid-sama tidak pernah retry:**
      kalau `ensurePersonalRoom` pernah gagal sekali, pemanggilan berikutnya
      dengan uid yang sama langsung return tanpa mencoba lagi.
    - **(d) TERBUKTI — satu-satunya "log" adalah satu baris `uiState.status`**
      di bawah kartu sync (ClipboardSyncSection.kt ~505): mudah terlewat,
      hilang saat di-tap, tanpa riwayat.
    - **(e) default_web_client_id:** CI men-decode secret ke
      `app/google-services.json` (workflow build-apk.yml baris 40-56) dan
      file 2 KB terbaru punya OAuth client web (type 3) → resource
      diperkirakan ter-generate; tidak bisa diverifikasi tanpa build — karena
      itu ditambah pengecekan kosong eksplisit + log saat runtime. Kode
      ApiException dipetakan ke pesan Bahasa Indonesia
      (`SyncUtils.signInErrorMessage`: 10 = konfigurasi/SHA-1, 12501 =
      dibatalkan, 12500 = gagal, 7 = tidak ada koneksi, 8 = Play Services).
    - **Audit Settings (SettingsScreen.kt 1285 baris + ClipboardSyncSection.kt
      550 baris):** nomor seksi di komentar salah (5, 5b, 5, 6, 7); padding
      kartu 16 vs 18 dp; jarak dalam kartu 12/14/16 dp campur; radius tombol
      8/10 dp campur; ukuran judul 13/14/15 sp tanpa sistem; seksi Pembaruan
      memakai kartu bersarang + tint hijau (`#10B981` alpha, tombol
      `#15803D`) + dot warna mentah + glyph "✓" + teks caps "PASANG SEKARANG
      (INSTALL)"; `SyncSwitchRow` duplikat dari `SettingSwitchRow`; seksi
      sync judul ganda (SectionTitle + judul kartu) dan satu tumpukan
      550 baris tanpa pengelompokan.
    - **Rencana v1.0.39 (per bagian, commit + push + CI tiap bagian —
      aturan AGENTS.md 2026-12-01):** Bagian 1 = perbaikan sign-in + log
      sinkronisasi di aplikasi + fix ensurePersonalRoom; Bagian 2 = redesain
      UI/UX Pengaturan; Bagian 3 = rilis v1.0.39. App Check enforcement
      TETAP tidak diaktifkan di rilis ini.

  - **Entri 22 — v1.0.39 Bagian 1 HIJAU + Bagian 2 redesain Pengaturan (2026-12-01):**
    - **Bagian 1 (commit 5b0b597, CI run 46615950300 success):** perbaikan
      sign-in bisu + log sinkronisasi di aplikasi + fix ensurePersonalRoom
      (cek room lewat `users/$uid/rooms/$roomId`, bukan `rooms/$roomId` yang
      ditolak Rules). File: SyncLog.kt (baru), SyncUtils.signInErrorMessage,
      ClipboardSyncManager (signingIn/signInError/lastSignInAt/lastSyncAt,
      semua result code launcher, update signedIn deterministik, retry setup
      room di onAuthChanged), ClipboardSyncSection (header koneksi persisten,
      indikator "Menghubungkan...", error + "Coba lagi", grup Log
      Sinkronisasi + dialog + Salin/Bagikan/Hapus), tes SyncLogTest +
      SyncSignInStateTest + tambahan SyncUtilsTest.
    - **Bagian 2 (redesain Pengaturan — pola visual tunggal):** semua kartu
      radius 16 dp, padding 16 dp, jarak dalam kartu 12 dp; tombol 10 dp;
      judul grup 15sp SemiBold, baris 14sp SemiBold, subjudul 12sp
      onSurfaceVariant; nomor seksi diperbaiki (1-9); kartu tint hijau /
      primaryContainer alpha + border hijau + tombol `#15803D` + dot warna
      mentah + glyph "✓" + teks caps dihapus, diganti warna tema
      (primary/tertiary/error) dan ikon `ic_check`; `SyncSwitchRow`
      (duplikat) dihapus → pakai `SettingSwitchRow` bersama (internal);
      judul ganda seksi sync dihapus; grup sync (Room, Anggota, Permintaan
      Gabung, Invite, Perangkat, Log) dipisah `SyncSubHeader` 12sp Bold +
      pembatas; aksi berbahaya dipisah pembatas dengan tombol warna error;
      kotak pintasan/empty-state pakai surfaceVariant solid (tanpa alpha).
      Perilaku/fitur lain di Pengaturan tidak diubah; tema terang + OLED
      Black tetap jalan.

  - **Entri 23 — v1.0.39 RILIS (2026-12-01):**
    - **Bagian 1 (commit 5b0b597, CI run 46615950300 success):** perbaikan
      sign-in bisu + log sinkronisasi di aplikasi + fix ensurePersonalRoom.
    - **Bagian 2 (commit 4ddd93b0, CI run 46616878255 success):** redesain
      UI/UX Pengaturan + pola visual tunggal.
    - **Rilis:** versionCode 10039, versionName 1.0.39, commit
      "Release v1.0.39" (454e982). TERVERIFIKASI 2026-12-01 ~16:40 WIB: CI
      rilis run 46617900256 success; release terbit
      https://github.com/arbdevai/sboard/releases/tag/v1.0.39, asset
      Sboard-v1.0.39.apk 5.078.825 byte (4,84 MB — sama dengan v1.0.38,
      perubahan hanya kode Kotlin/UI).
    - **Cara user mengetes:** instal v1.0.39 (update dari dalam aplikasi
      atau unduh APK rilis). Pengaturan > Sinkronisasi Multi-Perangkat:
      ketuk "Masuk dengan Google" → pilih akun → selama proses tampil
      "Menghubungkan ke Google..."; sukses → header "Terhubung sebagai
      <email>" + room aktif + terakhir masuk/sinkron; gagal/batal → pesan
      error yang bisa dibaca + tombol "Coba lagi". Semua event tercatat di
      "Log Sinkronisasi" (Lihat Semua / Salin / Bagikan / Hapus). Setelah
      masuk, ruang pribadi dibuat otomatis (fix ensurePersonalRoom) —
      kalau dulu mentok di "Gagal memuat ruang sync", sekarang harusnya
      langsung jadi. App Check enforcement MASIH tidak aktif (tunggu sync
      teruji di HP).
    - **Belum terverifikasi:** smoke test sign-in + sync 2 HP di v1.0.39,
      latensi p95 <1s, App Check enforcement.

  - **Entri 24 — v1.0.40 KOMPATIBILITAS Compose BOM 2026.11.01 (2026-12-01, sebelum update):**
    - **BOM 2026.11.01 mem-pin:** ui/runtime/foundation/animation 1.13.0,
      material3 1.5.0 (terverifikasi dari POM BOM di Google Maven).
    - **Bukan sekadar ganti satu baris.** AAR `ui-android` 1.13.0
      (terverifikasi dari `aar-metadata.properties` di AAR):
      `minCompileSdk=37`, `minCompileMinorSdk=1`,
      `minAndroidGradlePluginVersion=9.1.0`. Jadi wajib: compileSdk 37.1
      (`compileSdk { version = release(37) { minorApiLevel = 1 } }`,
      `compileSdk = 37` saja TIDAK cukup karena minor 0 < 1) + AGP 9.1.0+.
      Dokumentasi rilis (Android Developers Blog Nov '26, diverifikasi via
      pencarian) konsisten: butuh Kotlin 2.2+ dan compileSdk 37.1.
    - **Kotlin TIDAK perlu naik:** runtime 1.13.0 dibangun dengan
      kotlin-stdlib 2.2.20 (terverifikasi dari POM runtime); proyek di
      Kotlin 2.4.0 sudah memenuhi syarat 2.2+. Kotlin 2.4.21 adalah latest
      stabil tapi tidak dibutuhkan — jangan bump tanpa alasan.
    - **AGP 9.1.1** (patch terbaru lini 9.1.x, stabil, terverifikasi di
      Google Maven) + **Gradle 9.1.0** (distribusi terverifikasi HTTP 200).
      AGP 9.1.x butuh Gradle 9.1.x; Gradle 9.1 jalan di JDK 17 (CI memakai
      Temurin 17 — OK).
    - **targetSdk TETAP 36:** tidak ada keharusan dari AAR; menaikkan
      target ke 37 akan mengaktifkan behavior change Android 17 — dihindari
      di rilis ini.
    - **Rencana v1.0.40 (per bagian, commit + push + CI tiap bagian):**
      Bagian 1 = toolchain (AGP 9.1.1 + Gradle 9.1.0 + compileSdk 37.1)
      tanpa ubah BOM — isolasi risiko toolchain; Bagian 2 = BOM 2026.11.01
      + perbaikan breaking change API Compose; Bagian 3 = rilis v1.0.40.
      JANGAN sentuh: sync, Firebase, Rules, App Check enforcement (tetap
      nonaktif), tema.

  - **Entri 24b — v1.0.40 Bagian 1 PERBAIKAN Gradle (2026-12-01):**
    - Run 46621377507 (commit 9824388) GAGAL di langkah unit test dengan
      penyebab pasti dari log: `Minimum supported Gradle version is 9.3.1.
      Current version is 9.1.0.` (plugin com.android.application 9.1.1
      menolak Gradle 9.1.0). Asumsi awal "AGP 9.1.x butuh Gradle 9.1.x"
      SALAH — AGP 9.1.1 menuntut Gradle 9.3.1 minimum. Perbaikan: wrapper
      9.1.0 → 9.3.1 (distribusi terverifikasi HTTP 200). Aturan: jangan
      asumsikan pasangan AGP-Gradle dari nomor minor; baca pesan error
      minimum-version dari AGP itu sendiri.

  - **Entri 24c — v1.0.40 Bagian 1 PERBAIKAN plugin Kotlin (2026-12-01):**
    - Run 46621826891 (commit cd7b40e, Gradle 9.3.1 sudah OK) GAGAL dengan
      penyebab pasti dari log: plugin `org.jetbrains.kotlin.android`
      2.4.0 ditolak AGP 9.1.1 — "The 'org.jetbrains.kotlin.android' plugin
      is no longer required for Kotlin support since AGP 9.0. Solution:
      Remove the 'org.jetbrains.kotlin.android' plugin". Perbaikan: hapus
      `alias(libs.plugins.kotlin.android)` dari app/build.gradle.kts dan
      root build.gradle.kts, hapus entri `kotlin-android` dari
      libs.versions.toml. Plugin `kotlin-compose` dan `kotlin-serialization`
      TETAP dipakai (terpisah dari kotlin.android). Blok top-level
      `kotlin { compilerOptions { ... } }` tetap dipakai (disediakan AGP).
      Aturan: AGP 9.0+ membawa dukungan Kotlin bawaan — jangan pernah
      apply plugin kotlin.android lagi.

  - **Entri 25 — v1.0.40 Bagian 1 HIJAU + Bagian 2 DIAGNOSIS "Sign-in dibatalkan" palsu (2026-12-01):**
    - **Bagian 1 HIJAU:** run 46622453133 success (commit a248604). Rantai
      perbaikan toolchain: Gradle 9.1.0 → 9.3.1 (AGP 9.1.1 menuntut
      minimum 9.3.1) + hapus plugin kotlin.android (AGP 9.0+ punya
      dukungan Kotlin bawaan). AGP 9.1.1 + Gradle 9.3.1 + compileSdk 37.1
      + Kotlin 2.4.0 + targetSdk 36 (tetap).
    - **Laporan user (16:55 WIB, setelah tes v1.0.39 di HP):** SyncLog
      "[16:53:31] Memulai sign-in Google... [16:53:35] Sign-in
      dibatalkan." padahal user TIDAK membatalkan — jeda 4 detik, user
      memilih akun Gmail lalu tidak melakukan apa-apa.
    - **DIAGNOSIS TERBUKTI dari kode:** ClipboardSyncSection.kt:92
      (v1.0.39) — `RESULT_CANCELED` langsung memanggil
      `onSignInCancelled()` TANPA membaca `result.data`. Saat Play
      Services gagal di tengah jalan (mis. konfigurasi OAuth/SHA-1),
      activity sign-in finish dengan CANCELED dan error aslinya
      (ApiException + kode) ada di Intent hasil — tidak pernah dibaca,
      user malah disalahkan ("dibatalkan"). `handleSignInResult` sudah
      bisa mengekstrak ApiException + memetakan kodenya, tapi hanya
      dipanggil saat RESULT_OK.
    - **Perbaikan (Bagian 2):** `SyncUtils.resolveSignInAction`
      (fungsi murni, framework-free, bisa unit-test): Intent ADA →
      PROCESS_DATA apa pun resultCode-nya; Intent TIDAK ADA + CANCELED →
      USER_CANCELLED; selain itu FAILED. `ClipboardSyncManager.
      handleSignInActivityResult` sebagai titik masuk tunggal; callback
      launcher mendelegasikan semua hasil ke sana. ApiException mentah
      juga dicatat ke SyncLog. "Dibatalkan" hanya dipakai dengan bukti
      (CANCELED + tanpa data). Migrasi ke Credential Manager TIDAK
      diperlukan — alur legacy sudah bisa memunculkan error asli begitu
      Intent dibaca. Kehilangan result karena lifecycle BUKAN penyebab
      (result sampai sebagai CANCELED; hanya tidak dibaca).
      `default_web_client_id`: getSignInIntent sudah mengecek kosong +
      log; tidak ada masalah di sisi itu.
    - **Tes:** 6 kasus resolveSignInAction di SyncUtilsTest (OK/CANCELED/
      lain × ada/tidak data) — termasuk CANCELED-dengan-Intent → PROCESS_DATA.

  - **Entri 26 — v1.0.40 Bagian 2 HIJAU + Bagian 3 Settings per-kategori + log terpadu (2026-12-01):**
    - **Bagian 2 HIJAU:** run 46623440074 success (commit 0bdab53).
      Sign-in tidak lagi menulis "dibatalkan" tanpa bukti: Intent hasil
      selalu diteruskan ke handleSignInResult apa pun resultCode-nya.
    - **Bagian 3 (Settings per-kategori):** Pengaturan bukan lagi satu
      halaman scroll panjang. Halaman utama = kartu status IME + daftar 8
      kategori (Tampilan & Tata Letak, Pengetikan & Gestur, Pintasan Teks
      & Template, Papan Klip, Sinkronisasi Multi-Perangkat, Pembaruan
      Aplikasi, Cadangan & Pulihkan, Log); tiap kategori halamannya
      sendiri. Navigasi state-based (`selectedCategoryId` String di
      rememberSaveable + BackHandler), tanpa dependensi navigation-compose
      baru. TopAppBar menampilkan judul + panah kembali di halaman
      kategori. SectionTitle di tiap seksi dihapus (judul sudah di
      TopAppBar). Blok seksi lama tidak diubah isinya — hanya dibungkus
      guard `if (selectedCategory == ...)` supaya tidak ada perilaku
      yang berubah.
    - **Bagian 3 (log terpadu):** halaman Log menampilkan event SyncLog
      (live) + entri crash (CrashLogManager, file) dalam satu daftar,
      dengan Salin/Bagikan/Hapus untuk kedua sumber sekaligus. "Lihat
      Semua" di grup log seksi sync membuka halaman Log (param
      onOpenLogPage di ClipboardSyncSection); dialog log lama dihapus.
      Dialog crash lama dihapus. SyncLog kini dipersist ke file
      `sboard_sync_log.jsonl` (satu JSON per baris, maks 200 entri,
      best-effort — log tidak boleh mematikan app); `SyncLog.init`
      dipanggil dari SboardApplication.onCreate; `clear()` juga menghapus
      file. Tes persistensi round-trip + clear di SyncLogTest.
    - **Jangan:** App Check enforcement tetap nonaktif; sync/Firebase/
      Rules tidak disentuh.

  - **Entri 27 — v1.0.40 Bagian 3 HIJAU + Bagian 4 bump BOM Compose (2026-12-01):**
    - **Bagian 3 HIJAU:** run 46625441079 success (head 06230e79).
      Commit pertama Bag 3 (d280ea98) sempat gagal CI: `compileDebugKotlin`
      — `SettingsScreen.kt:830 No parameter with name 'onOpenLogPage'`.
      Penyebab: `ClipboardSyncSection.kt` (yang membawa parameter
      onOpenLogPage) tidak masuk daftar paths saat push Bag 3, jadi remote
      tidak punya parameternya. Perbaikan: commit 06230e79 hanya berisi
      file itu; CI langsung hijau. Pelajaran: daftar paths push HARUS
      mencakup SEMUA file yang diubah di bagian itu — cek `git status`
      sebelum push, jangan andalkan ingatan.
    - **Bagian 4 (bump BOM):** `compose-bom` 2025.09.00 → 2026.11.01,
      terverifikasi latest/release di Google Maven (maven-metadata.xml,
      POM HTTP 200). Toolchain sudah siap dari Bagian 1 (AGP 9.1.1,
      Gradle 9.3.1, compileSdk 37.1, Kotlin 2.4.0 — runtime Compose 1.13
      dibangun terhadap kotlin-stdlib 2.2.20, jadi 2.4.0 cukup; tidak ada
      bump Kotlin). Risiko breaking API rendah: kode UI tidak memakai
      Material 2, ConstraintLayout, TextFieldValue/BasicTextField, atau
      rememberRipple.

  - **Entri 28 — v1.0.40 Bagian 4 HIJAU + RILIS v1.0.40 (2026-12-01):**
    - **Bagian 4 HIJAU:** run 46626541477 success (commit e3d6cf50).
      Bump BOM saja, tanpa perubahan kode UI — tidak ada breaking change
      API Compose yang perlu diperbaiki (risiko rendah sudah terbukti:
      build + semua unit test hijau).
    - **Rilis v1.0.40:** versionName 1.0.40, versionCode 10040. Isi rilis:
      Compose BOM 2026.11.01 (Compose 1.13.0 / material3 1.5.0) +
      toolchain AGP 9.1.1 / Gradle 9.3.1 / compileSdk 37.1; sign-in tidak
      lagi "dibatalkan" tanpa bukti (error asli dari Intent dibaca);
      Pengaturan per-kategori (8 halaman) + log terpadu SyncLog + crash
      yang dipersist ke file. Fallback versi landing page
      (docs/index.html) diperbarui v1.0.37 → v1.0.40.
    - **Tidak disentuh:** sync, Firebase, Rules, App Check enforcement
      (tetap nonaktif sampai sync dites di HP user), tema.

  - **Entri 29 — Verifikasi rilis v1.0.40 (2026-12-01):**
    - CI rilis run 46627809083 success (commit Release 58c7e72f).
    - Rilis terbit: https://github.com/arbdevai/sboard/releases/tag/v1.0.40
      (published 2026-12-01T10:39:35Z), asset `Sboard-v1.0.40.apk`
      5.122.468 byte (~4,89 MB).
    - APK diunduh dan diverifikasi langsung: manifest berisi versionName
      1.0.40 + versionCode 10040; classes.dex berisi literal kode baru
      Bag 2/3 ("sboard_sync_log.jsonl", "Belum ada event sinkronisasi",
      "Log Sinkronisasi (", "Log dihapus.", "Tampilan & Tata Letak").
      Nama class/method baru tidak ditemukan sebagai teks — wajar, R8
      aktif dan mengobfuscate nama (string literal tidak diacak).
    - Belum terverifikasi: smoke test di HP (sign-in + sync 2 HP,
      Settings per-kategori, log terpadu, updater v1.0.39 → v1.0.40,
      tampilan Compose 1.13) — tetap di tangan user. App Check
      enforcement tetap nonaktif.

  - **Entri 30 — v1.0.41 Bagian 1: palet Pengaturan hitam solid (2026-12-02):**
    - **Keluhan user (screenshot 2026-12-02 ~02:46 WIB):** kartu Pengaturan
      charcoal jelas lebih terang dari background hitam — palet tidak
      konsisten. Akar: MainActivity memakai SboardAppTheme() default =
      isSystemInDarkTheme() (BUKAN tema keyboard); DarkColorScheme surface
      #121212 / surfaceVariant #1E1E1E vs background #000000.
    - **Perbaikan (hanya Pengaturan, tema keyboard tidak disentuh):**
      helper settingsSurface() / settingsSurfaceVariant() /
      settingsCardBorder() / Modifier.settingsOutlineBorder() di
      SettingsScreen.kt — tema gelap: semua permukaan hitam solid
      #000000 + border 1dp outlineVariant; tema terang: tidak berubah.
      Diterapkan ke TopAppBar, 2 kartu hero, 6 kartu kategori, kartu
      daftar kategori, 2 kartu dalam updater, kotak/ baris pintasan
      (surfaceVariant), dan 6 AlertDialog (container hitam + border
      28dp supaya tetap terlihat di atas background hitam). ThemePreviewCard
      TIDAK diubah (preview warna tema keyboard memang harus begitu).
    - **RILIS DITAHAN:** commit "Release v1.0.41" JANGAN dibuat sebelum
      parent konfirmasi — log HP user menunjukkan sign-in gagal
      ApiException kode 10; parent sedang memperbaiki fingerprint SHA-1
      di Firebase + secret GOOGLE_SERVICES_JSON. Build rilis nanti
      otomatis memakai google-services.json baru dari secret.
    - **CI Bagian 1 sempat MERAH (run 46730835956):** compileDebugKotlin —
      `ClipboardSyncSection.kt:109 Unresolved reference 'CardDefaults'`.
      File itu memakai CardDefaults.cardColors() baru tapi tidak
      mengimpornya (import hanya ada di SettingsScreen.kt).
      Perbaikan: tambah `import androidx.compose.material3.CardDefaults`.
      Pelajaran: verify_kotlin_syntax.py TIDAK menangkap unresolved
      reference — kalau memakai simbol Material3 baru di file lain, cek
      import-nya manual (grep pemakaian vs import di file yang sama).

  - **Entri 31 — v1.0.41 Bagian 1 HIJAU + Bagian 2 hapus tombol back (2026-12-02):**
    - **Bagian 1 HIJAU:** run 46731765588 success (commit c3ef781, fix
      import CardDefaults). Palet Pengaturan di tema gelap kini hitam
      solid + border tipis; tema terang tidak berubah.
    - **Bagian 2 (tombol back):** navigationIcon (panah ic_arrow_left)
      dihapus dari TopAppBar SettingsScreen.kt; judul + subjudul halaman
      tetap. Kembali hanya lewat tombol/gesture back sistem Android
      (BackHandler yang sudah ada, selectedCategoryId = null). Tidak ada
      affordance back in-app lain di Pengaturan (panah ic_next di daftar
      kategori itu navigasi maju; "Batal" hanya menutup dialog).
      ic_arrow_left masih dipakai layar keyboard sendiri (Clipboard /
      Emoji picker) — bukan Pengaturan, tidak disentuh.
    - **Rilis v1.0.41 TETAP DITAHAN** sampai parent konfirmasi perbaikan
      fingerprint SHA-1 / secret GOOGLE_SERVICES_JSON selesai.

  - **Entri 32 — v1.0.41 Bagian 2 HIJAU + RILIS v1.0.41 (2026-12-02):**
    - **Bagian 2 HIJAU:** run 46732764246 success (commit a7a9927).
      Tombol back in-app dihapus dari halaman kategori Pengaturan;
      kembali hanya lewat back sistem (BackHandler).
    - **Rilis v1.0.41:** versionName 1.0.41, versionCode 10041. Isi:
      Bagian 1 palet Pengaturan hitam solid + border tipis (tema gelap),
      Bagian 2 hapus tombol back in-app. Fallback versi landing page
      (docs/index.html) diperbarui v1.0.40 → v1.0.41.
    - **KOREKSI SERTIFIKAT RILIS (parent, terverifikasi 2026-12-02
      ~03:00 WIB, dari signing block APK v1.0.37–v1.0.40 langsung):**
      sertifikat yang benar menandatangani APK rilis adalah SHA-1
      30:7B:E9:A3:7F:99:8A:23:FA:D2:BE:3A:B5:EC:55:44:59:A3:1A:6E dan
      SHA-256
      E2:18:27:2A:9E:0F:FC:0A:D8:70:07:EA:77:57:DB:9C:CA:9D:75:86:AE:2D:DD:7A:16:53:13:0E:31:C7:25:4D
      (subject C=ID, O=Arbdev, OU=Mobile, CN=Android App, valid dari
      2026-11-05). Fingerprint yang selama ini tercatat (SHA-1
      2E:5A:EF:F9:93:B1:3D:F7:3D:E1:83:F5:25:6A:FC:8B:98:67:61:80,
      SHA-256
      A0:E9:9A:CB:D3:8A:8C:21:71:E1:D3:AE:8F:4D:77:3D:36:AD:B4:85:66:1B:59:DA:77:AC:73:C7:45:6C:77:B0)
      adalah keystore LAIN yang salah catat — JANGAN lagi dipakai sebagai
      referensi sertifikat rilis. Itulah akar sign-in gagal ApiException
      kode 10 di v1.0.40: fingerprint benar tidak terdaftar di Firebase.
      Perbaikan parent: fingerprint benar ditambahkan ke Firebase Android
      app com.sahalos.sboard (total 4 fingerprint, yang lama tidak
      dihapus); google-services.json baru (1730 byte, 2 Android OAuth
      client: cert_hash 307be9... + 2e5aef...) diunduh dan secret repo
      GOOGLE_SERVICES_JSON diperbarui (verified via GET metadata,
      updated_at 2026-12-01T20:00:20Z). Build rilis v1.0.41 memakai json
      baru ini (CI decode dari secret). Tahan rilis dicabut setelah
      secret diperbarui.
    - **Tidak disentuh:** sync, Firebase, Rules, App Check enforcement
      (tetap nonaktif), tema keyboard, toolchain.

  - **Entri 33 — Verifikasi rilis v1.0.41 (2026-12-02):**
    - CI rilis run 46734022824 success (commit Release e03bcb3f,
      dibuat 2026-12-01T20:07:01Z — SETELAH secret GOOGLE_SERVICES_JSON
      diperbarui 20:00:20Z, jadi build memakai google-services.json
      baru).
    - Rilis terbit: https://github.com/arbdevai/sboard/releases/tag/v1.0.41
      (published 2026-12-01T20:12:51Z), asset `Sboard-v1.0.41.apk`
      5.122.468 byte (~4,89 MB).
    - APK diunduh dan diverifikasi langsung: aapt2 dump badging —
      package com.sahalos.sboard, versionCode 10041, versionName 1.0.41,
      compileSdk 37, targetSdk 36, minSdk 30. apksigner verify
      --print-certs — sertifikat penandatangan SHA-1
      30:7B:E9:A3:7F:99:8A:23:FA:D2:BE:3A:B5:EC:55:44:59:A3:1A:6E dan
      SHA-256
      E2:18:27:2A:9E:0F:FC:0A:D8:70:07:EA:77:57:DB:9C:CA:9D:75:86:AE:2D:DD:7A:16:53:13:0E:31:C7:25:4D
      (CN=Android App, OU=Mobile, O=Arbdev, C=ID) — SAMA dengan
      sertifikat benar yang kini terdaftar di Firebase. Ukuran APK
      identik dengan v1.0.40 (5.122.468) — wajar, perubahan hanya warna
      + hapus satu tombol; manifest + sertifikat membuktikan ini build
      baru.
    - Belum terverifikasi: tes di HP user (palet hitam solid di
      Pengaturan, tidak ada tombol back di halaman kategori, sign-in
      Google + sync 2 HP dengan google-services.json baru, updater
      v1.0.40 → v1.0.41). App Check enforcement tetap nonaktif.

  - **Entri 34 — Flavor legacy Android 5: audit + rencana (Bagian 0, 2026-12-02):**
    - **Keputusan user (2026-12-02 ~13:30 WIB):** Sboard dipisah jadi product
      flavor legacy buat Android 5 (HP user Android 5.1.1 = API 22), di repo
      yang sama, varian modern tidak terganggu. BUKAN turun minSdk global.
      Tambahan user ~13:31 WIB: minSdk varian MODERN turun 30 → 29
      (Android 10, buat HP teman user) — itu **Bagian 1**, dikerjakan SETELAH
      Bagian 0 + lampu hijau parent, rilis v1.0.42. Baru kemudian
      implementasi legacy.
    - **(a) minSdk dependensi — dicek langsung dari AndroidManifest.xml
      AAR-nya (bukan asumsi). Stack modern, lantai = API 24:**
      Compose UI 1.13.0 (ui-android) 24, Material3 1.5.0 24,
      firebase-auth 25.0.0 24, firebase-database 23.0.0 24,
      firebase-appcheck-playintegrity 20.1.0 24, play-services-auth 21.3.0
      21, core-ktx 1.17.0 21, datastore-preferences 1.1.7 19,
      lifecycle-runtime-compose 2.9.4 21, activity-compose 1.11.0 21,
      emoji2 1.5.0 21.
    - **Stack legacy yang lolos API 21 (semua terverifikasi dari AAR):**
      Compose BOM 2025.05.00 → UI-android 1.8.1 (21), Material3 1.3.2
      (material3-android 1.3.0: 21); Firebase BoM 32.8.0 → auth 22.3.1
      (19), database 20.3.1 (14), appcheck-playintegrity 17.1.2 (14);
      activity-compose 1.9.3 (21), lifecycle-runtime-compose 2.8.7 (21),
      ui-tooling 1.8.1 (21, debug). play-services-auth 21.3.0, core-ktx,
      datastore, emoji2, serialization TIDAK perlu downgrade (minSdk ≤21).
      Catatan: firebase-auth 23.x sudah minSdk 23 (23.2.0 terverifikasi 23),
      jadi BoM 33.x TIDAK bisa dipakai legacy — harus BoM 32.8.0 atau pin
      langsung auth 22.3.1 + database 20.3.1. firebase-auth 22.4.0 TIDAK
      ADA (404 di Google Maven).
    - **(b) Pemakaian API di atas 22 di kode — hampir bersih.** Satu-satunya
      pelanggaran: `VibrationEffect.createOneShot` (API 26) di
      SboardIME.kt:1572 → butuh guard runtime di legacy (fallback ke
      `vibrate(long)` yang deprecated). Tidak ada @RequiresApi/@TargetApi,
      tidak ada java.time, NotificationChannel, WindowInsetsController,
      SplashScreen, POST_NOTIFICATIONS, getColor/getDrawable langsung,
      Html.fromHtml, JobScheduler. UpdateManager sudah punya guard
      SDK_INT >= O. Manifest bersih (hanya INTERNET,
      REQUEST_INSTALL_PACKAGES, VIBRATE; roundIcon/hasFragileUserData
      atribut inert di API lama).
    - **Temuan besar: keyboard SELURUHNYA Compose.** SboardIME.kt
      meng-host ComposeView (setContent) + ui/keyboard ~2.487 baris Compose
      + Settings ~2.535 baris Compose = ~6.600 baris UI Compose. Opsi
      "legacy tanpa Compose (View/XML)" DITOLAK — itu rewrite hampir
      seluruh UI. Legacy WAJIB tetap Compose, yaitu 1.8.1.
    - **(c) Toolchain — satu toolchain untuk dua flavor, DENGAN satu
      risiko terbuka.** AGP 9.1.1 TIDAK punya lantai minSdk (minimum
      terdokumentasi: Gradle 9.3.1, Build Tools 36.0.0, JDK 17, KGP
      2.2.10). KGP ≥ 2.2.10 artinya Kotlin TIDAK BISA diturunkan di bawah
      2.2.10 → legacy HARUS build dengan Kotlin 2.4.0 + Compose compiler
      2.4.0 (compiler bawaan KGP sejak Kotlin 2.0). Kompatibilitas
      compiler 2.4.0 vs runtime 1.8.1: tidak ada dokumen resmi yang
      menyatakan batas bawah runtime untuk compiler 2.4.0; semua batas
      bawah yang pernah didokumentasikan (era compiler 1.5.x) berada di
      bawah 1.8.1 → sangat mungkin bisa, TAPI pembuktian akhir = CI build
      flavor legacy (Bagian 2). Kalau CI membuktikan tidak kompatibel,
      fallback-nya modul/repo terpisah dengan toolchain lama (AGP 8 +
      Kotlin 2.1) — mahal, jangan ditempuh sebelum bukti CI.
      Material3 1.3.2 mencakup semua komponen yang dipakai kode
      (AlertDialog, Button, Card, Slider, Switch, TopAppBar incl.
      topAppBarColors yang ada sejak 1.1.0, Linear/CircularProgressIndicator,
      HorizontalDivider) dan semua API foundation/animation yang dipakai
      (mutableFloatStateOf butuh runtime 1.7+ ✓, LazyVerticalGrid,
      detectTapGestures, imePadding, AnimatedContent/togetherWith).
      activity-compose 1.9.3 + lifecycle-runtime-compose 2.8.7 mencakup
      BackHandler, rememberLauncherForActivityResult,
      collectAsStateWithLifecycle, LocalLifecycleOwner.
    - **(d) Firebase buat legacy — dua opsi, rekomendasi: PERTAHANKAN
      (O1).** O1: Firebase BoM 32.8.0 + jalur kripto RSA (di bawah).
      Tanpa bedah source set: yang berubah hanya versi dependensi per
      flavor + SyncKeyStore. O2: sync DIMATIKAN di legacy — APK lebih
      kecil, tanpa risiko Firebase lama, TAPI butuh bedah source set:
      ClipboardSyncManager direferensikan 7 file (SboardIME,
      SboardClipboardManager, ClipboardSyncSection, SettingsScreen,
      MainActivity, ClipboardCrypto, SyncKeyStore) + SboardApplication
      init Firebase. **Keputusan sync (O1 vs O2) menunggu parent/user.**
    - **Kripto legacy (hanya bila O1):** SyncKeyStore memakai
      KeyGenParameterSpec AES-GCM — kunci AES di Keystore baru ada API 23.
      Di API 21-22: ganti master key dengan RSA-2048 di Keystore (ada
      sejak API 18) + bungkus kunci AES ruangan dengan
      RSA/ECB/OAEPWithSHA-1AndMGF1Padding (jalan di API 21; OAEP-SHA256
      baru API 23). Implementasi di dalam SyncKeyStore.kt dengan guard
      SDK_INT, tanpa split source set. Penurunan keamanan (OAEP-SHA1 vs
      SHA256) dicatat eksplisit di kode + STATE.md saat implementasi.
    - **SboardApplication / App Check di legacy:** Play Integrity di HP
      API 22 dengan Play Services purba kemungkinan gagal ambil token —
      enforcement NONAKTIF jadi tidak fatal (verifikasi di HP). Opsi:
      lewati install AppCheckProviderFactory di flavor legacy
      (BuildConfig.FLAVOR). Keputusan bareng O1/O2.
    - **Rust (.so): TIDAK ada perubahan.** cargo-ndk default platform =
      21 (meta.rs); CI memanggil `cargo ndk` tanpa --platform → .so sudah
      API 21. Satu build .so dipakai kedua flavor.
    - **google-services plugin 4.6.0:** tanpa minSdk; google-services.json
      yang sama berlaku buat legacy (applicationId + sertifikat rilis
      sama). Langkah CI "Decode google-services.json" + file debug
      `app/src/debug/google-services.json` tetap berlaku (source set
      debug dipakai semua flavor).
    - **(e) versionCode + nama APK + updater — SKEMA YANG
      DIREKOMENDASIKAN:** versionName SAMA untuk kedua track, rilis
      lockstep (mis. v1.0.43 debut legacy). versionCode legacy = modern +
      50000 (mis. modern 10043 → legacy 60043). Nama APK:
      `Sboard-vX.Y.Z.apk` (modern) + `Sboard-vX.Y.Z-legacy.apk`
      (legacy). **UpdateManager WAJIB diubah:** sekarang ia mengambil
      aset .apk PERTAMA di releases/latest — dengan dua APK, ia harus
      pilih berdasarkan SDK_INT (API < 24 → legacy, selainnya modern) dan
      bila tidak ada aset yang cocok, laporkan UpToDate (jangan tawarkan
      update yang tidak bisa diinstal). Perbandingan versi tetap pakai
      versionName (sama di kedua track). Landing page docs/index.html
      punya logika pilih-apk-pertama yang sama → perlu pilih sadar-API
      (atau dua tombol unduh). Sertifikat rilis sama untuk kedua flavor
      (keystore yang sama) — update lintas flavor tidak akan gagal
      karena sertifikat, hanya karena versionCode (legacy lebih tinggi,
      jadi sideload modern di atas legacy diblokir sebagai downgrade —
      perilaku yang benar).
    - **CI yang harus berubah (Bagian 2-4):** task jadi per-varian
      (`testModernDebugUnitTest` + `testLegacyDebugUnitTest`,
      `lintModernRelease` + `lintLegacyRelease`,
      `assembleModernRelease` + `assembleLegacyRelease`); output APK di
      `apk/modern/release/` + `apk/legacy/release/`; langkah rename +
      publish rilis mengunggah DUA aset; timeout 25 → 40 menit; lint
      NewApi untuk varian legacy harus diperiksa/dijadikan gerbang
      (saat ini abortOnError=false, laporan saja).
    - **Rencana bagian (setelah lampu hijau):** Bag.1 minSdk modern
      30→29, rilis v1.0.42 (sudah diputuskan user). Bag.2 skeleton flavor
      (modern + legacy, minSdk legacy 21, dependensi per flavor, CI dua
      varian) — CI Bag.2 adalah pembuktian kompatibilitas compiler
      2.4.0/runtime 1.8.1; bila gagal, BERHENTI dan putuskan ulang.
      Bag.3 guard API + kripto legacy (+ App Check legacy). Bag.4
      updater + landing page sadar-API. Bag.5 rilis v1.0.43 dua APK +
      smoke test di HP Android 5.1.1 user.
    - **Yang TIDAK diputuskan di sini (menunggu parent/user):** (1) sync
      legacy O1 (pertahankan, Firebase lama + RSA) vs O2 (matikan);
      (2) minSdk legacy 21 (rekomendasi: mencakup 5.0 + 5.1.1, tanpa
      biaya tambahan) vs 22; (3) skema versionCode +50000 & nama
      `-legacy`; (4) App Check di legacy: lewati vs pertahankan.

  - **Entri 35 — v1.0.42: minSdk modern 30 → 29 (Bagian 1, 2026-12-02):**
    - Keputusan user (2026-12-02 ~13:31 WIB): varian UTAMA turun ke
      Android 10 (API 29) supaya HP teman user bisa pakai. BUKAN turun
      minSdk global — flavor legacy Android 5 (Bagian 2-5) tetap jalan
      terpisah setelah ini.
    - Perubahan: `minSdk = 29` di app/build.gradle.kts (targetSdk tetap
      36, compileSdk tetap 37.1). Tidak ada downgrade dependensi —
      lantai dependensi = API 24, jadi 29 aman dari sisi library.
    - Audit API 30+: tidak ada @RequiresApi/@TargetApi di kode;
      satu-satunya pemakaian API di atas 26 adalah
      VibrationEffect.createOneShot (API 26) di SboardIME.kt:1572 —
      aman di 29. Tidak ada java.time, NotificationChannel,
      WindowInsetsController, SplashScreen, POST_NOTIFICATIONS, atau
      pemakaian API 30+ lain. Lint NewApi di CI adalah penentu akhir.

  - **Entri 36 — v1.0.43 Bag.2: skeleton flavor modern + legacy (2026-12-02):**
    - Product flavors `modern` + `legacy` (dimensi `api`) di
      app/build.gradle.kts. applicationId + sertifikat rilis SAMA.
      modern: minSdk 29, versionCode dari defaultConfig. legacy:
      minSdk 21, versionCode = modern + 50000 (60042 saat ini).
    - Dependensi per flavor (gradle/libs.versions.toml): Compose BOM
      modern 2026.11.01 / legacy 2025.05.00; Firebase BOM modern 35.2.0
      / legacy 32.8.0; activity-compose modern 1.11.0 / legacy 1.9.3;
      lifecycle-runtime-compose modern 2.9.4 / legacy 2.8.7. Library
      tanpa versi (ui, material3, firebase-*, ui-tooling-preview)
      di-resolve dari BOM masing-masing varian. ui-tooling debug juga
      per flavor (modernDebug/legacyDebugImplementation) supaya
      versinya mengikuti BOM varian. play-services-auth, core-ktx,
      datastore, emoji2, serialization TIDAK di-downgrade (sama kedua
      flavor). Kotlin TETAP 2.4.0 + Compose compiler 2.4.0 untuk kedua
      varian (AGP 9.1.1 menuntut KGP >= 2.2.10) — CI Bag.2 ini adalah
      PEMBUKTIAN apakah compiler 2.4.0 bisa dipakai dengan runtime
      Compose 1.8.1; bila gagal karena ketidakcocokan compiler/runtime,
      BERHENTI dan laporkan ke parent, jangan jalan pintas.
    - CI (.github/workflows/build-apk.yml): timeout 25 -> 40 menit;
      unit test `testModernDebugUnitTest` + `testLegacyDebugUnitTest`;
      lint `lintModernRelease` + `lintLegacyRelease` (laporan keduanya
      di-upload); build `assembleModernRelease` +
      `assembleLegacyRelease`; artefak APK dari
      `app/build/outputs/apk/*/release/*.apk`. Lint NewApi varian
      legacy WAJIB nol (dibaca tiap push; abortOnError tetap false).
    - BELUM dikerjakan (Bagian 5): langkah rilis "Rename APK with
      version" + "Publish tagged release" masih berasumsi satu APK di
      `app/build/outputs/apk/release/` — wajib dibuat sadar-flavor
      sebelum rilis v1.0.43 (dua aset: Sboard-vX.Y.Z.apk +
      Sboard-vX.Y.Z-legacy.apk).
    - Pelajaran: `verify_kotlin_syntax.py` mendeteksi KSP lewat
      substring "ksp" di file gradle — kata Indonesia "eksplisit"
      memicu false positive. Hindari kata itu di komentar file
      gradle; pakai "tertulis" sebagai gantinya.

  - **Entri 37 — v1.0.43 Bag.2 FIX: konfigurasi per-flavor bentuk string (2026-12-02):**
    - **CI merah (run 46829133429, job 143281539342, commit 3ea8067):**
      script compilation app/build.gradle.kts gagal — `Unresolved
      reference 'modernImplementation'` (baris 118, 123, 129, 141),
      `'legacyImplementation'` (119, 124, 130, 142),
      `'modernDebugImplementation'` (150), `'legacyDebugImplementation'`
      (151). BUKAN masalah dependensi dan BUKAN masalah compiler
      2.4.0 vs runtime 1.8.1 — build gagal di compile script, sebelum
      compile Kotlin.
    - **Penyebab pasti:** Kotlin DSL TIDAK menghasilkan accessor untuk
      konfigurasi per-flavor (Groovy bisa, Kotlin tidak). AGP hanya
      men-generate accessor untuk konfigurasi standar
      (implementation, debugImplementation, ...).
    - **Perbaikan:** semua 10 pemanggilan diubah ke bentuk string,
      mis. `"modernImplementation"(libs.androidx.activity.compose)`,
      `"legacyImplementation"(platform(...))`. Nama flavor, dependensi,
      dan versi TIDAK berubah.
    - **Bonus:** warning `jniLibs.srcDirs` deprecated di baris 62
      diatasi dengan menghapus blok sourceSets — `src/main/jniLibs`
      sudah lokasi default jniLibs AGP, jadi tanpa perubahan perilaku
      (bukan menebak API `directories` yang baru).
    - **Aturan permanen:** di Kotlin DSL, konfigurasi hasil flavor /
      build-type WAJIB bentuk string; jangan pernah tulis
      `modernImplementation(...)` polos. Dicatat juga di AGENTS.md.
    - **Lanjutan (run 46831102395, commit 2b146b16):** bentuk string
      lolos compile script, tapi gagal di langkah unit test —
      `Configuration with name 'modernDebugImplementation' not found`
      (baris 148). Penyebab: AGP 9 membuat konfigurasi
      flavor+buildType (modernDebugImplementation, dst.) BELAKANGAN
      (saat varian dibuat, setelah evaluasi project), sementara
      konfigurasi per-flavor saja (modernImplementation) sudah ada
      saat blok dependencies dievaluasi. Perbaikan: ui-tooling jadi
      `debugImplementation` biasa (tanpa versi, ikut BOM) — versi
      tetap per varian karena platform() di modern/legacyImplementation
      men-constrain graph variannya masing-masing (mekanisme yang sama
      seperti implementation(ui)). Aturan: JANGAN pakai konfigurasi
      `<flavor><BuildType>Implementation` di blok dependencies;
      untuk dependensi debug tanpa versi yang ikut BOM, pakai
      debugImplementation biasa.
    - **Bag.2 HIJAU (run 46831965523, commit f17c5f2d, 2026-12-02):**
      `testModernDebugUnitTest` + `testLegacyDebugUnitTest` lolos,
      `lintModernRelease` + `lintLegacyRelease` jalan,
      `assembleModernRelease` + `assembleLegacyRelease` sukses.
      **Pembuktian toolchain SELESAI: Kotlin 2.4.0 + Compose compiler
      2.4.0 BISA build runtime Compose 1.8.1 (legacy)** — risiko terbuka
      dari Bagian 0 tertutup, tidak perlu fallback modul/repo terpisah.

  - **Entri 38 — v1.0.43 Bag.3: guard API + kripto legacy + App Check legacy dilewati (2026-12-02):**
    - **Guard getar:** `SboardIME.triggerHaptic()` — `VibrationEffect.createOneShot`
      (API 26) kini di-guard `SDK_INT >= O`, fallback `vibrate(18L)` di API < 26.
      Satu-satunya pemakaian vibrate() di kode.
    - **TEMUAN AUDIT YANG TERLEWAT di entri 34 (dua pelanggaran API > 22 lagi):**
      (a) `java.util.Base64` baru ada API 26 — `ClipboardCrypto` (object init)
      akan NoClassDefFoundError di API 21-22 saat pertama disentuh, sync
      (dan apa pun yang menyentuh ClipboardCrypto) crash. Perbaikan: Base64
      standar (RFC 4648) ditulis ulang murni Kotlin di ClipboardCrypto —
      byte-identik dengan `java.util.Base64.getEncoder()` (tanpa
      `android.util.Base64` supaya unit test JVM tetap jalan). Tes baru:
      vektor RFC 4648 + bandingkan dengan java.util.Base64 di JVM + round-trip
      acak + input invalid melempar.
      (b) `KeyGenParameterSpec` + `KeyProperties` baru ada API 23 — jalur
      pembuatan pasangan kunci RSA di `SyncKeyStore` juga akan
      NoClassDefFoundError di API 21-22 (dan `catch (Exception)` tidak
      menangkap Error). Perbaikan: di API < 23 pakai `KeyPairGeneratorSpec`
      (API 18+). Cabang legacy TIDAK mereferensikan `KeyProperties` sama
      sekali (pakai literal "RSA"/"AES").
    - **Kripto legacy (O1):** master key AES Keystore tidak ada di API 21-22 →
      kunci AES-256 acak dibungkus kunci publik RSA perangkat
      (RSA/ECB/OAEPWithSHA-1AndMGF1Padding) dan hasil bungkusannya disimpan di
      SharedPreferences (`master_key_wrapped`); kunci privat RSA tetap di
      Keystore. `getOrCreateMasterKey()` tetap mengembalikan SecretKey, jadi
      `storeRoomKey`/`getRoomKey` tidak berubah.
    - **Pertukaran kunci ruangan legacy:** `ClipboardCrypto` dapat varian
      OAEP-SHA1 (`encrypt/decryptRoomKey(..., useSha1)`; default false =
      modern tetap SHA-256). Flag `oaepSha1` dibawa di join request +
      members (dibaca/ditulis di `ClipboardSyncManager`: requestJoin,
      approve, revoke/rotate, createPersonalRoom, fetchOwnRoomKey,
      attachKeyListener). Rules ter-deploy MENGIZINKAN child tambahan
      (hasChildren hanya mensyaratkan keberadaan, tanpa $other:false) —
      TIDAK perlu ubah Rules. Penurunan keamanan OAEP-SHA1 dicatat eksplisit
      di KDoc ClipboardCrypto + SyncKeyStore + STATE.md ini.
    - **App Check:** `SboardApplication` melewati
      `installAppCheckProviderFactory` bila `BuildConfig.FLAVOR == "legacy"`.
      Modern tidak berubah. Enforcement RTDB nonaktif, jadi tidak ada celah
      baru.
    - **Yang TIDAK berubah:** perilaku modern (semua jalur legacy di-guard
      SDK_INT < M / BuildConfig.FLAVOR), bentuk data RTDB lama (field baru
      default false), Rules.
    - **Bag.3 HIJAU (run 46833689738, job 143296778075, commit 31d31365, 2026-12-02):**
      `testModernDebugUnitTest` + `testLegacyDebugUnitTest` lolos (termasuk
      6 tes baru: vektor RFC 4648 + bandingkan java.util.Base64 + round-trip
      OAEP-SHA1 + gagal silang SHA1/SHA256), lint kedua varian jalan,
      assemble kedua varian sukses.
    - **Catatan:** artefak laporan lint TIDAK ter-upload di run ini —
      nama berkas lint sebenarnya `lint-results-legacyRelease.html`
      (camelCase varian), sedangkan langkah upload di workflow masih
      mencari `lint-results-legacy-release.html` (bug dari Bag.2, nama
      lama pra-flavor). Laporan NewApi legacy belum bisa dibaca dari
      artefak; diperbaiki di Bag.4 (betulkan path upload) supaya gerbang
      NewApi bisa diverifikasi. Satu-satunya warning di log lint adalah
      anjuran AGP soal compileSdk 37.1 (sudah ada sejak v1.0.40).

  - **Entri 39 — v1.0.43 Bag.4: updater + landing page + workflow rilis sadar-API (2026-12-02):**
    - **UpdateManager (in-app):** `checkForUpdates()` kini memilih aset
      berdasarkan FLAVOR yang terpasang (`BuildConfig.FLAVOR`), bukan
      SDK_INT semata — penyimpangan sadar dari brief, dengan alasan di
      komentar kode: SDK_INT hanya proxy; kalau APK legacy di-sideload di
      HP API >= 29, pilihan SDK akan mengambil APK modern (versionCode
      10043 < 60043 → installer menolak sebagai downgrade), pilihan
      flavor mengambil legacy (benar). Untuk perangkat target (API 22
      legacy, API 29 modern) hasilnya sama. Bila tidak ada aset cocok →
      UpToDate. Perbandingan versi tetap versionName (sama di kedua track).
    - **Workflow rilis:** langkah "Rename APK with version" + "Publish
      tagged release" dibuat sadar-flavor — modern →
      `Sboard-${TAG}.apk`, legacy → `Sboard-${TAG}-legacy.apk`, publish
      memakai glob `app/build/outputs/apk/*/release/*.apk` (dua aset).
      Path lama `app/build/outputs/apk/release/` sudah tidak ada sejak
      Bag.2. `generate_release_notes.py` tidak menyebut nama APK — tidak
      diubah.
    - **Bonus (bug Bag.2):** path artefak lint dibetulkan ke nama berkas
      sebenarnya (`lint-results-modernRelease.html` /
      `lint-results-legacyRelease.html`, camelCase) supaya laporan lint —
      termasuk gerbang NewApi legacy — benar-benar ter-upload mulai run
      ini.
    - **Landing page (docs/index.html):** tombol unduh memilih aset
      berdasarkan User-Agent pengunjung — Android < 10 → legacy
      (Android 5–9 tidak bisa pakai modern minSdk 29), Android >= 10 /
      bukan Android → modern. Diverifikasi dengan node (5 kasus UA:
      5.1.1→legacy, 9→legacy, 10→modern, 14→modern, desktop→modern).
      Fallback hardcode v1.0.41 (modern saja) tidak diubah — tidak ada
      aset legacy v1.0.41. Teks LANGKAH 1 menyebut kedua nama berkas.

  - **Entri 40 — v1.0.43 Bag.4b: 7 temuan NewApi legacy → NOL (2026-12-02):**
    - **Asal temuan:** laporan lint legacy run Bag.4 (46834893910, artefak
      lint akhirnya ter-upload berkat perbaikan path di Bag.4) menunjukkan
      7 NewApi — gerbang yang wajib nol (entri 36). Modern: 0 NewApi.
      (14 "error" di laporan = 7 NewApi + 2 AppLinkUrlError + 5 LongLogTag;
      dua terakhir sudah ada sebelum flavor, di luar scope.)
    - **Perbaikan:**
      (1) `SboardClipboardManager.onPrimaryClipChanged`: `ClipDescription.
      getExtras()` baru API 24 (+ `BaseBundle.getBoolean` API 22) → guard
      `SDK_INT >= N`. Perilaku legacy: klip sensitif tidak bisa dideteksi
      di API 21-23 (extra tidak ada) → akan terekam di riwayat; dicatat
      eksplisit di komentar kode.
      (2) `UpdateManager.downloadApk`: `URLConnection.getContentLengthLong`
      baru API 24 → `getContentLength().toLong()` di API < 24.
      (3) `UpdateManager.isSignedBySameKey`: `PackageInfo.signingInfo` +
      `SigningInfo.apkContentsSigners` baru API 28 → helper baru
      `signerFingerprints(apkFile?)` yang di API < 28 memakai
      `signatures` + `GET_SIGNATURES` (deprecated tapi jalan).
      Tanpa ini, ketiganya NoSuchMethod/NoSuchField di API 21-23/27:
      (1) crash tiap clipboard berubah, (2) updater gagal unduh,
      (3) updater menolak semua APK (fail-closed).
    - **Yang TIDAK diubah:** perilaku modern (semua jalur baru di-guard
      SDK_INT), AppLinkUrlError + LongLogTag (sudah ada, di luar scope).
    - **Bag.4 HIJAU (run 46834893910, commit 0048d0b7, 2026-12-02).**
    - **Bag.4b HIJAU (run 46836057242, commit 9613e71, 2026-12-02):**
      laporan lint legacy run ini menunjukkan **NewApi = 0** (modern juga
      0) — gerbang NewApi legacy TERTUTUP. 7 temuan dari Bag.4 resmi nol.

  - **Entri 41 — v1.0.43 RILIS (2026-12-02):**
    - versionName 1.0.43 kedua flavor; versionCode modern 10043, legacy
      60043 (legacy = modern + 50000). Commit "Release v1.0.43" memicu
      workflow "Publish tagged release" (dua aset).
    - Isi rilis: flavor legacy Android 5 (minSdk 21, Compose 1.8.1 +
      Firebase BoM 32.8.0, kripto RSA/OAEP-SHA1, App Check dilewati) +
      minSdk modern 29 (dari v1.0.42) + updater & landing page sadar-API.
    - **TERVERIFIKASI (CI rilis run 46837075671 success, commit e522cf05):**
      release https://github.com/arbdevai/sboard/releases/tag/v1.0.43
      terbit (bukan draft/prerelease) dengan DUA aset:
      `Sboard-v1.0.43.apk` 5.138.852 byte (modern, versionCode 10043,
      minSdk 29, targetSdk 36) + `Sboard-v1.0.43-legacy.apk` 2.786.412
      byte (legacy, versionCode 60043, minSdk 21, targetSdk 36).
      Keduanya package `com.sahalos.sboard`, `apksigner verify` exit 0,
      sertifikat SAMA dengan yang terdaftar di Firebase (SHA-1
      30:7B:E9:A3:... / SHA-256 E2:18:27:2A:... — subjek C=ID, O=Arbdev,
      OU=Mobile, CN=Android App). Verifikasi via aapt2 + apksigner
      (skrip ~/workspace/sboard-coord/verify_release.py).
      Catatan: parser Signing Block v2 tulisan tangan di skrip verifikasi
      sempat salah hitung nesting signer (sertifikat yang diekstrak bukan
      DER) — diganti apksigner resmi.
    - **Belum terverifikasi (tugas user):** smoke test di HP Android 5.1.1
      (instal legacy, keyboard jalan, sign-in + sync, updater) + HP
      Android 10 teman user (instal modern, updater v1.0.42 → v1.0.43).
      Landing page GitHub Pages (pilih APK sadar-UA) terverifikasi
      logikanya via node, belum dicek live di browser.

  - **Entri 42 — v1.0.44 HOTFIX: legacy tidak bisa diinstal di HP 32-bit (2026-12-02):**
    - **Insiden (laporan user 2026-12-02 ~15:41 WIB):** legacy v1.0.43
      "gak terpasang" di Samsung Galaxy J1 Ace SM-J111F (Android 5.1.1,
      Spreadtrum SC9830 = Cortex-A7 32-bit, ABI armeabi-v7a).
    - **Penyebab (terverifikasi parent dari APK rilis langsung, aapt2 +
      apksigner):** `native-code: 'arm64-v8a' 'x86_64'` SAJA — APK berisi
      lib/ hanya untuk 64-bit (libsboard_core.so Rust +
      libandroidx.graphics.path.so + libdatastore_shared_counter.so).
      Installer Android menolak APK yang berisi native lib tapi tidak
      ada yang cocok dengan ABI perangkat
      (INSTALL_FAILED_NO_MATCHING_ABIS). minSdk 21 ADA dan v1 JAR
      signing ADA — keduanya bukan penyebab. APK modern punya masalah
      yang sama (HP Android 10 32-bit akan kena juga).
    - **Perbaikan (commit 476f12a, CI 46843846681 SUCCESS):**
      `rustup target add armv7-linux-androideabi` + `cargo ndk -t
      arm64-v8a -t armeabi-v7a -t x86_64 --platform 21` di
      .github/workflows/build-apk.yml, dan `abiFilters` tambah
      "armeabi-v7a" di app/build.gradle.kts. Ketiga native lib ternyata
      membawa .so armeabi-v7a dari AAR-nya masing-masing (tidak perlu
      alternatif) — yang kurang hanya target Rust + filter ABI.
      Diterapkan ke KEDUA varian (biaya satu target Rust tambahan).
    - **Terverifikasi dari APK artefak CI run 46843846681 (bukan klaim):**
      kedua APK `native-code: 'arm64-v8a' 'armeabi-v7a' 'x86_64'` dan
      lib/armeabi-v7a/ berisi ketiga .so; legacy minSdk 21, modern
      minSdk 29; legacy v1 true + v2 true, modern v2 true.
    - **Catatan signing:** APK modern v1=false (v1 JAR signing tidak ada)
      — perilaku bawaan AGP, BUKAN cacat: AGP melewati v1 bila minSdk
      >= 24 karena v1 hanya dibutuhkan API < 24. Modern (minSdk 29)
      cukup v2. Legacy (minSdk 21) tetap v1+v2 seperti seharusnya.
      Terverifikasi sama di APK rilis v1.0.43 maupun artefak CI v1.0.44.
    - **Rilis v1.0.44 (commit 869c90b, CI 46844630293 SUCCESS):**
      versionName 1.0.44 kedua flavor; versionCode modern 10044,
      legacy 60044. Release
      https://github.com/arbdevai/sboard/releases/tag/v1.0.44 terbit
      (bukan draft/prerelease) dengan DUA aset, terverifikasi dari
      berkas rilis langsung (aapt2 + apksigner + unzip -l):
      `Sboard-v1.0.44.apk` 5.401.253 byte (modern, 10044, minSdk 29) +
      `Sboard-v1.0.44-legacy.apk` 2.936.738 byte (legacy, 60044,
      minSdk 21). Keduanya package `com.sahalos.sboard`,
      native-code mencakup armeabi-v7a, ketiga .so ada di
      lib/armeabi-v7a/, sertifikat SAMA dengan yang terdaftar di
      Firebase (SHA-1 30:7B:E9:A3:... / SHA-256 E2:18:27:2A:...).
    - **Belum terverifikasi (tugas user):** instal legacy v1.0.44 di
      J1 Ace (ini yang gagal di v1.0.43) + keyboard, sign-in + sync,
      updater; instal modern di HP Android 10 teman user (updater
      v1.0.43 → v1.0.44).
  - **Entri 43 — Redesign landing page + update konten v1.0.44 (2026-12-02):**
    - **Latar:** user memilih "Redesain tampilannya juga" — isi
      `docs/index.html` sudah basi (fallback unduh v1.0.41, fitur
      nyebut v1.0.35, riwayat rilis berhenti di v1.0.35 sebagai
      TERBARU, ukuran APK ±3,2 MB, syarat Android 11).
    - **Desain:** aksen amber (#b97a08/#ffb224) diganti aksen biru
      aplikasi dari `ui/theme/Color.kt` (#1A73E8 terang / #60A5FA
      gelap); mode gelap halaman kini solid black #000000 dengan
      panel #121212 (mengikuti Settings v1.0.41); tambah kicker
      section, pill eyebrow "Versi terbaru v1.0.44" di hero, kartu
      varian modern vs legacy. Demo keyboard interaktif dan logika
      tombol unduh sadar-API (Bag.4 v1.0.43) TIDAK diubah — hanya
      fallback-nya. Tanpa framework berat, tetap satu file.
    - **Konten:** semua versi → v1.0.44 (fallback unduh modern +
      legacy, meta description, hero, kotak unduh, komentar JS);
      fitur +3 kartu (sinkronisasi clipboard, Pengaturan 8 kategori,
      varian legacy); seksi baru "Varian Legacy (Android 5–9)" +
      link nav; riwayat rilis kini v1.0.44 TERBARU, v1.0.43, v1.0.42,
      v1.0.41, v1.0.40 (v1.0.36 TIDAK ditampilkan — versi itu salah
      mengunci tema dan tidak boleh dipakai); ukuran APK modern
      ±5,4 MB, legacy ±2,9 MB; syarat Android 10+ (legacy 5+).
    - **Verifikasi lokal (bukan klaim):** grep `v1.0.41|v1.0.35|
      v1.0.36|3,2 MB` = 0 (sisa satu `v1.0.41` di entri riwayat
      rilis — konteks historis yang benar); tag HTML seimbang
      (html.parser, 0 error); semua id yang dipakai JS ada; kedua
      blok `<script>` lolos `node --check`; `js-download`,
      `needsLegacyApk`, `releases/latest`, `applyRelease` utuh.
  - **Entri 44 — v1.0.45 Bag.1: pintasan teks tidak tersimpan di Android 10 — UPSERT SQLite (2026-12-02):**
    - **Latar:** user melaporkan pintasan teks/template tidak bisa disimpan
      di Android 10 (API 29), padahal di Android 14 normal.
    - **Penyebab (terverifikasi parent):** `UserDictionaryDbHelper`
      memakai sintaks UPSERT `INSERT ... ON CONFLICT(...) DO UPDATE`
      di 3 tempat (learnWord, importWord, addOrUpdateShortcut). UPSERT
      butuh SQLite >= 3.24, sedangkan Android API <= 29 membundel
      SQLite 3.22 (API 29 = 3.22) → `near "ON": syntax error`, ditelan
      try/catch (hanya Log.e). Kena SEMUA API <= 29: seluruh legacy +
      modern di Android 10; kata yang dipelajari ikut gagal tersimpan.
    - **Perbaikan:** ketiga UPSERT diganti `insertWithOnConflict(
      CONFLICT_REPLACE)` (jalan di semua versi SQLite). Semantik gabung
      dipertahankan dengan baca-dulu-lalu-tulis di Kotlin: learnWord
      mengakumulasi frekuensi, importWord mengambil nilai terbesar,
      addOrUpdateShortcut menimpa expansion/created_at (identik karena
      shortcut adalah PRIMARY KEY). Metode tulis kini mengembalikan
      Boolean; engine hanya mengisi cache in-memory kalau tulis DB
      berhasil (dulu cache selalu diisi walau tulis gagal — pintasan
      seolah jalan di sesi itu lalu hilang); dialog Simpan menampilkan
      Toast "Gagal menyimpan pintasan, coba lagi." bila gagal.
    - **Temuan kedua:** `PassiveSuggestionEngine.init` hanya dipanggil
      dari SboardIME — kini juga dipanggil di `SboardApplication.
      onCreate` (sebelum early-return Firebase), supaya Settings yang
      dibuka sebelum keyboard pernah jalan tetap bisa simpan.
    - **Tes regresi:** `UserDictionarySqlTest` (JUnit biasa, tanpa
      Robolectric — Robolectric memakai SQLite modern sehingga tes
      round-trip di sana akan lolos walau kodenya masih UPSERT; yang
      ditangkap adalah sintaksnya): tidak ada UPSERT di seluruh
      `src/main/java`, helper memakai insertWithOnConflict +
      CONFLICT_REPLACE, ketiga metode tulis mengembalikan Boolean.
      Batasan dicatat jujur di KDoc tes: perilaku tulis-baca di
      perangkat diverifikasi lewat smoke test HP Android 10.
    - **Verifikasi lokal (bukan klaim):** grep `ON CONFLICT ...
      DO UPDATE/NOTHING` di `app/src/main/java` = 0.
  - **Entri 45 — v1.0.45 Bag.2: kode invite tidak bisa di-generate — tulis RTDB menggantung (2026-12-02):**
    - **Latar:** user melaporkan tombol "Buat Kode Invite" tidak merespon
      sama sekali. Jawaban diagnostik user (2026-12-02 ~18:01 WIB):
      (1) room SUDAH aktif, (2) tidak ada pesan apa pun saat ditekan,
      (3) terjadi di Android 14 MAUPUN Android 10.
    - **Koreksi diagnosis:** teori silent early-return (`activeRoomId
      ?: return` / `uid ?: return`) BUKAN penyebab — room aktif berarti
      keduanya terisi, dan ini bukan soal API. Bukti penentu: `setStatus`
      TAMPIL di UI dan masuk SyncLog — jadi kalau server MENOLAK tulisnya
      (mis. Rules PERMISSION_DENIED), user PASTI melihat "Gagal membuat
      kode invite: ...". User tidak melihat apa-apa → NEITHER callback
      (`addOnSuccessListener`/`addOnFailureListener` di `updateChildren`)
      pernah jalan → tulis tidak pernah mendapat jawaban server. Dugaan
      terkuat: koneksi RTDB tidak terbentuk (dengan persistence aktif,
      tulis antre lokal dan menunggu ack selamanya), ATAU room hanya
      aktif secara lokal (`activateRoom` dari kunci Keystore tanpa
      konfirmasi server). TIDAK ADA listener `.info/connected` di
      codebase — aplikasi buta soal status koneksi; `createInvite` juga
      tanpa satu pun entri SyncLog.
    - **Perbaikan:** (a) SyncLog di `createInvite` — saat mulai (room),
      sukses (kode), gagal (error persis), dibatalkan (alasan); (b)
      timeout 15 detik: bila tidak ada callback, reset `busy` dan
      `setStatus("Tidak ada respon dari server ...")`; callback
      terlambat diabaikan via `AtomicBoolean` + nomor urut percobaan
      (`inviteSeq`); (c) listener `.info/connected` dipasang di
      `start()` (dilepas di `stop()`), statusnya masuk `SyncUiState.
      rtdbConnected` dan ditampilkan di header seksi sinkronisasi
      ("Server: Terhubung / Tidak terhubung / Memeriksa koneksi...") +
      dicatat di SyncLog setiap kali berubah; (d) URL database dicatat
      di SyncLog saat startup (`SboardApplication`: `RTDB:
      <reference>`); (e) tombol "Buat Kode Invite" dinonaktifkan bila
      belum sign-in / belum ada room aktif / sedang memproses; (f)
      pesan error early-return tetap ditambahkan sebagai pertahanan
      (belum sign-in / belum ada room aktif).
    - **Jalur sukses diperiksa ulang terhadap Rules:** multi-path update
      (`invites/$code` + `rooms/$roomId/invites/$code`) lolos untuk
      pemilik room yang sudah ada — field lengkap sesuai `.validate`,
      `.write` owner == auth.uid di kedua path. TIDAK ADA perubahan
      Rules (menyangkut keamanan sync).
    - **Verifikasi di HP (tugas user):** tekan "Buat Kode Invite" →
      kode muncul, ATAU pesan error/timeout yang jelas, ATAU indikator
      "Server: Tidak terhubung ke server" yang memastikan diagnosis
      koneksi. Log Pengaturan → SyncLog kini mencatat percobaan invite
      dan perubahan koneksi.
  - **Entri 46 — v1.0.45 RILIS (2026-12-02):**
    - **Isi:** hotfix dua bug (Bag.1 entri 44 + Bag.2 entri 45).
      versionName 1.0.45 kedua flavor; versionCode modern 10045,
      legacy 60045. Commit rilis `e856a3b1`, CI 46869495960 SUCCESS.
    - **Rilis terbit (terverifikasi dari berkas rilis langsung):**
      `Sboard-v1.0.45.apk` 5.417.641 byte (modern, minSdk 29,
      targetSdk 36) + `Sboard-v1.0.45-legacy.apk` 2.936.311 byte
      (legacy, minSdk 21, targetSdk 36); keduanya native-code
      mencakup armeabi-v7a (ketiga .so ada di lib/armeabi-v7a/) dan
      sertifikat sama dengan yang terdaftar di Firebase (SHA-1
      30:7B:E9:A3:..., SHA-256 E2:18:27:2A:...).
    - **Catatan CI:** run Bagian 1 (46867234727) berstatus cancelled —
      bukan gagal — karena push Bagian 2 masuk saat run masih berjalan
      dan workflow membatalkan run lama; kode Bagian 1 termasuk di tree
      Bagian 2 dan terverifikasi oleh run Bagian 2 (46867868721 SUCCESS).
      Poller CI rilis sempat terputus (SIGTERM) saat run masih berjalan;
      status akhir dicek langsung via API: completed/success.
    - **Belum terverifikasi (tugas user):** Bug 1 — buat pintasan di HP
      Android 10 → tutup Settings → buka lagi → pintasan masih ada;
      Bug 2 — tekan "Buat Kode Invite" → kode muncul, ATAU pesan
      error/timeout yang jelas, ATAU indikator "Server: Tidak terhubung
      ke server".
  - **Entri 47 — v1.0.46 Bag.1: deadlock pembuatan room pribadi (2026-12-02):**
    - **Bukti (log HP user, akun sahalpanglima@gmail.com, v1.0.45):** RTDB URL
      benar (asia-southeast1); koneksi "Tidak terhubung" lalu "Terhubung ke
      server RTDB." (teori koneksi putus GUGUR); sign-in berhasil; lalu
      "Room: Ruang pribadi belum ada, membuat baru..." → "Status: Gagal
      membuat ruang sync: Firebase Database error: Permission denied".
    - **Penyebab:** node room SUDAH ADA di server dengan `owner` == uid
      panglima (percobaan pembuatan sebelumnya berhenti di tengah — meta
      berhasil, `updateChildren` kedua tidak pernah selesai), TAPI
      `users/$uid/rooms/$roomId` TIDAK ADA. Setiap login:
      `ensurePersonalRoom` melihat mapping tidak ada → `createPersonalRoom`
      → `setValue(meta)` → ditolak Rules `rooms/$roomId/owner`
      (`!data.exists() && newData.val() == auth.uid`) → deadlock permanen.
      Tanpa room aktif, `createInvite` early-return dan tombol nonaktif —
      itulah kenapa invite "tidak merespon" di Android 14 maupun 10.
    - **Perbaikan:** `createPersonalRoom` memakai API callback
      `setValue(meta) { error, _ -> }` (bukan Task) supaya kegagalan membawa
      `DatabaseError` dengan kode — API Task hanya memberi
      `DatabaseException` yang pesannya tidak membawa kode
      (`DatabaseError.fromException` selalu mengembalikan
      `USER_CODE_EXCEPTION`, diverifikasi dari sumber SDK
      firebase-android-sdk). Bila kode == PERMISSION_DENIED (-3), lanjutkan
      ke `updateChildren` kedua (members/keys/mapping) lewat helper baru
      `writeRoomMembership(...)` yang dipakai dari dua jalur (sukses setValue
      + fallback); error lain tetap tampil sebagai error. Rules ketiga path
      kedua lolos bila owner == auth.uid (members/keys) dan auth.uid == $uid
      (users). TIDAK ADA perubahan Rules.
    - **Keamanan:** membuat kunci room baru di jalur ini AMAN — dalam keadaan
      deadlock tidak ada perangkat yang bisa mengaktivasi room (aktivasi
      butuh mapping `users/$uid/rooms/$roomId` yang justru tidak ada),
      jadi tidak ada perangkat yang menyimpan kunci lama.
    - **Tes:** `SyncUtils.isPermissionDeniedCode(code)` murni + konstanta
      `RTDB_PERMISSION_DENIED_CODE` (-3, dibuktikan sama dengan
      `DatabaseError.PERMISSION_DENIED` oleh tes); 2 tes baru di
      `SyncUtilsTest` (cocok untuk -3, tolak OPERATION_FAILED/DISCONNECTED/
      UNAVAILABLE/UNKNOWN_ERROR/0). Batasan jujur: alur callback Firebase
      sendiri tidak bisa diuji tanpa emulator; yang diuji fungsi keputusannya.
    - **Audit setValue lain (tidak ada yang perlu diperbaiki):**
      `registerDevice` (users/$uid/devices), `approveJoin`
      (users/$uid/rooms), `requestJoin` (joinRequests/$uid) — Rules-nya
      tanpa guard `!data.exists()`, tulis ulang selalu diizinkan; clip
      memakai `push()` (child baru tiap tulis). Hanya meta room yang
      memakai aturan `!data.exists()` di `owner`.
    - **Verifikasi di HP (tugas user):** sign-in sebagai
      sahalpanglima@gmail.com → log menunjukkan "Meta room sudah ada di
      server, melanjutkan pembuatan..." lalu "Ruang sync dibuat" / "Room
      aktif" → header "Room aktif: Ruang Utama" → tombol "Buat Kode Invite"
      aktif → kode 8 karakter muncul. Akun utama
      (sahal.mahfudh.id@gmail.com) tidak terdampak perbaikannya.
  - **Entri 48 — v1.0.46 RILIS (2026-12-02):**
    - **Isi:** hotfix deadlock pembuatan room (Bag.1 entri 47).
      versionName 1.0.46 kedua flavor; versionCode modern 10046,
      legacy 60046. Commit perbaikan `3a561b12` (CI 46872508084 SUCCESS),
      commit rilis `fff2404f` (CI 46873963809 SUCCESS).
    - **Rilis terbit (terverifikasi dari berkas rilis langsung):**
      `Sboard-v1.0.46.apk` 5.417.641 byte (modern, minSdk 29,
      targetSdk 36) + `Sboard-v1.0.46-legacy.apk` 2.938.188 byte
      (legacy, minSdk 21, targetSdk 36); keduanya native-code
      mencakup armeabi-v7a (ketiga .so ada di lib/armeabi-v7a/),
      `apksigner verify` OK, sertifikat sama dengan yang terdaftar di
      Firebase (SHA-1 30:7B:E9:A3:..., SHA-256 E2:18:27:2A:...).
    - **Belum terverifikasi (tugas user):** sign-in sebagai
      sahalpanglima@gmail.com → room dibuat/diaktivasi (log + header
      "Room aktif: Ruang Utama") → tombol "Buat Kode Invite" aktif →
      kode 8 karakter muncul.
  - **Entri 49 — Ground truth emulator RTDB + desain tahan-race (2026-12-02, v1.0.47 Bag.0-1):**
    - **Fakta baru (log HP user 18:57 WIB, v1.0.46):** fallback v1.0.46
      JALAN ("Meta room sudah ada di server...") tapi `writeRoomMembership`
      (updateChildren 3 path) JUGA ditolak PERMISSION_DENIED. Premis v1.0.46
      ("rules ketiga path lolos bila owner == auth.uid") salah secara
      empiris untuk update itu — dicari ground truth, bukan asumsi.
    - **Emulator (firebase-tools 13.32.0 + JDK 17; versi terbaru butuh
      Java 21):** RTDB Emulator + Auth Emulator lokal, rules =
      `firebase-database-rules.json` repo, seed room `personal_<uid>`
      `{name, owner: uid}` tanpa mapping users. REST + ID token asli dari
      Auth Emulator (JWT `alg:none` ditolak emulator dengan 401; token
      harus dari Auth Emulator). Catatan: emulator REST mengembalikan
      HTTP 401 + `{"error":"Permission denied"}` untuk penolakan Rules
      (bukan 403); namespace rules adalah
      `demo-sboard-test-default-rtdb`, bukan `demo-sboard-test` (yang
      terakhir memakai rules default terbuka — jebakan).
    - **Hasil replay (semua dengan auth uid pemilik):**
      - T1 multi-path membership (members+keys+users) saat owner TIDAK
        ada → DENY. T2-T4 single-path members/keys/mapping saat owner
        tidak ada → DENY (members/keys butuh owner == uid).
      - SEED `setValue({name, owner})` di `rooms/$roomId` (fresh) →
        DENY. **Akar sebenarnya:** tulis di parent TIDAK PERNAH
        mengonsultasikan `.write` child — tidak ada `.write` di level
        `rooms/$roomId` atau di atasnya. Jadi langkah pertama
        `createPersonalRoom` v1.0.38-46 secara struktural selalu ditolak;
        interpretasi v1.0.46 ("meta sudah ada") salah — PERMISSION_DENIED
        terjadi juga untuk room baru.
      - A1-A5 tulis bertahap single-path owner → name → members → keys
        → mapping → SEMUA ALLOW. A6 multi-path membership SETELAH owner
        ada → ALLOW. C1 multi-path createInvite (room lengkap) → ALLOW.
        D1 multi-path approveJoin → DENY karena invite belum dibuat di
        tes (artefak tes); D2 dengan invite sudah ada → ALLOW.
      - E1-E6 rules owner baru (lihat bawah): meta object tetap DENY
        (aturan parent di atas), owner fresh ALLOW, owner ulang nilai
        sama ALLOW, takeover user lain DENY, owner tulis uid orang lain
        DENY, name setelah owner ALLOW.
    - **Desain baru (commit `136b50af`, CI 46879539485 SUCCESS):**
      `createPersonalRoom`/`repairPersonalRoom` → rantai `runRoomSetup`
      owner → name → members → keys → mapping, tiap langkah single-path
      `setValue` API callback (kode error tercatat di SyncLog +
      setStatus), langkah sukses bertahan, percobaan berikut mengulang
      hanya yang kurang. `writeRoomMembership` (multi-path) DIHAPUS.
      Guard: `roomSetupInFlight` (AtomicBoolean, satu percobaan dalam
      satu waktu) + stale-callback guard (uid ditangkap di awal, callback
      diabaikan bila uid berubah — pola log sign-out/in 18:57).
      Langkah owner: PERMISSION_DENIED → lanjut (owner mungkin sudah
      ada milik sendiri sementara Rules live belum diperbarui); langkah
      lain gagal → status menyebut langkah + kode.
      Repair dipicu saat mapping `users/$uid/rooms/$roomId` diketahui
      tidak ada — saat sign-in (`ensurePersonalRoom`, cabang kunci lokal)
      DAN saat aktivasi dari kunci lokal (`activateRoom`) — hanya untuk
      ruang pribadi (`SyncUtils.isPersonalRoom`); repair memakai kunci
      lokal LAMA (bukan kunci baru) supaya perangkat lain tidak
      kehilangan akses. Read verifikasi gagal (offline) → aktivasi lokal
      tetap jalan, repair dicoba lagi berikut. `attachKeyListener`:
      kegagalan tulis mapping setelah gabung kini dicatat dengan kode.
    - **Rules (file repo SAJA — apply ke project live dilakukan parent
      lewat Firebase console):** `rooms/$roomId/owner` `.write` menjadi
      `auth != null && (!data.exists() || data.val() == auth.uid) &&
      newData.val() == auth.uid`. DEVIASI dari brief (yang meminta hapus
      `!data.exists()` saja): versi brief memungkinkan user mana pun
      mengambil alih room mana pun (tulis owner = uid sendiri); versi
      ini tetap idempotent untuk pemilik tapi menolak takeover
      (dibuktikan E3/E4/E5). Audit rules lain: members/keys sudah
      idempotent untuk owner; joinRequests/invites/clips/users tidak
      punya pola non-idempotent yang sama. Rantai baru bekerja penuh
      bahkan SEBELUM rules baru di-apply live (langkah owner yang
      ditolak aturan lama dilompati, langkah berikut lolos karena owner
      == uid) — kecuali bila owner di server bukan milik sendiri, maka
      status menyebut langkah yang gagal.
    - **Tes:** `SyncUtils.isPersonalRoom` + `shouldRepairPersonalRoom`
      (repair hanya bila mapping DIKETAHUI tidak ada; null = belum
      diketahui → jangan repair) + 2 tes baru di `SyncUtilsTest`.
      Batasan jujur: rantai callback Firebase tidak bisa diuji tanpa
      emulator; bukti perilaku tulis adalah replay emulator di atas.
    - **Risiko residu (terdokumentasi):** pembuatan pertama serentak di
      DUA perangkat akun yang sama (keduanya tanpa kunci lokal) bisa
      menghasilkan dua kunci room berbeda; repair terakhir menang dan
      perangkat lain perlu memuat ulang kunci. Butuh sign-in pertama
      yang benar-benar bersamaan — di luar scope hotfix ini.
  - **Entri 50 — v1.0.47 RILIS (2026-12-02):**
    - **Isi:** pembuatan/repair room tahan race condition (Bag.1 entri
      49). versionName 1.0.47 kedua flavor; versionCode modern 10047,
      legacy 60047. Commit perbaikan `136b50af` (CI 46879539485 SUCCESS),
      commit rilis `4cbaac0e` (CI 46880548041 SUCCESS).
    - **Rilis terbit (terverifikasi dari berkas rilis langsung):**
      `Sboard-v1.0.47.apk` 5.417.641 byte (modern, minSdk 29,
      targetSdk 36) + `Sboard-v1.0.47-legacy.apk` 2.939.717 byte
      (legacy, minSdk 21, targetSdk 36); keduanya native-code
      mencakup armeabi-v7a (ketiga .so ada di lib/armeabi-v7a/),
      `apksigner verify` OK, sertifikat sama dengan yang terdaftar di
      Firebase (SHA-1 30:7B:E9:A3:..., SHA-256 E2:18:27:2A:...).
    - **PERHATIAN — rules live harus di-apply:** file
      `firebase-database-rules.json` di repo sudah berisi aturan owner
      idempotent yang baru; parent WAJIB meng-apply-nya ke project
      `sboard-clipboard` lewat Firebase console (Rules → Publish).
      Tanpa itu, repair tetap bekerja untuk akun panglima selama owner
      di server sudah miliknya (langkah owner dilompati), tapi
      penulisan owner ulang tidak idempotent.
    - **Belum terverifikasi (tugas user):** sign-in sebagai
      sahalpanglima@gmail.com → log harus menunjukkan tiap langkah
      repair berhasil ("Menulis owner room berhasil" → "Menulis nama
      room berhasil" → "Menulis anggota room berhasil" → "Menulis
      kunci room berhasil" → "Menulis mapping room berhasil" → "Ruang
      sync dibuat") → header "Room aktif: Ruang Utama" → tombol "Buat
      Kode Invite" aktif → kode 8 karakter muncul.
  - **Entri 51 — Dekripsi legacy PKCS#1 v1.5 (2026-12-02, v1.0.48 Bag.1):**
    - **Bukti (log J1 Ace 19:44:53 + 19:45:58, v1.0.47):** "Gagal membuka
      kunci ruangan: private exponent cannot be extracted" — dekripsi kunci
      ruangan gagal di SEMUA jalur legacy (fetchOwnRoomKey + attachKeyListener
      setelah approve). Join request + approve JALAN (enkripsi pakai kunci
      publik tidak butuh exponent). HP modern terverifikasi penuh.
    - **Akar (kode + AOSP android-5.1.1_r38):** `decryptRoomKey` memakai
      `Cipher.getInstance("RSA/ECB/OAEPWithSHA-1AndMGF1Padding")` TANPA
      provider. Di API 22 rantai resolusinya: `AndroidKeyStoreProvider`
      TIDAK mendaftarkan Cipher sama sekali (hanya KeyStore +
      KeyPairGenerator); Conscrypt (`AndroidOpenSSL`) hanya mendaftarkan
      `RSA/ECB/NoPadding` + `RSA/ECB/PKCS1Padding` (TIDAK ADA OAEP); maka
      OAEP-SHA1 jatuh ke BouncyCastle, yang memanggil
      `getPrivateExponent()` — dan `OpenSSLRSAPrivateKey` engine-based
      melempar `UnsupportedOperationException("private exponent cannot be
      extracted")`. Sebaliknya `OpenSSLCipherRSA` Conscrypt memakai
      `OpenSSLKey` dari kunci Keystore secara langsung (tanpa ekstraksi)
      bila kuncinya `OpenSSLRSAPrivateKey`, dan
      `AndroidKeyStore.engineGetKey` mengembalikan persis tipe itu (via
      OpenSSL ENGINE "keystore") — jadi dekripsi PKCS1 tanpa provider
      JALAN di API 22 (operasi privat ke keystore daemon, keymaster 0.x).
    - **KOREKSI dua klaim lama:** (1) KDoc v1.0.43 "Keystore di API 21-22
      hanya mendukung OAEP-SHA1" SALAH — dibuktikan di atas. (2) Resep
      "PKCS1 via provider AndroidKeyStore" SALAH untuk API 22 — provider
      itu tidak menawarkan Cipher di API 22 (`Cipher.getInstance(x,
      "AndroidKeyStore")` melempar NoSuchAlgorithmException); yang benar
      adalah PKCS1 TANPA provider (jatuh ke Conscrypt).
    - **Perbaikan (commit Bag.1):** `ClipboardCrypto` — dekripsi legacy
      pakai `RSA/ECB/PKCS1Padding` tanpa provider; enkripsi owner untuk
      anggota legacy pakai PKCS1 (kunci publik, software cipher cukup);
      modern tetap OAEP-SHA256, tidak berubah. Pemilihan transformasi
      diekstrak ke `rsaEncryptTransformation`/`rsaDecryptTransformation`
      (murni, unit-testable); parameter `useSha1` diganti `isLegacyMember`
      / `isLegacyDevice`. `SyncKeyStore.getOrCreateLegacyMasterKey` —
      wrap + unwrap pindah ke PKCS1; blob lama OAEP-SHA1 yang gagal
      di-unwrap DIBUANG dan master key baru digenerate (tidak ada
      kehilangan data: tidak ada perangkat legacy yang pernah berhasil
      unwrap, jadi tidak ada kunci ruangan yang pernah tersimpan di bawah
      master lama). KDoc menyesatkan di kedua file dikoreksi.
    - **Tes:** `ClipboardCryptoTest` — 3 tes SHA1 diganti tes PKCS1
      (round-trip + cross-padding gagal dua arah) + tes pemilihan
      transformasi (legacy → PKCS1, modern → OAEP-SHA256). Batasan jujur:
      tes jalan di JVM dengan keypair software (SunJCE) — perilaku
      Keystore di perangkat (Conscrypt + ENGINE) tidak bisa diuji di
      sini; verifikasi akhir adalah tes di J1 Ace (Bag.3).
    - **Belum di Bag.1 (menyusul Bag.2):** jalur re-key J1 Ace (blob
      keys/$uid lama ber-OAEP-SHA1) + redefinisi arti field `oaepSha1`
      di ClipboardSyncManager.
  - **Entri 52 — Jalur re-key J1 Ace (2026-12-02, v1.0.48 Bag.2):**
    - **Masalah:** blob `keys/$uid` J1 Ace di server ber-OAEP-SHA1 (ditulis
      approveJoin v1.0.47) dan TIDAK BISA dibuka dengan PKCS1 — tanpa
      jalur re-key, J1 Ace tetap gagal walau kodenya sudah benar.
    - **Perbaikan:** kedua tempat dekripsi kunci gagal
      (`fetchOwnRoomKey` + `attachKeyListener`) kini memanggil
      `requestKeyAgainForNewBlob` → `requestRoomKeyAgain` → `requestJoin`
      ulang (kode kosong). Request uid == owner di-auto-approve oleh
      owner yang online ([maybeAutoApproveOwnRequests]) — owner v1.0.48
      mengenkripsi ulang dengan PKCS1; request uid lain disetujui manual
      di Pengaturan. Tidak ada ritual join manual yang perlu diulang bila
      kedua HP sudah v1.0.48.
    - **Loop guard (dua lapis):** (1) `rekeyAttempts` maks 3 per room per
      proses — bila owner masih v1.0.47, ia menulis OAEP-SHA1 lagi, jadi
      percobaan harus dibatasi; saat batas tercapai, status meminta user
      memastikan perangkat owner sudah update ke v1.0.48. (2)
      `lastFailedKeyBlob` — listener RTDB menembak onDataChange lagi
      dengan blob yang sama saat di-attach ulang; tanpa guard ini satu
      blob lama menghabiskan jatah dalam sekejap. Counter + blob guard
      di-reset saat dekripsi berhasil, saat app restart (in-memory), dan
      saat user mengetuk Gabung eksplisit (kode invite non-kosong di
      `requestJoin`) — jadi setelah owner update, satu ketukan Gabung
      menyelesaikan alur.
    - **Field `oaepSha1`:** NAMA DIPERTAHANKAN (baris RTDB lama, mis.
      member J1 Ace, sudah memilikinya) tapi artinya didefinisikan ulang
      sejak v1.0.48: true = "kunci ruangan untuk anggota ini dienkripsi
      PKCS#1 v1.5", BUKAN OAEP-SHA1. Didokumentasikan di KDoc
      `SyncMemberInfo`, komentar `requestJoin`, dan entri ini. Semua
      pemakaian (`approveJoinRequestInternal`, `revokeMember`,
      `createPersonalRoom`/`repairPersonalRoom`) meneruskan flag ini
      sebagai `isLegacyMember` ke `encryptRoomKeyForMember` — tanpa
      perubahan kode di tempat-tempat itu, artinya otomatis ikut berubah.
  - **Entri 53 — v1.0.48 RILIS (2026-12-02):**
    - **Per bagian (commit + push + CI masing-masing):** Bag.1 kripto inti
      (`0988f7a`, CI 46886473134 SUCCESS) — dekripsi legacy PKCS#1 v1.5
      tanpa provider + migrasi master key + tes; Bag.2 jalur re-key
      (`0fea8ae`, CI 46888053591 SUCCESS) — requestJoin ulang berbatas +
      loop guard + redefinisi `oaepSha1`; Bag.3 rilis (`dca8441`
      "Release v1.0.48", CI 46889400695 SUCCESS). Catatan proses: poll CI
      Bag.3 sempat terputus restart runtime di tengah jalan — dipulihkan
      dengan poll ulang terhadap run yang sama (46889400695), TIDAK ada
      push yang diulang.
    - **Rilis:** https://github.com/arbdevai/sboard/releases/tag/v1.0.48 —
      modern 10048 (5.417.641 byte) + legacy 60048 (2.940.253 byte).
      Terverifikasi dari APK yang diunduh: minSdk 29 modern / 21 legacy,
      native-code mencakup armeabi-v7a di kedua APK (ketiga .so ada di
      lib/armeabi-v7a/), sertifikat cocok dengan yang terdaftar di
      Firebase (SHA-1 30:7B:E9:A3:...:1A:6E, SHA-256 E2:18:27:2A:...:4D).
    - **Yang TIDAK berubah:** jalur modern (OAEP-SHA256), Rules Firebase,
      enkripsi klip AES-GCM.
    - **Verifikasi user (pending):** update KEDUA HP ke v1.0.48 → di J1
      Ace log harus menunjukkan kunci ruangan berhasil dibuka (tidak ada
      lagi "private exponent cannot be extracted") → room aktif → copy
      teks di satu HP muncul di HP satunya. Bila owner masih v1.0.47 saat
      J1 Ace meminta kunci baru, J1 Ace berhenti setelah 3 percobaan
      dengan status yang meminta owner update dulu; satu ketukan Gabung
      setelah owner update menyelesaikan alur.
  - **Entri 54 — v1.0.49 RILIS (2026-12-20): dua bug backspace.**
    - **Bug 1 — hapus emoji jadi kotak tofu** (laporan user 2026-12-20,
      screenshot input berisi ◆◆◆🤣): `performBackspace` memakai
      `deleteSurroundingText(1, 0)` — menghapus 1 unit UTF-16, padahal
      emoji di luar BMP adalah surrogate pair (2 unit); sekali hapus
      menyisakan lone surrogate yang dirender sebagai kotak ◆. Skin
      tone, ZWJ (keluarga), bendera (regional indicator), keycap, dan
      variation selector semua kena. Perbaikan: backspace menghapus
      SATU GRAFEM UTUH di depan kursor (`TextEditUtils.lastGraphemeLength`,
      helper murni di `core/` — implementasi manual UAX #29, BUKAN
      BreakIterator, supaya identik di unit test JVM dan API 21-22 yang
      ICU-nya tua; surrogate pair tidak boleh terbelah di API mana pun),
      dan `noteSelfEdit` memakai panjang yang benar-benar dihapus
      (sebelumnya asumsi `selectionStartPos - 1` — echo onUpdateSelection
      yang tidak cocok akan menghapus composing word). Field terminal
      sengaja tetap 1 unit: penghapusan di sana dimediasi shell dan
      `deleteSurroundingText` bisa diterjemahkan aplikasi terminal
      menjadi event DEL per unit. Lone surrogate sisa bug lama
      diperlakukan sebagai grafem 1 unit, jadi kotak tofu yang sudah
      ada bisa dibersihkan dengan backspace.
    - **Bug 2 — saran teks tidak muncul lagi saat menghapus huruf**
      (laporan user 2026-12-20): saran dihitung dari
      `currentComposingWord` yang dilacak selama mengetik; pelacakan
      dikosongkan saat spasi / pilih saran / pindah kursor, dan cabang
      composing-kosong di `performBackspace` langsung mengosongkan
      saran tanpa melihat kata yang sebenarnya ada di depan kursor.
      Akibatnya habis spasi lalu backspace masuk lagi ke kata (atau
      habis pilih saran lalu backspace) bar saran tetap kosong.
      Perbaikan: `refreshSuggestionsAfterDelete` menurunkan ulang
      composing word dari teks asli sebelum kursor
      (`TextEditUtils.wordBeforeCursor`, batas kata huruf+apostrof sama
      dengan handler spasi, hasil selalu suffix persis teks sebelum
      kursor supaya tap saran yang menghapus
      `currentComposingWord.length` unit tetap benar). Aturan lama
      dipertahankan: terminal/password tanpa saran, email/uri jalur
      domain sendiri, token mengandung '@' melengkapi bagian sesudah
      '@' (composing word = prefix sesudah '@', sama seperti jalur
      mengetik).
    - **Per bagian (commit + push + CI masing-masing):** Bag.1 grafem
      (`e2073e6`, CI 50639763703 SUCCESS) — helper + tes grafem
      (ASCII, surrogate pair, skin tone, ZWJ, bendera, keycap,
      combining accent, variation selector, bendera subdivisi, CRLF,
      lone surrogate, Hangul Jamo) + delete grafem + noteSelfEdit;
      Bag.2 rekonstruksi kata (`27e3212`, CI 50640897803 SUCCESS) —
      helper + tes rekonstruksi + refresh saran; Bag.3 rilis
      (`6d12114` "Release v1.0.49", CI 50641700066 SUCCESS).
    - **Rilis:** https://github.com/arbdevai/sboard/releases/tag/v1.0.49 —
      modern 10049 (5.417.641 byte) + legacy 60049 (2.940.324 byte).
      Terverifikasi dari APK yang diunduh: minSdk 29 modern / 21 legacy,
      native-code mencakup armeabi-v7a di kedua APK (ketiga .so ada di
      lib/armeabi-v7a/), sertifikat cocok dengan yang terdaftar di
      Firebase (SHA-1 30:7B:E9:A3:...:1A:6E, SHA-256 E2:18:27:2A:...:4D).
    - **Yang TIDAK berubah:** sync/kripto Firebase, Rules, flavor
      modern/legacy, Ctrl+Backspace (hapus kata), jalur penggantian
      saran selain rekonstruksi composing word di atas.
    - **Verifikasi user (pending):** update ke v1.0.49 → (1) ketik emoji
      lalu hapus sekali → emoji hilang utuh, tidak ada kotak ◆;
      (2) ketik kata + spasi, hapus balik masuk ke kata → saran teks
      muncul lagi; (3) pilih saran, hapus hurufnya → saran muncul lagi.
  - **Entri 55 — v1.0.50: sinkronisasi clipboard cloud DIHAPUS
    (2026-12-30).** Keputusan user: fitur sync cloud cacat — 11 rilis
    (v1.0.38–v1.0.48) mayoritas berisi perbaikan sync, tetapi klip dari
    perangkat lain tidak pernah terbukti tiba di HP user (log
    2026-12-20: puluhan "Kirim", nol "Terima"). User memilih hapus
    sekalian, bukan migrasi jaringan lokal dan bukan perbaiki cloud.
    - **Yang dihapus:** package `sync` utuh (ClipboardSyncManager
      1.717 baris, SyncKeyStore, ClipboardCrypto, SyncLog, SyncUtils —
      total 2.515 baris), `ClipboardSyncSection.kt` (787 baris),
      4 test sync, kategori Pengaturan "Sinkronisasi
      Multi-Perangkat" (Pengaturan kini 7 kategori), bagian log
      sinkronisasi di halaman Log (log crash tetap), callback
      `onLocalClip`, prefs `sync_enabled`/`sync_active_room`, dan
      semua referensi di SboardIME/MainActivity/SboardApplication/
      SettingsScreen. Dependensi: firebase-database, firebase-auth,
      firebase-appcheck-playintegrity, play-services-auth, kedua BoM
      Firebase (modern 35.2.0, legacy 32.8.0), plugin
      google-services, dan langkah decode secret GOOGLE_SERVICES_JSON
      di CI. Klaim fitur sync di README + landing page dihapus
      (riwayat rilis lama di landing page dibiarkan sebagai sejarah).
    - **Yang TIDAK berubah:** riwayat clipboard lokal + deteksi klip
      sensitif, saran kata/dictionary/Trie/learned words, flavor
      legacy (minSdk 21, Compose BOM legacy), updater in-app,
      permission INTERNET.
    - **Ditinggal:** project Firebase `sboard-clipboard` dan secret
      GOOGLE_SERVICES_JSON di GitHub tidak dipakai lagi (tidak
      dihapus; penghapusan secret/project opsional, keputusan user).
      Data lama di perangkat (kunci ruang di SharedPreferences, file
      log sync) tidak dibersihkan aktif — tidak dibaca lagi oleh
      aplikasi.
    - **Per bagian (commit lokal):** Bag.1 hapus code+UI (`d6a5546`,
      18 file, +17/−4.006), Bag.2 hapus dependensi+plugin+CI
      (`cec930f`, 5 file, +4/−63), Bag.3 rilis ini. Grep bukti nol
      untuk semua identifier sync/Firebase di `app/src` dan build
      files + workflow; syntax checker 0 hard errors tiap bagian.
    - **Status push/CI (selesai 2026-12-30):** PAT arbdevai
      diperbarui user; ketiga bagian ter-push per bagian dengan CI
      hijau tiap bagian — Bag.1 commit remote `13450e8` CI run
      52600927477, Bag.2 `df5752d` run 52602339683, Bag.3 rilis
      `c13ce53` run 52603303841 (semua success). Release v1.0.50
      terbit dengan kedua APK. Ukuran baru vs lama: modern
      3.803.063 byte (dari 5.417.641, −1.614.578 / ±−30%), legacy
      1.934.942 byte (dari 2.940.324, −1.005.382 / ±−34%) —
      penyusutan dari hilangnya Firebase. Artefak terverifikasi
      dari APK unduhan release: versionCode modern 10050 /
      legacy 60050, versionName 1.0.50, minSdk modern 29 /
      legacy 21, native-code arm64-v8a + armeabi-v7a + x86_64 di
      keduanya (ketiga .so ada di lib/armeabi-v7a/), permission
      tersisa INTERNET, REQUEST_INSTALL_PACKAGES, VIBRATE.
    - **Verifikasi user (pending):** update ke v1.0.50 → (1) menu
      Sinkronisasi hilang dari Pengaturan, halaman Log hanya log
      crash; (2) riwayat clipboard lokal tetap jalan, klip sensitif
      tetap tidak direkam; (3) saran kata tidak berubah;
      (4) update in-app dari v1.0.49 berhasil.

  - **Entri 56 — v1.0.51: tema "Cuaca 3D" (2026-12-30).**
    - **Basis:** gambar referensi user (keyboard biru langit, tombol
      puffy putih/biru muda, ikon cuaca 3D clay di atas huruf kecil,
      spasi awan) + mockup yang disetujui. Aset dibuat sendiri,
      bukan memakai gambar referensi.
    - **Aset:** 12 ikon unik (sun, sun-cloud, cloud, rain, storm,
      tornado, umbrella, rainbow, moon, snow, wind, cloud-stars)
      di-generate sebagai satu lembar grid gaya clay konsisten,
      chroma-key jadi transparan, 192px WebP di
      `res/drawable-nodpi/theme_weather_*.webp`, total ±106 KB
      (tiap ikon <11 KB). Pemetaan 26 tombol mengikuti referensi.
    - **Model tema naik kelas jadi data serializable penuh**
      (fondasi import/export tema berikutnya, belum dibangun):
      `keyIconMap` (label tombol -> nama aset), gradasi tombol/
      fungsi/latar/spasi sebagai data warna, `spaceClouds`.
      Render membaca data tema, bukan cek id tema; nama aset tak
      dikenal jatuh ke teks biasa. Tema lama (OLED Black, Material
      Light) tidak berubah: field baru default kosong/0.
    - **Render:** ikon 25dp di atas huruf kecil tebal, tombol fungsi
      gradasi biru glyph putih, spasi gradasi langit + awan Canvas
      statis, latar keyboard gradasi biru langit, pratinjau tema di
      Pengaturan menampilkan ikon matahari. Ikon via
      `painterResource` (decode sekali, di-cache Compose), tidak
      ada decode per ketikan. Label sekunder disembunyikan di tombol
      berikon (long-press tetap jalan, popup tetap menampilkan).
    - **Per bagian:** Bag.1 aset (commit remote `8d63eef`, CI run
      52639218029 success), Bag.2 code tema bergambar (remote
      `6642ea6`, CI run 52640046078 success), Bag.3 rilis ini
      (remote `79912ea`, CI run 52641259416 success, versionCode
      modern 10051, legacy 60051).
    - **Artefak terverifikasi dari APK unduhan release:** kedua APK
      ada, 12 WebP ikon di keduanya, minSdk modern 29 / legacy 21,
      native-code arm64-v8a + armeabi-v7a + x86_64 (ketiga .so di
      lib/armeabi-v7a/). Ukuran vs v1.0.50: modern 3.928.087 byte
      (dari 3.803.063, +125.024), legacy 2.051.955 byte (dari
      1.934.942, +117.013) — kenaikan dari aset ikon.
    - **Verifikasi user (pending):** pilih tema Cuaca 3D di
      Pengaturan -> (1) tampil seperti mockup, ikon menyatu di
      tombol; (2) mengetik tidak tambah delay; (3) saran kata
      utuh; (4) tema lama tidak berubah; (5) update in-app dari
      v1.0.50 berhasil.

  - **Entri 57 — v1.0.52: import/export tema (2026-12-30).**
    - **Format berkas:** satu berkas `.sboardtheme` (ekstensi lama
      `.sboard-theme` tetap diterima saat import) berupa arsip ZIP
      berisi `theme.json` (`formatVersion: 1`, data `SboardTheme`,
      `author` opsional) dan ikon WebP/PNG yang dirujuk `keyIconMap`
      di folder `icons/`. JSON saja tidak dipakai karena ikon custom
      harus ikut dalam satu berkas yang bisa dibagikan.
    - **Export:** Pengaturan > Tampilan > Berkas Tema > "Ekspor tema
      aktif" memakai SAF CreateDocument; nama berkas dari nama tema
      (mis. `Cuaca-3D.sboardtheme`). Tema bawaan termasuk Cuaca 3D
      men-bundle ikon dari resources; tema hasil import men-bundle
      ikon dari folder tema dan mengembalikan id/nama aslinya.
      Share intent tidak ditambah: SAF simpan-ke-lokasi-pilihan
      konsisten dengan cadangan JSON dan berkas hasilnya bebas
      dibagikan dari file manager.
    - **Import:** Pengaturan > Tampilan > Berkas Tema > "Impor tema"
      memakai SAF OpenDocument. Berkas divalidasi dulu, lalu user
      melihat dialog konfirmasi nama/penulis/jumlah ikon; tema hanya
      dipasang sesudah user menekan "Pasang tema", lalu langsung
      aktif. File `.sboardtheme`/`.sboard-theme` yang diketuk dari
      file manager/browser masuk jalur validasi + konfirmasi yang
      sama lewat intent filter VIEW (content/file); tidak pernah
      langsung terpasang diam-diam. Catatan: sebagian file
      manager/browser memberi content URI tanpa nama berkas di path,
      sehingga Sboard mungkin tidak muncul sebagai pilihan; jalur
      pasti tetap "Impor tema" dari Pengaturan.
    - **Keamanan/validasi:** berkas maksimal 5 MB; `theme.json`
      maksimal 256 KB; ikon maksimal 64, tiap ikon maksimal 1 MB,
      total ikon maksimal 4 MB, dimensi maksimal 512x512 dan harus
      benar-benar bisa di-decode Android. Entri ZIP selain
      `theme.json` dan `icons/<nama-aman>.webp|png` ditolak
      (anti zip-slip), entri ganda ditolak, ikon hilang/ekstra
      ditolak, magic byte harus cocok ekstensi, `formatVersion`
      asing ditolak, JSON rusak ditolak, field asing diabaikan.
      Berkas tema murni data + gambar; tidak ada code dijalankan.
      Kegagalan import/export/hapus selalu tampil sebagai status +
      Toast dengan alasannya.
    - **Penyimpanan & bentrok id:** tema import tersimpan di
      `filesDir/themes/imported_<slug-id-asli>_<hash-isi>/`
      (`metadata.json` + `icons/`). Id terpasang selalu unik dan
      tidak pernah menimpa tema bawaan; import berkas yang sama
      persis tidak membuat duplikat, isi berbeda dengan id asli
      sama menjadi tema terpisah. Tema import muncul di pemilih
      tema dengan label "Impor" dan pratinjau ikonnya; tema bawaan
      berlabel "Bawaan". Hanya tema impor aktif yang bisa dihapus
      (dengan konfirmasi, keyboard kembali ke OLED Black); tema
      bawaan tidak bisa dihapus.
    - **Render/performa:** ikon import di-decode sekali (di-sample
      maksimal 256px) dan di-cache terbatas 48 bitmap; tidak ada
      decode per ketikan. Saran kata/dictionary/Trie dan tampilan
      tiga tema bawaan tidak berubah. SAF, `java.util.zip`, dan
      decode WebP/PNG aman di legacy minSdk 21; tidak ada API di
      atas 21 yang ditambahkan tanpa guard.
    - **Cadangan JSON:** backup yang sudah ada hanya menyimpan
      `themeId` pilihan, bukan file tema impor. Memulihkan backup
      di HP yang belum punya tema impor itu membuat keyboard jatuh
      ke OLED Black; berkas `.sboardtheme` perlu diimpor terpisah.
    - **Per bagian:** Bag.1 format + export (commit remote
      `c206365`, CI run 52644128160 success), Bag.2 import +
      penyimpanan + pemilih tema + intent filter (remote `55dd871`,
      CI run 52645088750 success), Bag.3 rilis ini (remote `796dff1`,
      CI run 52646189486 success, versionCode modern 10052,
      legacy 60052). Unit test: round-trip Cuaca 3D
      identik termasuk `keyIconMap`/gradasi/ikon, tema warna tanpa
      ikon, zip-slip ditolak, versi format asing ditolak, JSON
      rusak ditolak, berkas kebesaran ditolak, field asing
      diabaikan, ikon hilang ditolak, dimensi ikon kebesaran
      ditolak.
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.52 terbit (bukan draft), kedua APK ada, 12 WebP ikon cuaca
      di keduanya, minSdk modern 29 / legacy 21, versionCode modern
      10052 / legacy 60052, native-code arm64-v8a + armeabi-v7a +
      x86_64 (ketiga .so di lib/armeabi-v7a/). Ukuran vs v1.0.51:
      modern 4.026.451 byte (dari 3.928.087, +98.364), legacy
      2.099.751 byte (dari 2.051.955, +47.796) — kenaikan dari code
      import/export, dialog, dan validasi.
    - **Verifikasi user (pending):** update ke v1.0.52 -> (1) ekspor
      Cuaca 3D jadi berkas, pilih tema lain, impor berkas itu lagi
      sampai temanya balik identik; (2) ketuk berkas `.sboardtheme`
      dari file manager -> dialog konfirmasi muncul, tidak langsung
      terpasang; (3) impor berkas rusak -> ditolak dengan pesan
      jelas; (4) tema bawaan tidak ada tombol hapus, tema impor
      aktif bisa dihapus; (5) mengetik/saran kata tidak berubah;
      (6) update in-app dari v1.0.51 berhasil.

  - **Entri 58 — v1.0.53: tema Cyber Mecha (2026-12-30).**
    - **Keputusan user:** varian B Cyber Mecha dipilih dari empat
      mockup tema gaming (RGB Neon, Cyber Mecha, Pixel Arcade,
      Carbon Racing) sebagai tema pertama untuk galeri web tema yang
      sedang disiapkan. Halaman galeri sendiri belum dibangun.
    - **Field format baru (semua opsional, default = perilaku
      lama):** `keyShape` ("rounded"/"clipped") + `keyClipSizeDp`
      (sudut kanan-atas + kiri-bawah terpotong miring),
      `accentKeyLabels` + `accentKeyTextColor` (tombol huruf dicat
      warna aksen penuh, mis. WASD), `actionKeyColor` (warna khusus
      enter; 0 = `keyActionColor` lama), `topStripeStyle`
      (""/"hazard") + `topStripeColor`/`topStripeAltColor`/
      `topStripeHeightDp` (garis miring dua warna di tepi atas
      keyboard), `highlightMiddleSuggestion` (saran tengah warna
      aksen). Render membaca data tema, tidak ada cek id tema.
      Kompatibilitas mundur: berkas formatVersion 1 lama tanpa field
      baru tetap ter-import dan tampil sama (default lama); aplikasi
      lama mengabaikan field baru saat import (field asing diabaikan),
      tema tampil tanpa efek baru. Validasi import menolak
      `keyShape`/`topStripeStyle` tak dikenal dan nilai di luar batas.
    - **Tema bawaan Cyber Mecha** (`cyber_mecha`): latar gunmetal
      #14161C, tombol #232833, fungsi #1A1E28, teks #E8EEF7,
      aksen oranye #FF7A1A, clip 7dp, WASD oranye teks gelap, enter
      oranye, hazard stripe 5dp, saran tengah oranye. Tiga tema
      bawaan lama tidak berubah tampilannya. Efek statis, tidak ada
      biaya per ketikan.
    - **Berkas siap unduh:** `docs/themes/Cyber-Mecha.sboardtheme`
      (556 byte, format persis export aplikasi: ZIP + theme.json
      formatVersion 1, author "Sboard", tanpa ikon) +
      pratinjau `docs/themes/cyber-mecha.png`, disajikan GitHub
      Pages di https://arbdevai.github.io/sboard/themes/Cyber-Mecha.sboardtheme
      (terverifikasi HTTP 200 sesudah push Bagian 2). Unit test
      membaca berkas itu dengan logika import aplikasi dan
      membuktikan isinya identik dengan tema bawaan Cyber Mecha.
    - **Per bagian:** Bag.1 format + render + tema bawaan (remote
      `c96c026`, CI run 52649676415 GAGAL: `GenericShape` diimpor
      dari `ui.graphics`, yang benar `foundation.shape`; fix remote
      `bd6ac3d`, CI hijau), Bag.2 berkas tema + pratinjau + test
      berkas galeri (remote `ac68dd8`, CI run 52650485906 success),
      Bag.3 rilis ini (remote `2e0896b`, CI run 52651813260
      success, versionCode modern 10053, legacy 60053).
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.53 terbit (bukan draft), kedua APK ada, minSdk modern
      29 / legacy 21, versionCode 10053 / 60053, native-code
      arm64-v8a + armeabi-v7a + x86_64 (ketiga .so di
      lib/armeabi-v7a/). Ukuran vs v1.0.52: modern 4.026.451 byte
      (sama persis), legacy 2.104.152 byte (dari 2.099.751,
      +4.401).
    - **Verifikasi user (pending):** update ke v1.0.53 -> (1) tema
      Cyber Mecha tampil seperti mockup (clip, WASD oranye, hazard
      stripe, saran tengah oranye); (2) export lalu import lagi
      bolak-balik identik; (3) tema lama tidak berubah; (4) unduh
      berkas dari URL galeri lalu import berhasil; (5) update
      in-app dari v1.0.52; (6) legacy Android 5/J1 Ace.
  - **Entri 59 — v1.0.54: minAppVersion + efek generik tema
    (2026-12-30).**
    - **Cacat yang ditemukan user:** berkas Cyber-Mecha.sboardtheme
      diimpor di aplikasi v1.0.52 tampil polos diam-diam (field efek
      v1.0.53 tidak dikenal aplikasi lama dan diabaikan), tampilan
      penuh hanya sesudah update APK. User menegaskan nambah tema
      tidak boleh harus update APK.
    - **minAppVersion (Bag.1):** theme.json kini menyatakan versi
      aplikasi minimum sebagai semver (bukan versionCode; legacy =
      modern + 50000 membuat perbandingan mentah menyesatkan).
      Export menghitungnya dari fitur yang benar-benar dipakai tema
      (dasar/ikon/gradasi 1.0.52, efek mecha 1.0.53, efek generik
      1.0.54), bukan versi aplikasi saat export, jadi tema polos
      tidak memaksa update. Import menilai kebutuhan efektif =
      maksimum deklarasi berkas dan hitungan fitur, sehingga berkas
      lama tanpa deklarasi pun tidak lagi terpasang polos diam-diam:
      dialog konfirmasi menampilkan peringatan jelas + pilihan
      "Pasang tetap"/"Batal" bila aplikasi lebih lama dari kebutuhan.
      Berkas galeri Cyber-Mecha.sboardtheme diregenerasi dengan
      minAppVersion 1.0.53 (571 byte), decode identik tema bawaan.
    - **Efek generik sebagai data (Bag.2):** field opsional baru,
      semua default perilaku lama: garis tepi tombol (warna/gradasi
      + lebar), glow statis berwarna, bentuk pill/sharp, warna latar
      + teks + gradasi per tombol, gradasi enter, gambar latar
      keyboard dari berkas tema (validasi dimensi 2048, decode
      sekali di-sample 1024 + cache), gaya teks bold/italic.
      Validasi batas ketat; render membaca data, tanpa cek id tema.
    - **Hybrid aset (arahan user):** berkas tema boleh membundel
      asetnya sendiri DAN boleh merujuk nama aset bawaan APK tanpa
      membundelnya (render dari resources, berkas mungil). Nama
      asing yang hilang dari ZIP tetap ditolak. Export tetap
      membundel ikon seperti sebelumnya. Dibuktikan unit test tema
      cuaca versi data-saja yang merujuk ikon bawaan.
    - **Bukti tema murni data:** `docs/themes/RGB-Neon.sboardtheme`
      (715 byte, minAppVersion 1.0.54) + pratinjau
      `docs/themes/rgb-neon.png` — tema gaming RGB Neon dari mockup
      varian A (garis gradasi pelangi, glow ungu, WASD + enter
      gradasi) HANYA sebagai berkas unduhan, bukan tema bawaan,
      tanpa code khusus. Unit test men-decode berkasnya dengan
      logika import aplikasi.
    - **Per bagian:** Bag.1 minAppVersion + peringatan (remote
      `b6e17cc`, CI run 52677786799 success), Bag.2 efek generik +
      hybrid + berkas RGB Neon (remote `6756b9e`, CI run
      52678856769 GAGAL di unit test lama
      decode_missingReferencedIconIsRejected yang bertentangan
      dengan hybrid; test diperbaiki, fix remote `11f6e80`, CI run
      52679191537 success), Bag.3 rilis ini (remote `7575d39`, CI
      run 52679917597 success, versionCode modern 10054, legacy
      60054).
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.54 terbit (bukan draft), kedua APK ada, minSdk modern
      29 / legacy 21, versionCode 10054 / 60054, native-code
      arm64-v8a + armeabi-v7a + x86_64 (ketiga .so di
      lib/armeabi-v7a/). Ukuran vs v1.0.53: modern 4.042.835 byte
      (dari 4.026.451, +16.384), legacy 2.111.713 byte (dari
      2.104.152, +7.561). Kedua berkas tema di GitHub Pages
      terverifikasi HTTP 200: themes/Cyber-Mecha.sboardtheme dan
      themes/RGB-Neon.sboardtheme.
    - **Verifikasi user (pending):** update ke v1.0.54 -> (1) unduh
      RGB-Neon.sboardtheme dari URL galeri lalu import: tampil neon
      penuh (garis gradasi, glow, WASD + enter gradasi) padahal
      bukan tema bawaan; (2) tema lama tidak berubah; (3)
      peringatan versi: aplikasi sudah paling baru sehingga
      peringatan tidak muncul untuk berkas galeri saat ini —
      dibuktikan unit test (berkas butuh 9.9.9 dan berkas mecha
      lama tanpa deklarasi di aplikasi 1.0.52), bukan di HP;
      (4) mengetik/saran kata tidak tambah delay; (5) update
      in-app dari v1.0.53; (6) legacy Android 5/J1 Ace.
  - **Entri 60 — v1.0.55: halaman Tema grid + galeri web
    (2026-12-30).**
    - **Halaman Tema (Bag.1):** pilihan tema pindah dari kartu geser
      horizontal kecil di Tampilan & Tata Letak ke halaman sendiri
      "Tema Keyboard" (mockup varian A grid 2 kolom pilihan user,
      target orang awam). Entri masuk menampilkan nama tema yang
      sedang dipakai. Kartu semua tema (bawaan + impor) dengan
      pratinjau keyboard mini yang digambar dari data tema (warna/
      gradasi, bentuk sudut/clip/pill, garis tepi, glow, tombol
      aksen/per-tombol, hazard stripe, ikon asli, gambar latar) —
      bukan gambar statis, jadi tema impor apa pun pratinjaunya
      akurat. Ketuk kartu langsung memakai tema; tema aktif
      berbingkai biru + "✓ Aktif". Menu titik tiga: Ekspor untuk
      tema mana pun (sebelumnya hanya tema aktif), Hapus khusus
      tema impor termasuk yang tidak aktif (sebelumnya hanya yang
      aktif; menghapus yang aktif tetap jatuh ke OLED Black, tema
      bawaan tetap tidak bisa dihapus). Tombol "Impor tema" memakai
      alur import lama termasuk peringatan minAppVersion; impor
      dari ketuk berkas juga mendarat di halaman Tema. Tombol
      "Unduh tema lain" membuka galeri web; URL-nya satu konstanta
      THEME_GALLERY_URL supaya tujuannya mudah diganti (user sedang
      mempertimbangkan galeri di dalam aplikasi). Perbaikan kecil:
      export tema impor hybrid yang merujuk aset bawaan kini
      mengambil ikon dari resources, sebelumnya gagal. Unit test
      aturan menu kartu (bawaan tidak pernah bisa dihapus).
    - **Galeri web (Bag.2):** `docs/themes/index.html` statis tanpa
      framework, desain mengikuti landing page, kartu netral.
      Isi: cara pasang untuk orang awam (unduh berkas, ketuk
      berkas atau Pengaturan → Tampilan & Tata Letak → Tema
      Keyboard → Impor tema), kartu Cyber Mecha (butuh Sboard
      1.0.53+) dan RGB Neon (1.0.54+) dengan pratinjau PNG yang
      sudah ada dan tombol unduh .sboardtheme. Terverifikasi
      sesudah push: https://arbdevai.github.io/sboard/themes/ dan
      kedua berkas unduhan HTTP 200.
    - **Per bagian:** Bag.1 halaman Tema (remote `36d7e06`, CI run
      52683084998 success), Bag.2 galeri web (remote `507e440`, CI
      run 52683947617 success), Bag.3 rilis ini (remote `fd317da`,
      CI run 52684278892 success, versionCode modern 10055, legacy
      60055).
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.55 terbit, kedua APK ada, minSdk modern 29 / legacy 21,
      versionCode 10055/60055, native-code arm64-v8a + armeabi-v7a
      + x86_64 (ketiga .so di lib/armeabi-v7a/). Ukuran vs v1.0.54:
      modern 4.075.603 byte (dari 4.042.835, +32.768), legacy
      2.126.974 byte (dari 2.111.713, +15.261).
    - **Verifikasi user (pending):** update ke v1.0.55 -> (1) grid
      halaman Tema tampil seperti mockup; (2) pratinjau akurat
      untuk tema impor (RGB Neon); (3) ketuk kartu ganti tema;
      (4) ekspor dari kartu tema yang tidak aktif; (5) hapus tema
      impor yang tidak aktif; (6) tombol Unduh tema lain membuka
      galeri; (7) impor dari halaman Tema; (8) update in-app dari
      v1.0.54; (9) legacy Android 5/J1 Ace.
  - **Entri 61 — v1.0.56: galeri tema di dalam aplikasi
    (2026-12-30).**
    - **Keputusan user:** tombol "Unduh tema lain" tidak lagi membuka
      browser; galeri ada di dalam APK supaya orang awam cukup ketuk
      Pasang dan tema langsung terpasang + aktif, tanpa browser/file
      manager. Galeri web tetap hidup untuk berbagi link.
    - **Katalog (Bag.1):** `docs/themes/catalog.json` statis di GitHub
      Pages (formatVersion 1; per tema: id, nama, penulis, deskripsi,
      berkas pratinjau, berkas tema, ukuran byte, minAppVersion).
      Menambah tema galeri berikutnya cukup menambah entri katalog +
      berkas tema/pratinjau di `docs/themes/`, TANPA update APK.
      Entri hanya boleh menyebut nama berkas polos di folder galeri;
      aplikasi yang menyusun URL ke host resmi
      arbdevai.github.io/sboard/themes/, jadi katalog tidak bisa
      menunjuk host asing. Validasi menolak URL/path/"..", ukuran
      berkas di luar batas import (maks 5 MB), id ganda, dan versi
      format tidak dikenal. Unit test membaca katalog asli di docs
      dan membuktikan id/nama/ukuran/minAppVersion persis berkas
      tema yang hidup. Isi galeri web disamakan dengan katalog.
    - **Galeri in-app (Bag.2):** halaman "Galeri Tema" grid 2 kolom
      mengikuti gaya halaman Tema; pratinjau diunduh + di-cache
      (decode di-sample), nama/penulis/ukuran/deskripsi dari katalog,
      catatan versi minimum tampil bila aplikasi lebih lama dari
      kebutuhan tema. Keadaan tombol: Pasang / Terpasang (ketuk =
      pakai tema yang sudah ada) / ✓ Aktif; tema bawaan Cyber Mecha
      terdeteksi terpasang. Ketuk Pasang: unduh dengan indikator
      kemajuan jujur + tombol Batal, lalu validasi dan dialog
      konfirmasi yang SAMA dengan import manual termasuk peringatan
      minAppVersion (tidak ada pemasangan diam-diam); sukses kembali
      ke halaman Tema, tema baru muncul di grid dan aktif. Batal/back
      di tengah unduhan aman, tidak ada tema setengah terpasang.
      Keadaan memuat (skeleton), katalog kosong, dan gagal
      jaringan/server masing-masing jelas + Coba lagi; katalog dan
      pratinjau terakhir di-cache di filesDir/theme-gallery sehingga
      membuka ulang menampilkan yang tersimpan dulu lalu menyegarkan.
    - **Keamanan unduhan:** hanya saat user membuka galeri (katalog +
      pratinjau) atau mengetuk Pasang; tidak ada unduhan latar. Hanya
      HTTPS ke arbdevai.github.io folder /sboard/themes/; redirect
      diperiksa satu per satu (maks 3) dan ditolak bila keluar host/
      folder. Batas ukuran: katalog 256 KB, pratinjau 2 MB (magic
      PNG/WebP/JPEG diperiksa), berkas tema 5 MB sama dengan import.
      HttpURLConnection tanpa library baru; contentLength dipakai
      (bukan contentLengthLong API 24) supaya legacy minSdk 21 aman.
    - **Per bagian:** Bag.1 katalog (remote `9a222a0`, CI run
      52688953012 success, catalog.json terverifikasi HTTP 200),
      Bag.2 galeri in-app (remote `bd93640`, CI run
      52689796079 success),
      Bag.3 rilis ini (remote `0abc9c7`, CI run 52690690384
      success, versionCode modern 10056, legacy 60056).
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.56 terbit (bukan draft), kedua APK ada, minSdk modern 29 /
      legacy 21, versionCode 10056/60056, native-code arm64-v8a +
      armeabi-v7a + x86_64 (ketiga .so di lib/armeabi-v7a/). Ukuran
      vs v1.0.55: modern 4.108.371 byte (dari 4.075.603, +32.768),
      legacy 2.143.533 byte (dari 2.126.974, +16.559). URL katalog
      dan kedua berkas tema terverifikasi HTTP 200 sesudah rilis.
    - **Verifikasi user (pending):** update ke v1.0.56 -> (1) tombol
      Unduh tema lain membuka galeri di dalam aplikasi; (2) katalog +
      pratinjau termuat; (3) Pasang RGB Neon/Cyber Mecha langsung
      aktif sesudah dialog konfirmasi; (4) keadaan Terpasang/✓ Aktif
      benar; (5) offline: pesan jelas + Coba lagi, katalog tersimpan
      tetap tampil; (6) batal unduhan aman; (7) update in-app dari
      v1.0.55; (8) legacy Android 5/J1 Ace.
  - **Entri 62 — perluasan format tema generik (persiapan v1.0.57,
    Bag.1, belum rilis):** tiga celah format v1.0.56 ditutup sebagai
    data generik, tanpa code khusus tema dan tanpa cek id tema.
    (1) `spaceIconAsset`: stiker tombol spasi (ter-bundle atau aset
    bawaan hybrid); ikon ter-resolve menggantikan teks "Sboard" + awan,
    kosong/gagal = perilaku lama persis. (2) Label peran stabil tombol
    fungsi di peta per tombol yang sudah ada (`keyIconMap`/
    `keyColorMap`/`keyTextColorMap`/`keyGradientMap`): `shift`,
    `backspace`, `sym` (?123/ABC/123/halaman simbol 2), `emoji`,
    `enter` (alias `action`, `enter` menang) — label tampil fungsi
    berubah antar mode jadi tidak dipakai. Prioritas latar: gradasi
    per tombol > gradasi enter > warna per tombol > `actionKeyColor` >
    gradasi aksi bersama; keadaan modifier aktif tetap menang atas
    warna/gradasi per tombol; label IME enter menang atas ikon tema.
    Label asing tidak ditolak (pola label bebas lama), hanya tidak
    pernah cocok. (3) `suggestionStripIcons` (maks 12, boleh berulang):
    strip dekoratif tengah bilah saran HANYA saat tidak ada saran dan
    tidak ada seleksi, diputuskan fungsi murni `suggestionStripContent`
    (seleksi > saran > strip > teks lama); saran tidak pernah
    berkurang. Render keyboard + pratinjau mini halaman Tema membaca
    field baru; bitmap lewat cache `ThemeStore.loadIconBitmaps` yang
    kini memuat semua aset terujuk kecuali gambar latar (decode sekali,
    nol biaya per ketikan). Validasi import: nama aset aman, strip
    maks 12, aset field baru wajib ada di bundle atau nama bawaan
    dikenal, ekstra tetap ditolak; export membundel aset field baru
    lewat `referencedAssetNames`. `minAppVersion` terhitung 1.0.57 dari
    tiap fitur baru; tema lama tetap versi lamanya. Versi aplikasi
    TIDAK dinaikkan di bagian ini (rilis v1.0.57 bagian berikutnya,
    sesudah aset/tema Pita).
  - **Entri 63 — tema galeri Pita Hitam/Pita Susu (persiapan v1.0.57,
    Bag.2, belum rilis):** dua berkas galeri
    `docs/themes/Pita-Hitam.sboardtheme` (269.182 byte, latar abu
    terang) dan `Pita-Susu.sboardtheme` (269.171 byte, latar pink
    susu), id `pita_hitam`/`pita_susu`, author Sboard, minAppVersion
    1.0.57, BUKAN tema bawaan dan tanpa code khusus. Masing-masing
    membundel 16 stiker WebP 256x256 hitam-pink glossy (total aset
    266.188 byte): kucing pita di spasi (`spaceIconAsset`), hati-pita
    di shift, tapak di emoji, kelinci di enter, paus/gelas/hati/
    bunga/tanda tanya di huruf W/U/A/V/M, strip saran 7 stiker
    (angsa, buku, bulan, pita, sepatu bot, amplop, jangkar); F/J,
    backspace, emoji hitam glossy, sym/koma/titik pink, tombol kaca
    gradasi putih + border putih-pink + glow pink lembut, huruf
    hitam tebal. Katalog galeri kini 4 tema; pratinjau
    `pita-hitam.png`/`pita-susu.png` dirender dari aset stiker asli.
    Unit test membaca kedua berkas + katalog asli lewat
    `ThemePackageCodec` (aset terujuk = ter-bundle persis,
    minAppVersion terhitung 1.0.57, id tidak ada di tema bawaan).
    Versi aplikasi TIDAK dinaikkan di bagian ini; rilis v1.0.57
    bagian berikutnya. Belum terbukti di HP: tampilan akhir kedua
    tema sesudah rilis 1.0.57.
  - **Entri 64 — v1.0.57: format tema generik + tema Pita Hitam/
    Pita Susu (2026-12-30).**
    - **Asal:** referensi keyboard kaca hitam-pink kawaii dari user
      membuktikan tiga celah format v1.0.56: tidak ada stiker tombol
      spasi, tombol fungsi berbagi satu warna tanpa ikon per tombol,
      dan bilah saran tidak bisa dihias. User memilih kedua varian
      tema (latar abu terang + pink susu) dan menyetujui perluasan
      format generik, bukan code khusus tema.
    - **Perluasan format (Bag.1, detail Entri 62):** `spaceIconAsset`
      (stiker spasi menggantikan teks "Sboard" + awan),
      label peran stabil tombol fungsi (`shift`/`backspace`/`sym`/
      `emoji`/`enter`, alias `action`) di peta per tombol yang sudah
      ada, dan `suggestionStripIcons` maks 12 yang hanya tampil saat
      tidak ada saran kata dan tidak ada seleksi — saran kata tidak
      pernah hilang atau berkurang. `minAppVersion` terhitung 1.0.57
      dari tiap fitur baru; aplikasi lama memberi peringatan jelas
      saat memasang tema yang memakainya, bukan render polos diam-
      diam. Tema lama tetap versi minimum lamanya.
    - **Tema galeri (Bag.2, detail Entri 63):** Pita Hitam
      (269.182 byte) dan Pita Susu (269.171 byte), masing-masing
      membundel 16 stiker, minAppVersion 1.0.57, bukan tema bawaan.
      Katalog galeri kini 4 tema; pasang dari galeri di dalam
      aplikasi atau galeri web, tanpa update APK berikutnya untuk
      tema galeri baru.
    - **Per bagian:** Bag.1 format generik (remote `7bad655` +
      `27a89af`), Bag.2 tema Pita (remote `a57a956`, CI run
      52698203126 success, katalog + kedua berkas Pita terverifikasi
      HTTP 200), Bag.3 rilis ini (remote `db4c75a`, CI run
      52698659503 success, versionCode modern 10057, legacy 60057).
    - **Artefak terverifikasi dari APK unduhan release:** release
      v1.0.57 terbit (bukan draft), kedua APK ada, minSdk modern 29 /
      legacy 21, versionCode 10057/60057, versionName 1.0.57,
      native-code arm64-v8a + armeabi-v7a + x86_64 (ketiga .so di
      lib/armeabi-v7a/). Ukuran vs v1.0.56: modern 4.124.755 byte
      (dari 4.108.371, +16.384), legacy 2.146.678 byte (dari
      2.143.533, +3.145). URL katalog dan kedua berkas Pita
      terverifikasi HTTP 200 sesudah rilis (269.182 / 269.171 byte).
    - **Verifikasi user (pending):** update ke v1.0.57 -> (1) pasang
      Pita Hitam + Pita Susu dari galeri, tampilan akhir sesuai
      referensi (kucing pita di spasi, strip stiker saat tidak ada
      saran); (2) saran kata tetap muncul normal saat mengetik dan
      strip tidak menimpanya; (3) tema lama (RGB Neon/Cyber Mecha)
      tidak berubah; (4) aplikasi lama (≤1.0.56) memberi peringatan
      minAppVersion saat memasang tema Pita; (5) update in-app dari
      v1.0.56; (6) legacy Android 5/J1 Ace.
  - **Entri 65 — v1.0.58: perbaikan stiker spasi/backspace
    (2026-12-30).**
    - **Asal:** screenshot user sesudah memasang Pita Hitam/Pita Susu
      dari galeri v1.0.57: semua stiker tampil kecuali kucing pita di
      spasi (spasi hanya gradasi pink + teks "Sboard"). Audit
      read-only membuktikan berkas tema + import/galeri benar
      (`spaceIconAsset` terujuk, tersalin, ter-decode); akar di
      render: cabang khusus `KeyType.SPACE` dan `KeyType.BACKSPACE`
      di `SboardKeyboardView.kt` memanggil `KeyView` tanpa
      `themeIconBitmaps` (default `emptyMap()`), sedangkan cabang
      tombol biasa dan `SuggestionsBar` meneruskannya. Akibatnya
      stiker tema ter-bundle di spasi/backspace mustahil tampil;
      warna/gradasi per tombol tidak terpengaruh. Test v1.0.57 hanya
      lapisan data (tidak ada test render Compose), jadi celah ini
      lolos CI.
    - **Perbaikan (Bag.1, remote `2955e29`, CI run 52701984630
      success):** `themeIconBitmaps = themeIconBitmaps` pada kedua
      pemanggilan `KeyView` cabang SPACE + BACKSPACE. Pemanggilan
      `KeyView` lain di repo hanya cabang biasa (sudah benar);
      pratinjau halaman Tema memakai `MiniKeyView` berbitmap sendiri
      (sudah benar). Pagar CI baru
      `.github/scripts/check_keyview_theme_bitmaps.py` di workflow:
      gagal bila ada pemanggilan `KeyView(` di `ui/keyboard` tanpa
      `themeIconBitmaps` dalam bloknya (definisi fungsi dan
      `MiniKeyView` tidak kena); teruji lokal menangkap pola lama
      (exit 1) dan meloloskan pola baru (exit 0). Gestur spasi/
      backspace, tema lama, saran kata tidak berubah.
    - **Rilis (Bag.2):** versionName 1.0.58, versionCode modern
      10058, legacy 60058. Tema yang sudah terpasang sembuh sendiri
      sesudah update (aset stiker sudah ada di folder tema), tanpa
      pasang/unduh ulang.
    - **Verifikasi user (pending):** update ke v1.0.58 -> (1) kucing
      pita tampil di spasi Pita Hitam/Pita Susu tanpa pasang ulang
      dan teks "Sboard" hilang saat ikon tampil; (2) gestur spasi
      (glide/long-press) + repeat backspace tetap normal; (3) tema
      lama tidak berubah; (4) update in-app dari v1.0.57; (5) legacy
      Android 5/J1 Ace.
  - **Entri 66 — v1.0.59: Latar Keyboard kustom (2026-12-30).**
    - **Asal/metode:** user menyetujui mockup interaktif halaman
      Pengaturan "Latar Keyboard". Gambar pribadi adalah lapisan di
      atas latar tema apa pun; data tema tidak diubah, ganti tema
      gambar tetap nempel, hapus gambar kembali ke latar tema asli.
      Tanpa gambar terpasang (atau berkas gambar hilang/rusak),
      render keyboard persis seperti sebelum fitur ini.
    - **Kontrol (Bag.1, remote `d1ca4a4`):** entri Latar Keyboard di
      Tampilan & Tata Letak dengan keadaan gambar; halaman berisi
      pratinjau mini tema aktif di atas gambar, Pilih/Ganti gambar
      via SAF, Hapus latar dengan konfirmasi, tiga slider persen
      (Opacity gambar 10–100, Transparansi tombol 0–90, Gelapkan
      latar 0–70), dan pilihan Penuhi layar/Pas utuh. Default saat
      gambar pertama dipilih mengikuti mockup: 90/45/20 + Penuhi
      layar; ganti gambar dan hapus gambar mempertahankan nilai
      slider. Transparansi tombol adalah pengali alpha global
      permukaan tombol (0% = pengali 1, 45% = 0,55, 90% = 0,10),
      termasuk tombol fungsi/aksen/spasi, border, glow, bilah
      saran, dan toolbar; teks, ikon, dan stiker tetap pekat.
    - **Penyimpanan/performa:** gambar hanya lokal di
      `filesDir/keyboard_background/`, tidak diunggah. Saat dipilih:
      salin maks 25 MB, tolak bukan gambar/>80 megapiksel, koreksi
      orientasi EXIF (termasuk flip/transpose), downsample sisi
      terbesar maks 1600 px, kompres ulang WebP kualitas 82 maks
      6 MB, verifikasi decode, lalu ganti berkas lama; kegagalan
      tidak menyentuh latar lama dan memberi pesan jelas. Render
      memakai bitmap cache hasil decode sekali; tidak ada
      decode/blur per frame atau per ketikan. Backup JSON membawa
      nilai slider/fit, tetapi tidak membawa berkas gambar.
    - **Render (Bag.2, remote `c68f4d2`, CI run 52736114185
      success):** gambar pribadi menggantikan `backgroundImageAsset`
      tema saat terpasang (warna/gradasi tema tetap di bawah untuk
      area tak tertutup), opacity + lapisan gelap + fit diterapkan,
      pengali transparansi diteruskan ke semua tombol termasuk
      spasi/backspace, bilah saran, baris fungsi, dan toolbar
      pencarian emoji. Pratinjau halaman Tema tetap menunjukkan
      tema aslinya; hanya pratinjau halaman Latar Keyboard yang
      menumpuk gambar pribadi. Catatan CI jujur: run Bag.1
      52734628707 cancelled oleh concurrency push paralel tema,
      run turunan 52735117848 failure pada satu ekspektasi unit
      test sample size (4000x3000: implementasi menghasilkan 4,
      test awal menulis 2; ekspektasi dibetulkan), lalu run Bag.2
      di atas hijau membuktikan Bag.1 + perbaikan + Bag.2.
    - **Rilis (Bag.3):** versionName 1.0.59, versionCode modern
      10059, legacy 60059. Landing menyebut fitur latar kustom di
      daftar fitur (ikon SVG, tanpa emoji).
    - **Verifikasi user (pending):** update ke v1.0.59 ->
      (1) Pengaturan -> Tampilan & Tata Letak -> Latar Keyboard ->
      Pilih gambar foto asli, pratinjau + slider terasa seperti
      mockup; (2) berlaku di tema Pita/Salju/OLED dan ganti tema
      gambar tetap nempel; (3) Hapus latar balik ke latar tema
      asli; (4) mengetik + saran kata tidak delay/berkurang;
      (5) gambar besar dan foto rotasi EXIF tampil benar;
      (6) legacy Android 5/J1 Ace.
  - **Entri 67 — v1.0.60: getar terasa + pratinjau tekan lama besar
    (2026-12-30).**
    - **Asal:** adik user memakai Sboard dan mengeluh tidak ada
      getar saat tombol ditekan serta angka tekan lama kecil.
      User memilih dua ini dikerjakan sebelum terjemahan.
    - **Temuan audit:** keduanya sebenarnya sudah ada. Getar
      default menyala dengan saklar di Pengetikan & Gestur, tetapi
      hanya 18 ms amplitudo bawaan sistem tanpa pilihan kekuatan,
      sehingga di banyak HP nyaris tidak terasa. Gelembung
      pratinjau (Key Popup) default menyala, tetapi hanya 44 dp
      dengan font 24/21 sp, label angka sekunder di tombol 9 sp
      alpha 0,7, dan angka tekan lama di gelembung memakai warna
      aksen yang kontrasnya tergantung tema. Perbaikan menyesuaikan
      data ini, bukan membangun dobel.
    - **Getar (Bag.1, remote `ee9e6e6`, CI run 52742567926
      success):** pilihan kekuatan Lembut/Sedang/Kuat
      (12/25/40 ms, amplitudo 80/170/255 di API 26+ beramplitudo;
      legacy API 21-22 memakai durasi saja). Default Sedang:
      pengguna baru langsung merasakan tanpa menggali pengaturan,
      pengguna lama tidak melonjak jauh dari 18 ms lama. Saklar
      mati tetap mati total; repeat backspace tetap tanpa getar.
      Memilih kekuatan di Pengaturan memutar contoh getar.
      Kekuatan ikut backup JSON; cadangan lama tanpa field ini
      tidak mengubah nilai sekarang.
    - **Pratinjau (Bag.2, remote `0b71b3a`, CI run 52743526265
      success):** gelembung
      diperbesar ke 58 dp lebar, tinggi 60 dp (baris atas 52 dp),
      font 32/28 sp; angka/simbol tekan lama tampil paling besar
      dengan warna teks tema (kontras pasti, bukan aksen), huruf
      aslinya kecil di sudut. Label sekunder di tombol 9 -> 11 sp
      semibold lebih pekat. Latar gelembung dibuat nyaris pekat
      supaya tema kaca/latar pribadi tidak menenggelamkan huruf.
      Gelembung tombol paling tepi digeser 14 dp ke dalam supaya
      tidak terpotong tepi layar. Perilaku commit dan tekan lama
      tidak berubah; saklar Key Popup yang sudah ada tetap
      mengendalikan gelembung.
    - **Rilis (Bag.3):** versionName 1.0.60, versionCode modern
      10060, legacy 60060. Landing menambah kartu fitur getar +
      pratinjau besar (ikon SVG, tanpa emoji).
    - **Verifikasi user (pending):** update ke v1.0.60 ->
      (1) getar Sedang terasa pas, Lembut/Kuat beda nyata, contoh
      di Pengaturan bunyi, saklar mati benar-benar diam;
      (2) tekan lama tombol huruf: angka tampil besar terbaca
      sebelum jari lepas, termasuk baris atas dan tombol tepi;
      (3) mengetik cepat tidak terganggu gelembung/getar;
      (4) tema Pita/Salju + latar kustom tetap terbaca;
      (5) legacy Android 5/J1 Ace.
  - **Entri 68 — v1.0.61: angka tekan lama kecil superscript
    (2026-12-30).**
    - **Asal + klarifikasi:** sesudah v1.0.60 user menegaskan
      maksud keluhan angka tekan lama dengan contoh: "2 ini angka
      masih harusnya kecil". Yang diminta bukan gelembung pratinjau,
      melainkan karakter yang terkirim: tekan lama tombol berangka
      sekunder harus meng-commit angka kecil superscript
      (¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ⁰), bukan angka normal 1 2 3.
    - **Implementasi (remote `aa28763`, CI run 52748221492 success):**
      pemetaan murni `LongPressDigit.resolve` dipakai bersama oleh
      label sekunder tombol, gelembung pratinjau, dan commit di
      `SboardIME.handleKeyLongClick`, jadi yang terlihat selalu sama
      dengan yang terkirim. Hanya secondaryLabel satu digit ASCII
      yang diubah; simbol sekunder (! @ # dst saat baris angka
      khusus aktif dan simbol baris lain) tidak berubah. Baris
      angka khusus dan halaman simbol ?123 tetap menginput angka
      normal. Jalur Ctrl/Alt terminal sengaja tetap memakai simbol
      asli supaya shortcut tidak berubah.
    - **Saklar:** "Angka Tekan Lama Kecil" di Pengetikan & Gestur,
      default MENYALA sesuai mau user, dengan contoh ² vs 2 di teks
      pengaturan. Dimatikan = tekan lama meng-commit angka normal
      seperti sebelum v1.0.61 dan label tombol ikut angka normal.
      Nilai saklar ikut backup JSON; cadangan lama tanpa field ini
      tidak mengubah nilai sekarang. Unit test pemetaan
      digit-ke-superscript, saklar mati, simbol tak berubah, dan
      round-trip backup.
    - **Audit jalur digit:** tidak ada deteksi OTP/kode berbasis
      digit di aplikasi; sensitivitas clipboard berasal dari
      metadata sistem, bukan parsing angka, jadi superscript tidak
      bisa salah dikenali sebagai kode. Superscript bukan huruf,
      sehingga mengakhiri composing word sama seperti digit dan
      tidak masuk saran kata/pintasan.
    - **Rilis:** versionName 1.0.61, versionCode modern 10061,
      legacy 60061. Landing menyebut angka kecil tekan lama
      (ikon SVG, tanpa emoji).
    - **Verifikasi user (pending):** update ke v1.0.61 ->
      (1) tekan lama q terkirim ¹ di WhatsApp/chat dan label
      tombol menunjukkan ¹; (2) baris angka khusus tetap angka
      normal; (3) matikan saklar Angka Tekan Lama Kecil, tekan
      lama balik angka normal; (4) legacy Android 5/J1 Ace.

  - **Entri 69 — v1.0.62: angka kecil di layout baris angka
    (2026-12-30).**
    - **Audit (data, bukan asumsi):** user memakai baris angka
      khusus; di layout itu label tekan lama qwerty adalah simbol
      !@#$%^&*() (KeyLayoutProvider) dan tombol baris angka
      secondaryLabel-nya null, jadi superscript v1.0.61 tidak
      terjangkau sama sekali. Pemetaan tidak rusak, slot tekan lama
      angkanya yang tidak ada.
    - **Opsi A pilihan user:** tekan lama tombol baris angka khusus
      meng-commit angka kecil superscript (tekan lama 2 terkirim
      ²), ketuk biasa tetap angka normal, simbol tekan lama qwerty
      utuh. Mengikuti saklar "Angka Tekan Lama Kecil": menyala =
      secondaryLabel tombol baris angka adalah superscript-nya
      (label sudut + gelembung pratinjau jujur menunjukkan hasil),
      mati = secondaryLabel null, label sudut hilang dan tekan
      lama kembali tidak menghasilkan apa-apa (bukan angka normal
      dobel). Jalur Ctrl/Alt terminal dinormalkan ke digit asal.
      Layout tanpa baris angka khusus, halaman simbol ?123, dan
      numpad tidak berubah. Teks saklar di pengaturan diperbarui.
    - **Implementasi (remote `f1c0372`):** LongPressDigit
      numberRowSecondary + originalDigit, getNumberRow menerima
      keadaan saklar, rows di SboardKeyboardView dibangun ulang
      saat saklar berubah. Unit test pemetaan baris angka, saklar
      mati, dan layout tanpa baris angka tetap.
    - **Rilis:** versionName 1.0.62, versionCode modern 10062,
      legacy 60062. Landing menyebut tekan lama baris angka.
    - **Verifikasi user (pending):** update ke v1.0.62 di layout
      baris angka + tema Pita -> (1) tekan lama 2 terkirim ²,
      label sudut ² terlihat; (2) ketuk 2 tetap 2; (3) tekan lama
      q tetap !; (4) matikan saklar, label sudut hilang dan tekan
      lama baris angka tidak menghasilkan apa-apa; (5) layout
      tanpa baris angka tekan lama q tetap ¹; (6) legacy.
