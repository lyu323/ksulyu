package me.weishu.kernelsu.ui.component.aurora

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import rikka.shizuku.Shizuku
import top.yukonga.miuix.kmp.basic.Text

/**
 * Shizuku（uid 2000 / shell）授权与内置无线调试面板。
 *
 * 目的：在没有 root / KSU 内核的设备上，用 ADB shell 身份读取被 SELinux 挡住的
 * sysfs 节点（thermal_zone 下的 temp、GPU cur_freq、power_supply 等），
 * 把首页硬件监控的温度与频率补全。
 *
 * 执行 shell 的方式：Shizuku 13.1.5 的 `Shizuku.newProcess` 被设为 private，
 * 但类本身由 api artifact 提供，这里用反射调用（官方 AIDL 通道的同一入口），
 * 调用失败一律吞掉并回退，不影响无 Shizuku 的设备。
 */
object AuroraShizuku {
    const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
    const val SHIZUKU_DOWNLOAD = "https://shizuku.rikka.app/download/"
    const val REQUEST_CODE = 0x5A31

    fun binderReady(): Boolean = try {
        Shizuku.pingBinder() && !Shizuku.isPreV11()
    } catch (_: Throwable) { false }

    fun permissionGranted(): Boolean = try {
        binderReady() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun requestPermission() {
        try { if (binderReady()) Shizuku.requestPermission(REQUEST_CODE) } catch (_: Throwable) { }
    }

    fun serviceVersion(): Int = try { Shizuku.getVersion() } catch (_: Throwable) { -1 }
    fun uid(): Int = try { Shizuku.getUid() } catch (_: Throwable) { -1 }

    fun installed(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0) != null
    } catch (_: Throwable) { false }

    /** 最近一次 shell 执行失败原因，供界面诊断；成功则清空。 */
    @Volatile var lastError: String = ""
        private set

    /**
     * 以 shell(uid 2000) 身份执行一条命令，返回 stdout。
     *
     * 13.1.5 里 `newProcess(String[],String[],String)` 是 private static，
     * 返回 `ShizukuRemoteProcess`（继承 java.lang.Process），因此反射后转 Process 即可。
     * 它是隐藏 API，R8 会把未直接调用的 private 方法裁掉，所以 proguard-rules.pro
     * 里加了 keepclassmembers；同时保留遍历兜底与错误流，避免「已授权却无数据」。
     */
    fun exec(cmd: String): String? = try {
        if (!permissionGranted()) {
            lastError = "Shizuku 未授权或 binder 未就绪"
            null
        } else {
            val cls = Class.forName("rikka.shizuku.Shizuku")
            val m = runCatching {
                cls.getDeclaredMethod(
                    "newProcess",
                    Array<String>::class.java, Array<String>::class.java, String::class.java,
                )
            }.getOrNull() ?: cls.declaredMethods.firstOrNull { it.name == "newProcess" }
            if (m == null) {
                lastError = "未找到 Shizuku.newProcess（可能被 R8 裁剪）"
                null
            } else {
                m.isAccessible = true
                fun run(argv: Array<String>): Pair<String, String> = try {
                    val proc = m.invoke(null, argv, null, null) as? java.lang.Process
                    val out = proc?.inputStream?.bufferedReader()?.use { it.readText() } ?: ""
                    val err = proc?.errorStream?.bufferedReader()?.use { it.readText() } ?: ""
                    runCatching { proc?.waitFor() }
                    runCatching { proc?.destroy() }
                    out to err
                } catch (t: Throwable) { "" to (t.message ?: t.javaClass.simpleName) }
                // 某些 ROM 的 shell 路径 / newProcess 实现只认绝对 sh 路径，依次降级
                var (out, err) = run(arrayOf("sh", "-c", cmd))
                if (out.isBlank()) {
                    val r2 = run(arrayOf("/system/bin/sh", "-c", cmd))
                    if (r2.first.isNotBlank()) out = r2.first else err = r2.second.ifBlank { err }
                }
                lastError = when {
                    out.isNotBlank() -> ""
                    err.isNotBlank() -> "Shizuku shell: " + err.trim().take(90)
                    else -> "Shizuku shell 无输出"
                }
                out.takeIf { it.isNotBlank() }
            }
        }
    } catch (t: Throwable) {
        lastError = t.javaClass.simpleName + ": " + (t.message ?: "反射失败")
        null
    }

