package com.semo.keyboard.ui.keyboard

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.animateContentSize
import com.semo.keyboard.util.Semo
import androidx.compose.animation.core.animate
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableDefaults
import android.graphics.Paint
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.animation.core.tween
import com.semo.keyboard.ui.anim.LocalAnimScale
import com.semo.keyboard.ui.anim.scaledSpring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.semo.keyboard.R
import com.semo.keyboard.ui.appString
import com.semo.keyboard.data.ClipImageStore
import com.semo.keyboard.domain.logic.EmojiCategory
import com.semo.keyboard.domain.logic.EmojiTones
import com.semo.keyboard.domain.logic.KeyboardLayoutProvider
import com.semo.keyboard.domain.model.ClipItem
import com.semo.keyboard.domain.model.clipImageName
import com.semo.keyboard.domain.logic.ClipClassifier
import com.semo.keyboard.domain.logic.ClipKind
import com.semo.keyboard.domain.model.clipDisplayText
import com.semo.keyboard.domain.model.clipFileSize
import com.semo.keyboard.domain.model.clipLongLength
import com.semo.keyboard.domain.model.isClipFile
import com.semo.keyboard.domain.model.isClipImage
import com.semo.keyboard.domain.model.isClipLong
import com.semo.keyboard.domain.model.EditAction
import com.semo.keyboard.domain.model.KeyAction
import com.semo.keyboard.domain.model.KeyboardPage
import com.semo.keyboard.domain.model.KeyboardUiState
import com.semo.keyboard.ui.theme.SemoKeyboardColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.floor
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

@Composable
internal fun PressBox(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val tap by rememberUpdatedState(onClick)
    val long by rememberUpdatedState(onLongPress)
    val hasLong = onLongPress != null
    Box(
        modifier = modifier.pointerInput(hasLong) {
            keyGestures(
                onPressedChange = { pressed = it },
                onTap = { tap() },
                onLongPress = if (hasLong) ({ long?.invoke() }) else null
            )
        },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}

@Composable
internal fun RepeatKey(
    modifier: Modifier = Modifier,
    onTick: () -> Unit,
    content: @Composable BoxScope.(pressed: Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val tick by rememberUpdatedState(onTick)
    Box(
        modifier = modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = {
                    pressed = true
                    tick()
                    coroutineScope {
                        val job = launch {
                            delay(380)
                            var n = 0
                            while (true) {
                                tick()
                                n++
                                delay(if (n < 10) 70L else 40L)
                            }
                        }
                        tryAwaitRelease()
                        job.cancel()
                    }
                    pressed = false
                }
            )
        },
        contentAlignment = Alignment.Center
    ) {
        content(pressed)
    }
}

@Composable
internal fun PanelBottomBar(
    arabic: Boolean,
    colors: SemoKeyboardColors,
    onBack: () -> Unit,
    trailing: @Composable RowScope.() -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PressBox(modifier = Modifier.size(width = 58.dp, height = 40.dp), onClick = onBack) { pressed ->
            Text(
                text = tr(arabic, "أبج", "ABC"),
                color = if (pressed) colors.textMuted else colors.text,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
        }
        trailing()
    }
}

private fun supportedEmojiCategories(): List<EmojiCategory> {
    val paint = Paint()
    return KeyboardLayoutProvider.emojiCategories.map { cat ->
        val ok = cat.emojis.filter { runCatching { paint.hasGlyph(it) }.getOrDefault(true) }

        cat.copy(emojis = if (ok.size * 2 >= cat.emojis.size) ok else cat.emojis)
    }.filter { it.emojis.isNotEmpty() }
}

internal val supportedEmojiCache: List<EmojiCategory> by lazy { supportedEmojiCategories() }

private val emojiPaint: Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }

private fun DrawScope.drawEmojiGlyph(emoji: String, textSizePx: Float) {
    drawEmojiGlyphAt(emoji, size.width / 2f, size.height / 2f, textSizePx)
}

private fun DrawScope.drawEmojiGlyphAt(emoji: String, cx: Float, cy: Float, textSizePx: Float) {
    drawIntoCanvas { canvas ->
        val p = emojiPaint
        p.textSize = textSizePx
        val fm = p.fontMetrics
        canvas.nativeCanvas.drawText(emoji, cx, cy - (fm.ascent + fm.descent) / 2f, p)
    }
}

internal fun toneBase(emoji: String): String = EmojiTones.key(emoji)

/** Skin tones available for an emoji, or an empty list. The first entry is the plain emoji. */
private fun skinToneVariants(emoji: String): List<String> {
    val variants = EmojiTones.variants(emoji)
    if (variants.isEmpty()) return emptyList()
    val supported = variants.all { runCatching { emojiPaint.hasGlyph(it) }.getOrDefault(false) }
    return if (supported) listOf(EmojiTones.plain(emoji)) + variants else emptyList()
}

private class EmojiPick(val emoji: String, val variants: List<String>)

private class EmojiSection(val title: String, val iconRes: Int, val emojis: List<String>)

private fun emojiCategoryIcon(titleEn: String): Int = when (titleEn) {
    "Smileys", "Smileys & People" -> R.drawable.ic_emoji_smileys
    "People" -> R.drawable.ic_emoji_people
    "Hearts" -> R.drawable.ic_emoji_hearts
    "Nature" -> R.drawable.ic_emoji_nature
    "Food" -> R.drawable.ic_emoji_food
    "Activities" -> R.drawable.ic_emoji_activities
    "Travel" -> R.drawable.ic_emoji_travel
    "Objects" -> R.drawable.ic_emoji_objects
    "Symbols" -> R.drawable.ic_emoji_symbols
    "Flags" -> R.drawable.ic_emoji_flags
    else -> R.drawable.ic_emoji_smileys
}

