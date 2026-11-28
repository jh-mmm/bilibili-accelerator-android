package io.github.jh_mmm.biliaccelerator.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

// Brand accent colors (decorative / large accents)
val BiliBlue = Color(0xFF00AEEC)
val BiliPink = Color(0xFFFB7299)

// WCAG AA (>= 4.5:1) accessible brand primary/secondary tokens for text & UI controls
val BiliBlueTextLight = Color(0xFF006D99)
val BiliBlueTextDark = Color(0xFF56CEFF)
val BiliPinkTextLight = Color(0xFFB82E58)
val BiliPinkTextDark = Color(0xFFFFB0C7)

// Legacy constant aliases kept with WCAG-safe light defaults for compatibility
val TagPcdn = Color(0xFFC62828)
val TagMcdn = Color(0xFFB45309)
val TagUpos = Color(0xFF1E7E34)
val TagSched = Color(0xFF006D99)
val TagMoss = Color(0xFF7B1FA2)
val TagBtr = Color(0xFF6A1B9A)
val TagBtrFailover = Color(0xFFB84A00)

// Miuix / HyperOS Colors (WCAG AA compliant contrast on card & page surfaces)
val MiuixLightBackground = Color(0xFFF4F5F7)
val MiuixLightCard = Color(0xFFFFFFFF)
val MiuixLightTextPrimary = Color(0xFF191919)
val MiuixLightTextSecondary = Color(0xFF595D66)
val MiuixLightDivider = Color(0xFFD8DCE2)

val MiuixDarkBackground = Color(0xFF101010)
val MiuixDarkCard = Color(0xFF1E1E20)
val MiuixDarkTextPrimary = Color(0xFFF2F2F2)
val MiuixDarkTextSecondary = Color(0xFFA8ABB2)
val MiuixDarkDivider = Color(0xFF34363C)

@Immutable
data class AcceleratorSemanticColors(
    val brandMetric: Color,
    val pcdn: Color,
    val mcdn: Color,
    val upos: Color,
    val sched: Color,
    val moss: Color,
    val btr: Color,
    val btrFailover: Color,
    val activeEffectiveContainer: Color,
    val activeEffectiveBadgeBg: Color,
    val activeEffectiveBadgeText: Color,
    val activeEffectiveWatermark: Color,
    val activeHeartbeatContainer: Color,
    val activeHeartbeatBadgeBg: Color,
    val activeHeartbeatBadgeText: Color,
    val activeHeartbeatWatermark: Color,
    val inactiveContainer: Color,
    val inactiveBadgeBg: Color,
    val inactiveBadgeText: Color,
    val inactiveWatermark: Color,
    val heroTitle: Color,
    val heroSubtitle: Color,
    val heroMeta: Color,
    val sliderTrackBg: Color,
    val sliderTrackBgDisabled: Color,
    val sliderTrackBorder: Color,
    val sliderThumbBorder: Color
)

private val LightSemanticColors = AcceleratorSemanticColors(
    brandMetric = BiliBlueTextLight,
    pcdn = Color(0xFFC62828),
    mcdn = Color(0xFFB45309),
    upos = Color(0xFF1E7E34),
    sched = Color(0xFF006D99),
    moss = Color(0xFF7B1FA2),
    btr = Color(0xFF6A1B9A),
    btrFailover = Color(0xFFB84A00),
    activeEffectiveContainer = Color(0xFFE2F8E7),
    activeEffectiveBadgeBg = Color(0xFFC2EFCF),
    activeEffectiveBadgeText = Color(0xFF0B6B36),
    activeEffectiveWatermark = Color(0xFF1B8A4B),
    activeHeartbeatContainer = Color(0xFFE1F4FD),
    activeHeartbeatBadgeBg = Color(0xFFC2E7FA),
    activeHeartbeatBadgeText = Color(0xFF005F87),
    activeHeartbeatWatermark = Color(0xFF0073A3),
    inactiveContainer = Color(0xFFFCECEC),
    inactiveBadgeBg = Color(0xFFF9D2D2),
    inactiveBadgeText = Color(0xFFB3261E),
    inactiveWatermark = Color(0xFFC62828),
    heroTitle = Color(0xFF14171A),
    heroSubtitle = Color(0xFF2D333B),
    heroMeta = Color(0xFF3E454E),
    sliderTrackBg = Color(0xFFD8DCE2),
    sliderTrackBgDisabled = Color(0xFFE6E9EE),
    sliderTrackBorder = Color(0xFF767D86),
    sliderThumbBorder = Color(0xFF6E757E)
)

