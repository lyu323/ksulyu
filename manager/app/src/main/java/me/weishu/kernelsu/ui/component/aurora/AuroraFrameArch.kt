package me.weishu.kernelsu.ui.component.aurora

/**
 * v59 App 流畅度架构：把"为什么卡"拆成可度量的策略层，而不是散落在各卡里的
 * 零碎 remember / LaunchedEffect。
 *
 * 纯值对象与策略数据：不持有 Context、不执行 shell、不联网、不引入新依赖。
 * 帧预算按 60Hz 取 16.67ms；所有策略只描述约束，真正的计时由 Runtime.Frames 做。
 */
object AuroraFrameArch {

    /** 60Hz 单帧预算；超过即视为掉帧风险。 */
    const val FRAME_BUDGET_MS = 16.67
    const val STARTUP_BUDGET_MS = 300.0
    const val IO_BUDGET_MS = 8.0

    /** 重组抑制：相位在 draw / graphicsLayer 阶段读，不让动画触发重组。 */
    enum class Recomposition(val label: String, val rule: String) {
        PHASE_IN_DRAW("动画相位下沉", "State<Float>.value 在 draw / graphicsLayer 读取，逐帧变化不触发重组"),
        STATIC_GRADIENT("静态渐变", "玻璃底 / 色板用静态 Brush，不逐帧重建对象"),
        SINGLE_PAGE("单页挂载", "AuroraSection 一次只组合被选中的一张卡"),
        REMEMBER_KEYED("按能力键缓存", "跨进程查询用 remember(key) 缓存，不随重组重取"),
        TOP_LEVEL_SPEC("顶层注册表", "AuroraHubSpec.pages 置于 object，不随重组重建列表"),
    }

    /** IO 合并：所有重路径统一收敛到一条通道，避免多渠道各起一次探测。 */
    enum class IoMerge(val label: String, val rule: String) {
        RUST_ENGINE("Rust 核心引擎", "1s 循环 / 挂件 / 看门狗 → snapshotCached() 一次 JNI 扫完 sysfs"),
        CACHE_GATED("缓存门控", "内核指纹命中 Runtime.Cache 时复用上帧，不重跑 assets 枚举"),
        BOOTSTRAP_ONCE("启动单次", "refresh / watchAuthorization 双检锁，全进程只注册一次"),
        DEFERRED_PER_FRAME("延迟分帧", "启动重型任务逐帧一项，不把多根长帧叠在同一帧"),
        DIAGNOSTICS_ON_DEMAND("诊断按需", "完整评估只在用户点击时于 IO 线程跑一次，不参与首帧"),
    }

    /** 启动分段：可度量的首帧路径。 */
    val STARTUP_STAGES: List<Pair<String, String>> = listOf(
        "Application.onCreate" to "轻量初始化，不加载词条库全文",
        "首帧组合" to "AuroraSection 只挂载默认一页 + 状态行",
        "能力刷新" to "Runtime.Lifecycle.bootstrap() 单次门控",
        "重型就绪" to "引擎 / 内核矩阵 / 词条库延迟逐帧挂载",
    )

    /** 渲染策略：UI 架构与流畅度架构的交汇点。 */
    enum class RenderPolicy(val label: String, val rule: String) {
        SINGLE_PAGE("单页渲染", "标签切换只替换 content，不同时挂载多张玻璃卡"),
        LABEL_SELECTION("标签名选择态", "按 label 持有而非下标，能力切换不串页"),
        TOKENIZED("令牌化视觉", "圆角 / 间距 / 字号 / 色板走 AuroraTokens"),
        TEXT_PREFS("主题感知文字", "fg() / fs() / sub() 统一，自定义颜色字号强度不失效"),
        HARDWARE_LAYER("硬件层动画", "位移 / 缩放走合成层，不改子 View alpha 触发重绘"),
    }

    /** 一次轻量帧观测：只记数值，不启动协程、不读 sysfs。 */
    data class FrameRecord(
        val label: String,
        val startMs: Long,
        val endMs: Long,
    ) {
        val costMs: Double get() = (endMs - startMs) / 1_000_000.0
        val withinBudget: Boolean get() = costMs <= FRAME_BUDGET_MS
    }

    /** 流畅度报告：策略 + 启动分段 + 运行时观测，复制即自包含。 */
    fun report(records: List<FrameRecord> = emptyList()): String = buildString {
        appendLine("===== App 流畅度架构（v59）=====")
        appendLine("帧预算 ${FRAME_BUDGET_MS}ms / 启动预算 ${STARTUP_BUDGET_MS}ms / IO 预算 ${IO_BUDGET_MS}ms")
        appendLine("-- 重组抑制 --")
        Recomposition.values().forEach { appendLine("  ${it.label}：${it.rule}") }
        appendLine("-- IO 合并 --")
        IoMerge.values().forEach { appendLine("  ${it.label}：${it.rule}") }
        appendLine("-- 渲染策略 --")
        RenderPolicy.values().forEach { appendLine("  ${it.label}：${it.rule}") }
        appendLine("-- 启动分段 --")
        STARTUP_STAGES.forEach { (k, v) -> appendLine("  $k：$v") }
        appendLine("-- 观测 --")
        if (records.isEmpty()) appendLine("  暂无采样（观测只在主动诊断时产生）")
        else records.forEach {
            appendLine("  ${it.label}：${"%.2f".format(it.costMs)}ms ${if (it.withinBudget) "✔" else "⚠ 超预算"}")
        }
        appendLine("说明：预算为策略约束，不代表真机逐帧测量；未做长时间续航与帧率对比验证")
    }
}
