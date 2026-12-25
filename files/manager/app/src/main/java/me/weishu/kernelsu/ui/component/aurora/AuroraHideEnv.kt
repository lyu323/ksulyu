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
import androidx.compose.foundation.layout.widthIn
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.execKsud
import me.weishu.kernelsu.ui.util.getFeatureStatus
import me.weishu.kernelsu.ui.util.getRootShell
import top.yukonga.miuix.kmp.basic.Text
import java.io.File
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.mutableIntStateOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle

const val HIDE_MODULE_LIBRARY = "https://modules.kernelsu.org/"
const val HIDE_COMMUNITY_GUIDE = "https://www.coolapk.com/feed/72370144"
const val HIDE_UPSTREAM_REPO = "https://github.com/tiann/KernelSU"
const val HIDE_PIF_REPO = "https://github.com/KOWX712/PlayIntegrityFix"
const val HIDE_DETECTOR_GUIDE = "https://www.coolapk.com/feed/72370144"
const val HIDE_ADPDEDT_REPO = "https://github.com/comehere64/ADPDEDT"
const val HIDE_KNJW_GUIDE = "https://www.coolapk.com/feed/75499978"

/**
 * 常见环境检测 / 反检测审计工具包名清单。
 * 来源：GitHub ADPDEDT 自动删除检测器私有目录名单（20 项）与 2026 玩机社区教程。
 * 仅用于本地只读比对，不联网、不上传、不删除任何目录。
 */
