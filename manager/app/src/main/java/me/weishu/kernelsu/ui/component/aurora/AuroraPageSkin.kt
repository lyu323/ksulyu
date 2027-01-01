package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/**
 * 文字显示参数：颜色模式 / 字号 / 强度。用 Compose 可观察状态驱动，
 * Aurora 自研卡片即时重绘；框架原生页面（Miuix / Material）仍跟随系统主题。
 */
object AuroraTextPrefs {
    private const val PREFS = "settings"
    private const val KEY_MODE = "aurora_text_mode"
    private const val KEY_SCALE = "aurora_text_scale"
    private const val KEY_STRENGTH = "aurora_text_strength"
    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val modeState = mutableIntStateOf(prefs.getInt(KEY_MODE, 0))
    private val scaleState = mutableIntStateOf(prefs.getInt(KEY_SCALE, 1))
    private val strengthState = mutableIntStateOf(prefs.getInt(KEY_STRENGTH, 0))

    /** 0 自动 / 1 亮字 / 2 暗字 / 3 高对比。 */
    var mode: Int
        get() = modeState.intValue
        set(v) { modeState.intValue = v.coerceIn(0, 3); prefs.edit().putInt(KEY_MODE, mode).apply() }
    /** 0 小 / 1 标准 / 2 大。 */
    var scale: Int
        get() = scaleState.intValue
        set(v) { scaleState.intValue = v.coerceIn(0, 2); prefs.edit().putInt(KEY_SCALE, scale).apply() }
    /** 0 标准 / 1 增强 / 2 极强：提高次级文字不透明度。 */
    var strength: Int
        get() = strengthState.intValue
        set(v) { strengthState.intValue = v.coerceIn(0, 2); prefs.edit().putInt(KEY_STRENGTH, strength).apply() }

    val LIGHT = Color(0xFFF4F9FF)
    val DARK = Color(0xFF14222E)

    @Composable
    fun fg(): Color {
        val auto = isInDarkTheme()
        return when (modeState.intValue) {
            1 -> LIGHT
            2 -> DARK
            3 -> if (auto) Color.White else Color(0xFF08121A)
            else -> if (auto) LIGHT else DARK
        }
    }

    @Composable
    fun sub(alpha: Float): Color {
        val boost = when (strengthState.intValue) { 1 -> 1.25f; 2 -> 1.42f; else -> 1.10f }
        return fg().copy(alpha = (alpha * boost).coerceAtMost(1f))
    }

    fun factor(): Float = when (scaleState.intValue) { 0 -> 0.92f; 2 -> 1.12f; else -> 1f }

    @Composable
    fun fs(base: Float): TextUnit = (base * factor()).sp
}

/**
 * 主题感知的强调「墨色」：深色主题用亮薄荷 / 亮青 / 琥珀，
 * 浅色主题自动换成同色系深色，保证在浅色玻璃与自定义壁纸上仍有足够对比度。
 */
@Composable
fun auroraAccentInk(): Color = if (isInDarkTheme()) Color(0xFF43D9A3) else Color(0xFF0B7757)

@Composable
fun auroraCyanInk(): Color = if (isInDarkTheme()) Color(0xFF58CDE4) else Color(0xFF0A6385)

@Composable
fun auroraAmberInk(): Color = if (isInDarkTheme()) Color(0xFFFFB454) else Color(0xFF935200)

/** 给 Aurora 自研卡片的次级文字蒙一层可读底色板，避免自定义壁纸把字吃掉。 */
@Composable
fun auroraReadablePanel(): Brush {
    val dark = isInDarkTheme()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    val base = if (dark) Color(0xFF0A1420) else Color(0xFFE4EFF6)
    val tint = AuroraBackgroundPrefs.accentColor()
    return Brush.verticalGradient(
        listOf(
            base.copy(alpha = (0.52f * f).coerceIn(0.42f, 0.66f)),
            tint.copy(alpha = (0.045f * f).coerceIn(0.02f, 0.08f)),
            base.copy(alpha = (0.62f * f).coerceIn(0.48f, 0.76f)),
        )
    )
}

