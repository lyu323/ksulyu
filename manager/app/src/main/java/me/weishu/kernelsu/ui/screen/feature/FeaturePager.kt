package me.weishu.kernelsu.ui.screen.feature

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.LocalMainPagerState
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraCoreV2
import me.weishu.kernelsu.ui.component.aurora.AuroraRootState
import me.weishu.kernelsu.ui.component.aurora.AuroraShellV2
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Surface
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * 「功能」页：只读态导航栏的第二项。
 * 只做按 Blueprint 自动生成的分区索引，不重复渲染任何功能卡；
 * 点条目回主页（所有功能卡都在主页），避免无 root 时出现超级用户 / 模块页。
 */
@Composable
fun FeaturePager(
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val dark = isInDarkTheme()
    val blueprint = remember(cap.root, cap.shizuku, dark) {
        AuroraCoreV2.assemble(AuroraCoreV2.sense(cap, false), dark)
    }
    val pager = LocalMainPagerState.current
    Box {
        AuroraBackdrop(Modifier.matchParentSize())
        LazyColumn(
            modifier = Modifier.fillMaxHeight().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(AuroraShellV2.GAP),
        ) {
            item(key = "feature-header") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(text = "功能", fontSize = 20.sp, color = blueprint.style.ink)
                    Text(
                        text = "自动分配 · ${blueprint.sections.size} 个分区索引 · 点条目回主页查看",
                        fontSize = 11.sp,
                        color = blueprint.style.subInk,
                    )
                }
            }
            items(blueprint.sections, key = { it.slot }) { sec ->
                AuroraV2Surface(
                    shape = AuroraShellV2.SHAPE,
                    contentPadding = 12.dp,
                    onClick = { pager.animateToPage(0) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(text = sec.id, fontSize = 13.sp, color = blueprint.style.accent)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = sec.title, fontSize = 15.sp, color = blueprint.style.ink)
                            Text(text = sec.hint, fontSize = 11.sp, color = blueprint.style.subInk)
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
