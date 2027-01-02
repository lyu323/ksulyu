package me.weishu.kernelsu.ui.screen.home

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.component.aurora.AuroraDriverStatusCard
import me.weishu.kernelsu.ui.component.aurora.AuroraHubCard
import me.weishu.kernelsu.ui.component.aurora.AuroraLkmLocalCard
import me.weishu.kernelsu.ui.component.aurora.AuroraShizukuCard
import me.weishu.kernelsu.ui.component.miuix.WarningCard

/**
 * 分区内容装配唯一事实来源：主页与「功能」页按同一份 slot 表渲染真实卡片，
 * 避免功能页重复实现或退化成索引列表。
 */
@Composable
fun AuroraSectionContent(
    slot: String,
    state: HomeUiState,
    actions: HomeActions,
    monitorActive: Boolean,
) {
                        when (slot) {
                            "authorize" -> AuroraShizukuCard()
                            "hardware" -> {
                                if (state.checkUpdateEnabled) {
                                    UpdateCard(state = state, actions = actions)
                                }
                                if (state.showManagerPrBuildWarning) {
                                    WarningCard(stringResource(id = R.string.home_pr_build_warning), level = WarningLevel.Notice)
                                } else if (state.showKernelPrBuildWarning) {
                                    WarningCard(stringResource(id = R.string.home_pr_kernel_warning), level = WarningLevel.Notice)
                                }
                                if (state.showGkiWarning) {
                                    WarningCard(stringResource(id = R.string.home_gki_warning), level = WarningLevel.Notice)
                                }
                                if (state.requiresNewKernel) {
                                    WarningCard(
                                        stringResource(
                                            id = if (state.canInstallKernelUpdate) R.string.require_kernel_version else R.string.require_kernel_version_gki
                                        ),
                                        onClick = if (state.canInstallKernelUpdate) actions.onInstallClick else null
                                    )
                                }
                                if (state.requiresNewManager) {
                                    WarningCard(stringResource(id = R.string.require_manager_version))
                                }
                                if (state.showLkmUpdate) {
                                    WarningCard(
                                        message = stringResource(R.string.home_lkm_update_available),
                                        level = WarningLevel.Notice,
                                        onClick = actions.onInstallClick,
                                    )
                                }
                                if (state.showRootWarning) {
                                    WarningCard(stringResource(id = R.string.grant_root_failed))
                                }
                                AuroraHardwareMonitorCard(active = monitorActive)
                            }
                            "tools" -> AuroraHubCard()
                            "kernel" -> {
                                AuroraUpstreamCard(actions = actions)
                                AuroraLkmLocalCard()
                                AuroraDriverStatusCard()
                            }
                            "status" -> {
                                AuroraStatusCard(state = state, actions = actions)
                                AuroraQuickActionsCard(actions = actions)
                            }
                            "extras" -> {
                                AuroraInfoCard(state = state)
                                AuroraRepoCard(state = state, actions = actions)
                                AuroraSignatureCard(state = state, actions = actions)
                                AuroraExtrasCard(actions = actions)
                                AuroraBuiltinModulesCard(actions = actions)
                                AuroraLkmAssetsCard(actions = actions)
                                SupportLinks(
                                    onOpenUrl = actions.onOpenUrl,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
}
