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
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.mvc.AuroraMvcAction
import me.weishu.kernelsu.ui.mvc.rememberAuroraMvcController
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
 * 诊断台 + 驱动与授信状态综合卡（v80）。
 *
 * 传入 blueprint 时即「控制台诊断台」：标题用能力态 headline，状态行并入架构档位，
 * 展开区同时给出驱动明细与架构/调度契约；主页页头与功能页共用同一实现，不再两处重复。
 * 只读 Natives 与已探测的能力状态，不申请权限、不起服务、不加载任何驱动。
 * 展开态走 MVC：View 上报 ToggleDetail，状态由 AuroraMvcModel 持有。
 */
@Composable
fun AuroraDriverStatusCard(blueprint: AuroraCoreV2.Blueprint? = null) {
    val context = LocalContext.current
    val cap by AuroraRootState.state.collectAsState()
    val controller = rememberAuroraMvcController()
    val mvc by controller.state.collectAsStateWithLifecycle()
    val expanded = mvc.detailExpanded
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
                    text = blueprint?.headline ?: stringResource(R.string.aurora_driver_title),
                    fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "收起" else "详情",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = mint,
                    modifier = Modifier.clickable { controller.dispatch(AuroraMvcAction.ToggleDetail) },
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
            if (blueprint != null) {
                Text(
                    text = blueprint.statusLine,
                    fontSize = AuroraTextPrefs.fs(11f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
            }
            Text(
                text = if (level == 0) "需加载匹配 KMI 的 kernelsu.ko 并由内核授信"
                       else if (level == 1) "临时提权不等于 KSU 授信"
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
                    if (blueprint != null) {
                        Box1()
                        Text(
                            text = "架构与调度",
                            fontSize = AuroraTextPrefs.fs(11f),
                            fontWeight = FontWeight.Bold,
                            color = mint,
                        )
                        Text(
                            text = "轨道 ${blueprint.trackLabel} · 采样 ${blueprint.directive.intervalMs}ms · ${AuroraPowerArch.current().label}",
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.62f),
                        )
                        Text(
                            text = "样式 ${blueprint.style.name} · 导航栏 ${blueprint.nav.destinationCount} 项",
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.62f),
                        )
                        Text(
                            text = blueprint.nav.summary,
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.62f),
                        )
                        Text(
                            text = AuroraPowerArch.stateLine(),
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.62f),
                        )
                    }
                    TextButton(
                        text = "复制驱动诊断",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val text = buildString {
                                append("KSUYU · 控制台诊断台 / 驱动与授信状态\n").append(stateText).append('\n')
                                detail.forEach { (k, v) -> append(k).append(": ").append(v).append('\n') }
                                if (blueprint != null) {
                                    append('\n').append("架构：").append(blueprint.statusLine).append('\n')
                                    append("轨道 ").append(blueprint.trackLabel)
                                        .append(" · 采样 ").append(blueprint.directive.intervalMs).append("ms\n")
                                    append(blueprint.nav.summary).append('\n')
                                    append(AuroraPowerArch.stateLine()).append('\n')
                                }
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
