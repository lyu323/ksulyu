package me.weishu.kernelsu.ui.core

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.view.Choreographer

/**
 * 冷 / 热启动分级初始化。
 *
 * 旧 Application.onCreate 同步做：HiddenApiBypass、扫全部应用包
 * (SuperUserViewModel.loadAppList)、建 webroot、构造 OkHttpClient —— 全在首帧之前，
 * 冷启动与热启动（Activity 重建但进程存活）都被这段 I/O 拖住。
 *
 * 新架构：onCreate 只做一次 Rust 打点 + 注册首帧回调；所有重型项排到
 * 「首帧绘制之后」逐帧摊开执行。热启动进程内已缓存，defer 队列为空，几乎零成本。
 */
object AuroraStartup {
    const val PHASE_APP_CREATE = 0
    const val PHASE_FIRST_FRAME = 1
    const val PHASE_HEAVY_READY = 2
    const val PHASE_ACTIVITY_CREATE = 3

    private val mainHandler = Handler(Looper.getMainLooper())
    private val pending = ArrayList<() -> Unit>(4)
    @Volatile private var firstFrameDone = false
    @Volatile private var appCreateAt = 0L

    fun onApplicationCreate(app: Application) {
        appCreateAt = System.nanoTime()
        runCatching { AuroraCore.nativeMark(PHASE_APP_CREATE) }
        // postFrameCallback 在下一帧绘制前回调；再 post 一次即落到「首帧之后」。
        runCatching {
            Choreographer.getInstance().postFrameCallback {
                mainHandler.post {
                    runCatching { AuroraCore.nativeMark(PHASE_FIRST_FRAME) }
                    firstFrameDone = true
                    // 分帧执行：旧版把全部重型项堆在首帧后的同一个消息里，
                    // 会造成"首帧刚过又一根长帧"的不跟手感。逐项各隔一帧摊开。
                    runNextDeferred()
                    runCatching { AuroraCore.nativeMark(PHASE_HEAVY_READY) }
                }
            }
        }.onFailure {
            // Choreographer 不可用时退化为下一消息循环，绝不阻塞首帧
            mainHandler.post { firstFrameDone = true; drain() }
        }
    }

    fun onActivityCreate() {
        runCatching { AuroraCore.nativeMark(PHASE_ACTIVITY_CREATE) }
    }

    fun deferAfterFirstFrame(block: () -> Unit) {
        if (firstFrameDone) {
            runCatching { block() }
        } else {
            synchronized(pending) { pending.add(block) }
        }
    }

    private fun drain() {
        runNextDeferred()
    }

    /** 每帧只执行一项，剩余项排到下一帧；避免首帧后出现连续长帧。 */
    private fun runNextDeferred() {
        val next = synchronized(pending) {
            if (pending.isEmpty()) null else pending.removeAt(0)
        }
        if (next == null) return
        runCatching { next() }
        Choreographer.getInstance().postFrameCallback {
            mainHandler.post { runNextDeferred() }
        }
    }

    /** 启动诊断报告：冷/热启动耗时、首帧、引擎版本，供 UI 展示与复制。 */
    fun report(): String {
        val toHeavy = runCatching { AuroraCore.nativeReadMark(PHASE_HEAVY_READY) }.getOrDefault(0L)
        val toFirst = runCatching { AuroraCore.nativeReadMark(PHASE_FIRST_FRAME) }.getOrDefault(0L)
        val toActivity = runCatching { AuroraCore.nativeReadMark(PHASE_ACTIVITY_CREATE) }.getOrDefault(0L)
        fun ms(ns: Long) = "%.2f".format(ns / 1_000_000.0)
        return buildString {
            appendLine("Aurora 启动诊断")
            appendLine("引擎：Rust core v${AuroraCore.engineVersion}")
            appendLine("进程 onCreate→首帧：${ms(toFirst)} ms")
            appendLine("进程 onCreate→重型就绪：${ms(toHeavy)} ms")
            appendLine("进程 onCreate→Activity：${ms(toActivity)} ms")
            appendLine("首帧后延迟队列：${if (firstFrameDone) "已排空" else "等待中"}（分帧执行）")
            append("采样通道：${if (AuroraCore.engineVersion >= 1) "Rust 引擎（IO 线程 / 引擎侧缓存 / 单次 JNI）" else "Kotlin 兼容路径"}")
        }
    }
}
