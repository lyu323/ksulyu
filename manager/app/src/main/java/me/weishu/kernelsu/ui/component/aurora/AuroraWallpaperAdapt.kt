package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.runtime.mutableStateOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * v69 自定义背景自动适配层：所有界面共用一份「背景观感」结论。
 *
 * 以前卡片色、scrim、玻璃 tint、文字色都只按系统深浅主题算，用户换一张
 * 自定义壁纸后，卡片仍是固定浅灰白块，贴不进画面（截图里人物图上盖一层
 * 不透明贴纸就是这个问题）。这里从已解码的壁纸采样亮度与主色，所有
 * 玻璃卡 / 根底 / 二级页背板读同一份 Adaptation，自动贴合。
 *
 * 采样在 IO 线程做，只采 16x16 缩略图共 256 像素，不重复解码、不联网。
 */
object AuroraWallpaperAdapt {

    data class Adaptation(
        val hasCustom: Boolean = false,
        /** 0(黑) .. 1(白)，背景平均感知亮度。 */
        val luminance: Float = 0.62f,
        /** 背景平均色，用来给玻璃染色。 */
        val tint: Color = Color(0xFFE9F4FA),
    ) {
        val darkBg: Boolean get() = hasCustom && luminance < 0.48f
        val lightBg: Boolean get() = hasCustom && luminance >= 0.48f
    }

    private val _state = MutableStateFlow(Adaptation())
    val state: StateFlow<Adaptation> = _state.asStateFlow()

    /** v71：单一 Compose 快照状态，卡片壳读它即可，不再每张卡各起一个 lifecycle collect。 */
    val snapshot = mutableStateOf(Adaptation())

    fun current(): Adaptation = snapshot.value

    /** 由 AuroraStaticBackdrop 在拿到解码结果后调用；无自定义图时回到中性值。 */
    suspend fun sample(bitmap: ImageBitmap?, hasCustom: Boolean) = withContext(Dispatchers.IO) {
        if (!hasCustom || bitmap == null) {
            _state.value = Adaptation()
            snapshot.value = _state.value
            return@withContext
        }
        val small = android.graphics.Bitmap.createScaledBitmap(bitmap.asAndroidBitmap(), 16, 16, true)
        val px = IntArray(256)
        small.getPixels(px, 0, 16, 0, 0, 16, 16)
        var r = 0L; var g = 0L; var b = 0L; var lum = 0f
        for (c in px) {
            val cr = (c shr 16) and 0xFF
            val cg = (c shr 8) and 0xFF
            val cb = c and 0xFF
            r += cr; g += cg; b += cb
            lum += (0.2126f * cr + 0.7152f * cg + 0.0722f * cb) / 255f
        }
        val n = px.size.toFloat()
        val next = Adaptation(
            hasCustom = true,
            luminance = (lum / n).coerceIn(0f, 1f),
            tint = Color(
                (0xFF shl 24) or (((r / n).toInt()) shl 16) or (((g / n).toInt()) shl 8) or ((b / n).toInt()),
            ),
        )
        // 首页与二级页都会调用 StaticBackdrop；结果一致时不写 StateFlow，避免无谓重组
        val prev = _state.value
        if (prev.hasCustom == next.hasCustom &&
            kotlin.math.abs(prev.luminance - next.luminance) < 0.01f &&
            prev.tint == next.tint
        ) return@withContext
        _state.value = next
        snapshot.value = next
    }

    /** 背景越亮，卡片越通透；背景越暗，卡片略加实度保证文字对比。 */
    fun cardAlpha(dark: Boolean, backdrop: Int): Float {
        val a = current()
        val base = if (a.darkBg) 0.70f else if (a.lightBg) 0.52f else if (dark) 0.80f else 0.74f
        val adjust = when (backdrop) { 0 -> -0.06f; 2 -> 0.06f; else -> 0f }
        val lumFix = if (a.hasCustom) ((a.luminance - 0.5f) * -0.10f) else 0f
        return (base + adjust + lumFix).coerceIn(0.42f, 0.90f)
    }

    /** 自定义图下压低整体 scrim，让画面本身露出来；文字对比交给卡片与 ink 处理。 */
    fun scrimAlpha(dark: Boolean, backdrop: Int): Float {
        val a = current()
        if (!a.hasCustom) {
            val base = if (dark) 0.46f else 0.34f
            return (base + when (backdrop) { 0 -> -0.08f; 2 -> 0.08f; else -> 0f }).coerceIn(0.22f, 0.62f)
        }
        val base = if (a.darkBg) 0.30f else 0.20f
        return (base + when (backdrop) { 0 -> -0.05f; 2 -> 0.05f; else -> 0f }).coerceIn(0.12f, 0.44f)
    }

