package com.sahalos.sboard.sync

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.ChildEventListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.Query
import com.google.firebase.database.ValueEventListener
import com.sahalos.sboard.R
import com.sahalos.sboard.clipboard.SboardClipboardManager
import com.sahalos.sboard.data.SboardPreferences
import java.security.KeyFactory
import java.security.PublicKey
import java.security.spec.X509EncodedKeySpec
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/** Info satu room untuk UI Pengaturan. */
data class SyncRoomInfo(
    val roomId: String,
    val name: String,
    val isOwner: Boolean,
    val memberCount: Int
)

/** Info satu anggota room untuk UI Pengaturan. */
data class SyncMemberInfo(
    val uid: String,
    val email: String,
    val joinedAt: Long,
    val isOwner: Boolean,
    val isSelf: Boolean,
    /** Kunci publik RSA anggota (dipakai saat rotate kunci ruangan). */
    val pubKey: String,
    /**
     * v1.0.43 Bag.3 / v1.0.48: true bila anggota adalah perangkat legacy
     * (API < 23). NAMA FIELD DIPERTAHANKAN demi kompatibilitas baris yang
     * sudah ada di RTDB, tapi artinya BERUBAH sejak v1.0.48: true = "kunci
     * ruangan untuk anggota ini dienkripsi PKCS#1 v1.5", BUKAN OAEP-SHA1.
     * (OAEP-SHA1 ternyata tidak bisa dipakai kunci privat Keystore di
     * API 21-22 — lihat KDoc RSA_TRANSFORMATION_PKCS1 di ClipboardCrypto.)
     * Default false = modern (OAEP-SHA256).
     */
    val oaepSha1: Boolean = false
)

/** Info satu permintaan gabung untuk UI Pengaturan. */
data class SyncJoinRequestInfo(
    val uid: String,
    val email: String,
    val pubKey: String,
    val code: String,
    val requestedAt: Long,
    /** v1.0.43 Bag.3: sama seperti [SyncMemberInfo.oaepSha1]. */
    val oaepSha1: Boolean = false
)

/** Info satu perangkat terdaftar untuk UI Pengaturan. */
data class SyncDeviceInfo(
    val deviceId: String,
    val name: String,
    val lastSeen: Long
)

/** Seluruh state sinkronisasi yang ditampilkan di Pengaturan. */
data class SyncUiState(
    val signedIn: Boolean = false,
    val email: String? = null,
    val syncEnabled: Boolean = false,
    val activeRoomId: String? = null,
    val rooms: List<SyncRoomInfo> = emptyList(),
    val members: List<SyncMemberInfo> = emptyList(),
    val joinRequests: List<SyncJoinRequestInfo> = emptyList(),
    val devices: List<SyncDeviceInfo> = emptyList(),
    val inviteCode: String? = null,
    val inviteExpiresAt: Long = 0,
    val busy: Boolean = false,
    val status: String? = null,
    /**
     * Status koneksi socket RTDB (v1.0.45, dari listener `.info/connected`):
     * true = terhubung ke server, false = tidak terhubung, null = belum
     * diketahui. Berbeda dari `signedIn` (status sign-in Google) — keduanya
     * ditampilkan terpisah di header seksi sinkronisasi.
     */
    val rtdbConnected: Boolean? = null,
    /** Sign-in Google sedang berjalan (dipakai indikator "Menghubungkan..."). */
    val signingIn: Boolean = false,
    /** Pesan error sign-in terakhir yang bisa dibaca user (null kalau tidak ada). */
    val signInError: String? = null,
    /** Waktu sign-in sukses terakhir (ms epoch, 0 kalau belum pernah). */
    val lastSignInAt: Long = 0,
    /** Waktu klip terakhir terkirim/diterima (ms epoch, 0 kalau belum ada). */
    val lastSyncAt: Long = 0
)

/** Transisi state sign-in yang murni (v1.0.39 — bisa di-unit-test). */
internal fun SyncUiState.withSignInStarted(): SyncUiState {
    return copy(signingIn = true, signInError = null)
}

internal fun SyncUiState.withSignInSuccess(email: String, now: Long): SyncUiState {
    return copy(
        signingIn = false,
        signedIn = true,
        email = email,
        lastSignInAt = now,
        signInError = null
    )
}

internal fun SyncUiState.withSignInError(message: String): SyncUiState {
    return copy(signingIn = false, signInError = message)
}

internal fun SyncUiState.withSignedOut(syncEnabled: Boolean): SyncUiState {
    return SyncUiState(syncEnabled = syncEnabled)
}

/**
 * Orkestrator sinkronisasi clipboard multi-perangkat (v1.0.38).
 *
 * Satu instance (singleton) dipakai bersama oleh MainActivity (Pengaturan)
 * dan SboardIME (penangkap clip). Listener RTDB dipasang sekali saja dan
 * dijaga refcount start/stop supaya tidak ganda saat kedua komponen hidup.
 *
 * Alur: Google Sign-In → ruang pribadi otomatis dibuat (atau dimuat) →
 * kunci ruangan AES-256 per room, dibagikan ke anggota terenkripsi kunci
 * publik RSA perangkatnya → clip teks dienkripsi lalu push ke
 * rooms/{roomId}/clips, perangkat lain mendekripsi dan menulis ke clipboard
 * sistem. Invite: kode 8 karakter (24 jam, sekali pakai) → join request →
 * owner approve → kunci ruangan dikirim terenkripsi.
 *
 * Tanpa Cloud Functions (butuh Blaze = kartu kredit): expire 1 jam dan
 * auto-approve perangkat sendiri dikerjakan client.
 */
class ClipboardSyncManager private constructor(private val appContext: Context) {

    companion object {
        private const val TAG = "ClipboardSyncManager"

        /** Batas tunggu jawaban server saat membuat kode invite (v1.0.45). */
        private const val CREATE_INVITE_TIMEOUT_MS = 15_000L

        @Volatile
        private var instance: ClipboardSyncManager? = null

        fun get(context: Context): ClipboardSyncManager {
            return instance ?: synchronized(this) {
                instance ?: ClipboardSyncManager(context.applicationContext).also { instance = it }
            }
        }
    }

    private val preferences = SboardPreferences(appContext)
    private val keyStore = SyncKeyStore(appContext)
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
    private val systemClipboard =
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(SyncUiState())
    val uiState: StateFlow<SyncUiState> = _uiState.asStateFlow()

    /** Id perangkat ini (ANDROID_ID, stabil walau aplikasi diinstal ulang). */
    private val deviceId: String =
        Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
            ?: UUID.randomUUID().toString()
    private val deviceName: String = Build.MODEL

    private val startLock = Any()

    @Volatile
    private var refCount: Int = 0
    private var prefsCollected: Boolean = false
    private var authListener: FirebaseAuth.AuthStateListener? = null
    private var clipboardManager: SboardClipboardManager? = null

    @Volatile
    private var syncEnabled: Boolean = false
    private var uid: String? = null
    private var activeRoomId: String? = null
    private var roomKey: ByteArray? = null
    private var pendingJoinRoomId: String? = null

    private var clipsListener: ChildEventListener? = null
    private var clipsQuery: Query? = null
    /** Listener `.info/connected` (status koneksi RTDB) — dipasang sekali di start(). */
    private var connectedListener: ValueEventListener? = null
    /** Nomor urut percobaan createInvite — timeout hanya berlaku untuk percobaan terbaru. */
    @Volatile
    private var inviteSeq: Int = 0
    // Listener room dipecah per node (bukan di rooms/$roomId): Rules tidak
    // memberi .read di level room supaya keys/{uid} tidak bisa dibaca
    // anggota lain — baca di level room akan ditolak Rules.
    private var membersListener: ValueEventListener? = null
    private var requestsListener: ValueEventListener? = null
    private var ownerListener: ValueEventListener? = null
    private var roomOwnerUid: String? = null
    private var userRoomsListener: ValueEventListener? = null
    private var devicesListener: ValueEventListener? = null
    private var keyListener: ValueEventListener? = null

    /** Permintaan gabung yang sedang diproses (anti approve ganda). */
    private val approvalsInFlight = mutableSetOf<String>()

    /** Satu pembuatan/repair room pribadi sedang berjalan (v1.0.47). */
    private val roomSetupInFlight = AtomicBoolean(false)

