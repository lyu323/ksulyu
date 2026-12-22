package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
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
    fun request() { replay.intValue++ }
}

/** 纯图形启动动画：6 套样式，无任何品牌文字，带粒子、扫光与进度条。 */
@Composable
fun AuroraSplashOverlay() {
    var visible by remember { mutableStateOf(true) }
    val replayToken = AuroraSplashController.replay.intValue
    val style = AuroraBackgroundPrefs.splashStyle
    LaunchedEffect(replayToken) {
        visible = true
        delay(1650)
        visible = false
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
                    else -> drawRings(c, r, spin, cycle, pulse, reveal, accent)
                }
                drawProgressBar(progress, reveal, accent, dark)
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
            brush = Brush.horizontalGradient(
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
