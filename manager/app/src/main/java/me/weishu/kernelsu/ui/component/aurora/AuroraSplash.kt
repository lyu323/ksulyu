package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.State
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberUpdatedState
import android.os.SystemClock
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
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.Shadow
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

/** 启动动画：12 套样式，纯图形 + 蝴蝶/绝望专属逐字标语，带粒子、扫光与进度条。
 *  v66：退出由首帧就绪 + AuroraBootArch 阶段契约驱动，取代固定 2500~3000ms 白等。 */
@Composable
fun AuroraSplashOverlay(ready: Boolean = false) {
    var visible by remember { mutableStateOf(true) }
    val latestReady by rememberUpdatedState(ready)
    val replayToken = AuroraSplashController.replay.intValue
    val oneShot = AuroraSplashController.oneShotStyle.intValue
    val style = if (oneShot >= 0) oneShot else AuroraBackgroundPrefs.splashStyle
    LaunchedEffect(replayToken) {
        visible = true
        val start = SystemClock.elapsedRealtime()
        // 不阻塞首帧：按契约轮询阶段，首页内容照常组合；样式目标时长保证一次完整动画
        while (visible) {
            val elapsed = SystemClock.elapsedRealtime() - start
            if (AuroraBootArch.shouldDismiss(latestReady, elapsed, style)) {
                visible = false
                AuroraSplashController.clearOnce()
                break
            }
            delay(32L)
        }
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(AuroraBootArch.fadeMs().toInt()))
            + scaleOut(animationSpec = tween(AuroraBootArch.fadeMs().toInt() + 120), targetScale = 1.08f),
    ) {
        val dark = isInDarkTheme()
        val transition = rememberInfiniteTransition(label = "aurora-splash")
        val spin = transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
            label = "spin",
        )
        val cycle = transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
            label = "cycle",
        )
        val pulse = transition.animateFloat(
            initialValue = 0.82f, targetValue = 1.14f,
            animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
            label = "pulse",
        )
        val reveal = animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(720, easing = FastOutSlowInEasing),
            label = "reveal",
        )
        // 必须随 replayToken 重新从 0 飞到 1：否则 animateFloatAsState 首次组合
        // 直接取目标值 1f，蝴蝶永远停在终点、不会飞。
        val flight = remember { Animatable(0f) }
        LaunchedEffect(replayToken) {
            flight.snapTo(0f)
            flight.animateTo(1f, tween(if (AuroraBackgroundPrefs.perfMode) 1000 else 2300, easing = FastOutSlowInEasing))
        }
        val accent = AuroraBackgroundPrefs.accentColor()
        // 绝望深渊用暗红作为主色，与其余 10 套的薄荷/强调色区分
        val stageAccent = if (style == AuroraBackgroundPrefs.SPLASH_DESPAIR) Color(0xFFE4506B)
            else if (style == AuroraBackgroundPrefs.SPLASH_NOVA) Color(0xFFFFD9A0) else accent
        Box(modifier = Modifier.fillMaxSize()) {
            Canvas(modifier = Modifier.matchParentSize()) {
                // 在 draw 阶段读取动画 State：只触发重绘，不重组启动页整棵组合树
                val s = spin.value
                val cy = cycle.value
                val pu = pulse.value
                val rv = reveal.value
                val pg = flight.value
                when (style) {
                    AuroraBackgroundPrefs.SPLASH_BUTTERFLY -> drawButterflyBackdrop(dark, accent, cy, s, rv, pg)
                    AuroraBackgroundPrefs.SPLASH_DESPAIR -> drawDespairBackdrop(cy, s, rv, pg)
                    else -> drawSplashBackdrop(dark, accent, cy)
                }
                val c = Offset(size.width / 2, size.height / 2)
                val r = size.minDimension * 0.175f
                when (style) {
                    AuroraBackgroundPrefs.SPLASH_STARWAY -> drawStarway(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_PULSE -> drawPulse(c, r, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_VORTEX -> drawVortex(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_GRID -> drawGrid(c, r, s, cy, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_ORBIT -> drawOrbit(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_BUTTERFLY -> drawButterfly(c, r, pg, s, rv, accent, dark)
                    AuroraBackgroundPrefs.SPLASH_PRISM -> drawPrism(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_TIDE -> drawTide(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_BLOOM -> drawBloom(c, r, s, cy, pu, rv, accent)
                    AuroraBackgroundPrefs.SPLASH_DESPAIR -> drawDespair(c, r, s, cy, pu, rv, stageAccent, pg)
                    AuroraBackgroundPrefs.SPLASH_NOVA -> drawNova(c, r, s, cy, pu, rv, stageAccent)
                    else -> drawRings(c, r, s, cy, pu, rv, accent)
                }
                if (style == AuroraBackgroundPrefs.SPLASH_DESPAIR) {
                    drawDespairProgressBar(pg, rv)
                } else {
                    drawProgressBar(pg, rv, stageAccent, dark)
                }
                // 12 套样式共用的电影感精修：光晕 + 色散弧 + 暗角 + 颗粒 + 扫光
                if (!AuroraBackgroundPrefs.perfMode) {
                    drawSplashPolish(s, cy, rv, stageAccent)
                }
            }
            if (style == AuroraBackgroundPrefs.SPLASH_BUTTERFLY) {
                SplashFlyInText(replayToken, accent, dark)
            }
            if (style == AuroraBackgroundPrefs.SPLASH_DESPAIR) {
                DespairSplashText(replayToken, stageAccent)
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




/** 飞入文字：逐字带延迟飞入 + 发光渐变 + 副标题细线，晚于蝴蝶约 0.76 秒。 */
@Composable
private fun SplashFlyInText(replayToken: Int, accent: Color, dark: Boolean) {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(replayToken) {
        shown = false
        delay(620)
        shown = true
    }
    val fg = if (dark) Color.White else Color(0xFF10202C)
    val chars = "KSUYU 重新定义自己".toCharArray()
    val glow = Brush.linearGradient(listOf(accent, SplashCyan, SplashViolet, SplashPink, SplashCyan))
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = 138.dp),
        ) {
            Row {
                chars.forEachIndexed { idx, ch ->
                    // 新架构：不再用 `by` 在组合阶段解包，避免每个字符每帧重组
                    val t = animateFloatAsState(
                        targetValue = if (shown) 1f else 0f,
                        animationSpec = tween(460, delayMillis = 38 * idx, easing = FastOutSlowInEasing),
                        label = "fly-char-$idx",
                    )
                    BasicText(
                        text = ch.toString(),
                        modifier = Modifier.graphicsLayer {
                            alpha = t.value
                            translationX = (1f - t.value) * 220f
                            translationY = (1f - t.value) * 26f
                            scaleX = 0.72f + 0.28f * t.value
                            scaleY = scaleX
                        },
                        style = TextStyle(
                            brush = glow,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            shadow = Shadow(
                                color = accent.copy(alpha = 0.55f),
                                offset = Offset.Zero,
                                blurRadius = 18f,
                            ),
                        ),
                    )
                }
            }
            Spacer(Modifier.height(9.dp))
            val sub = animateFloatAsState(
                targetValue = if (shown) 1f else 0f,
                animationSpec = tween(650, delayMillis = 1150, easing = FastOutSlowInEasing),
                label = "fly-sub",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = sub.value },
            ) {
                Box(
                    Modifier
                        .width(34.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, accent)))
                )
                Spacer(Modifier.width(10.dp))
                BasicText(
                    text = "FLY TO FREEDOM",
                    style = TextStyle(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 3.sp,
                        color = fg.copy(alpha = 0.62f),
                    ),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .width(34.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(accent, Color.Transparent)))
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .width(96.dp)
                    .height(2.dp)
                    .graphicsLayer { alpha = sub.value * 0.9f }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, accent, SplashPink, Color.Transparent)
                        )
                    )
            )
        }
    }
}

