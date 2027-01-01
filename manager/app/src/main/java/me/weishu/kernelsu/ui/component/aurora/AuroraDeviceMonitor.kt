package me.weishu.kernelsu.ui.component.aurora

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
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
import me.weishu.kernelsu.ui.util.getRootShell
import java.io.File
import java.util.Locale
import kotlin.math.abs
import me.weishu.kernelsu.ui.core.AuroraCore
import me.weishu.kernelsu.ui.core.AuroraSnapshot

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
    /** root 状态：0 未获取 / 1 临时 root（su 可用但内核未授信）/ 2 KSU 完整授信。 */
    val rootLevel: Int = 0,
    /** 展开区诊断：CPU 各核频率（MHz）与 GPU 频率实际命中的节点。 */
    val coreFreqsMhz: List<Float> = emptyList(),
    val gpuSource: String = "",
    /** 本次生效的采样通道（BatteryAPI / 直读 / Shizuku / root 等）。 */
    val channel: String = "",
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
 * 只读 sysfs + 官方 BatteryManager 的硬件监控：间隔由 AuroraSchedulerV2 双轨契约给出、全程 Dispatchers.IO、单例采样。
 * 采用引用计数，只有首页**当前可见**才采样，切到别的 pager 页或退到后台立刻停，
 * 不占用主线程、不每帧重组整页。
 */
object AuroraDeviceMonitor {
    // v62 前固定 1s；现在由 AuroraSchedulerV2 双轨调度契约给出：
    // root 内核态轨道 1000ms（均衡档），无 root 只读轨道 9000ms（只读档）。
    // resolve() 内已做 250ms 下限，这里不再叠一层下限，否则流畅档 500ms 会被压回 1000ms。
    private val _snapshot = MutableStateFlow(HardwareSnapshot())
    val snapshot: StateFlow<HardwareSnapshot> = _snapshot.asStateFlow()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var observers = 0

    /** shell 兜底实际读到的节点数（诊断用；0 说明 shell 通道没生效）。 */
    private val _shellReadCount = MutableStateFlow(0)
    val shellReadCount: StateFlow<Int> = _shellReadCount.asStateFlow()
    /** 当前生效的兜底通道：root / Shizuku / 本地 sh。 */
    private val _shellChannel = MutableStateFlow("—")
    val shellChannel: StateFlow<String> = _shellChannel.asStateFlow()
    /** Rust 引擎单帧采样耗时（纳秒），由 IO 线程写入，UI 只读展示，不触发新采样。 */
    private val _engineSampleNanos = MutableStateFlow(0L)
    val engineSampleNanos: StateFlow<Long> = _engineSampleNanos.asStateFlow()

    // v65 电源态信号缓存：isInteractive 每轮读（本地轻量），充电 sticky 每 4 轮读一次
    private var chargingCached = false
    private var powerTick = 0

    /** 真实接入点：把系统电源/前后台信号收敛给 AuroraPowerArch，全页共用一份 Mode。 */
    private fun syncPowerMode() {
        val pm = ksuApp.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val interactive = pm?.isInteractive ?: true
        if (powerTick++ % 4 == 0) {
            val sticky = ksuApp.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            chargingCached = sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0
        }
        // observers > 0 即首页当前可见（与引用计数同一语义），无需额外注册生命周期
        AuroraPowerArch.set(AuroraPowerArch.resolve(interactive, chargingCached, observers > 0))
    }

    @Synchronized
    fun acquire() {
        observers++
        if (job?.isActive == true) return
        job = scope.launch {
            while (isActive) {
                syncPowerMode()
                val snap = sampleOnce()
                _snapshot.value = snap
                // v65：息屏 / 后台不再每帧写桌面挂件
                if (AuroraPowerArch.allowWidgetPush()) AuroraWidgetProvider.push(ksuApp, snap)
                // 每次循环重取调度间隔：能力变化、电源态变化下一帧即生效，无需重启采样器
                delay(AuroraSchedulerV2.intervalFor())
            }
        }
    }

    @Synchronized
    fun release() {
        observers = (observers - 1).coerceAtLeast(0)
        if (observers == 0) {
            job?.cancel()
            job = null
            // 首页不可见后立即降到最低功耗态，pager 也不再预组合
            AuroraPowerArch.set(AuroraPowerArch.Mode.SUSPEND)
        }
    }

