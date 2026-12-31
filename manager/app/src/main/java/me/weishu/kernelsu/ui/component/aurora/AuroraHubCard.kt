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
 * 工具中心 · v56 新架构：单一状态源 + 声明式注册表 + 统一分段壳。
 *
 * 以前 root / 非 root 各写一份 header、标签行与 when 映射，且 tab 下标
 * 分别 remember 在分支里：能力切换时状态被销毁、下标还可能指向另一套页面。
 * 现在选择态按「标签名」提到函数顶层持有，页面由 AuroraHubSpec 按能力过滤，
 * 渲染统一交给 AuroraSection，新增入口只需在注册表登记一次。
 */
@Composable
fun AuroraHubCard() {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRootState.refresh(); AuroraRootState.watchAuthorization() }

    // 单一状态源：不在 if 分支里 remember，root 能力变化不会销毁选择态。
    var selectedLabel by remember { mutableStateOf("隐藏") }
    val pages = AuroraHubSpec.forCapabilities(cap.root)

    val context = LocalContext.current
    // secureSettingsGranted 是跨进程查询，不在每次重组里反复跑；能力变化时才重取。
    val adbGranted = remember(cap.shizuku, cap.root) {
        AuroraWirelessAdb.secureSettingsGranted(context)
    }

    val status = when {
        cap.root -> "KSU 驱动工作中 · 全部能力可用"
        cap.shizuku && adbGranted -> "Shizuku / adb 已授权"
        cap.shizuku -> "Shizuku 已授权"
        adbGranted -> "adb 已授权"
        else -> "Shizuku / adb 未授权"
    }
    val statusOk = cap.root || cap.shizuku || adbGranted

    AuroraSection(
        title = if (cap.root) "环境工具" else "工具中心",
        status = if (cap.root) "KSU 驱动工作中 · 单页渲染" else status,
        statusOk = statusOk,
        pages = pages,
        selectedLabel = selectedLabel,
        onSelect = { selectedLabel = it },
    )
}
