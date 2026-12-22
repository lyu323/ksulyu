package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay
import me.weishu.kernelsu.ui.theme.isInDarkTheme

private val SplashMint = Color(0xFF43D9A3)
private val SplashCyan = Color(0xFF58CDE4)
private val SplashViolet = Color(0xFF8E9CFF)
private val SplashPink = Color(0xFFFF8FB1)

/** 允许设置页 / 首页「预览启动动画」随时重播。 */
object AuroraSplashController {
    val replay = mutableIntStateOf(0)
    /** 仅本次启动强制使用的动画样式；-1 表示跟随用户偏好。 */
    val oneShotStyle = mutableIntStateOf(-1)

    fun request() { replay.intValue++ }

    fun showOnce(style: Int) {
        oneShotStyle.intValue = style
        replay.intValue++
    }

    fun clearOnce() { oneShotStyle.intValue = -1 }
}

/** 纯图形启动动画：6 套样式，无任何品牌文字，带粒子、扫光与进度条。 */
@Composable
fun AuroraSplashOverlay() {
    var visible by remember { mutableStateOf(true) }
    val replayToken = AuroraSplashController.replay.intValue
    val oneShot = AuroraSplashController.oneShotStyle.intValue
    val style = if (oneShot >= 0) oneShot else AuroraBackgroundPrefs.splashStyle
    LaunchedEffect(replayToken) {
        visible = true
        delay(1650)
        visible = false
        AuroraSplashController.clearOnce()
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(420)) + scaleOut(animationSpec = tween(480), targetScale = 1.08f),
    ) {
        val dark = isInDarkTheme()
        val transition = rememberInfiniteTransition(label = "aurora-splash")
        val spin by transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "spin",
        )
        val cycle by transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
            label = "cycle",
        )
        val pulse by transition.animateFloat(
            initialValue = 0.82f, targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
            label = "pulse",
        )
        val reveal by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(720),
            label = "reveal",
        )
        val progress by animateFloatAsState(
            targetValue = 1f,
            animationSpec = tween(1500, easing = LinearEasing),
            label = "progress",
        )
        val accent = AuroraBackgroundPrefs.accentColor()
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawSplashBackdrop(dark, accent, cycle)
                val c = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension * 0.175f
                when (style) {
                    AuroraBackgroundPrefs.SPLASH_STARWAY -> drawStarway(c, r, spin, cycle, pulse, reveal, accent)
                    AuroraBackgroundPrefs.SPLASH_PULSE -> drawPulse(c, r, cycle, pulse, reveal, accent)
                    AuroraBackgroundPrefs.SPLASH_VORTEX -> drawVortex(c, r, spin, cycle, pulse, reveal, accent)
                    AuroraBackgroundPrefs.SPLASH_GRID -> drawGrid(c, r, spin, cycle, reveal, accent)
                    AuroraBackgroundPrefs.SPLASH_ORBIT -> drawOrbit(c, r, spin, cycle, pulse, reveal, accent)
                    AuroraBackgroundPrefs.SPLASH_BUTTERFLY -> drawButterfly(c, r, progress, spin, reveal, accent, dark)
                    else -> drawRings(c, r, spin, cycle, pulse, reveal, accent)
                }
                drawProgressBar(progress, reveal, accent, dark)
            }
            if (style == AuroraBackgroundPrefs.SPLASH_BUTTERFLY) {
                SplashFlyInText(replayToken, accent, dark)
            }
        }
    }
}

private fun DrawScope.drawSplashBackdrop(dark: Boolean, accent: Color, cycle: Float) {
    val s = size
    drawRect(if (dark) Color(0xFF06131B) else Color(0xFFF3F8FC))
    val wave = cycle * 6.2831853f
    val c1 = Offset(s.width * (0.78f + sin(wave) * 0.05f), s.height * (0.28f + cos(wave) * 0.04f))
    val c2 = Offset(s.width * (0.18f - cos(wave) * 0.04f), s.height * (0.74f + sin(wave) * 0.03f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(SplashCyan.copy(alpha = if (dark) 0.36f else 0.46f), Color.Transparent),
            center = c1, radius = s.width * 0.92f,
        ),
        center = c1, radius = s.width * 0.92f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(SplashViolet.copy(alpha = if (dark) 0.30f else 0.36f), Color.Transparent),
            center = c2, radius = s.width * 0.86f,
        ),
        center = c2, radius = s.width * 0.86f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = if (dark) 0.20f else 0.26f), Color.Transparent),
            center = Offset(s.width / 2, s.height / 2), radius = s.width * 0.55f,
        ),
        center = Offset(s.width / 2, s.height / 2), radius = s.width * 0.55f,
    )
}

