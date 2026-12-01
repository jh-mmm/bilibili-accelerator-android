package io.github.jh_mmm.biliaccelerator.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

// Brand accent colors (decorative / large accents)
val BiliBlue = Color(0xFF00AEEC)
val BiliPink = Color(0xFFFB7299)

// WCAG AA (>= 4.5:1) accessible brand primary/secondary tokens for text & UI controls
val BiliBlueTextLight = Color(0xFF006D99)
val BiliBlueTextDark = Color(0xFF56CEFF)
val BiliPinkTextLight = Color(0xFFB82E58)
val BiliPinkTextDark = Color(0xFFFFB0C7)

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

// Tuned to maintain >= 4.5:1 text contrast even on tinted log badge backgrounds (10% tint over card)
private val LightSemanticColors = AcceleratorSemanticColors(
    brandMetric = BiliBlueTextLight,
    pcdn = Color(0xFFB71C1C),
    mcdn = Color(0xFF9A3F00),
    upos = Color(0xFF146C2E),
    sched = Color(0xFF005F87),
    moss = Color(0xFF6A1B9A),
    btr = Color(0xFF5E1A8F),
    btrFailover = Color(0xFFA23B00),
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
    sliderThumbBorder = Color(0xFF5F6670)
)

private val DarkSemanticColors = AcceleratorSemanticColors(
    brandMetric = BiliBlueTextDark,
    pcdn = Color(0xFFFF9A92),
    mcdn = Color(0xFFFFC266),
    upos = Color(0xFF8FD992),
    sched = Color(0xFF78DAFF),
    moss = Color(0xFFDCA6E8),
    btr = Color(0xFFDCB0FF),
    btrFailover = Color(0xFFFFBA88),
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
    sliderThumbBorder = Color(0xFF1C2026)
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
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = MiuixLightBackground,
    onBackground = MiuixLightTextPrimary,
    surface = MiuixLightCard,
    onSurface = MiuixLightTextPrimary,
    surfaceVariant = Color(0xFFEAECEF),
    onSurfaceVariant = MiuixLightTextSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = MiuixLightCard,
    surfaceContainer = Color(0xFFF0F2F5),
    surfaceContainerHigh = Color(0xFFE9ECF1),
    surfaceContainerHighest = Color(0xFFE1E5EC),
    outline = MiuixLightDivider,
    outlineVariant = MiuixLightDivider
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
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = MiuixDarkBackground,
    onBackground = MiuixDarkTextPrimary,
    surface = MiuixDarkCard,
    onSurface = MiuixDarkTextPrimary,
    surfaceVariant = Color(0xFF2C2D32),
    onSurfaceVariant = MiuixDarkTextSecondary,
    surfaceContainerLowest = Color(0xFF141416),
    surfaceContainerLow = MiuixDarkCard,
    surfaceContainer = Color(0xFF25262A),
    surfaceContainerHigh = Color(0xFF2D2E34),
    surfaceContainerHighest = Color(0xFF363840),
    outline = MiuixDarkDivider,
    outlineVariant = MiuixDarkDivider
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
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF8F9FC),
    onBackground = Color(0xFF191C1E),
    surface = Color(0xFFF8F9FC),
    onSurface = Color(0xFF191C1E),
    surfaceVariant = Color(0xFFDFE2E8),
    onSurfaceVariant = Color(0xFF43474E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4F8),
    surfaceContainer = Color(0xFFEBEEF4),
    surfaceContainerHigh = Color(0xFFE5E8F0),
    surfaceContainerHighest = Color(0xFFDFE3EC),
    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C7CF)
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
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF111316),
    onBackground = Color(0xFFE1E2E5),
    surface = Color(0xFF111316),
    onSurface = Color(0xFFE1E2E5),
    surfaceVariant = Color(0xFF43474E),
    onSurfaceVariant = Color(0xFFC3C7CF),
    surfaceContainerLowest = Color(0xFF0C0E11),
    surfaceContainerLow = Color(0xFF1A1D21),
    surfaceContainer = Color(0xFF1F2227),
    surfaceContainerHigh = Color(0xFF292D33),
    surfaceContainerHighest = Color(0xFF34383F),
    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E)
)

// Unified Typography scale (minimum 12.sp for readability & CJK line-height balance)
private val AcceleratorTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 30.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Medium
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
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
val LocalTouchExplorationEnabled = staticCompositionLocalOf { false }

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

private fun queryTouchExploration(context: Context): Boolean = runCatching {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
    am?.isTouchExplorationEnabled == true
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
    val lifecycleOwner = LocalLifecycleOwner.current

    var reducedMotion by remember(context) { mutableStateOf(queryReducedMotion(context)) }
    var touchExplorationEnabled by remember(context) { mutableStateOf(queryTouchExploration(context)) }

    // Observe OS animation scale & TalkBack state changes at runtime
    DisposableEffect(context, lifecycleOwner) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                reducedMotion = queryReducedMotion(context)
            }
        }
        runCatching {
            resolver.registerContentObserver(
                Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
                false,
                observer
            )
        }

        val accessibilityManager = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
        val touchListener = AccessibilityManager.TouchExplorationStateChangeListener { enabled ->
            touchExplorationEnabled = enabled
        }
        runCatching {
            accessibilityManager?.addTouchExplorationStateChangeListener(touchListener)
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reducedMotion = queryReducedMotion(context)
                touchExplorationEnabled = queryTouchExploration(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

        onDispose {
            runCatching { resolver.unregisterContentObserver(observer) }
            runCatching { accessibilityManager?.removeTouchExplorationStateChangeListener(touchListener) }
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
        }
    }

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

    // Sync brandMetric with active colorScheme.primary so Dynamic Color stays visually cohesive
    val baseSemanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val semanticColors = remember(baseSemanticColors, colors.primary) {
        baseSemanticColors.copy(brandMetric = colors.primary)
    }

    CompositionLocalProvider(
        LocalResolvedDarkTheme provides darkTheme,
        LocalUiStyle provides preferences.style,
        LocalBottomBarStyle provides preferences.bottomBarStyle,
        LocalSemanticColors provides semanticColors,
        LocalReducedMotion provides reducedMotion,
        LocalTouchExplorationEnabled provides touchExplorationEnabled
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
                typography = AcceleratorTypography,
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

@Composable
@ReadOnlyComposable
fun isTouchExplorationEnabled(): Boolean = LocalTouchExplorationEnabled.current
