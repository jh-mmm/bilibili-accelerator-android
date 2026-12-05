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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

// Brand accent colors (decorative / large accents)
val BiliBlue = Color(0xFF00AEEC)
val BiliPink = Color(0xFFFB7299)

// WCAG AA (>= 4.5:1) accessible brand primary/secondary tokens for text & UI controls
val BiliBlueTextLight = Color(0xFF006D99)
val BiliBlueTextDark = Color(0xFF56CEFF)
val BiliPinkTextLight = Color(0xFFB82E58)
val BiliPinkTextDark = Color(0xFFFFB0C7)

// Miuix / HyperOS Colors aligned with official compose-miuix-ui palette
val MiuixPrimaryLight = Color(0xFF3482FF)
val MiuixPrimaryDark = Color(0xFF277AF7)
val MiuixLightBackground = Color(0xFFF7F7F7)
val MiuixLightCard = Color(0xFFFFFFFF)
val MiuixLightTextPrimary = Color(0xFF000000)
val MiuixLightTextSecondary = Color(0x99000000)
val MiuixLightDivider = Color(0xFFE0E0E0)

val MiuixDarkBackground = Color(0xFF000000)
val MiuixDarkCard = Color(0xFF242424)
val MiuixDarkTextPrimary = Color(0xFFF2F2F2)
val MiuixDarkTextSecondary = Color(0x80FFFFFF)
val MiuixDarkDivider = Color(0xFF393939)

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
    val activeEffectiveOnContainer: Color,
    val activeHeartbeatContainer: Color,
    val activeHeartbeatBadgeBg: Color,
    val activeHeartbeatBadgeText: Color,
    val activeHeartbeatWatermark: Color,
    val activeHeartbeatOnContainer: Color,
    val inactiveContainer: Color,
    val inactiveBadgeBg: Color,
    val inactiveBadgeText: Color,
    val inactiveWatermark: Color,
    val inactiveOnContainer: Color,
    val heroTitle: Color,
    val heroSubtitle: Color,
    val heroMeta: Color,
    val sliderTrackBg: Color,
    val sliderTrackBgDisabled: Color,
    val sliderTrackBorder: Color,
    val sliderThumbBorder: Color
)

// Tuned to maintain >= 4.5:1 text contrast even on tinted log badge backgrounds (10% tint over card)
internal val LightSemanticColors = AcceleratorSemanticColors(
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
    activeEffectiveOnContainer = Color(0xFF092A16),
    activeHeartbeatContainer = Color(0xFFE1F4FD),
    activeHeartbeatBadgeBg = Color(0xFFC2E7FA),
    activeHeartbeatBadgeText = Color(0xFF005F87),
    activeHeartbeatWatermark = Color(0xFF0073A3),
    activeHeartbeatOnContainer = Color(0xFF001F2A),
    inactiveContainer = Color(0xFFFCECEC),
    inactiveBadgeBg = Color(0xFFF9D2D2),
    inactiveBadgeText = Color(0xFFB3261E),
    inactiveWatermark = Color(0xFFC62828),
    inactiveOnContainer = Color(0xFF410E0B),
    heroTitle = Color(0xFF14171A),
    heroSubtitle = Color(0xFF2D333B),
    heroMeta = Color(0xFF3E454E),
    sliderTrackBg = Color(0xFFD8DCE2),
    sliderTrackBgDisabled = Color(0xFFE6E9EE),
    sliderTrackBorder = Color(0xFF767D86),
    sliderThumbBorder = Color(0xFF5F6670)
)

internal val DarkSemanticColors = AcceleratorSemanticColors(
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
    activeEffectiveOnContainer = Color(0xFFD5F9E0),
    activeHeartbeatContainer = Color(0xFF112938),
    activeHeartbeatBadgeBg = Color(0xFF193D54),
    activeHeartbeatBadgeText = Color(0xFF7DD8FF),
    activeHeartbeatWatermark = Color(0xFF00AEEC),
    activeHeartbeatOnContainer = Color(0xFFD2F0FF),
    inactiveContainer = Color(0xFF381818),
    inactiveBadgeBg = Color(0xFF542323),
    inactiveBadgeText = Color(0xFFFFB4AB),
    inactiveWatermark = Color(0xFFEF5350),
    inactiveOnContainer = Color(0xFFFFDAD6),
    heroTitle = Color(0xFFF5F5F5),
    heroSubtitle = Color(0xFFE0E3E8),
    heroMeta = Color(0xFFC8CDD4),
    sliderTrackBg = Color(0xFF34363C),
    sliderTrackBgDisabled = Color(0xFF26272B),
    sliderTrackBorder = Color(0xFF8E929B),
    sliderThumbBorder = Color(0xFF1C2026)
)

