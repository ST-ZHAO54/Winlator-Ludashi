package com.winlator.cmod.ui.theme

import com.winlator.cmod.ui.uiOptionLabel
import com.winlator.cmod.ui.uiStr
import android.R as AndroidR
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.ColorStateList
import android.os.Build
import android.view.View
import androidx.appcompat.widget.Toolbar
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.AbstractComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.preference.PreferenceManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.navigation.NavigationView
import com.winlator.cmod.R

enum class WinlatorThemeType(
    val id: String,
    private val nameKey: String,
    private val descriptionId: Int,
    val blurTheme: Boolean = false
) {
    FROSTED_DARK("frosted_dark", "Frosted Dark", R.string.ui_theme_frosted_dark_desc, true),
    CYBER_NEON("cyber_neon", "Cyber Neon", R.string.ui_theme_cyber_neon_desc, true),
    AURORA_LIGHT("aurora_light", "Aurora Light", R.string.ui_theme_aurora_light_desc, true),
    WHITE("white", "White", R.string.ui_bright_surfaces_with_dark_text),
    BLACK("black", "Black", R.string.ui_balanced_dark_theme_default),
    AMOLED("amoled", "AMOLED", R.string.ui_pure_black_background_for_oled_displays),
    BLUE("blue", "Blue", R.string.ui_dark_interface_with_cool_blue_accents),
    RED("red", "Red", R.string.ui_dark_interface_with_warm_red_accents),
    PURPLE("purple", "Purple", R.string.ui_dark_interface_with_rich_purple_accents);

    val displayName: String get() = uiOptionLabel(nameKey)
    val description: String get() = uiStr(descriptionId)

    /** The mirrored BlurHelper preset id, used by the legacy window/dialog styles. */
    val glassPresetId: String
        get() = when (this) {
            FROSTED_DARK -> "frosted_dark"
            CYBER_NEON -> "cyber_neon"
            AURORA_LIGHT, WHITE -> "aurora_light"
            else -> "frosted_dark"
        }

    companion object {
        fun fromId(id: String?): WinlatorThemeType = values().firstOrNull { it.id == id } ?: BLACK
    }
}

object WinlatorThemeManager {
    private const val PREF_KEY = "winlator_ui_theme"
    private val currentState = mutableStateOf(WinlatorThemeType.BLACK)
    private var initialized = false

    private fun ensureInitialized(context: Context) {
        if (initialized) return
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        val stored = prefs.getString(PREF_KEY, null)
        currentState.value = if (stored != null) {
            WinlatorThemeType.fromId(stored)
        } else {
            // Adopt a glass preset chosen before the themes were merged into one list.
            WinlatorThemeType.fromId(prefs.getString("app_theme", WinlatorThemeType.FROSTED_DARK.id))
        }
        initialized = true
    }

    @Composable
    fun currentTheme(): WinlatorThemeType {
        val context = LocalContext.current
        ensureInitialized(context)
        return currentState.value
    }

    fun currentTheme(context: Context): WinlatorThemeType {
        ensureInitialized(context)
        return currentState.value
    }

    fun setTheme(context: Context, theme: WinlatorThemeType) {
        ensureInitialized(context)
        val prefs = PreferenceManager.getDefaultSharedPreferences(context.applicationContext)
        prefs.edit()
            .putString(PREF_KEY, theme.id)
            .putString("app_theme", theme.glassPresetId)
            .apply()
        currentState.value = theme
    }
}

private val BlackColors = darkColorScheme(
    primary = Color(0xFFF4F4F6), onPrimary = Color(0xFF090A0D),
    primaryContainer = Color(0xFF303138), onPrimaryContainer = Color(0xFFF7F7F8),
    secondary = Color(0xFFC7C8CF), onSecondary = Color(0xFF111217),
    secondaryContainer = Color(0xFF24252B), onSecondaryContainer = Color(0xFFE7E7EA),
    background = Color(0xFF06070A), onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF101116), onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1C1D23), onSurfaceVariant = Color(0xFFA8A9B1),
    outline = Color(0xFF41434D), outlineVariant = Color(0xFF2A2B32),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val AmoledColors = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black,
    primaryContainer = Color(0xFF191919), onPrimaryContainer = Color.White,
    secondary = Color(0xFFD0D0D0), onSecondary = Color.Black,
    secondaryContainer = Color(0xFF101010), onSecondaryContainer = Color(0xFFECECEC),
    background = Color.Black, onBackground = Color(0xFFF7F7F7),
    surface = Color(0xFF050505), onSurface = Color(0xFFF7F7F7),
    surfaceVariant = Color(0xFF0D0D0D), onSurfaceVariant = Color(0xFFAAAAAA),
    outline = Color(0xFF383838), outlineVariant = Color(0xFF202020),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val WhiteColors = lightColorScheme(
    primary = Color(0xFF23252B), onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E3E8), onPrimaryContainer = Color(0xFF17191E),
    secondary = Color(0xFF555861), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE7E8EC), onSecondaryContainer = Color(0xFF26282E),
    background = Color(0xFFF5F6F8), onBackground = Color(0xFF18191D),
    surface = Color.White, onSurface = Color(0xFF18191D),
    surfaceVariant = Color(0xFFE8E9ED), onSurfaceVariant = Color(0xFF60636B),
    outline = Color(0xFF92959D), outlineVariant = Color(0xFFD1D3D8),
    error = Color(0xFFBA1A1A), onError = Color.White
)