    /** 手动自测：列出 shell 身份实际能看到的 thermal / GPU 节点，返回给卡片显示。 */
    fun diagnose(): String {
        val cmd = "echo UID=$(id -u); " +
            "for p in /sys/class/thermal/thermal_zone*/temp /sys/devices/virtual/thermal/thermal_zone*/temp " +
            "/sys/class/devfreq/*/cur_freq /sys/class/kgsl/kgsl-*/gpuclk; do " +
            "[ -f \"\$p\" ] || continue; echo \"\$p=\$(cat \"\$p\" 2>/dev/null | head -n 1)\"; done"
        return (exec(cmd) ?: "Shizuku 不可用：" + lastError).trim().take(900)
    }

    // ---- 内置无线调试状态与操作 ----

    fun devOptionsEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(
            context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0
        ) != 0
    } catch (_: Throwable) { false }

    fun adbEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) != 0
    } catch (_: Throwable) { false }

    fun adbWifiEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) != 0
    } catch (_: Throwable) { false }

    /** 无线调试端口（配对端口每次开启会变）；只有 shell 身份读得到该属性。 */
    fun adbWifiPort(): String? = (exec("getprop service.adb.tls.port")
        ?: AuroraWirelessAdb.shell("getprop service.adb.tls.port"))
        ?.trim()?.takeIf { it.isNotBlank() && it != "0" }

    /** 借助 Shizuku 的 WRITE_SECURE_SETTINGS 尝试打开无线调试开关。 */
    /** 交给不依赖 Shizuku 的多通道实现：直写 / root / Shizuku / 本地 sh。 */
    fun enableAdbWifi(): Boolean = AuroraWirelessAdb.enableAdbWifi(ksuApp).first

    fun openDeveloperOptions(context: Context) {
        try {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Throwable) { }
    }

    /** 尽量直接落到无线调试页，ROM 不支持时回退开发者选项。 */
    fun openAdbWifiPage(context: Context) {
        val candidates = listOf(
            Intent("android.settings.ADB_WIFI_SETTINGS"),
            Intent().setComponent(
                ComponentName("com.android.settings", "com.android.settings.Settings\$WifiAdbSettingsActivity")
            ),
            Intent().setComponent(
                ComponentName("com.android.settings", "com.android.settings.Settings\$AdbWifiSettingsActivity")
            ),
        )
        for (i in candidates) {
            try {
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return
            } catch (_: Throwable) { }
        }
        openDeveloperOptions(context)
    }

    fun openShizuku(context: Context): Boolean = try {
        val i = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
        if (i != null) {
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            true
        } else false
    } catch (_: Throwable) { false }
}