/** 蝴蝶专属背景：极光带 + 漂浮光尘 + 起点光茧 + 终点自由光门。 */
private fun DrawScope.drawButterflyBackdrop(
    dark: Boolean, accent: Color, cycle: Float, spin: Float, reveal: Float, flight: Float
) {
    val s = size
    // 破茧：起飞后光茧快速消散，视觉上"从束缚到自由"
    val cocoonFade = (1f - (flight / 0.26f)).coerceIn(0f, 1f)
    drawRect(
        Brush.verticalGradient(
            if (dark) listOf(Color(0xFF06121C), Color(0xFF0B2030), Color(0xFF130E26))
            else listOf(Color(0xFFF3F8FC), Color(0xFFE9F3FA), Color(0xFFF6EEFA))
        )
    )
    val wave = cycle * 6.2831853f
    // 两条缓慢起伏的极光带
    for (i in 0 until 2) {
        val baseY = s.height * (0.22f + i * 0.34f)
        val path = Path().apply {
            moveTo(-s.width * 0.1f, baseY)
            quadraticBezierTo(
                s.width * 0.35f, baseY - s.height * (0.16f + sin(wave + i) * 0.04f),
                s.width * 0.62f, baseY + s.height * 0.05f,
            )
            quadraticBezierTo(
                s.width * 0.88f, baseY + s.height * 0.14f,
                s.width * 1.1f, baseY - s.height * 0.04f,
            )
            lineTo(s.width * 1.1f, baseY + s.height * 0.20f)
            quadraticBezierTo(
                s.width * 0.55f, baseY + s.height * 0.30f,
                -s.width * 0.1f, baseY + s.height * 0.16f,
            )
            close()
        }
        drawPath(
            path,
            Brush.linearGradient(
                if (i == 0) listOf(SplashCyan.copy(alpha = 0.26f * reveal), SplashViolet.copy(alpha = 0.10f * reveal), Color.Transparent)
                else listOf(SplashPink.copy(alpha = 0.18f * reveal), accent.copy(alpha = 0.12f * reveal), Color.Transparent),
                start = Offset(0f, baseY), end = Offset(s.width, baseY + s.height * 0.2f),
            )
        )
    }
    // 漂浮光尘
    for (i in 0 until 46) {
        val x = s.width * ((i * 0.137f + cycle * (0.03f + (i % 4) * 0.012f)) % 1f)
        val y = s.height * ((i * 0.211f + sin(wave + i * 0.7f) * 0.02f) % 1f)
        val rr = (0.8f + (i % 4) * 0.6f).dp.toPx() * reveal
        drawCircle(
            color = when (i % 4) { 0 -> SplashCyan; 1 -> accent; 2 -> SplashPink; else -> Color.White },
            radius = rr, center = Offset(x, y),
            alpha = (0.20f + (i % 5) * 0.09f) * reveal,
        )
    }
    // 起点光茧（左下）
    val cocoon = Offset(s.width * 0.16f, s.height * 0.80f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.30f * reveal * cocoonFade), Color.Transparent),
            center = cocoon, radius = s.width * 0.28f,
        ),
        center = cocoon, radius = s.width * 0.28f,
    )
    for (i in 0 until 3) {
        drawCircle(
            color = SplashCyan,
            radius = s.width * (0.05f + i * 0.045f),
            center = cocoon,
            style = Stroke(width = (1.6f - i * 0.35f).dp.toPx()),
            alpha = (0.34f - i * 0.08f) * reveal * cocoonFade,
        )
    }
    // 破茧碎片：起飞瞬间向外散开的鳞光
    if (flight < 0.30f) {
        val burst = (flight / 0.30f).coerceIn(0f, 1f)
        for (i in 0 until 18) {
            val a = Math.toRadians((i * 20.0 + spin * 0.12)).toFloat()
            val d = s.width * (0.04f + burst * 0.22f)
            drawCircle(
                color = when (i % 3) { 0 -> SplashCyan; 1 -> SplashPink; else -> Color.White },
                radius = (1.2f + (i % 3)).dp.toPx(),
                center = Offset(cocoon.x + kotlin.math.cos(a) * d, cocoon.y + kotlin.math.sin(a) * d),
                alpha = (1f - burst) * 0.6f * reveal,
            )
        }
    }
    // 终点自由光门（右上）
    val gate = Offset(s.width * 0.84f, s.height * 0.20f)
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, SplashMint.copy(alpha = 0.24f * reveal), Color.Transparent)
        ),
        topLeft = Offset(gate.x - s.width * 0.035f, 0f),
        size = Size(s.width * 0.07f, s.height * 0.62f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.42f * reveal), SplashMint.copy(alpha = 0.16f * reveal), Color.Transparent),
            center = gate, radius = s.width * 0.22f,
        ),
        center = gate, radius = s.width * 0.22f,
    )
    drawCircle(
        brush = Brush.sweepGradient(listOf(SplashMint, SplashCyan, accent, SplashMint), center = gate),
        radius = s.width * 0.13f * (1f + sin(spin * 0.0174533f) * 0.04f),
        center = gate,
        style = Stroke(width = 2.4f.dp.toPx()),
        alpha = 0.55f * reveal,
    )
    // 抵达光门：放射星芒
    if (flight > 0.76f) {
        val burst = ((flight - 0.76f) / 0.24f).coerceIn(0f, 1f)
        for (i in 0 until 16) {
            val a = Math.toRadians((i * 22.5 + spin * 0.06)).toFloat()
            val r0 = s.width * 0.06f
            val r1 = s.width * (0.10f + burst * 0.16f)
            drawLine(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.85f * burst * reveal), Color.Transparent),
                    center = gate, radius = r1,
                ),
                start = Offset(gate.x + kotlin.math.cos(a) * r0, gate.y + kotlin.math.sin(a) * r0),
                end = Offset(gate.x + kotlin.math.cos(a) * r1, gate.y + kotlin.math.sin(a) * r1),
                strokeWidth = (2.2f - burst).dp.toPx(),
            )
        }
    }
    // 地平线微光
    drawLine(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, accent.copy(alpha = 0.35f * reveal), Color.Transparent)
        ),
        start = Offset(0f, s.height * 0.88f), end = Offset(s.width, s.height * 0.88f),
        strokeWidth = 1.dp.toPx(),
    )
}

/** 3D 蝴蝶：三次贝塞尔飞行 + 星尘鳞粉尾迹 + 拍翅透视 + 渐变四翼与翅脉。 */
private fun DrawScope.drawButterfly(
    c: Offset, r: Float, t: Float, spin: Float, reveal: Float, accent: Color, dark: Boolean
) {
    val s = size
    val br = r * 1.30f   // 蝴蝶比其它启动动画的基准半径更大，保证看得清
    val u = t.coerceIn(0f, 1f)
    val p0 = Offset(s.width * 0.16f, s.height * 0.80f)
    val p1 = Offset(s.width * 0.32f, s.height * 0.26f)
    val p2 = Offset(s.width * 0.64f, s.height * 0.58f)
    val p3 = Offset(s.width * 0.79f, s.height * 0.28f)
    fun bezier(q: Float): Offset {
        val v = q.coerceIn(0f, 1f)
        val a = (1f - v) * (1f - v) * (1f - v)
        val b = 3f * (1f - v) * (1f - v) * v
        val d = 3f * (1f - v) * v * v
        val e = v * v * v
        return Offset(
            a * p0.x + b * p1.x + d * p2.x + e * p3.x,
            a * p0.y + b * p1.y + d * p2.y + e * p3.y + sin(v * 11f) * br * 0.12f,
        )
    }
    // 星尘尾迹
    for (i in 0 until 34) {
        val q = u - i * 0.021f
        if (q <= 0f) continue
        val p = bezier(q)
        val drift = sin(i * 1.9f + spin * 0.02f) * br * 0.10f * (i / 34f)
        drawCircle(
            color = when (i % 4) { 0 -> accent; 1 -> SplashCyan; 2 -> SplashPink; else -> Color.White },
            radius = (0.9f + (i % 4) * 0.5f).dp.toPx(),
            center = Offset(p.x + drift, p.y + cos(i * 1.3f) * br * 0.06f * (i / 34f)),
            alpha = (1f - i / 34f) * 0.62f * reveal,
        )
    }
    val pos = bezier(u)
    val persp = 0.48f + u * 0.78f
    val flap = (0.44f + 0.56f * kotlin.math.abs(cos(Math.toRadians(spin.toDouble() * 5.2)))).toFloat()
    val tilt = -18f + u * 30f + sin(u * 9f) * 6f
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.30f * reveal), SplashCyan.copy(alpha = 0.10f * reveal), Color.Transparent),
            center = pos, radius = br * 2.4f * persp,
        ),
        center = pos, radius = br * 2.4f * persp,
    )
    // 侧视细影：拍翅接近合拢时可见
    if (flap < 0.88f) {
        drawRoundRect(
            color = Color(0xFF2A3550).copy(alpha = (1f - flap) * 0.40f * reveal),
            topLeft = Offset(pos.x - br * 0.06f * persp, pos.y - br * 0.92f * persp),
            size = Size(br * 0.12f * persp, br * 1.9f * persp),
            cornerRadius = CornerRadius(br * 0.06f * persp),
        )
    }
    // 蝶影：下方柔和椭圆，增强"贴着光飞行"的 3D 立体感
    drawOval(
        color = Color(0xFF1B2A44).copy(alpha = 0.18f * reveal),
        topLeft = Offset(pos.x - br * 0.62f * persp, pos.y + br * 1.02f * persp),
        size = Size(br * 1.24f * persp, br * 0.26f * persp),
    )
    // 相伴的小蝴蝶：略滞后、略偏下，不同拍翅相位
    if (u > 0.16f) {
        val mate = bezier((u - 0.13f).coerceIn(0f, 1f))
        val mateFlap = (0.50f + 0.50f * kotlin.math.abs(cos(Math.toRadians(spin.toDouble() * 5.2) + 1.8))).toFloat()
        val mateP = 0.40f + (u - 0.16f) * 0.42f
        withTransform({
            translate(mate.x - br * 0.46f, mate.y + br * 0.78f)
            rotate(-8f + u * 18f, pivot = Offset.Zero)
            scale(mateP * mateFlap, mateP, pivot = Offset.Zero)
        }) {
            drawButterflyArt(br * 0.62f, accent, reveal * 0.88f, mateFlap)
        }
    }
    // rotate/scale 的默认 pivot 是 DrawScope.center（整块 Canvas 中心），
    // 在 translate(pos) 之后会把蝴蝶整体推到屏幕外 —— 这就是"蝴蝶不见了"的原因。
    // 显式把 pivot 设为局部原点（蝴蝶中心），缩放与倾斜才围绕蝴蝶自身。
    withTransform({
        translate(pos.x, pos.y)
        rotate(tilt, pivot = Offset.Zero)
        scale(persp * flap, persp, pivot = Offset.Zero)
    }) {
        drawButterflyArt(br, accent, reveal, flap)
    }
    // 鳞粉撒落
    for (i in 0 until 14) {
        val q = u - (i + 1) * 0.035f
        if (q <= 0f) continue
        val p = bezier(q)
        val fall = (u - q) * br * 3.2f
        drawCircle(
            color = if (i % 3 == 0) SplashPink else SplashCyan,
            radius = (0.7f + (i % 3) * 0.4f).dp.toPx(),
            center = Offset(p.x + sin(i * 2.4f) * br * 0.5f, p.y + fall),
            alpha = (1f - (u - q) * 2f).coerceIn(0f, 1f) * 0.5f * reveal,
        )
    }
}

