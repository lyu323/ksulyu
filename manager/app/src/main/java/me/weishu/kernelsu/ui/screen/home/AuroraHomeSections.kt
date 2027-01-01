package me.weishu.kernelsu.ui.screen.home

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.aurora.AuroraSchedulerV2
import me.weishu.kernelsu.ui.component.aurora.AuroraBadge
import me.weishu.kernelsu.ui.component.aurora.AuroraDeviceMonitor
import me.weishu.kernelsu.ui.component.aurora.AuroraGlassCard
import me.weishu.kernelsu.ui.component.aurora.AuroraIconTile
import me.weishu.kernelsu.ui.component.aurora.AuroraSectionTitle
import me.weishu.kernelsu.ui.component.aurora.AuroraSplashController
import me.weishu.kernelsu.ui.component.aurora.AuroraTextPrefs
import me.weishu.kernelsu.ui.component.aurora.AuroraWidgetProvider
import me.weishu.kernelsu.ui.component.aurora.AuroraWidgetLiveService
import me.weishu.kernelsu.ui.component.aurora.AuroraStealthPrefs
import me.weishu.kernelsu.ui.component.aurora.AuroraKeepAlive
import me.weishu.kernelsu.ui.component.aurora.auroraReadablePanel
import me.weishu.kernelsu.ui.navigation3.Route
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.FingerprintFacePassword
import top.yukonga.miuix.kmp.icon.symbol.PhoneBackupRestore
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Security2
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import me.weishu.kernelsu.ui.core.AuroraStartup
import me.weishu.kernelsu.ui.core.AuroraCore

private val AuroraMint = Color(0xFF43D9A3)
private val AuroraCyan = Color(0xFF58CDE4)
private val AuroraViolet = Color(0xFF8E9CFF)
private val AuroraAmber = Color(0xFFFFB454)

private const val REPO_URL = "https://github.com/lyu323/ksulyu"
private const val REPO_RELEASES = "https://github.com/lyu323/ksulyu/releases/latest"
private const val UPSTREAM_URL = "https://github.com/tiann/KernelSU"
private const val UPSTREAM_RELEASES = "https://github.com/tiann/KernelSU/releases/latest"
private const val AURORA_CERT_SHA256 = "6b5e159bec47c3b9981fa920188f19f9002f7761ff3e0688e889b84d16f861d2"

private data class BuiltinModule(
    val title: String,
    val summary: String,
    val prop: String,
    val icon: ImageVector,
)