    /** 把背景主色少量混进玻璃 tint，卡片不再和壁纸「两张皮」。 */
    fun blendTint(base: Color): Color {
        val a = current()
        if (!a.hasCustom) return base
        val t = a.tint
        // 混入 18% 背景色，保留原 tint 的明度层次
        return Color(
            red = base.red * 0.82f + (t.red) * 0.18f,
            green = base.green * 0.82f + (t.green) * 0.18f,
            blue = base.blue * 0.82f + (t.blue) * 0.18f,
            alpha = base.alpha,
        )
    }

    /** 深背景用浅字、浅背景用深字，避免「深底深字 / 浅底浅字」。 */
    fun ink(dark: Boolean, fallback: Color): Color {
        val a = current()
        return when {
            a.darkBg -> Color(0xFFF2F7FA)
            a.lightBg -> Color(0xFF152632)
            else -> fallback
        }
    }

    fun subInk(dark: Boolean, fallback: Color): Color {
        val a = current()
        return when {
            a.darkBg -> Color(0xFFBDD1DC)
            a.lightBg -> Color(0xFF435C68)
            else -> fallback
        }
    }


    /**
     * v70 表面色：自定义壁纸下不再用「纯白卡片」，而以背景主色为基底，
     * 按亮度轻微提亮/压暗，混合少量原主题色，卡片直接融进背景。
     */
    fun surfaceColors(baseTop: Color, baseBottom: Color): Pair<Color, Color> {
        val a = current()
        if (!a.hasCustom) return baseTop to baseBottom
        val t = a.tint
        val lift = if (a.darkBg) 0.10f else 0.05f
        fun mix(base: Color): Color = Color(
            red = (t.red * 0.88f + base.red * 0.12f + lift).coerceIn(0f, 1f),
            green = (t.green * 0.88f + base.green * 0.12f + lift).coerceIn(0f, 1f),
            blue = (t.blue * 0.88f + base.blue * 0.12f + lift).coerceIn(0f, 1f),
            alpha = base.alpha,
        )
        return mix(baseTop) to mix(baseBottom)
    }

    /** v70 描边色：自定义图下取消白边，改用背景主色的低对比同系色。 */
    fun rimColor(base: Color, dark: Boolean): Color {
        val a = current()
        if (!a.hasCustom) return base.copy(alpha = base.alpha * 0.55f)
        val t = a.tint
        val target = if (a.darkBg) Color(
            red = (t.red + 0.32f).coerceIn(0f, 1f),
            green = (t.green + 0.32f).coerceIn(0f, 1f),
            blue = (t.blue + 0.32f).coerceIn(0f, 1f),
        ) else Color(
            red = (t.red * 0.72f).coerceIn(0f, 1f),
            green = (t.green * 0.72f).coerceIn(0f, 1f),
            blue = (t.blue * 0.72f).coerceIn(0f, 1f),
        )
        return target.copy(alpha = 0.10f)
    }

    fun stateLine(): String {
        val a = current()
        return if (!a.hasCustom) "背景适配 预设渐变 · 跟随系统主题"
        else "背景适配 自定义图 · 亮度 ${"%.2f".format(a.luminance)} · ${if (a.darkBg) "深底浅字" else "浅底深字"} · 卡面融色 / 描边同系"
    }

    fun report(): String = buildString {
        appendLine("===== 背景自动适配（v69）=====")
        appendLine("采样：已解码壁纸 → 16x16 缩略图 256 像素 → 平均亮度 / 平均色（IO 线程，一次）")
        appendLine("全局：AuroraWallpaperAdapt.StateFlow → 根底 scrim / 卡片壳 / 玻璃 tint / 文字 ink / 二级页背板")
        appendLine("  cardAlpha 随背景亮度与 backdrop 档位自适应，背景越亮越通透")
        appendLine("  blendTint 把背景主色混入玻璃 18%，卡片不再与壁纸两张皮")
        appendLine("  ink / subInk 按背景明暗切浅字/深字，自动保证对比")
        appendLine("  v70：surfaceColors 以背景主色为基底生成卡面，rimColor 取消白色描边")
        appendLine("当前：${stateLine()}")
        appendLine("说明：渲染参数为策略值，真机观感仍需用户确认")
    }
}
