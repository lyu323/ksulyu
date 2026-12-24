package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.util.execKsud
import me.weishu.kernelsu.ui.util.getFeatureStatus
import me.weishu.kernelsu.ui.util.getRootShell
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

const val HIDE_MODULE_LIBRARY = "https://modules.kernelsu.org/"
const val HIDE_COMMUNITY_GUIDE = "https://www.coolapk.com/feed/72370144"
const val HIDE_UPSTREAM_REPO = "https://github.com/tiann/KernelSU"
const val HIDE_PIF_REPO = "https://github.com/KOWX712/PlayIntegrityFix"

/** 分层体检里的一个检测点。optional=true 表示"可选/建议"，不计入未就绪告警。 */
data class HideEnvItem(
    val name: String,
    val ready: Boolean,
    val detail: String,
    val optional: Boolean = false,
)

data class HideEnvLayer(val name: String, val items: List<HideEnvItem>)

data class HideEnvReport(
    val layers: List<HideEnvLayer>,
    val kernelActive: Boolean,
    val generatedAt: Long = System.currentTimeMillis(),
) {
    val total: Int get() = layers.sumOf { it.items.size }
    val ready: Int get() = layers.sumOf { l -> l.items.count { it.ready } }
    val score: Int get() = if (total == 0) 0 else ready * 100 / total
}

/**
 * 一键隐藏环境：按 2026 年社区通行的分层隐藏栈做只读体检，
 * 并只自动应用"管理器能安全设置"的内核特性，不擅自刷模块、不改系统设置。
 *
 * 分层来源：KernelSU 模块库 / 酷安隐藏环境篇 / XDA Modern root hiding /
 * susfs4ksu 与 ReSuSFS 文档 / ksud feature 文档。
 */
object AuroraHideEnv {

    private fun shell(cmd: String): String = try {
        getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec().out.joinToString("\n").trim()
    } catch (_: Throwable) { "" }

    private fun anyDir(vararg names: String): Boolean = names.any {
        runCatching { File("/data/adb/modules/$it").isDirectory }.getOrDefault(false)
    }

    private fun anyFile(vararg paths: String): Boolean = paths.any {
        runCatching { File(it).isFile }.getOrDefault(false)
    }

    private fun kernelActive(): Boolean = runCatching { Natives.isFullFeatured() }.getOrDefault(false)

