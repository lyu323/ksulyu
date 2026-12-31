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
import kotlinx.serialization.json.Json
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.util.getRootShell
import top.yukonga.miuix.kmp.basic.Text
import java.io.File

/**
 * 移植自 SukiSU-Nova（GPL-3.0-or-later）的 AppProfile 增量能力：
 *  - Natives.isVersionLessThan 版本段比较（纯 Kotlin，无 JNI 依赖）
 *  - TemporaryRoot 的授权时长模型与偏好存储
 *  - 内核无关预览（preview mode）的等价只读判定
 *
 * 未移植：Nova 的 getFullVersion / getHookType / isAvcSpoofEnabled /
 * setAvcSpoofEnabled / isMountHideEnabled / setMountHideEnabled 等 external fun
 * —— 这些需要 manager/app/src/main/cpp/jni.cc 里的 JNI 实现，KSUYU 的
 * libkernelsu 没有对应符号，直接声明会 UnsatisfiedLinkError。
 * TemporaryRoot.saveProfile 依赖 ksud temporary-root 子命令，本仓库 ksud
 * （userspace/ksud/src/cli.rs 的 enum Commands）也没有，故做运行时探测后
 * 才允许动作；探测通过时按 Nova 等价参数调用 apply 让所选时长真正生效，
 * 不支持时只给只读状态与复制报告。探测与提交同走一条通道，不再语义错配。
 */
private object NovaVersionCompare {
    /** 源自 SukiSU-Nova/Natives.kt，等价重写并保留语义。 */
    fun isVersionLessThan(v1Full: String, v2Full: String): Boolean {
        fun parts(version: String): List<Int> {
            val simple = Regex("""v\d+(\.\d+)*""").find(version)?.value ?: version
            return simple.trimStart('v').split('.').map { it.toIntOrNull() ?: 0 }
        }
        val a = parts(v1Full); val b = parts(v2Full)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return x < y
        }
        return false
    }
}

private object AuroraTemporaryRoot {
    private const val PREFS = "aurora_temporary_root"
    fun minutes(context: Context) =
        context.getSharedPreferences(PREFS, 0).getInt("minutes", 10).coerceIn(1, 10080)
    fun setMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREFS, 0).edit().putInt("minutes", minutes.coerceIn(1, 10080)).apply()
    }
    fun ksudPath(): String = ksuApp.applicationInfo.nativeLibraryDir + File.separator + "libksud.so"

    /** 只读探测 ksud 是否有 temporary-root 子命令；不写入任何配置。 */
    fun probe(): Pair<Boolean, String> = runCatching {
        val out = ArrayList<String>()
        val r = getRootShell().newJob()
            .add("${ksudPath()} temporary-root --help").to(out, null).exec()
        val text = out.joinToString("\n").trim()
        (r.isSuccess && text.isNotBlank() && !text.contains("unrecognized", true)) to text.take(300)
    }.getOrDefault(false to "探测失败（无 root 或 ksud 不可用）")

    private val profileJson = Json { encodeDefaults = true }

    /**
     * 等价重写 Nova 的 TemporaryRoot.saveProfile：探测通过后用同一条
     * `ksud temporary-root apply <selfUid> <mode> <expectedRoot> <json>` 通道提交，
     * 所选时长（seconds / 直到重启 0 / permanent）写入 mode 真正生效。
     * 仅在用户「选中 → 确认」两步后调用；不新增 JNI、不改 jni.cc。
     */
    fun applyGrant(seconds: Long?, expectedRoot: Boolean): Boolean = runCatching {
        fun quote(value: String) = "'" + value.replace("'", "'\''") + "'"
        val mode = seconds?.toString() ?: "permanent"
        val uid = android.os.Process.myUid()
        val profile = Natives.getAppProfile(ksuApp.packageName, uid)
        val json = profileJson.encodeToString(Natives.Profile.serializer(), profile)
        getRootShell().newJob().add(
            "${quote(ksudPath())} temporary-root apply $uid $mode $expectedRoot ${quote(json)}"
        ).exec().isSuccess
    }.getOrDefault(false)
}

/** 与 Nova 的 AppProfile 已同源文件（逐字节比对仅包名不同）。 */
private val PROFILE_PARITY = listOf(
    "profile/Capabilities.kt", "profile/Groups.kt",
    "ui/component/profile/ProfileConfig.kt", "ui/component/profile/AppProfileConfigMiuix.kt",
    "ui/component/profile/RootProfileConfigMiuix.kt", "ui/component/profile/TemplateConfigMiuix.kt",
    "ui/screen/appprofile/AppProfileScreen.kt", "ui/screen/appprofile/AppProfileUiState.kt",
)

private data class RootGrant(val seconds: Long?, val label: String)

private fun grantOptions(minutes: Int): List<RootGrant> = listOf(
    RootGrant(10L, "10 秒（测试）"),
    RootGrant(600L, "10 分钟"),
    RootGrant(minutes * 60L, "$minutes 分钟"),
    RootGrant(0L, "直到重启"),
)

private val ApCyan = Color(0xFF58CDE4)
private val ApMint = Color(0xFF43D9A3)
private val ApViolet = Color(0xFF8E9CFF)
private val ApAmber = Color(0xFFFFB454)

