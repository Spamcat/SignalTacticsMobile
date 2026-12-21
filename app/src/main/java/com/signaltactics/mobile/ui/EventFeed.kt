package com.signaltactics.mobile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.signaltactics.mobile.data.Event

/** Timestamped state transitions, newest first (as delivered by MainViewModel). */
@Composable
fun EventFeed(events: List<Event>, modifier: Modifier = Modifier) {
    if (events.isEmpty()) {
        Text("No state changes yet.", modifier = Modifier.padding(16.dp))
        return
    }
    LazyColumn(modifier) {
        items(events, key = { "${it.timestampMs}-${it.address}-${it.newState}" }) { event ->
            androidx.compose.foundation.layout.Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(
                    text = formatTime(event.timestampMs),
                    fontFamily = FontFamily.Monospace,
                )
                Text(text = event.deviceName?.takeIf { it.isNotBlank() } ?: event.address)
                Text(
                    text = "${event.oldState ?: "—"}  →  ${event.newState ?: "—"}",
                )
            }
            HorizontalDivider()
        }
    }
}