private fun DrawScope.drawButterflyArt(r: Float, accent: Color, reveal: Float, flap: Float) {
    val upperL = Brush.linearGradient(
        listOf(SplashPink.copy(alpha = 0.96f), SplashViolet, SplashCyan.copy(alpha = 0.90f)),
        start = Offset(-r, -r), end = Offset(0f, r * 0.2f),
    )
    val upperR = Brush.linearGradient(
        listOf(SplashCyan.copy(alpha = 0.92f), accent, SplashMint),
        start = Offset(0f, -r), end = Offset(r, r * 0.2f),
    )
    val lowerL = Brush.linearGradient(
        listOf(SplashViolet.copy(alpha = 0.88f), SplashPink.copy(alpha = 0.80f), Color.White.copy(alpha = 0.42f)),
        start = Offset(-r * 0.8f, 0f), end = Offset(0f, r),
    )
    val lowerR = Brush.linearGradient(
        listOf(SplashMint.copy(alpha = 0.88f), SplashCyan.copy(alpha = 0.80f), Color.White.copy(alpha = 0.42f)),
        start = Offset(r * 0.8f, 0f), end = Offset(0f, r),
    )
    val wings = listOf(
        Triple(butterflyWing(-1f, true, r), upperL, 0.95f),
        Triple(butterflyWing(1f, true, r), upperR, 0.95f),
        Triple(butterflyWing(-1f, false, r), lowerL, 0.86f),
        Triple(butterflyWing(1f, false, r), lowerR, 0.86f),
    )
    wings.forEach { (path, brush, baseAlpha) ->
        val a = baseAlpha * (0.72f + flap * 0.28f) * reveal
        drawPath(path, Color.White.copy(alpha = 0.22f * reveal), style = Stroke(width = 6.dp.toPx()))
        drawPath(path, brush, alpha = a)
        drawPath(path, Color.White.copy(alpha = 0.68f * reveal), style = Stroke(width = 1.6f.dp.toPx()))
    }
    // 翅脉：从翅根向外发散
    for (sign in listOf(-1f, 1f)) {
        for (k in 0 until 5) {
            val ang = (-0.95f + k * 0.34f)
            val endX = sign * r * (0.62f + k * 0.08f)
            val endY = -r * (0.18f + ang * 0.72f)
            drawLine(
                Color.White.copy(alpha = 0.34f * reveal),
                start = Offset(0f, -r * 0.06f),
                end = Offset(endX, endY),
                strokeWidth = 1.dp.toPx(),
            )
        }
        for (k in 0 until 3) {
            drawLine(
                Color.White.copy(alpha = 0.26f * reveal),
                start = Offset(0f, r * 0.10f),
                end = Offset(sign * r * (0.30f + k * 0.18f), r * (0.62f + k * 0.10f)),
                strokeWidth = 1.dp.toPx(),
            )
        }
    }
    // 斑点与眼斑
    listOf(
        Offset(-r * 0.74f, -r * 0.62f), Offset(r * 0.74f, -r * 0.62f),
        Offset(-r * 0.40f, r * 0.72f), Offset(r * 0.40f, r * 0.72f),
    ).forEachIndexed { i, p ->
        drawCircle(Color.White.copy(alpha = 0.72f * reveal), radius = (2.4f + i % 2).dp.toPx(), center = p)
        drawCircle(accent.copy(alpha = 0.55f * reveal), radius = (4.2f + i % 2).dp.toPx(), center = p,
            style = Stroke(width = 0.9f.dp.toPx()))
    }
    // 翅缘光点
    for (i in 0 until 10) {
        val sign = if (i % 2 == 0) -1f else 1f
        val a = (i / 2) * 0.42f
        drawCircle(
            Color.White.copy(alpha = 0.6f * reveal),
            radius = 1.1f.dp.toPx(),
            center = Offset(sign * r * (0.45f + a * 0.5f), -r * (0.82f - a * 0.55f)),
        )
    }
    // 身体
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF1E2C38), accent.copy(alpha = 0.9f), Color(0xFF1E2C38))),
        topLeft = Offset(-r * 0.055f, -r * 0.34f),
        size = Size(r * 0.11f, r * 0.86f),
        cornerRadius = CornerRadius(r * 0.055f),
        alpha = reveal,
    )
    drawCircle(Color(0xFF1E2C38), radius = r * 0.11f, center = Offset(0f, -r * 0.38f), alpha = reveal)
    drawCircle(accent.copy(alpha = 0.9f * reveal), radius = r * 0.045f, center = Offset(-r * 0.04f, -r * 0.40f))
    drawCircle(accent.copy(alpha = 0.9f * reveal), radius = r * 0.045f, center = Offset(r * 0.04f, -r * 0.40f))
    val ant = Path().apply {
        moveTo(-r * 0.025f, -r * 0.47f)
        quadraticBezierTo(-r * 0.22f, -r * 0.84f, -r * 0.40f, -r * 0.86f)
        moveTo(r * 0.025f, -r * 0.47f)
        quadraticBezierTo(r * 0.22f, -r * 0.84f, r * 0.40f, -r * 0.86f)
    }
    drawPath(ant, Color.White.copy(alpha = 0.88f * reveal), style = Stroke(width = 1.5f.dp.toPx()))
    drawCircle(SplashPink, radius = r * 0.05f, center = Offset(-r * 0.40f, -r * 0.86f), alpha = reveal)
    drawCircle(SplashPink, radius = r * 0.05f, center = Offset(r * 0.40f, -r * 0.86f), alpha = reveal)
}

private fun butterflyWing(sign: Float, front: Boolean, r: Float): Path = Path().apply {
    if (front) {
        moveTo(0f, -r * 0.08f)
        cubicTo(sign * r * 0.24f, -r * 1.06f, sign * r * 1.04f, -r * 1.00f, sign * r * 1.02f, -r * 0.28f)
        cubicTo(sign * r * 1.00f, r * 0.10f, sign * r * 0.46f, r * 0.18f, 0f, r * 0.10f)
    } else {
        moveTo(0f, r * 0.04f)
        cubicTo(sign * r * 0.54f, r * 0.30f, sign * r * 0.82f, r * 0.98f, sign * r * 0.30f, r * 1.04f)
        cubicTo(sign * r * 0.08f, r * 1.04f, sign * r * 0.04f, r * 0.56f, 0f, r * 0.26f)
    }
    close()
}


/** 晶格棱光：三层旋转六棱晶 + 18 道折射彩线 + 中心脉冲光核。 */
private fun DrawScope.drawPrism(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    for (layer in 0 until 3) {
        val rr = r * (0.62f + layer * 0.34f)
        val rot = spin * 0.6f + layer * 24f
        val path = Path().apply {
            for (i in 0 until 6) {
                val a = Math.toRadians(rot.toDouble() + i * 60.0).toFloat()
                val x = c.x + cos(a) * rr
                val y = c.y + sin(a) * rr
                if (i == 0) moveTo(x, y) else lineTo(x, y)
            }
            close()
        }
        drawPath(
            path,
            Brush.linearGradient(
                listOf(SplashCyan.copy(alpha = 0.28f * reveal), SplashViolet.copy(alpha = 0.14f * reveal), Color.Transparent),
                start = Offset(c.x - rr, c.y - rr), end = Offset(c.x + rr, c.y + rr),
            ),
        )
        drawPath(path, Color.White.copy(alpha = (0.58f - layer * 0.13f) * reveal),
            style = Stroke(width = (2.4f - layer * 0.5f).dp.toPx()))
    }
    for (i in 0 until 18) {
        val a = Math.toRadians(spin.toDouble() * 1.4 + i * 20.0).toFloat()
        val r0 = r * 0.34f
        val r1 = r * (1.42f + sin(cycle * 6.2831853f + i.toFloat()) * 0.24f)
        drawLine(
            color = when (i % 3) { 0 -> SplashCyan; 1 -> accent; else -> SplashPink },
            start = Offset(c.x + cos(a) * r0, c.y + sin(a) * r0),
            end = Offset(c.x + cos(a) * r1, c.y + sin(a) * r1),
            strokeWidth = 1.6f.dp.toPx(),
            alpha = (0.22f + (i % 4) * 0.07f) * reveal,
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.85f * reveal), accent.copy(alpha = 0.35f * reveal), Color.Transparent),
            center = c, radius = r * 0.46f * pulse,
        ),
        center = c, radius = r * 0.46f * pulse,
    )
}

/** 流光潮汐：四条正弦波带 + 波峰光点 + 缓慢横向漂移。 */
private fun DrawScope.drawTide(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    val s = size
    val phase = cycle * 6.2831853f
    val colors = listOf(SplashCyan, accent, SplashViolet, SplashMint)
    for (k in 0 until 4) {
        val baseY = c.y + r * (k - 1.5f) * 0.62f
        val amp = r * (0.30f - k * 0.035f)
        val path = Path().apply {
            moveTo(0f, baseY)
            var x = 0f
            while (x <= s.width) {
                val y = baseY + sin(x / s.width * 7.2f + phase + k * 0.75f) * amp
                lineTo(x, y)
                x += s.width / 28f
            }
            lineTo(s.width, baseY + r * 0.55f)
            lineTo(0f, baseY + r * 0.55f)
            close()
        }
        drawPath(path, Brush.verticalGradient(
            listOf(colors[k].copy(alpha = (0.30f - k * 0.04f) * reveal), Color.Transparent),
            startY = baseY - amp, endY = baseY + r * 0.55f,
        ))
        drawPath(path, colors[k].copy(alpha = 0.55f * reveal), style = Stroke(width = 1.8f.dp.toPx()))
        for (i in 0 until 5) {
            val x = s.width * ((i * 0.21f + cycle * 0.16f + k * 0.07f) % 1f)
            val y = baseY + sin(x / s.width * 7.2f + phase + k * 0.75f) * amp
            drawCircle(colors[k].copy(alpha = 0.7f * reveal), radius = (2f + (i % 3).toFloat()).dp.toPx(), center = Offset(x, y))
        }
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.55f * reveal), Color.Transparent), center = c, radius = r * 0.5f * pulse,
        ),
        center = c, radius = r * 0.5f * pulse,
    )
}

