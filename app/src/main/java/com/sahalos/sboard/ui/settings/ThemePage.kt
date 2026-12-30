package com.sahalos.sboard.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sahalos.sboard.data.KeyboardBackgroundFit
import com.sahalos.sboard.data.KeyboardBackgroundSettings
import com.sahalos.sboard.data.theme.InstalledTheme
import com.sahalos.sboard.data.theme.ThemePackageCodec
import com.sahalos.sboard.data.theme.ThemeStore
import com.sahalos.sboard.model.SboardTheme
import com.sahalos.sboard.ui.keyboard.ThemeAssetImage
import com.sahalos.sboard.ui.keyboard.gradientBrush
import com.sahalos.sboard.ui.keyboard.themeAssetRes
import com.sahalos.sboard.ui.keyboard.themeKeyShape
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Aksi menu titik tiga pada kartu tema. */
enum class ThemeCardAction {
    EXPORT,
    DELETE
}

/**
 * Aturan menu kartu tema: semua tema boleh diekspor; hanya tema impor
 * yang boleh dihapus. Tema bawaan tidak pernah bisa dihapus.
 */
fun themeCardActions(isBuiltIn: Boolean): List<ThemeCardAction> =
    if (isBuiltIn) {
        listOf(ThemeCardAction.EXPORT)
    } else {
        listOf(ThemeCardAction.EXPORT, ThemeCardAction.DELETE)
    }

/**
 * Halaman Tema (v1.0.55): grid 2 kolom kartu tema dengan pratinjau
 * keyboard mini yang digambar dari data tema, supaya orang awam bisa
 * melihat tampilan tema sebelum memakainya. Ketuk kartu = pakai tema.
 */
