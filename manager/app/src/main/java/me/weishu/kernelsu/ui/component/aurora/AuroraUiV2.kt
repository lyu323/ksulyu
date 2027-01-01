package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/**
 * v61 全新 UI 视觉层：接管首页根底与全部卡片壳。
 * v66 修正：不透明实底把用户自定义背景图盖掉了（首页无图、App Profile 有图），
 * 现在根层只画一次壁纸并叠半透明 scrim，卡片壳降为半透明。
 *
 * 与 v60 的区别：v60 的 Style 只作用于 AuroraSection（工具中心小壳）与报告文本，
 * 首页根层、监控卡、标题区、各功能卡仍走 AuroraGlass 的半透明玻璃，肉眼几乎无变化。
 * 这里把「不透明实底 + 新卡片壳」下沉到 AuroraBackdrop / AuroraGlassCard 的公共入口，
 * 让整页一次换掉，且 root / 无 root 是两套可辨的视觉语言。
 */
object AuroraUiV2 {

    /** 总开关：出问题可一处回退到 v60 玻璃壳。 */
    const val ENABLED = true

    data class Scheme(
        val name: String,
        val base: Color,
        val baseTop: Color,
        val baseBottom: Color,
        val cardTop: Color,
        val cardBottom: Color,
        val rim: Color,
        val accent: Color,
        val ink: Color,
        val subInk: Color,
        val grid: Color,
        val line: Color,
        val desc: String,
    )

    /** root 后（深色主题）：深空控制台 · 近黑青实底 / 霓虹网格 / 冷光描边。 */
    val ROOT_DARK = Scheme(
        name = "深空控制台",
        base = Color(0xFF07121C),
        baseTop = Color(0xFF0B2030),
        baseBottom = Color(0xFF050C14),
        cardTop = Color(0xFF13283A),
        cardBottom = Color(0xFF0C1A28),
        rim = Color(0xFF3AD7C8).copy(alpha = 0.38f),
        accent = Color(0xFF4FE3D0),
        ink = Color(0xFFE9F6FA),
        subInk = Color(0xFF8FA9B8),
        grid = Color(0xFF2A6C7A).copy(alpha = 0.16f),
        line = Color(0xFF4FE3D0).copy(alpha = 0.65f),
        desc = "不透明深空底 + 等距霓虹网格 + 冷光描边卡片 + 左侧强调竖条；信息密度优先",
    )

    /** root 后（浅色主题）：同样控制台结构，换成冷白底保证深色文字可读。 */
    val ROOT_LIGHT = Scheme(
        name = "深空控制台 · 浅色",
        base = Color(0xFFE9F2F6),
        baseTop = Color(0xFFF7FCFD),
        baseBottom = Color(0xFFDCEBF2),
        cardTop = Color(0xFFFFFFFF),
        cardBottom = Color(0xFFEDF6FA),
        rim = Color(0xFF2E9C92).copy(alpha = 0.42f),
        accent = Color(0xFF168C7E),
        ink = Color(0xFF132A33),
        subInk = Color(0xFF4F6E78),
        grid = Color(0xFF2E9C92).copy(alpha = 0.14f),
        line = Color(0xFF168C7E).copy(alpha = 0.6f),
        desc = "冷白实底 + 等距青绿网格 + 冷光描边卡片；结构同深空控制台，明度跟随系统",
    )

    /** 无 root（浅色主题）：晨雾纸面 · 浅雾实底 / 柔和同心弧 / 细线卡片。 */
    val NO_ROOT_LIGHT = Scheme(
        name = "晨雾纸面",
        base = Color(0xFFEDF3F7),
        baseTop = Color(0xFFFAFCFD),
        baseBottom = Color(0xFFDDE8F0),
        cardTop = Color(0xFFFFFFFF),
        cardBottom = Color(0xFFF2F7FA),
        rim = Color(0xFF7FA8C9).copy(alpha = 0.42f),
        accent = Color(0xFF3E7FA6),
        ink = Color(0xFF1B2C38),
        subInk = Color(0xFF5D7482),
        grid = Color(0xFF9FBCCB).copy(alpha = 0.16f),
        line = Color(0xFF3E7FA6).copy(alpha = 0.55f),
        desc = "不透明浅雾底 + 柔和同心弧 + 细线白卡 + 左侧蓝色竖条；引导与只读诊断优先",
    )

