package io.github.jh_mmm.biliaccelerator.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.ui.components.HyperFrostedGlassDefaults
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class MiuixThemeTest {

    // Official Miuix 0.8.8 light/dark palette tokens (avoids loading Java-21 Miuix bytecode on JDK 17 CI)
    private val miuixLightSurfaceContainer = Color(0xFFFFFFFF)
    private val miuixLightPrimary = Color(0xFF3482FF)
    private val miuixLightOnPrimaryVariant = Color(0xFFAECDFF)
    private val miuixLightError = Color(0xFFE94634)
    private val miuixLightOnErrorContainer = Color(0xFF410002)

    private val miuixDarkSurfaceContainer = Color(0xFF242424)
    private val miuixDarkPrimary = Color(0xFF277AF7)
    private val miuixDarkOnPrimaryVariant = Color(0xFF99C7F1)
    private val miuixDarkError = Color(0xFFF12522)
    private val miuixDarkOnErrorContainer = Color(0xFFFFDAD6)

    private fun relativeLuminance(color: Color): Double {
        fun linear(c: Float): Double {
            val v = c.toDouble()
            return if (v <= 0.04045) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linear(color.red) +
            0.7152 * linear(color.green) +
            0.0722 * linear(color.blue)
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertSemanticContrast(
        modeLabel: String,
        resolved: AcceleratorSemanticColors,
        cardSurface: Color,
        logTagAlpha: Float
    ) {
        val pairs = listOf(
            "brandMetric on card" to (resolved.brandMetric to cardSurface),
            "activeEffective badge" to (resolved.activeEffectiveBadgeText to resolved.activeEffectiveBadgeBg),
            "activeEffective text on card" to (resolved.activeEffectiveBadgeText to cardSurface),
            "activeHeartbeat badge" to (resolved.activeHeartbeatBadgeText to resolved.activeHeartbeatBadgeBg),
            "activeHeartbeat text on card" to (resolved.activeHeartbeatBadgeText to cardSurface),
            "inactive badge" to (resolved.inactiveBadgeText to resolved.inactiveBadgeBg),
            "inactive text on card" to (resolved.inactiveBadgeText to cardSurface),
            "pcdn tag" to (resolved.pcdn to resolved.pcdn.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "mcdn tag" to (resolved.mcdn to resolved.mcdn.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "upos tag" to (resolved.upos to resolved.upos.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "sched tag" to (resolved.sched to resolved.sched.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "moss tag" to (resolved.moss to resolved.moss.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "btr tag" to (resolved.btr to resolved.btr.copy(alpha = logTagAlpha).compositeOver(cardSurface)),
            "btrFailover tag" to (resolved.btrFailover to resolved.btrFailover.copy(alpha = logTagAlpha).compositeOver(cardSurface))
        )

        pairs.forEach { (label, pair) ->
            val ratio = contrastRatio(pair.first, pair.second)
            assertTrue(
                "$modeLabel $label contrast must be >= 4.5:1 (was ${"%.2f".format(ratio)}:1)",
                ratio >= 4.5
            )
        }
    }

    @Test
    fun lightMiuixSemanticColorsMeetWcagAaContrast() {
        val resolved = resolveMiuixSemanticColors(
            darkTheme = false,
            surfaceContainer = miuixLightSurfaceContainer,
            primaryAccent = miuixLightPrimary,
            onPrimaryVariant = miuixLightOnPrimaryVariant,
            errorAccent = miuixLightError,
            onErrorContainer = miuixLightOnErrorContainer
        )

        assertSemanticContrast(
            modeLabel = "Light",
            resolved = resolved,
            cardSurface = miuixLightSurfaceContainer,
            logTagAlpha = 0.10f
        )
    }

    @Test
    fun darkMiuixSemanticColorsBindOfficialRolesAndMeetWcagAaContrast() {
        val resolved = resolveMiuixSemanticColors(
            darkTheme = true,
            surfaceContainer = miuixDarkSurfaceContainer,
            primaryAccent = miuixDarkPrimary,
            onPrimaryVariant = miuixDarkOnPrimaryVariant,
            errorAccent = miuixDarkError,
            onErrorContainer = miuixDarkOnErrorContainer
        )

        assertEquals(miuixDarkOnPrimaryVariant, resolved.brandMetric)
        assertEquals(miuixDarkOnPrimaryVariant, resolved.activeHeartbeatBadgeText)
        assertEquals(miuixDarkOnErrorContainer, resolved.inactiveBadgeText)

        assertSemanticContrast(
            modeLabel = "Dark",
            resolved = resolved,
            cardSurface = miuixDarkSurfaceContainer,
            logTagAlpha = 0.16f
        )
    }

    @Test
    fun adaptiveHorizontalMarginFollowsHyperOsBreakpoints() {
        assertEquals(12.dp, resolveAdaptiveHorizontalMargin(360.dp))
        assertEquals(12.dp, resolveAdaptiveHorizontalMargin(599.dp))
        assertEquals(24.dp, resolveAdaptiveHorizontalMargin(600.dp))
        assertEquals(24.dp, resolveAdaptiveHorizontalMargin(839.dp))
        assertEquals(36.dp, resolveAdaptiveHorizontalMargin(840.dp))
        assertEquals(36.dp, resolveAdaptiveHorizontalMargin(1280.dp))
    }

    @Test
    fun frostedGlassDefaultsMatchHyperCeilerTokens() {
        val lightSpec = HyperFrostedGlassDefaults.specFor(darkTheme = false)
        val darkSpec = HyperFrostedGlassDefaults.specFor(darkTheme = true)

        assertEquals(Color(0xFAFFFFFF), lightSpec.fallbackColor)
        assertEquals(Color(0xFA2C2C2C), darkSpec.fallbackColor)
        assertTrue(lightSpec.saturation > 1f)
        assertTrue(darkSpec.saturation > 1f)
        assertTrue(lightSpec.tintColor.alpha in 0.6f..0.85f)
        assertTrue(darkSpec.tintColor.alpha in 0.6f..0.85f)
        assertEquals(UiThemeMode.SYSTEM, UiPreferences().themeMode)
    }
}
