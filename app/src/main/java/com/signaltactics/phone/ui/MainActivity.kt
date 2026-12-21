package com.signaltactics.phone.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.signaltactics.phone.store.DeviceStore
import com.signaltactics.phone.util.VendorLookup

enum class BottomTab(val label: String) {
    LIST("List"), RADAR("Radar"), EVENTS("Events"),
}

class MainActivity : ComponentActivity() {
    private val store = DeviceStore()
    private val vendorLookup by lazy { VendorLookup.fromAssets(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            // Utilitarian Monitor surface: light theme, system font,
            // flat surfaces. No gradients, glass, or emoji.
            MaterialTheme(colorScheme = lightColorScheme()) {
                val viewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(store) { vendorLookup.lookup(it) },
                )
                val devices by viewModel.devices.collectAsState()
                val events by viewModel.events.collectAsState()
                val query by viewModel.searchQuery.collectAsState()
                var tab by rememberSaveable { mutableStateOf(BottomTab.LIST) }
                var selected by rememberSaveable { mutableStateOf<String?>(null) }
                val selectedDevice = devices.firstOrNull { it.address == selected }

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
