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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    val GAP = 10.dp
    val DECK_GAP = 8.dp
    val SHAPE: RoundedCornerShape = RoundedCornerShape(16.dp)

    /** 顶栏短标题：页头才是完整 chrome，避免同文案在两处重复出现。 */
    fun chromeTitle(root: Boolean): String = "AURORA"
}

/** 全新页头：能力徽标 + 轨道 + 档位 + 调度契约，取代旧 KSUYU 大标题的视觉地位。 */
@Composable
fun AuroraV2Header(blueprint: AuroraCoreV2.Blueprint) {
    val s = blueprint.style
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AuroraShellV2.SHAPE)
            .background(Brush.verticalGradient(listOf(s.cardTop, s.cardBottom)))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(30.dp)
                    .background(s.accent, AuroraShellV2.SHAPE)
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = blueprint.headline,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = s.ink,
                )
                Text(
                    text = blueprint.statusLine,
                    fontSize = 11.sp,
                    color = s.subInk,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(s.line.copy(alpha = 0.45f))
        )
        Text(
            text = "轨道 ${blueprint.trackLabel} · 采样 ${blueprint.directive.intervalMs}ms · 并发 ${blueprint.directive.maxConcurrent} · 预算 ${"%.1f".format(blueprint.directive.ioBudgetMs)}ms",
            fontSize = 11.sp,
            color = s.subInk,
        )
        Text(
            text = blueprint.gate.reason,
            fontSize = 11.sp,
            color = s.subInk,
        )
        Text(
            text = "分区 ${blueprint.sections.joinToString("  ") { it.id }} · 样式 ${s.name}",
            fontSize = 10.sp,
            color = s.accent,
        )
        Text(
            text = "导航栏 ${blueprint.nav.track.label} · ${blueprint.nav.destinationCount} 项 · 角标=${if (blueprint.nav.badgeEnabled) "开" else "关"} · 重加载=${if (blueprint.nav.heavyPageLoads) "开" else "关"}",
            fontSize = 10.sp,
            color = s.subInk,
        )
    }
}

/**
 * 分区容器：左侧编号刻度 + 标题 + 细线，内容统一实色面板。
 * 首页所有旧卡调用被装进 5 个 Deck，布局层级与旧版完全不同。
 */
@Composable
fun AuroraV2Deck(
    id: String,
    title: String,
    hint: String,
    style: AuroraUiV2.Scheme,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AuroraShellV2.DECK_GAP),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(style.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(text = id, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = style.accent)
            }
            Spacer(Modifier.width(8.dp))
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = style.ink)
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(1.dp)
                    .background(style.line.copy(alpha = 0.35f))
            )
        }
        Text(text = hint, fontSize = 10.sp, color = style.subInk)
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
    appendLine("页头：AuroraV2Header 能力徽标 / 轨道 / 档位 / 调度契约")
    appendLine("骨架：AuroraV2Layout + ${b.sections.size} 个 AuroraV2Deck（编号 / 细线 / 实色面板）")
    b.sections.forEach { appendLine("  ${it.id} [${it.slot}] ${it.title} · ${it.hint}") }
    appendLine("样式：${b.style.name} · ${b.style.desc}")
    appendLine("导航栏：${b.nav.summary}（v64 双轨架构，root / 无 root 均有栏可切页）")
    appendLine("旧层已停用：GlassTopAppBar progressiveBlur / blur backdrop / FrostVeil / 壁纸透出")
    appendLine("说明：组件为真实渲染骨架，真机观感仍需用户确认")
}
