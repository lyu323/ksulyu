package me.weishu.kernelsu.ui.component.aurora

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.weishu.kernelsu.ui.theme.isInDarkTheme
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme.colorScheme

/**
 * Aurora Glass: lightweight liquid-glass surfaces for the Manager.
 * Real backdrop blur is provided by miuix; this adds translucency, refracted rims and highlights.
 */
@Composable
fun AuroraBackdrop(modifier: Modifier = Modifier) {
    val dark = isInDarkTheme()
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(if (dark) Color(0xFF08131C) else Color(0xFFF3F8FC))
        val size = this.size
        val auroraA = if (dark) Color(0xFF0D6C78).copy(alpha = 0.42f) else Color(0xFF8BE7E1).copy(alpha = 0.48f)
        val auroraB = if (dark) Color(0xFF3D3C8E).copy(alpha = 0.34f) else Color(0xFFB7C8FF).copy(alpha = 0.42f)
        val auroraC = if (dark) Color(0xFF7B3E68).copy(alpha = 0.20f) else Color(0xFFFFD4B8).copy(alpha = 0.36f)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auroraA, Color.Transparent),
                center = Offset(size.width * 0.92f, size.height * 0.04f),
                radius = size.width * 0.95f,
            ),
            center = Offset(size.width * 0.92f, size.height * 0.04f),
            radius = size.width * 0.95f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auroraB, Color.Transparent),
                center = Offset(size.width * 0.02f, size.height * 0.28f),
                radius = size.width * 0.82f,
            ),
            center = Offset(size.width * 0.02f, size.height * 0.28f),
            radius = size.width * 0.82f,
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(auroraC, Color.Transparent),
                center = Offset(size.width * 0.86f, size.height * 0.78f),
                radius = size.width * 0.72f,
            ),
            center = Offset(size.width * 0.86f, size.height * 0.78f),
            radius = size.width * 0.72f,
        )
    }
}

@Composable
fun AuroraGlassCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    cornerRadius: Dp = 26.dp,
    contentPadding: Dp = 18.dp,
    content: @Composable () -> Unit,
) {
    val dark = isInDarkTheme()
    val shape = RoundedCornerShape(cornerRadius)
    val container = if (dark) {
        listOf(Color.White.copy(alpha = 0.115f), Color.White.copy(alpha = 0.045f))
    } else {
        listOf(Color.White.copy(alpha = 0.76f), Color.White.copy(alpha = 0.43f))
    }
    val rim = Brush.linearGradient(
        colors = if (dark) {
            listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.06f), Color(0xFF77E4EC).copy(alpha = 0.16f))
        } else {
            listOf(Color.White.copy(alpha = 0.98f), Color.White.copy(alpha = 0.34f), Color(0xFF5CC8D2).copy(alpha = 0.30f))
        }
    )
    var base = modifier
        .fillMaxWidth()
        .clip(shape)
        .background(Brush.linearGradient(container))
        .border(width = 1.dp, brush = rim, shape = shape)
    if (onClick != null) {
        base = base.clickable(role = Role.Button, onClick = onClick)
    }
    Box(modifier = base) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .size(width = 92.dp, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color.White.copy(alpha = if (dark) 0.50f else 0.95f), Color.Transparent)
                    )
                )
                .align(Alignment.TopCenter)
        )
        Box(modifier = Modifier.padding(contentPadding)) {
            content()
        }
    }
}

@Composable
fun AuroraBadge(
    text: String,
    modifier: Modifier = Modifier,
    accent: Color = Color(0xFF54D6B6),
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (isInDarkTheme()) 0.16f else 0.13f))
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .background(accent, RoundedCornerShape(50))
        )
        Text(
            text = text,
            color = accent,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun AuroraIconTile(
    icon: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = colorScheme.primary,
    size: Dp = 40.dp,
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(13.dp))
            .background(
                Brush.linearGradient(
                    listOf(tint.copy(alpha = 0.20f), tint.copy(alpha = 0.07f))
                )
            )
            .border(1.dp, tint.copy(alpha = 0.16f), RoundedCornerShape(13.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(size * 0.52f),
            tint = tint,
        )
    }
}

@Composable
fun AuroraSectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
) {
    Column(modifier = modifier.padding(start = 6.dp, top = 4.dp, bottom = 2.dp)) {
        Text(
            text = title,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onBackground,
        )
        if (subtitle != null) {
            Text(
                text = subtitle,
                fontSize = 12.sp,
                color = colorScheme.onSurfaceVariantSummary,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}