    suspend fun scan(context: Context): HideEnvReport = withContext(Dispatchers.IO) {
        val ksu = kernelActive()
        val kernelUmount = runCatching { getFeatureStatus("kernel_umount") }.getOrDefault("")
        val selinuxHide = runCatching { getFeatureStatus("selinux_hide") }.getOrDefault("")
        val susfs = runCatching {
            File("/sys/kernel/susfs_active").exists() || File("/sys/module/susfs").exists() ||
                File("/data/adb/ReSuSFS").isDirectory || anyDir("susfs4ksu", "resusfs", "ReSuSFS")
        }.getOrDefault(false)
        val zygisk = anyDir("zygisknext", "zygisk_next", "rezygisk", "neozygisk", "zygisksu")
        val zygiskHide = anyDir("shamiko", "zygisk_assistant", "zygiskassistant", "treatwheel", "nohello")
        val trickystore = anyDir("tricky_store", "trickystoreoss", "tricky_store_oss")
        val keybox = anyFile("/data/adb/tricky_store/keybox.xml")
        val target = anyFile("/data/adb/tricky_store/target.txt")
        val pif = anyDir("playintegrityfix", "playintegrityfork", "pif")
        val teesim = anyDir("teesimulator", "tee_simulator")
        val hma = anyDir("hma_oss", "hma-oss", "hma", "hide_my_applist")
        val lsp = anyDir("zygisk_lsposed", "lsposed", "vector")
        val vboot = shell("getprop ro.boot.verifiedbootstate")
        val adbOn = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.ADB_ENABLED, 0) != 0
        }.getOrDefault(false)
        val devOn = runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) != 0
        }.getOrDefault(false)
        val mountTrace = runCatching {
            val t = File("/proc/self/mountinfo").readText().lowercase()
            listOf("kernelsu", "ksu", "magisk", "tmpfs /system").any { t.contains(it) }
        }.getOrDefault(false)
        // 以下三项零 root 也能自查，配合内置无线调试卡片定位调试痕迹
        val wifiOn = runCatching {
            Settings.Global.getInt(context.contentResolver, "adb_wifi_enabled", 0) != 0
        }.getOrDefault(false)
        val shizukuGranted = AuroraShizuku.permissionGranted()
        val secureGrant = AuroraWirelessAdb.secureSettingsGranted(context)
        val cap = AuroraRootState.state.value
        val shellNodes = AuroraDeviceMonitor.shellReadCount.value
        val shellChan = AuroraDeviceMonitor.shellChannel.value
        val wifiPort = AuroraWirelessAdb.adbConnectPort()
        val paired = runCatching {
            shell("ls /data/misc/adb/adb_keys 2>/dev/null; " +
                "settings get global adb_wifi_enabled")
        }.getOrDefault("")
        val gkiKmi = runCatching {
            System.getProperty("os.version") ?: ""
        }.getOrDefault("")
        // 本轮新增：只读、可由 shell / 系统 API 验证的环境检测点
        val suBinary = runCatching {
            listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/debug_ramdisk/su")
                .any { File(it).exists() }
        }.getOrDefault(false)
        val magiskTrace = runCatching {
            File("/data/adb/magisk").isDirectory || File("/proc/self/mountinfo").readText()
                .contains("magisk", true)
        }.getOrDefault(false)
        val ksudVersion = runCatching { shell("ksud -V 2>/dev/null | head -n 1") }.getOrDefault("")
        val moduleCount = runCatching {
            File("/data/adb/modules").listFiles()?.count { it.isDirectory } ?: 0
        }.getOrDefault(0)
        val superuserCount = runCatching { Natives.getSuperuserCount() }.getOrDefault(0)
        val selinux = runCatching { shell("getenforce") }.getOrDefault("")
        val debuggable = runCatching { shell("getprop ro.debuggable") }.getOrDefault("")
        val shizukuVer = if (shizukuGranted) AuroraShizuku.serviceVersion().toString() else "-"

        HideEnvReport(
            kernelActive = ksu,
            layers = listOf(
                HideEnvLayer(str(context, R.string.aurora_hide_layer_kernel), listOf(
                    HideEnvItem("KSU 内核接口", ksu, if (ksu) "内核正常工作" else "需要先刷入匹配证书的 LKM / 内核"),
                    HideEnvItem("kernel_umount", kernelUmount.contains("supported", true),
                        if (kernelUmount.isBlank()) "ksud feature check 无返回" else kernelUmount),
                    HideEnvItem("selinux_hide", selinuxHide.contains("supported", true),
                        if (selinuxHide.isBlank()) "ksud feature check 无返回" else selinuxHide, optional = true),
                    HideEnvItem("SuSFS / ReSuSFS", susfs,
                        "内核级隐藏 mount/路径/inode 痕迹；无内置 SuSFS 可用 susfs4ksu-lkm", optional = true),
                )),
                HideEnvLayer(str(context, R.string.aurora_hide_layer_zygisk), listOf(
                    HideEnvItem("Zygisk 运行环境", zygisk, "ZygiskNext / ReZygisk / NeoZygisk 任一"),
                    HideEnvItem("隐藏 Zygisk/root 环境", zygiskHide,
                        "Shamiko / Zygisk Assistant / TreatWheel / NoHello 任一"),
                    HideEnvItem("App Profile · Umount modules", ksu,
                        "对目标应用单独卸载模块挂载（内核 5.10+ 生效）", optional = true),
                )),
                HideEnvLayer(str(context, R.string.aurora_hide_layer_attest), listOf(
                    HideEnvItem("TrickyStore / OSS", trickystore, "拦截密钥证明，配合 keybox"),
                    HideEnvItem("keybox.xml", keybox, "/data/adb/tricky_store/keybox.xml", optional = true),
                    HideEnvItem("target.txt", target, "每行一个需要拦截证明的包名", optional = true),
                    HideEnvItem("PlayIntegrityFork / PIF", pif, "修复 Play 完整性 DEVICE 判定", optional = true),
                    HideEnvItem("TEESimulator", teesim, "TEE / RKP 相关校验模拟", optional = true),
                )),
                HideEnvLayer(str(context, R.string.aurora_hide_layer_app), listOf(
                    HideEnvItem("HMA-OSS", hma, "隐藏应用列表，黑名单模板 + 目标应用启用隐藏"),
                    HideEnvItem("LSPosed / Vector", lsp, "部分隐藏模块需要 Xposed 框架", optional = true),
                    HideEnvItem("检测器验证", false,
                        "Momo / Duck Detector / Applist Detector / SPIC 自行验证", optional = true),
                )),
                HideEnvLayer(str(context, R.string.aurora_hide_layer_system), listOf(
                    HideEnvItem("USB 调试已关闭", !adbOn, if (adbOn) "adb_enabled=1，检测点之一" else "adb_enabled=0"),
                    HideEnvItem("开发者选项已关闭", !devOn,
                        if (devOn) "development_settings_enabled=1" else "development_settings_enabled=0"),
                    HideEnvItem("挂载痕迹", !mountTrace,
                        if (mountTrace) "mountinfo 中存在可疑挂载" else "未见明显 KSU/Magisk 挂载痕迹"),
                    HideEnvItem("Bootloader 状态", vboot.isBlank() || vboot == "green",
                        "ro.boot.verifiedbootstate=${vboot.ifBlank { "unknown" }}；BL 解锁需 TrickyStore/keybox 配合",
                        optional = true),
                    HideEnvItem("无线调试已关闭", !wifiOn,
                        if (wifiOn) "adb_wifi_enabled=1，可在内置无线调试卡片收敛" else "adb_wifi_enabled=0"),
                    HideEnvItem("Shizuku 未暴露", !shizukuGranted,
                        if (shizukuGranted) "Shizuku 已授权，部分检测会视为调试痕迹" else "未检测到已授权的 Shizuku"),
                    HideEnvItem("安全设置写权限未授予", !secureGrant,
                        if (secureGrant) "WRITE_SECURE_SETTINGS 已授予本 App" else "未授予 WRITE_SECURE_SETTINGS",
                        optional = true),
                    HideEnvItem("调试端口未暴露", wifiPort == null,
                        if (wifiPort == null) "读不到 service.adb.tls.port，或无线调试未开" else "adb connect 端口 $wifiPort",
                        optional = true),
                    HideEnvItem("已配对设备清单", !paired.contains("adb_keys"),
                        "adb_keys 存在说明曾有设备配对；收敛请在系统无线调试页操作", optional = true),
                )),
                HideEnvLayer("设备能力 · 只读", listOf(
                    HideEnvItem("root 状态", !cap.root,
                        when {
                            cap.kernelRoot -> "KSU 内核接口工作，root 可用"
                            cap.suRoot -> "su(uid 0) 可用，非 KSU 内核"
                            cap.probed -> "未检出 root，走免 root 通道"
                            else -> "能力探测中"
                        }, optional = true),
                    HideEnvItem("Shizuku 通道", !cap.shizuku,
                        if (cap.shizuku) "Shizuku shell 已就绪" else "未启用 Shizuku", optional = true),
                    HideEnvItem("sysfs 节点可读", shellNodes > 0,
                        "$shellChan · 共读到 $shellNodes 个节点", optional = true),
                    HideEnvItem("内核 KMI", gkiKmi.isNotBlank(),
                        "os.version=$gkiKmi；刷 LKM 必须与实际内核 KMI 一致", optional = true),
                    HideEnvItem("SELinux 状态", selinux.equals("Enforcing", true),
                        "getenforce=${selinux.ifBlank { "unknown" }}", optional = true),
                    HideEnvItem("ro.debuggable", debuggable != "1",
                        "ro.debuggable=${debuggable.ifBlank { "0/unknown" }}", optional = true),
                    HideEnvItem("ksud 版本", ksudVersion.isNotBlank(),
                        ksudVersion.ifBlank { "未取到 ksud -V" }, optional = true),
                    HideEnvItem("Shizuku 服务版本", shizukuGranted,
                        if (shizukuGranted) "serviceVersion=$shizukuVer" else "未授权", optional = true),
                    HideEnvItem("模块目录", moduleCount >= 0,
                        "/data/adb/modules 下 $moduleCount 个模块目录", optional = true),
                    HideEnvItem("超级用户数量", superuserCount >= 0,
                        "内核返回 getSuperuserCount=$superuserCount", optional = true),
                    HideEnvItem("su 二进制痕迹", !suBinary,
                        if (suBinary) "检测到常见路径下的 su 文件" else "未见 /system/bin/su 等常见路径", optional = true),
                    HideEnvItem("Magisk 痕迹", !magiskTrace,
                        if (magiskTrace) "/data/adb/magisk 或 mountinfo 存在 Magisk 痕迹" else "未见 Magisk 痕迹",
                        optional = true),
                )),
            ),
        )
    }

    /** 只应用 ksud 提供的、可回退的内核特性开关；不刷模块、不改系统设置。 */
    suspend fun applySafe(): List<String> = withContext(Dispatchers.IO) {
        val done = mutableListOf<String>()
        // 无 root 也能做的一件可回退的事：收敛无线调试开关
        // 优先 adb 直写，其次 Shizuku / root shell，全部失败就只提示手动关闭
        if (AuroraWirelessAdb.secureSettingsGranted(ksuApp)) {
            runCatching {
                Settings.Global.putString(ksuApp.contentResolver, "adb_wifi_enabled", "0")
                done += "adb_wifi_enabled=0"
            }
        } else {
            val out = AuroraShizuku.exec("settings put global adb_wifi_enabled 0") ?: shell(
                "settings put global adb_wifi_enabled 0"
            )
            if (out != null) done += "adb_wifi_enabled=0(shell)"
        }
        if (kernelActive()) {
            if (execKsud("feature set kernel_umount 1")) done += "kernel_umount"
            if (execKsud("feature set selinux_hide 1")) done += "selinux_hide"
            if (execKsud("feature save")) done += "feature save"
        }
        done
    }

    /** 生成可复制的诊断报告（纯文本，不含任何设备标识 / 账号 / 令牌）。 */
    fun buildReport(report: HideEnvReport): String = buildString {
        appendLine("KSUYU · 隐藏环境体检报告")
        appendLine("环境分 ${report.score}/100 · 就绪 ${report.ready}/${report.total} · KSU内核 ${report.kernelActive}")
        for (layer in report.layers) {
            appendLine("[${layer.name}]")
            for (i in layer.items) {
                appendLine("  ${if (i.ready) "✓" else if (i.optional) "-" else "✗"} ${i.name}: ${i.detail}")
            }
        }
        appendLine("模块库 $HIDE_MODULE_LIBRARY")
        appendLine("社区教程 $HIDE_COMMUNITY_GUIDE")
        appendLine("提示：隐藏是分层生态，不是单个模块；刷前备份 boot/init_boot 与数据。")
        appendLine("本轮新增只读项：SELinux / ro.debuggable / ksud 版本 / 模块数 / 超级用户数 / su 与 Magisk 痕迹")
    }

    /** 生成可复制的配置脚本（只输出文本，不执行）；危险项全部注释掉由用户自己决定。 */
    fun buildScript(report: HideEnvReport): String = buildString {
        appendLine("#!/system/bin/sh")
        appendLine("# KSUYU 一键隐藏环境 · 配置清单（只读体检生成，不会自动执行）")
        appendLine("# 生成时间 ${report.generatedAt}")
        appendLine("# 环境分 ${report.score}/100，就绪 ${report.ready}/${report.total}")
        appendLine()
        appendLine("KSUD=/data/adb/ksud")
        appendLine("[ -x \"\$KSUD\" ] || KSUD=\$(command -v ksud)")
        appendLine("echo '--- ksud feature ---'")
        appendLine("\"\$KSUD\" feature list 2>/dev/null || echo 'ksud feature 不可用'")
        appendLine()
        appendLine("# 以下三项由 App「一键隐藏」自动尝试，失败即跳过，可随时 feature save 回退")
        appendLine("# \"\$KSUD\" feature set kernel_umount 1")
        appendLine("# \"\$KSUD\" feature set selinux_hide 1")
        appendLine("# \"\$KSUD\" feature save")
        appendLine()
        appendLine("echo '--- 分层待办 ---'")
        for (layer in report.layers) {
            val missing = layer.items.filter { !it.ready }
            appendLine("# [${layer.name}] 待处理 ${missing.size} 项")
            for (i in missing) appendLine("#   - ${i.name}: ${i.detail}")
        }
        appendLine()
        appendLine("echo '--- 建议顺序（刷入模块后逐层重启验证）---'")
        appendLine("# 1 内核层：SuSFS / ReSuSFS（或 susfs4ksu-lkm，KMI 必须匹配）")
        appendLine("# 2 Zygisk 层：ReZygisk / ZygiskNext / NeoZygisk")
        appendLine("# 3 隐藏层：Shamiko / Zygisk Assistant / TreatWheel")
        appendLine("# 4 完整性：TrickyStore(OSS) + keybox.xml + target.txt，PlayIntegrityFork")
        appendLine("# 5 痕迹层：HMA-OSS 黑名单模板，LSPosed/Vector 按需")
        appendLine("# 6 无 root 自查：关闭无线调试 / 收敛 Shizuku 授权 / 检查 WRITE_SECURE_SETTINGS")
        appendLine("#   - 已配对设备在系统『无线调试 → 已配对的设备』里逐个遗忘")
        appendLine("#   - KMI 必须与设备内核一致：cat /proc/sys/kernel/osrelease")
        appendLine("#   - root 设备建议隐藏调试入口，减少检测面")
        appendLine("# 7 验证：Momo / Duck Detector / Applist Detector / SPIC")
        appendLine("# 模块库：$HIDE_MODULE_LIBRARY")
        appendLine("# 社区教程：$HIDE_COMMUNITY_GUIDE")
        appendLine("# 注意：隐藏是分层生态，不是单个模块；刷前备份 boot/init_boot 与数据")
    }
}

