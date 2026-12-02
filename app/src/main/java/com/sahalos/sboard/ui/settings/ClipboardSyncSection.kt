package com.sahalos.sboard.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import com.sahalos.sboard.sync.ClipboardSyncManager
import com.sahalos.sboard.sync.SyncJoinRequestInfo
import com.sahalos.sboard.sync.SyncLog
import com.sahalos.sboard.sync.SyncMemberInfo
import com.sahalos.sboard.sync.SyncUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Seksi "Sinkronisasi Clipboard" di Pengaturan (v1.0.38).
 *
 * Isi: masuk Google, on/off sync, daftar room + pindah room, anggota +
 * revoke, permintaan gabung (approve/tolak), buat kode invite, gabung
 * dengan kode, perangkat terdaftar, hapus klip cloud, keluar room.
 * Semua teks Bahasa Indonesia, mengikuti pola kartu Pengaturan yang ada.
 */
@Composable
fun ClipboardSyncSection(
    syncManager: ClipboardSyncManager,
    // v1.0.40 bag. 3: kalau disediakan, tombol "Lihat Semua" di grup log
    // membuka halaman Log (bukan dialog) — satu log terpadu. Null =
    // perilaku lama (dialog).
    onOpenLogPage: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val uiState by syncManager.uiState.collectAsStateWithLifecycle()
    val logEvents by syncManager.syncLogEvents.collectAsStateWithLifecycle()

    var inviteInput by remember { mutableStateOf("") }
    var revokeTarget by remember { mutableStateOf<SyncMemberInfo?>(null) }
    var approveTarget by remember { mutableStateOf<SyncJoinRequestInfo?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        // v1.0.40 bag. 2: delegasikan SEMUA hasil ke manager — Intent hasil
        // diteruskan apa pun resultCode-nya supaya ApiException asli terbaca.
        // Dulu CANCELED langsung dianggap "dibatalkan" tanpa membaca Intent
        // (laporan user 2026-12-01 16:55 WIB: tidak membatalkan tapi log
        // menulis "Sign-in dibatalkan.").
        syncManager.handleSignInActivityResult(result.resultCode, result.data) { success ->
            if (success) {
                Toast.makeText(context, "Masuk berhasil.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun launchSignIn() {
        val intent = syncManager.getSignInIntent()
        if (intent != null) signInLauncher.launch(intent)
        // intent null → manager sudah men-set status + log (web client id
        // kosong / gagal membuat intent), UI menampilkannya di bawah.
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = settingsSurface()),
        border = settingsCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Judul seksi sudah di SectionTitle di atas kartu ini.
            Text(
                text = "Salin di satu perangkat, tempel di perangkat lain. Teks dienkripsi " +
                    "end-to-end (AES-256-GCM), hanya teks, kedaluwarsa 1 jam.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Status koneksi PERSISTEN (v1.0.39): selalu terlihat di atas
            // seksi, jadi user tahu sudah terhubung atau belum.
            SyncConnectionHeader(uiState = uiState)

            if (uiState.signingIn) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Text(
                        text = "Menghubungkan ke Google...",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else if (uiState.busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            uiState.signInError?.let { error ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = error,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = {
                            syncManager.clearSignInError()
                            launchSignIn()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Coba lagi", fontSize = 12.sp)
                    }
                }
            }

            if (!uiState.signedIn) {
                Button(
                    onClick = { launchSignIn() },
                    enabled = !uiState.signingIn,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Masuk dengan Google", fontSize = 13.sp)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Akun",
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                        Text(
                            text = uiState.email ?: "-",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { syncManager.signOut() },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Keluar", fontSize = 12.sp)
                    }
                }

                SettingSwitchRow(
                    title = "Sinkronisasi Aktif",
                    subtitle = "Klip yang disalin dikirim terenkripsi ke room aktif.",
                    checked = uiState.syncEnabled,
                    onCheckedChange = { checked -> syncManager.setSyncEnabled(checked) }
                )

                if (uiState.syncEnabled) {
                    // Daftar room (kalau lebih dari satu): ketuk untuk pindah.
                    if (uiState.rooms.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SyncSubHeader(text = "Room")
                            uiState.rooms.forEach { room ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { syncManager.switchRoom(room.roomId) }
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = room.name,
                                        fontSize = 13.sp,
                                        fontWeight = if (room.roomId == uiState.activeRoomId) {
                                            FontWeight.Bold
                                        } else {
                                            FontWeight.Normal
                                        }
                                    )
                                    Text(
                                        text = if (room.roomId == uiState.activeRoomId) {
                                            "Aktif • ${room.memberCount} anggota"
                                        } else {
                                            "${room.memberCount} anggota"
                                        },
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // Anggota room aktif.
                    if (uiState.members.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SyncSubHeader(text = "Anggota")
                            uiState.members.forEach { member ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = member.email,
                                            fontSize = 13.sp
                                        )
                                        Text(
                                            text = memberRoleLabel(member),
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val isOwnerSelf = uiState.members.any { other ->
                                        other.isSelf && other.isOwner
                                    }
                                    if (isOwnerSelf && !member.isSelf && !member.isOwner) {
                                        OutlinedButton(
                                            onClick = { revokeTarget = member },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Keluarkan", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Permintaan gabung (owner saja).
                    if (uiState.joinRequests.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SyncSubHeader(text = "Permintaan Gabung")
                            uiState.joinRequests.forEach { request ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = request.email,
                                        fontSize = 13.sp,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Button(
                                            onClick = { approveTarget = request },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Setujui", fontSize = 11.sp)
                                        }
                                        OutlinedButton(
                                            onClick = { syncManager.rejectJoinRequest(request) },
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text("Tolak", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Buat kode invite.
                    SyncSubHeader(text = "Invite")
                    Button(
                        onClick = { syncManager.createInvite() },
                        // v1.0.45: nonaktifkan bila belum sign-in / belum ada
                        // room aktif / sedang memproses — menekan tombol yang
                        // pasti gagal hanya membingungkan (dulu tidak ada
                        // umpan balik sama sekali).
                        enabled = uiState.signedIn && uiState.activeRoomId != null && !uiState.busy,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Buat Kode Invite", fontSize = 13.sp)
                    }
                    uiState.inviteCode?.let { code ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = code,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    letterSpacing = 2.sp
                                )
                                Text(
                                    text = "Berlaku sampai " + formatSyncTime(uiState.inviteExpiresAt) +
                                        ", sekali pakai.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                                        as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText("Kode invite Sboard", code)
                                    )
                                    Toast.makeText(context, "Kode disalin.", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Salin", fontSize = 12.sp)
                            }
                        }
                    }

                    // Gabung room dengan kode invite.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = inviteInput,
                            onValueChange = { value -> inviteInput = value.uppercase() },
                            label = { Text("Kode invite (8 karakter)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                syncManager.redeemInvite(inviteInput)
                                inviteInput = ""
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Gabung", fontSize = 13.sp)
                        }
                    }

                    // Perangkat terdaftar.
                    if (uiState.devices.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SyncSubHeader(text = "Perangkat Terdaftar")
                            uiState.devices.forEach { device ->
                                Text(
                                    text = device.name + " • terakhir aktif " +
                                        formatSyncTime(device.lastSeen),
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Aksi berbahaya — dipisah pembatas, tombol warna error.
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Text("Hapus Klip Cloud", fontSize = 12.sp)
                        }
                        val activeRoom = uiState.rooms.firstOrNull { room ->
                            room.roomId == uiState.activeRoomId
                        }
                        if (activeRoom != null && !activeRoom.isOwner) {
                            OutlinedButton(
                                onClick = { showLeaveDialog = true },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Text("Keluar Room", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            // Log sinkronisasi di aplikasi (v1.0.39): riwayat event
            // bertimestamp — pengganti satu baris status yang mudah terlewat.
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            SyncLogGroup(syncManager = syncManager, onOpenLogPage = onOpenLogPage)

            uiState.status?.let { status ->
                Text(
                    text = status,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clickable { syncManager.clearStatus() }
                )
            }
        }
    }

    // Dialog konfirmasi: keluarkan anggota (rotate kunci ruangan).
    revokeTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
            modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
            containerColor = settingsSurface(),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Keluarkan ${member.email}?") },
            text = {
                Text(
                    "Anggota dikeluarkan dari room dan kunci ruangan di-rotate, " +
                        "jadi dia tidak bisa membaca klip baru."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        syncManager.revokeMember(member.uid)
                        revokeTarget = null
                    }
                ) {
                    Text("Keluarkan")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { revokeTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog konfirmasi: setujui permintaan gabung.
    approveTarget?.let { request ->
        AlertDialog(
            onDismissRequest = { approveTarget = null },
            modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
            containerColor = settingsSurface(),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Setujui ${request.email}?") },
            text = {
                Text(
                    "Kunci ruangan dikirim terenkripsi ke perangkatnya. " +
                        "Setelah disetujui dia bisa melihat klip di room ini."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        syncManager.approveJoinRequest(request)
                        approveTarget = null
                    }
                ) {
                    Text("Setujui")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { approveTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
            containerColor = settingsSurface(),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Hapus semua klip cloud?") },
            text = {
                Text("Semua klip di room aktif yang tersimpan di cloud dihapus. Klip lokal di HP ini tidak berubah.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        syncManager.clearCloudClips()
                        showClearDialog = false
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showClearDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    if (showLeaveDialog) {
        AlertDialog(
            onDismissRequest = { showLeaveDialog = false },
            modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
            containerColor = settingsSurface(),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Keluar dari room ini?") },
            text = {
                Text("Klip di room ini tidak lagi tersinkron ke perangkat ini.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        val roomId = uiState.activeRoomId
                        if (roomId != null) syncManager.leaveRoom(roomId)
                        showLeaveDialog = false
                    }
                ) {
                    Text("Keluar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showLeaveDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

private fun memberRoleLabel(member: SyncMemberInfo): String {
    return when {
        member.isOwner && member.isSelf -> "Owner • Perangkat ini"
        member.isOwner -> "Owner"
        member.isSelf -> "Perangkat ini"
        else -> "Anggota"
    }
}

private fun formatSyncTime(timestamp: Long): String {
    if (timestamp <= 0L) return "-"
    val format = SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
    return format.format(Date(timestamp))
}

/**
 * Sub-judul grup di dalam kartu sync (v1.0.39): satu pola untuk semua grup
 * (Room, Anggota, Permintaan Gabung, Invite, Perangkat, Log).
 */
@Composable
private fun SyncSubHeader(text: String) {
    Text(
        text = text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/**
 * Header status koneksi yang PERSISTEN di atas seksi sync (v1.0.39):
 * "Terhubung sebagai <email>" + room aktif + terakhir masuk/sinkron,
 * atau "Belum terhubung" kalau belum masuk.
 */
@Composable
private fun SyncConnectionHeader(uiState: SyncUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (uiState.signedIn) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "Terhubung sebagai ${uiState.email ?: "-"}",
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
            val activeRoom = uiState.rooms.firstOrNull { room ->
                room.roomId == uiState.activeRoomId
            }
            Text(
                text = "Room aktif: ${activeRoom?.name ?: "-"} • " +
                    "Terakhir masuk: ${formatSyncTime(uiState.lastSignInAt)} • " +
                    "Terakhir sinkron: ${formatSyncTime(uiState.lastSyncAt)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // v1.0.45: status koneksi socket RTDB (berbeda dari status
            // sign-in di atas) — mendiagnosis tulis yang menggantung
            // tanpa jawaban server (bug invite).
            Text(
                text = when (uiState.rtdbConnected) {
                    true -> "Server: Terhubung ke server"
                    false -> "Server: Tidak terhubung ke server"
                    null -> "Server: Memeriksa koneksi..."
                },
                fontSize = 12.sp,
                color = if (uiState.rtdbConnected == false) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Text(
                    text = "Belum terhubung",
                    fontWeight = FontWeight.Medium,
                    fontSize = 13.sp
                )
            }
            Text(
                text = when (uiState.rtdbConnected) {
                    true -> "Server: Terhubung ke server"
                    false -> "Server: Tidak terhubung ke server"
                    null -> "Server: Memeriksa koneksi..."
                },
                fontSize = 12.sp,
                color = if (uiState.rtdbConnected == false) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Log sinkronisasi di aplikasi (v1.0.39): 3 event terakhir inline +
 * dialog daftar lengkap dengan Salin / Bagikan / Hapus. Hanya metadata
 * (waktu, arah, ukuran, hasil) — tidak pernah isi klip.
 */
@Composable
private fun SyncLogGroup(
    syncManager: ClipboardSyncManager,
    onOpenLogPage: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val events by syncManager.syncLogEvents.collectAsStateWithLifecycle()
    var showAll by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SyncSubHeader(text = "Log Sinkronisasi")
        if (events.isEmpty()) {
            Text(
                text = "Belum ada event. Masuk dan sinkronisasi akan tercatat di sini.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            events.takeLast(3).reversed().forEach { event ->
                Text(
                    text = "[${SyncLog.formatTime(event.timestamp)}] ${event.tag}: ${event.message}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    // v1.0.40 bag. 3: kalau halaman Log tersedia, buka halaman
                    // itu (satu log terpadu); kalau tidak, dialog lama.
                    onClick = { if (onOpenLogPage != null) onOpenLogPage() else showAll = true },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Lihat Semua", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                            as? ClipboardManager
                        clipboard?.setPrimaryClip(
                            ClipData.newPlainText("Log Sinkronisasi Sboard", SyncLog.shareText())
                        )
                        Toast.makeText(context, "Log disalin.", Toast.LENGTH_SHORT).show()
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Salin", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Log Sinkronisasi Sboard")
                            putExtra(Intent.EXTRA_TEXT, SyncLog.shareText())
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Bagikan Log Sinkronisasi")
                        )
                    },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Bagikan", fontSize = 12.sp)
                }
                OutlinedButton(
                    onClick = { syncManager.clearSyncLog() },
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Hapus", fontSize = 12.sp)
                }
            }
        }
    }

    if (showAll) {
        AlertDialog(
            onDismissRequest = { showAll = false },
            modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
            containerColor = settingsSurface(),
            shape = RoundedCornerShape(28.dp),
            title = { Text("Log Sinkronisasi") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    events.reversed().forEach { event ->
                        Text(
                            text = "[${SyncLog.formatTime(event.timestamp)}] " +
                                "${event.tag}: ${event.message}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showAll = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}
