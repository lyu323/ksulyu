package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text

/**
 * 「内核」页：把 v58 内核架构层做成可见、可展开、可复制的自检卡。
 * 全部只读：不执行 shell、不加载 .ko、不刷 boot、不联网。
 */
@Composable
fun AuroraKernelCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val fg = AuroraTextPrefs.fg()
    var panel by remember { mutableStateOf(0) }   // 0 模式 / 1 矩阵 / 2 授信 / 3 本机
    var detectText by remember { mutableStateOf("点「本机探测」读取 uname -r 与内置资产命中") }
    var picked by remember { mutableStateOf<AuroraKernelArch.Asset?>(null) }

    fun copyOut(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · $label", text))
        Toast.makeText(context, "$label 已复制", Toast.LENGTH_SHORT).show()
    }

    AuroraGlassCard(cornerRadius = AuroraTokens.Card, contentPadding = AuroraTokens.CardPadding) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AuroraTokens.Panel))
                .background(auroraReadablePanel())
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "内核架构 · v58",
                    fontSize = AuroraTextPrefs.fs(AuroraTokens.TitleFs),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${AuroraLkmLocal.KMI_TABLE.size} KMI × ${AuroraKernelArch.ARCHS.size} 架构 = ${AuroraKernelArch.ASSETS.size} 份",
                    fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
                    color = AuroraTextPrefs.sub(0.85f),
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap)) {
                listOf("模式", "矩阵", "授信", "本机").forEachIndexed { i, name ->
                    KernelChip(name, panel == i) { panel = i }
                }
            }

            when (panel) {
                0 -> {
                    AuroraKernelArch.Mode.values().forEach { m ->
                        KernelLine(m.label, m.desc)
                        KernelLine("边界", m.boundary)
                    }
                    KernelLine("内置", "APK assets/lkm 下真实存在的 18 份 .ko；GKI 内核镜像不内置")
                }
                1 -> {
                    AuroraKernelArch.byKmi().forEach { (kmi, list) ->
                        Text(
                            text = "$kmi · ${list.first().kernelMajor} · ${list.first().android}",
                            fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
                            fontWeight = FontWeight.Medium,
                            color = fg,
                        )
                        list.forEach { a ->
                            KernelChip(a.name, picked?.name == a.name) { picked = a }
                        }
                    }
                }
                2 -> {
                    AuroraKernelArch.TRUST_CHAIN.forEach { (k, v) -> KernelLine(k, v) }
                }
                else -> {
                    Text(
                        text = detectText,
                        fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
                        color = AuroraTextPrefs.sub(0.85f),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap)) {
                KernelChip("本机探测", true) {
                    scope.launch {
                        val (list, reason) = AuroraKernelArch.recommended(context)
                        picked = list.firstOrNull()
                        detectText = buildString {
                            val names = if (list.isEmpty()) "（无）" else list.joinToString(" / ") { it.name }
                            appendLine("命中 ${list.size} 份：$names")
                            append("判定：$reason")
                        }.trimEnd()
                    }
                }
                KernelChip("复制加载命令", true) { copyOut("LKM 加载命令", AuroraKernelArch.loadCommands(picked)) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap)) {
                KernelChip("复制内核矩阵", true) { copyOut("内核架构报告", AuroraKernelArch.report()) }
                KernelChip("复制完整内核诊断", true) {
                    scope.launch { copyOut("完整内核诊断", AuroraKernelArch.fullReport(context)) }
                }
            }
            KernelLine(
                "边界",
                "管理器只做资产索引与命令引导；KMI 必须严格匹配，刷/加载前备份 boot 与数据",
            )
        }
    }
}

@Composable
private fun KernelLine(label: String, value: String) {
    Text(
        text = "$label · $value",
        fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
        color = AuroraTextPrefs.sub(0.85f),
    )
}

@Composable
private fun KernelChip(text: String, primary: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AuroraTokens.Chip))
            .background(AuroraTokens.chipBrush(primary, AuroraTextPrefs.fg()))
            .clickable(onClick = onClick)
            .padding(horizontal = AuroraTokens.ChipPaddingH, vertical = AuroraTokens.ChipPaddingV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(AuroraTokens.ChipFs),
            fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}
