package me.weishu.kernelsu.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.PagerDefaults.pageNestedScrollConnection
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainWidth
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.Natives
import me.weishu.kernelsu.R
import me.weishu.kernelsu.ui.core.AuroraStartup
import me.weishu.kernelsu.ui.component.aurora.AuroraNavArch
import me.weishu.kernelsu.ui.component.aurora.AuroraPowerArch
import me.weishu.kernelsu.ui.component.aurora.AuroraPageBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraBackgroundPrefs
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.ClassicMainFrame
import me.weishu.kernelsu.ui.component.aurora.GlassMainFrame
import me.weishu.kernelsu.ui.component.aurora.CinemaMainFrame
import me.weishu.kernelsu.ui.component.aurora.CompactMainFrame
import me.weishu.kernelsu.ui.component.aurora.auroraLiquidGlassTint
import me.weishu.kernelsu.ui.component.aurora.AuroraStaticBackdrop
import me.weishu.kernelsu.ui.component.aurora.NativeMainFrame
import me.weishu.kernelsu.ui.component.aurora.AuroraSplashOverlay
import me.weishu.kernelsu.ui.component.bottombar.BottomBar
import me.weishu.kernelsu.ui.component.bottombar.MainPagerState
import me.weishu.kernelsu.ui.component.bottombar.NavigationBadgeState
import me.weishu.kernelsu.ui.component.bottombar.NavigationRailMaterial
import me.weishu.kernelsu.ui.component.bottombar.NavigationRailMiuix
import me.weishu.kernelsu.ui.component.bottombar.WithMiuixPageRailInsets
import me.weishu.kernelsu.ui.component.bottombar.rememberMainPagerState
import me.weishu.kernelsu.ui.component.bottombar.rememberMaterialNavigationRailState
import me.weishu.kernelsu.ui.component.bottombar.rememberMiuixNavigationRailState
import me.weishu.kernelsu.ui.component.bottombar.useNavigationRail
import me.weishu.kernelsu.ui.component.dialog.GlassModalFocusHost
import me.weishu.kernelsu.ui.component.miuix.GlassMenuHost
import me.weishu.kernelsu.ui.component.miuix.GlassSearchRoute
import me.weishu.kernelsu.ui.navigation3.IntentDispatcher
import me.weishu.kernelsu.ui.navigation3.LocalNavigator
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.navigation3.rememberNavigator
import me.weishu.kernelsu.ui.screen.about.AboutScreen
import me.weishu.kernelsu.ui.screen.appprofile.AppProfileScreen
import me.weishu.kernelsu.ui.screen.colorpalette.ColorPaletteScreen
import me.weishu.kernelsu.ui.screen.executemoduleaction.ExecuteModuleActionScreen
import me.weishu.kernelsu.ui.screen.flash.FlashScreen
import me.weishu.kernelsu.ui.screen.home.HomePager
import me.weishu.kernelsu.ui.screen.feature.FeaturePager
import me.weishu.kernelsu.ui.screen.install.InstallScreen
import me.weishu.kernelsu.ui.screen.module.ModulePager
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoDetailScreen
import me.weishu.kernelsu.ui.screen.modulerepo.ModuleRepoScreen
import me.weishu.kernelsu.ui.screen.scriptrun.ScriptRunScreen
import me.weishu.kernelsu.ui.screen.settings.SettingPager
import me.weishu.kernelsu.ui.screen.sulog.SulogScreen
import me.weishu.kernelsu.ui.screen.superuser.SuperUserPager
import me.weishu.kernelsu.ui.screen.template.AppProfileTemplateScreen
import me.weishu.kernelsu.ui.screen.templateeditor.TemplateEditorScreen
import me.weishu.kernelsu.ui.theme.KernelSUTheme
import me.weishu.kernelsu.ui.theme.LocalColorMode
import me.weishu.kernelsu.ui.theme.LocalEnableBlur
import me.weishu.kernelsu.ui.theme.LocalEnableFloatingBottomBar
import me.weishu.kernelsu.ui.theme.LocalEnableNavigationBadge
import me.weishu.kernelsu.ui.theme.LocalModuleDescriptionMaxLines
import me.weishu.kernelsu.ui.util.LocalPageBackdrop
import me.weishu.kernelsu.ui.util.getSuperuserCount
import me.weishu.kernelsu.ui.util.install
import me.weishu.kernelsu.ui.util.rememberBlurBackdrop
import me.weishu.kernelsu.ui.util.rememberContentReady
import me.weishu.kernelsu.ui.viewmodel.MainActivityViewModel
import me.weishu.kernelsu.ui.viewmodel.MainPagerConfig
import me.weishu.kernelsu.ui.viewmodel.ModuleViewModel
import me.weishu.kernelsu.ui.viewmodel.SuperUserViewModel
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerGestureNestedScrollConnection
import top.yukonga.miuix.kmp.utils.PagerInterceptionMode
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.pagerGestureOverride

