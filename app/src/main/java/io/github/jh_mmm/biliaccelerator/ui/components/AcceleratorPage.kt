package io.github.jh_mmm.biliaccelerator.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AcceleratorPage(
    title: String,
    modifier: Modifier = Modifier,
    useCompactTopBar: Boolean = false,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues, TopAppBarScrollBehavior) -> Unit
) {
    val scrollBehavior = if (useCompactTopBar) {
        TopAppBarDefaults.pinnedScrollBehavior()
    } else {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    }
    val uiStyle = LocalUiStyle.current
    val scrolledContainerColor = if (uiStyle == UiStyle.MIUIX) {
        MaterialTheme.colorScheme.surfaceContainerLowest
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val topBarColors = TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.background,
        scrolledContainerColor = scrolledContainerColor
    )

    Scaffold(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            if (useCompactTopBar) {
                TopAppBar(
                    title = {
                        Text(
                            text = title,
                            fontWeight = if (uiStyle == UiStyle.MATERIAL3) FontWeight.SemiBold else FontWeight.Bold,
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
                            fontWeight = if (uiStyle == UiStyle.MATERIAL3) FontWeight.SemiBold else FontWeight.Bold,
                            letterSpacing = if (uiStyle == UiStyle.MIUIX) 0.5.sp else 0.sp,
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
        content(padding, scrollBehavior)
    }
}
