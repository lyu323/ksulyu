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
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.Text

/** 与 SukiSU Nova（圈内「杂鱼」）官方 README Features 逐条对照；只读索引，不改内核。 */
private data class NovaFeature(
    val name: String,
    val state: String,
    val note: String,
    val src: String,
)

private val NOVA_FEATURES = listOf(
    NovaFeature("内核级 su / App Profile", "已对齐",
        "上游 KernelSU v3.3.2 能力：按应用配置 uid / gid / capabilities / SELinux 域与挂载命名空间",
        "kernel/policy/app_profile.c · uapi/app_profile.h"),
    NovaFeature("KPM 内核补丁模块", "需驱动",
        "依赖 CONFIG_KPM=y，非 GKI 还需 KALLSYMS；管理侧只做状态与索引，不在 APK 内伪造加载能力",
        "kernel/extension/kpm.c · kernel/extension/kpm/* · KpmRepository.kt"),
    NovaFeature("内置 Zygisk（NyaZygisk）", "需驱动",
        "官方把运行状态放首页；本仓库以只读状态卡对照，不注入 Zygote",
        "manager/.../ui/screen/home · kernel/extension"),
    NovaFeature("主题商店（.fpt / 多源镜像）", "索引",
        "浏览、安装、投稿与审核属服务端能力；本版只对齐本地玻璃/强调色/文字参数自定义",
        "ThemeStoreRepository.kt · ThemeDownloadStore.kt"),
    NovaFeature("内核扩展中心", "需驱动",
        "CPU/vvar 伪装、AVC 日志欺骗、版本伪装、SUSFS、挂载视图隐藏，全部依赖内核扩展",
        "kernel/extension/susfs_extension.c · kernel/extension/*"),
    NovaFeature("内置 SUSFS 管理", "需驱动",
        "一键隐藏配置需带 SUSFS 补丁的内核；本仓库的春秋词条卡只做只读自查与配置引导",
        "SuSFSScreen.kt · SuSFSUiState.kt · susfs_extension.h"),
    NovaFeature("双 UI / Miuix / Material 3", "已对齐",
        "Miuix 玻璃卡、启动动画、模块横幅与排序；Aurora 文字颜色/字号/强度自定义",
        "InstallMiuix.kt · WebUIMiuix.kt · AuroraGlassCard"),
    NovaFeature("临时 root / 内核无关预览", "索引",
        "本仓库有 18 份内置 LKM 自动适配与只读预览能力；临时授权由管理器与内核共同决定",
        "InstallScreen.kt · InstallUtils.kt · assets/lkm"),
)

private const val NOVA_REPO = "https://github.com/SukiSU-Nova/SukiSU-Nova"

private val NOVA_SOURCES = listOf(
    "kernel/policy/app_profile.c", "kernel/policy/allowlist.c", "kernel/supercall/supercall.c",
    "kernel/extension/susfs_extension.c", "kernel/extension/kpm.c", "kernel/extension/kpm/kpm.c",
    "uapi/app_profile.h", "uapi/supercall.h",
    "manager/app/src/main/java/com/sukisu/nova/ui/screen/susfs/SuSFSScreen.kt",
    "manager/app/src/main/java/com/sukisu/nova/data/repository/KpmRepository.kt",
    "manager/app/src/main/java/com/sukisu/nova/data/repository/ThemeStoreRepository.kt",
    "manager/app/src/main/java/com/sukisu/nova/ui/webui/WebUIScreen.kt",
    "manager/app/src/main/java/com/sukisu/nova/ui/screen/install/InstallScreen.kt",
    "userspace/ksud/Cargo.toml",
)

private val NovaCyan = Color(0xFF58CDE4)
private val NovaMint = Color(0xFF43D9A3)
private val NovaViolet = Color(0xFF8E9CFF)
private val NovaAmber = Color(0xFFFFB454)

@Composable
private fun NovaChip(text: String, on: Boolean, accent: Color = NovaCyan, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(
                if (on) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.34f), NovaMint.copy(alpha = 0.18f)))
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
private fun NovaLine(text: String, color: Color? = null, bold: Boolean = false) {
    Text(text = text, fontSize = AuroraTextPrefs.fs(10f),
        fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
        color = color ?: AuroraTextPrefs.sub(0.78f))
}

/**
 * 分支特性对照卡：默认收起、状态分页一次只渲染一组，横滑 chip，
 * 文字跟随 AuroraTextPrefs，绘制调用恒定；纯只读索引，不做内核侧伪装。
 */
@Composable
fun AuroraNovaCard() {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var open by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(0) }
    val fg = AuroraTextPrefs.fg()
    val tabs = listOf("全部", "已对齐", "索引", "需驱动")
    val current = tabs[tab]

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 9.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = "分支特性对照 · 杂鱼", fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold, color = fg)
                Box(modifier = Modifier.weight(1f))
                Box(
                    modifier = Modifier.clip(RoundedCornerShape(50))
                        .background(
                            Brush.horizontalGradient(
                                listOf(NovaViolet.copy(alpha = 0.26f), NovaCyan.copy(alpha = 0.16f))
                            )
                        )
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                ) {
                    Text(text = "SukiSU Nova · 8 项", fontSize = AuroraTextPrefs.fs(10f), color = NovaViolet)
                }
            }
            NovaLine("官方 README Features 逐条对照 · 只读索引，不改内核、不注入 Zygote", NovaAmber)

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                NovaChip(if (open) "收起" else "展开", open, NovaViolet) { open = !open }
                NovaChip("复制清单", false, NovaCyan) {
                    val sb = StringBuilder("KSUYU × SukiSU Nova 特性对照（官方 README Features）\n")
                    NOVA_FEATURES.forEach { f ->
                        sb.append("[").append(f.state).append("] ").append(f.name).append("\n  ")
                            .append(f.note).append("\n  源码: ").append(f.src).append("\n")
                    }
                    sb.append("\n核心源码路径索引:\n")
                    NOVA_SOURCES.forEach { sb.append("  ").append(it).append("\n") }
                    sb.append("\n仓库: ").append(NOVA_REPO)
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("KSUYU · 分支特性对照", sb.toString()))
                    Toast.makeText(context, "对照清单已复制", Toast.LENGTH_SHORT).show()
                }
                NovaChip("源码仓库", false, NovaMint) { uriHandler.openUri(NOVA_REPO) }
            }

            if (open) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabs.forEachIndexed { i, name -> NovaChip(name, name == current, NovaCyan) { tab = i } }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NOVA_FEATURES.filter { current == "全部" || it.state == current }.forEach { f ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(fg.copy(alpha = 0.07f), fg.copy(alpha = 0.03f))
                                    )
                                )
                                .padding(horizontal = 9.dp, vertical = 7.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            val c = when (f.state) {
                                "已对齐" -> NovaMint
                                "索引" -> NovaCyan
                                else -> NovaAmber
                            }
                            NovaLine("[" + f.state + "] " + f.name, c, true)
                            NovaLine(f.note)
                            NovaLine("源码: " + f.src, AuroraTextPrefs.sub(0.62f))
                        }
                    }
                    NovaLine("内核侧能力（KPM / SUSFS / NyaZygisk）依赖驱动与 CONFIG_* 配置，管理器 APK 无法单独变出来", NovaAmber)
                    NovaLine("核心源码路径 " + NOVA_SOURCES.size + " 条已随「复制清单」输出")
                }
            }
        }
    }
}
