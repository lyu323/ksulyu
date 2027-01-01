package me.weishu.kernelsu.ui.component.aurora

import me.weishu.kernelsu.Natives

/**
 * v62 新性能调度架构：root 权限与无 root 权限各有一条独立轨道，
 * 轨道决定通道 / 并发 / 预算 / 基准间隔 / 是否可写，档位只在该轨道内缩放。
 *
 * 与 v60 AuroraPerfScheduler 的区别：本层是**真实执行契约**——
 * intervalFor() 被 AuroraDeviceMonitor.acquire() 的采样循环直接调用，
 * Directive 被 AuroraV2Header 与分区蓝图读取；不再是只进报告的策略表。
 *
 * 纯逻辑：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 */
object AuroraSchedulerV2 {

    enum class Track(
        val label: String,
        val channel: String,
        val allowWrite: Boolean,
        val baseIntervalMs: Long,
        val maxConcurrent: Int,
        val ioBudgetMs: Double,
        val note: String,
    ) {
        ROOT(
            "内核态轨道",
            "ksud / supercall / Rust 引擎 sysfs 快照",
            true, 1000L, 2, 8.0,
            "写动作需二次确认；监控 / 挂件 / 看门狗共用一帧缓存",
        ),
        READ_ONLY(
            "只读态轨道",
            "Shizuku binder / secure settings / 本地只读信号",
            false, 3000L, 1, 4.0,
            "禁止写动作；拉长间隔，避免频繁跨进程查询与后台唤醒",
        ),
    }

    /** 档位只在轨道内缩放，绝不改变轨道。 */
    enum class Tier(val label: String, val intervalScale: Double, val budgetScale: Double, val desc: String) {
        PERFORMANCE("流畅", 0.5, 1.5, "缩短采样间隔、放宽单帧预算"),
        BALANCED("均衡", 1.0, 1.0, "按轨道基准间隔采样"),
        POWERSAVE("省电", 2.0, 0.75, "拉长间隔、收紧预算"),
        READ_ONLY("只读", 3.0, 0.5, "仅按需采样，不做周期性刷新"),
    }

    fun defaultTier(track: Track): Tier = when (track) {
        Track.ROOT -> Tier.BALANCED
        Track.READ_ONLY -> Tier.READ_ONLY
    }

    /** 一次调度解析产物：全页共用，UI 与采样循环读同一份。 */
    data class Directive(
        val track: Track,
        val tier: Tier,
        val intervalMs: Long,
        val maxConcurrent: Int,
        val ioBudgetMs: Double,
        val allowWrite: Boolean,
        val reason: String,
    ) {
        val summary: String get() =
            "${track.label} · ${tier.label} / 间隔 ${intervalMs}ms / 预算 ${"%.2f".format(ioBudgetMs)}ms / 并发 $maxConcurrent / 可写=$allowWrite"
    }

    fun resolve(track: Track, tier: Tier? = null): Directive {
        val t = tier ?: defaultTier(track)
        val interval = (track.baseIntervalMs * t.intervalScale).toLong().coerceAtLeast(250L)
        val budget = track.ioBudgetMs * t.budgetScale
        return Directive(
            track, t, interval, track.maxConcurrent, budget, track.allowWrite,
            "轨道 ${track.label} 由能力硬门控；档位 ${t.label}（${t.desc}），不越轨",
        )
    }

    /**
     * 真实接入点：AuroraDeviceMonitor 的 while(isActive) 采样循环用这个值 delay。
     * 能力源统一为 Natives（与导航栏策略一致），再叠加 v65 电源态倍率：
     * 息屏 / 后台时采样间隔翻 4 倍，是底层耗电架构的主要收益点。
     */
    fun intervalFor(): Long {
        val track = if (Natives.isFullFeatured()) Track.ROOT else Track.READ_ONLY
        return AuroraPowerArch.intervalMillis(resolve(track).intervalMs)
    }

    /** 不含电源倍率的轨道基准，仅用于诊断报告对比。 */
    fun trackBaseInterval(): Long {
        val track = if (Natives.isFullFeatured()) Track.ROOT else Track.READ_ONLY
        return resolve(track).intervalMs
    }

    /** 上屏文案：与真实采样间隔同源，不再硬编码「1s 采样」。 */
    fun intervalLabel(): String {
        val ms = intervalFor()
        return if (ms % 1000L == 0L) "${ms / 1000L}s 采样"
        else String.format(java.util.Locale.US, "%.1fs 采样", ms / 1000.0)
    }

    /** 采样节流纯函数：调用方在起探测前先过这道门。 */
    fun shouldSample(lastMs: Long, nowMs: Long, d: Directive): Boolean =
        lastMs <= 0L || nowMs - lastMs >= d.intervalMs

    fun withinBudget(costMs: Double, d: Directive): Boolean = costMs <= d.ioBudgetMs

    fun report(track: Track? = null): String = buildString {
        appendLine("===== 新性能调度架构（v62 · 双轨执行契约）=====")
        appendLine("轨道由能力硬门控，档位只在轨道内缩放间隔与预算")
        Track.values().forEach {
            appendLine("  ${it.label}：${it.channel}")
            appendLine("    可写=${it.allowWrite} · 并发 ${it.maxConcurrent} · 基准 ${it.baseIntervalMs}ms · 预算 ${it.ioBudgetMs}ms")
            appendLine("    默认档 ${defaultTier(it).label} → ${resolve(it).intervalMs}ms；${it.note}")
        }
        appendLine("-- 档位 --")
        Tier.values().forEach { appendLine("  ${it.label}：间隔 ×${it.intervalScale} / 预算 ×${it.budgetScale} · ${it.desc}") }
        appendLine("-- 真实接入 --")
        appendLine("  AuroraDeviceMonitor.acquire() → intervalFor() → delay(interval)")
        appendLine("  AuroraV2Header / Blueprint / 完整诊断 → resolve() 的 Directive")
        appendLine("  电源态：intervalFor() = 轨道基准 ${trackBaseInterval()}ms × ${AuroraPowerArch.current().intervalScale} → ${intervalFor()}ms")
        appendLine("  AuroraHardwareMonitorCard → intervalLabel()（与 delay 同源，口径不再矛盾）")
        if (track != null) appendLine("本机轨道：${resolve(track).summary}")
        appendLine("说明：间隔与预算为调度契约，不是真机帧率测量；未做长时间续航验证")
    }
}