    /** 供桌面挂件在后台单独采样：与主循环共用同一把锁，避免 shellCache 并发写坏。 */
    fun sampleOnce(): HardwareSnapshot = synchronized(this) {
        val snap = readSnapshot().copy(rootLevel = probeRootLevel())
        // 后台服务 / 闹钟广播里也要留下这一帧，否则 renderLatest 会拿到默认空快照
        _snapshot.value = snap
        return snap
    }

    /** 看门狗专用轻量采样：只读 BatteryAPI / 直读 / 已有 shellCache，绝不跑 shellBatch。
     *  广播 goAsync 只有约 10 秒窗口，无 root 设备上 su 尝试可能远超这个时间。 */
    private var lite = false
    fun sampleLite(): HardwareSnapshot = synchronized(this) {
        lite = true
        try {
            val snap = readSnapshot().copy(rootLevel = probeRootLevel())
            _snapshot.value = snap
            return snap
        } finally {
            lite = false
        }
    }

    @Volatile private var rootLevelCache = 0
    private var rootProbeAt = 0L
    private var rootSuFailAt = 0L

    /**
     * 三态判定（5s 缓存，避免短间隔采样时反复起 shell 拖慢）：
     *  - Natives.isFullFeatured()：KSU 内核 + 管理器证书被授信 → 完整
     *  - su id -u == 0：有 root 但不是 KSU 授信（越狱/临时提权）→ 临时
     *  - 其余：未获取 root，挂件给出提示
     */
    private fun probeRootLevel(): Int {
        val now = System.currentTimeMillis()
        if (now - rootProbeAt < 5_000L) return rootLevelCache
        rootProbeAt = now
        val full = runCatching { me.weishu.kernelsu.Natives.isFullFeatured() }.getOrDefault(false)
        // 无 root 设备上 su 尝试很慢；上次失败后 30s 内不重复起 shell，避免后台广播卡住
        val suGated = !full && rootLevelCache == 0 && now - rootSuFailAt < 30_000L
        val temp = if (full || suGated) false else runCatching {
            me.weishu.kernelsu.ui.util.getRootShell().newJob().add("id -u")
                .to(ArrayList<String>(), null).exec().out.firstOrNull()?.trim() == "0"
        }.getOrDefault(false)
        rootLevelCache = if (full) 2 else if (temp) 1 else 0
        if (rootLevelCache == 0) rootSuFailAt = now
        return rootLevelCache
    }

    private fun readFirst(path: String): String? = try {
        File(path).takeIf { it.isFile }?.bufferedReader()?.use { it.readLine()?.trim() }
    } catch (_: Exception) { null }

    /** 供「重新采样」按钮调用：清掉缓存，下一次调度采样立即走完整兜底链。 */
    @Synchronized
    fun refreshNow() {
        shellCache = emptyMap()
        tick = 0
        // 让「立即重新采样」对 Rust 引擎也生效：minInterval=0 强制重算并刷新引擎缓存
        if (AuroraCore.engineVersion >= 1) {
            runCatching { AuroraCore.snapshotCached(0L) }
        }
    }

    /** shell 批量读取缓存：直读受 SELinux 限制时，用一次 su / Shizuku 补齐所有节点。 */
    @Volatile private var shellCache: Map<String, String> = emptyMap()
    private var tick = 0
    private var lastShellFailAt = 0L

    /**
     * shell 侧通配符发现：App 进程常被 SELinux 挡住 /sys/class 目录列举，
     * 所以把路径发现交给 shell 用 glob 展开，一次命令同时发现 + 读取全部节点。
     * v42 扩充 GPU 专属节点（高通 kgsl、MTK ged、devfreq、gpufreq），
     * 修复「GPU 频率一直显示 —」：此前候选过滤把 gpufreq_opp_freq、
     * custom_boost_gpu_freq 等真实节点全排除了。
     */
    private fun shellGlobs(): List<String> = listOf(
        "/sys/class/thermal/thermal_zone*/type",
        "/sys/class/thermal/thermal_zone*/temp",
        "/sys/devices/virtual/thermal/thermal_zone*/type",
        "/sys/devices/virtual/thermal/thermal_zone*/temp",
        "/sys/devices/platform/*/thermal_zone*/temp",
        "/sys/class/hwmon/hwmon*/temp*_input",
        "/sys/devices/system/cpu/cpu*/cpufreq/scaling_cur_freq",
        "/sys/devices/system/cpu/cpufreq/policy*/scaling_cur_freq",
        "/sys/class/devfreq/*/cur_freq",
        "/sys/class/devfreq/*/target_freq",
        "/sys/class/devfreq/*/*freq*",
        "/sys/class/kgsl/kgsl-*/gpuclk",
        "/sys/class/kgsl/kgsl-*/max_gpuclk",
        "/sys/class/kgsl/kgsl-*/devfreq/cur_freq",
        "/sys/class/kgsl/kgsl-*/devfreq/*freq*",
        "/sys/kernel/ged/hal/current_frequency",
        "/sys/kernel/ged/hal/cur_gpu_freq",
        "/sys/kernel/ged/hal/custom_boost_gpu_freq",
        "/sys/kernel/ged/hal/*freq*",
        "/sys/kernel/ged/hal/*frequency*",
        "/sys/devices/platform/*/*gpu*/cur_freq",
        "/sys/devices/platform/*/devfreq/*/cur_freq",
        "/sys/class/misc/mali*/device/*freq*",
        "/proc/gpufreq/*freq*",
        "/sys/class/power_supply/*/current_now",
        "/sys/class/power_supply/*/voltage_now",
        "/sys/class/power_supply/*/power_now",
        "/sys/class/power_supply/*/temp",
        "/proc/loadavg",
    )

