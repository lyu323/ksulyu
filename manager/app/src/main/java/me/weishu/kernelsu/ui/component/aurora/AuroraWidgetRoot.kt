package me.weishu.kernelsu.ui.component.aurora

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ui.util.getRootShell

/**
 * 桌面挂件专用 root 状态：区分「无 root / 临时 root / KSU 驱动工作中」。
 *
 * 只读探测：Natives.isFullFeatured() 与一次 `id -u`。
 * 结果缓存 10 秒，过期时在 IO 线程异步刷新并先返回上一帧，
 * 绝不在挂件渲染路径上做阻塞 shell 调用。
 */
object AuroraWidgetRoot {

    data class Info(val label: String, val color: Int)

    private val NONE = Info("未获得 root · 仅只读监测", 0xFFFFB454.toInt())
    private val TEMP = Info("临时 root（无 KSU 驱动）· 重启可能失效", 0xFFFFD08A.toInt())
    private val KSU = Info("KSU 驱动工作中 · root 已就绪", 0xFF7FF0C6.toInt())
    private val PROBE = Info("正在检测 root 状态…", 0xFFA9C6D2.toInt())

    @Volatile private var cached: Info = PROBE
    @Volatile private var lastProbe = 0L
    @Volatile private var probing = false
    private val scope = CoroutineScope(Dispatchers.IO)

    /** 渲染取状态：过期就排一次异步探测，本次仍用上一帧，不卡界面。 */
    fun info(): Info {
        if (android.os.SystemClock.elapsedRealtime() - lastProbe > 10_000L) requestProbe()
        return cached
    }

    /** 手动刷新（点挂件刷新按钮）后强制重探。 */
    fun invalidate() { lastProbe = 0L }

    private fun requestProbe() {
        if (probing) return
        probing = true
        scope.launch {
            try {
                val kernel = runCatching { Natives.isFullFeatured() }.getOrDefault(false)
                val su = if (kernel) false else runCatching {
                    val out = getRootShell().newJob().add("id -u")
                        .to(ArrayList<String>(), null).exec().out
                    out.firstOrNull()?.trim() == "0"
                }.getOrDefault(false)
                cached = when {
                    kernel -> KSU
                    su -> TEMP
                    else -> NONE
                }
            } catch (_: Exception) {
                cached = NONE
            } finally {
                lastProbe = android.os.SystemClock.elapsedRealtime()
                probing = false
            }
        }
    }
}
