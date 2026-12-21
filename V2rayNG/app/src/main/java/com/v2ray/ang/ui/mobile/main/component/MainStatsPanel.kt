package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.extension.toSpeedString
import com.v2ray.ang.handler.SpeedHub
import com.v2ray.ang.ui.mobile.compose.colorPing
import com.v2ray.ang.ui.mobile.compose.colorPingRed

private val UPLOAD_ACCENT = Color(0xFF3FA9F5)

/**
 * PattNG: the live panel above the server list while the core runs: the download and the upload speed with a
 * small graph of the last readings, the delay of the current server and the IP the internet sees.
 *
 * The speed comes from [SpeedHub] and is only there while "Enable speed display" is on in the settings;
 * the delay and the IP come from the connection test, which a tap on their cards runs again.
 */
@Composable
fun MainStatsPanel(
    samples: List<SpeedHub.Sample>,
    testResult: ConnectionTestResult?,
    isTesting: Boolean,
    onTestClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val last = samples.lastOrNull()
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpeedCard(
                modifier = Modifier.weight(1f),
                title = "سرعت دانلود",
                value = last?.down,
                history = samples.map { it.down },
                accent = MaterialTheme.colorScheme.primary
            )
            SpeedCard(
                modifier = Modifier.weight(1f),
                title = "سرعت آپلود",
                value = last?.up,
                history = samples.map { it.up },
                accent = UPLOAD_ACCENT
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            PingCard(
                modifier = Modifier.weight(1f),
                result = testResult,
                isTesting = isTesting,
                onClick = onTestClick
            )
            IpCard(
                modifier = Modifier.weight(1f),
                result = testResult,
                onClick = onTestClick
            )
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        val tap = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(tap)
                .padding(14.dp),
            content = content
        )
    }
}

@Composable
private fun SpeedCard(
    modifier: Modifier,
    title: String,
    value: Long?,
    history: List<Long>,
    accent: Color
) {
    val colors = MaterialTheme.colorScheme
    StatCard(modifier.height(112.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value?.toSpeedString()?.let { "\u2066$it\u2069" } ?: "—",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        Sparkline(
            values = history,
            color = accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
        )
    }
}

@Composable
private fun PingCard(
    modifier: Modifier,
    result: ConnectionTestResult?,
    isTesting: Boolean,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val delay = result?.delayMillis
    val ok = delay != null && delay >= 0L
    val dotColor = when {
        isTesting -> colors.onSurfaceVariant
        delay == null -> colors.outline
        ok -> colorPing
        else -> colorPingRed
    }
    val text = when {
        isTesting -> "…"
        delay == null -> "—"
        ok -> "\u2066$delay ms\u2069"
        else -> "ناموفق"
    }
    StatCard(modifier.height(92.dp), onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "پینگ",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Box(
                Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = if (!isTesting && delay != null && !ok) colorPingRed else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IpCard(
    modifier: Modifier,
    result: ConnectionTestResult?,
    onClick: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val country = result?.country?.takeIf { it.isNotBlank() }
    val place = if (country == null) "" else "${flagEmoji(country)} $country".trim()
    StatCard(modifier.height(92.dp), onClick) {
        Text(
            text = "آی‌پی",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = result?.ipAddress?.takeIf { it.isNotBlank() }?.let { "\u2066$it\u2069" } ?: "—",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (place.isNotEmpty()) {
            Text(
                text = place,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The flag of the two-letter country code [code], or nothing when [code] is not one. */
private fun flagEmoji(code: String): String {
    val c = code.trim().uppercase()
    if (c.length != 2 || !c.all { it in 'A'..'Z' }) return ""
    val first = 0x1F1E6 + (c[0] - 'A')
    val second = 0x1F1E6 + (c[1] - 'A')
    return String(Character.toChars(first)) + String(Character.toChars(second))
}

/** A line graph of [values] with a fading fill under it; fewer than two readings draw a flat faint line. */
@Composable
private fun Sparkline(values: List<Long>, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (values.size < 2) {
            drawLine(
                color = color.copy(alpha = 0.3f),
                start = Offset(0f, h - 1f),
                end = Offset(w, h - 1f),
                strokeWidth = 2.dp.toPx()
            )
            return@Canvas
        }
        val peak = (values.maxOrNull() ?: 0L).coerceAtLeast(1L).toFloat()
        val stepX = w / (values.size - 1)
        val line = Path()
        val fill = Path()
        values.forEachIndexed { index, value ->
            val x = index * stepX
            // Kept a little inside the box so the stroke is never cut off at the top or the bottom.
            val y = h - 2f - (value.toFloat() / peak) * (h - 4f)
            if (index == 0) {
                line.moveTo(x, y)
                fill.moveTo(x, h)
                fill.lineTo(x, y)
            } else {
                line.lineTo(x, y)
                fill.lineTo(x, y)
            }
        }
        fill.lineTo(w, h)
        fill.close()
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                colors = listOf(color.copy(alpha = 0.35f), Color.Transparent),
                startY = 0f,
                endY = h
            )
        )
        drawPath(
            path = line,
            color = color,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}
