package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 工具中心 · v60：按 root / 无 root 解析两套 UI 架构与视觉风格，
 * 状态行附带性能调度档位；能力判定与启动引导仍由 AuroraRuntime 承担。
 *
 * v56 已把 root / 非 root 两套重复实现收敛为声明式注册表 + 统一壳；
 * v57 进一步把状态文案、写门控、单次启动引导从 Composable 里移走。
 */
@Composable
fun AuroraHubCard() {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRuntime.Lifecycle.bootstrap() }

    val context = LocalContext.current
    // secureSettingsGranted 是跨进程查询，能力变化时才重取，不随重组反复跑。
    val adbGranted = remember(cap.shizuku, cap.root) {
        AuroraWirelessAdb.secureSettingsGranted(context)
    }
    val capability = AuroraRuntime.Capability(cap.root, cap.shizuku, adbGranted)
    val arch = AuroraUiScheme.architecture(capability.root)
    val style = AuroraUiScheme.forCapability(capability.root)
    val plan = AuroraRuntime.Scheduling.plan(capability)
    val pages = AuroraHubSpec.forCapabilities(capability.root)

    // 单一状态源：不在 if 分支里 remember，root 能力变化不会销毁选择态。
    // v60 修：默认页由双 UI 架构决定，无 root 时不再先写「隐藏」再回退重解析。
    // v61 修：remember 无 key 时，root 能力 false→true 后 arch.defaultPage 变了，
    // 选择态仍停在旧页（调试），新 UI 架构的默认页永远不生效。按能力键重置。
    var selectedLabel by remember(capability.root) { mutableStateOf(arch.defaultPage) }

    AuroraSection(
        title = arch.title,
        status = "${AuroraRuntime.Gate.statusText(capability)} · ${plan.tier.label}",
        statusOk = AuroraRuntime.Gate.statusOk(capability),
        pages = pages,
        selectedLabel = selectedLabel,
        onSelect = { selectedLabel = it },
        style = style,
    )
}