/** 外观偏好：写入与主设置同一份 SharedPreferences，全 App 页面即时共享。 */
object AuroraBackgroundPrefs {
    private const val PREFS = "settings"
    private const val KEY_STYLE = "aurora_bg_style"
    private const val KEY_IMAGE = "aurora_bg_image"
    private const val KEY_DIM = "aurora_bg_dim"
    private const val KEY_GLASS = "aurora_glass"
    private const val KEY_MOTION = "aurora_bg_motion"
    private const val KEY_SPLASH = "aurora_splash_style"
    private const val KEY_ACCENT = "aurora_accent"
    private const val KEY_BACKDROP = "aurora_backdrop"
    private const val KEY_GLASS_EFFECT = "aurora_glass_effect"
    private const val KEY_PERF = "aurora_perf_mode"
    private const val KEY_TRANSLUCENT = "aurora_translucent_glass"
    /** 玻璃雾感：0 轻 / 1 标准（默认）/ 2 强，控制自定义背景的模糊与柔和遮盖。 */
    private const val KEY_FROST = "aurora_frost"
    private const val KEY_TEXT_MODE = "aurora_text_mode"
    private const val KEY_TEXT_SCALE = "aurora_text_scale"
    private const val KEY_TEXT_STRENGTH = "aurora_text_strength"

    const val STYLE_AURORA = 0
    const val STYLE_MINT = 1
    const val STYLE_OCEAN = 2
    const val STYLE_VIOLET = 3
    const val STYLE_IMAGE = 4
    const val STYLE_SAKURA = 5
    const val STYLE_AMBER = 6
    const val STYLE_NIGHT = 7
    const val STYLE_LIME = 8
    const val STYLE_ROSE = 9
    const val STYLE_GLACIER = 10
    const val STYLE_MIST = 11
    const val STYLE_CORAL = 12
    const val STYLE_FOREST = 13
    const val STYLE_ASTRA = 14
    const val STYLE_SILVER = 15

    const val PRESET_CUSTOM = 8

    const val SPLASH_RINGS = 0
    const val SPLASH_STARWAY = 1
    const val SPLASH_PULSE = 2
    const val SPLASH_VORTEX = 3
    const val SPLASH_GRID = 4
    const val SPLASH_ORBIT = 5
    const val SPLASH_BUTTERFLY = 6
    const val SPLASH_PRISM = 7
    const val SPLASH_TIDE = 8
    const val SPLASH_BLOOM = 9
    /** 绝望深渊：暗红裂隙 + 破碎星环 + 下坠灰烬 + 底部渐变标语。 */
    const val SPLASH_DESPAIR = 10
    /** 新星：白热核心 + 六色衍射环 + 合并绘制的星尘与冲击波。 */
    const val SPLASH_NOVA = 11

    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val styleState = mutableIntStateOf(prefs.getInt(KEY_STYLE, STYLE_AURORA))
    private val imageState = mutableStateOf(prefs.getString(KEY_IMAGE, "") ?: "")
    private val dimState = mutableIntStateOf(prefs.getInt(KEY_DIM, 18))
    private val glassState = mutableIntStateOf(prefs.getInt(KEY_GLASS, 0))
    private val motionState = mutableStateOf(prefs.getBoolean(KEY_MOTION, true))
    // 绝望深渊为本项目的默认启动动画；老版本已存过偏好时做一次性迁移。
    private val splashState = mutableIntStateOf(run {
        if (!prefs.getBoolean("splash_default_despair_v24", false)) {
            prefs.edit().putBoolean("splash_default_despair_v24", true)
                .putInt(KEY_SPLASH, SPLASH_DESPAIR).apply()
            SPLASH_DESPAIR
        } else {
            prefs.getInt(KEY_SPLASH, SPLASH_DESPAIR)
        }
    })
    private val accentState = mutableIntStateOf(prefs.getInt(KEY_ACCENT, 0))
    /** 0 柔和 / 1 清晰（默认） / 2 极致：控制各层遮盖壁纸的强度。 */
    private val backdropState = mutableIntStateOf(prefs.getInt(KEY_BACKDROP, 1))
    /** 0 水晶 / 1 雾面 / 2 液态 / 3 彩玻：玻璃卡材质。 */
    private val glassEffectState = mutableIntStateOf(prefs.getInt(KEY_GLASS_EFFECT, 0))
    /** 性能模式：跳过背景漂移与真实高斯模糊，低配机优先流畅。 */
    private val perfModeState = mutableStateOf(prefs.getBoolean(KEY_PERF, false))
    /** 全局通透玻璃：所有 UI 风格共用低不透明染色玻璃，去掉实白卡片框。 */
    private val translucentState = mutableStateOf(prefs.getBoolean(KEY_TRANSLUCENT, true))
    private val frostState = mutableIntStateOf(prefs.getInt(KEY_FROST, 1))
    private val textModeState = mutableIntStateOf(prefs.getInt(KEY_TEXT_MODE, 0))
    private val textScaleState = mutableIntStateOf(prefs.getInt(KEY_TEXT_SCALE, 1))
    private val textStrengthState = mutableIntStateOf(prefs.getInt(KEY_TEXT_STRENGTH, 0))