/** 极光绽放：12 片渐变光瓣 + 双层旋转刻度 + 中心星核。 */
private fun DrawScope.drawBloom(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color
) {
    for (i in 0 until 12) {
        val a = Math.toRadians(spin.toDouble() * 0.8 + i * 30.0).toFloat()
        val len = r * (1.02f + sin(cycle * 6.2831853f + i * 0.5f) * 0.18f)
        val perp = a + 1.5707963f
        val w = r * 0.20f
        val tip = Offset(c.x + cos(a) * len, c.y + sin(a) * len)
        val left = Offset(c.x + cos(a) * len * 0.42f + cos(perp) * w, c.y + sin(a) * len * 0.42f + sin(perp) * w)
        val right = Offset(c.x + cos(a) * len * 0.42f - cos(perp) * w, c.y + sin(a) * len * 0.42f - sin(perp) * w)
        val petal = Path().apply {
            moveTo(c.x, c.y)
            quadraticBezierTo(left.x, left.y, tip.x, tip.y)
            quadraticBezierTo(right.x, right.y, c.x, c.y)
            close()
        }
        drawPath(petal, Brush.linearGradient(
            listOf(accent.copy(alpha = 0.34f * reveal), (if (i % 2 == 0) SplashPink else SplashCyan).copy(alpha = 0.10f * reveal)),
            start = c, end = tip,
        ))
        drawPath(petal, Color.White.copy(alpha = 0.30f * reveal), style = Stroke(width = 1.2f.dp.toPx()))
    }
    for (k in 0 until 2) {
        drawCircle(
            brush = Brush.sweepGradient(listOf(SplashMint, SplashCyan, accent, SplashPink, SplashMint), center = c),
            radius = r * (0.52f + k * 0.30f) * pulse,
            center = c,
            style = Stroke(width = (2.6f - k.toFloat()).dp.toPx()),
            alpha = (0.55f - k * 0.16f) * reveal,
        )
    }
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.9f * reveal), accent.copy(alpha = 0.32f * reveal), Color.Transparent),
            center = c, radius = r * 0.40f * pulse,
        ),
        center = c, radius = r * 0.40f * pulse,
    )
    for (i in 0 until 8) {
        val a = Math.toRadians(spin.toDouble() * 1.1 + i * 45.0).toFloat()
        drawCircle(Color.White.copy(alpha = 0.7f * reveal), radius = 1.6f.dp.toPx(),
            center = Offset(c.x + cos(a) * r * 1.30f, c.y + sin(a) * r * 1.30f))
    }
}


/* ======================= 绝望深渊 · Despair Abyss ======================= */

private val DespairRed = Color(0xFFE4506B)
private val DespairEmber = Color(0xFF9A2438)
private val DespairViolet = Color(0xFF6B4A9E)
private val DespairAsh = Color(0xFF93A0B4)
private val DespairIce = Color(0xFFDDE7F2)

/** 濒死心跳：双搏动后拉平，比匀速 sin 更像"快要不跳了"。 */
private fun despairBeat(t: Float): Float {
    val x = t.toDouble()
    val a = kotlin.math.exp(-((x - 0.08) * (x - 0.08)) / 0.0018)
    val b = 0.58 * kotlin.math.exp(-((x - 0.24) * (x - 0.24)) / 0.0030)
    return (a + b).toFloat().coerceIn(0f, 1.2f)
}

/**
 * 绝望背景（精修）：深渊渐变 + 三层景深灰烬 + 边缘血丝纹 + 心电波形 +
 * 噪点颗粒 + 故障切片 + 底部深渊雾 + 四周暗角。
 * 全部在 Canvas 的 draw 阶段读取动画值，不重组、不分配动画对象。
 */
private fun DrawScope.drawDespairBackdrop(cycle: Float, spin: Float, reveal: Float, progress: Float) {
    val s = size
    val w = s.width
    val h = s.height
    val beat = despairBeat((cycle * 2f) % 1f)
    val perf = AuroraBackgroundPrefs.perfMode
    drawRect(
        Brush.verticalGradient(
            listOf(
                Color(0xFF010207), Color(0xFF060812), Color(0xFF100817),
                Color(0xFF1A0710), Color(0xFF24060E),
            )
        )
    )
    // 顶部仅存的冷光、底部越烧越亮的余烬
    drawCircle(
        brush = Brush.radialGradient(
            listOf(DespairAsh.copy(alpha = 0.09f * reveal), Color.Transparent),
            center = Offset(w * 0.5f, -h * 0.12f), radius = w * 1.05f,
        ),
        center = Offset(w * 0.5f, -h * 0.12f), radius = w * 1.05f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            listOf(DespairRed.copy(alpha = (0.15f + 0.13f * progress + 0.05f * beat) * reveal), Color.Transparent),
            center = Offset(w * 0.5f, h * 1.04f), radius = w * 1.02f,
        ),
        center = Offset(w * 0.5f, h * 1.04f), radius = w * 1.02f,
    )
    // 濒死心跳的余烬脉冲：两圈暗红从底部扩散，给静止画面一次"最后挣扎"
    for (i in 0 until 2) {
        val pr = w * (0.52f + i * 0.22f + beat * 0.26f)
        drawCircle(
            brush = Brush.radialGradient(
                listOf(DespairRed.copy(alpha = (0.10f - i * 0.03f) * beat * reveal), Color.Transparent),
                center = Offset(w * 0.5f, h * 1.02f), radius = pr,
            ),
            center = Offset(w * 0.5f, h * 1.02f), radius = pr,
        )
    }
    // 边缘血丝：一个 Path 串起全部曲线，一次 stroke，几乎零开销
    val veins = Path().apply {
        for (i in 0 until 14) {
            val right = i % 2 == 0
            val y = h * (0.06f + i * 0.066f)
            val x0 = if (right) w * 1.02f else -w * 0.02f
            val x1 = if (right) w * 0.62f else w * 0.38f
            moveTo(x0, y)
            quadraticBezierTo(
                if (right) w * 0.80f else w * 0.20f,
                y + (if (i % 3 == 0) -1f else 1f) * h * 0.045f,
                x1, y + (if (i % 2 == 0) 1f else -1f) * h * 0.018f,
            )
        }
    }
    drawPath(veins, DespairEmber.copy(alpha = (0.20f + beat * 0.16f) * reveal), style = Stroke(width = 1.1f))
    drawPath(veins, DespairViolet.copy(alpha = 0.10f * reveal), style = Stroke(width = 2.6f))
    // 顶部渐隐星云带：两条极淡的横向冷雾，让上半屏不再是纯黑
    for (i in 0 until 2) {
        val yy = h * (0.08f + i * 0.10f)
        drawRect(
            brush = Brush.horizontalGradient(
                listOf(
                    Color.Transparent,
                    DespairViolet.copy(alpha = (0.055f - i * 0.018f) * reveal),
                    DespairAsh.copy(alpha = (0.030f - i * 0.010f) * reveal),
                    Color.Transparent,
                )
            ),
            topLeft = Offset(0f, yy),
            size = Size(w, h * (0.055f + i * 0.02f)),
        )
    }
    // 三层景深灰烬雨：按景深合并成 3 条 Path，各一次 stroke（旧版 36 次 drawLine）。
    // 近景高光点用一次 drawPoints 画完，绘制调用数从 ~44 降到 4。
    val ashPaths = List(3) { Path() }
    val redPath = Path()
    val tips = mutableListOf<Offset>()
    for (i in 0 until (if (perf) 14 else 36)) {
        val layer = i % 3
        val phase = (cycle * (0.42f + layer * 0.20f + (i % 5) * 0.035f) + i * 0.137f) % 1f
        val x = w * ((i * 0.197f + 0.06f) % 1f) + phase * w * (0.05f + layer * 0.035f)
        val y = -h * 0.10f + phase * h * 1.30f
        val len = h * (0.012f + layer * 0.014f + (i % 4) * 0.004f)
        val a = (0.05f + layer * 0.035f + (i % 3) * 0.012f) * reveal * (1f - phase * 0.62f)
        val target = if (i % 7 == 0) redPath else ashPaths[layer]
        target.moveTo(x, y)
        target.lineTo(x - w * (0.010f + layer * 0.008f), y + len)
        if (layer == 2 && i % 5 == 0) tips += Offset(x, y + len)
    }
    for (layer in 0 until 3) {
        drawPath(
            ashPaths[layer],
            DespairAsh.copy(alpha = (0.07f + layer * 0.035f) * reveal),
            style = Stroke(width = 0.8f + layer * 0.9f),
        )
    }
    drawPath(redPath, DespairRed.copy(alpha = 0.15f * reveal), style = Stroke(width = 1.4f))
    if (tips.isNotEmpty()) {
        drawPoints(
            points = tips, pointMode = PointMode.Points,
            color = DespairIce.copy(alpha = 0.28f * reveal), strokeWidth = 2.2f,
        )
    }
    // 心电基线：尖峰随 cycle 扫过，搏动两次后归于平直
    val cy = h * 0.46f
    val ecg = Path().apply {
        for (k in 0..90) {
            val tt = k / 90f
            val x = w * tt
            val dd = (tt - cycle).toDouble()
            val spike = (
                kotlin.math.exp(-(dd * dd) / 0.0007) * (-h.toDouble() * 0.030)
                    + 0.55 * kotlin.math.exp(-((dd - 0.045) * (dd - 0.045)) / 0.0005) * (h.toDouble() * 0.014)
                ).toFloat()
            val yy = cy + spike + (if (k % 2 == 0) 0.4f else -0.4f)
            if (k == 0) moveTo(x, yy) else lineTo(x, yy)
        }
    }
    drawPath(ecg, DespairRed.copy(alpha = 0.30f * reveal), style = Stroke(width = 1.3f))
    drawPath(ecg, DespairIce.copy(alpha = 0.10f * reveal), style = Stroke(width = 3.4f))
    // 中心裂隙：细线锯齿 + 分叉，不再出现实心三角"猫耳"
    val gap = w * (0.10f + 0.17f * progress)
    val crack = Path().apply {
        moveTo(w * 0.5f - gap, cy)
        for (k in 1..10) {
            val nx = w * 0.5f - gap + 2f * gap * (k / 10f)
            val jitter = if (k % 2 == 0) -1f else 1f
            lineTo(nx, cy + jitter * h * (0.005f + 0.003f * (k % 3)))
        }
        for (k in 0 until 5) {
            val nx = w * 0.5f - gap + 2f * gap * (0.18f + k * 0.16f)
            moveTo(nx, cy)
            lineTo(nx + w * (if (k % 2 == 0) 0.020f else -0.016f), cy + h * (if (k % 2 == 0) -0.030f else 0.026f))
        }
    }
    drawPath(crack, DespairEmber.copy(alpha = 0.55f * reveal), style = Stroke(width = 6f))
    drawPath(crack, DespairRed.copy(alpha = 0.92f * reveal), style = Stroke(width = 1.6f))
    drawPath(crack, DespairViolet.copy(alpha = 0.28f * (1f - beat * 0.4f) * reveal), style = Stroke(width = 3.2f))
    // 噪点颗粒：按亮度分 3 组，各一次 drawPoints（旧版 52 次 drawCircle）
    val grains = List(3) { mutableListOf<Offset>() }
    for (i in 0 until (if (perf) 18 else 52)) {
        grains[i % 3] += Offset(
            w * ((i * 0.6180339f + 0.13f) % 1f),
            h * ((i * 0.3819660f + 0.29f) % 1f),
        )
    }
    for (g in 0 until 3) {
        val flick = 0.5f + 0.5f * sin(cycle * 6.2831853f + g * 2.1f)
        drawPoints(
            points = grains[g], pointMode = PointMode.Points,
            color = DespairIce.copy(alpha = (0.020f + 0.035f * g) * flick * reveal),
            strokeWidth = 1.2f + g * 0.9f,
        )
    }
    // 故障切片：短促的红/青错位条，只在特定相位窗口出现
    val glitch = (kotlin.math.exp(-(((cycle - 0.71) * (cycle - 0.71)) / 0.0016).toDouble())).toFloat() * reveal
    if (glitch > 0.02f) {
        for (i in 0 until 6) {
            val yy = h * (0.16f + i * 0.115f)
            val off = w * (0.010f + (i % 3) * 0.008f) * (if (i % 2 == 0) 1f else -1f)
            drawLine(
                color = DespairRed.copy(alpha = 0.34f * glitch),
                start = Offset(w * 0.18f + off, yy), end = Offset(w * 0.82f + off, yy),
                strokeWidth = 1.2f,
            )
            drawLine(
                color = SplashCyan.copy(alpha = 0.20f * glitch),
                start = Offset(w * 0.18f - off, yy + 2f), end = Offset(w * 0.82f - off, yy + 2f),
                strokeWidth = 1f,
            )
        }
    }
    // 极慢旋转大弧
    drawArc(
        color = DespairViolet.copy(alpha = 0.12f * reveal),
        startAngle = spin * 0.28f, sweepAngle = 210f, useCenter = false,
        topLeft = Offset(w * 0.5f - w * 0.78f, h * 0.46f - w * 0.78f),
        size = Size(w * 1.56f, w * 1.56f),
        style = Stroke(width = 1.5f),
    )
    // 底部深渊雾
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFF18040C).copy(alpha = 0.42f), Color(0xFF020103).copy(alpha = 0.72f)),
            startY = h * 0.76f, endY = h,
        ),
        topLeft = Offset(0f, h * 0.76f),
        size = Size(w, h * 0.24f),
    )
    // 四周暗角
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color(0xFF010207).copy(alpha = 0.34f), Color(0xFF010207).copy(alpha = 0.96f)),
            center = Offset(w * 0.5f, h * 0.48f), radius = h * 0.78f,
        )
    )
}

