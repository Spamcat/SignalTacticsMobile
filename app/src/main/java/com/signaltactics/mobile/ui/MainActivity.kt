package com.signaltactics.mobile.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.viewmodel.compose.viewModel
import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.util.VendorLookup

enum class BottomTab(val label: String) {
    LIST("List"), RADAR("Radar"), EVENTS("Events"),
}

class MainActivity : ComponentActivity() {
    private val vendorLookup by lazy { VendorLookup.fromAssets(this) }

    private val prefs by lazy { getSharedPreferences(PREFS, MODE_PRIVATE) }

    // Onboarding's single source of truth is prefs: render() re-reads it
    // on every composition; there is no second mutable state mirroring it.
    private fun markOnboardingDone(startService: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, true).apply()
        if (startService) startScanService()
        render()
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        if (grants.values.all { it }) markOnboardingDone(startService = true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FavoritesStore.init(this)
        if (prefs.getBoolean(KEY_ONBOARDING_DONE, false)) startScanService()
        render()
    }

    private fun render() {
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    background = Color(0xFFFFFFFF),
                    onBackground = Color(0xFF000000),
                    surface = Color(0xFFFFFFFF),
                    onSurface = Color(0xFF000000),
                    surfaceContainer = Color(0xFFFFFFFF),
                    onSurfaceVariant = Color(0xFF000000),
                ),
            ) {
                Surface(color = Color(0xFFFFFFFF)) {
                    val onboardingDone = prefs.getBoolean(KEY_ONBOARDING_DONE, false)
                    if (!onboardingDone) {
                        OnboardingScreen(
                            onRequestPermissions = { permissionLauncher.launch(requiredPermissions().toTypedArray()) },
                            onContinue = { markOnboardingDone(startService = true) },
                            onSkip = { markOnboardingDone(startService = false) },
                        )
                    } else {
                        val viewModel: MainViewModel = viewModel(
                            factory = MainViewModel.factory { vendorLookup.lookup(it) },
                        )
                        val devices by viewModel.devices.collectAsState()
                        val favorites by viewModel.favorites.collectAsState()
                        val events by viewModel.events.collectAsState()
                        val query by viewModel.searchQuery.collectAsState()
                        var tab by rememberSaveable { mutableStateOf(BottomTab.LIST) }
                        var selected by rememberSaveable { mutableStateOf<String?>(null) }
                        val selectedDevice = devices.firstOrNull { it.address == selected }
                        // Clear stale selection when the selected device expires
                        // (no longer in devices).
                        LaunchedEffect(selected, selectedDevice) {
                            selected = clearStaleSelection(selected, selectedDevice)
                        }

                        Scaffold(
                            bottomBar = {
                                NavigationBar {
                                    BottomTab.entries.forEach { entry ->
                                        NavigationBarItem(
                                            selected = tab == entry,
                                            onClick = { tab = entry },
                                            label = { Text(entry.label) },
                                            icon = {},
                                        )
                                    }
                                }
                            },
                        ) { padding ->
                            when (tab) {
                                BottomTab.LIST -> DeviceListScreen(
                                    devices = devices,
                                    query = query,
                                    onQueryChange = viewModel::setSearchQuery,
                                    onDeviceClick = { selected = it.address },
                                    favorites = favorites,
                                    onToggleFavorite = viewModel::toggleFavorite,
                                    modifier = Modifier.padding(padding),
                                )
                                BottomTab.RADAR -> RadarScreen(
                                    devices = devices,
                                    modifier = Modifier.padding(padding),
                                )
                                BottomTab.EVENTS -> EventFeed(
                                    events = events,
                                    modifier = Modifier.padding(padding),
                                )
                            }
                        }
                        if (selectedDevice != null) {
                            DeviceDetailSheet(
                                device = selectedDevice,
                                onDismiss = { selected = null },
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Start the foreground ScanService. NOTE: ScanService (plan task 18)
     * does not exist yet in this `ui` worktree (it lives on the `service`
     * branch), so the class lookup / start is guarded: a missing class or
     * undeclared service must not crash the app. Merge `service` first,
     * then this becomes a plain startForegroundService call.
     */
    private fun startScanService() {
        // FGS type connectedDevice requires a granted BLE permission (API 36);
        // starting it ungranted crashes the process.
        if (!allPermissionsGranted(this)) return
        try {
            val serviceClass = Class.forName("com.signaltactics.mobile.scan.ScanService")
            startForegroundService(Intent(this, serviceClass))
        } catch (e: Exception) {
            // ScanService not merged into this branch yet — see note above.
        }
    }

    companion object {
        private const val PREFS = "signaltactics_onboarding"
        private const val KEY_ONBOARDING_DONE = "onboarding_done"

        /** Reset [selected] to null when its device has expired (no longer present). */
        internal fun clearStaleSelection(selected: String?, selectedDevice: DeviceUi?): String? =
            if (selected != null && selectedDevice == null) null else selected
    }
}
