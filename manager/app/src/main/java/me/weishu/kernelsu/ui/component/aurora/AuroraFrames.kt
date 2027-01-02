package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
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

/**
 * 所有新框架的导航栏唯一事实来源 = AuroraNavArch 的双轨目的地表。
 * v79 修：此前硬编码 4 项（主页/超级用户/模块/设置），切到精简/原生/经典/玻璃/影院
 * 任一界面风格后，无 root 也会冒出「超级用户」「模块」，且标题用 pageIndex 当下标取值
 * 导致显示「超级用户」而内容是功能页。现在 root=4 项、只读=主页/功能/设置 3 项。
 */
@Composable
private fun frameTabs(): List<String> =
    AuroraNavArch.current().destinations.map { stringResource(it.labelRes) }

/**
 * 图标索引与标签同源：0=主页(房子) 1=超级用户(盾) 2=功能/模块(四格) 3=设置(齿轮)。
 * v80 修：此前 FrameIcon 直接用列表下标 i，只读态第 2 项「功能」画成盾牌（超级用户图标），
 * 最后一项「设置」画成四格；切任何界面风格都会出现「文字已换、图标没换」。
 */
@Composable
private fun frameIcons(): List<Int> =
    AuroraNavArch.current().destinations.map { it.materialOrdinal }

private data class FrameColors(
    val bg: Color, val bar: Color, val card: Color, val border: Color,
    val inner: Color, val on: Color, val dim: Color, val accent: Color,
    val shellTop: Float, val shellMid: Float, val shellBottom: Float,
    val cardAlpha: Float, val barAlpha: Float,
)

@Composable
private fun frameColors(): FrameColors {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val f = AuroraBackgroundPrefs.frameAlphaFactor()
    val tint = auroraLiquidGlassTint(dark)
    val barTint = tint
    val cardTint = tint
    return if (dark) FrameColors(
        bg = Color(0xFF12171C), bar = barTint, card = cardTint,
        border = Color(0xFF3A4650), inner = Color(0xFF2C3740),
        on = Color(0xFFEAF1F5), dim = Color(0xFF9AA8B2), accent = accent,
        shellTop = 0.72f, shellMid = 0.58f, shellBottom = 0.80f,
        cardAlpha = 0.24f * f, barAlpha = 0.40f * f,
    ) else FrameColors(
        bg = Color(0xFFF7F9FB), bar = barTint, card = cardTint,
        border = Color(0xFF7E909E), inner = Color(0xFFA8B6C2),
        on = Color(0xFF152430), dim = Color(0xFF6C7C88), accent = accent,
        shellTop = 0.74f, shellMid = 0.58f, shellBottom = 0.84f,
        cardAlpha = 0.18f * f, barAlpha = 0.30f * f,
    )
}

/** 全屏壁纸底：框架根统一铺满，页面内不再重复绘制，壁纸覆盖整个屏幕。 */
@Composable
private fun FrameWallpaper() {
    Box(Modifier.fillMaxSize()) {
        AuroraPageBackdrop(Modifier.matchParentSize())
        AuroraFrostVeil(Modifier.matchParentSize())
        // 柔化遮罩：保证壁纸看得到，但不抢文字
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xFF0B1420).copy(alpha = AuroraBackgroundPrefs.wallpaperVeil()), Color.Transparent)
                    )
                )
        )
    }
}

/** 磨砂外壳：半透明渐变 + 高光描边，壁纸从底下透出。 */
private fun Modifier.frosted(colors: FrameColors, shape: androidx.compose.ui.graphics.Shape? = null): Modifier {
    val brush = Brush.verticalGradient(
        listOf(
            colors.bar.copy(alpha = colors.barAlpha),
            colors.bar.copy(alpha = colors.barAlpha - 0.14f),
            colors.bar.copy(alpha = (colors.barAlpha + 0.08f).coerceAtMost(0.94f)),
        )
    )
    return this.background(brush).then(
        if (shape != null) Modifier.border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.28f), AuroraBackgroundPrefs.accentColor().copy(alpha = 0.30f))
            ),
            shape,
        ) else Modifier
    )
}

/**
 * 原生界面框架：全屏壁纸 + 顶部磨砂 AppBar + 等宽标签栏 + 细边框内容分区 + 状态条。
 * 与 MIUI（底部悬浮玻璃栏）/ Material（底部胶囊栏）/ 经典（左侧竖排导航）都不同。
 */
