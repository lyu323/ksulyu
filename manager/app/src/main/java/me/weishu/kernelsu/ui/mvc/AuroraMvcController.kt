package me.weishu.kernelsu.ui.mvc

import kotlinx.coroutines.flow.StateFlow

/** View 上报的所有用户动作，Controller 之外不解析。 */
sealed interface AuroraMvcAction {
    data object ToggleDetail : AuroraMvcAction
    data class SelectStyle(val index: Int) : AuroraMvcAction
    data class SelectAccent(val index: Int) : AuroraMvcAction
    data object Refresh : AuroraMvcAction
}

/** 处理结果：Controller 据此决定让 View 展示什么，不直接操纵 UI。 */
data class AuroraMvcResult(val handled: Boolean, val reason: String = "")

/**
 * MVC · Controller：接收 View 的动作 → 解析 → 调用 Model 更新数据 → 把 Model 状态
 * 以只读 StateFlow 交给 View 渲染。它不含界面绘制，也不含业务规则本身（规则在 Model）。
 */
class AuroraMvcController(
    private val model: AuroraMvcModel = AuroraMvcModel(),
) {
    /** View 从这里读模型数据，不直接改 Model。 */
    val state: StateFlow<AuroraMvcState> get() = model.state

    fun dispatch(action: AuroraMvcAction): AuroraMvcResult = when (action) {
        is AuroraMvcAction.ToggleDetail -> {
            model.toggleDetail()
            AuroraMvcResult(true)
        }
        is AuroraMvcAction.SelectStyle -> {
            val ok = model.selectStyle(action.index)
            AuroraMvcResult(ok, if (ok) "" else "样式索引越界")
        }
        is AuroraMvcAction.SelectAccent -> {
            val ok = model.selectAccent(action.index)
            AuroraMvcResult(ok, if (ok) "" else "强调色索引越界")
        }
        is AuroraMvcAction.Refresh -> {
            model.refresh()
            AuroraMvcResult(true)
        }
    }

    /** 架构自检文本，供设计页 / 诊断报告使用。 */
    fun report(): String = buildString {
        appendLine("===== MVC 架构（表现层模式）=====")
        appendLine("Model：AuroraMvcModel（状态 + 业务规则 + 持久化，StateFlow 观察者通知）")
        appendLine("View：Compose 页面（只读 state，动作转发 Controller，不写业务规则）")
        appendLine("Controller：AuroraMvcController（解析 Action → 调 Model → 交还 state）")
        appendLine("说明：MVC ≠ 经典三层架构；Model 内部以 AuroraBackgroundPrefs 为 DAO 门面")
        appendLine("当前模型：style=${state.value.styleIndex} · accent=${state.value.accentIndex} · revision=${state.value.revision}")
    }
}