internal val MiuixLightColorScheme = lightColorScheme(
    primary = MiuixPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAF2FF),
    onPrimaryContainer = MiuixPrimaryLight,
    secondary = BiliPinkTextLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F0F0),
    onSecondaryContainer = Color(0xFF303030),
    tertiary = Color(0xFF53588A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEAF2FF),
    onTertiaryContainer = MiuixPrimaryLight,
    error = Color(0xFFE94634),
    onError = Color.White,
    errorContainer = Color(0xFFFDF6F4),
    onErrorContainer = Color(0xFF410002),
    background = MiuixLightBackground,
    onBackground = MiuixLightTextPrimary,
    surface = MiuixLightBackground,
    onSurface = MiuixLightTextPrimary,
    surfaceVariant = Color(0xFFF0F0F0),
    onSurfaceVariant = MiuixLightTextSecondary,
    surfaceDim = Color(0xFFE8E8E8),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = MiuixLightCard,
    surfaceContainer = MiuixLightCard,
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE8E8E8),
    inverseSurface = Color(0xFF242424),
    inverseOnSurface = Color(0xFFF2F2F2),
    inversePrimary = MiuixPrimaryDark,
    surfaceTint = MiuixPrimaryLight,
    outline = Color(0xFFD9D9D9),
    outlineVariant = MiuixLightDivider,
    scrim = Color(0xFF000000)
)

internal val MiuixDarkColorScheme = darkColorScheme(
    primary = MiuixPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2B3B54),
    onPrimaryContainer = Color(0xFF4788FF),
    secondary = BiliPinkTextDark,
    onSecondary = Color(0xFF5E1132),
    secondaryContainer = Color(0xFF434343),
    onSecondaryContainer = Color(0xFFD9D9D9),
    tertiary = Color(0xFFBCC2FF),
    onTertiary = Color(0xFF242A59),
    tertiaryContainer = Color(0xFF2B3B54),
    onTertiaryContainer = Color(0xFF4788FF),
    error = Color(0xFFF12522),
    onError = Color.White,
    errorContainer = Color(0xFF2E0603),
    onErrorContainer = Color(0xFFFFDAD6),
    background = MiuixDarkBackground,
    onBackground = MiuixDarkTextPrimary,
    surface = MiuixDarkBackground,
    onSurface = MiuixDarkTextPrimary,
    surfaceVariant = Color(0xFF242424),
    onSurfaceVariant = MiuixDarkTextSecondary,
    surfaceDim = Color(0xFF000000),
    surfaceBright = Color(0xFF2D2D2D),
    surfaceContainerLowest = Color(0xFF141414),
    surfaceContainerLow = MiuixDarkCard,
    surfaceContainer = MiuixDarkCard,
    surfaceContainerHigh = Color(0xFF242424),
    surfaceContainerHighest = Color(0xFF2D2D2D),
    inverseSurface = Color(0xFFE4E5E9),
    inverseOnSurface = Color(0xFF242424),
    inversePrimary = MiuixPrimaryLight,
    surfaceTint = MiuixPrimaryDark,
    outline = Color(0xFF404040),
    outlineVariant = MiuixDarkDivider,
    scrim = Color(0xFF000000)
)

internal val Material3LightColorScheme = lightColorScheme(
    primary = BiliBlueTextLight,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFBBE9FF),
    onPrimaryContainer = Color(0xFF001F2A),
    secondary = BiliPinkTextLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFD9E2),
    onSecondaryContainer = Color(0xFF3B071F),
    tertiary = Color(0xFF53588A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDFE0FF),
    onTertiaryContainer = Color(0xFF0E1442),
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
    surfaceDim = Color(0xFFD8DAE0),
    surfaceBright = Color(0xFFF8F9FC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4F8),
    surfaceContainer = Color(0xFFEBEEF4),
    surfaceContainerHigh = Color(0xFFE5E8F0),
    surfaceContainerHighest = Color(0xFFDFE3EC),
    inverseSurface = Color(0xFF2E3135),
    inverseOnSurface = Color(0xFFF0F1F4),
    inversePrimary = Color(0xFF64D2FF),
    surfaceTint = BiliBlueTextLight,
    outline = Color(0xFF73777F),
    outlineVariant = Color(0xFFC3C7CF),
    scrim = Color(0xFF000000)
)

