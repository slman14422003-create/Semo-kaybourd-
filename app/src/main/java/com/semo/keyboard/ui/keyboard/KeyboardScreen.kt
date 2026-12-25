package com.semo.keyboard.ui.keyboard

import android.os.Build
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.Crossfade
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import com.semo.keyboard.ui.anim.LocalAnimScale
import com.semo.keyboard.ui.anim.scaledSpring
import com.semo.keyboard.ui.anim.scaledTween
import com.semo.keyboard.ui.anim.IosEaseOut
import com.semo.keyboard.ui.anim.IosPush
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberUpdatedState
import com.semo.keyboard.domain.model.BlurHighlight
import com.semo.keyboard.domain.model.BlurSource
import com.semo.keyboard.util.FrostImage
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import kotlin.math.roundToInt
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.semo.keyboard.R
import com.semo.keyboard.data.ClipLimits
import com.semo.keyboard.domain.model.ClipNotice
import com.semo.keyboard.domain.model.isClipFile
import com.semo.keyboard.domain.model.clipFileSize
import com.semo.keyboard.domain.logic.AutoFit
import com.semo.keyboard.domain.logic.KeyboardLayoutProvider
import com.semo.keyboard.domain.model.BackspaceSpeed
import com.semo.keyboard.domain.model.HoldDelay
import com.semo.keyboard.domain.model.SpaceBarAction
import com.semo.keyboard.domain.model.KeyAction
import com.semo.keyboard.domain.model.clipDisplayText
import com.semo.keyboard.domain.model.clipLongLength
import com.semo.keyboard.domain.model.isClipLong
import com.semo.keyboard.domain.model.isClipImage
import com.semo.keyboard.domain.model.ToolbarItem
import com.semo.keyboard.domain.model.KeyDefinition
import com.semo.keyboard.domain.model.KeyboardPage
import com.semo.keyboard.domain.model.KeyboardUiState
import com.semo.keyboard.domain.model.OneHandMode
import com.semo.keyboard.domain.model.ThemeMode
import com.semo.keyboard.ui.theme.KeyMetrics
import com.semo.keyboard.ui.theme.SemoKeyboardColors
import com.semo.keyboard.ui.theme.keyMetrics
import com.semo.keyboard.ui.theme.LocalKeyboardScale
import com.semo.keyboard.ui.theme.semoColors
import com.semo.keyboard.ui.theme.FrostSpec
import com.semo.keyboard.ui.theme.LocalFrost
import com.semo.keyboard.ui.theme.drawFrostKey
import com.semo.keyboard.ui.theme.drawLiquidKey
import com.semo.keyboard.ui.theme.liquidPress
import com.semo.keyboard.ui.theme.withLiquidGlass
import com.semo.keyboard.ui.theme.frostPanel
import com.semo.keyboard.ui.theme.withOpacity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

internal fun tr(arabic: Boolean, ar: String, en: String): String = if (arabic) ar else en

@Composable
internal fun Modifier.iosEnter(key: Any, skip: Boolean): Modifier {
    val animScale = LocalAnimScale.current
    val holder = remember { arrayOf(key) }
    val progress = remember(key) {
        val changed = holder[0] != key
        holder[0] = key
        Animatable(if (changed && animScale > 0.001f) 0f else 1f)
    }
    LaunchedEffect(key) {
        if (progress.value < 1f) progress.animateTo(1f, scaledSpring(animScale, stiffness = 650f))
    }
    return if (skip) this else this.graphicsLayer {
        val p = progress.value
        alpha = 0.2f + 0.8f * p
        translationY = (1f - p) * 22.dp.toPx()
        val sc = 0.97f + 0.03f * p
        scaleX = sc
        scaleY = sc
    }
}

internal data class TouchTuning(
    val holdMs: Long = HoldDelay.MEDIUM.millis,
    val backspace: BackspaceSpeed = BackspaceSpeed.NORMAL,
    val spaceAction: SpaceBarAction = SpaceBarAction.CURSOR
)

internal val LocalTouchTuning = staticCompositionLocalOf { TouchTuning() }

internal data class BottomPos(
    val enabled: Boolean = false,
    val globeDx: Float = 0f,
    val globeDy: Float = 0f,
    val hideDx: Float = 0f,
    val hideDy: Float = 0f
)

internal val LocalBottomPos = staticCompositionLocalOf { BottomPos() }
internal val LocalKeyHeight = staticCompositionLocalOf { 40.dp }
internal val LocalEdgeCenter = staticCompositionLocalOf { 62.dp }
internal val LocalSidePadding = staticCompositionLocalOf { 3.dp }

private fun isUtilityRow(row: List<KeyDefinition>): Boolean =
    row.isNotEmpty() && row.all { it.plain || it.isSpacer }

