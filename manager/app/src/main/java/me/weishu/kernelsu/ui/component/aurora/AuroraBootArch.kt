package me.weishu.kernelsu.ui.component.aurora

/**
 * v66 启动动画与首帧架构。
 *
 * 旧版真因：AuroraSplashOverlay 的 LaunchedEffect 用固定 delay（按样式
 * 2500 / 2700 / 3000ms、性能模式 1100ms），与首页首帧是否就绪完全无关：
 * 快机白等 2.5~3 秒，慢机动画先没、内容还没好，观感僵硬。
 * 12 套动画本身已经是「draw 阶段读 State，只重绘不重组」，本层不推翻它，
 * 只把退出时机换成阶段契约，并缩短样式时长。
 *
 * 本层是执行契约：由 contentReady 驱动阶段迁移，样式目标时长保完整，
 * 最长兜底防卡死；性能模式 / 电源态 SUSPEND 下进一步降级。
 *
 * 纯逻辑：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 */
object AuroraBootArch {

    enum class Phase(val label: String, val desc: String) {
        COLD("冷启动", "进程创建 → 首帧组合前，Splash 覆盖层已可绘制"),
        DRAW("动画展示", "12 套样式按 draw 阶段相位重绘，不重组整棵组合树"),
        READY("内容就绪", "SideEffect 报告首帧完成，进入样式时长门控"),
        DISMISS("淡出", "覆盖层退出，首页接管绘制"),
    }

    /** 动画最短展示时间：保证视觉完整，但不无限等。 */
    fun minSplashMs(): Long = if (reducedMotion()) 220L else 620L

    /** 样式目标时长：沿用原值约 0.6 倍，保留一次完整心跳与文字飞入。 */
    fun styleTargetMs(style: Int): Long = when {
        reducedMotion() -> 900L
        style == AuroraBackgroundPrefs.SPLASH_DESPAIR -> 1800L
        style == AuroraBackgroundPrefs.SPLASH_NOVA -> 1620L
        else -> 1500L
    }

    /** 最长停留：内容再慢也不能让 Splash 一直盖着。 */
    fun maxSplashMs(style: Int): Long = styleTargetMs(style) + 600L

    fun fadeMs(): Long = if (reducedMotion()) 140L else 260L

    /** 性能模式 / 非交互电源态下降低动画开销。 */
    fun reducedMotion(): Boolean =
        AuroraBackgroundPrefs.perfMode || AuroraPowerArch.current() == AuroraPowerArch.Mode.SUSPEND

    /** 阶段判定：ready 来自 MainActivity 的 SideEffect(contentReady)。 */
    fun phaseOf(ready: Boolean, elapsedMs: Long, style: Int): Phase = when {
        elapsedMs >= maxSplashMs(style) || (ready && elapsedMs >= styleTargetMs(style)) -> Phase.DISMISS
        ready -> Phase.READY
        elapsedMs < minSplashMs() -> Phase.COLD
        else -> Phase.DRAW
    }

    /** 是否应当隐藏覆盖层：样式时长 + 首帧就绪，取代写死 delay。 */
    fun shouldDismiss(ready: Boolean, elapsedMs: Long, style: Int): Boolean =
        elapsedMs >= maxSplashMs(style) || (ready && elapsedMs >= styleTargetMs(style))

    fun stateLine(): String =
        "启动 ${Phase.COLD.label} → ... · 样式目标 ${styleTargetMs(AuroraBackgroundPrefs.splashStyle)}ms / 最长 ${maxSplashMs(AuroraBackgroundPrefs.splashStyle)}ms · 淡出 ${fadeMs()}ms · 降级=${reducedMotion()}"

    fun report(): String = buildString {
        appendLine("===== 启动动画与首帧架构（v66）=====")
        Phase.values().forEach { appendLine("  ${it.label}：${it.desc}") }
        appendLine("-- 真实接入 --")
        appendLine("  MainActivity.SideEffect(contentReady=true) → AuroraSplashOverlay(ready)")
        appendLine("  AuroraSplashOverlay.LaunchedEffect → shouldDismiss / styleTargetMs / maxSplashMs / fadeMs")
        appendLine("  12 套样式绘制链保留：draw 阶段读 State，只重绘不重组")
        appendLine("  reducedMotion()：性能模式 / 电源态 SUSPEND 时缩短并降级")
        appendLine("  AuroraRuntime / 设计页 / 完整诊断 → 启动阶段报告")
        appendLine("当前：${stateLine()}")
        appendLine("说明：时长为策略契约，不是真机冷启动耗时测量；未做逐帧对比验证")
    }
}
