package com.yourname.rorak.sensors

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.os.Looper
import com.google.android.gms.location.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

/**
 * High-accuracy GNSS provider with jitter filtering.
 * Works on Android 8–14 and optimized for V2V.
 */
class LocationProvider(context: Context) {

    private val fusedClient =
        LocationServices.getFusedLocationProviderClient(context.applicationContext)

    private var lastGoodLocation: Location? = null

    @SuppressLint("MissingPermission")
    fun locationFlow(): Flow<Location> = callbackFlow {

        // ----------- Location Request -----------
        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            150L                // desired interval
        )
            .setMinUpdateIntervalMillis(100L)
            .setMaxUpdateDelayMillis(300L)
            .setWaitForAccurateLocation(false)
            .build()

        // ----------- Callback -----------
        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return

                // Accuracy filter: ignore low-accuracy GPS
                if (loc.accuracy > 25f) return      // discard inaccurate fixes

                // Jitter filter: remove unrealistic jumps
                lastGoodLocation?.let { prev ->
                    val dist = prev.distanceTo(loc)

                    // Ignore weird teleport jumps (GNSS glitch)
                    if (dist > 50 && abs(loc.speed - prev.speed) > 10) return
                }

                lastGoodLocation = loc
                trySend(loc).isSuccess
            }
        }

        // ----------- Request Updates -----------
        fusedClient.requestLocationUpdates(
            request,
            callback,
            Looper.getMainLooper()     // required for Android 11–14
        )

        // ----------- Provide last known location immediately -----------
        fusedClient.lastLocation
            .addOnSuccessListener { loc ->
                if (loc != null && loc.accuracy < 25) {
                    lastGoodLocation = loc
                    trySend(loc).isSuccess
                }
            }

        // ----------- Flow cleanup -----------
        awaitClose {
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
