package com.winlator.cmod.ui.handheld

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Shared shapes and frosted-glass surface modifiers for the handheld launcher. */
object HandheldGlass {
    val CardShape = RoundedCornerShape(28.dp)
    val InnerCardShape = RoundedCornerShape(22.dp)
    val PanelShape = RoundedCornerShape(26.dp)
    val PillShape = RoundedCornerShape(999.dp)
    val KeycapShape = RoundedCornerShape(8.dp)
    val ActionButtonShape = RoundedCornerShape(18.dp)
}

/**
 * Translucent frosted-glass surface with a specular top-left border highlight
 * so capsules, buttons, and modal panels stand out cleanly over the blurred cover backdrop.
 */
fun Modifier.glassSurface(
    shape: Shape = HandheldGlass.PillShape,
    fillColor: Color = Color(0xFF141822),
    fillAlpha: Float = 0.56f,
    topHighlightAlpha: Float = 0.30f,
    bottomBorderAlpha: Float = 0.08f,
    borderWidth: Dp = 1.dp,
    accentTint: Color? = null
): Modifier {
    val topColor = if (accentTint != null) {
        accentTint.copy(alpha = topHighlightAlpha.coerceAtLeast(0.32f))
    } else {
        Color.White.copy(alpha = topHighlightAlpha)
    }
    val bottomColor = Color.White.copy(alpha = bottomBorderAlpha)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (fillAlpha * 0.16f).coerceAtMost(0.14f)),
            fillColor.copy(alpha = fillAlpha),
            fillColor.copy(alpha = (fillAlpha + 0.10f).coerceAtMost(0.88f))
        )
    )
    return this
        .clip(shape)
        .background(fillBrush)
        .border(
            width = borderWidth,
            brush = Brush.linearGradient(colors = listOf(topColor, bottomColor)),
            shape = shape
        )
}

/** High-contrast accent glass button (used for primary Launch action and active filter pill). */
fun Modifier.accentGlassSurface(
    accent: Color,
    shape: Shape = HandheldGlass.PillShape,
    borderWidth: Dp = 1.2.dp
): Modifier = this
    .clip(shape)
    .background(
        Brush.horizontalGradient(
            colors = listOf(
                accent.copy(alpha = 0.92f),
                accent.copy(alpha = 0.68f)
            )
        )
    )
    .border(
        width = borderWidth,
        brush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.58f),
                accent.copy(alpha = 0.25f)
            )
        ),
        shape = shape
    )