private fun DrawScope.drawRings(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    val core = r * 0.42f * pulse * reveal
    drawCircle(
        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.75f * reveal), Color.Transparent), center = c, radius = core * 2.4f),
        center = c, radius = core * 2.4f,
    )
    drawCircle(color = Color.White.copy(alpha = 0.85f * reveal), radius = core * 0.36f, center = c)
    val specs = listOf(
        Triple(1.0f, 220f, 6.dp.toPx()),
        Triple(1.55f, 150f, 3.dp.toPx()),
        Triple(2.15f, 100f, 2.dp.toPx()),
    )
    specs.forEachIndexed { i, (mul, sweep, width) ->
        val colors = when (i) {
            0 -> listOf(SplashMint, SplashCyan, SplashViolet, Color.Transparent)
            1 -> listOf(SplashCyan, accent, Color.Transparent, SplashMint)
            else -> listOf(SplashViolet, Color.Transparent, accent, Color.Transparent)
        }
        drawArc(
            brush = Brush.sweepGradient(colors, center = c),
            startAngle = if (i % 2 == 0) spin else -spin * 0.7f,
            sweepAngle = sweep,
            useCenter = false,
            topLeft = Offset(c.x - r * mul, c.y - r * mul),
            size = Size(r * mul * 2, r * mul * 2),
            style = Stroke(width = width),
            alpha = (0.92f - i * 0.22f) * reveal,
        )
    }
    for (i in 0 until 24) {
        val a = Math.toRadians((spin * (if (i % 2 == 0) 1.2f else 0.6f) + i * 15f).toDouble())
        val rr = r * (1.15f + (i % 5) * 0.19f) * pulse
        val dot = (1.6f + (i % 4) * 0.9f).dp.toPx() * reveal
        drawCircle(
            color = if (i % 3 == 0) accent else if (i % 3 == 1) SplashCyan else SplashViolet,
            radius = dot,
            center = Offset(c.x + (cos(a) * rr).toFloat(), c.y + (sin(a) * rr).toFloat()),
            alpha = (0.45f + (i % 4) * 0.12f) * reveal,
        )
    }
    val sa = Math.toRadians(spin.toDouble())
    drawLine(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, accent.copy(alpha = 0.9f * reveal)),
            start = c, end = Offset(c.x + (cos(sa) * r * 2.3f).toFloat(), c.y + (sin(sa) * r * 2.3f).toFloat()),
        ),
        start = c,
        end = Offset(c.x + (cos(sa) * r * 2.3f).toFloat(), c.y + (sin(sa) * r * 2.3f).toFloat()),
        strokeWidth = 2.dp.toPx(),
        alpha = 0.7f * reveal,
    )
}

private fun DrawScope.drawStarway(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    for (i in 0 until 48) {
        val a = Math.toRadians((spin * 0.35f + i * 7.5f).toDouble())
        val inner = r * (0.55f + (i % 6) * 0.12f)
        val len = r * (0.35f + (i % 9) * 0.16f) * pulse
        val start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat())
        val end = Offset(c.x + (cos(a) * (inner + len)).toFloat(), c.y + (sin(a) * (inner + len)).toFloat())
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, if (i % 3 == 0) accent else SplashCyan),
                start = start, end = end,
            ),
            start = start, end = end,
            strokeWidth = (1f + (i % 3)).dp.toPx(),
            alpha = (0.25f + (i % 5) * 0.13f) * reveal,
        )
        val travel = (cycle + i * 0.041f) % 1f
        val pr = inner + len * travel
        drawCircle(
            color = if (i % 4 == 0) SplashPink else SplashCyan,
            radius = 2.4f.dp.toPx() * reveal,
            center = Offset(c.x + (cos(a) * pr).toFloat(), c.y + (sin(a) * pr).toFloat()),
            alpha = (1f - travel) * 0.85f * reveal,
        )
    }
    drawCircle(
        brush = Brush.sweepGradient(listOf(accent, SplashCyan, SplashViolet, accent), center = c),
        radius = r * 0.62f * pulse,
        center = c,
        style = Stroke(width = 5.dp.toPx()),
        alpha = 0.9f * reveal,
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(accent.copy(alpha = 0.7f * reveal), Color.Transparent), center = c, radius = r * 0.7f),
        center = c, radius = r * 0.7f,
    )
}

