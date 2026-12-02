package io.github.jh_mmm.biliaccelerator.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SpinnerEntry
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.extra.WindowDropdown
import top.yukonga.miuix.kmp.extra.WindowSpinner
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Slider as MiuixOfficialSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText

@Composable
fun PreferenceGroupTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        SmallTitle(
            text = title,
            insideMargin = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
            modifier = modifier
                .fillMaxWidth()
                .semantics { heading() }
        )
        return
    }

    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.primary,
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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixCard(
            modifier = modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            content = content
        )
        return
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        content = content
    )
}

@Composable
private fun MiuixPreferenceStartIcon(
    icon: ImageVector?,
    reserveIconSpace: Boolean,
    enabled: Boolean,
    tintColor: Color? = null
): (@Composable () -> Unit)? = when {
    icon != null -> {
        {
            val resolvedTint = when {
                tintColor != null && enabled -> tintColor
                tintColor != null -> tintColor.copy(alpha = 0.38f)
                enabled -> MiuixTheme.colorScheme.onSurfaceSecondary
                else -> MiuixTheme.colorScheme.disabledOnSecondaryVariant
            }
            MiuixIcon(
                imageVector = icon,
                contentDescription = null,
                tint = resolvedTint,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .size(22.dp)
            )
        }
    }
    reserveIconSpace -> {
        { Spacer(Modifier.width(30.dp)) }
    }
    else -> null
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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        SuperSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            title = title,
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled
            ),
            enabled = enabled,
            modifier = modifier
        )
        return
    }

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

        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled
        )
    }
}

/**
 * Inline single-choice preference:
 * - In MIUIX style: delegates to official [WindowDropdown] (in-place floating popup + up-down arrow).
 * - In Material 3 style: renders the Material 3 selector row and invokes [onMaterialDialogClick].
 */
@Composable
fun PreferenceInlineDropdownItem(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    selectedValueDisplay: String,
    onMaterialDialogClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    enabled: Boolean = true,
    maxPopupHeight: Dp? = 360.dp
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val safeIndex = if (items.isNotEmpty()) selectedIndex.coerceIn(0, items.lastIndex) else 0
        WindowDropdown(
            items = items,
            selectedIndex = safeIndex,
            title = title,
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled
            ),
            maxHeight = maxPopupHeight,
            enabled = enabled,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier
        )
        return
    }

    PreferenceDropdownItem(
        title = title,
        selectedValue = selectedValueDisplay,
        onClick = onMaterialDialogClick,
        modifier = modifier,
        summary = summary,
        icon = icon,
        reserveIconSpace = reserveIconSpace,
        enabled = enabled
    )
}

data class PreferenceSpinnerOption(
    val title: String,
    val summary: String? = null
)

/**
 * Inline single-choice preference with per-option descriptions:
 * - In MIUIX style: delegates to official [WindowSpinner] ([SpinnerEntry] with title + summary).
 * - In Material 3 style: renders the Material 3 selector row and invokes [onMaterialDialogClick].
 */
@Composable
fun PreferenceSpinnerItem(
    title: String,
    options: List<PreferenceSpinnerOption>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    selectedValueDisplay: String,
    onMaterialDialogClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    icon: ImageVector? = null,
    reserveIconSpace: Boolean = false,
    enabled: Boolean = true,
    maxPopupHeight: Dp? = 360.dp
) {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val safeIndex = if (options.isNotEmpty()) selectedIndex.coerceIn(0, options.lastIndex) else 0
        val entries = remember(options) {
            options.map { SpinnerEntry(title = it.title, summary = it.summary) }
        }
        WindowSpinner(
            items = entries,
            selectedIndex = safeIndex,
            title = title,
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled
            ),
            maxHeight = maxPopupHeight,
            enabled = enabled,
            onSelectedIndexChange = onSelectedIndexChange,
            modifier = modifier
        )
        return
    }

    PreferenceDropdownItem(
        title = title,
        selectedValue = selectedValueDisplay,
        onClick = onMaterialDialogClick,
        modifier = modifier,
        summary = summary,
        icon = icon,
        reserveIconSpace = reserveIconSpace,
        enabled = enabled
    )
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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        SuperArrow(
            title = title,
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled
            ),
            endActions = {
                MiuixText(
                    text = selectedValue,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = if (enabled) {
                        MiuixTheme.colorScheme.onSurfaceVariantActions
                    } else {
                        MiuixTheme.colorScheme.disabledOnSecondaryVariant
                    },
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 136.dp)
                )
            },
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
        )
        return
    }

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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        SuperArrow(
            title = title,
            titleColor = if (tintColor != null) {
                BasicComponentDefaults.titleColor(
                    color = tintColor,
                    disabledColor = tintColor.copy(alpha = 0.38f)
                )
            } else {
                BasicComponentDefaults.titleColor()
            },
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled,
                tintColor = tintColor
            ),
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
        )
        return
    }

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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        BasicComponent(
            modifier = modifier,
            title = title,
            summary = summary,
            startAction = MiuixPreferenceStartIcon(
                icon = icon,
                reserveIconSpace = reserveIconSpace,
                enabled = enabled
            ),
            endActions = {
                MiuixText(
                    text = valueLabel,
                    style = MiuixTheme.textStyles.body2.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = if (enabled) {
                        MiuixTheme.colorScheme.onSurfaceVariantActions
                    } else {
                        MiuixTheme.colorScheme.disabledOnSecondaryVariant
                    },
                    maxLines = 1,
                    softWrap = false
                )
            },
            bottomAction = {
                MiuixOfficialSlider(
                    value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                    onValueChange = onValueChange,
                    enabled = enabled,
                    valueRange = valueRange,
                    steps = steps,
                    onValueChangeFinished = onValueChangeFinished,
                    hapticEffect = MiuixSliderDefaults.SliderHapticEffect.Step,
                    showKeyPoints = showKeyPoints,
                    keyPoints = keyPoints,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .semantics {
                            contentDescription = title
                            stateDescription = valueLabel
                        }
                )
            },
            enabled = enabled
        )
        return
    }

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

        val view = LocalView.current
        var lastHapticStep by remember { mutableIntStateOf(value.roundToInt()) }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { newValue ->
                val rounded = newValue.roundToInt()
                if (rounded != lastHapticStep) {
                    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                    lastHapticStep = rounded
                }
                onValueChange(newValue)
            },
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            onValueChangeFinished = onValueChangeFinished,
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = title
                    stateDescription = valueLabel
                }
        )
    }
}

@Composable
fun PreferenceDivider() {
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        return
    }
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        thickness = 0.6.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}
