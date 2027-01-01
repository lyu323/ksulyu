package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Text
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private val CqMint = Color(0xFF43D9A3)
private val CqCyan = Color(0xFF58CDE4)
private val CqViolet = Color(0xFF8E9CFF)
private val CqAmber = Color(0xFFFFB454)

/** 可复制文本到剪贴板，并给一次轻量提示。 */
private fun cqCopy(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText("KSUYU · $label", text))
    Toast.makeText(context, "$label 已复制", Toast.LENGTH_SHORT).show()
}

/** 小胶囊按钮，与既有 Aurora 卡片风格一致。 */
@Composable
private fun CqChip(text: String, on: Boolean, accent: Color = CqCyan, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) accent.copy(alpha = 0.28f) else accent.copy(alpha = 0.10f))
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .widthIn(min = 44.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = AuroraTextPrefs.fs(10f),
            fontWeight = if (on) FontWeight.Bold else FontWeight.Normal,
            color = AuroraTextPrefs.fg(),
        )
    }
}

/** 面板内容底板，保证浅色壁纸下文字可读。 */
@Composable
private fun CqPanel(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(auroraReadablePanel())
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) { content() }
}

@Composable
private fun CqLine(text: String, color: Color? = null, bold: Boolean = false) {
    Text(
        text = text,
        fontSize = AuroraTextPrefs.fs(10f),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color ?: AuroraTextPrefs.sub(0.72f),
    )
}

/**
 * 新的「一键隐藏环境」主卡：以春秋检测项词条库为索引，
 * 本地只读自查 → 按设备类型给最小完美隐藏组合 → 用户确认后从 GitHub 官方
 * Release 拉取模块顺序刷入 → 完整重启。无 root 时只保留只读检查与词条库。
 *
 * 合规边界：不内置 keybox / 闭源模块 / 指纹，不自动改属性、不删目录、
 * 不改权限、不做反作弊绕过；所有写动作都需用户点按且走上游 flashModule()。
 */