/** 首页「Shizuku 授权 / 无线调试」卡片：用于免 root 补全温度与频率。 */
@Composable
fun AuroraShizukuCard() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var diag by remember { mutableStateOf("") }
    val accent = Color(0xFF58CDE4)
    val mint = Color(0xFF43D9A3)
    val fg = AuroraTextPrefs.fg()

    // 轻量状态轮询：授权弹窗是异步的，不注册 Shizuku listener，避免静态监听器泄漏
    androidx.compose.runtime.LaunchedEffect(refresh) {
        if (refresh > 0) {
            for (i in 0 until 12) {
                delay(500L)
                if (AuroraShizuku.permissionGranted()) { refresh = refresh + 1; break }
            }
        }
    }

    val installed = AuroraShizuku.installed(context)
    val binder = AuroraShizuku.binderReady()
    val granted = AuroraShizuku.permissionGranted()
    val devOn = AuroraShizuku.devOptionsEnabled(context)
    val wifiOn = AuroraShizuku.adbWifiEnabled(context)
    val port = if (wifiOn) AuroraShizuku.adbWifiPort() else null
    val readCount by AuroraDeviceMonitor.shellReadCount.collectAsStateWithLifecycle()
    val channel by AuroraDeviceMonitor.shellChannel.collectAsStateWithLifecycle()

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(accent, Color(0xFF8E9CFF))))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.aurora_shizuku_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = when {
                        granted -> stringResource(R.string.aurora_shizuku_granted)
                        binder -> stringResource(R.string.aurora_shizuku_need_perm)
                        installed -> stringResource(R.string.aurora_shizuku_not_started)
                        else -> stringResource(R.string.aurora_shizuku_not_installed)
                    },
                    fontSize = 11.sp,
                    color = if (granted) auroraAccentInk() else auroraAmberInk(),
                )
            }
            Text(
                text = stringResource(R.string.aurora_shizuku_subtitle),
                fontSize = 11.sp,
                color = fg.copy(alpha = 0.62f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.aurora_shizuku_devopts) + if (devOn) " ✓" else " ✗",
                    fontSize = 10.sp, color = fg.copy(alpha = 0.60f),
                )
                Text(
                    text = stringResource(R.string.aurora_shizuku_wifiadb) +
                        (if (wifiOn) " ✓" else " ✗") + (port?.let { " · $it" } ?: ""),
                    fontSize = 10.sp, color = fg.copy(alpha = 0.60f),
                )
            }
            Text(
                text = "温度通道：$channel · 读到 $readCount 个节点" +
                    (if (AuroraShizuku.lastError.isNotBlank()) " · ${AuroraShizuku.lastError}" else ""),
                fontSize = 10.sp,
                color = if (readCount > 0) auroraAccentInk() else auroraAmberInk(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShizukuChip(stringResource(R.string.aurora_shizuku_request), true) {
                    if (!binder) {
                        if (!AuroraShizuku.openShizuku(context)) uriHandler.openUri(AuroraShizuku.SHIZUKU_DOWNLOAD)
                        Toast.makeText(context, R.string.aurora_shizuku_start_hint, Toast.LENGTH_LONG).show()
                    } else AuroraShizuku.requestPermission()
                    refresh++
                }
                ShizukuChip(stringResource(R.string.aurora_shizuku_open), false) {
                    if (!AuroraShizuku.openShizuku(context)) uriHandler.openUri(AuroraShizuku.SHIZUKU_DOWNLOAD)
                }
                ShizukuChip(stringResource(R.string.aurora_shizuku_devopts_open), false) {
                    AuroraShizuku.openAdbWifiPage(context)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShizukuChip(stringResource(R.string.aurora_shizuku_enable_wifi), false) {
                    scope.launch {
                        busy = true
                        val ok = AuroraShizuku.enableAdbWifi()
                        Toast.makeText(
                            context,
                            if (ok) R.string.aurora_shizuku_wifi_on else R.string.aurora_shizuku_wifi_fail,
                            Toast.LENGTH_SHORT,
                        ).show()
                        refresh++
                        busy = false
                    }
                }
                ShizukuChip(stringResource(R.string.aurora_shizuku_resample), false) {
                    AuroraDeviceMonitor.refreshNow()
                    Toast.makeText(context, R.string.aurora_shizuku_resampled, Toast.LENGTH_SHORT).show()
                    refresh++
                }
                ShizukuChip(
                    if (expanded) stringResource(R.string.aurora_hide_collapse)
                    else stringResource(R.string.aurora_shizuku_steps), false
                ) { expanded = !expanded }
                ShizukuChip("自测节点", false) {
                    scope.launch { busy = true; diag = AuroraShizuku.diagnose(); busy = false }
                }
            }
            if (diag.isNotBlank()) {
                Text(text = diag, fontSize = 9.sp, color = fg.copy(alpha = 0.62f))
            }
            if (expanded) {
                Spacer(Modifier.height(2.dp))
                for (s in listOf(
                    R.string.aurora_shizuku_step1, R.string.aurora_shizuku_step2,
                    R.string.aurora_shizuku_step3, R.string.aurora_shizuku_step4,
                    R.string.aurora_shizuku_step5,
                )) {
                    Text(
                        text = stringResource(s), fontSize = 10.sp,
                        color = fg.copy(alpha = 0.66f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.aurora_shizuku_boundary),
                    fontSize = 10.sp,
                    color = auroraAmberInk(),
                )
            }
            if (busy) Text(text = "…", fontSize = 11.sp, color = auroraAccentInk())
        }
    }
}

@Composable
private fun ShizukuChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF58CDE4)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.30f), Color(0xFF8E9CFF).copy(alpha = 0.22f))
                )
                else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else fg.copy(alpha = 0.85f))
    }
}
