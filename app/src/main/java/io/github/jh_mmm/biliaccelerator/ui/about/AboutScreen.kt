package io.github.jh_mmm.biliaccelerator.ui.about

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import io.github.jh_mmm.biliaccelerator.R
import io.github.jh_mmm.biliaccelerator.ui.components.AcceleratorPage
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceActionItem
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupCard
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupTitle
import io.github.jh_mmm.biliaccelerator.ui.components.acceleratorOverScrollVertical
import io.github.jh_mmm.biliaccelerator.ui.theme.acceleratorSemanticColors
import io.github.jh_mmm.biliaccelerator.ui.theme.horizontalContentMargin
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.GridView
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.miuixShape
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon
import top.yukonga.miuix.kmp.basic.Text as MiuixText

private val MaxAboutContentWidth = 840.dp

@Composable
fun AboutScreen(
    versionName: String,
    versionCode: Long,
    listState: LazyListState = rememberLazyListState(),
    bottomContentPadding: Dp = 80.dp
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val iconSizePx = with(density) { 72.dp.roundToPx().coerceAtLeast(144) }

    val appIcon = remember(context, iconSizePx) {
        runCatching {
            val drawable = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
                ?: context.packageManager.getApplicationIcon(context.packageName)
            drawable.toBitmap(width = iconSizePx, height = iconSizePx, config = Bitmap.Config.ARGB_8888).asImageBitmap()
        }.getOrNull()
    }

    fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    AcceleratorPage(title = stringResource(R.string.title_about)) { pagePadding, pageScroll ->
        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .acceleratorOverScrollVertical()
                .nestedScroll(pageScroll.nestedScrollConnection),
            contentPadding = PaddingValues(
                top = pagePadding.calculateTopPadding() + 12.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = Arrangement.Top
        ) {
            // Header Card: App Info
            item(key = "app-header") {
                AboutHeaderCard(
                    appIcon = appIcon,
                    versionName = versionName,
                    versionCode = versionCode,
                    modifier = Modifier
                        .widthIn(max = MaxAboutContentWidth)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                )
            }

            // Group: 项目与开源链接
            item(key = "header-links") {
                PreferenceGroupTitle(
                    title = stringResource(R.string.about_group_links),
                    modifier = Modifier.widthIn(max = MaxAboutContentWidth)
                )
            }
            item(key = "card-links") {
                PreferenceGroupCard(
                    modifier = Modifier
                        .widthIn(max = MaxAboutContentWidth)
                        .padding(bottom = 12.dp)
                ) {
                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_repo_title),
                        summary = stringResource(R.string.about_link_repo_summary),
                        onClick = { openUrl("https://github.com/jh-mmm/bilibili-accelerator-android") }
                    )

                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_releases_title),
                        summary = stringResource(R.string.about_link_releases_summary),
                        onClick = { openUrl("https://github.com/jh-mmm/bilibili-accelerator-android/releases") }
                    )

                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_issues_title),
                        summary = stringResource(R.string.about_link_issues_summary),
                        onClick = { openUrl("https://github.com/jh-mmm/bilibili-accelerator-android/issues") }
                    )
                }
            }

            // Group: 鸣谢与参考项目
            item(key = "header-credits") {
                PreferenceGroupTitle(
                    title = stringResource(R.string.about_group_credits),
                    modifier = Modifier.widthIn(max = MaxAboutContentWidth)
                )
            }
            item(key = "card-credits") {
                PreferenceGroupCard(
                    modifier = Modifier.widthIn(max = MaxAboutContentWidth)
                ) {
                    PreferenceActionItem(
                        title = "realzza/bilibili-accelerator",
                        summary = stringResource(R.string.about_credit_upstream_summary),
                        onClick = { openUrl("https://github.com/realzza/bilibili-accelerator") }
                    )

                    PreferenceActionItem(
                        title = "MrTangLuyao/Bilibili-thread-ripper",
                        summary = stringResource(R.string.about_credit_btr_summary),
                        onClick = { openUrl("https://github.com/MrTangLuyao/Bilibili-thread-ripper") }
                    )
                }
            }
        }
    }
}

@Composable
private fun AboutHeaderCard(
    appIcon: ImageBitmap?,
    versionName: String,
    versionCode: Long,
    modifier: Modifier = Modifier
) {
    val iconShape = miuixShape(18.dp)
    val horizontalMargin = horizontalContentMargin()
    val semanticColors = acceleratorSemanticColors()

    MiuixCard(
        modifier = modifier.padding(horizontal = horizontalMargin),
        insideMargin = PaddingValues(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(iconShape)
                )
            } else {
                MiuixIcon(
                    imageVector = MiuixIcons.Regular.GridView,
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(iconShape),
                    tint = MiuixTheme.colorScheme.primary
                )
            }

            MiuixText(
                text = stringResource(R.string.app_name),
                style = MiuixTheme.textStyles.title3,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            MiuixText(
                text = stringResource(R.string.about_version_license_format, versionName, versionCode),
                style = MiuixTheme.textStyles.body2,
                color = semanticColors.brandMetric,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            MiuixText(
                text = stringResource(R.string.about_description),
                style = MiuixTheme.textStyles.body2,
                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
