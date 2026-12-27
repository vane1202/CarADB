package com.sky22333.skyadb.ui.vehicle

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sky22333.skyadb.R
import com.sky22333.skyadb.ui.components.FlatButton
import com.sky22333.skyadb.ui.theme.AppDimens
import com.sky22333.skyadb.vehicle.launchers.CarLauncherCatalogLoader
import com.sky22333.skyadb.vehicle.launchers.CarLauncherResource
import com.sky22333.skyadb.vehicle.launchers.LauncherSortMode
import com.sky22333.skyadb.vehicle.library.AndroidAssetTextSource
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.SmallTopAppBar as TopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Back
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.window.WindowDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CarLaunchersScreen(
    bottomPadding: Dp = 0.dp,
    connectedSdk: Int? = null,
    onBackClick: () -> Unit,
) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val catalog = remember(context) {
        CarLauncherCatalogLoader.load(AndroidAssetTextSource(context.assets))
    }
    var sortMode by remember { mutableStateOf(LauncherSortMode.RECOMMENDED) }
    var filterByConnectedSdk by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<CarLauncherResource?>(null) }
    var enlargedPreviewItem by remember { mutableStateOf<CarLauncherResource?>(null) }

    val displayed = remember(catalog, sortMode, filterByConnectedSdk, connectedSdk) {
        CarLauncherCatalogLoader.filterAndSort(
            items = catalog.launchers,
            targetSdk = if (filterByConnectedSdk) connectedSdk else null,
            sortMode = sortMode,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = "第三方车机桌面资源库",
            color = MiuixTheme.colorScheme.background,
            navigationIcon = {
                IconButton(onClick = onBackClick) {
                    Icon(MiuixIcons.Back, contentDescription = stringResource(R.string.action_back))
                }
            },
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = AppDimens.ScreenPadding,
                top = AppDimens.ScreenPadding,
                end = AppDimens.ScreenPadding,
                bottom = AppDimens.ScreenPadding + bottomPadding,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "离线只读资源目录（首批收录 6 项开源桌面；不内置第三方桌面代码，不自动安装或替换默认桌面）。",
                        style = MiuixTheme.textStyles.footnote1,
                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FlatButton(onClick = { sortMode = LauncherSortMode.RECOMMENDED }, primary = sortMode == LauncherSortMode.RECOMMENDED) {
                            Text("推荐顺序")
                        }
                        FlatButton(onClick = { sortMode = LauncherSortMode.LIGHTWEIGHT }, primary = sortMode == LauncherSortMode.LIGHTWEIGHT) {
                            Text("体积轻量")
                        }
                        FlatButton(onClick = { sortMode = LauncherSortMode.MIN_ANDROID }, primary = sortMode == LauncherSortMode.MIN_ANDROID) {
                            Text("最低 Android")
                        }
                        if (connectedSdk != null) {
                            FlatButton(onClick = { filterByConnectedSdk = !filterByConnectedSdk }, primary = filterByConnectedSdk) {
                                Text("兼容当前 SDK $connectedSdk")
                            }
                        }
                    }
                }
            }

            items(items = displayed, key = { it.id }) { item ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selectedItem = item },
                    insideMargin = PaddingValues(12.dp),
                ) {
                    // TASK-10: Left ~38% preview card, Right ~62% title/min Android/tag/summary
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val previewBitmap = remember(item.previewAssetPath) {
                            loadLauncherPreviewBitmap(context, item.previewAssetPath)
                        }
                        Box(
                            modifier = Modifier
                                .weight(0.38f)
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.10f))
                                .clickable { enlargedPreviewItem = item },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (previewBitmap != null) {
                                Image(
                                    bitmap = previewBitmap,
                                    contentDescription = item.name,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(item.name, style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.Bold)
                                    Text(item.sizeLabel, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                                }
                            }
                        }
                        Column(
                            modifier = Modifier.weight(0.62f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(item.name, style = MiuixTheme.textStyles.subtitle, fontWeight = FontWeight.SemiBold)
                                Text(item.recommendTag, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.primary)
                            }
                            Text(
                                text = "${item.minAndroid} · ${item.license} · ★${item.stars}",
                                style = MiuixTheme.textStyles.footnote1,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = "状态：${item.compatibilityStatus} · 更新 ${item.updatedAt}",
                                style = MiuixTheme.textStyles.footnote2,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            )
                            Text(
                                text = item.summary,
                                style = MiuixTheme.textStyles.body2,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }

    selectedItem?.let { item ->
        WindowDialog(
            show = true,
            onDismissRequest = { selectedItem = null },
            title = item.name,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("仓库：${item.repo} · ★${item.stars} · 更新：${item.updatedAt}", style = MiuixTheme.textStyles.footnote1)
                Text("最低版本：${item.minAndroid}（SDK ${item.minSdk}+） · 体积：${item.sizeLabel} · 协议：${item.license}", style = MiuixTheme.textStyles.footnote1)
                Text("兼容状态：${item.compatibilityStatus}（${item.compatibilityNote}）", style = MiuixTheme.textStyles.body2)
                Text("来源与截图说明：${item.screenshotSourceNote}", style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (item.homepageUrl.isNotBlank()) {
                        FlatButton(onClick = { uriHandler.openUri(item.homepageUrl) }, primary = true) {
                            Text("项目主页")
                        }
                    }
                    if (item.releasesUrl.isNotBlank()) {
                        FlatButton(onClick = { uriHandler.openUri(item.releasesUrl) }) {
                            Text("APK 发布页")
                        }
                    }
                }
            }
        }
    }

    enlargedPreviewItem?.let { item ->
        val enlargedBitmap = remember(item.previewAssetPath) {
            loadLauncherPreviewBitmap(context, item.previewAssetPath)
        }
        WindowDialog(
            show = true,
            onDismissRequest = { enlargedPreviewItem = null },
            title = "${item.name} · 官方预览与来源",
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (enlargedBitmap != null) {
                    Image(
                        bitmap = enlargedBitmap,
                        contentDescription = item.name,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 280.dp)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit,
                    )
                }
                Text("项目：${item.repo} (${item.license})", style = MiuixTheme.textStyles.body2, fontWeight = FontWeight.SemiBold)
                Text(item.summary, style = MiuixTheme.textStyles.body2)
                Text(item.screenshotSourceNote, style = MiuixTheme.textStyles.footnote1, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                if (item.homepageUrl.isNotBlank()) {
                    FlatButton(onClick = { uriHandler.openUri(item.homepageUrl) }, primary = true) {
                        Text("在浏览器查看官方 README 截图")
                    }
                }
            }
        }
    }
}

private fun loadLauncherPreviewBitmap(
    context: android.content.Context,
    relativePath: String,
): ImageBitmap? {
    if (relativePath.isBlank()) return null
    return runCatching {
        context.assets.open("vehicle_library/$relativePath").use { stream ->
            BitmapFactory.decodeStream(stream)?.asImageBitmap()
        }
    }.getOrNull()
}
