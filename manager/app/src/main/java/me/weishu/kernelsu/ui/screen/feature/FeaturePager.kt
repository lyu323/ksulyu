package me.weishu.kernelsu.ui.screen.feature

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.R
import me.weishu.kernelsu.magica.MagicaService
import me.weishu.kernelsu.ui.component.aurora.AuroraBackdrop
import me.weishu.kernelsu.ui.component.aurora.AuroraUiStyle
import me.weishu.kernelsu.ui.component.aurora.AuroraV2Deck
import me.weishu.kernelsu.ui.component.aurora.AuroraWirelessAdb
import me.weishu.kernelsu.ui.component.dialog.rememberLoadingDialog
import me.weishu.kernelsu.ui.navigation3.Navigator
import me.weishu.kernelsu.ui.navigation3.Route
import me.weishu.kernelsu.ui.screen.home.AuroraSectionBody
import me.weishu.kernelsu.ui.component.aurora.AuroraNoteText
import me.weishu.kernelsu.ui.screen.home.HomeActions
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import me.weishu.kernelsu.ui.viewmodel.AuroraMainViewModel
import me.weishu.kernelsu.ui.viewmodel.HomeViewModel
import top.yukonga.miuix.kmp.basic.Text
import kotlin.time.Duration.Companion.milliseconds

/**
 * v68「功能」页（无 root 导航栏中间项）。
 *
 * MVVM 中的 View：只观察 AuroraMainViewModel / HomeViewModel 的 StateFlow，
 * 分区列表来自 ViewModel 的自动分配结果，内容装配复用 AuroraSectionBody，
 * 与首页共用同一份状态源，不重复探测、不重复组装蓝图。
 */
@Composable
fun FeaturePager(
    navigator: Navigator,
    bottomInnerPadding: Dp,
    isCurrentPage: Boolean = true,
) {
    val archViewModel = viewModel<AuroraMainViewModel>()
    val arch by archViewModel.uiState.collectAsStateWithLifecycle()
    val homeViewModel = viewModel<HomeViewModel>()
    val homeState by homeViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val loadingDialog = rememberLoadingDialog()
    val scope = rememberCoroutineScope()
    val adbGranted = AuroraWirelessAdb.secureSettingsGranted(context)
    val dark = isInDarkTheme()
    LaunchedEffect(Unit) {
        archViewModel.refresh(dark, AuroraUiStyle.isCompact, adbGranted)
    }

    val actions = HomeActions(
        onInstallClick = { navigator.push(Route.Install) },
        onOpenUrl = uriHandler::openUri,
        onJailbreakClick = {
            loadingDialog.showLoading()
            context.startService(Intent(context, MagicaService::class.java))
            scope.launch(Dispatchers.IO) {
                delay(30_000.milliseconds)
                withContext(Dispatchers.Main) {
                    loadingDialog.hide()
                    Toast.makeText(context, R.string.jailbreak_timeout, Toast.LENGTH_LONG).show()
                }
            }
        },
        onNavigate = { route -> navigator.push(route) },
        onCheckRepoUpdate = homeViewModel::checkUpdateNow,
    )

    val blueprint = arch.blueprint
    val sections = blueprint.sections.filter { it.slot in arch.featureSlots }

    Box {
        AuroraBackdrop(Modifier.matchParentSize())
        LazyColumn(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(key = "feature-header") {
                FeatureHeader(title = "功能", arch = arch)
            }
            items(sections, key = { it.slot }) { sec ->
                AuroraV2Deck(sec.id, sec.title, sec.hint, blueprint.style) {
                    AuroraSectionBody(sec.slot, homeState, actions, false, arch.pinnedCards.toSet())
                }
            }
            item(key = "feature-footer") {
                Spacer(
                    Modifier.height(
                        bottomInnerPadding + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    )
                )
            }
        }
    }
}

@Composable
private fun FeatureHeader(
    title: String,
    arch: AuroraMainViewModel.UiState,
) {
    val s = arch.blueprint.style
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(text = title, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = s.ink)
        AuroraNoteText(
            text = "自动分配 · ${arch.featureSlots.size} 个分区 · ${arch.policy.track.label} · 固定卡已移至主页",
        )
        Text(
            text = "分区 ${arch.blueprint.sections.filter { it.slot in arch.featureSlots }.joinToString("  ") { it.id }}",
            fontSize = 10.sp,
            color = s.accent,
        )
    }
}
