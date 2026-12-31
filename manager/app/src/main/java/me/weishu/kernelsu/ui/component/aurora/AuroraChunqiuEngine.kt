package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import android.os.Build
import android.provider.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.getRootShell
import java.io.File

/**
 * 春秋检测项词条驱动的环境自查引擎（新「一键隐藏环境」的诊断层）。
 *
 * 严格只读：所有探测都是 File / Settings.Global / Build / /proc 读取与
 * getprop / stat 查询，不 resetprop、不删目录、不改权限、不刷模块、不重启。
 * 本地自查结果与检测器实际结果不是同一判据，只用于**定位参考**；
 * 词条里标注「待补充 / 未知 / 侧信道」的项一律归为需复验，不伪造成命中。
 */
enum class ChunqiuStatus(val label: String) { HIT("命中"), SUSPECT("疑似"), CLEAR("本地未见"), UNKNOWN("需检测器复验") }

data class ChunqiuSignal(
    val key: String,
    val label: String,
    val hit: Boolean,
    val evidence: String,
    /** false = 间接/不稳定证据，只算「疑似」，不算命中。 */
    val reliable: Boolean = true,
)

data class ChunqiuAssessment(val entry: ChunqiuEntry, val status: ChunqiuStatus, val evidence: String)

data class ChunqiuReport(
    val items: List<ChunqiuAssessment>,
    val signals: List<ChunqiuSignal>,
    val device: ChunqiuDevice,
    val root: Boolean,
    val generatedAt: Long = System.currentTimeMillis(),
) {
    val hits: Int get() = items.count { it.status == ChunqiuStatus.HIT }
    val suspects: Int get() = items.count { it.status == ChunqiuStatus.SUSPECT }
    val unknown: Int get() = items.count { it.status == ChunqiuStatus.UNKNOWN }
    fun byCategory(cat: Int): List<ChunqiuAssessment> = items.filter { it.entry.category == cat }
}

object AuroraChunqiuEngine {

    /** 文档最小完美隐藏环境 → 已核对 GitHub 官方 Release 的可直刷模块 key。 */
    fun recommendedKeys(d: ChunqiuDevice): Set<String> = when (d) {
        ChunqiuDevice.REAL_UNLOCK -> setOf("zygisk", "hma", "tricky", "pif")
        ChunqiuDevice.FAKE_RELOCK, ChunqiuDevice.NO_UNLOCK, ChunqiuDevice.SELF_SIGNED ->
            setOf("zygisk", "hma")
    }

    /** 文档最小栈的文字说明（按设备类型）。 */
    fun stackText(d: ChunqiuDevice): String =
        ChunqiuGuide.minimalStack(d).joinToString(" + ") + "\n" + ChunqiuGuide.AP_NOTE

    /** IO 线程执行全部只读探测，返回按词条映射的评估。 */
    suspend fun assess(context: Context, device: ChunqiuDevice, root: Boolean): ChunqiuReport =
        withContext(Dispatchers.IO) {
            val signals = probeAll(context, root)
            val map = signals.associateBy { it.key }
            val items = CHUNQIU_ENTRIES.map { e ->
                val keys = e.probe.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                if (keys.isEmpty()) {
                    ChunqiuAssessment(e, ChunqiuStatus.UNKNOWN, "文档标注待补充 / 无法本地判定，需用检测器复验")
                } else {
                    val found = keys.mapNotNull { map[it] }
                    val hit = found.filter { it.hit }
                    when {
                        hit.isEmpty() && found.size == keys.size ->
                            ChunqiuAssessment(e, ChunqiuStatus.CLEAR, found.joinToString("；") { it.evidence })
                        hit.any { it.reliable } ->
                            ChunqiuAssessment(e, ChunqiuStatus.HIT, hit.joinToString("；") { it.evidence })
                        hit.isNotEmpty() ->
                            ChunqiuAssessment(e, ChunqiuStatus.SUSPECT, hit.joinToString("；") { it.evidence })
                        else -> ChunqiuAssessment(e, ChunqiuStatus.UNKNOWN, "本地通道不可用，需检测器复验")
                    }
                }
            }
            ChunqiuReport(items, signals, device, root)
        }

    // ---------------- 只读探测 ----------------

    private fun read(path: String): String = runCatching {
        File(path).takeIf { it.isFile }?.bufferedReader()?.use { it.readText().trim() } ?: ""
    }.getOrDefault("")

    private fun exists(path: String): Boolean = runCatching { File(path).exists() }.getOrDefault(false)

