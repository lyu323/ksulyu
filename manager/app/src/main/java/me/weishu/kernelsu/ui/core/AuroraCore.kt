package me.weishu.kernelsu.ui.core

import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Aurora 新架构引擎门面（Rust core / JNI）。
 *
 * 引擎是编译进 libkernelsu.so 的 Rust staticlib，不新增 so、不增加
 * System.loadLibrary 冷启动开销。所有 extern 方法都是一次调用返回完整结果：
 * 硬件快照一次扫完 sysfs，动画相位只读单调时钟，启动打点只写固定数组。
 *
 * 旧路径：Kotlin 多个 ViewModel 各自起 su / 多次 JNI / 多次 StateFlow → 主线程抖动。
 * 新路径：AuroraCore.snapshot() 在 IO 线程一次完成 → 一帧推送 → draw 阶段取相位。
 */
object AuroraCore {

    init {
        // Natives 已加载 libkernelsu.so；同库重复 loadLibrary 为 no-op，
        // 这里再声明一次保证独立入口（如桌面挂件进程）也能解析到 native 方法。
        System.loadLibrary("kernelsu")
    }

    @JvmStatic external fun nativeSnapshot(): String?
    @JvmStatic external fun nativeSnapshotCached(minIntervalMs: Long): String?
    @JvmStatic external fun nativeClockNanos(): Long
    @JvmStatic external fun nativeMark(phase: Int): Long
    @JvmStatic external fun nativeReadMark(phase: Int): Long
    @JvmStatic external fun nativeCoreVersion(): Int

    /** 0 = Rust 静态库未链入（降级路径），1 = 新引擎生效。 */
    val engineVersion: Int
        get() = try {
            nativeCoreVersion()
        } catch (_: UnsatisfiedLinkError) {
            0
        }

    /** 一次 JNI 完成全部 sysfs 读取；必须在 IO 线程调用。 */
    fun rawSnapshot(): String? = try {
        nativeSnapshot()
    } catch (_: UnsatisfiedLinkError) {
        null
    }

    /**
     * 带引擎侧最小间隔缓存的快照：首页 1s 循环、桌面挂件、看门狗、通知动作
     * 在同一秒内复用一帧，不重复扫 sysfs、不重复分配 JVM 字符串。
     * minIntervalMs = 0 表示「立即重新采样」强制重算。必须在 IO 线程调用。
     */
    fun snapshotCached(minIntervalMs: Long = 700L): AuroraSnapshot = try {
        AuroraSnapshot.parse(nativeSnapshotCached(minIntervalMs))
    } catch (_: UnsatisfiedLinkError) {
        AuroraSnapshot.EMPTY
    }

    suspend fun snapshot(): AuroraSnapshot = withContext(Dispatchers.IO) {
        snapshotCached()
    }
}

/** 单帧不可变快照：所有数值都是只读直读结果，读不到为 null，绝不臆造。 */
@Immutable
data class AuroraSnapshot(
    val cpuMhz: Long?,
    val cpuTempC: Double?,
    val gpuMhz: Long?,
    val gpuTempC: Double?,
    val skinTempC: Double?,
    val battTempC: Double?,
    val powerW: Double?,
    val memAvailKb: Long?,
    val load1: Double?,
    val thermalZones: Int,
    val channel: String,
    val sampleNanos: Long,
    val coreFreqsMhz: List<Long> = emptyList(),
    val gpuNode: String = "",
) {
    companion object {
        fun parse(raw: String?): AuroraSnapshot {
            if (raw.isNullOrEmpty()) return EMPTY
            val m = HashMap<String, String>(16)
            for (part in raw.split(';')) {
                val i = part.indexOf('=')
                if (i > 0) m[part.substring(0, i)] = part.substring(i + 1)
            }
            fun d(k: String) = m[k]?.toDoubleOrNull()
            fun l(k: String) = m[k]?.toLongOrNull()
            return AuroraSnapshot(
                cpuMhz = l("cpu_mhz"),
                cpuTempC = d("cpu_temp"),
                gpuMhz = l("gpu_mhz"),
                gpuTempC = d("gpu_temp"),
                skinTempC = d("skin_temp"),
                battTempC = d("batt_temp"),
                powerW = d("power_w"),
                memAvailKb = l("mem_kb"),
                load1 = d("load"),
                thermalZones = l("zones")?.toInt() ?: 0,
                channel = m["chan"] ?: "none",
                sampleNanos = l("elapsed_ns") ?: 0L,
                coreFreqsMhz = m["cores"]?.split(',')?.mapNotNull { it.toLongOrNull() } ?: emptyList(),
                gpuNode = m["gpu_node"] ?: "",
            )
        }

        val EMPTY = AuroraSnapshot(null, null, null, null, null, null, null, null, null, 0, "none", 0L)
    }
}
