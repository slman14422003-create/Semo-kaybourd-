package com.semo.keyboard.ui.settings

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import com.semo.keyboard.ui.appString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.semo.keyboard.R
import com.semo.keyboard.data.SettingsRepository
import com.semo.keyboard.domain.model.KeyboardTheme
import com.semo.keyboard.domain.model.SemoSettings
import com.semo.keyboard.domain.model.ThemeMode
import com.semo.keyboard.ui.anim.IosEaseInOut
import com.semo.keyboard.ui.theme.SemoKeyboardColors
import com.semo.keyboard.ui.theme.SemoPalette
import com.semo.keyboard.ui.theme.semoColors
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Brush
import com.semo.keyboard.domain.model.ThemeTweaks
import com.semo.keyboard.ui.theme.keyMetrics
import kotlin.math.roundToInt

@StringRes
internal fun themeNameRes(theme: KeyboardTheme): Int = when (theme) {
    KeyboardTheme.IOS -> R.string.theme_ios
    KeyboardTheme.IOS27 -> R.string.theme_ios27
    KeyboardTheme.MIDNIGHT -> R.string.theme_midnight
    KeyboardTheme.OCEAN -> R.string.theme_ocean
    KeyboardTheme.FOREST -> R.string.theme_forest
    KeyboardTheme.ROSE -> R.string.theme_rose
    KeyboardTheme.SUNSET -> R.string.theme_sunset
    KeyboardTheme.LAVENDER -> R.string.theme_lavender
    KeyboardTheme.GRAPHITE -> R.string.theme_graphite
    KeyboardTheme.MINT -> R.string.theme_mint
    KeyboardTheme.IOS27_ORIGINAL -> R.string.theme_ios27_original
}

@Composable
private fun animatedColor(target: Color): Color =
    animateColorAsState(target, tween(320, easing = IosEaseInOut), label = "themeColor").value

@Composable
internal fun ThemePickerBlock(repo: SettingsRepository, settings: SemoSettings) {
    val scope = rememberCoroutineScope()
    val dark = when (settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            KeyboardTheme.entries.forEach { theme ->
                ThemeCard(
                    theme = theme,
                    colors = semoColors(settings.style, dark, theme),
                    selected = theme == settings.keyboardTheme,
                    onClick = { scope.launch { repo.setKeyboardTheme(theme) } }
                )
            }
        }
    }
}

@Composable
internal fun settingsIsDark(settings: SemoSettings): Boolean = when (settings.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
internal fun ThemeLivePreview(settings: SemoSettings, tweaks: ThemeTweaks) {
    val dark = settingsIsDark(settings)
    val colors = remember(settings.style, dark, settings.keyboardTheme, tweaks) {
        semoColors(settings.style, dark, settings.keyboardTheme, tweaks)
    }
    val metrics = remember(settings.style, settings.size, settings.keySpacing, settings.keyboardTheme) {
        keyMetrics(settings.style, settings.size, 360f, settings.keySpacing, 1f, settings.keyboardTheme)
    }
    val keyHeight = (metrics.keyHeight.value * 0.74f).dp
    val gap = metrics.keySpacing
    val shape = RoundedCornerShape(metrics.keyRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.panel)
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(26.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(R.string.preview_sample_1, R.string.preview_sample_2, R.string.preview_sample_3).forEachIndexed { i, res ->
                if (i > 0) Box(Modifier.width(1.dp).height(16.dp).background(colors.divider))
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(appString(res), color = colors.suggestion, fontSize = 14.sp)
                }
            }
        }
        PreviewLetters("qwertyuiop", colors, keyHeight, gap, shape)
        PreviewLetters("asdfghjkl", colors, keyHeight, gap, shape, 0.5f)
        Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
            PreviewKey("\u21E7", 1.5f, colors.keySpecial, colors.text, keyHeight, shape)
            "zxcvbnm".forEach { PreviewKey(it.toString(), 1f, colors.key, colors.text, keyHeight, shape) }
            PreviewKey("\u232B", 1.5f, colors.keySpecial, colors.text, keyHeight, shape)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
            PreviewKey(appString(R.string.preview_key_123), 1.6f, colors.keySpecial, colors.text, keyHeight, shape)
            PreviewKey("", 5f, colors.key, colors.text, keyHeight, shape)
            PreviewKey(appString(R.string.preview_key_return), 2.2f, colors.keyAccent, colors.textOnAccent, keyHeight, shape)
        }
    }
}

