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

// HyperOS / Miuix brand accents (aligned with HyperEars & compose-miuix-ui)
val HyperBlue = Color(0xFF3482FF)
val HyperBlueDark = Color(0xFF277AF7)

// WCAG AA (>= 4.5:1) accessible HyperOS blue tokens for text & UI controls
val HyperBlueTextLight = Color(0xFF1E66E0)
val HyperBlueTextDark = Color(0xFF5B9BFF)

// Miuix / HyperOS monochrome neutral surfaces (aligned with HyperEars)
val MiuixLightBackground = Color(0xFFF7F7F7)
val MiuixLightCard = Color(0xFFFFFFFF)
val MiuixLightTextPrimary = Color(0xFF000000)
val MiuixLightTextSecondary = Color(0xFF5E5E5E)
val MiuixLightDivider = Color(0xFFE0E0E0)
val MiuixLightOutline = Color(0xFFD9D9D9)

val MiuixDarkBackground = Color(0xFF000000)
val MiuixDarkCard = Color(0xFF242424)
val MiuixDarkTextPrimary = Color(0xFFF2F2F2)
val MiuixDarkTextSecondary = Color(0xFFA3A3A3)
val MiuixDarkDivider = Color(0xFF393939)
val MiuixDarkOutline = Color(0xFF404040)

@Immutable
data class AcceleratorSemanticColors(
    val brandMetric: Color,
    val sectionHeader: Color,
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
    val sliderThumbBorder: Color,
    val miuixControlFill: Color,
    val miuixSwitchUncheckedTrack: Color,
    val miuixSwitchUncheckedBorder: Color,
    val floatingPillSelected: Color
)

// Tuned to maintain >= 4.5:1 WCAG AA contrast on cards & tinted badge backgrounds,
// harmonized with HyperEars MiuixRuntimeStatusCard & EvidenceBadgeColors.
private val LightSemanticColors = AcceleratorSemanticColors(
    brandMetric = HyperBlueTextLight,
    sectionHeader = Color(0xFF5E6478),
    pcdn = Color(0xFFC02626),
    mcdn = Color(0xFF8A5400),
    upos = Color(0xFF167038),
    sched = Color(0xFF1E60C2),
    moss = Color(0xFF683EB3),
    btr = Color(0xFF5834AC),
    btrFailover = Color(0xFF9A4200),
    activeEffectiveContainer = Color(0xFFDFFAE4),
    activeEffectiveBadgeBg = Color(0xFFC3F0CC),
    activeEffectiveBadgeText = Color(0xFF146C35),
    activeEffectiveWatermark = Color(0xFF36D167),
    activeHeartbeatContainer = Color(0xFFE8F1FF),
    activeHeartbeatBadgeBg = Color(0xFFD1E3FF),
    activeHeartbeatBadgeText = Color(0xFF1B58B8),
    activeHeartbeatWatermark = HyperBlue,
    inactiveContainer = Color(0xFFFAEEEE),
    inactiveBadgeBg = Color(0xFFF5D6D6),
    inactiveBadgeText = Color(0xFFA82019),
    inactiveWatermark = Color(0xFFF72727),
    heroTitle = Color(0xFF111317),
    heroSubtitle = Color(0xFF2B3038),
    heroMeta = Color(0xFF3C434F),
    sliderTrackBg = Color(0xFFE6E6E8),
    sliderTrackBgDisabled = Color(0xFFEEEEEE),
    sliderTrackBorder = Color(0xFF7B808A),
    sliderThumbBorder = Color(0xFF636973),
    miuixControlFill = HyperBlue,
    miuixSwitchUncheckedTrack = Color(0xFFDDE0E6),
    miuixSwitchUncheckedBorder = Color(0xFF7A808C),
    floatingPillSelected = Color.Black.copy(alpha = 0.07f)
)

private val DarkSemanticColors = AcceleratorSemanticColors(
    brandMetric = HyperBlueTextDark,
    sectionHeader = Color(0xFF8E95B0),
    pcdn = Color(0xFFFF9990),
    mcdn = Color(0xFFF4C66A),
    upos = Color(0xFF82D99A),
    sched = Color(0xFF8DB8FF),
    moss = Color(0xFFC5A4FF),
    btr = Color(0xFFBAA6FF),
    btrFailover = Color(0xFFFFB875),
    activeEffectiveContainer = Color(0xFF1A3825),
    activeEffectiveBadgeBg = Color(0xFF244F34),
    activeEffectiveBadgeText = Color(0xFF82D99A),
    activeEffectiveWatermark = Color(0xFF36D167),
    activeHeartbeatContainer = Color(0xFF17335B),
    activeHeartbeatBadgeBg = Color(0xFF21477D),
    activeHeartbeatBadgeText = Color(0xFF8DB8FF),
    activeHeartbeatWatermark = Color(0xFF4788FF),
    inactiveContainer = Color(0xFF381A1A),
    inactiveBadgeBg = Color(0xFF542727),
    inactiveBadgeText = Color(0xFFFFB4AB),
    inactiveWatermark = Color(0xFFF72727),
    heroTitle = Color(0xFFF5F5F5),
    heroSubtitle = Color(0xFFE0E3E8),
    heroMeta = Color(0xFFC8CDD4),
    sliderTrackBg = Color(0xFF38383C),
    sliderTrackBgDisabled = Color(0xFF2A2A2D),
    sliderTrackBorder = Color(0xFF8E9199),
    sliderThumbBorder = Color(0xFF1B1E24),
    miuixControlFill = HyperBlueDark,
    miuixSwitchUncheckedTrack = Color(0xFF434343),
    miuixSwitchUncheckedBorder = Color(0xFF7A7D85),
    floatingPillSelected = Color.White.copy(alpha = 0.12f)
)