@Composable
fun NativeMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val c = frameColors()
    val tabs = frameTabs()
    val nav = AuroraNavArch.current()
    val icons = frameIcons()
    val position = nav.positionOf(selectedPage)
    // 设置页自身已有大标题，框架标题留空避免上下两处「设置」重复
    val frameTitle = if (nav.destinationForPage(selectedPage) == AuroraNavArch.Destination.SETTINGS) ""
        else tabs.getOrElse(position) { "" }
    Box(Modifier.fillMaxSize()) {
        FrameWallpaper()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .frosted(c)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "KSUYU",
                    style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.on),
                )
                Spacer(Modifier.weight(1f))
                Canvas(Modifier.size(9.dp)) {
                    drawCircle(c.accent)
                    drawCircle(Color.White.copy(alpha = 0.45f), radius = 2.dp.toPx())
                }
                Spacer(Modifier.width(8.dp))
                BasicText(
                    text = "NATIVE FRAME",
                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = c.dim, letterSpacing = 1.2.sp),
                )
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.26f)))
            Row(modifier = Modifier.fillMaxWidth().height(54.dp).frosted(c)) {
                tabs.forEachIndexed { i, label ->
                    val sel = i == position
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectPage(nav.pageAt(i)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FrameIcon(index = icons.getOrElse(i) { 3 }, tint = if (sel) c.accent else c.dim, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            BasicText(
                                text = label,
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) c.on else c.dim,
                                ),
                            )
                            val count = badges.getOrElse(i) { 0 }
                            if (count > 0) {
                                Spacer(Modifier.width(4.dp))
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(c.accent.copy(alpha = 0.18f))
                                        .padding(horizontal = 4.dp),
                                ) {
                                    BasicText(count.toString(), style = TextStyle(fontSize = 9.sp, color = c.accent))
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .height(2.dp)
                                .background(
                                    if (sel) Brush.horizontalGradient(listOf(c.accent, Color(0xFF8E9CFF)))
                                    else SolidColor(Color.Transparent)
                                )
                        )
                    }
                }
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(c.card.copy(alpha = c.cardAlpha))
                    .border(1.dp, c.border.copy(alpha = 0.30f))
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                            .background(Brush.horizontalGradient(listOf(c.accent, Color(0xFF58CDE4), Color(0xFF8E9CFF))))
                    )
                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        content(6.dp)
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(26.dp)
                    .frosted(c)
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = "KSUYU · NATIVE",
                    style = TextStyle(fontSize = 10.sp, color = c.dim, letterSpacing = 1.sp),
                )
                Spacer(Modifier.weight(1f))
                BasicText(text = frameTitle, style = TextStyle(fontSize = 10.sp, color = c.accent))
            }
        }
    }
}

/**
 * 经典界面框架：全屏壁纸 + 左侧竖排磨砂导航 + 双层边框实色感卡片 + 双线标题带。
 * 复古仪表盘式结构，与 MIUI 的玻璃卡片、Material 的分段列表在框架层完全分开。
 */
