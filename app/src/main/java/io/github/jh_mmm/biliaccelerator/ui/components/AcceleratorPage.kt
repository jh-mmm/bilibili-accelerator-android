package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.isReducedMotionEnabled
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import top.yukonga.miuix.kmp.basic.IconButton as MiuixIconButton
import top.yukonga.miuix.kmp.basic.Scaffold as MiuixScaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior as MiuixTopBarScrollBehavior
import top.yukonga.miuix.kmp.basic.TopAppBar as MiuixTopAppBar

/**
 * HyperOS / MIUIX standard stemless left chevron (`<`) for TopAppBar back navigation.
 */
val HyperOsBackChevron: ImageVector by lazy {
    ImageVector.Builder(
        name = "HyperOsBackChevron",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
        autoMirror = true
    ).apply {
        path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 2.0f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(15.25f, 5.25f)
            lineTo(8.5f, 12f)
            lineTo(15.25f, 18.75f)
        }
    }.build()
}

@Stable
class AcceleratorPageScroll(
    val nestedScrollConnection: NestedScrollConnection,
    val miuixScrollBehavior: MiuixTopBarScrollBehavior? = null
)

@Composable
fun Modifier.acceleratorOverScrollVertical(): Modifier {
    val uiStyle = LocalUiStyle.current
    val reducedMotion = isReducedMotionEnabled()
    // MiuixTheme already installs MiuixOverscrollFactory via LocalOverscrollFactory for spring
    // overscroll on all Compose scrollables; attach scrollEndHaptic() for authentic boundary haptics.
    return if (uiStyle == UiStyle.MIUIX && !reducedMotion) {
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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        MiuixIconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content
        )
    } else {
        IconButton(
            onClick = onClick,
            modifier = modifier,
            enabled = enabled,
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcceleratorPage(
    title: String,
    modifier: Modifier = Modifier,
    useCompactTopBar: Boolean = false,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues, AcceleratorPageScroll) -> Unit
) {
    val uiStyle = LocalUiStyle.current

    if (uiStyle == UiStyle.MIUIX) {
        val miuixScrollBehavior = MiuixScrollBehavior()
        val pageScroll = remember(miuixScrollBehavior) {
            AcceleratorPageScroll(
                nestedScrollConnection = miuixScrollBehavior.nestedScrollConnection,
                miuixScrollBehavior = miuixScrollBehavior
            )
        }
        MiuixScaffold(
            modifier = modifier,
            containerColor = MiuixTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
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
            }
        ) { padding ->
            content(padding, pageScroll)
        }
    } else {
        val scrollBehavior = if (useCompactTopBar) {
            TopAppBarDefaults.pinnedScrollBehavior()
        } else {
            TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
        }
        val pageScroll = remember(scrollBehavior) {
            AcceleratorPageScroll(
                nestedScrollConnection = scrollBehavior.nestedScrollConnection,
                miuixScrollBehavior = null
            )
        }
        val topBarColors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        )

        Scaffold(
            modifier = modifier,
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (useCompactTopBar) {
                    TopAppBar(
                        title = {
                            Text(
                                text = title,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = navigationIcon,
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                        colors = topBarColors
                    )
                } else {
                    LargeTopAppBar(
                        title = {
                            Text(
                                text = title,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = navigationIcon,
                        actions = actions,
                        scrollBehavior = scrollBehavior,
                        colors = topBarColors
                    )
                }
            }
        ) { padding ->
            content(padding, pageScroll)
        }
    }
}
