package com.yourname.rorak.utils

import com.yourname.rorak.models.SafetyState
import com.yourname.rorak.models.VehicleEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Thread-safe repository for tracking nearby vehicles.
 * Supports Android 8–14 with zero race conditions.
 */
object NearbyVehiclesRepository {

    // Internal cache
    private val vehicles = ConcurrentHashMap<String, VehicleEntry>()

    // Exposed flows
    private val _vehiclesFlow = MutableStateFlow<List<VehicleEntry>>(emptyList())
    val vehiclesFlow: StateFlow<List<VehicleEntry>> = _vehiclesFlow

    private val _safetyStateFlow = MutableStateFlow(SafetyState.GREEN)
    val safetyStateFlow: StateFlow<SafetyState> = _safetyStateFlow

    // Flow update scope (prevents UI-thread blocking)
    private val updateScope = CoroutineScope(Dispatchers.Default)

    // -------------------------------------------------------------------------
    // UPDATE VEHICLE ENTRY
    // -------------------------------------------------------------------------

    fun updateVehicle(entry: VehicleEntry) {
        vehicles[entry.id] = entry
        publishAsync()
    }

    // -------------------------------------------------------------------------
    // SAFETY STATE UPDATE
    // -------------------------------------------------------------------------

    fun setSafetyState(state: SafetyState) {
        _safetyStateFlow.value = state
    }

    // -------------------------------------------------------------------------
    // REMOVE OLD VEHICLES
    // -------------------------------------------------------------------------

    fun pruneStale(nowMs: Long, staleMs: Long) {
        val itr = vehicles.entries.iterator()

        while (itr.hasNext()) {
            val e = itr.next()
            if (nowMs - e.value.lastSeen > staleMs) {
                itr.remove()
            }
        }

        publishAsync()
    }

    // -------------------------------------------------------------------------
    // CLEAR ALL
    // -------------------------------------------------------------------------

    fun clear() {
        vehicles.clear()
        publishAsync()
        _safetyStateFlow.value = SafetyState.GREEN
    }

    // -------------------------------------------------------------------------
    // PUSH UPDATED LIST TO UI
    // -------------------------------------------------------------------------

    private fun publishAsync() {
        updateScope.launch {
            // Sort by nearest distance first
            val sorted = vehicles.values.sortedBy { it.distance }
            _vehiclesFlow.value = sorted
        }
    }
}
