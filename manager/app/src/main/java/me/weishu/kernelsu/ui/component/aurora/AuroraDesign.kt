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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.launch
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
        AuroraHubPage("内核", { AuroraKernelCard() }),
        AuroraHubPage("设计", { AuroraArchitectureCard() }),
    )

    fun forCapabilities(root: Boolean): List<AuroraHubPage> =
        if (root) pages.filter { !it.noRootOnly } else pages.filter { !it.rootOnly }

    fun summary(root: Boolean): String = buildString {
        val visible = forCapabilities(root)
        appendLine("KSUYU · 设计架构摘要")
        appendLine("能力：${if (root) "root" else "无 root（只读）"} · 可见页面 ${visible.size} / 注册 ${pages.size}")
        appendLine("设计令牌：卡片 ${AuroraTokens.Card} / 面板 ${AuroraTokens.Panel} / 标签 ${AuroraTokens.Chip} / 间距 ${AuroraTokens.Gap}")
        appendLine("渲染：状态行 + 横滑标签 + 单页挂载；选择态按标签而非下标，能力切换不串页")
        appendLine("页面：" + visible.joinToString(" / ") { it.label })
        appendLine("架构：AuroraRuntime 十七层容器 / AuroraCoreV2 管线内核 / AuroraUiScheme 双风格双架构 / AuroraPerfScheduler 双轨调度 / AuroraRenderPolicy 系统 UI 架构 / AuroraFrameArch 流畅度架构 / AuroraKernelArch 内核层 / AuroraHubSpec 声明式注册表")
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
    style: AuroraUiScheme.Style = AuroraUiScheme.NO_ROOT,
) {
    if (pages.isEmpty()) return
    val fg = AuroraTextPrefs.fg()
    // 选择态解析收敛到策略层：label 失效时回退首个并同步回调用方，
    // 不再出现 selectedLabel 与实际渲染页长期不一致（v59 修复）。
    val labels = pages.map { it.label }
    val (resolved, needSync) = AuroraRenderPolicy.resolveLabel(selectedLabel, labels)
    LaunchedEffect(resolved, needSync) { if (needSync) onSelect(resolved) }
    val current = pages.first { it.label == resolved }

    Column(verticalArrangement = Arrangement.spacedBy(style.gap)) {
        AuroraGlassCard(cornerRadius = style.card, contentPadding = style.cardPadding) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(style.panel))
                    .background(auroraReadablePanel())
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(style.innerGap),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        fontSize = AuroraTextPrefs.fs(style.titleFs),
                        fontWeight = FontWeight.Bold,
                        color = fg,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = status,
                        fontSize = AuroraTextPrefs.fs(style.statusFs),
                        color = if (statusOk) style.mint else style.amber,
                    )
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(style.innerGap),
                    contentPadding = PaddingValues(horizontal = 1.dp),
                ) {
                    itemsIndexed(pages) { _, page ->
                        AuroraSectionChip(page.label, page.label == current.label, style) {
                            onSelect(page.label)
                        }
                    }
                }
            }
        }
        // 只挂载被选中的一页；其余卡不参与组合，滑动时无多余重组
        if (AuroraRenderPolicy.shouldMount(current.label, resolved)) current.content()
    }
}

@Composable
private fun AuroraSectionChip(
    text: String,
    primary: Boolean,
    style: AuroraUiScheme.Style,
    onClick: () -> Unit,
) {
    val fg = AuroraTextPrefs.fg()
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(style.chip))
            .background(style.chipBrush(primary, fg))
            .clickable(onClick = onClick)
            .padding(horizontal = style.chipPaddingH, vertical = style.chipPaddingV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(style.chipFs),
            fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}

/**
 * 「设计」页 · v66：运行时 / UI 架构 / 流畅度 / 调度 / 风格 / 观测 六分页，
 * 把全部架构层做成可见、可复制的自检卡；只读，不执行任何写动作。
 */
