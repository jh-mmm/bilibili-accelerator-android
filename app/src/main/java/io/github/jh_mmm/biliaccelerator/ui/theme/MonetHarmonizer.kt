package io.github.jh_mmm.biliaccelerator.ui.theme

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/**
 * Lightweight perceptual color harmonizer modeled after Material Color Utilities'
 * `Blend.harmonize(designColor, sourceColor)` algorithm.
 *
 * Uses the perceptual OKLCH color space so hue shifts toward the active Monet primary
 * color preserve perceptual lightness and WCAG contrast while keeping semantic identity intact.
 */
object MonetHarmonizer {

    private const val DEFAULT_MAX_ROTATION_DEGREES = 15.0
    private const val MIN_DESIGN_CHROMA = 0.01
    private const val MIN_SOURCE_CHROMA = 0.015
    private const val FULL_SOURCE_CHROMA = 0.06

    /**
     * Shifts [designColor]'s perceptual hue toward [sourceColor]'s hue by up to
     * [maxRotationDegrees] (at 50% of the shortest angular distance), preserving
     * perceptual lightness so contrast remains safe across light and dark themes.
     */
    fun harmonize(
        designColor: Color,
        sourceColor: Color,
        maxRotationDegrees: Double = DEFAULT_MAX_ROTATION_DEGREES
    ): Color {
        val designOklch = colorToOklch(designColor)
        val sourceOklch = colorToOklch(sourceColor)

        if (designOklch.c < MIN_DESIGN_CHROMA || sourceOklch.c < MIN_SOURCE_CHROMA) {
            return designColor
        }

        val signedDiff = shortestSignedAngleDegrees(designOklch.h, sourceOklch.h)
        if (abs(signedDiff) < 1e-4) {
            return designColor
        }

        val chromaFactor = ((sourceOklch.c - MIN_SOURCE_CHROMA) / (FULL_SOURCE_CHROMA - MIN_SOURCE_CHROMA))
            .coerceIn(0.0, 1.0)
        val rotationMagnitude = (abs(signedDiff) * 0.5).coerceAtMost(maxRotationDegrees) * chromaFactor
        val direction = if (signedDiff >= 0.0) 1.0 else -1.0
        val targetHue = sanitizeDegrees(designOklch.h + direction * rotationMagnitude)

        return oklchToColor(
            l = designOklch.l,
            c = designOklch.c,
            hDegrees = targetHue,
            alpha = designColor.alpha
        )
    }

    internal data class Oklch(val l: Double, val c: Double, val h: Double)

    internal fun colorToOklch(color: Color): Oklch {
        val r = srgbToLinear(color.red.toDouble())
        val g = srgbToLinear(color.green.toDouble())
        val b = srgbToLinear(color.blue.toDouble())

        val l = 0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b
        val m = 0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b
        val s = 0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b

        val lCbrt = cbrt(l)
        val mCbrt = cbrt(m)
        val sCbrt = cbrt(s)

        val okL = 0.2104542553 * lCbrt + 0.7936177850 * mCbrt - 0.0040720468 * sCbrt
        val okA = 1.9779984951 * lCbrt - 2.4285922050 * mCbrt + 0.4505937099 * sCbrt
        val okB = 0.0259040371 * lCbrt + 0.7827717662 * mCbrt - 0.8086757660 * sCbrt

        val chroma = hypot(okA, okB)
        val hue = sanitizeDegrees(Math.toDegrees(atan2(okB, okA)))
        return Oklch(okL, chroma, hue)
    }

    internal fun oklchToColor(l: Double, c: Double, hDegrees: Double, alpha: Float = 1f): Color {
        val hRad = Math.toRadians(hDegrees)
        val cosH = cos(hRad)
        val sinH = sin(hRad)

        fun toLinearRgb(chroma: Double): Triple<Double, Double, Double> {
            val a = chroma * cosH
            val b = chroma * sinH

            val lCbrt = l + 0.3963377774 * a + 0.2158037573 * b
            val mCbrt = l - 0.1055613458 * a - 0.0638541728 * b
            val sCbrt = l - 0.0894841775 * a - 1.2914855480 * b

            val lLin = lCbrt * lCbrt * lCbrt
            val mLin = mCbrt * mCbrt * mCbrt
            val sLin = sCbrt * sCbrt * sCbrt

            val rLin = +4.0767416621 * lLin - 3.3077115913 * mLin + 0.2309699292 * sLin
            val gLin = -1.2684380046 * lLin + 2.6097574011 * mLin - 0.3413193965 * sLin
            val bLin = -0.0041960863 * lLin - 0.7034186147 * mLin + 1.7076147010 * sLin
            return Triple(rLin, gLin, bLin)
        }

        fun inGamut(rgb: Triple<Double, Double, Double>): Boolean {
            return rgb.first in 0.0..1.0 && rgb.second in 0.0..1.0 && rgb.third in 0.0..1.0
        }

        var rgb = toLinearRgb(c)
        if (!inGamut(rgb) && c > 0.0) {
            // Binary-search chroma downward while preserving perceptual lightness L and hue H.
            var low = 0.0
            var high = c
            repeat(12) {
                val mid = (low + high) * 0.5
                val candidate = toLinearRgb(mid)
                if (inGamut(candidate)) {
                    low = mid
                    rgb = candidate
                } else {
                    high = mid
                }
            }
            rgb = toLinearRgb(low)
        }

        return Color(
            red = linearToSrgb(rgb.first.coerceIn(0.0, 1.0)),
            green = linearToSrgb(rgb.second.coerceIn(0.0, 1.0)),
            blue = linearToSrgb(rgb.third.coerceIn(0.0, 1.0)),
            alpha = alpha
        )
    }

    internal fun shortestSignedAngleDegrees(from: Double, to: Double): Double {
        var diff = (to - from) % 360.0
        if (diff > 180.0) diff -= 360.0
        if (diff < -180.0) diff += 360.0
        return diff
    }

    private fun sanitizeDegrees(degrees: Double): Double {
        val modded = degrees % 360.0
        return if (modded < 0.0) modded + 360.0 else modded
    }

    private fun srgbToLinear(channel: Double): Double {
        return if (channel <= 0.04045) {
            channel / 12.92
        } else {
            ((channel + 0.055) / 1.055).pow(2.4)
        }
    }

    private fun linearToSrgb(channel: Double): Float {
        val srgb = if (channel <= 0.0031308) {
            channel * 12.92
        } else {
            1.055 * channel.pow(1.0 / 2.4) - 0.055
        }
        return srgb.coerceIn(0.0, 1.0).toFloat()
    }
}