private fun buildEmojiSections(
    categories: List<EmojiCategory>,
    recents: List<String>,
    favorites: List<String>,
    tones: Map<String, String>,
    arabic: Boolean,
    recentTitle: String,
    favoriteTitle: String
): List<EmojiSection> {
    fun toned(e: String): String = if (tones.isEmpty()) e else tones[toneBase(e)] ?: e
    val sections = ArrayList<EmojiSection>()
    if (recents.isNotEmpty()) {
        sections.add(EmojiSection(recentTitle, R.drawable.ic_emoji_recent, recents.map(::toned).distinct()))
    }
    if (favorites.isNotEmpty()) {
        sections.add(EmojiSection(favoriteTitle, R.drawable.ic_emoji_favorite, favorites.map(::toned).distinct()))
    }
    for (cat in categories) {
        val title = if (arabic) cat.titleAr else cat.titleEn.uppercase()
        sections.add(EmojiSection(title, emojiCategoryIcon(cat.titleEn), cat.emojis.map(::toned).distinct()))
    }
    return sections
}

private const val CODE_BASE = 10_000

private class PagerLayout(
    val rows: Int,
    val cellW: Float,
    val cellH: Float,
    val headerH: Float,
    val startCol: IntArray,
    val counts: IntArray,
    val totalCols: Int
) {
    val contentW: Float get() = totalCols * cellW

    fun sectionAtCol(col: Int): Int {
        var lo = 0
        var hi = startCol.size - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) ushr 1
            if (startCol[mid] <= col) lo = mid else hi = mid - 1
        }
        return lo
    }

    fun sectionAtOffset(offset: Float): Int =
        sectionAtCol(((offset / cellW) + 0.35f).toInt().coerceIn(0, (totalCols - 1).coerceAtLeast(0)))

    fun hitCode(x: Float, y: Float, offset: Float): Int {
        if (y < headerH) return -1
        val row = ((y - headerH) / cellH).toInt()
        if (row !in 0 until rows) return -1
        val col = ((x + offset) / cellW).toInt()
        if (col < 0 || col >= totalCols) return -1
        val section = sectionAtCol(col)
        val index = (col - startCol[section]) * rows + row
        return if (index < counts[section]) section * CODE_BASE + index else -1
    }
}

private fun buildPagerLayout(sections: List<EmojiSection>, widthPx: Float, heightPx: Float, density: Float): PagerLayout {
    val headerH = 6f * density
    val rows = (((heightPx - headerH) / density) / 38f).toInt().coerceIn(3, 5)
    val cellH = (heightPx - headerH) / rows
    val cellW = 46f * density
    val startCol = IntArray(sections.size)
    val counts = IntArray(sections.size)
    var col = 0
    sections.forEachIndexed { i, section ->
        startCol[i] = col
        counts[i] = section.emojis.size
        col += (section.emojis.size + rows - 1) / rows
    }
    return PagerLayout(rows, cellW, cellH, headerH, startCol, counts, col)
}

private fun DrawScope.drawEmojiPager(
    layout: PagerLayout,
    sections: List<EmojiSection>,
    offset: Float,
    pressedCode: Int,
    highlight: Color,
    scaleCode: Int,
    pressScale: Float
) {

    if (EmojiBitmapCache.version.intValue < 0) return
    if (layout.totalCols == 0) return
    val cw = layout.cellW
    val ch = layout.cellH
    val rows = layout.rows
    val firstCol = floor(offset / cw).toInt().coerceAtLeast(0)
    val lastCol = floor((offset + size.width) / cw).toInt().coerceAtMost(layout.totalCols - 1)
    val firstSection = layout.sectionAtCol(firstCol)

    if (pressedCode >= 0) {
        val ps = pressedCode / CODE_BASE
        val pi = pressedCode % CODE_BASE
        val pcol = layout.startCol[ps] + pi / rows
        val prow = pi % rows
        drawRoundRect(
            color = highlight.copy(alpha = 0.85f),
            topLeft = Offset(pcol * cw - offset + 2f, layout.headerH + prow * ch + 2f),
            size = Size(cw - 4f, ch - 4f),
            cornerRadius = CornerRadius(ch * 0.34f)
        )
    }

    drawIntoCanvas { canvas ->
        val nc = canvas.nativeCanvas
        var s = firstSection
        for (col in firstCol..lastCol) {
            while (s + 1 < layout.startCol.size && layout.startCol[s + 1] <= col) s++
            val emojis = sections[s].emojis
            val local = col - layout.startCol[s]
            val cx = col * cw - offset + cw / 2f
            for (row in 0 until rows) {
                val index = local * rows + row
                if (index >= emojis.size) break
                val emoji = emojis[index]
                val cy = layout.headerH + row * ch + ch / 2f
                val bitmap = EmojiBitmapCache.get(emoji)
                val popped = scaleCode == s * CODE_BASE + index && pressScale > 1.001f
                if (popped) {
                    nc.save()
                    nc.scale(pressScale, pressScale, cx, cy)
                }
                if (bitmap != null) {
                    nc.drawBitmap(bitmap, cx - bitmap.width / 2f, cy - bitmap.height / 2f, null)
                } else if (EmojiBitmapCache.emPx > 0f) {
                    val p = emojiPaint
                    p.textSize = EmojiBitmapCache.emPx
                    val fm = p.fontMetrics
                    nc.drawText(emoji, cx, cy - (fm.ascent + fm.descent) / 2f, p)
                }
                if (popped) nc.restore()
            }
        }
    }
}

