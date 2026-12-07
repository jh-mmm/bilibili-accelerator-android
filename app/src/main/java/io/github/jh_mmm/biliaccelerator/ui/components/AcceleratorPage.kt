package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.layout.SubcomposeLayout
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixTopBarScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar

@Stable
class AcceleratorPageScroll(
    val nestedScrollConnection: NestedScrollConnection,
    val miuixScrollBehavior: MiuixTopBarScrollBehavior
)

@Composable
fun Modifier.acceleratorOverScrollVertical(): Modifier {
    val reducedMotion = isReducedMotionEnabled()
    // MiuixTheme already installs MiuixOverscrollFactory via LocalOverscrollFactory for spring
    // overscroll on all Compose scrollables; attach scrollEndHaptic() for authentic boundary haptics.
    return if (!reducedMotion) {
        this.scrollEndHaptic()
    } else {
        this
    }
}

@Composable
fun AcceleratorIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit
) {
    MiuixIconButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        content = content
    )
}

/**
 * Lightweight MIUIX page container with a collapsing [MiuixTopAppBar] (or [SmallTopAppBar]).
 *
 * Uses [SubcomposeLayout] instead of a nested [top.yukonga.miuix.kmp.basic.Scaffold] so the
 * application maintains a single root `MiuixScaffold` (owning `bottomBar`, `snackbarHost`, and
 * `MiuixPopupHost`) while each page/sub-page still slides together with its own TopAppBar.
 */
@Composable
fun AcceleratorPage(
    title: String,
    modifier: Modifier = Modifier,
    useCompactTopBar: Boolean = false,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues, AcceleratorPageScroll) -> Unit
) {
    val miuixScrollBehavior = MiuixScrollBehavior()
    val pageScroll = remember(miuixScrollBehavior) {
        AcceleratorPageScroll(
            nestedScrollConnection = miuixScrollBehavior.nestedScrollConnection,
            miuixScrollBehavior = miuixScrollBehavior
        )
    }

    SubcomposeLayout(
        modifier = modifier
            .fillMaxSize()
            .background(MiuixTheme.colorScheme.surface)
    ) { constraints ->
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val topBarPlaceables = subcompose("topBar") {
            if (useCompactTopBar) {
                SmallTopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = miuixScrollBehavior
                )
            } else {
                MiuixTopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = actions,
                    scrollBehavior = miuixScrollBehavior
                )
            }
        }.map { it.measure(looseConstraints) }

        val topBarHeight = topBarPlaceables.maxOfOrNull { it.height } ?: 0
        val topPadding = PaddingValues(top = topBarHeight.toDp())

        val bodyPlaceables = subcompose("body") {
            content(topPadding, pageScroll)
        }.map { it.measure(constraints) }

        layout(constraints.maxWidth, constraints.maxHeight) {
            bodyPlaceables.forEach { it.placeRelative(0, 0) }
            topBarPlaceables.forEach { it.placeRelative(0, 0) }
        }
    }
}