@Composable
fun KeyboardScreen(
    viewModel: KeyboardViewModel,
    onChrome: (Int, Boolean) -> Unit = { _, _ -> },
    onBlur: (Int) -> Unit = {}
) {
    val rawState by viewModel.uiState.collectAsState()
    val systemBlur = com.semo.keyboard.util.BlurSupport.enabled
    val state = remember(rawState, systemBlur) { rawState.withLiquidGlass(systemBlur) }
    val overlayMode by viewModel.overlayMode.collectAsState()
    val alternatesOpen by viewModel.alternatesOpen.collectAsState()
    var settingsWaitExpired by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(180)
        settingsWaitExpired = true
    }
    if (!state.ready && !settingsWaitExpired) {
        Spacer(Modifier.fillMaxWidth().height(1.dp))
        return
    }
    val isDark = when (state.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val appCtx = LocalContext.current.applicationContext
    val useImage = state.blurSource == BlurSource.IMAGE && state.blurImageStamp != 0L
    val frostImage by produceState<androidx.compose.ui.graphics.ImageBitmap?>(
        initialValue = null, useImage, state.blurImageStamp, state.blurImageRadius, state.blurImageSaturation
    ) {
        value = if (useImage) {
            withContext(Dispatchers.Default) {
                FrostImage.render(appCtx, state.blurImageStamp, state.blurImageRadius, state.blurImageSaturation)
            }
        } else null
    }
    val imageReady = useImage && frostImage != null

    val glassActive = state.blurEnabled || useImage || state.glassOpacity < 0.999f || state.panelOpacity < 0.999f
    val colors = remember(state.style, isDark, state.keyboardTheme, state.glassOpacity, state.panelOpacity) {
        semoColors(state.style, isDark, state.keyboardTheme).withOpacity(state.glassOpacity, state.panelOpacity)
    }
    val highlightColor = when (state.blurHighlight) {
        BlurHighlight.WHITE -> Color.White
        BlurHighlight.ACCENT -> colors.keyAccent
        BlurHighlight.AUTO -> if (isDark) Color.White else Color(0xFF5B6B85)
    }
    val frost = remember(
        glassActive, state.blurKeys, state.blurBorder, state.blurSheen, highlightColor,
        state.blurEdgeWidth, frostImage, state.blurImageDim, state.keyboardTheme
    ) {
        FrostSpec(
            glassActive, state.blurKeys, state.blurBorder, state.blurSheen, highlightColor,
            state.blurEdgeWidth, if (imageReady) frostImage else null, state.blurImageDim,
            state.keyboardTheme == com.semo.keyboard.domain.model.KeyboardTheme.LIQUID
        )
    }
    val currentOnBlur by rememberUpdatedState(onBlur)
    LaunchedEffect(state.blurEnabled, imageReady, state.blurRadius) {
        currentOnBlur(if (state.blurEnabled && !imageReady) state.blurRadius else 0)
    }
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp
    val screenHeightDp = configuration.screenHeightDp
    val metrics = remember(state.style, state.keyboardTheme, state.size, state.keySpacing, state.keyboardScale, screenWidthDp, screenHeightDp, state.oneHand, state.numberRow, state.autoFit) {

        val fullWidth = if (state.oneHand != OneHandMode.OFF) screenWidthDp * 0.84f else screenWidthDp.toFloat()
        val width = minOf(fullWidth, AutoFit.contentMaxWidth(screenWidthDp, screenHeightDp))
        val landscapeNow = screenWidthDp > screenHeightDp
        val base = keyMetrics(state.style, state.size, width, state.keySpacing, state.keyboardScale, state.keyboardTheme).let {
            if (landscapeNow) it.copy(
                rowSpacing = (it.rowSpacing.value * 0.5f).coerceAtLeast(4f).dp,
                stripHeight = 40.dp,
                utilHeight = 38.dp
            ) else it
        }
        if (state.autoFit) {
            val rowsCount = if (state.numberRow) 5f else 4f
            val keyH = AutoFit.keyHeight(
                screenWidthDp, screenHeightDp, base.keyHeight.value, base.rowSpacing.value,
                base.stripHeight.value, base.utilHeight.value, rowsCount
            )
            base.copy(keyHeight = keyH.dp)
        } else if (screenWidthDp > screenHeightDp) {

            val rowsCount = if (state.numberRow) 5f else 4f
            val budget = screenHeightDp * 0.62f - base.stripHeight.value - base.utilHeight.value
            val keyH = (budget / rowsCount - base.rowSpacing.value).coerceIn(30f, base.keyHeight.value)
            base.copy(keyHeight = keyH.dp)
        } else base
    }
    val rows = remember(
        state.page, state.shiftState, state.language, state.numberRow, state.enterKind,
        state.englishLayout, state.arabicLayout, state.layoutVariants, state.style, state.arabicDigits, state.fieldKind,
        state.hideButtonMode, state.numKeyTarget, state.navButtons
    ) { KeyboardLayoutProvider.rows(state) }

    val edgeToEdgeIme = Build.VERSION.SDK_INT >= 35
    val density = LocalDensity.current
    val context = LocalContext.current
    val navInset = if (edgeToEdgeIme) with(density) { WindowInsets.navigationBars.getBottom(density).coerceAtLeast(0).toDp() } else 0.dp
    val tappableBottom = runCatching { WindowInsets.tappableElement.getBottom(density) }.getOrDefault(0)
    val insetNavButtons = tappableBottom > 0 || (edgeToEdgeIme && navInset >= 40.dp)
    LaunchedEffect(insetNavButtons) { viewModel.setNavInset(insetNavButtons) }
    val navButtons = state.navButtons
    val cornerDp = remember(configuration.screenWidthDp, configuration.screenHeightDp, configuration.orientation, density.density) {
        AutoFit.cornerRadiusDp(context, density.density)
    }

    val utilHeight = if (edgeToEdgeIme) maxOf(navInset, if (screenWidthDp > screenHeightDp) 38.dp else 48.dp) else metrics.utilHeight

    val navCenter = utilHeight / 2

    val manual = state.manualBottomPos
    val autoPos = state.autoFit && !manual
    val raise = if (manual) 0.dp else if (autoPos) AutoFit.bottomRaise(cornerDp, navButtons).dp else state.bottomRaiseDp.dp
    val manualExtra = if (manual) maxOf(state.globeDy, state.hideDy).dp else 0.dp
    val utilRowHeight = if (navButtons) 0.dp else utilHeight + raise + manualExtra
    val globeMax = (utilRowHeight - 24.dp).coerceAtLeast(24.dp)
    val globeCenter = (navCenter + raise + (if (manual || autoPos) 0f else state.globeOffsetDp).dp).coerceAtLeast(24.dp).coerceAtMost(globeMax)

    val bottomReserve = if (edgeToEdgeIme && !navButtons) utilHeight else 0.dp

    val warmDensity = LocalDensity.current.density
    LaunchedEffect(warmDensity) {

        delay(2_500)
        withContext(Dispatchers.Default) {
            EmojiBitmapCache.configure(warmDensity)
            EmojiBitmapCache.prefetch(supportedEmojiCache.take(2).flatMap { it.emojis }.distinct())
        }
    }
    val rowHeights = remember(rows, metrics, utilRowHeight) {
        rows.map { if (isUtilityRow(it)) utilRowHeight else metrics.rowHeight }
    }

    val currentOnChrome by rememberUpdatedState(onChrome)
    LaunchedEffect(colors.panel, isDark) { currentOnChrome(colors.panel.toArgb(), isDark) }

    val extraBottom = if (edgeToEdgeIme) {
        if (navButtons) navInset else (navInset - utilHeight).coerceAtLeast(0.dp)
    } else 8.dp

    val panelHeight = metrics.rowHeight * 4 + utilRowHeight
    val sideHeight = metrics.stripHeight + panelHeight
    val oneHanded = state.oneHand != OneHandMode.OFF

    var trackpad by remember { mutableStateOf(false) }

    val trail = remember { mutableStateListOf<Offset>() }
    val swipeEnabled = state.swipeTyping && state.page == KeyboardPage.LETTERS &&
        !alternatesOpen && !trackpad

    val animScale = state.animationSpeed.multiplier

    val showTick by viewModel.showTick.collectAsState()
    val showSlide = remember(showTick, animScale) { Animatable(if (animScale > 0.001f) 0f else 1f) }
    LaunchedEffect(showSlide) {
        if (animScale > 0.001f) {
            showSlide.animateTo(1f, scaledTween(animScale, 250, easing = IosPush))
        }
    }
    val pageAlpha = remember { Animatable(1f) }

    val langShift = remember { Animatable(0f) }
    var lastLanguage by remember { mutableStateOf(state.language) }
    LaunchedEffect(state.language) {
        if (state.language != lastLanguage) {
            lastLanguage = state.language
            if (animScale <= 0.001f) {
                langShift.snapTo(0f)
                pageAlpha.snapTo(1f)
            } else {
                val dir = if (state.language.rtl) 1f else -1f
                coroutineScope {
                    launch {
                        langShift.snapTo(30f * dir)
                        langShift.animateTo(0f, scaledSpring(animScale, dampingRatio = 0.92f, stiffness = 380f))
                    }
                    launch {
                        pageAlpha.snapTo(0.1f)
                        pageAlpha.animateTo(1f, scaledTween(animScale, 300, easing = IosEaseOut))
                    }
                }
            }
        }
    }

    val pageHolder = remember { arrayOf(state.page) }
    val rowsProgress = remember(state.page) {
        val changed = pageHolder[0] != state.page
        pageHolder[0] = state.page
        Animatable(if (changed && animScale > 0.001f) 0f else 1f)
    }
    LaunchedEffect(state.page) {
        if (rowsProgress.value < 1f) {
            rowsProgress.animateTo(1f, scaledSpring(animScale, stiffness = 900f))
        }
    }
    val previewHost = remember { KeyPreviewHost() }
    val previewContainer = remember { KeyCoordsHolder() }

    val tuning = remember(state.holdDelay, state.backspaceSpeed, state.spaceBarAction) {
        TouchTuning(state.holdDelay.millis, state.backspaceSpeed, state.spaceBarAction)
    }

    val contentMaxDp = if (oneHanded) 10000.dp else AutoFit.contentMaxWidth(screenWidthDp, screenHeightDp).dp
    val edgeCenterDp = remember(cornerDp, navButtons, screenWidthDp, screenHeightDp) {
        AutoFit.edgeButtonCenter(cornerDp, navButtons, screenWidthDp, screenHeightDp)
    }
    val bottomPos = remember(state.manualBottomPos, state.autoFit, state.globeDx, state.globeDy, state.hideDx, state.hideDy) {
        if (state.autoFit && !state.manualBottomPos) BottomPos(true, 0f, 0f, 0f, 0f)
        else BottomPos(state.manualBottomPos, state.globeDx, state.globeDy, state.hideDx, state.hideDy)
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalTouchTuning provides tuning,
        LocalBottomPos provides bottomPos,
        LocalEdgeCenter provides edgeCenterDp.dp,
        LocalKeyHeight provides metrics.keyHeight,
        LocalSidePadding provides metrics.sidePadding,
        LocalKeyboardScale provides state.keyboardScale,
        LocalAnimScale provides animScale,
        LocalFrost provides frost
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    val p = showSlide.value
                    if (p < 1f) translationY = size.height * (1f - p)
                }
                .clip(com.semo.keyboard.ui.theme.SemoShapes.panel)
                .frostPanel(colors.panel, frost)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = extraBottom)
            ) {
                if (state.oneHand == OneHandMode.RIGHT) {
                    OneHandSide(state, colors, sideHeight, viewModel)
                }

                Column(
                    modifier = Modifier
                        .weight(if (oneHanded) 0.84f else 1f)
                        .padding(horizontal = metrics.sidePadding)
                ) {
                    if (state.page != KeyboardPage.CLIPBOARD && state.page != KeyboardPage.CALC) {
                        AnimatedContent(
                            targetState = overlayMode,
                            modifier = Modifier.clipToBounds(),
                            transitionSpec = {
                                (fadeIn(scaledTween(animScale, 220, delayMillis = 40, easing = IosEaseOut)) +
                                    androidx.compose.animation.slideInVertically(scaledTween(animScale, 300, easing = IosPush)) { it / 3 }) togetherWith
                                    (fadeOut(scaledTween(animScale, 100)) +
                                        androidx.compose.animation.slideOutVertically(scaledTween(animScale, 220, easing = IosPush)) { -it / 3 }) using
                                    null
                            },
                            label = "strip"
                        ) { mode ->
                            when (mode) {
                                1 -> ClipEditBar(state, colors, metrics.stripHeight, viewModel)
                                2 -> TranslateBar(state, colors, metrics.stripHeight, viewModel)
                                3 -> VoiceBar(state, colors, metrics.stripHeight, viewModel)
                                4 -> EmojiSearchBar(state, colors, metrics.stripHeight, viewModel)
                                5 -> ClipSearchBar(state, colors, metrics.stripHeight, viewModel)
                                else -> TopStrip(state, colors, metrics, viewModel)
                            }
                        }
                    }

                    val shownPage = if (state.page == KeyboardPage.EMOJI || state.page == KeyboardPage.CLIPBOARD ||
                        state.page == KeyboardPage.EDIT || state.page == KeyboardPage.CALC || state.page == KeyboardPage.TRANSLATE) state.page else KeyboardPage.LETTERS
                    Box(modifier = Modifier.fillMaxWidth().then(Modifier.iosEnter(shownPage, shownPage == KeyboardPage.LETTERS))) {
                    when (shownPage) {
                        KeyboardPage.EMOJI -> EmojiPanel(state, colors, panelHeight - bottomReserve, viewModel)
                        KeyboardPage.CLIPBOARD -> ClipboardPanel(
                            state, colors,
                            (panelHeight + metrics.stripHeight + 96.dp).coerceAtMost((screenHeightDp * 0.6f).dp),
                            bottomReserve, viewModel
                        )
                        KeyboardPage.EDIT -> EditPanel(state, colors, panelHeight - bottomReserve, viewModel)
                        KeyboardPage.TRANSLATE -> TranslatePanel(state, colors, panelHeight - bottomReserve, viewModel)
                        KeyboardPage.CALC -> CalcPanel(
                            state, colors,

                            panelHeight + metrics.stripHeight - bottomReserve,
                            metrics.keyShape, metrics.keyRadius,
                            metrics.keySpacing.coerceIn(3.dp, 6.dp), 4.dp,
                            viewModel
                        )
                        else -> Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = pageAlpha.value
                                    translationX = langShift.value * this.density
                                }
                                .swipeTyping(swipeEnabled, rows, rowHeights, trail, state.holdDelay.millis, contentMaxDp) { path ->
                                    viewModel.onSwipeWord(path)
                                }
                                .onPlaced { previewContainer.coords = it }
                        ) {
                            androidx.compose.runtime.key(state.page) {
                            Column(
                                modifier = Modifier.graphicsLayer {
                                    val p = rowsProgress.value
                                    alpha = 0.25f + 0.75f * p
                                    translationY = (1f - p) * 14.dp.toPx()
                                }
                            ) {
                                rows.forEachIndexed { index, row ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.TopCenter
                                    ) {
                                        Box(
                                            modifier = if (isUtilityRow(row)) Modifier.fillMaxWidth()
                                            else Modifier.widthIn(max = contentMaxDp).fillMaxWidth()
                                        ) {
                                            KeyRow(
                                                row = row,
                                                colors = colors,
                                                metrics = metrics,
                                                rowHeight = rowHeights[index],
                                                showPreview = state.keyPreview,
                                                hideLabels = trackpad,
                                                isTopRow = index == 0,
                                                plainCenterFromBottom = globeCenter,
                                                viewModel = viewModel,
                                                previewHost = previewHost,
                                                onTrackpad = { active ->
                                                    trackpad = active
                                                    if (active) viewModel.onTrackpadStart()
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            }
                            SwipeTrail(trail, colors.keyAccent)
                            SharedKeyPreview(previewHost, previewContainer, colors, metrics, state.keyPreview && !trackpad)
                        }
                    }
                    }
                    if (bottomReserve > 0.dp &&
                        (state.page == KeyboardPage.EMOJI || state.page == KeyboardPage.EDIT || state.page == KeyboardPage.CALC || state.page == KeyboardPage.TRANSLATE)
                    ) {
                        Spacer(Modifier.height(bottomReserve))
                    }
                }

                if (state.oneHand == OneHandMode.LEFT) {
                    OneHandSide(state, colors, sideHeight, viewModel)
                }
            }
        }
    }
}