/** 绝望主体（精修）：日冕 + 吸积盘 + 破碎星环色散 + 吞噬空洞 + 下坠碎玻璃。 */
private fun DrawScope.drawDespair(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float,
    reveal: Float, accent: Color, progress: Float,
) {
    val beat = despairBeat((cycle * 2f) % 1f)
    val perf = AuroraBackgroundPrefs.perfMode
    // 开场冲击波：reveal 从 0→1 的 720ms 内，两圈光环由中心一次性扩散淡出
    val shock = reveal * r * 2.9f
    drawCircle(
        color = DespairRed.copy(alpha = (1f - reveal) * 0.34f),
        radius = shock, center = c, style = Stroke(width = 2.4f),
    )
    drawCircle(
        color = DespairViolet.copy(alpha = (1f - reveal) * 0.22f),
        radius = shock * 0.72f, center = c, style = Stroke(width = 5f),
    )
    // 日冕外发光：四层低 alpha 叠加出柔光，随心跳胀缩
    for (i in 4 downTo 1) {
        drawCircle(
            color = (if (i % 2 == 0) DespairRed else DespairViolet).copy(alpha = (0.025f + i * 0.012f) * reveal),
            radius = r * (0.92f + i * 0.20f) * (1f + beat * 0.045f) * reveal,
            center = c,
        )
    }
    // 血月径向光
    drawCircle(
        brush = Brush.radialGradient(
            listOf(
                DespairRed.copy(alpha = (0.26f + 0.12f * beat) * reveal),
                DespairEmber.copy(alpha = 0.15f * reveal),
                Color.Transparent,
            ),
            center = Offset(c.x, c.y - r * 0.10f), radius = r * 1.62f * pulse,
        ),
        center = Offset(c.x, c.y - r * 0.10f), radius = r * 1.62f * pulse,
    )
    // 日冕环 + RGB 色散残影
    val coronaR = r * 1.06f * (1f + beat * 0.035f) * reveal
    drawCircle(SplashCyan.copy(alpha = 0.16f * reveal), radius = coronaR, center = Offset(c.x + 2.2f, c.y), style = Stroke(width = 1.4f))
    drawCircle(DespairEmber.copy(alpha = 0.26f * reveal), radius = coronaR, center = Offset(c.x - 2.2f, c.y), style = Stroke(width = 2f))
    drawCircle(accent.copy(alpha = 0.72f * reveal), radius = coronaR, center = c, style = Stroke(width = 2.2f))
    // 衍射双环：一冷一暖，心跳时微微错开，制造"光在抖动"的精致感
    drawCircle(SplashCyan.copy(alpha = (0.10f + beat * 0.10f) * reveal), radius = coronaR * 1.045f,
        center = Offset(c.x + beat * 1.2f, c.y), style = Stroke(width = 0.9f))
    drawCircle(DespairEmber.copy(alpha = (0.14f + beat * 0.08f) * reveal), radius = coronaR * 0.965f,
        center = Offset(c.x - beat * 1.2f, c.y), style = Stroke(width = 1.1f))
    // 血月衍射弧：两道极淡冷暖弧，心跳时轻微错位，让"血月"有光学质感
    for (i in 0 until 2) {
        drawArc(
            color = (if (i == 0) SplashCyan else DespairEmber).copy(alpha = (0.12f + beat * 0.10f) * reveal),
            startAngle = spin * 0.09f + i * 172f,
            sweepAngle = 96f,
            useCenter = false,
            topLeft = Offset(c.x - r * 1.46f - beat * 1.5f, c.y - r * 1.46f),
            size = Size(r * 2.92f, r * 2.92f),
            style = Stroke(width = 1.1f),
        )
    }
    // 泪痕：从事件视界下沿垂落的一道渐变细光，随心跳提亮
    drawLine(
        brush = Brush.verticalGradient(
            listOf(DespairIce.copy(alpha = (0.14f + beat * 0.16f) * reveal), Color.Transparent),
            startY = c.y + r * 0.72f, endY = c.y + r * 2.30f,
        ),
        start = Offset(c.x - r * 0.10f, c.y + r * 0.72f),
        end = Offset(c.x - r * 0.16f, c.y + r * 2.30f),
        strokeWidth = 1.3f,
    )
    // 倾斜吸积盘：椭圆弧段，像被引力拉长的光带
    withTransform({ rotate(-17f + spin * 0.05f, pivot = c) }) {
        for (i in 0 until 10) {
            val rad = r * (1.35f + (i % 3) * 0.12f)
            drawArc(
                color = (if (i % 3 == 0) DespairRed else if (i % 3 == 1) DespairViolet else DespairAsh)
                    .copy(alpha = (0.30f - (i % 3) * 0.06f + beat * 0.10f) * reveal),
                startAngle = spin * 0.14f + i * 36f,
                sweepAngle = 20f + (i % 4) * 4f,
                useCenter = false,
                topLeft = Offset(c.x - rad * 1.9f, c.y - rad * 0.52f),
                size = Size(rad * 3.8f, rad * 1.04f),
                style = Stroke(width = (1.4f + (i % 2) * 0.8f).dp.toPx()),
            )
        }
    }
    // 破碎星环：每段带一层青色错位残影
    for (i in 0 until 10) {
        val a = spin * 0.45f + i * 36f + (i % 3) * 4f
        val sweep = 24f + (i % 4) * 3f
        val rad = r * (1.02f + (i % 3) * 0.16f) * (0.94f + 0.06f * pulse)
        val col = when (i % 3) { 0 -> accent; 1 -> DespairViolet; else -> DespairAsh }
        val alpha = (0.62f - (i % 3) * 0.11f) * reveal
        drawArc(
            color = SplashCyan.copy(alpha = alpha * 0.22f),
            startAngle = a + 1.6f, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(c.x - rad + 1.8f, c.y - rad),
            size = Size(rad * 2f, rad * 2f),
            style = Stroke(width = (2.6f + (i % 2) * 1.2f).dp.toPx()),
        )
        drawArc(
            color = col.copy(alpha = alpha),
            startAngle = a, sweepAngle = sweep, useCenter = false,
            topLeft = Offset(c.x - rad, c.y - rad),
            size = Size(rad * 2f, rad * 2f),
            style = Stroke(width = (2.6f + (i % 2) * 1.2f).dp.toPx()),
        )
    }
    // 外圈刻痕
    for (i in 0 until 24) {
        val a = Math.toRadians((i * 15f + spin * 0.22f).toDouble())
        val r0 = r * 1.56f
        val r1 = r * (1.62f + (i % 4) * 0.035f)
        drawLine(
            color = DespairAsh.copy(alpha = (0.10f + (i % 4) * 0.03f + beat * 0.05f) * reveal),
            start = Offset(c.x + cos(a).toFloat() * r0, c.y + sin(a).toFloat() * r0),
            end = Offset(c.x + cos(a).toFloat() * r1, c.y + sin(a).toFloat() * r1),
            strokeWidth = 1.4f,
        )
    }
    // 引力涟漪：3 圈随周期由内向外扩散并淡出，给静止的环一点"活着"的层次
    for (i in 0 until 3) {
        val phase = (cycle * 0.75f + i / 3f) % 1f
        val rad = r * (0.78f + phase * 1.05f)
        val a = (1f - phase) * (1f - phase) * 0.20f * reveal
        drawCircle(
            color = (if (i % 2 == 0) DespairViolet else DespairRed).copy(alpha = a),
            radius = rad,
            center = c,
            style = Stroke(width = 1.2f),
        )
    }
    // 环绕星尘：沿倾斜椭圆轨道缓慢公转的微粒，按冷暖/闪烁相位分 4 组批量绘制
    val dust = List(4) { mutableListOf<Offset>() }
    for (i in 0 until (if (perf) 8 else 20)) {
        val ang = (i * 18f + spin * 0.30f + cycle * 30f) * kotlin.math.PI.toFloat() / 180f
        val rx = r * (1.70f + (i % 3) * 0.10f)
        val ry = r * (0.46f + (i % 3) * 0.035f)
        val dx = kotlin.math.cos(ang) * rx
        val dy = kotlin.math.sin(ang) * ry
        val cosT = 0.9563f   // cos(-17°)
        val sinT = -0.2924f  // sin(-17°)
        val x = c.x + dx * cosT - dy * sinT
        val y = c.y + dx * sinT + dy * cosT
        dust[(if (i % 5 == 0) 0 else 2) + (i % 2)] += Offset(x, y)
    }
    for (g in 0 until 4) {
        val tw = 0.5f + 0.5f * sin(cycle * 6.2831853f + g * 1.3f)
        drawPoints(
            points = dust[g], pointMode = PointMode.Points,
            color = (if (g < 2) DespairRed else DespairIce).copy(
                alpha = (0.10f + 0.22f * tw) * reveal
            ),
            strokeWidth = (1.6f + (g % 2) * 0.7f).dp.toPx(),
        )
    }
    // 吞噬空洞：黑圆 + 三层递减薄边（伪 bloom）
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF000003), Color(0xFF080510), Color(0xFF1A0812)),
            center = c, radius = r * 0.72f,
        ),
        center = c, radius = r * 0.72f * reveal,
    )
    for (i in 3 downTo 1) {
        drawCircle(
            color = accent.copy(alpha = (0.40f - i * 0.09f) * reveal),
            radius = r * 0.72f * reveal + i * 1.6f.dp.toPx(),
            center = Offset(c.x + beat * i * 0.5f, c.y - beat * i * 0.3f),
            style = Stroke(width = 1.2f),
        )
    }
    // 引力透镜：两道偏心细弧，心跳时被"拉扯"得更明显
    for (i in 0 until 2) {
        drawArc(
            color = (if (i == 0) DespairViolet else SplashCyan).copy(alpha = (0.12f + beat * 0.12f) * reveal),
            startAngle = 200f + i * 45f + spin * 0.08f,
            sweepAngle = 62f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.80f - beat * 2f, c.y - r * 0.80f),
            size = Size(r * 1.60f, r * 1.60f),
            style = Stroke(width = 1f),
        )
    }
    // 事件视界亮弧：两段随旋转的极亮细弧，像黑洞边缘最后的高光
    for (i in 0 until 2) {
        drawArc(
            color = DespairIce.copy(alpha = 0.38f * reveal),
            startAngle = spin * 0.38f + i * 180f,
            sweepAngle = 34f,
            useCenter = false,
            topLeft = Offset(c.x - r * 0.76f, c.y - r * 0.76f),
            size = Size(r * 1.52f, r * 1.52f),
            style = Stroke(width = 1.8f),
        )
    }
    // 破碎镜面裂纹：从空洞向外的细线网，带一行青色色散
    val shards = Path().apply {
        for (i in 0 until 8) {
            val ang = Math.toRadians((i * 45f + spin * 0.18f).toDouble())
            val r0 = r * 0.76f
            val r1 = r * (1.42f + (i % 3) * 0.16f)
            val bend = Math.toRadians((i * 45f + 18f + spin * 0.18f).toDouble())
            moveTo(c.x + cos(ang).toFloat() * r0, c.y + sin(ang).toFloat() * r0)
            lineTo(c.x + cos(bend).toFloat() * r1 * 0.72f, c.y + sin(bend).toFloat() * r1 * 0.72f)
            lineTo(c.x + cos(ang).toFloat() * r1, c.y + sin(ang).toFloat() * r1)
        }
    }
    drawPath(shards, SplashCyan.copy(alpha = 0.10f * reveal), style = Stroke(width = 2.4f))
    drawPath(shards, DespairEmber.copy(alpha = 0.32f * reveal), style = Stroke(width = 1f))
    // 下坠碎玻璃：带旋转的 V 形碎片 + 拖尾 + 高光点
    for (i in 0 until (if (perf) 6 else 14)) {
        val phase = (cycle * 0.7f + i * 0.083f) % 1f
        val ang = Math.toRadians((i * 31f + spin * 0.1f).toDouble())
        val spread = r * (0.18f + (i % 4) * 0.13f)
        val x = c.x + cos(ang).toFloat() * spread
        val y = c.y - r * 0.10f + phase * r * 2.2f
        val sizePx = (2.2f + (i % 3) * 1.3f).dp.toPx()
        val a = (1f - phase) * reveal
        drawLine(
            color = accent.copy(alpha = a * 0.26f),
            start = Offset(x, y - r * 0.26f), end = Offset(x, y),
            strokeWidth = 1.2f,
        )
        drawLine(
            color = DespairAsh.copy(alpha = a * 0.55f),
            start = Offset(x - sizePx, y - sizePx * 0.6f), end = Offset(x + sizePx * 0.4f, y + sizePx),
            strokeWidth = 1.4f,
        )
        drawLine(
            color = DespairAsh.copy(alpha = a * 0.40f),
            start = Offset(x + sizePx * 0.4f, y + sizePx), end = Offset(x + sizePx * 1.3f, y - sizePx * 0.2f),
            strokeWidth = 1.2f,
        )
        drawCircle(
            color = (if (i % 4 == 0) DespairRed else DespairIce).copy(alpha = a * 0.78f),
            radius = sizePx * 0.55f,
            center = Offset(x, y),
        )
    }
    // 坠落的光滴：最后一点没熄灭的东西也在往下掉
    val drop = (cycle * 0.55f + progress * 0.25f) % 1f
    val dy = c.y - r * 2.4f + drop * r * 1.5f
    val glimmer = (0.40f + 0.28f * beat) * reveal * (1f - drop * 0.7f)
    drawLine(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, DespairIce.copy(alpha = glimmer)),
            startY = dy - r * 0.55f, endY = dy,
        ),
        start = Offset(c.x, dy - r * 0.55f), end = Offset(c.x, dy),
        strokeWidth = 1.6f,
    )
    drawCircle(DespairIce.copy(alpha = glimmer), radius = 2.2f.dp.toPx(), center = Offset(c.x, dy))
    // 心跳瞬间的整屏暗红闪
    if (beat > 0.55f) {
        drawRect(DespairRed.copy(alpha = (beat - 0.55f) * 0.055f * reveal))
    }
}