private val BlueColors = darkColorScheme(
    primary = Color(0xFF82B8FF), onPrimary = Color(0xFF001B3A),
    primaryContainer = Color(0xFF173A63), onPrimaryContainer = Color(0xFFD5E7FF),
    secondary = Color(0xFFAFC9EA), onSecondary = Color(0xFF102033),
    secondaryContainer = Color(0xFF17283D), onSecondaryContainer = Color(0xFFD3E5FF),
    background = Color(0xFF050A12), onBackground = Color(0xFFF2F6FC),
    surface = Color(0xFF0C1320), onSurface = Color(0xFFF2F6FC),
    surfaceVariant = Color(0xFF121D2D), onSurfaceVariant = Color(0xFFA9B9CD),
    outline = Color(0xFF45617F), outlineVariant = Color(0xFF25384F),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val RedColors = darkColorScheme(
    primary = Color(0xFFFF8A8F), onPrimary = Color(0xFF3C0006),
    primaryContainer = Color(0xFF662128), onPrimaryContainer = Color(0xFFFFDADB),
    secondary = Color(0xFFE7B7BA), onSecondary = Color(0xFF301416),
    secondaryContainer = Color(0xFF432326), onSecondaryContainer = Color(0xFFFFDADB),
    background = Color(0xFF0C0607), onBackground = Color(0xFFFFF2F2),
    surface = Color(0xFF160B0D), onSurface = Color(0xFFFFF2F2),
    surfaceVariant = Color(0xFF241214), onSurfaceVariant = Color(0xFFCDB0B2),
    outline = Color(0xFF74454A), outlineVariant = Color(0xFF45292C),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val PurpleColors = darkColorScheme(
    primary = Color(0xFFD0BCFF), onPrimary = Color(0xFF381E72),
    primaryContainer = Color(0xFF4F378B), onPrimaryContainer = Color(0xFFEADDFF),
    secondary = Color(0xFFCCC2DC), onSecondary = Color(0xFF332D41),
    secondaryContainer = Color(0xFF4A4458), onSecondaryContainer = Color(0xFFE8DEF8),
    background = Color(0xFF0E0A13), onBackground = Color(0xFFE9E1EC),
    surface = Color(0xFF17111E), onSurface = Color(0xFFE9E1EC),
    surfaceVariant = Color(0xFF241C2D), onSurfaceVariant = Color(0xFFCCC2DC),
    outline = Color(0xFF958DA0), outlineVariant = Color(0xFF494151),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val FrostedDarkColors = darkColorScheme(
    primary = Color(0xFF4DA6FF), onPrimary = Color(0xFF001B3A),
    primaryContainer = Color(0xFF173A63), onPrimaryContainer = Color(0xFFD5E7FF),
    secondary = Color(0xFF9FB6D0), onSecondary = Color(0xFF102033),
    secondaryContainer = Color(0xFF1C2733), onSecondaryContainer = Color(0xFFD3E5FF),
    background = Color(0xFF0B0E14), onBackground = Color(0xFFF2F6FC),
    surface = Color(0xFF12141A), onSurface = Color(0xFFF2F6FC),
    surfaceVariant = Color(0xFF1B1E26), onSurfaceVariant = Color(0xFFA9B4C4),
    outline = Color(0xFF3A414F), outlineVariant = Color(0xFF232833),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val CyberNeonColors = darkColorScheme(
    primary = Color(0xFF00E5FF), onPrimary = Color(0xFF00363D),
    primaryContainer = Color(0xFF0A3E46), onPrimaryContainer = Color(0xFFB6F4FF),
    secondary = Color(0xFFFF2A85), onSecondary = Color(0xFF3D0020),
    secondaryContainer = Color(0xFF3B1030), onSecondaryContainer = Color(0xFFFFD9E6),
    background = Color(0xFF120B24), onBackground = Color(0xFFF2E9FF),
    surface = Color(0xFF1A1230), onSurface = Color(0xFFF2E9FF),
    surfaceVariant = Color(0xFF241A3E), onSurfaceVariant = Color(0xFFC5B6E6),
    outline = Color(0xFF4A3A6B), outlineVariant = Color(0xFF2C2147),
    error = Color(0xFFFFB4AB), onError = Color(0xFF690005)
)

private val AuroraLightColors = lightColorScheme(
    primary = Color(0xFF0066CC), onPrimary = Color.White,
    primaryContainer = Color(0xFFD6E7FA), onPrimaryContainer = Color(0xFF0A2E52),
    secondary = Color(0xFF4A6B8A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0ECF7), onSecondaryContainer = Color(0xFF17324B),
    background = Color(0xFFEAF1F8), onBackground = Color(0xFF1A1D21),
    surface = Color(0xFFF4F7FA), onSurface = Color(0xFF1A1D21),
    surfaceVariant = Color(0xFFE3EAF2), onSurfaceVariant = Color(0xFF4F5B67),
    outline = Color(0xFF8A98A8), outlineVariant = Color(0xFFCFD8E3),
    error = Color(0xFFBA1A1A), onError = Color.White
)

internal fun winlatorColorScheme(theme: WinlatorThemeType): ColorScheme = when (theme) {
    WinlatorThemeType.FROSTED_DARK -> FrostedDarkColors
    WinlatorThemeType.CYBER_NEON -> CyberNeonColors
    WinlatorThemeType.AURORA_LIGHT -> AuroraLightColors
    WinlatorThemeType.WHITE -> WhiteColors
    WinlatorThemeType.BLACK -> BlackColors
    WinlatorThemeType.AMOLED -> AmoledColors
    WinlatorThemeType.BLUE -> BlueColors
    WinlatorThemeType.RED -> RedColors
    WinlatorThemeType.PURPLE -> PurpleColors
}

internal val WinlatorTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 38.sp, lineHeight = 44.sp, letterSpacing = (-0.6).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 23.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp)
)

internal val WinlatorShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp), small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp), large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp)
)