@Composable
fun AuroraArchitectureCard() {
    val context = LocalContext.current
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val fg = AuroraTextPrefs.fg()
    val adbGranted = remember(cap.shizuku, cap.root) {
        AuroraWirelessAdb.secureSettingsGranted(context)
    }
    val capability = AuroraRuntime.Capability(cap.root, cap.shizuku, adbGranted)
    val arch = AuroraUiScheme.architecture(capability.root)
    val style = AuroraUiScheme.forCapability(capability.root)
    val plan = AuroraRuntime.Scheduling.plan(capability)
    var panel by remember { mutableIntStateOf(0) }
    val tabs = listOf("运行时", "UI 架构", "流畅度", "调度", "风格", "观测")

    fun copyOut(label: String, text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · $label", text))
        Toast.makeText(context, "$label 已复制", Toast.LENGTH_SHORT).show()
    }

    AuroraGlassCard(cornerRadius = style.card, contentPadding = style.cardPadding) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(style.panel))
                .background(auroraReadablePanel())
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(style.innerGap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "系统架构 · v66",
                    fontSize = AuroraTextPrefs.fs(style.titleFs),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "${capability.level} · 管线内核 · ${style.name}",
                    fontSize = AuroraTextPrefs.fs(style.statusFs),
                    color = AuroraTextPrefs.sub(0.85f),
                )
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(style.innerGap),
            ) {
                itemsIndexed(tabs) { i, name ->
                    AuroraArchChip(name, panel == i, style) { panel = i }
                }
            }

            when (panel) {
                0 -> {
                    AuroraArchLine("容器", "AuroraRuntime 十七层容器 / AuroraCoreV2 五阶段管线内核")
                    AuroraRuntime.LAYERS.forEach { (name, desc) -> AuroraArchLine(name, desc) }
                    AuroraArchLine("门控", AuroraRuntime.Gate.reason(capability))
                }
                1 -> {
                    AuroraArchLine("本机架构", "${arch.name} · 默认页「${arch.defaultPage}」· 标题「${arch.title}」")
                    AuroraRenderPolicy.LAYERS.forEach { (name, desc) -> AuroraArchLine(name, desc) }
                    arch.layers.forEach { AuroraArchLine("分层", it) }
                    val visible = AuroraHubSpec.forCapabilities(capability.root).map { it.label }
                    val (resolved, needSync) = AuroraRenderPolicy.resolveLabel(arch.defaultPage, visible)
                    AuroraArchLine("选择解析", "传入 ${arch.defaultPage} → 解析 $resolved · 需同步 $needSync")
                }
                2 -> {
                    AuroraFrameArch.Recomposition.values().forEach { AuroraArchLine(it.label, it.rule) }
                    AuroraFrameArch.IoMerge.values().forEach { AuroraArchLine(it.label, it.rule) }
                    AuroraArchLine("帧预算", "${AuroraFrameArch.FRAME_BUDGET_MS}ms / 启动 ${AuroraFrameArch.STARTUP_BUDGET_MS}ms")
                }
                3 -> {
                    AuroraArchLine("本机计划", plan.summary)
                    AuroraArchLine("判定", plan.reason)
                    AuroraPerfScheduler.Track.values().forEach {
                        AuroraArchLine(it.label, "可写=${it.allowWrite} · 并发 ${it.maxConcurrent} · 预算 ${it.ioBudgetMs}ms · 间隔 ${it.baseIntervalMs}ms")
                    }
                    AuroraPerfScheduler.Tier.values().forEach { AuroraArchLine(it.label, it.desc) }
                    AuroraArchLine("交互", arch.interaction)
                    AuroraArchLine("调度", arch.scheduling)
                }
                4 -> {
                    listOf(AuroraUiScheme.ROOT, AuroraUiScheme.NO_ROOT).forEach {
                        AuroraArchLine(it.name, it.desc)
                        AuroraArchLine("视觉", "卡片 ${it.card} / 面板 ${it.panel} / 标签 ${it.chip} / 间距 ${it.gap} / 浓度 ${it.panelAlpha}")
                    }
                    AuroraArchLine("本机风格", "${style.name} · ${style.desc}")
                    AuroraArchLine("双架构", "${AuroraUiScheme.ROOT_ARCH.name} / ${AuroraUiScheme.NO_ROOT_ARCH.name}")
                    AuroraArchLine("视觉层", AuroraRuntime.Visual.state(capability.root))
                    AuroraArchLine("视觉", "${AuroraUiV2.forRoot(capability.root).desc}")
                    AuroraArchLine("管线", AuroraRuntime.Pipeline.state(capability))
                    AuroraArchLine("调度契约", AuroraSchedulerV2.resolve(AuroraSchedulerV2.Track.values()[if (capability.root) 0 else 1]).summary)
                    AuroraArchLine("导航栏", AuroraNavArch.forRoot(capability.root).summary)
                    AuroraArchLine("电源态", AuroraPowerArch.stateLine())
                    AuroraArchLine("壁纸层", AuroraWallpaperArch.stateLine(true))
                    AuroraArchLine("分区层", AuroraDeckArch.stateLine())
                    AuroraArchLine("启动层", AuroraBootArch.stateLine())
                    AuroraArchLine("新框架", "AuroraV2Header + ${AuroraCoreV2.assemble(AuroraCoreV2.sense(AuroraRootState.state.value, capability.adbSecure)).sections.size} 个 AuroraV2Deck 分区")
                    AuroraArchLine("明度", "跟随系统深色/浅色主题，四套配色保证文字可读")
                }
                else -> {
                    AuroraArchLine("生命周期", AuroraRuntime.Lifecycle.state())
                    AuroraArchLine("帧观测", AuroraRuntime.Frames.stats())
                    AuroraArchLine("缓存", AuroraRuntime.Cache.stats())
                    AuroraArchLine("缓存键", AuroraRuntime.Cache.keys().joinToString(" / ").ifEmpty { "（空）" })
                    AuroraArchLine("内核", AuroraRuntime.Kernel.summary())
                    AuroraArchLine("调度", AuroraRuntime.Scheduling.summary(capability))
                    AuroraArchLine("采样", "内核指纹命中即复用；按调度档位节流")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(style.innerGap)) {
                AuroraArchAction("复制架构摘要", style) {
                    val t0 = System.nanoTime()
                    val text = AuroraHubSpec.summary(capability.root) + "\n" +
                        AuroraRenderPolicy.report(arch.defaultPage, AuroraHubSpec.forCapabilities(capability.root).map { it.label })
                    AuroraRuntime.Frames.record("架构摘要", t0, System.nanoTime())
                    copyOut("架构摘要", text)
                }
                AuroraArchAction("复制流畅度报告", style) {
                    copyOut("流畅度架构报告", AuroraFrameArch.report(AuroraRuntime.Frames.snapshot()))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(style.innerGap)) {
                AuroraArchAction("复制 UI 架构", style) {
                    copyOut("系统 UI 架构", AuroraRenderPolicy.report(arch.defaultPage, AuroraHubSpec.forCapabilities(capability.root).map { it.label }) + "\n" + AuroraUiScheme.report(capability.root))
                }
                AuroraArchAction("复制调度报告", style) {
                    copyOut("性能调度架构", AuroraPerfScheduler.report(capability))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(style.innerGap)) {
                AuroraArchAction("复制 UI 风格", style) {
                    copyOut("UI 风格与双架构", AuroraUiScheme.report(capability.root) + "\n" + AuroraUiV2.report(capability.root) + "\n" + auroraV2ShellReport(AuroraRuntime.Pipeline.blueprint(capability)))
                }
                AuroraArchAction("复制管线架构", style) {
                    copyOut("管线与调度架构", AuroraCoreV2.report(AuroraRuntime.Pipeline.blueprint(capability)) + "\n" + AuroraSchedulerV2.report())
                }
                AuroraArchAction("复制导航栏架构", style) {
                    copyOut("双轨导航栏架构", AuroraNavArch.report(capability.root))
                }
                AuroraArchAction("复制耗电架构", style) {
                    copyOut("底层耗电架构", AuroraPowerArch.report())
                }
                AuroraArchAction("复制壁纸架构", style) {
                    copyOut("壁纸层架构", AuroraWallpaperArch.report())
                }
                AuroraArchAction("复制启动架构", style) {
                    copyOut("启动动画架构", AuroraBootArch.report())
                }
                AuroraArchAction("复制完整诊断", style) {
                    scope.launch {
                        val t0 = System.nanoTime()
                        val text = AuroraRuntime.Diagnostics.fullReport(context, capability, ChunqiuDevice.REAL_UNLOCK)
                        AuroraRuntime.Frames.record("完整诊断", t0, System.nanoTime())
                        copyOut("完整系统诊断", text)
                    }
                }
            }
            AuroraArchLine("边界", "策略层只描述约束；真机帧率与续航未做逐帧对比验证")
        }
    }
}

@Composable
private fun AuroraArchChip(
    text: String,
    primary: Boolean,
    style: AuroraUiScheme.Style,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(style.chip))
            .background(style.chipBrush(primary, AuroraTextPrefs.fg()))
            .clickable(onClick = onClick)
            .padding(horizontal = style.chipPaddingH, vertical = style.chipPaddingV),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(style.chipFs),
            fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}

@Composable
private fun AuroraArchAction(text: String, style: AuroraUiScheme.Style, onClick: () -> Unit) =
    AuroraArchChip(text, true, style, onClick)

@Composable
private fun AuroraArchLine(label: String, value: String) {
    Text(
        text = "$label · $value",
        fontSize = AuroraTextPrefs.fs(AuroraTokens.StatusFs),
        color = AuroraTextPrefs.sub(0.85f),
    )
}
