package com.v2ray.ang.ui.mobile.main.component

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.v2ray.ang.R
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

/**
 * Revo: the card above the configs of a subscription: its name, how much of its traffic is used and left, when it ends,
 * and three buttons: details, copy the link, update now. [refreshKey] changes when the group's configs were reloaded,
 * which is when the usage may have changed.
 */
@Composable
internal fun SubscriptionInfoCard(
    groupId: String,
    refreshKey: Any?,
    onRefresh: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current

    var sub by remember(groupId) { mutableStateOf(MmkvManager.decodeSubscription(groupId)) }
    var refreshing by remember(groupId) { mutableStateOf(false) }
    var showInfo by remember(groupId) { mutableStateOf(false) }

    LaunchedEffect(groupId, refreshKey) { sub = MmkvManager.decodeSubscription(groupId) }
    LaunchedEffect(refreshing) {
        if (!refreshing) return@LaunchedEffect
        val before = sub?.lastUpdated
        for (i in 0 until 60) {
            delay(1000)
            val now = MmkvManager.decodeSubscription(groupId)
            if (now?.lastUpdated != before) {
                sub = now
                break
            }
        }
        refreshing = false
    }

    val item = sub
    if (groupId.isEmpty() || item == null || item.url.isEmpty()) return
    val usage = item.usageInfo
    val name = item.remarks.ifBlank { usage?.title.orEmpty() }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = colors.surfaceContainer,
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = name,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = { showInfo = true }, modifier = Modifier.size(40.dp)) {
                    Icon(painterResource(R.drawable.ic_info_24dp), "جزئیات اشتراک", Modifier.size(20.dp), colors.onSurfaceVariant)
                }
                if (!item.locked) {
                    IconButton(
                        onClick = {
                            Utils.setClipboard(context, item.url)
                            Toast.makeText(context, "لینک اشتراک کپی شد", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_copy), "کپی لینک اشتراک", Modifier.size(20.dp), colors.onSurfaceVariant)
                    }
                }
                IconButton(
                    onClick = {
                        if (!refreshing) {
                            refreshing = true
                            onRefresh(groupId)
                        }
                    },
                    modifier = Modifier.size(40.dp)
                ) {
                    if (refreshing) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(painterResource(R.drawable.ic_refresh_24dp), "بروزرسانی اشتراک", Modifier.size(20.dp), colors.onSurfaceVariant)
                    }
                }
            }

            if (usage != null && (usage.total > 0 || usage.expire > 0)) {
                Column(
                    modifier = Modifier.padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (usage.total > 0) {
                        val used = usage.used
                        val fraction = (used.toFloat() / usage.total).coerceIn(0f, 1f)
                        val barColor = if (fraction >= 0.9f) colors.error else colors.primary
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "${ltr(bytes(used))} از ${ltr(bytes(usage.total))} مصرف شده",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurface
                            )
                            Text(
                                text = "${ltr(bytes((usage.total - used).coerceAtLeast(0L)))} باقی‌مانده",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = barColor
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(6.dp)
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
                    }
                    if (usage.expire > 0) {
                        val daysLeft = (usage.expire * 1000L - System.currentTimeMillis()) / 86_400_000L
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "پایان: ${ltr(jalaliDate(usage.expire * 1000L))}",
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant
                            )
                            Text(
                                text = if (daysLeft < 0) "منقضی شده" else "$daysLeft روز مانده",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (daysLeft < 3) colors.error else colors.onSurface
                            )
                        }
                    }
                }
            }
        }
    }

    if (showInfo) {
        val openLink = { url: String ->
            try {
                uriHandler.openUri(url)
            } catch (e: Exception) {
                Toast.makeText(context, "باز نشد", Toast.LENGTH_SHORT).show()
            }
        }
        AlertDialog(
            onDismissRequest = { showInfo = false },
            confirmButton = { TextButton(onClick = { showInfo = false }) { Text("بستن") } },
            title = { Text(name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (item.lastUpdated > 0) {
                        Text("آخرین بروزرسانی: ${ltr(jalaliDate(item.lastUpdated, withTime = true))}")
                    } else {
                        Text("آخرین بروزرسانی: هنوز نشده")
                    }
                    if (usage != null) {
                        if (usage.total > 0) {
                            Text("آپلود: ${ltr(bytes(usage.upload))}   دانلود: ${ltr(bytes(usage.download))}")
                            Text("کل حجم: ${ltr(bytes(usage.total))}")
                        } else {
                            Text("حجم: نامحدود یا نامشخص")
                        }
                        if (usage.expire > 0) Text("پایان اشتراک: ${ltr(jalaliDate(usage.expire * 1000L))}")
                        usage.supportUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            TextButton(onClick = { openLink(url) }) { Text("پشتیبانی") }
                        }
                        usage.webPageUrl?.takeIf { it.isNotBlank() }?.let { url ->
                            TextButton(onClick = { openLink(url) }) { Text("صفحه‌ی اشتراک") }
                        }
                    }
                }
            }
        )
    }
}

/** [text] kept left-to-right inside right-to-left text, so "46.3 GB" is not flipped to "GB 46.3". */
private fun ltr(text: String): String = "\u2066$text\u2069"

private fun bytes(value: Long): String {
    val units = arrayOf("B", "KB", "MB", "GB", "TB", "PB")
    var size = value.toDouble().coerceAtLeast(0.0)
    var i = 0
    while (size >= 1024 && i < units.size - 1) {
        size /= 1024
        i++
    }
    return if (i == 0) "${size.toLong()} B" else String.format(Locale.US, "%.1f %s", size, units[i])
}

/** The Persian (Jalali) date of [millis] as 1407/03/24, with the time as 1407/03/24 18:05 when [withTime]. */
private fun jalaliDate(millis: Long, withTime: Boolean = false): String {
    val cal = Calendar.getInstance().apply { timeInMillis = millis }
    val gy = cal.get(Calendar.YEAR)
    val gm = cal.get(Calendar.MONTH) + 1
    val gd = cal.get(Calendar.DAY_OF_MONTH)
    val gdm = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)
    val gy2 = if (gm > 2) gy + 1 else gy
    var days = 355666 + 365 * gy + (gy2 + 3) / 4 - (gy2 + 99) / 100 + (gy2 + 399) / 400 + gd + gdm[gm - 1]
    var jy = -1595 + 33 * (days / 12053)
    days %= 12053
    jy += 4 * (days / 1461)
    days %= 1461
    if (days > 365) {
        jy += (days - 1) / 365
        days = (days - 1) % 365
    }
    val jm: Int
    val jd: Int
    if (days < 186) {
        jm = 1 + days / 31
        jd = 1 + days % 31
    } else {
        jm = 7 + (days - 186) / 30
        jd = 1 + (days - 186) % 30
    }
    val date = String.format(Locale.US, "%04d/%02d/%02d", jy, jm, jd)
    return if (withTime) {
        date + String.format(Locale.US, " %02d:%02d", cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE))
    } else date
}
