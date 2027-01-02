package me.weishu.kernelsu.ui.component.aurora

import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R

/**
 * v68 双轨导航 + 目的地自动分配。
 *
 * 用户要求：无 root 的导航栏是「主页 / 功能 / 设置」，且哪个目的地承载哪些功能
 * 由架构自动分配，不在各页面里手写。
 *
 * 实现：Destination 是唯一事实来源，带真实 pageIndex、标签资源、两套图标索引与
 * 角标索引；Policy.destinations 由能力轨道给出，四个导航栏组件、MainActivity 的
 * pager 分派、首页/功能页的分区归属全部读它。
 *
 * HOME 拿「授权路径 / 实时硬件」这类主页分区，其余分区自动归入 FEATURE；
 * root 态没有 FEATURE 目的地，首页仍拿全部（不改动 root 后的既有体验）。
 */
object AuroraNavArch {

    enum class Destination(
        /** 真实 pager pageIndex，导航栏点击与 pager 分派共用。 */
        val pageIndex: Int,
        val labelRes: Int,
        /** Miuix / Material 两套图标表的索引，避免策略层依赖具体 UI 组件。 */
        val miuixOrdinal: Int,
        val materialOrdinal: Int,
        /** 角标使用的真实 ordinal；-1 表示无角标。 */
        val badgeIndex: Int,
        val note: String,
    ) {
        HOME(0, R.string.home, 0, 0, -1, "主页：能力、硬件快照与授权引导"),
        FEATURE(1, R.string.aurora_nav_feature, 2, 2, -1, "功能：首页分区按规则自动归入此页"),
        SUPERUSER(1, R.string.superuser, 1, 1, 1, "超级用户（仅内核态）"),
        MODULE(2, R.string.module, 2, 2, 2, "模块（仅内核态）"),
        SETTINGS(3, R.string.settings, 3, 3, -1, "设置"),
    }

    enum class Track(val label: String, val note: String) {
        KERNEL("内核态导航", "4 项 + 角标 + 重量级页面加载"),
        READ_ONLY("只读态导航", "主页 / 功能 / 设置 3 项，功能页自动承接首页分区"),
    }

    private val ROOT_DESTINATIONS = listOf(
        Destination.HOME, Destination.SUPERUSER, Destination.MODULE, Destination.SETTINGS,
    )
    private val READ_ONLY_DESTINATIONS = listOf(
        Destination.HOME, Destination.FEATURE, Destination.SETTINGS,
    )

    /**
     * v70 分配规则（用户明确要求）：所有功能卡都在主页，一个不留在「功能」页。
     * 只读态的 FEATURE 目的地保留为「分区索引 + 一键跳主页对应位置」，
     * 既满足三栏导航，又满足「画圈的都搬到主页」。
     */
    private val PINNED_HOME_CARDS = emptyList<String>()

    /** 只读态由「功能」页承载的分区 slot（主页不再渲染）。 */
    private val FEATURE_SLOTS = listOf("authorize", "tools", "kernel", "resources")

    data class Policy(
        val track: Track,
        val destinations: List<Destination>,
        val barVisible: Boolean = true,
        val railStateEnabled: Boolean = true,
        val badgeEnabled: Boolean,
        val pagerGestureEnabled: Boolean,
        val heavyPageLoads: Boolean,
    ) {
        /** 真实 pageIndex 列表，与 destinations 一一对应。 */
        val pages: List<Int> get() = destinations.map { it.pageIndex }
        val destinationCount: Int get() = destinations.size
        val hasFeature: Boolean get() = destinations.contains(Destination.FEATURE)

        /** 只读态把授权路径 / 工具中心 / 内核与直达搬到「功能」页，主页不再一路下滑。 */
        fun homeSlots(all: List<String>): List<String> =
            if (hasFeature) all.filter { it !in FEATURE_SLOTS } else all

        /** 「功能」页渲染这几个分区的真实卡片（与主页共用同一装配函数）。 */
        fun featureSlots(all: List<String>): List<String> =
            if (hasFeature) all.filter { it in FEATURE_SLOTS } else emptyList()

        fun pinnedHomeCards(): List<String> = PINNED_HOME_CARDS

        fun pageAt(position: Int): Int = destinations.getOrElse(position) { Destination.HOME }.pageIndex
        fun positionOf(page: Int): Int = destinations.indexOfFirst { it.pageIndex == page }.coerceAtLeast(0)
        fun destinationForPage(page: Int): Destination? = destinations.firstOrNull { it.pageIndex == page }

        val summary: String get() =
            "${track.label} · ${destinations.joinToString("/") { it.name }} · ${destinations.size} 项 · 角标=${badgeEnabled}"
    }

    fun forRoot(root: Boolean): Policy = if (root) Policy(
        track = Track.KERNEL,
        destinations = ROOT_DESTINATIONS,
        badgeEnabled = true,
        pagerGestureEnabled = true,
        heavyPageLoads = true,
    ) else Policy(
        track = Track.READ_ONLY,
        destinations = READ_ONLY_DESTINATIONS,
        badgeEnabled = false,
        // page 2 是模块页，只读态不展示；关横滑避免滑进空白页
        pagerGestureEnabled = false,
        heavyPageLoads = false,
    )

    fun current(): Policy = forRoot(Natives.isFullFeatured())
    fun allowHeavyPageLoads(): Boolean = current().heavyPageLoads

    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 双轨导航与目的地分配（v68）=====")
        Track.values().forEach {
            val p = forRoot(it == Track.KERNEL)
            appendLine("  ${it.label}：${p.summary}")
            appendLine("    ${it.note}")
        }
        Destination.values().forEach {
            appendLine("  ${it.name} → page ${it.pageIndex} · badge=${it.badgeIndex} · ${it.note}")
        }
        appendLine("自动分配 v83：只读态 授权路径 / 工具中心 / 内核与直达 / 仓库与更新 归 FEATURE 页")
        appendLine("  驱动与授信状态 / 核心状态 / 资源与说明 等仍在主页；root 态无 FEATURE，全部回主页")
        appendLine("  FEATURE 页按 slot 装配真实功能卡，与主页共用 AuroraSectionContent")
        appendLine("  内核态无 FEATURE 目的地，布局与 v68 一致")
        appendLine("-- 接入 --")
        appendLine("  四个导航栏组件 → destinations（标签 / 图标 / 角标 / pageIndex）")
        appendLine("  MainActivity pager → destinationForPage() 决定渲染 FeaturePager 还是 SuperUserPager")
        appendLine("  AuroraMainViewModel → homeSlots / featureSlots 下发给两页")
        if (root != null) appendLine("本机：${forRoot(root).summary}")
    }
}
