package me.weishu.kernelsu.ui.component.aurora

/**
 * v59 系统 UI 架构：把"页面怎么被选中、怎么被挂载、怎么不闪"从 Composable
 * 里抽成可测试的纯策略层。
 *
 * 不持有 Context、不持有 Compose 状态、不执行 shell、不联网；AuroraSection
 * 只调用这里的纯函数，UI 架构因此可被诊断报告完整复述。
 */
object AuroraRenderPolicy {

    /** UI 架构分层：从设计值到内容页的单向依赖。 */
    val LAYERS: List<Pair<String, String>> = listOf(
        "令牌层" to "AuroraTokens 集中圆角 / 间距 / 字号 / 色板 / 标签渐变",
        "注册层" to "AuroraHubSpec.pages 顶层声明，按能力过滤出可见页",
        "壳层" to "AuroraSection 状态行 + 横滑标签 + 单页挂载",
        "选择层" to "按 label 持有，resolveLabel 统一回退与同步判定",
        "内容层" to "AuroraHubPage.content 只在被选中时组合",
        "文字层" to "AuroraTextPrefs.fg()/fs()/sub() 主题感知",
        "流畅度层" to "AuroraFrameArch 重组抑制 / 渲染策略 / 帧预算",
    )

    /**
     * 选择态解析：label 不在可见集合时回退首个。
     * v58 之前这段逻辑写在 AuroraSection 里且不同步回调用方，导致
     * selectedLabel 与实际渲染页长期不一致；这里统一给出解析结果与是否需要同步。
     */
    fun resolveLabel(selected: String, labels: List<String>): Pair<String, Boolean> {
        if (labels.isEmpty()) return "" to false
        val resolved = if (selected in labels) selected else labels.first()
        return resolved to (resolved != selected)
    }

    /** 单页挂载判定：只有解析出的页参与组合。 */
    fun shouldMount(label: String, resolved: String): Boolean = label == resolved

    /** 能力切换后可见集合变化，是否需要重新解析选择态。 */
    fun needsReResolve(oldLabels: List<String>, newLabels: List<String>): Boolean = oldLabels != newLabels

    /** UI 架构报告：分层 + 策略 + 当前解析结果，复制即自包含。 */
    fun report(selected: String = "", labels: List<String> = emptyList()): String = buildString {
        appendLine("===== 系统 UI 架构（v59）=====")
        LAYERS.forEach { (k, v) -> appendLine("  $k：$v") }
        appendLine("-- 渲染策略 --")
        AuroraFrameArch.RenderPolicy.values().forEach { appendLine("  ${it.label}：${it.rule}") }
        appendLine("-- 重组抑制 --")
        AuroraFrameArch.Recomposition.values().forEach { appendLine("  ${it.label}：${it.rule}") }
        if (labels.isNotEmpty()) {
            val (resolved, needSync) = resolveLabel(selected, labels)
            appendLine("-- 当前选择 --")
            appendLine("  传入：$selected · 解析：$resolved · 需同步：$needSync")
            appendLine("  可见页：${labels.joinToString(" / ")}")
        }
        appendLine("说明：策略层只描述约束，不持有状态；真机滑动手感仍需用户确认")
    }
}
