package me.weishu.kernelsu.ui.screen.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.KernelVersion
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.ui.component.aurora.AuroraGlassCard
import me.weishu.kernelsu.ui.component.aurora.AuroraNoteText
import me.weishu.kernelsu.ui.viewmodel.AuroraUpdateViewModel
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.AuroraCoreV2
import me.weishu.kernelsu.ui.viewmodel.AuroraMainViewModel
import me.weishu.kernelsu.ui.component.aurora.AuroraSchedulerV2
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Deck
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Header
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Layout
import me.weishu.kernelsu.ui.component.aurora.AuroraShellV2
import me.weishu.kernelsu.ui.component.aurora.AuroraWirelessAdb
import me.weishu.kernelsu.ui.component.aurora.auroraV2ShellReport
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import me.weishu.kernelsu.ui.component.aurora.AuroraShizukuCard
import me.weishu.kernelsu.ui.component.aurora.AuroraHubCard
import me.weishu.kernelsu.ui.screen.home.AuroraUpstreamCard
import me.weishu.kernelsu.ui.component.aurora.AuroraLkmLocalCard
import me.weishu.kernelsu.ui.component.aurora.AuroraWirelessAdbCard
import me.weishu.kernelsu.ui.component.aurora.AuroraPersonalizeCard
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.component.WarningLevel
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraSectionTitle
import me.weishu.kernelsu.ui.component.bottombar.LocalRailCenterObstructionStart
import me.weishu.kernelsu.ui.component.bottombar.LocalRailTitleAlpha
import me.weishu.kernelsu.ui.component.bottombar.miuixPageHorizontalInsets
import me.weishu.kernelsu.ui.component.bottombar.miuixPageTopBarInsets
import me.weishu.kernelsu.ui.component.dialog.rememberConfirmDialog
import me.weishu.kernelsu.ui.component.miuix.WarningCard
import me.weishu.kernelsu.ui.component.rebootlistpopup.RebootListPopupMiuix
import me.weishu.kernelsu.ui.component.statustag.StatusTag
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.util.module.LatestVersionInfo
import me.weishu.kernelsu.ui.util.overScrollTopAppBar
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.util.shouldShowSplitPane
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.BookCourseSchedule
import top.yukonga.miuix.kmp.icon.symbol.Favorites
import top.yukonga.miuix.kmp.icon.symbol.Filter
import top.yukonga.miuix.kmp.icon.symbol.FingerprintFacePassword
import top.yukonga.miuix.kmp.icon.symbol.PhoneBackupRestore
import top.yukonga.miuix.kmp.icon.symbol.Processor
import top.yukonga.miuix.kmp.icon.symbol.Security2
import top.yukonga.miuix.kmp.icon.symbol.Tags
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme
import top.yukonga.miuix.kmp.theme.MiuixTheme.isDynamicColor
import top.yukonga.miuix.kmp.utils.PressFeedbackType
import top.yukonga.miuix.kmp.utils.scrollEndHaptic
import me.weishu.kernelsu.ui.component.aurora.AuroraDriverStatusCard