    /** 无 root（深色主题）：同样纸面结构，换深雾底保证浅色文字可读。 */
    val NO_ROOT_DARK = Scheme(
        name = "晨雾纸面 · 深色",
        base = Color(0xFF111C25),
        baseTop = Color(0xFF182732),
        baseBottom = Color(0xFF0B141C),
        cardTop = Color(0xFF1C2E3B),
        cardBottom = Color(0xFF14222E),
        rim = Color(0xFF7FA8C9).copy(alpha = 0.34f),
        accent = Color(0xFF8FC0DE),
        ink = Color(0xFFE6F1F7),
        subInk = Color(0xFF9BB3C0),
        grid = Color(0xFF7FA8C9).copy(alpha = 0.13f),
        line = Color(0xFF8FC0DE).copy(alpha = 0.55f),
        desc = "深雾实底 + 同心弧 + 细线卡片；结构同晨雾纸面，明度跟随系统",
    )

    /** 明度跟随系统主题，结构由能力轨道决定：root=网格控制台 / 无 root=同心弧纸面。 */
    fun forRoot(root: Boolean, dark: Boolean = true): Scheme = when {
        root && dark -> ROOT_DARK
        root -> ROOT_LIGHT
        dark -> NO_ROOT_DARK
        else -> NO_ROOT_LIGHT
    }

    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 全新 UI 视觉层（v66 · 壁纸层恢复）=====")
        appendLine("接管点：AuroraBackdrop（整页根底）/ AuroraGlassCard（全部卡片壳）")
        appendLine("根层唯一壁纸源：AuroraStaticBackdrop 一次解码 → 半透明 scrim → 几何层")
        appendLine("卡片壳半透明：AuroraWallpaperArch.cardAlpha() 控制，描边与左竖条保留")
        listOf(ROOT_DARK, ROOT_LIGHT, NO_ROOT_LIGHT, NO_ROOT_DARK).forEach {
            appendLine("  ${it.name}：${it.desc}")
            appendLine("    底 ${it.baseTop} → ${it.baseBottom} · 卡 ${it.cardTop} → ${it.cardBottom} · 描边 ${it.rim}")
        }
        appendLine("  root 后网格 / 无 root 同心弧；卡片左侧强调竖条；顶部 3dp 能力色带")
        appendLine("  明度跟随系统深色/浅色主题，避免深底深字或浅底浅字不可读")
        if (root != null) appendLine("本机解析：${forRoot(root).name}（深色主题示例）")
        appendLine("说明：视觉层为真实渲染组件，不是策略文本；真机观感仍需用户确认")
    }
}