@Composable
private fun PreviewLetters(letters: String, colors: SemoKeyboardColors, height: androidx.compose.ui.unit.Dp, gap: androidx.compose.ui.unit.Dp, shape: RoundedCornerShape, edge: Float = 0f) {
    Row(horizontalArrangement = Arrangement.spacedBy(gap), modifier = Modifier.fillMaxWidth()) {
        if (edge > 0f) Spacer(Modifier.weight(edge))
        letters.forEach { PreviewKey(it.toString(), 1f, colors.key, colors.text, height, shape) }
        if (edge > 0f) Spacer(Modifier.weight(edge))
    }
}

@Composable
private fun RowScope.PreviewKey(label: String, weight: Float, bg: Color, fg: Color, height: androidx.compose.ui.unit.Dp, shape: RoundedCornerShape) {
    Box(
        modifier = Modifier.weight(weight).height(height).clip(shape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (label.isNotEmpty()) Text(label, color = fg, fontSize = 15.sp)
    }
}

private fun signedLabel(v: Int): String = if (v > 0) "+$v" else v.toString()

@Composable
internal fun ThemeTweaksBlock(tweaks: ThemeTweaks, onChange: (ThemeTweaks) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        SliderRow(
            title = appString(R.string.tweak_depth),
            valueLabel = signedLabel(tweaks.depth),
            value = tweaks.depth.toFloat(),
            range = -100f..100f,
            steps = 0,
            onChange = { onChange(tweaks.copy(depth = it.roundToInt())) },
            onFinish = {}
        )
        SliderRow(
            title = appString(R.string.tweak_key_tone),
            valueLabel = signedLabel(tweaks.keyTone),
            value = tweaks.keyTone.toFloat(),
            range = -100f..100f,
            steps = 0,
            onChange = { onChange(tweaks.copy(keyTone = it.roundToInt())) },
            onFinish = {}
        )
        SliderRow(
            title = appString(R.string.tweak_hue),
            valueLabel = if (tweaks.hue < 0) appString(R.string.tweak_hue_theme) else "${tweaks.hue}\u00B0",
            value = if (tweaks.hue < 0) 0f else if (tweaks.hue == 0) 360f else tweaks.hue.toFloat(),
            range = 0f..360f,
            steps = 0,
            onChange = {
                val r = it.roundToInt()
                onChange(tweaks.copy(hue = if (r <= 0) -1 else r % 360))
            },
            onFinish = {}
        )
        val rainbow = remember { Brush.horizontalGradient((0..6).map { Color.hsv(it * 60f, 0.85f, 1f) }) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(rainbow)
        )
        SliderRow(
            title = appString(R.string.tweak_tint),
            valueLabel = "${tweaks.tint}%",
            value = tweaks.tint.toFloat(),
            range = 0f..100f,
            steps = 0,
            onChange = { onChange(tweaks.copy(tint = it.roundToInt())) },
            onFinish = {}
        )
        Text(
            text = appString(R.string.tweak_reset),
            color = SemoPalette.Accent,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .clickable(enabled = !tweaks.isDefault) { onChange(ThemeTweaks()) }
        )
    }
}

@Composable
private fun ThemeCard(theme: KeyboardTheme, colors: SemoKeyboardColors, selected: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(
        if (selected) 1.04f else 1f,
        spring(dampingRatio = 0.8f, stiffness = 420f),
        label = "themeCardScale"
    )
    val ring = animatedColor(if (selected) colors.keyAccent else SemoPalette.Stroke)
    Column(
        modifier = Modifier
            .width(92.dp)
            .scale(scale)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 92.dp, height = 66.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(colors.panel)
                .border(BorderStroke(if (selected) 2.dp else 1.dp, ring), RoundedCornerShape(14.dp))
                .padding(6.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                repeat(2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        repeat(6) { Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(3.dp)).background(colors.key)) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Box(Modifier.weight(1.2f).height(12.dp).clip(RoundedCornerShape(3.dp)).background(colors.keySpecial))
                    Box(Modifier.weight(3f).height(12.dp).clip(RoundedCornerShape(3.dp)).background(colors.key))
                    Box(Modifier.weight(1.6f).height(12.dp).clip(RoundedCornerShape(3.dp)).background(colors.keyAccent))
                }
            }
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(16.dp)
                        .background(colors.keyAccent, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text("✓", color = colors.textOnAccent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Text(
            text = appString(themeNameRes(theme)),
            color = if (selected) SemoPalette.TextPrimary else SemoPalette.TextSecondary,
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}
