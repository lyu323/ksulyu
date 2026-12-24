package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ui.util.flashModule
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** 隐藏栈里可从 GitHub 官方 Release 直接拉取的模块（仓库与资产均已核对）。 */
data class HideModule(
    val key: String,
    val name: String,
    val repo: String,
    val layer: String,
    val note: String,
    /** 资产名需包含的关键字，用于排除 Debug 包与无关资产。 */
    val hint: String = "",
)

/**
 * 一键隐藏环境 · GitHub 拉取引擎。
 *
 * 来源：KernelSU 模块库、酷安「新手小白保姆级 Root 隐藏环境搭建」(knjw_hide v1.7.2)、
 * XDA / 微信公众号 HMA-OSS 上 KSU 顺序教程、以及各模块 GitHub Releases。
 * 社区共识是分层栈：Zygisk 环境 → 隐藏应用列表 → 完整性/keybox → TEE 模拟 → 痕迹收敛。
 * 本实现只下载**公开 Release 的 zip**，再交给上游 `flashModule()` 走 ksud module install，
 * 不内置任何闭源模块、keybox 或指纹，也不擅自改系统属性。
 */
object AuroraHideInstall {

    val CATALOG = listOf(
        HideModule("zygisk", "ZygiskNext", "Dr-TSNG/ZygiskNext", "Zygisk 层",
            "给 KSU/APatch 提供 Zygisk 运行环境；与 ReZygisk / NyaZygisk 三选一", "release"),
        HideModule("rezygisk", "ReZygisk", "PerformanC/ReZygisk", "Zygisk 层",
            "FOSS Zygisk 实现，KSU 常用替代", "release"),
        HideModule("hma", "HMA-OSS", "frknkrc44/HMA-OSS", "应用痕迹层",
            "隐藏应用列表，Zygisk 版已不再依赖 LSPosed；重启后需还原黑名单模板", "release"),
        HideModule("tricky", "TrickyStoreOSS", "beakthoven/TrickyStoreOSS", "完整性层",
            "开源密钥证明拦截；keybox.xml / target.txt 需自行放置", "Release"),
        HideModule("pif", "PlayIntegrityFork", "osm0sis/PlayIntegrityFork", "完整性层",
            "修复 Play 完整性 DEVICE 判定，配合有效指纹", ""),
        HideModule("tee", "TEESimulator", "JingMatrix/TEESimulator", "完整性层",
            "TEE / RKP 相关校验模拟，与 TrickyStore 二选一更稳妥", "Release"),
        HideModule("vector", "Vector (LSPosed)", "JingMatrix/LSPosed", "应用痕迹层",
            "部分隐藏模块需要 Xposed 框架；HMA-OSS Zygisk 版通常不需要", "Release"),
        HideModule("susfs", "susfs4ksu 模块", "sidex15/susfs4ksu-module", "内核层",
            "需内核内置 SuSFS 且版本匹配，不适配会安装失败", ""),
    )

    /** 默认只勾选社区教程里最通用、互不冲突的 4 层。 */
    val DEFAULT_KEYS = setOf("zygisk", "hma", "tricky", "pif")

    /** 酷安一键隐藏教程（knjw_hide 未开源到 GitHub，仅给直达入口）。 */
    const val KNJW_GUIDE = "https://www.coolapk.com/feed/75499978"

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status.asStateFlow()
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    fun pageUrl(m: HideModule) = "https://github.com/${m.repo}/releases/latest"

    private fun http(url: String, timeout: Int = 20000): HttpURLConnection {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = timeout
        c.readTimeout = timeout
        c.instanceFollowRedirects = true
        c.setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
        c.setRequestProperty("User-Agent", "KSUYU-Aurora")
        return c
    }

    /** 从 GitHub 官方 latest release 解析首个符合条件的 zip 资产。 */
    private fun resolve(m: HideModule): Pair<String, String> {
        val c = http("https://api.github.com/repos/${m.repo}/releases/latest")
        try {
            if (c.responseCode != 200) throw IllegalStateException("HTTP ${c.responseCode}")
            val text = c.inputStream.bufferedReader().use { it.readText() }
            val assets = JSONObject(text).optJSONArray("assets") ?: throw IllegalStateException("无 Release 资产")
            for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val name = a.optString("name", "")
                if (!name.endsWith(".zip", true)) continue
                if (m.hint.isNotBlank() && !name.contains(m.hint, true)) continue
                if (name.contains("debug", true) && !m.hint.equals("debug", true)) continue
                val url = a.optString("browser_download_url", "")
                if (url.startsWith("https://")) return name to url
            }
            throw IllegalStateException("未找到匹配的 zip 资产")
        } finally { c.disconnect() }
    }

    private fun download(url: String, name: String, dir: File): File {
        val c = http(url, 60000)
        try {
            val code = c.responseCode
            if (code != 200) throw IllegalStateException("下载 HTTP $code")
            val f = File(dir, name)
            c.inputStream.use { input -> f.outputStream().use { out -> input.copyTo(out, 64 * 1024) } }
            if (f.length() < 1024L) throw IllegalStateException("文件过小，疑似下载失败")
            return f
        } finally { c.disconnect() }
    }

    /**
     * 顺序：解析 → 下载 → 交给上游 flashModule（ksud module install）→ 应用可回退 ksud 特性。
     * 全程 IO 线程；任一步失败只跳过该模块，不影响后续；返回可读汇总。
     */
    suspend fun run(context: Context, keys: Set<String>): String = withContext(Dispatchers.IO) {
        if (_busy.value) return@withContext "正在执行中"
        val modules = CATALOG.filter { it.key in keys }
        if (modules.isEmpty()) return@withContext "未选择模块"
        _busy.value = true
        val dir = File(context.cacheDir, "hide-modules").apply { mkdirs() }
        val ok = mutableListOf<String>()
        val fail = mutableListOf<String>()
        try {
            modules.forEachIndexed { i, m ->
                val step = "[${i + 1}/${modules.size}] "
                try {
                    _status.value = "${step}解析 ${m.name} 最新 Release…"
                    val (name, url) = resolve(m)
                    _status.value = "${step}下载 $name…"
                    val f = download(url, name, dir)
                    _status.value = "${step}刷入 ${m.name}…"
                    val r = flashModule(Uri.fromFile(f), { }, { })
                    if (r.code == 0) ok += m.name else fail += "${m.name}(ksud ${r.code})"
                    f.delete()
                } catch (t: Throwable) {
                    fail += "${m.name}(${t.message ?: t.javaClass.simpleName})"
                }
            }
            // 可回退的内核特性，不刷模块、不改系统属性
            runCatching { AuroraHideEnv.applySafe() }
            val msg = "完成 ${ok.size}/${modules.size}" +
                (if (ok.isNotEmpty()) " · 已刷入 " + ok.joinToString("、") else "") +
                (if (fail.isNotEmpty()) " · 跳过 " + fail.joinToString("、") else "") +
                "\n需重启生效；keybox / HMA 模板 / 排除列表仍需手动配置。"
            _status.value = msg
            msg
        } finally {
            _busy.value = false
        }
    }

    fun clear() { _status.value = "" }
}
