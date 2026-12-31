package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text

/**
 * v56 统一设计系统：圆角 / 间距 / 字号 / 色板集中一处，
 * 各卡不再各写一套常量；只存值，不执行任何命令、不联网。
 */
object AuroraTokens {
    val Card: Dp = 22.dp
    val Panel: Dp = 18.dp
    val Chip: Dp = 13.dp
    val Gap: Dp = 9.dp
    val InnerGap: Dp = 7.dp
    val CardPadding: Dp = 12.dp
    val PanelPadding: Dp = 4.dp
    val ChipPaddingH: Dp = 14.dp
    val ChipPaddingV: Dp = 8.dp

    const val TitleFs = 13f
    const val StatusFs = 10f
    const val ChipFs = 11f

    val Accent = Color(0xFF58CDE4)
    val Mint = Color(0xFF43D9A3)
    val Amber = Color(0xFFFFB454)

    /** 标签底色：选中走强调色双层渐变，未选中跟随主题前景做低对比玻璃。 */
    fun chipBrush(primary: Boolean, fg: Color): Brush =
        if (primary) Brush.horizontalGradient(
            listOf(Accent.copy(alpha = 0.34f), Mint.copy(alpha = 0.18f))
        ) else Brush.horizontalGradient(
            listOf(fg.copy(alpha = 0.08f), fg.copy(alpha = 0.05f))
        )
}

/** 一张可分页的内容卡；content 只在被选中时挂载。 */
data class AuroraHubPage(
    val label: String,
    val content: @Composable () -> Unit,
    val rootOnly: Boolean = false,
    val noRootOnly: Boolean = false,
)

/**
 * 声明式页面注册表：所有入口一处登记，root / 非 root 只是过滤视图。
 * 放在顶层避免每次重组重建列表，也避免标签与渲染映射分散在多个 when 分支。
 */
object AuroraHubSpec {
    val pages: List<AuroraHubPage> = listOf(
        AuroraHubPage("隐藏", { AuroraChunqiuHideCard() }, rootOnly = true),
        AuroraHubPage("调试", { AuroraWirelessAdbCard() }, noRootOnly = true),
        AuroraHubPage("外观", { AuroraPersonalizeCard() }, noRootOnly = true),
        AuroraHubPage("检查", { AuroraChunqiuHideCard() }, noRootOnly = true),
        AuroraHubPage("Shizuku", { AuroraShizukuCard() }, noRootOnly = true),
        AuroraHubPage("路线", { AuroraRouteCard() }),
        AuroraHubPage("对照", { AuroraNovaCard() }),
        AuroraHubPage("Profile", { AuroraAppProfileCard() }),
        AuroraHubPage("KPM", { AuroraKpmCard() }),
        AuroraHubPage("设计", { AuroraArchitectureCard() }),
    )

    fun forCapabilities(root: Boolean): List<AuroraHubPage> =
        if (root) pages.filter { !it.noRootOnly } else pages.filter { !it.rootOnly }

    fun summary(root: Boolean): String = buildString {
        val visible = forCapabilities(root)
        appendLine("KSUYU · 设计架构摘要（v56）")
        appendLine("能力：${if (root) "root" else "无 root（只读）"} · 可见页面 ${visible.size} / 注册 ${pages.size}")
        appendLine("设计令牌：卡片 ${AuroraTokens.Card} / 面板 ${AuroraTokens.Panel} / 标签 ${AuroraTokens.Chip} / 间距 ${AuroraTokens.Gap}")
        appendLine("渲染：状态行 + 横滑标签 + 单页挂载；选择态按标签而非下标，能力切换不串页")
        appendLine("页面：" + visible.joinToString(" / ") { it.label })
        appendLine("架构：AuroraTokens 设计系统 / AuroraSection 统一壳 / AuroraHubSpec 声明式注册表 / AuroraHubCard 单一状态源")
        appendLine("文字：统一跟随 AuroraTextPrefs.fg() / fs() / sub()，自定义颜色字号强度不失效")
    }
}

/**
 * 统一分段壳：状态行 + 横滑标签 + 一次只渲染一页。
 * 选择态由调用方按标签持有，能力变化时不会因下标指向不同页面而串页。
 */
