package me.weishu.kernelsu.ui.screen.settings

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.UiMode
import me.weishu.kernelsu.ui.component.KsuIsValid
import me.weishu.kernelsu.ui.component.aurora.AuroraSplashController
import me.weishu.kernelsu.ui.component.aurora.liquidGlass
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.AuroraBackgroundPrefs
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.weishu.kernelsu.ui.mvc.AuroraMvcAction
import me.weishu.kernelsu.ui.mvc.rememberAuroraMvcController
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.bottombar.LocalRailCenterObstructionStart
import me.weishu.kernelsu.ui.component.bottombar.LocalRailTitleAlpha
import me.weishu.kernelsu.ui.component.bottombar.miuixPageHorizontalInsets
import me.weishu.kernelsu.ui.component.bottombar.miuixPageTopBarInsets
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.component.miuix.SendLogDialog
import me.weishu.kernelsu.ui.component.uninstalldialog.UninstallDialog
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.util.LocalPageBackdrop
import me.weishu.kernelsu.ui.util.overScrollTopAppBar
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.util.shouldShowSplitPane
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

/**
 * @author weishu
 * @date 2023/1/1.
 */
@Composable
fun SettingPagerMiuix(
    uiState: SettingsUiState,
    actions: SettingsScreenActions,
    bottomInnerPadding: Dp,
) {
    val scrollBehavior = MiuixScrollBehavior()
    val enableBlur = LocalEnableBlur.current
    val backdrop = rememberBlurBackdrop(enableBlur)
    val loadingDialog = rememberLoadingDialog()
    val showUninstallDialog = rememberSaveable { mutableStateOf(false) }
    val showSendLogDialog = rememberSaveable { mutableStateOf(false) }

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
            mvcController.dispatch(AuroraMvcAction.SelectStyle(AuroraBackgroundPrefs.STYLE_IMAGE))
        }
    }

    Scaffold(
        topBar = {
            GlassTopAppBar(
                expandable = !shouldShowSplitPane(),
                titleAlpha = LocalRailTitleAlpha.current,
                centerObstructionStart = LocalRailCenterObstructionStart.current(),
                contentModifier = Modifier.miuixPageTopBarInsets(),
                defaultWindowInsetsPadding = false,
                backdrop = backdrop,
                progressiveBlur = true,
                title = stringResource(R.string.settings),
                scrollBehavior = scrollBehavior
            )
        },
        popupHost = { },
        contentWindowInsets = miuixPageHorizontalInsets(),
    ) { innerPadding ->
        Box(modifier = if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier) {
            AuroraBackdrop(modifier = Modifier.matchParentSize())
            LazyColumn(
                modifier = Modifier
                    .focusRestorer()
                    .fillMaxHeight()
                    .scrollEndHaptic()
                    .overScrollTopAppBar(scrollBehavior)
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .padding(horizontal = 12.dp),
                contentPadding = innerPadding,
                overscrollEffect = null,
            ) {
                item {
                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .liquidGlass(),
                        colors = CardDefaults.defaultColors(color = Color.Transparent),
                    ) {
                        SwitchPreference(
                            title = stringResource(id = R.string.settings_check_update),
                            summary = stringResource(id = R.string.settings_check_update_summary),
                            checked = uiState.checkUpdate,
                            onCheckedChange = actions.onSetCheckUpdate
                        )
                        KsuIsValid {
                            SwitchPreference(
                                title = stringResource(id = R.string.settings_module_check_update),
                                summary = stringResource(id = R.string.settings_check_update_summary),
                                checked = uiState.checkModuleUpdate,
                                onCheckedChange = actions.onSetCheckModuleUpdate
                            )
                        }
                    }

                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .liquidGlass(),
                        colors = CardDefaults.defaultColors(color = Color.Transparent),
                    ) {
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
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
                                stringResource(id = R.string.aurora_bg_style_lime),
                                stringResource(id = R.string.aurora_bg_style_rose),
                                stringResource(id = R.string.aurora_bg_style_glacier),
                                stringResource(id = R.string.aurora_bg_style_mist),
                                stringResource(id = R.string.aurora_bg_style_coral),
                                stringResource(id = R.string.aurora_bg_style_forest),
                                stringResource(id = R.string.aurora_bg_style_astra),
                                stringResource(id = R.string.aurora_bg_style_silver),


                            ),
                            selectedIndex = mvc.styleIndex,
                            onSelectedIndexChange = { idx ->
                                if (idx == AuroraBackgroundPrefs.STYLE_IMAGE) {
                                    // View 只接收输入：自定义图片走系统相册，选完由 Controller 落库
                                    bgPicker.launch("image/*")
                                } else {
                                    mvcController.dispatch(AuroraMvcAction.SelectStyle(idx))
                                }
                            }
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.aurora_bg_reset),
                            summary = stringResource(id = R.string.aurora_bg_reset_summary),
                            onClick = {
                                actions.onSetAuroraBgImage("")
                                mvcController.dispatch(AuroraMvcAction.SelectStyle(0))
                            }
                        )
                    }

                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .liquidGlass(),
                        colors = CardDefaults.defaultColors(color = Color.Transparent),
                    ) {
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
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
                            onSelectedIndexChange = actions.onSetAuroraPreset
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(id = R.string.aurora_glass_title),
                            summary = stringResource(id = R.string.aurora_glass_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_glass_clear),
                                stringResource(id = R.string.aurora_glass_standard),
                                stringResource(id = R.string.aurora_glass_soft),
                            ),
                            selectedIndex = uiState.auroraGlass,
                            onSelectedIndexChange = actions.onSetAuroraGlass
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(id = R.string.aurora_accent_title),
                            summary = stringResource(id = R.string.aurora_accent_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_accent_mint),
                                stringResource(id = R.string.aurora_accent_cyan),
                                stringResource(id = R.string.aurora_accent_violet),
                                stringResource(id = R.string.aurora_accent_sakura),
                            ),
                            selectedIndex = uiState.auroraAccent,
                            onSelectedIndexChange = actions.onSetAuroraAccent
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(id = R.string.aurora_glass_effect_title),
                            summary = stringResource(id = R.string.aurora_glass_effect_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_glass_effect_crystal),
                                stringResource(id = R.string.aurora_glass_effect_frosted),
                                stringResource(id = R.string.aurora_glass_effect_liquid),
                                stringResource(id = R.string.aurora_glass_effect_prism),
                            ),
                            selectedIndex = uiState.auroraGlassEffect,
                            onSelectedIndexChange = actions.onSetAuroraGlassEffect
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
                            title = stringResource(id = R.string.aurora_backdrop_title),
                            summary = stringResource(id = R.string.aurora_backdrop_summary),
                            items = listOf(
                                stringResource(id = R.string.aurora_backdrop_soft),
                                stringResource(id = R.string.aurora_backdrop_clear),
                                stringResource(id = R.string.aurora_backdrop_ultimate),
                            ),
                            selectedIndex = uiState.auroraBackdrop,
                            onSelectedIndexChange = actions.onSetAuroraBackdrop
                        )
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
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
                            onSelectedIndexChange = actions.onSetAuroraSplash
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.aurora_motion_title),
                            summary = stringResource(id = R.string.aurora_motion_summary),
                            checked = uiState.auroraMotion,
                            onCheckedChange = actions.onSetAuroraMotion
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.aurora_translucent_title),
                            summary = stringResource(id = R.string.aurora_translucent_summary),
                            checked = uiState.auroraTranslucentGlass,
                            onCheckedChange = actions.onSetAuroraTranslucentGlass
                        )
                        SwitchPreference(
                            title = stringResource(id = R.string.aurora_perf_title),
                            summary = stringResource(id = R.string.aurora_perf_summary),
                            checked = uiState.auroraPerfMode,
                            onCheckedChange = actions.onSetAuroraPerfMode
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.aurora_splash_preview),
                            summary = stringResource(id = R.string.aurora_splash_preview_summary),
                            onClick = { AuroraSplashController.request() }
                        )
                    }

                    Card(
                        modifier = Modifier
                            .padding(top = 12.dp)
                            .fillMaxWidth()
                            .liquidGlass(),
                        colors = CardDefaults.defaultColors(color = Color.Transparent),
                    ) {
                        GlassDropdownPreference(
                            backdrop = LocalPageBackdrop.current,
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
                            onSelectedIndexChange = actions.onSetUiStyle
                        )
                        ArrowPreference(
                            title = stringResource(id = R.string.settings_theme),
                            summary = stringResource(id = R.string.settings_theme_summary),
                            onClick = actions.onOpenTheme
                        )
                    }

                    if (!AuroraUiStyle.isCompact) {
                        KsuIsValid {
                            Card(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .liquidGlass(),
                                colors = CardDefaults.defaultColors(color = Color.Transparent),
                            ) {
                                val profileTemplate = stringResource(id = R.string.settings_profile_template)
                                ArrowPreference(
                                    title = profileTemplate,
                                    summary = stringResource(id = R.string.settings_profile_template_summary),
                                    onClick = actions.onOpenProfileTemplate
                                )
                            }
                        }

                        KsuIsValid {
                            Card(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .liquidGlass(),
                                colors = CardDefaults.defaultColors(color = Color.Transparent),
                            ) {
                                val suCompatModeItems = listOf(
                                    stringResource(id = R.string.settings_mode_enable_by_default),
                                    stringResource(id = R.string.settings_mode_disable_until_reboot),
                                    stringResource(id = R.string.settings_mode_disable_always),
                                )

                                val suSummary = when (uiState.suCompatStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_sucompat_summary)
                                }
                                GlassDropdownPreference(
                                    backdrop = LocalPageBackdrop.current,
                                    title = stringResource(id = R.string.settings_sucompat),
                                    summary = suSummary,
                                    items = suCompatModeItems,
                                    enabled = uiState.suCompatStatus == "supported",
                                    selectedIndex = uiState.suCompatMode,
                                    onSelectedIndexChange = actions.onSetSuCompatMode
                                )

                                val umountSummary = when (uiState.kernelUmountStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_kernel_umount_summary)
                                }
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_kernel_umount),
                                    summary = umountSummary,
                                    enabled = uiState.kernelUmountStatus == "supported",
                                    checked = uiState.isKernelUmountEnabled,
                                    onCheckedChange = actions.onSetKernelUmountEnabled
                                )

                                val selinuxHideSummary = when (uiState.selinuxHideStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_selinux_hide_summary)
                                }
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_selinux_hide),
                                    summary = selinuxHideSummary,
                                    enabled = uiState.selinuxHideStatus == "supported",
                                    checked = uiState.isSelinuxHideEnabled,
                                    onCheckedChange = actions.onSetSelinuxHideEnabled
                                )

                                val sulogSummary = when (uiState.sulogStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_sulog_summary)
                                }
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_sulog),
                                    summary = sulogSummary,
                                    enabled = uiState.sulogStatus == "supported",
                                    checked = uiState.isSulogEnabled,
                                    onCheckedChange = actions.onSetSulogEnabled
                                )

                                val adbRootSummary = when (uiState.adbRootStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_adb_root_summary)
                                }
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_adb_root),
                                    summary = adbRootSummary,
                                    enabled = uiState.adbRootStatus == "supported",
                                    checked = uiState.isAdbRootEnabled,
                                    onCheckedChange = actions.onSetAdbRootEnabled
                                )

                                val shellSuAdbOnlySummary = when (uiState.shellSuAdbOnlyStatus) {
                                    "unsupported" -> stringResource(id = R.string.feature_status_unsupported_summary)
                                    "managed" -> stringResource(id = R.string.feature_status_managed_summary)
                                    "forced" -> stringResource(id = R.string.feature_status_forced_summary)
                                    else -> stringResource(id = R.string.settings_shell_su_adb_only_summary)
                                }
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_shell_su_adb_only),
                                    summary = shellSuAdbOnlySummary,
                                    enabled = uiState.shellSuAdbOnlyStatus == "supported",
                                    checked = uiState.isShellSuAdbOnlyEnabled,
                                    onCheckedChange = actions.onSetShellSuAdbOnlyEnabled
                                )
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_soft_reboot),
                                    summary = stringResource(id = R.string.settings_soft_reboot_summary),
                                    enabled = !uiState.isLateLoadMode,
                                    checked = uiState.isLateLoadMode || uiState.useSoftReboot,
                                    onCheckedChange = actions.onSetUseSoftReboot
                                )
                            }

                            Card(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .liquidGlass(),
                                colors = CardDefaults.defaultColors(color = Color.Transparent),
                            ) {
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_umount_modules_default),
                                    summary = stringResource(id = R.string.settings_umount_modules_default_summary),
                                    checked = uiState.isDefaultUmountModules,
                                    onCheckedChange = actions.onSetDefaultUmountModules
                                )

                                SwitchPreference(
                                    title = stringResource(id = R.string.enable_web_debugging),
                                    summary = stringResource(id = R.string.enable_web_debugging_summary),
                                    checked = uiState.enableWebDebugging,
                                    onCheckedChange = actions.onSetEnableWebDebugging
                                )
                                SwitchPreference(
                                    title = stringResource(id = R.string.settings_auto_jailbreak),
                                    summary = stringResource(id = R.string.settings_auto_jailbreak_summary),
                                    enabled = uiState.isLateLoadMode,
                                    checked = uiState.autoJailbreak,
                                    onCheckedChange = actions.onSetAutoJailbreak
                                )
                            }
                        }

                        if (uiState.isLkmMode) {
                            Card(
                                modifier = Modifier
                                    .padding(top = 12.dp)
                                    .fillMaxWidth()
                                    .liquidGlass(),
                                colors = CardDefaults.defaultColors(color = Color.Transparent),
                            ) {
                                val uninstall = stringResource(id = R.string.settings_uninstall)
                                ArrowPreference(
                                    title = uninstall,
                                    enabled = !uiState.isLateLoadMode,
                                    onClick = { showUninstallDialog.value = true },
                                )
                                UninstallDialog(
                                    show = showUninstallDialog.value,
                                    onDismissRequest = { showUninstallDialog.value = false }
                                )
                            }
                        }

                        Card(
                            modifier = Modifier
                                .padding(vertical = 12.dp)
                                .fillMaxWidth()
                                .liquidGlass(),
                            colors = CardDefaults.defaultColors(color = Color.Transparent),
                        ) {
                            ArrowPreference(
                                title = stringResource(id = R.string.send_log),
                                onClick = { showSendLogDialog.value = true },
                            )
                            SendLogDialog(
                                show = showSendLogDialog.value,
                                onDismissRequest = { showSendLogDialog.value = false },
                                loadingDialog = loadingDialog
                            )
                            val about = stringResource(id = R.string.about)
                            ArrowPreference(
                                title = about,
                                onClick = actions.onOpenAbout,
                            )
                        }
                    }

                    Spacer(Modifier.height(bottomInnerPadding))
                }
            }
        }
    }
}
