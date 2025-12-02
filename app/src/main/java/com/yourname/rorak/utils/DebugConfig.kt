package com.yourname.rorak.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

object DebugConfig {

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        prefs = context.getSharedPreferences(Constants.PREFS_NAME, Context.MODE_PRIVATE)
    }

    var soundEnabled: Boolean
        get() = prefs.getBoolean(Constants.PREF_SOUND_ENABLED, true)
        set(value) = prefs.edit { putBoolean(Constants.PREF_SOUND_ENABLED, value) }

    var vibrationEnabled: Boolean
        get() = prefs.getBoolean(Constants.PREF_VIBRATION_ENABLED, true)
        set(value) = prefs.edit { putBoolean(Constants.PREF_VIBRATION_ENABLED, value) }

    var loggingEnabled: Boolean
        get() = prefs.getBoolean(Constants.PREF_LOGGING_ENABLED, false)
        set(value) = prefs.edit { putBoolean(Constants.PREF_LOGGING_ENABLED, value) }

    var packetIntervalMs: Long
        get() = prefs.getLong(Constants.PREF_PACKET_INTERVAL_MS, Constants.PACKET_INTERVAL_MS_DEFAULT)
        set(value) = prefs.edit { putLong(Constants.PREF_PACKET_INTERVAL_MS, value) }
}
