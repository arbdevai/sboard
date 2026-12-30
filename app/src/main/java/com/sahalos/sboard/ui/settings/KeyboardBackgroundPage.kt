package com.sahalos.sboard.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahalos.sboard.data.KeyboardBackgroundFit
import com.sahalos.sboard.data.KeyboardBackgroundSettings
import com.sahalos.sboard.data.KeyboardBackgroundStore
import com.sahalos.sboard.data.SboardPreferences
import com.sahalos.sboard.data.theme.InstalledTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Halaman Latar Keyboard (v1.0.59): gambar pribadi sebagai lapisan di
 * atas latar tema apa pun. Pratinjau memakai render mini tema aktif,
 * jadi slider langsung terlihat hasilnya sebelum keluar dari halaman.
 */
@Composable
fun KeyboardBackgroundPage(
    preferences: SboardPreferences,
    settings: KeyboardBackgroundSettings,
    activeInstalledTheme: InstalledTheme,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    var opacityPercent by remember(settings.imageOpacityPercent) {
        mutableIntStateOf(settings.imageOpacityPercent)
    }
    var keyTransparencyPercent by remember(settings.keyTransparencyPercent) {
        mutableIntStateOf(settings.keyTransparencyPercent)
    }
    var dimPercent by remember(settings.dimPercent) {
        mutableIntStateOf(settings.dimPercent)
    }
    var fit by remember(settings.fit) { mutableStateOf(settings.fit) }

    LaunchedEffect(settings.hasImage, settings.imageVersion) {
        bitmap = if (settings.hasImage) {
            withContext(Dispatchers.IO) {
                KeyboardBackgroundStore.loadBitmap(context, settings.imageVersion)
            }
        } else {
            null
        }
        if (settings.hasImage && bitmap == null) {
            status = "Gambar latar tidak ditemukan atau rusak. " +
                "Pilih gambar lain atau hapus latar."
        }
    }

    fun persistControls() {
        coroutineScope.launch {
            preferences.setKeyboardBackgroundControls(
                imageOpacityPercent = opacityPercent,
                keyTransparencyPercent = keyTransparencyPercent,
                dimPercent = dimPercent,
                fit = fit
            )
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = true
        status = null
        coroutineScope.launch {
            val result = runCatching {
                val version = withContext(Dispatchers.IO) {
                    KeyboardBackgroundStore.installFromUri(context, uri)
                }
                preferences.setKeyboardBackgroundInstalled(
                    imageVersion = version,
                    resetToDefaults = !settings.hasImage && !settings.configured
                )
                version
            }
            busy = false
            result.onSuccess {
                status = "Gambar latar terpasang."
                Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
            }.onFailure { error ->
                status = error.message ?: "Gambar gagal dipasang. Latar lama tidak berubah."
                Toast.makeText(context, status, Toast.LENGTH_LONG).show()
            }
        }
    }

    val previewSettings = settings.copy(
        hasImage = settings.hasImage && bitmap != null,
        imageOpacityPercent = opacityPercent,
        keyTransparencyPercent = keyTransparencyPercent,
        dimPercent = dimPercent,
        fit = fit
    )
    val controlsEnabled = settings.hasImage && bitmap != null && !busy

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = "Gambar pilihanmu tampil di belakang keyboard, berlaku " +
                "untuk tema apa pun. Geser slider-nya, pratinjau langsung berubah.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ThemeMiniPreview(
            installedTheme = activeInstalledTheme,
            customBackgroundBitmap = bitmap,
            customBackgroundSettings = previewSettings
        )

        if (!settings.hasImage) {
            Text(
                text = "Belum ada gambar latar. Keyboard tampil persis seperti tema " +
                    "${activeInstalledTheme.theme.name}.",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { imagePicker.launch(arrayOf("image/*")) },
                enabled = !busy,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(23.dp)
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.height(20.dp).padding(horizontal = 2.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = if (settings.hasImage) "Ganti gambar" else "Pilih gambar",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            OutlinedButton(
                onClick = { showDeleteDialog = true },
                enabled = settings.hasImage && !busy,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(23.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Hapus latar", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        status?.let {
            Text(
                text = it,
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        BackgroundSlider(
            title = "Opacity gambar",
            description = "Seberapa kuat gambar tampil di belakang keyboard.",
            valuePercent = opacityPercent,
            valueRange = KeyboardBackgroundSettings.MIN_IMAGE_OPACITY_PERCENT.toFloat()..KeyboardBackgroundSettings.MAX_IMAGE_OPACITY_PERCENT.toFloat(),
            enabled = controlsEnabled,
            onValueChange = { opacityPercent = it },
            onValueChangeFinished = { persistControls() }
        )
        BackgroundSlider(
            title = "Transparansi tombol",
            description = "Seberapa tembus tombolnya, biar gambar kelihatan " +
                "lewat kaca tombol. Huruf dan ikon tetap pekat.",
            valuePercent = keyTransparencyPercent,
            valueRange = KeyboardBackgroundSettings.MIN_KEY_TRANSPARENCY_PERCENT.toFloat()..KeyboardBackgroundSettings.MAX_KEY_TRANSPARENCY_PERCENT.toFloat(),
            enabled = controlsEnabled,
            onValueChange = { keyTransparencyPercent = it },
            onValueChangeFinished = { persistControls() }
        )
        BackgroundSlider(
            title = "Gelapkan latar",
            description = "Lapisan gelap tipis supaya huruf tetap terbaca di foto terang.",
            valuePercent = dimPercent,
            valueRange = KeyboardBackgroundSettings.MIN_DIM_PERCENT.toFloat()..KeyboardBackgroundSettings.MAX_DIM_PERCENT.toFloat(),
            enabled = controlsEnabled,
            onValueChange = { dimPercent = it },
            onValueChangeFinished = { persistControls() }
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FitButton(
                text = "Penuhi layar",
                selected = fit == KeyboardBackgroundFit.FILL,
                enabled = controlsEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    fit = KeyboardBackgroundFit.FILL
                    coroutineScope.launch {
                        preferences.setKeyboardBackgroundControls(
                            imageOpacityPercent = opacityPercent,
                            keyTransparencyPercent = keyTransparencyPercent,
                            dimPercent = dimPercent,
                            fit = KeyboardBackgroundFit.FILL
                        )
                    }
                }
            )
            FitButton(
                text = "Pas utuh",
                selected = fit == KeyboardBackgroundFit.FIT,
                enabled = controlsEnabled,
                modifier = Modifier.weight(1f),
                onClick = {
                    fit = KeyboardBackgroundFit.FIT
                    coroutineScope.launch {
                        preferences.setKeyboardBackgroundControls(
                            imageOpacityPercent = opacityPercent,
                            keyTransparencyPercent = keyTransparencyPercent,
                            dimPercent = dimPercent,
                            fit = KeyboardBackgroundFit.FIT
                        )
                    }
                }
            )
        }

        Text(
            text = "Gambar disimpan lokal di HP, tidak diunggah ke mana pun. " +
                "Ganti tema, latar ini tetap nempel. Hapus latar untuk balik " +
                "ke latar tema asli.",
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus latar keyboard?") },
            text = {
                Text(
                    "Gambar pribadi akan dihapus dari aplikasi dan keyboard " +
                        "kembali memakai latar tema asli."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        busy = true
                        coroutineScope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    KeyboardBackgroundStore.delete(context)
                                }
                                preferences.setKeyboardBackgroundRemoved(
                                    System.currentTimeMillis()
                                )
                            }
                            busy = false
                            result.onSuccess {
                                bitmap = null
                                status = "Latar pribadi dihapus."
                                Toast.makeText(context, status, Toast.LENGTH_SHORT).show()
                            }.onFailure { error ->
                                status = "Gagal menghapus latar: ${error.message}"
                                Toast.makeText(context, status, Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun BackgroundSlider(
    title: String,
    description: String,
    valuePercent: Int,
    valueRange: ClosedFloatingPointRange<Float>,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    onValueChangeFinished: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                text = "$valuePercent%",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = valuePercent.toFloat(),
            onValueChange = { onValueChange(it.toInt()) },
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            enabled = enabled
        )
        Text(
            text = description,
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FitButton(
    text: String,
    selected: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    if (selected) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(42.dp),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier.height(42.dp),
            shape = RoundedCornerShape(13.dp)
        ) {
            Text(text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
