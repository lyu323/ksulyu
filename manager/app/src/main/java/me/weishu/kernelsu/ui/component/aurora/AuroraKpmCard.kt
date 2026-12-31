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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.getRootShell
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

/**
 * 管理器侧 KPM 控制台：按 SukiSU-Nova 的 KpmRepository / KpmKernelModule
 * 命令面做只读探测 + 用户二次确认式调用，不伪造内核能力。
 *
 * Nova 的 KPM 依赖内核 CONFIG_KPM=y 与 ksud kpm 子命令；本仓库 ksud
 * （userspace/ksud/src/cli.rs 的 enum Commands）没有 kpm 子命令，
 * 所以默认显示「不支持」，探测通过后才开放动作。
 * 许可：SukiSU-Nova 非 kernel 部分 GPL-3.0-or-later，此处为等价重写并署名。
 */
private object AuroraKpmCli {
    private const val KPM_DIR = "/data/adb/kpm"
    fun ksudPath(): String = ksuApp.applicationInfo.nativeLibraryDir + File.separator + "libksud.so"
    private fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"
    fun safeId(s: String): Boolean = s.isNotBlank() && s != "." && s != ".." &&
        s.none { it == '/' || it == '\\' || it.isISOControl() }

    /** 统一走 root shell，返回 (是否成功, 输出)。只读命令也走这里，便于判定支持性。 */
    fun run(args: String): Pair<Boolean, String> = runCatching {
        val out = ArrayList<String>()
        val err = ArrayList<String>()
        val r = getRootShell().newJob()
            .add("${ksudPath()} $args").to(out, err).exec()
        r.isSuccess to (out + err).joinToString("\n").trim().take(4000)
    }.getOrDefault(false to "shell 不可用")

    fun probe(): Pair<Boolean, String> {
        val (ok, text) = run("kpm version")
        val bad = text.contains("unrecognized", true) || text.contains("not found", true) ||
            text.contains("No such command", true) || text.isBlank()
        return (ok && !bad) to text.take(300)
    }

    fun commands(id: String): List<Pair<String, String>> {
        val s = q(id)
        return listOf(
            "版本" to "kpm version",
            "列表(JSON)" to "kpm list --json",
            "列表" to "kpm list",
            "模块信息" to "kpm info $s",
            "命令列表" to "kpm commands $s",
            "帮助" to "kpm help $s",
            "内核日志" to "kpm log $s",
        )
    }

    fun writeCommands(id: String, path: String): List<Pair<String, String>> {
        val s = q(id); val p = q(path)
        return listOf(
            "加载" to "kpm load $p",
            "卸载(运行)" to "kpm unload $s",
            "重载" to "kpm reload $s",
            "控制" to "kpm control $s 0",
            "安装" to "kpm install $p",
            "移除" to "kpm uninstall $s",
        )
    }
}

private val KPM_CYAN = Color(0xFF58CDE4)
private val KPM_MINT = Color(0xFF43D9A3)
private val KPM_AMBER = Color(0xFFFFB454)
private val KPM_VIOLET = Color(0xFF8E9CFF)