class MainActivity : ComponentActivity() {

    private val intentChannel = Channel<Intent>(capacity = Channel.BUFFERED)
    private var contentReady = false


    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        AuroraStartup.onActivityCreate()
        super.onCreate(savedInstanceState)
        // 系统 SplashScreen 只作为纯色底：图标透明、动画时长 0；
        // Compose 首帧后立刻移除，用户第一眼就是 Aurora 动画，不再先弹官方启动界面。
        splashScreen.setKeepOnScreenCondition { !contentReady }
        splashScreen.setOnExitAnimationListener { provider -> provider.remove() }

        val isManager = Natives.isManager
        if (isManager && Natives.kernelUAPIVersion == Natives.managerUAPIVersion) install()

        if (savedInstanceState == null) intent?.let { intentChannel.trySend(it) }

        // 打开 App 即自动拉起挂件实时服务（前台上下文，不受后台 FGS 限制），
        // 并按偏好隐藏最近任务卡片，避免「一键清后台」把服务连带划掉。
        runCatching {
            me.weishu.kernelsu.ui.component.aurora.AuroraWidgetProvider.ensureLive(this)
            val atm = getSystemService(android.app.ActivityManager::class.java)
            val hide = me.weishu.kernelsu.ui.component.aurora.AuroraStealthPrefs.hideRecents(this)
            atm?.appTasks?.forEach { task -> runCatching { task.setExcludeFromRecents(hide) } }
        }

