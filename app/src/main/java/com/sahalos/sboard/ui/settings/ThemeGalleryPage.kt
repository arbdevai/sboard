package com.sahalos.sboard.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahalos.sboard.BuildConfig
import com.sahalos.sboard.data.theme.DecodedThemePackage
import com.sahalos.sboard.data.theme.InstalledTheme
import com.sahalos.sboard.data.theme.ThemeGalleryCatalog
import com.sahalos.sboard.data.theme.ThemeGalleryCatalogCodec
import com.sahalos.sboard.data.theme.ThemeGalleryClient
import com.sahalos.sboard.data.theme.ThemeGalleryEntry
import com.sahalos.sboard.ui.components.SkeletonBox
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private sealed interface GalleryCatalogState {
    data object Loading : GalleryCatalogState
    data class Error(val message: String) : GalleryCatalogState
    data class Loaded(
        val catalog: ThemeGalleryCatalog,
        val notice: String? = null
    ) : GalleryCatalogState
}

/**
 * Galeri tema di dalam aplikasi (v1.0.56): katalog + pratinjau diunduh
 * dari GitHub Pages saat halaman dibuka, ketuk Pasang mengunduh berkas
 * tema lalu melewati validasi + dialog konfirmasi yang sama dengan
 * import manual. Orang awam tidak perlu browser atau file manager.
 */
