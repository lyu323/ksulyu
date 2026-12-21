package me.weishu.kernelsu.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.aurora.AuroraBadge
import me.weishu.kernelsu.ui.component.aurora.AuroraGlassCard
import me.weishu.kernelsu.ui.component.aurora.AuroraIconTile
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.FingerprintFacePassword
import top.yukonga.miuix.kmp.icon.symbol.PhoneBackupRestore
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Security2
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

private val AuroraMint = Color(0xFF43D9A3)
private val AuroraCyan = Color(0xFF58CDE4)

@Composable
fun AuroraStatusCard(
    state: HomeUiState,
    actions: HomeActions,
) {
    val ksuVersion = state.ksuVersion
    if (ksuVersion != null) {
        val safeSuffix = if (state.isSafeMode) " · ${stringResource(R.string.safe_mode)}" else ""
        val lateSuffix = if (state.isLateLoadMode) " · ${stringResource(R.string.jailbreak_mode)}" else ""
        val mode = when (state.lkmMode) {
            true -> "LKM"
            false -> "GKI"
            null -> null
        }
        val accent = if (state.showRootWarning) Color(0xFFFFB454) else AuroraMint
        AuroraGlassCard(
            onClick = if (!state.isLateLoadMode) actions.onInstallClick else null,
            cornerRadius = 30.dp,
            contentPadding = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 178.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.20f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(920f, 80f),
                            radius = 720f,
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.13f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 8.dp)
                        .size(126.dp)
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AuroraIconTile(
                            icon = Icons.Rounded.CheckCircleOutline,
                            contentDescription = null,
                            tint = accent,
                            size = 46.dp,
                        )
                        Spacer(Modifier.width(13.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.home_working) + safeSuffix + lateSuffix,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(
                                    R.string.home_working_version,
                                    "$ksuVersion-${state.kernelUAPIVersion}"
                                ),
                                fontSize = 13.sp,
                                color = colorScheme.onSurfaceVariantSummary,
                                modifier = Modifier.padding(top = 3.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (mode != null) {
                            AuroraBadge(text = mode, accent = accent)
                            Spacer(Modifier.width(8.dp))
                        }
                        if (state.showCustomLkmBadge) {
                            AuroraBadge(text = stringResource(R.string.home_lkm_custom), accent = AuroraCyan)
                        }
                    }
                    Text(
                        text = stringResource(
                            if (state.isLateLoadMode) R.string.aurora_status_late_hint else R.string.aurora_status_update_hint
                        ),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        }
    } else {
        AuroraGlassCard(
            onClick = if (!state.isLateLoadMode) actions.onInstallClick else null,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AuroraIconTile(Icons.Rounded.ErrorOutline, null, tint = colorScheme.error)
                Spacer(Modifier.width(13.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            if (state.kernelVersion.isGKI()) R.string.home_not_installed else R.string.home_unsupported
                        ),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(
                            if (state.kernelVersion.isGKI()) R.string.home_click_to_install else R.string.home_unsupported_reason
                        ),
                        fontSize = 13.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    if (state.isSELinuxPermissive) {
                        TextButton(
                            text = stringResource(R.string.home_jailbreak),
                            onClick = actions.onJailbreakClick,
                            colors = ButtonDefaults.textButtonColorsPrimary(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AuroraInfoCard(systemInfo: SystemInfo) {
    val selinux = when (systemInfo.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    val seccomp = when (systemInfo.seccompStatus) {
        -1 -> stringResource(R.string.seccomp_status_not_supported)
        0 -> stringResource(R.string.seccomp_status_disabled)
        1 -> stringResource(R.string.seccomp_status_strict)
        2 -> stringResource(R.string.seccomp_status_filter)
        else -> stringResource(R.string.seccomp_status_unknown)
    }
    val entries = listOf(
        AuroraInfoEntry(MiuixIcons.Symbol.Tags.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_manager_version), systemInfo.managerVersion, AuroraCyan),
        AuroraInfoEntry(MiuixIcons.Symbol.Processor.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_kernel), systemInfo.kernelVersion, Color(0xFF8E9CFF)),
        AuroraInfoEntry(MiuixIcons.Symbol.PhoneBackupRestore.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_device_model), systemInfo.deviceModel, AuroraMint),
        AuroraInfoEntry(MiuixIcons.Symbol.FingerprintFacePassword.toImageVector(SymbolWeights.Regular), stringResource(R.string.home_fingerprint), systemInfo.fingerprint, Color(0xFFFFB777)),
        AuroraInfoEntry(MiuixIcons.Symbol.Security2.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_selinux_status), selinux, AuroraMint),
        AuroraInfoEntry(MiuixIcons.Symbol.Filter.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_seccomp_status), seccomp, AuroraCyan),
    )
    AuroraGlassCard(contentPadding = 8.dp) {
        Column {
            entries.forEachIndexed { index, entry ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AuroraIconTile(entry.icon, entry.title, tint = entry.tint, size = 38.dp)
                    Spacer(Modifier.width(13.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = entry.title,
                            fontSize = 13.sp,
                            color = colorScheme.onSurfaceVariantSummary,
                        )
                        Text(
                            text = entry.value,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onSurface,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
                if (index != entries.lastIndex) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 63.dp, end = 14.dp)
                            .height(1.dp)
                            .background(colorScheme.dividerLine.copy(alpha = 0.45f))
                    )
                }
            }
        }
    }
}

private data class AuroraInfoEntry(
    val icon: ImageVector,
    val title: String,
    val value: String,
    val tint: Color,
)

@Composable
fun AuroraToolboxCard(state: HomeUiState, actions: HomeActions) {
    val context = LocalContext.current
    val report = rememberAuroraReport(state)
    val copied = stringResource(R.string.aurora_report_copied)
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_toolbox_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_toolbox_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 8.dp),
            )
            AuroraToolRow(
                icon = Icons.Rounded.ContentCopy,
                title = stringResource(R.string.aurora_copy_report),
                summary = stringResource(R.string.aurora_copy_report_summary),
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("KernelSU diagnostic", report))
                    Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                }
            )
            AuroraToolRow(
                icon = Icons.Rounded.IosShare,
                title = stringResource(R.string.aurora_share_report),
                summary = stringResource(R.string.aurora_share_report_summary),
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "KernelSU Aurora diagnostic")
                        putExtra(Intent.EXTRA_TEXT, report)
                    }
                    context.startActivity(Intent.createChooser(intent, context.getString(R.string.aurora_share_report)))
                }
            )
            AuroraToolRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.aurora_upstream_updates),
                summary = stringResource(R.string.aurora_upstream_updates_summary),
                onClick = { actions.onOpenUrl("https://github.com/tiann/KernelSU/releases/latest") }
            )
        }
    }
}

