package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/** 四页标签：两套新框架共用，但布局与容器完全不同。 */
@Composable
private fun frameTabs(): List<String> = listOf(
    stringResource(R.string.home),
    stringResource(R.string.superuser),
    stringResource(R.string.module),
    stringResource(R.string.settings),
)

/**
 * 原生界面框架：实色 AppBar + 顶部等宽标签栏 + 直角细边框内容分区 + 底部状态条。
 * 与 MIUI（底部悬浮玻璃栏）/ Material（底部胶囊栏）/ 经典（左侧竖排导航）都不同。
 */
@Composable
fun NativeMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val bg = if (dark) Color(0xFF12171C) else Color(0xFFF7F9FB)
    val bar = if (dark) Color(0xFF1B2229) else Color.White
    val surface = if (dark) Color(0xFF171E24) else Color.White
    val border = if (dark) Color(0xFF33404A) else Color(0xFFD9E0E6)
    val on = if (dark) Color(0xFFEAF1F5) else Color(0xFF152430)
    val dim = if (dark) Color(0xFF8C9AA4) else Color(0xFF7A8894)
    val tabs = frameTabs()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(bar)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "KSUYU",
                style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = on),
            )
            Spacer(Modifier.weight(1f))
            Canvas(Modifier.size(9.dp)) {
                drawCircle(accent)
                drawCircle(Color.White.copy(alpha = 0.7f), radius = 2.dp.toPx())
            }
            Spacer(Modifier.width(8.dp))
            BasicText(
                text = "NATIVE FRAME",
                style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = dim, letterSpacing = 1.2.sp),
            )
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(border))
        Row(modifier = Modifier.fillMaxWidth().height(54.dp).background(bar)) {
            tabs.forEachIndexed { i, label ->
                val sel = i == selectedPage
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable { onSelectPage(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FrameIcon(index = i, tint = if (sel) accent else dim, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        BasicText(
                            text = label,
                            style = TextStyle(
                                fontSize = 12.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) on else dim,
                            ),
                        )
                        val count = badges.getOrElse(i) { 0 }
                        if (count > 0) {
                            Spacer(Modifier.width(4.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(accent.copy(alpha = 0.18f))
                                    .padding(horizontal = 4.dp),
                            ) {
                                BasicText(count.toString(), style = TextStyle(fontSize = 9.sp, color = accent))
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(if (sel) Brush.horizontalGradient(listOf(accent, Color(0xFF8E9CFF))) else SolidColor(Color.Transparent))
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 7.dp)
                .background(surface)
                .border(1.dp, border)
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(Brush.horizontalGradient(listOf(accent, Color(0xFF58CDE4), Color(0xFF8E9CFF))))
                )
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    content(0.dp)
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .background(bar)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                text = "KSUYU · NATIVE",
                style = TextStyle(fontSize = 10.sp, color = dim, letterSpacing = 1.sp),
            )
            Spacer(Modifier.weight(1f))
            BasicText(text = tabs.getOrElse(selectedPage) { "" }, style = TextStyle(fontSize = 10.sp, color = accent))
        }
    }
}

/**
 * 经典界面框架：左侧竖排方形导航 + 双层边框实色卡片 + 双线标题带 + 窄状态条。
 * 复古仪表盘式结构，与 MIUI 的玻璃卡片、Material 的分段列表在框架层完全分开。
 */
@Composable
fun ClassicMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val bg = if (dark) Color(0xFF101418) else Color(0xFFF2F4F6)
    val rail = if (dark) Color(0xFF191F25) else Color(0xFFE9EDF1)
    val card = if (dark) Color(0xFF1C2229) else Color.White
    val border = if (dark) Color(0xFF3A4650) else Color(0xFFC8D0D8)
    val inner = if (dark) Color(0xFF2C3740) else Color(0xFFE3E8ED)
    val on = if (dark) Color(0xFFEDF2F6) else Color(0xFF1A232B)
    val dim = if (dark) Color(0xFF8695A1) else Color(0xFF71808C)
    val tabs = frameTabs()

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight()
                .background(rail)
                .border(androidx.compose.foundation.BorderStroke(1.dp, border))
        ) {
            Box(modifier = Modifier.fillMaxWidth().height(70.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(34.dp)) {
                    val p = Path().apply {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width, size.height / 2)
                        lineTo(size.width / 2, size.height)
                        lineTo(0f, size.height / 2)
                        close()
                    }
                    drawPath(p, Brush.linearGradient(listOf(accent, Color(0xFF8E9CFF))))
                    drawPath(p, Color.White.copy(alpha = 0.45f), style = Stroke(width = 1.5.dp.toPx()))
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(border))
            tabs.forEachIndexed { i, label ->
                val sel = i == selectedPage
                Row(modifier = Modifier.fillMaxWidth().height(74.dp)) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .fillMaxHeight()
                            .background(if (sel) accent else Color.Transparent)
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectPage(i) }
                            .background(if (sel) accent.copy(alpha = 0.10f) else Color.Transparent),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        FrameIcon(index = i, tint = if (sel) accent else dim, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.height(5.dp))
                        BasicText(
                            text = label,
                            style = TextStyle(
                                fontSize = 10.sp,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                color = if (sel) on else dim,
                            ),
                        )
                        val count = badges.getOrElse(i) { 0 }
                        if (count > 0) {
                            BasicText(
                                text = count.toString(),
                                style = TextStyle(fontSize = 9.sp, color = accent, fontWeight = FontWeight.Bold),
                            )
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(inner))
            }
            Spacer(Modifier.weight(1f))
            BasicText(
                text = "CLASSIC",
                style = TextStyle(fontSize = 9.sp, color = dim, letterSpacing = 1.sp),
                modifier = Modifier.padding(start = 10.dp, bottom = 12.dp),
            )
        }
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = tabs.getOrElse(selectedPage) { "" },
                    style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = on),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(accent.copy(alpha = 0.14f))
                        .padding(horizontal = 7.dp, vertical = 3.dp),
                ) {
                    BasicText(
                        text = "KSUYU",
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent, letterSpacing = 1.sp),
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(border))
            Box(Modifier.fillMaxWidth().height(3.dp).background(accent.copy(alpha = 0.35f)))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 7.dp, end = 9.dp, top = 8.dp, bottom = 6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(card)
                    .border(1.dp, border, RoundedCornerShape(8.dp))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(4.dp)
                        .border(1.dp, inner, RoundedCornerShape(5.dp))
                ) {
                    content(0.dp)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .background(rail)
                    .navigationBarsPadding()
            ) {
                Box(Modifier.fillMaxWidth().height(1.dp).background(border))
            }
        }
    }
}

