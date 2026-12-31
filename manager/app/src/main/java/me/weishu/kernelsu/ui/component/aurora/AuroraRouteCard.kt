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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text

/**
 * 与春秋词条模块实测映射对齐的只读排查引导：
 * 6 项实测异常 → 7 步路线 → 9 组牵制 → 复测节奏。
 * 不含任何写操作、不联网、不改内核与模块配置，仅作为管理器内随手可查的索引。
 */
private data class RouteStep(
    val no: Int,
    val action: String,
    val retest: String,
    val ref: String,
)

private val ROUTE_STEPS = listOf(
    RouteStep(0, "记录现状：模块列表、Xposed 模块、Zygisk 排除策略、伪装类属性",
        "先记录再改，便于二分定位", "stats / check"),
    RouteStep(1, "完整重启（非软重启 / 热重启），开机后等 20 秒~5 分钟再测",
        "必须完整重启，消 KSU 热重启残留", "recipe 1 / recipe 4"),
    RouteStep(2, "最小集复测：只留 root 管理器 + 必需 Zygisk 提供者",
        "每次只改一个变量", "recipe 3"),
    RouteStep(3, "P0 风险应用：FuseFixer + HMA-OSS 黑名单 + 模板；关伪装安装来源",
        "重启后复扫；出现 Zygote 存在异常则反向取舍", "template / recipe 2"),
    RouteStep(4, "P0 异常进程：ps -ef 反查 pid，不叠加审计日志补丁与 procguard",
        "安全补丁 2026/01/01 仅降低检出；有误报可忽略", "recipe 1 / conflicts"),
    RouteStep(5, "P1 三项：Misc(a) 换 LSP；TEE 先判误报；TS Hook 重开或换密钥模块",
        "密钥 / TEE 类改完必须重启再复测", "recipe 3 / 5 / 6"),
    RouteStep(6, "二分定位：每次只启用一个模块 → 重启 → 复扫",
        "侧信道不稳定，先排除偶发命中", "conflicts / recipes"),
)

private data class Conflict(val a: String, val b: String, val note: String)

/** 与词条模块 channels.tsv 同源；文档明确未给出缩写表，仅作定位参考。 */
private val CHANNELS = listOf(
    "dir / pm" to "风险应用双通道；只压一条无效，目录名夹零宽字符会被归一化",
    "gpi / intent / receiver" to "包可见性 / Intent 查询类，HMA-OSS 黑名单主要拦截面",
    "cgroup / ppid / avc" to "异常进程聚类与审计日志泄露通道",
    "keystore / tee" to "证书链与密钥属性比对，误报与偶发命中较多",
    "dex2oat-flags" to "LSP / Xposed 类模块常改（Misc(a)）",
    "side-channel / soft-reboot" to "时序侧信道与热重启残留，先排除偶发",
)

private val ROUTE_CONFLICTS = listOf(
    Conflict("Vold隔离已开启", "Miscellaneous Check(3)", "开 Vold 隔离可能解 Misc(3)，但会写属性触发前者，按更优先一条取舍"),
    Conflict("限制 zygote 权限 INET_GID", "Zygote 存在异常", "风险应用要求除 INET_GID 外全开；出现 GID 3009 缺失则要关掉，方向相反"),
    Conflict("仅还原挂载", "内核卸载模块", "Zygisk 实现模块与 root 管理器的卸载策略冲突，二选一"),
    Conflict("审计日志补丁类内核方案", "环境伪造", "叠加 PathMask procguard 会触发环境伪造，不要同时开"),
    Conflict("伪装安装来源", "隐藏应用列表生效2", "风险应用要关该开关；开关本身对应后者命中"),
    Conflict("输入法预设", "实验性环境一致性判定", "应用隐藏模块不要勾输入法预设"),
    Conflict("PIF 全量属性覆盖", "Environment spoofing(148)", "避免旧版 PIF 全局污染检测器进程视图，仅按需注入"),
    Conflict("Zygisk 排除策略", "元模块挂载", "挂载类手段同源：仅还原挂载 / 换元模块 / PathMask·SUSFS 取其一"),
    Conflict("更换 keybox / RKP 密钥", "attestation 状态", "会改变认证状态且不一定可逆，操作前评估并备份"),
)

private val HITS = listOf(
    "异常进程" to "P0 · cgroup + PPID 聚类 / 审计日志泄露",
    "风险应用" to "P0 · 双通道 pm + dir，包可见性 / Intent",
    "Miscellaneous Check(a)" to "P1 · dex2oat 标志，多为 LSP / Xposed",
    "zygote数值过大" to "P1 · 软重启残留，侧信道不稳定",
    "TEE 环境不可信" to "P1 · 证书链 / 密钥属性，先判误报",
    "Tricky Store Hook" to "P1 · Keystore 侧信道，重开或许消失",
)

private val RtCyan = Color(0xFF58CDE4)
private val RtMint = Color(0xFF43D9A3)
private val RtViolet = Color(0xFF8E9CFF)
private val RtAmber = Color(0xFFFFB454)