@Composable
private fun builtinModules(): List<BuiltinModule> = listOf(
        BuiltinModule(
            title = stringResource(R.string.aurora_builtin_diag_title),
            summary = stringResource(R.string.aurora_builtin_diag_summary),
            prop = "id=aurora_diagnostics\nname=Aurora Diagnostics\nversion=v1.0\nversionCode=100\nauthor=lyu323\ndescription=Diagnostic helper template for KernelSU Aurora",
            icon = Icons.Rounded.Description,
        ),
        BuiltinModule(
            title = stringResource(R.string.aurora_builtin_theme_title),
            summary = stringResource(R.string.aurora_builtin_theme_summary),
            prop = "id=aurora_theme\nname=Aurora Theme Assets\nversion=v1.0\nversionCode=100\nauthor=lyu323\ndescription=Aurora glass color palette template",
            icon = Icons.Rounded.Style,
        ),
        BuiltinModule(
            title = stringResource(R.string.aurora_builtin_policy_title),
            summary = stringResource(R.string.aurora_builtin_policy_summary),
            prop = "id=aurora_policy\nname=Aurora Policy Sample\nversion=v1.0\nversionCode=100\nauthor=lyu323\ndescription=App Profile / SELinux policy sample template",
            icon = Icons.Rounded.RemoveModerator,
        ),
    )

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
        val accent = if (state.showRootWarning) AuroraAmber else AuroraMint
        AuroraGlassCard(
            onClick = if (!state.isLateLoadMode) actions.onInstallClick else null,
            cornerRadius = 30.dp,
            contentPadding = 0.dp,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 190.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.22f), Color.Transparent),
                            center = androidx.compose.ui.geometry.Offset(880f, 60f),
                            radius = 760f,
                        )
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircleOutline,
                    contentDescription = null,
                    tint = accent.copy(alpha = 0.12f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 18.dp, bottom = 8.dp)
                        .size(132.dp)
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
                                fontSize = 23.sp,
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
                        AuroraBadge(text = "AURORA CORE", accent = AuroraCyan)
                        Spacer(Modifier.width(8.dp))
                        if (mode != null) {
                            AuroraBadge(text = mode, accent = accent)
                            Spacer(Modifier.width(8.dp))
                        }
                        if (state.showCustomLkmBadge) {
                            AuroraBadge(text = stringResource(R.string.home_lkm_custom), accent = AuroraViolet)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AuroraMiniChip(
                            label = "SELinux",
                            value = state.systemInfo.selinuxStatus,
                            accent = AuroraMint,
                            modifier = Modifier.weight(1f),
                        )
                        AuroraMiniChip(
                            label = "Seccomp",
                            value = state.systemInfo.seccompStatus.toString(),
                            accent = AuroraCyan,
                            modifier = Modifier.weight(1f),
                        )
                        AuroraMiniChip(
                            label = "API",
                            value = "${state.kernelUAPIVersion ?: "-"}/${state.managerUAPIVersion}",
                            accent = AuroraViolet,
                            modifier = Modifier.weight(1f),
                        )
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
private fun AuroraMiniChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(accent.copy(alpha = 0.10f))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Text(text = label, fontSize = 11.sp, color = colorScheme.onSurfaceVariantSummary)
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = accent,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

@Composable
fun AuroraInfoCard(state: HomeUiState) {
    val info = state.systemInfo
    val context = LocalContext.current
    val report = rememberAuroraReport(state)
    val copied = stringResource(R.string.aurora_report_copied)
    val selinux = when (info.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    val seccomp = when (info.seccompStatus) {
        -1 -> stringResource(R.string.seccomp_status_not_supported)
        0 -> stringResource(R.string.seccomp_status_disabled)
        1 -> stringResource(R.string.seccomp_status_strict)
        2 -> stringResource(R.string.seccomp_status_filter)
        else -> stringResource(R.string.seccomp_status_unknown)
    }
    val entries = listOf(
        AuroraInfoEntry(MiuixIcons.Symbol.Tags.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_manager_version), info.managerVersion, AuroraCyan),
        AuroraInfoEntry(MiuixIcons.Symbol.Processor.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_kernel), info.kernelVersion, AuroraViolet),
        AuroraInfoEntry(MiuixIcons.Symbol.PhoneBackupRestore.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_device_model), info.deviceModel, AuroraMint),
        AuroraInfoEntry(MiuixIcons.Symbol.FingerprintFacePassword.toImageVector(SymbolWeights.Regular), stringResource(R.string.home_fingerprint), info.fingerprint, Color(0xFFFFB777)),
        AuroraInfoEntry(MiuixIcons.Symbol.Security2.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_selinux_status), selinux, AuroraMint),
        AuroraInfoEntry(MiuixIcons.Symbol.Filter.toImageVector(SymbolWeights.Medium), stringResource(R.string.home_seccomp_status), seccomp, AuroraCyan),
    )
    AuroraGlassCard(contentPadding = 8.dp) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.aurora_device_section),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = stringResource(R.string.aurora_device_section_summary),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                TextButton(
                    text = stringResource(R.string.aurora_copy_report_short),
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("KernelSU diagnostic", report))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.textButtonColorsPrimary(),
                )
            }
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