    private fun int(key: String, state: androidx.compose.runtime.MutableIntState, value: Int) {
        state.intValue = value
        prefs.edit().putInt(key, value).apply()
    }

    /** Compose 可观察：设置页改动后所有页面立即重组。 */
    var style: Int
        get() = styleState.intValue
        set(value) = int(KEY_STYLE, styleState, value)

    var imageUri: String
        get() = imageState.value
        set(value) {
            imageState.value = value
            prefs.edit().putString(KEY_IMAGE, value).apply()
        }

    var dim: Int
        get() = dimState.intValue
        set(value) = int(KEY_DIM, dimState, value)

    /** 0 通透 / 1 标准 / 2 柔和。 */
    var glass: Int
        get() = glassState.intValue
        set(value) = int(KEY_GLASS, glassState, value)

    var motion: Boolean
        get() = motionState.value
        set(value) {
            motionState.value = value
            prefs.edit().putBoolean(KEY_MOTION, value).apply()
        }

    var splashStyle: Int
        get() = splashState.intValue
        set(value) = int(KEY_SPLASH, splashState, value)

    /** 背景可见度：0 柔和 / 1 清晰 / 2 极致。 */
    var backdrop: Int
        get() = backdropState.intValue
        set(value) = int(KEY_BACKDROP, backdropState, value)

    /** 玻璃效果：0 水晶 / 1 雾面 / 2 液态 / 3 彩玻。 */
    var glassEffect: Int
        get() = glassEffectState.intValue
        set(value) = int(KEY_GLASS_EFFECT, glassEffectState, value)

    /** 全局通透玻璃：所有界面风格都像自定义壁纸页一样透出背景，无实白卡片框。 */
    var translucentGlass: Boolean
        get() = translucentState.value
        set(value) {
            translucentState.value = value
            prefs.edit().putBoolean(KEY_TRANSLUCENT, value).apply()
        }

    /** 性能模式：关掉背景漂移、薄雾模糊与玻璃高光，换取稳定帧率。 */
    var perfMode: Boolean
        get() = perfModeState.value
        set(value) {
            perfModeState.value = value
            prefs.edit().putBoolean(KEY_PERF, value).apply()
        }

    /** 玻璃雾感：0 轻 / 1 标准 / 2 强。 */
    var frost: Int
        get() = frostState.intValue
        set(value) = int(KEY_FROST, frostState, value.coerceIn(0, 2))

    /** 自定义图片的高斯模糊半径；性能模式返回 0 交给纯蒙层。 */
    fun frostBlurDp(): Float = if (perfMode) 0f else when (frost) { 0 -> 8f; 2 -> 26f; else -> 16f }
    /** 模糊底之上保留多少清晰图，越低越像隔着一层磨砂玻璃。 */
    fun frostClarity(): Float = when (frost) { 0 -> 0.78f; 2 -> 0.34f; else -> 0.56f }
    /** 中性玻璃蒙层强度，抑制浅色壁纸刺眼高光。 */
    fun frostVeil(): Float = when (frost) { 0 -> 0.10f; 2 -> 0.26f; else -> 0.17f }

    /** 框架外壳 / 内容框遮盖系数：越小越能看清自定义背景。 */
    fun frameAlphaFactor(): Float = when (backdrop) {
        0 -> if (translucentGlass) 0.72f else 1.0f
        2 -> 0.42f
        else -> if (translucentGlass) 0.52f else 0.64f
    }

