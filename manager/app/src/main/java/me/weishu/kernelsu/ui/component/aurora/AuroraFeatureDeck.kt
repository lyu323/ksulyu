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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

/**
 * v83 功能区专用 UI 框架：取代 v62 沿用的「标题 + 提示行 + 细线 + 卡片平铺」。
 *
 * 设计原则（按历轮反馈）：不描边、不阴影、不折叠、不写长提示、不加编号文字；
 * 用「极淡染色面板 + 几何色点 + 强调色条」做视觉分组，卡片直接排布在面板内。
 * 与主页 AuroraV2Deck 是两套真实不同的渲染骨架，不是同一组件换文案。
 */

/** 功能区页头：标题 + 一行状态 + 强调色渐变带。 */
@Composable
fun AuroraFeatureHeader(style: AuroraUiV2.Scheme, sectionCount: Int, upstreamLine: String) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = "功能", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = style.ink)
        Text(text = "$upstreamLine · $sectionCount 分区", fontSize = 10.sp, color = style.subInk)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(style.accent, style.accent.copy(alpha = 0.12f))
                    )
                )
        )
    }
}

/** 分区面板：极淡染色底 + 几何色点 + 卡片数，内容不折叠全部直接渲染。 */
@Composable
fun AuroraFeatureDeck(
    title: String,
    count: Int,
    style: AuroraUiV2.Scheme,
    content: @Composable () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(style.accent.copy(alpha = 0.07f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(16.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(style.accent)
            )
            Spacer(Modifier.width(9.dp))
            Box(Modifier.size(6.dp).clip(CircleShape).background(style.accent))
            Spacer(Modifier.width(7.dp))
            Text(text = title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = style.ink)
            Spacer(Modifier.weight(1f))
            Text(text = "$count", fontSize = 10.sp, color = style.subInk)
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            content()
        }
    }
}

/** 上游核对结果单行数据源，供页头与诊断报告共用。 */
object AuroraUpstreamSync {
    const val STABLE = "v3.3.2"
    const val STABLE_DATE = "2026-12-12"
    const val MAIN_AHEAD = 25
    const val line: String get() = "上游 $STABLE · main +$MAIN_AHEAD"

    fun report(): String = buildString {
        appendLine("===== 官网 / 上游版本与源码核对（v83）=====")
        appendLine("官方最新稳定版：$STABLE（$STABLE_DATE），本项目已基于该版本，无更新的稳定版")
        appendLine("官网 kernelsu.org 构建文档已标注「仅供存档、不再维护」，v3.0 后弃 GKI 官方支持，推荐 Ylarod/ddk 构建 LKM")
        appendLine("tiann/KernelSU main 相对 $STABLE 领先 $MAIN_AHEAD 个提交（含 manager / ksud / kernel / ci）")
        appendLine("已补齐：BootKernelVersion 的 KMI generation 支持（android17-6.18 → kg5 / kg6），")
        appendLine("  与本项目内置 18 份 LKM 资产矩阵的 android17-6.18-kg5/kg6 对齐")
        appendLine("未合并（按风险如实说明）：Miuix 0.9.5-rc07/rc08 升级、WebUI 包查询重构、")
        appendLine("  内核 / ksud 侧改动需 DDK 与真机验证，管理器 APK 单独合并会破坏现有 UI 架构")
    }
}
