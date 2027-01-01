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

    /** 属于「主页」的分区：其余一律自动归到功能页。 */
    private val HOME_SLOTS = setOf("authorize", "hardware")

    /** v69：用户指定放主页的两张卡，由架构自动从原分区摘出并挂到主页。 */
    private val PINNED_HOME_CARDS = listOf("quickActions", "deviceInfo")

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

        /** 自动分配：主页拿固定槽位（无功能页时拿全部），功能页拿其余。 */
        fun homeSlots(all: List<String>): List<String> =
            if (!hasFeature) all else all.filter { it in HOME_SLOTS }

        fun featureSlots(all: List<String>): List<String> =
            if (!hasFeature) emptyList() else all.filter { it !in HOME_SLOTS }

        /** 主页固定卡：只有存在功能页时才需要搬，root 态保持原分区不变。 */
        fun pinnedHomeCards(): List<String> = if (hasFeature) PINNED_HOME_CARDS else emptyList()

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
        appendLine("自动分配：HOME_SLOTS=$HOME_SLOTS 留在主页，其余归 FEATURE；无 FEATURE 时首页拿全部")
        appendLine("主页固定卡：PINNED_HOME_CARDS=$PINNED_HOME_CARDS（从 status / extras 摘出，功能不丢）")
        appendLine("-- 接入 --")
        appendLine("  四个导航栏组件 → destinations（标签 / 图标 / 角标 / pageIndex）")
        appendLine("  MainActivity pager → destinationForPage() 决定渲染 FeaturePager 还是 SuperUserPager")
        appendLine("  AuroraMainViewModel → homeSlots / featureSlots 下发给两页")
        if (root != null) appendLine("本机：${forRoot(root).summary}")
    }
}