@Composable
fun ClassicMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val c = frameColors()
    val tabs = frameTabs()
    val nav = AuroraNavArch.current()
    val icons = frameIcons()
    val position = nav.positionOf(selectedPage)
    // 设置页自身已有大标题，框架标题留空避免上下两处「设置」重复
    val frameTitle = if (nav.destinationForPage(selectedPage) == AuroraNavArch.Destination.SETTINGS) ""
        else tabs.getOrElse(position) { "" }
    Box(Modifier.fillMaxSize()) {
        FrameWallpaper()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Column(
                modifier = Modifier
                    .width(74.dp)
                    .fillMaxHeight()
                    .frosted(c)
                    .border(androidx.compose.foundation.BorderStroke(1.dp, c.border.copy(alpha = 0.28f)))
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
                        drawPath(p, Brush.linearGradient(listOf(c.accent, Color(0xFF8E9CFF))))
                        drawPath(p, Color.White.copy(alpha = 0.25f), style = Stroke(width = 1.5.dp.toPx()))
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.24f)))
                tabs.forEachIndexed { i, label ->
                    val sel = i == position
                    Row(modifier = Modifier.fillMaxWidth().height(74.dp)) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(if (sel) c.accent else Color.Transparent)
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectPage(nav.pageAt(i)) }
                                .background(if (sel) c.accent.copy(alpha = 0.10f) else Color.Transparent),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            FrameIcon(index = icons.getOrElse(i) { 3 }, tint = if (sel) c.accent else c.dim, modifier = Modifier.size(22.dp))
                            Spacer(Modifier.height(5.dp))
                            BasicText(
                                text = label,
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) c.on else c.dim,
                                ),
                            )
                            val count = badges.getOrElse(i) { 0 }
                            if (count > 0) {
                                BasicText(
                                    text = count.toString(),
                                    style = TextStyle(fontSize = 9.sp, color = c.accent, fontWeight = FontWeight.Bold),
                                )
                            }
                        }
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.inner.copy(alpha = 0.22f)))
                }
                Spacer(Modifier.weight(1f))
                BasicText(
                    text = "CLASSIC",
                    style = TextStyle(fontSize = 9.sp, color = c.dim, letterSpacing = 1.sp),
                    modifier = Modifier.padding(start = 10.dp, bottom = 12.dp),
                )
            }
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .frosted(c)
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BasicText(
                        text = frameTitle,
                        style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.Bold, color = c.on),
                    )
                    Spacer(Modifier.weight(1f))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(c.accent.copy(alpha = 0.14f))
                            .padding(horizontal = 7.dp, vertical = 3.dp),
                    ) {
                        BasicText(
                            text = "KSUYU",
                            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.accent, letterSpacing = 1.sp),
                        )
                    }
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.28f)))
                Box(Modifier.fillMaxWidth().height(3.dp).background(c.accent.copy(alpha = 0.35f)))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(start = 7.dp, end = 9.dp, top = 8.dp, bottom = 6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    c.card.copy(alpha = c.cardAlpha + 0.08f),
                                    c.card.copy(alpha = c.cardAlpha),
                                    c.card.copy(alpha = (c.cardAlpha + 0.10f).coerceAtMost(0.94f)),
                                )
                            )
                        )
                        .border(1.dp, c.border.copy(alpha = 0.32f), RoundedCornerShape(8.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(4.dp)
                            .border(1.dp, c.inner.copy(alpha = 0.26f), RoundedCornerShape(5.dp))
                    ) {
                        content(6.dp)
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                        .frosted(c)
                        .navigationBarsPadding()
                ) {
                    Box(Modifier.fillMaxWidth().height(1.dp).background(c.border.copy(alpha = 0.28f)))
                }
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
                        cornerRadius = CornerRadius(w * 0.07f),
                        style = stroke,
                    )
                }
            }
            else -> {
                drawCircle(tint, radius = w * 0.28f, center = Offset(w / 2, h / 2), style = stroke)
                drawCircle(tint, radius = w * 0.10f, center = Offset(w / 2, h / 2), style = stroke)
                for (i in 0 until 8) {
                    val a = Math.toRadians((i * 45.0)).toFloat()
                    val cc = Offset(w / 2, h / 2)
                    drawLine(
                        tint,
                        start = Offset(cc.x + kotlin.math.cos(a) * w * 0.31f, cc.y + kotlin.math.sin(a) * w * 0.31f),
                        end = Offset(cc.x + kotlin.math.cos(a) * w * 0.43f, cc.y + kotlin.math.sin(a) * w * 0.43f),
                        strokeWidth = stroke.width,
                    )
                }
            }
        }
    }
}


/**
 * 琉璃界面：全屏壁纸 + 顶部悬浮胶囊标签栏 + 大圆角低遮盖玻璃内容区 + 底部高光线。
 * 与原生（顶栏+等宽标签）、经典（左侧竖排）、MIUI/Material（底部栏）都不同。
 */
@Composable
fun GlassMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val c = frameColors()
    val tabs = frameTabs()
    val nav = AuroraNavArch.current()
    val icons = frameIcons()
    val position = nav.positionOf(selectedPage)
    // 设置页自身已有大标题，框架标题留空避免上下两处「设置」重复
    val frameTitle = if (nav.destinationForPage(selectedPage) == AuroraNavArch.Destination.SETTINGS) ""
        else tabs.getOrElse(position) { "" }
    Box(Modifier.fillMaxSize()) {
        FrameWallpaper()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(horizontal = 12.dp),
        ) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .frosted(c, RoundedCornerShape(26.dp))
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { i, label ->
                    val sel = i == position
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (sel) c.accent.copy(alpha = 0.22f) else Color.Transparent)
                            .border(
                                1.dp,
                                if (sel) c.accent.copy(alpha = 0.55f) else Color.Transparent,
                                RoundedCornerShape(20.dp),
                            )
                            .clickable { onSelectPage(nav.pageAt(i)) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FrameIcon(index = icons.getOrElse(i) { 3 }, tint = if (sel) c.accent else c.dim, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            BasicText(
                                text = label,
                                style = TextStyle(
                                    fontSize = 11.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) c.on else c.dim,
                                ),
                            )
                            val count = badges.getOrElse(i) { 0 }
                            if (count > 0) {
                                Spacer(Modifier.width(3.dp))
                                BasicText(count.toString(), style = TextStyle(fontSize = 9.sp, color = c.accent))
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                c.card.copy(alpha = c.cardAlpha * 0.55f),
                                c.card.copy(alpha = c.cardAlpha * 0.38f),
                                c.card.copy(alpha = c.cardAlpha * 0.62f),
                            )
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.26f), RoundedCornerShape(28.dp)),
            ) {
                Column {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 44.dp, vertical = 6.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent)
                                )
                            )
                    )
                    Box(Modifier.weight(1f).fillMaxWidth()) { content(6.dp) }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(24.dp)
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText("KSUYU · GLASS", style = TextStyle(fontSize = 10.sp, color = c.dim, letterSpacing = 1.sp))
                Spacer(Modifier.weight(1f))
                BasicText(
                    frameTitle,
                    style = TextStyle(fontSize = 10.sp, color = c.accent, letterSpacing = 1.sp),
                )
            }
        }
    }
}

