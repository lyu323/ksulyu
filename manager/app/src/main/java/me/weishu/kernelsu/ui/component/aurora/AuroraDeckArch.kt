package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import me.weishu.kernelsu.ksuApp

/**
 * v67 修正：v66 默认只展开前 2 个分区、把其余功能全收起来，用户明确不要这样。
 * 现在全部功能卡默认展开、不显示折叠控件，功能可见性回到 v65 但保留懒装配。
 * 「首页要滑很久」不靠隐藏功能解决，而靠密度与排版，不再动可见性。
 */
object AuroraDeckArch {

    private const val PREFS = "settings"
    /** v66 曾把展开集合写进这个 key；v67 起不再读取，避免旧数据把功能继续收起来。 */
    @Deprecated("v67 不再折叠分区")
    private const val KEY = "aurora_deck_expanded_v66"

    const val DEFAULT_OPEN_ALL = true

    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    /** 全部展开，并顺手清掉 v66 残留的折叠偏好。 */
    fun expanded(slots: List<String>): Set<String> {
        if (prefs.contains(KEY)) prefs.edit().remove(KEY).apply()
        return slots.toSet()
    }

    fun toggle(current: Set<String>, slot: String): Set<String> =
        if (slot in current) current - slot else current + slot

    fun all(slots: List<String>): Set<String> = slots.toSet()
    fun none(): Set<String> = emptySet()

    /** 分区快速跳转用的短标签，页头可一键定位。 */
    fun indexLine(sections: List<AuroraCoreV2.Section>, open: Set<String>): String =
        sections.joinToString("  ") { (if (it.slot in open) "●" else "○") + it.id }

    fun stateLine(): String =
        "分区 全部默认展开 · 不显示折叠控件 · 保留每分区独立懒装配"

    fun report(slots: List<String>): String = buildString {
        val open = expanded(slots)
        appendLine("===== 分区展示（v67 · 全部展开）=====")
        appendLine("v66 的默认折叠已撤销：不隐藏任何功能卡、不显示折叠控件")
        appendLine("保留 v65 的每分区独立 LazyColumn item（懒装配，不一次性组合全页）")
        appendLine("当前展开：${open.ifEmpty { "无" }} / 共 ${slots.size} 个分区")
    }
}
