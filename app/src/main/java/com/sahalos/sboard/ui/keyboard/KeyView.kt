package com.sahalos.sboard.ui.keyboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.sahalos.sboard.R
import com.sahalos.sboard.core.LongPressDigit
import com.sahalos.sboard.data.theme.BuiltInThemeAssets
import com.sahalos.sboard.model.KeyModel
import com.sahalos.sboard.model.KeyType
import com.sahalos.sboard.model.ModifierState
import com.sahalos.sboard.model.SboardTheme
import com.sahalos.sboard.model.ThemeKeyLabels
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun KeyView(
    key: KeyModel,
    modifierState: ModifierState,
    theme: SboardTheme,
    themeIconBitmaps: Map<String, ImageBitmap> = emptyMap(),
    keyBackgroundAlphaMultiplier: Float = 1f,
    actionImeLabel: String? = null,
    actionIconRes: Int = R.drawable.ic_enter,
    enableKeyPopup: Boolean = true,
    enableSmallLongPressDigits: Boolean = true,
    isTopRow: Boolean = false,
    popupHorizontalOffset: androidx.compose.ui.unit.Dp = 0.dp,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickWithCoord: ((normalizedX: Float, normalizedY: Float) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    rolloverController: KeyRolloverController? = null,
    longPressDelayMs: Long = 300L
) {
    // Label sekunder yang ditampilkan harus sama dengan karakter yang
    // di-commit saat tekan lama (superscript bila saklar menyala).
    val displayedSecondaryLabel = LongPressDigit.resolve(
        key.secondaryLabel,
        enableSmallLongPressDigits
    )
    var isGesturePressed by remember { mutableStateOf(false) }
    var isLongPressed by remember { mutableStateOf(false) }

    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnClickWithCoord by rememberUpdatedState(onClickWithCoord)
    val currentOnLongClick by rememberUpdatedState(onLongClick)
    val coroutineScope = rememberCoroutineScope()

    val density = LocalDensity.current
    val clipPx = with(density) { theme.keyClipSizeDp.dp.toPx() }
    val shape = remember(theme.keyShape, theme.keyCornerRadiusDp, clipPx) {
        themeKeyShape(theme, clipPx)
    }
    val accentLabels = remember(theme.accentKeyLabels) {
        theme.accentKeyLabels.map { it.lowercase() }.toSet()
    }
    val isAccentKey = key.type == KeyType.CHARACTER &&
        key.primaryLabel.lowercase() in accentLabels
    // Efek generik per tombol dari data tema (v1.0.54; label fungsi
    // shift/backspace/sym/emoji/enter sejak v1.0.57, lihat ThemeKeyLabels)
    val keyIconMap = remember(theme.keyIconMap) {
        theme.keyIconMap.mapKeys { it.key.lowercase() }
    }
    val keyColorMap = remember(theme.keyColorMap) {
        theme.keyColorMap.mapKeys { it.key.lowercase() }
    }
    val keyTextColorMap = remember(theme.keyTextColorMap) {
        theme.keyTextColorMap.mapKeys { it.key.lowercase() }
    }
    val keyGradientMap = remember(theme.keyGradientMap) {
        theme.keyGradientMap.mapKeys { it.key.lowercase() }
    }
    val perKeyColor = ThemeKeyLabels.mapValue(keyColorMap, key.type, key.primaryLabel)
    val perKeyTextColor = ThemeKeyLabels.mapValue(keyTextColorMap, key.type, key.primaryLabel)
    val perKeyGradient = ThemeKeyLabels.mapValue(keyGradientMap, key.type, key.primaryLabel)
    val modifierActive = (key.type == KeyType.SHIFT && (modifierState.isShifted || modifierState.isCapsLock)) ||
        (key.type == KeyType.CTRL && modifierState.isCtrlActive) ||
        (key.type == KeyType.FN && modifierState.isFnActive)
    val themeFontWeight = when (theme.keyTextStyle) {
        "bold", "bold_italic" -> FontWeight.Bold
        else -> null
    }
    val themeFontStyle = when (theme.keyTextStyle) {
        "italic", "bold_italic" -> FontStyle.Italic
        else -> null
    }

    val baseBgColor = when (key.type) {
        KeyType.ACTION -> when {
            perKeyColor != null -> Color(perKeyColor)
            theme.actionKeyColor != 0L -> Color(theme.actionKeyColor)
            else -> Color(theme.keyActionColor)
        }
        KeyType.SHIFT -> when {
            modifierState.isShifted || modifierState.isCapsLock -> Color(theme.accentColor)
            perKeyColor != null -> Color(perKeyColor)
            else -> Color(theme.keyBackgroundColor)
        }
        KeyType.CTRL -> if (modifierState.isCtrlActive) Color(theme.accentColor) else Color(theme.keyBackgroundColor)
        KeyType.FN -> if (modifierState.isFnActive) Color(theme.accentColor) else Color(theme.keyBackgroundColor)
        else -> when {
            perKeyColor != null -> Color(perKeyColor)
            isAccentKey -> Color(theme.accentColor)
            else -> Color(theme.keyBackgroundColor)
        }
    }

    val pressedAlphaFactor = if (isGesturePressed &&
        (key.type == KeyType.CHARACTER || perKeyColor != null)
    ) {
        0.82f
    } else {
        1f
    }
    val keyBgColor = if (keyBackgroundAlphaMultiplier >= 1f) {
        // Tanpa latar pribadi perilaku lama persis, termasuk alpha tekan.
        if (pressedAlphaFactor < 1f) {
            baseBgColor.copy(alpha = 0.82f)
        } else {
            baseBgColor
        }
    } else {
        baseBgColor.copy(
            alpha = baseBgColor.alpha * keyBackgroundAlphaMultiplier * pressedAlphaFactor
        )
    }

    val textColor = when (key.type) {
        KeyType.ACTION -> if (theme.actionKeyColor != 0L) {
            if (theme.accentKeyTextColor != 0L) Color(theme.accentKeyTextColor) else Color.White
        } else if (theme.isDark) Color(0xFF1E293B) else Color.White
        KeyType.SHIFT -> if (modifierState.isShifted || modifierState.isCapsLock) (if (theme.isDark) Color(0xFF000000) else Color.White) else Color(theme.keyTextColor)
        KeyType.CTRL -> if (modifierState.isCtrlActive) (if (theme.isDark) Color(0xFF000000) else Color.White) else Color(theme.keyTextColor)
        KeyType.FN -> if (modifierState.isFnActive) (if (theme.isDark) Color(0xFF000000) else Color.White) else Color(theme.keyTextColor)
        else -> when {
            isAccentKey && theme.accentKeyTextColor != 0L -> Color(theme.accentKeyTextColor)
            else -> Color(theme.keyTextColor)
        }
    }

    // --- Tema bergambar: semua keputusan dari data tema, bukan id tema ---
    val keyIconAsset = ThemeKeyLabels.mapValue(keyIconMap, key.type, key.primaryLabel)
    val keyIconBitmap = keyIconAsset?.let { themeIconBitmaps[it] }
    val keyIconRes = if (keyIconBitmap == null) {
        keyIconAsset?.let { themeAssetRes(it) }
    } else {
        null
    }
    val hasKeyIcon = keyIconBitmap != null || keyIconRes != null
    // Stiker spasi (v1.0.57): ikon ter-resolve menggantikan teks + awan;
    // kosong atau aset tidak ketemu = perilaku lama persis.
    val spaceIconAsset = if (key.type == KeyType.SPACE &&
        theme.spaceIconAsset.isNotEmpty()
    ) {
        theme.spaceIconAsset
    } else {
        null
    }
    val spaceIconBitmap = spaceIconAsset?.let { themeIconBitmaps[it] }
    val spaceIconRes = if (spaceIconBitmap == null) {
        spaceIconAsset?.let { themeAssetRes(it) }
    } else {
        null
    }
    val hasSpaceIcon = spaceIconBitmap != null || spaceIconRes != null
    val isFunctionKey = key.type != KeyType.CHARACTER && key.type != KeyType.SPACE
    // Prioritas latar tombol: gradasi per tombol > gradasi enter >
    // warna per tombol > actionKeyColor > gradasi aksi bersama.
    // Keadaan modifier aktif (shift/caps/ctrl/fn) tetap menang atas
    // warna/gradasi per tombol supaya statusnya selalu terlihat.
    val keyBrush: Brush? = when {
        perKeyGradient != null && perKeyGradient.size >= 2 && !modifierActive ->
            Brush.horizontalGradient(perKeyGradient.map { color ->
                Color(color).copy(alpha = Color(color).alpha * keyBackgroundAlphaMultiplier)
            })
        key.type == KeyType.ACTION && theme.enterGradientColors.size >= 2 ->
            Brush.horizontalGradient(theme.enterGradientColors.map { color ->
                Color(color).copy(alpha = Color(color).alpha * keyBackgroundAlphaMultiplier)
            })
        key.type == KeyType.SPACE ->
            gradientBrush(
                theme.spaceGradientTopColor,
                theme.spaceGradientBottomColor,
                keyBackgroundAlphaMultiplier
            )
        key.type == KeyType.CHARACTER && !isAccentKey && perKeyColor == null ->
            gradientBrush(
                theme.keyGradientTopColor,
                theme.keyGradientBottomColor,
                keyBackgroundAlphaMultiplier
            )
        isFunctionKey && !modifierActive && perKeyColor == null &&
            !(key.type == KeyType.ACTION && theme.actionKeyColor != 0L) ->
            gradientBrush(
                theme.actionGradientTopColor,
                theme.actionGradientBottomColor,
                keyBackgroundAlphaMultiplier
            )
        else -> null
    }
    val effectiveTextColor = when {
        perKeyTextColor != null && !modifierActive -> Color(perKeyTextColor)
        key.type == KeyType.ACTION && theme.enterGradientColors.size >= 2 &&
            theme.accentKeyTextColor != 0L -> Color(theme.accentKeyTextColor)
        keyBrush != null && (isFunctionKey || key.type == KeyType.SPACE) -> Color.White
        else -> textColor
    }

    val hasClickHandler = onClick != null || onClickWithCoord != null

    // Attach pointerInput to the OUTER Box before padding so there is 0dp dead-zone between keys
    val interactiveModifier = if (hasClickHandler) {
        Modifier.pointerInput(key.code, key.primaryLabel, onLongClick != null) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                down.consume()

                val pointerId = down.id.value
                val widthPx = size.width.coerceAtLeast(1).toFloat()
                val heightPx = size.height.coerceAtLeast(1).toFloat()
                var normX = (down.position.x / widthPx).coerceIn(0f, 1f)
                var normY = (down.position.y / heightPx).coerceIn(0f, 1f)

                isGesturePressed = true
                isLongPressed = false
                var longPressTriggered = false
                var isCancelled = false
                var committedByRollover = false

                val invokeClickAction = {
                    if (!committedByRollover && !longPressTriggered && !isCancelled) {
                        committedByRollover = true
                        val coordHandler = currentOnClickWithCoord
                        if (coordHandler != null) {
                            coordHandler(normX, normY)
                        } else {
                            currentOnClick?.invoke()
                        }
                    }
                }

                val longPressJob = if (currentOnLongClick != null) {
                    coroutineScope.launch {
                        delay(longPressDelayMs)
                        if (!isCancelled && !committedByRollover && isGesturePressed) {
                            longPressTriggered = true
                            isLongPressed = true
                            rolloverController?.clearIfCurrent(pointerId)
                            currentOnLongClick?.invoke()
                        }
                    }
                } else null

                // Register with multi-touch rollover controller so previous held key flushes immediately
                rolloverController?.onNewKeyDown(
                    pointerId = pointerId,
                    commitAction = invokeClickAction,
                    cancelLongPressAction = {
                        longPressJob?.cancel()
                    }
                )

                try {
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break

                        if (!change.pressed) {
                            change.consume()
                            if (!longPressTriggered && !isCancelled && !committedByRollover) {
                                rolloverController?.clearIfCurrent(pointerId)
                                invokeClickAction()
                            }
                            break
                        }

                        // Update normalized coordinates while within key bounds
                        val pos = change.position
                        if (pos.x in 0f..widthPx && pos.y in 0f..heightPx) {
                            normX = (pos.x / widthPx).coerceIn(0f, 1f)
                            normY = (pos.y / heightPx).coerceIn(0f, 1f)
                        }

                        // Generous fast-typing tolerance (especially for top row qwertyuiop pull-down release)
                        val maxMarginX = widthPx * 0.95f
                        val maxMarginY = if (isTopRow) heightPx * 1.45f else heightPx * 1.15f
                        if (pos.x < -maxMarginX || pos.x > widthPx + maxMarginX ||
                            pos.y < -maxMarginY || pos.y > heightPx + maxMarginY
                        ) {
                            isCancelled = true
                            longPressJob?.cancel()
                            rolloverController?.clearIfCurrent(pointerId)
                            break
                        }
                    }
                } finally {
                    longPressJob?.cancel()
                    rolloverController?.clearIfCurrent(pointerId)
                    isGesturePressed = false
                    isLongPressed = false
                }
            }
        }
    } else {
        Modifier
    }

    // Outer container captures full touch hitbox (0dp dead-zone) and allows popup to overflow upwards
    Box(
        modifier = modifier
            .then(interactiveModifier)
            .padding(horizontal = 2.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center
    ) {
        // Physical key visual surface (clipped with rounded corners)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (theme.keyGlowColor != 0L && theme.keyGlowStrengthDp > 0) {
                        Modifier.shadow(
                            theme.keyGlowStrengthDp.dp,
                            shape = shape,
                            ambientColor = Color(theme.keyGlowColor).copy(
                                alpha = Color(theme.keyGlowColor).alpha *
                                    keyBackgroundAlphaMultiplier
                            ),
                            spotColor = Color(theme.keyGlowColor).copy(
                                alpha = Color(theme.keyGlowColor).alpha *
                                    keyBackgroundAlphaMultiplier
                            )
                        )
                    } else {
                        Modifier.shadow(theme.keyElevationDp.dp, shape = shape)
                    }
                )
                .clip(shape)
                .then(
                    if (keyBrush != null) Modifier.background(keyBrush)
                    else Modifier.background(keyBgColor)
                )
                .then(
                    when {
                        theme.keyBorderWidthDp <= 0 -> Modifier
                        theme.keyBorderGradientColors.size >= 2 -> Modifier.border(
                            theme.keyBorderWidthDp.dp,
                            Brush.horizontalGradient(
                                theme.keyBorderGradientColors.map { color ->
                                    Color(color).copy(
                                        alpha = Color(color).alpha *
                                            keyBackgroundAlphaMultiplier
                                    )
                                }
                            ),
                            shape
                        )
                        theme.keyBorderColor != 0L -> Modifier.border(
                            theme.keyBorderWidthDp.dp,
                            Color(theme.keyBorderColor).copy(
                                alpha = Color(theme.keyBorderColor).alpha *
                                    keyBackgroundAlphaMultiplier
                            ),
                            shape
                        )
                        else -> Modifier
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Umpan balik tekan untuk tombol bergradasi (tema warna lama memakai alpha di atas)
            if (isGesturePressed &&
                ((keyBrush != null && key.type == KeyType.CHARACTER) ||
                    (perKeyGradient != null && isFunctionKey) ||
                    (key.type == KeyType.ACTION &&
                        (theme.actionKeyColor != 0L || theme.enterGradientColors.size >= 2)))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.07f))
                )
            }

            // Awan spasi tema bergambar (gambar statis, digambar sekali per komposisi)
            if (key.type == KeyType.SPACE && theme.spaceClouds && !hasSpaceIcon) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cloud = Color.White.copy(alpha = 0.92f)
                    drawOval(cloud, Offset(size.width * 0.02f, size.height * 0.72f), Size(size.width * 0.30f, size.height * 0.55f))
                    drawOval(cloud, Offset(size.width * 0.38f, size.height * 0.82f), Size(size.width * 0.26f, size.height * 0.45f))
                    drawOval(cloud, Offset(size.width * 0.70f, size.height * 0.70f), Size(size.width * 0.30f, size.height * 0.58f))
                    val star = Color.White.copy(alpha = 0.9f)
                    drawCircle(star, 2.2f, Offset(size.width * 0.30f, size.height * 0.28f))
                    drawCircle(star, 1.8f, Offset(size.width * 0.52f, size.height * 0.18f))
                    drawCircle(star, 2.2f, Offset(size.width * 0.66f, size.height * 0.34f))
                }
            }

            // Secondary label on top-right (e.g. symbols / numbers)
            if (keyIconRes == null && keyIconBitmap == null && !displayedSecondaryLabel.isNullOrEmpty() && key.type == KeyType.CHARACTER) {
                Text(
                    text = displayedSecondaryLabel,
                    color = if (isAccentKey && theme.accentKeyTextColor != 0L) {
                        Color(theme.accentKeyTextColor).copy(alpha = 0.8f)
                    } else {
                        Color(theme.keySecondaryTextColor).copy(alpha = 0.9f)
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 4.dp, top = 2.dp)
                )
            }

            // Primary content
            when (key.type) {
                KeyType.SHIFT -> {
                    if (hasKeyIcon) {
                        ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                    } else {
                        val iconRes = if (modifierState.isCapsLock) R.drawable.ic_caps_lock else R.drawable.ic_shift
                        Icon(
                            painter = painterResource(id = iconRes),
                            contentDescription = "Shift",
                            tint = effectiveTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                KeyType.BACKSPACE -> {
                    if (hasKeyIcon) {
                        ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_backspace),
                            contentDescription = "Backspace",
                            tint = effectiveTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                KeyType.ACTION -> {
                    // Label IME (mis. Kirim/Cari) menang atas ikon tema:
                    // artinya fungsional, tidak boleh hilang oleh dekorasi.
                    if (actionImeLabel != null) {
                        Text(
                            text = actionImeLabel,
                            color = effectiveTextColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else if (hasKeyIcon) {
                        ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                    } else {
                        Icon(
                            painter = painterResource(id = actionIconRes),
                            contentDescription = "Action",
                            tint = effectiveTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                KeyType.SPACE -> {
                    if (hasSpaceIcon) {
                        ThemeAssetImage(
                            spaceIconBitmap,
                            spaceIconRes,
                            Modifier.height(30.dp).widthIn(max = 96.dp)
                        )
                    } else {
                        Text(
                            text = "Sboard",
                            color = effectiveTextColor.copy(alpha = if (theme.spaceClouds) 0.9f else 0.45f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                KeyType.EMOJI -> {
                    if (hasKeyIcon) {
                        ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                    } else {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_emoji),
                            contentDescription = "Emoji",
                            tint = effectiveTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                else -> {
                    val displayText = if (modifierState.isShifted || modifierState.isCapsLock) {
                        key.primaryLabel.uppercase()
                    } else {
                        key.primaryLabel
                    }
                    if (hasKeyIcon && key.type != KeyType.CHARACTER) {
                        // Ikon tombol fungsi (mis. sym): ikon saja, label
                        // tampilnya berubah antar mode jadi tidak ditumpuk.
                        ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                    } else if (hasKeyIcon) {
                        // Tema bergambar: ikon di atas, huruf kecil di bawah.
                        // Ikon bawaan via painterResource; ikon import berupa
                        // bitmap yang sudah di-decode sekali dan di-cache.
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            ThemeAssetImage(keyIconBitmap, keyIconRes, Modifier.size(25.dp))
                            Text(
                                text = displayText.uppercase(),
                                color = effectiveTextColor,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                lineHeight = 12.sp
                            )
                        }
                    } else {
                        Text(
                            text = displayText,
                            color = effectiveTextColor,
                            fontSize = if (displayText.length > 2) 12.sp else 16.sp,
                            fontWeight = themeFontWeight
                                ?: if (key.type == KeyType.CHARACTER) FontWeight.Normal else FontWeight.Medium,
                            fontStyle = themeFontStyle
                        )
                    }
                }
            }
        }

        // Floating Key Magnifier Popup with Spring Animation on Long Press
        if (isGesturePressed && enableKeyPopup && key.type == KeyType.CHARACTER) {
            val popupChar = if (modifierState.isShifted || modifierState.isCapsLock) {
                key.primaryLabel.uppercase()
            } else {
                key.primaryLabel
            }
            // v1.0.60: gelembung diperbesar (keluhan pengguna: angka tekan
            // lama kecil). Baris atas tetap sedikit lebih ringkas supaya
            // tidak menutup bilah saran terlalu lama.
            val popupOffsetY = if (isTopRow) (-48).dp else (-58).dp
            val bubbleHeight = if (isTopRow) 52.dp else 60.dp
            val fontSize = if (isTopRow) 28.sp else 32.sp

            FloatingKeyBubble(
                label = popupChar,
                secondaryLabel = displayedSecondaryLabel,
                isLongPressed = isLongPressed,
                theme = theme,
                bubbleHeight = bubbleHeight,
                fontSize = fontSize,
                modifier = Modifier
                    .offset(x = popupHorizontalOffset, y = popupOffsetY)
                    .zIndex(100f)
            )
        }
    }
}

class KeyRolloverController {
    private var activePointerId: Long = -1L
    private var pendingCommit: (() -> Unit)? = null
    private var cancelPendingLongPress: (() -> Unit)? = null

    fun onNewKeyDown(
        pointerId: Long,
        commitAction: () -> Unit,
        cancelLongPressAction: () -> Unit
    ) {
        if (pendingCommit != null && activePointerId != pointerId) {
            cancelPendingLongPress?.invoke()
            pendingCommit?.invoke()
        }
        activePointerId = pointerId
        pendingCommit = commitAction
        cancelPendingLongPress = cancelLongPressAction
    }

    fun flushAll() {
        if (pendingCommit != null) {
            cancelPendingLongPress?.invoke()
            val action = pendingCommit
            pendingCommit = null
            cancelPendingLongPress = null
            activePointerId = -1L
            action?.invoke()
        }
    }

    fun clearIfCurrent(pointerId: Long) {
        if (activePointerId == pointerId) {
            pendingCommit = null
            cancelPendingLongPress = null
            activePointerId = -1L
        }
    }
}

@Composable
private fun FloatingKeyBubble(
    label: String,
    secondaryLabel: String?,
    isLongPressed: Boolean,
    theme: SboardTheme,
    bubbleHeight: androidx.compose.ui.unit.Dp,
    fontSize: androidx.compose.ui.unit.TextUnit,
    modifier: Modifier = Modifier
) {
    val bubbleShape = RoundedCornerShape(10.dp)
    // Latar gelembung dibuat nyaris pekat: tema kaca transparan (Salju)
    // tidak boleh membuat huruf pratinjau tenggelam di latar pribadi.
    val bubbleBg = Color(theme.keyBackgroundColor).let {
        it.copy(alpha = maxOf(it.alpha, 0.94f))
    }
    val textColor = Color(theme.keyTextColor)
    val accentColor = Color(theme.accentColor)

    val bubbleScale by animateFloatAsState(
        targetValue = if (isLongPressed) 1.15f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "bubbleScale"
    )

    val borderColor by animateColorAsState(
        targetValue = if (isLongPressed) accentColor else accentColor.copy(alpha = 0.35f),
        label = "borderColor"
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = bubbleScale
                scaleY = bubbleScale
            }
            .size(width = 58.dp, height = bubbleHeight)
            .shadow(if (isLongPressed) 10.dp else 6.dp, shape = bubbleShape)
            .clip(bubbleShape)
            .background(bubbleBg)
            .border(if (isLongPressed) 2.dp else 1.dp, borderColor, bubbleShape),
        contentAlignment = Alignment.Center
    ) {
        if (isLongPressed && !secondaryLabel.isNullOrEmpty()) {
            // Emphasize the secondary symbol when long-pressed
            Text(
                text = secondaryLabel,
                fontSize = fontSize * 1.12f,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
            Text(
                text = label,
                fontSize = 11.sp,
                color = textColor.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 2.dp, start = 4.dp)
            )
        } else {
            if (!secondaryLabel.isNullOrEmpty()) {
                Text(
                    text = secondaryLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor.copy(alpha = 0.8f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 2.dp, end = 4.dp)
                )
            }
            Text(
                text = label,
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
    }
}

/**
 * Bentuk tombol dari data tema: "clipped" memotong sudut kanan-atas dan
 * kiri-bawah miring (gaya mecha), selain itu rounded seperti semula.
 */
internal fun themeKeyShape(theme: SboardTheme, clipPx: Float): Shape {
    when (theme.keyShape) {
        "pill" -> return RoundedCornerShape(50)
        "sharp" -> return RoundedCornerShape(0.dp)
    }
    if (theme.keyShape != "clipped" || clipPx <= 0f) {
        return RoundedCornerShape(theme.keyCornerRadiusDp.dp)
    }
    return GenericShape { size, _ ->
        val c = clipPx.coerceAtMost(minOf(size.width, size.height) / 2f)
        moveTo(c, 0f)
        lineTo(size.width, 0f)
        lineTo(size.width, size.height - c)
        lineTo(size.width - c, size.height)
        lineTo(0f, size.height)
        lineTo(0f, c)
        close()
    }
}

/** Gradasi vertikal dari data tema; null bila tema tidak mendefinisikannya (0). */
internal fun gradientBrush(
    topColor: Long,
    bottomColor: Long,
    alphaMultiplier: Float = 1f
): Brush? {
    if (topColor == 0L || bottomColor == 0L) return null
    return Brush.verticalGradient(
        listOf(topColor, bottomColor).map { color ->
            Color(color).copy(alpha = Color(color).alpha * alphaMultiplier)
        }
    )
}

/**
 * Nama aset tema (data serializable) -> resource drawable bawaan.
 * Nama tak dikenal = null, tombol jatuh ke teks biasa. Fondasi import/export:
 * tema hasil impor nanti membawa nama asetnya sendiri tanpa ubah jalur render.
 */
internal fun themeAssetRes(assetName: String): Int? = BuiltInThemeAssets.resId(assetName)

/**
 * Gambar aset tema: bitmap hasil import yang sudah di-decode sekali dan
 * di-cache, atau drawable bawaan APK untuk rujukan hybrid.
 */
@Composable
internal fun ThemeAssetImage(bitmap: ImageBitmap?, resId: Int?, modifier: Modifier = Modifier) {
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    } else if (resId != null) {
        Image(
            painter = painterResource(id = resId),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}