    /** 玻璃卡底色系数。 */
    fun glassAlphaFactor(): Float = when (backdrop) {
        0 -> 1.15f
        2 -> 0.62f
        else -> 0.85f
    }

    /** 主题 surface 系数。 */
    fun themeAlphaFactor(): Float = when (backdrop) {
        0 -> 1.40f
        2 -> 0.72f
        else -> 1.0f
    }

    /** 全屏壁纸柔化遮罩强度。 */
    fun wallpaperVeil(): Float = when (backdrop) {
        0 -> 0.060f
        2 -> 0.0f
        else -> 0.020f
    }

    /** 0 薄荷 / 1 青蓝 / 2 紫罗兰 / 3 樱粉。 */
    var accent: Int
        get() = accentState.intValue
        set(value) = int(KEY_ACCENT, accentState, value)

    fun accentColor(): Color = when (accent) {
        1 -> Color(0xFF58CDE4)
        2 -> Color(0xFF8E9CFF)
        3 -> Color(0xFFFF8FB1)
        else -> Color(0xFF43D9A3)
    }

    fun primaryColor(dark: Boolean): Color = when (accent) {
        1 -> if (dark) Color(0xFF7BE0F0) else Color(0xFF0E86A3)
        2 -> if (dark) Color(0xFFA9B4FF) else Color(0xFF4A55B8)
        3 -> if (dark) Color(0xFFFFAFC7) else Color(0xFFB44C73)
        else -> if (dark) Color(0xFF7CE8C4) else Color(0xFF159C7C)
    }

    private data class Preset(
        val style: Int, val glass: Int, val accent: Int, val splash: Int, val motion: Boolean
    )

    private val presets = listOf(
        Preset(STYLE_AURORA, 0, 0, SPLASH_RINGS, true),      // 极光默认
        Preset(STYLE_SAKURA, 2, 3, SPLASH_PULSE, true),      // 樱粉柔光
        Preset(STYLE_NIGHT, 0, 1, SPLASH_STARWAY, true),     // 极夜通透
        Preset(STYLE_AMBER, 1, 2, SPLASH_RINGS, false),      // 琥珀标准
        Preset(STYLE_ROSE, 0, 3, SPLASH_BLOOM, true),        // 玫瑰绽放
        Preset(STYLE_GLACIER, 1, 1, SPLASH_TIDE, true),      // 冰川潮汐
        Preset(STYLE_CORAL, 0, 3, SPLASH_PRISM, true),       // 珊瑚棱光
        Preset(STYLE_ASTRA, 2, 1, SPLASH_BLOOM, true),       // 星海绽放
    )

    /** 当前偏好若与某方案完全一致则返回其下标，否则为「自定义」。 */
    fun currentPreset(): Int {
        val now = Preset(style, glass, accent, splashStyle, motion)
        val i = presets.indexOf(now)
        return if (i < 0) PRESET_CUSTOM else i
    }

    fun applyPreset(index: Int) {
        val p = presets.getOrNull(index) ?: return
        style = p.style
        glass = p.glass
        accent = p.accent
        splashStyle = p.splash
        motion = p.motion
    }

    /** Miuix 卡片底色透明度：通透玻璃下所有档位都压到薄薄一层染色玻璃。 */
    fun surfaceAlpha(dark: Boolean): Float {
        if (!translucentGlass) return (when (glass) {
            1 -> if (dark) 0.10f else 0.70f
            2 -> if (dark) 0.15f else 0.84f
            else -> if (dark) 0.075f else 0.52f
        } * themeAlphaFactor()).coerceAtMost(0.92f)
        return (when (glass) {
            1 -> if (dark) 0.09f else 0.26f
            2 -> if (dark) 0.13f else 0.34f
            else -> if (dark) 0.06f else 0.20f
        } * themeAlphaFactor()).coerceAtMost(0.72f)
    }