@Composable
private fun EmojiTabs(
    sections: List<EmojiSection>,
    current: Int,
    colors: SemoKeyboardColors,
    onSelect: (Int) -> Unit
) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    var width by remember { mutableIntStateOf(0) }
    LaunchedEffect(current, width) {
        val step = with(density) { 42.dp.toPx() }
        scroll.animateScrollTo((current * step - width / 2f + step).toInt().coerceAtLeast(0))
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .onSizeChanged { width = it.width }
            .horizontalScroll(scroll)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        sections.forEachIndexed { index, section ->
            val selected = index == current
            val pill by animateColorAsState(
                if (selected) colors.keyAccent.copy(alpha = 0.20f) else Color.Transparent,
                tween(240, easing = com.semo.keyboard.ui.anim.IosEaseInOut), label = "tabPill"
            )
            val tint by animateColorAsState(
                if (selected) colors.keyAccent else colors.textMuted,
                tween(240, easing = com.semo.keyboard.ui.anim.IosEaseInOut), label = "tabTint"
            )
            PressBox(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .height(34.dp),
                onClick = { onSelect(index) }
            ) { pressed ->
                Row(
                    modifier = Modifier
                        .background(pill, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 500f)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(section.iconRes),
                        contentDescription = section.title,
                        tint = if (pressed && !selected) colors.text else tint,
                        modifier = Modifier.size(20.dp)
                    )
                    if (selected) {
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = section.title,
                            color = tint,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun EmojiPanel(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    panelHeight: Dp,
    viewModel: KeyboardViewModel
) {
    val arabic = state.language.rtl
    val data by viewModel.panelData.collectAsState()
    val density = LocalDensity.current

    val recents = remember { data.recentEmojis }
    val favorites = remember { data.emojiFavorites }
    val recentTitle = appString(R.string.emoji_recent)
    val favoriteTitle = appString(R.string.emoji_favorites)
    var removedFavorites by remember { mutableStateOf(emptySet<String>()) }
    val sections = remember(arabic, data.emojiTones, recentTitle, favoriteTitle, removedFavorites) {
        val shownFavorites = if (removedFavorites.isEmpty()) favorites else favorites.filter { toneBase(it) !in removedFavorites }
        buildEmojiSections(supportedEmojiCache, recents, shownFavorites, data.emojiTones, arabic, recentTitle, favoriteTitle)
    }
    val scope = rememberCoroutineScope()

    LaunchedEffect(density.density) { EmojiBitmapCache.configure(density.density) }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val layout = remember(viewport, sections, density.density) {
        if (viewport.width > 0 && viewport.height > 0) {
            buildPagerLayout(sections, viewport.width.toFloat(), viewport.height.toFloat(), density.density)
        } else null
    }
    val maxOffset = if (layout != null) (layout.contentW - viewport.width).coerceAtLeast(0f) else 0f

    var offset by remember { mutableFloatStateOf(0f) }
    if (offset > maxOffset) offset = maxOffset
    var pressedCode by remember { mutableIntStateOf(-1) }
    var picker by remember { mutableStateOf<EmojiPick?>(null) }

    val scrollState = rememberScrollableState { delta ->
        val old = offset
        val updated = (old + delta).coerceIn(0f, maxOffset)
        offset = updated
        updated - old
    }

    var scaleCode by remember { mutableIntStateOf(-1) }
    if (pressedCode >= 0) scaleCode = pressedCode
    val pressScale by animateFloatAsState(
        targetValue = if (pressedCode >= 0) 1.22f else 1f,
        animationSpec = scaledSpring(LocalAnimScale.current, dampingRatio = 0.76f, stiffness = 520f),
        label = "emojiPress"
    )

    val baseFling = ScrollableDefaults.flingBehavior()
    val snapFling = remember(layout, baseFling) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                with(baseFling) { performFling(initialVelocity) }
                val cw = layout?.cellW ?: return 0f
                val target = (Math.round(offset / cw) * cw).coerceIn(0f, maxOffset)
                val d = target - offset
                if (kotlin.math.abs(d) > 0.5f) {
                    var prev = 0f
                    animate(0f, d, animationSpec = spring(dampingRatio = 1f, stiffness = 320f)) { v, _ ->
                        scrollBy(v - prev)
                        prev = v
                    }
                }
                return 0f
            }
        }
    }
    val currentSection by remember(layout) {
        derivedStateOf { layout?.sectionAtOffset(offset) ?: 0 }
    }

    LaunchedEffect(sections, currentSection) {
        val count = sections.size
        val order = ArrayList<String>()
        for (k in 0 until count) order.addAll(sections[(currentSection + k) % count].emojis)
        withContext(Dispatchers.Default) { EmojiBitmapCache.prefetch(order) }
    }

    val highlight = colors.chip

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
    ) {
        EmojiTabs(sections, currentSection, colors) { index ->
            viewModel.onSelectionTick()
            val target = ((layout?.startCol?.get(index) ?: 0) * (layout?.cellW ?: 0f)).coerceIn(0f, maxOffset)
            scope.launch { scrollState.animateScrollBy(target - offset, tween(450, easing = com.semo.keyboard.ui.anim.IosPush)) }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .onSizeChanged { viewport = it }
        ) {
            if (layout != null) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clipToBounds()
                        .scrollable(
                            state = scrollState,
                            orientation = Orientation.Horizontal,
                            reverseDirection = true,
                            flingBehavior = snapFling
                        )
                        .pointerInput(layout, sections) {
                            detectTapGestures(
                                onPress = { pos ->
                                    val code = layout.hitCode(pos.x, pos.y, offset)
                                    coroutineScope {

                                        val job = launch {
                                            delay(60)
                                            pressedCode = code
                                        }
                                        tryAwaitRelease()
                                        job.cancel()
                                    }
                                    pressedCode = -1
                                },
                                onTap = { pos ->
                                    val code = layout.hitCode(pos.x, pos.y, offset)
                                    if (code >= 0) {
                                        viewModel.onEmojiPressed(sections[code / CODE_BASE].emojis[code % CODE_BASE])
                                    }
                                },
                                onLongPress = { pos ->
                                    val code = layout.hitCode(pos.x, pos.y, offset)
                                    if (code >= 0) {
                                        val section = sections[code / CODE_BASE]
                                        val emoji = section.emojis[code % CODE_BASE]
                                        if (section.title == favoriteTitle) {
                                            viewModel.onSelectionTick()
                                            viewModel.toggleEmojiFavorite(emoji)
                                            removedFavorites = removedFavorites + toneBase(emoji)
                                        } else {
                                            picker = EmojiPick(emoji, skinToneVariants(emoji))
                                        }
                                    }
                                }
                            )
                        }
                        .drawBehind { drawEmojiPager(layout, sections, offset, pressedCode, highlight, scaleCode, pressScale) }
                )
            }

            picker?.let { pick ->
                // transparent backdrop: touching it closes the popup
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) { detectTapGestures(onTap = { picker = null }) }
                )
                val favorite = data.emojiFavorites.any { toneBase(it) == toneBase(pick.emoji) }
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 8.dp)
                        .shadow(10.dp, RoundedCornerShape(18.dp))
                        .background(colors.bubble, RoundedCornerShape(18.dp))
                        .padding(horizontal = 6.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .drawBehind { drawEmojiGlyph(pick.emoji, 34.dp.toPx()) }
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(1.dp)
                            .height(28.dp)
                            .background(colors.divider)
                    )
                    pick.variants.forEach { variant ->
                        PressBox(
                            modifier = Modifier.size(44.dp),
                            onClick = {
                                viewModel.chooseEmojiTone(toneBase(pick.emoji), variant)
                                picker = null
                            }
                        ) { pressed ->
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .drawBehind {
                                        if (pressed) {
                                            drawRoundRect(
                                                color = colors.chip,
                                                size = size,
                                                cornerRadius = CornerRadius(12.dp.toPx())
                                            )
                                        }
                                        drawEmojiGlyph(variant, 28.dp.toPx())
                                    }
                            )
                        }
                    }
                    PressBox(
                        modifier = Modifier.size(44.dp),
                        onClick = {
                            viewModel.onSelectionTick()
                            viewModel.toggleEmojiFavorite(pick.emoji)
                            picker = null
                        }
                    ) { pressed ->
                        Text(
                            text = if (favorite) "\u2605" else "\u2606",
                            color = if (pressed) colors.textMuted else colors.keyAccent,
                            fontSize = 26.sp
                        )
                    }
                }
            }
        }

        PanelBottomBar(
            arabic = arabic,
            colors = colors,
            onBack = {
                viewModel.onSelectionTick()
                viewModel.openPage(KeyboardPage.LETTERS)
            }
        ) {
            PressBox(
                modifier = Modifier
                    .weight(1f)
                    .height(40.dp)
                    .padding(horizontal = 6.dp, vertical = 3.dp),
                onClick = {
                    viewModel.onSelectionTick()
                    viewModel.openEmojiSearch()
                }
            ) { pressed ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(if (pressed) colors.keyPressed else colors.chip, com.semo.keyboard.ui.theme.SemoShapes.card)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_emoji_search),
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = appString(R.string.emoji_search_hint),
                        color = colors.textMuted,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                }
            }
            RepeatKey(
                modifier = Modifier.size(width = 50.dp, height = 40.dp),
                onTick = { viewModel.onKeyPressed(KeyAction.Backspace) }
            ) { pressed ->
                Icon(
                    painter = painterResource(R.drawable.ic_ios_backspace),
                    contentDescription = null,
                    tint = if (pressed) colors.textMuted else colors.text,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

private val DeleteRed = Color(0xFFFF453A)

@Composable
internal fun ClipboardPanel(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    panelHeight: Dp,
    bottomInset: Dp,
    viewModel: KeyboardViewModel
) {
    val arabic = state.language.rtl
    val nu by viewModel.noticeUi.collectAsState()
    val data by viewModel.panelData.collectAsState()
    var pinnedOnly by remember { mutableStateOf(false) }
    val hasPinned = remember(data.clipItems) { data.clipItems.any { it.pinned } }
    val hasUnpinned = remember(data.clipItems) { data.clipItems.any { !it.pinned } }
    var kindFilter by remember { mutableStateOf<ClipKind?>(null) }
    val kindsPresent = remember(data.clipItems) { data.clipItems.map { ClipClassifier.kindOf(it.text) }.toSet() }
    val activeKind = kindFilter?.takeIf { it in kindsPresent }
    val shownItems = remember(data.clipItems, pinnedOnly, hasPinned, activeKind) {
        val base = if (pinnedOnly && hasPinned) data.clipItems.filter { it.pinned }
        else data.clipItems.sortedByDescending { it.pinned }
        if (activeKind == null) base else base.filter { ClipClassifier.kindOf(it.text) == activeKind }
    }

    var menuKey by remember { mutableStateOf<String?>(null) }
    val menuItem = menuKey?.let { k -> data.clipItems.firstOrNull { it.text == k } }
    var confirmClear by remember { mutableStateOf(false) }
    val hasSearchable = remember(data.clipItems) { data.clipItems.any { !it.text.isClipImage() && !it.text.isClipFile() } }
    if (confirmClear && !hasUnpinned) confirmClear = false

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
    ) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PressBox(modifier = Modifier.size(width = 48.dp, height = 40.dp), onClick = {
                viewModel.onSelectionTick()
                viewModel.openPage(KeyboardPage.LETTERS)
            }) { _ ->
                Icon(
                    painter = painterResource(R.drawable.ic_clip_keyboard),
                    contentDescription = clipPanelString(arabic, R.string.clip_cd_keyboard),
                    tint = colors.text,
                    modifier = Modifier.size(26.dp)
                )
            }
            Box(
                modifier = Modifier
                    .padding(horizontal = 10.dp)
                    .width(1.dp)
                    .height(18.dp)
                    .background(colors.divider)
            )
            Text(
                text = tr(arabic, "الحافظة", "Clipboard") + if (data.clipItems.isNotEmpty()) "  ·  ${data.clipItems.size}" else "",
                color = colors.text,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            PressBox(modifier = Modifier.size(width = 52.dp, height = 40.dp), onClick = {
                viewModel.onSelectionTick()
                pinnedOnly = !pinnedOnly
            }) { _ ->
                Icon(
                    painter = painterResource(if (pinnedOnly) R.drawable.ic_clip_pin_fill else R.drawable.ic_clip_pin),
                    contentDescription = clipPanelString(arabic, R.string.clip_cd_pinned),
                    tint = if (pinnedOnly) colors.keyAccent else colors.text,
                    modifier = Modifier.size(26.dp)
                )
            }
            PressBox(modifier = Modifier.size(width = 52.dp, height = 40.dp), onClick = {
                if (hasUnpinned) {
                    viewModel.onSelectionTick()
                    confirmClear = !confirmClear
                }
            }) { _ ->
                Icon(
                    painter = painterResource(R.drawable.ic_clip_trash),
                    contentDescription = clipPanelString(arabic, R.string.clip_clear_unpinned),
                    tint = if (hasUnpinned) colors.text else colors.textMuted,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        if (confirmClear) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = clipPanelString(arabic, R.string.clip_clear_unpinned),
                    color = colors.text,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                ClipFilterChip(clipPanelString(arabic, R.string.clip_clear_cancel), false, colors) { confirmClear = false }
                Spacer(Modifier.width(6.dp))
                ClipFilterChip(clipPanelString(arabic, R.string.clip_clear_confirm), true, colors) {
                    confirmClear = false
                    viewModel.onClipClearUnpinned()
                }
            }
        }

        if (hasSearchable && state.clipboardEnabled) {
            PressBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                onClick = {
                    viewModel.onSelectionTick()
                    viewModel.openClipSearch()
                }
            ) { _ ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.chip, com.semo.keyboard.ui.theme.SemoShapes.pill)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_emoji_search),
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = clipPanelString(arabic, R.string.clip_search_hint),
                        color = colors.textMuted,
                        fontSize = 14.sp,
                        maxLines = 1
                    )
                }
            }
        }

        if (kindsPresent.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(androidx.compose.foundation.rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ClipFilterChip(tr(arabic, "الكل", "All"), activeKind == null, colors) { kindFilter = null }
                if (ClipKind.TEXT in kindsPresent) ClipFilterChip(tr(arabic, "نصوص", "Text"), activeKind == ClipKind.TEXT, colors) { kindFilter = ClipKind.TEXT }
                if (ClipKind.LINK in kindsPresent) ClipFilterChip(tr(arabic, "روابط", "Links"), activeKind == ClipKind.LINK, colors) { kindFilter = ClipKind.LINK }
                if (ClipKind.CODE in kindsPresent) ClipFilterChip(tr(arabic, "أكواد", "Code"), activeKind == ClipKind.CODE, colors) { kindFilter = ClipKind.CODE }
                if (ClipKind.IMAGE in kindsPresent) ClipFilterChip(tr(arabic, "صور", "Images"), activeKind == ClipKind.IMAGE, colors) { kindFilter = ClipKind.IMAGE }
                if (ClipKind.FILE in kindsPresent) ClipFilterChip(clipPanelString(arabic, R.string.clip_filter_files), activeKind == ClipKind.FILE, colors) { kindFilter = ClipKind.FILE }
            }
        }

        nu.pasteProgress?.let { progress ->
            PasteProgressStrip(progress, colors, arabic, viewModel)
        }
        nu.clipNotice?.let { notice ->
            val noticeText = clipNoticeText(arabic, notice)
            PressBox(modifier = Modifier.fillMaxWidth(), onClick = { viewModel.dismissClipNotice() }) { _ ->
                Text(
                    text = noticeText,
                    color = colors.textMuted,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                !state.clipboardEnabled -> ClipEmptyState(
                    tr(arabic, "سجل الحافظة متوقف", "Clipboard history is off"),
                    tr(arabic, "فعّله من إعدادات التطبيق", "Turn it on in the app settings"),
                    colors
                )
                shownItems.isEmpty() -> ClipEmptyState(
                    tr(arabic, "الحافظة فاضية", "Nothing copied yet"),
                    tr(arabic, "انسخ نصًا أو رابطًا أو كودًا أو صورة وسيظهر هنا", "Copy text, a link, code or an image and it shows up here"),
                    colors
                )
                else -> LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 8.dp + bottomInset),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(shownItems, key = { it.text }) { item ->
                        ClipCard(item, colors, item.text == menuKey, { menuKey = item.text }, viewModel, Modifier.animateItem())
                    }
                }
            }
        }
    }
    val fieldHasText by viewModel.fieldHasText.collectAsState()
    val clearedField by viewModel.clearedField.collectAsState()
    ClipClearFab(
        visible = fieldHasText,
        undoVisible = clearedField != null,
        arabic = arabic,
        colors = colors,
        bottomInset = bottomInset,
        onClear = { viewModel.onClearFieldText() },
        onCut = { viewModel.onCutFieldText() },
        onUndo = { viewModel.onUndoClearField() },
        modifier = Modifier.align(Alignment.BottomCenter)
    )
    if (menuItem != null) {
        ClipActionBubble(menuItem, arabic, colors, bottomInset, { menuKey = null }, viewModel)
    }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ClipClearFab(
    visible: Boolean,
    undoVisible: Boolean,
    arabic: Boolean,
    colors: SemoKeyboardColors,
    bottomInset: Dp,
    onClear: () -> Unit,
    onCut: () -> Unit,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .padding(bottom = bottomInset + com.semo.keyboard.ui.theme.SemoSpacing.fabLift),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(com.semo.keyboard.ui.theme.SemoSpacing.gap)
    ) {
        androidx.compose.animation.AnimatedVisibility(
            visible = undoVisible,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.9f),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.9f)
        ) {
            val undoLabel = clipPanelString(arabic, R.string.clip_field_undo)
            PressBox(
                modifier = Modifier
                    .height(com.semo.keyboard.ui.theme.SemoSpacing.fab)
                    .semantics { contentDescription = undoLabel },
                onClick = onUndo
            ) { _ ->
                Box(
                    modifier = Modifier
                        .height(com.semo.keyboard.ui.theme.SemoSpacing.fab)
                        .shadow(6.dp, com.semo.keyboard.ui.theme.SemoShapes.pill)
                        .background(colors.bubble, com.semo.keyboard.ui.theme.SemoShapes.pill)
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = undoLabel, color = colors.keyAccent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
        androidx.compose.animation.AnimatedVisibility(
            visible = visible,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.8f),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.8f)
        ) {
            val clearLabel = clipPanelString(arabic, R.string.clip_field_clear)
            Box(
                modifier = Modifier
                    .size(com.semo.keyboard.ui.theme.SemoSpacing.fab)
                    .shadow(6.dp, com.semo.keyboard.ui.theme.SemoShapes.circle)
                    .background(colors.bubble, com.semo.keyboard.ui.theme.SemoShapes.circle)
                    .clip(com.semo.keyboard.ui.theme.SemoShapes.circle)
                    .semantics { contentDescription = clearLabel }
                    .combinedClickable(onClick = onClear, onLongClick = onCut),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_clip_trash),
                    contentDescription = null,
                    tint = colors.keyAccent,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
private fun ClipFilterChip(label: String, selected: Boolean, colors: SemoKeyboardColors, onClick: () -> Unit) {
    PressBox(modifier = Modifier.height(32.dp), onClick = onClick) { _ ->
        Box(
            modifier = Modifier
                .height(30.dp)
                .background(if (selected) colors.keyAccent else colors.chip, com.semo.keyboard.ui.theme.SemoShapes.pill)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text = label, color = if (selected) Color.White else colors.text, fontSize = 14.sp, maxLines = 1)
        }
    }
}

@Composable
private fun ClipEmptyState(title: String, hint: String, colors: SemoKeyboardColors) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                painter = painterResource(R.drawable.ic_tool_clipboard),
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(34.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(text = title, color = colors.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(2.dp))
            Text(text = hint, color = colors.textMuted, fontSize = 13.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun ClipBody(item: ClipItem, kind: ClipKind, colors: SemoKeyboardColors, maxTextLines: Int) {
    val shown = remember(item.text) { item.text.clipDisplayText() }
    when (kind) {
        ClipKind.IMAGE -> ClipImageThumb(item.text.clipImageName(), colors)
        ClipKind.FILE -> Column {
            Text(
                text = shown,
                color = colors.text,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = formatClipBytes(item.text.clipFileSize()),
                color = colors.textMuted,
                fontSize = 11.sp,
                maxLines = 1
            )
        }
        ClipKind.CODE -> Text(
            text = shown,
            color = colors.text,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = maxTextLines + 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(textDirection = TextDirection.Ltr)
        )
        ClipKind.LINK -> Text(
            text = shown.trim(),
            color = colors.keyAccent,
            fontSize = 13.sp,
            lineHeight = 17.sp,
            maxLines = maxTextLines - 2,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(textDirection = TextDirection.Ltr)
        )
        ClipKind.TEXT -> Text(
            text = shown,
            color = colors.text,
            fontSize = 15.sp,
            lineHeight = 20.sp,
            maxLines = maxTextLines,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(textDirection = TextDirection.Content)
        )
    }
}

@Composable
private fun ClipCard(
    item: ClipItem,
    colors: SemoKeyboardColors,
    selected: Boolean,
    onMenu: () -> Unit,
    viewModel: KeyboardViewModel,
    modifier: Modifier = Modifier
) {
    val kind = remember(item.text) { ClipClassifier.kindOf(item.text) }
    val shape = RoundedCornerShape(16.dp)
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed || selected) 0.96f else 1f,
        spring(dampingRatio = 0.86f, stiffness = 520f),
        label = "clipScale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .fillMaxWidth()
            .height(112.dp)
            .drawBehind {
                drawRoundRect(
                    color = colors.keyShadow.copy(alpha = 0.55f),
                    topLeft = Offset(0f, 1.5.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(16.dp.toPx())
                )
            }
            .background(colors.key, shape)
            .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.keyAccent else colors.divider, shape)
            .clip(shape)
            .pointerInput(item.text) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        viewModel.onSelectionTick()
                        viewModel.onClipPaste(item.text)
                    },
                    onLongPress = {
                        viewModel.onSelectionTick()
                        onMenu()
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ClipBody(item, kind, colors, 4)
            if (item.pinned) {
                Spacer(Modifier.height(4.dp))
                Icon(
                    painter = painterResource(R.drawable.ic_clip_pin_fill),
                    contentDescription = null,
                    tint = colors.keyAccent,
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        if (item.text.isClipLong()) {
            val n = remember(item.text) { item.text.clipLongLength() }
            Text(
                text = if (n >= 1000) "${n / 1000}K" else "$n",
                color = colors.textMuted,
                fontSize = 10.sp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 8.dp, bottom = 6.dp)
                    .background(colors.chip, RoundedCornerShape(6.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
        }
        if (kind == ClipKind.IMAGE || kind == ClipKind.FILE) {
            PressBox(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(28.dp),
                onClick = {
                    viewModel.onSelectionTick()
                    viewModel.onClipDelete(item.text)
                }
            ) { _ ->
                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .background(Color.Black.copy(alpha = 0.55f), com.semo.keyboard.ui.theme.SemoShapes.pill),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_clip_trash),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BoxScope.ClipActionBubble(
    item: ClipItem,
    arabic: Boolean,
    colors: SemoKeyboardColors,
    bottomInset: Dp,
    onDismiss: () -> Unit,
    viewModel: KeyboardViewModel
) {
    val kind = remember(item.text) { ClipClassifier.kindOf(item.text) }
    val linkUrl = remember(item.text, kind) { if (kind == ClipKind.LINK) ClipClassifier.extractUrl(item.text) else null }
    val context = LocalContext.current
    val cardShape = RoundedCornerShape(18.dp)
    val appear = remember { Animatable(0f) }
    val bubbleScale = LocalAnimScale.current
    LaunchedEffect(Unit) { appear.animateTo(1f, scaledSpring(bubbleScale, dampingRatio = 0.88f, stiffness = 420f)) }
    Box(
        modifier = Modifier
            .matchParentSize()
            .drawBehind { drawRect(Color.Black.copy(alpha = 0.5f * appear.value.coerceIn(0f, 1f))) }
            .pointerInput(Unit) { detectTapGestures(onTap = { onDismiss() }) },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .graphicsLayer {
                    val sc = 0.84f + 0.16f * appear.value
                    scaleX = sc
                    scaleY = sc
                    alpha = appear.value.coerceIn(0f, 1f)
                }
                .padding(bottom = bottomInset)
                .width(236.dp)
                .pointerInput(Unit) { detectTapGestures(onTap = { }) },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .shadow(14.dp, cardShape)
                    .background(colors.key, cardShape)
                    .border(1.5.dp, colors.keyAccent, cardShape)
                    .clip(cardShape)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                ClipBody(item, kind, colors, 3)
            }
            Spacer(Modifier.height(8.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(14.dp, cardShape)
                    .background(colors.bubble, cardShape)
                    .clip(cardShape)
            ) {
                ClipBubbleRow(R.drawable.ic_clip_paste, tr(arabic, "لصق", "Paste"), colors.text, arabic, colors, true) {
                    onDismiss()
                    viewModel.onClipPaste(item.text)
                }
                ClipBubbleRow(R.drawable.ic_clip_paste, tr(arabic, "نسخ", "Copy"), colors.text, arabic, colors, true) {
                    onDismiss()
                    viewModel.onClipCopy(item.text)
                }
                if (kind != ClipKind.IMAGE && kind != ClipKind.FILE) {
                    ClipBubbleRow(R.drawable.ic_clip_edit, tr(arabic, "تعديل", "Edit"), colors.text, arabic, colors, true) {
                        onDismiss()
                        viewModel.onClipEditStart(item.text)
                    }
                }
                val notesReady = remember { Semo.hasNotes(context) }
                if (kind != ClipKind.IMAGE && kind != ClipKind.FILE && notesReady) {
                    ClipBubbleRow(R.drawable.ic_clip_edit, tr(arabic, "حفظ في الملاحظات", "Save to Notes"), colors.text, arabic, colors, true) {
                        onDismiss()
                        Semo.sendToNotes(context, item.text)
                    }
                }
                if (linkUrl != null) {
                    ClipBubbleRow(R.drawable.ic_clip_open_link, tr(arabic, "فتح الرابط", "Open link"), colors.text, arabic, colors, true) {
                        onDismiss()
                        runCatching {
                            val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(linkUrl))
                            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                }
                ClipBubbleRow(
                    if (item.pinned) R.drawable.ic_clip_pin_fill else R.drawable.ic_clip_pin,
                    if (item.pinned) tr(arabic, "إلغاء التثبيت", "Unpin") else tr(arabic, "تثبيت", "Pin"),
                    colors.text, arabic, colors, true
                ) {
                    onDismiss()
                    viewModel.onClipTogglePin(item.text)
                }
                ClipBubbleRow(R.drawable.ic_clip_trash, tr(arabic, "حذف", "Delete"), DeleteRed, arabic, colors, false) {
                    onDismiss()
                    viewModel.onClipDelete(item.text)
                }
            }
        }
    }
}

@Composable
private fun ClipBubbleRow(
    iconRes: Int,
    label: String,
    ink: Color,
    arabic: Boolean,
    colors: SemoKeyboardColors,
    divider: Boolean,
    onClick: () -> Unit
) {
    PressBox(modifier = Modifier.fillMaxWidth().height(46.dp), onClick = onClick) { pressed ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (pressed) colors.keyPressed else Color.Transparent)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = @Composable {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        tint = ink,
                        modifier = Modifier.size(20.dp)
                    )
                }
                val text = @Composable {
                    Text(text = label, color = ink, fontSize = 16.sp, maxLines = 1)
                }
                if (arabic) {
                    icon()
                    Spacer(Modifier.weight(1f))
                    text()
                } else {
                    text()
                    Spacer(Modifier.weight(1f))
                    icon()
                }
            }
            if (divider) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(colors.divider)
                )
            }
        }
    }
}

@Composable
internal fun ClipEditBar(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    stripHeight: Dp,
    viewModel: KeyboardViewModel
) {
    val arabic = state.language.rtl
    val overlay by viewModel.overlayUi.collectAsState()
    val text = overlay.clipEdit?.text ?: ""
    val preview = remember(text) {
        val t = text.replace("\n", "↵")
        if (t.length > 60) "…" + t.takeLast(59) else t
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(stripHeight)
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PressBox(modifier = Modifier.size(width = 44.dp, height = 40.dp), onClick = {
            viewModel.onSelectionTick()
            viewModel.onClipEditCancel()
        }) { pressed ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(if (pressed) colors.keyPressed else colors.keySpecial, com.semo.keyboard.ui.theme.SemoShapes.pill),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✕", color = colors.text, fontSize = 14.sp)
            }
        }
        Row(
            modifier = Modifier
                .weight(1f)
                .height(32.dp)
                .background(colors.chip, com.semo.keyboard.ui.theme.SemoShapes.small)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = tr(arabic, "تعديل", "Edit"),
                color = colors.keyAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (preview.isEmpty()) tr(arabic, "اكتب النص المعدّل…", "Type the edited text…") else preview,
                color = if (preview.isEmpty()) colors.textMuted else colors.text,
                fontSize = 14.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(textDirection = TextDirection.Content),
                modifier = Modifier.weight(1f)
            )
        }
        PressBox(modifier = Modifier.size(width = 44.dp, height = 40.dp), onClick = {
            viewModel.onSelectionTick()
            viewModel.onClipEditSave()
        }) { pressed ->
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(if (pressed) colors.keyAccent.copy(alpha = 0.8f) else colors.keyAccent, com.semo.keyboard.ui.theme.SemoShapes.pill),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "✓", color = colors.textOnAccent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun ClipImageThumb(name: String, colors: SemoKeyboardColors) {
    val context = LocalContext.current
    val store = remember(context) { ClipImageStore(context) }
    val bitmap by produceState<ImageBitmap?>(initialValue = null, name) {
        value = withContext(Dispatchers.IO) { store.thumbnail(name)?.asImageBitmap() }
    }
    val image = bitmap
    if (image != null) {
        val ratio = (image.width.toFloat() / image.height.toFloat()).coerceIn(1.2f, 2.0f)
        Image(
            bitmap = image,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(ratio)
                .clip(RoundedCornerShape(9.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(colors.chip, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tool_clipboard),
                contentDescription = null,
                tint = colors.textMuted,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
internal fun EditPanel(
    state: KeyboardUiState,
    colors: SemoKeyboardColors,
    panelHeight: Dp,
    viewModel: KeyboardViewModel
) {
    val arabic = state.language.rtl
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditTextKey(tr(arabic, "تحديد الكل", "Select All"), colors) { viewModel.onEditAction(EditAction.SELECT_ALL) }
                EditTextKey(tr(arabic, "قص", "Cut"), colors) { viewModel.onEditAction(EditAction.CUT) }
                EditTextKey(tr(arabic, "نسخ", "Copy"), colors) { viewModel.onEditAction(EditAction.COPY) }
                EditTextKey(tr(arabic, "لصق", "Paste"), colors) { viewModel.onEditAction(EditAction.PASTE) }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditTextKey(tr(arabic, "البداية", "Start"), colors) { viewModel.onEditAction(EditAction.HOME) }
                EditArrowKey(-90f, colors) { viewModel.onEditAction(EditAction.UP) }
                EditTextKey(tr(arabic, "النهاية", "End"), colors) { viewModel.onEditAction(EditAction.END) }
                EditTextKey(tr(arabic, "تراجع", "Undo"), colors) { viewModel.onEditAction(EditAction.UNDO) }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EditArrowKey(180f, colors) { viewModel.onEditAction(EditAction.LEFT) }
                EditArrowKey(90f, colors) { viewModel.onEditAction(EditAction.DOWN) }
                EditArrowKey(0f, colors) { viewModel.onEditAction(EditAction.RIGHT) }
                EditTextKey(tr(arabic, "إعادة", "Redo"), colors) { viewModel.onEditAction(EditAction.REDO) }
            }
        }
        PanelBottomBar(arabic, colors, onBack = {
            viewModel.onSelectionTick()
            viewModel.openPage(KeyboardPage.LETTERS)
        }) {
            Text(
                text = tr(arabic, "اضغط مطولًا على المسافة لتحريك المؤشر", "Touch and hold the space bar to move the cursor"),
                color = colors.textMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp)
            )
        }
    }
}

@Composable
private fun RowScope.EditTextKey(label: String, colors: SemoKeyboardColors, onClick: () -> Unit) {
    PressBox(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        onClick = onClick
    ) { pressed ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (pressed) colors.keyPressed else colors.key, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                color = colors.text,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RowScope.EditArrowKey(rotation: Float, colors: SemoKeyboardColors, onTick: () -> Unit) {
    RepeatKey(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
        onTick = onTick
    ) { pressed ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (pressed) colors.keyPressed else colors.keySpecial, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_tool_chevron),
                contentDescription = null,
                tint = colors.text,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(rotation)
            )
        }
    }
}

@Composable
internal fun clipPanelString(rtl: Boolean, id: Int): String {
    val base = LocalContext.current
    return remember(rtl, id) {
        val config = android.content.res.Configuration(base.resources.configuration)
        config.setLocale(java.util.Locale(if (rtl) "ar" else "en"))
        base.createConfigurationContext(config).getString(id)
    }
}
