package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text

/**
 * v62 全新 UI 框架：分区式控制台骨架，取代「大标题 + 一串玻璃卡平铺」的旧首页。
 *
 * 视觉语言：编号刻度 / 细线分隔 / 实色面板 / 能力色条 / 紧凑字阶，
 * 不用半透明玻璃、不用壁纸模糊、不用渐进模糊顶栏。
 * root 后与无 root 由 Blueprint 给出两套 chrome、样式与分区顺序。
 */
object AuroraShellV2 {
    // Dp 是内联值类，不能用于 const val（Kotlin 只允许基本类型与 String）
    // v65 密度：卡间距与分区内间距一起收紧，减少「要滑很久才看到功能」
    val GAP = 8.dp
    val DECK_GAP = 6.dp
    val SHAPE: RoundedCornerShape = RoundedCornerShape(16.dp)

    /** 顶栏短标题：页头才是完整 chrome，避免同文案在两处重复出现。 */
    fun chromeTitle(root: Boolean): String = "AURORA"
}

/**
 * v81：主页「状态」卡 = 页头与「驱动与授信状态」合并后的综合卡。
 * 旧页头那一整屏状态文字（轨道 / 样式 / 导航栏 / 电源）全部收进卡的展开区，
 * 默认只显示标题、授信徽标、档位状态行与一句说明，首屏不再被文字占满。
 */
@Composable
fun AuroraV2Header(blueprint: AuroraCoreV2.Blueprint) {
    AuroraDriverStatusCard(blueprint = blueprint)
}

/**
 * 分区容器：标题 + 提示 + 细线，内容统一实色面板（编号标记已移除）。
 */
@Composable
fun AuroraV2Deck(
    title: String,
    hint: String,
    style: AuroraUiV2.Scheme,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AuroraShellV2.DECK_GAP),
    ) {
        // v77：编号标记已删除，标题 + 提示同一行，细线单独 1dp
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = style.ink)
            Spacer(Modifier.width(7.dp))
            Text(
                text = hint,
                fontSize = 10.sp,
                maxLines = 1,
                color = style.subInk,
                modifier = Modifier.weight(1f),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(style.line.copy(alpha = 0.35f))
        )
        Column(verticalArrangement = Arrangement.spacedBy(AuroraShellV2.GAP)) {
            content()
        }
    }
}

/** 新页面布局外壳：统一间距与底部留白，取代旧 Column 的 12dp 平铺。 */
@Composable
fun AuroraV2Layout(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        content()
    }
}

/** 分区蓝图报告，供设计页复制自检。 */
fun auroraV2ShellReport(b: AuroraCoreV2.Blueprint): String = buildString {
    appendLine("===== 全新 UI 框架（v62 · 分区式控制台）=====")
    appendLine("顶栏：${AuroraShellV2.chromeTitle(b.sense.root)}（短标题，无渐进模糊玻璃罩）")
    appendLine("页头：AuroraV2Header → 状态卡（能力徽标 / 档位 / 展开含驱动与调度契约）")
    appendLine("骨架：AuroraV2Layout + ${b.sections.size} 个 AuroraV2Deck（标题 / 细线 / 实色面板）")
    b.sections.forEach { appendLine("  [${it.slot}] ${it.title} · ${it.hint}") }
    appendLine("样式：${b.style.name} · ${b.style.desc}")
    appendLine("导航栏：${b.nav.summary}（v64 双轨架构，root / 无 root 均有栏可切页）")
    appendLine("密度：页头默认两行可展开 / Deck 头部单行 / 每分区独立 LazyColumn item")
    appendLine("电源态：${AuroraPowerArch.stateLine()}")
    appendLine("旧层已停用：GlassTopAppBar progressiveBlur / blur backdrop / FrostVeil / 壁纸透出")
    appendLine("说明：组件为真实渲染骨架，真机观感仍需用户确认")
}