/**
 * 影院界面：上下暗化渐变（壁纸中段清晰）+ 无边框宽幅内容 + 底部大胶囊四图标导航。
 */
@Composable
fun CinemaMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val c = frameColors()
    val tabs = frameTabs()
    val nav = AuroraNavArch.current()
    val icons = frameIcons()
    val position = nav.positionOf(selectedPage)
    // 设置页自身已有大标题，框架标题留空避免上下两处「设置」重复
    val frameTitle = if (nav.destinationForPage(selectedPage) == AuroraNavArch.Destination.SETTINGS) ""
        else tabs.getOrElse(position) { "" }
    Box(Modifier.fillMaxSize()) {
        FrameWallpaper()
        // 只在上下边缘压暗，中间大段壁纸保持清晰
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF0A1018).copy(alpha = 0.42f),
                        Color.Transparent,
                        Color.Transparent,
                        Color(0xFF0A1018).copy(alpha = 0.52f),
                    )
                )
            )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = frameTitle,
                    style = TextStyle(fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Color.White),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.accent.copy(alpha = 0.22f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    BasicText(
                        "KSUYU",
                        style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = c.accent, letterSpacing = 1.4.sp),
                    )
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) { content(6.dp) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .clip(RoundedCornerShape(30.dp))
                    .frosted(c, RoundedCornerShape(30.dp))
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(62.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { i, label ->
                        val sel = i == position
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectPage(nav.pageAt(i)) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            FrameIcon(index = icons.getOrElse(i) { 3 }, tint = if (sel) c.accent else c.dim, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.height(3.dp))
                            BasicText(
                                text = label,
                                style = TextStyle(
                                    fontSize = 10.sp,
                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal,
                                    color = if (sel) c.on else c.dim,
                                ),
                            )
                            val count = badges.getOrElse(i) { 0 }
                            if (count > 0) {
                                BasicText(count.toString(), style = TextStyle(fontSize = 9.sp, color = c.accent))
                            }
                            if (sel) {
                                Spacer(Modifier.height(3.dp))
                                Box(
                                    Modifier
                                        .width(22.dp)
                                        .height(2.dp)
                                        .clip(RoundedCornerShape(1.dp))
                                        .background(c.accent)
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}


/**
 * 精简界面：只保留核心功能 UI 的极简框架。
 * 无外壳、无标签栏、无状态条、无边框内容区；壁纸完全清晰，
 * 顶部仅一行小标题，底部一条 44dp 纯图标胶囊导航（无文字 / 无角标）。
 */
@Composable
fun CompactMainFrame(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit,
    badges: List<Int>,
    content: @Composable (Dp) -> Unit,
) {
    val c = frameColors()
    val tabs = frameTabs()
    val nav = AuroraNavArch.current()
    val icons = frameIcons()
    val position = nav.positionOf(selectedPage)
    // 设置页自身已有大标题，框架标题留空避免上下两处「设置」重复
    val frameTitle = if (nav.destinationForPage(selectedPage) == AuroraNavArch.Destination.SETTINGS) ""
        else tabs.getOrElse(position) { "" }
    Box(Modifier.fillMaxSize()) {
        FrameWallpaper()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BasicText(
                    text = frameTitle,
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = c.on),
                )
                Spacer(Modifier.weight(1f))
                Canvas(Modifier.size(7.dp)) { drawCircle(c.accent) }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, c.accent.copy(alpha = 0.55f), Color.Transparent)
                        )
                    )
            )
            Box(Modifier.weight(1f).fillMaxWidth()) { content(6.dp) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 26.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .frosted(c, RoundedCornerShape(24.dp))
                    .navigationBarsPadding(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(44.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    tabs.forEachIndexed { i, _ ->
                        val sel = i == position
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable { onSelectPage(nav.pageAt(i)) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            FrameIcon(index = icons.getOrElse(i) { 3 }, tint = if (sel) c.accent else c.dim, modifier = Modifier.size(19.dp))
                            Spacer(Modifier.height(3.dp))
                            Box(
                                Modifier
                                    .size(3.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (sel) c.accent else Color.Transparent)
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}