@Composable
private fun BoxScope.SwipeTrail(points: SnapshotStateList<Offset>, color: Color) {
    Canvas(modifier = Modifier.matchParentSize()) {
        if (points.size < 2) return@Canvas
        val path = Path().apply {
            moveTo(points[0].x, points[0].y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }
        drawPath(
            path = path,
            color = color.copy(alpha = 0.85f),
            style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

private fun Modifier.swipeTyping(
    enabled: Boolean,
    rows: List<List<KeyDefinition>>,
    rowHeights: List<Dp>,
    trail: SnapshotStateList<Offset>,
    holdMs: Long,
    contentMax: Dp,
    onWord: (List<String>) -> Unit
): Modifier {
    if (!enabled) return this
    return pointerInput(rows, rowHeights, holdMs, contentMax) {
        val contentW = minOf(size.width.toFloat(), contentMax.toPx())
        val originX = (size.width - contentW) / 2f
        val holdLimit = if (holdMs > 0L) holdMs else viewConfiguration.longPressTimeoutMillis

        val altLetters = rows.flatten()
            .filter { it.longPressChars.isNotEmpty() }
            .mapNotNull { (it.action as? KeyAction.Character)?.char }
            .toSet()
        val heightsPx = rowHeights.map { it.toPx() }
        val minStep = 3.dp.toPx()
        val startDistance = 18.dp.toPx()

        fun letterAt(pos: Offset): String? {
            if (pos.x < originX || pos.x >= originX + contentW) return null
            var top = 0f
            for (i in rows.indices) {
                val bottom = top + heightsPx[i]
                if (pos.y < top) return null
                if (pos.y < bottom) {
                    val row = rows[i]
                    val total = row.sumOf { it.weight.toDouble() }.toFloat()
                    if (total <= 0f) return null
                    var left = 0f
                    for (key in row) {
                        val right = left + contentW * (key.weight / total)
                        if (pos.x - originX < right) {
                            val action = key.action
                            return if (!key.isSpacer && action is KeyAction.Character &&
                                action.char.length == 1 && action.char[0].isLetter()
                            ) action.char else null
                        }
                        left = right
                    }
                    return null
                }
                top = bottom
            }
            return null
        }

        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val first = letterAt(down.position) ?: return@awaitEachGesture
            val holdable = first in altLetters
            val letters = ArrayList<String>()
            letters.add(first)
            var swiping = false
            var lastPoint = down.position
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (change.changedToUpIgnoreConsumed()) {
                        if (swiping) {
                            change.consume()
                            onWord(letters.toList())
                        }
                        break
                    }

                    if (!swiping && event.changes.size > 1) break

                    if (!swiping && holdable && change.uptimeMillis - down.uptimeMillis >= holdLimit) break

                    val pos = change.position
                    val letter = letterAt(pos)
                    if (letter != null && letter != letters.last()) letters.add(letter)
                    if (!swiping && letters.size >= 3 && (pos - down.position).getDistance() > startDistance) {
                        swiping = true
                        trail.clear()
                        trail.add(down.position)
                        lastPoint = down.position
                    }
                    if (swiping) {
                        if ((pos - lastPoint).getDistance() >= minStep) {
                            trail.add(pos)
                            lastPoint = pos
                        }
                        change.consume()
                    }
                }
            } finally {
                trail.clear()
            }
        }
    }
}

@Composable
private fun RowScope.OneHandSide(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    height: Dp,
    viewModel: KeyboardViewModel
) {
    val expandAngle = if (state.oneHand == OneHandMode.RIGHT) 180f else 0f
    Box(
        modifier = Modifier
            .weight(0.16f)
            .height(height),
        contentAlignment = Alignment.Center
    ) {

        Box(
            modifier = Modifier
                .size(width = 44.dp, height = 64.dp)
                .background(colors.key, com.semo.keyboard.ui.theme.SemoShapes.card)
                .clickable { viewModel.setOneHand(OneHandMode.OFF) },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tool_chevron),
                contentDescription = tr(state.language.rtl, "توسيع", "Expand"),
                tint = colors.text,
                modifier = Modifier
                    .size(22.dp)
                    .rotate(expandAngle)
            )
        }
    }
}