/** Replaces the old Aurora toolbox: repository links, repo update prompt and upstream links. */
@Composable
fun AuroraRepoCard(state: HomeUiState, actions: HomeActions) {
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_repo_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_repo_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 10.dp),
            )
            AuroraUpdateBanner(state = state, actions = actions)
            AuroraActionRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.aurora_my_repo),
                summary = REPO_URL,
                onClick = { actions.onOpenUrl(REPO_URL) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.aurora_my_releases),
                summary = stringResource(R.string.aurora_my_releases_summary),
                onClick = { actions.onOpenUrl(REPO_RELEASES) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.Refresh,
                title = if (state.updateChecking) stringResource(R.string.aurora_checking_update) else stringResource(R.string.aurora_check_repo_update),
                summary = stringResource(R.string.aurora_check_repo_update_summary),
                onClick = actions.onCheckRepoUpdate,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 55.dp, end = 10.dp, top = 4.dp, bottom = 4.dp)
                    .height(1.dp)
                    .background(colorScheme.dividerLine.copy(alpha = 0.45f))
            )
            AuroraActionRow(
                icon = Icons.Rounded.Star,
                title = stringResource(R.string.aurora_upstream_repo),
                summary = stringResource(R.string.aurora_upstream_repo_summary),
                onClick = { actions.onOpenUrl(UPSTREAM_URL) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.IosShare,
                title = stringResource(R.string.aurora_upstream_updates),
                summary = stringResource(R.string.aurora_upstream_updates_summary),
                onClick = { actions.onOpenUrl(UPSTREAM_RELEASES) },
            )
        }
    }
}

@Composable
private fun AuroraUpdateBanner(state: HomeUiState, actions: HomeActions) {
    val hasUpdate = state.hasUpdate
    val accent = if (hasUpdate) AuroraAmber else AuroraMint
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(accent.copy(alpha = 0.12f))
            .clickable {
                actions.onOpenUrl(REPO_RELEASES)
            }
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AuroraIconTile(
                icon = if (hasUpdate) Icons.Rounded.SystemUpdate else Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = accent,
                size = 38.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasUpdate) {
                        stringResource(R.string.aurora_repo_update_available, state.latestVersionInfo.versionCode)
                    } else {
                        stringResource(R.string.aurora_repo_up_to_date)
                    },
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = state.updateCheckMessage ?: stringResource(R.string.aurora_repo_update_hint),
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }
    Spacer(Modifier.height(4.dp))
}

/** More features: quick shortcuts to existing manager screens. */
@Composable
fun AuroraQuickActionsCard(actions: HomeActions) {
    val items = listOf(
        AuroraQuickAction(R.string.aurora_qa_module_repo, Icons.Rounded.ViewCarousel, AuroraCyan) { actions.onNavigate(Route.ModuleRepo) },
        AuroraQuickAction(R.string.aurora_qa_template, Icons.Rounded.Create, AuroraViolet) { actions.onNavigate(Route.AppProfileTemplate) },
        AuroraQuickAction(R.string.aurora_qa_sulog, Icons.Rounded.Description, AuroraMint) { actions.onNavigate(Route.Sulog) },
        AuroraQuickAction(R.string.aurora_qa_install, Icons.Rounded.SystemUpdate, AuroraAmber) { actions.onNavigate(Route.Install) },
        AuroraQuickAction(R.string.aurora_qa_palette, Icons.Rounded.DesignServices, AuroraCyan) { actions.onNavigate(Route.ColorPalette) },
        AuroraQuickAction(R.string.aurora_qa_about, Icons.Rounded.CheckCircleOutline, AuroraViolet) { actions.onNavigate(Route.About) },
    )
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_quick_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_quick_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 8.dp),
            )
            items.chunked(2).forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    row.forEach { item ->
                        AuroraQuickTile(
                            title = stringResource(item.titleRes),
                            icon = item.icon,
                            accent = item.accent,
                            onClick = item.onClick,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

private data class AuroraQuickAction(
    val titleRes: Int,
    val icon: ImageVector,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
private fun AuroraQuickTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.09f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuroraIconTile(icon, title, tint = accent, size = 32.dp)
        Spacer(Modifier.width(8.dp))
        Text(text = title, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** Built-in module templates (module.prop), not flashable binaries. */
@Composable
fun AuroraBuiltinModulesCard(actions: HomeActions) {
    val context = LocalContext.current
    val copied = stringResource(R.string.aurora_builtin_copied)
    val modules = builtinModules()
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_builtin_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_builtin_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 8.dp),
            )
            modules.forEach { module ->
                AuroraActionRow(
                    icon = module.icon,
                    title = module.title,
                    summary = module.summary,
                    onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("module.prop", module.prop))
                        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                    },
                )
            }
            AuroraActionRow(
                icon = Icons.Rounded.ViewCarousel,
                title = stringResource(R.string.aurora_builtin_open_repo),
                summary = stringResource(R.string.aurora_builtin_open_repo_summary),
                onClick = { actions.onNavigate(Route.ModuleRepo) },
            )
        }
    }
}

