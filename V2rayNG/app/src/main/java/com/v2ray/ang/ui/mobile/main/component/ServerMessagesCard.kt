package com.v2ray.ang.ui.mobile.main.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.v2ray.ang.handler.ServerMessages
import com.v2ray.ang.util.Utils

/** The server's messages, a card each at the top of the main page. */
@Composable
fun ServerMessagesCard(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val all by ServerMessages.all.collectAsState()
    val dismissed by ServerMessages.dismissed.collectAsState()
    val visible = ServerMessages.visible(all, dismissed, System.currentTimeMillis())
    if (visible.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        visible.forEach { m ->
            val container = if (m.warning) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer
            val content = if (m.warning) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer
            Surface(color = container, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(m.text, style = MaterialTheme.typography.bodyMedium, color = content)
                        if (m.link.isNotBlank()) {
                            Text(
                                m.linkText,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable { Utils.openUri(context, m.link) }
                            )
                        }
                    }
                    if (m.dismissible) {
                        Text(
                            "✕",
                            style = MaterialTheme.typography.titleMedium,
                            color = content,
                            modifier = Modifier
                                .clickable { ServerMessages.dismiss(m.id) }
                                .padding(6.dp)
                        )
                    }
                }
            }
        }
    }
}