private fun DrawScope.drawPulse(
    c: Offset, r: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    for (i in 0 until 3) {
        val t = (cycle + i / 3f) % 1f
        val rr = r * (0.45f + t * 2.1f)
        drawCircle(
            color = if (i % 2 == 0) SplashCyan else accent,
            radius = rr,
            center = c,
            style = Stroke(width = (3.5f - t * 2f).dp.toPx()),
            alpha = (1f - t) * 0.55f * reveal,
        )
    }
    drawCircle(
        brush = Brush.sweepGradient(listOf(accent, SplashCyan, SplashViolet, accent), center = c),
        radius = r * 0.72f * pulse,
        center = c,
        style = Stroke(width = 6.dp.toPx()),
        alpha = 0.95f * reveal,
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * reveal), Color.Transparent), center = c, radius = r * 0.5f),
        center = c, radius = r * 0.5f,
    )
    for (i in 0 until 12) {
        val a = Math.toRadians((i * 30f + cycle * 30f).toDouble())
        val inner = r * 1.05f
        val outer = r * (1.18f + (i % 3) * 0.06f)
        drawLine(
            color = accent,
            start = Offset(c.x + (cos(a) * inner).toFloat(), c.y + (sin(a) * inner).toFloat()),
            end = Offset(c.x + (cos(a) * outer).toFloat(), c.y + (sin(a) * outer).toFloat()),
            strokeWidth = 2.dp.toPx(),
            alpha = 0.7f * reveal,
        )
    }
}

/** 螺旋星云：对数螺旋臂 + 流动光点 + 发光核。 */
private fun DrawScope.drawVortex(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    val arms = 4
    val dots = 26
    for (arm in 0 until arms) {
        val base = Math.toRadians((spin * 0.6f + arm * (360f / arms)).toDouble())
        for (i in 0 until dots) {
            val t = (i.toFloat() / dots + cycle * 0.12f) % 1f
            val ang = base + t * 4.2f
            val rad = r * (0.16f + t * 2.35f) * pulse
            val x = c.x + (cos(ang) * rad).toFloat()
            val y = c.y + (sin(ang) * rad).toFloat()
            val col = when (arm) {
                0 -> accent
                1 -> SplashCyan
                2 -> SplashViolet
                else -> SplashMint
            }
            drawCircle(
                color = col,
                radius = (1.2f + t * 3.4f).dp.toPx() * reveal,
                center = Offset(x, y),
                alpha = (0.30f + (1f - t) * 0.55f) * reveal,
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.95f * reveal), accent.copy(alpha = 0.45f * reveal), Color.Transparent),
            center = c, radius = r * 0.62f * pulse,
        ),
        center = c, radius = r * 0.62f * pulse,
    )
    drawCircle(
        brush = Brush.sweepGradient(listOf(accent, SplashCyan, SplashViolet, accent), center = c),
        radius = r * 0.42f * pulse,
        center = c,
        style = Stroke(width = 4.dp.toPx()),
        alpha = 0.9f * reveal,
    )
}

