package me.weishu.kernelsu.ui.component.aurora

import me.weishu.kernelsu.Natives

/**
 * v64 双轨导航栏架构：root 权限与无 root 权限都必须有可用导航栏。
 *
 * 真因（v63 及之前）：BottomBarMiuix / BottomBarMaterial 在 !isFullFeatured 时
 * 直接 return；MainActivity 的 glassRailState / materialRailState 又要求
 * isFullFeatured 才创建；userScrollEnabled 同时被关掉。于是无 root 时
 * 底栏不渲染、侧栏不渲染、pager 手势也禁用 —— 用户完全无法切页。
 *
 * 本层是真实执行契约：MainActivity、四个导航栏 Composable、两个重 Pager
 * 都读同一份 Policy，避免「导航栏有了但页面加载策略没跟上」。
 *
 * 纯逻辑：不持有 Context、不执行 shell、不联网、不启动协程、不引入新依赖。
 */
object AuroraNavArch {

    enum class Track(val label: String, val note: String) {
        KERNEL("内核态导航", "root 后：4 项全开 + 角标 + 重量级页面预加载"),
        READ_ONLY("只读态导航", "无 root：4 项全开 + 无角标 + 跳过应用列表等昂贵加载"),
    }

    data class Policy(
        val track: Track,
        /** 目的地数量：两条轨道一致，保证 root / 无 root 都能切到全部 4 页。 */
        val destinationCount: Int,
        val barVisible: Boolean,
        val railStateEnabled: Boolean,
        val badgeEnabled: Boolean,
        val pagerGestureEnabled: Boolean,
        /** 超级用户 / 模块页的昂贵加载：只读态跳过，避免一进页面就扫全量应用列表。 */
        val heavyPageLoads: Boolean,
        val badgeStateHint: String,
    ) {
        val summary: String get() =
            "${track.label} · $destinationCount 项 · 角标=${badgeEnabled} · 手势=${pagerGestureEnabled} · 重加载=${heavyPageLoads}"
    }

    private const val DESTINATIONS = 4

    fun forRoot(root: Boolean): Policy = if (root) Policy(
        track = Track.KERNEL,
        destinationCount = DESTINATIONS,
        barVisible = true,
        railStateEnabled = true,
        badgeEnabled = true,
        pagerGestureEnabled = true,
        heavyPageLoads = true,
        badgeStateHint = "超级用户 / 模块角标读内核 allowlist 与模块状态",
    ) else Policy(
        track = Track.READ_ONLY,
        destinationCount = DESTINATIONS,
        barVisible = true,
        railStateEnabled = true,
        badgeEnabled = false,
        pagerGestureEnabled = true,
        heavyPageLoads = false,
        badgeStateHint = "只读态不读 allowlist、不跑角标 IO，角标恒为空",
    )

    /** 当前能力对应的策略：以 Natives 内核态判定为准，避免依赖可能尚未刷新的 StateFlow。 */
    fun current(): Policy = forRoot(Natives.isFullFeatured())

    /** 页面加载纯判定，供 SuperUserPager / ModulePager 起加载前过门。 */
    fun allowHeavyPageLoads(): Boolean = current().heavyPageLoads

    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 双轨导航栏架构（v64）=====")
        appendLine("规则：无论 root / 无 root，导航栏都必须存在且可切换全部 4 个目的地")
        Track.values().forEach {
            val p = forRoot(it == Track.KERNEL)
            appendLine("  ${it.label}：${p.summary}")
            appendLine("    ${p.badgeStateHint}")
            appendLine("    ${it.note}")
        }
        appendLine("-- 真实接入点 --")
        appendLine("  MainActivity → railStateEnabled / pagerGestureEnabled / badgeEnabled")
        appendLine("  BottomBarMiuix / BottomBarMaterial / NavigationRailMiuix / NavigationRailMaterial → barVisible / badgeEnabled")
        appendLine("  SuperUserPager / ModulePager → heavyPageLoads")
        appendLine("  AuroraCoreV2.Blueprint / 完整诊断 / 设计页 → 策略报告")
        if (root != null) appendLine("本机策略：${forRoot(root).summary}")
        appendLine("说明：角标关闭属只读轨道性能策略，不是功能缺失；真机导航栏观感仍需用户确认")
    }
}