    private fun shell(cmd: String): String = runCatching {
        getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec().out.joinToString("\n").trim()
    }.getOrDefault("")

    private fun prop(name: String, root: Boolean): String =
        if (root) shell("getprop $name") else ""

    private fun globalInt(context: Context, key: String): Int = runCatching {
        Settings.Global.getInt(context.contentResolver, key, 0)
    }.getOrDefault(0)

    private fun probeAll(context: Context, root: Boolean): List<ChunqiuSignal> {
        val out = ArrayList<ChunqiuSignal>(40)
        fun add(key: String, label: String, hit: Boolean, ev: String, reliable: Boolean = true) {
            out.add(ChunqiuSignal(key, label, hit, ev, reliable))
        }

        // -- 属性族（有 root 才能读全；无 root 明确标为低置信度）--
        val locked = prop("ro.boot.flash.locked", root)
        val vb = prop("ro.boot.verifiedbootstate", root)
        val devState = prop("ro.boot.vbmeta.device_state", root)
        val avb = prop("ro.boot.vbmeta.avb_version", root)
        val fingerprint = Build.FINGERPRINT
        add("boot_locked", "BL 锁属性", locked == "0" || devState.equals("unlocked", true),
            "ro.boot.flash.locked=$locked · vbmeta.device_state=$devState", root)
        add("boot_vbstate", "verified boot 状态", vb.equals("orange", true) || vb.equals("unlocked", true),
            "ro.boot.verifiedbootstate=$vb", root)
        add("avb_version", "avb 版本", avb == "2.0", "ro.boot.vbmeta.avb_version=$avb", root)
        add("adb_enabled", "USB 调试", globalInt(context, Settings.Global.ADB_ENABLED) != 0,
            "adb_enabled=${globalInt(context, Settings.Global.ADB_ENABLED)}")
        add("fingerprint", "构建指纹", fingerprint.isNotBlank(), "fingerprint 非空（仅记录，不做真伪判定）", false)

        // -- uname / proc 三路 release 一致性 --
        val osrelease = read("/proc/sys/kernel/osrelease")
        val procVersion = read("/proc/version")
        val uname = if (root) shell("uname -r") else osrelease
        val dirty = listOf(osrelease, procVersion, uname).any { it.contains("-Dirty", true) || it.contains("dirty", true) }
        val inconsistent = root && uname.isNotBlank() && osrelease.isNotBlank() && uname != osrelease
        add("uname_release", "内核 release", dirty || inconsistent,
            "osrelease=$osrelease · uname=$uname · /proc/version 与 uname 一致=" + !inconsistent, root)
        add("proc_version", "/proc/version", inconsistent, "三路 release 一致性=" + !inconsistent, root)
        add("rom_marker", "ROM 特征", Build.DISPLAY.contains("lineage", true) || Build.DISPLAY.contains("aospa", true),
            "Build.DISPLAY=${Build.DISPLAY}", false)
        add("model_spoof", "机型篡改", false, "本地不做机型真伪判定（需检测器）", false)

        // -- 属性区 / logd / dex2oat / vold / GMS --
        val propArea = exists("/dev/__properties__")
        add("prop_area", "属性区", false, "/dev/__properties__ 存在=$propArea；本地不判定空洞", false)
        val logd = listOf("persist.logd.size", "persist.logd.size.crash", "persist.logd.size.system", "persist.logd.size.main")
            .map { it to prop(it, root) }.filter { it.second.isNotBlank() }
        add("logd_props", "logd 缓冲区属性", logd.isNotEmpty(), logd.joinToString { "${it.first}=${it.second}" }.ifBlank { "未设置" }, root)
        val dex2 = prop("dalvik.vm.dex2oat-flags", root)
        add("dex2oat", "dex2oat 标志", dex2.contains("verbose", true) || dex2.length > 40,
            "dalvik.vm.dex2oat-flags=$dex2", root)
        val vold = prop("persist.sys.vold_app_data_isolation_enabled", root)
        add("vold_isolation", "Vold 隔离属性", vold.isNotBlank() && vold != "0",
            "persist.sys.vold_app_data_isolation_enabled=$vold", root)
        val gms = listOf("persist.sys.pihooks.disable.gms", "persist.sys.pixelprops.gms", "persist.sys.spoof.gms")
            .map { it to prop(it, root) }.filter { it.second.isNotBlank() }
        add("gms_block", "GMS 屏蔽特征",
            gms.isNotEmpty() || exists("/my_product/etc/permissions/oplus_google_cn_gms_features.xml") || exists("/system/bin/gmsc"),
            (gms.joinToString { "${it.first}=${it.second}" } + " · gmsc=" + exists("/system/bin/gmsc")).ifBlank { "未见" }, root)

        // -- 挂载视图 --
        val mi = read("/proc/self/mountinfo")
        val groups = mi.lines().mapNotNull { l ->
            Regex("shared:(\\d+)").find(l)?.groupValues?.get(1)?.toIntOrNull()
        }.distinct().sorted()
        var gap = false
        for (i in 1 until groups.size) if (groups[i] - groups[i - 1] > 1) gap = true
        val overlay = mi.contains("overlay")
        val tmpfsSystem = mi.contains("tmpfs /system")
        val debugRamdisk = mi.contains("/debug_ramdisk")
        val mountSuspicious = gap || overlay || tmpfsSystem || debugRamdisk || mi.contains("kernelsu") || mi.contains("magisk")
        add("mountinfo", "mountinfo 视图", mountSuspicious,
            "peer groups=${groups.joinToString(",")} · gap=$gap · overlay=$overlay · debug_ramdisk=$debugRamdisk · 条目=${mi.lines().size}",
            gap || tmpfsSystem)

        // -- /data/local/tmp 元数据族（只读 stat） --
        val stat = if (root) shell("stat -c '%U:%G %a %i' /data/local/tmp") else ""
        val metaBad = stat.isNotBlank() && (stat.contains("root:root") || stat.contains(" 777") || stat.contains(" 700") ||
            (!stat.startsWith("shell:shell")))
        val inode = stat.substringAfterLast(' ').trim().toLongOrNull() ?: 0L
        add("tmp_meta", "/data/local/tmp 元数据", metaBad || inode > 10000,
            "stat=$stat · inode=$inode · 默认应为 shell:shell 771", root)

        // -- 文件 / 目录特征 --
        val mt2 = exists("/storage/emulated/0/MT2") || exists("/storage/emulated/0/mt2")
        add("mt2", "MT2 文件夹", mt2, "MT2 存在=$mt2")
        val sus = listOf("/data/local/stryker", "/data/local/tmp/luckys", "/data/local/tmp/mount_mask",
            "/data/local/tmp/resetprop", "/data/gpu_freq_table.conf", "/data/swap_config.conf",
            "/storage/emulated/0/Download/advanced", "/data/system/noactive")
        val susHit = sus.filter { exists(it) }
        add("sus_paths", "高危路径清单", susHit.isNotEmpty(), susHit.joinToString().ifBlank { "未命中示例路径" })
        add("appopt", "/dev/cpuset/AppOpt", exists("/dev/cpuset/AppOpt"), "存在=" + exists("/dev/cpuset/AppOpt"))
        val sysbin = listOf("/system/bin/adb", "/system/bin/fastboot").filter { exists(it) }
        add("sysbin", "系统可执行文件", sysbin.isNotEmpty(), sysbin.joinToString().ifBlank { "未见" })

        // -- fdinfo / maps / selinux / namespace --
        val fdinfo = read("/proc/self/fdinfo/0")
        add("fdinfo", "fdinfo mnt_id", fdinfo.contains("mnt_id:"), "mnt_id 可读=" + fdinfo.contains("mnt_id:"), false)
        val maps = read("/proc/self/maps")
        val injected = maps.contains("libzygisk") || maps.contains("lsposed") || maps.contains("frida")
        add("maps", "内存映射", injected, "maps 行数=${maps.lines().size} · 注入迹象=$injected", false)
        val seState = if (root) shell("getenforce") else ""
        add("selinux_state", "SELinux 状态", seState.equals("Permissive", true), "getenforce=$seState", root)
        val sepolicy = if (root) shell("ls /sys/fs/selinux/policy 2>/dev/null") else ""
        add("sepolicy", "sepolicy 策略", false, "只读记录，策略内容不解析", false)
        add("supercall", "内核接口", false, "本地不直调内核接口（需检测器）", false)

        // -- TEE / 包可见性 / service.d --
        val teeDirs = listOf("/data/adb/tricky_store", "/data/adb/teesimulator", "/data/adb/ohmykeymint")
        val teeHit = teeDirs.filter { exists(it) }
        add("tee_state", "密钥模块目录", teeHit.isNotEmpty(), teeHit.joinToString().ifBlank { "未见密钥模块目录" })
        val pm = runCatching { context.packageManager.getInstalledPackages(0).map { it.packageName }.toSet() }.getOrDefault(emptySet())
        val detectors = DETECTOR_PACKAGES.filter { it in pm }
        add("applist", "检测器应用", detectors.isNotEmpty(),
            "可见检测器包 ${detectors.size} 个（包可见性受限时可能偏低）", false)
        val serviceD = runCatching { File("/data/adb/service.d").listFiles()?.map { it.name } ?: emptyList() }.getOrDefault(emptyList())
        add("service_d", "service.d 自启脚本", serviceD.isNotEmpty(), serviceD.joinToString().ifBlank { "未见" }, root)

        // ===== 风险应用双通道 / zygote GID / 异常进程 / 附录 B =====
        val pmSet = runCatching {
            context.packageManager.getInstalledPackages(0).map { it.packageName }.toSet()
        }.getOrDefault(emptySet())
        val riskAll = ChunqiuGuide.RISK_PACKAGES + ChunqiuGuide.RISK_PACKAGES_EXTRA
        val pmRisk = riskAll.filter { it in pmSet }
        add("risk_pm", "pm 通道风险包", pmRisk.isNotEmpty(),
            "pm 通道命中 ${pmRisk.size} 个：${pmRisk.joinToString().ifBlank { "无" }}", false)
        val androidData = runCatching {
            File("/sdcard/Android/data").listFiles()?.map { it.name }?.toSet() ?: emptySet()
        }.getOrDefault(emptySet())
        val dirRisk = riskAll.filter { pkg -> androidData.any { it.replace(Regex("[\\u200B\\u200C\\u200D\\uFEFF]"), "") == pkg } }
        add("risk_dir", "目录通道风险包", dirRisk.isNotEmpty(),
            "Android/data 通道命中 ${dirRisk.size} 个：${dirRisk.joinToString().ifBlank { "无" }} · 目录名零宽字符会归一化", false)
        val hmaDirs = listOf("/data/adb/modules/hma_oss", "/data/adb/modules/hma", "/data/adb/modules/hide_my_applist")
        val hmaInstalled = hmaDirs.any { exists(it) }
        add("hma_state", "应用隐藏模块", hmaInstalled,
            "HMA-OSS 目录可见=" + hmaInstalled + " · 伪装安装来源与输入法预设需在模块内自查", false)
        val groupsTxt = if (root) shell("id") else ""
        add("zygote_gid", "GID 3009", root && !groupsTxt.contains("3009"),
            "id 输出含 3009=" + groupsTxt.contains("3009") + "（应用进程与 shell 不同域，仅记录）", false)
        val suPaths = listOf("/apex/com.android.virt/bin/su", "/system/bin/su", "/system/xbin/su")
        val suHit = suPaths.filter { exists(it) }
        add("su_binary", "su 二进制", suHit.isNotEmpty(), suHit.joinToString().ifBlank { "未见" })
        val cgroupSelf = read("/proc/self/cgroup")
        val cgroupBad = cgroupSelf.isNotBlank() && !Regex("0::/(apps/)?uid_\\d+/pid_\\d+").containsMatchIn(cgroupSelf)
        add("abnormal_proc", "cgroup / 进程拓扑", cgroupBad,
            "/proc/self/cgroup=$cgroupSelf · 格式异常=$cgroupBad（进程组 PPID 聚类需检测器）", false)
        val susHit2 = ChunqiuGuide.SUSPICIOUS_PATHS.filter { exists(it) }
        add("sus_paths_b", "附录 B 可疑路径", susHit2.isNotEmpty(),
            susHit2.joinToString().ifBlank { "未命中附录 B 节选路径" })

        return out
    }

