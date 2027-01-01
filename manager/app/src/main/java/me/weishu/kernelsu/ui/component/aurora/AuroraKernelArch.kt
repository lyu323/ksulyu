package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * v58 内核架构层：把 GKI / LKM 两条内核路径、9 个 KMI 矩阵、18 份内置资产、
 * 授信链与加载命令面收敛成单一只读入口。
 *
 * 只做索引与文本生成：不执行 shell、不联网、不刷 boot、不加载 .ko、不改系统分区。
 * 资产真实存在与否一律以 APK assets 为准（AuroraLkmLocal.assets），不臆造文件。
 */
object AuroraKernelArch {

    /** 两条内核路径，互斥且各有硬边界。 */
    enum class Mode(val label: String, val desc: String, val boundary: String) {
        GKI(
            "GKI · 替换内核镜像",
            "把带 KernelSU 的通用内核镜像刷入 boot / init_boot，替换设备原有内核",
            "内核镜像按设备与 KMI 编译，需匹配机型；刷 boot 属高风险不可逆操作，OTA 前须还原",
        ),
        LKM(
            "LKM · 加载内核模块",
            "保留设备原有内核，仅把匹配 KMI 的 kernelsu.ko 加载进内核空间",
            "KMI 必须与当前内核严格匹配；不替换 boot、不写系统分区，重启后需重新加载",
        ),
    }

    /** 一份资产条目：KMI × 架构 → 资产名。矩阵由 KMI_TABLE 单点生成，不再手写两份。 */
    data class Asset(
        val kmi: String,
        val kernelMajor: String,
        val android: String,
        val arch: String,
        val name: String,
    )

    private const val ARCH_AARCH64 = "aarch64"
    private const val ARCH_X86_64 = "x86_64"
    val ARCHS = listOf(ARCH_AARCH64, ARCH_X86_64)

    /** 9 KMI × 2 架构 = 18 份，顺序与官方 build-lkm.yml / KMI_TABLE 一致。 */
    val ASSETS: List<Asset> = AuroraLkmLocal.KMI_TABLE.flatMap { (kmi, major) ->
        ARCHS.map { arch ->
            Asset(
                kmi = kmi,
                kernelMajor = major,
                android = Regex("android(\\d+)-").find(kmi)?.groupValues?.get(1)?.let { "Android $it" } ?: "—",
                arch = arch,
                name = "lkm-$arch-${kmi}_kernelsu.ko",
            )
        }
    }

    /** 授信链：管理器证书 → 内核期望哈希 → supercall，任一环断则只有只读能力。 */
    val TRUST_CHAIN: List<Pair<String, String>> = listOf(
        "管理器 APK" to "固定发布证书签名，包名 me.weishu.kernelsu",
        "内核 EXPECTED_HASH" to "内核侧内置期望的证书哈希，与管理器证书比对",
        "内核授信" to "匹配后才放行 supercall，管理器拿到 root 能力",
        "LKM 资产" to "18 份 .ko 与发布证书匹配，由官方 DDK 容器按 KMI 构建",
    )

    /** 按 KMI 分组，设计页与诊断共用。 */
    fun byKmi(): List<Pair<String, List<Asset>>> =
        AuroraLkmLocal.KMI_TABLE.map { (kmi, _) -> kmi to ASSETS.filter { it.kmi == kmi } }

    /** 推荐资产：只从真实存在的 assets 里挑，不命中时给空并交回探测原因。 */
    suspend fun recommended(context: Context): Pair<List<Asset>, String> = withContext(Dispatchers.IO) {
        // 指纹命中时复用上次的 Detect 值对象，不再重跑 assets 枚举与 uname 读取
        val d = detectCached(context)
        val list = ASSETS.filter { it.name in d.matches }
        list to d.reason
    }