private val DarkSemanticColors = AcceleratorSemanticColors(
    brandMetric = BiliBlueTextDark,
    pcdn = Color(0xFFFF8A80),
    mcdn = Color(0xFFFFB74D),
    upos = Color(0xFF81C784),
    sched = Color(0xFF64D2FF),
    moss = Color(0xFFCE93D8),
    btr = Color(0xFFD19EFF),
    btrFailover = Color(0xFFFFAB70),
    activeEffectiveContainer = Color(0xFF143320),
    activeEffectiveBadgeBg = Color(0xFF1E4D31),
    activeEffectiveBadgeText = Color(0xFF7CEFA9),
    activeEffectiveWatermark = Color(0xFF2ECC71),
    activeHeartbeatContainer = Color(0xFF112938),
    activeHeartbeatBadgeBg = Color(0xFF193D54),
    activeHeartbeatBadgeText = Color(0xFF7DD8FF),
    activeHeartbeatWatermark = Color(0xFF00AEEC),
    inactiveContainer = Color(0xFF381818),
    inactiveBadgeBg = Color(0xFF542323),
    inactiveBadgeText = Color(0xFFFFB4AB),
    inactiveWatermark = Color(0xFFEF5350),
    heroTitle = Color(0xFFF5F5F5),
    heroSubtitle = Color(0xFFE0E3E8),
    heroMeta = Color(0xFFC8CDD4),
    sliderTrackBg = Color(0xFF34363C),
    sliderTrackBgDisabled = Color(0xFF26272B),
    sliderTrackBorder = Color(0xFF8E929B),
    sliderThumbBorder = Color(0xFF8E929B)
)

private val MiuixLightColorScheme = lightColorScheme(
    primary = BiliBlueTextLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFFC),
    onPrimaryContainer = Color(0xFF00354B),
    secondary = BiliPinkTextLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF3E001D),
    error = Color(0xFFB3261E),
    onError = Color.White,
    background = MiuixLightBackground,
    onBackground = MiuixLightTextPrimary,
    surface = MiuixLightCard,
    onSurface = MiuixLightTextPrimary,
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = MiuixLightTextSecondary,
    outline = MiuixLightDivider,
)

private val MiuixDarkColorScheme = darkColorScheme(
    primary = BiliBlueTextDark,
    onPrimary = Color(0xFF003547),
    primaryContainer = Color(0xFF004D6B),
    onPrimaryContainer = Color(0xFFBCE9FF),
    secondary = BiliPinkTextDark,
    onSecondary = Color(0xFF5E1132),
    secondaryContainer = Color(0xFF650033),
    onSecondaryContainer = Color(0xFFFFD9E2),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    background = MiuixDarkBackground,
    onBackground = MiuixDarkTextPrimary,
    surface = MiuixDarkCard,
    onSurface = MiuixDarkTextPrimary,
    surfaceVariant = Color(0xFF2C2D32),
    onSurfaceVariant = MiuixDarkTextSecondary,
    outline = MiuixDarkDivider,
)

private val Material3LightColorScheme = lightColorScheme(
    primary = BiliBlueTextLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBBE9FF),
    onPrimaryContainer = Color(0xFF001F2A),
    secondary = BiliPinkTextLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF3B071F),
    background = Color(0xFFFDFCFF),
    onBackground = Color(0xFF191C1E),
    surface = Color(0xFFFDFCFF),
    onSurface = Color(0xFF191C1E),
    surfaceVariant = Color(0xFFDFE2E8),
    onSurfaceVariant = Color(0xFF43474E),
    outline = Color(0xFF73777F),
)

private val Material3DarkColorScheme = darkColorScheme(
    primary = Color(0xFF64D2FF),
    onPrimary = Color(0xFF003547),
    primaryContainer = Color(0xFF004D66),
    onPrimaryContainer = Color(0xFFBBE9FF),
    secondary = Color(0xFFFFB0C7),
    onSecondary = Color(0xFF5E1132),
    secondaryContainer = Color(0xFF7B2948),
    onSecondaryContainer = Color(0xFFFFD9E2),
    background = Color(0xFF191C1E),
    onBackground = Color(0xFFE1E2E5),
    surface = Color(0xFF191C1E),
    onSurface = Color(0xFFE1E2E5),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C7CF),
    outline = Color(0xFF8D9199),
)

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
    largeIncreased = RoundedCornerShape(26.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(36.dp)
)