@Composable
private fun ToolbarButton(
    item: ToolbarItem,
    index: Int,
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    viewModel: KeyboardViewModel
) {
    val d = index * 16
    when (item) {
        ToolbarItem.EMOJI -> StripIconButton(R.drawable.ic_ios_emoji, colors, popDelay = d, description = stringResource(R.string.cd_emoji), active = state.page == KeyboardPage.EMOJI) { viewModel.openPage(KeyboardPage.EMOJI) }
        ToolbarItem.CLIPBOARD -> StripIconButton(R.drawable.ic_tool_clipboard, colors, popDelay = d, description = stringResource(R.string.cd_clipboard), active = state.page == KeyboardPage.CLIPBOARD) { viewModel.openPage(KeyboardPage.CLIPBOARD) }
        ToolbarItem.NUMPAD -> StripIconButton(R.drawable.ic_tool_numpad, colors, popDelay = d, description = stringResource(R.string.cd_numpad), active = state.page == KeyboardPage.NUMPAD) { viewModel.openPage(KeyboardPage.NUMPAD) }
        ToolbarItem.CALC -> StripIconButton(R.drawable.ic_tool_calc, colors, popDelay = d, description = stringResource(R.string.cd_calc), active = state.page == KeyboardPage.CALC) { viewModel.openPage(KeyboardPage.CALC) }
        ToolbarItem.CURSOR -> StripIconButton(R.drawable.ic_tool_cursor, colors, popDelay = d, description = stringResource(R.string.cd_cursor), active = state.page == KeyboardPage.EDIT) { viewModel.openPage(KeyboardPage.EDIT) }
        ToolbarItem.ONEHAND -> StripIconButton(R.drawable.ic_tool_onehand, colors, popDelay = d, description = stringResource(R.string.cd_onehand)) { viewModel.cycleOneHand() }
        ToolbarItem.SETTINGS -> StripIconButton(R.drawable.ic_tool_settings, colors, popDelay = d, description = stringResource(R.string.cd_settings)) { viewModel.openSettings() }
        ToolbarItem.TRANSLATE -> StripIconButton(R.drawable.ic_tool_translate, colors, popDelay = d, description = stringResource(R.string.cd_translate)) { viewModel.openTranslate() }
        ToolbarItem.VOICE -> StripIconButton(R.drawable.ic_ios_mic, colors, popDelay = d, description = stringResource(R.string.cd_voice)) { viewModel.openVoice() }
    }
}

@Composable
private fun TopStrip(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    metrics: KeyMetrics,
    viewModel: KeyboardViewModel
) {
    val animScale = LocalAnimScale.current
    val strip by viewModel.stripUi.collectAsState()
    var moreOpen by remember(strip.toolbarOpen) { mutableStateOf(false) }
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val fullWidth = maxWidth
        val slots = ((fullWidth - 4.dp - 46.dp) / 46.dp).toInt().coerceAtLeast(1)
        val enabled = state.toolbarItems
        val disabled = remember(enabled) { ToolbarItem.entries.filter { it !in enabled } }
        val needMore = enabled.size > slots || disabled.isNotEmpty()
        val visible = if (needMore) enabled.take((slots - 1).coerceAtLeast(0)) else enabled
        val remaining = if (needMore) enabled.drop(visible.size) + disabled else emptyList()
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(metrics.stripHeight)
                    .padding(horizontal = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StripIconButton(
                    iconRes = R.drawable.ic_tool_chevron,
                    description = stringResource(R.string.cd_toggle_toolbar),
                    colors = colors,
                    rotate = if (strip.toolbarOpen) 180f else 0f,
                    filled = false,
                    onClick = { viewModel.toggleToolbar() }
                )
                AnimatedContent(
                    targetState = strip.toolbarOpen,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    transitionSpec = {
                        (fadeIn(scaledTween(animScale, 280, delayMillis = 60, easing = IosEaseOut)) + androidx.compose.animation.scaleIn(scaledSpring(animScale, 0.92f, 300f), initialScale = 0.96f)) togetherWith fadeOut(scaledTween(animScale, 140, easing = IosEaseOut)) using
                            SizeTransform(clip = false) { _, _ -> snap() }
                    },
                    label = "stripContent"
                ) { open ->
                    if (open) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            visible.forEachIndexed { index, item ->
                                ToolbarButton(item, index, state, colors, viewModel)
                            }
                            if (needMore) {
                                StripIconButton(
                                    iconRes = R.drawable.ic_tool_chevron,
                                    description = stringResource(R.string.cd_more_tools),
                                    colors = colors,
                                    rotate = if (moreOpen) 270f else 90f,
                                    popDelay = visible.size * 16,
                                    active = moreOpen
                                ) { moreOpen = !moreOpen }
                            }
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                            SuggestionsRow(state, colors, viewModel)
                        }
                    }
                }
            }
            androidx.compose.animation.AnimatedVisibility(
                visible = strip.toolbarOpen && moreOpen && remaining.isNotEmpty(),
                enter = androidx.compose.animation.expandVertically(
                    animationSpec = scaledTween(animScale, 320, easing = IosPush),
                    expandFrom = Alignment.Top
                ) + fadeIn(scaledTween(animScale, 260, delayMillis = 70, easing = IosEaseOut)),
                exit = fadeOut(scaledTween(animScale, 110, easing = IosEaseOut)) + androidx.compose.animation.shrinkVertically(
                    animationSpec = scaledTween(animScale, 260, delayMillis = 40, easing = IosPush),
                    shrinkTowards = Alignment.Top
                )
            ) {
                val fits = 46.dp * remaining.size <= fullWidth - 4.dp
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(metrics.stripHeight)
                        .padding(horizontal = 2.dp)
                        .then(if (fits) Modifier else Modifier.horizontalScroll(rememberScrollState())),
                    horizontalArrangement = if (fits) Arrangement.SpaceEvenly else Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    remaining.forEachIndexed { index, item ->
                        ToolbarButton(item, index, state, colors, viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun StripIconButton(
    iconRes: Int,
    colors: SemoKeyboardColors,
    rotate: Float = 0f,
    filled: Boolean = true,
    popDelay: Int = -1,
    active: Boolean = false,
    description: String? = null,
    onClick: () -> Unit
) {
    val animScale = LocalAnimScale.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 0.92f else 1f, scaledSpring(animScale, dampingRatio = 0.78f, stiffness = 900f), label = "stripPress")
    val on by animateFloatAsState(if (active) 1f else 0f, scaledTween(animScale, 200), label = "stripActive")
    val rot by animateFloatAsState(rotate, scaledTween(animScale, 320, easing = IosPush), label = "stripRotate")
    val pop = remember { Animatable(if (popDelay >= 0) 0.6f else 1f) }
    LaunchedEffect(popDelay, animScale) {
        if (popDelay >= 0) {
            if (animScale > 0.001f) delay((popDelay * animScale).toLong())
            pop.animateTo(1f, scaledSpring(animScale, dampingRatio = 0.88f, stiffness = 380f))
        }
    }
    val iconTint = if (filled) colors.text else colors.textMuted
    Box(
        modifier = Modifier
            .size(width = 46.dp, height = 40.dp)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 40.dp, height = 32.dp)
                .graphicsLayer {
                    val sc = press * pop.value
                    scaleX = sc
                    scaleY = sc
                    alpha = if (popDelay >= 0) ((pop.value - 0.6f) / 0.4f).coerceIn(0f, 1f) else 1f
                }
                .drawBehind {
                    if (on > 0.01f) {
                        drawRoundRect(
                            color = colors.chip.copy(alpha = colors.chip.alpha * on),
                            cornerRadius = CornerRadius(11.dp.toPx())
                        )
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = description,
                tint = iconTint,
                modifier = Modifier
                    .size(if (filled) 23.dp else 22.dp)
                    .rotate(rot)
            )
        }
    }
}

private data class SuggestionSlot(
    val text: String,
    val bold: Boolean,
    val onClick: () -> Unit,
    val onLongPress: (() -> Unit)? = null
)

private fun shortExpression(expr: String): String =
    if (expr.length > 22) "…" + expr.takeLast(21) else expr

@Composable
private fun keyboardString(rtl: Boolean, id: Int, vararg args: Any): String {
    val base = LocalContext.current
    return remember(rtl, id, args.toList()) {
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(java.util.Locale(if (rtl) "ar" else "en"))
        base.createConfigurationContext(config).getString(id, *args)
    }
}

@Composable
private fun RowScope.SuggestionsRow(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    viewModel: KeyboardViewModel
) {
    val strip by viewModel.stripUi.collectAsState()
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
    ) {
        Crossfade(targetState = strip.removedWord, animationSpec = tween(160), label = "removedSwap") { removed ->
            if (removed != null) {
                RemovedNotice(removed, colors, state.language.rtl, viewModel)
            } else {
                SuggestionSlots(state, colors, viewModel)
            }
        }
    }
}