@Composable
fun ThemeGalleryPage(
    installedThemes: List<InstalledTheme>,
    activeThemeId: String,
    onApplyInstalledTheme: (InstalledTheme) -> Unit,
    onInstallDecodedTheme: (DecodedThemePackage) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var catalogState by remember { mutableStateOf<GalleryCatalogState>(GalleryCatalogState.Loading) }
    var refreshKey by remember { mutableIntStateOf(0) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var downloadingId by remember { mutableStateOf<String?>(null) }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }

    LaunchedEffect(refreshKey) {
        val cached = ThemeGalleryClient.loadCachedCatalog(context)
        if (cached != null) {
            // Tampilkan katalog tersimpan dulu, segarkan di latar.
            catalogState = GalleryCatalogState.Loaded(cached)
        } else if (catalogState !is GalleryCatalogState.Loaded) {
            catalogState = GalleryCatalogState.Loading
        }
        try {
            val fresh = ThemeGalleryClient.fetchCatalog(context)
            catalogState = GalleryCatalogState.Loaded(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val message = e.message ?: "Galeri tema tidak bisa dimuat."
            catalogState = if (cached != null) {
                GalleryCatalogState.Loaded(
                    catalog = cached,
                    notice = "$message Menampilkan katalog yang tersimpan."
                )
            } else {
                GalleryCatalogState.Error(message)
            }
        }
    }

    fun installFromGallery(entry: ThemeGalleryEntry) {
        if (downloadingId != null) return
        statusMessage = null
        downloadingId = entry.id
        downloadProgress = null
        downloadJob = coroutineScope.launch {
            try {
                val decoded = ThemeGalleryClient.downloadThemePackage(entry) { downloaded, total ->
                    downloadProgress = if (total != null && total > 0) {
                        (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    } else {
                        null
                    }
                }
                downloadingId = null
                downloadProgress = null
                // Dialog konfirmasi + peringatan versi yang sama dengan
                // import manual; pemasangan hanya sesudah user menyetujui.
                onInstallDecodedTheme(decoded)
            } catch (e: CancellationException) {
                downloadingId = null
                downloadProgress = null
                statusMessage = "Unduhan tema ${entry.name} dibatalkan."
            } catch (e: Exception) {
                downloadingId = null
                downloadProgress = null
                statusMessage =
                    "Gagal mengunduh tema ${entry.name}: ${e.message ?: "coba lagi nanti"}"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ketuk Pasang, tema langsung terunduh dan dipakai. " +
                "Tidak perlu browser atau file manager.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        statusMessage?.let { message ->
            Text(
                text = message,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
        }

        when (val state = catalogState) {
            GalleryCatalogState.Loading -> {
                Text(
                    text = "Memuat katalog tema…",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(11.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    items(4) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SkeletonBox(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1080f / 640f),
                                shape = RoundedCornerShape(11.dp)
                            )
                            SkeletonBox(
                                modifier = Modifier.fillMaxWidth(0.7f).height(14.dp),
                                shape = RoundedCornerShape(7.dp)
                            )
                            SkeletonBox(
                                modifier = Modifier.fillMaxWidth().height(36.dp),
                                shape = RoundedCornerShape(18.dp)
                            )
                        }
                    }
                }
            }
            is GalleryCatalogState.Error -> {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = state.message,
                        fontSize = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { refreshKey++ },
                        shape = RoundedCornerShape(23.dp),
                        modifier = Modifier.height(46.dp)
                    ) {
                        Text("Coba lagi", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            is GalleryCatalogState.Loaded -> {
                state.notice?.let { notice ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = notice,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { refreshKey++ },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Text("Coba lagi", fontSize = 12.sp)
                        }
                    }
                }
                if (state.catalog.themes.isEmpty()) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Belum ada tema di galeri.",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = { refreshKey++ },
                            shape = RoundedCornerShape(23.dp),
                            modifier = Modifier.height(46.dp)
                        ) {
                            Text("Muat ulang", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(11.dp),
                        verticalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        items(state.catalog.themes, key = { it.id }) { entry ->
                            val installed = installedThemes.firstOrNull {
                                it.originalTheme.id == entry.id
                            }
                            GalleryThemeCard(
                                entry = entry,
                                installedTheme = installed,
                                isActive = installed != null &&
                                    installed.theme.id == activeThemeId,
                                isDownloading = downloadingId == entry.id,
                                downloadProgress = if (downloadingId == entry.id) {
                                    downloadProgress
                                } else {
                                    null
                                },
                                installEnabled = downloadingId == null,
                                onInstall = { installFromGallery(entry) },
                                onCancelDownload = { downloadJob?.cancel() },
                                onApplyInstalled = {
                                    installed?.let(onApplyInstalledTheme)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GalleryThemeCard(
    entry: ThemeGalleryEntry,
    installedTheme: InstalledTheme?,
    isActive: Boolean,
    isDownloading: Boolean,
    downloadProgress: Float?,
    installEnabled: Boolean,
    onInstall: () -> Unit,
    onCancelDownload: () -> Unit,
    onApplyInstalled: () -> Unit
) {
    val context = LocalContext.current
    var previewBitmap by remember(entry.id, entry.previewFile) {
        mutableStateOf<ImageBitmap?>(null)
    }
    var previewFailed by remember(entry.id, entry.previewFile) {
        mutableStateOf(false)
    }
    LaunchedEffect(entry.id, entry.previewFile) {
        val bitmap = ThemeGalleryClient.loadPreviewBitmap(context, entry)
        previewBitmap = bitmap
        previewFailed = bitmap == null
    }

    val needsNewerApp = ThemeGalleryCatalogCodec.needsNewerApp(
        entry,
        BuildConfig.VERSION_NAME
    )
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            ),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = settingsSurfaceVariant())
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1080f / 640f)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bitmap = previewBitmap
                when {
                    bitmap != null -> Image(
                        bitmap = bitmap,
                        contentDescription = "Pratinjau tema ${entry.name}",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    previewFailed -> Text(
                        text = "Pratinjau tidak termuat",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    else -> SkeletonBox(
                        modifier = Modifier.fillMaxSize(),
                        shape = RoundedCornerShape(11.dp)
                    )
                }
            }
            Text(
                text = entry.name,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
            Text(
                text = buildString {
                    if (entry.author.isNotBlank()) append("Oleh ${entry.author} · ")
                    append(formatGallerySize(entry.sizeBytes))
                },
                fontSize = 11.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (entry.description.isNotBlank()) {
                Text(
                    text = entry.description,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (needsNewerApp) {
                Text(
                    text = "Butuh Sboard ${entry.minAppVersion} ke atas supaya tampil penuh. " +
                        "Aplikasi kamu versi ${BuildConfig.VERSION_NAME}.",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.error
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            when {
                isDownloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (downloadProgress != null) {
                            LinearProgressIndicator(
                                progress = { downloadProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "Mengunduh… ${(downloadProgress * 100).toInt()}%",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            Text(
                                text = "Mengunduh…",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelDownload,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth().height(38.dp)
                        ) {
                            Text("Batal", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
                isActive -> Button(
                    onClick = {},
                    enabled = false,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("✓ Aktif", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                installedTheme != null -> OutlinedButton(
                    onClick = onApplyInstalled,
                    enabled = installEnabled,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("Terpasang", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                else -> Button(
                    onClick = onInstall,
                    enabled = installEnabled,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth().height(38.dp)
                ) {
                    Text("Pasang", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
        }
    }
}

private fun formatGallerySize(sizeBytes: Long): String = when {
    sizeBytes < 1024 -> "$sizeBytes byte"
    sizeBytes < 1024 * 1024 -> {
        val kb = sizeBytes / 1024.0
        if (kb >= 100) "${kb.toInt()} KB" else String.format("%.1f KB", kb).replace('.', ',')
    }
    else -> {
        val mb = sizeBytes / (1024.0 * 1024.0)
        String.format("%.1f MB", mb).replace('.', ',')
    }
}
