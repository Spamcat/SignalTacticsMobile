package com.signaltactics.mobile.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/** Runtime permissions needed to scan. Location only pre-API 31 (BLE scan
 * needs it there); BLUETOOTH_SCAN/CONNECT are runtime permissions from
 * API 31; POST_NOTIFICATIONS from API 33. */
fun requiredPermissions(): List<String> = buildList {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        add(Manifest.permission.BLUETOOTH_SCAN)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    // HyperOS/HyperOS2 (Android 16) gates BLE scan on location even on
    // API 31+, so request it on every version.
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}

fun allPermissionsGranted(context: android.content.Context): Boolean =
    requiredPermissions().all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }

@Composable
fun OnboardingScreen(
    onRequestPermissions: () -> Unit,
    onContinue: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val granted = allPermissionsGranted(context)
    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
        Text("SignalTacticsMobile", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text("Passive BLE listening", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "This app listens passively to Bluetooth Low Energy advertisements " +
                "broadcast by nearby devices and decodes state from them " +
                "(for example a TV being on or in standby, or a watch on or " +
                "off the wrist). It does not connect to devices, does not " +
                "send data, and works offline. The phone itself does the scanning.",
        )
        Text("Permissions", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        requiredPermissions().forEach { Text("• $it") }
        Text(
            "Scanning needs Bluetooth permission (and location on Android 10 and earlier). " +
                "Notifications are used for the foreground scanning service.",
            modifier = Modifier.padding(top = 8.dp),
        )
        Text("Responsible use", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "Use this only for your own devices and your own home inventory. " +
                "Do not use it to track people. Do not try to defeat MAC " +
                "randomisation or identify devices that deliberately " +
                "rotate their addresses. Scanning is for awareness of your " +
                "own environment, not surveillance.",
        )
        Text("About", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp))
        Text(
            "SignalTacticsMobile is a client of SignalTactics, copyright (c) 2026 " +
                "Kjetil Teigen Hansen (https://github.com/KjetilTeigen/SignalTactics). " +
                "Licensed under the GNU Affero General Public License, version 3 " +
                "(AGPL-3.0). Decoder logic ported from SignalTactics. See LICENSE " +
                "and NOTICE.md in the source repository.",
        )
        }
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        Button(
            onClick = onRequestPermissions,
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Request permissions") }
        Button(
            onClick = onContinue,
            enabled = granted,
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
        ) { Text("Continue") }
        TextButton(onClick = onSkip, modifier = Modifier.fillMaxWidth()) {
            Text("Skip for now")
        }
        }
    }
}
