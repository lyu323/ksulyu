package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text


/**
 * 工具中心：root 设备完全不渲染（无标题、无状态、无任何提示）；
 * 非 root 显示 Shizuku / adb 授权状态与分页，一次只渲染一页。
 */
@Composable
fun AuroraHubCard() {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRootState.refresh(); AuroraRootState.watchAuthorization() }

    // root 权限：整块工具中心隐藏，不留任何提示文字；隐藏环境走词条驱动的紧凑卡片。
    if (cap.root) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            AuroraChunqiuHideCard()
            AuroraNovaCard()
            AuroraAppProfileCard()
            AuroraKpmCard()
        }
        return
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val adb = AuroraWirelessAdb.secureSettingsGranted(context)
    val status = when {
        cap.shizuku && adb -> "Shizuku / adb 已授权"
        cap.shizuku -> "Shizuku 已授权"
        adb -> "adb 已授权"
        else -> "Shizuku / adb 未授权"
    }
    val tabs = listOf("调试", "外观", "检查", "Shizuku", "对照", "Profile", "KPM")
    var tab by remember { mutableIntStateOf(0) }
    val current = tabs[tab.coerceIn(0, tabs.lastIndex)]
    val fg = AuroraTextPrefs.fg()

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(auroraReadablePanel())
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "工具中心", fontSize = AuroraTextPrefs.fs(13f), fontWeight = FontWeight.Bold, color = fg)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = status,
                        fontSize = AuroraTextPrefs.fs(10f),
                        color = if (status.endsWith("未授权")) Color(0xFFFFB454) else Color(0xFF43D9A3),
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    itemsIndexed(tabs) { i, name ->
                        HubChip(name, name == current) { tab = i }
                    }
                }
            }
        }
        when (current) {
            "调试" -> AuroraWirelessAdbCard()
            "外观" -> AuroraPersonalizeCard()
            "检查" -> AuroraChunqiuHideCard()
            "对照" -> AuroraNovaCard()
            "Profile" -> AuroraAppProfileCard()
            "KPM" -> AuroraKpmCard()
            else -> AuroraShizukuCard()
        }
    }
}

@Composable
private fun HubChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF58CDE4)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.30f), Color(0xFF43D9A3).copy(alpha = 0.20f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text, fontSize = AuroraTextPrefs.fs(11f), fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}