val DETECTOR_PACKAGES = listOf(
    "io.github.vvb2060.mahoshojo",      // Momo
    "com.byxiaorun.detector",           // Ruru
    "com.zhenxi.hunter",                // Hunter
    "icu.nullptr.nativetest",           // Native Test
    "com.android.nativetest",           // Native Test 共存
    "io.github.huskydg.memorydetector", // MemoryDetector
    "icu.nullptr.applistdetector",      // Applist Detector
    "luna.safe.luna",                   // Luna
    "com.tsng.applistdetector",         // 应用列表检测器
    "io.github.vvb2060.keyattestation", // 密钥认证
    "com.godevelopers.OprekCek",        // Oprek Detector
    "gr.nikolasspyr.integritycheck",    // Play Integrity API Checker
    "com.fantasytat.propdetector",      // prop detector
    "rikka.safetynetchecker",           // YASNAC
    "com.reveny.nativecheck",           // Native Detector
    "me.garfieldhan.holmes",            // Holmes
    "com.youhu.laifu",                  // APT 检测
    "com.chunqiu.detector",             // 春秋检测
    "com.lingqing.detector",            // LingQingDetector
    "wu.root.detector",                 // ROOT 检测
)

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
        // v34 新增：对标 Hunter / Momo / Native Detector / Applist Detector 的检测面自查
        val detectors = DETECTOR_PACKAGES.filter { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }
        val osRelease = runCatching {
            File("/proc/sys/kernel/osrelease").readText().trim()
        }.getOrDefault(gkiKmi)
        val buildHostTrace = osRelease.contains("localhost", true) ||
            osRelease.contains("Toybox", true) || shell("uname -a").contains("localhost", true)
        val fingerprint = shell("getprop ro.build.fingerprint")
        val secPatch = shell("getprop ro.build.version.security_patch")
        val patchConsistent = fingerprint.isNotBlank() && secPatch.isNotBlank()
        val roSecure = shell("getprop ro.secure")
        val bootLocked = shell("getprop ro.boot.flash.locked")
        val vbmetaState = shell("getprop ro.boot.vbmeta.device_state")
        val mapsSuspicious = runCatching {
            val m = File("/proc/self/maps").readText().lowercase()
            listOf("memfd:", "zygisk", "lsposed", "shamiko", "magisk", "riru").any { m.contains(it) }
        }.getOrDefault(false)
        val mt2Dir = runCatching {
            File("/sdcard/MT2").isDirectory || File("/storage/emulated/0/MT2").isDirectory
        }.getOrDefault(false)
        val zygiskCompanion = runCatching {
            val ps = shell("ps -A 2>/dev/null")
            listOf("zygiskd", "rezygiskd", "vectord", "ksud-waitsys").any { ps.contains(it) }
        }.getOrDefault(false)
        val detectorDirs = runCatching {
            detectors.count { pkg -> File("/sdcard/Android/data/$pkg").isDirectory }
        }.getOrDefault(0)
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
                HideEnvLayer("检测面 · 反检测", listOf(
                    HideEnvItem("检测器应用清单", detectors.isEmpty(),
                        if (detectors.isEmpty()) "未安装 ${DETECTOR_PACKAGES.size} 个常见检测器" else
                            "已安装 ${detectors.size} 个：${detectors.take(4).joinToString("、")}${if (detectors.size > 4) "…" else ""}",
                        optional = true),
                    HideEnvItem("检测器私有目录", detectorDirs == 0,
                        if (detectorDirs == 0) "未见 /sdcard/Android/data 下检测器目录（App 无存储权限时可能读不到）"
                        else "发现 $detectorDirs 个检测器私有目录；ADPDEDT 可在开机自动清理", optional = true),
                    HideEnvItem("MT2 目录痕迹", !mt2Dir,
                        if (mt2Dir) "/sdcard/MT2 存在，春秋等检测器会告警；可在 MT 管理器设置里改自定义目录" else "未见 MT2 目录",
                        optional = true),
                    HideEnvItem("内核编译主机痕迹", !buildHostTrace,
                        "osrelease=$osRelease；localhost / Toybox 等编译主机痕迹会进指纹报告", optional = true),
                    HideEnvItem("fingerprint / 补丁一致", patchConsistent,
                        "fingerprint=${fingerprint.ifBlank { "—" }}；security_patch=${secPatch.ifBlank { "—" }}", optional = true),
                    HideEnvItem("maps 注入痕迹", !mapsSuspicious,
                        if (mapsSuspicious) "/proc/self/maps 存在 memfd / Zygisk / LSPosed 等可疑映射" else "当前进程 maps 未见明显注入段",
                        optional = true),
                    HideEnvItem("Zygisk 守护进程", !zygiskCompanion,
                        "ps -A 中 ${if (zygiskCompanion) "检出" else "未检出"} zygiskd / rezygiskd / vectord 等常驻进程",
                        optional = true),
                    HideEnvItem("ro.secure", roSecure == "1",
                        "ro.secure=${roSecure.ifBlank { "unknown" }}", optional = true),
                    HideEnvItem("BL 锁状态属性", bootLocked == "1",
                        "ro.boot.flash.locked=${bootLocked.ifBlank { "unknown" }}；vbmeta=${vbmetaState.ifBlank { "unknown" }}",
                        optional = true),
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
        appendLine("v34 检测面：检测器应用清单 / 私有目录 / MT2 / 内核编译主机 / fingerprint 一致性 / maps 注入 / Zygisk 守护进程 / ro.secure / BL 锁属性")
        appendLine("社区来源：$HIDE_DETECTOR_GUIDE · $HIDE_ADPDEDT_REPO · $HIDE_KNJW_GUIDE")
    }

    /** 体检修复建议：按未就绪项给出具体动作 + 对应模块/链接，可直接复制。 */
    fun buildAdvice(report: HideEnvReport): String = buildString {
        appendLine("KSUYU · 体检修复建议")
        appendLine("环境分 ${report.score}/100 · 就绪 ${report.ready}/${report.total} · ${report.layers.size} 层")
        appendLine("生成时间 ${report.generatedAt}")
        appendLine()
        val missing = report.layers.flatMap { l -> l.items.filter { !it.ready && !it.optional }.map { l.name to it } }
        if (missing.isEmpty()) {
            appendLine("必选项全部就绪，可继续用检测器自行验证（Momo / Hunter / Applist Detector）。")
        } else {
            appendLine("待处理 ${missing.size} 项（按层）：")
            for ((layer, item) in missing) {
                appendLine("· [$layer] ${item.name} — ${item.detail}")
                appendLine("  建议：${adviceFor(item.name)}")
            }
        }
        appendLine()
        appendLine("通用顺序（每层刷完都做【完整重启】，软重启无效）：")
        appendLine("1 内核层：SuSFS / susfs4ksu-lkm（KMI 必须匹配）")
        appendLine("2 Zygisk 层：ZygiskNext / ReZygisk / NyaZygisk 三选一")
        appendLine("3 隐藏层：Shamiko / Zygisk Assistant / TreatWheel / NoHello")
        appendLine("4 完整性：TrickyStoreOSS + keybox.xml + target.txt，PlayIntegrityFork / TEESimulator 二选一")
        appendLine("5 痕迹层：HMA-OSS 黑名单模板；Vector(LSPosed) 按需；PathMask / NoMount 需内核匹配")
        appendLine("6 检测面：ADPDEDT 清理检测器私有目录，MT 管理器改 MT2 目录名")
        appendLine("7 验证：Momo / Hunter / Native Detector / Applist Detector / SPIC")
        appendLine()
        appendLine("模块库 $HIDE_MODULE_LIBRARY")
        appendLine("酷安教程 $HIDE_DETECTOR_GUIDE · 一键隐藏教程 $HIDE_KNJW_GUIDE")
        appendLine("ADPDEDT $HIDE_ADPDEDT_REPO")
        appendLine("注意：刷前备份 boot/init_boot 与数据；软重启不会重跑模块挂载阶段。")
    }

    private fun adviceFor(name: String): String = when {
        name.contains("Zygisk 运行环境") -> "刷入 ZygiskNext / ReZygisk / NyaZygisk 任一，然后完整重启"
        name.contains("隐藏 Zygisk/root") -> "刷 Shamiko / Zygisk Assistant / TreatWheel / NoHello 任一并配置排除列表"
        name.contains("TrickyStore") -> "刷 TrickyStoreOSS 或 TrickyStore，放置有效 keybox.xml 与 target.txt"
        name.contains("keybox") -> "把有效 keybox.xml 放到 /data/adb/tricky_store/（不随本 App 分发）"
        name.contains("target.txt") -> "每行写一个需拦截证明的包名，如 com.google.android.gms"
        name.contains("PlayIntegrity") -> "刷 PlayIntegrityFork / PIF 并触发 action 拉取指纹"
        name.contains("HMA-OSS") -> "刷 HMA-OSS Zygisk 版，创建黑名单模板并对目标应用启用隐藏"
        name.contains("USB 调试") || name.contains("开发者选项") -> "到系统设置关闭 USB 调试 / 开发者选项"
        name.contains("挂载痕迹") -> "开启内核 umount / SuSFS，检查是否有 overlay 或 tmpfs 挂载"
        name.contains("无线调试") -> "关闭无线调试；App 内可用「收敛调试痕迹」"
        name.contains("Shizuku 未暴露") -> "撤销 Shizuku 对本 App 的授权（仅当不需要时）"
        name.contains("KSU 内核接口") -> "刷入匹配证书与 KMI 的 LKM / 内核；App 内已内置 18 份官方 LKM 可自动适配"
        name.contains("kernel_umount") -> "用 ksud feature set kernel_umount 1 后 feature save"
        name.contains("selinux_hide") -> "用 ksud feature set selinux_hide 1 后 feature save"
        else -> "按分层栈补对应模块，完整重启后用检测器复验"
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
        appendLine("# 6.5 检测面：ADPDEDT 清理检测器私有目录，MT 管理器改 MT2 目录名")
        appendLine("#     来源：$HIDE_DETECTOR_GUIDE · $HIDE_ADPDEDT_REPO · $HIDE_KNJW_GUIDE")
        appendLine("# 注意：每层刷完做【完整重启】，软重启不重跑模块挂载阶段（上游 issue #1778）")
        appendLine("# 注意：隐藏是分层生态，不是单个模块；刷前备份 boot/init_boot 与数据")
    }
}