/** 绝望专属进度条：余烬红渐变 + 端点光点，不再出现薄荷青。 */
private fun DrawScope.drawDespairProgressBar(progress: Float, reveal: Float) {
    val w = size.width
    val h = size.height
    val barW = w * 0.32f
    val barH = 3.dp.toPx()
    val left = (w - barW) / 2f
    val top = h - 96.dp.toPx()
    val p = progress.coerceIn(0f, 1f)
    drawRoundRect(
        color = Color.White.copy(alpha = 0.07f * reveal),
        topLeft = Offset(left, top), size = Size(barW, barH),
        cornerRadius = CornerRadius(barH),
    )
    drawRoundRect(
        brush = Brush.horizontalGradient(listOf(DespairEmber, DespairRed, DespairViolet, DespairIce)),
        topLeft = Offset(left, top), size = Size(barW * p, barH),
        cornerRadius = CornerRadius(barH),
        alpha = 0.95f * reveal,
    )
    val tip = Offset(left + barW * p, top + barH / 2f)
    val halo = 0.5f + 0.5f * sin(progress * 6.2831853f * 3f)
    drawCircle(
        brush = Brush.radialGradient(
            listOf(DespairRed.copy(alpha = (0.30f + 0.20f * halo) * reveal), Color.Transparent),
            center = tip, radius = barH * 4.2f,
        ),
        center = tip, radius = barH * 4.2f,
    )
    drawCircle(
        color = DespairRed.copy(alpha = 0.70f * reveal),
        radius = barH * 1.7f,
        center = tip,
    )
    drawCircle(
        color = DespairIce.copy(alpha = 0.55f * reveal),
        radius = barH * 0.65f,
        center = tip,
    )
    // 接近完成时端点绽放 8 道星芒
    if (p > 0.86f) {
        val burst = (p - 0.86f) / 0.14f
        for (i in 0 until 8) {
            val ang = (i * 45f + p * 40f) * kotlin.math.PI.toFloat() / 180f
            val r0 = barH * 1.9f
            val r1 = barH * (2.2f + burst * 3.4f)
            drawLine(
                color = DespairIce.copy(alpha = (1f - burst) * 0.42f * reveal),
                start = Offset(tip.x + cos(ang) * r0, tip.y + sin(ang) * r0),
                end = Offset(tip.x + cos(ang) * r1, tip.y + sin(ang) * r1),
                strokeWidth = 1.2f,
            )
        }
    }
}

