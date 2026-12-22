package me.weishu.kernelsu.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import me.weishu.kernelsu.ui.webui.MonetColorsProvider

@Composable
fun MaterialKernelSUTheme(
    appSettings: AppSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && systemDarkTheme)
    val amoledMode = appSettings.colorMode.isAmoled
    val dynamicColor = appSettings.keyColor == 0

    val colorScheme = rememberKernelSUColorScheme(
        seedColor = if (dynamicColor) Color.Unspecified else Color(appSettings.keyColor),
        isDark = darkTheme,
        isAmoled = amoledMode,
        paletteStyle = appSettings.paletteStyle,
        colorSpec = appSettings.colorSpec,
    )

    LaunchedEffect(darkTheme) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !darkTheme
            isAppearanceLightNavigationBars = !darkTheme
        }
    }

    val animatedColorScheme = colorScheme.animateAsState()
    // Material 模式与 Miuix 极光主页统一底色：卡片半透明，透出同一套极光背景。
    val auroraSurface = if (darkTheme) Color(0xFF0B1C26) else Color(0xFFF3F8FC)
    val auroraScheme = animatedColorScheme.copy(
        background = auroraSurface,
        surface = auroraSurface,
        surfaceContainerLowest = auroraSurface.copy(alpha = 0.88f),
        surfaceContainerLow = auroraSurface.copy(alpha = 0.84f),
        surfaceContainer = auroraSurface.copy(alpha = 0.74f),
        surfaceContainerHigh = auroraSurface.copy(alpha = 0.80f),
        surfaceContainerHighest = auroraSurface.copy(alpha = 0.88f),
        primary = if (darkTheme) Color(0xFF7CE8C4) else Color(0xFF159C7C),
        secondary = Color(0xFF58CDE4),
        tertiary = Color(0xFF8E9CFF),
    )

    MaterialExpressiveTheme(
        colorScheme = auroraScheme,
        motionScheme = MotionScheme.expressive(),
        typography = Typography,
        content = {
            MonetColorsProvider.UpdateCss(colorScheme)
            content()
        }
    )
}