    /** 把批量 cat 的输出解析成 路径 -> 首行数值；值统一 trim，保留原始文本供首数字提取。 */
    private fun parseBatch(lines: List<String>): Map<String, String> {
        val map = mutableMapOf<String, String>()
        var key: String? = null
        for (line in lines) {
            if (line.startsWith("@@")) key = line.removePrefix("@@").trim()
            else if (key != null && line.isNotBlank()) { map[key] = line.trim(); key = null }
        }
        return map
    }

    /** 从 "850000000 Hz" / "freq=850000" / "[0] 850000" 之类文本里取第一个数字。 */
    private fun firstNumber(s: String?): Float? {
        if (s.isNullOrBlank()) return null
        val m = Regex("-?\\d+(?:\\.\\d+)?").find(s) ?: return null
        return m.value.toFloatOrNull()
    }

    /**
     * 四级兜底：root shell → Shizuku(uid 2000) → 本地 sh → App 直读。
     * glob 由 shell 展开，因此即使 App 进程无法 listFiles() /sys/class/thermal，
     * 也能拿到 thermal_zone 下的 temp、type 与 GPU 频率节点，把 CPU/GPU 温度补全。
     */
    private fun shellBatch(): Map<String, String> {
        val globs = shellGlobs().joinToString(" ")
        // glob 不加引号交给 shell 展开；[ -f ] 过滤不存在节点；只取首行减少输出量
        val cmd = "for p in $globs; do [ -f \"\$p\" ] || continue; echo \"@@\$p\"; cat \"\$p\" 2>/dev/null | head -n 1; done"
        val merged = mutableMapOf<String, String>()
        val channels = mutableListOf<String>()
        runCatching {
            val out = getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec().out
            val m = parseBatch(out)
            if (m.isNotEmpty()) { merged.putAll(m); channels += "root/本地 sh" }
        }
        if (AuroraShizuku.permissionGranted()) {
            val out = AuroraShizuku.exec(cmd)
            if (!out.isNullOrBlank()) {
                val m = parseBatch(out.lines())
                if (m.isNotEmpty()) {
                    m.forEach { (k, v) -> merged.putIfAbsent(k, v) }
                    channels += "Shizuku"
                }
            }
        }
        if (merged.size < 4) {
            val out = AuroraWirelessAdb.shell(cmd)
            if (!out.isNullOrBlank()) {
                val m = parseBatch(out.lines())
                if (m.isNotEmpty()) {
                    m.forEach { (k, v) -> merged.putIfAbsent(k, v) }
                    channels += "本地 sh"
                }
            }
        }
        _shellReadCount.value = merged.size
        _shellChannel.value = channels.distinct().joinToString(" + ").ifBlank { "未取到" }
        return merged
    }

    /** 直读优先，失败时回退 shell 缓存；值允许带单位，取首个数字。 */
    private fun num(path: String): Float? = firstNumber(readFirst(path)) ?: firstNumber(shellCache[path])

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

    /** thermal 区域表：优先用 shell 发现结果，App 直读作为补充，随缓存刷新。 */
    @Volatile private var thermalZones: List<Pair<String, String>> = emptyList()