@Composable
private fun RemovedNotice(
    word: String,
    colors: SemoKeyboardColors,
    rtl: Boolean,
    viewModel: KeyboardViewModel
) {
    val message = keyboardString(rtl, R.string.suggest_removed, word)
    val undo = keyboardString(rtl, R.string.suggest_undo)
    val progress = remember(word) { Animatable(1f) }
    LaunchedEffect(word) {
        progress.snapTo(1f)
        progress.animateTo(0f, tween(4000, easing = LinearEasing))
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_clip_trash),
                contentDescription = null,
                tint = colors.keyAccent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = message,
                color = colors.suggestion,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .height(28.dp)
                    .clip(com.semo.keyboard.ui.theme.SemoShapes.card)
                    .background(colors.keyAccent.copy(alpha = 0.16f))
                    .clickable { viewModel.undoRemoveSuggestion() }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = undo,
                    color = colors.keyAccent,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(progress.value)
                .height(2.dp)
                .background(colors.keyAccent.copy(alpha = 0.55f))
        )
    }
}

@Composable
private fun SuggestionCell(
    slot: SuggestionSlot,
    colors: SemoKeyboardColors,
    longPressLabel: String,
    modifier: Modifier
) {
    val current by rememberUpdatedState(slot)
    var pressed by remember { mutableStateOf(false) }
    val fill by animateColorAsState(
        if (pressed) colors.divider.copy(alpha = 0.55f) else Color.Transparent,
        tween(if (pressed) 0 else 140, easing = IosEaseOut),
        label = "slotFill"
    )
    val size = when {
        slot.text.length > 26 -> 13.sp
        slot.text.length > 20 -> 15.sp
        else -> 17.sp
    }
    Box(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 5.dp)
            .clip(com.semo.keyboard.ui.theme.SemoShapes.small)
            .background(fill)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        try {
                            tryAwaitRelease()
                        } finally {
                            pressed = false
                        }
                    },
                    onTap = { current.onClick() },
                    onLongPress = { current.onLongPress?.invoke() }
                )
            }
            .semantics(mergeDescendants = true) {
                onClick { current.onClick(); true }
                if (current.onLongPress != null) {
                    onLongClick(longPressLabel) { current.onLongPress?.invoke(); true }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = slot.text,
            color = colors.suggestion,
            fontSize = size,
            fontWeight = if (slot.bold) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(textDirection = TextDirection.Content),
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}

@Composable
internal fun clipNoticeText(rtl: Boolean, notice: ClipNotice): String {
    val limit = ClipLimits.fileMb(LocalContext.current)
    return when (notice) {
        ClipNotice.TOO_LARGE -> keyboardString(rtl, R.string.clip_notice_too_large, limit)
        ClipNotice.EXPIRED -> keyboardString(rtl, R.string.clip_notice_expired)
        ClipNotice.STORAGE_FULL -> keyboardString(rtl, R.string.clip_notice_storage_full)
    }
}

internal fun formatClipBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

@Composable
internal fun PasteProgressStrip(
    progress: Float,
    colors: SemoKeyboardColors,
    rtl: Boolean,
    viewModel: KeyboardViewModel,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .height(4.dp)
                .background(colors.divider, com.semo.keyboard.ui.theme.SemoShapes.pill)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(colors.keyAccent, com.semo.keyboard.ui.theme.SemoShapes.pill)
            )
        }
        Text(
            text = keyboardString(rtl, R.string.clip_paste_cancel),
            color = colors.keyAccent,
            fontSize = 14.sp,
            maxLines = 1,
            modifier = Modifier
                .clickable { viewModel.cancelPaste() }
                .padding(start = 10.dp, top = 4.dp, bottom = 4.dp, end = 4.dp)
        )
    }
}

