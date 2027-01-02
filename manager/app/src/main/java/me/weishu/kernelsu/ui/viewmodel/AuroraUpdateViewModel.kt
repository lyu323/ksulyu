package me.weishu.kernelsu.ui.viewmodel

import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import java.io.File
import java.io.IOException

/**
 * v69 更新安装（MVVM 的 ViewModel 层）：内置下载 + 系统安装器，或浏览器跳转。
 *
 * 旧版只有「打开 changelog 对话框 → 跳浏览器」，下载过程不可见、不能装。
 * 这里把下载放 IO 线程、进度用 StateFlow 暴露、完成后走 FileProvider 起安装器；
 * 浏览器方式保留为第二入口，两种都由 UI 显式选择。
 */
class AuroraUpdateViewModel : ViewModel() {

    enum class Phase { IDLE, DOWNLOADING, READY, FAILED }

    data class UiState(
        val phase: Phase = Phase.IDLE,
        val progress: Int = 0,
        val downloadedBytes: Long = 0L,
        val totalBytes: Long = 0L,
        val message: String = "",
        val fileName: String = "",
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun reset() {
        _uiState.value = UiState()
    }

    /** 内置下载：完成后自动拉起系统安装界面。 */
    fun downloadAndInstall(url: String, fileNameRaw: String) {
        if (url.isBlank() || _uiState.value.phase == Phase.DOWNLOADING) return
        val fileName = fileNameRaw.substringAfterLast('/').removeSuffix(".apk")
            .takeIf { it.isNotBlank() }?.let { "$it.apk" } ?: "ksuyu-update.apk"
        _uiState.value = UiState(phase = Phase.DOWNLOADING, fileName = fileName)
        viewModelScope.launch {
            try {
                val file = withContext(Dispatchers.IO) { fetch(url, fileName) }
                _uiState.update { it.copy(phase = Phase.READY, progress = 100, message = "下载完成，正在打开安装器") }
                launchInstaller(file)
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        phase = Phase.FAILED,
                        message = when (t) {
                            is IOException -> "下载失败：${t.message ?: "网络异常"}"
                            else -> "安装准备失败：${t.javaClass.simpleName}"
                        },
                    )
                }
            }
        }
    }

    private fun fetch(url: String, fileName: String): File {
        val dir = File(ksuApp.cacheDir, "updates").apply { mkdirs() }
        val target = File(dir, fileName)
        // 同版本重复下载先清旧文件，避免追加/残留导致安装到旧包
        if (target.exists()) target.delete()
        val request = okhttp3.Request.Builder()
            .url(url)
            .header("Cache-Control", "no-cache")
            .build()
        // 更新检查用的客户端超时很短，18MB APK 下载单独放大 callTimeout
        val client = ksuApp.updateHttpClient.newBuilder()
            .callTimeout(180, java.util.concurrent.TimeUnit.SECONDS)
            .build()
        client.newCall(request).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("HTTP ${resp.code}")
            val body = resp.body ?: throw IOException("empty body")
            val total = body.contentLength()
            target.outputStream().use { out ->
                body.byteStream().use { input ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    var lastPercent = -1
                    while (true) {
                        val read = input.read(buf)
                        if (read < 0) break
                        out.write(buf, 0, read)
                        done += read
                        val percent = if (total > 0) ((done * 100) / total).toInt() else -1
                        if (percent != lastPercent) {
                            lastPercent = percent
                            _uiState.update {
                                it.copy(
                                    progress = percent.coerceAtLeast(0),
                                    downloadedBytes = done,
                                    totalBytes = total,
                                )
                            }
                        }
                    }
                }
            }
        }
        return target
    }

    /** READY 后可再点一次重新拉起安装器，不必重新下载。 */
    fun installCached() {
        val name = _uiState.value.fileName
        if (name.isBlank()) return
        val file = File(File(ksuApp.cacheDir, "updates"), name)
        if (file.exists() && file.length() > 0) runCatching { launchInstaller(file) }
    }

    private fun launchInstaller(file: File) {
        val uri = FileProvider.getUriForFile(ksuApp, "${ksuApp.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = android.content.ClipData.newUri(ksuApp.contentResolver, "apk", uri)
        }
        ksuApp.startActivity(intent)
    }

    /** 浏览器跳转安装：沿用原有外部通道。 */
    fun openInBrowser(url: String) {
        if (url.isBlank()) return
        // v72：browser_download_url 是 github.com 域名，不带 CATEGORY_APP_BROWSER 时
        // 系统会把它交给已安装的 GitHub App，弹出「想要打开 GitHub」选择框。
        // 限定 APP_BROWSER 后只由浏览器承接下载，不再唤起 GitHub 应用。
        val browser = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_APP_BROWSER)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        // 没有声明 APP_BROWSER 的浏览器时静默失败，绝不退回普通 VIEW（否则又会唤起 GitHub App）
        runCatching { ksuApp.startActivity(browser) }
    }
}