@Composable
fun ThemePage(
    installedThemes: List<InstalledTheme>,
    activeThemeId: String,
    status: String?,
    onApplyTheme: (InstalledTheme) -> Unit,
    onImportTheme: () -> Unit,
    onDownloadThemes: () -> Unit,
    onExportTheme: (InstalledTheme) -> Unit,
    onDeleteTheme: (InstalledTheme) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Ketuk tema untuk memakainya. Tema impor bisa dihapus, tema bawaan tidak.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onImportTheme,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(23.dp)
            ) {
                Text("Impor tema", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onDownloadThemes,
                modifier = Modifier.weight(1f).height(46.dp),
                shape = RoundedCornerShape(23.dp)
            ) {
                Text("Unduh tema lain", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        status?.let {
            Text(
                text = it,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(11.dp),
            verticalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            items(installedThemes, key = { it.theme.id }) { installedTheme ->
                ThemeGridCard(
                    installedTheme = installedTheme,
                    isActive = installedTheme.theme.id == activeThemeId,
                    onApply = { onApplyTheme(installedTheme) },
                    onExport = { onExportTheme(installedTheme) },
                    onDelete = { onDeleteTheme(installedTheme) }
                )
            }
        }
    }
}

@Composable
private fun ThemeGridCard(
    installedTheme: InstalledTheme,
    isActive: Boolean,
    onApply: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isActive) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onApply() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = settingsSurfaceVariant())
    ) {
        Column(
            modifier = Modifier.padding(9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ThemeMiniPreview(installedTheme = installedTheme)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = installedTheme.theme.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(top = 6.dp)
                )
                Box {
                    IconButton(
                        onClick = { menuOpen = true },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Text(
                            text = "⋯",
                            fontSize = 18.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        themeCardActions(installedTheme.isBuiltIn).forEach { action ->
                            when (action) {
                                ThemeCardAction.EXPORT -> DropdownMenuItem(
                                    text = { Text("Ekspor tema") },
                                    onClick = {
                                        menuOpen = false
                                        onExport()
                                    }
                                )
                                ThemeCardAction.DELETE -> DropdownMenuItem(
                                    text = {
                                        Text(
                                            "Hapus tema",
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuOpen = false
                                        onDelete()
                                    }
                                )
                            }
                        }
                    }
                }
            }
            Row {
                Text(
                    text = if (installedTheme.isBuiltIn) "Bawaan" else "Impor",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isActive) {
                    Text(
                        text = " · ✓ Aktif",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
        }
    }
}

private enum class MiniKeyKind { LETTER, FUNCTION, SPACE, ENTER }

private data class MiniKey(
    val label: String,
    val kind: MiniKeyKind,
    val weight: Float = 1f,
    // Label peran stabil di peta tema (shift/backspace/sym/enter);
    // tombol huruf memakai label tampilnya, spasi memakai spaceIconAsset.
    val themeLabel: String? = null
)

private val miniRows: List<List<MiniKey>> = listOf(
    "qwertyuiop".map { MiniKey(it.toString(), MiniKeyKind.LETTER) },
    "asdfghjkl".map { MiniKey(it.toString(), MiniKeyKind.LETTER) },
    listOf(MiniKey("⇧", MiniKeyKind.FUNCTION, 1.5f, "shift")) +
        "zxcvbnm".map { MiniKey(it.toString(), MiniKeyKind.LETTER) } +
        listOf(MiniKey("⌫", MiniKeyKind.FUNCTION, 1.5f, "backspace")),
    listOf(
        MiniKey("?123", MiniKeyKind.FUNCTION, 1.5f, "sym"),
        MiniKey("", MiniKeyKind.SPACE, 4.2f),
        MiniKey("⏎", MiniKeyKind.ENTER, 1.5f, "enter")
    )
)

/**
 * Pratinjau keyboard mini dari data tema: warna/gradasi latar dan tombol,
 * bentuk sudut, garis tepi, glow, tombol aksen/per-tombol (termasuk label
 * fungsi), hazard stripe, ikon asli, stiker spasi, strip saran, dan
 * gambar latar. Statis; ikon/gambar di-decode sekali lewat cache
 * ThemeStore, tidak ada biaya per ketikan.
 */
@Composable
internal fun ThemeMiniPreview(
    installedTheme: InstalledTheme,
    customBackgroundBitmap: ImageBitmap? = null,
    customBackgroundSettings: KeyboardBackgroundSettings? = null
) {
    val theme = installedTheme.theme
    val context = LocalContext.current
    var iconBitmaps by remember(installedTheme.theme.id, installedTheme.sourceHash) {
        mutableStateOf<Map<String, ImageBitmap>>(emptyMap())
    }
    var backgroundBitmap by remember(installedTheme.theme.id, installedTheme.sourceHash) {
        mutableStateOf<ImageBitmap?>(null)
    }
    LaunchedEffect(installedTheme.theme.id, installedTheme.sourceHash) {
        if (!installedTheme.isBuiltIn &&
            ThemePackageCodec.referencedAssetNames(theme).isNotEmpty()
        ) {
            iconBitmaps = withContext(Dispatchers.IO) {
                ThemeStore.loadIconBitmaps(installedTheme)
            }
        }
        if (theme.backgroundImageAsset.isNotEmpty()) {
            backgroundBitmap = withContext(Dispatchers.IO) {
                ThemeStore.loadBackgroundBitmap(context, installedTheme)
            }
        }
    }

    val effectiveCustomBackground = customBackgroundSettings
        ?.sanitized()
        ?.takeIf { it.hasImage && customBackgroundBitmap != null }
    val backgroundBrush = gradientBrush(
        theme.backgroundGradientTopColor,
        theme.backgroundGradientBottomColor
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .then(
                if (backgroundBrush != null) Modifier.background(backgroundBrush)
                else Modifier.background(Color(theme.backgroundColor))
            )
    ) {
        if (effectiveCustomBackground != null && customBackgroundBitmap != null) {
            Image(
                bitmap = customBackgroundBitmap,
                contentDescription = null,
                contentScale = if (
                    effectiveCustomBackground.fit == KeyboardBackgroundFit.FILL
                ) {
                    ContentScale.Crop
                } else {
                    ContentScale.Fit
                },
                alpha = effectiveCustomBackground.imageAlpha,
                modifier = Modifier.matchParentSize()
            )
            if (effectiveCustomBackground.dimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Color.Black.copy(alpha = effectiveCustomBackground.dimAlpha)
                        )
                )
            }
        } else {
            backgroundBitmap?.let { bitmap ->
                Image(
                    bitmap = bitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
            }
        }
        Column {
            if (theme.topStripeStyle == "hazard" && theme.topStripeColor != 0L &&
                theme.topStripeAltColor != 0L && theme.topStripeHeightDp > 0
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                ) {
                    drawRect(Color(theme.topStripeAltColor))
                    val segment = 8.dp.toPx()
                    val h = size.height
                    var x = -segment
                    while (x < size.width + segment) {
                        val stripe = Path().apply {
                            moveTo(x, h)
                            lineTo(x + segment, h)
                            lineTo(x + segment + h, 0f)
                            lineTo(x + h, 0f)
                            close()
                        }
                        drawPath(stripe, Color(theme.topStripeColor))
                        x += segment * 2f
                    }
                }
            }
            Column(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                // Strip saran dekoratif, seperti tampil saat tidak ada saran.
                val stripAssets = theme.suggestionStripIcons.take(10).filter { assetName ->
                    iconBitmaps[assetName] != null || themeAssetRes(assetName) != null
                }
                if (effectiveCustomBackground != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(17.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(
                                Color(theme.surfaceColor).copy(
                                    alpha = Color(theme.surfaceColor).alpha *
                                        effectiveCustomBackground.keyAlphaMultiplier
                                )
                            )
                            .padding(horizontal = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "CTRL  SHIFT  FN",
                            fontSize = 6.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(theme.keyTextColor)
                        )
                        if (stripAssets.isEmpty()) {
                            Text(
                                text = "Sboard",
                                fontSize = 7.sp,
                                color = Color(theme.keyTextColor).copy(alpha = 0.65f)
                            )
                        } else {
                            Row(
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                stripAssets.take(7).forEach { assetName ->
                                    ThemeAssetImage(
                                        bitmap = iconBitmaps[assetName],
                                        resId = if (iconBitmaps[assetName] == null) {
                                            themeAssetRes(assetName)
                                        } else {
                                            null
                                        },
                                        modifier = Modifier.size(11.dp)
                                            .padding(horizontal = 1.5.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = "Sboard",
                            fontSize = 6.sp,
                            color = Color.Transparent
                        )
                    }
                }
                if (effectiveCustomBackground == null && stripAssets.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().height(13.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        stripAssets.forEach { assetName ->
                            ThemeAssetImage(
                                bitmap = iconBitmaps[assetName],
                                resId = if (iconBitmaps[assetName] == null) {
                                    themeAssetRes(assetName)
                                } else {
                                    null
                                },
                                modifier = Modifier.size(11.dp).padding(horizontal = 1.5.dp)
                            )
                        }
                    }
                }
                miniRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        row.forEach { key ->
                            MiniKeyView(
                                theme = theme,
                                key = key,
                                iconBitmaps = iconBitmaps,
                                keyAlphaMultiplier =
                                    effectiveCustomBackground?.keyAlphaMultiplier ?: 1f,
                                modifier = Modifier.weight(key.weight)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniKeyView(
    theme: SboardTheme,
    key: MiniKey,
    iconBitmaps: Map<String, ImageBitmap>,
    keyAlphaMultiplier: Float = 1f,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    // Skala pratinjau: radius dan potongan sudut diperkecil supaya proporsi
    // tombol mini tetap mirip keyboard aslinya.
    val previewTheme = remember(theme) {
        theme.copy(keyCornerRadiusDp = (theme.keyCornerRadiusDp / 2).coerceIn(0, 7))
    }
    val clipPx = with(density) { (theme.keyClipSizeDp / 2f).dp.toPx() }
    val shape = remember(previewTheme, clipPx) { themeKeyShape(previewTheme, clipPx) }

    val labelLower = key.label.lowercase()
    val accentLabels = remember(theme.accentKeyLabels) {
        theme.accentKeyLabels.map { it.lowercase() }.toSet()
    }
    val isAccentKey = key.kind == MiniKeyKind.LETTER && labelLower in accentLabels
    // Label peta tema: huruf memakai label tampil, tombol fungsi label
    // peran stabil; enter jatuh ke alias "action" (sama seperti keyboard).
    val lookupLabel = if (key.kind == MiniKeyKind.LETTER) labelLower else key.themeLabel
    fun <T> mapValue(map: Map<String, T>): T? {
        val lowercased = map.mapKeys { it.key.lowercase() }
        val label = lookupLabel ?: return null
        lowercased[label]?.let { return it }
        if (key.kind == MiniKeyKind.ENTER) return lowercased["action"]
        return null
    }
    val perKeyColor = mapValue(theme.keyColorMap)
    val perKeyTextColor = mapValue(theme.keyTextColorMap)
    val perKeyGradient = mapValue(theme.keyGradientMap)

    val baseColor = when (key.kind) {
        MiniKeyKind.ENTER -> when {
            perKeyColor != null -> Color(perKeyColor)
            theme.actionKeyColor != 0L -> Color(theme.actionKeyColor)
            else -> Color(theme.keyActionColor)
        }
        MiniKeyKind.LETTER -> when {
            perKeyColor != null -> Color(perKeyColor)
            isAccentKey -> Color(theme.accentColor)
            else -> Color(theme.keyBackgroundColor)
        }
        MiniKeyKind.FUNCTION -> if (perKeyColor != null) {
            Color(perKeyColor)
        } else {
            Color(theme.keyBackgroundColor)
        }
        else -> Color(theme.keyBackgroundColor)
    }
    val brush: Brush? = when {
        perKeyGradient != null && perKeyGradient.size >= 2 ->
            Brush.horizontalGradient(perKeyGradient.map { color ->
                Color(color).copy(alpha = Color(color).alpha * keyAlphaMultiplier)
            })
        key.kind == MiniKeyKind.ENTER && theme.enterGradientColors.size >= 2 ->
            Brush.horizontalGradient(theme.enterGradientColors.map { color ->
                Color(color).copy(alpha = Color(color).alpha * keyAlphaMultiplier)
            })
        key.kind == MiniKeyKind.SPACE ->
            gradientBrush(
                theme.spaceGradientTopColor,
                theme.spaceGradientBottomColor,
                keyAlphaMultiplier
            )
        key.kind == MiniKeyKind.LETTER && !isAccentKey && perKeyColor == null ->
            gradientBrush(
                theme.keyGradientTopColor,
                theme.keyGradientBottomColor,
                keyAlphaMultiplier
            )
        (key.kind == MiniKeyKind.FUNCTION && perKeyColor == null) ||
            (key.kind == MiniKeyKind.ENTER && perKeyColor == null &&
                theme.actionKeyColor == 0L) ->
            gradientBrush(
                theme.actionGradientTopColor,
                theme.actionGradientBottomColor,
                keyAlphaMultiplier
            )
        else -> null
    }
    val textColor = when {
        perKeyTextColor != null -> Color(perKeyTextColor)
        key.kind == MiniKeyKind.ENTER &&
            (theme.actionKeyColor != 0L || theme.enterGradientColors.size >= 2) ->
            if (theme.accentKeyTextColor != 0L) Color(theme.accentKeyTextColor) else Color.White
        key.kind == MiniKeyKind.ENTER ->
            if (theme.isDark) Color(0xFF1E293B) else Color.White
        isAccentKey && theme.accentKeyTextColor != 0L -> Color(theme.accentKeyTextColor)
        brush != null && key.kind == MiniKeyKind.FUNCTION -> Color.White
        else -> Color(theme.keyTextColor)
    }
    val effectiveBaseColor = baseColor.copy(
        alpha = baseColor.alpha * keyAlphaMultiplier
    )
    val fontWeight = when (theme.keyTextStyle) {
        "bold", "bold_italic" -> FontWeight.Bold
        else -> FontWeight.SemiBold
    }
    val fontStyle = when (theme.keyTextStyle) {
        "italic", "bold_italic" -> FontStyle.Italic
        else -> FontStyle.Normal
    }

    val iconAsset = if (key.kind == MiniKeyKind.SPACE) {
        theme.spaceIconAsset.ifEmpty { null }
    } else {
        mapValue(theme.keyIconMap)
    }
    val iconBitmap = iconAsset?.let { iconBitmaps[it] }
    val iconRes = if (iconBitmap == null) iconAsset?.let { themeAssetRes(it) } else null
    val hasIcon = iconBitmap != null || iconRes != null

    Box(
        modifier = modifier
            .height(19.dp)
            .then(
                if (theme.keyGlowColor != 0L && theme.keyGlowStrengthDp > 0) {
                    Modifier.shadow(
                        elevation = (theme.keyGlowStrengthDp / 2f).dp.coerceIn(1.dp, 6.dp),
                        shape = shape,
                        ambientColor = Color(theme.keyGlowColor).copy(
                            alpha = Color(theme.keyGlowColor).alpha * keyAlphaMultiplier
                        ),
                        spotColor = Color(theme.keyGlowColor).copy(
                            alpha = Color(theme.keyGlowColor).alpha * keyAlphaMultiplier
                        )
                    )
                } else {
                    Modifier
                }
            )
            .clip(shape)
            .then(
                if (brush != null) Modifier.background(brush)
                else Modifier.background(effectiveBaseColor)
            )
            .then(
                when {
                    theme.keyBorderWidthDp <= 0 -> Modifier
                    theme.keyBorderGradientColors.size >= 2 -> Modifier.border(
                        width = theme.keyBorderWidthDp.dp.coerceAtMost(2.dp),
                        brush = Brush.horizontalGradient(
                            theme.keyBorderGradientColors.map { color ->
                                Color(color).copy(
                                    alpha = Color(color).alpha * keyAlphaMultiplier
                                )
                            }
                        ),
                        shape = shape
                    )
                    theme.keyBorderColor != 0L -> Modifier.border(
                        width = theme.keyBorderWidthDp.dp.coerceAtMost(2.dp),
                        color = Color(theme.keyBorderColor).copy(
                            alpha = Color(theme.keyBorderColor).alpha * keyAlphaMultiplier
                        ),
                        shape = shape
                    )
                    else -> Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (key.kind == MiniKeyKind.SPACE && theme.spaceClouds && !hasIcon) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cloud = Color.White.copy(alpha = 0.92f)
                drawOval(
                    cloud,
                    Offset(size.width * 0.02f, size.height * 0.72f),
                    Size(size.width * 0.30f, size.height * 0.55f)
                )
                drawOval(
                    cloud,
                    Offset(size.width * 0.70f, size.height * 0.70f),
                    Size(size.width * 0.30f, size.height * 0.58f)
                )
            }
        }
        when {
            hasIcon && key.kind == MiniKeyKind.SPACE -> ThemeAssetImage(
                bitmap = iconBitmap,
                resId = iconRes,
                modifier = Modifier.height(13.dp)
            )
            hasIcon && key.kind != MiniKeyKind.LETTER -> ThemeAssetImage(
                bitmap = iconBitmap,
                resId = iconRes,
                modifier = Modifier.size(12.dp)
            )
            hasIcon -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                ThemeAssetImage(
                    bitmap = iconBitmap,
                    resId = iconRes,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = key.label.uppercase(),
                    fontSize = 6.sp,
                    lineHeight = 7.sp,
                    fontWeight = FontWeight.Bold,
                    color = textColor
                )
            }
            key.label.isNotEmpty() -> Text(
                text = key.label,
                fontSize = if (key.kind == MiniKeyKind.LETTER) 8.sp else 7.sp,
                fontWeight = fontWeight,
                fontStyle = fontStyle,
                color = textColor,
                maxLines = 1
            )
        }
    }
}