@Composable
private fun SuggestionSlots(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    viewModel: KeyboardViewModel
) {
    val sug by viewModel.suggestionUi.collectAsState()
    val nu by viewModel.noticeUi.collectAsState()
    val progress = nu.pasteProgress
    if (progress != null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            PasteProgressStrip(progress, colors, state.language.rtl, viewModel)
        }
        return
    }
    val notice = nu.clipNotice
    if (notice != null && sug.literal.isEmpty() && sug.mathResult == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { viewModel.dismissClipNotice() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = clipNoticeText(state.language.rtl, notice),
                color = colors.suggestion,
                fontSize = 13.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 10.dp)
            )
        }
        return
    }
    val learned = nu.learnedNotice
    if (learned != null && learned.isNotEmpty() && sug.literal.isEmpty() && sug.mathResult == null) {
        val label = if (learned.size == 1) keyboardString(state.language.rtl, R.string.learned_one, learned[0])
        else keyboardString(state.language.rtl, R.string.learned_many, learned.size)
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = colors.suggestion,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = keyboardString(state.language.rtl, R.string.learned_undo),
                color = colors.keyAccent,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                modifier = Modifier
                    .clickable { viewModel.undoLearned() }
                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp)
            )
        }
        return
    }
    val math = sug.mathResult
    if (math != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable { viewModel.onMathChosen() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "${shortExpression(math.expression)} = ${math.value}",
                color = colors.suggestion,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
        return
    }

    val latestClip = if (sug.literal.isEmpty() && state.clipboardEnabled) nu.freshClip else null
    val pasteClip by viewModel.pasteChipClip.collectAsState()
    val showPasteChip = latestClip == null && sug.literal.isEmpty() && sug.suggestions.isEmpty() &&
        state.clipboardEnabled && pasteClip != null
    val isIos27 = state.keyboardTheme == com.semo.keyboard.domain.model.KeyboardTheme.IOS27
    val longPressLabel = keyboardString(state.language.rtl, R.string.suggest_remove_action)

    fun wordSlot(text: String, bold: Boolean): SuggestionSlot = SuggestionSlot(
        text = text,
        bold = bold,
        onClick = { viewModel.onSuggestionChosen(text) },
        onLongPress = if (text.any { it.isLetter() }) ({ viewModel.removeSuggestion(text) }) else null
    )

    val slots = buildList {
        if (latestClip != null) {
            sug.suggestions.take(2).forEach { word -> add(wordSlot(word, false)) }
        } else if (sug.literal.isNotEmpty()) {
            val literal = sug.literal
            add(
                SuggestionSlot(
                    text = "\u201C$literal\u201D",
                    bold = false,
                    onClick = { viewModel.onSuggestionChosen(literal) },
                    onLongPress = { viewModel.removeSuggestion(literal) }
                )
            )
            sug.suggestions.take(2).forEachIndexed { index, word -> add(wordSlot(word, index == 0)) }
        } else {
            sug.suggestions.take(3).forEach { word -> add(wordSlot(word, false)) }
            if (showPasteChip) {
                add(
                    SuggestionSlot(
                        text = keyboardString(state.language.rtl, R.string.suggest_paste),
                        bold = false,
                        onClick = { viewModel.onFreshClipPaste() }
                    )
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        slots.forEachIndexed { index, slot ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(colors.divider)
                )
            }
            SuggestionCell(
                slot = slot,
                colors = colors,
                longPressLabel = longPressLabel,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        if (latestClip != null) {
            if (slots.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .height(22.dp)
                        .background(colors.divider)
                )
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .then(
                        if (isIos27) Modifier
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .clip(CircleShape)
                            .background(colors.key.copy(alpha = 0.35f))
                        else Modifier
                    )
                    .clickable { viewModel.onFreshClipPaste() }
                    .padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_tool_clipboard),
                    contentDescription = null,
                    tint = colors.keyAccent,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(5.dp))
                Text(
                    text = if (latestClip.isClipImage()) keyboardString(
                        state.language.rtl,
                        if (isIos27 && nu.freshClipFromScreenshot) R.string.suggest_clip_image_ios27 else R.string.suggest_clip_image
                    )
                    else if (latestClip.isClipFile()) latestClip.clipDisplayText() + "  \u00B7  " + formatClipBytes(latestClip.clipFileSize())
                    else latestClip.clipDisplayText().replace('\n', ' ').trim().let { t ->
                        if (latestClip.isClipLong()) {
                            val n = latestClip.clipLongLength()
                            t + "  \u00B7  " + (if (n >= 1000) "${n / 1000}K" else "$n")
                        } else t
                    },
                    color = colors.suggestion,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = TextStyle(textDirection = TextDirection.Content)
                )
            }
        }
        if (slots.isEmpty() && latestClip == null) Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun KeyRow(
    row: List<KeyDefinition>,
    colors: SemoKeyboardColors,
    metrics: KeyMetrics,
    rowHeight: Dp,
    showPreview: Boolean,
    hideLabels: Boolean,
    isTopRow: Boolean,
    plainCenterFromBottom: Dp,
    viewModel: KeyboardViewModel,
    previewHost: KeyPreviewHost,
    onTrackpad: (Boolean) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth()) {
        row.forEach { key ->
            KeyButton(
                def = key,
                colors = colors,
                metrics = metrics,
                rowHeight = rowHeight,
                showPreview = showPreview,
                hideLabels = hideLabels,
                isTopRow = isTopRow,
                plainCenterFromBottom = plainCenterFromBottom,
                onKey = viewModel::onKeyPressed,
                onKeyDown = viewModel::onKeyDown,
                onKeyTap = viewModel::onKeyTapped,
                onLongPress = viewModel::onKeyLongPressed,
                onAlternateChosen = viewModel::onAlternateChosen,
                onAlternatesDismissed = viewModel::dismissAlternates,
                onCursor = viewModel::onCursorMove,
                previewHost = previewHost,
                onTrackpad = onTrackpad
            )
        }
    }
}

@Composable
private fun RowScope.KeyButton(
    def: KeyDefinition,
    colors: SemoKeyboardColors,
    metrics: KeyMetrics,
    rowHeight: Dp,
    showPreview: Boolean,
    hideLabels: Boolean,
    isTopRow: Boolean,
    plainCenterFromBottom: Dp,
    onKey: (KeyAction) -> Unit,
    onKeyDown: (KeyAction) -> Unit,
    onKeyTap: (KeyAction) -> Unit,
    onLongPress: (KeyDefinition) -> Unit,
    onAlternateChosen: (String) -> Unit,
    onAlternatesDismissed: () -> Unit,
    onCursor: (Int, Int) -> Unit,
    previewHost: KeyPreviewHost,
    onTrackpad: (Boolean) -> Unit
) {
    if (def.isSpacer) {
        Spacer(Modifier.weight(def.weight))
        return
    }

    var pressed by remember { mutableStateOf(false) }
    val currentOnKey by rememberUpdatedState(onKey)
    val currentOnDown by rememberUpdatedState(onKeyDown)
    val currentOnTap by rememberUpdatedState(onKeyTap)
    val currentOnLong by rememberUpdatedState(onLongPress)
    val currentOnAlternate by rememberUpdatedState(onAlternateChosen)
    val currentOnAlternatesDismissed by rememberUpdatedState(onAlternatesDismissed)
    val currentOnCursor by rememberUpdatedState(onCursor)
    val currentOnTrackpad by rememberUpdatedState(onTrackpad)
    val hasAlternates = def.longPressChars.isNotEmpty()
    val coordsHolder = remember { KeyCoordsHolder() }
    val previewToken = remember { Any() }
    val currentShowPreview by rememberUpdatedState(showPreview)
    val currentIsTop by rememberUpdatedState(isTopRow)
    var keyBoxWidthPx by remember { mutableStateOf(0) }
    var keyLeftInWindowPx by remember { mutableStateOf(0f) }
    val hostView = androidx.compose.ui.platform.LocalView.current
    var popupOpen by remember { mutableStateOf(false) }
    var popupIndex by remember { mutableStateOf(0) }
    val popupDensity = LocalDensity.current
    val chipWidthDp = 40.dp
    val popupPadDp = 4.dp
    val chipWidthPx = with(popupDensity) { chipWidthDp.toPx() }
    val popupPadPx = with(popupDensity) { popupPadDp.toPx() }

    fun popupLeftPx(): Float {
        val n = def.longPressChars.size.coerceAtLeast(1)
        val popupW = chipWidthPx * n + popupPadPx * 2
        val centered = (keyBoxWidthPx - popupW) / 2f
        val margin = with(popupDensity) { 4.dp.toPx() }
        val maxAbs = (hostView.width - popupW - margin).coerceAtLeast(margin)
        val abs = (keyLeftInWindowPx + centered).coerceIn(margin, maxAbs)
        return abs - keyLeftInWindowPx
    }
    val isBackspace = def.action == KeyAction.Backspace
    val isSpace = def.action == KeyAction.Space
    val isLetterKey = def.action is KeyAction.Character
    val special = isSpecial(def)

    val shiftOn = def.action == KeyAction.Shift && def.isAccent
    val bg = when {

        def.plain -> Color.Transparent
        shiftOn -> colors.shiftActive
        def.isAccent -> colors.keyAccent
        pressed && special -> colors.key

        pressed && !(showPreview && isLetterKey) -> colors.keyPressed
        special -> colors.keySpecial
        else -> colors.key
    }

    val animBg = animateColorAsState(bg, scaledTween(LocalAnimScale.current, if (pressed) 0 else 120, easing = IosEaseOut), label = "keyBg")
    val bgShape = if (def.plain) com.semo.keyboard.ui.theme.SemoShapes.pill else metrics.keyShape
    val textColor = when {
        shiftOn -> colors.onShiftActive
        def.isAccent -> colors.textOnAccent
        else -> colors.text
    }
    val shadowColor = colors.keyShadow
    val frostSpec = LocalFrost.current

    val tuning = LocalTouchTuning.current
    val gestureModifier = if (isSpace && tuning.spaceAction == SpaceBarAction.CURSOR) {
        Modifier.pointerInput(def, tuning) {
            spaceGestures(
                holdMs = tuning.holdMs,
                onPressedChange = {
                    pressed = it
                    if (it) currentOnDown(KeyAction.Space)
                },
                onTap = { currentOnTap(KeyAction.Space) },
                onTrackpad = { currentOnTrackpad(it) },
                onMove = { dx, dy -> currentOnCursor(dx, dy) }
            )
        }
    } else if (isBackspace) {

        Modifier.pointerInput(def, tuning) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    currentOnKey(KeyAction.Backspace)
                    coroutineScope {
                        val repeat = launch {
                            delay(tuning.backspace.firstDelay)
                            var repeats = 0
                            while (true) {
                                currentOnKey(KeyAction.Backspace)
                                repeats++

                                delay(if (repeats < 10) tuning.backspace.slowRepeat else tuning.backspace.fastRepeat)
                            }
                        }
                        tryAwaitRelease()
                        repeat.cancel()
                    }
                    pressed = false
                }
            )
        }
    } else if (hasAlternates) {

        Modifier
            .onSizeChanged { keyBoxWidthPx = it.width }
            .onGloballyPositioned { keyLeftInWindowPx = it.positionInWindow().x }
            .pointerInput(def, tuning) {
                alternatesKeyGestures(
                    holdMs = tuning.holdMs,
                    computeIndex = { x ->
                        val n = def.longPressChars.size
                        if (n <= 1) 0 else {
                            val left = popupLeftPx() + popupPadPx
                            (((x - left) / chipWidthPx).toInt()).coerceIn(0, n - 1)
                        }
                    },
                    onPressedChange = {
                        pressed = it
                        if (it) {
                            currentOnDown(def.action)
                            if (isLetterKey && currentShowPreview) {
                                previewHost.press(previewToken, def.label, currentIsTop, coordsHolder)
                            }
                        } else if (isLetterKey) {
                            previewHost.release(previewToken)
                        }
                    },
                    onTap = { currentOnTap(def.action) },
                    onLongPressStart = {
                        currentOnLong(def)
                        popupOpen = true
                        previewHost.cancel()
                    },
                    onIndexChange = { popupIndex = it },
                    onCommit = { i ->
                        popupOpen = false
                        currentOnAlternate(def.longPressChars[i])
                    },
                    onCancel = {
                        popupOpen = false
                        currentOnAlternatesDismissed()
                    }
                )
            }
    } else {

        val longPress: (() -> Unit)? = when {
            def.longPressAction != null -> ({ currentOnKey(def.longPressAction) })
            isSpace && tuning.spaceAction == SpaceBarAction.SWITCH_LANGUAGE -> ({ currentOnKey(KeyAction.SwitchLanguage) })
            else -> null
        }
        Modifier.pointerInput(def, tuning) {
            keyGestures(
                holdMs = tuning.holdMs,

                onPressedChange = {
                    pressed = it
                    if (it) {
                        currentOnDown(def.action)
                        if (isLetterKey && currentShowPreview) {
                            previewHost.press(previewToken, def.label, currentIsTop, coordsHolder)
                        }
                    } else if (isLetterKey) {
                        previewHost.release(previewToken)
                    }
                },
                onTap = { currentOnTap(def.action) },
                onLongPress = longPress
            )
        }
    }

    val verticalPadding = if (def.plain) 0.dp else metrics.rowSpacing / 2

    val endSide = def.action == KeyAction.HideKeyboard || def.action == KeyAction.Mic
    val bottomPos = LocalBottomPos.current
    val edgeCenter = LocalEdgeCenter.current
    val sidePad = LocalSidePadding.current
    Box(
        modifier = Modifier
            .weight(def.weight)
            .height(rowHeight)
            .zIndex(if (pressed) 1f else 0f)
            .then(gestureModifier)
            .padding(

                start = if (def.plain && !endSide) 0.dp else metrics.keySpacing / 2,
                end = if (def.plain && endSide) 0.dp else metrics.keySpacing / 2,
                top = if (def.plain) 0.dp else verticalPadding,

                bottom = if (def.plain) (plainCenterFromBottom - 24.dp).coerceAtLeast(0.dp) else verticalPadding
            ),
        contentAlignment = if (def.plain) (if (endSide) Alignment.BottomEnd else Alignment.BottomStart) else Alignment.TopStart
    ) {
        Box(
            modifier = (if (def.plain) Modifier
                .wrapContentWidth(if (endSide) Alignment.End else Alignment.Start, unbounded = true)
                .width((edgeCenter - sidePad).coerceAtLeast(24.dp) * 2)
                .height(48.dp)
                .offset(y = (24.dp - plainCenterFromBottom).coerceAtLeast(0.dp)) else Modifier.fillMaxSize())
                .then(
                    if (def.plain && bottomPos.enabled) {
                        Modifier.offset(
                            x = if (endSide) (-bottomPos.hideDx).dp else bottomPos.globeDx.dp,
                            y = (-(if (endSide) bottomPos.hideDy else bottomPos.globeDy)).dp
                        )
                    } else Modifier
                )
                .then(if (isLetterKey) Modifier.onPlaced { coordsHolder.coords = it } else Modifier)
                .then(if (frostSpec.liquid && !def.plain) Modifier.liquidPress(pressed) else Modifier)
                .drawBehind {
                    if (!def.plain) {
                        drawRoundRect(
                            color = shadowColor,
                            topLeft = Offset(0f, 1.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(metrics.keyRadius.toPx())
                        )
                    }
                    drawOutline(bgShape.createOutline(size, layoutDirection, this), animBg.value)
                    if (!def.plain) {
                        drawFrostKey(frostSpec, metrics.keyRadius.toPx())
                        if (frostSpec.liquid && frostSpec.active) drawLiquidKey(metrics.keyRadius.toPx(), colors.text.red > 0.5f, pressed)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            if (!hideLabels) {
                if (def.plain) {
                    CircleKeyVisual(def, colors, pressed)
                } else {
                    KeyContent(def, textColor, iconSize = 23.dp)
                }
            }
        }

        if (popupOpen && hasAlternates) {
            val altPop = remember { Animatable(0.85f) }
            val altScale = LocalAnimScale.current
            LaunchedEffect(Unit) { altPop.animateTo(1f, scaledSpring(altScale, dampingRatio = 0.84f, stiffness = 700f)) }
            val chars = def.longPressChars
            val gapPx = with(popupDensity) { 6.dp.roundToPx() }
            Row(
                modifier = Modifier
                    .layout { measurable, _ ->
                        val placeable = measurable.measure(Constraints())
                        layout(0, 0) {
                            placeable.place(popupLeftPx().toInt(), -(placeable.height + gapPx))
                        }
                    }
                    .graphicsLayer {
                        scaleX = altPop.value
                        scaleY = altPop.value
                        alpha = ((altPop.value - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        transformOrigin = TransformOrigin(0.5f, 1f)
                    }
                    .shadow(6.dp, com.semo.keyboard.ui.theme.SemoShapes.card)
                    .background(colors.bubble, com.semo.keyboard.ui.theme.SemoShapes.card)
                    .padding(popupPadDp)
            ) {
                chars.forEachIndexed { i, ch ->
                    val selected = i == popupIndex
                    Box(
                        modifier = Modifier
                            .width(chipWidthDp)
                            .height(48.dp)
                            .background(
                                if (selected) colors.keyAccent else Color.Transparent,
                                com.semo.keyboard.ui.theme.SemoShapes.small
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = ch,
                            fontSize = 24.sp,
                            color = if (selected) colors.textOnAccent else colors.text
                        )
                    }
                }
            }
        }
    }
}

internal class KeyCoordsHolder {
    var coords: LayoutCoordinates? = null
}

@Stable
internal class KeyPreviewHost {
    var label by mutableStateOf("")
    var isTop by mutableStateOf(false)
    var seq by mutableStateOf(0)
    var down by mutableStateOf(false)
    var visible by mutableStateOf(false)
    var holder: KeyCoordsHolder? = null
    private var owner: Any? = null

    fun press(token: Any, text: String, top: Boolean, source: KeyCoordsHolder) {
        owner = token
        holder = source
        label = text
        isTop = top
        down = true
        visible = true
        seq++
    }

    fun release(token: Any) {
        if (owner === token) down = false
    }

    fun cancel() {
        owner = null
        down = false
        visible = false
    }
}

@Composable
private fun PreviewLabel(host: KeyPreviewHost, color: Color) {
    val headHeight = if (host.isTop) 40.dp else 56.dp
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(headHeight),
        contentAlignment = Alignment.Center
    ) {
        Text(text = host.label, color = color, fontSize = 34.sp, maxLines = 1)
    }
}

@Composable
private fun BoxScope.SharedKeyPreview(
    host: KeyPreviewHost,
    container: KeyCoordsHolder,
    colors: SemoKeyboardColors,
    metrics: KeyMetrics,
    enabled: Boolean
) {
    val density = LocalDensity.current
    val animScale = LocalAnimScale.current
    val shape = remember(density, metrics) {
        BalloonShape(
            insetPx = with(density) { 10.dp.toPx() },
            keyHeightPx = with(density) { metrics.keyHeight.toPx() },
            headRadiusPx = with(density) { 11.dp.toPx() },
            keyRadiusPx = with(density) { metrics.keyRadius.toPx() }
        )
    }
    val fade = remember { Animatable(0f) }
    val pop = remember { Animatable(1f) }
    LaunchedEffect(host, animScale) {
        snapshotFlow { host.seq * 2 + (if (host.down) 1 else 0) }.collectLatest {
            if (host.down) {
                fade.snapTo(1f)
                pop.snapTo(0.92f)
                pop.animateTo(1f, scaledSpring(animScale, dampingRatio = 0.9f, stiffness = 1100f))
            } else {
                fade.animateTo(0f, scaledTween(animScale, 90, easing = IosEaseOut))
                if (!host.down) host.visible = false
            }
        }
    }
    val insetDp = 10.dp
    Box(
        modifier = Modifier
            .align(Alignment.TopStart)
            .layout { measurable, _ ->
                val tick = host.seq
                val keyCoords = host.holder?.coords
                val rootCoords = container.coords
                if (tick < 0 || keyCoords == null || rootCoords == null || !keyCoords.isAttached || !rootCoords.isAttached) {
                    layout(0, 0) {}
                } else {
                    val insetPx = insetDp.roundToPx()
                    val headPx = (if (host.isTop) 40.dp else 56.dp).roundToPx()
                    val w = keyCoords.size.width + insetPx * 2
                    val h = headPx + metrics.keyHeight.roundToPx()
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    layout(0, 0) {
                        val pos = rootCoords.localPositionOf(keyCoords, Offset.Zero)
                        placeable.place(pos.x.roundToInt() - insetPx, pos.y.roundToInt() - headPx)
                    }
                }
            }
            .graphicsLayer {
                scaleX = pop.value
                scaleY = pop.value
                alpha = if (enabled && host.visible) fade.value else 0f
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
            .shadow(3.dp, shape)
            .background(colors.bubble, shape)
    ) {
        PreviewLabel(host, colors.text)
    }
}

private class BalloonShape(
    private val insetPx: Float,
    private val keyHeightPx: Float,
    private val headRadiusPx: Float,
    private val keyRadiusPx: Float
) : Shape {
    private val outlines = HashMap<Size, Outline>()

    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val cached = outlines[size]
        if (cached != null) return cached
        if (outlines.size >= 12) outlines.clear()
        val outline = build(size)
        outlines[size] = outline
        return outline
    }

    private fun build(size: Size): Outline {
        val w = size.width
        val h = size.height
        val keyTop = h - keyHeightPx
        val head = Path().apply {
            addRoundRect(RoundRect(0f, 0f, w, keyTop, CornerRadius(headRadiusPx)))
        }
        val neck = Path().apply {
            addRect(androidx.compose.ui.geometry.Rect(insetPx, keyTop - headRadiusPx, w - insetPx, keyTop + keyRadiusPx))
        }
        val base = Path().apply {
            addRoundRect(RoundRect(insetPx, keyTop, w - insetPx, h, CornerRadius(keyRadiusPx)))
        }
        val joined = Path.combine(PathOperation.Union, Path.combine(PathOperation.Union, head, neck), base)
        return Outline.Generic(joined)
    }
}

internal suspend fun PointerInputScope.alternatesKeyGestures(
    holdMs: Long,
    computeIndex: (Float) -> Int,
    onPressedChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onLongPressStart: () -> Unit,
    onIndexChange: (Int) -> Unit,
    onCommit: (Int) -> Unit,
    onCancel: () -> Unit
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onPressedChange(true)
        var lastX = down.position.x
        try {
            val timeout = if (holdMs > 0L) holdMs else viewConfiguration.longPressTimeoutMillis
            val outcome: Int? = withTimeoutOrNull(timeout) {
                var result = 0
                while (result == 0) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    result = when {
                        change == null -> 2
                        change.isConsumed -> 2
                        change.changedToUpIgnoreConsumed() -> 1
                        else -> {
                            lastX = change.position.x
                            0
                        }
                    }
                }
                result
            }
            when (outcome) {
                1 -> onTap()
                null -> {
                    onLongPressStart()
                    onIndexChange(computeIndex(lastX))
                    var committed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            onCommit(computeIndex(change.position.x))
                            committed = true
                            break
                        }
                        onIndexChange(computeIndex(change.position.x))
                    }
                    if (!committed) onCancel()
                }
                else -> onCancel()
            }
        } finally {
            onPressedChange(false)
        }
    }
}

