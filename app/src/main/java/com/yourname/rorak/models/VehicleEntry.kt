package com.yourname.rorak.models

data class VehicleEntry(
    val id: String,
    val lat: Double,
    val lon: Double,
    val speed: Double,
    val heading: Double,
    val lastSeen: Long,
    val distance: Double,
    val safetyState: SafetyState
)