@Composable
fun AuroraSection(
    title: String,
    status: String,
    statusOk: Boolean,
    pages: List<AuroraHubPage>,
    selectedLabel: String,
    onSelect: (String) -> Unit,
) {
    if (pages.isEmpty()) return
    val fg = AuroraTextPrefs.fg()
    val current = pages.firstOrNull { it.label == selectedLabel } ?: pages.first()

    Column(verticalArrangement = Arrangement.spacedBy(AuroraTokens.Gap)) {
        AuroraGlassCard(cornerRadius = AuroraTokens.Card, contentPadding = AuroraTokens.CardPadding) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(AuroraTokens.Panel))
                    .background(auroraReadablePanel())
                    .padding(horizontal = AuroraTokens.PanelPadding, vertical = AuroraTokens.PanelPadding),
                verticalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = AuroraTextPrefs.fs(AuroraTokens.TitleFs),
                        fontWeight = FontWeight.Bold,
                        color = fg,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = status,
                        fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
                        color = if (statusOk) AuroraTokens.Mint else AuroraTokens.Amber,
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap),
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    itemsIndexed(pages) { _, page ->
                        AuroraSectionChip(page.label, page.label == current.label) {
                            onSelect(page.label)
                        }
                    }
                }
            }
        }
        // 只挂载被选中的一页；其余卡不参与组合，滑动时无多余重组
        current.content()
    }
}

@Composable
private fun AuroraSectionChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(AuroraTokens.Chip))
            .background(AuroraTokens.chipBrush(primary, fg))
            .clickable(onClick = onClick)
            .padding(horizontal = AuroraTokens.ChipPaddingH, vertical = AuroraTokens.ChipPaddingV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(AuroraTokens.ChipFs),
            fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}

/** 「设计」页：把新架构本身做成可见、可复制的自检卡。 */
@Composable
fun AuroraArchitectureCard() {
    val context = LocalContext.current
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val fg = AuroraTextPrefs.fg()
    AuroraGlassCard(cornerRadius = AuroraTokens.Card, contentPadding = AuroraTokens.CardPadding) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(AuroraTokens.Panel))
                .background(auroraReadablePanel())
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(AuroraTokens.InnerGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "设计架构 · v56",
                    fontSize = AuroraTextPrefs.fs(AuroraTokens.TitleFs),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "统一设计系统 / 单页渲染",
                    fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
                    color = AuroraTextPrefs.sub(0.85f),
                )
            }
            AuroraArchLine("令牌", "卡片 ${AuroraTokens.Card} · 面板 ${AuroraTokens.Panel} · 标签 ${AuroraTokens.Chip} · 间距 ${AuroraTokens.Gap}")
            AuroraArchLine("外壳", "AuroraSection：状态行 + 横滑标签 + 一次只挂载一页")
            AuroraArchLine("注册", "AuroraHubSpec：${AuroraHubSpec.pages.size} 个页面集中登记，按能力过滤")
            AuroraArchLine("选择", "按标签名持有，不按下标；root 状态切换不串页、不重置")
            AuroraArchLine("文字", "统一 fg() / fs() / sub()，主题感知墨色与自定义强度照常生效")
            AuroraArchLine("性能", "注册表置于顶层不随重组重建；静态渐变不逐帧重绘")
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(AuroraTokens.Chip))
                    .background(AuroraTokens.chipBrush(true, fg))
                    .clickable {
                        val text = AuroraHubSpec.summary(cap.root)
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · 设计架构摘要", text))
                        Toast.makeText(context, "架构摘要已复制", Toast.LENGTH_SHORT).show()
                    }
                    .padding(horizontal = AuroraTokens.ChipPaddingH, vertical = AuroraTokens.ChipPaddingV),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "复制架构摘要",
                    fontSize = AuroraTextPrefs.fs(AuroraTokens.ChipFs),
                    fontWeight = FontWeight.Medium,
                    color = auroraAccentInk(),
                )
            }
        }
    }
}

@Composable
private fun AuroraArchLine(label: String, value: String) {
    Text(
        text = "$label · $value",
        fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
        color = AuroraTextPrefs.sub(0.85f),
    )
}
