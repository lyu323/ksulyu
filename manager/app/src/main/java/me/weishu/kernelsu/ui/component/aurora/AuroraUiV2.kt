package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
 * v61 全新 UI 视觉层：直接接管首页根底与全部卡片壳，不再依赖壁纸透出。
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

    /** 样式名：与设置页「自定义背景」下拉一一对应。 */
    fun styleName(style: Int): String = when (style) {
        AuroraBackgroundPrefs.STYLE_MINT -> "薄荷晨曦"
        AuroraBackgroundPrefs.STYLE_OCEAN -> "深海午夜"
        AuroraBackgroundPrefs.STYLE_VIOLET -> "紫晶黄昏"
        AuroraBackgroundPrefs.STYLE_IMAGE -> "自定义图片"
        AuroraBackgroundPrefs.STYLE_SAKURA -> "樱粉晨光"
        AuroraBackgroundPrefs.STYLE_AMBER -> "琥珀日落"
        AuroraBackgroundPrefs.STYLE_NIGHT -> "极夜深蓝"
        AuroraBackgroundPrefs.STYLE_LIME -> "青柠初夏"
        AuroraBackgroundPrefs.STYLE_ROSE -> "玫瑰序曲"
        AuroraBackgroundPrefs.STYLE_GLACIER -> "冰川之境"
        AuroraBackgroundPrefs.STYLE_MIST -> "雾屿"
        AuroraBackgroundPrefs.STYLE_CORAL -> "珊瑚暖调"
        AuroraBackgroundPrefs.STYLE_FOREST -> "林间"
        AuroraBackgroundPrefs.STYLE_ASTRA -> "星海"
        AuroraBackgroundPrefs.STYLE_SILVER -> "银雾"
        else -> "默认极光"
    }

    /**
     * v77：配色跟随设置页偏好实时生效（此前固定四套实底，导致「薄荷晨曦 / 强调色 /
     * 玻璃通透度 / 玻璃效果主题 / 壁纸可见度」点了全部没反应）。
     * 读取的是 AuroraBackgroundPrefs 的 Compose 可观察 state，在组合中调用会订阅重组。
     */
    fun forRoot(root: Boolean, dark: Boolean = true): Scheme {
        val p = AuroraBackgroundPrefs
        val pal = auroraV2PaletteColors(p.style, dark)
        val accent = p.accentColor()
        val ink = if (dark) Color(0xFFE9F6FA) else Color(0xFF132A33)
        val subInk = if (dark) Color(0xFF8FA9B8) else Color(0xFF4F6E78)
        // 卡片遮盖：壁纸可见度 / 通透度 / 全局通透玻璃 / 自定义图片共同决定
        val alpha = (when (p.backdrop) {
            0 -> 0.92f
            2 -> 0.60f
            else -> 0.80f
        } * when (p.glass) {
            1 -> 1.06f
            2 -> 1.12f
            else -> 1.0f
        } * if (p.translucentGlass) 0.94f else 1.0f
                * if (p.style == AuroraBackgroundPrefs.STYLE_IMAGE) 0.86f else 1.0f)
            .coerceIn(0.52f, 0.96f)
        // 玻璃效果主题：水晶=底色 / 雾面=主色 / 液态=强调色 / 彩玻=点缀色
        val tint = when (p.glassEffect) {
            1 -> pal[1]
            2 -> accent
            3 -> pal[3]
            else -> pal[0]
        }
        val neutral = if (dark) Color(0xFF101D28) else Color(0xFFFFFFFF)
        return Scheme(
            name = styleName(p.style),
            base = pal[0],
            baseTop = pal[1].copy(alpha = if (dark) 0.34f else 0.42f),
            baseBottom = pal[2].copy(alpha = if (dark) 0.30f else 0.36f),
            cardTop = tint.copy(alpha = alpha * 0.34f),
            cardBottom = neutral.copy(alpha = alpha * 0.68f),
            rim = accent.copy(alpha = 0.30f),
            accent = accent,
            ink = ink,
            subInk = subInk,
            grid = Color.Transparent,
            line = accent.copy(alpha = 0.55f),
            desc = "${styleName(p.style)} · 强调色随设置 · 无描边 / 无阴影 / 无柔光 / 无圈",
        )
    }

    fun report(root: Boolean? = null): String = buildString {
        appendLine("===== 全新 UI 视觉层（v61）=====")
        appendLine("接管点：AuroraBackdrop（整页根底）/ AuroraGlassCard（全部卡片壳）")
        appendLine("配色跟随自定义背景 / 强调色 / 通透度 / 玻璃效果 / 壁纸可见度实时生效")
        listOf(ROOT_DARK, ROOT_LIGHT, NO_ROOT_LIGHT, NO_ROOT_DARK).forEach {
            appendLine("  ${it.name}：${it.desc}")
            appendLine("    底 ${it.baseTop} → ${it.baseBottom} · 卡 ${it.cardTop} → ${it.cardBottom} · 描边 ${it.rim}")
        }
        appendLine("  无几何层 / 无柔光 / 无圈 / 无阴影；纯色渐变底或自定义图片 + 顶部 3dp 能力色带")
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
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(s.base)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(s.baseTop, Color.Transparent, s.baseBottom)))
        )
        // 自定义图片：原样清晰透出，不叠暗雾 / 模糊 / 柔光
        if (AuroraBackgroundPrefs.style == AuroraBackgroundPrefs.STYLE_IMAGE &&
            AuroraBackgroundPrefs.imageUri.isNotEmpty()
        ) {
            AuroraStaticBackdrop(Modifier.fillMaxSize())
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
    shape: Shape = RoundedCornerShape(20.dp),
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val s = AuroraUiV2.forRoot(cap.root, isInDarkTheme())
    var base = modifier
        .fillMaxWidth()
        .background(Brush.verticalGradient(listOf(s.cardTop, s.cardBottom)), shape)
    if (onClick != null) base = base.clickable(role = Role.Button, onClick = onClick)
    Box(modifier = base) {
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
