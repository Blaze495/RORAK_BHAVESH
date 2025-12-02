package com.yourname.rorak.utils

/**
 * Global constants for RORAK V2V Safety System.
 * All tunables are centralized here.
 */
object Constants {

    // ----------------------------- NOTIFICATION -----------------------------
    const val NOTIFICATION_CHANNEL_ID = "rorak_foreground_channel"
    const val NOTIFICATION_ID_SERVICE = 1001

    // ----------------------------- SOCKET / NETWORK -------------------------
    const val SOCKET_PORT = 45454

    // Max allowed JSON packet size (for Wi-Fi Direct)
    const val MAX_PACKET_SIZE_BYTES = 512

    // Packet transmission interval (default)
    const val PACKET_INTERVAL_MS_DEFAULT = 200L  // ~5 Hz

    // Timeout to consider a vehicle "stale" / lost
    const val STALE_TIMEOUT_MS = 4000L           // 4 seconds

    // Heartbeat interval (service self-check)
    const val HEARTBEAT_INTERVAL_MS = 1000L

    // Retry interval for Wi-Fi Direct reconnection
    const val WIFI_DIRECT_RETRY_MS = 3000L

    // ----------------------------- STORAGE / PREFS ---------------------------
    const val PREFS_NAME = "rorak_prefs"
    const val PREF_SOUND_ENABLED = "pref_sound_enabled"
    const val PREF_VIBRATION_ENABLED = "pref_vibration_enabled"
    const val PREF_LOGGING_ENABLED = "pref_logging_enabled"
    const val PREF_PACKET_INTERVAL_MS = "pref_packet_interval_ms"

    // ----------------------------- VEHICLE ID --------------------------------
    const val VEHICLE_ID_PREFIX = "V" // more clear "Vehicle"

    // ----------------------------- GPS FILTERING -----------------------------
    const val MIN_GPS_ACCURACY_METERS = 25.0     // reject inaccurate fixes
    const val MIN_DISTANCE_FILTER_METERS = 0.5   // jitter removal
    const val MAX_JUMP_FILTER_METERS = 50.0      // glitch prevention

    // ----------------------------- PROTOCOL ---------------------------------
    const val PACKET_PROTOCOL_VERSION = 1

    // ----------------------------- SAFETY THRESHOLDS ------------------------
    const val SAFETY_DIST_RED = 25.0
    const val SAFETY_DIST_YELLOW = 60.0

    const val SAFETY_TTC_RED = 3.0
    const val SAFETY_TTC_YELLOW = 7.0
}
