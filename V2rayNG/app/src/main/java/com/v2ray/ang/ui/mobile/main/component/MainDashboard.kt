package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.v2ray.ang.AppConfig
import com.v2ray.ang.dto.ConnectionTestResult
import com.v2ray.ang.dto.entities.SubscriptionUsageInfo
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.SpeedHub
import com.v2ray.ang.ui.mobile.compose.colorFabActive

/**
 * PattNG: the page that opens on connecting when the dashboard is on, see MainModeManager: the server that is
 * connected, the live cards of [MainStatsPanel], and the button back to the server list.
 *
 * [bottomPadding] keeps the last card clear of the connection bar that floats over the page's bottom.
 */
@Composable
fun MainDashboard(
    serverName: String,
    serverType: String,
    statusText: String,
    isRunning: Boolean,
    samples: List<SpeedHub.Sample>,
    testResult: ConnectionTestResult?,
    isTesting: Boolean,
    onTestClick: () -> Unit,
    onShowList: () -> Unit,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    usage: SubscriptionUsageInfo? = null
) {
    val colors = MaterialTheme.colorScheme
    val speedOn = MmkvManager.decodeSettingsBool(AppConfig.PREF_SPEED_ENABLED, true)
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = 8.dp, bottom = bottomPadding + 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RoundedCornerShape(24.dp),
            color = colors.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.5.dp, colors.primary)
        ) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                Text(
                    text = if (isRunning) "متصل به" else "کانفیگ انتخاب‌شده",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.onSurfaceVariant
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = serverName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (serverType.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = serverType,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.primary.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 3.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (statusText.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = statusText,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onTestClick),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = if (isRunning) colorFabActive else colors.onSurfaceVariant
                    )
                }
            }
        }

        MainStatsPanel(
            samples = samples,
            testResult = testResult,
            isTesting = isTesting,
            onTestClick = onTestClick
        )

        if (usage != null && (usage.total > 0 || usage.expire > 0)) UsageCard(usage)

        if (!speedOn) {
            Text(
                text = "برای دیدن سرعت، «فعال کردن نمایش سرعت» را در تنظیمات روشن کنید و یک بار قطع و وصل شوید.",
                modifier = Modifier.padding(horizontal = 20.dp),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

/** The small button above the server list that goes back to the dashboard while the core runs. */
@Composable
fun DashboardEntryChip(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = colors.primaryContainer,
            border = BorderStroke(1.dp, colors.primary)
        ) {
            Text(
                text = "نمایش داشبورد",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onPrimaryContainer
            )
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble().coerceAtLeast(0.0)
    var i = 0
    while (value >= 1024 && i < units.size - 1) {
        value /= 1024
        i++
    }
    val text = if (i == 0) "${value.toLong()} B" else String.format(java.util.Locale.US, "%.2f %s", value, units[i])
    // Isolated left-to-right so "46.16 GB" is not flipped to "GB 46.16" inside right-to-left text.
    return "\u2066$text\u2069"
}

@Composable
private fun UsageColumn(label: String, value: String, modifier: Modifier, valueColor: androidx.compose.ui.graphics.Color) {
    val colors = MaterialTheme.colorScheme
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** Traffic used, left and total, and the time left of the selected config's subscription. */
@Composable
private fun UsageCard(usage: SubscriptionUsageInfo) {
    val colors = MaterialTheme.colorScheme
    val used = usage.upload + usage.download
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(20.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("اشتراک", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            if (usage.total > 0) {
                val fraction = (used.toFloat() / usage.total).coerceIn(0f, 1f)
                val left = (usage.total - used).coerceAtLeast(0L)
                val barColor = if (fraction >= 0.9f) colors.error else colors.primary
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UsageColumn("مصرف‌شده", formatBytes(used), Modifier.weight(1f), colors.onSurface)
                    UsageColumn("باقی‌مانده", formatBytes(left), Modifier.weight(1f), barColor)
                    UsageColumn("کل حجم", formatBytes(usage.total), Modifier.weight(1f), colors.onSurface)
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceVariant)
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(fraction)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Text(
                    text = "${(fraction * 100).toInt()}٪ مصرف شده",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant
                )
            }
            if (usage.expire > 0) {
                val daysLeft = (usage.expire * 1000L - System.currentTimeMillis()) / 86_400_000L
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "زمان باقی‌مانده",
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant
                    )
                    Text(
                        text = if (daysLeft < 0) "منقضی شده" else "$daysLeft روز",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (daysLeft < 3) colors.error else colors.onSurface
                    )
                }
            }
        }
    }
}
