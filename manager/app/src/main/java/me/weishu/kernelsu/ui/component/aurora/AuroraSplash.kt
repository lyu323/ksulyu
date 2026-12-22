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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** 全新启动动画：极光底色 + 双环旋转 + 光点脉冲 + 品牌字浮现，约 1.3 秒后淡出。 */
@Composable
fun AuroraSplashOverlay() {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(1250)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(420)),
    ) {
        val dark = isInDarkTheme()
        val transition = rememberInfiniteTransition(label = "aurora-splash")
        val spin by transition.animateFloat(
            initialValue = 0f, targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
            label = "spin",
        )
        val pulse by transition.animateFloat(
            initialValue = 0.65f, targetValue = 1.15f,
            animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
            label = "pulse",
        )
        val reveal by animateFloatAsState(
            targetValue = if (visible) 1f else 0f,
            animationSpec = tween(700),
            label = "reveal",
        )
        val mint = Color(0xFF43D9A3)
        val cyan = Color(0xFF58CDE4)
        val violet = Color(0xFF8E9CFF)
        Box(modifier = Modifier.fillMaxSize()) {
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
                val r = s.minDimension * 0.19f * pulse * reveal
                drawCircle(
                    brush = Brush.sweepGradient(listOf(mint, cyan, violet, mint), center = c),
                    radius = r,
                    center = c,
                    style = Stroke(width = 7.dp.toPx()),
                    alpha = 0.92f * reveal,
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(cyan, Color.Transparent, mint, Color.Transparent)),
                    startAngle = spin,
                    sweepAngle = 220f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 1.55f, c.y - r * 1.55f),
                    size = androidx.compose.ui.geometry.Size(r * 3.1f, r * 3.1f),
                    style = Stroke(width = 3.dp.toPx()),
                    alpha = 0.75f * reveal,
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(violet, Color.Transparent, cyan, Color.Transparent)),
                    startAngle = -spin * 0.7f,
                    sweepAngle = 150f,
                    useCenter = false,
                    topLeft = Offset(c.x - r * 2.15f, c.y - r * 2.15f),
                    size = androidx.compose.ui.geometry.Size(r * 4.3f, r * 4.3f),
                    style = Stroke(width = 2.dp.toPx()),
                    alpha = 0.55f * reveal,
                )
                for (i in 0 until 6) {
                    val a = Math.toRadians((spin + i * 60f).toDouble())
                    val rr = r * 1.55f
                    drawCircle(
                        color = if (i % 2 == 0) mint else cyan,
                        radius = (3.5f + i * 0.3f).dp.toPx() * reveal,
                        center = Offset(c.x + (Math.cos(a) * rr).toFloat(), c.y + (Math.sin(a) * rr).toFloat()),
                        alpha = 0.85f * reveal,
                    )
                }
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "KernelSU",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Light,
                    color = colorScheme.onSurface.copy(alpha = reveal),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "A U R O R A",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = cyan.copy(alpha = reveal),
                )
            }
            Column(
                modifier = Modifier.align(Alignment.BottomCenter),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "INITIALIZING AURORA CORE",
                    fontSize = 11.sp,
                    color = colorScheme.onSurfaceVariantSummary.copy(alpha = reveal * 0.8f),
                )
                Spacer(Modifier.height(64.dp))
            }
        }
    }
}
