package me.weishu.kernelsu.ui.component.aurora

/**
 * v66 壁纸层架构：让首页与 App Profile 等二级页共用同一份自定义背景图。
 *
 * 真因：v61 把「不透明实底」下沉到 AuroraV2Backdrop / AuroraV2Surface，
 * 同时 AuroraBackdrop 在 isNewFrame 分支只画薄雾层（注释还停留在
 * 「新框架根层已铺满整屏壁纸」的旧前提）。于是首页根层彻底不解码壁纸，
 * 而 App Profile 走 AuroraPageBackdrop 仍能看到图 —— 用户截图里两页表现不一致。
 *
 * 本层给出真实渲染契约：壁纸只在根层画一次（复用 AuroraImageCache 的解码结果），
 * 上面叠按主题/偏好计算的半透明 scrim 保证文字可读；卡片壳也降为半透明。
 *
 * 纯逻辑：不持有 Context、不解码图片、不联网、不引入新依赖。
 */
object AuroraWallpaperArch {

    /** 壁纸渲染位置：根层唯一，避免首页重复解码 / 重复绘制。 */
    const val SINGLE_SOURCE = "AuroraV2Backdrop（根层唯一壁纸源）"

    /**
     * scrim 不透明度：按深浅主题与用户 backdrop 档位计算。
     * 太高会盖掉自定义图，太低会让文字看不清 —— 这是两页观感矛盾的核心参数。
     */
    fun scrimAlpha(dark: Boolean, backdrop: Int): Float {
        val base = if (dark) 0.46f else 0.34f
        return (base + when (backdrop) { 0 -> -0.08f; 2 -> 0.08f; else -> 0f }).coerceIn(0.22f, 0.62f)
    }

    /** 卡片壳不透明度：保留实色描边与左竖条，但让壁纸从卡面透出来。 */
    fun cardAlpha(dark: Boolean, backdrop: Int): Float {
        val base = if (dark) 0.80f else 0.74f
        return (base - when (backdrop) { 0 -> 0.06f; 2 -> -0.06f; else -> 0f }).coerceIn(0.58f, 0.90f)
    }

    /** 是否启用了自定义背景图（与 AuroraStaticBackdrop 读取的偏好同源）。 */
    fun hasCustom(): Boolean =
        AuroraBackgroundPrefs.style == AuroraBackgroundPrefs.STYLE_IMAGE && AuroraBackgroundPrefs.imageUri.isNotBlank()

    /** 有自定义图时首页不重复画一份模糊壁纸，省掉一次 blur 合成。 */
    fun skipVeilWallpaper(): Boolean = AuroraBackgroundPrefs.imageUri.isNotBlank()

    fun stateLine(dark: Boolean): String = buildString {
        val b = AuroraBackgroundPrefs.backdrop
        append("壁纸层 ")
        append(if (AuroraBackgroundPrefs.imageUri.isNotBlank()) "自定义图" else "预设渐变")
        append(" · scrim ${"%.2f".format(scrimAlpha(dark, b))}")
        append(" · 卡片 ${"%.2f".format(cardAlpha(dark, b))}")
        append(" · 根层唯一绘制")
    }

    fun report(dark: Boolean = true): String = buildString {
        appendLine("===== 壁纸层架构（v66 · 根层唯一壁纸源）=====")
        appendLine("问题：v61 不透明实底盖住首页自定义图，二级页仍走 AuroraPageBackdrop 能看到图")
        appendLine("修法：根层解码一次壁纸 → 半透明 scrim → 几何层 → 半透明卡片壳")
        appendLine("  $SINGLE_SOURCE")
        appendLine("  AuroraFrostVeil(wallpaperLayer=false) 首页不再叠第二份模糊壁纸")
        appendLine("  AuroraV2Surface 卡片 alpha 由 cardAlpha() 给出，描边 / 左竖条保留")
        appendLine("  scrim 按深浅主题与 backdrop 档位计算，避免深底深字 / 浅底浅字")
        appendLine("  AuroraImageCache 复用解码结果，壁纸不重复 IO")
        appendLine("当前：${stateLine(dark)}")
        appendLine("说明：scrim / 卡片 alpha 为渲染参数，真机观感仍需用户确认")
    }
}
