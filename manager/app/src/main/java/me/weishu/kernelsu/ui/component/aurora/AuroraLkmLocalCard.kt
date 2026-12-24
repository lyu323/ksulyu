package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

/**
 * 内置官方 LKM · 自动适配卡。
 *
 * 18 份与发布证书匹配的 kernelsu.ko 已打进 APK assets/lkm；
 * 这里只读探测 uname -r / ABI / Android 版本并推断 KMI，高亮命中的资产，
 * 可导出到手机公共存储「下载 / KSUYU / lkm」。不自动加载内核、不刷 boot、不写系统分区。
 */
@Composable
fun AuroraLkmLocalCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var detect by remember { mutableStateOf<AuroraLkmLocal.Detect?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var lastExport by remember { mutableStateOf("") }
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF43D9A3)
    val cyan = Color(0xFF58CDE4)
    val amber = Color(0xFFFFB454)

    LaunchedEffect(Unit) { detect = AuroraLkmLocal.detect(context) }
    val d = detect

    AuroraGlassCard(cornerRadius = 20.dp, contentPadding = 10.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "内置官方 LKM · 自动适配",
                    fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "APK assets/lkm · ${d?.totalAssets ?: 18} 份",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = AuroraTextPrefs.sub(0.62f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "收起" else "清单",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = cyan,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
            if (d != null) {
                Text(
                    text = "内核 ${d.osRelease.ifBlank { "—" }}",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = AuroraTextPrefs.sub(0.72f),
                )
                Text(
                    text = "${d.androidLabel} · ${d.abi} · 架构 ${d.arch} · 主版本 ${d.kernelMajor.ifBlank { "—" }}",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = AuroraTextPrefs.sub(0.62f),
                )
                Text(
                    text = if (d.matches.isNotEmpty())
                        "✓ 命中 " + d.matches.joinToString(" / ")
                    else "✗ 未命中：" + d.reason,
                    fontSize = AuroraTextPrefs.fs(10f),
                    fontWeight = FontWeight.Medium,
                    color = if (d.matches.isNotEmpty()) accent else amber,
                )
                Text(
                    text = d.reason,
                    fontSize = AuroraTextPrefs.fs(9f),
                    color = AuroraTextPrefs.sub(0.60f),
                )
                if (lastExport.isNotBlank()) {
                    Text(
                        text = lastExport,
                        fontSize = AuroraTextPrefs.fs(10f),
                        color = accent,
                    )
                }
                Text(
                    text = "导出位置：/sdcard/${AuroraLkmLocal.EXPORT_RELATIVE_PATH}/（文件管理 → 下载可见，非 /data 私有目录）",
                    fontSize = AuroraTextPrefs.fs(9f),
                    color = AuroraTextPrefs.sub(0.55f),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    if (d.matches.isNotEmpty()) {
                        LkmChip("导出到手机存储", true) {
                            scope.launch {
                                val exports = AuroraLkmLocal.exportPublic(context, d.matches)
                                if (exports.isEmpty()) {
                                    Toast.makeText(
                                        context,
                                        "导出失败：系统版本过低或公共存储不可写，请用系统文件选择器",
                                        Toast.LENGTH_LONG,
                                    ).show()
                                } else {
                                    AuroraLkmLocal.copyExports(context, exports)
                                    lastExport = "已导出 ${exports.size} 份到「${AuroraLkmLocal.EXPORT_DISPLAY_DIR}」并复制路径"
                                    Toast.makeText(context, lastExport, Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    }
                    LkmChip("复制资产名", false) {
                        val all = AuroraLkmLocal.assets(context)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        cm.setPrimaryClip(
                            android.content.ClipData.newPlainText("KSUYU LKM", all.joinToString("\n"))
                        )
                        Toast.makeText(context, "内置 LKM 清单已复制", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(auroraReadablePanel())
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "9 KMI × aarch64 / x86_64 · 与固定发布证书匹配",
                            fontSize = AuroraTextPrefs.fs(10f),
                            fontWeight = FontWeight.Medium,
                            color = accent,
                        )
                        for (name in AuroraLkmLocal.assets(context)) {
                            Text(
                                text = name,
                                fontSize = AuroraTextPrefs.fs(9f),
                                color = if (d?.matches?.contains(name) == true) accent else AuroraTextPrefs.sub(0.66f),
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "KMI 以 uname -r 为准（SubLevel 不属于 KMI）；内核版本与 Android 版本不一定一致。" +
                                "本页只做只读探测与公共存储导出，不加载 KO、不刷 boot、不改系统分区。",
                            fontSize = AuroraTextPrefs.fs(9f),
                            color = amber,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LkmChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF43D9A3)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.30f), Color(0xFF58CDE4).copy(alpha = 0.22f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.10f), fg.copy(alpha = 0.07f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(10f),
            fontWeight = FontWeight.Medium,
            color = if (primary) accent else AuroraTextPrefs.sub(0.88f),
        )
    }
}