        setContent {
            val viewModel = viewModel<MainActivityViewModel>()
            val moduleViewModel = viewModel<ModuleViewModel>()
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val selectedMainPage by viewModel.selectedMainPage.collectAsStateWithLifecycle()
            val appSettings = uiState.appSettings
            val uiMode = uiState.uiMode
            val darkMode = appSettings.colorMode.isDark || (appSettings.colorMode.isSystem && isSystemInDarkTheme())

            DisposableEffect(darkMode) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    ) { darkMode },
                )
                window.isNavigationBarContrastEnforced = false
                onDispose { }
            }

            val navigator = rememberNavigator(Route.Main)
            val context = LocalContext.current
            val uriHandler = LocalUriHandler.current
            val systemDensity = LocalDensity.current
            val density = remember(systemDensity, uiState.pageScale) {
                Density(systemDensity.density * uiState.pageScale, systemDensity.fontScale)
            }

            CompositionLocalProvider(
                LocalUriHandler provides object : UriHandler {
                    override fun openUri(uri: String) {
                        try {
                            uriHandler.openUri(uri)
                        } catch (_: IllegalArgumentException) {
                            Toast.makeText(context, R.string.external_link_open_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                LocalNavigator provides navigator,
                LocalDensity provides density,
                LocalColorMode provides appSettings.colorMode.value,
                LocalEnableBlur provides uiState.enableBlur,
                LocalEnableFloatingBottomBar provides uiState.enableFloatingBottomBar,
                LocalEnableNavigationBadge provides uiState.enableNavigationBadge,
                LocalModuleDescriptionMaxLines provides uiState.moduleDescriptionMaxLines,
                LocalUiMode provides uiMode,
            ) {
                KernelSUTheme(appSettings = appSettings, uiMode = uiMode) {
                    Box(Modifier.fillMaxSize()) {
                    val swipeDismiss = if (uiState.enableSwipeDismiss) {
                        if (LocalLayoutDirection.current == androidx.compose.ui.unit.LayoutDirection.Rtl) {
                            NavSwipeDirection.RightToLeft
                        } else {
                            NavSwipeDirection.LeftToRight
                        }
                    } else {
                        NavSwipeDirection.None
                    }
                    val flashRoute = navigator.current() as? Route.Flash
                    var flashBackEnabled by remember(flashRoute) { mutableStateOf(false) }
                    val scriptRunRoute = navigator.current() as? Route.ScriptRun
                    var scriptRunBackEnabled by remember(scriptRunRoute) { mutableStateOf(true) }
                    // Read here, not inside the NavDisplay builder: NavDisplay only rebuilds its entries
                    // (and their swipeDismiss) when the builder lambda changes, so it must capture the value.
                    val scriptRunSwipeDismiss = if (scriptRunBackEnabled) swipeDismiss else NavSwipeDirection.None
                    val mainScreenEntry: @Composable (Route) -> Unit = { route ->
                        GlassSearchRoute(active = navigator.current() == route) {
                            MainScreen(
                                initialPage = selectedMainPage,
                                moduleViewModel = moduleViewModel,
                                pagerInterceptionMode = uiState.pagerInterceptionMode,
                                onPageChanged = viewModel::setSelectedMainPage,
                            )
                        }
                    }

                    // 二级页面不透明背板：NavDisplay 转场 / 叠加时下层 Main 页
                    //（含「更多功能」列表文字）不会透过半透明玻璃卡片，消除字重叠。
                    // Main 页自身仍保留 Aurora 壁纸，不受影响。
                    val opaquePage: @Composable (@Composable () -> Unit) -> Unit = { page ->
                        Box(Modifier.fillMaxSize()) {
                            // 本页自己铺一份壁纸，再叠高不透明度遮罩：
                            // 既挡住下层页面文字（防字重叠），又不再是一片纯色。
                            AuroraStaticBackdrop(Modifier.matchParentSize())
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .background(
                                        // 本页 AuroraPageBackdrop 自带实色底/自定义图片，
                                        // 已完全挡住下层文字；这层只需保证本页文字可读。
                                        auroraLiquidGlassTint(darkMode).copy(
                                            alpha = if (darkMode) 0.42f else 0.48f
                                        )
                                    )
                            )
                            page()
                        }
                    }

                    val navDisplay = @Composable {
                        NavDisplay(
                            backStack = navigator.backStack,
                            effects = NavDisplayEffects(cornerClipRadius = rememberNavSystemCornerRadius()),
                            onBack = {
                                when (val top = navigator.current()) {
                                    is Route.TemplateEditor -> {
                                        if (!top.readOnly) {
                                            navigator.setResult("template_edit", true)
                                        } else {
                                            navigator.pop()
                                        }
                                    }

                                    else -> navigator.pop()
                                }
                            }) {
                            entry<Route.Main>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.About>(swipeDismiss = swipeDismiss) { opaquePage { AboutScreen() } }
                            entry<Route.Sulog>(swipeDismiss = swipeDismiss) { key ->
                                opaquePage { GlassSearchRoute(active = navigator.current() == key) { SulogScreen() } }
                            }
                            entry<Route.ColorPalette>(swipeDismiss = swipeDismiss) { opaquePage { ColorPaletteScreen() } }
                            entry<Route.AppProfileTemplate>(swipeDismiss = swipeDismiss) { opaquePage { AppProfileTemplateScreen() } }
                            entry<Route.TemplateEditor>(swipeDismiss = swipeDismiss) { key -> opaquePage { TemplateEditorScreen(key.template, key.readOnly) } }
                            entry<Route.AppProfile>(swipeDismiss = swipeDismiss) { key -> opaquePage { AppProfileScreen(key.uid) } }
                            entry<Route.ModuleRepo>(swipeDismiss = swipeDismiss) { key ->
                                opaquePage { GlassSearchRoute(active = navigator.current() == key) { ModuleRepoScreen(moduleViewModel) } }
                            }
                            entry<Route.ModuleRepoDetail>(swipeDismiss = swipeDismiss) { key ->
                                opaquePage {
                                    ModuleRepoDetailScreen(key.module, moduleViewModel)
                                }
                            }
                            entry<Route.Install>(swipeDismiss = swipeDismiss) { opaquePage { InstallScreen() } }
                            entry<Route.Flash>(swipeDismiss = if (flashBackEnabled) swipeDismiss else NavSwipeDirection.None) { key ->
                                opaquePage {
                                FlashScreen(
                                    key.flashIt,
                                    onBackEnabledChange = { enabled ->
                                        if (navigator.current() == key) flashBackEnabled = enabled
                                    },
                                    onModuleFlashFinished = {
                                        moduleViewModel.markNeedRefresh()
                                        moduleViewModel.fetchModuleList()
                                    },
                                )
                                }
                            }
                            entry<Route.ExecuteModuleAction>(swipeDismiss = swipeDismiss) { key ->
                                opaquePage {
                                    ExecuteModuleActionScreen(key.moduleId, key.fromShortcut)
                                }
                            }
                            entry<Route.ScriptRun>(swipeDismiss = scriptRunSwipeDismiss) { key ->
                                opaquePage {
                                ScriptRunScreen(
                                    key.arg,
                                    onBackEnabledChange = { enabled ->
                                        if (navigator.current() == key) scriptRunBackEnabled = enabled
                                    },
                                )
                                }
                            }
                            entry<Route.Home>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.SuperUser>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.Module>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                            entry<Route.Settings>(swipeDismiss = swipeDismiss) { mainScreenEntry(it) }
                        }
                    }

                    when (uiMode) {
                        UiMode.Material -> androidx.compose.material3.Scaffold(
                            containerColor = Color.Transparent
                        ) {
                            IntentDispatcher(intentChannel = intentChannel)
                            navDisplay()
                        }

                        UiMode.Miuix -> {
                            // 关键：外层 Scaffold 提供全局 popupHost。SettingPagerMiuix 自己的
                            // Scaffold(popupHost = { }) 是空宿主，界面风格 / 主题 / 启动动画 /
                            // 玻璃通透度 / 强调色等 GlassDropdownPreference 与所有玻璃弹窗都挂到
                            // 这一层。aurora.14 去掉 Scaffold 后弹窗无处挂载，只剩 press 变灰、
                            // 点了没有任何效果。原生 / 经典框架同样只换外壳，内层宿主完全不动。
                            val pageBackdrop = rememberBlurBackdrop(uiState.enableBlur)
                            Scaffold {
                                CompositionLocalProvider(LocalPageBackdrop provides pageBackdrop) {
                                    GlassModalFocusHost(activeDestination = navigator.current()) {
                                        IntentDispatcher(intentChannel = intentChannel)
                                        GlassMenuHost {
                                            Box(Modifier.then(if (pageBackdrop != null) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
                                                navDisplay()
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    SideEffect { contentReady = true }
                    // v66：由首帧就绪 + 启动阶段契约驱动淡出，取代固定 1250ms 白等
                    AuroraSplashOverlay(ready = contentReady)
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intentChannel.trySend(intent)
    }
}

val LocalMainPagerState = staticCompositionLocalOf<MainPagerState> { error("LocalMainPagerState not provided") }

@SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
@Composable
fun MainScreen(
    initialPage: Int = 0,
    moduleViewModel: ModuleViewModel,
    pagerInterceptionMode: Int = PagerInterceptionMode.CrossAxis.ordinal,
    onPageChanged: (Int) -> Unit = {},
) {
    val navController = LocalNavigator.current
    val enableBlur = LocalEnableBlur.current
    val enableFloatingBottomBar = LocalEnableFloatingBottomBar.current
    val useNavigationRail = useNavigationRail(enableFloatingBottomBar)
    val uiMode = LocalUiMode.current
    val isFullFeatured = Natives.isFullFeatured()
    // v64 双轨导航栏架构：rail 状态不再要求 isFullFeatured。
    // 旧逻辑在无 root 时把两个 railState 置 null，且 BottomBar 也 return，
    // 于是无 root 既没有侧栏也没有底栏、pager 手势还被禁用，完全无法切页。
    val navPolicy = remember(isFullFeatured) { AuroraNavArch.forRoot(isFullFeatured) }
    val glassRailState = if (useNavigationRail && uiMode == UiMode.Miuix && navPolicy.railStateEnabled) {
        rememberMiuixNavigationRailState()
    } else {
        null
    }
    val materialRailState = if (useNavigationRail && uiMode == UiMode.Material && navPolicy.railStateEnabled) {
        rememberMaterialNavigationRailState()
    } else {
        null
    }
    val railAnimating: (() -> Boolean)? = remember(glassRailState, materialRailState) {
        when {
            glassRailState != null -> ({ glassRailState.progress != if (glassRailState.expanded) 1f else 0f })
            materialRailState != null -> ({ materialRailState.isAnimating })
            else -> null
        }
    }
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { MainPagerConfig.PAGE_COUNT })
    val mainPagerState = rememberMainPagerState(
        pagerState = pagerState,
        animatePageChanges = { glassRailState?.let { !it.expanded } ?: !useNavigationRail },
    )
    val pagerMode = PagerInterceptionMode.entries.getOrElse(pagerInterceptionMode) {
        PagerInterceptionMode.Native
    }
    val interceptPagerGestures = pagerMode == PagerInterceptionMode.CrossAxis
    // 无 root 也允许手势切页；只读轨道只是关掉角标与昂贵页面加载。
    var userScrollEnabled by remember(navPolicy.pagerGestureEnabled) {
        mutableStateOf(navPolicy.pagerGestureEnabled)
    }

    val enableNavigationBadge = LocalEnableNavigationBadge.current
    val badgeEnabled = enableNavigationBadge && navPolicy.badgeEnabled
    val moduleUiState by moduleViewModel.uiState.collectAsStateWithLifecycle()
    // 角标计数用 derivedStateOf 缓存：uiState 变化不再每次重组都扫两遍列表
    val moduleEnabledCount by remember(moduleUiState) {
        derivedStateOf { moduleUiState.modules.count { it.enabled } }
    }
    val moduleUpdatableCount by remember(moduleUiState) {
        derivedStateOf { moduleUiState.updateInfo.count { it.value.downloadUrl.isNotBlank() } }
    }

    val superUserViewModel = viewModel<SuperUserViewModel>()
    val grantedUidCount by remember(superUserViewModel) {
        superUserViewModel.uiState
            .map { state -> state.groupedApps.count { it.anyAllowSu } }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(0)

    LifecycleResumeEffect(isFullFeatured, moduleViewModel) {
        if (isFullFeatured) {
            val state = moduleViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                moduleViewModel.fetchModuleList()
            }
        }
        onPauseOrDispose {}
    }

    LaunchedEffect(isFullFeatured, superUserViewModel) {
        if (isFullFeatured) {
            val state = superUserViewModel.uiState.value
            if (!state.hasLoaded && !state.isRefreshing) {
                superUserViewModel.initializePreferences()
                superUserViewModel.loadAppList()
            }
        }
    }

    // Loading the app list just for a badge is too expensive; read the kernel allowlist instead.
    var superuserCount by remember { mutableIntStateOf(0) }
    LaunchedEffect(badgeEnabled, grantedUidCount) {
        superuserCount = if (badgeEnabled) withContext(Dispatchers.IO) { getSuperuserCount() } else 0
    }

    val navigationBadge = if (badgeEnabled) {
        NavigationBadgeState(
            superuserCount = superuserCount,
            moduleEnabledCount = moduleEnabledCount,
            moduleUpdatableCount = moduleUpdatableCount,
        )
    } else {
        NavigationBadgeState()
    }
    val surfaceColor = when (uiMode) {
        UiMode.Material -> MaterialTheme.colorScheme.surface // Blur is not used in Material, this is just a placeholder
        UiMode.Miuix -> MiuixTheme.colorScheme.surface
    }
    val blurBackdrop = rememberBlurBackdrop(uiMode == UiMode.Miuix && enableBlur && !useNavigationRail && !enableFloatingBottomBar && !AuroraUiStyle.isNewFrame)

    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)

    val settledPage = mainPagerState.pagerState.settledPage
    LaunchedEffect(settledPage) {
        onPageChanged(settledPage)
    }

    val currentPage = mainPagerState.pagerState.currentPage
    LaunchedEffect(currentPage) {
        mainPagerState.syncPage()
    }

    MainScreenBackHandler(mainPagerState, navController)

    CompositionLocalProvider(
        LocalMainPagerState provides mainPagerState
    ) {
        val contentReady = rememberContentReady()
        val pagerFlingBehavior = flingBehavior(
            state = mainPagerState.pagerState,
            snapAnimationSpec = PagerNavigationSpringSpec,
        )
        val pagerContent = @Composable { bottomInnerPadding: Dp ->
            Box(modifier = if (blurBackdrop != null) Modifier.layerBackdrop(blurBackdrop) else Modifier) {
                if (uiMode == UiMode.Material && !AuroraUiStyle.isNative) AuroraPageBackdrop(Modifier.matchParentSize())
                HorizontalPager(
                    modifier = Modifier
                        .then(if (uiMode == UiMode.Miuix) Modifier.focusRestorer() else Modifier)
                        .pagerGestureOverride(
                            pagerState = mainPagerState.pagerState,
                            flingBehavior = pagerFlingBehavior,
                            mode = pagerMode,
                            enabled = userScrollEnabled && !AuroraUiStyle.isNewFrame,
                        )
                        .then(if (!AuroraUiStyle.isNewFrame && enableFloatingBottomBar && isRuntimeShaderSupported()) Modifier.layerBackdrop(backdrop) else Modifier),
                    state = mainPagerState.pagerState,
                    // 4 页常驻会让每页的背景层/模糊副本/列表同时处于组合中，
                    // 滚动与切页争抢主线程；保留前后各 1 页预组合即可顺滑切换。
                    // v65：预组合页数由电源态决定，息屏/后台为 0，省掉一整页组合与绘制
                    // 只读态不展示模块页，也不预组合不可见的页面
                    beyondViewportPageCount = if (contentReady && navPolicy.pagerGestureEnabled)
                        AuroraPowerArch.beyondPageCount() else 0,
                    overscrollEffect = null,
                    userScrollEnabled = userScrollEnabled && !interceptPagerGestures && !AuroraUiStyle.isNewFrame,
                    pageNestedScrollConnection = if (interceptPagerGestures) {
                        PagerGestureNestedScrollConnection
                    } else {
                        pageNestedScrollConnection(
                            state = mainPagerState.pagerState,
                            orientation = androidx.compose.foundation.gestures.Orientation.Horizontal,
                        )
                    },
                    flingBehavior = pagerFlingBehavior,
                ) { page ->
                    val isCurrentPage = page == settledPage
                    MainPagerPage(page, uiMode, railAnimating) {
                        when (page) {
                            0 -> if (contentReady || isCurrentPage) HomePager(navController, bottomInnerPadding, isCurrentPage)
                            // v68：pager 内容由目的地表自动分派，页面不自己猜该渲染什么
                            1 -> if (contentReady || isCurrentPage) {
                                if (navPolicy.destinationForPage(1) == AuroraNavArch.Destination.FEATURE) {
                                    FeaturePager(navController, bottomInnerPadding, isCurrentPage)
                                } else {
                                    SuperUserPager(navController, bottomInnerPadding, isCurrentPage)
                                }
                            }
                            2 -> if ((contentReady || isCurrentPage) && navPolicy.destinationForPage(2) != null) {
                                ModulePager(bottomInnerPadding, isCurrentPage, moduleViewModel)
                            }
                            3 -> if (contentReady || isCurrentPage) SettingPager(navController, bottomInnerPadding, isCurrentPage)
                        }
                    }
                }
            }
        }

        if (AuroraUiStyle.isNewFrame) {
            val badges = listOf(0, navigationBadge.superuserCount, navigationBadge.moduleEnabledCount, 0)
            val onSelect: (Int) -> Unit = { mainPagerState.animateToPage(it) }
            when (AuroraUiStyle.style) {
                AuroraUiStyle.NATIVE -> NativeMainFrame(settledPage, onSelect, badges, pagerContent)
                AuroraUiStyle.GLASS -> GlassMainFrame(settledPage, onSelect, badges, pagerContent)
                AuroraUiStyle.CINEMA -> CinemaMainFrame(settledPage, onSelect, badges, pagerContent)
                AuroraUiStyle.COMPACT -> CompactMainFrame(settledPage, onSelect, badges, pagerContent)
                else -> ClassicMainFrame(settledPage, onSelect, badges, pagerContent)
            }
        } else if (useNavigationRail) {
            val startInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)
                .only(WindowInsetsSides.Start)
            val navBarBottomPadding = WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold(
                    containerColor = Color.Transparent
                ) {
                    Row {
                        if (materialRailState != null) {
                            NavigationRailMaterial(navigationBadge, materialRailState)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .consumeWindowInsets(startInsets)
                        ) {
                            pagerContent(navBarBottomPadding)
                        }
                    }
                }

                UiMode.Miuix -> Scaffold(popupHost = {}) { _ ->
                    if (glassRailState != null) {
                        NavigationRailMiuix(navigationBadge, glassRailState) { pagerContent(navBarBottomPadding) }
                    } else {
                        pagerContent(navBarBottomPadding)
                    }
                }
            }
        } else {
            val bottomBar = @Composable {
                Box(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BottomBar(
                        blurBackdrop = blurBackdrop,
                        backdrop = backdrop,
                        navigationBadge = navigationBadge,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }

            when (uiMode) {
                UiMode.Material -> androidx.compose.material3.Scaffold(
                    bottomBar = bottomBar,
                    containerColor = Color.Transparent
                ) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }

                UiMode.Miuix -> Scaffold(bottomBar = bottomBar, popupHost = {}) { innerPadding ->
                    pagerContent(innerPadding.calculateBottomPadding())
                }
            }
        }
    }
}

@Composable
private fun MainPagerPage(
    page: Int,
    uiMode: UiMode,
    railAnimating: (() -> Boolean)?,
    content: @Composable () -> Unit,
) {
    if (railAnimating == null) {
        content()
        return
    }

    val pagerState = LocalMainPagerState.current.pagerState
    val freeze = remember(pagerState, page, railAnimating) {
        derivedStateOf {
            kotlin.math.abs(page - pagerState.currentPage - pagerState.currentPageOffsetFraction) >= 1f && railAnimating()
        }
    }
    // Update preloaded pages at rest, before the next swipe can expose their old layout.
    val shouldFreeze = remember(freeze) { { freeze.value } }
    when (uiMode) {
        UiMode.Miuix -> WithMiuixPageRailInsets(shouldFreeze, content)
        UiMode.Material -> Box(remember(shouldFreeze) { Modifier.keepPageWidthWhileFrozen(shouldFreeze) }) { content() }
    }
}

private fun Modifier.keepPageWidthWhileFrozen(freeze: () -> Boolean): Modifier {
    var lastWidth: Constraints? = null
    return clipToBounds().layout { measurable, constraints ->
        val held = lastWidth
        val used = if (freeze() && held != null) {
            constraints.copy(minWidth = held.minWidth, maxWidth = held.maxWidth)
        } else {
            constraints.also { lastWidth = it }
        }
        val placeable = measurable.measure(used)
        layout(constraints.constrainWidth(placeable.width), placeable.height) {
            placeable.placeRelative(0, 0)
        }
    }
}


@Composable
private fun MainScreenBackHandler(
    mainState: MainPagerState,
    navController: Navigator,
) {
    val isPagerBackHandlerEnabled by remember {
        derivedStateOf {
            navController.current() is Route.Main && navController.backStackSize() == 1 && mainState.selectedPage != 0
        }
    }

    val navEventState = rememberNavigationEventState(NavigationEventInfo.None)

    NavigationBackHandler(
        state = navEventState,
        isBackEnabled = isPagerBackHandlerEnabled,
        onBackCompleted = {
            mainState.animateToPage(0)
        }
    )
}
