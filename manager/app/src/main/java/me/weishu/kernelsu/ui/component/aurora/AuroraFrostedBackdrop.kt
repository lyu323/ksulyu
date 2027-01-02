package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/**
 * 执行 / 刷入 / 脚本输出等覆盖页专用：不透明纯色底（已移除光斑 / 柔光 / 蒙层）。
 * 解决原先玻璃页过度透明、下方模块页内容穿透的问题。
 */
@Composable
fun AuroraFrostedBackdrop(modifier: Modifier = Modifier) {
    val dark = isInDarkTheme()
    val base = if (dark) Color(0xFF0A1620) else Color(0xFFF3F8FC)
    Box(modifier = modifier.background(base))
}
