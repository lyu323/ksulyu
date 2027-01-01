package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.OutputStream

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

    /** 公共存储导出结果：可见路径 + content Uri，全部在 /sdcard/Download 下。 */
    data class PublicExport(
        val name: String,
        val displayPath: String,
        val uri: Uri,
        val bytes: Long,
    )

    /** 导出目录（相对公共 Download），用户可在「文件管理 / 下载」里直接看到。 */
    const val EXPORT_RELATIVE_PATH = "Download/KSUYU/lkm"
    const val EXPORT_DISPLAY_DIR = "下载 / KSUYU / lkm"

    /**
     * 把命中的 LKM 从 assets 导出到**手机公共存储**，不写 /data 或 App 私有缓存。
     *
     * Android 10+ 走 MediaStore.Downloads（无需存储权限，分区存储合规）；
     * 同名旧条目先删除再插入，避免重复副本；写完清 IS_PENDING 让文件管理可见。
     * 低于 Android 10 不支持 MediaStore Downloads，返回空并提示用系统文件选择器。
     * 只做导出，不加载 KO、不刷 boot、不改系统分区。
     */
    suspend fun exportPublic(context: Context, names: List<String>): List<PublicExport> = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext emptyList()
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val out = mutableListOf<PublicExport>()
        for (name in names) {
            runCatching {
                // 清掉同名旧条目，保证导出结果唯一、可预期
                resolver.query(
                    collection,
                    arrayOf(MediaStore.Downloads._ID),
                    "${MediaStore.Downloads.DISPLAY_NAME}=? AND ${MediaStore.Downloads.RELATIVE_PATH}=?",
                    arrayOf(name, "$EXPORT_RELATIVE_PATH/"),
                    null,
                )?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Downloads._ID))
                        runCatching { resolver.delete(Uri.withAppendedPath(collection, id.toString()), null, null) }
                    }
                }
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.Downloads.RELATIVE_PATH, EXPORT_RELATIVE_PATH)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: return@runCatching
                // IS_PENDING=1 的占位必须收尾：失败时删除，避免文件管理里留下永久 pending 条目
                var done = false
                try {
                    var bytes = 0L
                    val stream: OutputStream = resolver.openOutputStream(uri) ?: return@runCatching
                    context.assets.open("$ASSET_DIR/$name").use { input ->
                        stream.use { o -> bytes = input.copyTo(o, 64 * 1024) }
                    }
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    out += PublicExport(name, "$EXPORT_DISPLAY_DIR/$name", uri, bytes)
                    done = true
                } finally {
                    if (!done) runCatching { resolver.delete(uri, null, null) }
                }
            }
        }
        out
    }

    /** 复制导出清单（可见路径 + Uri），方便在文件管理 / adb 里定位。 */
    fun copyExports(context: Context, exports: List<PublicExport>) {
        val text = buildString {
            appendLine("KSUYU 内置 LKM 导出 · $EXPORT_DISPLAY_DIR")
            appendLine("公共路径：/sdcard/$EXPORT_RELATIVE_PATH/")
            for (e in exports) appendLine("${e.displayPath} (${e.bytes} B) ${e.uri}")
        }.trimEnd()
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("KSUYU LKM", text))
    }
}
