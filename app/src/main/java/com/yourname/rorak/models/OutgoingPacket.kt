package com.yourname.rorak.models

data class OutgoingPacket(
    val id: String,
    val lat: Double,
    val lon: Double,
    val speed: Double,
    val heading: Double,
    val accel: Double?,          // Main acceleration value
    val timeSeconds: Long,
    val accMag: Double? = null,  // Optional extra data
    val gyroMag: Double? = null  // Optional extra data
)
