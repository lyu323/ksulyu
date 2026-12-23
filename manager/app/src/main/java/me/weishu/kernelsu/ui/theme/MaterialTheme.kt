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
import me.weishu.kernelsu.ui.component.aurora.AuroraBackgroundPrefs
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.auroraLiquidGlassTint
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
    val auroraSurface = auroraLiquidGlassTint(darkTheme)
    val containerAlpha = AuroraBackgroundPrefs.containerAlpha()
    val nf = AuroraBackgroundPrefs.themeAlphaFactor()
    val auroraScheme = animatedColorScheme.copy(
        // 背景必须透明：壁纸由根层绘制，实色 background 会把自定义图片整片盖住
        background = Color.Transparent,
        surface = auroraSurface.copy(alpha = (containerAlpha * 0.72f).coerceAtMost(0.72f)),
        surfaceContainerLowest = auroraSurface.copy(alpha = (containerAlpha + 0.12f).coerceAtMost(0.72f)),
        surfaceContainerLow = auroraSurface.copy(alpha = (containerAlpha + 0.06f).coerceAtMost(0.72f)),
        surfaceContainer = auroraSurface.copy(alpha = containerAlpha),
        surfaceContainerHigh = auroraSurface.copy(alpha = (containerAlpha + 0.05f).coerceAtMost(0.72f)),
        surfaceContainerHighest = auroraSurface.copy(alpha = (containerAlpha + 0.12f).coerceAtMost(0.72f)),
        // 卡片底色跟随玻璃效果主题：薄薄一层染色玻璃，不再加不透明白
        surfaceBright = auroraLiquidGlassTint(darkTheme).copy(
            alpha = containerAlpha.coerceAtLeast(0.16f).coerceAtMost(0.60f)
        ),
        primary = AuroraBackgroundPrefs.primaryColor(darkTheme),
        secondary = AuroraBackgroundPrefs.accentColor(),
        tertiary = Color(0xFF8E9CFF),
    )

    MaterialExpressiveTheme(
        colorScheme = if (AuroraUiStyle.isNative) {
            // 原生界面保留系统标准配色，但底与卡片半透明，
            // 让框架根层的自定义背景图片透出来；二级页面仍有 opaquePage 背板。
            val nativeSurface = auroraLiquidGlassTint(darkTheme)
            animatedColorScheme.copy(
                background = Color.Transparent,
                surface = Color.Transparent,
                surfaceContainerLowest = nativeSurface.copy(alpha = (0.38f * nf).coerceAtMost(0.72f)),
                surfaceContainerLow = nativeSurface.copy(alpha = (0.30f * nf).coerceAtMost(0.72f)),
                surfaceContainer = nativeSurface.copy(alpha = (0.24f * nf).coerceAtMost(0.72f)),
                surfaceContainerHigh = nativeSurface.copy(alpha = (0.30f * nf).coerceAtMost(0.72f)),
                surfaceContainerHighest = nativeSurface.copy(alpha = (0.36f * nf).coerceAtMost(0.72f)),
                surfaceBright = nativeSurface.copy(alpha = (0.32f * nf).coerceAtMost(0.72f)),
                primary = AuroraBackgroundPrefs.primaryColor(darkTheme),
            )
        } else auroraScheme,
        motionScheme = MotionScheme.expressive(),
        typography = Typography,
        content = {
            MonetColorsProvider.UpdateCss(colorScheme)
            content()
        }
    )
}
