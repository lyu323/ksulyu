package me.weishu.kernelsu.ui.component.aurora

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ui.util.getRootShell

/**
 * 设备能力状态：只在 IO 线程探测一次并缓存，UI 用 StateFlow 观察，不阻塞主线程。
 * 用于按设备状态决定工具中心显示哪些卡片：
 *  - 有 root（KSU 内核或 su 可用）→ 隐藏 Shizuku 与内置无线调试
 *  - 无 root 且 Shizuku 已授权 → 隐藏内置无线调试
 *  - 无 root 且无 Shizuku → 两者都显示（引导用户完成授权 / 配对）
 */
object AuroraRootState {
    data class Capability(
        val root: Boolean = false,
        val kernelRoot: Boolean = false,
        val suRoot: Boolean = false,
        val shizuku: Boolean = false,
        val probed: Boolean = false,
    )

    private val _state = MutableStateFlow(Capability())
    val state: StateFlow<Capability> = _state.asStateFlow()
    private val scope = CoroutineScope(Dispatchers.IO)

    fun refresh() {
        scope.launch {
            val kernel = runCatching { Natives.isFullFeatured() }.getOrDefault(false)
            val su = runCatching {
                val out = getRootShell().newJob().add("id -u")
                    .to(ArrayList<String>(), null).exec().out
                out.firstOrNull()?.trim() == "0"
            }.getOrDefault(false)
            val shizuku = AuroraShizuku.permissionGranted()
            _state.value = Capability(
                root = kernel || su,
                kernelRoot = kernel,
                suRoot = su,
                shizuku = shizuku,
                probed = true,
            )
        }
    }

    /** 授权弹窗是异步的，4 秒内每 500ms 重探一次，之后停止，不留静态监听器。 */
    fun watchAuthorization() {
        scope.launch {
            for (i in 0 until 8) {
                refresh()
                delay(500L)
            }
        }
    }
}
