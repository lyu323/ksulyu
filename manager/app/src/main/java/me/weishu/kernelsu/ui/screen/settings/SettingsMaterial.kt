package me.weishu.kernelsu.ui.screen.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.DisplaySettings
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LayersClear
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.component.aurora.AuroraSplashController
import me.weishu.kernelsu.ui.component.material.ExpressiveScaffold
import me.weishu.kernelsu.ui.component.material.SegmentedColumn
import me.weishu.kernelsu.ui.component.material.SegmentedDropdownItem
import me.weishu.kernelsu.ui.component.material.SegmentedListItem
import me.weishu.kernelsu.ui.component.material.SegmentedSwitchItem
import me.weishu.kernelsu.ui.component.material.SendLogBottomSheet
import me.weishu.kernelsu.ui.component.material.SnackBarHost
import me.weishu.kernelsu.ui.component.material.expressiveTopAppBarColors
import me.weishu.kernelsu.ui.component.uninstalldialog.UninstallDialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.mvc.AuroraMvcAction
import me.weishu.kernelsu.ui.mvc.rememberAuroraMvcController

/**
 * @author weishu
 * @date 2023/1/1.
 */
@Composable
fun SettingPagerMaterial(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val snackBarHost = remember { SnackbarHostState() }
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    var showBottomSheet by remember { mutableStateOf(false) }

    UninstallDialog(
        show = showUninstallDialog.value,
        onDismissRequest = { showUninstallDialog.value = false }
    )

    ExpressiveScaffold(
        topBar = {
            TopBar(scrollBehavior = scrollBehavior)
        },
        snackbarHost = { SnackBarHost(hostState = snackBarHost, modifier = Modifier.padding(bottom = bottomInnerPadding)) },
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
        ) {
            KsuIsValid {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.SystemUpdate,
                                title = stringResource(id = R.string.settings_check_update),
                                summary = stringResource(id = R.string.settings_check_update_summary),
                                checked = uiState.checkUpdate,
                                onCheckedChange = actions.onSetCheckUpdate
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.SystemUpdateAlt,
                                title = stringResource(id = R.string.settings_module_check_update),
                                summary = stringResource(id = R.string.settings_check_update_summary),
                                checked = uiState.checkModuleUpdate,
                                onCheckedChange = actions.onSetCheckModuleUpdate
                            )
                        }
                    )
                )
            }

            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = buildList {
                    add {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.DisplaySettings,
                            title = stringResource(id = R.string.settings_ui_mode),
                            summary = stringResource(id = R.string.settings_ui_mode_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_style_miuix),
                                stringResource(id = R.string.aurora_style_material),
                                stringResource(id = R.string.aurora_style_native),
                                stringResource(id = R.string.aurora_style_classic),
                                stringResource(id = R.string.aurora_style_glass),
                                stringResource(id = R.string.aurora_style_cinema),
                                stringResource(id = R.string.aurora_style_compact),

                            ),
                            selectedIndex = uiState.uiStyle,
                            onItemSelected = actions.onSetUiStyle
                        )
                    }
                    add {
                        SegmentedListItem(
                            onClick = actions.onOpenTheme,
                            headlineContent = { Text(stringResource(id = R.string.settings_theme)) },
                            supportingContent = { Text(stringResource(id = R.string.settings_theme_summary)) },
                            leadingContent = { Icon(Icons.Filled.Palette, stringResource(id = R.string.settings_theme)) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                }
            )

            // MVC：背景下拉的选中态来自 Model，选择动作上报 Controller
            val mvcController = rememberAuroraMvcController()
            val mvc by mvcController.state.collectAsStateWithLifecycle()

            val bgContext = LocalContext.current
            val bgPicker = rememberLauncherForActivityResult(
                ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        bgContext.contentResolver.takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    actions.onSetAuroraBgImage(uri.toString())
                    mvcController.dispatch(AuroraMvcAction.SelectStyle(4)) // STYLE_IMAGE
                }
            }
            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = listOf(
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.DisplaySettings,
                            title = stringResource(id = R.string.aurora_bg_title),
                            summary = stringResource(id = R.string.aurora_bg_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_bg_style_aurora),
                                stringResource(id = R.string.aurora_bg_style_mint),
                                stringResource(id = R.string.aurora_bg_style_ocean),
                                stringResource(id = R.string.aurora_bg_style_violet),
                                stringResource(id = R.string.aurora_bg_style_image),
                                stringResource(id = R.string.aurora_bg_style_sakura),
                                stringResource(id = R.string.aurora_bg_style_amber),
                                stringResource(id = R.string.aurora_bg_style_night),
                                stringResource(id = R.string.aurora_bg_style_lime),                                stringResource(id = R.string.aurora_bg_style_rose),
                                stringResource(id = R.string.aurora_bg_style_glacier),
                                stringResource(id = R.string.aurora_bg_style_mist),
                                stringResource(id = R.string.aurora_bg_style_coral),
                                stringResource(id = R.string.aurora_bg_style_forest),
                                stringResource(id = R.string.aurora_bg_style_astra),
                                stringResource(id = R.string.aurora_bg_style_silver),


                            ),
                            selectedIndex = mvc.styleIndex,
                            onItemSelected = { idx ->
                                if (idx == 4) {
                                    bgPicker.launch("image/*")
                                } else {
                                    mvcController.dispatch(AuroraMvcAction.SelectStyle(idx))
                                }
                            }
                        )
                    },
                    {
                        SegmentedListItem(
                            onClick = {
                                actions.onSetAuroraBgImage("")
                                mvcController.dispatch(AuroraMvcAction.SelectStyle(0))
                            },
                            headlineContent = { Text(stringResource(id = R.string.aurora_bg_reset)) },
                            supportingContent = { Text(stringResource(id = R.string.aurora_bg_reset_summary)) },
                            leadingContent = { Icon(Icons.Filled.RestartAlt, stringResource(id = R.string.aurora_bg_reset)) }
                        )
                    }
                )
            )

            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = listOf(
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.Palette,
                            title = stringResource(id = R.string.aurora_preset_title),
                            summary = stringResource(id = R.string.aurora_preset_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_preset_aurora),
                                stringResource(id = R.string.aurora_preset_sakura),
                                stringResource(id = R.string.aurora_preset_night),
                                stringResource(id = R.string.aurora_preset_amber),
                                stringResource(id = R.string.aurora_preset_rose),
                                stringResource(id = R.string.aurora_preset_glacier),
                                stringResource(id = R.string.aurora_preset_coral),
                                stringResource(id = R.string.aurora_preset_astra),
                                stringResource(id = R.string.aurora_preset_custom),
                            ),
                            selectedIndex = uiState.auroraPreset,
                            onItemSelected = actions.onSetAuroraPreset
                        )
                    },
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.DisplaySettings,
                            title = stringResource(id = R.string.aurora_glass_title),
                            summary = stringResource(id = R.string.aurora_glass_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_glass_clear),
                                stringResource(id = R.string.aurora_glass_standard),
                                stringResource(id = R.string.aurora_glass_soft),
                            ),
                            selectedIndex = uiState.auroraGlass,
                            onItemSelected = actions.onSetAuroraGlass
                        )
                    },
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.Palette,
                            title = stringResource(id = R.string.aurora_accent_title),
                            summary = stringResource(id = R.string.aurora_accent_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_accent_mint),
                                stringResource(id = R.string.aurora_accent_cyan),
                                stringResource(id = R.string.aurora_accent_violet),
                                stringResource(id = R.string.aurora_accent_sakura),
                            ),
                            selectedIndex = uiState.auroraAccent,
                            onItemSelected = actions.onSetAuroraAccent
                        )
                    },
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.DisplaySettings,
                            title = stringResource(id = R.string.aurora_glass_effect_title),
                            summary = stringResource(id = R.string.aurora_glass_effect_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_glass_effect_crystal),
                                stringResource(id = R.string.aurora_glass_effect_frosted),
                                stringResource(id = R.string.aurora_glass_effect_liquid),
                                stringResource(id = R.string.aurora_glass_effect_prism),
                            ),
                            selectedIndex = uiState.auroraGlassEffect,
                            onItemSelected = actions.onSetAuroraGlassEffect
                        )
                    },
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.Palette,
                            title = stringResource(id = R.string.aurora_backdrop_title),
                            summary = stringResource(id = R.string.aurora_backdrop_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_backdrop_soft),
                                stringResource(id = R.string.aurora_backdrop_clear),
                                stringResource(id = R.string.aurora_backdrop_ultimate),
                            ),
                            selectedIndex = uiState.auroraBackdrop,
                            onItemSelected = actions.onSetAuroraBackdrop
                        )
                    },
                    {
                        SegmentedDropdownItem(
                            icon = Icons.Filled.FlashOn,
                            title = stringResource(id = R.string.aurora_splash_title),
                            summary = stringResource(id = R.string.aurora_splash_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_splash_rings),
                                stringResource(id = R.string.aurora_splash_starway),
                                stringResource(id = R.string.aurora_splash_pulse),
                                stringResource(id = R.string.aurora_splash_vortex),
                                stringResource(id = R.string.aurora_splash_grid),
                                stringResource(id = R.string.aurora_splash_orbit),
                                stringResource(id = R.string.aurora_splash_butterfly),
                                stringResource(id = R.string.aurora_splash_prism),
                                stringResource(id = R.string.aurora_splash_tide),
                                stringResource(id = R.string.aurora_splash_bloom),
                                stringResource(id = R.string.aurora_splash_despair),

                            ),
                            selectedIndex = uiState.auroraSplash,
                            onItemSelected = actions.onSetAuroraSplash
                        )
                    },
                    {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.LayersClear,
                            title = stringResource(id = R.string.aurora_translucent_title),
                            summary = stringResource(id = R.string.aurora_translucent_summary),
                            checked = uiState.auroraTranslucentGlass,
                            onCheckedChange = actions.onSetAuroraTranslucentGlass
                        )
                    },
                    {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.DeveloperMode,
                            title = stringResource(id = R.string.aurora_perf_title),
                            summary = stringResource(id = R.string.aurora_perf_summary),
                            checked = uiState.auroraPerfMode,
                            onCheckedChange = actions.onSetAuroraPerfMode
                        )
                    },
                    {
                        SegmentedSwitchItem(
                            icon = Icons.Filled.Security,
                            title = stringResource(id = R.string.aurora_motion_title),
                            summary = stringResource(id = R.string.aurora_motion_summary),
                            checked = uiState.auroraMotion,
                            onCheckedChange = actions.onSetAuroraMotion
                        )
                    },
                    {
                        SegmentedListItem(
                            onClick = { AuroraSplashController.request() },
                            headlineContent = { Text(stringResource(id = R.string.aurora_splash_preview)) },
                            supportingContent = { Text(stringResource(id = R.string.aurora_splash_preview_summary)) },
                            leadingContent = { Icon(Icons.Filled.FlashOn, stringResource(id = R.string.aurora_splash_preview)) }
                        )
                    }
                )
            )

            val profileTemplate = stringResource(id = R.string.settings_profile_template)
            KsuIsValid {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf {
                        SegmentedListItem(
                            onClick = actions.onOpenProfileTemplate,
                            headlineContent = { Text(profileTemplate) },
                            supportingContent = { Text(stringResource(id = R.string.settings_profile_template_summary)) },
                            leadingContent = { Icon(Icons.Filled.Description, profileTemplate) },
                            trailingContent = {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    null
                                )
                            }
                        )
                    }
                )
            }

            KsuIsValid {
                val suCompatModeItems = listOf(
                    stringResource(id = R.string.settings_mode_enable_by_default),
                    stringResource(id = R.string.settings_mode_disable_until_reboot),
                    stringResource(id = R.string.settings_mode_disable_always),
                )

                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            val suSummary = when (uiState.suCompatStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sucompat_summary)
                            }
                            SegmentedDropdownItem(
                                icon = Icons.Filled.AdminPanelSettings,
                                title = stringResource(id = R.string.settings_sucompat),
                                summary = suSummary,
                                items = suCompatModeItems,
                                enabled = uiState.suCompatStatus == "supported",
                                selectedIndex = uiState.suCompatMode,
                                onItemSelected = actions.onSetSuCompatMode
                            )
                        },
                        {
                            val umountSummary = when (uiState.kernelUmountStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_kernel_umount_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.LayersClear,
                                title = stringResource(id = R.string.settings_kernel_umount),
                                summary = umountSummary,
                                enabled = uiState.kernelUmountStatus == "supported",
                                checked = uiState.isKernelUmountEnabled,
                                onCheckedChange = actions.onSetKernelUmountEnabled
                            )
                        },
                        {
                            val selinuxHideSummary = when (uiState.selinuxHideStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_selinux_hide_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Security,
                                title = stringResource(id = R.string.settings_selinux_hide),
                                summary = selinuxHideSummary,
                                enabled = uiState.selinuxHideStatus == "supported",
                                checked = uiState.isSelinuxHideEnabled,
                                onCheckedChange = actions.onSetSelinuxHideEnabled
                            )
                        },
                        {
                            val sulogSummary = when (uiState.sulogStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_sulog_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.AutoMirrored.Filled.Article,
                                title = stringResource(id = R.string.settings_sulog),
                                summary = sulogSummary,
                                enabled = uiState.sulogStatus == "supported",
                                checked = uiState.isSulogEnabled,
                                onCheckedChange = actions.onSetSulogEnabled
                            )
                        },
                        {
                            val adbRootSummary = when (uiState.adbRootStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_adb_root_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.Adb,
                                title = stringResource(id = R.string.settings_adb_root),
                                summary = adbRootSummary,
                                enabled = uiState.adbRootStatus == "supported",
                                checked = uiState.isAdbRootEnabled,
                                onCheckedChange = actions.onSetAdbRootEnabled
                            )
                        },
                        {
                            val shellSuAdbOnlySummary = when (uiState.shellSuAdbOnlyStatus) {
                                "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                else -> stringResource(id = R.string.settings_shell_su_adb_only_summary)
                            }
                            SegmentedSwitchItem(
                                icon = Icons.Filled.VerifiedUser,
                                title = stringResource(id = R.string.settings_shell_su_adb_only),
                                summary = shellSuAdbOnlySummary,
                                enabled = uiState.shellSuAdbOnlyStatus == "supported",
                                checked = uiState.isShellSuAdbOnlyEnabled,
                                onCheckedChange = actions.onSetShellSuAdbOnlyEnabled
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.RestartAlt,
                                title = stringResource(id = R.string.settings_soft_reboot),
                                summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                enabled = !uiState.isLateLoadMode,
                                checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                                onCheckedChange = actions.onSetUseSoftReboot
                            )
                        },
                    )
                )

                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            SegmentedSwitchItem(
                                icon = Icons.AutoMirrored.Filled.Rule,
                                title = stringResource(id = R.string.settings_umount_modules_default),
                                summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                                checked = uiState.isDefaultUmountModules,
                                onCheckedChange = actions.onSetDefaultUmountModules
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.DeveloperMode,
                                title = stringResource(id = R.string.enable_web_debugging),
                                summary = stringResource(id = R.string.enable_web_debugging_summary),
                                checked = uiState.enableWebDebugging,
                                onCheckedChange = actions.onSetEnableWebDebugging
                            )
                        },
                        {
                            SegmentedSwitchItem(
                                icon = Icons.Filled.FlashOn,
                                title = stringResource(id = R.string.settings_auto_jailbreak),
                                summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                enabled = uiState.isLateLoadMode,
                                checked = uiState.autoJailbreak,
                                onCheckedChange = actions.onSetAutoJailbreak
                            )
                        }
                    )
                )
            }

            if (uiState.isLkmMode) {
                SegmentedColumn(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                    content = listOf(
                        {
                            val uninstall = stringResource(id = R.string.settings_uninstall)
                            SegmentedListItem(
                                onClick = { showUninstallDialog.value = true },
                                enabled = !uiState.isLateLoadMode,
                                headlineContent = { Text(uninstall) },
                                leadingContent = { Icon(Icons.Filled.Delete, uninstall) }
                            )
                        }
                    )
                )
            }

            SegmentedColumn(
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 13.dp),
                content = listOf(
                    {
                        SegmentedListItem(
                            onClick = { showBottomSheet = true },
                            headlineContent = { Text(stringResource(id = R.string.send_log)) },
                            leadingContent = {
                                Icon(
                                    Icons.Filled.BugReport,
                                    stringResource(id = R.string.send_log)
                                )
                            },
                        )
                    },
                    {
                        SegmentedListItem(
                            onClick = actions.onOpenAbout,
                            headlineContent = { Text(stringResource(id = R.string.about)) },
                            leadingContent = {
                                Icon(
                                    Icons.Filled.Info,
                                    stringResource(id = R.string.about)
                                )
                            },
                        )
                    }
                )
            )

            Spacer(modifier = Modifier.height(8.dp))

            if (showBottomSheet) {
                SendLogBottomSheet(
                    onDismiss = { showBottomSheet = false },
                    snackbarHostState = snackBarHost,
                )
            }
            Spacer(modifier = Modifier.height(bottomInnerPadding))
        }
    }
}

@Composable
private fun TopBar(
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    LargeFlexibleTopAppBar(
        title = { Text(stringResource(R.string.settings)) },
        colors = expressiveTopAppBarColors(),
        windowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
        scrollBehavior = scrollBehavior
    )
}
