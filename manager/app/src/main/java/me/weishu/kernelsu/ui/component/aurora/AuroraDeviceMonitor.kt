package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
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
import me.weishu.kernelsu.ui.util.getRootShell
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
 * 只读 sysfs + 标准 BatteryManager 的硬件监控：1 秒一次、全程 Dispatchers.IO、单例采样。
 *
 * 无 root 时尽量用普通 API 与可读节点；有 root 时对直读不到的节点做一次
 * 批量 shell 读取（每 3 次采样才刷一次，缓存复用），补齐 thermal / GPU / 电池节点。
 * 采用引用计数，只有首页在组合中才采样，切页或退后台立刻停。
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
                    val type = readFirst(File(z, "type").path)?.lowercase(Locale.US).orEmpty()
                    out += type to File(z, "temp").path
                }
        }
        out
    }

    private val cpuTempKeys = listOf(
        "cpu", "tsens", "mtkts", "soc_therm", "ap_therm", "big", "little",
        "cpuss", "cluster", "ddr", "lpddr", "vpu", "npu", "modem",
    )
    private val gpuTempKeys = listOf("gpu", "gpuss", "mali", "adreno", "kgsl", "g3d", "gpu_therm")
    private val skinTempKeys = listOf(
        "skin", "shell", "board", "case", "chg", "usb", "pa_therm", "back", "battery_therm",
    )
    private val batteryTempKeys = listOf("battery", "batt", "bms", "charger", "chg_therm")

    private fun zoneTemp(keys: List<String>, shell: Map<String, String>): Float? {
        var best: Float? = null
        for ((type, path) in thermalZones) {
            if (!keys.any { type.contains(it) }) continue
            val raw = num(path) ?: shell[path]?.trim()?.toFloatOrNull()
            val v = tempC(raw) ?: continue
            if (best == null || v > best) best = v
        }
        return best
    }

    private fun allZoneMax(shell: Map<String, String>): Float? {
        var best: Float? = null
        for ((_, path) in thermalZones) {
            val raw = num(path) ?: shell[path]?.trim()?.toFloatOrNull()
            val v = tempC(raw) ?: continue
            if (best == null || v > best) best = v
        }
        return best
    }

    private val gpuFreqPaths: List<String> by lazy {
        val out = mutableListOf(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/class/devfreq/gpufreq/cur_freq",
            "/sys/class/devfreq/mali/cur_freq",
            "/sys/class/devfreq/gpu/cur_freq",
            "/sys/class/devfreq/soc:qcom,kgsl-3d0/cur_freq",
            "/sys/kernel/gpu/gpu_freq",
            "/sys/class/misc/mali0/device/clock",
            "/sys/module/mali/parameters/gpu_clock",
            "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpuclk",
        )
        runCatching {
            File("/sys/class/devfreq").listFiles()?.forEach { d ->
                val n = d.name.lowercase(Locale.US)
                if (n.contains("gpu") || n.contains("mali") || n.contains("kgsl") || n.contains("adreno")) {
                    out += File(d, "cur_freq").path
                }
            }
        }
        out.distinct()
    }

    /** Hz / kHz / MHz 三种量级统一成 MHz。 */
    private fun gpuMhz(v: Float): Float? {
        if (v <= 0f) return null
        return when {
            v > 10_000_000f -> v / 1_000_000f   // Hz
            v > 10_000f -> v / 1000f            // kHz
            else -> v                          // MHz
        }
    }

    private val powerSupplyPaths: List<String> by lazy {
        val out = mutableListOf<String>()
        runCatching {
            File("/sys/class/power_supply").listFiles()?.forEach { d ->
                out += File(d, "current_now").path
                out += File(d, "voltage_now").path
                out += File(d, "power_now").path
                out += File(d, "temp").path
            }
        }
        out
    }

    private val cpuFreqPaths: List<String> by lazy {
        (0 until 12).map { "/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq" } +
            (0 until 12).map { "/sys/devices/system/cpu/cpufreq/policy$it/scaling_cur_freq" }
    }

    /** 一次 shell 批量读取，避免每个节点各起一次 su。无 root 时 cat 仍受权限限制，结果为空。 */
    private fun shellBatch(paths: List<String>): Map<String, String> {
        if (paths.isEmpty()) return emptyMap()
        return try {
            val joined = paths.joinToString(" ") { "'$it'" }
            val cmd = "for p in $joined; do echo \"@@\$p\"; cat \"\$p\" 2>/dev/null; done"
            val out = getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec().out
            val map = mutableMapOf<String, String>()
            var key: String? = null
            for (line in out) {
                if (line.startsWith("@@")) {
                    key = line.removePrefix("@@")
                } else if (key != null && line.isNotBlank()) {
                    map[key] = line
                    key = null
                }
            }
            map
        } catch (_: Throwable) {
            emptyMap()
        }
    }

    @Volatile
    private var shellCache: Map<String, String> = emptyMap()
    private var tick = 0

    private fun readSnapshot(): HardwareSnapshot {
        // 每 3 次采样刷新一次 shell 兜底缓存，中间帧复用，1s 主采样不受 su 启动开销影响
        val shell = if (tick % 3 == 0) {
            shellBatch((thermalZones.map { it.second } + gpuFreqPaths + powerSupplyPaths + cpuFreqPaths).distinct())
                .also { shellCache = it }
        } else shellCache
        tick++

        val n = { p: String -> num(p) ?: shell[p]?.trim()?.toFloatOrNull() }

        // CPU 频率：优先各核最大值，再兜底 policy 路径；kHz -> MHz
        var cpuMhz: Float? = null
        for (p in cpuFreqPaths) {
            val v = n(p) ?: continue
            if (v <= 0f) continue
            val mhz = if (v > 100000f) v / 1000f else v
            if (cpuMhz == null || mhz > cpuMhz) cpuMhz = mhz
        }

        // GPU 频率：全候选取最大，单位自动归一
        var gpuMhz: Float? = null
        for (p in gpuFreqPaths) {
            val m = gpuMhz(n(p)) ?: continue
            if (gpuMhz == null || m > gpuMhz) gpuMhz = m
        }

        val cpuTemp = zoneTemp(cpuTempKeys, shell)
            ?: zoneTemp(listOf("soc", "ap"), shell)
        val gpuTemp = zoneTemp(gpuTempKeys, shell)
        val skinTemp = zoneTemp(skinTempKeys, shell)
        val battZoneTemp = zoneTemp(batteryTempKeys, shell)
        val allMax = allZoneMax(shell)

        // 标准 Android 电池 API：无需 root、无需权限，补上电池温度/电压/电流
        var apiTempC: Float? = null
        var voltMv = 0L
        var curUa: Long? = null
        runCatching {
            val ctx = ksuApp
            val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
            val sticky = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val t10 = sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
            if (t10 != Int.MIN_VALUE && t10 > 0) apiTempC = t10 / 10f
            voltMv = (sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0).toLong()
            val c = bm?.getLongProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
            if (c != null && c != Long.MIN_VALUE) curUa = c
        }
        val sysBattTemp = tempC(n("/sys/class/power_supply/battery/temp"))
        val batteryTemp = sysBattTemp ?: apiTempC ?: battZoneTemp
        val deviceTemp = skinTemp ?: allMax ?: batteryTemp

        // 电池功耗：优先 sysfs current_now × voltage_now，再兜底 power_now，最后 Android 电池 API
        var powerW: Float? = null
        val ua = n("/sys/class/power_supply/battery/current_now")
        val uv = n("/sys/class/power_supply/battery/voltage_now")
        if (ua != null && uv != null && uv > 0f) {
            val microA = if (abs(ua) < 100f) ua * 1000f else ua    // mA -> µA
            val microV = when {
                uv > 100000f -> uv                                  // 已是 µV
                uv > 100f -> uv * 1000f                             // mV -> µV
                else -> uv * 1_000_000f                             // V  -> µV
            }
            powerW = abs(microA * microV / 1_000_000_000_000f)
        }
        if (powerW == null) {
            val pw = n("/sys/class/power_supply/battery/power_now")
            if (pw != null && pw > 0f) {
                powerW = if (pw > 1_000_000f) pw / 1_000_000f else pw / 1000f
            }
        }
        if (powerW == null && curUa != null && voltMv > 0L) {
            powerW = abs(curUa!! * voltMv / 1_000_000_000f)
        }

        return HardwareSnapshot(
            cpuFreqMhz = cpuMhz,
            cpuTempC = cpuTemp,
            gpuFreqMhz = gpuMhz,
            gpuTempC = gpuTemp,
            batteryTempC = batteryTemp,
            batteryPowerW = powerW,
            deviceTempC = deviceTemp,
            updatedAt = System.currentTimeMillis(),
        )
    }
}
