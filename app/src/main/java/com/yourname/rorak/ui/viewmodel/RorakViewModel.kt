package com.yourname.rorak.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.yourname.rorak.models.SafetyState
import com.yourname.rorak.models.VehicleEntry
import com.yourname.rorak.utils.NearbyVehiclesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class RorakViewModel : ViewModel() {

    val vehicles: StateFlow<List<VehicleEntry>> =
        NearbyVehiclesRepository.vehiclesFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val safetyState: StateFlow<SafetyState> =
        NearbyVehiclesRepository.safetyStateFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, SafetyState.GREEN)
}