@Composable
private fun AuroraActionRow(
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
        appendLine("Signing certificate SHA-256: ${info.signingCertSha256.ifEmpty { "unknown" }}")
        appendLine("Aurora expected certificate: $AURORA_CERT_SHA256")
    appendLine(AuroraStartup.report())
        appendLine("Certificate match: ${info.signingCertSha256.equals(AURORA_CERT_SHA256, ignoreCase = true)}")
    }
}

/** 签名状态、同版本覆盖更新与签名冲突排查（对应 vivo「软件包与现有软件包存在冲突」）。 */
@Composable
fun AuroraSignatureCard(state: HomeUiState, actions: HomeActions) {
    var expanded by remember { mutableStateOf(false) }
    val cert = state.systemInfo.signingCertSha256
    val matched = cert.equals(AURORA_CERT_SHA256, ignoreCase = true)
    val accent = if (matched) AuroraMint else AuroraAmber
    val shortCert = if (cert.length >= 16) "${cert.take(16)}…${cert.takeLast(8)}" else cert.ifEmpty { "unknown" }
    val text = stringResource(R.string.aurora_sign_steps, shortCert, AURORA_CERT_SHA256.take(16))
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_sign_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_sign_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 10.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 4.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.copy(alpha = 0.12f))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AuroraIconTile(
                    icon = if (matched) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                    contentDescription = null,
                    tint = accent,
                    size = 38.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(if (matched) R.string.aurora_sign_matched else R.string.aurora_sign_mismatch),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = stringResource(R.string.aurora_sign_current_cert, shortCert),
                        fontSize = 12.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
            AuroraActionRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.aurora_overwrite_title),
                summary = stringResource(R.string.aurora_overwrite_summary),
                onClick = { expanded = !expanded },
            )
            if (expanded) {
                Text(
                    text = text,
                    fontSize = 13.sp,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
                )
                AuroraActionRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.aurora_overwrite_open_release),
                    summary = REPO_RELEASES,
                    onClick = { actions.onOpenUrl(REPO_RELEASES) },
                )
            }
        }
    }
}


