package me.weishu.kernelsu.ui.screen.feature

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraCoreV2
import me.weishu.kernelsu.ui.component.aurora.AuroraRootState
import me.weishu.kernelsu.ui.component.aurora.AuroraShellV2
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Deck
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.screen.home.AuroraSectionContent
import me.weishu.kernelsu.ui.screen.home.rememberHomeActions
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel
import top.yukonga.miuix.kmp.basic.Text

/**
 * 「功能」页：只读态导航栏的第二项。
 * 承载由架构自动分配的分区真实卡片（授权路径 / 工具中心 / 内核与直达），
 * 与主页共用 AuroraSectionContent 装配；主页因此不再需要一路下滑。
 * 顶部按状态栏内边距起排，标题不再与系统时间重叠。
 */
@Composable
fun FeaturePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val viewModel = viewModel<HomeViewModel>()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val actions = rememberHomeActions(navigator, viewModel)
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val dark = isInDarkTheme()
    val blueprint = remember(cap.root, cap.shizuku, dark) {
        AuroraCoreV2.assemble(AuroraCoreV2.sense(cap, false), dark)
    }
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
            overscrollEffect = null,
        ) {
            item(key = "feature-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(text = "功能", fontSize = 20.sp, color = blueprint.style.ink)
                    Text(
                        text = "${sections.size} 个分区",
                        fontSize = 11.sp,
                        color = blueprint.style.subInk,
                    )
                }
            }
            items(sections, key = { it.slot }) { sec ->
                AuroraV2Deck(sec.id, sec.title, sec.hint, blueprint.style) {
                    AuroraSectionContent(sec.slot, uiState, actions, isCurrentPage)
                }
            }
            item(key = "feature-footer") {
                Spacer(Modifier.height(AuroraShellV2.GAP))
            }
        }
    }
}