    /**
     * v1.0.48: percobaan re-key per room dalam proses ini (loop guard).
     * Kunci lama ber-OAEP-SHA1 tidak bisa dibuka dengan PKCS1 — bila
     * dekripsi gagal, perangkat meminta kunci baru (requestJoin ulang);
     * bila owner masih di v1.0.47, ia mengenkripsi OAEP-SHA1 lagi, jadi
     * percobaan HARUS dibatasi. Reset bila dekripsi berhasil; counter
     * hilang saat app restart (proses baru = percobaan baru).
     */
    private val rekeyAttempts = mutableMapOf<String, Int>()
    private val maxRekeyAttempts = 3

    /**
     * v1.0.48: blob terakhir yang gagal didekripsi per room (loop guard).
     * Listener RTDB menembak onDataChange lagi dengan blob yang sama saat
     * di-attach ulang — tanpa guard ini, satu blob lama bisa menghabiskan
     * seluruh jatah percobaan dalam sekejap. Direset oleh ketukan Gabung
     * eksplisit (lihat [requestJoin]) dan saat dekripsi berhasil.
     */
    private val lastFailedKeyBlob = mutableMapOf<String, String>()

    /** Guard loop: teks yang baru saja ditulis dari clip remote. */
    private var lastInjectedText: String? = null
    private var lastInjectedAt: Long = 0

    /** Guard duplikat: teks lokal yang baru saja di-push. */
    private var lastPushedText: String? = null
    private var lastPushedAt: Long = 0
    private var lastPruneAt: Long = 0

    // ---- Siklus hidup ----

    /** Dipanggil dari MainActivity.onCreate dan SboardIME.onCreate. */
    fun attachClipboardManager(manager: SboardClipboardManager) {
        clipboardManager = manager
        manager.onLocalClip = { text -> onLocalClip(text) }
    }