/** 自绘几何图标：房子 / 盾 / 四格 / 齿轮环，不依赖任何主题或图标库。 */
@Composable
private fun FrameIcon(index: Int, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = (w * 0.085f).coerceAtLeast(1.2f))
        when (index) {
            0 -> {
                val p = Path().apply {
                    moveTo(w * 0.08f, h * 0.48f)
                    lineTo(w * 0.5f, h * 0.12f)
                    lineTo(w * 0.92f, h * 0.48f)
                    lineTo(w * 0.80f, h * 0.48f)
                    lineTo(w * 0.80f, h * 0.90f)
                    lineTo(w * 0.20f, h * 0.90f)
                    lineTo(w * 0.20f, h * 0.48f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawRect(tint, topLeft = Offset(w * 0.42f, h * 0.62f), size = Size(w * 0.16f, h * 0.28f))
            }
            1 -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    lineTo(w * 0.88f, h * 0.24f)
                    lineTo(w * 0.84f, h * 0.64f)
                    quadraticBezierTo(w * 0.72f, h * 0.86f, w * 0.5f, h * 0.94f)
                    quadraticBezierTo(w * 0.28f, h * 0.86f, w * 0.16f, h * 0.64f)
                    lineTo(w * 0.12f, h * 0.24f)
                    close()
                }
                drawPath(p, tint, style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w * 0.5f, h * 0.49f), style = stroke)
            }
            2 -> {
                val s = w * 0.32f
                val g = w * 0.10f
                listOf(0, 1, 2, 3).forEach { i ->
                    val x = w * 0.10f + (i % 2) * (s + g)
                    val y = h * 0.16f + (i / 2) * (s + g)
                    drawRoundRect(
                        color = tint,
                        topLeft = Offset(x, y),
                        size = Size(s, s),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(w * 0.07f),
                        style = stroke,
                    )
                }
            }
            else -> {
                drawCircle(tint, radius = w * 0.28f, center = Offset(w / 2, h / 2), style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w / 2, h / 2), style = stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45.0)).toFloat()
                    val c = Offset(w / 2, h / 2)
                    drawLine(
                        tint,
                        start = Offset(c.x + kotlin.math.cos(a) * w * 0.31f, c.y + kotlin.math.sin(a) * w * 0.31f),
                        end = Offset(c.x + kotlin.math.cos(a) * w * 0.43f, c.y + kotlin.math.sin(a) * w * 0.43f),
                        strokeWidth = stroke.width,
                    )
                }
            }
        }
    }
}