    /** Material surfaceContainer 透明度：与 Miuix 卡片同档，避免两套风格一边白一边透。 */
    fun containerAlpha(): Float {
        if (!translucentGlass) return (when (glass) {
            1 -> 0.74f
            2 -> 0.88f
            else -> 0.56f
        } * themeAlphaFactor()).coerceAtMost(0.92f)
        return (when (glass) {
            1 -> 0.34f
            2 -> 0.44f
            else -> 0.26f
        } * themeAlphaFactor()).coerceAtMost(0.72f)
    }
}

private data class AuroraPalette(
    val base: Color,
    val a: Color,
    val b: Color,
    val c: Color,
)

private fun palette(style: Int, dark: Boolean): AuroraPalette = when (style) {
    AuroraBackgroundPrefs.STYLE_MINT -> if (dark) AuroraPalette(
        Color(0xFF061A16), Color(0xFF0E8A68), Color(0xFF2F6B8A), Color(0xFF1F5C4A)
    ) else AuroraPalette(
        Color(0xFFEEFAF5), Color(0xFF8BE7C1), Color(0xFFB7E8F5), Color(0xFFFFE7C4)
    )
    AuroraBackgroundPrefs.STYLE_OCEAN -> if (dark) AuroraPalette(
        Color(0xFF04111E), Color(0xFF0A5C8A), Color(0xFF123A78), Color(0xFF3B2C6B)
    ) else AuroraPalette(
        Color(0xFFEDF5FD), Color(0xFF8FC9F5), Color(0xFFB9CBFF), Color(0xFF9FE6E2)
    )
    AuroraBackgroundPrefs.STYLE_VIOLET -> if (dark) AuroraPalette(
        Color(0xFF120A20), Color(0xFF6A3CA0), Color(0xFF3C3C8E), Color(0xFF9B4A78)
    ) else AuroraPalette(
        Color(0xFFF6F0FC), Color(0xFFD3B8FF), Color(0xFFB7C8FF), Color(0xFFFFD4E4)
    )
    AuroraBackgroundPrefs.STYLE_SAKURA -> if (dark) AuroraPalette(
        Color(0xFF1B0C18), Color(0xFFB4497A), Color(0xFF6A3C8E), Color(0xFF8A4A6A)
    ) else AuroraPalette(
        Color(0xFFFEF4F7), Color(0xFFFFC2D6), Color(0xFFDCC6FF), Color(0xFFFFE2C0)
    )
    AuroraBackgroundPrefs.STYLE_AMBER -> if (dark) AuroraPalette(
        Color(0xFF1C1006), Color(0xFFB87528), Color(0xFF8A4A2C), Color(0xFF5A4A8A)
    ) else AuroraPalette(
        Color(0xFFFDF6EC), Color(0xFFFFCC8F), Color(0xFFFFB3A7), Color(0xFFBFE2D8)
    )
    AuroraBackgroundPrefs.STYLE_NIGHT -> if (dark) AuroraPalette(
        Color(0xFF04070F), Color(0xFF123A72), Color(0xFF1F2A63), Color(0xFF0E5A6E)
    ) else AuroraPalette(
        Color(0xFFEFF3FB), Color(0xFFA8BDF0), Color(0xFFB9C9F5), Color(0xFF9BD7E0)
    )
    AuroraBackgroundPrefs.STYLE_LIME -> if (dark) AuroraPalette(
        Color(0xFF0A160C), Color(0xFF3E8A3A), Color(0xFF0E7A72), Color(0xFF6A8A2C)
    ) else AuroraPalette(
        Color(0xFFF2F9EC), Color(0xFFC6E9A0), Color(0xFFA8E6D2), Color(0xFFE8EFA8)
    )
    AuroraBackgroundPrefs.STYLE_ROSE -> if (dark) AuroraPalette(
        Color(0xFF1B0A12), Color(0xFFA83C68), Color(0xFF6B3A86), Color(0xFFB05A48)
    ) else AuroraPalette(
        Color(0xFFFDF1F4), Color(0xFFFFB6C8), Color(0xFFD9BEF5), Color(0xFFFFD9B0)
    )
    AuroraBackgroundPrefs.STYLE_GLACIER -> if (dark) AuroraPalette(
        Color(0xFF04141A), Color(0xFF0B7A8C), Color(0xFF1B4C86), Color(0xFF2F8E86)
    ) else AuroraPalette(
        Color(0xFFEDFAFC), Color(0xFF9BE6EC), Color(0xFFB4D8FF), Color(0xFFC8F2DE)
    )
    AuroraBackgroundPrefs.STYLE_CORAL -> if (dark) AuroraPalette(
        Color(0xFF1A0C0C), Color(0xFFB05636), Color(0xFF8A3C62), Color(0xFFA87A2C)
    ) else AuroraPalette(
        Color(0xFFFEF3EE), Color(0xFFFFC0A0), Color(0xFFFFC9DC), Color(0xFFFFE3AE)
    )
    AuroraBackgroundPrefs.STYLE_FOREST -> if (dark) AuroraPalette(
        Color(0xFF07140E), Color(0xFF1E7A52), Color(0xFF1B6A6A), Color(0xFF4A7A32)
    ) else AuroraPalette(
        Color(0xFFEFF8EE), Color(0xFFA6E3B8), Color(0xFFAEE3DA), Color(0xFFDCE9A8)
    )
    AuroraBackgroundPrefs.STYLE_ASTRA -> if (dark) AuroraPalette(
        Color(0xFF070B1C), Color(0xFF2C4EA8), Color(0xFF5A3C9E), Color(0xFF1E7A8E)
    ) else AuroraPalette(
        Color(0xFFF0F2FD), Color(0xFFB4C4FF), Color(0xFFD3BCFF), Color(0xFFA8E4F0)
    )
    AuroraBackgroundPrefs.STYLE_SILVER -> if (dark) AuroraPalette(
        Color(0xFF0E1116), Color(0xFF44586A), Color(0xFF4A4A66), Color(0xFF3A625E)
    ) else AuroraPalette(
        Color(0xFFF5F7FA), Color(0xFFCDD8E2), Color(0xFFDAD8EC), Color(0xFFC8DEDA)
    )
    AuroraBackgroundPrefs.STYLE_MIST -> if (dark) AuroraPalette(
        Color(0xFF10141A), Color(0xFF3C5A72), Color(0xFF4A4A72), Color(0xFF2F6460)
    ) else AuroraPalette(
        Color(0xFFF4F7FA), Color(0xFFC3D6E4), Color(0xFFD6D2EC), Color(0xFFCBE2DC)
    )
    else -> if (dark) AuroraPalette(
        Color(0xFF08131C), Color(0xFF0D6C78), Color(0xFF3D3C8E), Color(0xFF7B3E68)
    ) else AuroraPalette(
        Color(0xFFF3F8FC), Color(0xFF8BE7E1), Color(0xFFB7C8FF), Color(0xFFFFD4B8)
    )
}