    fun start() {
        val firstStart: Boolean
        synchronized(startLock) {
            refCount += 1
            firstStart = refCount == 1
        }
        if (!firstStart) return
        if (!prefsCollected) {
            prefsCollected = true
            scope.launch {
                preferences.syncEnabled.collect { enabled ->
                    syncEnabled = enabled
                    _uiState.update { state -> state.copy(syncEnabled = enabled) }
                    applySyncState()
                }
            }
            scope.launch {
                preferences.syncActiveRoomId.collect { storedRoomId ->
                    onStoredActiveRoomChanged(storedRoomId)
                }
            }
        }
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            onAuthChanged(firebaseAuth.currentUser)
        }
        authListener = listener
        auth.addAuthStateListener(listener)
        onAuthChanged(auth.currentUser)
        attachConnectedListener()
    }

    fun stop() {
        synchronized(startLock) {
            refCount = (refCount - 1).coerceAtLeast(0)
            if (refCount > 0) return
        }
        detachAllListeners()
    }

    // ---- Google Sign-In ----

    /** Intent sign-in Google; null kalau web client id tidak tersedia. */
    fun getSignInIntent(): Intent? {
        return try {
            val webClientId = appContext.getString(R.string.default_web_client_id)
            if (webClientId.isBlank()) {
                val message = "Sign-in Google tidak tersedia: web client id kosong di build ini."
                setStatus(message)
                return null
            }
            SyncLog.log("Masuk", "Memulai sign-in Google...")
            val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()
            GoogleSignIn.getClient(appContext, options).signInIntent
        } catch (e: Exception) {
            val message = "Gagal membuat intent sign-in: ${e.message}"
            Log.e(TAG, message)
            SyncLog.log("Masuk", message)
            setStatus("Sign-in Google tidak tersedia di build ini.")
            null
        }
    }

    /**
     * Titik masuk tunggal hasil activity sign-in (v1.0.40 bag. 2).
     * Intent hasil SELALU diteruskan ke handleSignInResult apa pun
     * resultCode-nya, supaya ApiException asli (mis. kode 10 konfigurasi
     * OAuth/SHA-1) terbaca dan dipetakan — bukan langsung "dibatalkan".
     * "Dibatalkan" hanya dipakai kalau Intent TIDAK ADA dan resultCode
     * CANCELED (satu-satunya bukti batal yang valid). Keputusan murni
     * di SyncUtils.resolveSignInAction (bisa unit-test).
     */
    fun handleSignInActivityResult(resultCode: Int, data: Intent?, onDone: (Boolean) -> Unit) {
        when (SyncUtils.resolveSignInAction(resultCode, data != null)) {
            SyncUtils.SignInResultAction.PROCESS_DATA -> {
                SyncLog.log("Masuk", "Hasil sign-in diterima (kode hasil $resultCode); membaca data hasil...")
                handleSignInResult(data, onDone)
            }
            SyncUtils.SignInResultAction.USER_CANCELLED -> {
                SyncLog.log("Masuk", "Sign-in dibatalkan user (kode hasil $resultCode, tanpa data hasil).")
                onSignInCancelled()
                postDone(onDone, false)
            }
            SyncUtils.SignInResultAction.FAILED -> {
                onSignInFailed("Sign-in gagal (kode hasil $resultCode, tanpa data hasil).")
                postDone(onDone, false)
            }
        }
    }

    /**
     * Dipanggil dari Settings dengan data hasil sign-in.
     * v1.0.39: SEMUA jalur memberi umpan balik — tidak ada lagi jalur bisu.
     * `signingIn` di-set selama proses, `signedIn`/`email` di-update langsung
     * begitu kredensial Firebase sukses (tidak hanya mengandalkan
     * AuthStateListener), dan error dipetakan ke pesan yang bisa dibaca.
     */
    fun handleSignInResult(data: Intent?, onDone: (Boolean) -> Unit) {
        _uiState.update { state -> state.withSignInStarted() }
        if (data == null) {
            val message = "Sign-in gagal: tidak ada data hasil dari Google."
            _uiState.update { state -> state.withSignInError(message) }
            setStatus(message)
            postDone(onDone, false)
            return
        }
        scope.launch {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(data)
                    .getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken == null) {
                    val message = "Sign-in gagal: Google tidak memberikan id token."
                    _uiState.update { state -> state.withSignInError(message) }
                    setStatus(message)
                    postDone(onDone, false)
                    return@launch
                }
                val email = account.email ?: ""
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                auth.signInWithCredential(credential)
                    .addOnSuccessListener {
                        _uiState.update { state ->
                            state.withSignInSuccess(email, System.currentTimeMillis())
                        }
                        setStatus("Masuk berhasil sebagai $email.")
                        postDone(onDone, true)
                    }
                    .addOnFailureListener { e ->
                        val message = "Sign-in Firebase gagal: ${e.message}"
                        _uiState.update { state -> state.withSignInError(message) }
                        setStatus(message)
                        postDone(onDone, false)
                    }
            } catch (e: ApiException) {
                // v1.0.40 bag. 2: catat kode mentah untuk diagnosis — pesan
                // yang dipetakan di bawah sudah berisi kode ini juga.
                SyncLog.log("Masuk", "Google Sign-In mengembalikan ApiException kode ${e.statusCode}.")
                val message = SyncUtils.signInErrorMessage(e.statusCode, e.message)
                _uiState.update { state -> state.withSignInError(message) }
                setStatus(message)
                postDone(onDone, false)
            } catch (e: Exception) {
                val message = "Sign-in Google gagal: ${e.message}"
                _uiState.update { state -> state.withSignInError(message) }
                setStatus(message)
                postDone(onDone, false)
            }
        }
    }

    /** Pemilih akun Google dibatalkan user (RESULT_CANCELED) — dulu jalur bisu. */
    fun onSignInCancelled() {
        val message = "Sign-in dibatalkan."
        _uiState.update { state -> state.withSignInError(message) }
        setStatus(message)
    }

    /** Hasil sign-in bukan OK dan bukan CANCELED — dulu jalur bisu. */
    fun onSignInFailed(message: String) {
        _uiState.update { state -> state.withSignInError(message) }
        setStatus(message)
    }

    /** Callback sign-in selalu di main thread (aman untuk Toast/UI). */
    private fun postDone(onDone: (Boolean) -> Unit, success: Boolean) {
        android.os.Handler(android.os.Looper.getMainLooper()).post { onDone(success) }
    }

    fun signOut() {
        scope.launch {
            try {
                val webClientId = appContext.getString(R.string.default_web_client_id)
                val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                    .requestIdToken(webClientId)
                    .requestEmail()
                    .build()
                GoogleSignIn.getClient(appContext, options).signOut()
            } catch (e: Exception) {
                Log.w(TAG, "Sign-out Google gagal: ${e.message}")
            }
            auth.signOut()
        }
        detachAllListeners()
        uid = null
        roomKey = null
        activeRoomId = null
        pendingJoinRoomId = null
        SyncLog.log("Masuk", "Keluar dari sinkronisasi.")
        _uiState.update { state -> state.withSignedOut(syncEnabled) }
        setStatus("Keluar dari sinkronisasi. Klip lokal tidak berubah.")
    }

    fun setSyncEnabled(enabled: Boolean) {
        scope.launch { preferences.setSyncEnabled(enabled) }
    }

    fun clearStatus() {
        _uiState.update { state -> state.copy(status = null) }
    }

    fun clearSignInError() {
        _uiState.update { state -> state.copy(signInError = null) }
    }

    /** Riwayat log sinkronisasi untuk UI Pengaturan. */
    val syncLogEvents = SyncLog.events

    /** Hapus riwayat log sinkronisasi di aplikasi. */
    fun clearSyncLog() {
        SyncLog.clear()
    }

    // ---- Auth & room ----

    private fun onAuthChanged(user: FirebaseUser?) {
        val newUid = user?.uid
        if (newUid == uid) {
            _uiState.update { state ->
                state.copy(signedIn = newUid != null, email = user?.email)
            }
            // v1.0.39: kalau setup room pernah gagal (mis. permission denied
            // di v1.0.38), coba lagi di sini — dulu cabang ini langsung return
            // tanpa retry, jadi room tidak pernah terbentuk.
            if (newUid != null && roomKey == null && activeRoomId == null) {
                scope.launch { ensurePersonalRoom(newUid) }
            }
            applySyncState()
            return
        }
        detachAllListeners()
        uid = newUid
        roomKey = null
        activeRoomId = null
        pendingJoinRoomId = null
        if (newUid == null) {
            SyncLog.log("Masuk", "Auth berubah: keluar.")
            _uiState.update { state -> state.withSignedOut(syncEnabled) }
            return
        }
        SyncLog.log("Masuk", "Auth berubah: masuk sebagai ${user.email}.")
        _uiState.update { state -> state.copy(signedIn = true, email = user.email) }
        registerDevice(newUid)
        scope.launch { ensurePersonalRoom(newUid) }
    }

    private fun onStoredActiveRoomChanged(storedRoomId: String?) {
        val currentUid = uid ?: return
        val target = storedRoomId ?: return
        if (target == activeRoomId) return
        scope.launch { activateRoom(target, currentUid) }
    }

    private fun registerDevice(userUid: String) {
        val deviceData = mapOf<String, Any>(
            "name" to deviceName,
            "lastSeen" to com.google.firebase.database.ServerValue.TIMESTAMP
        )
        database.getReference("users").child(userUid).child("devices").child(deviceId)
            .setValue(deviceData)
            .addOnFailureListener { e ->
                Log.w(TAG, "Gagal mendaftarkan perangkat: ${e.message}")
            }
    }

    /**
     * Pastikan ruang pribadi ada di server dan kunci lokalnya tersedia.
     * Setelah itu aktifkan room yang tersimpan di preferensi (atau ruang
     * pribadi kalau belum ada pilihan).
     *
     * v1.0.39: keberadaan room dicek lewat `users/$uid/rooms/$roomId`
     * (node milik sendiri, boleh dibaca). Dulu dicek lewat
     * `rooms/$roomId.get()` — Rules tidak memberi `.read` di level room,
     * jadi read itu SELALU permission-denied untuk room baru dan
     * `createPersonalRoom` tidak pernah jalan (penyebab utama sign-in bisu
     * di v1.0.38).
     */
    private fun ensurePersonalRoom(userUid: String) {
        val roomId = SyncUtils.personalRoomId(userUid)
        val localKey = keyStore.getRoomKey(roomId)
        if (localKey != null) {
            roomKey = localKey
            SyncLog.log("Room", "Kunci ruang pribadi ditemukan di perangkat.")
            // v1.0.47: kunci lokal ada belum tentu berarti server lengkap —
            // mapping bisa hilang (pembuatan berhenti di tengah). Verifikasi
            // + repair di latar belakang; aktivasi tidak diblokir bila
            // server sesaat tak terjangkau.
            verifyAndRepairPersonalRoom(userUid, roomId)
            scope.launch { activateStoredOrPersonal(userUid) }
            return
        }
        database.getReference("users").child(userUid).child("rooms").child(roomId).get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    SyncLog.log("Room", "Ruang pribadi belum ada, membuat baru...")
                    createPersonalRoom(userUid, roomId)
                } else {
                    SyncLog.log("Room", "Ruang pribadi ditemukan, memuat kunci...")
                    fetchOwnRoomKey(userUid, roomId)
                }
            }
            .addOnFailureListener { e ->
                val message = "Gagal memuat ruang sync: ${e.message}"
                setStatus(message)
            }
    }

    /**
     * Verifikasi mapping users/$uid/rooms/$roomId untuk ruang pribadi, lalu
     * repair bila tidak ada. Hanya untuk ruang pribadi (roomId ==
     * personalRoomId(uid)) — repair menulis owner, jadi tidak boleh jalan
     * untuk room orang lain. Repair memakai kunci lokal yang sudah ada
     * (bukan kunci baru) supaya perangkat lain yang memegang kunci lama
     * tidak kehilangan akses.
     */
    private fun verifyAndRepairPersonalRoom(userUid: String, roomId: String) {
        if (!SyncUtils.isPersonalRoom(roomId, userUid)) return
        val localKey = keyStore.getRoomKey(roomId) ?: return
        database.getReference("users").child(userUid).child("rooms").child(roomId).get()
            .addOnSuccessListener { snapshot ->
                if (!SyncUtils.shouldRepairPersonalRoom(
                        localKeyExists = true,
                        mappingExists = snapshot.exists()
                    )
                ) return@addOnSuccessListener
                SyncLog.log("Room", "Mapping ruang pribadi tidak ada di server, memperbaiki...")
                repairPersonalRoom(userUid, roomId, localKey)
            }
            .addOnFailureListener { e ->
                // Server sesaat tak terjangkau: jangan blokir aktivasi.
                // Repair dicoba lagi saat sign-in/aktivasi berikutnya.
                Log.w(TAG, "Verifikasi mapping ruang pribadi gagal: ${e.message}")
            }
    }

    private fun activateStoredOrPersonal(userUid: String) {
        scope.launch {
            val stored = preferences.syncActiveRoomId.firstOrNull()
            val target = stored ?: SyncUtils.personalRoomId(userUid)
            activateRoom(target, userUid)
        }
    }

    /** Konteks satu percobaan pembuatan/repair ruang pribadi (v1.0.47). */
    private class RoomSetupContext(
        val userUid: String,
        val roomId: String,
        val key: ByteArray,
        val encKey: String,
        val pubKeyB64: String,
        val now: Long,
        val email: String
    )

    /**
     * Buat ruang pribadi dari nol (tidak ada kunci lokal): kunci room baru
     * digenerate, lalu tulis bertahap owner → name → members → keys →
     * mapping (lihat runRoomSetup).
     *
     * v1.0.47: setValue({name, owner}) di level rooms/$roomId TIDAK PERNAH
     * lolos Rules — tidak ada .write di level room, dan rules child tidak
     * dievaluasi untuk tulis di parent (dibuktikan emulator RTDB, STATE.md
     * Entri 49). Karena itu meta ditulis sebagai dua tulis single-path
     * (owner dulu, lalu name), dan tiap langkah bisa diulang sendiri-sendiri.
     */
    private fun createPersonalRoom(userUid: String, roomId: String) {
        val key = ClipboardCrypto.generateRoomKey()
        val pubKeyB64 = keyStore.getDevicePublicKeyB64()
        if (pubKeyB64 == null) {
            setStatus("Gagal membuat kunci perangkat.")
            return
        }
        val publicKey = parsePublicKey(pubKeyB64)
        if (publicKey == null) {
            setStatus("Gagal membuat kunci perangkat.")
            return
        }
        val encKey = ClipboardCrypto.encryptRoomKeyForMember(key, publicKey, keyStore.isLegacyCrypto())
        val ctx = RoomSetupContext(
            userUid = userUid,
            roomId = roomId,
            key = key,
            encKey = encKey,
            pubKeyB64 = pubKeyB64,
            now = System.currentTimeMillis(),
            email = auth.currentUser?.email ?: ""
        )
        runRoomSetup(ctx)
    }

    /**
     * Repair ruang pribadi yang kuncinya sudah ada di perangkat ini:
     * jalankan rantai tulis yang sama dengan kunci LAMA (bukan kunci baru),
     * supaya perangkat lain yang memegang kunci lama tetap bisa membaca
     * clip. Dipakai saat mapping users/$uid/rooms/$roomId tidak ada di
     * server padahal kunci lokal ada.
     */
    private fun repairPersonalRoom(userUid: String, roomId: String, localKey: ByteArray) {
        val pubKeyB64 = keyStore.getDevicePublicKeyB64()
        if (pubKeyB64 == null) {
            setStatus("Gagal membuat kunci perangkat.")
            return
        }
        val publicKey = parsePublicKey(pubKeyB64)
        if (publicKey == null) {
            setStatus("Gagal membuat kunci perangkat.")
            return
        }
        val encKey = ClipboardCrypto.encryptRoomKeyForMember(localKey, publicKey, keyStore.isLegacyCrypto())
        val ctx = RoomSetupContext(
            userUid = userUid,
            roomId = roomId,
            key = localKey,
            encKey = encKey,
            pubKeyB64 = pubKeyB64,
            now = System.currentTimeMillis(),
            email = auth.currentUser?.email ?: ""
        )
        runRoomSetup(ctx)
    }

    /**
     * Rantai tulis pembuatan/repair room pribadi, satu langkah single-path
     * per giliran: owner → name → members → keys → mapping
     * users/$uid/rooms/$roomId. Tiap langkah mencatat mulai/sukses/gagal
     * beserta kode error di SyncLog; langkah yang sudah sukses bertahan,
     * percobaan berikutnya mengulang hanya langkah yang kurang (idempotent).
     * Guard: satu percobaan dalam satu waktu (roomSetupInFlight), dan
     * callback diabaikan bila uid berubah di tengah jalan (sign-out/in —
     * pola log 18:57 v1.0.46).
     */
    private fun runRoomSetup(ctx: RoomSetupContext) {
        if (!roomSetupInFlight.compareAndSet(false, true)) {
            SyncLog.log("Room", "Pembuatan room sudah berjalan, pemicu ganda diabaikan.")
            return
        }
        writeRoomOwnerStep(ctx)
    }

    private fun finishRoomSetup() {
        roomSetupInFlight.set(false)
    }

    /**
     * Satu langkah tulis single-path dalam rantai pembuatan room.
     * Pakai API callback (bukan Task) supaya kegagalan membawa kode error.
     * Bila uid berubah di tengah jalan, callback diabaikan (stale guard).
     * `continueOnPermissionDenied`: true hanya untuk langkah owner — bila
     * owner sudah ada milik sendiri tapi Rules live belum diperbarui
     * (aturan lama `!data.exists()`), lanjut ke langkah berikut yang akan
     * lolos karena owner == auth.uid; bila owner milik orang lain, langkah
     * name/members akan gagal dengan pesan yang menyebut langkahnya.
     */
    private fun writeRoomStep(
        label: String,
        ref: DatabaseReference,
        value: Any,
        startUid: String,
        continueOnPermissionDenied: Boolean,
        onSuccess: () -> Unit
    ) {
        if (uid != startUid) {
            SyncLog.log("Room", "$label dibatalkan: akun berubah di tengah pembuatan.")
            finishRoomSetup()
            return
        }
        SyncLog.log("Room", "$label...")
        ref.setValue(value) { error, _ ->
            if (uid != startUid) {
                SyncLog.log("Room", "$label dibatalkan: akun berubah di tengah pembuatan.")
                finishRoomSetup()
                return@setValue
            }
            if (error == null) {
                SyncLog.log("Room", "$label berhasil.")
                onSuccess()
            } else if (continueOnPermissionDenied && SyncUtils.isPermissionDeniedCode(error.code)) {
                SyncLog.log(
                    "Room",
                    "$label ditolak (kode ${error.code}) — owner mungkin sudah ada, lanjut ke langkah berikut."
                )
                onSuccess()
            } else {
                SyncLog.log("Room", "$label gagal (kode ${error.code}): ${error.message}")
                setStatus("$label gagal: ${error.message} (kode ${error.code})")
                finishRoomSetup()
            }
        }
    }

    private fun writeRoomOwnerStep(ctx: RoomSetupContext) {
        writeRoomStep(
            label = "Menulis owner room",
            ref = database.getReference("rooms").child(ctx.roomId).child("owner"),
            value = ctx.userUid,
            startUid = ctx.userUid,
            continueOnPermissionDenied = true,
            onSuccess = { writeRoomNameStep(ctx) }
        )
    }

    private fun writeRoomNameStep(ctx: RoomSetupContext) {
        writeRoomStep(
            label = "Menulis nama room",
            ref = database.getReference("rooms").child(ctx.roomId).child("name"),
            value = SyncUtils.PERSONAL_ROOM_NAME,
            startUid = ctx.userUid,
            continueOnPermissionDenied = false,
            onSuccess = { writeRoomMemberStep(ctx) }
        )
    }

    private fun writeRoomMemberStep(ctx: RoomSetupContext) {
        val member = mapOf<String, Any>(
            "joinedAt" to ctx.now,
            "email" to ctx.email,
            "pubKey" to ctx.pubKeyB64,
            "oaepSha1" to keyStore.isLegacyCrypto()
        )
        writeRoomStep(
            label = "Menulis anggota room",
            ref = database.getReference("rooms").child(ctx.roomId).child("members").child(ctx.userUid),
            value = member,
            startUid = ctx.userUid,
            continueOnPermissionDenied = false,
            onSuccess = { writeRoomKeyStep(ctx) }
        )
    }

    private fun writeRoomKeyStep(ctx: RoomSetupContext) {
        writeRoomStep(
            label = "Menulis kunci room",
            ref = database.getReference("rooms").child(ctx.roomId).child("keys").child(ctx.userUid),
            value = ctx.encKey,
            startUid = ctx.userUid,
            continueOnPermissionDenied = false,
            onSuccess = { writeRoomMappingStep(ctx) }
        )
    }

    private fun writeRoomMappingStep(ctx: RoomSetupContext) {
        writeRoomStep(
            label = "Menulis mapping room",
            ref = database.getReference("users").child(ctx.userUid).child("rooms").child(ctx.roomId),
            value = true,
            startUid = ctx.userUid,
            continueOnPermissionDenied = false,
            onSuccess = { finishRoomSetupSuccess(ctx) }
        )
    }

    private fun finishRoomSetupSuccess(ctx: RoomSetupContext) {
        keyStore.storeRoomKey(ctx.roomId, ctx.key)
        roomKey = ctx.key
        SyncLog.log("Room", "Ruang sync dibuat, kunci tersimpan di perangkat.")
        finishRoomSetup()
        scope.launch { activateStoredOrPersonal(ctx.userUid) }
        setStatus("Ruang sync dibuat. Sinkronisasi aktif.")
    }

    /**
     * v1.0.48: minta kunci baru HANYA bila blob yang gagal ini belum pernah
     * dimintakan ulang. Listener RTDB menembak onDataChange lagi dengan
     * blob yang sama saat di-attach ulang — tanpa guard ini, satu blob
     * lama bisa menghabiskan seluruh jatah percobaan dalam sekejap.
     * Ketukan Gabung eksplisit (kode invite) mereset guard ini di
     * [requestJoin] supaya retry manual selalu bisa.
     */
    private fun requestKeyAgainForNewBlob(userUid: String, roomId: String, encB64: String) {
        if (lastFailedKeyBlob[roomId] == encB64) {
            SyncLog.log("Room", "Kunci ruangan masih format lama, sudah dimintakan ulang — menunggu owner.")
            return
        }
        lastFailedKeyBlob[roomId] = encB64
        requestRoomKeyAgain(userUid, roomId)
    }

    /**
     * v1.0.48: minta kunci ruangan baru bila blob lama tidak bisa dibuka.
     * Dipakai saat dekripsi keys/{uid} gagal — kasus utama: blob lama
     * ber-OAEP-SHA1 (ditulis approveJoin v1.0.47 ke bawah) yang tidak bisa
     * dibuka dengan PKCS1. Memicu ulang requestJoin (kode kosong):
     * - request uid == owner → auto-approve oleh owner yang online
     *   ([maybeAutoApproveOwnRequests]), kunci ditulis ulang dengan
     *   padding yang benar untuk perangkat ini;
     * - request uid lain → owner menyetujui manual di Pengaturan.
     * Dibatasi [maxRekeyAttempts] per room per proses supaya tidak
     * mengulang tanpa henti bila owner masih di v1.0.47 (yang menulis
     * OAEP-SHA1 lagi). Counter di-reset saat dekripsi berhasil.
     * Mengembalikan true bila permintaan dikirim, false bila batas tercapai.
     */
    private fun requestRoomKeyAgain(userUid: String, roomId: String): Boolean {
        val attempts = (rekeyAttempts[roomId] ?: 0) + 1
        rekeyAttempts[roomId] = attempts
        if (attempts > maxRekeyAttempts) {
            SyncLog.log("Room", "Permintaan kunci baru dibatasi ($attempts/$maxRekeyAttempts). Pastikan perangkat owner sudah update ke v1.0.48.")
            setStatus("Kunci ruangan gagal dibuka. Pastikan perangkat owner sudah update ke v1.0.48, lalu ketuk Gabung lagi.")
            return false
        }
        SyncLog.log("Room", "Kunci ruangan tidak bisa dibuka (format lama), meminta kunci baru (percobaan $attempts/$maxRekeyAttempts).")
        requestJoin(roomId, userUid, "")
        return true
    }

    /** Ambil kunci ruangan milik perangkat ini dari node keys/{uid}. */
    private fun fetchOwnRoomKey(userUid: String, roomId: String) {
        database.getReference("rooms").child(roomId).child("keys").child(userUid).get()
            .addOnSuccessListener { snapshot ->
                val encB64 = snapshot.getValue(String::class.java)
                if (encB64 == null) {
                    // Room dibuat di perangkat lain dan perangkat ini belum
                    // punya kunci: minta gabung ke room sendiri; perangkat
                    // owner yang sedang online akan auto-approve.
                    SyncLog.log("Room", "Kunci ruangan belum ada di perangkat ini, meminta gabung.")
                    requestJoin(roomId, userUid, "")
                    return@addOnSuccessListener
                }
                val privateKey = keyStore.getDevicePrivateKey()
                if (privateKey == null) {
                    setStatus("Gagal membaca kunci perangkat.")
                    return@addOnSuccessListener
                }
                try {
                    val key = ClipboardCrypto.decryptRoomKey(encB64, privateKey, keyStore.isLegacyCrypto())
                    rekeyAttempts.remove(roomId)
                    lastFailedKeyBlob.remove(roomId)
                    keyStore.storeRoomKey(roomId, key)
                    roomKey = key
                    SyncLog.log("Room", "Kunci ruangan dimuat dari server.")
                    scope.launch { activateStoredOrPersonal(userUid) }
                } catch (e: Exception) {
                    setStatus("Gagal membuka kunci ruangan: ${e.message}")
                    requestKeyAgainForNewBlob(userUid, roomId, encB64)
                }
            }
            .addOnFailureListener { e ->
                setStatus("Gagal memuat kunci ruangan: ${e.message}")
            }
    }

    /**
     * Aktifkan satu room: muat kuncinya (lokal dulu, lalu server), lalu
     * pasang listener room + clip.
     */
    private fun activateRoom(roomId: String, userUid: String) {
        if (roomId == activeRoomId && roomKey != null) {
            applySyncState()
            return
        }
        val localKey = keyStore.getRoomKey(roomId)
        if (localKey != null) {
            roomKey = localKey
            activeRoomId = roomId
            _uiState.update { state -> state.copy(activeRoomId = roomId) }
            SyncLog.log("Room", "Room aktif: $roomId.")
            attachRoomListeners(roomId, userUid)
            applySyncState()
            // v1.0.47: ruang pribadi yang aktif dari kunci lokal belum tentu
            // lengkap di server (mapping bisa hilang) — verifikasi + repair
            // di latar belakang tanpa memblokir aktivasi. Untuk room orang
            // lain verifyAndRepairPersonalRoom langsung return (bukan ruang
            // pribadi), jadi aman dipanggil di sini.
            verifyAndRepairPersonalRoom(userUid, roomId)
            return
        }
        fetchOwnRoomKey(userUid, roomId)
    }

    /** Dipanggil dari UI untuk pindah room aktif. */
    fun switchRoom(roomId: String) {
        val currentUid = uid ?: return
        scope.launch { preferences.setSyncActiveRoom(roomId) }
        detachRoomListeners()
        detachClipsListener()
        activeRoomId = null
        roomKey = null
        scope.launch { activateRoom(roomId, currentUid) }
    }

    // ---- Listener ----

    private fun applySyncState() {
        if (refCount <= 0 || !syncEnabled || uid == null || activeRoomId == null || roomKey == null) {
            detachClipsListener()
            return
        }
        attachClipsListener()
    }

    private fun attachRoomListeners(roomId: String, userUid: String) {
        detachRoomListeners()
        roomOwnerUid = null
        val members = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onMembersChanged(snapshot, userUid)
            }

            override fun onCancelled(error: DatabaseError) {
                setStatus("Gagal membaca anggota: ${error.message}")
            }
        }
        membersListener = members
        database.getReference("rooms").child(roomId).child("members")
            .addValueEventListener(members)
        val requests = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                onRequestsChanged(snapshot)
            }

            override fun onCancelled(error: DatabaseError) {
                setStatus("Gagal membaca permintaan gabung: ${error.message}")
            }
        }
        requestsListener = requests
        database.getReference("rooms").child(roomId).child("joinRequests")
            .addValueEventListener(requests)
        val owner = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                roomOwnerUid = snapshot.getValue(String::class.java)
                maybeAutoApproveOwnRequests()
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Gagal membaca owner room: ${error.message}")
            }
        }
        ownerListener = owner
        database.getReference("rooms").child(roomId).child("owner")
            .addValueEventListener(owner)
        attachUserRoomsListener(userUid)
        attachDevicesListener(userUid)
    }

    private fun attachUserRoomsListener(userUid: String) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val roomIds = snapshot.children.mapNotNull { child -> child.key }
                refreshRoomsList(userUid, roomIds)
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Gagal membaca daftar room: ${error.message}")
            }
        }
        userRoomsListener = listener
        database.getReference("users").child(userUid).child("rooms")
            .addValueEventListener(listener)
    }

    private fun attachDevicesListener(userUid: String) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val devices = snapshot.children.mapNotNull { child ->
                    val map = child.value as? Map<*, *> ?: return@mapNotNull null
                    SyncDeviceInfo(
                        deviceId = child.key ?: "",
                        name = map["name"] as? String ?: "Perangkat",
                        lastSeen = (map["lastSeen"] as? Number)?.toLong() ?: 0L
                    )
                }
                _uiState.update { state -> state.copy(devices = devices) }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Gagal membaca daftar perangkat: ${error.message}")
            }
        }
        devicesListener = listener
        database.getReference("users").child(userUid).child("devices")
            .addValueEventListener(listener)
    }

    private fun refreshRoomsList(userUid: String, roomIds: List<String>) {
        if (roomIds.isEmpty()) {
            _uiState.update { state -> state.copy(rooms = emptyList()) }
            return
        }
        // Baca per node (name/owner/members), bukan rooms/$roomId sekaligus:
        // Rules tidak memberi .read di level room.
        val collected = mutableListOf<SyncRoomInfo>()
        var remaining = roomIds.size
        roomIds.forEach { roomId ->
            val roomRef = database.getReference("rooms").child(roomId)
            roomRef.child("name").get().addOnSuccessListener { nameSnap ->
                val name = nameSnap.getValue(String::class.java) ?: roomId
                roomRef.child("owner").get().addOnSuccessListener { ownerSnap ->
                    val owner = ownerSnap.getValue(String::class.java) ?: ""
                    roomRef.child("members").get().addOnSuccessListener { membersSnap ->
                        collected.add(
                            SyncRoomInfo(
                                roomId = roomId,
                                name = name,
                                isOwner = owner == userUid,
                                memberCount = membersSnap.childrenCount.toInt()
                            )
                        )
                        remaining -= 1
                        if (remaining <= 0) {
                            _uiState.update { state ->
                                state.copy(rooms = collected.sortedBy { room -> room.name })
                            }
                        }
                    }.addOnFailureListener {
                        remaining -= 1
                        if (remaining <= 0) {
                            _uiState.update { state ->
                                state.copy(rooms = collected.sortedBy { room -> room.name })
                            }
                        }
                    }
                }.addOnFailureListener {
                    remaining -= 1
                    if (remaining <= 0) {
                        _uiState.update { state ->
                            state.copy(rooms = collected.sortedBy { room -> room.name })
                        }
                    }
                }
            }.addOnFailureListener {
                remaining -= 1
                if (remaining <= 0) {
                    _uiState.update { state ->
                        state.copy(rooms = collected.sortedBy { room -> room.name })
                    }
                }
            }
        }
    }

    private fun onMembersChanged(snapshot: DataSnapshot, userUid: String) {
        val owner = roomOwnerUid ?: ""
        val members = snapshot.children.mapNotNull { child ->
            val memberUid = child.key ?: return@mapNotNull null
            SyncMemberInfo(
                uid = memberUid,
                email = child.child("email").getValue(String::class.java) ?: memberUid,
                joinedAt = (child.child("joinedAt").value as? Number)?.toLong() ?: 0L,
                isOwner = memberUid == owner,
                isSelf = memberUid == userUid,
                pubKey = child.child("pubKey").getValue(String::class.java) ?: "",
                oaepSha1 = child.child("oaepSha1").getValue(Boolean::class.java) ?: false
            )
        }
        _uiState.update { state -> state.copy(members = members) }
    }

    private fun onRequestsChanged(snapshot: DataSnapshot) {
        val requests = snapshot.children.mapNotNull { child ->
            val requestUid = child.key ?: return@mapNotNull null
            SyncJoinRequestInfo(
                uid = requestUid,
                email = child.child("email").getValue(String::class.java) ?: requestUid,
                pubKey = child.child("pubKey").getValue(String::class.java) ?: "",
                code = child.child("code").getValue(String::class.java) ?: "",
                requestedAt = (child.child("requestedAt").value as? Number)?.toLong() ?: 0L,
                oaepSha1 = child.child("oaepSha1").getValue(Boolean::class.java) ?: false
            )
        }
        _uiState.update { state -> state.copy(joinRequests = requests) }
        maybeAutoApproveOwnRequests()
    }

    // Auto-approve: permintaan gabung dari akun owner sendiri (perangkat
    // kedua dengan akun yang sama) disetujui otomatis oleh perangkat
    // owner yang sedang online — tanpa itu perangkat kedua tidak bisa
    // masuk ruang pribadinya sendiri.
    private fun maybeAutoApproveOwnRequests() {
        val owner = roomOwnerUid ?: return
        val currentUid = uid ?: return
        val roomId = activeRoomId ?: return
        if (owner != currentUid) return
        val key = roomKey ?: return
        if (key.isEmpty()) return
        _uiState.value.joinRequests.forEach { request ->
            if (request.uid == owner && !approvalsInFlight.contains(request.uid)) {
                approveJoinRequestInternal(roomId, request)
            }
        }
    }

    private fun attachKeyListener(roomId: String, userUid: String) {
        detachKeyListener()
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val encB64 = snapshot.getValue(String::class.java) ?: return
                val privateKey = keyStore.getDevicePrivateKey() ?: return
                try {
                    val key = ClipboardCrypto.decryptRoomKey(encB64, privateKey, keyStore.isLegacyCrypto())
                    rekeyAttempts.remove(roomId)
                    lastFailedKeyBlob.remove(roomId)
                    keyStore.storeRoomKey(roomId, key)
                    roomKey = key
                    pendingJoinRoomId = null
                    detachKeyListener()
                    // Daftarkan room ini di node users sendiri (Rules: tiap
                    // user hanya boleh menulis node users-nya sendiri).
                    // v1.0.47: kegagalan tulis dicatat dengan kode error —
                    // bila mapping tidak tertulis, repair idempotent di
                    // sign-in/aktivasi berikut akan menulisnya ulang.
                    database.getReference("users").child(userUid).child("rooms")
                        .child(roomId).setValue(true) { error, _ ->
                            if (error != null) {
                                SyncLog.log(
                                    "Room",
                                    "Gagal menulis mapping room setelah gabung " +
                                        "(kode ${error.code}): ${error.message}"
                                )
                            }
                        }
                    // Jadikan room yang baru diikuti sebagai room aktif.
                    scope.launch {
                        preferences.setSyncActiveRoom(roomId)
                        activateRoom(roomId, userUid)
                    }
                    setStatus("Berhasil bergabung. Sinkronisasi aktif.")
                } catch (e: Exception) {
                    setStatus("Gagal membuka kunci ruangan: ${e.message}")
                    requestKeyAgainForNewBlob(userUid, roomId, encB64)
                }
            }

            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Gagal menunggu kunci ruangan: ${error.message}")
            }
        }
        keyListener = listener
        database.getReference("rooms").child(roomId).child("keys").child(userUid)
            .addValueEventListener(listener)
    }

    private fun attachClipsListener() {
        val roomId = activeRoomId ?: return
        if (clipsListener != null) return
        val query = database.getReference("rooms").child(roomId).child("clips")
            .orderByChild("ts").limitToLast(SyncUtils.SYNC_HISTORY_LIMIT)
        val listener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                onRemoteClip(snapshot)
            }

            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
            }

            override fun onChildRemoved(snapshot: DataSnapshot) {
            }

            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {
            }

            override fun onCancelled(error: DatabaseError) {
                setStatus("Sinkronisasi dijeda: ${error.message}")
            }
        }
        clipsListener = listener
        clipsQuery = query
        query.addChildEventListener(listener)
        pruneExpiredClips(roomId)
    }

    private fun detachClipsListener() {
        val listener = clipsListener ?: return
        clipsQuery?.removeEventListener(listener)
        clipsListener = null
        clipsQuery = null
    }

    private fun detachRoomListeners() {
        val roomId = activeRoomId
        if (roomId != null) {
            val roomRef = database.getReference("rooms").child(roomId)
            membersListener?.let { listener -> roomRef.child("members").removeEventListener(listener) }
            requestsListener?.let { listener -> roomRef.child("joinRequests").removeEventListener(listener) }
            ownerListener?.let { listener -> roomRef.child("owner").removeEventListener(listener) }
        }
        membersListener = null
        requestsListener = null
        ownerListener = null
        roomOwnerUid = null
        userRoomsListener?.let { listener ->
            uid?.let { userUid ->
                database.getReference("users").child(userUid).child("rooms")
                    .removeEventListener(listener)
            }
        }
        userRoomsListener = null
        devicesListener?.let { listener ->
            uid?.let { userUid ->
                database.getReference("users").child(userUid).child("devices")
                    .removeEventListener(listener)
            }
        }
        devicesListener = null
    }

    private fun detachKeyListener() {
        val listener = keyListener ?: return
        val roomId = pendingJoinRoomId ?: activeRoomId
        val userUid = uid
        if (roomId != null && userUid != null) {
            database.getReference("rooms").child(roomId).child("keys").child(userUid)
                .removeEventListener(listener)
        }
        keyListener = null
    }

    /**
     * Pantau koneksi RTDB lewat `.info/connected` (v1.0.45).
     *
     * Aplikasi selama ini buta soal status koneksi: dengan persistence
     * aktif, tulis yang tidak pernah mendapat jawaban server menggantung
     * selamanya tanpa callback (bug invite: tombol ditekan, tidak terjadi
     * apa-apa, tidak ada pesan). Statusnya ditampilkan di header seksi
     * sinkronisasi dan dicatat di SyncLog setiap kali berubah.
     */
    private fun attachConnectedListener() {
        if (connectedListener != null) return
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val connected = snapshot.getValue(Boolean::class.java) == true
                _uiState.update { state -> state.copy(rtdbConnected = connected) }
                SyncLog.log(
                    "Koneksi",
                    if (connected) "Terhubung ke server RTDB." else "Tidak terhubung ke server RTDB."
                )
            }

            override fun onCancelled(error: DatabaseError) {
                _uiState.update { state -> state.copy(rtdbConnected = false) }
                SyncLog.log("Koneksi", "Listener koneksi dibatalkan: ${error.message}")
            }
        }
        connectedListener = listener
        database.getReference(".info/connected").addValueEventListener(listener)
    }

    private fun detachAllListeners() {
        connectedListener?.let { database.getReference(".info/connected").removeEventListener(it) }
        connectedListener = null
        _uiState.update { state -> state.copy(rtdbConnected = null) }
        detachClipsListener()
        detachRoomListeners()
        detachKeyListener()
    }

    // ---- Kirim & terima clip ----

    /** Dipanggil SboardClipboardManager setiap clip lokal baru tercatat. */
    fun onLocalClip(text: String) {
        val key = roomKey ?: return
        val roomId = activeRoomId ?: return
        if (!syncEnabled || uid == null) return
        val now = System.currentTimeMillis()
        if (text == lastInjectedText && now - lastInjectedAt < 10_000L) return
        if (text == lastPushedText && now - lastPushedAt < 2_000L) return
        if (text.toByteArray(Charsets.UTF_8).size > SyncUtils.MAX_CLIP_BYTES) {
            setStatus("Klip terlalu besar untuk disinkronkan (maks 100 KB).")
            return
        }
        lastPushedText = text
        lastPushedAt = now
        val sizeBytes = text.toByteArray(Charsets.UTF_8).size
        scope.launch {
            try {
                val encrypted = ClipboardCrypto.encryptClip(text, key)
                val clipData = mapOf<String, Any>(
                    "cipher" to encrypted.cipherB64,
                    "iv" to encrypted.ivB64,
                    "ts" to System.currentTimeMillis(),
                    "device" to deviceId
                )
                database.getReference("rooms").child(roomId).child("clips").push()
                    .setValue(clipData)
                    .addOnSuccessListener {
                        SyncLog.log("Kirim", "Klip $sizeBytes B terkirim ke cloud.")
                        _uiState.update { state -> state.copy(lastSyncAt = System.currentTimeMillis()) }
                    }
                    .addOnFailureListener { e ->
                        setStatus("Gagal mengirim klip: ${e.message}")
                    }
                pruneExpiredClips(roomId)
            } catch (e: Exception) {
                Log.e(TAG, "Gagal mengenkripsi klip: ${e.message}")
            }
        }
    }

    private fun onRemoteClip(snapshot: DataSnapshot) {
        val key = roomKey ?: return
        val map = snapshot.value as? Map<*, *> ?: return
        val device = map["device"] as? String
        if (device == deviceId) return
        val timestamp = (map["ts"] as? Number)?.toLong() ?: return
        if (SyncUtils.isClipExpired(timestamp)) return
        val cipherB64 = map["cipher"] as? String ?: return
        val ivB64 = map["iv"] as? String ?: return
        val text = try {
            ClipboardCrypto.decryptClip(ClipboardCrypto.EncryptedClip(cipherB64, ivB64), key)
        } catch (e: Exception) {
            SyncLog.log("Terima", "Clip remote gagal didekripsi, dibuang.")
            Log.w(TAG, "Clip remote gagal didekripsi, dibuang.")
            return
        }
        if (text.isBlank()) return
        val now = System.currentTimeMillis()
        if (text == lastInjectedText && now - lastInjectedAt < 10_000L) return
        lastInjectedText = text
        lastInjectedAt = now
        try {
            val clip = ClipData.newPlainText("Sboard Sync", text)
            systemClipboard?.setPrimaryClip(clip)
            val sizeBytes = text.toByteArray(Charsets.UTF_8).size
            SyncLog.log("Terima", "Klip $sizeBytes B diterima dari perangkat lain.")
            _uiState.update { state -> state.copy(lastSyncAt = now) }
        } catch (e: Exception) {
            Log.e(TAG, "Gagal menulis clipboard sistem: ${e.message}")
        }
    }

    /** Hapus clip cloud yang sudah lewat 1 jam (dibatasi 1x per 5 menit). */
    private fun pruneExpiredClips(roomId: String) {
        val now = System.currentTimeMillis()
        if (now - lastPruneAt < 5 * 60_000L) return
        lastPruneAt = now
        database.getReference("rooms").child(roomId).child("clips")
            .orderByChild("ts").endAt((now - SyncUtils.CLIP_TTL_MS).toDouble()).get()
            .addOnSuccessListener { snapshot ->
                var removed = 0
                snapshot.children.forEach { child ->
                    child.ref.removeValue()
                    removed += 1
                }
                if (removed > 0) {
                    SyncLog.log("Room", "$removed klip kedaluwarsa dihapus dari cloud.")
                }
            }
            .addOnFailureListener { e ->
                Log.w(TAG, "Gagal membersihkan clip kedaluwarsa: ${e.message}")
            }
    }

    // ---- Invite ----

    /**
     * Owner membuat kode invite 8 karakter (24 jam, sekali pakai).
     *
     * v1.0.45: setiap jalur meninggalkan jejak. Dulu fungsi ini `return`
     * diam-diam bila belum sign-in / belum ada room aktif, dan tulis
     * `updateChildren` yang tidak pernah mendapat jawaban server (koneksi
     * RTDB tidak terbentuk + persistence aktif) menggantung selamanya
     * tanpa callback — user menekan tombol dan tidak terjadi apa-apa.
     * Sekarang: early return memberi status yang terlihat, setiap
     * percobaan dicatat di SyncLog, dan timeout 15 detik mereset `busy`
     * dengan pesan yang jelas. Callback yang datang setelah timeout
     * diabaikan (penanda `finished`).
     */
    fun createInvite() {
        val currentUid = uid
        if (currentUid == null) {
            SyncLog.log("Invite", "createInvite dibatalkan: belum sign-in (uid null).")
            setStatus("Masuk dulu dengan Google sebelum membuat kode invite.")
            return
        }
        val roomId = activeRoomId
        if (roomId == null) {
            SyncLog.log("Invite", "createInvite dibatalkan: belum ada room aktif (uid=$currentUid).")
            setStatus("Belum ada room aktif — pastikan sign-in berhasil dan room pribadi terbentuk.")
            return
        }
        val attempt = ++inviteSeq
        val finished = AtomicBoolean(false)
        SyncLog.log("Invite", "Membuat kode invite (room=$roomId)...")
        val code = SyncUtils.generateInviteCode()
        val expiresAt = System.currentTimeMillis() + SyncUtils.INVITE_TTL_MS
        val updates = mapOf<String, Any?>(
            "invites/$code" to mapOf<String, Any>(
                "roomId" to roomId,
                "createdBy" to currentUid,
                "expiresAt" to expiresAt,
                "used" to false
            ),
            "rooms/$roomId/invites/$code" to mapOf<String, Any>(
                "createdBy" to currentUid,
                "expiresAt" to expiresAt,
                "used" to false
            )
        )
        _uiState.update { state -> state.copy(busy = true) }
        scope.launch {
            delay(CREATE_INVITE_TIMEOUT_MS)
            if (attempt == inviteSeq && finished.compareAndSet(false, true)) {
                _uiState.update { state -> state.copy(busy = false) }
                SyncLog.log("Invite", "Timeout membuat kode invite (15 dtk tanpa jawaban server).")
                setStatus("Tidak ada respon dari server saat membuat kode invite — periksa koneksi ke Firebase / status sinkronisasi.")
            }
        }
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                if (!finished.compareAndSet(false, true)) return@addOnSuccessListener
                _uiState.update { state ->
                    state.copy(busy = false, inviteCode = code, inviteExpiresAt = expiresAt)
                }
                SyncLog.log("Invite", "Kode invite dibuat: $code (berlaku 24 jam, sekali pakai).")
                setStatus("Kode invite dibuat, berlaku 24 jam, sekali pakai.")
            }
            .addOnFailureListener { e ->
                if (!finished.compareAndSet(false, true)) return@addOnFailureListener
                _uiState.update { state -> state.copy(busy = false) }
                SyncLog.log("Invite", "Gagal membuat kode invite: ${e.message}")
                setStatus("Gagal membuat kode invite: ${e.message}")
            }
    }

    /** Invitee memasukkan kode invite → kirim join request ke owner. */
    fun redeemInvite(codeInput: String) {
        val currentUid = uid ?: return
        val code = codeInput.trim().uppercase()
        if (code.length != SyncUtils.INVITE_CODE_LENGTH) {
            setStatus("Kode invite harus 8 karakter.")
            return
        }
        _uiState.update { state -> state.copy(busy = true) }
        database.getReference("invites").child(code).get()
            .addOnSuccessListener { snapshot ->
                if (!snapshot.exists()) {
                    _uiState.update { state -> state.copy(busy = false) }
                    setStatus("Kode invite tidak ditemukan.")
                    return@addOnSuccessListener
                }
                val used = snapshot.child("used").getValue(Boolean::class.java) ?: false
                val expiresAt = (snapshot.child("expiresAt").value as? Number)?.toLong() ?: 0L
                if (!SyncUtils.isInviteUsable(expiresAt, used)) {
                    _uiState.update { state -> state.copy(busy = false) }
                    setStatus("Kode invite sudah dipakai atau kedaluwarsa.")
                    return@addOnSuccessListener
                }
                val roomId = snapshot.child("roomId").getValue(String::class.java)
                if (roomId == null) {
                    _uiState.update { state -> state.copy(busy = false) }
                    setStatus("Kode invite rusak (tidak ada room).")
                    return@addOnSuccessListener
                }
                requestJoin(roomId, currentUid, code)
                _uiState.update { state -> state.copy(busy = false) }
            }
            .addOnFailureListener { e ->
                _uiState.update { state -> state.copy(busy = false) }
                setStatus("Gagal memeriksa kode invite: ${e.message}")
            }
    }

    private fun requestJoin(roomId: String, userUid: String, inviteCode: String) {
        if (inviteCode.isNotEmpty()) {
            // Gabung eksplisit oleh user (ketuk tombol Gabung dengan kode
            // invite): beri jatah percobaan re-key yang baru — mis. setelah
            // owner update ke v1.0.48, satu ketukan ini harus menyelesaikan
            // alur walau percobaan otomatis sebelumnya sudah mencapai batas.
            rekeyAttempts.remove(roomId)
            lastFailedKeyBlob.remove(roomId)
        }
        val pubKeyB64 = keyStore.getDevicePublicKeyB64()
        if (pubKeyB64 == null) {
            setStatus("Gagal membuat kunci perangkat.")
            return
        }
        val email = auth.currentUser?.email ?: ""
        val request = mapOf<String, Any>(
            "pubKey" to pubKeyB64,
            "requestedAt" to System.currentTimeMillis(),
            "code" to inviteCode,
            "email" to email,
            // v1.0.43 Bag.3 / v1.0.48: owner perlu tahu pemohon legacy
            // (PKCS#1 v1.5) atau modern (OAEP-SHA256) supaya kunci ruangan
            // dienkripsi dengan padding yang bisa dibuka pemohon. Nama field
            // "oaepSha1" DIPERTAHANKAN (kompatibilitas baris lama) — artinya
            // kini "legacy → PKCS1", bukan OAEP-SHA1. Rules mengizinkan
            // child tambahan.
            "oaepSha1" to keyStore.isLegacyCrypto()
        )
        database.getReference("rooms").child(roomId).child("joinRequests").child(userUid)
            .setValue(request)
            .addOnSuccessListener {
                pendingJoinRoomId = roomId
                attachKeyListener(roomId, userUid)
                setStatus("Permintaan gabung terkirim. Menunggu persetujuan owner.")
            }
            .addOnFailureListener { e ->
                setStatus("Gagal mengirim permintaan gabung: ${e.message}")
            }
    }

    /** Owner menyetujui permintaan gabung: kirim kunci ruangan terenkripsi. */
    fun approveJoinRequest(request: SyncJoinRequestInfo) {
        val roomId = activeRoomId ?: return
        approveJoinRequestInternal(roomId, request)
    }

    private fun approveJoinRequestInternal(roomId: String, request: SyncJoinRequestInfo) {
        val key = roomKey
        if (key == null) {
            setStatus("Kunci ruangan belum tersedia, coba lagi sebentar.")
            return
        }
        if (!approvalsInFlight.add(request.uid)) return
        val publicKey = parsePublicKey(request.pubKey)
        if (publicKey == null) {
            approvalsInFlight.remove(request.uid)
            setStatus("Kunci publik pemohon tidak valid.")
            return
        }
        val encKey = ClipboardCrypto.encryptRoomKeyForMember(key, publicKey, request.oaepSha1)
        val now = System.currentTimeMillis()
        // Catatan: entri users/{uid}/rooms TIDAK ditulis di sini — Rules hanya
        // mengizinkan tiap user menulis node users-nya sendiri. Invitee
        // menulis entri itu sendiri begitu kunci ruangan diterimanya
        // (lihat attachKeyListener).
        val updates = mapOf<String, Any?>(
            "rooms/$roomId/keys/${request.uid}" to encKey,
            "rooms/$roomId/members/${request.uid}" to mapOf<String, Any>(
                "joinedAt" to now,
                "email" to request.email,
                "pubKey" to request.pubKey,
                "oaepSha1" to request.oaepSha1
            ),
            "rooms/$roomId/joinRequests/${request.uid}" to null
        )
        val codeUpdates = if (request.code.isNotEmpty()) {
            mapOf<String, Any?>(
                "invites/${request.code}/used" to true,
                "rooms/$roomId/invites/${request.code}/used" to true
            )
        } else {
            emptyMap()
        }
        database.reference.updateChildren(updates + codeUpdates)
            .addOnSuccessListener {
                approvalsInFlight.remove(request.uid)
                setStatus("Anggota ${request.email} disetujui.")
            }
            .addOnFailureListener { e ->
                approvalsInFlight.remove(request.uid)
                setStatus("Gagal menyetujui: ${e.message}")
            }
    }

    /** Owner menolak permintaan gabung. */
    fun rejectJoinRequest(request: SyncJoinRequestInfo) {
        val roomId = activeRoomId ?: return
        database.getReference("rooms").child(roomId).child("joinRequests").child(request.uid)
            .removeValue()
            .addOnSuccessListener { setStatus("Permintaan ${request.email} ditolak.") }
            .addOnFailureListener { e -> setStatus("Gagal menolak: ${e.message}") }
    }

    /**
     * Owner menghapus anggota: anggota dikeluarkan, kunci ruangan di-rotate
     * (kunci baru dienkripsi ulang untuk anggota yang tersisa) supaya anggota
     * yang dihapus tidak bisa membaca clip baru.
     */
    fun revokeMember(memberUid: String) {
        val roomId = activeRoomId ?: return
        val currentUid = uid ?: return
        if (memberUid == currentUid) {
            setStatus("Owner tidak bisa mengeluarkan dirinya sendiri.")
            return
        }
        val newKey = ClipboardCrypto.generateRoomKey()
        val members = _uiState.value.members
        val remaining = members.filter { member -> member.uid != memberUid }
        val updates = mutableMapOf<String, Any?>()
        remaining.forEach { member ->
            val memberPubKey = parsePublicKey(member.pubKey)
            if (memberPubKey != null) {
                updates["rooms/$roomId/keys/${member.uid}"] =
                    ClipboardCrypto.encryptRoomKeyForMember(newKey, memberPubKey, member.oaepSha1)
            }
        }
        updates["rooms/$roomId/members/$memberUid"] = null
        updates["rooms/$roomId/keys/$memberUid"] = null
        _uiState.update { state -> state.copy(busy = true) }
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                keyStore.storeRoomKey(roomId, newKey)
                roomKey = newKey
                _uiState.update { state -> state.copy(busy = false) }
                setStatus("Anggota dikeluarkan, kunci ruangan sudah di-rotate.")
            }
            .addOnFailureListener { e ->
                _uiState.update { state -> state.copy(busy = false) }
                setStatus("Gagal mengeluarkan anggota: ${e.message}")
            }
    }

    /** Hapus semua clip cloud di room aktif. */
    fun clearCloudClips() {
        val roomId = activeRoomId ?: return
        database.getReference("rooms").child(roomId).child("clips").removeValue()
            .addOnSuccessListener { setStatus("Semua klip cloud di room ini dihapus.") }
            .addOnFailureListener { e -> setStatus("Gagal menghapus klip cloud: ${e.message}") }
    }

    /** Keluar dari room bersama (bukan ruang pribadi). */
    fun leaveRoom(roomId: String) {
        val currentUid = uid ?: return
        if (roomId == SyncUtils.personalRoomId(currentUid)) {
            setStatus("Ruang pribadi tidak bisa ditinggalkan.")
            return
        }
        val updates = mapOf<String, Any?>(
            "rooms/$roomId/members/$currentUid" to null,
            "rooms/$roomId/keys/$currentUid" to null,
            "users/$currentUid/rooms/$roomId" to null
        )
        database.reference.updateChildren(updates)
            .addOnSuccessListener {
                keyStore.deleteRoomKey(roomId)
                if (activeRoomId == roomId) {
                    scope.launch { preferences.setSyncActiveRoom(null) }
                    scope.launch { activateRoom(SyncUtils.personalRoomId(currentUid), currentUid) }
                }
                setStatus("Keluar dari room.")
            }
            .addOnFailureListener { e -> setStatus("Gagal keluar dari room: ${e.message}") }
    }

    // ---- Util ----

    private fun parsePublicKey(pubKeyB64: String): PublicKey? {
        return try {
            val bytes = ClipboardCrypto.decodeBase64(pubKeyB64)
            KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(bytes))
        } catch (e: Exception) {
            Log.e(TAG, "Kunci publik tidak valid: ${e.message}")
            null
        }
    }

    private fun setStatus(message: String) {
        Log.i(TAG, message)
        // v1.0.39: setiap status juga masuk ke log sinkronisasi di aplikasi,
        // supaya user bisa melihat riwayatnya di Pengaturan (dulu status
        // hanya satu baris yang mudah terlewat).
        SyncLog.log("Status", message)
        _uiState.update { state -> state.copy(status = message) }
    }
}