    private fun refreshThermalZones(cache: Map<String, String>) {
        val out = mutableListOf<Pair<String, String>>()
        val seen = mutableSetOf<String>()
        runCatching {
            cache.keys
                .filter { it.contains("thermal_zone") && it.endsWith("/temp") }
                .sorted()
                .forEach { p ->
                    val type = (cache[p.removeSuffix("/temp") + "/type"]
                        ?: readFirst(p.removeSuffix("/temp") + "/type") ?: "")
                        .trim().lowercase(Locale.US)
                    if (seen.add(p)) out += type to p
                }
        }
        runCatching {
            File("/sys/class/thermal").listFiles()
                ?.filter { it.name.startsWith("thermal_zone") }
                ?.sortedBy { it.name }
                ?.forEach { z ->
                    val p = File(z, "temp").path
                    if (seen.add(p)) {
                        val type = readFirst(File(z, "type").path)?.lowercase(Locale.US) ?: ""
                        out += type to p
                    }
                }
        }
        // 目录列举被 SELinux 拒绝时，直接按固定索引试探 0..31（无需 listFiles）
        if (out.isEmpty()) {
            for (i in 0 until 32) {
                val base = "/sys/class/thermal/thermal_zone$i"
                val p = "$base/temp"
                if (readFirst(p) == null) continue
                if (seen.add(p)) {
                    val type = readFirst("$base/type")?.lowercase(Locale.US) ?: ""
                    out += type to p
                }
            }
        }
        thermalZones = out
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
        val paths = ((0 until 12).map { "/sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq" } +
            (0 until 12).map { "/sys/devices/system/cpu/cpufreq/policy$it/scaling_cur_freq" } +
            shellCache.keys.filter { it.contains("/cpufreq/") && it.endsWith("cur_freq") }).distinct()
        for (p in paths) {
            val v = num(p) ?: continue
            if (v <= 0f) continue
            val mhz = if (v > 100000f) v / 1000f else v   // kHz -> MHz
            if (best == null || mhz > best) best = mhz
        }
        return best
    }

    /** CPU 各核频率（MHz）：用于展开区诊断，不参与 1s 主卡重组。 */
    private fun cpuCoreFreqs(): List<Float> {
        val out = mutableListOf<Float>()
        val paths = mutableListOf<String>()
        for (i in 0 until 12) paths += "/sys/devices/system/cpu/cpu$i/cpufreq/scaling_cur_freq"
        shellCache.keys.filter { it.contains("/cpufreq/") && it.endsWith("cur_freq") }
            .forEach { paths += it }
        for (q in paths.distinct()) {
            val raw = num(q) ?: continue
            if (raw <= 0f) continue
            val mhz = if (raw > 100_000f) raw / 1000f else raw  // kHz -> MHz
            if (mhz in 100f..6000f) out += mhz
        }
        return out.take(12)
    }

