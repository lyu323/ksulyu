package me.weishu.kernelsu.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowInsetsControllerCompat
import com.materialkolor.dynamiccolor.ColorSpec
import me.weishu.kernelsu.ui.component.aurora.AuroraBackgroundPrefs
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.auroraLiquidGlassColor
import me.weishu.kernelsu.ui.component.aurora.auroraLiquidGlassTint
import me.weishu.kernelsu.ui.webui.MonetColorsProvider
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

@Composable
fun MiuixKernelSUTheme(
    appSettings: AppSettings,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDarkTheme = isSystemInDarkTheme()
    val darkTheme = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && systemDarkTheme)
    val controller = rememberMiuixThemeController(appSettings, darkTheme)

    MiuixTheme(
        controller = controller,
        content = {
            LaunchedEffect(darkTheme) {
                val window = (context as? Activity)?.window ?: return@LaunchedEffect
                WindowInsetsControllerCompat(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
            val colors = MiuixTheme.colorScheme
            val pureBlack = appSettings.miuixPureBlack && appSettings.colorMode.isMonet && darkTheme
            // Aurora glass: 让所有 Miuix 卡片半透明，极光背景可透出，
            // 首页/设置/超级用户/模块四个页面视觉统一。
            // 染色玻璃而非纯白：浅色模式下不再出现刺眼的白框
            val auroraGlass = auroraLiquidGlassTint(darkTheme).copy(alpha = AuroraBackgroundPrefs.surfaceAlpha(darkTheme))
            val nf = AuroraBackgroundPrefs.themeAlphaFactor()
            val liquid = auroraLiquidGlassColor()
            val themedColors = when {
                pureBlack -> colors.withPureBlackBackground()
                AuroraUiStyle.isNewFrame -> colors.copy(
                    // 壁纸由框架根层 AuroraPageBackdrop 绘制，background 必须接近实色：
                    // 否则 NavDisplay 前后两页叠加时下层文字会透上来造成"字重叠"。
                    // 壁纸（含自定义图片）由框架根层绘制：background 必须透明，
                    // 卡片也半透明；二级页面已有 opaquePage 背板，不会字重叠。
                    background = Color.Transparent,
                    surface = liquid.copy(alpha = (liquid.alpha * nf).coerceAtMost(0.72f)),
                )
                else -> colors.copy(surface = if (AuroraBackgroundPrefs.glassEffect == 0) auroraGlass else liquid, primary = AuroraBackgroundPrefs.accentColor())
            }
            MiuixTheme(colors = themedColors) {
                MonetColorsProvider.UpdateCss()
                content()
            }
        }
    )
}

@Composable
internal fun rememberMiuixThemeController(appSettings: AppSettings, darkTheme: Boolean): ThemeController {
    val context = LocalContext.current
    val seed = when {
        appSettings.keyColor != 0 -> Color(appSettings.keyColor)
        appSettings.colorMode.isMonet ->
            (if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)).primary
        else -> null
    }
    return remember(appSettings, darkTheme, seed) {
        ThemeController(
            colorSchemeMode = when (appSettings.colorMode) {
                ColorMode.SYSTEM -> ColorSchemeMode.System
                ColorMode.LIGHT -> ColorSchemeMode.Light
                ColorMode.DARK -> ColorSchemeMode.Dark
                ColorMode.MONET_SYSTEM -> ColorSchemeMode.MonetSystem
                ColorMode.MONET_LIGHT -> ColorSchemeMode.MonetLight
                ColorMode.MONET_DARK, ColorMode.DARK_AMOLED -> ColorSchemeMode.MonetDark
            },
            keyColor = seed,
            isDark = darkTheme,
            paletteStyle = ThemePaletteStyle.valueOf(appSettings.paletteStyle.name),
            colorSpec = if (appSettings.colorSpec.effectiveFor(appSettings.paletteStyle) == ColorSpec.SpecVersion.SPEC_2025) {
                ThemeColorSpec.Spec2025
            } else {
                ThemeColorSpec.Spec2021
            },
        )
    }
}

internal fun Colors.withPureBlackBackground(): Colors = copy(background = Color.Black, surface = Color.Black)
