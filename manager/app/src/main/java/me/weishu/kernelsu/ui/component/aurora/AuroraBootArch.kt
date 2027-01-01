package me.weishu.kernelsu.ui.component.aurora

/**
 * v66 启动动画与首帧架构。
 *
 * 旧版真因：AuroraSplashOverlay 用固定 delay(1250) + fadeOut(420)，
 * 与首页首帧是否就绪完全无关；且动态值在 Canvas 的 draw lambda 里逐帧读取，
 * 导致启动期每帧重绘整块全屏 Canvas，与 MainActivity 的内容组合抢主线程。
 * 快机被白等 1.25s，慢机则动画先没、内容还没好，观感僵硬。
 *
 * 本层是执行契约：由 contentReady 驱动阶段迁移，最短展示时间保完整，
 * 静态层一次绘制 + 动态层走 graphicsLayer 旋转（GPU 合成、不逐帧重绘 Canvas）。
 * 性能模式 / 电源态 SUSPEND 下降级为极短淡出。
 *
 * 纯逻辑：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 */
object AuroraBootArch {

    enum class Phase(val label: String, val desc: String) {
        COLD("冷启动", "进程创建 → 首帧组合前，Splash 覆盖层已可绘制"),
        DRAW("动画展示", "静态层一次绘制，动态层 GPU 合成旋转"),
        READY("内容就绪", "SideEffect 报告首帧完成，进入最短展示时间门控"),
        DISMISS("淡出", "覆盖层退出，首页接管绘制"),
    }

    /** 动画最短展示时间：保证视觉完整，但不无限等。 */
    fun minSplashMs(): Long = if (reducedMotion()) 220L else 620L

    /** 最长停留：内容再慢也不能让 Splash 一直盖着。 */
    fun maxSplashMs(): Long = if (reducedMotion()) 500L else 1600L

    fun fadeMs(): Long = if (reducedMotion()) 140L else 260L

    /** 性能模式 / 非交互电源态下降低动画开销。 */
    fun reducedMotion(): Boolean =
        AuroraBackgroundPrefs.perfMode || AuroraPowerArch.current() == AuroraPowerArch.Mode.SUSPEND

    /** 动态层是否旋转：降级时静态环已足够，不再起无限动画。 */
    fun animateRings(): Boolean = !reducedMotion() && AuroraBackgroundPrefs.motion

    /** 阶段判定：ready 来自 MainActivity 的 SideEffect(contentReady)。 */
    fun phaseOf(ready: Boolean, elapsedMs: Long): Phase = when {
        !ready && elapsedMs < minSplashMs() -> Phase.DRAW
        ready && elapsedMs < minSplashMs() -> Phase.DRAW
        ready || elapsedMs >= maxSplashMs() -> if (elapsedMs >= minSplashMs()) Phase.DISMISS else Phase.READY
        else -> Phase.READY
    }

    /** 是否应当隐藏覆盖层：阶段驱动，取代写死 delay。 */
    fun shouldDismiss(ready: Boolean, elapsedMs: Long): Boolean =
        elapsedMs >= maxSplashMs() || (ready && elapsedMs >= minSplashMs())

    fun stateLine(): String =
        "启动 ${phaseOf(false, 0L).label} → ... · 最短 ${minSplashMs()}ms / 最长 ${maxSplashMs()}ms · 淡出 ${fadeMs()}ms · 动态环=${animateRings()}"

    fun report(): String = buildString {
        appendLine("===== 启动动画与首帧架构（v66）=====")
        Phase.values().forEach { appendLine("  ${it.label}：${it.desc}") }
        appendLine("-- 真实接入 --")
        appendLine("  MainActivity.SideEffect(contentReady=true) → AuroraSplashOverlay(ready)")
        appendLine("  AuroraSplashOverlay → minSplashMs / maxSplashMs / shouldDismiss / fadeMs")
        appendLine("  静态环 Canvas 一次绘制；动态环 graphicsLayer rotationZ（GPU 合成，不逐帧重绘）")
        appendLine("  reducedMotion()：性能模式 / 电源态 SUSPEND 时降级为极短淡出")
        appendLine("  AuroraRuntime / 设计页 / 完整诊断 → 启动阶段报告")
        appendLine("当前：${stateLine()}")
        appendLine("说明：时长为策略契约，不是真机冷启动耗时测量；未做逐帧对比验证")
    }
}
