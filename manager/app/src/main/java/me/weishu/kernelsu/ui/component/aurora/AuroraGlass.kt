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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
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
    // 原生 / 经典框架已在根层铺满整屏壁纸，页面内不再画，避免出现"中间一条壁纸"。
    if (AuroraUiStyle.isNewFrame) return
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
        AuroraStaticBackdrop(
            Modifier
                .matchParentSize()
                .blur(18.dp)
                .graphicsLayer { alpha = (0.42f * f).coerceIn(0.20f, 0.48f) }
        )
        val veil = if (dark) Color(0xFF0B1420) else Color.White
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            veil.copy(alpha = (0.10f * f).coerceAtLeast(0.045f)),
                            Color.Transparent,
                            veil.copy(alpha = (0.13f * f).coerceAtLeast(0.055f)),
                        )
                    )
                )
        )
    }
}

/** 玻璃卡/按钮统一的渐变底（跟随玻璃效果主题 + 壁纸可见度，带最低遮盖）。 */
@Composable
fun auroraGlassBrush(): Brush = Brush.linearGradient(liquidGlassColors())

/** 圆角小按钮（执行 / 卸载等）用的玻璃色，带最低不透明度保证可读。 */
@Composable
fun auroraGlassChipColor(): Color = auroraLiquidGlassTint(isInDarkTheme()).copy(
    alpha = (auroraLiquidGlassColor().alpha + 0.12f).coerceAtLeast(0.28f).coerceAtMost(0.82f)
)

@Composable
fun AuroraGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val dark = isInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val solid = !AuroraUiStyle.isAurora
    val glass = AuroraBackgroundPrefs.glass
    val useLegacy = AuroraUiStyle.isAurora && AuroraBackgroundPrefs.glassEffect == 0
    val topAlpha = when (glass) {
        1 -> if (dark) 0.115f else 0.76f
        2 -> if (dark) 0.16f else 0.86f
        else -> if (dark) 0.085f else 0.60f
    }
    val bottomAlpha = when (glass) {
        1 -> if (dark) 0.045f else 0.43f
        2 -> if (dark) 0.07f else 0.60f
        else -> if (dark) 0.028f else 0.30f
    }
    val accent = AuroraBackgroundPrefs.accentColor()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    // 玻璃效果主题：水晶 / 雾面 / 液态 / 彩玻。所有界面风格共用，
    // 低遮盖系数让根层自定义背景（含图片）清晰透出，描边保证文字对比。
    val container = when (AuroraBackgroundPrefs.glassEffect) {
        1 -> listOf(
            Color.White.copy(alpha = (((if (dark) 0.20f else 0.50f) * f).coerceAtLeast(0.24f)).coerceAtMost(0.92f)),
            Color.White.copy(alpha = (((if (dark) 0.12f else 0.34f) * f).coerceAtLeast(0.16f)).coerceAtMost(0.92f)),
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
            Color.White.copy(alpha = (((if (dark) 0.11f else 0.32f) * f).coerceAtLeast(0.20f)).coerceAtMost(0.92f)),
            Color.White.copy(alpha = (((if (dark) 0.05f else 0.20f) * f).coerceAtLeast(0.12f)).coerceAtMost(0.92f)),
        )
    }
    val rim = Brush.linearGradient(
        colors = if (solid) {
            listOf(
                (if (dark) Color.White else Color.Black).copy(alpha = 0.22f),
                (if (dark) Color.White else Color.Black).copy(alpha = 0.10f),
                accent.copy(alpha = 0.30f),
            )
        } else if (dark) {
            listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.05f), accent.copy(alpha = 0.22f))
        } else {
            listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.30f), accent.copy(alpha = 0.34f))
        }
    )
    var base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Brush.linearGradient(if (useLegacy) listOf(Color.White.copy(alpha = topAlpha), Color.White.copy(alpha = bottomAlpha)) else container))
        .border(width = 1.dp, brush = rim, shape = shape)
    if (onClick != null) {
        base = base.clickable(role = Role.Button, onClick = onClick)
    }
    Box(modifier = base) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .size(width = 118.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.50f else 0.95f), Color.Transparent)
                    )
                )
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 34.dp)
                .size(width = 140.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, accent.copy(alpha = if (dark) 0.42f else 0.55f), Color.Transparent)
                    )
                )
                .align(Alignment.BottomCenter)
        )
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
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(50))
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
            .border(1.dp, tint.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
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
fun auroraLiquidGlassTint(dark: Boolean = false): Color = when (AuroraBackgroundPrefs.glassEffect) {
    1 -> if (dark) Color(0xFF202B36) else Color(0xFFE7F0F6)     // 柔雾磨砂
    2 -> if (dark) Color(0xFF15353C) else Color(0xFFDDF2F0)     // 液态流光
    3 -> if (dark) Color(0xFF242244) else Color(0xFFE9E6FA)     // 棱镜彩玻
    else -> if (dark) Color(0xFF1B2834) else Color(0xFFE9F4FA)  // 通透水晶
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

/** 液态玻璃渐变列表：给 Card / 外壳做折射渐变，而不是纯白一块。 */
@Composable
private fun liquidGlassColors(): List<Color> {
    val dark = isInDarkTheme()
    val tint = auroraLiquidGlassTint(dark)
    val accent = AuroraBackgroundPrefs.accentColor()
    val f = AuroraBackgroundPrefs.glassAlphaFactor()
    val a = (when (AuroraBackgroundPrefs.glassEffect) {
        1 -> if (dark) 0.34f else 0.48f
        2 -> if (dark) 0.30f else 0.40f
        3 -> if (dark) 0.32f else 0.44f
        else -> if (dark) 0.24f else 0.34f
    } * f).coerceAtLeast(0.22f).coerceAtMost(0.92f)
    return when (AuroraBackgroundPrefs.glassEffect) {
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
            Color.White.copy(alpha = (a * 0.55f).coerceAtMost(0.92f)),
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
    shape: Shape = RoundedCornerShape(16.dp),
    highlight: Boolean = true,
): Modifier {
    val dark = isInDarkTheme()
    val accent = AuroraBackgroundPrefs.accentColor()
    val rim = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.42f else 0.92f),
            Color.White.copy(alpha = 0.10f),
            accent.copy(alpha = 0.42f),
        )
    )
    return this
        .clip(shape)
        .background(Brush.linearGradient(liquidGlassColors()))
        .border(width = 1.dp, brush = rim, shape = shape)
        .then(
            if (highlight) Modifier.background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.10f else 0.26f), Color.Transparent, Color.Transparent),
                    startY = 0f, endY = 90f,
                )
            ) else Modifier
        )
}
