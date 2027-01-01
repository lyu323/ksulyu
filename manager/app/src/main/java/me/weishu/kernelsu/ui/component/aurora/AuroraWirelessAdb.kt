package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.widget.Toast
import android.app.Notification
import android.graphics.drawable.Icon
import me.weishu.kernelsu.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import me.weishu.kernelsu.ui.util.getRootShell
import top.yukonga.miuix.kmp.basic.Text

/**
 * 内置无线调试：不依赖 Shizuku，也不需要 root。
 *
 * 大部分状态只读 Settings.Global 与 getprop，普通应用身份就能拿到；
 * 开启开关有四条通道，按可靠性依次降级：
 *   adb 一次性授予 WRITE_SECURE_SETTINGS 后的直写 → root shell → Shizuku → 本地 sh → 纯引导。
 * 即使 Shizuku 没装、起不来、被系统杀掉，开发者选项跳转、状态检测、端口读取、
 * 配对步骤与「复制授权命令」依旧全部可用。
 */
object AuroraWirelessAdb {
    const val PERMISSION = "android.permission.WRITE_SECURE_SETTINGS"
    private const val KEY_WIFI = "adb_wifi_enabled"

    /** 普通进程执行 sh，不提权；getprop / settings get 这类命令无需任何权限。 */
    fun shell(cmd: String): String? = try {
        val p = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
        val out = p.inputStream.bufferedReader().use { it.readText() }
        runCatching { p.waitFor() }
        runCatching { p.destroy() }
        out
    } catch (_: Throwable) { null }

    private fun rootShell(cmd: String): String = try {
        getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec().out.joinToString("\n")
    } catch (_: Throwable) { "" }

    /** 是否已被 adb 授予写安全设置的权限；授予一次后 App 可长期自洽使用。 */
    fun secureSettingsGranted(context: Context): Boolean = try {
        context.checkSelfPermission(PERMISSION) == android.content.pm.PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun devOptionsEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
    } catch (_: Throwable) { false }

