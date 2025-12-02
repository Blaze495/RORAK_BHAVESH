package com.yourname.rorak.utils

import android.Manifest
import android.os.Build

object PermissionUtils {

    // Required runtime permissions; caller should handle SDK-specific cases.
    fun requiredPermissions(): Array<String> {
        val list = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_WIFI_STATE,
            Manifest.permission.CHANGE_WIFI_STATE,
            Manifest.permission.WAKE_LOCK
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            list += Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            list += Manifest.permission.ACCESS_COARSE_LOCATION
        }
        return list.toTypedArray()
    }
}