/** 逐字渐变标语行：单一动画时钟 + 绘制阶段插值，13 字零重组。 */
@Composable
private fun DespairLine(master: State<Float>, glow: Brush, accent: Color, count: Int) {
    val chars = "到底都绝望才会打开KSUYU".toCharArray()
    val n = chars.size.toFloat()
    Row {
        chars.forEachIndexed { idx, ch ->
            BasicText(
                text = ch.toString(),
                modifier = Modifier.graphicsLayer {
                    // 只读取一个 State，按字序错峰展开；不再为每个字注册独立动画对象
                    val v = ((master.value * (n + 5f) - idx) / 5f).coerceIn(0f, 1f)
                    val e = FastOutSlowInEasing.transform(v)
                    alpha = e
                    translationY = (1f - e) * 11f
                    scaleX = 0.90f + 0.10f * e
                    scaleY = scaleX
                },
                style = TextStyle(
                    brush = glow,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.sp,
                    shadow = Shadow(
                        color = accent.copy(alpha = 0.55f),
                        offset = Offset.Zero,
                        blurRadius = 22f,
                    ),
                ),
            )
        }
    }
}

/** 绝望标语：逐字浮现 + 扫光 + 辉光带 + 英文细线。 */
@Composable
private fun DespairSplashText(replayToken: Int, accent: Color) {
    var shown by remember { mutableStateOf(false) }
    val perf = AuroraBackgroundPrefs.perfMode
    LaunchedEffect(replayToken) {
        shown = false
        delay(if (perf) 220L else 560L)
        shown = true
    }
    // 整行只用一个动画 State：旧实现 13 字 × 2 行 = 26 个动画时钟每帧回调
    val master = animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(if (perf) 460 else 780, easing = LinearEasing),
        label = "despair-master",
    )
    val sub = animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(700, delayMillis = if (perf) 380 else 980, easing = FastOutSlowInEasing),
        label = "despair-sub",
    )
    val shimmer = rememberInfiniteTransition(label = "despair-shimmer").animateFloat(
        initialValue = -1f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(if (perf) 1800 else 2600, easing = LinearEasing), RepeatMode.Restart,
        ),
        label = "shimmer",
    )
    val glow = Brush.linearGradient(
        listOf(DespairRed, DespairViolet, DespairIce, DespairAsh, DespairRed)
    )
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.offset(y = (-128).dp),
        ) {
            // 文字上方一条随扫光呼吸的渐变光带，把标语从背景里"托"出来
            Box(
                Modifier
                    .width(220.dp)
                    .height(2.dp)
                    .graphicsLayer { alpha = sub.value * (0.35f + 0.25f * sin(shimmer.value * 6.2831853f)) }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, DespairRed, DespairViolet, DespairIce, Color.Transparent)
                        )
                    )
            )
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier.fillMaxWidth().height(38.dp),
                contentAlignment = Alignment.Center,
            ) {
                // 文字背后的呼吸辉光带，随副标题进度淡入
                Box(
                    Modifier
                        .width(280.dp)
                        .height(34.dp)
                        .graphicsLayer { alpha = sub.value * 0.30f }
                        .background(
                            Brush.radialGradient(
                                listOf(DespairViolet.copy(alpha = 0.55f), Color.Transparent),
                                radius = 420f,
                            )
                        )
                )
                DespairLine(master, glow, accent, 13)
                // 玻璃反光扫过文字，极淡、只在文字带内
                Box(
                    Modifier
                        .width(88.dp)
                        .height(30.dp)
                        .graphicsLayer { translationX = shimmer.value * 520f; alpha = sub.value * 0.22f }
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, Color.White.copy(alpha = 0.9f), Color.Transparent)
                            )
                        )
                )
                // 横向扫描线，让「打开」的动作更有仪式感
                Box(
                    Modifier
                        .width(230.dp)
                        .height(1.dp)
                        .graphicsLayer { translationX = shimmer.value * 260f; alpha = sub.value * 0.42f }
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color.Transparent, DespairIce, DespairRed, Color.Transparent)
                            )
                        )
                )
            }
            // 渐变镜面光带取代翻转文字倒影：不再出现「糊成一行的反字」
            Box(
                Modifier
                    .width(220.dp)
                    .height(16.dp)
                    .graphicsLayer { alpha = sub.value * 0.34f }
                    .background(
                        Brush.verticalGradient(
                            listOf(DespairViolet.copy(alpha = 0.45f), Color.Transparent)
                        )
                    )
            )
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.graphicsLayer { alpha = sub.value },
            ) {
                Box(
                    Modifier
                        .width(40.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(Color.Transparent, DespairEmber)))
                )
                Spacer(Modifier.width(10.dp))
                BasicText(
                    text = "HOW DESPERATE MUST ONE BE",
                    style = TextStyle(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        letterSpacing = 2.4.sp,
                        color = DespairAsh.copy(alpha = 0.72f),
                    ),
                )
                Spacer(Modifier.width(10.dp))
                Box(
                    Modifier
                        .width(40.dp)
                        .height(1.dp)
                        .background(Brush.horizontalGradient(listOf(DespairEmber, Color.Transparent)))
                )
            }
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .width(150.dp)
                    .height(2.dp)
                    .graphicsLayer { alpha = sub.value * 0.9f }
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, DespairEmber, DespairRed, DespairViolet, Color.Transparent)
                        )
                    )
            )
        }
    }
}

/**
 * 新星：白热核心 + 六色衍射环 + 旋转射线 + 合并绘制的星尘与冲击波。
 * 所有粒子合并成 3 组 drawPoints，整屏绘制调用数保持常数，不随动画帧增长。
 */
private fun DrawScope.drawNova(
    c: Offset, r: Float, spin: Float, cycle: Float, pulse: Float, reveal: Float, accent: Color,
) {
    val wave = spin * 0.017453292f
    val grow = (0.35f + cycle * 0.65f) * reveal
    val coreR = r * 0.42f * pulse * grow
    // 六色衍射环：一圈一条 Path 化渐变，按相位错开半径
    val hues = listOf(
        Color(0xFFFFD9A0), Color(0xFFFF8FB1), Color(0xFF8E9CFF),
        Color(0xFF58CDE4), Color(0xFF43D9A3), Color(0xFFFFF3D0),
    )
    for (i in 0 until 6) {
        val rr = r * (1.05f + i * 0.28f) * grow * (0.94f + 0.06f * sin(wave * 2f + i))
        drawCircle(
            color = hues[i].copy(alpha = (0.30f - i * 0.032f) * reveal),
            radius = rr, center = c,
            style = Stroke(width = (2.6f - i * 0.24f).coerceAtLeast(0.8f)),
        )
    }
    // 旋转射线：18 条一批 drawLine，角度随 spin，长度随 pulse
    for (i in 0 until 18) {
        val a = wave + i * 0.34906585f
        val len = r * (1.55f + 0.45f * sin(wave * 3f + i * 0.7f)) * grow
        drawLine(
            brush = Brush.linearGradient(
                listOf(Color.Transparent, accent.copy(alpha = 0.55f * reveal), Color.Transparent),
                start = c, end = Offset(c.x + cos(a) * len, c.y + sin(a) * len),
            ),
            start = Offset(c.x + cos(a) * coreR, c.y + sin(a) * coreR),
            end = Offset(c.x + cos(a) * len, c.y + sin(a) * len),
            strokeWidth = 1.6f,
        )
    }
    // 白热核心
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.95f * reveal), accent.copy(alpha = 0.55f * reveal), Color.Transparent),
            center = c, radius = coreR * 1.9f,
        ),
        radius = coreR * 1.9f, center = c,
    )
    drawCircle(color = Color.White.copy(alpha = 0.92f * reveal), radius = coreR * 0.42f, center = c)
    // 冲击波：两道随时间向外扩散的细环
    for (i in 0 until 2) {
        val ph = (cycle + i * 0.5f) % 1f
        drawCircle(
            color = accent.copy(alpha = (1f - ph) * 0.42f * reveal),
            radius = r * (1.2f + ph * 3.4f), center = c,
            style = Stroke(width = 2.2f * (1f - ph) + 0.4f),
        )
    }
    // 星尘：3 组 drawPoints，颜色分组避免逐点创建画笔
    val group = 3
    for (g in 0 until group) {
        val pts = mutableListOf<Offset>()
        for (i in g until 60 step group) {
            val a = i * 2.399963f + wave * (0.4f + g * 0.12f)
            val rr = r * (1.4f + (i % 17) * 0.18f) * grow
            pts += Offset(c.x + cos(a) * rr, c.y + sin(a) * rr)
        }
        drawPoints(
            points = pts, pointMode = PointMode.Points,
            color = hues[g].copy(alpha = 0.55f * reveal),
            strokeWidth = (3.2f - g * 0.6f),
        )
    }
}

