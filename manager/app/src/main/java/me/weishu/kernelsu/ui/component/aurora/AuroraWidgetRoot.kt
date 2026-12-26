package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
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
 * v40：探测完成后立刻重绘挂件，避免状态永远停在「正在检测」。
 */
object AuroraWidgetRoot {

    enum class Level { PROBE, NONE, TEMP, KSU }

    @Volatile private var cached: Level = Level.PROBE
    @Volatile private var lastProbe = 0L
    @Volatile private var probing = false
    private val scope = CoroutineScope(Dispatchers.IO)

    /** 渲染取状态：过期就排一次异步探测，本次仍用上一帧，不卡界面。 */
    fun info(context: Context): Level {
        if (android.os.SystemClock.elapsedRealtime() - lastProbe > 10_000L) {
            requestProbe(context.applicationContext)
        }
        return cached
    }

    /** 手动刷新（点挂件刷新按钮）后强制重探。 */
    fun invalidate() { lastProbe = 0L }

    /** 采样帧里已带 rootLevel（5s 缓存）时直接采纳，避免后台广播再起一次 su。 */
    fun adopt(level: Level) {
        if (cached != level || cached == Level.PROBE) cached = level
        lastProbe = android.os.SystemClock.elapsedRealtime()
    }

    private fun requestProbe(app: Context) {
        if (probing) return
        probing = true
        // 首次先做一次极轻量的 JNI 检查，让首帧就能给出 KSU 工作中，而不是「正在检测」
        if (cached == Level.PROBE) {
            val quick = runCatching { Natives.isFullFeatured() }.getOrDefault(false)
            if (quick) cached = Level.KSU
        }
        scope.launch {
            try {
                val kernel = runCatching { Natives.isFullFeatured() }.getOrDefault(false)
                val su = if (kernel) false else runCatching {
                    val out = getRootShell().newJob().add("id -u")
                        .to(ArrayList<String>(), null).exec().out
                    out.firstOrNull()?.trim() == "0"
                }.getOrDefault(false)
                cached = when {
                    kernel -> Level.KSU
                    su -> Level.TEMP
                    else -> Level.NONE
                }
            } catch (_: Exception) {
                cached = Level.NONE
            } finally {
                lastProbe = android.os.SystemClock.elapsedRealtime()
                probing = false
                // 用最近一帧快照重绘，不重新采样、不阻塞
                runCatching { AuroraWidgetProvider.renderLatest(app) }
            }
        }
    }
}
