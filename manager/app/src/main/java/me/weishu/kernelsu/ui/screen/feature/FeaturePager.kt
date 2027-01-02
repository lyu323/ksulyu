package me.weishu.kernelsu.ui.screen.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraCoreV2
import me.weishu.kernelsu.ui.component.aurora.AuroraFeatureDeck
import me.weishu.kernelsu.ui.component.aurora.AuroraFeatureHeader
import me.weishu.kernelsu.ui.component.aurora.AuroraHubCard
import me.weishu.kernelsu.ui.component.aurora.AuroraLkmLocalCard
import me.weishu.kernelsu.ui.component.aurora.AuroraRootState
import me.weishu.kernelsu.ui.component.aurora.AuroraShizukuCard
import me.weishu.kernelsu.ui.component.aurora.AuroraUpstreamSync
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.screen.home.AuroraRepoCard
import me.weishu.kernelsu.ui.screen.home.AuroraUpstreamCard
import me.weishu.kernelsu.ui.screen.home.HomeActions
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel

/**
 * 「功能」页 v83 全新 UI 框架：分区面板式控制台。
 *
 * 与主页 v62 的 Deck（标题 + 提示行 + 细线 + 平铺）是两套不同渲染骨架；
 * 这里无描边、无阴影、无折叠、无编号文字、无长提示，
 * 分区归属仍由 AuroraNavArch.featureSlots 自动分配。
 */
@Composable
fun FeaturePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val viewModel = viewModel<HomeViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val actions = remember(navigator, uriHandler, viewModel) {
        HomeActions(
            onInstallClick = { },
            onOpenUrl = uriHandler::openUri,
            onNavigate = { route -> navigator.push(route) },
            onCheckRepoUpdate = viewModel::checkUpdateNow,
        )
    }
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val dark = isInDarkTheme()
    // 不冻结在 remember 里：设置页换主题/强调色后，功能页随同一份偏好即时重算
    val blueprint = AuroraCoreV2.assemble(AuroraCoreV2.sense(cap, false), dark)
    val featureSlots = blueprint.nav.featureSlots(blueprint.sections.map { it.slot }).toSet()
    val sections = blueprint.sections.filter { it.slot in featureSlots }
    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box {
        AuroraBackdrop(Modifier.matchParentSize())
        LazyColumn(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
            contentPadding = PaddingValues(
                top = topInset + 10.dp,
                bottom = bottomInnerPadding + bottomInset + 8.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "feature-header") {
                AuroraFeatureHeader(
                    style = blueprint.style,
                    sectionCount = sections.size,
                    upstreamLine = AuroraUpstreamSync.line,
                )
            }
            items(sections, key = { it.slot }) { sec ->
                AuroraFeatureDeck(
                    title = sec.title,
                    count = deckCardCount(sec.slot),
                    style = blueprint.style,
                ) {
                    when (sec.slot) {
                        "authorize" -> AuroraShizukuCard()
                        "tools" -> AuroraHubCard()
                        "kernel" -> {
                            AuroraUpstreamCard(actions = actions)
                            AuroraLkmLocalCard()
                        }
                        // v83：图一画圈的「仓库与更新」整卡从主页搬到功能区
                        "resources" -> AuroraRepoCard(state = uiState, actions = actions)
                    }
                }
            }
        }
    }
}

/** 面板右上角只显示卡片数，不写长提示（历轮反馈：字太多）。 */
private fun deckCardCount(slot: String): Int = when (slot) {
    "kernel" -> 2
    else -> 1
}
