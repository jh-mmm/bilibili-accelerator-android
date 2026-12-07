package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.ui.theme.horizontalContentMargin
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SpinnerEntry
import top.yukonga.miuix.kmp.extra.SuperArrow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.extra.WindowDropdown
import top.yukonga.miuix.kmp.extra.WindowSpinner
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Slider as MiuixOfficialSlider
import top.yukonga.miuix.kmp.basic.SliderDefaults as MiuixSliderDefaults
import top.yukonga.miuix.kmp.basic.Text as MiuixText

@Composable
fun PreferenceGroupTitle(
    title: String,
    modifier: Modifier = Modifier
) {
    val horizontalMargin = horizontalContentMargin()
    SmallTitle(
        text = title,
        insideMargin = PaddingValues(
            horizontal = horizontalMargin + 16.dp,
            vertical = 8.dp
        ),
        modifier = modifier
            .fillMaxWidth()
            .semantics { heading() }
    )
}

@Composable
fun PreferenceGroupCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val horizontalMargin = horizontalContentMargin()
    MiuixCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = horizontalMargin),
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
    enabled: Boolean = true
) {
    SuperSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        title = title,
        summary = summary,
        enabled = enabled,
        modifier = modifier
    )
}

/**
 * Inline single-choice preference backed by Miuix [WindowDropdown].
 */
@Composable
fun PreferenceInlineDropdownItem(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    maxPopupHeight: Dp? = 360.dp
) {
    val safeIndex = if (items.isNotEmpty()) selectedIndex.coerceIn(0, items.lastIndex) else 0
    WindowDropdown(
        items = items,
        selectedIndex = safeIndex,
        title = title,
        summary = summary,
        maxHeight = maxPopupHeight,
        enabled = enabled,
        onSelectedIndexChange = onSelectedIndexChange,
        modifier = modifier
    )
}

data class PreferenceSpinnerOption(
    val title: String,
    val summary: String? = null
)

/**
 * Inline single-choice preference with per-option descriptions backed by Miuix [WindowSpinner].
 */
@Composable
fun PreferenceSpinnerItem(
    title: String,
    options: List<PreferenceSpinnerOption>,
    selectedIndex: Int,
    onSelectedIndexChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true,
    maxPopupHeight: Dp? = 360.dp
) {
    val safeIndex = if (options.isNotEmpty()) selectedIndex.coerceIn(0, options.lastIndex) else 0
    val entries = remember(options) {
        options.map { SpinnerEntry(title = it.title, summary = it.summary) }
    }
    WindowSpinner(
        items = entries,
        selectedIndex = safeIndex,
        title = title,
        summary = summary,
        maxHeight = maxPopupHeight,
        enabled = enabled,
        onSelectedIndexChange = onSelectedIndexChange,
        modifier = modifier
    )
}

@Composable
fun PreferenceDropdownItem(
    title: String,
    selectedValue: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null,
    enabled: Boolean = true
) {
    SuperArrow(
        title = title,
        summary = summary,
        endActions = {
            MiuixText(
                text = selectedValue,
                style = MiuixTheme.textStyles.body2,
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
}

@Composable
fun PreferenceActionItem(
    title: String,
    summary: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tintColor: Color? = null,
    enabled: Boolean = true
) {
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
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
    )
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
    enabled: Boolean = true,
    showKeyPoints: Boolean = false,
    keyPoints: List<Float>? = null,
    onValueChangeFinished: (() -> Unit)? = null
) {
    BasicComponent(
        modifier = modifier,
        title = title,
        summary = summary,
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
}
