package com.zhao.pocketdeck.ui.handheld

import android.os.Build
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider

/** Visual theme configuration shared across all handheld OS screens and sheets. */
@Immutable
data class HandheldVisualConfig(
    val accentPreset: String = ACCENT_AUTO,
    val blurLevel: Int = 1,          // 0 = soft, 1 = medium, 2 = strong
    val glassOpacity: Float = 0.56f  // 0.35f .. 0.85f
) {
    companion object {
        const val PREF_ACCENT = "handheld_accent_preset"
        const val PREF_BLUR_LEVEL = "handheld_blur_level"
        const val PREF_GLASS_OPACITY = "handheld_glass_opacity"

        const val ACCENT_AUTO = "auto"
        const val ACCENT_ICE = "ice"
        const val ACCENT_EMERALD = "emerald"
        const val ACCENT_AMBER = "amber"
        const val ACCENT_VIOLET = "violet"
        const val ACCENT_ROSE = "rose"

        val ACCENT_PRESETS: List<Pair<String, String>> = listOf(
            ACCENT_AUTO to "跟随封面",
            ACCENT_ICE to "冰川蓝",
            ACCENT_EMERALD to "翡翠绿",
            ACCENT_AMBER to "琥珀橙",
            ACCENT_VIOLET to "星云紫",
            ACCENT_ROSE to "珊瑚粉"
        )

        fun resolveAccent(preset: String, coverAccent: Color?): Color = when (preset) {
            ACCENT_ICE -> Color(0xFF66B2FF)
            ACCENT_EMERALD -> Color(0xFF5CE0A0)
            ACCENT_AMBER -> Color(0xFFFFB74D)
            ACCENT_VIOLET -> Color(0xFFB388FF)
            ACCENT_ROSE -> Color(0xFFFF7EB6)
            else -> coverAccent ?: Color(0xFF66B2FF)
        }
    }
}

/** Shared shapes and frosted-glass surface modifiers for the unified handheld OS UI. */
object HandheldGlass {
    val CardShape = RoundedCornerShape(28.dp)
    val InnerCardShape = RoundedCornerShape(22.dp)
    val PanelShape = RoundedCornerShape(26.dp)
    val PillShape = RoundedCornerShape(999.dp)
    val KeycapShape = RoundedCornerShape(8.dp)
    val ActionButtonShape = RoundedCornerShape(18.dp)
    val InputShape = RoundedCornerShape(16.dp)

    /** Blur radius applied to underlying UI when any transparent modal or overlay is open. */
    fun modalBlurDp(blurLevel: Int): Dp = when (blurLevel.coerceIn(0, 2)) {
        0 -> 14.dp
        2 -> 28.dp
        else -> 20.dp
    }
}

/** Applies native Android 12+ blur-behind to Compose Dialog/AlertDialog windows safely. */
@Composable
fun ApplyDialogBlurBehind(blurRadiusPx: Int = 52) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val view = LocalView.current
    DisposableEffect(view, blurRadiusPx) {
        val window = (view.parent as? DialogWindowProvider)?.window
        if (window != null) {
            runCatching {
                window.addFlags(WindowManager.LayoutParams.FLAG_BLUR_BEHIND)
                val lp = window.attributes
                lp.blurBehindRadius = blurRadiusPx
                window.attributes = lp
            }
        }
        onDispose {}
    }
}

/** Translucent frosted-glass surface with specular top-left rim light. */
fun Modifier.glassSurface(
    shape: Shape = HandheldGlass.PillShape,
    fillColor: Color = Color(0xFF141822),
    fillAlpha: Float = 0.56f,
    topHighlightAlpha: Float = 0.30f,
    bottomBorderAlpha: Float = 0.08f,
    borderWidth: Dp = 1.dp,
    accentTint: Color? = null
): Modifier {
    val clampedFill = fillAlpha.coerceIn(0.18f, 0.92f)
    val topColor = if (accentTint != null) {
        accentTint.copy(alpha = topHighlightAlpha.coerceAtLeast(0.32f))
    } else {
        Color.White.copy(alpha = topHighlightAlpha)
    }
    val bottomColor = Color.White.copy(alpha = bottomBorderAlpha)
    val fillBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = (clampedFill * 0.17f).coerceAtMost(0.15f)),
            fillColor.copy(alpha = clampedFill),
            fillColor.copy(alpha = (clampedFill + 0.12f).coerceAtMost(0.90f))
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

/** High-contrast accent glass surface for active tabs and primary actions. */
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
                Color.White.copy(alpha = 0.60f),
                accent.copy(alpha = 0.25f)
            )
        ),
        shape = shape
    )
