package me.weishu.kernelsu.ui.component.aurora

/**
 * v65 底层耗电架构：把「采样 / 预组合 / 挂件推送 / 重探测」统一按电源与前后台状态降频。
 *
 * 之前几版只在调度层做 root / 无 root 双轨，但屏幕熄灭、退到后台、静止不动时
 * 仍按前台间隔轮询 sysfs 并推送桌面挂件，属于纯耗电。
 * 本层是真实执行契约，不是报告文本：
 *   AuroraDeviceMonitor.acquire() 的 delay 与挂件推送、
 *   MainActivity 的 beyondViewportPageCount、
 *   AuroraSchedulerV2.intervalFor / intervalLabel、
 *   Blueprint / 完整诊断 / 设计页，都读同一份 Mode。
 *
 * 纯逻辑：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 */
object AuroraPowerArch {

    /**
     * 电源态。由调用方传入系统信号（isInteractive / charging / foreground），
     * 本层只做纯判定，避免持有 Context 或注册广播接收器。
     */
    enum class Mode(
        val label: String,
        /** 采样间隔倍率：>=1，越大越省电。 */
        val intervalScale: Double,
        /** pager 预组合页数：0 表示不预组合，直接省掉一整页的组合与绘制。 */
        val beyondPageCount: Int,
        val allowWidgetPush: Boolean,
        val allowHeavyProbe: Boolean,
        val note: String,
    ) {
        ACTIVE("前台交互", 1.0, 1, true, true, "亮屏且首页可见：按调度轨道基准间隔采样"),
        IDLE("前台静止", 1.5, 1, true, false, "亮屏但无交互：间隔 ×1.5，跳过重探测"),
        SUSPEND("后台 / 熄屏", 4.0, 0, false, false, "息屏或退后台：间隔 ×4、停挂件推送、不预组合"),
        CHARGING("充电交互", 1.0, 1, true, true, "充电中按前台交互处理，插电时不额外降频"),
    }

    /**
     * 纯判定：信号由 AuroraDeviceMonitor / MainActivity 用系统 API 读取后传入。
     * interacting 表示最近有用户交互；不传时默认按前台交互处理。
     */
    fun resolve(
        isInteractive: Boolean,
        charging: Boolean,
        foreground: Boolean,
        interacting: Boolean = true,
    ): Mode = when {
        !isInteractive || !foreground -> Mode.SUSPEND
        charging -> Mode.CHARGING
        interacting -> Mode.ACTIVE
        else -> Mode.IDLE
    }

    /** 当前模式：调用方按生命周期实时传入；这里给出默认可读快照。 */
    @Volatile
    private var currentMode: Mode = Mode.ACTIVE

    fun set(mode: Mode) { currentMode = mode }
    fun current(): Mode = currentMode

    /** 真实接入点一：采样间隔最终值 = 双轨调度间隔 × 电源态倍率。 */
    fun intervalMillis(trackIntervalMs: Long, mode: Mode = current()): Long =
        (trackIntervalMs * mode.intervalScale).toLong().coerceAtLeast(250L)

    /** 真实接入点二：pager 预组合页数，替代 MainActivity 里写死的 1。 */
    fun beyondPageCount(mode: Mode = current()): Int = mode.beyondPageCount

    /** 真实接入点三：挂件推送门控，息屏/后台不再每帧写 AppWidget。 */
    fun allowWidgetPush(mode: Mode = current()): Boolean = mode.allowWidgetPush

    /** 真实接入点四：重探测（shellBatch / thermalZones 重扫）门控。 */
    fun allowHeavyProbe(mode: Mode = current()): Boolean = mode.allowHeavyProbe

    /** 上屏文案，与真实 delay 同源。 */
    fun stateLine(mode: Mode = current()): String =
        "电源 ${mode.label} · 间隔 ×${mode.intervalScale} · 预组合 ${mode.beyondPageCount} · 挂件=${if (mode.allowWidgetPush) "开" else "关"}"

    fun report(mode: Mode? = null): String = buildString {
        appendLine("===== 底层耗电架构（v65 · 电源态执行契约）=====")
        appendLine("信号：isInteractive / charging / foreground（纯判定，不持有 Context、不注册广播）")
        Mode.values().forEach {
            appendLine("  ${it.label}：间隔 ×${it.intervalScale} · 预组合 ${it.beyondPageCount} · 挂件=${it.allowWidgetPush} · 重探测=${it.allowHeavyProbe}")
            appendLine("    ${it.note}")
        }
        appendLine("-- 真实接入 --")
        appendLine("  AuroraDeviceMonitor.acquire() → intervalMillis() → delay / allowWidgetPush()")
        appendLine("  MainActivity → beyondPageCount() → beyondViewportPageCount")
        appendLine("  AuroraSchedulerV2.intervalFor() → 叠加电源态倍率（与页头角标同源）")
        appendLine("  Blueprint / 完整诊断 / 设计页 / 首页页头 → 电源态状态行")
        if (mode != null) appendLine("当前：${stateLine(mode)}")
        appendLine("说明：倍率为策略约束，不是真机续航测量；未做长时间耗电对照验证")
    }
}