    fun adbEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) != 0
    } catch (_: Throwable) { false }

    /** 读全局设置不需要权限，写才需要。 */
    fun adbWifiEnabled(context: Context): Boolean = try {
        Settings.Global.getInt(context.contentResolver, KEY_WIFI, 0) != 0
    } catch (_: Throwable) {
        shell("settings get global $KEY_WIFI")?.trim() == "1"
    }

    /** 无线调试端口；getprop 普通进程可读，不再只走 Shizuku。 */
    fun adbWifiPort(): String? = adbConnectPort()

    /**
     * `service.adb.tls.port` 是 connect 端口，不是配对端口。
     * 配对端口只在系统「使用配对码配对设备」弹窗里临时生成，普通 App 读不到也造不出来。
     */
    fun adbConnectPort(): String? {
        val cmd = "getprop service.adb.tls.port"
        // 普通进程往往读不到该属性；root shell → Shizuku → 本地 sh 三级兜底
        val candidates = listOf(
            { rootShell(cmd) },
            { AuroraShizuku.exec(cmd) },
            { shell(cmd) },
        )
        for (c in candidates) {
            val v = runCatching { c() }.getOrNull()
                ?.trim()?.takeIf { it.isNotBlank() && it != "0" }
            if (v != null) return v
        }
        return null
    }

    private const val CHANNEL = "ksuyu_wireless_pairing"
    private const val NOTI_ID = 0x5A32

    /** 通知栏配对助手：把状态、端口与三个操作放进常驻通知，不伪造配对码。 */
    fun showPairingNotification(context: Context): Boolean {
        if (context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) return false
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL) == null) {
                nm.createNotificationChannel(
                    NotificationChannel(CHANNEL, "无线调试配对助手", NotificationManager.IMPORTANCE_LOW)
                )
            }
            // 读不到时用占位符，绝不把「未读到」写进 adb connect 命令里
            val port = adbConnectPort() ?: "<调试端口>"
            val b = Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_launcher_monochrome)
                .setContentTitle("KSUYU · 无线调试配对助手")
                .setContentText("调试端口 $port · 配对码由系统弹窗生成，本 App 不会伪造")
                .setStyle(Notification.BigTextStyle().bigText(
                    "调试端口 $port\n" +
                        "① 开发者选项 → 无线调试 → 使用配对码配对设备（系统弹窗给出 6 位码与配对端口）\n" +
                        "② 电脑执行 adb pair <IP>:<配对端口> 输入配对码，再 adb connect <IP>:$port\n" +
                        "③ 执行卡片里的『复制授权命令』，之后 App 可自行开关与读取温度\n" +
                        "配对码由 Android 系统生成并显示，普通应用无法在通知栏自行激活或生成。"
                ))
                .setOngoing(true)
                .setAutoCancel(false)
            b.addAction(Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_launcher_monochrome),
                "打开无线调试设置", pi(context, 1)
            ).build())
            b.addAction(Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_launcher_monochrome),
                "复制授权命令", pi(context, 2)
            ).build())
            b.addAction(Notification.Action.Builder(
                Icon.createWithResource(context, R.drawable.ic_launcher_monochrome),
                "重新采样", pi(context, 3)
            ).build())
            nm.notify(NOTI_ID, b.build())
            true
        } catch (_: Throwable) { false }
    }

    private fun pi(context: Context, code: Int): PendingIntent {
        val action = when (code) {
            1 -> "ksuyu.openadbwifi"
            3 -> "ksuyu.reshample"
            else -> "ksuyu.copygrant"
        }
        val i = Intent(action).setPackage(context.packageName)
        return PendingIntent.getBroadcast(
            context, code, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun notificationReceiverAction(intent: Intent?, context: Context) {
        when (intent?.action) {
            "ksuyu.copygrant" -> copy(context, grantCommand(context), "授权命令")
            "ksuyu.reshample" -> AuroraDeviceMonitor.refreshNow()
            "ksuyu.openadbwifi" -> AuroraShizuku.openAdbWifiPage(context)
        }
    }


    /** 用电脑或另一台设备执行这条命令一次，之后 App 可自行开关无线调试。 */
    fun grantCommand(context: Context): String =
        "adb shell pm grant ${context.packageName} $PERMISSION"

    fun copy(context: Context, text: String, label: String) {
        try {
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText(label, text))
            Toast.makeText(context, "$label 已复制", Toast.LENGTH_SHORT).show()
        } catch (_: Throwable) { }
    }

    /** 当前能走到的最高级通道，用于界面如实展示能力来源。 */
    fun channel(context: Context): String = when {
        secureSettingsGranted(context) -> "直写安全设置"
        AuroraShizuku.permissionGranted() -> "Shizuku shell"
        else -> "只读 + 系统设置引导"
    }

    /**
     * 四通道开启无线调试：失败也不抛异常，返回false与原因，界面据此提示可复制的授权命令。
     */
    fun enableAdbWifi(context: Context): Pair<Boolean, String> {
        if (secureSettingsGranted(context)) {
            try {
                Settings.Global.putString(context.contentResolver, KEY_WIFI, "1")
                if (adbWifiEnabled(context)) return true to "直写安全设置"
            } catch (_: Throwable) { }
        }
        val root = rootShell("settings put global $KEY_WIFI 1; settings get global $KEY_WIFI")
        if (root.trim().endsWith("1")) return true to "root shell"
        val shizuku = AuroraShizuku.exec("settings put global $KEY_WIFI 1; settings get global $KEY_WIFI")
        if (shizuku?.trim()?.endsWith("1") == true) return true to "Shizuku shell"
        val local = shell("settings put global $KEY_WIFI 1; settings get global $KEY_WIFI")
        if (local?.trim()?.endsWith("1") == true) return true to "本地 sh"
        return false to "需一次性 adb 授权，或在开发者选项里手动打开"
    }
}

