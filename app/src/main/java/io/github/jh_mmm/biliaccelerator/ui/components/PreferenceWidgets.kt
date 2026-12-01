package io.github.jh_mmm.biliaccelerator.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import io.github.jh_mmm.biliaccelerator.ui.theme.groupCornerRadius
import io.github.jh_mmm.biliaccelerator.ui.theme.isAcceleratorDarkTheme
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun PreferenceGroupTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    val uiStyle = LocalUiStyle.current
    val semanticColors = acceleratorSemanticColors()
    val titleColor = if (uiStyle == UiStyle.MIUIX) {
        semanticColors.sectionHeader
    } else {
        MaterialTheme.colorScheme.primary
    }

    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = titleColor,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 16.dp, top = 16.dp, bottom = 6.dp)
            .semantics { heading() }
    )
}

@Composable
fun PreferenceGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val uiStyle = LocalUiStyle.current
    val cornerRadius = uiStyle.groupCornerRadius()

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cornerRadius),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

@Composable
fun PreferenceSwitchItem(
    title: String,
    summary: String? = null,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (!enabled) {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                } else if (checked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
        } else if (reserveIconSpace) {
            Spacer(Modifier.width(36.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                    }
                )
            }
        }

        Spacer(Modifier.width(12.dp))

        val uiStyle = LocalUiStyle.current
        val semanticColors = acceleratorSemanticColors()
        val switchColors = if (uiStyle == UiStyle.MIUIX) {
            SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = semanticColors.miuixControlFill,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = semanticColors.miuixSwitchUncheckedTrack,
                uncheckedBorderColor = semanticColors.miuixSwitchUncheckedBorder,
                disabledCheckedThumbColor = Color.White.copy(alpha = 0.72f),
                disabledCheckedTrackColor = semanticColors.miuixControlFill.copy(alpha = 0.38f),
                disabledCheckedBorderColor = Color.Transparent,
                disabledUncheckedThumbColor = Color.White.copy(alpha = 0.65f),
                disabledUncheckedTrackColor = semanticColors.miuixSwitchUncheckedTrack.copy(alpha = 0.55f),
                disabledUncheckedBorderColor = semanticColors.miuixSwitchUncheckedBorder.copy(alpha = 0.38f)
            )
        } else {
            SwitchDefaults.colors()
        }

        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = switchColors
        )
    }
}

@Composable
fun PreferenceDropdownItem(
    title: String,
    selectedValue: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
        } else if (reserveIconSpace) {
            Spacer(Modifier.width(36.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                    }
                )
            }
        }

        Spacer(Modifier.width(8.dp))

        Text(
            text = selectedValue,
            style = MaterialTheme.typography.labelLarge,
            color = if (enabled) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
            },
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 136.dp)
        )

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun PreferenceActionItem(
    title: String,
    summary: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    tintColor: Color? = null,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = (tintColor ?: MaterialTheme.colorScheme.primary).let {
                    if (enabled) it else it.copy(alpha = 0.38f)
                },
                modifier = Modifier.size(24.dp)
            )
            Spacer(Modifier.width(12.dp))
        } else if (reserveIconSpace) {
            Spacer(Modifier.width(36.dp))
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = (tintColor ?: MaterialTheme.colorScheme.onSurface).let {
                    if (enabled) it else it.copy(alpha = 0.38f)
                }
            )
            if (!summary.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.let {
                        if (enabled) it else it.copy(alpha = 0.52f)
                    }
                )
            }
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = if (enabled) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
            },
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * Progressive disclosure item for deep technical details so primary preference rows stay concise.
 */
@Composable
fun PreferenceDisclosureItem(
    title: String,
    details: String,
    modifier: Modifier = Modifier
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reducedMotion = isReducedMotionEnabled()
    val expandedDesc = stringResource(R.string.state_expanded)
    val collapsedDesc = stringResource(R.string.state_collapsed)

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClick = { expanded = !expanded }
                )
                .semantics {
                    stateDescription = if (expanded) expandedDesc else collapsedDesc
                }
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }

        AnimatedVisibility(
            visible = expanded,
            enter = if (reducedMotion) fadeIn(snap()) else fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = if (reducedMotion) fadeOut(snap()) else fadeOut(tween(140)) + shrinkVertically(tween(180))
        ) {
            Text(
                text = details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            )
        }
    }
}