@Composable
fun HomePagerMiuix(
    state: HomeUiState,
    actions: HomeActions,
    bottomInnerPadding: Dp,
    monitorActive: Boolean = true,
) {
    val scrollBehavior = MiuixScrollBehavior()
    // v62：彻底停用 Miuix 渐进模糊玻璃顶栏与 blur backdrop。
    // 截图里那块盖住标题/监控数值的白色弧罩，正是 progressiveBlur + layerBackdrop 造成的。
    // v68 MVVM：View 只观察状态并提交主题/偏好参数，蓝图装配与分区分配在 ViewModel 的 IO 线程
    val archViewModel = viewModel<AuroraMainViewModel>()
    val arch by archViewModel.uiState.collectAsStateWithLifecycle()
    val updateViewModel = viewModel<AuroraUpdateViewModel>()
    val context = LocalContext.current
    val adbGranted = AuroraWirelessAdb.secureSettingsGranted(context)
    val dark = isInDarkTheme()
    LaunchedEffect(Unit) {
        archViewModel.refresh(dark, AuroraUiStyle.isCompact, adbGranted)
    }
    val blueprint = arch.blueprint
    // 目的地自动分配：主页只渲染分给 HOME 的分区，其余由「功能」页承接
    val sections = blueprint.sections.filter { it.slot in arch.homeSlots }
    Scaffold(
        topBar = {
            TopBar(
                scrollBehavior = scrollBehavior,
                root = blueprint.sense.root,
            )
        },
        popupHost = { },
        contentWindowInsets = miuixPageHorizontalInsets()
    ) { innerPadding ->
        Box {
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
                // v65：分区间距由外层 Column 的 16dp 收到 12dp，首屏能多露一张卡
                verticalArrangement = Arrangement.spacedBy(12.dp),
                overscrollEffect = null,
            ) {
                item(key = "aurora-header") {
                    AuroraV2Header(blueprint)
                }
                // v65：每个分区独立 item，LazyColumn 才真正按需组合、按需回收。
                // v63 把所有 Deck 塞进单个 item + 外层 Column，等于全页一次性组合，
                // 既让首屏被长页头挤满，又让滚动越往下越重。
                items(sections, key = { it.slot }) { sec ->
                    AuroraV2Deck(sec.id, sec.title, sec.hint, blueprint.style) {
                        AuroraSectionBody(sec.slot, state, actions, monitorActive, updateViewModel = updateViewModel)
                    }
                }
                // v69：画圈的两张卡（快捷功能 / 设备与安全信息）固定放主页
                if (arch.pinnedCards.isNotEmpty()) {
                    item(key = "home-pinned") {
                        Column(verticalArrangement = Arrangement.spacedBy(AuroraShellV2.GAP)) {
                            AuroraPinnedCards(arch.pinnedCards, state, actions)
                        }
                    }
                }
                item(key = "aurora-footer") {
                    Spacer(
                        Modifier.height(
                            bottomInnerPadding + if (!Natives.isFullFeatured())
                                WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() else 0.dp
                        )
                    )
                }
            }
        }
    }
}

/**
 * v68：分区内容装配抽成共享 Composable，首页与「功能」页按自动分配结果复用，
 * 不再把同一份 when(slot) 复制到两处，也不会随版本漂移。
 */
@Composable
fun AuroraSectionBody(
    slot: String,
    state: HomeUiState,
    actions: HomeActions,
    monitorActive: Boolean,
    skipPinned: Set<String> = emptySet(),
    updateViewModel: AuroraUpdateViewModel? = null,
) {
    Column(verticalArrangement = Arrangement.spacedBy(AuroraShellV2.GAP)) {
                        when (slot) {
                                "authorize" -> AuroraShizukuCard()
                                "hardware" -> {
                                    if (state.checkUpdateEnabled) {
                                        updateViewModel?.let { UpdateCard(state = state, updateViewModel = it) }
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
                                    if ("quickActions" !in skipPinned) AuroraQuickActionsCard(actions = actions)
                                }
                                "extras" -> {
                                    if ("deviceInfo" !in skipPinned) AuroraInfoCard(state = state)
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
}

@Composable
private fun UpdateCard(
    state: HomeUiState,
    updateViewModel: AuroraUpdateViewModel,
) {
    val newVersion = state.latestVersionInfo
    val up by updateViewModel.uiState.collectAsStateWithLifecycle()
    // v69：再核一次本地版本与下载地址，避免覆盖安装后残留缓存继续误报
    val reallyNew = state.hasUpdate &&
        newVersion.versionCode > state.currentManagerVersionCode &&
        newVersion.downloadUrl.isNotBlank()
    AnimatedVisibility(
        visible = reallyNew,
        enter = fadeIn() + expandVertically(),
        exit = shrinkVertically() + fadeOut()
    ) {
        AuroraGlassCard(contentPadding = 10.dp) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(
                    text = "发现新版本：${newVersion.versionCode}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
                when (up.phase) {
                    AuroraUpdateViewModel.Phase.DOWNLOADING -> {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "内置下载中 ${up.progress}%",
                            fontSize = 11.sp,
                            color = Color(0xFF168C7E),
                        )
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF168C7E).copy(alpha = 0.16f))
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth((up.progress / 100f).coerceIn(0.01f, 1f))
                                    .height(4.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(Color(0xFF168C7E))
                            )
                        }
                    }
                    AuroraUpdateViewModel.Phase.READY -> AuroraNoteText("下载完成，点「安装」拉起系统安装器")
                    AuroraUpdateViewModel.Phase.FAILED -> AuroraNoteText(up.message)
                    AuroraUpdateViewModel.Phase.IDLE -> Unit
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuroraUpdateButton(
                        text = if (up.phase == AuroraUpdateViewModel.Phase.READY) "安装"
                            else if (up.phase == AuroraUpdateViewModel.Phase.DOWNLOADING) "下载中…" else "内置下载安装",
                        modifier = Modifier.weight(1f),
                        enabled = up.phase != AuroraUpdateViewModel.Phase.DOWNLOADING,
                    ) {
                        if (up.phase == AuroraUpdateViewModel.Phase.READY) updateViewModel.installCached()
                        else updateViewModel.downloadAndInstall(newVersion.downloadUrl, newVersion.downloadUrl)
                    }
                    AuroraUpdateButton(
                        text = "浏览器跳转安装",
                        modifier = Modifier.weight(1f),
                    ) { updateViewModel.openInBrowser(newVersion.downloadUrl) }
                }
                if (newVersion.changelog.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    AuroraNoteText(newVersion.changelog)
                }
            }
        }
    }
}

