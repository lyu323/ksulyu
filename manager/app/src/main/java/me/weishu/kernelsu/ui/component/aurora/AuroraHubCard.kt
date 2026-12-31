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
 * 工具中心：root 与非 root 都走「状态行 + 横滑标签 + 一次只渲染一页」，
 * 避免首页多张卡竖排撑长、降低滑动时的重组开销；文字跟随 AuroraTextPrefs。
 */
@Composable
fun AuroraHubCard() {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRootState.refresh(); AuroraRootState.watchAuthorization() }

    // root 分支：默认「隐藏」页，其余卡按需切换，一次只渲染一张。
    if (cap.root) {
        val tabs = listOf("隐藏", "路线", "对照", "Profile", "KPM")
        var tab by remember { mutableIntStateOf(0) }
        val current = tabs[tab.coerceIn(0, tabs.lastIndex)]
        val rootFg = AuroraTextPrefs.fg()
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
                        Text(text = "环境工具", fontSize = AuroraTextPrefs.fs(13f),
                            fontWeight = FontWeight.Bold, color = rootFg)
                        Spacer(Modifier.width(8.dp))
                        Text(text = "一次只渲染一页 · 点标签切换",
                            fontSize = AuroraTextPrefs.fs(10f), color = AuroraTextPrefs.sub(0.85f))
                    }
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        contentPadding = PaddingValues(horizontal = 1.dp),
                    ) {
                        itemsIndexed(tabs) { i, name -> HubChip(name, name == current) { tab = i } }
                    }
                }
            }
            // 每个标签显式映射；新增标签若漏配不会静默落到别的卡
            when (current) {
                "隐藏" -> AuroraChunqiuHideCard()
                "路线" -> AuroraRouteCard()
                "对照" -> AuroraNovaCard()
                "Profile" -> AuroraAppProfileCard()
                "KPM" -> AuroraKpmCard()
                else -> Unit
            }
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
    val tabs = listOf("调试", "外观", "检查", "Shizuku", "对照", "路线", "Profile", "KPM")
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
            "路线" -> AuroraRouteCard()
            "Profile" -> AuroraAppProfileCard()
            "KPM" -> AuroraKpmCard()
            "Shizuku" -> AuroraShizukuCard()
            else -> Unit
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
                    listOf(accent.copy(alpha = 0.34f), Color(0xFF43D9A3).copy(alpha = 0.18f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.08f), fg.copy(alpha = 0.05f))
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