    /** 唯一的内核探测入口：键控缓存 + 命中统计，所有上层共用一份结果。 */
    suspend fun detectCached(context: Context): AuroraLkmLocal.Detect = withContext(Dispatchers.IO) {
        val probe = AuroraLkmLocal.detect(context)
        val key = AuroraRuntime.Kernel.fingerprint(probe.osRelease, probe.arch, probe.totalAssets)
        AuroraRuntime.Cache.getOrPut(key) { probe }
    }

    /** 加载命令面：纯文本，只供复制，不执行。 */
    fun loadCommands(asset: Asset?): String = buildString {
        appendLine("KSUYU · LKM 加载命令面（仅供参考，不自动执行）")
        if (asset == null) {
            appendLine("未命中内置资产：先按 uname -r 与 ABI 核对 KMI / 架构")
        } else {
            appendLine("资产：${asset.name}（${asset.kmi} / ${asset.kernelMajor} / ${asset.arch}）")
            appendLine("adb push ${asset.name} /data/local/tmp/")
            appendLine("adb shell su -c 'ksud insmod /data/local/tmp/${asset.name}'")
            appendLine("adb shell su -c 'insmod /data/local/tmp/${asset.name}'   # ksud 不可用时")
            appendLine("卸载：adb shell su -c 'rmmod kernelsu'")
        }
        appendLine()
        appendLine("前置：KMI 与 uname -r 严格匹配；加载需 root；操作前备份 boot / init_boot 与数据")
        appendLine("GKI 模式不加载 .ko，而是刷入匹配机型的通用内核镜像；本 App 不内置内核二进制、不自动刷 boot")
        appendLine("KMI 不在 9 项矩阵内时需自定义 KO 或改用 GKI 路径，不要强行加载")
    }

    /** 同步内核报告：矩阵 + 授信链 + 双模式边界，复制即自包含。 */
    fun report(): String = buildString {
        appendLine("===== 内核架构（v58） =====")
        appendLine("路径：${Mode.LKM.label} / ${Mode.GKI.label}")
        Mode.values().forEach { m ->
            appendLine("  ${m.label}：${m.desc}")
            appendLine("    边界：${m.boundary}")
        }
        appendLine("KMI 矩阵 ${AuroraLkmLocal.KMI_TABLE.size} 项 × 架构 ${ARCHS.size} = 内置资产 ${ASSETS.size} 份")
        byKmi().forEach { (kmi, list) ->
            appendLine("  $kmi (${list.first().kernelMajor}, ${list.first().android})：${list.joinToString(" / ") { it.name }}")
        }
        appendLine("授信链：" + TRUST_CHAIN.joinToString(" → ") { it.first })
        TRUST_CHAIN.forEach { (k, v) -> appendLine("  $k：$v") }
        appendLine("说明：管理器只做资产索引与命令引导；GKI 内核镜像按机型/KMI 编译，不内置进 APK")
    }

    /** 只生成「本机探测」段，供 Runtime.Diagnostics 复用，不重复拼矩阵报告。 */
    suspend fun localReport(context: Context): String = buildString {
        val d = detectCached(context)
        appendLine("uname -r：${d.osRelease}")
        appendLine("内核主版本：${d.kernelMajor} · ${d.androidLabel} · ABI ${d.abi} → ${d.arch}")
        appendLine("内置资产总数：${d.totalAssets}")
        val names = if (d.matches.isEmpty()) "（无）" else d.matches.joinToString(" / ")
        appendLine("命中：$names")
        appendLine("判定：${d.reason}")
        appendLine()
        append(loadCommands(d.matches.firstOrNull()?.let { n -> ASSETS.firstOrNull { it.name == n } }))
        val key = AuroraRuntime.Kernel.fingerprint(d.osRelease, d.arch, d.totalAssets)
        appendLine("内核指纹：$key · 缓存 ${if (AuroraRuntime.Cache.contains(key)) "已命中" else "本次写入"}")
    }

    /** 带本机探测的完整内核报告，只在用户主动点击「完整内核诊断」时调用。 */
    suspend fun fullReport(context: Context): String = buildString {
        append(report())
        appendLine()
        appendLine("===== 本机只读探测 =====")
        append(localReport(context))
    }
}
