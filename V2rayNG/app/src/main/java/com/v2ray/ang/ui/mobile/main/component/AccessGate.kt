package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.v2ray.ang.handler.AccessManager
import com.v2ray.ang.handler.MmkvManager
import com.v2ray.ang.handler.RemoteConfigManager
import com.v2ray.ang.util.Utils
import kotlinx.coroutines.launch

/** The screen that asks for the access code when the server wants one (see [AccessManager]); drawn over everything. */
@Composable
fun AccessGate(onUnlocked: () -> Unit) {
    val state by AccessManager.state.collectAsState()
    val accepted by AccessManager.accepted.collectAsState()
    // A code accepted anywhere (the gate, or the link from the bot) brings in the new subscriptions
    LaunchedEffect(accepted) { if (accepted > 0) onUnlocked() }
    if (state.ok) return

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val supportUrl = remember { MmkvManager.decodeSettingsString(RemoteConfigManager.PREF_SUPPORT_URL).orEmpty() }
    val supportText = remember {
        MmkvManager.decodeSettingsString(RemoteConfigManager.PREF_SUPPORT_TEXT).orEmpty().ifBlank { "پشتیبانی" }
    }

    // Takes every touch: nothing under it can be reached.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .clickable(enabled = false, onClick = {})
            .statusBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                "کد دسترسی",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                error ?: AccessManager.reasonText(state.reason),
                style = MaterialTheme.typography.bodyMedium,
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            OutlinedTextField(
                value = code,
                onValueChange = { code = it.filter { c -> !c.isWhitespace() }; error = null },
                singleLine = true,
                enabled = !busy,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(
                enabled = !busy,
                onClick = { code = Utils.getClipboard(context).filter { c -> !c.isWhitespace() }.take(128); error = null },
            ) { Text("چسباندن از کلیپ‌بورد") }
            Button(
                enabled = code.isNotBlank() && !busy,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    busy = true
                    scope.launch {
                        val result = AccessManager.submit(code)
                        busy = false
                        if (result != null) error = result
                    }
                },
            ) { Text(if (busy) "در حال بررسی…" else "تأیید") }
            if (supportUrl.isNotBlank()) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { Utils.openUri(context, supportUrl) },
                ) { Text(supportText) }
            }
        }
    }
}
