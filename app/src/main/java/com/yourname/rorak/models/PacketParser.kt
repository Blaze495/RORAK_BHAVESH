package com.yourname.rorak.models

import org.json.JSONObject

/**
 * Parses compact JSON from PacketBuilder.
 * Backward-compatible with old packet formats.
 */
data class IncomingPacket(
    val id: String,
    val lat: Double,
    val lon: Double,
    val speed: Double,
    val heading: Double,
    val accelMag: Double?,
    val gyroMag: Double?,
    val timeSeconds: Long
)

object PacketParser {

    fun parse(jsonString: String): IncomingPacket? {
        return try {
            val obj = JSONObject(jsonString)

            IncomingPacket(
                id = obj.getString("i"),
                lat = obj.getDouble("lt"),
                lon = obj.getDouble("ln"),
                speed = obj.getDouble("s"),
                heading = obj.getDouble("h"),

                // NEW FORMAT:
                accelMag = obj.optDouble("am", Double.NaN)
                    .takeIf { !it.isNaN() },

                gyroMag = obj.optDouble("gm", Double.NaN)
                    .takeIf { !it.isNaN() },

                // OLD FORMAT (fallback):
                timeSeconds = obj.optLong("t", System.currentTimeMillis() / 1000)
            )
        } catch (_: Exception) {
            null
        }
    }
}