@Composable
fun WinlatorTheme(content: @Composable () -> Unit) {
    com.winlator.cmod.ui.UiStrings.install(LocalContext.current)
    val theme = WinlatorThemeManager.currentTheme()
    val colors = winlatorColorScheme(theme)
    ConfigureComposeHostFocus()
    HideSystemBars(theme)
    ApplyLegacyChrome(theme, colors)
    MaterialTheme(colorScheme = colors, typography = WinlatorTypography, shapes = WinlatorShapes) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            contentColor = MaterialTheme.colorScheme.onBackground
        ) {
            key(LocalConfiguration.current.locales.toLanguageTags()) { content() }
        }
    }
}

@Composable
fun WinZTheme(content: @Composable () -> Unit) = WinlatorTheme(content)

@Composable
private fun ConfigureComposeHostFocus() {
    val owner = LocalView.current
    DisposableEffect(owner) {
        val previousHighlight = owner.defaultFocusHighlightEnabled
        owner.defaultFocusHighlightEnabled = false
        val host = owner.parent as? AbstractComposeView
        val previousHostFocusable = host?.focusable
        val previousHostTouchFocus = host?.isFocusableInTouchMode
        val previousHostHighlight = host?.defaultFocusHighlightEnabled
        val previousDescendantFocus = host?.descendantFocusability
        val previousAccessibility = host?.importantForAccessibility
        host?.apply {
            isFocusableInTouchMode = false
            isFocusable = false
            descendantFocusability = android.view.ViewGroup.FOCUS_AFTER_DESCENDANTS
            defaultFocusHighlightEnabled = false
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        onDispose {
            owner.defaultFocusHighlightEnabled = previousHighlight
            host?.apply {
                isFocusableInTouchMode = previousHostTouchFocus!!
                focusable = previousHostFocusable!!
                descendantFocusability = previousDescendantFocus!!
                defaultFocusHighlightEnabled = previousHostHighlight!!
                importantForAccessibility = previousAccessibility!!
            }
        }
    }
}

@Composable
private fun HideSystemBars(theme: WinlatorThemeType) {
    val activity = LocalContext.current.findActivity()
    val colors = winlatorColorScheme(theme)
    DisposableEffect(activity, theme) {
        val window = activity?.window
        if (window != null) {
            WindowCompat.setDecorFitsSystemWindows(window, false)
            window.statusBarColor = colors.background.toArgb()
            window.navigationBarColor = colors.background.toArgb()
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            val light = theme == WinlatorThemeType.WHITE || theme == WinlatorThemeType.AURORA_LIGHT
            controller.isAppearanceLightStatusBars = light
            controller.isAppearanceLightNavigationBars = light
        }
        onDispose { }
    }
}

@Composable
private fun ApplyLegacyChrome(theme: WinlatorThemeType, colors: ColorScheme) {
    val activity = LocalContext.current.findActivity()
    DisposableEffect(activity, theme, colors) {
        activity?.let { host ->
            val background = colors.background.toArgb()
            val surface = colors.surface.toArgb()
            val onSurface = colors.onSurface.toArgb()
            val density = host.resources.displayMetrics.density

            // Blur themes sit on a rich two-tone gradient so translucent glass has colour to pick up.
            val baseBackground = when (theme) {
                WinlatorThemeType.FROSTED_DARK -> android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF0B0E14.toInt(), 0xFF1A2232.toInt()))
                WinlatorThemeType.CYBER_NEON -> android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFF120B24.toInt(), 0xFF24113B.toInt()))
                WinlatorThemeType.AURORA_LIGHT -> android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                    intArrayOf(0xFFEAF1F8.toInt(), 0xFFDCE8F5.toInt()))
                else -> null
            }
            fun paintBackground(view: View?) {
                if (view == null) return
                if (baseBackground != null) view.background = baseBackground.constantState?.newDrawable()?.mutate()
                else view.setBackgroundColor(background)
            }

            paintBackground(host.window.decorView)
            paintBackground(host.findViewById<DrawerLayout>(R.id.DrawerLayout))
            host.findViewById<DrawerLayout>(R.id.DrawerLayout)?.takeIf { it.childCount > 0 }?.let {
                paintBackground(it.getChildAt(0))
            }
            paintBackground(host.findViewById<View>(R.id.FLFragmentContainer))

            val toolbar = host.findViewById<Toolbar>(R.id.Toolbar)
            toolbar?.setBackgroundColor(if (baseBackground != null) android.graphics.Color.TRANSPARENT else surface)
            toolbar?.setTitleTextColor(onSurface)
            toolbar?.navigationIcon = toolbar?.navigationIcon?.mutate()?.apply { setTint(onSurface) }
            toolbar?.menu?.let { menu ->
                for (i in 0 until menu.size()) {
                    menu.getItem(i).icon?.mutate()?.setTint(onSurface)
                }
            }

            val selectedStates = arrayOf(
                intArrayOf(AndroidR.attr.state_checked),
                intArrayOf()
            )
            val navColors = intArrayOf(colors.primary.toArgb(), colors.onSurfaceVariant.toArgb())
            val tint = ColorStateList(selectedStates, navColors)

            val backdrop = host.findViewById<com.winlator.cmod.ui.GlassBackdropView>(R.id.BottomGlassBackdrop)
            host.findViewById<BottomNavigationView>(R.id.BottomNavigation)?.let { bottom ->
                if (theme.blurTheme) {
                    val glass = android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
                        intArrayOf(withAlpha(surface, 0xC4), withAlpha(surface, 0xA6)))
                    glass.cornerRadius = 25f * density
                    glass.setStroke((1f * density).toInt(), 0x33FFFFFF)
                    ViewCompat.setBackgroundTintList(bottom, null)
                    bottom.background = glass

                    if (backdrop != null) {
                        backdrop.tag = theme.blurTheme
                        val radius = com.winlator.cmod.ui.BlurHelper.getBlurRadius(host)
                        backdrop.setSource(host.findViewById(R.id.FLFragmentContainer))
                        backdrop.setBlurRadius(radius * density)
                        backdrop.visibility = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                            com.winlator.cmod.ui.BlurHelper.isBlurEnabled(host)) View.VISIBLE else View.GONE
                        val outline = android.graphics.drawable.GradientDrawable()
                        outline.cornerRadius = 25f * density
                        outline.setColor(android.graphics.Color.TRANSPARENT)
                        backdrop.background = outline
                        backdrop.clipToOutline = true
                    }
                } else {
                    if (backdrop != null) {
                        backdrop.tag = false
                        backdrop.visibility = View.GONE
                    }
                    bottom.setBackgroundResource(R.drawable.ui_bottom_nav_shell)
                    ViewCompat.setBackgroundTintList(bottom, ColorStateList.valueOf(surface))
                }
                bottom.itemIconTintList = tint
                bottom.itemTextColor = tint
                bottom.itemRippleColor = ColorStateList.valueOf(colors.primary.copy(alpha = 0.14f).toArgb())
            }

            host.findViewById<NavigationView>(R.id.NavigationView)?.let { drawer ->
                drawer.setBackgroundColor(surface)
                drawer.itemIconTintList = tint
                drawer.itemTextColor = ColorStateList.valueOf(onSurface)
            }
        }
        onDispose { }
    }
}

private fun withAlpha(color: Int, alpha: Int): Int =
    (color and 0x00FFFFFF) or ((alpha.coerceIn(0, 255)) shl 24)

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