/** 整页不透明新底：盖住根层壁纸，按能力切深空 / 晨雾。 */
@Composable
fun AuroraV2Backdrop(modifier: Modifier = Modifier) {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val s = AuroraUiV2.forRoot(cap.root, isInDarkTheme())
    val dark = isInDarkTheme()
    // v69：观察背景适配结论，换壁纸后根底 scrim 立即跟随
    val adapt = AuroraWallpaperAdapt.snapshot.value
    val scrim = AuroraWallpaperArch.scrimAlpha(dark, AuroraBackgroundPrefs.backdrop)
    // v70：自定义图下 scrim 用背景主色本身，不再盖一层主题色雾改变画面色调
    val scrimTint = if (adapt.hasCustom) adapt.tint else AuroraWallpaperAdapt.blendTint(s.base)
    Box(modifier = modifier.fillMaxSize()) {
        // v66：根层唯一壁纸源。App Profile 等二级页走 AuroraPageBackdrop 用的
        // 是同一份 AuroraBackgroundPrefs / AuroraImageCache，两页观感一致。
        if (AuroraWallpaperArch.hasCustom()) {
            AuroraStaticBackdrop(Modifier.matchParentSize())
        }
        // 半透明主题 scrim：保证文字对比，但不再把自定义图整张盖掉
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            scrimTint.copy(alpha = scrim * (0.9f + adapt.luminance * 0.2f)),
                            scrimTint.copy(alpha = scrim * 0.92f),
                            scrimTint.copy(alpha = scrim),
                        )
                    )
                )
        )
        // 几何层：root 走等距网格，无 root 走柔光同心弧，两者肉眼可辨
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (cap.root) {
                val step = 96.dp.toPx()
                var x = 0f
                while (x <= size.width) {
                    drawLine(s.grid, Offset(x, 0f), Offset(x, size.height), 1f)
                    x += step
                }
                var y = 0f
                while (y <= size.height) {
                    drawLine(s.grid, Offset(0f, y), Offset(size.width, y), 1f)
                    y += step
                }
            } else {
                val c = Offset(size.width * 0.78f, size.height * 0.18f)
                for (r in listOf(0.35f, 0.62f, 0.95f, 1.32f)) {
                    drawCircle(color = s.grid, radius = size.width * r, center = c)
                }
            }
        }
        // 大面积柔光：中心与半径按实际尺寸计算，避免固定像素在不同分辨率上偏到边角
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(s.accent.copy(alpha = if (cap.root) 0.10f else 0.06f), Color.Transparent),
                    center = Offset(size.width * 0.78f, size.height * 0.12f),
                    radius = size.width * 1.35f,
                ),
                center = Offset(size.width * 0.78f, size.height * 0.12f),
                radius = size.width * 1.35f,
            )
        }
        // 顶部能力色带：一眼区分当前是内核态还是只读态
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(Brush.horizontalGradient(listOf(s.accent, s.accent.copy(alpha = 0.15f))))
        )
    }
}

/**
 * 全新卡片壳：实色渐变 + 细描边 + 左侧强调竖条。
 * 保持与 AuroraGlassCard 相同的参数形状，首页各功能卡无需逐个修改。
 */
@Composable
fun AuroraV2Surface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 12.dp,
    content: @Composable () -> Unit,
) {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val s = AuroraUiV2.forRoot(cap.root, isInDarkTheme())
    // v69：卡片色混入壁纸主色、通透度按背景亮度自适应；描边与左竖条保留
    val adapt = AuroraWallpaperAdapt.snapshot.value
    val dark = isInDarkTheme()
    val alpha = AuroraWallpaperArch.cardAlpha(dark, AuroraBackgroundPrefs.backdrop)
    // v70：自定义壁纸下卡面直接以背景主色为基底，描边换同系低对比色，白边消失
    val (cardTop, cardBottom) = AuroraWallpaperAdapt.surfaceColors(s.cardTop, s.cardBottom)
    val rim = AuroraWallpaperAdapt.rimColor(s.rim, dark)
    // v71：卡片只留一层极淡融色底 + 近乎不可见的同系描边，白色框架不再出现
    val softAlpha = (alpha * 0.72f).coerceIn(0.28f, 0.66f)
    var base = modifier
        .fillMaxWidth()
        .background(
            Brush.verticalGradient(listOf(cardTop.copy(alpha = softAlpha), cardBottom.copy(alpha = softAlpha * 0.94f))),
            shape,
        )
        .border(0.4.dp, rim.copy(alpha = rim.alpha * 0.6f), shape)
    if (onClick != null) base = base.clickable(role = Role.Button, onClick = onClick)
    Box(modifier = base) {
        // 极淡文字护底：深壁纸压一点白、浅壁纸压一点深，保证文字对比又不挡壁纸
        val lift = if (adapt.darkBg) Color.White.copy(alpha = 0.10f)
            else if (adapt.lightBg) Color(0xFF0B1420).copy(alpha = 0.045f)
            else Color.Transparent
        if (lift.alpha > 0f) Box(Modifier.matchParentSize().background(lift.copy(alpha = lift.alpha * 0.6f), shape))
        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(contentPadding * 2)
                    .background(Brush.verticalGradient(listOf(s.accent, Color.Transparent)))
            )
            Box(modifier = Modifier.padding(contentPadding).weight(1f)) {
                content()
            }
        }
    }
}
