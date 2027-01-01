package me.weishu.kernelsu.ui.screen.feature

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraNoteText
import me.weishu.kernelsu.ui.component.aurora.AuroraShellV2
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Surface
import me.weishu.kernelsu.ui.component.aurora.AuroraWallpaperAdapt
import me.weishu.kernelsu.ui.component.aurora.AuroraWirelessAdb
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.viewmodel.AuroraMainViewModel
import top.yukonga.miuix.kmp.basic.Text

/**
 * v70「功能」页：所有功能卡都在主页，这里只做**自动生成的分区索引**。
 *
 * 用户明确要求「画圈的都搬到主页」，同时保留「主页 / 功能 / 设置」三栏。
 * 于是 FEATURE 目的地不再重复渲染任何卡片，而是按 Blueprint 自动列出
 * 主页分区，点击 → 回主页 + 通过 ViewModel 请求滚到对应分区。
 *
 * MVVM：只观察 AuroraMainViewModel 的 StateFlow，不自己装配蓝图、不探测能力。
 */
@Composable
fun FeaturePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val archViewModel = viewModel<AuroraMainViewModel>()
    val arch by archViewModel.uiState.collectAsStateWithLifecycle()
    val context = androidx.compose.ui.platform.LocalContext.current
    val adbGranted = AuroraWirelessAdb.secureSettingsGranted(context)
    val dark = isInDarkTheme()
    LaunchedEffect(Unit) {
        archViewModel.refresh(dark, AuroraUiStyle.isCompact, adbGranted)
    }

    val blueprint = arch.blueprint
    val sections = blueprint.sections.filter { it.slot in arch.featureSlots }
    val pager = LocalMainPagerState.current
    val adapt by AuroraWallpaperAdapt.state.collectAsStateWithLifecycle()
    val ink = AuroraWallpaperAdapt.ink(dark, blueprint.style.ink)
    val subInk = AuroraWallpaperAdapt.subInk(dark, blueprint.style.subInk)

    Box {
        AuroraBackdrop(Modifier.matchParentSize())
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "feature-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text = "功能", fontSize = 20.sp, color = ink)
                    AuroraNoteText(
                        text = "自动分配 · ${sections.size} 个分区索引 · 所有功能卡都在主页，点条目直达对应位置",
                        color = subInk,
                    )
                    Text(
                        text = "背景 ${if (adapt.hasCustom) "自定义图已适配" else "预设渐变"} · ${arch.policy.track.label}",
                        fontSize = 10.sp,
                        color = blueprint.style.accent,
                    )
                }
            }
            if (sections.isEmpty()) {
                item(key = "feature-empty") {
                    AuroraNoteText("当前轨道无独立功能页，全部功能已在主页", color = subInk)
                }
            }
            items(sections, key = { it.slot }) { sec ->
                AuroraV2Surface(
                    shape = AuroraShellV2.SHAPE,
                    contentPadding = 12.dp,
                    onClick = {
                        archViewModel.requestSlot(sec.slot)
                        pager.animateToPage(0)
                    },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(AuroraShellV2.SHAPE),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(text = sec.id, fontSize = 13.sp, color = blueprint.style.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = sec.title, fontSize = 15.sp, color = ink)
                            AuroraNoteText(text = sec.hint, color = subInk, fontSize = 10f)
                        }
                        Text(text = "前往 ›", fontSize = 11.sp, color = blueprint.style.accent)
                    }
                }
            }
            item(key = "feature-footer") {
                Spacer(
                    Modifier.height(
                        bottomInnerPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    )
                )
            }
        }
    }
}