/** 霓虹波浪网格：透视网格 + 起伏波 + 交点光点。 */
private fun DrawScope.drawGrid(
    c: Offset, r: Float, spin: Float, cycle: Float, reveal: Float, accent: Color
) {
    val s = size
    val rows = 9
    val cols = 11
    val top = c.y - r * 1.9f
    val height = r * 3.8f
    val halfW = r * 2.3f
    val wave = cycle * 6.2831853f
    fun point(row: Int, col: Int): Offset {
        val vt = row.toFloat() / (rows - 1)
        val ht = col.toFloat() / (cols - 1)
        val perspective = 0.32f + vt * 0.68f
        val y = top + height * vt + sin(wave + ht * 5f + vt * 2f) * r * 0.10f * vt
        val x = c.x + (ht * 2f - 1f) * halfW * perspective
        return Offset(x, y)
    }
    for (row in 0 until rows) {
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, if (row % 2 == 0) SplashCyan else accent, Color.Transparent),
                start = Offset(c.x - halfW, top),
                end = Offset(c.x + halfW, top),
            ),
            start = point(row, 0), end = point(row, cols - 1),
            strokeWidth = 1.4f.dp.toPx(),
            alpha = (0.25f + row * 0.055f) * reveal,
        )
    }
    for (col in 0 until cols) {
        drawLine(
            color = if (col == cols / 2) accent else SplashViolet,
            start = point(0, col), end = point(rows - 1, col),
            strokeWidth = 1.2f.dp.toPx(),
            alpha = 0.38f * reveal,
        )
    }
    for (row in 0 until rows) {
        for (col in 0 until cols) {
            if ((row + col) % 3 != 0) continue
            val p = point(row, col)
            drawCircle(
                color = if ((row * cols + col) % 4 == 0) SplashPink else SplashCyan,
                radius = (1.4f + row * 0.18f).dp.toPx() * reveal,
                center = p,
                alpha = 0.75f * reveal,
            )
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.7f * reveal), Color.Transparent),
            center = c, radius = r * 1.1f,
        ),
        center = c, radius = r * 1.1f,
    )
    drawCircle(
        brush = Brush.sweepGradient(listOf(SplashMint, SplashCyan, SplashViolet, SplashMint), center = c),
        radius = r * 0.46f * (1f + sin(wave) * 0.06f),
        center = c,
        style = Stroke(width = 4.dp.toPx()),
        alpha = 0.85f * reveal,
    )
}

/** 轨道星环：三层椭圆轨道 + 环绕星体 + 拖尾。 */
private fun DrawScope.drawOrbit(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    val orbits = listOf(
        Triple(1.05f, 0.42f, 0f),
        Triple(1.62f, 0.62f, 42f),
        Triple(2.20f, 0.80f, -36f),
    )
    orbits.forEachIndexed { i, (rxMul, ryMul, tilt) ->
        val a = Math.toRadians(tilt.toDouble())
        val ca = cos(a).toFloat()
        val sa = sin(a).toFloat()
        val rx = r * rxMul
        val ry = r * rxMul * ryMul
        val points = 72
        val step = 6.2831853f / points
        for (k in 0 until points) {
            val t0 = k * step
            val t1 = (k + 1) * step
            fun at(t: Float): Offset {
                val px = (cos(t) * rx).toFloat()
                val py = (sin(t) * ry).toFloat()
                return Offset(c.x + px * ca - py * sa, c.y + px * sa + py * ca)
            }
            drawLine(
                color = when (i) {
                    0 -> accent
                    1 -> SplashCyan
                    else -> SplashViolet
                },
                start = at(t0), end = at(t1),
                strokeWidth = (2.6f - i * 0.5f).dp.toPx(),
                alpha = (0.55f - i * 0.10f) * reveal,
            )
        }
        val t = (spin * (if (i % 2 == 0) 1f else 0.65f) * 0.0174533f + cycle * 1.2f + i * 1.9f)
        val px = (cos(t) * rx).toFloat()
        val py = (sin(t) * ry).toFloat()
        val planet = Offset(c.x + px * ca - py * sa, c.y + px * sa + py * ca)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.95f * reveal), accent.copy(alpha = 0.35f * reveal), Color.Transparent),
                center = planet, radius = (8f + i).dp.toPx(),
            ),
            center = planet, radius = (8f + i).dp.toPx(),
        )
        drawCircle(color = Color.White, radius = (3f + i * 0.5f).dp.toPx() * reveal, center = planet, alpha = 0.9f * reveal)
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(SplashMint.copy(alpha = 0.9f * reveal), Color.Transparent),
            center = c, radius = r * 0.66f * pulse,
        ),
        center = c, radius = r * 0.66f * pulse,
    )
    drawCircle(
        brush = Brush.sweepGradient(listOf(accent, SplashCyan, SplashViolet, accent), center = c),
        radius = r * 0.52f * pulse,
        center = c,
        style = Stroke(width = 5.dp.toPx()),
        alpha = 0.92f * reveal,
    )
}

