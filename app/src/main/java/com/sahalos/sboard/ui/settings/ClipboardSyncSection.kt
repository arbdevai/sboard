package com.sahalos.sboard.ui.settings

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sahalos.sboard.sync.ClipboardSyncManager
import com.sahalos.sboard.sync.SyncJoinRequestInfo
import com.sahalos.sboard.sync.SyncMemberInfo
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
fun ClipboardSyncSection(syncManager: ClipboardSyncManager) {
    val context = LocalContext.current
    val uiState by syncManager.uiState.collectAsStateWithLifecycle()

    var inviteInput by remember { mutableStateOf("") }
    var revokeTarget by remember { mutableStateOf<SyncMemberInfo?>(null) }
    var approveTarget by remember { mutableStateOf<SyncJoinRequestInfo?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showLeaveDialog by remember { mutableStateOf(false) }

    val signInLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            syncManager.handleSignInResult(result.data) { success ->
                if (success) {
                    Toast.makeText(context, "Masuk berhasil.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Sinkronisasi Clipboard",
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
            Text(
                text = "Salin di satu perangkat, tempel di perangkat lain. Teks dienkripsi " +
                    "end-to-end (AES-256-GCM), hanya teks, kedaluwarsa 1 jam.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (uiState.busy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (!uiState.signedIn) {
                Button(
                    onClick = {
                        val intent = syncManager.getSignInIntent()
                        if (intent != null) signInLauncher.launch(intent)
                    },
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

                SyncSwitchRow(
                    title = "Sinkronisasi Aktif",
                    subtitle = "Klip yang disalin dikirim terenkripsi ke room aktif.",
                    checked = uiState.syncEnabled,
                    onCheckedChange = { checked -> syncManager.setSyncEnabled(checked) }
                )

                if (uiState.syncEnabled) {
                    // Daftar room (kalau lebih dari satu): ketuk untuk pindah.
                    if (uiState.rooms.size > 1) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Room",
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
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
                            Text(
                                text = "Anggota",
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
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
                            Text(
                                text = "Permintaan Gabung",
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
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
                    Button(
                        onClick = { syncManager.createInvite() },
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
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Perangkat Terdaftar",
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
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

                    // Aksi berbahaya.
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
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
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Keluar Room", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            uiState.status?.let { status ->
                Text(
                    text = status,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Ketuk untuk menutup pesan.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { syncManager.clearStatus() }
                )
            }
        }
    }

    // Dialog konfirmasi: keluarkan anggota (rotate kunci ruangan).
    revokeTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { revokeTarget = null },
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

@Composable
private fun SyncSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