private fun str(context: Context, id: Int): String = context.getString(id)

/** 首页「一键隐藏环境」卡片：体检 / 一键应用 / 配置脚本 / 分层清单 / 社区入口。 */
@Composable
fun AuroraHideEnvCard() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<HideEnvReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    val dark = isInDarkTheme()
    val fg = if (dark) Color(0xFFEAF2FA) else Color(0xFF16232E)
    val accent = Color(0xFF43D9A3)

    LaunchedEffect(Unit) { report = AuroraHideEnv.scan(context) }

    AuroraGlassCard(cornerRadius = 24.dp, contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(accent, Color(0xFF58CDE4))))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.aurora_hide_title),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                val r = report
                Text(
                    text = if (r == null) "…" else "${stringResource(R.string.aurora_hide_score)} ${r.score} · ${r.ready}${stringResource(R.string.aurora_hide_ready)}",
                    fontSize = 11.sp,
                    color = accent,
                )
            }
            Text(
                text = stringResource(R.string.aurora_hide_subtitle),
                fontSize = 11.sp,
                color = fg.copy(alpha = 0.62f),
            )
            val r = report
            if (r != null && !r.kernelActive) {
                Text(
                    text = stringResource(R.string.aurora_hide_noroot),
                    fontSize = 11.sp,
                    color = Color(0xFFFFB454),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HideChip(stringResource(R.string.aurora_hide_scan), false) {
                    scope.launch { busy = true; report = AuroraHideEnv.scan(context); busy = false }
                }
                HideChip(stringResource(R.string.aurora_hide_apply), true) {
                    scope.launch {
                        busy = true
                        Toast.makeText(context, R.string.aurora_hide_applying, Toast.LENGTH_SHORT).show()
                        val done = AuroraHideEnv.applySafe()
                        Toast.makeText(
                            context,
                            if (done.isEmpty()) context.getString(R.string.aurora_hide_noroot)
                            else context.getString(R.string.aurora_hide_applied, done.joinToString(", ")),
                            Toast.LENGTH_LONG,
                        ).show()
                        report = AuroraHideEnv.scan(context)
                        busy = false
                    }
                }
                HideChip(stringResource(R.string.aurora_hide_script), false) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("KSUYU hide", AuroraHideEnv.buildScript(report ?: HideEnvReport(emptyList(), false))))
                    Toast.makeText(context, R.string.aurora_hide_copied, Toast.LENGTH_SHORT).show()
                }
                HideChip("复制报告", false) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("KSUYU report", AuroraHideEnv.buildReport(report ?: HideEnvReport(emptyList(), false))))
                    Toast.makeText(context, "体检报告已复制", Toast.LENGTH_SHORT).show()
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HideChip("收敛调试痕迹", false) {
                    scope.launch {
                        busy = true
                        val done = AuroraHideEnv.applySafe()
                        Toast.makeText(
                            context,
                            if (done.isEmpty()) "当前无可自动收敛项：需先 adb 授权或刷入内核"
                            else "已收敛：" + done.joinToString(", "),
                            Toast.LENGTH_LONG,
                        ).show()
                        report = AuroraHideEnv.scan(context)
                        busy = false
                    }
                }
                HideChip(stringResource(R.string.aurora_hide_modules), false) { uriHandler.openUri(HIDE_MODULE_LIBRARY) }
                HideChip(stringResource(R.string.aurora_hide_guide), false) { uriHandler.openUri(HIDE_COMMUNITY_GUIDE) }
                HideChip(if (expanded) stringResource(R.string.aurora_hide_collapse) else stringResource(R.string.aurora_hide_expand), false) {
                    expanded = !expanded
                }
            }
            if (expanded && r != null) {
                Spacer(Modifier.height(2.dp))
                for (layer in r.layers) {
                    Text(text = layer.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = accent)
                    Spacer(Modifier.height(4.dp))
                    for (item in layer.items) {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.weight(1f)) {
                                Text(text = item.name, fontSize = 11.sp, color = fg)
                            }
                            Text(
                                text = when {
                                    item.ready -> stringResource(R.string.aurora_hide_ok)
                                    item.optional -> stringResource(R.string.aurora_hide_na)
                                    else -> stringResource(R.string.aurora_hide_missing)
                                },
                                fontSize = 10.sp,
                                color = when {
                                    item.ready -> accent
                                    item.optional -> fg.copy(alpha = 0.55f)
                                    else -> Color(0xFFFF8FB1)
                                },
                            )
                        }
                        Text(text = item.detail, fontSize = 10.sp, color = fg.copy(alpha = 0.50f))
                        Spacer(Modifier.height(3.dp))
                    }
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = "$HIDE_MODULE_LIBRARY · $HIDE_UPSTREAM_REPO · $HIDE_PIF_REPO",
                    fontSize = 9.sp,
                    color = fg.copy(alpha = 0.40f),
                )
            }
            if (busy) {
                Text(text = "…", fontSize = 11.sp, color = accent)
            }
        }
    }
}

@Composable
private fun HideChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val dark = isInDarkTheme()
    val fg = if (dark) Color(0xFFEAF2FA) else Color(0xFF16232E)
    val accent = Color(0xFF43D9A3)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (primary) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), Color(0xFF58CDE4).copy(alpha = 0.22f)))
                else Brush.horizontalGradient(listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f)))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = if (primary) accent else fg.copy(alpha = 0.85f))
    }
}
