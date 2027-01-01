package me.weishu.kernelsu.ui.component.aurora

import me.weishu.kernelsu.Natives

/**
 * v67 双轨导航栏：按能力给「适用的」目的地，而不是两轨都塞 4 项。
 *
 * v64 的错误：把「无 root 也要有导航栏」理解成「无 root 也显示超级用户/模块」，
 * 结果只读态下出现两个点进去也没用的 root 功能页。这里纠正：
 *   root 后    → 主页 / 超级用户 / 模块 / 设置（4 项，带角标）
 *   无 root    → 主页 / 设置（2 项，无角标）
 * 两轨都保留导航栏，只是目的地按能力裁剪。
 */
object AuroraNavArch {

    enum class Track(val label: String, val note: String) {
        KERNEL("内核态导航", "root 后：4 项 + 角标 + 重量级页面加载"),
        READ_ONLY("只读态导航", "无 root：仅主页 / 设置 2 项，不显示超级用户与模块"),
    }

    /** 目的地用真实 pageIndex 表示，与 MainPagerConfig 的 4 页顺序一致。 */
    private val ROOT_PAGES = listOf(0, 1, 2, 3)
    private val READ_ONLY_PAGES = listOf(0, 3)

    data class Policy(
        val track: Track,
        /** 实际要渲染的 pageIndex 列表；导航栏按它裁剪，不按 0..n 硬编码。 */
        val pages: List<Int>,
        val barVisible: Boolean,
        val railStateEnabled: Boolean,
        val badgeEnabled: Boolean,
        /** 无 root 时禁用横滑，避免滑到未展示的 root 功能页。 */
        val pagerGestureEnabled: Boolean,
        val heavyPageLoads: Boolean,
    ) {
        val destinationCount: Int get() = pages.size
        val summary: String get() =
            "${track.label} · ${pages.size} 项 (${pages.joinToString(",")}) · 角标=${badgeEnabled} · 手势=${pagerGestureEnabled}"
    }

    fun forRoot(root: Boolean): Policy = if (root) Policy(
        track = Track.KERNEL,
        pages = ROOT_PAGES,
        barVisible = true,
        railStateEnabled = true,
        badgeEnabled = true,
        pagerGestureEnabled = true,
        heavyPageLoads = true,
    ) else Policy(
        track = Track.READ_ONLY,
        pages = READ_ONLY_PAGES,
        barVisible = true,
        railStateEnabled = true,
        badgeEnabled = false,
        pagerGestureEnabled = false,
        heavyPageLoads = false,
    )

    fun current(): Policy = forRoot(Natives.isFullFeatured())

    /** 给导航栏组件：可见目的地列表（真实 pageIndex）。 */
    fun visiblePages(): List<Int> = current().pages

    /** 把 items 内的位置映射成真实 pageIndex。 */
    fun pageAt(position: Int): Int = current().pages.getOrElse(position) { 0 }

    /** 把当前页映射成 items 内的选中位置。 */
    fun positionOf(page: Int): Int = current().pages.indexOf(page).coerceAtLeast(0)

    fun allowHeavyPageLoads(): Boolean = current().heavyPageLoads

    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 双轨导航栏（v67 · 按能力裁剪目的地）=====")
        appendLine("root 后：主页 / 超级用户 / 模块 / 设置")
        appendLine("无 root：主页 / 设置 —— 不给点进去也没用的 root 功能页")
        Track.values().forEach {
            val p = forRoot(it == Track.KERNEL)
            appendLine("  ${it.label}：${p.summary}")
            appendLine("    ${it.note}")
        }
        appendLine("-- 接入 --")
        appendLine("  四个导航栏组件 → visiblePages / pageAt / positionOf")
        appendLine("  MainActivity → railStateEnabled / pagerGestureEnabled / badgeEnabled")
        appendLine("  SuperUserPager / ModulePager → heavyPageLoads")
        if (root != null) appendLine("本机：${forRoot(root).summary}")
    }
}
