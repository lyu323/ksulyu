package me.weishu.kernelsu.ui.mvc

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import me.weishu.kernelsu.ui.component.aurora.AuroraBackgroundPrefs

/**
 * MVC · Model：数据状态与业务规则的唯一载体。
 *
 * 纯 Kotlin + StateFlow，不引用任何 Compose UI、Activity、View 或 Controller；
 * 状态变化通过观察者模式（StateFlow）通知出去，便于独立复用与测试。
 * 这里把 SharedPreferences 门面当作 DAO 层，Model 只做「是什么 / 能做什么」。
 */
data class AuroraMvcState(
    val styleIndex: Int = 0,
    val accentIndex: Int = 0,
    val detailExpanded: Boolean = false,
    /** 每次模型变更递增，供 View 侧稳定重组。 */
    val revision: Long = 0L,
)

class AuroraMvcModel {

    private val _state = MutableStateFlow(snapshot())
    val state: StateFlow<AuroraMvcState> = _state.asStateFlow()

    /** 从持久化层读取当前外观数据。 */
    private fun snapshot(): AuroraMvcState = AuroraMvcState(
        styleIndex = AuroraBackgroundPrefs.style,
        accentIndex = AuroraBackgroundPrefs.accent,
    )

    private fun publish() {
        _state.update { old ->
            snapshot().copy(
                detailExpanded = old.detailExpanded,
                revision = old.revision + 1,
            )
        }
    }

    /** 重新读取持久化层并通知观察者。 */
    fun refresh() = publish()

    /** 业务规则：样式索引边界校验 → 持久化 → 通知。 */
    fun selectStyle(index: Int): Boolean {
        if (index !in 0..AuroraBackgroundPrefs.STYLE_SILVER) return false
        AuroraBackgroundPrefs.style = index
        publish()
        return true
    }

    /** 业务规则：强调色只有 4 档。 */
    fun selectAccent(index: Int): Boolean {
        if (index !in 0..3) return false
        AuroraBackgroundPrefs.accent = index
        publish()
        return true
    }

    /** 纯 UI 状态也归 Model 管，View 不自持业务状态。 */
    fun toggleDetail() {
        _state.update { it.copy(detailExpanded = !it.detailExpanded, revision = it.revision + 1) }
    }
}