internal val Material3DarkColorScheme = darkColorScheme(
    primary = Color(0xFF64D2FF),
    onPrimary = Color(0xFF003547),
    primaryContainer = Color(0xFF004D66),
    onPrimaryContainer = Color(0xFFBBE9FF),
    secondary = Color(0xFFFFB0C7),
    onSecondary = Color(0xFF5E1132),
    secondaryContainer = Color(0xFF7B2948),
    onSecondaryContainer = Color(0xFFFFD9E2),
    tertiary = Color(0xFFBCC2FF),
    onTertiary = Color(0xFF242A59),
    tertiaryContainer = Color(0xFF3B4171),
    onTertiaryContainer = Color(0xFFDFE0FF),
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
    surfaceDim = Color(0xFF111316),
    surfaceBright = Color(0xFF37393E),
    surfaceContainerLowest = Color(0xFF0C0E11),
    surfaceContainerLow = Color(0xFF1A1D21),
    surfaceContainer = Color(0xFF1F2227),
    surfaceContainerHigh = Color(0xFF292D33),
    surfaceContainerHighest = Color(0xFF34383F),
    inverseSurface = Color(0xFFE1E2E5),
    inverseOnSurface = Color(0xFF2E3135),
    inversePrimary = BiliBlueTextLight,
    surfaceTint = Color(0xFF64D2FF),
    outline = Color(0xFF8D9199),
    outlineVariant = Color(0xFF43474E),
    scrim = Color(0xFF000000)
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

private val Material3Shapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val LocalResolvedDarkTheme = staticCompositionLocalOf { false }
val LocalUiStyle = staticCompositionLocalOf { UiStyle.MIUIX }
val LocalBottomBarStyle = staticCompositionLocalOf { BottomBarStyle.FOLLOW_STYLE }
val LocalDynamicColorEnabled = staticCompositionLocalOf { false }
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
    BottomBarStyle.FOLLOW_STYLE -> style == UiStyle.MIUIX
}

internal fun resolveMiuixSemanticColors(
    darkTheme: Boolean,
    miuixColors: MiuixColors
): AcceleratorSemanticColors {
    val base = if (darkTheme) DarkSemanticColors else LightSemanticColors
    val surfaceContainer = miuixColors.surfaceContainer
    val errorAccent = miuixColors.error
    val primaryAccent = miuixColors.primary
    val tintAlpha = if (darkTheme) 0.22f else 0.12f
    val containerAlpha = if (darkTheme) 0.16f else 0.08f
    return base.copy(
        brandMetric = primaryAccent,
        activeHeartbeatContainer = primaryAccent.copy(alpha = containerAlpha).compositeOver(surfaceContainer),
        activeHeartbeatBadgeBg = primaryAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer),
        activeHeartbeatBadgeText = primaryAccent,
        activeHeartbeatWatermark = primaryAccent,
        inactiveContainer = errorAccent.copy(alpha = containerAlpha).compositeOver(surfaceContainer),
        inactiveBadgeBg = errorAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer),
        inactiveBadgeText = errorAccent,
        inactiveWatermark = errorAccent,
        heroTitle = miuixColors.onSurface,
        heroSubtitle = miuixColors.onSurfaceSecondary,
        heroMeta = miuixColors.onSurfaceVariantSummary
    )
}

/**
 * Resolves [AcceleratorSemanticColors] for the active theme mode, style, and color scheme.
 *
 * - In Material 3 mode, inactive and heartbeat hero states bind directly to Material 3 container
 *   roles (`errorContainer`/`onErrorContainer`, `primaryContainer`/`onPrimaryContainer`),
 *   and slider tokens bind to `surfaceContainerHighest`/`outline`/`outlineVariant`.
 * - When Monet Dynamic Color is active, semantic metric/log and success tokens are perceptually
 *   harmonized toward [colorScheme.primary] via [MonetHarmonizer] while preserving WCAG contrast.
 */
