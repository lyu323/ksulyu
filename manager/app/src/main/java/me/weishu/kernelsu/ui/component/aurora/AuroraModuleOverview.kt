package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.R
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/** 模块页顶部实时统计卡：总数 / 已启用 / 可更新 / 待删除。 */
@Composable
fun AuroraModuleOverviewCard(total: Int, enabled: Int, updatable: Int, removed: Int) {
    val accent = AuroraBackgroundPrefs.accentColor()
    AuroraGlassCard(contentPadding = 10.dp) {
        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Text(
                text = stringResource(R.string.aurora_module_overview_title),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.aurora_module_overview_subtitle),
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewChip(stringResource(R.string.aurora_module_total), total, accent, Modifier.weight(1f))
                OverviewChip(stringResource(R.string.aurora_module_enabled), enabled, Color(0xFF43D9A3), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OverviewChip(stringResource(R.string.aurora_module_updatable), updatable, Color(0xFFFFB454), Modifier.weight(1f))
                OverviewChip(stringResource(R.string.aurora_module_removed), removed, Color(0xFFFF8FB1), Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun OverviewChip(label: String, value: Int, tint: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Brush.linearGradient(listOf(tint.copy(alpha = 0.16f), tint.copy(alpha = 0.05f))))
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(text = label, fontSize = 11.sp, color = colorScheme.onSurfaceVariantSummary)
            Text(text = value.toString(), fontSize = 18.sp, fontWeight = FontWeight.Bold, color = tint)
        }
    }
}
