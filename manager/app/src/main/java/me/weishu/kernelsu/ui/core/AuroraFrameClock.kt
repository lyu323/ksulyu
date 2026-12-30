package me.weishu.kernelsu.ui.core

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.PI

/**
 * 统一动画时钟：所有启动动画 / 页面动效的相位在 **draw / graphicsLayer 阶段**
 * 读取 Rust 单调时钟，不订阅 Compose 的每帧 State，因此零重组。
 *
 * 旧路径 `val t by animateFloatAsState(...)` 在组合阶段解包，N 个字符 = N 次每帧重组；
 * 新路径把 State<Float> 传进 graphicsLayer { t.value }，或直接由本时钟算相位。
 */
fun auroraPhaseNanos(): Long = try {
    AuroraCore.nativeClockNanos()
} catch (_: UnsatisfiedLinkError) {
    System.nanoTime()
}

fun auroraPhaseSeconds(): Double = auroraPhaseNanos() / 1_000_000_000.0

/** 标准周期相位 0..1，period 秒；整数倍周期保证循环首尾连续。 */
fun auroraCycle(periodSeconds: Double): Double {
    if (periodSeconds <= 0.0) return 0.0
    return (auroraPhaseSeconds() / periodSeconds) % 1.0
}

/** 濒死心跳包络：双搏动后拉平，替代匀速呼吸（与绝望深渊动画共用）。 */
fun auroraHeartbeat(periodSeconds: Double = 2.4): Double {
    val p = auroraCycle(periodSeconds)
    val a = kotlin.math.exp(-((p - 0.10) * (p - 0.10)) / 0.0016)
    val b = 0.65 * kotlin.math.exp(-((p - 0.26) * (p - 0.26)) / 0.0025)
    return (a + b).coerceIn(0.0, 1.0)
}

/** 硬件层动画 Modifier：lambda 在 layer 失效阶段求值，不触发重组。 */
fun Modifier.auroraLayer(perfMode: Boolean = false, block: (Double) -> Unit): Modifier =
    if (perfMode) this else graphicsLayer { block(auroraPhaseSeconds()) }

/** draw 阶段可用的统一相位（DrawScope 扩展，方便 12 套动画共用）。 */
fun DrawScope.auroraAngle(speed: Double = 1.0): Double =
    2.0 * PI * auroraCycle(1.0 / speed.coerceAtLeast(0.01))
