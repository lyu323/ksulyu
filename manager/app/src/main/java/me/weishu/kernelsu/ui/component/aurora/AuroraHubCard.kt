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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

private val hubTabs = listOf("调试", "外观", "隐藏", "Shizuku")

/**
 * 首页工具中心：把原来 4 张纵向堆叠的卡片收进一个分页卡，
 * 一次只渲染一页内容，首页不再需要长距离上下滑动。
 */
@Composable
fun AuroraHubCard() {
    var tab by remember { mutableIntStateOf(0) }
    val fg = Color(0xFFEAF2FA)
    val accent = Color(0xFF58CDE4)

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        AuroraGlassCard(cornerRadius = 20.dp, contentPadding = 10.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "工具中心", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
                    Spacer(Modifier.width(8.dp))
                    Text(text = "单页切换 · 不撑长首页", fontSize = 10.sp, color = fg.copy(alpha = 0.55f))
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    itemsIndexed(hubTabs) { i, name ->
                        HubChip(name, i == tab) { tab = i }
                    }
                }
            }
        }
        when (tab) {
            0 -> AuroraWirelessAdbCard()
            1 -> AuroraPersonalizeCard()
            2 -> AuroraHideEnvCard()
            else -> AuroraShizukuCard()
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
