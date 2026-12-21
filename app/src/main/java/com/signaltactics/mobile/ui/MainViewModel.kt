package com.signaltactics.mobile.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.signaltactics.mobile.data.DeviceUi
import com.signaltactics.mobile.data.Event
import com.signaltactics.mobile.scan.ScanHolder
import com.signaltactics.mobile.store.DeviceStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Binds [DeviceStore] flows to the UI: devices (vendor-enriched, search-
 * filtered, sorted by smoothed distance) and the event history.
 */
class MainViewModel(
    private val vendorResolver: (String) -> String? = { null },
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    val favorites: StateFlow<Set<String>> = FavoritesStore.favorites

    fun toggleFavorite(address: String) = FavoritesStore.toggle(address)

    val devices: StateFlow<List<DeviceUi>> = combine(
        ScanHolder.devices,
        _searchQuery,
    ) { byAddress, query ->
        byAddress.values
            .map { device ->
                if (device.vendor != null) device
                else device.copy(vendor = vendorResolver(device.address))
            }
            .filter { SearchFilter.matches(it, query) }
            .sortedWith(
                compareBy<DeviceUi, Double?>(
                    nullsLast(),
                ) { it.smoothedDistanceM() },
            )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        emptyList(),
    )

    private val _events = MutableStateFlow<List<Event>>(emptyList())
    val events: StateFlow<List<Event>> = _events.asStateFlow()

    init {
        viewModelScope.launch {
            ScanHolder.events.collect { event ->
                _events.value = (_events.value + event).takeLast(MAX_EVENTS).reversed()
            }
        }
    }

    companion object {
        const val MAX_EVENTS = 200

        fun factory(
            vendorResolver: (String) -> String? = { null },
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MainViewModel(vendorResolver) as T
        }
    }
}