@Composable
private fun KpmChip(text: String, on: Boolean, accent: Color = KPM_CYAN, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(
                if (on) Brush.horizontalGradient(listOf(accent.copy(alpha = .34f), KPM_MINT.copy(alpha = .18f)))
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
private fun KpmLine(text: String, color: Color? = null, bold: Boolean = false) {
    Text(text = text, fontSize = AuroraTextPrefs.fs(10f),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color ?: AuroraTextPrefs.sub(0.78f))
}

/** KPM 控制台：默认收起、探测门控、命令复制、写动作二次确认，绝不自动加载。 */
@Composable
fun AuroraKpmCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var supported by remember { mutableStateOf(false) }
    var probeText by remember { mutableStateOf("未探测") }
    var action by remember { mutableIntStateOf(-1) }
    var armed by remember { mutableStateOf("") }
    var output by remember { mutableStateOf("") }
    var id by remember { mutableStateOf("") }
    val fg = AuroraTextPrefs.fg()
    val readCmds = AuroraKpmCli.commands(if (AuroraKpmCli.safeId(id)) id else "module")
    val writeCmds = AuroraKpmCli.writeCommands(if (AuroraKpmCli.safeId(id)) id else "module", "/data/adb/kpm/module.kpm")

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(auroraReadablePanel()).padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "KPM 控制台 · Nova 命令面", fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold, color = fg)
                Box(modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(KPM_VIOLET.copy(alpha = .26f), KPM_CYAN.copy(alpha = .16f))))
                    .padding(horizontal = 9.dp, vertical = 4.dp)) {
                    Text(text = if (supported) "ksud kpm 可用" else "需 CONFIG_KPM=y",
                        fontSize = AuroraTextPrefs.fs(10f), color = KPM_VIOLET)
                }
            }
            KpmLine("管理器侧命令面已整合；内核侧需 CONFIG_KPM=y 与带 kpm 子命令的 ksud", KPM_AMBER)

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                KpmChip(if (open) "收起" else "展开", open, KPM_VIOLET) { open = !open }
                KpmChip("探测支持", false, KPM_CYAN) {
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { AuroraKpmCli.probe() }
                        supported = r.first; probeText = r.second
                        output = if (supported) "探测通过：ksud kpm version 有响应" else
                            "不支持：本仓库 ksud 无 kpm 子命令 / 内核未启用 CONFIG_KPM=y"
                    }
                }
                KpmChip("复制命令面", false, KPM_MINT) {
                    val sb = StringBuilder("KSUYU KPM 命令面（对齐 SukiSU-Nova KpmRepository）\n")
                    readCmds.forEach { sb.append("  [只读] ").append(it.first).append(": ksud ").append(it.second).append("\n") }
                    writeCmds.forEach { sb.append("  [需确认] ").append(it.first).append(": ksud ").append(it.second).append("\n") }
                    sb.append("\n探测：").append(probeText)
                    sb.append("\n许可：SukiSU-Nova 非 kernel 部分 GPL-3.0-or-later，等价重写并署名\n")
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · KPM 命令面", sb.toString()))
                    Toast.makeText(context, "命令面已复制", Toast.LENGTH_SHORT).show()
                }
            }

            if (open) {
                KpmLine("探测：$probeText", if (supported) KPM_MINT else KPM_AMBER, true)
                KpmLine("模块 ID（留空用 module 占位；仅允许安全字符）", bold = true)
                androidx.compose.foundation.text.BasicTextField(
                    value = id,
                    onValueChange = { v -> if (v.length <= 64) id = v },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontSize = AuroraTextPrefs.fs(11f), color = fg),
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                        .background(fg.copy(alpha = 0.07f)).padding(horizontal = 10.dp, vertical = 8.dp),
                    singleLine = true,
                )
                KpmLine("只读命令（直接执行，不改状态）", bold = true)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    readCmds.forEachIndexed { i, c ->
                        KpmChip(c.first, action == i) {
                            action = i
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { AuroraKpmCli.run(c.second) }
                                output = "ksud ${c.second}\n" + r.second.ifBlank { "（无输出）" }
                            }
                        }
                    }
                }
                KpmLine("写动作（点一次选中，再点「确认执行」；不支持时不执行）", KPM_AMBER)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    writeCmds.forEach { c ->
                        KpmChip(c.first, armed == c.second, KPM_AMBER) {
                            armed = if (armed == c.second) "" else c.second
                        }
                    }
                    if (armed.isNotBlank()) {
                        KpmChip("确认执行", false, KPM_MINT) {
                            if (!supported) {
                                output = "未执行：需 CONFIG_KPM=y 与带 kpm 子命令的 ksud"
                            } else {
                                val cmd = armed
                                scope.launch {
                                    val r = withContext(Dispatchers.IO) { AuroraKpmCli.run(cmd) }
                                    output = "ksud $cmd\n成功=${r.first}\n" + r.second.ifBlank { "（无输出）" }
                                    armed = ""
                                }
                            }
                        }
                    }
                }
                if (output.isNotBlank()) {
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(13.dp))
                        .background(fg.copy(alpha = 0.06f)).padding(horizontal = 9.dp, vertical = 8.dp)) {
                        KpmLine(output.take(1200), fg, false)
                    }
                }
                KpmLine("边界：不内置 KPM 载荷、不自动加载、不刷内核、不改 CONFIG_*", KPM_AMBER)
            }
        }
    }
}
