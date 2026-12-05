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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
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
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceDivider
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupCard
import io.github.jh_mmm.biliaccelerator.ui.components.PreferenceGroupTitle
import io.github.jh_mmm.biliaccelerator.ui.components.acceleratorOverScrollVertical
import io.github.jh_mmm.biliaccelerator.ui.theme.LocalUiStyle
import io.github.jh_mmm.biliaccelerator.ui.theme.UiStyle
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
    bottomContentPadding: Dp = 80.dp,
    bottomBarScrollConnection: NestedScrollConnection? = null
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val uiStyle = LocalUiStyle.current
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
        val isMiuix = uiStyle == UiStyle.MIUIX
        LazyColumn(
            state = listState,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .then(if (isMiuix) Modifier else Modifier.padding(pagePadding))
                .acceleratorOverScrollVertical()
                .nestedScroll(pageScroll.nestedScrollConnection)
                .then(
                    if (bottomBarScrollConnection != null) {
                        Modifier.nestedScroll(bottomBarScrollConnection)
                    } else {
                        Modifier
                    }
                ),
            contentPadding = PaddingValues(
                start = if (isMiuix) 0.dp else 14.dp,
                end = if (isMiuix) 0.dp else 14.dp,
                top = if (isMiuix) pagePadding.calculateTopPadding() + 8.dp else 8.dp,
                bottom = bottomContentPadding
            ),
            verticalArrangement = if (isMiuix) Arrangement.Top else Arrangement.spacedBy(12.dp)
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
                        .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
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
                        .then(if (isMiuix) Modifier.padding(bottom = 12.dp) else Modifier)
                ) {
                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_repo_title),
                        summary = stringResource(R.string.about_link_repo_summary),
                        icon = Icons.Outlined.Code,
                        onClick = { openUrl("https://github.com/jh-mmm/bilibili-accelerator-android") }
                    )

                    PreferenceDivider()

                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_releases_title),
                        summary = stringResource(R.string.about_link_releases_summary),
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        onClick = { openUrl("https://github.com/jh-mmm/bilibili-accelerator-android/releases") }
                    )

                    PreferenceDivider()

                    PreferenceActionItem(
                        title = stringResource(R.string.about_link_issues_title),
                        summary = stringResource(R.string.about_link_issues_summary),
                        icon = Icons.AutoMirrored.Outlined.HelpOutline,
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
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        onClick = { openUrl("https://github.com/realzza/bilibili-accelerator") }
                    )

                    PreferenceDivider()

                    PreferenceActionItem(
                        title = "MrTangLuyao/Bilibili-thread-ripper",
                        summary = stringResource(R.string.about_credit_btr_summary),
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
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
    if (LocalUiStyle.current == UiStyle.MIUIX) {
        val iconShape = miuixShape(18.dp)
        MiuixCard(
            modifier = modifier.padding(horizontal = 12.dp),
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
                    color = MiuixTheme.colorScheme.primary,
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
        return
    }

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (appIcon != null) {
                Image(
                    bitmap = appIcon,
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.RocketLaunch,
                    contentDescription = null,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp)),
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.about_version_license_format, versionName, versionCode),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )

            Text(
                text = stringResource(R.string.about_description),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
