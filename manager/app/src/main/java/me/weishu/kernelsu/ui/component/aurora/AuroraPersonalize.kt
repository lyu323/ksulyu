package me.weishu.kernelsu.ui.component.aurora

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.drawable.Icon
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.widget.Toast
import me.weishu.kernelsu.ui.util.getRootShell
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text

/**
 * 应用图标切换：4 套内置 adaptive icon 走 activity-alias；
 * 「自定义图标」用系统标准固定快捷方式（pinned shortcut）把相册图片放到桌面，
 * 不需要 root / Shizuku / 重启，也不伪造系统级换图标能力。
 */
object AuroraIconPrefs {
    private const val KEY = "aurora_icon_index"
    private const val KEY_CUSTOM = "aurora_icon_custom_uri"
    private const val PREFS = "settings"

    val ALIASES = listOf(
        "me.weishu.kernelsu.ui.AliasAurora" to "极光晶核",
        "me.weishu.kernelsu.ui.AliasAbyss" to "深渊裂隙",
        "me.weishu.kernelsu.ui.AliasMint" to "薄荷薄雾",
        "me.weishu.kernelsu.ui.AliasSilver" to "银翼",
        "me.weishu.kernelsu.ui.AliasPrism" to "棱镜彩玻",
        "me.weishu.kernelsu.ui.AliasSakura" to "樱粉薄暮",
        "me.weishu.kernelsu.ui.AliasGlacier" to "冰川蓝光",
        "me.weishu.kernelsu.ui.AliasNight" to "极夜深蓝",
        "me.weishu.kernelsu.ui.AliasNova" to "棱镜翼核",
    )

