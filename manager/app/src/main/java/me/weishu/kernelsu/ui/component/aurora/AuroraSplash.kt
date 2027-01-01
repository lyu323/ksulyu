package me.weishu.kernelsu.ui.component.aurora

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * v66 启动动画：阶段驱动 + 静态/动态分层。
 *
 * 旧版 delay(1250) 与首帧无关，动态值在 Canvas draw lambda 里逐帧读取，
 * 启动期每帧重绘整块全屏 Canvas，与首页组合抢主线程。
 * 现在：静态环一次绘制，动态环用 graphicsLayer.rotationZ 走 GPU 合成；
 * 退出由 MainActivity 的 contentReady + AuroraBootArch 的最短/最长门控决定。
 */
@Composable
fun AuroraSplashOverlay(ready: Boolean = false) {
    val latestReady by rememberUpdatedState(ready)
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        val start = SystemClock.elapsedRealtime()
        // 不阻塞首帧：只是按契约轮询阶段，首页内容照常组合
        while (visible) {
            val elapsed = SystemClock.elapsedRealtime() - start
            if (AuroraBootArch.shouldDismiss(latestReady, elapsed)) {
                visible = false
                break
            }
            delay(32L)
        }
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(AuroraBootArch.fadeMs().toInt())),
    ) {
        val dark = isInDarkTheme()
        val mint = Color(0xFF43D9A3)
        val cyan = Color(0xFF58CDE4)
        val violet = Color(0xFF8E9CFF)
        Box(modifier = Modifier.fillMaxSize()) {
            // 静态层：底色 + 两处辉光 + 品牌环，只读尺寸与主题，一次绘制
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(if (dark) Color(0xFF06131B) else Color(0xFFF3F8FC))
                val s = size
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(cyan.copy(alpha = if (dark) 0.34f else 0.44f), Color.Transparent),
                        center = Offset(s.width * 0.78f, s.height * 0.28f),
                        radius = s.width * 0.9f,
                    ),
                    center = Offset(s.width * 0.78f, s.height * 0.28f),
                    radius = s.width * 0.9f,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(violet.copy(alpha = if (dark) 0.28f else 0.36f), Color.Transparent),
                        center = Offset(s.width * 0.18f, s.height * 0.74f),
                        radius = s.width * 0.86f,
                    ),
                    center = Offset(s.width * 0.18f, s.height * 0.74f),
                    radius = s.width * 0.86f,
                )
                val c = Offset(s.width / 2, s.height / 2)
                val r = s.minDimension * 0.19f
                drawCircle(
                    brush = Brush.sweepGradient(listOf(mint, cyan, violet, mint), center = c),
                    radius = r,
                    center = c,
                    style = Stroke(width = 7.dp.toPx()),
                    alpha = 0.92f,
                )
            }
            // 动态层：形状只画一次，旋转交给 GPU 合成层，不逐帧重绘全屏 Canvas
            RotatingRings(
                enabled = AuroraBootArch.animateRings(),
                mint = mint,
                cyan = cyan,
                violet = violet,
            )
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "KernelSU",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light,
                    color = if (dark) Color.White else Color(0xFF10202C),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A U R O R A",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cyan,
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "INITIALIZING AURORA CORE",
                    fontSize = 11.sp,
                    color = (if (dark) Color.White else Color(0xFF10202C)).copy(alpha = 0.65f),
                )
                Spacer(Modifier.height(64.dp))
            }
        }
    }
}

/** 旋转环：只在启用时起无限动画，且只在 graphicsLayer 阶段读相位。 */
@Composable
private fun RotatingRings(
    enabled: Boolean,
    mint: Color,
    cyan: Color,
    violet: Color,
) {
    val transition = rememberInfiniteTransition(label = "aurora-boot")
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            tween(2600, easing = LinearEasing),
            RepeatMode.Restart,
        ),
        label = "spin",
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { rotationZ = if (enabled) spin else 0f },
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            val c = Offset(size.width / 2, size.height / 2)
            val r = size.minDimension * 0.19f
            drawArc(
                brush = Brush.sweepGradient(listOf(cyan, Color.Transparent, mint, Color.Transparent)),
                startAngle = 0f,
                sweepAngle = 220f,
                useCenter = false,
                topLeft = Offset(c.x - r * 1.55f, c.y - r * 1.55f),
                size = androidx.compose.ui.geometry.Size(r * 3.1f, r * 3.1f),
                style = Stroke(width = 3.dp.toPx()),
                alpha = 0.75f,
            )
            drawArc(
                brush = Brush.sweepGradient(listOf(violet, Color.Transparent, cyan, Color.Transparent)),
                startAngle = 40f,
                sweepAngle = 150f,
                useCenter = false,
                topLeft = Offset(c.x - r * 2.15f, c.y - r * 2.15f),
                size = androidx.compose.ui.geometry.Size(r * 4.3f, r * 4.3f),
                style = Stroke(width = 2.dp.toPx()),
                alpha = 0.55f,
            )
            for (i in 0 until 6) {
                val a = Math.toRadians((i * 60f).toDouble())
                val rr = r * 1.55f
                drawCircle(
                    color = if (i % 2 == 0) mint else cyan,
                    radius = (3.5f + i * 0.3f).dp.toPx(),
                    center = Offset(c.x + (Math.cos(a) * rr).toFloat(), c.y + (Math.sin(a) * rr).toFloat()),
                    alpha = 0.85f,
                )
            }
        }
    }
}