private fun DrawScope.drawProgressBar(progress: Float, reveal: Float, accent: Color, dark: Boolean) {
    val w = size.width * 0.32f
    val h = 3.dp.toPx()
    val left = (size.width - w) / 2
    val top = size.height - 42.dp.toPx()
    drawRoundRect(
        color = (if (dark) Color.White else Color.Black).copy(alpha = 0.12f * reveal),
        topLeft = Offset(left, top),
        size = Size(w, h),
        cornerRadius = CornerRadius(h),
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(accent, SplashCyan, SplashViolet)),
        topLeft = Offset(left, top),
        size = Size(w * progress, h),
        cornerRadius = CornerRadius(h),
        alpha = 0.95f * reveal,
    )
}


/** 飞入文字：晚于蝴蝶约 0.8 秒出现，从右侧带缩放与透明度飞入。 */
@Composable
private fun SplashFlyInText(replayToken: Int, accent: Color, dark: Boolean) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(replayToken) {
        shown = false
        delay(820)
        shown = true
    }
    val t by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(760, easing = FastOutSlowInEasing),
        label = "fly-in-text",
    )
    val fg = if (dark) Color.White else Color(0xFF10202C)
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .offset(y = 132.dp)
                .graphicsLayer {
                    alpha = t
                    translationX = (1f - t) * 460f
                    scaleX = 0.82f + 0.18f * t
                    scaleY = scaleX
                }
        ) {
            BasicText(
                text = "KSUYU 重新定义自己",
                style = TextStyle(
                    brush = Brush.linearGradient(listOf(accent, SplashCyan, SplashViolet, SplashPink)),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp,
                )
            )
            Spacer(Modifier.height(7.dp))
            BasicText(
                text = "FLY TO FREEDOM",
                style = TextStyle(
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 3.sp,
                    color = fg.copy(alpha = 0.6f),
                )
            )
        }
    }
}

/** 伪 3D 蝴蝶：拍翅透视 + 贝塞尔飞行轨迹 + 星尘尾迹 + 光晕。 */
private fun DrawScope.drawButterfly(
    c: Offset, r: Float, t: Float, spin: Float, reveal: Float, accent: Color, dark: Boolean
) {
    val s = size
    val u = t.coerceIn(0f, 1f)
    val p0 = Offset(s.width * 0.18f, s.height * 0.78f)
    val p1 = Offset(s.width * 0.50f, s.height * 0.30f)
    val p2 = Offset(s.width * 0.82f, s.height * 0.26f)
    fun bezier(q: Float): Offset {
        val v = q.coerceIn(0f, 1f)
        val a = (1f - v) * (1f - v)
        val b = 2f * (1f - v) * v
        val d = v * v
        return Offset(
            a * p0.x + b * p1.x + d * p2.x,
            a * p0.y + b * p1.y + d * p2.y + sin(v * 9f) * r * 0.10f
        )
    }
    for (i in 0 until 26) {
        val q = u - i * 0.026f
        if (q <= 0f) continue
        val p = bezier(q)
        drawCircle(
            color = when (i % 3) { 0 -> accent; 1 -> SplashCyan; else -> SplashPink },
            radius = (1.1f + (i % 4) * 0.55f).dp.toPx(),
            center = p,
            alpha = (1f - i / 26f) * 0.55f * reveal,
        )
    }
    val pos = bezier(u)
    val persp = 0.52f + u * 0.66f
    val flap = 0.16f + 0.84f * kotlin.math.abs(cos(Math.toRadians(spin.toDouble() * 3.0))).toFloat()
    val tilt = -16f + u * 26f + sin(u * 8f) * 5f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.28f * reveal), Color.Transparent),
            center = pos, radius = r * 2.1f * persp,
        ),
        center = pos, radius = r * 2.1f * persp,
    )
    if (flap < 0.92f) {
        drawRoundRect(
            color = Color(0xFF2A3550).copy(alpha = (1f - flap) * 0.42f * reveal),
            topLeft = Offset(pos.x - r * 0.07f * persp, pos.y - r * 0.9f * persp),
            size = Size(r * 0.14f * persp, r * 1.85f * persp),
            cornerRadius = CornerRadius(r * 0.07f * persp),
        )
    }
    withTransform({
        translate(pos.x, pos.y)
        rotate(tilt)
        scale(persp * flap, persp)
    }) {
        drawButterflyBody(r, accent, reveal)
    }
}