/** 更多功能：更新检查、证书复制、常用页面与官方入口。 */
@Composable
fun AuroraExtrasCard(actions: HomeActions) {
    val context = LocalContext.current
    val copied = stringResource(R.string.aurora_extras_copied)
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_extras_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_extras_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 8.dp),
            )
            AuroraActionRow(
                icon = Icons.Rounded.SystemUpdate,
                title = stringResource(R.string.aurora_extras_check_update),
                summary = REPO_RELEASES,
                onClick = actions.onCheckRepoUpdate,
            )
            AuroraActionRow(
                icon = Icons.Rounded.PlayArrow,
                title = stringResource(R.string.aurora_extras_preview_anim),
                summary = stringResource(R.string.aurora_splash_preview_summary),
                onClick = { AuroraSplashController.request() },
            )
            AuroraActionRow(
                icon = Icons.Rounded.Code,
                title = stringResource(R.string.aurora_extras_copy_cert),
                summary = "${AURORA_CERT_SHA256.take(16)}…",
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("aurora-cert", AURORA_CERT_SHA256))
                    Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                },
            )
            AuroraActionRow(
                icon = Icons.Rounded.CheckCircleOutline,
                title = stringResource(R.string.aurora_extras_open_release),
                summary = REPO_RELEASES,
                onClick = { actions.onOpenUrl(REPO_RELEASES) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.Description,
                title = stringResource(R.string.aurora_extras_upstream),
                summary = UPSTREAM_RELEASES,
                onClick = { actions.onOpenUrl(UPSTREAM_RELEASES) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.DesignServices,
                title = stringResource(R.string.aurora_extras_palette),
                summary = stringResource(R.string.aurora_extras_palette_summary),
                onClick = { actions.onNavigate(Route.ColorPalette) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.Create,
                title = stringResource(R.string.aurora_extras_templates),
                summary = stringResource(R.string.aurora_extras_templates_summary),
                onClick = { actions.onNavigate(Route.AppProfileTemplate) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.ViewCarousel,
                title = stringResource(R.string.aurora_extras_sulog),
                summary = stringResource(R.string.aurora_extras_sulog_summary),
                onClick = { actions.onNavigate(Route.Sulog) },
            )
            AuroraActionRow(
                icon = Icons.Rounded.Style,
                title = stringResource(R.string.aurora_extras_about),
                summary = stringResource(R.string.aurora_extras_about_summary),
                onClick = { actions.onNavigate(Route.About) },
            )
        }
    }
}


private const val AURORA_RELEASE_TAG = "v3.3.2-aurora.31"
private val LKM_RAW_BASE = "https://raw.githubusercontent.com/lyu323/ksulyu/apk-assets/production/lkm/"
private val LKM_BASE = "https://github.com/lyu323/ksulyu/releases/download/" + AURORA_RELEASE_TAG + "/"
private val SUPPORTED_KMIS = listOf(
    "android12-5.10",
    "android13-5.10",
    "android13-5.15",
    "android14-5.15",
    "android14-6.1",
    "android15-6.6",
    "android16-6.12",
    "android17-6.18-kg5",
    "android17-6.18-kg6",
)
private fun lkmAssetUrl(arch: String, kmi: String) = LKM_BASE + "lkm-" + arch + "-" + kmi + "_kernelsu.ko"
private val LKM_ASSETS = SUPPORTED_KMIS.flatMap { kmi ->
    listOf("aarch64" to kmi, "x86_64" to kmi)
}
private fun allLkmUrls(): String = LKM_ASSETS.joinToString("\n") { (arch, kmi) -> lkmAssetUrl(arch, kmi) }

/** 内核与 LKM 全量资产：官方 9 个 KMI × 2 架构，逐条直达下载。 */
@Composable
fun AuroraLkmAssetsCard(actions: HomeActions) {
    val kernel = remember { System.getProperty("os.version") ?: "-" }
    AuroraGlassCard(contentPadding = 8.dp) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = stringResource(R.string.aurora_lkm_title),
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Text(
                text = stringResource(R.string.aurora_lkm_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(start = 4.dp, top = 3.dp, bottom = 6.dp),
            )
            Text(
                text = stringResource(R.string.aurora_lkm_kernel, kernel),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
            )
            var expanded by remember { mutableStateOf(false) }
            AuroraActionRow(
                icon = Icons.Rounded.ExpandMore,
                title = stringResource(R.string.aurora_lkm_expand),
                summary = stringResource(R.string.aurora_lkm_expand_summary, SUPPORTED_KMIS.size),
                onClick = { expanded = !expanded },
            )
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column {
                    Text(
                        text = "官方全量 ${LKM_ASSETS.size} 份 · aarch64 / x86_64 × 9 个 KMI",
                        fontSize = 11.sp,
                        color = colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 4.dp),
                    )
                    LKM_ASSETS.chunked(2).forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            row.forEach { (arch, kmi) ->
                                AuroraKmiChip(
                                    title = "$kmi · $arch",
                                    modifier = Modifier.weight(1f),
                                    onClick = { actions.onOpenUrl(lkmAssetUrl(arch, kmi)) },
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    val context = LocalContext.current
                    TextButton(
                        text = "复制全部 ${LKM_ASSETS.size} 条直链",
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("KSUYU LKM", allLkmUrls()))
                            Toast.makeText(context, "全量 LKM 直链已复制", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.padding(top = 4.dp),
                        colors = ButtonDefaults.textButtonColorsPrimary(),
                    )
                    Text(
                        text = "备用直链：$LKM_RAW_BASE（apk-assets 分支随发布同步）",
                        fontSize = 9.sp,
                        color = colorScheme.onSurfaceVariantSummary,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            AuroraActionRow(
                icon = Icons.Rounded.Folder,
                title = stringResource(R.string.aurora_lkm_all),
                summary = stringResource(R.string.aurora_lkm_all_summary),
                onClick = { actions.onOpenUrl(REPO_RELEASES) },
            )
        }
    }
}

/** KMI 紧凑双列芯片：比 9 行列表更短、更整齐。 */
@Composable
private fun AuroraKmiChip(
    title: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Row(
        modifier = modifier
            .padding(horizontal = 3.dp, vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        colorScheme.primary.copy(alpha = 0.14f),
                        colorScheme.primary.copy(alpha = 0.05f),
                    )
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.Rounded.Memory,
            contentDescription = null,
            tint = AuroraCyan,
            modifier = Modifier.size(14.dp),
        )
        Text(
            text = title,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            color = colorScheme.onSurface,
            modifier = Modifier.padding(start = 5.dp),
        )
    }
}


/** 首页顶部「实时硬件监控」：CPU/GPU 频率与温度、电池温度与功率、整机温度。 */
@Composable
fun AuroraHardwareMonitorCard(active: Boolean = true) {
    val context = LocalContext.current
    // 引用计数采样：只在首页**当前可见**时读 sysfs，切页/退后台立即停，不拖慢滚动
    DisposableEffect(active) {
        if (active) {
            AuroraDeviceMonitor.acquire()
            // 首页可见 = 前台上下文，直接拉起实时服务最可靠
            runCatching { AuroraWidgetProvider.ensureLive(context) }
        }
        onDispose { if (active) AuroraDeviceMonitor.release() }
    }
    val snap by AuroraDeviceMonitor.snapshot.collectAsState()
    // 数组资源只取一次：1s 重组不再重复执行 13 次 stringResource
    val labels = remember { context.resources.getStringArray(R.array.aurora_hw_labels) }
    val extraLabels = remember { context.resources.getStringArray(R.array.aurora_hw_extra_labels) }
    val values = snap.values()
    val extras = snap.extras()
    var expanded by remember { mutableStateOf(false) }
    var liveOn by remember { mutableStateOf(AuroraWidgetLiveService.isOn(context)) }
    var silent by remember { mutableStateOf(AuroraStealthPrefs.silent(context)) }
    var hideRecents by remember { mutableStateOf(AuroraStealthPrefs.hideRecents(context)) }

    AuroraGlassCard(
        onClick = { expanded = !expanded },
        cornerRadius = 22.dp,
        contentPadding = 12.dp,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // 顶部极光状态色条：与桌面挂件、启动动画同一套强调色
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(
                        AuroraMint.copy(alpha = 0.85f),
                        Color(0xFF58CDE4).copy(alpha = 0.55f),
                        Color.Transparent,
                    )))
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Speed,
                    contentDescription = null,
                    tint = AuroraMint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.aurora_hw_title),
                    fontSize = AuroraTextPrefs.fs(14f),
                    fontWeight = FontWeight.Bold,
                    color = colorScheme.onSurface,
                )
                Spacer(Modifier.weight(1f))
                Box(
                    Modifier
                        .size(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(AuroraMint)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    // v63：与 AuroraSchedulerV2 的真实 delay 同源，不再硬编码「1s 采样」
                    // 造成「页头 9000ms / 卡上 1s 采样」的口径矛盾。
                    text = AuroraSchedulerV2.intervalLabel(),
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = AuroraTextPrefs.sub(0.55f),
                )
            }
            for (row in 0 until 2) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    for (col in 0 until 4) {
                        val idx = row * 4 + col
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = labels.getOrElse(idx) { "" },
                                fontSize = AuroraTextPrefs.fs(10f),
                                maxLines = 1,
                                color = AuroraTextPrefs.sub(0.62f),
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = values.getOrElse(idx) { "—" },
                                fontSize = AuroraTextPrefs.fs(13f),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = if (idx == 7) AuroraMint else colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(1.dp)
                            .background(Brush.horizontalGradient(listOf(Color.Transparent, AuroraMint, Color.Transparent)))
                    )
                    extras.forEachIndexed { i, v ->
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = extraLabels.getOrElse(i) { "" },
                                fontSize = AuroraTextPrefs.fs(11f),
                                color = AuroraTextPrefs.sub(0.62f),
                            )
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = v,
                                fontSize = AuroraTextPrefs.fs(11f),
                                fontWeight = FontWeight.Bold,
                                color = colorScheme.onSurface,
                            )
                        }
                    }
                    // 诊断：CPU 各核频率与 GPU 频率命中的节点，帮助定位「—」项
                    val cores = snap.coreFreqsMhz
                    if (cores.isNotEmpty()) {
                        Text(
                            text = "CPU 各核 · " + cores.joinToString(" / ") {
                                String.format(java.util.Locale.US, "%.0f", it)
                            } + " MHz",
                            fontSize = AuroraTextPrefs.fs(10f),
                            color = AuroraTextPrefs.sub(0.62f),
                        )
                    }
                    Text(
                        text = "GPU 频率节点 · " + snap.gpuSource.ifBlank { "—" } +
                            " · 引擎 v" + AuroraCore.engineVersion +
                    " (" + String.format(java.util.Locale.US, "%.1f",
                        AuroraDeviceMonitor.engineSampleNanos.value / 1_000_000f) + " ms)" +
                    " · 采样通道 " + AuroraDeviceMonitor.shellChannel.value,
                        fontSize = AuroraTextPrefs.fs(10f),
                        color = AuroraTextPrefs.sub(0.55f),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_hw_copy),
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("KSUYU hardware", snap.asText(labels, extraLabels)))
                            Toast.makeText(context, R.string.aurora_hw_copied, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_widget_add),
                        onClick = {
                            val ok = AuroraWidgetProvider.requestPin(context)
                            if (!ok) Toast.makeText(context, R.string.aurora_widget_manual, Toast.LENGTH_LONG).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.aurora_widget_hint),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.50f),
                    )
                    TextButton(
                        text = if (liveOn) stringResource(R.string.aurora_widget_live_off)
                               else stringResource(R.string.aurora_widget_live_on),
                        onClick = {
                            val next = !liveOn
                            AuroraWidgetLiveService.setOn(context, next)
                            liveOn = next
                            AuroraWidgetProvider.renderLatest(context)
                            Toast.makeText(context,
                                if (next) R.string.aurora_widget_live_started
                                else R.string.aurora_widget_live_stopped,
                                Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_widget_battery_opt),
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.aurora_widget_battery_opt_hint),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.50f),
                    )
                    // 后台隐藏：静默通知 + 隐藏最近任务卡片，划卡/清后台不再打断实时刷新
                    Text(
                        text = stringResource(R.string.aurora_stealth_title),
                        fontSize = AuroraTextPrefs.fs(11f),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = AuroraKeepAlive.status(context),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.55f),
                    )
                    TextButton(
                        text = if (silent) stringResource(R.string.aurora_stealth_silent_off)
                               else stringResource(R.string.aurora_stealth_silent_on),
                        onClick = {
                            val next = !silent
                            AuroraStealthPrefs.setSilent(context, next)
                            silent = next
                            Toast.makeText(context,
                                if (next) R.string.aurora_stealth_silent_started
                                else R.string.aurora_stealth_silent_stopped,
                                Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = if (hideRecents) stringResource(R.string.aurora_stealth_recents_off)
                               else stringResource(R.string.aurora_stealth_recents_on),
                        onClick = {
                            val next = !hideRecents
                            AuroraStealthPrefs.setHideRecents(context, next)
                            hideRecents = next
                            runCatching {
                                val atm = context.getSystemService(android.app.ActivityManager::class.java)
                                atm?.appTasks?.forEach { task ->
                                    runCatching { task.setExcludeFromRecents(next) }
                                }
                            }
                            Toast.makeText(context,
                                if (next) R.string.aurora_stealth_recents_started
                                else R.string.aurora_stealth_recents_stopped,
                                Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.aurora_stealth_hint),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.50f),
                    )
                    // 后台自动运行：把系统里会冻结 1s 实时服务的开关逐个放行
                    Text(
                        text = stringResource(R.string.aurora_keepalive_title),
                        fontSize = AuroraTextPrefs.fs(11f),
                        fontWeight = FontWeight.Bold,
                        color = colorScheme.onSurface,
                    )
                    Text(
                        text = if (AuroraKeepAlive.exactAlarmReady(context))
                            stringResource(R.string.aurora_keepalive_exact_ok)
                        else stringResource(R.string.aurora_keepalive_exact_need),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.55f),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_keepalive_exact),
                        onClick = {
                            if (!AuroraKeepAlive.openExactAlarm(context))
                                Toast.makeText(context, R.string.aurora_keepalive_open_fail, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_keepalive_autostart),
                        onClick = {
                            if (!AuroraKeepAlive.openAutoStart(context))
                                Toast.makeText(context, R.string.aurora_keepalive_open_fail, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_widget_battery_opt),
                        onClick = {
                            if (!AuroraKeepAlive.openBatteryOptimization(context))
                                Toast.makeText(context, R.string.aurora_keepalive_open_fail, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(
                        text = stringResource(R.string.aurora_keepalive_restart),
                        onClick = {
                            AuroraWidgetLiveService.setOn(context, false)
                            AuroraWidgetProvider.ensureLive(context)
                            AuroraKeepAlive.scheduleWatchdog(context)
                            Toast.makeText(context, R.string.aurora_keepalive_restarted, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = stringResource(R.string.aurora_keepalive_hint),
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.50f),
                    )
                }
            }
            Text(
                text = stringResource(if (expanded) R.string.aurora_hw_collapse else R.string.aurora_hw_expand) +
                    (if (expanded) "" else stringResource(R.string.aurora_widget_expand_suffix)),
                fontSize = AuroraTextPrefs.fs(10f),
                color = AuroraTextPrefs.sub(0.45f),
            )
        }
    }
}


/**
 * KSU 官方功能直达：对照 tiann/KernelSU main 后确认 261 个 Kotlin 源文件与全部 res
 * 已在本仓库 main 全量存在（0 缺失）；这里把官方已有、但首页不易到达的功能做成入口。
 */
@Composable
fun AuroraUpstreamCard(actions: HomeActions) {
    var expanded by remember { mutableStateOf(false) }
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF58CDE4)
    val entries = listOf(
        "模块仓库" to Route.ModuleRepo,
        "调色板" to Route.ColorPalette,
        "App Profile 模板" to Route.AppProfileTemplate,
        "超级用户日志" to Route.Sulog,
        "安装 / 刷入" to Route.Install,
    )
    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(auroraReadablePanel())
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "官方功能直达",
                    fontSize = AuroraTextPrefs.fs(13f),
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "上游 261 个源码文件已全量同步",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = AuroraTextPrefs.sub(0.60f),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (expanded) "收起" else "展开",
                    fontSize = AuroraTextPrefs.fs(10f),
                    color = accent,
                    modifier = Modifier.clickable { expanded = !expanded },
                )
            }
            AnimatedVisibility(visible = expanded, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    for ((name, route) in entries) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(accent.copy(alpha = 0.14f), accent.copy(alpha = 0.05f))
                                    )
                                )
                                .clickable { actions.onNavigate(route) }
                                .padding(horizontal = 11.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = name,
                                fontSize = AuroraTextPrefs.fs(11f),
                                fontWeight = FontWeight.Medium,
                                color = fg,
                            )
                        }
                    }
                    Text(
                        text = "对照来源：github.com/tiann/KernelSU main · 官方模块 / 模板 / 脚本 / WebUI / 调色板等能力均已在包内",
                        fontSize = AuroraTextPrefs.fs(9f),
                        color = AuroraTextPrefs.sub(0.50f),
                    )
                }
            }
        }
    }
}
