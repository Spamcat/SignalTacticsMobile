package com.signaltactics.mobile.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.signaltactics.mobile.data.DeviceUi

// STATE colour: green ON/ACTIVE, amber STANDBY, grey OFF, red FINDMY
// OFFLINE BEACON / OFF WRIST. Checked on the state string first, because
// OFF WRIST shares stateKind OFF with other grey states.
fun stateColorFor(state: String?, stateKind: String?): Color = when {
    state != null && ("OFFLINE BEACON" in state || "OFF WRIST" in state) -> Color(0xFFC62828)
    stateKind == "ON" -> Color(0xFF2E7D32)
    stateKind == "STANDBY" -> Color(0xFFEF6C00)
    else -> Color(0xFF757575) // OFF, IDLE, UNKNOWN, null
}

/** Explicit type -> group map from plan task 19. */
val TYPE_TO_GROUP: Map<String, String> = mapOf(
    // TVs
    "LG Smart TV" to "TVs",
    "Samsung SmartTV" to "TVs",
    "Android TV / Set-Top Box" to "TVs",
    "Android TV / Cast" to "TVs",
    "Smart TV / STB" to "TVs",
    "Google Nest / Chromecast" to "TVs",
    // Wearables
    "Apple Watch" to "Wearables",
    "Meta / Oculus Quest" to "Wearables",
    "Meta Quest / Meta Device" to "Wearables",
    // Phones
    "iPhone / iPad" to "Phones",
    "iPhone" to "Phones",
    "iPad" to "Phones",
    "Mac" to "Phones",
    "Apple Device" to "Phones",
    "Apple Device (Handoff)" to "Phones",
    // Trackers
    "Apple Find My Device" to "Trackers",
    "Apple FindMy Device" to "Trackers",
    // Audio
    "Apple AirPods / Beats" to "Audio",
    "Sony Audio Device" to "Audio",
    "AirPlay Target" to "Audio",
)

/** Fixed display order; empty groups are omitted. */
val GROUP_ORDER: List<String> =
    listOf("TVs", "Wearables", "Phones", "Trackers", "Audio", "Sensors", "Other")

fun groupFor(device: DeviceUi): String {
    // Sensors: any device carrying a sensor tag, before the type map.
    if (device.tags.any { it.contains("SENSOR", ignoreCase = true) }) return "Sensors"
    device.type?.let { TYPE_TO_GROUP[it]?.let { return it } }
    // Unmapped types only: obvious phone / audio signals, else Other.
    val typeUpper = device.type?.uppercase().orEmpty()
    val nameUpper = device.name?.uppercase().orEmpty()
    return when {
        "IPHONE" in typeUpper || "IPAD" in typeUpper || "MAC" in typeUpper ||
            "IPHONE" in nameUpper || "IPAD" in nameUpper || "MACBOOK" in nameUpper -> "Phones"
        "AUDIO" in typeUpper || "AIRPODS" in typeUpper || "BEATS" in typeUpper ||
            "HEADPHONE" in typeUpper || "EARBUD" in typeUpper || "SPEAKER" in typeUpper -> "Audio"
        else -> "Other"
    }
}

/** Groups preserving the input (smoothed-distance) order within each group;
 * favorites sort first within their group. */
fun groupDevices(
    devices: List<DeviceUi>,
    favorites: Set<String> = emptySet(),
): List<Pair<String, List<DeviceUi>>> =
    GROUP_ORDER.mapNotNull { group ->
        val members = devices
            .filter { groupFor(it) == group }
            .sortedByDescending { it.address in favorites }
        if (members.isEmpty()) null else group to members
    }

@Composable
fun DeviceListScreen(
    devices: List<DeviceUi>,
    query: String,
    onQueryChange: (String) -> Unit,
    onDeviceClick: (DeviceUi) -> Unit,
    favorites: Set<String> = emptySet(),
    onToggleFavorite: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Hoisted scroll state: an implicit state inside LazyColumn is recreated
    // whenever the list's composition restarts (e.g. while the detail sheet
    // is open), which reset the scroll position to the top on every refresh.
    val listState = rememberLazyListState()
    Column(modifier) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text("Search (is:, type:, name:, vendor:, mfg:)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(8.dp),
        )
        val groups = groupDevices(devices, favorites)
        if (groups.isEmpty()) {
            Text(
                if (query.isNotBlank()) "No devices match \"$query\"."
                else "No devices yet. Scanning starts after permissions are granted.",
                modifier = Modifier.padding(16.dp),
            )
            return@Column
        }
        LazyColumn(state = listState) {
            groups.forEach { (group, members) ->
                item(key = "header-$group") {
                    Text(
                        text = "$group (${members.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 4.dp),
                    )
                }
                items(members, key = { it.address }) { device ->
                    DeviceRow(
                        device,
                        isFavorite = device.address in favorites,
                        onToggleFavorite = { onToggleFavorite(device.address) },
                        onClick = { onDeviceClick(device) },
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun DeviceRow(
    device: DeviceUi,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFavorite) Modifier.background(Color(0xFFFFF3D6)) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier.padding(end = 4.dp),
        ) {
            Text(
                text = if (isFavorite) "★" else "☆",
                style = MaterialTheme.typography.titleMedium,
                color = if (isFavorite) Color(0xFFE65100) else Color(0xFFBDBDBD),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = device.name?.takeIf { it.isNotBlank() } ?: device.type ?: "Unknown device",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = device.address,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                softWrap = false,
            )
            if (device.type != null) {
                Text(
                    text = device.type,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = device.state ?: "No state",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                color = stateColorFor(device.state, device.stateKind),
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
            val distance = device.smoothedDistanceM()
            if (device.smoothedRssi != null || distance != null) {
                val parts = listOfNotNull(
                    device.smoothedRssi?.let { "%.1f dBm".format(it) },
                    distance?.let { "%.1f m".format(it) },
                )
                Text(
                    text = parts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
