package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * v62 全新 UI 框架：分区式控制台骨架，取代「大标题 + 一串玻璃卡平铺」的旧首页。
 *
 * 视觉语言：编号刻度 / 细线分隔 / 实色面板 / 能力色条 / 紧凑字阶，
 * 不用半透明玻璃、不用壁纸模糊、不用渐进模糊顶栏。
 * root 后与无 root 由 Blueprint 给出两套 chrome、样式与分区顺序。
 */
object AuroraShellV2 {
    // Dp 是内联值类，不能用于 const val（Kotlin 只允许基本类型与 String）
    // v65 密度：卡间距与分区内间距一起收紧，减少「要滑很久才看到功能」
    val GAP = 5.dp
    val DECK_GAP = 3.dp
    val SHAPE: RoundedCornerShape = RoundedCornerShape(16.dp)

    /** 顶栏短标题：页头才是完整 chrome，避免同文案在两处重复出现。 */
    fun chromeTitle(root: Boolean): String = "AURORA"
}

/** 全新页头：默认只占两行，点一下展开完整架构详情（v65 密度优化）。 */
@Composable
fun AuroraV2Header(blueprint: AuroraCoreV2.Blueprint) {
    val dark = isInDarkTheme()
    val adapt = AuroraWallpaperAdapt.snapshot.value
    val (headTop, headBottom) = AuroraWallpaperAdapt.surfaceColors(blueprint.style.cardTop, blueprint.style.cardBottom)
    // v72：页头只留一行标题，删掉状态行、架构术语、竖条、分隔线
    val headAlpha = (AuroraWallpaperArch.cardAlpha(dark, AuroraBackgroundPrefs.backdrop)
        + (adapt.luminance - 0.5f) * -0.04f).coerceIn(0.30f, 0.72f)
    val ink = AuroraWallpaperAdapt.ink(dark, blueprint.style.ink)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AuroraShellV2.SHAPE)
            .background(Brush.verticalGradient(listOf(
                headTop.copy(alpha = headAlpha), headBottom.copy(alpha = headAlpha * 0.94f))))
            .padding(horizontal = 12.dp, vertical = 7.dp),
    ) {
        Text(text = blueprint.headline, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink)
    }
}

/**
 * 分区容器：左侧编号刻度 + 标题 + 细线，内容统一实色面板。
 * 首页所有旧卡调用被装进 5 个 Deck，布局层级与旧版完全不同。
 */
@Composable
fun AuroraV2Deck(
    id: String,
    title: String,
    hint: String,
    style: AuroraUiV2.Scheme,
    collapsed: Boolean = false,
    onToggle: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    // v70：分区标题与细线同样跟随自定义壁纸明暗，避免「白字白线糊在图上」
    val dark = isInDarkTheme()
    val deckInk = AuroraWallpaperAdapt.ink(dark, style.ink)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AuroraShellV2.DECK_GAP),
    ) {
        // v72：分区头只留标题一行，编号框 / 提示 / 折叠符号 / 细线全部删除
        Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = deckInk)
        // 收起 = 不组合：LazyColumn 该 item 只剩标题一行
        if (!collapsed) {
            Column(verticalArrangement = Arrangement.spacedBy(AuroraShellV2.GAP)) {
                content()
            }
        }
    }
}

/** 新页面布局外壳：统一间距与底部留白，取代旧 Column 的 12dp 平铺。 */
@Composable
fun AuroraV2Layout(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.padding(top = 10.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        content()
    }
}

/** 分区蓝图报告，供设计页复制自检。 */
fun auroraV2ShellReport(b: AuroraCoreV2.Blueprint): String = buildString {
    appendLine("===== 全新 UI 框架（v62 · 分区式控制台）=====")
    appendLine("顶栏：${AuroraShellV2.chromeTitle(b.sense.root)}（短标题，无渐进模糊玻璃罩）")
    appendLine("页头：AuroraV2Header 能力徽标 / 轨道 / 档位 / 调度契约")
    appendLine("骨架：AuroraV2Layout + ${b.sections.size} 个 AuroraV2Deck（编号 / 细线 / 实色面板）")
    b.sections.forEach { appendLine("  ${it.id} [${it.slot}] ${it.title} · ${it.hint}") }
    appendLine("样式：${b.style.name} · ${b.style.desc}")
    appendLine("导航栏：${b.nav.summary}（v68 双轨架构，目的地与分区自动分配）")
    appendLine("密度：页头默认两行可展开 / Deck 头部单行 / 每分区独立 LazyColumn item / 功能全展开")
    appendLine("电源态：${AuroraPowerArch.stateLine()}")
    appendLine("分区：全部展开、不折叠（v67 撤销 v66 默认收缩）")
    appendLine("壁纸层：${AuroraWallpaperArch.stateLine(true)}")
    appendLine("旧层已停用：GlassTopAppBar progressiveBlur / blur backdrop / FrostVeil 重复壁纸层")
    appendLine("v66 恢复：根层唯一壁纸 + 半透明 scrim + 半透明卡片壳（与 App Profile 观感一致）")
    appendLine("说明：组件为真实渲染骨架，真机观感仍需用户确认")
}