internal suspend fun PointerInputScope.keyGestures(
    holdMs: Long = -1L,
    onPressedChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onLongPress: (() -> Unit)?
) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onPressedChange(true)
        try {

            val timeout = if (onLongPress != null) (if (holdMs > 0L) holdMs else viewConfiguration.longPressTimeoutMillis) else Long.MAX_VALUE
            val outcome: Int? = withTimeoutOrNull(timeout) {
                var result = 0
                while (result == 0) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    result = when {
                        change == null -> 2
                        change.isConsumed -> 2
                        change.changedToUpIgnoreConsumed() -> 1
                        else -> 0
                    }
                }
                result
            }
            when (outcome) {
                1 -> onTap()
                null -> {
                    onLongPress?.invoke()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) break
                    }
                }
                else -> Unit
            }
        } finally {
            onPressedChange(false)
        }
    }
}

private suspend fun PointerInputScope.spaceGestures(
    holdMs: Long,
    onPressedChange: (Boolean) -> Unit,
    onTap: () -> Unit,
    onTrackpad: (Boolean) -> Unit,
    onMove: (Int, Int) -> Unit
) {
    val stepX = 10.dp.toPx()
    val stepY = 26.dp.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onPressedChange(true)
        try {

            val outcome: Int? = withTimeoutOrNull(holdMs) {
                var result = 0
                while (result == 0) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id }
                    result = when {
                        change == null -> 2
                        change.changedToUpIgnoreConsumed() -> 1
                        (change.position - down.position).getDistance() > viewConfiguration.touchSlop -> 2
                        else -> 0
                    }
                }
                result
            }
            when (outcome) {
                1 -> onTap()
                null -> {
                    onTrackpad(true)
                    var accX = 0f
                    var accY = 0f
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (change.changedToUpIgnoreConsumed()) {
                            change.consume()
                            break
                        }
                        val delta = change.positionChange()
                        accX += delta.x
                        accY += delta.y
                        val stepsX = (accX / stepX).toInt()
                        val stepsY = (accY / stepY).toInt()
                        if (stepsX != 0 || stepsY != 0) {
                            onMove(stepsX, stepsY)
                            accX -= stepsX * stepX
                            accY -= stepsY * stepY
                        }
                        change.consume()
                    }
                }
                else -> Unit
            }
        } finally {
            onPressedChange(false)
            onTrackpad(false)
        }
    }
}