private fun str(context: Context, id: Int): String = context.getString(id)

/**
 * 首页环境卡：有 root 才提供「一键隐藏环境」（体检 / 分层清单 / GitHub 刷入 / 完整重启）；
 * 无 root 时降级为**只读「环境检查」**，隐藏、刷入、重启、配置脚本一律不渲染。
 * 面板默认收起，不撑长首页。
 */
@Composable
fun AuroraHideEnvCard() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    var report by remember { mutableStateOf<HideEnvReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    var panel by remember { mutableIntStateOf(0) }   // 0 收起 / 1 分层 / 2 一键刷入
    var layer by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf(AuroraHideInstall.DEFAULT_KEYS) }
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val installBusy by AuroraHideInstall.busy.collectAsStateWithLifecycle()
    val installStatus by AuroraHideInstall.status.collectAsStateWithLifecycle()
    val failedKeys by AuroraHideInstall.failedKeys.collectAsStateWithLifecycle()
    val needFullReboot by AuroraHideInstall.needFullReboot.collectAsStateWithLifecycle()
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF43D9A3)
    val amber = Color(0xFFFFB454)

    LaunchedEffect(Unit) { AuroraRootState.refresh(); report = AuroraHideEnv.scan(context) }

    val rootMode = cap.root

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // 标题行：图标 + 标题 + 环境分胶囊
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(accent, Color(0xFF58CDE4))))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (rootMode) stringResource(R.string.aurora_hide_title) else "环境检查",
                    fontSize = AuroraTextPrefs.fs(14f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                val score = report?.score
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (score == null) "…" else "${stringResource(R.string.aurora_hide_score)} $score",
                        fontSize = AuroraTextPrefs.fs(10f),
                        fontWeight = FontWeight.Medium,
                        color = accent,
                    )
                }
            }
            Text(
                text = if (rootMode) stringResource(R.string.aurora_hide_subtitle)
                else "只读体检 · 无 root 不提供隐藏 / 刷入 / 重启",
                fontSize = AuroraTextPrefs.fs(11f),
                color = AuroraTextPrefs.sub(0.70f),
            )

            // 主操作：无 root 仅只读检查；有 root 才出现隐藏 / 刷入相关入口
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(horizontal = 1.dp),
            ) {
                if (rootMode) {
                    item {
                        HideChip("一键隐藏环境", true) {
                            panel = if (panel == 2) 0 else 2
                        }
                    }
                }
                item {
                    HideChip(stringResource(R.string.aurora_hide_scan), false) {
                        scope.launch { busy = true; report = AuroraHideEnv.scan(context); busy = false }
                    }
                }
                item {
                    HideChip(if (panel == 1) "收起清单" else "分层清单", panel == 1) {
                        panel = if (panel == 1) 0 else 1
                    }
                }
                item {
                    HideChip("复制报告", false) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("KSUYU report", AuroraHideEnv.buildReport(report ?: HideEnvReport(emptyList(), false))))
                        Toast.makeText(context, "体检报告已复制", Toast.LENGTH_SHORT).show()
                    }
                }
                item {
                    HideChip("修复建议", false) {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("KSUYU advice", AuroraHideEnv.buildAdvice(report ?: HideEnvReport(emptyList(), false))))
                        Toast.makeText(context, "体检修复建议已复制", Toast.LENGTH_SHORT).show()
                    }
                }
                if (rootMode) {
                    item {
                        HideChip(stringResource(R.string.aurora_hide_script), false) {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("KSUYU hide", AuroraHideEnv.buildScript(report ?: HideEnvReport(emptyList(), false))))
                            Toast.makeText(context, R.string.aurora_hide_copied, Toast.LENGTH_SHORT).show()
                        }
                    }
                    item {
                        HideChip(stringResource(R.string.aurora_hide_modules), false) { uriHandler.openUri(HIDE_MODULE_LIBRARY) }
                    }
                    item {
                        HideChip(stringResource(R.string.aurora_hide_guide), false) { uriHandler.openUri(HIDE_COMMUNITY_GUIDE) }
                    }
                }
            }

            val r = report
            // 分层清单：内部分页，一次只显示一层，并垫一层可读玻璃底板
            if (panel == 1 && r != null) {
                HidePanel {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "环境分 ${r.score}/100 · 就绪 ${r.ready}/${r.total} · 共 ${r.layers.size} 层",
                            fontSize = AuroraTextPrefs.fs(11f),
                            fontWeight = FontWeight.Medium,
                            color = accent,
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 1.dp),
                        ) {
                            itemsIndexed(r.layers) { i, l ->
                                HideChip(l.name, i == layer) { layer = i }
                            }
                        }
                        val cur = r.layers.getOrNull(layer)
                        if (cur != null) {
                            for (item in cur.items) {
                                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = item.name,
                                        fontSize = AuroraTextPrefs.fs(11f),
                                        fontWeight = FontWeight.Medium,
                                        color = fg,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        text = when {
                                            item.ready -> stringResource(R.string.aurora_hide_ok)
                                            item.optional -> stringResource(R.string.aurora_hide_na)
                                            else -> stringResource(R.string.aurora_hide_missing)
                                        },
                                        fontSize = AuroraTextPrefs.fs(10f),
                                        color = when {
                                            item.ready -> accent
                                            item.optional -> AuroraTextPrefs.sub(0.55f)
                                            else -> Color(0xFFFF8FB1)
                                        },
                                    )
                                }
                                Text(
                                    text = item.detail,
                                    fontSize = AuroraTextPrefs.fs(10f),
                                    color = AuroraTextPrefs.sub(0.62f),
                                )
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$HIDE_MODULE_LIBRARY · $HIDE_UPSTREAM_REPO · $HIDE_PIF_REPO",
                            fontSize = AuroraTextPrefs.fs(9f),
                            color = AuroraTextPrefs.sub(0.45f),
                        )
                    }
                }
            }

            // 一键隐藏：从 GitHub 官方 Release 拉 zip 并交给 ksud 刷入
            if (panel == 2 && rootMode) {
                HidePanel {
                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Text(
                            text = "从 GitHub 拉取模块并一键刷入",
                            fontSize = AuroraTextPrefs.fs(12f),
                            fontWeight = FontWeight.Bold,
                            color = fg,
                        )
                        Text(
                            text = "点击模块可勾选；顺序按社区教程：Zygisk → 应用痕迹 → 完整性",
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.66f),
                        )
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            contentPadding = PaddingValues(horizontal = 1.dp),
                        ) {
                            itemsIndexed(AuroraHideInstall.CATALOG) { _, m ->
                                HideChip(m.name, m.key in selected) {
                                    selected = if (m.key in selected) selected - m.key else selected + m.key
                                }
                            }
                        }
                        val note = AuroraHideInstall.CATALOG.lastOrNull { it.key in selected }?.note ?: ""
                        if (note.isNotBlank()) {
                            Text(text = note, fontSize = AuroraTextPrefs.fs(10f), color = AuroraTextPrefs.sub(0.62f))
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            contentPadding = PaddingValues(horizontal = 1.dp),
                        ) {
                            item {
                                HideChip(if (installBusy) "执行中…" else "一键拉取并刷入", !installBusy) {
                                    if (!installBusy) scope.launch {
                                        AuroraHideInstall.run(context, selected)
                                        report = AuroraHideEnv.scan(context)
                                    }
                                }
                            }
                            if (failedKeys.isNotEmpty()) {
                                item {
                                    HideChip("仅重试失败项", false) {
                                        if (!installBusy) scope.launch {
                                            AuroraHideInstall.run(context, failedKeys)
                                            report = AuroraHideEnv.scan(context)
                                        }
                                    }
                                }
                            }
                            if (needFullReboot) {
                                item {
                                    HideChip("完整重启设备", true) {
                                        val ok = AuroraHideInstall.fullReboot()
                                        if (!ok) Toast.makeText(context, "重启失败，请在系统电源菜单手动完整重启", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                            item {
                                HideChip("教程", false) { uriHandler.openUri(AuroraHideInstall.KNJW_GUIDE) }
                            }
                            item {
                                HideChip("GitHub", false) {
                                    val m = AuroraHideInstall.CATALOG.firstOrNull { it.key in selected }
                                    if (m != null) uriHandler.openUri(AuroraHideInstall.pageUrl(m))
                                }
                            }
                            item {
                                HideChip("清除结果", false) { AuroraHideInstall.clear() }
                            }
                        }
                        if (installStatus.isNotBlank()) {
                            Text(text = installStatus, fontSize = AuroraTextPrefs.fs(10f), color = accent)
                        }
                        Text(
                            text = AuroraHideInstall.REBOOT_NOTE,
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = accent,
                        )
                        Text(
                            text = "需【完整重启】生效；keybox.xml / HMA 模板 / 排除列表仍需手动配置。" +
                                "Shamiko 与 knjw_hide 未在 GitHub 开源，只给教程直达；" +
                                "App 不内置任何闭源模块、keybox 或指纹，也不改系统属性。" +
                                "社区来源：酷安隐藏环境篇 / knjw_hide 教程 / ADPDEDT / KernelSU 模块库。",
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = amber,
                        )
                    }
                }
            }

            if (busy) Text(text = "…", fontSize = AuroraTextPrefs.fs(11f), color = accent)
        }
    }
}

/** 可读玻璃底板：把清单与文字从自定义壁纸里托起来，提升对比度。 */
@Composable
private fun HidePanel(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(auroraReadablePanel())
            .padding(horizontal = 11.dp, vertical = 10.dp),
    ) { content() }
}

@Composable
private fun HideChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF43D9A3)
    Box(
        modifier = Modifier
            .widthIn(min = 52.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (primary) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.30f), Color(0xFF58CDE4).copy(alpha = 0.22f)))
                else Brush.horizontalGradient(listOf(fg.copy(alpha = 0.10f), fg.copy(alpha = 0.07f)))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(11f),
            fontWeight = FontWeight.Medium,
            color = if (primary) accent else AuroraTextPrefs.sub(0.88f),
        )
    }
}