@Composable
fun MiuixSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
    height: Dp = 28.dp,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float>? = null,
    magnetThreshold: Float = 0.035f,
    label: String? = null,
    valueLabel: String? = null,
) {
    require(steps >= 0) { "steps should be >= 0" }
    require(valueRange.start < valueRange.endInclusive) { "valueRange start should be less than end" }

    val view = LocalView.current
    val isDark = isAcceleratorDarkTheme()
    val semanticColors = acceleratorSemanticColors()
    val reducedMotion = isReducedMotionEnabled()
    val onValueChangeState by rememberUpdatedState(onValueChange)
    val onValueChangeFinishedState by rememberUpdatedState(onValueChangeFinished)

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isFocused by interactionSource.collectIsFocusedAsState()
    var isDragging by remember { mutableStateOf(false) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableIntStateOf(0) }
    var trackHeightPx by remember { mutableIntStateOf(0) }

    val coercedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)

    // Spring physics (disabled when OS reduced motion is enabled)
    val progressSpring: AnimationSpec<Float> = remember(isDragging, reducedMotion) {
        when {
            reducedMotion -> snap()
            isDragging -> spring(dampingRatio = 0.90f, stiffness = 1755f)
            else -> spring(dampingRatio = 0.96f, stiffness = 322f)
        }
    }
    val animatedProgressValue by animateFloatAsState(
        targetValue = coercedValue,
        animationSpec = progressSpring,
        label = "MiuixSliderProgress"
    )

    // Thumb bounce scale animation (disabled under reduced motion)
    val isActive = isPressed || isDragging
    val thumbScale by animateFloatAsState(
        targetValue = if (!reducedMotion && isActive) 1.15f else 1.0f,
        animationSpec = if (reducedMotion) snap() else spring(dampingRatio = 0.6f, stiffness = 987f),
        label = "MiuixSliderThumbScale"
    )

    // Subtle track background darkening on press/drag
    val backgroundOverlayAlpha by animateFloatAsState(
        targetValue = if (isActive) 0.06f else 0f,
        animationSpec = if (reducedMotion) snap() else tween(150),
        label = "MiuixSliderOverlayAlpha"
    )

    val stepFractions: FloatArray = remember(steps) {
        if (steps == 0) floatArrayOf() else FloatArray(steps + 2) { it.toFloat() / (steps + 1) }
    }

    val keyPointFractions: FloatArray = remember(keyPoints, stepFractions, valueRange, showKeyPoints) {
        when {
            keyPoints != null -> keyPoints.map {
                ((it - valueRange.start) / (valueRange.endInclusive - valueRange.start)).coerceIn(0f, 1f)
            }.toFloatArray()
            showKeyPoints -> stepFractions
            else -> floatArrayOf()
        }
    }

    // Check magnetic keyPoints first during pointer drag/tap, then fall back to step quantization.
    val resolveValue: (Float, Boolean) -> Float = remember(valueRange, steps, keyPoints, magnetThreshold) {
        { fraction: Float, applyMagnet: Boolean ->
            val clampedFraction = fraction.coerceIn(0f, 1f)
            val rangeSpan = valueRange.endInclusive - valueRange.start
            var magneticSnap: Float? = null
            if (applyMagnet && keyPoints != null && keyPoints.isNotEmpty() && rangeSpan > 0f) {
                var closestPoint = keyPoints[0]
                var minDistance = Float.MAX_VALUE
                for (kp in keyPoints) {
                    val kpFraction = (kp - valueRange.start) / rangeSpan
                    val dist = abs(kpFraction - clampedFraction)
                    if (dist < minDistance) {
                        minDistance = dist
                        closestPoint = kp
                    }
                }
                if (minDistance <= magnetThreshold) {
                    magneticSnap = closestPoint
                }
            }
            when {
                magneticSnap != null -> magneticSnap
                steps > 0 -> {
                    val stepCount = steps + 1
                    val stepIndex = (clampedFraction * stepCount).roundToInt().coerceIn(0, stepCount)
                    valueRange.start + rangeSpan * stepIndex / stepCount
                }
                else -> lerp(valueRange.start, valueRange.endInclusive, clampedFraction)
            }
        }
    }

    var lastHapticValue by remember { mutableFloatStateOf(coercedValue) }
    var edgeFeedbackFired by remember { mutableStateOf(false) }

    fun triggerHapticFeedback(newValue: Float) {
        val isAtStart = newValue <= valueRange.start
        val isAtEnd = newValue >= valueRange.endInclusive
        val isAtBoundary = isAtStart || isAtEnd

        if (isAtBoundary) {
            if (!edgeFeedbackFired) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    view.performHapticFeedback(HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE)
                } else {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                }
                edgeFeedbackFired = true
            }
        } else {
            edgeFeedbackFired = false
            if (newValue != lastHapticValue) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        lastHapticValue = newValue
    }

    fun stepIncrement(): Float {
        val span = valueRange.endInclusive - valueRange.start
        return if (steps > 0) span / (steps + 1) else span / 20f
    }

    fun commitAccessibleValue(targetValue: Float): Boolean {
        if (!enabled) return false
        val span = valueRange.endInclusive - valueRange.start
        val fraction = if (span > 0f) ((targetValue - valueRange.start) / span).coerceIn(0f, 1f) else 0f
        val resolved = resolveValue(fraction, false)
        if (resolved == coercedValue) return false
        onValueChangeState(resolved)
        triggerHapticFeedback(resolved)
        onValueChangeFinishedState?.invoke()
        return true
    }

    // Accessible theming colors (>= 3:1 non-text contrast for track, key points & thumb boundaries)
    val uiStyle = LocalUiStyle.current
    val baseActiveFill = if (uiStyle == UiStyle.MIUIX) {
        semanticColors.miuixControlFill
    } else {
        MaterialTheme.colorScheme.primary
    }
    val activeColor = if (enabled) {
        baseActiveFill
    } else {
        baseActiveFill.copy(alpha = 0.38f)
    }
    val trackBgColor = if (enabled) semanticColors.sliderTrackBg else semanticColors.sliderTrackBgDisabled
    val trackBorderColor = if (enabled) {
        semanticColors.sliderTrackBorder
    } else {
        semanticColors.sliderTrackBorder.copy(alpha = 0.38f)
    }
    val thumbColor = if (enabled) Color.White else Color.White.copy(alpha = 0.65f)
    val thumbStrokeColor = if (enabled) {
        if (isDark) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f) else semanticColors.sliderThumbBorder
    } else {
        semanticColors.sliderThumbBorder.copy(alpha = 0.38f)
    }
    val keyPointColor = if (isDark) Color.White.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.34f)
    val keyPointForegroundColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = if (enabled) 0.78f else 0.45f)
    val focusRingColor = MaterialTheme.colorScheme.primary

    // Outer touch target enforces >= 48dp height while centering the visual track.
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) {
                if (!label.isNullOrBlank()) {
                    contentDescription = label
                }
                if (!valueLabel.isNullOrBlank()) {
                    stateDescription = valueLabel
                }
                if (!enabled) {
                    disabled()
                }
                setProgress(label = label) { targetValue ->
                    commitAccessibleValue(targetValue)
                }
            }
            .progressSemantics(coercedValue, valueRange, steps)
            .focusable(enabled = enabled, interactionSource = interactionSource)
            .onKeyEvent { keyEvent ->
                if (!enabled || keyEvent.type != KeyEventType.KeyDown) return@onKeyEvent false
                val delta = stepIncrement()
                when (keyEvent.key) {
                    Key.DirectionLeft, Key.DirectionDown -> commitAccessibleValue(coercedValue - delta)
                    Key.DirectionRight, Key.DirectionUp -> commitAccessibleValue(coercedValue + delta)
                    Key.MoveHome -> commitAccessibleValue(valueRange.start)
                    Key.MoveEnd -> commitAccessibleValue(valueRange.endInclusive)
                    else -> false
                }
            }
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(valueRange, steps, keyPoints, magnetThreshold) {
                            detectTapGestures { offset ->
                                val thumbRadius = trackHeightPx / 2f
                                val availableWidth = (trackWidthPx - 2f * thumbRadius).coerceAtLeast(1f)
                                val fraction = ((offset.x - thumbRadius) / availableWidth).coerceIn(0f, 1f)
                                val newValue = resolveValue(fraction, true)
                                onValueChangeState(newValue)
                                triggerHapticFeedback(newValue)
                                onValueChangeFinishedState?.invoke()
                            }
                        }
                        .draggable(
                            orientation = Orientation.Horizontal,
                            interactionSource = interactionSource,
                            state = rememberDraggableState { delta ->
                                dragOffset += delta
                                val thumbRadius = trackHeightPx / 2f
                                val availableWidth = (trackWidthPx - 2f * thumbRadius).coerceAtLeast(1f)
                                val fraction = ((dragOffset - thumbRadius) / availableWidth).coerceIn(0f, 1f)
                                val newValue = resolveValue(fraction, true)
                                onValueChangeState(newValue)
                                triggerHapticFeedback(newValue)
                            },
                            onDragStarted = { offset ->
                                isDragging = true
                                dragOffset = offset.x
                                val thumbRadius = trackHeightPx / 2f
                                val availableWidth = (trackWidthPx - 2f * thumbRadius).coerceAtLeast(1f)
                                val fraction = ((offset.x - thumbRadius) / availableWidth).coerceIn(0f, 1f)
                                val newValue = resolveValue(fraction, true)
                                onValueChangeState(newValue)
                                triggerHapticFeedback(newValue)
                            },
                            onDragStopped = {
                                isDragging = false
                                onValueChangeFinishedState?.invoke()
                            }
                        )
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .onSizeChanged {
                    trackWidthPx = it.width
                    trackHeightPx = it.height
                }
                .then(
                    if (isFocused) {
                        Modifier.border(width = 2.dp, color = focusRingColor, shape = CircleShape)
                    } else {
                        Modifier.border(width = 1.dp, color = trackBorderColor, shape = CircleShape)
                    }
                )
                .clip(CircleShape)
                .drawBehind {
                    drawRect(trackBgColor)
                    if (backgroundOverlayAlpha > 0f) {
                        drawRect(Color.Black, alpha = backgroundOverlayAlpha)
                    }
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
                val barWidth = size.width
                val barHeight = size.height
                val thumbRadius = barHeight / 2f
                val availableWidth = (barWidth - 2f * thumbRadius).coerceAtLeast(0f)
                val rangeSpan = valueRange.endInclusive - valueRange.start
                val fraction = if (rangeSpan > 0f) {
                    ((animatedProgressValue - valueRange.start) / rangeSpan).coerceIn(0f, 1f)
                } else 0f

                val centerX = thumbRadius + fraction * availableWidth
                val centerY = barHeight / 2f
                val knobRadius = thumbRadius * 0.72f * thumbScale

                // 1. Active Progress Fill
                drawLine(
                    color = activeColor,
                    start = Offset(0f, centerY),
                    end = Offset(centerX, centerY),
                    strokeWidth = barHeight,
                    cap = StrokeCap.Round
                )

                // 2. Key Point Indicator Dots
                if (showKeyPoints && keyPointFractions.isNotEmpty()) {
                    val keyPointRadius = barHeight / 7.5f
                    for (stepFraction in keyPointFractions) {
                        val kpX = thumbRadius + stepFraction * availableWidth
                        val isSelected = kpX <= centerX
                        val kpColor = if (isSelected) keyPointForegroundColor else keyPointColor
                        drawCircle(
                            color = kpColor,
                            radius = keyPointRadius,
                            center = Offset(kpX, centerY)
                        )
                    }
                }

                // 3. Thumb Knob with high-contrast boundary stroke & ambient shadow
                if (enabled) {
                    drawCircle(
                        color = Color.Black.copy(alpha = if (isDark) 0.28f else 0.16f),
                        radius = knobRadius + 1.2.dp.toPx(),
                        center = Offset(centerX, centerY + 0.8.dp.toPx())
                    )
                }
                drawCircle(
                    color = thumbColor,
                    radius = knobRadius,
                    center = Offset(centerX, centerY)
                )
                drawCircle(
                    color = thumbStrokeColor,
                    radius = knobRadius,
                    center = Offset(centerX, centerY),
                    style = Stroke(width = if (isDark) 1.5.dp.toPx() else 1.dp.toPx())
                )
            }
        }
    }
}

@Composable
fun PreferenceSliderItem(
    title: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int = 0,
    valueLabel: String,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    enabled: Boolean = true,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float>? = null,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                    },
                    modifier = Modifier.size(24.dp)
                )
                Spacer(Modifier.width(12.dp))
            } else if (reserveIconSpace) {
                Spacer(Modifier.width(36.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                    }
                )
                if (!summary.isNullOrEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.52f)
                        }
                    )
                }
            }

            Spacer(Modifier.width(8.dp))

            Text(
                text = valueLabel,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.38f)
                },
                maxLines = 1,
                softWrap = false
            )
        }

        Spacer(Modifier.height(4.dp))

        MiuixSlider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            showKeyPoints = showKeyPoints,
            keyPoints = keyPoints,
            onValueChangeFinished = onValueChangeFinished,
            label = title,
            valueLabel = valueLabel,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun PreferenceDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}
