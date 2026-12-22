package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/**
 * Aurora Glass: lightweight liquid-glass surfaces for the Manager.
 * Real backdrop blur is provided by miuix; this adds translucency, refracted rims and highlights.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    // 原生 / 经典框架已在根层铺满整屏壁纸，页面内不再画，避免出现"中间一条壁纸"。
    if (AuroraUiStyle.isNewFrame) return
    AuroraPageBackdrop(modifier = modifier)
}

@Composable
fun AuroraGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val dark = isInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val solid = !AuroraUiStyle.isAurora
    val glass = AuroraBackgroundPrefs.glass
    val useLegacy = AuroraUiStyle.isAurora && AuroraBackgroundPrefs.glassEffect == 0
    val topAlpha = when (glass) {
        1 -> if (dark) 0.115f else 0.76f
        2 -> if (dark) 0.16f else 0.86f
        else -> if (dark) 0.085f else 0.60f
    }
    val bottomAlpha = when (glass) {
        1 -> if (dark) 0.045f else 0.43f
        2 -> if (dark) 0.07f else 0.60f
        else -> if (dark) 0.028f else 0.30f
    }
    val accent = AuroraBackgroundPrefs.accentColor()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    // 玻璃效果主题：水晶 / 雾面 / 液态 / 彩玻。所有界面风格共用，
    // 低遮盖系数让根层自定义背景（含图片）清晰透出，描边保证文字对比。
    val container = when (AuroraBackgroundPrefs.glassEffect) {
        1 -> listOf(
            Color.White.copy(alpha = ((if (dark) 0.20f else 0.46f) * f).coerceAtMost(0.92f)),
            Color.White.copy(alpha = ((if (dark) 0.12f else 0.30f) * f).coerceAtMost(0.92f)),
        )
        2 -> listOf(
            accent.copy(alpha = (0.18f * f).coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (0.10f * f).coerceAtMost(0.92f)),
        )
        3 -> listOf(
            accent.copy(alpha = (0.20f * f).coerceAtMost(0.92f)),
            Color(0xFF8E9CFF).copy(alpha = (0.15f * f).coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (0.12f * f).coerceAtMost(0.92f)),
        )
        else -> listOf(
            Color.White.copy(alpha = ((if (dark) 0.11f else 0.26f) * f).coerceAtMost(0.92f)),
            Color.White.copy(alpha = ((if (dark) 0.05f else 0.14f) * f).coerceAtMost(0.92f)),
        )
    }
    // 旧三档通透度仍作用于非框架风格的首页卡
    val legacy = if (solid) 0f else (topAlpha + bottomAlpha) * 0.5f
    val rim = Brush.linearGradient(
        colors = if (solid) {
            listOf(
                (if (dark) Color.White else Color.Black).copy(alpha = 0.22f),
                (if (dark) Color.White else Color.Black).copy(alpha = 0.10f),
                accent.copy(alpha = 0.30f),
            )
        } else if (dark) {
            listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.05f), accent.copy(alpha = 0.22f))
        } else {
            listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.30f), accent.copy(alpha = 0.34f))
        }
    )
    var base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Brush.linearGradient(if (useLegacy) listOf(Color.White.copy(alpha = topAlpha), Color.White.copy(alpha = bottomAlpha)) else container))
        .border(width = 1.dp, brush = rim, shape = shape)
    if (onClick != null) {
        base = base.clickable(role = Role.Button, onClick = onClick)
    }
    Box(modifier = base) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .size(width = 118.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.50f else 0.95f), Color.Transparent)
                    )
                )
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp)
                .size(width = 140.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, accent.copy(alpha = if (dark) 0.42f else 0.55f), Color.Transparent)
                    )
                )
                .align(Alignment.BottomCenter)
        )
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun AuroraBadge(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF54D6B6),
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (isInDarkTheme()) 0.16f else 0.13f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, RoundedCornerShape(50))
        )
        Text(
            text = text,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AuroraIconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = colorScheme.primary,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.07f))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(size * 0.52f),
            tint = tint,
        )
    }
}

@Composable
fun AuroraSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
