package me.weishu.kernelsu.ui.util

import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.data.registry.ExpectedFile
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.screen.home.getManagerVersion
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import okhttp3.Request

/**
 * @author weishu
 * @date 2023/6/22.
 */
suspend fun download(
    url: String,
    fileName: String,
    onDownloaded: (Uri) -> Unit = {},
    onDownloading: () -> Unit = {},
    onProgress: (Int) -> Unit = {},
    expected: ExpectedFile? = null,
    onFailed: (DownloadManager.DownloadState) -> Unit = {},
) {
    onDownloading()

    val downloadId = DownloadManager.enqueue(
        context = ksuApp,
        url = url,
        fileName = fileName,
        onCompleted = onDownloaded,
        expected = expected,
    )

    val finalState = DownloadManager.downloads
        .onEach { map -> map[downloadId]?.let { onProgress(it.progress) } }
        .first { map ->
            val status = map[downloadId]?.status
            status == DownloadManager.Status.COMPLETED ||
                status == DownloadManager.Status.FAILED
        }[downloadId]
    if (finalState?.status == DownloadManager.Status.FAILED) {
        withContext(Dispatchers.Main) { onFailed(finalState) }
    }
}

internal suspend fun isDownloadAvailable(uri: Uri): Boolean = withContext(Dispatchers.IO) {
    runCatching {
        ksuApp.contentResolver.openFileDescriptor(uri, "r").use { it != null }
    }.getOrDefault(false)
}

suspend fun checkNewVersion(): LatestVersionInfo = runCatching {
    // Aurora 使用独立签名与独立发布链：不能把上游 tiann/KernelSU 的 versionCode
    // （例如 v3.3.2 的 32767）当作本管理器更新，否则会出现「发现新版本：32767」
    // 误报，点击还会下载官方证书签名、无法覆盖安装的 APK。
    // 这里只检查本仓库 Release；资产名不含 versionCode 时返回默认值（不提示升级）。
    val url = "https://api.github.com/repos/lyu323/ksulyu/releases/latest"
    // 禁止 CDN/解析缓存返回旧 Release，避免升级后仍看到「发现新版本」。
    val request = Request.Builder()
        .url(url)
        .header("Cache-Control", "no-cache")
        .header("Pragma", "no-cache")
        .build()
    val json = ksuApp.updateHttpClient.newCall(request).readJson(timeoutMillis = 5_000)
    val changelog = json.optString("body")
    val tagName = json.optString("tag_name")

    val assets = json.getJSONArray("assets")
    val versionPattern = Regex("v(.+?)_(\\d+)-")
    for (i in 0 until assets.length()) {
        val asset = assets.getJSONObject(i)
        val name = asset.getString("name")
        if (!name.endsWith(".apk")) continue

        val match = versionPattern.find(name) ?: continue
        val remoteCode = match.groupValues[2].toInt()
        val localCode = getManagerVersion(ksuApp).versionCode
        // 已是最新版/更高版本时一律返回空结果：缓存、节流、旧 tag 都不会再误报。
        if (remoteCode <= localCode) return@runCatching LatestVersionInfo()
        return@runCatching LatestVersionInfo(
            versionCode = remoteCode,
            versionName = tagName,
            downloadUrl = asset.getString("browser_download_url"),
            changelog = changelog,
        )
    }
    LatestVersionInfo()
}.getOrElse {
    if (it is CancellationException) throw it
    LatestVersionInfo()
}
