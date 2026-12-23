package me.weishu.kernelsu.ui.component.aurora

import android.app.ActivityManager
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.SystemClock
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
import me.weishu.kernelsu.ksuApp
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
    val memAvailMb: Float? = null,
    val memTotalMb: Float? = null,
    val load1: Float? = null,
    val batteryPct: Float? = null,
    val charging: Boolean = false,
    val uptimeH: Float = 0f,
    val updatedAt: Long = 0L,
) {
    /** 主卡 8 项，顺序与 R.array.aurora_hw_labels 一致。 */
    fun values(): List<String> = listOf(
        fmtFreq(cpuFreqMhz), fmtTemp(cpuTempC), fmtFreq(gpuFreqMhz), fmtTemp(gpuTempC),
        fmtTemp(batteryTempC), fmtPower(batteryPowerW), fmtTemp(deviceTempC),
        if (updatedAt > 0L) "LIVE" else "—",
    )

    /** 展开后的 5 项设备负载，顺序与 R.array.aurora_hw_extra_labels 一致。 */
    fun extras(): List<String> = listOf(
        if (memAvailMb != null && memTotalMb != null && memTotalMb > 0f)
            String.format(Locale.US, "%.0f / %.0f MB", memAvailMb, memTotalMb) else "—",
        if (load1 != null) String.format(Locale.US, "%.2f", load1) else "—",
        if (batteryPct != null) String.format(Locale.US, "%.0f%%", batteryPct) else "—",
        if (batteryPct != null) (if (charging) "⚡" else "—") else "—",
        String.format(Locale.US, "%.1f h", uptimeH),
    )

    /** 复制用纯文本快照。 */
    fun asText(labels: Array<String>, extraLabels: Array<String>): String = buildString {
        append("KSUYU · LIVE HARDWARE\n")
        val v = values()
        labels.forEachIndexed { i, l -> append(l).append(": ").append(v.getOrElse(i) { "—" }).append('\n') }
        append('\n')
        val e = extras()
        extraLabels.forEachIndexed { i, l -> append(l).append(": ").append(e.getOrElse(i) { "—" }).append('\n') }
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
 * 只读 sysfs + 官方 BatteryManager 的硬件监控：1 秒一次、全程 Dispatchers.IO、单例采样。
 * 采用引用计数，只有首页**当前可见**才采样，切到别的 pager 页或退到后台立刻停，
 * 不占用主线程、不每帧重组整页。
 */
object AuroraDeviceMonitor {
    private const val INTERVAL = 1000L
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
                _snapshot.value = readSnapshot()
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

    /** GPU 频率：已知节点 + /sys/class/devfreq 全目录扫描，兼容高通 kgsl 与联发科 GED/Mali。 */
    private fun gpuFreq(): Float? {
        val paths = mutableListOf(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/kernel/ged/hal/current_frequency",
            "/sys/kernel/ged/hal/cur_gpu_freq",
            "/sys/class/devfreq/gpufreq/cur_freq",
            "/sys/class/devfreq/mali/cur_freq",
            "/sys/class/devfreq/gpu/cur_freq",
            "/sys/class/devfreq/mt_gpu/cur_freq",
            "/sys/devices/platform/13000000.mali/cur_freq",
            "/proc/gpufreq/gpufreq_opp_freq",
        )
        runCatching {
            File("/sys/class/devfreq").listFiles()?.forEach { d ->
                if (d.isDirectory) paths += File(d, "cur_freq").path
            }
        }
        runCatching {
            File("/sys/class/kgsl").listFiles()?.forEach { d ->
                if (d.isDirectory) {
                    paths += File(d, "gpuclk").path
                    paths += File(d, "devfreq/cur_freq").path
                }
            }
        }
        for (p in paths) {
            val v = num(p) ?: continue
            if (v <= 0f) continue
            // Hz / kHz / MHz 三种量级自动归一到 MHz
            return when {
                v > 1_000_000f -> v / 1_000_000f
                v > 10_000f -> v / 1000f
                else -> v
            }
        }
        return null
    }

    /** 电池：优先 sysfs，再用官方 BatteryManager 兜底（绕过部分厂商的 SELinux 限制）。 */
    private data class Battery(
        val powerW: Float?, val pct: Float?, val charging: Boolean,
    )

    private fun battery(): Battery {
        val bm = ksuApp.getSystemService(android.content.Context.BATTERY_SERVICE) as? BatteryManager
        // ACTION_BATTERY_CHANGED 是 sticky，registerReceiver(null, ...) 轻量且无需权限
        val intent = runCatching {
            ksuApp.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) 100f * level / scale else null
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val mv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, -1)?.takeIf { it > 0 }?.toFloat()
        val bmMicroA = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            ?.takeIf { it != Int.MIN_VALUE }?.toFloat()

        var powerW: Float? = null
        // 通配扫描 /sys/class/power_supply/*/ 下的电流与电压节点
        runCatching {
            File("/sys/class/power_supply").listFiles()?.forEach { d ->
                if (!d.isDirectory) return@forEach
                val ua = num(File(d, "current_now").path)
                val uv = num(File(d, "voltage_now").path)
                val pw = num(File(d, "power_now").path)
                if (pw != null && pw > 0f) {
                    val w = abs(if (pw > 1_000_000f) pw / 1_000_000f else pw / 1_000f) // µW / mW -> W
                    val cur = powerW
                    if (cur == null || w > cur) powerW = w
                }
                if (ua != null && uv != null && uv > 0f) {
                    val microA = if (abs(ua) < 100f) ua * 1000f else ua
                    val w = abs(microA * (if (uv > 100000f) uv else uv * 1_000_000f) / 1_000_000_000_000f)
                    val cur = powerW
                    if (cur == null || w > cur) powerW = w
                }
            }
        }
        if (powerW == null && bmMicroA != null && mv != null && mv > 0f) {
            powerW = abs(bmMicroA / 1_000_000f * mv / 1000f)  // µA->A, mV->V
        }
        return Battery(powerW, pct, charging)
    }

    private fun readSnapshot(): HardwareSnapshot {
        val cpuTypes = listOf("cpu", "tsens", "mtktscpu", "soc_therm", "ap", "big", "little")
        val cpuTemp = zoneTemp { t -> cpuTypes.any { t.contains(it) } }
            ?: zoneTemp { t -> t.contains("soc") }
        val gpuTemp = zoneTemp { it.contains("gpu") }
        val batteryTemp = tempC(num("/sys/class/power_supply/battery/temp"))
            ?: zoneTemp { it.contains("battery") || it.contains("batt") }
        val skinTemp = zoneTemp { t ->
            listOf("skin", "shell", "board", "case", "chg", "usb", "pa_therm").any { t.contains(it) }
        }
        var allMax: Float? = null
        for ((_, path) in thermalZones) {
            val v = tempC(num(path)) ?: continue
            if (allMax == null || v > allMax) allMax = v
        }
        val deviceTemp = skinTemp ?: allMax ?: batteryTemp

        val batt = battery()
        var memAvail: Float? = null
        var memTotal: Float? = null
        runCatching {
            val am = ksuApp.getSystemService(android.content.Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            memAvail = mi.availMem / 1048576f
            memTotal = mi.totalMem / 1048576f
        }
        val load1 = readFirst("/proc/loadavg")?.split(' ')?.getOrNull(0)?.toFloatOrNull()

        return HardwareSnapshot(
            cpuFreqMhz = cpuFreq(),
            cpuTempC = cpuTemp,
            gpuFreqMhz = gpuFreq(),
            gpuTempC = gpuTemp,
            batteryTempC = batteryTemp,
            batteryPowerW = batt.powerW,
            deviceTempC = deviceTemp,
            memAvailMb = memAvail,
            memTotalMb = memTotal,
            load1 = load1,
            batteryPct = batt.pct,
            charging = batt.charging,
            uptimeH = SystemClock.elapsedRealtime() / 3_600_000f,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
