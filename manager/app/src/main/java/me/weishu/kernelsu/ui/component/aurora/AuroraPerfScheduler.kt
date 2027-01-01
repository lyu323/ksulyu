package me.weishu.kernelsu.ui.component.aurora

/**
 * v60 性能调度架构：root 权限与无 root 权限是**两条独立轨道**，
 * 每条轨道有各自的采样通道、IO 预算、并发上限、写动作门控与档位。
 *
 * 纯策略层：不持有 Context、不执行 shell、不联网、不引入新依赖、不启动协程。
 * 真正的计时/节流由调用方用 shouldSample 做，探测仍在 IO 线程。
 */
object AuroraPerfScheduler {

    /** 两条轨道：能力决定，用户不能越轨。 */
    enum class Track(
        val label: String,
        val channel: String,
        val allowWrite: Boolean,
        val maxConcurrent: Int,
        val ioBudgetMs: Double,
        val baseIntervalMs: Long,
        val note: String,
    ) {
        ROOT(
            "内核 root 轨道",
            "ksud / 内核 supercall / Rust 引擎 sysfs 快照",
            allowWrite = true,
            maxConcurrent = 2,
            ioBudgetMs = 8.0,
            baseIntervalMs = 1000L,
            note = "写动作必须用户二次确认；1s 循环与挂件共用一帧缓存",
        ),
        NO_ROOT(
            "无 root 只读轨道",
            "Shizuku binder / secure settings / 本地只读信号",
            allowWrite = false,
            maxConcurrent = 1,
            ioBudgetMs = 4.0,
            baseIntervalMs = 3000L,
            note = "禁止任何写动作；采样间隔更长以避免频繁跨进程查询",
        ),
    }

    /** 调度档位：只改变采样频率与预算，不改变能力轨道。 */
    enum class Tier(val label: String, val intervalScale: Double, val budgetScale: Double, val desc: String) {
        PERFORMANCE("流畅", 0.5, 1.5, "缩短采样间隔、放宽单帧预算；适合交互密集时"),
        BALANCED("均衡", 1.0, 1.0, "默认档，按轨道基准间隔采样"),
        POWERSAVE("省电", 2.0, 0.75, "拉长间隔、收紧预算，减少后台唤醒"),
        READ_ONLY("只读", 3.0, 0.5, "仅按需采样，不做任何周期性刷新"),
    }

    /** 一次调度解析结果：不可变值对象，UI 与诊断共用。 */
    data class Plan(
        val track: Track,
        val tier: Tier,
        val intervalMs: Long,
        val ioBudgetMs: Double,
        val maxConcurrent: Int,
        val allowWrite: Boolean,
        val reason: String,
    ) {
        val label: String get() = "${track.label} · ${tier.label}"
        val summary: String get() =
            "$label / 间隔 ${intervalMs}ms / 预算 ${"%.2f".format(ioBudgetMs)}ms / 并发 $maxConcurrent / 可写=$allowWrite"
    }

    /** 按能力选轨道：这是硬门控，档位不能把无 root 提权成 root。 */
    fun trackFor(capability: AuroraRuntime.Capability): Track =
        if (AuroraRuntime.Gate.canWrite(capability)) Track.ROOT else Track.NO_ROOT

    /** 默认档位：无 root 直接落到只读档，避免无意义周期刷新。 */
    fun defaultTier(track: Track): Tier = when (track) {
        Track.ROOT -> Tier.BALANCED
        Track.NO_ROOT -> Tier.READ_ONLY
    }

    /** 解析调度计划：轨道由能力定，档位由用户偏好定，二者不越界。 */
    fun resolve(capability: AuroraRuntime.Capability, tier: Tier? = null): Plan {
        val track = trackFor(capability)
        val t = tier ?: defaultTier(track)
        val interval = (track.baseIntervalMs * t.intervalScale).toLong().coerceAtLeast(250L)
        val budget = track.ioBudgetMs * t.budgetScale
        val reason = buildString {
            append("能力 ${capability.level} → ${track.label}；档位 ${t.label}（${t.desc}）")
            if (!track.allowWrite) append("；轨道禁止写动作，仅提供只读诊断与配置引导")
        }
        return Plan(track, t, interval, budget, track.maxConcurrent, track.allowWrite, reason)
    }

    /** 采样节流纯函数：调用方在 IO 线程外先过这道门，避免重复起探测。 */
    fun shouldSample(lastMs: Long, nowMs: Long, plan: Plan): Boolean =
        lastMs <= 0L || nowMs - lastMs >= plan.intervalMs

    /** 单次 IO 是否超预算：只做判定，不中断任务。 */
    fun withinBudget(costMs: Double, plan: Plan): Boolean = costMs <= plan.ioBudgetMs

    /** 调度架构报告：双轨 × 四档，复制即自包含。 */
    fun report(capability: AuroraRuntime.Capability? = null): String = buildString {
        appendLine("===== 性能调度架构（v60）=====")
        appendLine("轨道由能力硬门控，档位只调采样频率与预算，不越权")
        Track.values().forEach { t ->
            appendLine("  ${t.label}：通道 ${t.channel}")
            appendLine("    可写=${t.allowWrite} · 并发=${t.maxConcurrent} · IO 预算=${t.ioBudgetMs}ms · 基准间隔=${t.baseIntervalMs}ms")
            appendLine("    ${t.note}")
        }
        appendLine("-- 档位 --")
        Tier.values().forEach { appendLine("  ${it.label}：间隔 ×${it.intervalScale} / 预算 ×${it.budgetScale} · ${it.desc}") }
        appendLine("-- 双轨 UI 与调度对应关系 --")
        appendLine("  root 后的 UI 架构 → ${Track.ROOT.label} · 默认 ${defaultTier(Track.ROOT).label}")
        appendLine("  无 root 的 UI 架构 → ${Track.NO_ROOT.label} · 默认 ${defaultTier(Track.NO_ROOT).label}")
        if (capability != null) {
            val p = resolve(capability)
            appendLine("-- 本机解析 --")
            appendLine("  ${p.summary}")
            appendLine("  ${p.reason}")
        }
        appendLine("说明：预算与间隔为策略约束，不代表真机帧率测量；未做长时间续航验证")
    }
}