private fun DrawScope.drawAurora(p: AuroraPalette, alpha: Float, dark: Boolean, phase: Float) {
    drawRect(p.base)
    val s = this.size
    val alphaA = if (dark) alpha * 0.9f else alpha
    val wave = phase * 6.2831853f
    val dx = sin(wave) * 0.045f
    val dy = cos(wave * 0.8f) * 0.035f
    val c1 = Offset(s.width * (0.92f + dx), s.height * (0.04f + dy))
    val c2 = Offset(s.width * (0.02f - dx), s.height * (0.28f - dy))
    val c3 = Offset(s.width * (0.86f + dy), s.height * (0.78f + dx))
    drawCircle(
        brush = Brush.radialGradient(listOf(p.a.copy(alpha = alphaA), Color.Transparent), center = c1, radius = s.width * 0.95f),
        center = c1, radius = s.width * 0.95f,
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(p.b.copy(alpha = alphaA * 0.9f), Color.Transparent), center = c2, radius = s.width * 0.82f),
        center = c2, radius = s.width * 0.82f,
    )
    drawCircle(
        brush = Brush.radialGradient(listOf(p.c.copy(alpha = alphaA * 0.6f), Color.Transparent), center = c3, radius = s.width * 0.72f),
        center = c3, radius = s.width * 0.72f,
    )
    drawAuroraRibbons(p, phase, alphaA)
}

