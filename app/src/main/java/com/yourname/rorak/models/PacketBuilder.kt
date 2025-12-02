package com.yourname.rorak.models

import org.json.JSONObject

object PacketBuilder {

    fun build(packet: OutgoingPacket): String {
        val json = JSONObject()
        json.put("i", packet.id)
        json.put("lt", packet.lat)
        json.put("ln", packet.lon)
        json.put("s", packet.speed)
        json.put("h", packet.heading)
        json.put("a", packet.accel ?: 0.0)
        json.put("t", packet.timeSeconds)

        packet.accMag?.let { json.put("acc", it) }
        packet.gyroMag?.let { json.put("gyro", it) }

        return json.toString()
    }
}
