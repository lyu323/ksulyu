package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * v60 新 UI 界面风格与双 UI 架构：root 后 / 无 root 是两套**不同的视觉与结构**，
 * 不再是同一套玻璃底上改两行文字。
 *
 * 纯值对象：不持有 Context、不持有 Compose 状态、不执行 shell、不联网。
 */
object AuroraUiScheme {

    /** 一套完整视觉风格：色板 / 圆角 / 间距 / 字号 / 面板浓度。 */
    data class Style(
        val name: String,
        val desc: String,
        val accent: Color,
        val mint: Color,
        val amber: Color,
        val card: Dp,
        val panel: Dp,
        val chip: Dp,
        val gap: Dp,
        val innerGap: Dp,
        val cardPadding: Dp,
        val chipPaddingH: Dp,
        val chipPaddingV: Dp,
        val titleFs: Float,
        val statusFs: Float,
        val chipFs: Float,
        val panelAlpha: Float,
    ) {
        /** 标签渐变：选中走主题双层高光，未选中跟随主题前景做低对比玻璃。 */
        fun chipBrush(primary: Boolean, fg: Color): Brush =
            if (primary) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.34f), mint.copy(alpha = 0.18f)))
            else Brush.horizontalGradient(listOf(fg.copy(alpha = panelAlpha), fg.copy(alpha = panelAlpha * 0.6f)))
    }

    /** root 后：深空极光 · 高对比 / 紧凑 / 信息密度高。 */
    val ROOT = Style(
        name = "深空极光",
        desc = "内核态高对比玻璃：双层强调色渐变、紧凑圆角与间距、信息密度优先",
        accent = Color(0xFF58CDE4),
        mint = Color(0xFF43D9A3),
        amber = Color(0xFFFFB454),
        card = 22.dp, panel = 18.dp, chip = 13.dp,
        gap = 9.dp, innerGap = 7.dp, cardPadding = 12.dp,
        chipPaddingH = 14.dp, chipPaddingV = 8.dp,
        titleFs = 13f, statusFs = 10f, chipFs = 11f,
        panelAlpha = 0.08f,
    )

    /** 无 root：晨雾纸感 · 低饱和 / 大留白 / 引导优先。 */
    val NO_ROOT = Style(
        name = "晨雾纸感",
        desc = "只读态低饱和柔光：单色雾面底、更大圆角与留白、引导与诊断优先",
        accent = Color(0xFF7FA8C9),
        mint = Color(0xFF79B9A2),
        amber = Color(0xFFD9A86C),
        card = 26.dp, panel = 20.dp, chip = 15.dp,
        gap = 12.dp, innerGap = 9.dp, cardPadding = 14.dp,
        chipPaddingH = 16.dp, chipPaddingV = 9.dp,
        titleFs = 13f, statusFs = 10f, chipFs = 11f,
        panelAlpha = 0.055f,
    )

    fun forCapability(root: Boolean): Style = if (root) ROOT else NO_ROOT

    /** 一套 UI 架构：默认页、状态行、分层、交互边界。 */
    data class Architecture(
        val name: String,
        val styleName: String,
        val defaultPage: String,
        val title: String,
        val layers: List<String>,
        val interaction: String,
        val scheduling: String,
    )

    /** root 后的 UI 架构：隐藏/内核/Profile/KPM 等可写页可见。 */
    val ROOT_ARCH = Architecture(
        name = "内核态 UI 架构",
        styleName = ROOT.name,
        defaultPage = "隐藏",
        title = "环境工具",
        layers = listOf(
            "能力：Runtime.Capability L3",
            "壳：AuroraSection 单页挂载",
            "注册：AuroraHubSpec 过滤 !noRootOnly",
            "风格：${ROOT.name} 高对比玻璃",
            "调度：${AuroraPerfScheduler.Track.ROOT.label} · 可写需二次确认",
            "诊断：Runtime.Diagnostics 一次聚合",
        ),
        interaction = "标签切换 / 词条库 / 一键隐藏 / 内核矩阵 / 复制诊断；默认落在隐藏页",
        scheduling = "1s 基准采样 · 并发 2 · IO 预算 8ms · Rust 引擎共用缓存帧",
    )

    /** 无 root 的 UI 架构：只读引导页，不渲染任何写动作入口。 */
    val NO_ROOT_ARCH = Architecture(
        name = "只读态 UI 架构",
        styleName = NO_ROOT.name,
        defaultPage = "调试",
        title = "工具中心",
        layers = listOf(
            "能力：Runtime.Capability L0~L2",
            "壳：AuroraSection 单页挂载",
            "注册：AuroraHubSpec 过滤 !rootOnly",
            "风格：${NO_ROOT.name} 低饱和柔光",
            "调度：${AuroraPerfScheduler.Track.NO_ROOT.label} · 禁止写动作",
            "诊断：Runtime.Diagnostics 一次聚合（只读）",
        ),
        interaction = "授权引导 / 只读自查 / 配置清单 / 架构自检；默认落在调试页，不渲染隐藏与刷入入口",
        scheduling = "3s 基准 × 只读档 · 并发 1 · IO 预算 4ms · 不做周期性写探测",
    )

    fun architecture(root: Boolean): Architecture = if (root) ROOT_ARCH else NO_ROOT_ARCH

    /** UI 风格与双架构报告：复制即自包含。 */
    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 系统 UI 风格与双架构（v60）=====")
        listOf(ROOT, NO_ROOT).forEach { s ->
            appendLine("风格 ${s.name}：${s.desc}")
            appendLine("  色板 ${s.accent} / ${s.mint} / ${s.amber} · 卡片 ${s.card} / 面板 ${s.panel} / 标签 ${s.chip} · 间距 ${s.gap} · 面板浓度 ${s.panelAlpha}")
        }
        listOf(ROOT_ARCH, NO_ROOT_ARCH).forEach { a ->
            appendLine("架构 ${a.name}（${a.styleName}）：标题「${a.title}」· 默认页「${a.defaultPage}」")
            a.layers.forEach { appendLine("  $it") }
            appendLine("  交互：${a.interaction}")
            appendLine("  调度：${a.scheduling}")
        }
        if (root != null) appendLine("本机解析：${architecture(root).name} / ${forCapability(root).name}")
        appendLine("说明：视觉风格与结构分层为策略数据，真机观感仍需用户确认")
    }
}