internal fun resolveSemanticColors(
    darkTheme: Boolean,
    style: UiStyle,
    isDynamicColorActive: Boolean,
    colorScheme: ColorScheme
): AcceleratorSemanticColors {
    val base = if (darkTheme) DarkSemanticColors else LightSemanticColors
    if (style == UiStyle.MIUIX) {
        return base.copy(brandMetric = colorScheme.primary)
    }

    val badgeOverlayAlpha = if (darkTheme) 0.24f else 0.14f
    val primary = colorScheme.primary
    fun harmonizeIfDynamic(color: Color): Color =
        if (isDynamicColorActive) MonetHarmonizer.harmonize(color, primary) else color

    return base.copy(
        brandMetric = primary,
        pcdn = harmonizeIfDynamic(base.pcdn),
        mcdn = harmonizeIfDynamic(base.mcdn),
        upos = harmonizeIfDynamic(base.upos),
        sched = harmonizeIfDynamic(base.sched),
        moss = harmonizeIfDynamic(base.moss),
        btr = harmonizeIfDynamic(base.btr),
        btrFailover = harmonizeIfDynamic(base.btrFailover),
        activeEffectiveContainer = harmonizeIfDynamic(base.activeEffectiveContainer),
        activeEffectiveBadgeBg = harmonizeIfDynamic(base.activeEffectiveBadgeBg),
        activeEffectiveBadgeText = harmonizeIfDynamic(base.activeEffectiveBadgeText),
        activeEffectiveWatermark = harmonizeIfDynamic(base.activeEffectiveWatermark),
        activeEffectiveOnContainer = harmonizeIfDynamic(base.activeEffectiveOnContainer),
        activeHeartbeatContainer = colorScheme.primaryContainer,
        activeHeartbeatBadgeBg = colorScheme.primary
            .copy(alpha = badgeOverlayAlpha)
            .compositeOver(colorScheme.primaryContainer),
        activeHeartbeatBadgeText = colorScheme.onPrimaryContainer,
        activeHeartbeatWatermark = colorScheme.primary,
        activeHeartbeatOnContainer = colorScheme.onPrimaryContainer,
        inactiveContainer = colorScheme.errorContainer,
        inactiveBadgeBg = colorScheme.error
            .copy(alpha = badgeOverlayAlpha)
            .compositeOver(colorScheme.errorContainer),
        inactiveBadgeText = colorScheme.onErrorContainer,
        inactiveWatermark = colorScheme.error,
        inactiveOnContainer = colorScheme.onErrorContainer,
        heroTitle = colorScheme.onSurface,
        heroSubtitle = colorScheme.onSurfaceVariant,
        heroMeta = colorScheme.onSurfaceVariant,
        sliderTrackBg = colorScheme.surfaceContainerHighest,
        sliderTrackBgDisabled = colorScheme.surfaceContainerHigh,
        sliderTrackBorder = colorScheme.outline,
        sliderThumbBorder = colorScheme.outlineVariant
    )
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
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.isNavigationBarContrastEnforced = false
                }
            }
        }
    }

    val isMaterialStyle = preferences.style == UiStyle.MATERIAL3
    val isDynamicColorActive = isMaterialStyle &&
        preferences.dynamicColor &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    CompositionLocalProvider(
        LocalResolvedDarkTheme provides darkTheme,
        LocalUiStyle provides preferences.style,
        LocalBottomBarStyle provides preferences.bottomBarStyle,
        LocalDynamicColorEnabled provides isDynamicColorActive,
        LocalReducedMotion provides reducedMotion,
        LocalTouchExplorationEnabled provides touchExplorationEnabled
    ) {
        if (isMaterialStyle) {
            val colors: ColorScheme = when {
                isDynamicColorActive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                else -> {
                    if (darkTheme) Material3DarkColorScheme else Material3LightColorScheme
                }
            }
            val semanticColors = remember(darkTheme, isDynamicColorActive, colors) {
                resolveSemanticColors(
                    darkTheme = darkTheme,
                    style = UiStyle.MATERIAL3,
                    isDynamicColorActive = isDynamicColorActive,
                    colorScheme = colors
                )
            }
            CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
                MaterialTheme(
                    colorScheme = colors,
                    shapes = Material3Shapes,
                    typography = AcceleratorTypography,
                    content = content
                )
            }
        } else {
            val colorSchemeMode = when (preferences.themeMode) {
                UiThemeMode.SYSTEM -> ColorSchemeMode.System
                UiThemeMode.LIGHT -> ColorSchemeMode.Light
                UiThemeMode.DARK -> ColorSchemeMode.Dark
            }
            val themeController = remember(colorSchemeMode) {
                ThemeController(colorSchemeMode = colorSchemeMode)
            }
            MiuixTheme(
                controller = themeController,
                smoothRounding = true
            ) {
                val miuixColors = MiuixTheme.colorScheme
                val miuixSemanticColors = remember(darkTheme, miuixColors) {
                    resolveMiuixSemanticColors(
                        darkTheme = darkTheme,
                        miuixColors = miuixColors
                    )
                }
                CompositionLocalProvider(
                    LocalSemanticColors provides miuixSemanticColors,
                    content = content
                )
            }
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
