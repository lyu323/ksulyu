package me.weishu.kernelsu.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.component.aurora.AuroraBootArch
import me.weishu.kernelsu.ui.component.aurora.AuroraCoreV2
import me.weishu.kernelsu.ui.component.aurora.AuroraDeckArch
import me.weishu.kernelsu.ui.component.aurora.AuroraNavArch
import me.weishu.kernelsu.ui.component.aurora.AuroraPowerArch
import me.weishu.kernelsu.ui.component.aurora.AuroraRootState
import me.weishu.kernelsu.ui.component.aurora.AuroraRuntime
import me.weishu.kernelsu.ui.component.aurora.AuroraWallpaperArch

/**
 * v68 MVVM：主页 / 功能页共用的架构状态源。
 *
 * Model：AuroraCoreV2（五阶段管线）、AuroraNavArch（目的地与分区分配）、
 *        AuroraPowerArch / AuroraWallpaperArch / AuroraDeckArch / AuroraBootArch。
 * ViewModel：本类，把能力信号、主题参数收敛成一份不可变 UiState，
 *            分区归属计算与诊断报告全部在 IO 线程完成。
 * View：HomePagerMiuix / FeaturePager 只 collect uiState 并调用方法，
 *       不再在 Composable 内 assemble 蓝图、读偏好或算分区归属。
 */
class AuroraMainViewModel : ViewModel() {

    data class UiState(
        val policy: AuroraNavArch.Policy,
        val blueprint: AuroraCoreV2.Blueprint,
        /** 自动分配结果：哪些分区属于主页、哪些属于功能页。 */
        val homeSlots: List<String>,
        val featureSlots: List<String>,
        /** 由导航策略自动分配、固定挂到主页的卡片。 */
        val pinnedCards: List<String>,
        /** 「功能」页索引点击后请求主页滚到的分区 slot，消费完置空。 */
        val targetSlot: String? = null,
        val diagnostics: String = "",
        val wallpaperState: String = "",
        val powerState: String = "",
        val bootState: String = "",
        val deckState: String = "",
    )

    private fun buildState(dark: Boolean, compact: Boolean, adbSecure: Boolean): UiState {
        val cap = AuroraRootState.state.value
        val blueprint = AuroraCoreV2.assemble(
            AuroraCoreV2.sense(cap, adbSecure), dark, compact = compact,
        )
        val slots = blueprint.sections.map { it.slot }
        // 清掉 v66 写进 settings 的旧折叠偏好，避免覆盖安装后功能继续被收起
        AuroraDeckArch.expanded(slots)
        return UiState(
            policy = blueprint.nav,
            blueprint = blueprint,
            homeSlots = blueprint.nav.homeSlots(slots),
            featureSlots = blueprint.nav.featureSlots(slots),
            pinnedCards = blueprint.nav.pinnedHomeCards(),
            wallpaperState = AuroraWallpaperArch.stateLine(dark),
            powerState = AuroraPowerArch.stateLine(),
            bootState = AuroraBootArch.stateLine(),
            deckState = AuroraDeckArch.stateLine(),
        )
    }

    private val _uiState = MutableStateFlow(buildState(dark = true, compact = false, adbSecure = false))
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    /** 最近一次 View 提交的参数，能力变化时用它重算，不需要 UI 再调一次。 */
    private var lastParams: Triple<Boolean, Boolean, Boolean> = Triple(true, false, false)

    init {
        viewModelScope.launch {
            AuroraRootState.state.collect {
                val (dark, compact, adb) = lastParams
                val next = withContext(Dispatchers.IO) { buildState(dark, compact, adb) }
                _uiState.update { cur -> next.copy(diagnostics = cur.diagnostics, targetSlot = cur.targetSlot) }
            }
        }
    }

    /** View 只提交参数，状态计算与报告生成都在 ViewModel / IO 线程。 */
    fun refresh(dark: Boolean, compact: Boolean, adbSecure: Boolean) {
        lastParams = Triple(dark, compact, adbSecure)
        viewModelScope.launch {
            val next = withContext(Dispatchers.IO) { buildState(dark, compact, adbSecure) }
            _uiState.update { current -> next.copy(diagnostics = current.diagnostics, targetSlot = current.targetSlot) }
        }
    }

    /** 一次性的完整架构诊断：不在 UI 线程拼大段文本。 */
    fun buildDiagnostics() {
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                val c = AuroraRootState.state.value
                val runtimeCap = AuroraRuntime.Capability(c.root, c.shizuku, false)
                buildString {
                    append(AuroraRuntime.Diagnostics.systemReport(runtimeCap))
                    appendLine()
                    append(AuroraCoreV2.report(_uiState.value.blueprint))
                    appendLine()
                    append(AuroraNavArch.report(c.root))
                    appendLine()
                    append(AuroraBootArch.report())
                }
            }
            _uiState.update { it.copy(diagnostics = text) }
        }
    }

    fun consumeDiagnostics() {
        _uiState.update { it.copy(diagnostics = "") }
    }

    /** 功能区索引 → 主页定位（MVVM 状态驱动，不直接操作 LazyListState）。 */
    fun requestSlot(slot: String) {
        _uiState.update { it.copy(targetSlot = slot) }
    }

    fun consumeSlot() {
        _uiState.update { it.copy(targetSlot = null) }
    }
}
