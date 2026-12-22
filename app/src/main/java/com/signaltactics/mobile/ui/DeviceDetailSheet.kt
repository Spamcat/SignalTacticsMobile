package com.signaltactics.mobile.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.scan.ScanHolder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceDetailSheet(
    device: DeviceUi,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        Column(Modifier.padding(16.dp).navigationBarsPadding()) {
            Text(
                text = device.name?.takeIf { it.isNotBlank() } ?: device.type ?: "Unknown device",
                fontWeight = FontWeight.SemiBold,
            )
            DetailLine("Address", device.address, mono = true)
            DetailLine("Type", device.type ?: "—")
            DetailLine("Vendor", device.vendor ?: "—")
            val distance = device.smoothedDistanceM()
            DetailLine(
                "RSSI (smoothed)",
                device.smoothedRssi?.let { "%.1f dBm".format(it) } ?: "—",
            )
            DetailLine(
                "Distance (smoothed)",
                distance?.let { "%.1f m".format(it) } ?: "—",
            )
            DetailLine(
                "Distance (last packet)",
                device.distanceM?.let { "%.1f m".format(it) } ?: "—",
            )
            DetailLine("Last seen", formatTime(device.lastSeenMs))
            DetailLine("Seen", "${device.seenCount} packet(s)")
            Row(
                Modifier.padding(top = 12.dp),
                androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { ScanHolder.calibrate(device.address) },
                    modifier = Modifier.weight(1f),
                ) { Text("Calibrate at 1 m (hold device 1 m away)") }
                OutlinedButton(
                    onClick = { ScanHolder.resetCalibration(device.address) },
                    enabled = device.calibratedRefRssi != null,
                    modifier = Modifier.widthIn(max = 88.dp),
                ) { Text("Reset", style = MaterialTheme.typography.bodySmall) }
            }
            // Sticky state: DeviceStore keeps the last state until a packet
            // carries new state bytes, so this is not necessarily from the
            // latest packet.
            DetailLine(
                "State (sticky)",
                device.state ?: "— (no state decoded yet)",
                color = stateColorFor(device.state, device.stateKind),
            )
            if (device.manufacturerHex.isNotEmpty()) {
                Text("Manufacturer data", fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 12.dp))
                device.manufacturerHex.entries.sortedBy { it.key }.forEach { (companyId, hex) ->
                    DetailLine("0x%04X".format(companyId), hex, mono = true)
                }
            }
            if (device.tags.isNotEmpty()) {
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Tags", fontWeight = FontWeight.SemiBold)
                device.tags.forEach { Text(it) }
            }
        }
    }
}

@Composable
private fun DetailLine(
    label: String,
    value: String,
    mono: Boolean = false,
    color: androidx.compose.ui.graphics.Color? = null,
) {
    androidx.compose.foundation.layout.Row(Modifier.padding(vertical = 2.dp)) {
        Text("$label: ", fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
        Text(
            text = value,
            fontFamily = if (mono) FontFamily.Monospace else FontFamily.Default,
            color = color ?: androidx.compose.material3.MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            softWrap = false,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

fun formatTime(timestampMs: Long): String =
    SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(timestampMs))