/** 极光缎带：三条贝塞尔光带，缓慢起伏，让背景有明确的极光纹理。 */
private fun DrawScope.drawAuroraRibbons(p: AuroraPalette, phase: Float, alpha: Float) {
    val s = size
    val wave = phase * 6.2831853f
    for (i in 0 until 3) {
        val y = s.height * (0.14f + i * 0.26f)
        val wobble = sin(wave + i * 1.7f) * s.height * 0.055f
        val path = androidx.compose.ui.graphics.Path().apply {
            moveTo(-s.width * 0.12f, y + wobble)
            quadraticBezierTo(
                s.width * 0.36f, y - s.height * 0.16f + wobble,
                s.width * 0.68f, y + s.height * 0.045f - wobble * 0.6f,
            )
            quadraticBezierTo(
                s.width * 0.92f, y + s.height * 0.16f + wobble,
                s.width * 1.12f, y + s.height * 0.02f - wobble,
            )
            lineTo(s.width * 1.12f, y + s.height * 0.20f - wobble)
            quadraticBezierTo(
                s.width * 0.60f, y + s.height * 0.28f + wobble,
                -s.width * 0.12f, y + s.height * 0.17f + wobble,
            )
            close()
        }
        val colors = when (i) {
            0 -> listOf(p.a.copy(alpha = alpha * 0.55f), p.b.copy(alpha = alpha * 0.22f), Color.Transparent)
            1 -> listOf(p.b.copy(alpha = alpha * 0.46f), p.c.copy(alpha = alpha * 0.20f), Color.Transparent)
            else -> listOf(p.c.copy(alpha = alpha * 0.40f), p.a.copy(alpha = alpha * 0.18f), Color.Transparent)
        }
        drawPath(path, Brush.linearGradient(colors, start = Offset(0f, y), end = Offset(s.width, y + s.height * 0.2f)))
    }
}

/** 自定义壁纸位图缓存：根层、薄雾副本、二级页背板共用一份解码结果。 */
private object AuroraImageCache {
    @Volatile private var cachedUri: String = ""
    @Volatile private var cachedBitmap: ImageBitmap? = null
    fun get(uri: String): ImageBitmap? = if (uri == cachedUri) cachedBitmap else null
    fun put(uri: String, bitmap: ImageBitmap?) {
        cachedUri = uri
        cachedBitmap = bitmap
    }
}

/**
 * 静态壁纸层：不注册任何无限动画。
 * 供薄雾模糊副本与二级页背板使用，避免同一屏出现多份每帧重绘的 Canvas。
 */
@Composable
fun AuroraStaticBackdrop(modifier: Modifier = Modifier, phase: Float = 0.34f) {
    val dark = isInDarkTheme()
    val style = AuroraBackgroundPrefs.style
    val uri = AuroraBackgroundPrefs.imageUri
    val dim = AuroraBackgroundPrefs.dim.coerceIn(0, 70) / 100f
    val p = palette(style, dark)
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = AuroraImageCache.get(uri), key1 = uri) {
        val cached = AuroraImageCache.get(uri)
        if (cached != null || uri.isEmpty()) {
            value = cached
        } else {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val u = android.net.Uri.parse(uri)
                    val dm = context.resources.displayMetrics
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    context.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                    var sample = 1
                    var w = bounds.outWidth
                    var h = bounds.outHeight
                    while (w > 0 && h > 0 && w / 2 >= dm.widthPixels && h / 2 >= dm.heightPixels) {
                        sample *= 2; w /= 2; h /= 2
                    }
                    context.contentResolver.openInputStream(u)?.use { stream ->
                        val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                        BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                    }
                }.getOrNull()
            }
            AuroraImageCache.put(uri, value)
        }
    }
    Box(modifier = modifier) {
        // 静态内容：无状态读取，Compose 只绘制一次并复用绘制指令
        Canvas(modifier = Modifier.matchParentSize()) {
            drawAurora(p, if (dark) 0.55f else 0.66f, dark, phase)
        }
        val currentBitmap = bitmap
        // v69：壁纸解码完成后在 IO 采样一次亮度 / 主色，全 App 界面读同一份适配结论
        androidx.compose.runtime.LaunchedEffect(currentBitmap, style) {
            AuroraWallpaperAdapt.sample(
                bitmap = currentBitmap,
                hasCustom = style == AuroraBackgroundPrefs.STYLE_IMAGE && uri.isNotBlank(),
            )
        }
        if (style == AuroraBackgroundPrefs.STYLE_IMAGE && currentBitmap != null) {
            val blurDp = AuroraBackgroundPrefs.frostBlurDp()
            if (blurDp > 0f) {
                // 模糊底：把所有细节先化开，得到"隔着一层玻璃"的柔和质感，不再直刺眼睛
                Image(
                    bitmap = currentBitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().blur(blurDp.dp),
                    contentScale = ContentScale.Crop,
                )
                // 清晰层：低不透明度叠回去，保留壁纸轮廓与主体，不会糊成一片
                Image(
                    bitmap = currentBitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize().graphicsLayer {
                        alpha = AuroraBackgroundPrefs.frostClarity()
                    },
                    contentScale = ContentScale.Crop,
                )
            } else {
                Image(
                    bitmap = currentBitmap,
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                )
            }
            val glassAlpha = (dim + AuroraBackgroundPrefs.frostVeil()).coerceAtMost(0.62f)
            Canvas(modifier = Modifier.matchParentSize()) {
                // 中性深蓝玻璃蒙层：竖向渐变，上浅下深，文字仍可读
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Color(0xFF0B1420).copy(alpha = glassAlpha * 0.72f),
                            Color(0xFF0B1420).copy(alpha = glassAlpha),
                            Color(0xFF0B1420).copy(alpha = glassAlpha * 0.86f),
                        )
                    )
                )
            }
        }
    }
}