    /** GPU 频率候选：排除 CPU 与非频率列表，按「GPU 专属关键词」优先。 */
    private fun gpuCandidates(): List<String> {
        val fixed = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpuclk",
            "/sys/class/kgsl/kgsl-3d0/devfreq/cur_freq",
            "/sys/class/kgsl/kgsl-3d0/max_gpuclk",
            "/sys/kernel/ged/hal/current_frequency",
            "/sys/kernel/ged/hal/cur_gpu_freq",
            "/sys/kernel/ged/hal/custom_boost_gpu_freq",
            "/sys/class/devfreq/gpufreq/cur_freq",
            "/sys/class/devfreq/mali/cur_freq",
            "/sys/class/devfreq/gpu/cur_freq",
            "/sys/class/devfreq/mt_gpu/cur_freq",
            "/sys/devices/platform/13000000.mali/cur_freq",
            "/proc/gpufreq/gpufreq_opp_freq",
            "/sys/module/ged/parameters/gpu_power",
        )
        val discovered = shellCache.keys.filter { q ->
            !q.contains("/cpufreq/") && !q.contains("/policy") &&
                !q.contains("available_frequencies") && !q.contains("min_freq") &&
                !q.contains("max_freq") && !q.contains("/thermal") &&
                (q.endsWith("cur_freq") || q.endsWith("gpuclk") || q.endsWith("max_gpuclk") ||
                    q.endsWith("current_frequency") || q.endsWith("cur_gpu_freq") ||
                    q.endsWith("target_freq") || q.endsWith("freq") ||
                    q.contains("/devfreq/") || q.contains("gpufreq") ||
                    q.contains("/kgsl/") || q.contains("/ged/") || q.contains("mali"))
        }
        return (fixed + discovered).distinct()
    }

    private fun isGpuPath(q: String): Boolean {
        val l = q.lowercase(Locale.US)
        return listOf("gpu", "ged", "kgsl", "mali", "adreno", "gpufreq").any { l.contains(it) }
    }

    /**
     * GPU 频率：已知节点 + shell 发现的全部频率节点，不限路径必须带 gpu。
     * 归一化 Hz / kHz / MHz 三个量级后取最大的合理值；命中节点写进 gpuSource，
     * 便于在挂件与首页核对「这个数从哪个节点来」，不做任何数值臆造。
     */
    private fun gpuFreq(): Pair<Float?, String> {
        val candidates = gpuCandidates()
        // 第一轮只认 GPU 专属节点；没有再去通用 devfreq（部分 ROM 节点名不带 gpu）
        val tiers = listOf(candidates.filter(::isGpuPath), candidates.filterNot(::isGpuPath))
        for (tier in tiers) {
            var best: Float? = null
            var source = ""
            for (p in tier) {
                val raw = num(p) ?: continue
                if (raw <= 0f || raw > 5_000_000_000f) continue
                val mhz = when {
                    raw > 1_000_000f -> raw / 1_000_000f   // Hz
                    raw > 10_000f -> raw / 1000f            // kHz
                    else -> raw                             // MHz
                }
                if (mhz in 1f..3000f && (best == null || mhz > best)) {
                    best = mhz
                    source = p.substringAfterLast('/').ifBlank { p }
                }
            }
            if (best != null) return best to source
        }
        return null to ""
    }

    /** GPU 频率来源节点：排查「GPU 频率显示 —」时一眼定位。 */
    private fun gpuSource(source: String): String = source.ifBlank { "—" }

    /** 电池：优先 sysfs，再用官方 BatteryManager 兜底（绕过部分厂商的 SELinux 限制）。 */
    private data class Battery(
        val powerW: Float?, val pct: Float?, val charging: Boolean,
        val tempC: Float? = null,
    )

    private fun battery(): Battery {
        val bm = ksuApp.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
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
        // 标准电池温度：0.1°C，无需 root 与权限，补上 sysfs 读不到电池温度的机型
        val apiTempC = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            ?.takeIf { it != Int.MIN_VALUE && it > 0 }?.let { it / 10f }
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
                    val microV = when {
                        uv > 100000f -> uv               // 已是 µV
                        uv > 100f -> uv * 1000f          // mV -> µV
                        else -> uv * 1_000_000f          // V  -> µV
                    }
                    val w = abs(microA * microV / 1_000_000_000_000f)
                    val cur = powerW
                    if (cur == null || w > cur) powerW = w
                }
            }
        }
        if (powerW == null && bmMicroA != null && mv != null && mv > 0f) {
            powerW = abs(bmMicroA / 1_000_000f * mv / 1000f)  // µA->A, mV->V
        }
        return Battery(powerW, pct, charging, apiTempC)
    }

    /**
     * 新架构主通道：Rust 引擎一次 JNI 完成全部 sysfs 采样（引擎侧带最小间隔缓存），
     * 完全跳过旧路径的每 3 次 shellBatch / refreshThermalZones / 数十次 Kotlin 文件读，
     * 消除采样尖峰与 synchronized(this) 长锁对后台广播 goAsync 窗口的挤压。
     * 引擎未链入或帧无效时自动回退原 Kotlin 全量路径，行为不退化。
     */
    private fun readSnapshot(): HardwareSnapshot {
        val rust = if (AuroraCore.engineVersion >= 1) {
            AuroraCore.snapshotCached(if (lite) 900L else 700L)
        } else {
            AuroraSnapshot.EMPTY
        }
        return if (rust.channel == "rust") readSnapshotRust(rust) else readSnapshotLegacy()
    }

    /** Rust 帧 → UI 快照：只补 BatteryAPI 的电量/充电状态与 ActivityManager 内存信息。 */
    private fun readSnapshotRust(r: AuroraSnapshot): HardwareSnapshot {
        _engineSampleNanos.value = r.sampleNanos
        val batt = battery()
        var memAvail: Float? = null
        var memTotal: Float? = null
        runCatching {
            val am = ksuApp.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            memAvail = mi.availMem / 1048576f
            memTotal = mi.totalMem / 1048576f
        }
        val tail = _shellChannel.value
        return HardwareSnapshot(
            cpuFreqMhz = r.cpuMhz?.toFloat(),
            cpuTempC = r.cpuTempC?.toFloat(),
            gpuFreqMhz = r.gpuMhz?.toFloat(),
            gpuTempC = r.gpuTempC?.toFloat(),
            batteryTempC = r.battTempC?.toFloat() ?: batt.tempC,
            batteryPowerW = r.powerW?.toFloat() ?: batt.powerW,
            deviceTempC = r.skinTempC?.toFloat() ?: r.battTempC?.toFloat() ?: batt.tempC,
            memAvailMb = memAvail,
            memTotalMb = memTotal,
            load1 = r.load1?.toFloat(),
            batteryPct = batt.pct,
            charging = batt.charging,
            uptimeH = SystemClock.elapsedRealtime() / 3_600_000f,
            coreFreqsMhz = r.coreFreqsMhz.map { it.toFloat() },
            gpuSource = r.gpuNode.ifBlank { "rust:sysfs" },
            channel = if (tail.isNotBlank() && tail != "—") "Rust引擎 + $tail" else "Rust引擎/直读",
            updatedAt = System.currentTimeMillis(),
        )
    }

    private fun readSnapshotLegacy(): HardwareSnapshot {
        // 每 3 次采样刷新一次 shell 兜底缓存；通道全失败时 20s 内不重试且保留旧缓存，
        // 避免无 root 的后台广播每次都起 su 卡住 goAsync
        val nowEl = SystemClock.elapsedRealtime()
        // v65：电源态禁止重探测时，直接复用已有 shellCache，不再起 su / 重扫 thermalZones
        if (AuroraPowerArch.allowHeavyProbe() && !lite && tick % 3 == 0 && (shellCache.isNotEmpty() || nowEl - lastShellFailAt > 20_000L)) {
            val fresh = shellBatch()
            if (fresh.isNotEmpty()) shellCache = fresh
            else lastShellFailAt = nowEl
            refreshThermalZones(shellCache)
        }
        tick++

        val cpuTypes = listOf(
            "cpu", "tsens", "mtkts", "soc_therm", "ap", "big", "little",
            "cpuss", "cluster", "ddr", "lpddr", "vpu", "npu", "modem",
        )
        // 先算全部 thermal zone 峰值：很多 ROM 连 type 都不给普通进程读，
        // 分类失败时用峰值兜底，而不是直接显示「—」。
        var allMax: Float? = null
        for ((_, path) in thermalZones) {
            val v = tempC(num(path)) ?: continue
            if (allMax == null || v > allMax) allMax = v
        }
        val batt = battery()
        // 温度链末尾统一用 BatteryAPI 的电池温度近似兜底：零权限、后台也拿得到
        val cpuTemp = zoneTemp { t -> cpuTypes.any { t.contains(it) } }
            ?: zoneTemp { t -> t.contains("soc") } ?: allMax ?: batt.tempC
        val gpuTemp = zoneTemp { t ->
            listOf("gpu", "gpuss", "mali", "adreno", "kgsl", "g3d").any { t.contains(it) }
        } ?: allMax ?: batt.tempC
        val batteryTemp = tempC(num("/sys/class/power_supply/battery/temp"))
            ?: batt.tempC
            ?: zoneTemp { t -> listOf("battery", "batt", "bms", "charger").any { t.contains(it) } }
        val skinTemp = zoneTemp { t ->
            listOf("skin", "shell", "board", "case", "chg", "usb", "pa_therm", "back").any { t.contains(it) }
        }
        val deviceTemp = skinTemp ?: allMax ?: batteryTemp ?: batt.tempC

        var memAvail: Float? = null
        var memTotal: Float? = null
        runCatching {
            val am = ksuApp.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            memAvail = mi.availMem / 1048576f
            memTotal = mi.totalMem / 1048576f
        }
        val load1 = readFirst("/proc/loadavg")?.split(' ')?.getOrNull(0)?.toFloatOrNull()
            ?: firstNumber(shellCache["/proc/loadavg"]?.split(' ')?.getOrNull(0))
        val (gpuMhz, gpuNode) = gpuFreq()

        return HardwareSnapshot(
            cpuFreqMhz = cpuFreq(),
            cpuTempC = cpuTemp,
            gpuFreqMhz = gpuMhz,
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
            coreFreqsMhz = cpuCoreFreqs(),
            gpuSource = gpuSource(gpuNode),
            channel = _shellChannel.value.ifBlank { "BatteryAPI/直读" },
            updatedAt = System.currentTimeMillis(),
        )
    }
}
