package io.github.jh_mmm.biliaccelerator.ui.components

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader as AndroidShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * Visual recipe ported from HyperCeiler's fixed docked bottom bar (`SwitchView` / `Mask.Pured_Regular`):
 * - Real-time GPU backdrop Gaussian blur (`26.dp`, matching HyperOS blur level ~40)
 * - HyperOS `Pured_Regular` saturation boost + translucent frosted veil (Light / Dark)
 * - Subtle screen-space micro-grain (`0.0045f`) to prevent 8-bit gradient banding
 * - Exact HyperCeiler `switch_view_background_color` fallback on Android < 12 (`#FAFFFFFF` / `#FA2C2C2C`)
 */
@Immutable
data class HyperFrostedGlassSpec(
    val tintColor: Color,
    val saturation: Float,
    val fallbackColor: Color
)

object HyperFrostedGlassDefaults {
    val BlurRadius: Dp = 26.dp
    const val NoiseCoefficient: Float = 0.0045f

    val LightSpec: HyperFrostedGlassSpec = HyperFrostedGlassSpec(
        tintColor = Color(0xBDFFFFFF),
        saturation = 1.18f,
        fallbackColor = Color(0xFAFFFFFF)
    )

    val DarkSpec: HyperFrostedGlassSpec = HyperFrostedGlassSpec(
        tintColor = Color(0xB8252527),
        saturation = 1.22f,
        fallbackColor = Color(0xFA2C2C2C)
    )

    fun specFor(darkTheme: Boolean): HyperFrostedGlassSpec =
        if (darkTheme) DarkSpec else LightSpec
}

@Stable
class FrostedBackdropState internal constructor(
    internal val graphicsLayer: GraphicsLayer
) {
    internal var sourceCoordinates: LayoutCoordinates? by mutableStateOf(null)
}

@Composable
fun rememberFrostedBackdropState(): FrostedBackdropState {
    val graphicsLayer = rememberGraphicsLayer()
    return remember(graphicsLayer) { FrostedBackdropState(graphicsLayer) }
}

/**
 * Marks the scrolling page container as the live backdrop source recorded into [state].
 */
fun Modifier.frostedBackdropSource(state: FrostedBackdropState): Modifier =
    this
        .onGloballyPositioned { coordinates ->
            state.sourceCoordinates = coordinates
        }
        .drawWithContent {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && size.width > 0f && size.height > 0f) {
                state.graphicsLayer.record {
                    this@drawWithContent.drawContent()
                }
                drawLayer(state.graphicsLayer)
            } else {
                drawContent()
            }
        }

/**
 * Renders a real-time HyperOS `Pured_Regular` frosted glass backdrop sampled from [state].
 */
fun Modifier.hyperFrostedGlass(
    state: FrostedBackdropState,
    darkTheme: Boolean,
    surfaceColor: Color,
    blurRadius: Dp = HyperFrostedGlassDefaults.BlurRadius
): Modifier = composed {
    val spec = remember(darkTheme) { HyperFrostedGlassDefaults.specFor(darkTheme) }

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        return@composed this.drawBehind {
            drawRect(color = spec.fallbackColor)
        }
    }

    val density = LocalDensity.current
    val radiusPx = with(density) { blurRadius.toPx() }.coerceAtLeast(1f)
    val blurLayer = rememberGraphicsLayer()
    var targetCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val effectBundle = remember(radiusPx, spec) {
        buildFrostedRenderEffect(radiusPx = radiusPx, spec = spec)
    }

    this
        .onGloballyPositioned { coordinates ->
            targetCoordinates = coordinates
        }
        .drawBehind {
            val src = state.sourceCoordinates
            val dst = targetCoordinates
            if (src != null && dst != null && src.isAttached && dst.isAttached &&
                size.width > 0f && size.height > 0f
            ) {
                val offset = dst.localPositionOf(src, Offset.Zero)
                val layerSize = IntSize(
                    width = ceil(size.width).toInt().coerceAtLeast(1),
                    height = ceil(size.height).toInt().coerceAtLeast(1)
                )
                blurLayer.renderEffect = effectBundle.renderEffect
                blurLayer.clip = true
                blurLayer.record(size = layerSize) {
                    drawRect(color = surfaceColor)
                    translate(left = offset.x, top = offset.y) {
                        drawLayer(state.graphicsLayer)
                    }
                }
                drawLayer(blurLayer)
                if (!effectBundle.includesTintOverlay) {
                    drawRect(color = spec.tintColor)
                }
            } else {
                drawRect(color = spec.fallbackColor)
            }
        }
}

private data class FrostedEffectBundle(
    val renderEffect: RenderEffect,
    val includesTintOverlay: Boolean
)

@RequiresApi(Build.VERSION_CODES.S)
private fun buildFrostedRenderEffect(
    radiusPx: Float,
    spec: HyperFrostedGlassSpec
): FrostedEffectBundle {
    val blurEffect = AndroidRenderEffect.createBlurEffect(
        radiusPx,
        radiusPx,
        AndroidShader.TileMode.CLAMP
    )

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val agslEffect = runCatching {
            createAgslFrostedEffect(blurEffect, spec)
        }.getOrNull()
        if (agslEffect != null) {
            return FrostedEffectBundle(
                renderEffect = agslEffect.asComposeRenderEffect(),
                includesTintOverlay = true
            )
        }
    }

    val saturationMatrix = ColorMatrix().apply { setSaturation(spec.saturation) }
    val saturationEffect = AndroidRenderEffect.createColorFilterEffect(
        ColorMatrixColorFilter(saturationMatrix)
    )
    return FrostedEffectBundle(
        renderEffect = AndroidRenderEffect.createChainEffect(saturationEffect, blurEffect).asComposeRenderEffect(),
        includesTintOverlay = false
    )
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createAgslFrostedEffect(
    blurEffect: AndroidRenderEffect,
    spec: HyperFrostedGlassSpec
): AndroidRenderEffect {
    val shader = RuntimeShader(HYPER_FROSTED_GLASS_AGSL).apply {
        setFloatUniform(
            "tintColor",
            spec.tintColor.red,
            spec.tintColor.green,
            spec.tintColor.blue,
            spec.tintColor.alpha
        )
        setFloatUniform("saturation", spec.saturation)
        setFloatUniform("noiseAmount", HyperFrostedGlassDefaults.NoiseCoefficient)
    }
    val shaderEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
    return AndroidRenderEffect.createChainEffect(shaderEffect, blurEffect)
}

private const val HYPER_FROSTED_GLASS_AGSL = """
    uniform shader content;
    uniform float4 tintColor;
    uniform float saturation;
    uniform float noiseAmount;

    half4 main(float2 fragCoord) {
        float4 src = float4(content.eval(fragCoord));
        float3 rgb = src.rgb;
        float luma = dot(rgb, float3(0.2126, 0.7152, 0.0722));
        rgb = mix(float3(luma), rgb, saturation);
        rgb = mix(rgb, tintColor.rgb, tintColor.a);
        float n = fract(sin(dot(fragCoord, float2(12.9898, 78.233))) * 43758.5453);
        rgb += (n - 0.5) * noiseAmount;
        return half4(clamp(rgb, 0.0, 1.0), 1.0);
    }
"""
