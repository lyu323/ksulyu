package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/**
 * Aurora Glass: lightweight liquid-glass surfaces for the Manager.
 * Real backdrop blur is provided by miuix; this adds translucency, refracted rims and highlights.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    // v66：AuroraV2Backdrop 自身已是「根层唯一壁纸源 + 半透明 scrim」，
    // 首页与 App Profile 共用同一份自定义背景图，不再用不透明实底盖掉。
    if (AuroraUiV2.ENABLED) {
        AuroraV2Backdrop(modifier)
        return
    }
    // 新框架根层已铺满整屏壁纸，这里只补一层薄雾玻璃，不再重复画壁纸。
    if (AuroraUiStyle.isNewFrame) {
        AuroraFrostVeil(modifier)
        return
    }
    Box(modifier = modifier) {
        AuroraPageBackdrop(Modifier.matchParentSize())
        AuroraFrostVeil(Modifier.matchParentSize())
    }
}

/**
 * 薄雾玻璃层：把同一份壁纸做一次 18dp 高斯模糊、极低不透明度地叠回去，
 * 再铺一层极淡的竖向渐变蒙层。得到"像玻璃一样薄薄的一层模糊感"，
 * 既解决设置页过于透明、图片细节直刺眼睛，也不盖住自定义背景。
 */
@Composable
fun AuroraFrostVeil(modifier: Modifier = Modifier) {
    val dark = isInDarkTheme()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    Box(modifier = modifier) {
        if (!AuroraBackgroundPrefs.perfMode) {
            val boost = when (AuroraBackgroundPrefs.frost) { 0 -> 1.0f; 2 -> 1.75f; else -> 1.35f }
            AuroraStaticBackdrop(
                Modifier
                    .matchParentSize()
                    .blur(18.dp)
                    .graphicsLayer { alpha = (0.24f * f * boost).coerceIn(0.14f, 0.46f) }
            )
        }
        // 柔化用中性深色而非纯白：浅色模式不再整体泛白
        val veil = Color(0xFF0B1420)
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            veil.copy(alpha = (0.07f * f).coerceAtLeast(0.030f)),
                            Color.Transparent,
                            veil.copy(alpha = (0.09f * f).coerceAtLeast(0.038f)),
                        )
                    )
                )
        )
    }
}

/** 玻璃卡/按钮统一的渐变底：按主题参数缓存 Brush，滚动时不再反复分配。 */
@Composable
fun auroraGlassBrush(): Brush {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val effect = AuroraBackgroundPrefs.glassEffect
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    return remember(dark, accent, effect, f) {
        Brush.linearGradient(liquidGlassColors(dark, accent, effect, f))
    }
}

/** 统一圆角：列表玻璃卡与首页大卡的视觉基准。 */
object AuroraGlassDefaults { const val CornerDp = 22 }

/** 圆角小按钮（执行 / 卸载等）用的玻璃色，带最低不透明度保证可读。 */
@Composable
fun auroraGlassChipColor(): Color = auroraLiquidGlassTint(isInDarkTheme()).copy(
    alpha = (auroraLiquidGlassColor().alpha + 0.08f).coerceAtLeast(0.18f).coerceAtMost(0.52f)
)

