package me.weishu.kernelsu.ui.component.aurora

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.abs

/** 一次采样得到的硬件实时状态；读不到的项为 null，UI 显示「—」。 */
data class HardwareSnapshot(
    val cpuFreqMhz: Float? = null,
    val cpuTempC: Float? = null,
    val gpuFreqMhz: Float? = null,
    val gpuTempC: Float? = null,
    val batteryTempC: Float? = null,
    val batteryPowerW: Float? = null,
    val deviceTempC: Float? = null,
    val updatedAt: Long = 0L,
) {
    fun label(key: Int): String = when (key) {
        0 -> fmtFreq(cpuFreqMhz)
        1 -> fmtTemp(cpuTempC)
        2 -> fmtFreq(gpuFreqMhz)
        3 -> fmtTemp(gpuTempC)
        4 -> fmtTemp(batteryTempC)
        5 -> fmtPower(batteryPowerW)
        6 -> fmtTemp(deviceTempC)
        else -> if (updatedAt > 0L) "LIVE" else "—"
    }
}

fun fmtFreq(v: Float?): String {
    if (v == null || v <= 0f) return "—"
    return if (v >= 1000f) String.format(Locale.US, "%.2f GHz", v / 1000f)
    else String.format(Locale.US, "%.0f MHz", v)
}
fun fmtTemp(v: Float?): String = if (v == null || v <= 0f) "—" else String.format(Locale.US, "%.1f°C", v)
fun fmtPower(v: Float?): String = if (v == null || v < 0f) "—" else String.format(Locale.US, "%.2f W", v)

/**
 * 只读 sysfs 的硬件监控：2 秒一次、全程 Dispatchers.IO、单例采样。
 * 采用引用计数，只有首页（唯一展示卡片的地方）在组合中才采样，
 * 切到别的 pager 页或退到后台立刻停，不占用主线程、不每帧重组整页。
 */
object AuroraDeviceMonitor {
    private const val INTERVAL = 2000L
    private val _snapshot = MutableStateFlow(HardwareSnapshot())
    val snapshot: StateFlow<HardwareSnapshot> = _snapshot.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var observers = 0

    @Synchronized
    fun acquire() {
        observers++
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                val s = readSnapshot()
                _snapshot.value = s
                delay(INTERVAL)
            }
        }
    }

    @Synchronized
    fun release() {
        observers = (observers - 1).coerceAtLeast(0)
        if (observers == 0) {
            job?.cancel()
            job = null
        }
    }

    private fun readFirst(path: String): String? = try {
        File(path).takeIf { it.isFile }?.bufferedReader()?.use { it.readLine()?.trim() }
    } catch (_: Exception) { null }

    private fun num(path: String): Float? = readFirst(path)?.toFloatOrNull()

    /** thermal temp 多为毫度(38000)，battery temp 多为 0.1°C(380)，少数直接是度。 */
    private fun tempC(raw: Float?): Float? {
        val v = raw ?: return null
        if (v <= 0f || v > 200000f) return null
        return when {
            v > 1000f -> v / 1000f
            v > 100f -> v / 10f
            else -> v
        }
    }

    private val thermalZones: List<Pair<String, String>> by lazy {
        val out = mutableListOf<Pair<String, String>>()
        runCatching {
            File("/sys/class/thermal").listFiles()
                ?.filter { it.name.startsWith("thermal_zone") }
                ?.sortedBy { it.name }
                ?.forEach { z ->
                    val type = readFirst(File(z, "type").path)?.lowercase(Locale.US) ?: ""
                    out += type to File(z, "temp").path
                }
        }
        out
    }

    private fun zoneTemp(predicate: (String) -> Boolean): Float? {
        var best: Float? = null
        for ((type, path) in thermalZones) {
            if (!predicate(type)) continue
            val v = tempC(num(path)) ?: continue
            if (best == null || v > best) best = v
        }
        return best
    }

    private fun cpuFreq(): Float? {
        var best: Float? = null
        for (i in 0 until 8) {
            val v = num("/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq") ?: continue
            if (v <= 0f) continue
            val mhz = if (v > 100000f) v / 1000f else v   // kHz -> MHz
            if (best == null || mhz > best) best = mhz
        }
        if (best == null) {
            val v = num("/sys/devices/system/cpu/cpufreq/policy0/scaling_cur_freq")
            if (v != null && v > 0f) best = if (v > 100000f) v / 1000f else v
        }
        return best
    }

    private fun gpuFreq(): Float? {
        val paths = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/class/devfreq/gpufreq/cur_freq",
            "/sys/class/devfreq/mali/cur_freq",
            "/sys/class/devfreq/gpu/cur_freq",
        )
        for (p in paths) {
            val v = num(p) ?: continue
            if (v <= 0f) continue
            return when {
                v > 1_000_000f -> v / 1_000_000f   // Hz -> MHz
                v > 10_000f -> v / 1000f           // kHz -> MHz
                else -> v                          // 已是 MHz
            }
        }
        return null
    }

    private fun readSnapshot(): HardwareSnapshot {
        val cpuTypes = listOf("cpu", "tsens", "mtktscpu", "soc_therm", "ap", "big", "little")
        val cpuTemp = zoneTemp { t -> cpuTypes.any { t.contains(it) } }
            ?: zoneTemp { t -> t.contains("soc") }
        val gpuTemp = zoneTemp { it.contains("gpu") }
        val batteryTemp = tempC(num("/sys/class/power_supply/battery/temp"))
            ?: zoneTemp { it.contains("battery") || it.contains("batt") }
        // 整机温度：优先皮肤/外壳/主板传感器，否则取全部 zone 的有效最大值
        val skinTemp = zoneTemp { t ->
            listOf("skin", "shell", "board", "case", "chg", "usb", "pa_therm").any { t.contains(it) }
        }
        var allMax: Float? = null
        for ((_, path) in thermalZones) {
            val v = tempC(num(path)) ?: continue
            if (allMax == null || v > allMax) allMax = v
        }
        val deviceTemp = skinTemp ?: allMax ?: batteryTemp

        val ua = num("/sys/class/power_supply/battery/current_now")
        val uv = num("/sys/class/power_supply/battery/voltage_now")
        val powerW = if (ua != null && uv != null && uv > 0f) {
            // 部分厂商 current_now 用 mA 而不是 µA
            val microA = if (abs(ua) < 100f) ua * 1000f else ua
            abs(microA * uv / 1_000_000_000_000f)
        } else {
            val pw = num("/sys/class/power_supply/battery/power_now")
            if (pw != null) abs(pw / 1_000_000f) else null
        }
        return HardwareSnapshot(
            cpuFreqMhz = cpuFreq(),
            cpuTempC = cpuTemp,
            gpuFreqMhz = gpuFreq(),
            gpuTempC = gpuTemp,
            batteryTempC = batteryTemp,
            batteryPowerW = powerW,
            deviceTempC = deviceTemp,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