/**
 * 全局动画精修层：所有 12 套启动动画共用。
 * 一次径向渐变暗角 + 一组固定颗粒 drawPoints + 一条随周期移动的斜向扫光，
 * 每帧绘制调用数为常数，性能模式下完全跳过，不会拖慢冷启动。
 */
private fun DrawScope.drawSplashPolish(
    spin: Float, cycle: Float, reveal: Float, accent: Color,
) {
    val s = size
    val c = Offset(s.width / 2, s.height / 2)
    val breath = 0.82f + 0.18f * sin(cycle * 6.2831853f)
    // 双色径向光晕：强调色 + 冷青，缓慢呼吸，给所有样式垫一层统一的柔光
    val haloR = s.minDimension * 0.52f * breath
    drawCircle(
        brush = Brush.radialGradient(
            listOf(accent.copy(alpha = 0.10f * reveal), Color(0xFF58CDE4).copy(alpha = 0.045f * reveal), Color.Transparent),
            center = c, radius = haloR,
        ),
        radius = haloR, center = c,
    )
    // 三圈色散残影：半径错开、颜色冷暖偏移，旋转时产生轻微 RGB 分离感
    val wave = spin * 0.017453292f
    for (i in 0 until 3) {
        val rr = s.minDimension * (0.29f + i * 0.085f) * breath
        val col = when (i) {
            0 -> accent.copy(alpha = 0.13f * reveal)
            1 -> Color(0xFF58CDE4).copy(alpha = 0.09f * reveal)
            else -> Color(0xFF8E9CFF).copy(alpha = 0.07f * reveal)
        }
        drawCircle(color = col, radius = rr, center = c, style = Stroke(width = 1.4f))
    }
    // 两段细光弧：随 spin 缓慢公转，像镜头前的光晕反射
    for (i in 0 until 2) {
        val a = wave * (0.6f + i * 0.25f) + i * 3.1415926f
        val rr = s.minDimension * 0.36f
        drawArc(
            color = (if (i == 0) accent else Color(0xFFFFD9A0)).copy(alpha = 0.16f * reveal),
            startAngle = a * 57.29578f,
            sweepAngle = 46f,
            useCenter = false,
            topLeft = Offset(c.x - rr, c.y - rr),
            size = Size(rr * 2, rr * 2),
            style = Stroke(width = 2.2f),
        )
    }
    // v39：边缘流光 + 星轨尾迹，所有 12 套动画共用，绘制调用数仍为常数
    for (i in 0 until 6) {
        val a = wave * (0.35f + i * 0.06f) + i * 1.0471976f
        val rr = s.minDimension * (0.40f + 0.018f * sin(cycle * 6.2831853f + i))
        val px = c.x + cos(a) * rr
        val py = c.y + sin(a) * rr
        drawCircle(
            color = (if (i % 2 == 0) accent else Color(0xFFB9F0FF))
                .copy(alpha = 0.20f * reveal * (0.6f + 0.4f * sin(cycle * 6.2831853f + i))),
            radius = 1.9f + (i % 3) * 0.7f, center = Offset(px, py),
        )
    }
    drawRect(
        brush = Brush.linearGradient(
            listOf(Color.Transparent, accent.copy(alpha = 0.055f * reveal), Color.Transparent),
            start = Offset(0f, s.height * (0.18f + 0.12f * sin(cycle * 6.2831853f))),
            end = Offset(s.width, s.height * (0.62f + 0.12f * sin(cycle * 6.2831853f))),
        ),
    )
    // 暗角：四周压暗，视线收拢到中心图形
    drawRect(
        brush = Brush.radialGradient(
            listOf(Color.Transparent, Color(0xFF02060C).copy(alpha = 0.42f * reveal)),
            center = c, radius = s.minDimension * 0.78f,
        ),
    )
    // 上下柔化带，避免顶部状态栏与底部导航条区域过亮
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF02060C).copy(alpha = 0.26f * reveal), Color.Transparent),
            startY = 0f, endY = s.height * 0.16f,
        ),
    )
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.Transparent, Color(0xFF02060C).copy(alpha = 0.30f * reveal)),
            startY = s.height * 0.84f, endY = s.height,
        ),
    )
    // 斜向扫光：一条很淡的渐变光带缓慢掠过，给静态帧一点呼吸
    val sweep = (cycle * 1.6f - 0.3f) * s.width
    val band = Path().apply {
        moveTo(sweep - s.width * 0.22f, s.height)
        lineTo(sweep + s.width * 0.10f, s.height)
        lineTo(sweep + s.width * 0.55f, 0f)
        lineTo(sweep + s.width * 0.23f, 0f)
        close()
    }
    drawPath(
        band,
        Brush.linearGradient(
            listOf(Color.Transparent, accent.copy(alpha = 0.055f * reveal), Color.Transparent),
            start = Offset(sweep, s.height), end = Offset(sweep + s.width * 0.4f, 0f),
        ),
    )
    // 固定颗粒：48 个点一组 drawPoints，位置确定不随帧变化
    val pts = mutableListOf<Offset>()
    for (i in 0 until 48) {
        val a = i * 2.399963f
        val rr = s.minDimension * (0.10f + (i % 11) * 0.082f)
        pts += Offset(c.x + cos(a + spin * 0.0006f) * rr, c.y + sin(a) * rr)
    }
    drawPoints(
        points = pts, pointMode = PointMode.Points,
        color = Color.White.copy(alpha = 0.16f * reveal), strokeWidth = 1.4f,
    )
    // 边缘色散光带：左右两道冷暖渐变窄带随呼吸胀缩，给全部 12 套样式统一镜头感
    val edgePulse = 0.55f + 0.45f * sin(cycle * 6.2831853f)
    val edgeW = s.width * 0.075f * edgePulse
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(accent.copy(alpha = 0.10f * reveal * edgePulse), Color.Transparent),
            startX = 0f, endX = edgeW,
        ),
        topLeft = Offset.Zero, size = Size(edgeW, s.height),
    )
    drawRect(
        brush = Brush.horizontalGradient(
            listOf(Color.Transparent, Color(0xFF58CDE4).copy(alpha = 0.09f * reveal * edgePulse)),
            startX = s.width - edgeW, endX = s.width,
        ),
        topLeft = Offset(s.width - edgeW, 0f), size = Size(edgeW, s.height),
    )
    // 终点脉冲星芒：8 道放射短线合并成一条 Path，一次 drawPath
    val burst = 0.35f + 0.65f * reveal * edgePulse
    val star = Path()
    for (i in 0 until 8) {
        val a = i * 0.7853982f + spin * 0.00035f
        val r0 = s.minDimension * 0.41f
        val r1 = r0 + s.minDimension * 0.045f * burst
        star.moveTo(c.x + cos(a) * r0, c.y + sin(a) * r0)
        star.lineTo(c.x + cos(a) * r1, c.y + sin(a) * r1)
    }
    drawPath(star, accent.copy(alpha = 0.18f * reveal * burst), style = Stroke(width = 1.6f))
    // 细网格脉动：6 条水平 + 6 条竖直线合并一个 Path，一次绘制
    val grid = Path()
    val gap = s.minDimension / 7f
    for (i in 1..6) {
        grid.moveTo(0f, i * gap); grid.lineTo(s.width, i * gap)
        grid.moveTo(i * gap, 0f); grid.lineTo(i * gap, s.height)
    }
    drawPath(grid, Color.White.copy(alpha = 0.022f * reveal * edgePulse), style = Stroke(width = 0.8f))
    // 流光彗尾：一段旋转渐变弧 + 端点光点，全部样式共用，2 次绘制
    val tailA = spin * 0.9f * 0.017453292f * 6f
    val tailR = s.minDimension * 0.44f
    drawArc(
        brush = Brush.sweepGradient(
            listOf(Color.Transparent, accent.copy(alpha = 0.18f * reveal * edgePulse), Color.Transparent),
            center = c,
        ),
        startAngle = tailA * 57.29578f - 22f,
        sweepAngle = 44f,
        useCenter = false,
        topLeft = Offset(c.x - tailR, c.y - tailR),
        size = Size(tailR * 2, tailR * 2),
        style = Stroke(width = 2.4f),
    )
    val hx = c.x + cos(tailA + 0.38f) * tailR
    val hy = c.y + sin(tailA + 0.38f) * tailR
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color.White.copy(alpha = 0.42f * reveal), Color.Transparent),
            center = Offset(hx, hy), radius = 9f,
        ),
        radius = 9f, center = Offset(hx, hy),
    )
}