@Composable
private fun AuroraUpdateButton(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF168C7E).copy(alpha = if (enabled) 0.15f else 0.07f))
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** v69：主页固定卡（由 AuroraNavArch 自动分配，不新增标题、不减少功能）。 */
@Composable
private fun AuroraPinnedCards(
    pinned: List<String>,
    state: HomeUiState,
    actions: HomeActions,
) {
    pinned.forEach { card ->
        when (card) {
            "quickActions" -> AuroraQuickActionsCard(actions = actions)
            "deviceInfo" -> AuroraInfoCard(state = state)
        }
    }
}

@Composable
private fun TopBar(
    scrollBehavior: ScrollBehavior,
    root: Boolean,
) {
    // 保留组件以兼容 Miuix 滚动行为，但关掉产生白罩的玻璃层，标题换成控制台式小标题
    GlassTopAppBar(
        expandable = false,
        titleAlpha = LocalRailTitleAlpha.current,
        centerObstructionStart = LocalRailCenterObstructionStart.current(),
        contentModifier = Modifier.miuixPageTopBarInsets(),
        defaultWindowInsetsPadding = false,
        backdrop = null,
        progressiveBlur = false,
        title = AuroraShellV2.chromeTitle(root),
        actions = {
            RebootListPopupMiuix()
        },
        scrollBehavior = scrollBehavior
    )
}

