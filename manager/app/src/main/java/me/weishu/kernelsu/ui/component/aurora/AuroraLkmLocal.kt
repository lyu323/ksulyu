package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** 内置在 APK assets/lkm 下的官方 LKM（9 KMI × aarch64/x86_64 = 18 份，与发布证书匹配）。 */
object AuroraLkmLocal {
    const val ASSET_DIR = "lkm"

    /** KMI → 内核主版本 / Android 版本，顺序与官方 build-lkm.yml 一致。 */
    val KMI_TABLE = listOf(
        "android12-5.10" to "5.10",
        "android13-5.10" to "5.10",
        "android13-5.15" to "5.15",
        "android14-5.15" to "5.15",
        "android14-6.1" to "6.1",
        "android15-6.6" to "6.6",
        "android16-6.12" to "6.12",
        "android17-6.18-kg5" to "6.18",
        "android17-6.18-kg6" to "6.18",
    )

    data class Detect(
        val osRelease: String,
        val kernelMajor: String,
        val androidLabel: String,
        val abi: String,
        val arch: String,
        /** 精确匹配到的资产名；kg5/kg6 无法区分时可能有两份。 */
        val matches: List<String>,
        val reason: String,
        val totalAssets: Int,
    )

    private fun readFirst(path: String): String = runCatching {
        File(path).readText().trim().split(Regex("\\s+")).firstOrNull().orEmpty()
    }.getOrDefault("")

    private fun prop(key: String): String = runCatching {
        val c = Class.forName("android.os.SystemProperties")
        c.getMethod("get", String::class.java).invoke(null, key) as? String ?: ""
    }.getOrDefault("")

    /** 从 uname -r 里抽 androidNN-5.x 形式的内核标签；没有则用 SDK 版本兜底。 */
    private fun androidLabel(release: String): String {
        val m = Regex("android(\\d+)[-.]").find(release)
        if (m != null) return "Android " + m.groupValues[1]
        val sdk = runCatching { Build.VERSION.SDK_INT }.getOrDefault(0)
        val text = prop("ro.build.version.release")
        return if (text.isNotBlank()) "Android $text (SDK $sdk)" else "SDK $sdk"
    }

    private fun kernelMajor(release: String): String {
        val m = Regex("^(\\d+\\.\\d+)").find(release)
        return m?.groupValues?.get(1)
            ?: Regex("^(\\d+\\.\\d+)").find(System.getProperty("os.version") ?: "")?.groupValues?.get(1)
            ?: ""
    }

    /** 内核主版本 → 候选 KMI；再按 Android 版本收敛，6.18 的 kg5/kg6 无法从 uname 区分。 */
    private fun candidates(major: String, release: String): Pair<List<String>, String> {
        val byKernel = KMI_TABLE.filter { it.second == major }.map { it.first }
        if (byKernel.isEmpty()) return emptyList<String>() to "内核主版本 $major 不在官方 9 个 KMI 内，需自定义 KO 或刷 GKI 内核"
        val sdk = runCatching { Build.VERSION.SDK_INT }.getOrDefault(0)
        val rel = prop("ro.build.version.release")
        val av = Regex("android(\\d+)").find(release)?.groupValues?.get(1)?.toIntOrNull()
            ?: rel.substringBefore('.').toIntOrNull()
            ?: when (sdk) { 31, 32 -> 12; 33 -> 13; 34 -> 14; 35 -> 15; 36 -> 16; 37 -> 17; else -> null }
        val narrowed = if (av == null) byKernel else {
            val exact = byKernel.filter { Regex("android(\\d+)-").find(it)?.groupValues?.get(1)?.toIntOrNull() == av }
            exact.ifEmpty { byKernel }
        }
        val reason = if (av == null) "按内核主版本 $major 给出 ${narrowed.size} 个候选（未能读取 Android 版本）"
        else "内核 $major + Android $av → ${narrowed.size} 个候选；6.18 的 kg5/kg6 需按内核构建后缀确认"
        return narrowed to reason
    }

    /** 列出 assets 里真实存在的 .ko 资产名。 */
    fun assets(context: Context): List<String> = runCatching {
        context.assets.list(ASSET_DIR)?.filter { it.endsWith(".ko") }?.sorted().orEmpty()
    }.getOrDefault(emptyList())

    /** 只做只读探测，IO 线程执行，不写系统、不加载模块。 */
    suspend fun detect(context: Context): Detect = withContext(Dispatchers.IO) {
        val release = readFirst("/proc/sys/kernel/osrelease").ifBlank {
            System.getProperty("os.version") ?: ""
        }
        val major = kernelMajor(release)
        val (kmis, reason) = candidates(major, release)
        val primary = Build.SUPPORTED_ABIS.firstOrNull().orEmpty()
        val arch = when {
            primary.startsWith("arm64") -> "aarch64"
            primary == "x86_64" -> "x86_64"
            primary.startsWith("riscv") -> "riscv64"
            else -> primary
        }
        val all = assets(context)
        val matches = kmis.mapNotNull { kmi ->
            val name = "lkm-$arch-${kmi}_kernelsu.ko"
            name.takeIf { it in all }
        }
        val finalReason = when {
            matches.isNotEmpty() -> reason
            arch == "riscv64" -> "riscv64 仅提供 ksud，不含管理器 LKM 资产"
            kmis.isEmpty() -> reason
            else -> "$reason；架构 $arch 的内置资产未命中，请核对架构与 KMI"
        }
        Detect(
            osRelease = release,
            kernelMajor = major,
            androidLabel = androidLabel(release),
            abi = primary,
            arch = arch,
            matches = matches,
            reason = finalReason,
            totalAssets = all.size,
        )
    }

    /** 把命中的 LKM 从 assets 导出到 App 私有缓存，供用户取用；只读导出，不加载内核。 */
    suspend fun export(context: Context, names: List<String>): List<File> = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "lkm-export").apply { mkdirs() }
        names.mapNotNull { name ->
            runCatching {
                val f = File(dir, name)
                context.assets.open("$ASSET_DIR/$name").use { input ->
                    f.outputStream().use { out -> input.copyTo(out, 64 * 1024) }
                }
                f
            }.getOrNull()
        }
    }

    fun copyPath(context: Context, files: List<File>) {
        val text = files.joinToString("\n") { it.absolutePath }
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("KSUYU LKM", text))
    }
}