@Composable
private fun RtChip(text: String, on: Boolean, accent: Color = RtCyan, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(
                if (on) Brush.horizontalGradient(listOf(accent.copy(alpha = .34f), RtMint.copy(alpha = .18f)))
                else Brush.horizontalGradient(listOf(accent.copy(alpha = .10f), accent.copy(alpha = .06f)))
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
            .widthIn(min = 46.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = AuroraTextPrefs.fs(10f),
            fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
            color = AuroraTextPrefs.fg())
    }
}

@Composable
private fun RtLine(text: String, color: Color? = null, bold: Boolean = false) {
    Text(text = text, fontSize = AuroraTextPrefs.fs(10f),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color ?: AuroraTextPrefs.sub(0.78f))
}

@Composable
private fun RtBlock(content: @Composable () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
        .background(Brush.horizontalGradient(listOf(fg.copy(alpha = .07f), fg.copy(alpha = .03f))))
        .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)) { content() }
}

/** 默认收起、一次只渲染一组；纯只读索引，与词条模块实测映射同源。 */
@Composable
fun AuroraRouteCard() {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("实测", "路线", "牵制", "复测")
    val current = tabs[tab]
    val fg = AuroraTextPrefs.fg()

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(auroraReadablePanel()).padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "环境排查路线 · 4.7.1", fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold, color = fg)
                Box(modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(RtViolet.copy(alpha = .26f), RtCyan.copy(alpha = .16f))))
                    .padding(horizontal = 9.dp, vertical = 4.dp)) {
                    Text(text = "6 项 / 7 步 / 9 牵制", fontSize = AuroraTextPrefs.fs(10f), color = RtViolet)
                }
            }
            RtLine("与词条模块实测映射同源 · 只读引导，不含写操作、不自动隐藏", RtAmber)

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                RtChip(if (open) "收起" else "展开", open, RtViolet) { open = !open }
                RtChip("复制索引", false, RtMint) {
                    val sb = StringBuilder("KSUYU · 环境排查路线（对齐春秋词条模块实测映射）\n")
                    sb.append("\n一、4.7.1 实测异常（6 项）\n")
                    HITS.forEach { (n, d) -> sb.append("  · ").append(n).append(" — ").append(d).append("\n") }
                    sb.append("\n二、排查路线（7 步）\n")
                    ROUTE_STEPS.forEach { sb.append("  ").append(it.no).append(". ").append(it.action)
                        .append("\n     复测: ").append(it.retest).append("  关联: ").append(it.ref).append("\n") }
                    sb.append("\n三、互相牵制（9 组）\n")
                    ROUTE_CONFLICTS.forEach { sb.append("  · ").append(it.a).append(" ↔ ").append(it.b)
                        .append("：").append(it.note).append("\n") }
                    sb.append("\n四、通道标记（文档未给缩写表，释义由社区实测整理）\n")
                    CHANNELS.forEach { (tag, note) -> sb.append("  · ").append(tag).append(" — ").append(note).append("\n") }
                    sb.append("\n五、复测节奏\n  每次只改一个变量 → 重启 → 复扫；密钥/TEE 类必须重启复测；")
                    sb.append("侧信道先排除偶发；文档方案不保证完全生效。\n")
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · 环境排查路线", sb.toString()))
                    Toast.makeText(context, "排查索引已复制", Toast.LENGTH_SHORT).show()
                }
            }

            if (open) {
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    tabs.forEachIndexed { i, name -> RtChip(name, name == current, RtCyan) { tab = i } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    when (current) {
                        "实测" -> HITS.forEach { (n, d) -> RtBlock { RtLine(n, RtMint, true); RtLine(d) } }
                        "路线" -> ROUTE_STEPS.forEach {
                            RtBlock {
                                RtLine("步骤 ${it.no} · ${it.action}", fg, true)
                                RtLine("复测: ${it.retest}")
                                RtLine("关联: ${it.ref}", AuroraTextPrefs.sub(0.62f))
                            }
                        }
                        "牵制" -> ROUTE_CONFLICTS.forEach {
                            RtBlock {
                                RtLine("${it.a} ↔ ${it.b}", RtAmber, true)
                                RtLine(it.note)
                            }
                        }
                        else -> {
                            RtBlock {
                                RtLine("通道标记（文档未给缩写表，社区实测释义）", RtCyan, true)
                                CHANNELS.forEach { (t, n) -> RtLine("$t — $n") }
                            }
                            RtBlock {
                                RtLine("复测节奏", RtMint, true)
                                RtLine("每次只改一个变量 → 重启 → 复扫；密钥 / TEE 类改完必须重启再复测")
                                RtLine("侧信道不稳定，同一环境多次扫描先排除偶发命中")
                                RtLine("完整重启 ≠ 软重启 / 热重启；开机后等 20 秒~5 分钟再测")
                            }
                            RtBlock {
                                RtLine("误报边界", RtAmber, true)
                                RtLine("本地只读自查 ≠ 检测器结果；文档方案受 ROM / 内核 / 模块组合影响，不保证完全生效")
                                RtLine("不存在把全部词条一次性隐藏的可行方案")
                            }
                        }
                    }
                }
                RtLine("边界：不写属性、不删目录、不改权限、不刷模块、不重启、不注入", RtAmber)
            }
        }
    }
}
