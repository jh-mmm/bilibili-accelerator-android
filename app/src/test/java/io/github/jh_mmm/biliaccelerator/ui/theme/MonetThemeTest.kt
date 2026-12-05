package io.github.jh_mmm.biliaccelerator.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkColorScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightColorScheme
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class MonetThemeTest {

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

    @Test
    fun harmonizerShiftsHueTowardSourceWithinCapAndPreservesLightness() {
        val designGreen = Color(0xFF146C2E)
        val warmSeed = Color(0xFFB35C00)

        val before = MonetHarmonizer.colorToOklch(designGreen)
        val harmonized = MonetHarmonizer.harmonize(designGreen, warmSeed)
        val after = MonetHarmonizer.colorToOklch(harmonized)
        val source = MonetHarmonizer.colorToOklch(warmSeed)

        val hueDelta = abs(MonetHarmonizer.shortestSignedAngleDegrees(before.h, after.h))
        assertTrue("Expected hue shift > 1 deg, got $hueDelta", hueDelta > 1.0)
        assertTrue("Expected hue shift <= 15.5 deg, got $hueDelta", hueDelta <= 15.5)

        val distBefore = abs(MonetHarmonizer.shortestSignedAngleDegrees(before.h, source.h))
        val distAfter = abs(MonetHarmonizer.shortestSignedAngleDegrees(after.h, source.h))
        assertTrue("Harmonized hue should move closer to source ($distBefore -> $distAfter)", distAfter < distBefore)

        assertTrue(
            "Perceptual lightness should stay close (${before.l} vs ${after.l})",
            abs(before.l - after.l) < 0.03
        )
    }

    @Test
    fun harmonizerPreservesAlphaAndLeavesNeutralUnchanged() {
        val neutralGrey = Color(0xFF808080)
        val vividPrimary = Color(0xFF6750A4)
        assertEquals(neutralGrey, MonetHarmonizer.harmonize(neutralGrey, vividPrimary))

        val designRed = Color(0xFFB71C1C)
        assertEquals(designRed, MonetHarmonizer.harmonize(designRed, neutralGrey))

        val translucentGreen = Color(0x80146C2E)
        val harmonized = MonetHarmonizer.harmonize(translucentGreen, vividPrimary)
        assertEquals(translucentGreen.alpha, harmonized.alpha, 1e-4f)
    }

    @Test
    fun dynamicMaterial3SemanticColorsBindRolesAndHarmonizeMetrics() {
        val dynamicLight = lightColorScheme(
            primary = Color(0xFF7D5260),
            onPrimary = Color.White,
            primaryContainer = Color(0xFFFFD8E4),
            onPrimaryContainer = Color(0xFF31111D),
            error = Color(0xFFBA1A1A),
            onError = Color.White,
            errorContainer = Color(0xFFFFDAD6),
            onErrorContainer = Color(0xFF410002),
            surface = Color(0xFFFFFBFE),
            surfaceContainerLow = Color(0xFFF7F2F5),
            surfaceContainerHigh = Color(0xFFECE6EA),
            surfaceContainerHighest = Color(0xFFE6E0E4),
            outline = Color(0xFF79747E),
            outlineVariant = Color(0xFFCAC4D0)
        )

        val resolved = resolveSemanticColors(
            darkTheme = false,
            style = UiStyle.MATERIAL3,
            isDynamicColorActive = true,
            colorScheme = dynamicLight
        )

        assertEquals(dynamicLight.primary, resolved.brandMetric)
        assertEquals(dynamicLight.primaryContainer, resolved.activeHeartbeatContainer)
        assertEquals(dynamicLight.onPrimaryContainer, resolved.activeHeartbeatBadgeText)
        assertEquals(dynamicLight.onPrimaryContainer, resolved.activeHeartbeatOnContainer)
        assertEquals(dynamicLight.errorContainer, resolved.inactiveContainer)
        assertEquals(dynamicLight.onErrorContainer, resolved.inactiveBadgeText)
        assertEquals(dynamicLight.onErrorContainer, resolved.inactiveOnContainer)
        assertEquals(dynamicLight.surfaceContainerHighest, resolved.sliderTrackBg)
        assertEquals(dynamicLight.outline, resolved.sliderTrackBorder)

        // Semantic tokens should harmonize away from hardcoded static hex
        assertNotEquals(LightSemanticColors.upos, resolved.upos)
        assertNotEquals(LightSemanticColors.activeEffectiveContainer, resolved.activeEffectiveContainer)

        // Harmonized text must remain WCAG AA (>= 4.5:1) legible on container & card surfaces
        assertTrue(
            "Harmonized UPOS text contrast should remain >= 4.5",
            contrastRatio(resolved.upos, dynamicLight.surfaceContainerLow) >= 4.5
        )
        assertTrue(
            "Harmonized activeEffective badge text contrast should remain >= 4.5",
            contrastRatio(resolved.activeEffectiveBadgeText, resolved.activeEffectiveBadgeBg) >= 4.5
        )
    }

    @Test
    fun dynamicDarkSemanticColorsMaintainContrast() {
        val dynamicDark = darkColorScheme(
            primary = Color(0xFFEFB8C8),
            onPrimary = Color(0xFF492532),
            primaryContainer = Color(0xFF633B48),
            onPrimaryContainer = Color(0xFFFFD8E4),
            error = Color(0xFFFFB4AB),
            onError = Color(0xFF690005),
            errorContainer = Color(0xFF93000A),
            onErrorContainer = Color(0xFFFFDAD6),
            surface = Color(0xFF141218),
            surfaceContainerLow = Color(0xFF1D1B20),
            surfaceContainerHigh = Color(0xFF2B2930),
            surfaceContainerHighest = Color(0xFF36343B),
            outline = Color(0xFF938F99),
            outlineVariant = Color(0xFF49454F)
        )

        val resolved = resolveSemanticColors(
            darkTheme = true,
            style = UiStyle.MATERIAL3,
            isDynamicColorActive = true,
            colorScheme = dynamicDark
        )

        assertTrue(
            "Dark harmonized PCDN contrast should remain >= 4.5",
            contrastRatio(resolved.pcdn, dynamicDark.surfaceContainerLow) >= 4.5
        )
        assertTrue(
            "Dark harmonized UPOS contrast should remain >= 4.5",
            contrastRatio(resolved.upos, dynamicDark.surfaceContainerLow) >= 4.5
        )
        assertTrue(
            "Dark harmonized activeEffective badge text contrast should remain >= 4.5",
            contrastRatio(resolved.activeEffectiveBadgeText, resolved.activeEffectiveBadgeBg) >= 4.5
        )
    }

    @Test
    fun staticMaterial3ColorSchemesDefineCompleteRoles() {
        val defaultLight = lightColorScheme()
        val defaultDark = darkColorScheme()

        assertNotEquals(defaultLight.tertiary, Material3LightColorScheme.tertiary)
        assertNotEquals(defaultLight.tertiaryContainer, Material3LightColorScheme.tertiaryContainer)
        assertNotEquals(defaultLight.inverseSurface, Material3LightColorScheme.inverseSurface)
        assertNotEquals(defaultLight.surfaceDim, Material3LightColorScheme.surfaceDim)
        assertEquals(Material3LightColorScheme.surface, Material3LightColorScheme.background)

        assertNotEquals(defaultDark.tertiary, Material3DarkColorScheme.tertiary)
        assertNotEquals(defaultDark.tertiaryContainer, Material3DarkColorScheme.tertiaryContainer)
        assertNotEquals(defaultDark.inverseSurface, Material3DarkColorScheme.inverseSurface)
        assertNotEquals(defaultDark.surfaceBright, Material3DarkColorScheme.surfaceBright)
        assertEquals(Material3DarkColorScheme.surface, Material3DarkColorScheme.background)

        // Default preference keeps dynamic color enabled for Material 3 styles on Android 12+
        assertTrue(UiPreferences().dynamicColor)
    }

    @Test
    fun miuixColorSchemesAlignWithOfficialHyperOsTokens() {
        assertEquals(Color(0xFF3482FF), MiuixLightColorScheme.primary)
        assertEquals(Color(0xFFF7F7F7), MiuixLightColorScheme.surface)
        assertEquals(Color(0xFFFFFFFF), MiuixLightColorScheme.surfaceContainer)

        assertEquals(Color(0xFF277AF7), MiuixDarkColorScheme.primary)
        assertEquals(Color(0xFF000000), MiuixDarkColorScheme.surface)
        assertEquals(Color(0xFF242424), MiuixDarkColorScheme.surfaceContainer)
    }

    @Test
    fun miuixSemanticColorsBindToOfficialMiuixColorScheme() {
        val officialLight = miuixLightColorScheme()
        val resolvedLight = resolveMiuixSemanticColors(darkTheme = false, miuixColors = officialLight)
        assertEquals(officialLight.primary, resolvedLight.brandMetric)
        assertEquals(officialLight.primary, resolvedLight.activeHeartbeatBadgeText)
        assertEquals(officialLight.error, resolvedLight.inactiveBadgeText)
        assertEquals(officialLight.onSurface, resolvedLight.heroTitle)

        val officialDark = miuixDarkColorScheme()
        val resolvedDark = resolveMiuixSemanticColors(darkTheme = true, miuixColors = officialDark)
        assertEquals(officialDark.primary, resolvedDark.brandMetric)
        assertEquals(officialDark.primary, resolvedDark.activeHeartbeatBadgeText)
        assertEquals(officialDark.error, resolvedDark.inactiveBadgeText)
        assertEquals(officialDark.onSurface, resolvedDark.heroTitle)
    }
}