private val MiuixLightColorScheme = lightColorScheme(
    primary = HyperBlueTextLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF2FF),
    onPrimaryContainer = Color(0xFF164BB0),
    secondary = Color(0xFF4C566A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBEFF5),
    onSecondaryContainer = Color(0xFF1E2430),
    tertiary = Color(0xFF167038),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDFF6E5),
    onTertiaryContainer = Color(0xFF0F4F28),
    error = Color(0xFFC02626),
    onError = Color.White,
    errorContainer = Color(0xFFFAEEEE),
    onErrorContainer = Color(0xFF7A1414),
    background = MiuixLightBackground,
    onBackground = MiuixLightTextPrimary,
    surface = MiuixLightCard,
    onSurface = MiuixLightTextPrimary,
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = MiuixLightTextSecondary,
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = MiuixLightCard,
    surfaceContainer = Color(0xFFF2F2F2),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE0E0E0),
    outline = MiuixLightOutline,
    outlineVariant = MiuixLightDivider
)

private val MiuixDarkColorScheme = darkColorScheme(
    primary = HyperBlueTextDark,
    onPrimary = Color(0xFF002252),
    primaryContainer = Color(0xFF1C3559),
    onPrimaryContainer = Color(0xFFC7DEFF),
    secondary = Color(0xFF9AA5B8),
    onSecondary = Color(0xFF1B222E),
    secondaryContainer = Color(0xFF2D333E),
    onSecondaryContainer = Color(0xFFDCE3F0),
    tertiary = Color(0xFF82D99A),
    onTertiary = Color(0xFF0C381C),
    tertiaryContainer = Color(0xFF1A3825),
    onTertiaryContainer = Color(0xFFB5F0C5),
    error = Color(0xFFFF8A80),
    onError = Color(0xFF5C0B0A),
    errorContainer = Color(0xFF381A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = MiuixDarkBackground,
    onBackground = MiuixDarkTextPrimary,
    surface = MiuixDarkCard,
    onSurface = MiuixDarkTextPrimary,
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = MiuixDarkTextSecondary,
    surfaceContainerLowest = Color(0xFF141414),
    surfaceContainerLow = MiuixDarkCard,
    surfaceContainer = Color(0xFF2C2C2E),
    surfaceContainerHigh = Color(0xFF323234),
    surfaceContainerHighest = Color(0xFF3A3A3D),
    outline = MiuixDarkOutline,
    outlineVariant = MiuixDarkDivider
)

// Static Material 3 fallback for Android < 12 (aligned with HyperEars cool-neutral surface & HyperOS blue)
private val Material3LightColorScheme = lightColorScheme(
    primary = HyperBlueTextLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE8FF),
    onPrimaryContainer = Color(0xFF0A2B66),
    secondary = Color(0xFF4F5D78),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE3F2),
    onSecondaryContainer = Color(0xFF172236),
    tertiary = Color(0xFF167038),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDFF6E5),
    onTertiaryContainer = Color(0xFF0F4F28),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFF7F5FC),
    onBackground = Color(0xFF1A1B20),
    surface = Color(0xFFF7F5FC),
    onSurface = Color(0xFF1A1B20),
    surfaceVariant = Color(0xFFE1E2EC),
    onSurfaceVariant = Color(0xFF45464F),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1EFF7),
    surfaceContainer = Color(0xFFEBE9F2),
    surfaceContainerHigh = Color(0xFFE5E3EC),
    surfaceContainerHighest = Color(0xFFDFDDE7),
    outline = Color(0xFF757780),
    outlineVariant = Color(0xFFC5C6D0)
)

private val Material3DarkColorScheme = darkColorScheme(
    primary = Color(0xFF8DB8FF),
    onPrimary = Color(0xFF002B66),
    primaryContainer = Color(0xFF173E7A),
    onPrimaryContainer = Color(0xFFDCE8FF),
    secondary = Color(0xFFB6C4DE),
    onSecondary = Color(0xFF212F47),
    secondaryContainer = Color(0xFF384660),
    onSecondaryContainer = Color(0xFFDCE3F2),
    tertiary = Color(0xFF82D99A),
    onTertiary = Color(0xFF0C381C),
    tertiaryContainer = Color(0xFF1A3825),
    onTertiaryContainer = Color(0xFFB5F0C5),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    background = Color(0xFF121116),
    onBackground = Color(0xFFE3E2E8),
    surface = Color(0xFF121116),
    onSurface = Color(0xFFE3E2E8),
    surfaceVariant = Color(0xFF45464F),
    onSurfaceVariant = Color(0xFFC5C6D0),
    surfaceContainerLowest = Color(0xFF0D0C11),
    surfaceContainerLow = Color(0xFF1B1A20),
    surfaceContainer = Color(0xFF1F1E25),
    surfaceContainerHigh = Color(0xFF2A2930),
    surfaceContainerHighest = Color(0xFF35343B),
    outline = Color(0xFF8F909A),
    outlineVariant = Color(0xFF45464F)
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
                typography = AcceleratorTypography,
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
