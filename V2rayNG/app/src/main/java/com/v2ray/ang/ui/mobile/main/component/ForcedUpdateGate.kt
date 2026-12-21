package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.handler.ForcedUpdateManager
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.delay

/**
 * The forced update (`lock` true: the lock, drawn over the whole screen; false: the banner, drawn under the top bar): asks the server each time the screen opens; a notice with time left is a banner on top, once
 * the deadline has passed a full-screen lock with only the download button.
 */
@Composable
fun ForcedUpdateGate(lock: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val notice by ForcedUpdateManager.notice.collectAsState()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    if (lock) LaunchedEffect(Unit) { ForcedUpdateManager.check() }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    if (!notice.active) return
    val download = { if (notice.downloadUrl.isNotBlank()) Utils.openUri(context, notice.downloadUrl) }

    val locked = notice.locked(now)
    if (lock && locked) {
        // Takes every touch: nothing under it can be reached.
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .clickable(enabled = false, onClick = {}),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    "بروزرسانی ضروری است",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Text(
                    notice.message.ifBlank { "این نسخه دیگر پشتیبانی نمی‌شود. برای ادامه، نسخه‌ی ${notice.version} را نصب کنید." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(onClick = download, modifier = Modifier.fillMaxWidth()) { Text("دانلود نسخه‌ی جدید") }
            }
        }
    } else if (!lock && !locked) {
        val left = notice.deadlineMs - now
        val days = left / 86_400_000L
        val hours = (left % 86_400_000L) / 3_600_000L
        val timeText = if (days > 0) "$days روز و $hours ساعت" else "$hours ساعت"
        Box(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().clickable(onClick = download),
            ) {
                Text(
                    "بروزرسانی اجباری: $timeText دیگر مهلت دارید. برای دانلود نسخه‌ی ${notice.version} لمس کنید.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
