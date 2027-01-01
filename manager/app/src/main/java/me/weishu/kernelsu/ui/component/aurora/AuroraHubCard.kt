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
 * 工具中心 · v57：UI 层只取能力快照并交给统一壳，能力判定与启动引导
 * 全部下沉到 AuroraRuntime（七层单一运行时容器）。
 *
 * v56 已把 root / 非 root 两套重复实现收敛为声明式注册表 + 统一壳；
 * v57 进一步把状态文案、写门控、单次启动引导从 Composable 里移走。
 */
@Composable
fun AuroraHubCard() {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRuntime.Lifecycle.bootstrap() }

    // 单一状态源：不在 if 分支里 remember，root 能力变化不会销毁选择态。
    var selectedLabel by remember { mutableStateOf("隐藏") }

    val context = LocalContext.current
    // secureSettingsGranted 是跨进程查询，能力变化时才重取，不随重组反复跑。
    val adbGranted = remember(cap.shizuku, cap.root) {
        AuroraWirelessAdb.secureSettingsGranted(context)
    }
    val capability = AuroraRuntime.Capability(cap.root, cap.shizuku, adbGranted)
    val pages = AuroraHubSpec.forCapabilities(capability.root)

    AuroraSection(
        title = if (capability.root) "环境工具" else "工具中心",
        status = AuroraRuntime.Gate.statusText(capability),
        statusOk = AuroraRuntime.Gate.statusOk(capability),
        pages = pages,
        selectedLabel = selectedLabel,
        onSelect = { selectedLabel = it },
    )
}
