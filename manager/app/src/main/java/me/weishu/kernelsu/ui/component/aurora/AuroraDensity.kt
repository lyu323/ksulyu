package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Text

/**
 * v69 文字密度：默认精简，长段说明只留首句 + 「展开」，点一下看全文。
 * 只收说明文字，不收任何功能按钮 / 入口 / 数值，避免把功能藏起来。
 */
object AuroraDensity {
    val concise = mutableStateOf(true)
    const val THRESHOLD = 52

    /** 纯判定，供非 Composable 的报告/摘要复用。 */
    fun summary(text: String): String {
        if (!concise.value || text.length <= THRESHOLD) return text
        val cut = text.indexOfAny(charArrayOf('\n', '。', '；', ';'))
        val head = if (cut in 6..THRESHOLD) text.substring(0, cut + 1).trim() else text.take(THRESHOLD).trim()
        return head + "…"
    }
}

@Composable
fun AuroraNoteText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    fontSize: Float = 11f,
) {
    var expanded by remember(text) { mutableStateOf(false) }
    val concise = AuroraDensity.concise.value
    val long = text.length > AuroraDensity.THRESHOLD
    val shown = when {
        !concise || !long || expanded -> text
        else -> AuroraDensity.summary(text)
    }
    val dark = isInDarkTheme()
    val ink = color ?: AuroraWallpaperAdapt.subInk(dark, Color(0xFF5D7482))
    Text(
        text = if (concise && long) "$shown ${if (expanded) "收起" else "展开"}" else shown,
        fontSize = fontSize.sp,
        color = ink,
        modifier = modifier.then(
            if (concise && long) Modifier
                .clickable { expanded = !expanded }
                .padding(vertical = 1.dp)
            else Modifier
        ),
    )
}