@Composable
fun AuroraGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    // v61 全部卡片统一走新壳：实色渐变 + 细描边 + 左侧强调竖条。
    // 首页 60+ 处调用点无需逐个改，视觉一次换干净。
    if (AuroraUiV2.ENABLED) {
        AuroraV2Surface(
            modifier = modifier,
            shape = shape,
            onClick = onClick,
            contentPadding = contentPadding,
            content = content,
        )
        return
    }
    val dark = isInDarkTheme()
    val solid = !AuroraUiStyle.isAurora
    val glass = AuroraBackgroundPrefs.glass
    val useLegacy = AuroraUiStyle.isAurora && AuroraBackgroundPrefs.glassEffect == 0
    val topAlpha = when (glass) {
        1 -> if (dark) 0.10f else 0.30f
        2 -> if (dark) 0.14f else 0.38f
        else -> if (dark) 0.075f else 0.22f
    }
    val bottomAlpha = when (glass) {
        1 -> if (dark) 0.035f else 0.16f
        2 -> if (dark) 0.06f else 0.22f
        else -> if (dark) 0.025f else 0.12f
    }
    val accent = AuroraBackgroundPrefs.accentColor()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    // 玻璃效果主题：水晶 / 雾面 / 液态 / 彩玻。所有界面风格共用，
    // 低遮盖系数让根层自定义背景（含图片）清晰透出，描边保证文字对比。
    val tint = auroraLiquidGlassTint(dark)
    val container = when (AuroraBackgroundPrefs.glassEffect) {
        1 -> listOf(
            tint.copy(alpha = (((if (dark) 0.16f else 0.26f) * f).coerceAtLeast(0.14f)).coerceAtMost(0.60f)),
            tint.copy(alpha = (((if (dark) 0.10f else 0.18f) * f).coerceAtLeast(0.09f)).coerceAtMost(0.60f)),
        )
        2 -> listOf(
            accent.copy(alpha = (0.18f * f).coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (0.10f * f).coerceAtMost(0.92f)),
        )
        3 -> listOf(
            accent.copy(alpha = (0.20f * f).coerceAtMost(0.92f)),
            Color(0xFF8E9CFF).copy(alpha = (0.15f * f).coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (0.12f * f).coerceAtMost(0.92f)),
        )
        else -> listOf(
            tint.copy(alpha = (((if (dark) 0.09f else 0.22f) * f).coerceAtLeast(0.12f)).coerceAtMost(0.60f)),
            tint.copy(alpha = (((if (dark) 0.045f else 0.14f) * f).coerceAtLeast(0.08f)).coerceAtMost(0.60f)),
        )
    }
    // 弱描边：只留一层极淡的中性折射边，不再出现 0.98 的纯白亮框
    val rimColors: List<Color> = if (solid) {
            listOf(
                Color(0xFF7C8C98).copy(alpha = 0.18f),
                Color(0xFF7C8C98).copy(alpha = 0.08f),
                accent.copy(alpha = 0.28f),
            )
        } else if (dark) {
            listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.04f), accent.copy(alpha = 0.20f))
        } else {
            listOf(Color(0xFF5A6B78).copy(alpha = 0.30f), Color(0xFF5A6B78).copy(alpha = 0.10f), accent.copy(alpha = 0.30f))
        }
    val highlight = !AuroraBackgroundPrefs.perfMode
    var base = modifier
        .fillMaxWidth()
        .auroraGlassSurface(
            shape = shape,
            highlight = highlight,
            container = if (useLegacy) listOf(tint.copy(alpha = topAlpha), tint.copy(alpha = bottomAlpha)) else container,
            rim = rimColors,
        )
    if (onClick != null) {
        base = base.clickable(role = Role.Button, onClick = onClick)
    }
    Box(modifier = base) {
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun AuroraBadge(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF54D6B6),
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (isInDarkTheme()) 0.16f else 0.13f))
            .border(0.6.dp, AuroraWallpaperAdapt.rimColor(accent.copy(alpha = 0.28f), isInDarkTheme()), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, RoundedCornerShape(50))
        )
        Text(
            text = text,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AuroraIconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = colorScheme.primary,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.07f))
                )
            )
            .border(0.6.dp, AuroraWallpaperAdapt.rimColor(tint.copy(alpha = 0.16f), isInDarkTheme()), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(size * 0.52f),
            tint = tint,
        )
    }
}

@Composable
fun AuroraSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}


/**
 * 液态玻璃色调（不透明基准色）：按「玻璃效果主题」返回带折射感的实色。
 * 供 Material surfaceContainer 系列与框架外壳染色，避免整片纯白。
 */
fun auroraLiquidGlassTint(dark: Boolean = false): Color {
    val base = when (AuroraBackgroundPrefs.glassEffect) {
        1 -> if (dark) Color(0xFF202B36) else Color(0xFFE7F0F6)     // 柔雾磨砂
        2 -> if (dark) Color(0xFF15353C) else Color(0xFFDDF2F0)     // 液态流光
        3 -> if (dark) Color(0xFF242244) else Color(0xFFE9E6FA)     // 棱镜彩玻
        else -> if (dark) Color(0xFF1B2834) else Color(0xFFE9F4FA)  // 通透水晶
    }
    // v69：自定义壁纸下把背景主色混入玻璃，所有玻璃卡/页面自动贴合背景
    return AuroraWallpaperAdapt.blendTint(base)
}

/** 液态玻璃半透明色：跟随玻璃效果主题 + 壁纸可见度。 */
@Composable
fun auroraLiquidGlassColor(): Color {
    val dark = isInDarkTheme()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    val a = when (AuroraBackgroundPrefs.glassEffect) {
        1 -> if (dark) 0.26f else 0.38f
        2 -> if (dark) 0.22f else 0.30f
        3 -> if (dark) 0.24f else 0.34f
        else -> if (dark) 0.16f else 0.24f
    }
    return auroraLiquidGlassTint(dark).copy(alpha = (a * f).coerceAtLeast(0.18f).coerceAtMost(0.92f))
}

