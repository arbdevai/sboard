package com.sahalos.sboard.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sahalos.sboard.BuildConfig
import com.sahalos.sboard.R
import com.sahalos.sboard.clipboard.SboardClipboardManager
import com.sahalos.sboard.core.PassiveSuggestionEngine
import com.sahalos.sboard.data.BackupManager
import com.sahalos.sboard.data.CrashEntry
import com.sahalos.sboard.data.CrashLogManager
import com.sahalos.sboard.data.CustomShortcut
import com.sahalos.sboard.data.KeyboardBackgroundSettings
import com.sahalos.sboard.data.SboardPreferences
import com.sahalos.sboard.data.UpdateManager
import com.sahalos.sboard.data.VibrationStrength
import com.sahalos.sboard.data.theme.DecodedThemePackage
import com.sahalos.sboard.data.theme.InstalledTheme
import com.sahalos.sboard.data.theme.ThemePackageCodec
import com.sahalos.sboard.data.theme.ThemeStore
import com.sahalos.sboard.data.UpdateUiState
import com.sahalos.sboard.model.SboardTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    preferences: SboardPreferences,
    clipboardManager: SboardClipboardManager,
    modifier: Modifier = Modifier,
    incomingThemeUri: Uri? = null,
    onIncomingThemeUriConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    // Preferences states — ukuran keyboard per orientasi (v1.0.35):
    // slider di Pengaturan mengedit nilai orientasi yang sedang aktif
    // (putar HP untuk mengedit yang lain).
    val isSettingsLandscape = LocalConfiguration.current.orientation ==
        Configuration.ORIENTATION_LANDSCAPE
    val bottomPaddingPortrait by preferences.bottomPaddingDp.collectAsStateWithLifecycle(initialValue = 0)
    val bottomPaddingLandscape by preferences.bottomPaddingLandscape.collectAsStateWithLifecycle(initialValue = 0)
    val heightRatioPortrait by preferences.keyboardHeightRatio.collectAsStateWithLifecycle(initialValue = 1.0f)
    val heightRatioLandscape by preferences.keyboardHeightRatioLandscape.collectAsStateWithLifecycle(initialValue = 1.0f)
    val bottomPadding = if (isSettingsLandscape) bottomPaddingLandscape else bottomPaddingPortrait
    val heightRatio = if (isSettingsLandscape) heightRatioLandscape else heightRatioPortrait
    val longPressDelay by preferences.longPressDelayMs.collectAsStateWithLifecycle(initialValue = 300L)
    val enableLongPressSymbols by preferences.enableLongPressSymbols.collectAsStateWithLifecycle(initialValue = true)
    val enableSmallLongPressDigits by preferences.enableSmallLongPressDigits.collectAsStateWithLifecycle(initialValue = true)
    val enableVibration by preferences.enableVibration.collectAsStateWithLifecycle(initialValue = true)
    val vibrationStrength by preferences.vibrationStrength.collectAsStateWithLifecycle(initialValue = VibrationStrength.DEFAULT)
    val themeId by preferences.themeId.collectAsStateWithLifecycle(initialValue = "oled_black")
    val passiveSuggestions by preferences.enablePassiveSuggestions.collectAsStateWithLifecycle(initialValue = true)
    val enableKeyPopup by preferences.enableKeyPopupPreview.collectAsStateWithLifecycle(initialValue = true)
    val enableSpacebarCursorGlide by preferences.enableSpacebarCursorGlide.collectAsStateWithLifecycle(initialValue = true)
    val enableClipboardHistory by preferences.enableClipboardHistory.collectAsStateWithLifecycle(initialValue = true)
    val enableNumberRow by preferences.enableNumberRow.collectAsStateWithLifecycle(initialValue = true)
    val keyboardBackground by preferences.keyboardBackground.collectAsStateWithLifecycle(
        initialValue = KeyboardBackgroundSettings()
    )

    // Custom Text Expansion Shortcuts
    var shortcutsList by remember { mutableStateOf<List<CustomShortcut>>(emptyList()) }
    var showShortcutDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<CustomShortcut?>(null) }
    var shortcutInput by remember { mutableStateOf("") }
    var expansionInput by remember { mutableStateOf("") }

    fun refreshShortcuts() {
        shortcutsList = PassiveSuggestionEngine.getAllShortcuts()
    }

    // Cadangan & Log (v1.0.35, v1.0.40 bag. 3: log jadi halaman terpadu)
    var backupStatus by remember { mutableStateOf<String?>(null) }
    var installedThemes by remember { mutableStateOf(ThemeStore.builtInThemes()) }
    var themeFileStatus by remember { mutableStateOf<String?>(null) }
    var pendingThemeExportBytes by remember { mutableStateOf<ByteArray?>(null) }
    var pendingThemeImport by remember { mutableStateOf<DecodedThemePackage?>(null) }
    var pendingDeleteTheme by remember { mutableStateOf<InstalledTheme?>(null) }
    var showThemePage by rememberSaveable { mutableStateOf(false) }
    var showThemeGallery by rememberSaveable { mutableStateOf(false) }
    var showBackgroundPage by rememberSaveable { mutableStateOf(false) }
    // Import yang berasal dari galeri in-app: sesudah terpasang,
    // kembali ke halaman Tema supaya tema baru terlihat di grid.
    var pendingImportFromGallery by remember { mutableStateOf(false) }
    var crashCount by remember { mutableStateOf(0) }
    var crashEntries by remember { mutableStateOf<List<CrashEntry>>(emptyList()) }

    // Navigasi per-kategori (v1.0.40 bag. 3): null = daftar kategori.
    // Disimpan sebagai id String supaya rememberSaveable selalu aman.
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }
    val selectedCategory = SettingsCategory.fromId(selectedCategoryId)

    suspend fun refreshInstalledThemes() {
        installedThemes = withContext(Dispatchers.IO) {
            ThemeStore.installedThemes(context)
        }
    }

    suspend fun prepareThemeImport(uri: Uri) {
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                    ThemePackageCodec.readPackageBytes(input)
                } ?: error("Tidak bisa membaca berkas tema.")
                val decoded = ThemePackageCodec.decode(bytes)
                ThemeStore.validateDecodedPackage(decoded)
                decoded
            }
        }
        result.onSuccess { decoded ->
            pendingThemeImport = decoded
            pendingImportFromGallery = false
            selectedCategoryId = SettingsCategory.DISPLAY.id
            showThemePage = true
            showThemeGallery = false
            themeFileStatus = null
        }.onFailure { error ->
            pendingThemeImport = null
            pendingImportFromGallery = false
            selectedCategoryId = SettingsCategory.DISPLAY.id
            showThemePage = true
            showThemeGallery = false
            themeFileStatus = "Gagal mengimpor tema: ${error.message ?: "berkas tidak valid"}"
            Toast.makeText(context, themeFileStatus, Toast.LENGTH_LONG).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val result = runCatching {
                    val jsonText = withContext(Dispatchers.IO) {
                        BackupManager.exportBackup(preferences, clipboardManager)
                    }
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(jsonText.toByteArray(Charsets.UTF_8))
                    } ?: error("Tidak bisa membuka berkas tujuan.")
                    "Cadangan tersimpan."
                }
                backupStatus = result.getOrElse { "Gagal mengekspor: ${it.message}" }
                if (result.isSuccess) {
                    Toast.makeText(context, "Cadangan tersimpan.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                val result = runCatching {
                    val jsonText = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?.toString(Charsets.UTF_8) ?: error("Tidak bisa membaca berkas.")
                    }
                    val res = BackupManager.importBackup(jsonText, preferences, clipboardManager)
                    refreshShortcuts()
                    "Dipulihkan: ${res.words} kata, ${res.shortcuts} pintasan, ${res.clips} klip."
                }
                backupStatus = result.getOrElse { "Gagal mengimpor: ${it.message}" }
                Toast.makeText(context, backupStatus, Toast.LENGTH_LONG).show()
            }
        }
    }

    val themeExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        val bytes = pendingThemeExportBytes
        pendingThemeExportBytes = null
        if (uri != null && bytes != null) {
            coroutineScope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(bytes)
                        } ?: error("Tidak bisa membuka berkas tujuan.")
                    }
                    "Tema berhasil diekspor."
                }
                themeFileStatus = result.getOrElse { "Gagal mengekspor tema: ${it.message}" }
                Toast.makeText(context, themeFileStatus, Toast.LENGTH_LONG).show()
            }
        }
    }

    // Ekspor tema mana pun dari kartu halaman Tema (v1.0.55), bukan hanya
    // tema aktif. Nama berkas dari nama tema; tema impor mempertahankan
    // id/nama asli lewat originalTheme di ThemeStore.exportPackage.
    fun exportTheme(installedTheme: InstalledTheme) {
        coroutineScope.launch {
            val result = runCatching {
                val bytes = withContext(Dispatchers.IO) {
                    ThemeStore.exportPackage(context, installedTheme)
                }
                pendingThemeExportBytes = bytes
                ThemePackageCodec.suggestedFileName(installedTheme.originalTheme)
            }
            result.onSuccess { fileName ->
                themeExportLauncher.launch(fileName)
            }.onFailure { error ->
                pendingThemeExportBytes = null
                themeFileStatus = "Gagal mengekspor tema: ${error.message}"
                Toast.makeText(context, themeFileStatus, Toast.LENGTH_LONG).show()
            }
        }
    }

    val themeImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch { prepareThemeImport(uri) }
        }
    }

    LaunchedEffect(incomingThemeUri) {
        val uri = incomingThemeUri ?: return@LaunchedEffect
        prepareThemeImport(uri)
        onIncomingThemeUriConsumed()
    }

    LaunchedEffect(Unit) {
        refreshInstalledThemes()
        refreshShortcuts()
        crashEntries = CrashLogManager.getEntries(context)
        crashCount = crashEntries.size
    }

    // Muat ulang entri crash setiap kali halaman Log dibuka.
    LaunchedEffect(selectedCategoryId) {
        if (selectedCategory == SettingsCategory.LOG) {
            crashEntries = CrashLogManager.getEntries(context)
            crashCount = crashEntries.size
        }
    }

    // Tombol kembali sistem: dari halaman kategori kembali ke daftar.
    BackHandler(
        enabled = selectedCategory != null && !showThemePage &&
            !showThemeGallery && !showBackgroundPage
    ) {
        selectedCategoryId = null
    }
    // Dari halaman Tema kembali ke Tampilan & Tata Letak.
    BackHandler(enabled = showThemePage && !showThemeGallery) {
        showThemePage = false
    }
    // Dari galeri tema kembali ke halaman Tema. Unduhan yang sedang
    // jalan ikut batal karena halaman galeri keluar dari komposisi,
    // dan tidak ada tema setengah terpasang.
    BackHandler(enabled = showThemeGallery) {
        showThemeGallery = false
    }
    // Dari halaman Latar Keyboard kembali ke Tampilan & Tata Letak.
    BackHandler(enabled = showBackgroundPage) {
        showBackgroundPage = false
    }

    // IME Dynamic Status on Lifecycle ON_RESUME
    val lifecycleOwner = LocalLifecycleOwner.current
    var isImeEnabled by remember { mutableStateOf(false) }
    var isImeDefault by remember { mutableStateOf(false) }

    fun refreshImeStatus() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        isImeEnabled = imm?.enabledInputMethodList?.any { it.packageName == context.packageName } == true
        val currentIme = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        isImeDefault = currentIme.contains(context.packageName)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshImeStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        refreshImeStatus()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Update Manager State
    val updateManager = remember { UpdateManager(context) }
    var updateState by remember { mutableStateOf<UpdateUiState>(UpdateUiState.Idle) }
    var downloadProgress by remember { mutableFloatStateOf(0f) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (showThemeGallery) {
                                "Galeri Tema"
                            } else if (showBackgroundPage) {
                                "Latar Keyboard"
                            } else if (showThemePage) {
                                "Tema Keyboard"
                            } else {
                                selectedCategory?.title ?: "Pengaturan Sboard"
                            },
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                        Text(
                            text = if (showThemeGallery) {
                                "Unduh dan pasang tema"
                            } else if (showBackgroundPage) {
                                "Gambar pribadi untuk semua tema"
                            } else if (showThemePage) {
                                "Pilih tampilan keyboard"
                            } else if (selectedCategory == null) {
                                "v${BuildConfig.VERSION_NAME} • Sahal Board"
                            } else {
                                selectedCategory.subtitle
                            },
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                // v1.0.41 bag. 2: TIDAK ada tombol back in-app — ini aplikasi
                // Android, bukan web. Kembali hanya lewat tombol/gesture back
                // sistem (BackHandler di atas). Tombol panah di sini dihapus
                // atas permintaan user ("kok lu kasih tombol back lu kira
                // ini web").
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = settingsSurface()
                )
            )
        }
    ) { innerPadding ->
        if (showThemeGallery) {
            ThemeGalleryPage(
                installedThemes = installedThemes,
                activeThemeId = themeId,
                onApplyInstalledTheme = { installedTheme ->
                    coroutineScope.launch {
                        preferences.setThemeId(installedTheme.theme.id)
                    }
                    showThemeGallery = false
                    showThemePage = true
                    themeFileStatus = "Tema ${installedTheme.theme.name} dipakai."
                },
                onInstallDecodedTheme = { decoded ->
                    pendingThemeImport = decoded
                    pendingImportFromGallery = true
                },
                modifier = modifier
                    .padding(innerPadding)
                    .imePadding()
            )
        } else if (showBackgroundPage) {
            KeyboardBackgroundPage(
                preferences = preferences,
                settings = keyboardBackground,
                activeInstalledTheme = installedThemes.firstOrNull { it.theme.id == themeId }
                    ?: InstalledTheme(
                        theme = SboardTheme.AvailableThemes
                            .firstOrNull { it.id == themeId } ?: SboardTheme.OledBlack,
                        isBuiltIn = true
                    ),
                modifier = modifier
                    .padding(innerPadding)
                    .imePadding()
            )
        } else if (showThemePage) {
            ThemePage(
                installedThemes = installedThemes,
                activeThemeId = themeId,
                status = themeFileStatus,
                onApplyTheme = { installedTheme ->
                    coroutineScope.launch {
                        preferences.setThemeId(installedTheme.theme.id)
                    }
                },
                onImportTheme = { themeImportLauncher.launch(arrayOf("*/*")) },
                onDownloadThemes = { showThemeGallery = true },
                onExportTheme = { installedTheme -> exportTheme(installedTheme) },
                onDeleteTheme = { installedTheme -> pendingDeleteTheme = installedTheme },
                modifier = modifier
                    .padding(innerPadding)
                    .imePadding()
            )
        } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (selectedCategory == null) {
            // 1. HERO HEADER: Status Aktivasi IME
            if (isImeEnabled && isImeDefault) {
                // When completely configured, show clean compact success card (Solid Material 3)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = settingsSurfaceVariant()
                    ),
                    border = settingsCardBorder()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Column {
                                Text(
                                    text = "Sboard Aktif sebagai Keyboard Utama",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Keyboard siap digunakan di seluruh aplikasi.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showInputMethodPicker()
                            },
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Ganti", fontSize = 12.sp)
                        }
                    }
                }
            } else {
                // Setup Alert Card when not active or not default (Solid Material 3)
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = settingsSurfaceVariant()
                    ),
                    border = settingsCardBorder()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isImeEnabled) {
                                            MaterialTheme.colorScheme.tertiary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                            )
                            Text(
                                text = if (isImeEnabled) {
                                    "Sboard Aktif (Belum Jadi Keyboard Utama)"
                                } else {
                                    "Sboard Belum Diaktifkan"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Text(
                            text = if (isImeEnabled) {
                                "Ketuk tombol 'Pilih Default' untuk menjadikan Sboard sebagai metode input utama."
                            } else {
                                "Aktifkan Sboard di pengaturan input sistem Android agar dapat digunakan."
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (!isImeEnabled) {
                                Button(
                                    onClick = {
                                        val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                                        }
                                        context.startActivity(intent)
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("1. Aktifkan", fontSize = 13.sp)
                                }
                            }

                            Button(
                                onClick = {
                                    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                    imm?.showInputMethodPicker()
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Pilih Default", fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // Daftar kategori (v1.0.40 bag. 3): halaman utama Pengaturan.
            SettingsCategoryList(onSelect = { selectedCategoryId = it.id })
            }

            if (selectedCategory == SettingsCategory.DISPLAY) {
            // 2. SEKSI TAMPILAN & TEMA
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
                    // Entri halaman Tema (v1.0.55): grid kartu pratinjau
                    // menggantikan kartu geser horizontal + seksi Berkas
                    // Tema lama. Impor/ekspor/hapus ada di halaman Tema.
                    val activeThemeName = installedThemes
                        .firstOrNull { it.theme.id == themeId }?.theme?.name
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showThemePage = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tema Keyboard",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (activeThemeName != null) {
                                    "Sedang dipakai: $activeThemeName"
                                } else {
                                    "Pilih tampilan keyboard"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            painter = painterResource(id = R.drawable.ic_next),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Entri Latar Keyboard (v1.0.59): gambar pribadi yang
                    // menimpa latar tema apa pun, diatur di halamannya sendiri.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showBackgroundPage = true }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Latar Keyboard",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = if (keyboardBackground.hasImage) {
                                    "Gambar terpasang · opacity ${keyboardBackground.imageOpacityPercent}%"
                                } else {
                                    "Belum ada gambar · pakai latar tema"
                                },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            painter = painterResource(id = R.drawable.ic_next),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    // Keyboard Height Slider — mengedit nilai orientasi aktif
                    // (putar HP untuk mengedit Potret/Lanskap secara terpisah).
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Skala Tinggi Keyboard (${if (isSettingsLandscape) "Lanskap" else "Potret"})",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${(heightRatio * 100).toInt()}%",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = heightRatio,
                            onValueChange = { newRatio ->
                                coroutineScope.launch {
                                    if (isSettingsLandscape) {
                                        preferences.setKeyboardHeightRatioLandscape(newRatio)
                                    } else {
                                        preferences.setKeyboardHeightRatio(newRatio)
                                    }
                                }
                            },
                            valueRange = 0.75f..1.35f,
                            steps = 11
                        )
                    }

                    // Bottom Padding Slider (Ergonomi Jempol)
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Jarak Dagu Bawah (Bottom Margin) (${if (isSettingsLandscape) "Lanskap" else "Potret"})",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "${bottomPadding} dp",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Text(
                            text = "Menaikkan keyboard dari tepi bawah layar agar jempol tidak menekuk.",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = bottomPadding.toFloat(),
                            onValueChange = { newValue ->
                                coroutineScope.launch {
                                    if (isSettingsLandscape) {
                                        preferences.setBottomPaddingLandscapeDp(newValue.toInt())
                                    } else {
                                        preferences.setBottomPaddingDp(newValue.toInt())
                                    }
                                }
                            },
                            valueRange = 0f..36f,
                            steps = 11
                        )
                    }

                    // Floating Key Popup Switch
                    SettingSwitchRow(
                        title = "Pratinjau Huruf Melayang (Key Popup)",
                        subtitle = "Menampilkan gelembung pembesar huruf di atas tombol saat disentuh.",
                        checked = enableKeyPopup,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableKeyPopupPreview(checked)
                            }
                        }
                    )
                }
            }

            }

            if (selectedCategory == SettingsCategory.TYPING) {
            // 3. SEKSI PENGETIKAN & GESTUR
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
                    SettingSwitchRow(
                        title = "Navigasi Kursor Spasi (Space Glide)",
                        subtitle = "Geser jari ke kiri/kanan pada tombol spasi untuk memindahkan kursor teks.",
                        checked = enableSpacebarCursorGlide,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableSpacebarCursorGlide(checked)
                            }
                        }
                    )

                    SettingSwitchRow(
                        title = "Getar saat Menekan Tombol",
                        subtitle = "Getaran singkat setiap tombol keyboard ditekan.",
                        checked = enableVibration,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableVibration(checked)
                            }
                            if (checked) {
                                vibrateSample(context, vibrationStrength)
                            }
                        }
                    )

                    if (enableVibration) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Kekuatan Getar",
                                fontWeight = FontWeight.Medium,
                                fontSize = 13.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                VibrationStrength.labels.forEachIndexed { level, label ->
                                    if (level == vibrationStrength) {
                                        Button(
                                            onClick = { vibrateSample(context, level) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(label, fontSize = 13.sp)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = {
                                                coroutineScope.launch {
                                                    preferences.setVibrationStrength(level)
                                                }
                                                vibrateSample(context, level)
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(label, fontSize = 13.sp)
                                        }
                                    }
                                }
                            }
                            Text(
                                text = "Ketuk pilihan untuk merasakan contoh getarnya.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Saran Kata Pasif",
                        subtitle = "Menampilkan rekomendasi kata di bilah atas tanpa mengganti kata otomatis.",
                        checked = passiveSuggestions,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnablePassiveSuggestions(checked)
                            }
                        }
                    )

                    SettingSwitchRow(
                        title = "Baris Angka",
                        subtitle = "Tampilkan baris angka khusus (1-0) permanen di atas huruf QWERTY.",
                        checked = enableNumberRow,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableNumberRow(checked)
                            }
                        }
                    )

                    SettingSwitchRow(
                        title = "Simbol Tekan Lama",
                        subtitle = "Menampilkan dan menginput simbol sekunder saat tombol ditahan.",
                        checked = enableLongPressSymbols,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableLongPressSymbols(checked)
                            }
                        }
                    )

                    SettingSwitchRow(
                        title = "Angka Tekan Lama Kecil",
                        subtitle = "Tekan lama tombol huruf atau baris angka mengirim angka kecil (contoh: ²). Ketuk baris angka tetap angka normal (2). Matikan untuk angka normal di tombol huruf; baris angka kembali tanpa tekan lama.",
                        checked = enableSmallLongPressDigits,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableSmallLongPressDigits(checked)
                            }
                        }
                    )

                    if (enableLongPressSymbols) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Durasi Tahan Simbol",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 13.sp
                                )
                                Text(
                                    text = "$longPressDelay ms",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Slider(
                                value = longPressDelay.toFloat(),
                                onValueChange = { newDelay ->
                                    coroutineScope.launch {
                                        preferences.setLongPressDelayMs(newDelay.toLong())
                                    }
                                },
                                valueRange = 150f..450f,
                                steps = 5
                            )
                        }
                    }
                }
            }

            }

            if (selectedCategory == SettingsCategory.SHORTCUTS) {
            // 4. SEKSI PINTASAN TEKS & TEMPLATE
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pengganti Kata Otomatis",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = "Ketik pintasan (misal: akunpro) lalu tekan Spasi untuk otomatis mengganti dengan teks template.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                editingShortcut = null
                                shortcutInput = ""
                                expansionInput = ""
                                showShortcutDialog = true
                            },
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(text = "Tambah +", fontSize = 12.5.sp)
                        }
                    }

                    if (shortcutsList.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    settingsSurfaceVariant(),
                                    RoundedCornerShape(8.dp)
                                )
                                .settingsOutlineBorder(RoundedCornerShape(8.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Belum ada template. Tekan 'Tambah +' untuk membuat pintasan.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            shortcutsList.forEach { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(settingsSurfaceVariant())
                                        .settingsOutlineBorder(RoundedCornerShape(8.dp))
                                        .clickable {
                                            editingShortcut = item
                                            shortcutInput = item.shortcut
                                            expansionInput = item.expansion
                                            showShortcutDialog = true
                                        }
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.shortcut,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = item.expansion,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            PassiveSuggestionEngine.deleteShortcut(item.shortcut)
                                            refreshShortcuts()
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_delete),
                                            contentDescription = "Hapus",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            }

            if (selectedCategory == SettingsCategory.CLIPBOARD) {
            // 5. SEKSI PAPAN KLIP (CLIPBOARD)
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
                    SettingSwitchRow(
                        title = "Riwayat Papan Klip",
                        subtitle = "Menyimpan teks yang disalin secara otomatis (Maks. 40 klip FIFO).",
                        checked = enableClipboardHistory,
                        onCheckedChange = { checked ->
                            coroutineScope.launch {
                                preferences.setEnableClipboardHistory(checked)
                            }
                        }
                    )

                    OutlinedButton(
                        onClick = {
                            clipboardManager.clearAllUnpinned()
                            Toast.makeText(context, "Riwayat klip tidak tersemat telah dibersihkan.", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_clipboard),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Bersihkan Riwayat Tidak Disematkan", fontSize = 13.sp)
                    }
                }
            }

            }

            if (selectedCategory == SettingsCategory.UPDATE) {
            // 7. SEKSI PEMBARUAN APLIKASI (IN-APP UPDATER)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Versi Terpasang",
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "v${BuildConfig.VERSION_NAME}",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Button(
                            onClick = {
                                coroutineScope.launch {
                                    updateState = UpdateUiState.Checking
                                    updateState = updateManager.checkForUpdates()
                                }
                            },
                            enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            if (updateState is UpdateUiState.Checking) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Memeriksa...", fontSize = 13.sp)
                            } else {
                                Text("Periksa Pembaruan", fontSize = 13.sp)
                            }
                        }
                    }

                    // Update Status Feedback Card
                    when (val state = updateState) {
                        is UpdateUiState.Idle -> {
                            Text(
                                text = "Distribusi mandiri langsung dari repositori GitHub tanpa Play Store.",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        is UpdateUiState.Checking -> {
                            Text(
                                text = "Menghubungkan ke GitHub API...",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        is UpdateUiState.UpToDate -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    painter = painterResource(id = R.drawable.ic_check),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Sboard v${state.currentVersion} sudah merupakan versi terbaru.",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        is UpdateUiState.Error -> {
                            Text(
                                text = "Gagal: ${state.message}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        is UpdateUiState.UpdateAvailable -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = settingsSurface()),
                                border = settingsCardBorder()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "Tersedia Versi Baru: ${state.info.tagName}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        text = state.info.changelog.take(200),
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            coroutineScope.launch {
                                                updateState = UpdateUiState.Downloading(0f)
                                                val result = updateManager.downloadApk(
                                                    downloadUrl = state.info.downloadUrl,
                                                    onProgress = { progress ->
                                                        downloadProgress = progress
                                                        updateState = UpdateUiState.Downloading(progress)
                                                    }
                                                )
                                                if (result.isSuccess) {
                                                    val apkFile = result.getOrThrow()
                                                    updateState = UpdateUiState.Downloaded(apkFile, state.info)
                                                    val installRes = updateManager.launchApkInstaller(apkFile)
                                                    if (installRes.isFailure) {
                                                        Toast.makeText(context, installRes.exceptionOrNull()?.message ?: "Buka izin pasang APK.", Toast.LENGTH_LONG).show()
                                                    }
                                                } else {
                                                    updateState = UpdateUiState.Error(result.exceptionOrNull()?.message ?: "Gagal mengunduh APK.")
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text("Unduh Pembaruan", fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                        is UpdateUiState.Downloading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Mengunduh paket rilis...", fontSize = 12.sp)
                                    Text("${(state.progress * 100).toInt()}%", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { state.progress },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                        is UpdateUiState.Downloaded -> {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = settingsSurface()),
                                border = settingsCardBorder()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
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
                                            text = "Paket Rilis Siap Dipasang (${state.info?.tagName ?: "v${BuildConfig.VERSION_NAME}"})",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )
                                    }
                                    Text(
                                        text = "File APK pembaruan berhasil diunduh. Ketuk tombol pasang di bawah untuk memperbarui keyboard tanpa menghapus data.",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            val res = updateManager.launchApkInstaller(state.apkFile)
                                            if (res.isFailure) {
                                                Toast.makeText(context, res.exceptionOrNull()?.message ?: "Gagal membuka installer.", Toast.LENGTH_LONG).show()
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = "Pasang Sekarang",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            }

            if (selectedCategory == SettingsCategory.BACKUP) {
            // 8. SEKSI CADANGAN & PULIHKAN (v1.0.35)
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
                    Text(
                        text = "Simpan kamus yang dipelajari, pintasan teks, klip, dan semua pengaturan ke satu berkas JSON. Pulihkan di HP ini atau HP lain — data lama tidak dihapus, digabung.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportLauncher.launch("sboard-backup-v1.json") },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Ekspor Cadangan", fontSize = 13.sp)
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json")) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Impor Cadangan", fontSize = 13.sp)
                        }
                    }
                    backupStatus?.let { status ->
                        Text(
                            text = status,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            }

            // 9. HALAMAN LOG: entri crash lokal (file). Bagian log
            // sinkronisasi dihapus di v1.0.50 bersama fitur sync cloud.
            if (selectedCategory == SettingsCategory.LOG) {
                SettingsLogPage(
                    crashEntries = crashEntries,
                    onClearLogs = {
                        CrashLogManager.clear(context)
                        crashEntries = emptyList()
                        crashCount = 0
                        Toast.makeText(context, "Log dihapus.", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
        }

        pendingThemeImport?.let { decoded ->
            val importTheme = decoded.manifest.theme
            val requiredVersion = ThemePackageCodec.effectiveMinAppVersion(decoded.manifest)
            val needsNewerApp = ThemePackageCodec.needsNewerApp(
                decoded.manifest,
                BuildConfig.VERSION_NAME
            )
            AlertDialog(
                onDismissRequest = {
                    pendingThemeImport = null
                    pendingImportFromGallery = false
                },
                modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
                containerColor = settingsSurface(),
                shape = RoundedCornerShape(28.dp),
                title = {
                    Text(
                        text = "Pasang tema ini?",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = importTheme.name,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp
                        )
                        if (decoded.manifest.author.isNotBlank()) {
                            Text(
                                text = "Oleh ${decoded.manifest.author}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = if (decoded.icons.isEmpty()) {
                                "Tema warna tanpa ikon. Tema akan dipasang dan langsung dipakai."
                            } else {
                                "Tema berisi ${decoded.icons.size} ikon tombol. Tema akan dipasang dan langsung dipakai."
                            },
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (needsNewerApp) {
                            Text(
                                text = "Peringatan: tema ini butuh Sboard versi $requiredVersion " +
                                    "supaya tampil penuh. Aplikasi kamu versi " +
                                    "${BuildConfig.VERSION_NAME}, jadi sebagian efek tema " +
                                    "mungkin tidak tampil. Perbarui Sboard untuk tampilan " +
                                    "penuh, atau pasang tetap apa adanya.",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            coroutineScope.launch {
                                val result = runCatching {
                                    val installed = withContext(Dispatchers.IO) {
                                        ThemeStore.installPackage(context, decoded)
                                    }
                                    refreshInstalledThemes()
                                    preferences.setThemeId(installed.theme.id)
                                    installed
                                }
                                result.onSuccess { installed ->
                                    pendingThemeImport = null
                                    if (pendingImportFromGallery) {
                                        pendingImportFromGallery = false
                                        showThemeGallery = false
                                        showThemePage = true
                                    }
                                    themeFileStatus = "Tema ${installed.theme.name} berhasil dipasang."
                                    Toast.makeText(
                                        context,
                                        themeFileStatus,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }.onFailure { error ->
                                    pendingThemeImport = null
                                    pendingImportFromGallery = false
                                    themeFileStatus =
                                        "Gagal memasang tema: ${error.message ?: "penyimpanan tidak bisa ditulis"}"
                                    Toast.makeText(
                                        context,
                                        themeFileStatus,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(if (needsNewerApp) "Pasang tetap" else "Pasang tema")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = {
                            pendingThemeImport = null
                            pendingImportFromGallery = false
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Batal")
                    }
                }
            )
        }

        pendingDeleteTheme?.let { themeToDelete ->
            val deletingActive = themeToDelete.theme.id == themeId
            AlertDialog(
                onDismissRequest = { pendingDeleteTheme = null },
                modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
                containerColor = settingsSurface(),
                shape = RoundedCornerShape(28.dp),
                title = {
                    Text(
                        text = "Hapus tema impor?",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Text(
                        text = if (deletingActive) {
                            "Tema ${themeToDelete.theme.name} sedang dipakai dan akan " +
                                "dihapus dari HP ini. Keyboard kembali ke OLED Black. " +
                                "Berkas .sboardtheme yang sudah diekspor tidak ikut terhapus."
                        } else {
                            "Tema ${themeToDelete.theme.name} akan dihapus dari HP ini. " +
                                "Berkas .sboardtheme yang sudah diekspor tidak ikut terhapus."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            pendingDeleteTheme = null
                            if (!themeToDelete.isBuiltIn) {
                                coroutineScope.launch {
                                    val result = runCatching {
                                        val deleted = withContext(Dispatchers.IO) {
                                            ThemeStore.deleteImportedTheme(
                                                context,
                                                themeToDelete.theme.id
                                            )
                                        }
                                        if (!deleted) error("Tema tidak ditemukan atau tidak bisa dihapus.")
                                        if (deletingActive) {
                                            preferences.setThemeId(SboardTheme.OledBlack.id)
                                        }
                                        refreshInstalledThemes()
                                    }
                                    themeFileStatus = if (result.isSuccess) {
                                        "Tema ${themeToDelete.theme.name} dihapus."
                                    } else {
                                        "Gagal menghapus tema: ${result.exceptionOrNull()?.message}"
                                    }
                                    Toast.makeText(
                                        context,
                                        themeFileStatus,
                                        Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Hapus")
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { pendingDeleteTheme = null },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Batal")
                    }
                }
            )
        }

        if (showShortcutDialog) {
            AlertDialog(
                onDismissRequest = { showShortcutDialog = false },
                modifier = Modifier.settingsOutlineBorder(RoundedCornerShape(28.dp)),
                containerColor = settingsSurface(),
                shape = RoundedCornerShape(28.dp),
                title = {
                    Text(
                        text = if (editingShortcut != null) "Edit Pintasan Teks" else "Tambah Pintasan Teks",
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    )
                },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = shortcutInput,
                            onValueChange = { shortcutInput = it },
                            label = { Text("Pintasan (contoh: akunpro)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = expansionInput,
                            onValueChange = { expansionInput = it },
                            label = { Text("Teks Pengganti / Template") },
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (shortcutInput.isNotBlank() && expansionInput.isNotBlank()) {
                                // v1.0.45: jangan tutup dialog seolah berhasil
                                // kalau tulis DB gagal (bug Android 10).
                                val saved = PassiveSuggestionEngine.addOrUpdateShortcut(shortcutInput, expansionInput)
                                refreshShortcuts()
                                if (saved) {
                                    showShortcutDialog = false
                                } else {
                                    Toast.makeText(context, "Gagal menyimpan pintasan, coba lagi.", Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    ) {
                        Text("Simpan")
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = { showShortcutDialog = false }) {
                        Text("Batal")
                    }
                }
            )
        }
    }
}


/**
 * Palet permukaan Pengaturan (v1.0.41 bag. 1).
 *
 * Di tema gelap (sistem) semua permukaan Pengaturan hitam solid (#000000,
 * sama dengan background) — pemisah hanya lewat border tipis
 * outlineVariant. Dulu kartu memakai surface #121212 / surfaceVariant
 * #1E1E1E (charcoal) sehingga jelas lebih terang dari background hitam
 * dan palet terlihat tidak konsisten (laporan user 2026-12-02, screenshot
 * Pengaturan). Di tema terang permukaan tetap seperti semula.
 * Hanya dipakai Pengaturan — tema keyboard tidak disentuh.
 */
@Composable
internal fun settingsSurface(): Color =
    if (isSystemInDarkTheme()) Color.Black else MaterialTheme.colorScheme.surface

@Composable
internal fun settingsSurfaceVariant(): Color =
    if (isSystemInDarkTheme()) Color.Black else MaterialTheme.colorScheme.surfaceVariant

@Composable
internal fun settingsCardBorder(): BorderStroke? =
    if (isSystemInDarkTheme()) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    } else {
        null
    }

/** Border tipis pengganti fill untuk baris/kotak di dalam kartu (tema gelap saja). */
@Composable
internal fun Modifier.settingsOutlineBorder(shape: Shape): Modifier =
    if (isSystemInDarkTheme()) {
        border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
    } else {
        this
    }

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    )
}

/**
 * Baris switch standar Pengaturan (v1.0.39): dipakai semua seksi.
 * Judul 14sp SemiBold, subjudul 12sp onSurfaceVariant — satu pola
 * untuk seluruh layar.
 */
@Composable
internal fun SettingSwitchRow(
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
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

/**
 * Daftar kategori di halaman utama Pengaturan (v1.0.40 bag. 3).
 * Satu baris per kategori: judul + subjudul + panah. Ketuk untuk membuka
 * halaman kategori tersebut.
 */
@Composable
private fun SettingsCategoryList(onSelect: (SettingsCategory) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = settingsSurface()),
        border = settingsCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            SettingsCategory.entries.forEachIndexed { index, category ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(category) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = category.title,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.sp
                        )
                        Text(
                            text = category.subtitle,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        painter = painterResource(id = R.drawable.ic_next),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (index < SettingsCategory.entries.size - 1) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

/**
 * Halaman Log: entri crash lokal (file). Dulu halaman ini juga memuat
 * event sinkronisasi; bagian itu dihapus di v1.0.50 bersama fitur sync
 * cloud. Salin/Bagikan/Hapus berlaku untuk log crash.
 */
@Composable
private fun SettingsLogPage(
    crashEntries: List<CrashEntry>,
    onClearLogs: () -> Unit
) {
    val context = LocalContext.current

    fun combinedShareText(): String {
        return CrashLogManager.shareText(context)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Semua event tercatat di HP ini, tidak dikirim ke mana pun. " +
                "Kirim log ini kalau aplikasi bermasalah.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE)
                        as? ClipboardManager
                    clipboard?.setPrimaryClip(
                        ClipData.newPlainText("Log Sboard", combinedShareText())
                    )
                    Toast.makeText(context, "Log disalin.", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Salin", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Log Sboard")
                        putExtra(Intent.EXTRA_TEXT, combinedShareText())
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Bagikan Log"))
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Bagikan", fontSize = 13.sp)
            }
            OutlinedButton(
                onClick = { onClearLogs() },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Hapus", fontSize = 13.sp)
            }
        }

        Text(
            text = "Log Crash (${crashEntries.size})",
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
        )
        if (crashEntries.isEmpty()) {
            Text(
                text = "Belum ada crash tercatat.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                crashEntries.reversed().forEach { entry ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = formatCrashTime(entry.time),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = entry.exception.lineSequence().firstOrNull().orEmpty(),
                            fontSize = 12.sp,
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun formatCrashTime(timestamp: Long): String {
    if (timestamp <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale("id", "ID")).format(Date(timestamp))
}

/** Contoh getar saat memilih kekuatan di Pengaturan (v1.0.60). */
private fun vibrateSample(context: Context, level: Int) {
    val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE)
        as? android.os.Vibrator ?: return
    if (!vibrator.hasVibrator()) return
    val durationMs = VibrationStrength.durationMs(level)
    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
        val amplitude = if (vibrator.hasAmplitudeControl()) {
            VibrationStrength.amplitude(level)
        } else {
            android.os.VibrationEffect.DEFAULT_AMPLITUDE
        }
        vibrator.vibrate(
            android.os.VibrationEffect.createOneShot(durationMs, amplitude)
        )
    } else {
        @Suppress("DEPRECATION")
        vibrator.vibrate(durationMs)
    }
}