    private val prefs by lazy {
        me.weishu.kernelsu.ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun current(): Int = try {
        prefs.getInt(KEY, 0).coerceIn(0, ALIASES.lastIndex)
    } catch (_: Throwable) { 0 }

    fun customUri(): String = try { prefs.getString(KEY_CUSTOM, "") ?: "" } catch (_: Throwable) { "" }

    /** 先启用目标再禁用其他，避免桌面图标出现短暂空窗。 */
    fun apply(context: Context, index: Int): Boolean = try {
        val i = index.coerceIn(0, ALIASES.lastIndex)
        val pm = context.packageManager
        pm.setComponentEnabledSetting(
            ComponentName(context, ALIASES[i].first),
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP,
        )
        ALIASES.forEachIndexed { j, (name, _) ->
            if (j != i) {
                pm.setComponentEnabledSetting(
                    ComponentName(context, name),
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        prefs.edit().putInt(KEY, i).apply()
        true
    } catch (_: Throwable) { false }

    /**
     * 清理由旧版创建的动态快捷方式；固定快捷方式由桌面持有，App 无法直接删除，
     * 界面会提示用户长按桌面多余图标移除。本版起不再调用 requestPinShortcut。
     */
    fun cleanupShortcuts(context: Context) {
        runCatching {
            val sm = context.getSystemService(Context.SHORTCUT_SERVICE) as ShortcutManager
            sm.removeAllDynamicShortcuts()
            sm.disableShortcuts(listOf("ksuyu_custom_icon"), "已改为原地替换应用图标")
            prefs.edit().remove(KEY_CUSTOM).apply()
        }
    }

    /** 当前能用的授权通道，界面如实展示。 */
    fun shellChannel(): String = when {
        AuroraRootState.state.value.root -> "root"
        AuroraShizuku.permissionGranted() -> "Shizuku"
        else -> "adb"
    }

    private fun aliasCommand(index: Int): String {
        val i = index.coerceIn(0, ALIASES.lastIndex)
        return buildString {
            append("pm enable me.weishu.kernelsu/").append(ALIASES[i].first.removePrefix("me.weishu.kernelsu"))
            ALIASES.forEachIndexed { j, (name, _) ->
                if (j != i) {
                    append("; pm disable me.weishu.kernelsu/")
                    append(name.removePrefix("me.weishu.kernelsu"))
                }
            }
        }
    }

    fun adbCommand(index: Int): String = "adb shell " + aliasCommand(index)

    /**
     * 三通道切换：root shell → Shizuku shell → 本地 PackageManager API。
     * shell 通道执行的是标准 pm enable/disable，比单纯 setComponentEnabledSetting
     * 更容易让桌面立刻刷新别名图标。
     */
    fun applyViaShell(context: Context, index: Int): Pair<Boolean, String> {
        val cmd = aliasCommand(index)
        val root = runCatching {
            getRootShell().newJob().add(cmd).to(ArrayList<String>(), null).exec()
            "root"
        }.getOrNull()
        if (root != null) {
            apply(context, index)
            return true to root
        }
        val sh = AuroraShizuku.exec(cmd)
        if (sh != null) {
            apply(context, index)
            return true to "Shizuku"
        }
        return apply(context, index) to "本地 API"
    }

    /** 用动态快捷方式承载相册图片：不需要桌面特殊支持，长按 App 图标即可看到。 */
    fun publishDynamicShortcut(context: Context, uri: android.net.Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= 432 && h / 2 >= 432) { sample *= 2; w /= 2; h /= 2 }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return false
        val sm = context.getSystemService(Context.SHORTCUT_SERVICE) as ShortcutManager
        val intent = Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(context, "me.weishu.kernelsu.ui.MainActivity"))
        val info = ShortcutInfo.Builder(context, "ksuyu_custom_icon")
            .setShortLabel("KSUYU")
            .setLongLabel("KSUYU 自定义图标")
            .setIcon(Icon.createWithAdaptiveBitmap(bitmap))
            .setIntent(intent)
            .build()
        sm.setDynamicShortcuts(listOf(info))
        prefs.edit().putString(KEY_CUSTOM, uri.toString()).apply()
        true
    } catch (_: Throwable) { false }

    /**
     * 从相册选的图做成真正的桌面图标：ShortcutManager.requestPinShortcut。
     * Android 8+ 标准能力；桌面会弹一次确认，用户同意后即以该图片作为快捷图标。
     */
    fun pinCustomIcon(context: Context, uri: android.net.Uri): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        var w = bounds.outWidth
        var h = bounds.outHeight
        while (w / 2 >= 432 && h / 2 >= 432) { sample *= 2; w /= 2; h /= 2 }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return false
        val sm = context.getSystemService(Context.SHORTCUT_SERVICE) as ShortcutManager
        if (!sm.isRequestPinShortcutSupported) return false
        val intent = Intent(Intent.ACTION_MAIN)
            .setComponent(ComponentName(context, "me.weishu.kernelsu.ui.MainActivity"))
        val info = ShortcutInfo.Builder(context, "ksuyu_custom_icon")
            .setShortLabel("KSUYU")
            .setIcon(Icon.createWithAdaptiveBitmap(bitmap))
            .setIntent(intent)
            .build()
        val ok = sm.requestPinShortcut(info, null)
        if (ok) prefs.edit().putString(KEY_CUSTOM, uri.toString()).apply()
        ok
    } catch (_: Throwable) { false }
}

private val bgNames = listOf(
    "极光", "薄荷", "深海", "紫罗兰", "自定义图片", "樱粉",
    "琥珀", "极夜", "青柠", "玫瑰", "冰川", "薄雾",
    "珊瑚", "森林", "星海", "银灰",
)
private val splashNames = listOf(
    "极光环", "星轨", "脉冲", "涡旋", "网格", "轨道",
    "蝶变", "棱光", "潮汐", "绽放", "绝望深渊", "新星",
)
private val styleNames = listOf(
    "MIUIX 玻璃", "Material", "原生", "经典", "水晶玻璃", "影院", "紧凑",
)
private val accentNames = listOf("薄荷", "青蓝", "紫罗兰", "樱粉")
private val glassNames = listOf("通透", "标准", "柔和")
private val materialNames = listOf("水晶", "雾面", "液态", "彩玻")
private val backdropNames = listOf("柔和", "清晰", "极致")
private val tabs = listOf("风格", "背景", "动画", "图标", "细节")

/**
 * 免 root 个性化中心：5 个内部分页，一次只显示一屏内容，不再需要长距离上下滑动。
 * 全部读写与主设置同一份 SharedPreferences，即时生效。
 */
@Composable
fun AuroraPersonalizeCard() {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    var tick by remember { mutableIntStateOf(0) }
    var hint by remember { mutableStateOf("") }
    val fg = AuroraTextPrefs.fg()
    val violet = Color(0xFF8E9CFF)
    val mint = Color(0xFF43D9A3)

    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: Throwable) { }
            AuroraBackgroundPrefs.imageUri = uri.toString()
            AuroraBackgroundPrefs.style = AuroraBackgroundPrefs.STYLE_IMAGE
            tick++
            hint = "自定义背景已应用"
        }
    }
    val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            catch (_: Throwable) { }
            // 只更新长按快捷方式的图标素材，绝不再往桌面创建第二个图标
            val dyn = AuroraIconPrefs.publishDynamicShortcut(context, uri)
            hint = if (dyn)
                "图片已作为长按图标素材；若要替换桌面图标，请用下方 8 套内置图标原地切换"
            else "图片处理失败，请换一张正方形 PNG 再试"
            Toast.makeText(context, hint, Toast.LENGTH_LONG).show()
            tick++
        }
    }

    AuroraGlassCard(cornerRadius = 22.dp, contentPadding = 12.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(violet, Color(0xFFFF8FB1))))
                )
                Spacer(Modifier.width(8.dp))
                Text(text = "外观与个性化", fontSize = AuroraTextPrefs.fs(14f), fontWeight = FontWeight.Bold, color = fg)
                Spacer(Modifier.weight(1f))
                Text(text = "无需 root", fontSize = AuroraTextPrefs.fs(11f), color = auroraAccentInk())
            }
            Text(
                text = "风格 / 背景 / 启动动画 / 图标 / 流畅度，分页切换不撑长首页",
                fontSize = AuroraTextPrefs.fs(11f), color = AuroraTextPrefs.sub(0.62f),
            )
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                contentPadding = PaddingValues(horizontal = 1.dp),
            ) {
                itemsIndexed(tabs) { i, name -> PChip(name, i == tab) { tab = i; hint = "" } }
            }
            when (tab) {
                0 -> {
                    PGroup("界面风格", styleNames, AuroraUiStyle.style) { i ->
                        AuroraUiStyle.style = i; tick++
                        hint = "界面风格已切换，若未立即变化请重进页面"
                    }
                    PGroup("强调色", accentNames, AuroraBackgroundPrefs.accent) { i ->
                        AuroraBackgroundPrefs.accent = i; tick++
                    }
                }
                1 -> {
                    PGroup("背景方案", bgNames, AuroraBackgroundPrefs.style) { i ->
                        AuroraBackgroundPrefs.style = i; tick++
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PChip("选背景图", true) {
                            try { pickImage.launch(arrayOf("image/*")) }
                            catch (_: Throwable) { hint = "无法打开图片选择器" }
                        }
                    }
                    PGroup("背景可见度", backdropNames, AuroraBackgroundPrefs.backdrop) { i ->
                        AuroraBackgroundPrefs.backdrop = i; tick++
                    }
                }
                2 -> {
                    PGroup("启动动画 · 点击即试播", splashNames, AuroraBackgroundPrefs.splashStyle) { i ->
                        AuroraBackgroundPrefs.splashStyle = i
                        AuroraSplashController.showOnce(i)
                        tick++
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PChip("试播当前动画", false) {
                            AuroraSplashController.showOnce(AuroraBackgroundPrefs.splashStyle)
                        }
                    }
                }
                3 -> {
                    LaunchedEffect(Unit) { AuroraIconPrefs.cleanupShortcuts(context) }
                    val chan = AuroraIconPrefs.shellChannel()
                    Text(
                        text = "原地替换桌面图标位 · 当前通道 $chan（root / Shizuku 走 pm enable，adb 可复制命令）",
                        fontSize = AuroraTextPrefs.fs(10f), color = if (chan == "adb") auroraAmberInk() else auroraAccentInk(),
                    )
                    PGroup("替换应用图标（8 套 · 不新增桌面图标）", AuroraIconPrefs.ALIASES.map { it.second }, AuroraIconPrefs.current()) { i ->
                        val (ok, via) = AuroraIconPrefs.applyViaShell(context, i)
                        tick++
                        hint = if (ok) "已通过 $via 切换图标，桌面可能需要几秒刷新" else "图标切换失败"
                        Toast.makeText(context, hint, Toast.LENGTH_SHORT).show()
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PChip("相册图片作图标素材", true) {
                            try { pickIcon.launch(arrayOf("image/*")) }
                            catch (_: Throwable) { hint = "无法打开图片选择器" }
                        }
                        PChip("复制 adb 命令", false) {
                            AuroraWirelessAdb.copy(
                                context,
                                AuroraIconPrefs.adbCommand(AuroraIconPrefs.current()),
                                "adb 换图标命令",
                            )
                        }
                    }
                    Text(
                        text = "「替换应用图标」用 pm enable/disable 切换 8 套 activity-alias：桌面图标位原地变化，" +
                            "不会多出一个图标。本版已停止创建固定快捷方式并清理动态快捷方式；" +
                            "若桌面还留着旧版多出的那个图标，请长按它拖到「移除」。" +
                            "Android 不允许普通应用运行时改写已安装 APK 的图标资源，所以任意图片只能作为" +
                            "长按快捷方式素材，真正的桌面图标替换请用上方 8 套或 adb 命令。",
                        fontSize = AuroraTextPrefs.fs(10f), color = AuroraTextPrefs.sub(0.55f),
                    )
                }
                else -> {
                    PGroup("玻璃质感", glassNames, AuroraBackgroundPrefs.glass) { i ->
                        AuroraBackgroundPrefs.glass = i; tick++
                    }
                    PGroup("玻璃材质", materialNames, AuroraBackgroundPrefs.glassEffect) { i ->
                        AuroraBackgroundPrefs.glassEffect = i; tick++
                    }
                    PGroup("玻璃雾感", listOf("轻", "标准", "强"), AuroraBackgroundPrefs.frost) { i ->
                        AuroraBackgroundPrefs.frost = i; tick++
                        hint = "壁纸已加上玻璃磨砂层"
                    }
                    PGroup("文字颜色", listOf("自动", "亮字", "暗字", "高对比"), AuroraTextPrefs.mode) { i ->
                        AuroraTextPrefs.mode = i; tick++
                        hint = "文字颜色已调整"
                    }
                    PGroup("文字大小", listOf("小", "标准", "大"), AuroraTextPrefs.scale) { i ->
                        AuroraTextPrefs.scale = i; tick++
                    }
                    PGroup("文字强度", listOf("标准", "增强", "极强"), AuroraTextPrefs.strength) { i ->
                        AuroraTextPrefs.strength = i; tick++
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PChip(
                            if (AuroraBackgroundPrefs.perfMode) "性能模式：开" else "性能模式：关",
                            AuroraBackgroundPrefs.perfMode,
                        ) { AuroraBackgroundPrefs.perfMode = !AuroraBackgroundPrefs.perfMode; tick++ }
                        PChip(
                            if (AuroraBackgroundPrefs.motion) "背景动效：开" else "背景动效：关",
                            AuroraBackgroundPrefs.motion,
                        ) { AuroraBackgroundPrefs.motion = !AuroraBackgroundPrefs.motion; tick++ }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PChip(
                            if (AuroraBackgroundPrefs.translucentGlass) "通透玻璃：开" else "通透玻璃：关",
                            AuroraBackgroundPrefs.translucentGlass,
                        ) {
                            AuroraBackgroundPrefs.translucentGlass = !AuroraBackgroundPrefs.translucentGlass
                            tick++
                        }
                        PChip("一键预设", false) {
                            AuroraBackgroundPrefs.applyPreset(tick % 8)
                            tick++
                            hint = "已套用外观预设"
                        }
                    }
                }
            }
            if (hint.isNotBlank()) Text(text = hint, fontSize = AuroraTextPrefs.fs(10f), color = auroraAccentInk())
        }
    }
}

/** 紧凑横滑分组：不撑高首页，16 种背景也能一行滑完。 */
@Composable
private fun PGroup(title: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val fg = AuroraTextPrefs.fg()
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = title, fontSize = AuroraTextPrefs.fs(11f), fontWeight = FontWeight.Medium, color = AuroraTextPrefs.sub(0.78f))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(horizontal = 1.dp),
        ) {
            itemsIndexed(names) { i, name -> PChip(name, i == selected) { onSelect(i) } }
        }
    }
}

@Composable
private fun PChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = AuroraTextPrefs.fg()
    val accent = Color(0xFF8E9CFF)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (primary) Brush.horizontalGradient(
                    listOf(accent.copy(alpha = 0.32f), Color(0xFF58CDE4).copy(alpha = 0.20f))
                ) else Brush.horizontalGradient(
                    listOf(fg.copy(alpha = 0.09f), fg.copy(alpha = 0.06f))
                )
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text, fontSize = AuroraTextPrefs.fs(11f), fontWeight = FontWeight.Medium,
            color = if (primary) auroraAccentInk() else AuroraTextPrefs.sub(0.85f),
        )
    }
}