/** 液态玻璃渐变列表：普通函数，便于在 remember 中缓存 Brush。 */
private fun liquidGlassColors(dark: Boolean, accent: Color, effect: Int, f: Float): List<Color> {
    val tint = auroraLiquidGlassTint(dark)
    val a = (when (effect) {
        1 -> if (dark) 0.34f else 0.48f
        2 -> if (dark) 0.30f else 0.40f
        3 -> if (dark) 0.32f else 0.44f
        else -> if (dark) 0.24f else 0.34f
    } * f).coerceAtLeast(0.22f).coerceAtMost(0.92f)
    return when (effect) {
        2 -> listOf(
            accent.copy(alpha = a.coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (a * 0.60f).coerceAtMost(0.92f)),
            tint.copy(alpha = (a * 0.72f).coerceAtMost(0.92f)),
        )
        3 -> listOf(
            accent.copy(alpha = a.coerceAtMost(0.92f)),
            Color(0xFF8E9CFF).copy(alpha = (a * 0.72f).coerceAtMost(0.92f)),
            Color(0xFF58CDE4).copy(alpha = (a * 0.55f).coerceAtMost(0.92f)),
        )
        else -> listOf(
            tint.copy(alpha = a.coerceAtMost(0.92f)),
            tint.copy(alpha = (a * 0.40f).coerceAtMost(0.92f)),
            tint.copy(alpha = (a * 0.82f).coerceAtMost(0.92f)),
        )
    }
}

/**
 * 把任意 Miuix Card / 容器变成液态玻璃：渐变底 + 折射描边 + 顶部高光线。
 * 用法：Card(modifier = Modifier.liquidGlass(), colors = CardDefaults.defaultColors(color = Color.Transparent))
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(AuroraGlassDefaults.CornerDp.dp),
    highlight: Boolean = true,
): Modifier {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val effect = AuroraBackgroundPrefs.glassEffect
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    val colors = remember(dark, accent, effect, f) { liquidGlassColors(dark, accent, effect, f) }
    return this.auroraGlassSurface(
        shape = shape,
        highlight = highlight && !AuroraBackgroundPrefs.perfMode,
        container = colors,
        rim = listOf(
            Color.White.copy(alpha = if (dark) 0.28f else 0.30f),
            Color.White.copy(alpha = 0.08f),
            accent.copy(alpha = 0.42f),
        ),
    )
}


/**
 * 液态玻璃表面：渐变底 + 折射描边 + 顶部提亮 + 两条高光线，
 * 全部在单个 drawWithCache 节点的 onDrawBehind 一次绘制。
 * 旧实现每张卡有 clip/background/border 三个 modifier 加两个高光 Box 节点，
 * 列表滚动时组合树与 Brush 对象分配都很重；现在 Brush 只随尺寸/配色重建。
 * 前置的 clip(shape) 会把这里的矩形绘制裁成圆角，无需自己构造 Outline。
 */
@Composable
fun Modifier.auroraGlassSurface(
    shape: Shape = RoundedCornerShape(AuroraGlassDefaults.CornerDp.dp),
    highlight: Boolean = true,
    container: List<Color>,
    rim: List<Color>,
): Modifier {
    val dark = isInDarkTheme()
    return this
        .clip(shape)
        .drawWithCache {
            val fill = Brush.linearGradient(container)
            val rimBrush = Brush.linearGradient(rim)
            val topLight = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.055f else 0.075f), Color.Transparent, Color.Transparent),
                startY = 0f, endY = 90.dp.toPx(),
            )
            val topLine = Brush.horizontalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.30f else 0.35f), Color.Transparent)
            )
            val accentTint = AuroraBackgroundPrefs.accentColor()
            val bottomLine = Brush.horizontalGradient(
                listOf(Color.Transparent, accentTint.copy(alpha = if (dark) 0.30f else 0.35f), Color.Transparent)
            )
            val sheen = Brush.linearGradient(
                listOf(Color.Transparent, accentTint.copy(alpha = if (dark) 0.055f else 0.045f), Color.Transparent),
                start = Offset(0f, 0f), end = Offset(size.width * 0.72f, size.height * 0.55f),
            )
            val w = size.width
            val h = size.height
            val lineH = 1.dp.toPx()
            val hiW = 118.dp.toPx().coerceAtMost(w)
            val loW = 140.dp.toPx().coerceAtMost(w)
            onDrawBehind {
                drawRect(fill)
                drawRect(sheen)
                drawRect(topLight, size = Size(w, 90.dp.toPx().coerceAtMost(h)))
                drawRect(rimBrush, style = Stroke(width = lineH))
                if (highlight) {
                    drawRect(topLine, topLeft = Offset((w - hiW) / 2f, lineH), size = Size(hiW, lineH))
                    drawRect(bottomLine, topLeft = Offset((w - loW) / 2f, h - lineH * 2f), size = Size(loW, lineH))
                }
            }
        }
}