/**
 * 全 App 统一动态背景：静态极光内容 + GPU 层缓慢漂移。
 * 旧实现每帧在 4 个 pager 页 × 2 层上重绘 3 个径向渐变、3 条贝塞尔缎带，
 * 滚动/切页时掉帧明显。现在动画值只在 graphicsLayer 的绘制阶段读取，
 * 只更新层矩阵，不重组、不重绘 Canvas，帧由 GPU 合成器承载。
 */
@Composable
fun AuroraPageBackdrop(modifier: Modifier = Modifier) {
    if (!AuroraBackgroundPrefs.motion || AuroraBackgroundPrefs.perfMode) {
        AuroraStaticBackdrop(modifier)
        return
    }
    val infinite = rememberInfiniteTransition(label = "aurora-drift")
    val drift = infinite.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(24000, easing = LinearEasing), RepeatMode.Restart),
        label = "phase",
    )
    AuroraStaticBackdrop(
        modifier = modifier.graphicsLayer {
            val wave = drift.value * 6.2831853f
            // 放大留边，平移时不会露出底下的空白
            scaleX = 1.10f
            scaleY = 1.10f
            translationX = sin(wave) * size.width * 0.032f
            translationY = cos(wave * 0.8f) * size.height * 0.024f
        },
    )
}


/** 四种界面风格：MIUI / Material / 原生 / 经典。前两种沿用极光玻璃，后两种为实色经典外观。 */
object AuroraUiStyle {
    private const val PREFS = "settings"
    private const val KEY = "aurora_ui_style"

    const val MIUIX = 0
    const val MATERIAL = 1
    const val NATIVE = 2
    const val CLASSIC = 3
    const val GLASS = 4
    const val CINEMA = 5
    const val COMPACT = 6

    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val state = mutableIntStateOf(
        prefs.getInt(KEY, if (prefs.getString("ui_mode", "miuix") == "material") MATERIAL else MIUIX)
    )

    var style: Int
        get() = state.intValue
        set(value) {
            state.intValue = value
            prefs.edit().putInt(KEY, value).apply()
        }

    val isNative: Boolean get() = style == NATIVE
    val isClassic: Boolean get() = style == CLASSIC
    val isGlass: Boolean get() = style == GLASS
    val isCinema: Boolean get() = style == CINEMA
    val isCompact: Boolean get() = style == COMPACT
    val isAurora: Boolean get() = style == MIUIX || style == MATERIAL
    val isNewFrame: Boolean get() = style == NATIVE || style == CLASSIC || style == GLASS || style == CINEMA || style == COMPACT
    // 原生界面走 Material 标准配色宿主，其余新框架走 Miuix 玻璃宿主。
    val useMiuix: Boolean get() = style != MATERIAL && style != NATIVE
}
