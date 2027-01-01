package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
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
    val GAP = 8.dp
    val DECK_GAP = 6.dp
    val SHAPE: RoundedCornerShape = RoundedCornerShape(16.dp)

    /** 顶栏短标题：页头才是完整 chrome，避免同文案在两处重复出现。 */
    fun chromeTitle(root: Boolean): String = "AURORA"
}

/** 全新页头：默认只占两行，点一下展开完整架构详情（v65 密度优化）。 */
@Composable
fun AuroraV2Header(blueprint: AuroraCoreV2.Blueprint) {
    val s = blueprint.style
    var expanded by remember { mutableStateOf(false) }
    // v70：页头与所有卡片共用背景适配结论，不再是一块不透明白卡
    val adapt by AuroraWallpaperAdapt.state.collectAsStateWithLifecycle()
    val dark = isInDarkTheme()
    val (headTop, headBottom) = AuroraWallpaperAdapt.surfaceColors(s.cardTop, s.cardBottom)
    // 读 adapt 让换壁纸时页头立即重组，按亮度微调通透度
    val headAlpha = (AuroraWallpaperArch.cardAlpha(dark, AuroraBackgroundPrefs.backdrop)
        + (adapt.luminance - 0.5f) * -0.04f).coerceIn(0.40f, 0.90f)
    val ink = AuroraWallpaperAdapt.ink(dark, s.ink)
    val subInk = AuroraWallpaperAdapt.subInk(dark, s.subInk)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AuroraShellV2.SHAPE)
            .background(Brush.verticalGradient(listOf(
                headTop.copy(alpha = headAlpha), headBottom.copy(alpha = headAlpha * 0.94f))))
            .clickable { expanded = !expanded }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(26.dp)
                    .background(s.accent, AuroraShellV2.SHAPE)
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = blueprint.headline,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = ink,
                )
                Text(
                    text = blueprint.statusLine,
                    fontSize = 11.sp,
                    color = subInk,
                )
            }
            Text(
                text = if (expanded) "收起" else "详情",
                fontSize = 10.sp,
                color = s.accent,
            )
        }
        Text(
            text = "轨道 ${blueprint.trackLabel} · 采样 ${blueprint.directive.intervalMs}ms · ${AuroraPowerArch.current().label} (×${AuroraPowerArch.current().intervalScale})",
            fontSize = 10.sp,
            color = subInk,
        )
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(AuroraWallpaperAdapt.rimColor(s.line, isInDarkTheme()))
            )
            Text(text = blueprint.gate.reason, fontSize = 11.sp, color = subInk)
            Text(
                text = "分区 ${blueprint.sections.joinToString("  ") { it.id }} · 样式 ${s.name}",
                fontSize = 10.sp,
                color = s.accent,
            )
            Text(
                text = "导航栏 ${blueprint.nav.track.label} · ${blueprint.nav.destinationCount} 项 · 角标=${if (blueprint.nav.badgeEnabled) "开" else "关"} · 重加载=${if (blueprint.nav.heavyPageLoads) "开" else "关"}",
                fontSize = 10.sp,
                color = subInk,
            )
            Text(text = AuroraPowerArch.stateLine(), fontSize = 10.sp, color = subInk)
            Text(
                text = "分区 ${blueprint.sections.joinToString("  ") { it.id }} · 全部展开",
                fontSize = 10.sp,
                color = s.accent,
            )
        }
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
    val deckSub = AuroraWallpaperAdapt.subInk(dark, style.subInk)
    val deckLine = AuroraWallpaperAdapt.rimColor(style.line.copy(alpha = 0.35f), dark)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(AuroraShellV2.DECK_GAP),
    ) {
        // v65：编号 + 标题 + 提示压到同一行，细线单独 1dp，Deck 头部少占一行
        // v66：整行可点折叠；收起时完全不组合内部卡片，首页滚动距离大幅缩短
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.then(
                if (onToggle != null) Modifier.clickable { onToggle() } else Modifier
            ),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(5.dp))
                    .background(style.accent.copy(alpha = 0.16f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(text = id, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = style.accent)
            }
            Spacer(Modifier.width(7.dp))
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = deckInk)
            Spacer(Modifier.width(7.dp))
            Text(
                text = hint,
                fontSize = 9.sp,
                maxLines = 1,
                color = deckSub,
                modifier = Modifier.weight(1f),
            )
            if (onToggle != null) {
                Text(
                    text = if (collapsed) "＋" else "－",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = style.accent,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(deckLine)
        )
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