@Composable
private fun ApChip(text: String, on: Boolean, accent: Color = ApCyan, onClick: () -> Unit) {
    Box(
        modifier = Modifier.clip(RoundedCornerShape(50))
            .background(
                if (on) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.34f), ApMint.copy(alpha = 0.18f)))
                else Brush.horizontalGradient(listOf(accent.copy(alpha = 0.10f), accent.copy(alpha = 0.06f)))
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
private fun ApLine(text: String, color: Color? = null, bold: Boolean = false) {
    Text(text = text, fontSize = AuroraTextPrefs.fs(10f),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color ?: AuroraTextPrefs.sub(0.78f))
}

/** AppProfile 移植卡：默认收起、只读探测、二次确认、不新增 JNI、不自动授权。 */
@Composable
fun AuroraAppProfileCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var minutes by remember { mutableIntStateOf(AuroraTemporaryRoot.minutes(context)) }
    var probeText by remember { mutableStateOf("未探测") }
    var supported by remember { mutableStateOf(false) }
    var armed by remember { mutableIntStateOf(-1) }
    var resultText by remember { mutableStateOf("") }
    val fg = AuroraTextPrefs.fg()
    val options = grantOptions(minutes)

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "AppProfile · Nova 移植", fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold, color = fg)
                Box(modifier = Modifier.weight(1f))
                Box(modifier = Modifier.clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(ApViolet.copy(alpha = .26f), ApCyan.copy(alpha = .16f))))
                    .padding(horizontal = 9.dp, vertical = 4.dp)) {
                    Text(text = "临时 root / 版本比较", fontSize = AuroraTextPrefs.fs(10f), color = ApViolet)
                }
            }
            ApLine("源自 SukiSU-Nova（GPL-3.0-or-later）· 8 个 AppProfile 文件本仓库已同源", ApAmber)

            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ApChip(if (open) "收起" else "展开", open, ApViolet) { open = !open }
                ApChip("检查支持", false, ApCyan) {
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { AuroraTemporaryRoot.probe() }
                        supported = r.first; probeText = r.second
                        resultText = if (supported) "ksud temporary-root 可用" else "不支持：ksud 无 temporary-root 子命令"
                    }
                }
                ApChip("复制移植报告", false, ApMint) {
                    val sb = StringBuilder("KSUYU × SukiSU-Nova AppProfile 移植报告\n")
                    sb.append("已同源（仅包名不同）：\n")
                    PROFILE_PARITY.forEach { sb.append("  ").append(it).append("\n") }
                    sb.append("\n本版移植：\n")
                    sb.append("  · Natives.isVersionLessThan 版本段比较（纯 Kotlin）\n")
                    sb.append("  · TemporaryRoot 授权时长模型与 SharedPreferences 偏好\n")
                    sb.append("  · 内核无关预览的等价只读判定\n")
                    sb.append("\n未移植（需 JNI / ksud 支持）：\n")
                    sb.append("  · getFullVersion / getHookType / isAvcSpoofEnabled / setAvcSpoofEnabled\n")
                    sb.append("  · isMountHideEnabled / setMountHideEnabled（manager/app/src/main/cpp/jni.cc）\n")
                    sb.append("  · ksud temporary-root status/apply（userspace/ksud/src/cli.rs 无该子命令）\n")
                    sb.append("  · 时长对齐 Nova 的 mode=seconds/permanent；探测与提交同走 ksud temporary-root apply\n")
                    sb.append("\n探测结论：").append(probeText).append("\n")
                    sb.append("许可：SukiSU-Nova 非 kernel 部分 GPL-3.0-or-later，保留上游署名\n")
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · AppProfile 移植报告", sb.toString()))
                    Toast.makeText(context, "移植报告已复制", Toast.LENGTH_SHORT).show()
                }
            }

            if (open) {
                ApLine("探测：$probeText", if (supported) ApMint else ApAmber, true)
                ApLine("探测与提交同走 ksud temporary-root；不支持时只给只读状态，不执行任何写动作", ApAmber)
                ApLine("版本比较示例：v2.9.9 < v3.0.0 = " +
                    NovaVersionCompare.isVersionLessThan("v2.9.9", "v3.0.0"))
                ApLine("默认时长 $minutes 分钟（1~10080）", bold = true)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 30, 60).forEach { m ->
                        ApChip("${m}分", minutes == m) {
                            minutes = m; AuroraTemporaryRoot.setMinutes(context, m); armed = -1
                        }
                    }
                }
                ApLine("授权时长（点一次选中，再点「确认提交」；探测通过时写入 ksud 租约，否则不执行）", ApAmber)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEachIndexed { i, g ->
                        ApChip(g.label, armed == i) { armed = if (armed == i) -1 else i }
                    }
                    if (armed >= 0) {
                        ApChip("确认提交(temporary-root apply)", false, ApMint) {
                            if (!supported) {
                                resultText = "未执行：ksud 无 temporary-root 子命令，本仓库只做只读探测"
                            } else {
                                val idx = armed
                                scope.launch {
                                    val sec = options[idx].seconds
                                    val ok = withContext(Dispatchers.IO) {
                                        AuroraTemporaryRoot.applyGrant(sec, true)
                                    }
                                    val mode = sec?.toString() ?: "permanent"
                                    resultText = if (ok) "已提交 ksud temporary-root apply（mode=$mode），所选时长生效" else "提交失败：ksud 拒绝或 shell 不可用"
                                    armed = -1
                                }
                            }
                        }
                    }
                }
                if (resultText.isNotBlank()) ApLine(resultText, if (supported) ApMint else ApAmber, true)
                ApLine("边界：不新增 JNI、不改 jni.cc、不自动授权；不支持时只给只读状态与报告", ApAmber)
            }
        }
    }
}