private fun DrawScope.drawButterflyBody(r: Float, accent: Color, reveal: Float) {
    val leftWing = Brush.linearGradient(
        listOf(SplashPink.copy(alpha = 0.95f), SplashViolet, SplashCyan),
        start = Offset(-r, -r), end = Offset(0f, r),
    )
    val rightWing = Brush.linearGradient(
        listOf(SplashCyan, accent, SplashMint),
        start = Offset(0f, -r), end = Offset(r, r),
    )
    listOf(
        Triple(-1f, true, leftWing),
        Triple(-1f, false, leftWing),
        Triple(1f, true, rightWing),
        Triple(1f, false, rightWing),
    ).forEach { (sign, front, brush) ->
        val p = butterflyWing(sign, front, r)
        drawPath(p, brush, alpha = 0.92f * reveal)
        drawPath(p, Color.White.copy(alpha = 0.55f * reveal), style = Stroke(width = 1.3f.dp.toPx()))
    }
    listOf(
        Offset(-r * 0.68f, -r * 0.48f), Offset(r * 0.68f, -r * 0.48f),
        Offset(-r * 0.34f, r * 0.62f), Offset(r * 0.34f, r * 0.62f),
    ).forEachIndexed { i, p ->
        drawCircle(Color.White.copy(alpha = 0.7f * reveal), radius = (2f + i % 2).dp.toPx(), center = p)
    }
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF22303A), accent)),
        topLeft = Offset(-r * 0.055f, -r * 0.32f),
        size = Size(r * 0.11f, r * 0.78f),
        cornerRadius = CornerRadius(r * 0.055f),
        alpha = reveal,
    )
    drawCircle(Color(0xFF22303A), radius = r * 0.10f, center = Offset(0f, -r * 0.36f), alpha = reveal)
    val ant = Path().apply {
        moveTo(-r * 0.02f, -r * 0.44f)
        quadraticBezierTo(-r * 0.20f, -r * 0.78f, -r * 0.36f, -r * 0.80f)
        moveTo(r * 0.02f, -r * 0.44f)
        quadraticBezierTo(r * 0.20f, -r * 0.78f, r * 0.36f, -r * 0.80f)
    }
    drawPath(ant, Color.White.copy(alpha = 0.85f * reveal), style = Stroke(width = 1.4f.dp.toPx()))
    drawCircle(accent, radius = r * 0.045f, center = Offset(-r * 0.36f, -r * 0.80f), alpha = reveal)
    drawCircle(accent, radius = r * 0.045f, center = Offset(r * 0.36f, -r * 0.80f), alpha = reveal)
}

private fun butterflyWing(sign: Float, front: Boolean, r: Float): Path = Path().apply {
    if (front) {
        moveTo(0f, -r * 0.08f)
        cubicTo(sign * r * 0.26f, -r * 1.02f, sign * r * 1.02f, -r * 0.96f, sign * r * 1.00f, -r * 0.26f)
        cubicTo(sign * r * 0.97f, r * 0.10f, sign * r * 0.44f, r * 0.18f, 0f, r * 0.10f)
    } else {
        moveTo(0f, r * 0.04f)
        cubicTo(sign * r * 0.52f, r * 0.28f, sign * r * 0.80f, r * 0.94f, sign * r * 0.30f, r * 1.02f)
        cubicTo(sign * r * 0.08f, r * 1.02f, sign * r * 0.04f, r * 0.54f, 0f, r * 0.26f)
    }
    close()
}
