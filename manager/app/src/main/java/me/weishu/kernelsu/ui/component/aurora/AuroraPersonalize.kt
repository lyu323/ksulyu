package me.weishu.kernelsu.ui.component.aurora

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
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
 * 应用图标切换：用 activity-alias 让用户在桌面长按之外也能自定义图标。
 * 全部走 PackageManager 标准 API，不需要 root、不需要 Shizuku、不需要重启设备。
 */
object AuroraIconPrefs {
    private const val KEY = "aurora_icon_index"
    private const val PREFS = "settings"

    /** 与 AndroidManifest.xml 中 activity-alias 的 name 一致。 */
    val ALIASES = listOf(
        "me.weishu.kernelsu.ui.AliasAurora" to "极光晶核",
        "me.weishu.kernelsu.ui.AliasAbyss" to "深渊裂隙",
        "me.weishu.kernelsu.ui.AliasMint" to "薄荷薄雾",
        "me.weishu.kernelsu.ui.AliasSilver" to "银翼",
    )

    private val prefs by lazy {
        me.weishu.kernelsu.ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    fun current(): Int = try {
        prefs.getInt(KEY, 0).coerceIn(0, ALIASES.lastIndex)
    } catch (_: Throwable) { 0 }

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

/**
 * 免 root 个性化中心：界面风格、背景、强调色、玻璃材质、启动动画、应用图标、
 * 流畅度开关全部集中在首页一处，改动写入与主设置同一份 SharedPreferences，即时生效。
 */
@Composable
fun AuroraPersonalizeCard() {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    val fg = Color(0xFFEAF2FA)
    val violet = Color(0xFF8E9CFF)
    val mint = Color(0xFF43D9A3)

    // SAF 选图：拿到可持久读取的 URI，写入偏好后背景层自动换成自定义壁纸
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Throwable) { }
            AuroraBackgroundPrefs.imageUri = uri.toString()
            AuroraBackgroundPrefs.style = AuroraBackgroundPrefs.STYLE_IMAGE
            tick++
            Toast.makeText(context, "自定义背景已应用", Toast.LENGTH_SHORT).show()
        }
    }

    AuroraGlassCard(cornerRadius = 24.dp, contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Brush.linearGradient(listOf(violet, Color(0xFFFF8FB1))))
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "外观与个性化",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = fg,
                )
                Spacer(Modifier.weight(1f))
                Text(text = "无需 root", fontSize = 11.sp, color = mint)
            }
            Text(
                text = "风格 / 背景 / 启动动画 / 图标 / 流畅度，一处全调，改动立即生效",
                fontSize = 11.sp, color = fg.copy(alpha = 0.62f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PChip(if (expanded) "收起面板" else "展开全部", true) { expanded = !expanded }
                PChip("试播动画", false) { AuroraSplashController.showOnce(AuroraBackgroundPrefs.splashStyle) }
                PChip("选背景图", false) {
                    try { pickImage.launch(arrayOf("image/*")) } catch (_: Throwable) {
                        Toast.makeText(context, "无法打开图片选择器", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            if (expanded) {
                val now = tick
                PGroup("界面风格", styleNames, AuroraUiStyle.style) { i ->
                    AuroraUiStyle.style = i
                    tick++
                    Toast.makeText(context, "界面风格已切换，若未立即变化请重进页面", Toast.LENGTH_SHORT).show()
                }
                PGroup("背景方案", bgNames, AuroraBackgroundPrefs.style) { i ->
                    AuroraBackgroundPrefs.style = i
                    tick++
                }
                PGroup("启动动画 · 点击即试播", splashNames, AuroraBackgroundPrefs.splashStyle) { i ->
                    AuroraBackgroundPrefs.splashStyle = i
                    AuroraSplashController.showOnce(i)
                    tick++
                }
                PGroup("应用图标", AuroraIconPrefs.ALIASES.map { it.second }, AuroraIconPrefs.current()) { i ->
                    val ok = AuroraIconPrefs.apply(context, i)
                    tick++
                    Toast.makeText(
                        context,
                        if (ok) "图标已切换，桌面可能需要几秒刷新" else "图标切换失败",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                PGroup("强调色", accentNames, AuroraBackgroundPrefs.accent) { i ->
                    AuroraBackgroundPrefs.accent = i; tick++
                }
                PGroup("玻璃质感", glassNames, AuroraBackgroundPrefs.glass) { i ->
                    AuroraBackgroundPrefs.glass = i; tick++
                }
                PGroup("玻璃材质", materialNames, AuroraBackgroundPrefs.glassEffect) { i ->
                    AuroraBackgroundPrefs.glassEffect = i; tick++
                }
                PGroup("背景可见度", backdropNames, AuroraBackgroundPrefs.backdrop) { i ->
                    AuroraBackgroundPrefs.backdrop = i; tick++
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
                        AuroraBackgroundPrefs.applyPreset((now % 8))
                        tick++
                        Toast.makeText(context, "已套用外观预设", Toast.LENGTH_SHORT).show()
                    }
                }
                Text(
                    text = "说明：背景图仅在本地读取，不上传；图标切换用系统标准 activity-alias，" +
                        "个别桌面不会立刻刷新图标，重进桌面即可。性能模式会关闭背景漂移与模糊换取稳定帧率。",
                    fontSize = 10.sp, color = fg.copy(alpha = 0.55f),
                )
            }
        }
    }
}

/** 紧凑横滑分组：不撑高首页，16 种背景也能一行滑完。 */
@Composable
private fun PGroup(title: String, names: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val fg = Color(0xFFEAF2FA)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(text = title, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = fg.copy(alpha = 0.78f))
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            contentPadding = PaddingValues(horizontal = 1.dp),
        ) {
            itemsIndexed(names) { i, name ->
                PChip(name, i == selected) { onSelect(i) }
            }
        }
    }
}

@Composable
private fun PChip(text: String, primary: Boolean, onClick: () -> Unit) {
    val fg = Color(0xFFEAF2FA)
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
            text = text, fontSize = 11.sp, fontWeight = FontWeight.Medium,
            color = if (primary) Color(0xFFB9C4FF) else fg.copy(alpha = 0.85f),
        )
    }
}
