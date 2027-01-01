package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import me.weishu.kernelsu.ksuApp

/**
 * v66 分区展示架构：把「首页要滑很久」从根上收掉。
 *
 * v65 已把每分区拆成独立 LazyColumn item，但 5~6 个分区全部展开，
 * 分区内 5~10 张卡照旧全量组合 —— 长截图约 20 屏，滑到底才看见资源/签名等功能。
 * 本层给真实执行契约：默认只展开前 N 个分区，其余收起为一行标题，
 * 点标题即展开；展开集合持久化，功能一张不删。
 *
 * 收起 = 该 Deck 不组合内部卡片，直接省掉组合、测量、绘制与后续采样触发，
 * 同时是性能与耗电优化。
 */
object AuroraDeckArch {

    private const val PREFS = "settings"
    private const val KEY = "aurora_deck_expanded_v66"

    /** 默认展开的分区数（编号最小的几个，通常是实时硬件 + 环境工具）。 */
    const val DEFAULT_OPEN = 2

    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    /** 读取展开集合；首次进入按 slots 前 DEFAULT_OPEN 个给默认值。 */
    fun expanded(slots: List<String>): Set<String> {
        val raw = prefs.getString(KEY, null)
        if (raw == null) return slots.take(DEFAULT_OPEN).toSet()
        val known = raw.split(',').filter { it.isNotBlank() }.toSet()
        // 蓝图变化（root 能力切换）后只保留仍存在的 slot，不残留脏数据
        return known.intersect(slots.toSet())
    }

    fun save(slots: Set<String>) {
        prefs.edit().putString(KEY, slots.sorted().joinToString(",")).apply()
    }

    fun toggle(current: Set<String>, slot: String): Set<String> =
        if (slot in current) current - slot else current + slot

    fun all(slots: List<String>): Set<String> = slots.toSet()
    fun none(): Set<String> = emptySet()

    /** 分区快速跳转用的短标签，页头可一键定位。 */
    fun indexLine(sections: List<AuroraCoreV2.Section>, open: Set<String>): String =
        sections.joinToString("  ") { (if (it.slot in open) "●" else "○") + it.id }

    fun stateLine(): String =
        "分区折叠 默认展开前 $DEFAULT_OPEN 个 · 收起时不组合卡片 · 状态持久化"

    fun report(slots: List<String>): String = buildString {
        val open = expanded(slots)
        appendLine("===== 分区展示架构（v66 · 折叠契约）=====")
        appendLine("默认展开前 $DEFAULT_OPEN 个分区，其余收起为一行标题，点击即展开")
        appendLine("收起时 Deck 不组合内部卡片：减少组合 / 测量 / 绘制 / 采样触发")
        appendLine("展开集合持久化于 $KEY；root 能力切换后按蓝图 slot 过滤")
        appendLine("分区状态：${slots.joinToString("  ") { (if (it in open) "●" else "○") + it }}")
        appendLine("当前展开：${open.ifEmpty { "无" }} / 共 ${slots.size} 个分区")
        appendLine("说明：功能卡一张不删，只改变展示密度；真机滚动距离仍需用户确认")
    }
}