    // ---------------- 可复制文本（不执行） ----------------

    fun buildReport(r: ChunqiuReport): String = buildString {
        appendLine("KSUYU · 春秋检测项环境自查报告")
        appendLine("依据文档版本 ${ChunqiuGuide.VERSION}")
        appendLine("设备类型 ${r.device.label} · root=${r.root} · 命中 ${r.hits} / 疑似 ${r.suspects} / 需复验 ${r.unknown}")
        appendLine("⚠ 本地只读自查 ≠ 检测器结果，仅供定位参考")
        appendLine()
        for ((idx, cat) in ChunqiuCategory.IDS.withIndex()) {
            val rows = r.byCategory(cat).filter { it.status != ChunqiuStatus.CLEAR }
            if (rows.isEmpty()) continue
            appendLine("【${ChunqiuCategory.NAMES[idx]}】")
            for (a in rows) {
                appendLine("  ${a.status.label} ${a.entry.title}")
                appendLine("    依据：${a.evidence}")
                appendLine("    检测方式：${a.entry.detect}")
                appendLine("    文档办法：${a.entry.fix}")
                if (a.entry.related.isNotBlank()) appendLine("    关联：${a.entry.related}")
            }
            appendLine()
        }
        appendLine("本地只读信号：${r.signals.size} 组（与词条 probe 映射，未覆盖项标需复验）")
        appendLine()
        appendLine("通用排查：")
        ChunqiuGuide.TROUBLESHOOT.forEach { appendLine("  · $it") }
        appendLine()
        appendLine(ChunqiuChannels.text())
        appendLine(ChunqiuGuide.SAFETY)
        appendLine(ChunqiuGuide.DISCLAIMER)
        appendLine("词条库：${CHUNQIU_ENTRIES.size} 条 · 附录A ${ChunqiuGuide.RISK_PACKAGES.size} 包名 · 牵制项与配方见配置清单 / 排查路线")
        appendLine("文档：${ChunqiuGuide.DOC_URL}")
    }