@Composable
private fun CircleKeyVisual(def: KeyDefinition, colors: SemoKeyboardColors, pressed: Boolean) {
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.86f else 1f,
        animationSpec = scaledSpring(LocalAnimScale.current, dampingRatio = 0.8f, stiffness = 900f),
        label = "plainKeyScale"
    )
    val pressAlpha by animateFloatAsState(
        targetValue = if (pressed) 0.5f else 1f,
        animationSpec = scaledTween(LocalAnimScale.current, if (pressed) 0 else 160, easing = IosEaseOut),
        label = "plainKeyAlpha"
    )
    Box(contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    this.alpha = pressAlpha
                },
            contentAlignment = Alignment.Center
        ) {
            if (!def.ringOnly) {
                KeyContent(def, colors.text, iconSize = 26.dp)
            }
        }
        if (def.badge.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 7.dp, y = (-3).dp)
                    .height(14.dp)
                    .widthIn(min = 14.dp)
                    .background(colors.keyAccent, com.semo.keyboard.ui.theme.SemoShapes.pill)
                    .border(1.dp, colors.panel, com.semo.keyboard.ui.theme.SemoShapes.pill)
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = def.badge,
                    color = colors.textOnAccent,
                    fontSize = 8.5.sp,
                    lineHeight = 10.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun KeyContent(def: KeyDefinition, textColor: Color, iconSize: Dp) {
    val iconRes = if (def.textOnly) null else when (def.action) {
        KeyAction.Shift -> when {
            def.label == "⇪" -> R.drawable.ic_ios_shift_locked
            def.isAccent -> R.drawable.ic_ios_shift_fill
            else -> R.drawable.ic_ios_shift
        }
        KeyAction.Backspace -> R.drawable.ic_ios_backspace
        KeyAction.Globe, KeyAction.SwitchLanguage -> R.drawable.ic_ios_globe
        KeyAction.Emoji -> R.drawable.ic_ios_emoji
        KeyAction.Mic -> R.drawable.ic_ios_mic
        KeyAction.HideKeyboard -> R.drawable.ic_ios_hide_keyboard
        KeyAction.Enter -> R.drawable.ic_ios_return
        else -> null
    }
    val kScale = 0.6f + 0.4f * LocalKeyboardScale.current
    if (iconRes != null) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = def.label,
            tint = textColor,
            modifier = Modifier.size(iconSize * kScale)
        )
    } else {
        val isLetter = def.action is KeyAction.Character

        val fontScale = LocalDensity.current.fontScale
        val keyHeightDp = LocalKeyHeight.current.value
        val labelSize = minOf(when {
            isLetter && def.label.length > 1 -> 16f
            isLetter -> 25f
            def.action == KeyAction.Space -> 16f
            def.action == KeyAction.Enter -> 16f
            def.label.length > 2 -> 16f
            else -> 18f
        }, keyHeightDp * 0.66f)
        Text(
            text = def.label,
            color = textColor,
            fontSize = (labelSize * kScale / fontScale).sp,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

private fun isSpecial(def: KeyDefinition): Boolean = def.special || when (def.action) {
    KeyAction.Shift, KeyAction.Backspace, KeyAction.Globe, KeyAction.Emoji,
    KeyAction.SwitchToSymbols, KeyAction.SwitchToSymbols2, KeyAction.SwitchToSymbols3, KeyAction.SwitchToLetters,
    KeyAction.SwitchToNumbers, KeyAction.SwitchToNumpad,
    KeyAction.SwitchLanguage -> true
    KeyAction.Enter -> !def.isAccent
    else -> false
}
