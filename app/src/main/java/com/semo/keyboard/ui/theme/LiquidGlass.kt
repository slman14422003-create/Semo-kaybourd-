package com.semo.keyboard.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import com.semo.keyboard.domain.model.BlurHighlight
import com.semo.keyboard.domain.model.BlurSource
import com.semo.keyboard.domain.model.KeyboardTheme
import com.semo.keyboard.domain.model.KeyboardUiState

/**
 * Theme KeyboardTheme.LIQUID ("Liquid Glass"). Everything for it lives in this file; the only hooks in older code are
 * the enum entry, the colour `when` branch, the FrostSpec.liquid flag and three lines in KeyboardScreen.
 *
 * What is real and what is imitated:
 * - Real: the blur of whatever app is behind the keyboard. It is the system's cross-window blur
 *   (Window.setBackgroundBlurRadius, already wired through KeyboardScreen -> onBlur -> SemoKeyboardService.applyBlur),
 *   so it works over every app and cannot be refused by them.
 * - Imitated: refraction. An input method window cannot read the pixels of another app, so the lens effect of the
 *   phone project's glass engine cannot be applied to the app below. The look is built from a translucent tint, a
 *   specular rim, a top sheen, an inner shade and a press swell instead.
 */
internal const val LIQUID_BLUR_DP = 30

/** Dark: nearly clear panel, keys are white veils of 20 % / 10 % so the blurred app shows through. */
internal val LiquidGlassDarkColors = SemoKeyboardColors(
    panel = Color(0xFF0C1016),
    key = Color(0x33FFFFFF),
    keyPressed = Color(0x61FFFFFF),
    keySpecial = Color(0x1AFFFFFF),
    keyAccent = Color(0xFF0A84FF),
    text = Color.White,
    textMuted = Color(0xB3FFFFFF),
    textOnAccent = Color.White,
    keyShadow = Color(0x24000000),
    chip = Color(0x33FFFFFF),
    shiftActive = Color(0xE6FFFFFF),
    onShiftActive = Color.Black,
    bubble = Color(0xF22B313C),
    divider = Color(0x1AFFFFFF),
    suggestion = Color(0xFFF2F3F5)
)

/** Light: milky glass, keys are white veils of 55 % / 30 %. */
internal val LiquidGlassLightColors = SemoKeyboardColors(
    panel = Color(0xFFEEF2F8),
    key = Color(0x8CFFFFFF),
    keyPressed = Color(0xD9FFFFFF),
    keySpecial = Color(0x4DFFFFFF),
    keyAccent = Color(0xFF007AFF),
    text = Color(0xFF111114),
    textMuted = Color(0xFF5B6270),
    textOnAccent = Color.White,
    keyShadow = Color(0x2E6B7488),
    chip = Color(0x8CFFFFFF),
    shiftActive = Color.White,
    onShiftActive = Color.Black,
    bubble = Color(0xF5FFFFFF),
    divider = Color(0x14000000),
    suggestion = Color(0xFF1C1C1E)
)

/**
 * Applied to the UI state in KeyboardScreen only, so the stored settings and the blur settings pages are untouched.
 * With the system blur on, the panel is a thin tint (30 %); without it (Android before 12, battery saver, a device
 * that disabled window blur) the panel becomes nearly solid so the keys stay readable.
 */
fun KeyboardUiState.withLiquidGlass(systemBlur: Boolean): KeyboardUiState {
    if (keyboardTheme != KeyboardTheme.LIQUID) return this
    return copy(
        blurEnabled = systemBlur,
        blurSource = BlurSource.WINDOW,
        blurRadius = LIQUID_BLUR_DP,
        blurKeys = true,
        blurBorder = 0.5f,
        blurSheen = 0.5f,
        blurEdgeWidth = 1.1f,
        blurHighlight = BlurHighlight.WHITE,
        glassOpacity = 1f,
        panelOpacity = if (systemBlur) 0.30f else 0.92f
    )
}

/**
 * Drawn on top of a key's fill (after drawFrostKey): top sheen, inner shade at the bottom for thickness, a specular
 * rim that is bright at the top-left and bottom-right corners, a dark hairline in light mode, and a glow while pressed.
 */
internal fun DrawScope.drawLiquidKey(radiusPx: Float, dark: Boolean, pressed: Boolean) {
    val w = size.width
    val h = size.height
    if (w <= 2f || h <= 2f) return
    val corner = CornerRadius(radiusPx)

    drawRoundRect(
        brush = Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (dark) 0.20f else 0.55f),
            0.5f to Color.Transparent
        ),
        cornerRadius = corner
    )
    drawRoundRect(
        brush = Brush.verticalGradient(
            0.62f to Color.Transparent,
            1f to Color.Black.copy(alpha = if (dark) 0.18f else 0.07f)
        ),
        cornerRadius = corner
    )

    val stroke = 1.2f * density
    val hi = if (dark) 0.55f else 0.95f
    val lo = if (dark) 0.06f else 0.14f
    val rim = Brush.linearGradient(
        0f to Color.White.copy(alpha = hi),
        0.32f to Color.White.copy(alpha = lo),
        0.68f to Color.White.copy(alpha = lo),
        1f to Color.White.copy(alpha = hi * 0.7f),
        start = Offset(0f, 0f),
        end = Offset(w, h)
    )
    drawRoundRect(
        brush = rim,
        topLeft = Offset(stroke / 2f, stroke / 2f),
        size = Size(w - stroke, h - stroke),
        cornerRadius = corner,
        style = Stroke(width = stroke)
    )
    if (!dark) {
        val hair = 0.8f * density
        drawRoundRect(
            color = Color(0xFF1C1C1E).copy(alpha = 0.07f),
            topLeft = Offset(hair / 2f, hair / 2f),
            size = Size(w - hair, h - hair),
            cornerRadius = corner,
            style = Stroke(width = hair)
        )
    }
    if (pressed) {
        drawRoundRect(
            color = Color.White.copy(alpha = if (dark) 0.12f else 0.25f),
            cornerRadius = corner
        )
    }
}

/** The key swells slightly under the finger and springs back, like the glass buttons of the phone project. */
@Composable
fun Modifier.liquidPress(pressed: Boolean): Modifier {
    val s by animateFloatAsState(
        targetValue = if (pressed) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 650f),
        label = "liquidPress"
    )
    return this.graphicsLayer {
        scaleX = s
        scaleY = s
    }
}
