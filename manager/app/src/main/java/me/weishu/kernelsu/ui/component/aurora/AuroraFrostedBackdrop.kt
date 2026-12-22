package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/**
 * 执行 / 刷入 / 脚本输出等覆盖页专用：不透明渐变底 + 真实高斯模糊光斑 + 柔光蒙层。
 * 解决原先玻璃页过度透明、下方模块页内容穿透的问题。
 */
@Composable
fun AuroraFrostedBackdrop(modifier: Modifier = Modifier) {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val base = if (dark) Color(0xFF0A1620) else Color(0xFFF3F8FC)
    Box(modifier = modifier.background(base)) {
        // 光斑本身再做一次高斯模糊，得到柔和的磨砂渐变而不是硬边色块
        Canvas(
            modifier = Modifier
                .matchParentSize()
                .blur(36.dp)
        ) {
            drawAuroraGlow(dark, accent)
        }
        // 竖向渐变蒙层：上浅下深，保证文字可读、下方页面不再透出
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            base.copy(alpha = 0.42f),
                            base.copy(alpha = 0.76f),
                            base.copy(alpha = 0.94f),
                        )
                    )
                )
        )
        // 强调色斜向渐变，呼应极光主题
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.linearGradient(
                        listOf(
                            accent.copy(alpha = 0.10f),
                            Color.Transparent,
                            Color(0xFF8E9CFF).copy(alpha = 0.08f),
                        )
                    )
                )
        )
    }
}

private fun DrawScope.drawAuroraGlow(dark: Boolean, accent: Color) {
    val s = size
    val g1 = if (dark) 0.52f else 0.62f
    val g2 = if (dark) 0.42f else 0.50f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF58CDE4).copy(alpha = g1), Color.Transparent),
            center = Offset(s.width * 0.82f, s.height * 0.16f),
            radius = s.width * 1.05f,
        ),
        center = Offset(s.width * 0.82f, s.height * 0.16f),
        radius = s.width * 1.05f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF8E9CFF).copy(alpha = g2), Color.Transparent),
            center = Offset(s.width * 0.12f, s.height * 0.52f),
            radius = s.width * 0.92f,
        ),
        center = Offset(s.width * 0.12f, s.height * 0.52f),
        radius = s.width * 0.92f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = g2 * 0.8f), Color.Transparent),
            center = Offset(s.width * 0.62f, s.height * 0.88f),
            radius = s.width * 0.85f,
        ),
        center = Offset(s.width * 0.62f, s.height * 0.88f),
        radius = s.width * 0.85f,
    )
}
