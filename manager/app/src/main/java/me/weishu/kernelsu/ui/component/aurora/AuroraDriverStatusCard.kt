package me.weishu.kernelsu.ui.component.aurora

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import top.yukonga.miuix.kmp.basic.TextButton

/**
 * 驱动与授信状态卡：把内核驱动层的信息直接摆到首页，与桌面挂件的 root 三态同源。
 *
 * 只读 Natives 与已探测的能力状态，不申请权限、不起服务、不加载任何驱动。
 */
@Composable
fun AuroraDriverStatusCard() {
    val context = LocalContext.current
    val cap by AuroraRootState.state.collectAsState()
    var expanded by remember { mutableStateOf(false) }
    val fg = AuroraTextPrefs.fg()
    val mint = auroraAccentInk()
    val amber = auroraAmberInk()
    val red = if (AuroraTextPrefs.mode == 1) Color(0xFFFF9AA8) else Color(0xFFC24058)

    val level = if (cap.kernelRoot || cap.root && cap.kernelRoot) 2
        else if (cap.root) 1 else 0
    val stateText = when (level) {
        2 -> stringResource(R.string.aurora_widget_root_full)
        1 -> stringResource(R.string.aurora_widget_root_temp)
        else -> stringResource(R.string.aurora_widget_root_none)
    }
    val stateColor = when (level) { 2 -> mint; 1 -> amber; else -> red }

    // Natives 是 JNI 读取，放在 remember 里避免每次重组都跨一次 native 边界
    val detail = remember {
        buildList {
            fun safe(label: String, value: () -> Any?) {
                runCatching { value()?.toString() ?: "—" }
                    .onSuccess { add(label to it) }
                    .onFailure { add(label to "—") }
            }
            safe("内核 KSU 版本") { Natives.version }
            safe("内核 UAPI") { Natives.kernelUAPIVersion }
            safe("管理器 UAPI") { Natives.managerUAPIVersion }
            safe("管理器授信") { if (Natives.isManager) "是" else "否" }
            safe("LKM 模式") { if (Natives.isLkmMode) "是" else "否（内置内核）" }
            safe("内置 LKM") { if (Natives.isLkmBundled) "是" else "否" }
            safe("安全模式") { if (Natives.isSafeMode) "是" else "否" }
            safe("su 兼容") { if (Natives.isSuEnabled()) "开启" else "关闭" }
            safe("超级用户数") { Natives.getSuperuserCount() }
        }
    }

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.aurora_driver_title),
                    fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "收起" else "详情",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = mint,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.horizontalGradient(listOf(stateColor.copy(alpha = 0.22f), Color.Transparent)))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stateText,
                    fontSize = AuroraTextPrefs.fs(11f),
                    fontWeight = FontWeight.Bold,
                    color = stateColor,
                )
            }
            Text(
                text = if (level == 0) "需要加载匹配 KMI 的 kernelsu.ko 并由内核授信"
                       else if (level == 1) "临时提权不等于 KSU 授信，超级用户/模块列表可能为空"
                       else "内核驱动已加载且管理器证书匹配",
                fontSize = AuroraTextPrefs.fs(10f),
                color = AuroraTextPrefs.sub(0.62f),
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box1()
                    detail.forEach { (k, v) ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(k, fontSize = AuroraTextPrefs.fs(10f), color = AuroraTextPrefs.sub(0.62f))
                            Spacer(Modifier.weight(1f))
                            Text(v, fontSize = AuroraTextPrefs.fs(10f), fontWeight = FontWeight.Bold, color = fg)
                        }
                    }
                    TextButton(
                        text = "复制驱动诊断",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = buildString {
                                append("KSUYU · 驱动与授信状态\n").append(stateText).append('\n')
                                detail.forEach { (k, v) -> append(k).append(": ").append(v).append('\n') }
                            }
                            cm.setPrimaryClip(ClipData.newPlainText("KSUYU driver", text))
                            Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

@Composable
private fun Box1() {
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(Brush.horizontalGradient(listOf(Color.Transparent, auroraAccentInk(), Color.Transparent)))
    )
}