    /** 按设备类型生成「最小完美隐藏环境」执行清单，纯文本，不自动执行。 */
    fun buildFixPlan(d: ChunqiuDevice): String = buildString {
        appendLine("KSUYU · 一键隐藏环境配置清单（按文档 ${ChunqiuGuide.VERSION}）")
        appendLine("设备类型：${d.label} — ${d.desc}")
        appendLine("最小完美隐藏环境：${ChunqiuGuide.minimalStack(d).joinToString(" + ")}")
        appendLine(ChunqiuGuide.AP_NOTE)
        appendLine()
        appendLine("一、模块正确配置")
        ChunqiuGuide.CONFIG.forEachIndexed { i, s -> appendLine("  ${i + 1}. $s") }
        appendLine()
        appendLine("二、相关模块推荐（文档主观推荐，无商业关联）")
        ChunqiuGuide.MODULES.forEach { (kind, name, note) -> appendLine("  · [$kind] $name — $note") }
        appendLine()
        appendLine("三、通用排查方法")
        ChunqiuGuide.TROUBLESHOOT.forEachIndexed { i, s -> appendLine("  ${i + 1}. $s") }
        appendLine()
        appendLine("四、配置牵制项（不要同时开，按更优先一条取舍）")
        appendLine("  " + ChunqiuGuide.CONFLICTS)
        appendLine()
        appendLine("五、文档明确无自动解的条目（只作定位 / 忽略）")
        ChunqiuGuide.NO_AUTO_FIX.forEach { appendLine("  · $it") }
        appendLine()
        appendLine("六、附录 A 风险包名 ${ChunqiuGuide.RISK_PACKAGES.size} 个 + 4.7.1 扩充 ${ChunqiuGuide.RISK_PACKAGES_EXTRA.size} 个")
        appendLine("  " + (ChunqiuGuide.RISK_PACKAGES + ChunqiuGuide.RISK_PACKAGES_EXTRA).joinToString(", "))
        appendLine("七、附录 B 可疑路径节选 ${ChunqiuGuide.SUSPICIOUS_PATHS.size} 条（只读比对，不要删 /proc /sys /dev /system）")
        appendLine("  " + ChunqiuGuide.SUSPICIOUS_PATHS.joinToString(", "))
        appendLine()
        appendLine("八、顺序与验证")
        appendLine("  每层刷完做【完整重启】，软重启不重跑模块挂载阶段")
        appendLine("  密钥 / TEE 类改动后必须重启再复测")
        appendLine("  最后用检测器自行复验，结果仅作调试参考")
        appendLine()
        appendLine(ChunqiuGuide.SAFETY)
        appendLine(ChunqiuGuide.DISCLAIMER)
        appendLine("文档：${ChunqiuGuide.DOC_URL}")
    }

    /** 可直刷模块清单：只列已在 GitHub 官方 Release 核对过的条目。 */
    fun buildModuleCatalog(): String = buildString {
        appendLine("KSUYU · 一键隐藏可直刷模块（GitHub 官方 Release）")
        appendLine("文档推荐但未核对到公开 Release 资产的模块只给文档入口，不提供一键刷入")
        appendLine()
        for (m in AuroraHideInstall.CATALOG) {
            appendLine("· ${m.name} [${m.layer}]")
            appendLine("  ${AuroraHideInstall.pageUrl(m)}")
            appendLine("  ${m.note}")
        }
        appendLine()
        appendLine("文档推荐名词（仅索引，不刷入）：")
        ChunqiuGuide.MODULES.forEach { (k, n, _) -> appendLine("  · [$k] $n") }
        appendLine(ChunqiuGuide.DOC_URL)
    }
}
