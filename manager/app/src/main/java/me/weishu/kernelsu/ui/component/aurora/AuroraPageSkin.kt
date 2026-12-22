package me.weishu.kernelsu.ui.component.aurora

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.weishu.kernelsu.ksuApp
import me.weishu.kernelsu.ui.theme.isInDarkTheme

/** 自定义背景：写入与主设置同一份 SharedPreferences，供全 App 各页面读取。 */
object AuroraBackgroundPrefs {
    private const val PREFS = "settings"
    private const val KEY_STYLE = "aurora_bg_style"
    private const val KEY_IMAGE = "aurora_bg_image"
    private const val KEY_DIM = "aurora_bg_dim"

    const val STYLE_AURORA = 0
    const val STYLE_MINT = 1
    const val STYLE_OCEAN = 2
    const val STYLE_VIOLET = 3
    const val STYLE_IMAGE = 4

    private val prefs by lazy { ksuApp.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    private val styleState = mutableIntStateOf(prefs.getInt(KEY_STYLE, STYLE_AURORA))
    private val imageState = mutableStateOf(prefs.getString(KEY_IMAGE, "") ?: "")
    private val dimState = mutableIntStateOf(prefs.getInt(KEY_DIM, 18))

    /** Compose 可观察：设置页改动后所有页面背景立即重组。 */
    var style: Int
        get() = styleState.intValue
        set(value) {
            styleState.intValue = value
            prefs.edit().putInt(KEY_STYLE, value).apply()
        }

    var imageUri: String
        get() = imageState.value
        set(value) {
            imageState.value = value
            prefs.edit().putString(KEY_IMAGE, value).apply()
        }

    var dim: Int
        get() = dimState.intValue
        set(value) {
            dimState.intValue = value
            prefs.edit().putInt(KEY_DIM, value).apply()
        }
}

private data class AuroraPalette(
    val base: Color,
    val a: Color,
    val b: Color,
    val c: Color,
)

private fun palette(style: Int, dark: Boolean): AuroraPalette = when (style) {
    AuroraBackgroundPrefs.STYLE_MINT -> if (dark) AuroraPalette(
        Color(0xFF061A16), Color(0xFF0E8A68), Color(0xFF2F6B8A), Color(0xFF1F5C4A)
    ) else AuroraPalette(
        Color(0xFFEEFAF5), Color(0xFF8BE7C1), Color(0xFFB7E8F5), Color(0xFFFFE7C4)
    )
    AuroraBackgroundPrefs.STYLE_OCEAN -> if (dark) AuroraPalette(
        Color(0xFF04111E), Color(0xFF0A5C8A), Color(0xFF123A78), Color(0xFF3B2C6B)
    ) else AuroraPalette(
        Color(0xFFEDF5FD), Color(0xFF8FC9F5), Color(0xFFB9CBFF), Color(0xFF9FE6E2)
    )
    AuroraBackgroundPrefs.STYLE_VIOLET -> if (dark) AuroraPalette(
        Color(0xFF120A20), Color(0xFF6A3CA0), Color(0xFF3C3C8E), Color(0xFF9B4A78)
    ) else AuroraPalette(
        Color(0xFFF6F0FC), Color(0xFFD3B8FF), Color(0xFFB7C8FF), Color(0xFFFFD4E4)
    )
    else -> if (dark) AuroraPalette(
        Color(0xFF08131C), Color(0xFF0D6C78), Color(0xFF3D3C8E), Color(0xFF7B3E68)
    ) else AuroraPalette(
        Color(0xFFF3F8FC), Color(0xFF8BE7E1), Color(0xFFB7C8FF), Color(0xFFFFD4B8)
    )
}

private fun DrawScope.drawAurora(p: AuroraPalette, alpha: Float, dark: Boolean) {
    drawRect(p.base)
    val size = this.size
    val alphaA = if (dark) alpha * 0.9f else alpha
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.a.copy(alpha = alphaA), Color.Transparent),
            center = Offset(size.width * 0.92f, size.height * 0.04f),
            radius = size.width * 0.95f,
        ),
        center = Offset(size.width * 0.92f, size.height * 0.04f),
        radius = size.width * 0.95f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.b.copy(alpha = alphaA * 0.9f), Color.Transparent),
            center = Offset(size.width * 0.02f, size.height * 0.28f),
            radius = size.width * 0.82f,
        ),
        center = Offset(size.width * 0.02f, size.height * 0.28f),
        radius = size.width * 0.82f,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(p.c.copy(alpha = alphaA * 0.6f), Color.Transparent),
            center = Offset(size.width * 0.86f, size.height * 0.78f),
            radius = size.width * 0.72f,
        ),
        center = Offset(size.width * 0.86f, size.height * 0.78f),
        radius = size.width * 0.72f,
    )
}

/** 全 App 统一背景：预设极光色板 + 可选自定义图片 + 暗化遮罩。 */
@Composable
fun AuroraPageBackdrop(modifier: Modifier = Modifier) {
    val dark = isInDarkTheme()
    val style = AuroraBackgroundPrefs.style
    val uri = AuroraBackgroundPrefs.imageUri
    val dim = AuroraBackgroundPrefs.dim.coerceIn(0, 70) / 100f
    val p = palette(style, dark)
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = uri) {
        value = if (uri.isEmpty()) null else withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(android.net.Uri.parse(uri))?.use { stream ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawAurora(p, if (dark) 0.42f else 0.48f, dark)
        }
        val currentBitmap = bitmap
        if (style == AuroraBackgroundPrefs.STYLE_IMAGE && currentBitmap != null) {
            Image(
                bitmap = currentBitmap,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRect(Color(if (dark) 0xFF000000 else 0xFFFFFFFF).copy(alpha = dim))
            }
        }
    }
}