/** 首页「内置无线调试」卡片：Shizuku 不可用时仍然完整可用。 */
@Composable
fun AuroraWirelessAdbCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableIntStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf("") }
    val notiPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        result = if (ok && AuroraWirelessAdb.showPairingNotification(context))
            "配对助手已放到通知栏" else "通知权限未授予，可用卡片内按钮继续操作"
        refresh++
    }
    val fg = AuroraTextPrefs.fg()
    val mint = Color(0xFF43D9A3)
    val cyan = Color(0xFF58CDE4)

    // 触发重组以重新读取 Settings.Global，不注册任何监听器
    val stamp = refresh
    val devOn = AuroraWirelessAdb.devOptionsEnabled(context)
    val wifiOn = AuroraWirelessAdb.adbWifiEnabled(context)
    val granted = AuroraWirelessAdb.secureSettingsGranted(context)
    val port = if (wifiOn) AuroraWirelessAdb.adbWifiPort() else null
    val channel = AuroraWirelessAdb.channel(context)

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(mint, cyan)))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "内置无线调试",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (wifiOn) "已开启 · 免 Shizuku" else "不依赖 Shizuku",
                    fontSize = 11.sp,
                    color = if (wifiOn) auroraAccentInk() else auroraCyanInk(),
                )
            }
            Text(
                text = "没装 Shizuku 或服务起不来，也能查状态、读端口、跳设置并配对",
                fontSize = 11.sp,
                color = fg.copy(alpha = 0.62f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "开发者选项 " + (if (devOn) "✓" else "✗"),
                    fontSize = 10.sp, color = fg.copy(alpha = 0.60f),
                )
                Text(
                    text = "无线调试 " + (if (wifiOn) "✓" else "✗") +
                        (port?.let { " · $it" } ?: ""),
                    fontSize = 10.sp, color = fg.copy(alpha = 0.60f),
                )
            }
            Text(
                text = "当前通道：$channel" +
                    (if (granted) " · 已获 adb 授权" else " · 未获 adb 授权"),
                fontSize = 10.sp, color = if (granted) auroraAccentInk() else auroraAmberInk(),
            )
            // v69 文字密度：长说明默认只留首句，点「展开」看全文；功能按钮不收
            AuroraNoteText(
                text = "调试端口由 getprop service.adb.tls.port 经 root / Shizuku / 本地 sh 读取；" +
                    "这是 adb connect 端口，配对端口只在系统弹窗里临时生成。",
                fontSize = 10f,
                color = fg.copy(alpha = 0.72f),
            )
            if (stamp > 0 && result.isNotBlank()) {
                Text(text = result, fontSize = 10.sp, color = auroraAccentInk())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WChip("一键开启", true) {
                    scope.launch {
                        val (ok, msg) = AuroraWirelessAdb.enableAdbWifi(context)
                        result = if (ok) "已开启：$msg" else "未开启：$msg"
                        refresh++
                        AuroraDeviceMonitor.refreshNow()
                    }
                }
                WChip("无线调试设置", false) { AuroraShizuku.openAdbWifiPage(context) }
                WChip("复制授权命令", false) {
                    AuroraWirelessAdb.copy(context, AuroraWirelessAdb.grantCommand(context), "授权命令")
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WChip("刷新状态", false) { refresh++ }
                WChip("重新采样", false) {
                    AuroraDeviceMonitor.refreshNow()
                    refresh++
                }
                WChip(if (expanded) "收起步骤" else "配对步骤", false) { expanded = !expanded }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WChip("通知栏配对助手", true) {
                    result = if (AuroraWirelessAdb.showPairingNotification(context)) "配对助手已放到通知栏"
                        else "需要通知权限，正在申请"
                    if (result.contains("需要")) notiPerm.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    refresh++
                }
                WChip("配对入口", false) { AuroraShizuku.openAdbWifiPage(context) }
            }
            AuroraNoteText(
                text = "配对码由 Android 系统『使用配对码配对设备』弹窗生成，普通应用不能自己生成、" +
                    "不能替你输入，也不会凭空出现在通知栏；本助手只把状态、端口与操作放进通知栏。",
                fontSize = 10f,
                color = auroraAmberInk(),
            )
            if (expanded) {
                for (s in listOf(
                    "1 开发者选项 → 开启「无线调试」（本卡片可一键跳转）",
                    "2 点「使用配对码配对设备」，记下 6 位配对码与配对端口",
                    "3 电脑上执行 adb pair <手机IP>:<配对端口>，按提示输入配对码",
                    "4 再执行 adb connect <手机IP>:<调试端口>（端口见上方读数）",
                    "5 需要长久自洽时执行一次「复制授权命令」，之后 App 可自行开关",
                )) {
                    Text(text = s, fontSize = 10.sp, color = fg.copy(alpha = 0.70f))
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "边界：普通 App 不能自己输入配对码，配对必须在系统弹窗或电脑 adb 完成；" +
                        "未授予 WRITE_SECURE_SETTINGS 时，开关操作会降级为跳转系统设置，不会静默失败。",
                    fontSize = 10.sp, color = auroraAmberInk(),
                )
            }
        }
    }
}

@Composable
private fun WChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val cyan = Color(0xFF58CDE4)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(cyan.copy(alpha = 0.28f), Color(0xFF43D9A3).copy(alpha = 0.22f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else fg.copy(alpha = 0.85f),
        )
    }
}