@Composable
private fun StatusCard(
    state: HomeUiState,
    actions: HomeActions,
) {
    Column {
        when {
            state.ksuVersion != null -> {
                val workingState = buildString {
                    if (state.isSafeMode) {
                        append(" [${stringResource(id = R.string.safe_mode)}]")
                    }
                    if (state.isLateLoadMode) {
                        append(" [${stringResource(id = R.string.jailbreak_mode)}]")
                    }
                }
                val workingMode = when (state.lkmMode) {
                    null -> null
                    true -> "LKM"
                    else -> "GKI"
                }
                val workingText = "${stringResource(id = R.string.home_working)}$workingState"

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.defaultColors(
                            color = when {
                                isDynamicColor -> colorScheme.secondaryContainerVariant
                                isInDarkTheme() -> Color(0xFF1A3825)
                                else -> Color(0xFFDFFAE4)
                            },
                            contentColor = if (isDynamicColor) colorScheme.onSecondaryContainerVariant else colorScheme.onSurfaceContainer,
                        ),
                        onClick = {
                            if (!state.isLateLoadMode) {
                                actions.onInstallClick()
                            }
                        },
                        showIndication = !state.isLateLoadMode,
                        pressFeedbackType = PressFeedbackType.Tilt
                    ) {
                        Box {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .offset(27.dp, 31.dp),
                                contentAlignment = Alignment.BottomEnd
                            ) {
                                Icon(
                                    modifier = Modifier.size(110.dp),
                                    imageVector = Icons.Rounded.CheckCircleOutline,
                                    tint = if (isDynamicColor) {
                                        colorScheme.primary.copy(alpha = 0.8f)
                                    } else {
                                        Color(0xFF36D167)
                                    },
                                    contentDescription = null
                                )
                            }
                            if (workingMode != null) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(16.dp, 10.dp),
                                    contentAlignment = Alignment.BottomStart,
                                ) {
                                    Text(
                                        text = workingMode,
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.Medium,
                                    )
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp, 14.dp),
                                contentAlignment = Alignment.TopStart,
                            ) {
                                Column {
                                    Text(
                                        text = workingText,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Spacer(Modifier.height(1.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = stringResource(
                                                R.string.home_working_version,
                                                "${state.ksuVersion}-${state.kernelUAPIVersion}"
                                            ),
                                            modifier = Modifier.weight(1f, fill = false),
                                            fontSize = 15.sp,
                                        )
                                        if (state.showCustomLkmBadge) {
                                            Spacer(Modifier.width(8.dp))
                                            StatusTag(
                                                label = stringResource(R.string.home_lkm_custom),
                                                contentColor = if (isDynamicColor) {
                                                    colorScheme.onTertiaryContainer
                                                } else if (isInDarkTheme()) {
                                                    Color(0xFFB8E8C5)
                                                } else {
                                                    Color(0xFF164A29)
                                                },
                                                backgroundColor = if (isDynamicColor) {
                                                    colorScheme.tertiaryContainer
                                                } else if (isInDarkTheme()) {
                                                    Color(0xFF315D3E)
                                                } else {
                                                    Color(0xFFB8E8C5)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            state.kernelVersion.isGKI() -> {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            if (!state.isLateLoadMode) {
                                actions.onInstallClick()
                            }
                        },
                        showIndication = !state.isLateLoadMode,
                        pressFeedbackType = PressFeedbackType.Tilt
                    ) {
                        BasicComponent(
                            title = stringResource(R.string.home_not_installed),
                            summary = stringResource(R.string.home_click_to_install),
                            startAction = {
                                Icon(
                                    Icons.Rounded.ErrorOutline,
                                    stringResource(R.string.home_not_installed),
                                    modifier = Modifier.padding(end = 6.dp),
                                    tint = colorScheme.onBackground,
                                )
                            },
                            endActions = {
                                if (state.isSELinuxPermissive) {
                                    TextButton(
                                        text = stringResource(R.string.home_jailbreak),
                                        onClick = actions.onJailbreakClick,
                                        colors = ButtonDefaults.textButtonColorsPrimary()
                                    )
                                }
                            }
                        )
                    }
                }
            }

            else -> {
                Card(
                    colors = if (isDynamicColor) {
                        CardDefaults.defaultColors(colorScheme.errorContainer, colorScheme.onErrorContainer)
                    } else {
                        CardDefaults.defaultColors()
                    },
                    onClick = {
                        if (!state.isLateLoadMode) {
                            actions.onInstallClick()
                        }
                    },
                    showIndication = !state.isLateLoadMode,
                    pressFeedbackType = PressFeedbackType.Tilt
                ) {
                    BasicComponent(
                        title = stringResource(R.string.home_unsupported),
                        titleColor = if (isDynamicColor) BasicComponentDefaults.titleColor(colorScheme.onErrorContainer) else BasicComponentDefaults.titleColor(),
                        summary = stringResource(R.string.home_unsupported_reason),
                        summaryColor = if (isDynamicColor) BasicComponentDefaults.summaryColor(colorScheme.onErrorContainer) else BasicComponentDefaults.summaryColor(),
                        startAction = {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                stringResource(R.string.home_unsupported),
                                modifier = Modifier.padding(end = 16.dp),
                                tint = if (isDynamicColor) colorScheme.error else colorScheme.onBackground,
                            )
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SupportLinks(
    onOpenUrl: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val learnMoreUrl = stringResource(R.string.home_learn_kernelsu_url)

    Card(modifier = modifier) {
        ArrowPreference(
            title = stringResource(R.string.home_support_title),
            summary = stringResource(R.string.home_support_content),
            startAction = {
                Icon(
                    imageVector = MiuixIcons.Symbol.Favorites.toImageVector(weight = SymbolWeights.Medium),
                    contentDescription = stringResource(R.string.home_support_title),
                    modifier = Modifier.padding(end = 6.dp),
                    tint = colorScheme.onBackground,
                )
            },
            onClick = { onOpenUrl("https://patreon.com/weishu") },
        )
        ArrowPreference(
            title = stringResource(R.string.home_learn_kernelsu),
            summary = stringResource(R.string.home_click_to_learn_kernelsu),
            startAction = {
                Icon(
                    imageVector = MiuixIcons.Symbol.BookCourseSchedule.toImageVector(weight = SymbolWeights.Medium),
                    contentDescription = stringResource(R.string.home_learn_kernelsu),
                    modifier = Modifier.padding(end = 6.dp),
                    tint = colorScheme.onBackground,
                )
            },
            onClick = { onOpenUrl(learnMoreUrl) },
        )
    }
}

@Composable
private fun InfoCard(
    systemInfo: SystemInfo,
    modifier: Modifier = Modifier,
) {
    @Composable
    fun InfoText(
        icon: ImageVector,
        title: String,
        content: String,
        bottomPadding: Dp = 24.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = bottomPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(24.dp),
                tint = colorScheme.onSurface,
            )
            Column {
                Text(
                    text = title,
                    fontSize = MiuixTheme.textStyles.headline1.fontSize,
                    fontWeight = FontWeight.Medium,
                    color = colorScheme.onSurface,
                )
                Text(
                    text = content,
                    fontSize = MiuixTheme.textStyles.body2.fontSize,
                    color = colorScheme.onSurfaceVariantSummary,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
    }

    val selinuxDisplay = when (systemInfo.selinuxStatus) {
        "Enforcing" -> stringResource(R.string.selinux_status_enforcing)
        "Permissive" -> stringResource(R.string.selinux_status_permissive)
        "Disabled" -> stringResource(R.string.selinux_status_disabled)
        else -> stringResource(R.string.selinux_status_unknown)
    }
    val seccompDisplay = when (systemInfo.seccompStatus) {
        -1 -> stringResource(R.string.seccomp_status_not_supported)
        0 -> stringResource(R.string.seccomp_status_disabled)
        1 -> stringResource(R.string.seccomp_status_strict)
        2 -> stringResource(R.string.seccomp_status_filter)
        else -> stringResource(R.string.seccomp_status_unknown)
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                InfoText(
                    icon = MiuixIcons.Symbol.Tags.toImageVector(weight = SymbolWeights.Medium),
                    title = stringResource(R.string.home_manager_version),
                    content = systemInfo.managerVersion,
                )
                InfoText(
                    icon = MiuixIcons.Symbol.Processor.toImageVector(weight = SymbolWeights.Medium),
                    title = stringResource(R.string.home_kernel),
                    content = systemInfo.kernelVersion,
                )
                InfoText(
                    icon = MiuixIcons.Symbol.PhoneBackupRestore.toImageVector(weight = SymbolWeights.Medium),
                    title = stringResource(R.string.home_device_model),
                    content = systemInfo.deviceModel,
                )
                InfoText(
                    icon = MiuixIcons.Symbol.FingerprintFacePassword.toImageVector(weight = SymbolWeights.Regular),
                    title = stringResource(R.string.home_fingerprint),
                    content = systemInfo.fingerprint,
                    bottomPadding = 0.dp,
                )
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                InfoText(
                    icon = MiuixIcons.Symbol.Security2.toImageVector(weight = SymbolWeights.Medium),
                    title = stringResource(R.string.home_selinux_status),
                    content = selinuxDisplay,
                )
                InfoText(
                    icon = MiuixIcons.Symbol.Filter.toImageVector(weight = SymbolWeights.Medium),
                    title = stringResource(R.string.home_seccomp_status),
                    content = seccompDisplay,
                    bottomPadding = 0.dp,
                )
            }
        }
    }
}

@Preview(name = "Activated")
@Composable
private fun StatusCardActivatedPreview() {
    StatusCard(
        state = previewHomeScreenState(ksuVersion = 12345, lkmMode = true),
        actions = HomeActions({}, {})
    )
}

@Preview(name = "Not Activated")
@Composable
private fun StatusCardNotActivatedPreview() {
    StatusCard(state = previewHomeScreenState(ksuVersion = null, lkmMode = null), actions = HomeActions({}, {}))
}

@Preview(name = "Permissive")
@Composable
private fun StatusCardPermissivePreview() {
    StatusCard(
        state = previewHomeScreenState(ksuVersion = null, lkmMode = null, selinuxStatus = "Permissive"),
        actions = HomeActions({}, {})
    )
}

@Preview(name = "Jailbreak")
@Composable
private fun StatusCardJailbreakPreview() {
    StatusCard(
        state = previewHomeScreenState(ksuVersion = 12345, lkmMode = true, isLateLoadMode = true),
        actions = HomeActions({}, {})
    )
}

private val previewSystemInfo = SystemInfo(
    kernelVersion = "6.12.23-android16-5-g123456789000-abogki123456789-4k",
    managerVersion = "3.0.0 (30000)",
    deviceModel = "Xiaomi 17 Pro Max",
    fingerprint = "Xiaomi/popsicle/popsicle:16/BQ2A.250705.001-BP2A.250605.031.A3/OS3.0.313.0.WPBCNXM:user/release-keys",
    selinuxStatus = "Enforcing",
    seccompStatus = 2
)

private val previewUriHandler = object : UriHandler {
    override fun openUri(uri: String) {}
}

@Composable
private fun HomeScreenPreviewContent(
    ksuVersion: Int?,
    lkmMode: Boolean?,
    isSafeMode: Boolean = false,
    isLateLoadMode: Boolean = false,
    selinuxStatus: String = "Enforcing",
) {
    CompositionLocalProvider(LocalUriHandler provides previewUriHandler) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val actions = HomeActions({}, {})
            StatusCard(
                state = previewHomeScreenState(
                    ksuVersion = ksuVersion,
                    lkmMode = lkmMode,
                    isSafeMode = isSafeMode,
                    isLateLoadMode = isLateLoadMode,
                    selinuxStatus = selinuxStatus,
                ),
                actions = actions
            )
            InfoCard(
                systemInfo = previewSystemInfo.copy(selinuxStatus = selinuxStatus),
                modifier = Modifier.fillMaxWidth(),
            )
            SupportLinks(
                onOpenUrl = {},
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Preview(name = "Home Activated", showBackground = true)
@Composable
private fun HomeScreenActivatedPreview() {
    HomeScreenPreviewContent(ksuVersion = 12345, lkmMode = true)
}

@Preview(name = "Home Not Activated", showBackground = true)
@Composable
private fun HomeScreenNotActivatedPreview() {
    HomeScreenPreviewContent(ksuVersion = null, lkmMode = null)
}

@Preview(name = "Home Permissive", showBackground = true)
@Composable
private fun HomeScreenPermissivePreview() {
    HomeScreenPreviewContent(ksuVersion = null, lkmMode = null, selinuxStatus = "Permissive")
}

@Preview(name = "Home Jailbreak", showBackground = true)
@Composable
private fun HomeScreenJailbreakPreview() {
    HomeScreenPreviewContent(ksuVersion = 12345, lkmMode = true, isLateLoadMode = true)
}

private fun previewHomeScreenState(
    ksuVersion: Int?,
    lkmMode: Boolean?,
    isSafeMode: Boolean = false,
    isLateLoadMode: Boolean = false,
    selinuxStatus: String = "Enforcing",
) = HomeUiState(
    kernelVersion = KernelVersion(6, 1, 0),
    ksuVersion = ksuVersion,
    lkmMode = lkmMode,
    isLkmBundled = lkmMode == true,
    isManager = true,
    isManagerPrBuild = false,
    isKernelPrBuild = false,
    requiresNewKernel = false,
    requiresNewManager = false,
    isRootAvailable = ksuVersion != null,
    isSafeMode = isSafeMode,
    isLateLoadMode = isLateLoadMode,
    checkUpdateEnabled = false,
    latestVersionInfo = LatestVersionInfo(),
    currentManagerVersionCode = 10000,
    systemInfo = previewSystemInfo.copy(selinuxStatus = selinuxStatus),
    kernelUAPIVersion = 1,
    managerUAPIVersion = 1,
)