val LocalResolvedDarkTheme = staticCompositionLocalOf { false }
val LocalUiStyle = staticCompositionLocalOf { UiStyle.MIUIX }
val LocalBottomBarStyle = staticCompositionLocalOf { BottomBarStyle.FOLLOW_STYLE }
val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
val LocalReducedMotion = staticCompositionLocalOf { false }

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun queryReducedMotion(context: Context): Boolean = runCatching {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    scale <= 0f
}.getOrDefault(false)

fun resolveUseFloatingBottomBar(
    style: UiStyle,
    bottomBarStyle: BottomBarStyle
): Boolean = when (bottomBarStyle) {
    BottomBarStyle.FLOATING -> true
    BottomBarStyle.DOCKED -> false
    BottomBarStyle.FOLLOW_STYLE -> style == UiStyle.MIUIX || style == UiStyle.MATERIAL3_EXPRESSIVE
}

fun UiStyle.groupCornerRadius(): Dp = when (this) {
    UiStyle.MIUIX -> 18.dp
    UiStyle.MATERIAL3 -> 12.dp
    UiStyle.MATERIAL3_EXPRESSIVE -> 24.dp
}

fun UiStyle.cardCornerRadius(): Dp = when (this) {
    UiStyle.MIUIX -> 16.dp
    UiStyle.MATERIAL3 -> 12.dp
    UiStyle.MATERIAL3_EXPRESSIVE -> 22.dp
}

fun UiStyle.itemCornerRadius(): Dp = when (this) {
    UiStyle.MIUIX -> 14.dp
    UiStyle.MATERIAL3 -> 10.dp
    UiStyle.MATERIAL3_EXPRESSIVE -> 18.dp
}

fun UiStyle.heroCornerRadius(): Dp = when (this) {
    UiStyle.MIUIX -> 20.dp
    UiStyle.MATERIAL3 -> 16.dp
    UiStyle.MATERIAL3_EXPRESSIVE -> 28.dp
}

fun UiStyle.dialogCornerRadius(): Dp = when (this) {
    UiStyle.MIUIX -> 20.dp
    UiStyle.MATERIAL3 -> 20.dp
    UiStyle.MATERIAL3_EXPRESSIVE -> 28.dp
}

@Composable
fun AcceleratorTheme(
    preferences: UiPreferences,
    content: @Composable () -> Unit
) {
    val darkTheme = preferences.themeMode.resolveDark(isSystemInDarkTheme())
    val context = LocalContext.current
    val view = LocalView.current
    val reducedMotion = remember(context) { queryReducedMotion(context) }

    // Synchronize Edge-to-Edge system bar icon contrast with the resolved app theme,
    // including when the user manually overrides the OS light/dark preference.
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val colors: ColorScheme = when (preferences.style) {
        UiStyle.MATERIAL3, UiStyle.MATERIAL3_EXPRESSIVE -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } else {
                if (darkTheme) Material3DarkColorScheme else Material3LightColorScheme
            }
        }
        UiStyle.MIUIX -> {
            if (darkTheme) MiuixDarkColorScheme else MiuixLightColorScheme
        }
    }

    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(
        LocalResolvedDarkTheme provides darkTheme,
        LocalUiStyle provides preferences.style,
        LocalBottomBarStyle provides preferences.bottomBarStyle,
        LocalSemanticColors provides semanticColors,
        LocalReducedMotion provides reducedMotion
    ) {
        if (preferences.style == UiStyle.MATERIAL3_EXPRESSIVE) {
            MaterialExpressiveTheme(
                colorScheme = colors,
                motionScheme = MotionScheme.expressive(),
                shapes = ExpressiveShapes,
                content = content
            )
        } else {
            MaterialTheme(
                colorScheme = colors,
                content = content
            )
        }
    }
}

@Composable
@ReadOnlyComposable
fun isAcceleratorDarkTheme(): Boolean = LocalResolvedDarkTheme.current

@Composable
@ReadOnlyComposable
fun acceleratorSemanticColors(): AcceleratorSemanticColors = LocalSemanticColors.current

@Composable
@ReadOnlyComposable
fun isReducedMotionEnabled(): Boolean = LocalReducedMotion.current
