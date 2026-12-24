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
 * 首页工具中心：按设备能力显隐分页，一次只渲染一页，首页不再需要长距离上下滑动。
 * root 设备不展示 Shizuku / 内置无线调试；无 root 但 Shizuku 已授权时只展示 Shizuku。
 */
@Composable
fun AuroraHubCard() {
    var tab by remember { mutableIntStateOf(0) }
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { AuroraRootState.refresh(); AuroraRootState.watchAuthorization() }

    val tabs = buildList {
        if (!cap.root && !cap.shizuku) add("调试")
        // root 设备首页不再堆「外观与个性化」；主题/图标设置仍在 设置 → 外观与体验。
        if (!cap.root) add("外观")
        add("隐藏")
        if (!cap.root) add("Shizuku")
    }
    val current = if (tab in tabs.indices) tabs[tab] else tabs.firstOrNull() ?: "外观"
    val fg = Color(0xFFEAF2FA)

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        AuroraGlassCard(cornerRadius = 20.dp, contentPadding = 10.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "工具中心", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            !cap.probed -> "检测设备能力…"
                            cap.root -> "root 设备 · 已收敛调试与外观入口"
                            cap.shizuku -> "Shizuku 授权 · 已收敛调试入口"
                            else -> "无 root · 显示完整引导"
                        },
                        fontSize = 10.sp, color = fg.copy(alpha = 0.55f),
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    itemsIndexed(tabs) { _, name ->
                        HubChip(name, name == current) { tab = tabs.indexOf(name).coerceAtLeast(0) }
                    }
                }
            }
        }
        if (cap.root) {
            Text(
                text = "root 模式已收起外观面板；主题 / 背景 / 图标 / 启动动画在 设置 → 外观与体验 调整",
                fontSize = 10.sp, color = fg.copy(alpha = 0.62f),
            )
        }
        when (current) {
            "调试" -> AuroraWirelessAdbCard()
            "外观" -> AuroraPersonalizeCard()
            "隐藏" -> AuroraHideEnvCard()
            "Shizuku" -> AuroraShizukuCard()
        }
    }
}

@Composable
private fun HubChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = Color(0xFFEAF2FA)
    val accent = Color(0xFF58CDE4)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.30f), Color(0xFF43D9A3).copy(alpha = 0.20f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = if (primary) Color(0xFFB9F0FF) else fg.copy(alpha = 0.85f),
        )
    }
}