@Composable
fun AuroraChunqiuHideCard() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val scope = rememberCoroutineScope()
    val cap by AuroraRootState.state.collectAsStateWithLifecycle()
    val installBusy by AuroraHideInstall.busy.collectAsStateWithLifecycle()
    val installStatus by AuroraHideInstall.status.collectAsStateWithLifecycle()
    val failedKeys by AuroraHideInstall.failedKeys.collectAsStateWithLifecycle()
    val needFullReboot by AuroraHideInstall.needFullReboot.collectAsStateWithLifecycle()

    var device by remember { mutableStateOf(ChunqiuDevice.REAL_UNLOCK) }
    var report by remember { mutableStateOf<ChunqiuReport?>(null) }
    var busy by remember { mutableStateOf(false) }
    var panel by remember { mutableIntStateOf(0) }   // 0 收起 / 1 体检 / 2 词条库 / 3 一键隐藏 / 4 配置清单
    var cat by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var showChannels by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(AuroraChunqiuEngine.recommendedKeys(device)) }

    suspend fun refresh() {
        busy = true
        report = AuroraChunqiuEngine.assess(context, device, cap.root)
        busy = false
    }
    // 首次组合时本 effect 一定会跑一次，不要再加 Unit effect 重复采样；
    // 启动引导下沉到 Runtime.Lifecycle 单次门控，避免与 HubCard 各调一次 refresh。
    LaunchedEffect(Unit) { AuroraRuntime.Lifecycle.bootstrap() }
    LaunchedEffect(device, cap.root) { refresh() }

    val rootMode = cap.root
    val r = report

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            // 标题行
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(18.dp).clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(CqMint, CqCyan)))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (rootMode) "一键隐藏环境 · 春秋词条" else "环境检查 · 春秋词条",
                    fontSize = AuroraTextPrefs.fs(14f),
                    fontWeight = FontWeight.Bold,
                    color = AuroraTextPrefs.fg(),
                )
                Spacer(Modifier.weight(1f))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(CqMint.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (r == null) "词条 ${CHUNQIU_ENTRIES.size}" else "命中 ${r!!.hits} · 疑似 ${r!!.suspects}",
                        fontSize = AuroraTextPrefs.fs(10f),
                        color = CqMint,
                    )
                }
            }
            CqLine("文档 ${ChunqiuGuide.VERSION} · 检测器 4.7.1 实测 6 项 · ${if (rootMode) "可一键隐藏" else "无 root：仅只读自查"}")

            // 设备类型（文档用语说明四型）
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ChunqiuDevice.entries.forEach { d ->
                    CqChip(d.label, device == d, CqViolet) {
                        device = d
                        selected = AuroraChunqiuEngine.recommendedKeys(d)
                    }
                }
            }
            CqLine(device.desc)

            // 操作行（横滑，避免竖排撑长首页）
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CqChip(if (busy) "体检中…" else "环境体检", panel == 1, CqCyan) {
                    panel = if (panel == 1) 0 else 1
                    if (panel == 1) scope.launch { refresh() }
                }
                CqChip("词条库", panel == 2, CqViolet) { panel = if (panel == 2) 0 else 2 }
                if (rootMode) {
                    CqChip("一键隐藏", panel == 3, CqMint) { panel = if (panel == 3) 0 else 3 }
                }
                CqChip("配置清单", panel == 4, CqAmber) { panel = if (panel == 4) 0 else 4 }
                CqChip("文档", false, CqCyan) { uriHandler.openUri(ChunqiuGuide.DOC_URL) }
            }

            // ---------- 面板 1：环境体检 ----------
            if (panel == 1) {
                CqPanel {
                    CqLine("本地只读自查 ≠ 检测器结果，仅供定位参考", CqAmber, true)
                    if (r == null) {
                        CqLine("正在采集只读信号…")
                    } else {
                        CqLine("命中 ${r!!.hits} · 疑似 ${r!!.suspects} · 需复验 ${r!!.unknown} · 信号 ${r!!.signals.size} 项",
                            CqMint, true)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            ChunqiuCategory.NAMES.forEachIndexed { i, n ->
                                CqChip(n, cat == i, CqViolet) { cat = i }
                            }
                        }
                        val rows = r!!.byCategory(ChunqiuCategory.IDS[cat])
                        CqLine("【${ChunqiuCategory.NAMES[cat]}】${rows.size} 条", bold = true)
                        Column(
                            modifier = Modifier.heightIn(max = 260.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            rows.take(12).forEach { a ->
                                val c = when (a.status) {
                                    ChunqiuStatus.HIT -> CqAmber
                                    ChunqiuStatus.SUSPECT -> CqViolet
                                    ChunqiuStatus.CLEAR -> CqMint
                                    ChunqiuStatus.UNKNOWN -> null
                                }
                                CqLine("${a.status.label} · ${a.entry.title}", c, a.status != ChunqiuStatus.CLEAR)
                                CqLine("  ${a.evidence}")
                                if (a.status != ChunqiuStatus.CLEAR) CqLine("  办法：${a.entry.fix}")
                            }
                            if (rows.size > 12) CqLine("  … 其余 ${rows.size - 12} 条见复制报告")
                        }
                        CqChip("复制体检报告", false, CqCyan) {
                            cqCopy(context, "环境自查报告", AuroraChunqiuEngine.buildReport(r!!))
                        }
                    }
                }
            }

            // ---------- 面板 2：词条库（按类分页，一次一类） ----------
            if (panel == 2) {
                CqPanel {
                    CqChip("通道释义", showChannels, CqAmber) { showChannels = !showChannels }
                    if (showChannels) {
                        CqLine("4.7.1 说明页通道标记 · 文档未给缩写表，社区实测整理", CqAmber, true)
                        ChunqiuChannels.ITEMS.forEach { (tag, note) -> CqLine("▸ $tag — $note") }
                        CqChip("复制通道释义", false, CqCyan) {
                            cqCopy(context, "通道释义", ChunqiuChannels.text())
                        }
                    } else {
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(fontSize = AuroraTextPrefs.fs(11f), color = AuroraTextPrefs.fg()),
                        modifier = Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(CqCyan.copy(alpha = 0.10f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        decorationBox = { inner ->
                            if (query.isEmpty()) CqLine("搜索词条 / 检测方式 / 解决办法")
                            inner()
                        },
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        ChunqiuCategory.NAMES.forEachIndexed { i, n ->
                            CqChip(n, cat == i, CqViolet) { cat = i }
                        }
                    }
                    val q = query.trim()
                    val list = CHUNQIU_ENTRIES.filter {
                        (q.isEmpty() || it.title.contains(q, true) || it.detect.contains(q, true) || it.fix.contains(q, true)) &&
                            (q.isNotEmpty() || it.category == ChunqiuCategory.IDS[cat])
                    }
                    CqLine(
                        if (q.isNotEmpty()) "【全库搜索】共 ${list.size} 条 · 不受分类限制 · 文档 ${ChunqiuGuide.VERSION}"
                        else "【${ChunqiuCategory.NAMES[cat]}】共 ${list.size} 条 · 文档 ${ChunqiuGuide.VERSION}",
                        bold = true,
                    )
                    Column(
                        modifier = Modifier.heightIn(max = 300.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        list.take(14).forEach { e ->
                            CqLine("▸ ${e.title}", CqMint, true)
                            CqLine("  检测：${e.detect}")
                            CqLine("  办法：${e.fix}")
                            if (e.related.isNotBlank()) CqLine("  关联：${e.related}")
                        }
                        if (list.size > 14) CqLine("  … 其余 ${list.size - 14} 条可用搜索缩小范围")
                    }
                    CqChip(if (q.isNotEmpty()) "复制搜索结果" else "复制该类词条", false, CqCyan) {
                        val text = list.joinToString("\n\n") { e ->
                            "${e.title}\n检测：${e.detect}\n办法：${e.fix}" +
                                (if (e.related.isNotBlank()) "\n关联：${e.related}" else "")
                        }
                        cqCopy(context, "词条库", text + "\n" + ChunqiuGuide.DISCLAIMER)
                    }
                    }
                }
            }

            // ---------- 面板 3：一键隐藏（仅 root） ----------
            if (panel == 3 && rootMode) {
                CqPanel {
                    CqLine("最小完美隐藏环境（${device.label}）", CqMint, true)
                    CqLine(AuroraChunqiuEngine.stackText(device))
                    CqLine("可直刷模块（GitHub 官方 Release，点击切换勾选）", bold = true)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        AuroraHideInstall.CATALOG.forEach { m ->
                            CqChip(m.name, m.key in selected, CqViolet) {
                                selected = if (m.key in selected) selected - m.key else selected + m.key
                            }
                        }
                    }
                    val note = AuroraHideInstall.CATALOG.lastOrNull { it.key in selected }?.note ?: ""
                    if (note.isNotBlank()) CqLine(note)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CqChip(if (installBusy) "刷入中…" else "一键隐藏（拉取并刷入）", true, CqMint) {
                            if (!installBusy && selected.isNotEmpty()) {
                                scope.launch { AuroraHideInstall.run(context, selected) }
                            }
                        }
                        if (failedKeys.isNotEmpty()) {
                            CqChip("仅重试失败项", false, CqAmber) {
                                scope.launch { AuroraHideInstall.run(context, failedKeys) }
                            }
                        }
                        if (needFullReboot) {
                            CqChip("完整重启设备", false, CqAmber) {
                                scope.launch { AuroraHideInstall.fullReboot() }
                            }
                        }
                        CqChip("模块清单", false, CqCyan) {
                            cqCopy(context, "可直刷模块", AuroraChunqiuEngine.buildModuleCatalog())
                        }
                        CqChip("教程", false, CqViolet) { uriHandler.openUri(AuroraHideInstall.KNJW_GUIDE) }
                        CqChip("清除结果", false, CqCyan) { AuroraHideInstall.clear() }
                    }
                    if (installStatus.isNotBlank()) CqLine(installStatus, CqCyan, true)
                    CqLine(AuroraHideInstall.REBOOT_NOTE)
                    CqLine(ChunqiuGuide.SAFETY, CqAmber)
                }
            }

            // ---------- 面板 4：配置清单 ----------
            if (panel == 4) {
                CqPanel {
                    CqLine("文档「最小完美隐藏环境」「模块正确配置」「通用排查」离线索引", bold = true)
                    CqLine("设备类型：${device.label} · ${AuroraChunqiuEngine.stackText(device).lines().first()}")
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        CqChip("复制配置清单", false, CqMint) {
                            cqCopy(context, "隐藏配置清单", AuroraChunqiuEngine.buildFixPlan(device))
                        }
                        CqChip("复制模块推荐", false, CqCyan) {
                            cqCopy(context, "可直刷模块", AuroraChunqiuEngine.buildModuleCatalog())
                        }
                        CqChip("仓库", false, CqViolet) { uriHandler.openUri(ChunqiuGuide.DOC_REPO) }
                    }
                    CqLine("模块正确配置（文档序章）", CqViolet, true)
                    ChunqiuGuide.CONFIG.take(4).forEach { CqLine("  · $it") }
                    CqLine("通用排查（文档说明与反馈）", CqViolet, true)
                    ChunqiuGuide.TROUBLESHOOT.take(3).forEach { CqLine("  · $it") }
                    CqLine(ChunqiuGuide.DISCLAIMER, CqAmber)
                }
            }
        }
    }
}
