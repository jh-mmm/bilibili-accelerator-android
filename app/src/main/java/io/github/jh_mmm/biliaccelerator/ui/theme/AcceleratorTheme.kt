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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController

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
    val activeEffectiveBadgeBg: Color,
    val activeEffectiveBadgeText: Color,
    val activeHeartbeatBadgeBg: Color,
    val activeHeartbeatBadgeText: Color,
    val inactiveBadgeBg: Color,
    val inactiveBadgeText: Color
)

// Tuned to maintain >= 4.5:1 WCAG AA text contrast on Miuix cards & tinted badge containers
internal val LightSemanticColors = AcceleratorSemanticColors(
    brandMetric = Color(0xFF1967D2),
    pcdn = Color(0xFFB71C1C),
    mcdn = Color(0xFF9A3F00),
    upos = Color(0xFF146C2E),
    sched = Color(0xFF005F87),
    moss = Color(0xFF6A1B9A),
    btr = Color(0xFF5E1A8F),
    btrFailover = Color(0xFFA23B00),
    activeEffectiveBadgeBg = Color(0xFFE3F6E8),
    activeEffectiveBadgeText = Color(0xFF0B6B36),
    activeHeartbeatBadgeBg = Color(0xFFE8F1FF),
    activeHeartbeatBadgeText = Color(0xFF1967D2),
    inactiveBadgeBg = Color(0xFFFDECEB),
    inactiveBadgeText = Color(0xFFC5221F)
)

internal val DarkSemanticColors = AcceleratorSemanticColors(
    brandMetric = Color(0xFF99C7F1),
    pcdn = Color(0xFFFF9A92),
    mcdn = Color(0xFFFFC266),
    upos = Color(0xFF8FD992),
    sched = Color(0xFF78DAFF),
    moss = Color(0xFFDCA6E8),
    btr = Color(0xFFDCB0FF),
    btrFailover = Color(0xFFFFBA88),
    activeEffectiveBadgeBg = Color(0xFF1B3B28),
    activeEffectiveBadgeText = Color(0xFF7CEFA9),
    activeHeartbeatBadgeBg = Color(0xFF253752),
    activeHeartbeatBadgeText = Color(0xFF99C7F1),
    inactiveBadgeBg = Color(0xFF512424),
    inactiveBadgeText = Color(0xFFFFDAD6)
)

val LocalResolvedDarkTheme = staticCompositionLocalOf { false }
val LocalSemanticColors = staticCompositionLocalOf { LightSemanticColors }
val LocalReducedMotion = staticCompositionLocalOf { false }
val LocalTouchExplorationEnabled = staticCompositionLocalOf { false }
val LocalHorizontalContentMargin = staticCompositionLocalOf { 12.dp }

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

/**
 * Resolves adaptive horizontal page/card margin following Xiaomi HyperOS HyperGrid breakpoints:
 * - Compact phone (< 600dp): 12.dp (standard Miuix card horizontal margin)
 * - Foldable / medium (600dp..839dp): 24.dp
 * - Tablet / expanded (>= 840dp): 36.dp
 */
fun resolveAdaptiveHorizontalMargin(maxWidth: Dp): Dp = when {
    maxWidth >= 840.dp -> 36.dp
    maxWidth >= 600.dp -> 24.dp
    else -> 12.dp
}

/**
 * Resolves accessible (>= 4.5:1 WCAG AA) MIUIX semantic tokens from raw theme color roles.
 */
internal fun resolveMiuixSemanticColors(
    darkTheme: Boolean,
    surfaceContainer: Color,
    primaryAccent: Color,
    onPrimaryVariant: Color,
    errorAccent: Color,
    onErrorContainer: Color
): AcceleratorSemanticColors {
    val base = if (darkTheme) DarkSemanticColors else LightSemanticColors

    return if (darkTheme) {
        val tintAlpha = 0.22f
        base.copy(
            brandMetric = onPrimaryVariant,
            activeHeartbeatBadgeBg = primaryAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer),
            activeHeartbeatBadgeText = onPrimaryVariant,
            inactiveBadgeBg = errorAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer),
            inactiveBadgeText = onErrorContainer
        )
    } else {
        val tintAlpha = 0.10f
        base.copy(
            activeHeartbeatBadgeBg = primaryAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer),
            inactiveBadgeBg = errorAccent.copy(alpha = tintAlpha).compositeOver(surfaceContainer)
        )
    }
}

/**
 * Resolves accessible (>= 4.5:1 WCAG AA) MIUIX semantic tokens bound to official [MiuixColors]
 * surfaces and container foreground roles (`onPrimaryVariant`, `onErrorContainer`).
 */
internal fun resolveMiuixSemanticColors(
    darkTheme: Boolean,
    miuixColors: MiuixColors
): AcceleratorSemanticColors = resolveMiuixSemanticColors(
    darkTheme = darkTheme,
    surfaceContainer = miuixColors.surfaceContainer,
    primaryAccent = miuixColors.primary,
    onPrimaryVariant = miuixColors.onPrimaryVariant,
    errorAccent = miuixColors.error,
    onErrorContainer = miuixColors.onErrorContainer
)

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

    val colorSchemeMode = when (preferences.themeMode) {
        UiThemeMode.SYSTEM -> ColorSchemeMode.System
        UiThemeMode.LIGHT -> ColorSchemeMode.Light
        UiThemeMode.DARK -> ColorSchemeMode.Dark
    }
    val themeController = remember(colorSchemeMode) {
        ThemeController(colorSchemeMode = colorSchemeMode)
    }

    CompositionLocalProvider(
        LocalResolvedDarkTheme provides darkTheme,
        LocalReducedMotion provides reducedMotion,
        LocalTouchExplorationEnabled provides touchExplorationEnabled
    ) {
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

@Composable
@ReadOnlyComposable
fun horizontalContentMargin(): Dp = LocalHorizontalContentMargin.current