@Composable
private fun AuroraToolRow(
    icon: ImageVector,
    title: String,
    summary: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuroraIconTile(icon, title, tint = AuroraCyan, size = 38.dp)
        Spacer(Modifier.width(13.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
            Text(
                summary,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Text(
            "›",
            fontSize = 24.sp,
            color = colorScheme.onSurfaceVariantSummary,
            modifier = Modifier.padding(end = 6.dp),
        )
    }
}

@Composable
private fun rememberAuroraReport(state: HomeUiState): String {
    val info = state.systemInfo
    val selinux = when (info.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    return buildString {
        appendLine("KernelSU Aurora diagnostic report")
        appendLine("Manager: ${info.managerVersion} (${state.currentManagerVersionCode})")
        appendLine("KernelSU: ${state.ksuVersion ?: "not installed"}, kernel API: ${state.kernelUAPIVersion ?: "-"}")
        appendLine("Mode: ${when (state.lkmMode) { true -> "LKM"; false -> "GKI"; null -> "unknown" }}")
        appendLine("Kernel: ${info.kernelVersion}")
        appendLine("Device: ${info.deviceModel}")
        appendLine("Fingerprint: ${info.fingerprint}")
        appendLine("SELinux: $selinux (${info.selinuxStatus})")
        appendLine("Seccomp: ${info.seccompStatus}")
        appendLine("Safe mode: ${state.isSafeMode}; late load: ${state.isLateLoadMode}")
    }
}
