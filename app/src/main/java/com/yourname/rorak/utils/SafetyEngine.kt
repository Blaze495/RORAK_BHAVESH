package com.yourname.rorak.utils

import com.yourname.rorak.models.SafetyState
import kotlin.math.*

object SafetyEngine {

    data class SafetyResult(
        val distanceMeters: Double,
        val relativeSpeedMps: Double,
        val ttcSeconds: Double?,   // Time To Collision
        val state: SafetyState
    )

    // --------------------------- SAFETY THRESHOLDS ----------------------------------

    // Distance thresholds (realistic for V2V safety)
    private const val DIST_RED = 25.0     // collision imminent
    private const val DIST_YELLOW = 60.0  // caution zone

    // TTC thresholds (time-to-collision)
    private const val TTC_RED = 3.0       // < 3 sec = brake immediately
    private const val TTC_YELLOW = 7.0    // < 7 sec = at-risk

    // Minimum measurable distance (filters GPS jitter)
    private const val MIN_VALID_DISTANCE = 0.5

    // --------------------------- MAIN EVALUATION -------------------------------------

    fun evaluate(
        selfLat: Double,
        selfLon: Double,
        selfSpeedMps: Double,
        otherLat: Double,
        otherLon: Double,
        otherSpeedMps: Double,
        headingDiffDeg: Double
    ): SafetyResult {

        val distance = haversineMeters(selfLat, selfLon, otherLat, otherLon)
        val safeDistance = distance.coerceAtLeast(MIN_VALID_DISTANCE)

        // Normalize heading difference (0–180 degrees)
        val headingDiff = headingDiffDeg.normalizeHeading()

        // Compute closing speed
        val closingSpeed = computeClosingSpeed(selfSpeedMps, otherSpeedMps, headingDiff)

        // TTC calculation
        val ttc = if (closingSpeed > 0.5) {
            safeDistance / closingSpeed
        } else null

        // Determine safety state
        val state = determineState(safeDistance, ttc)

        return SafetyResult(
            distanceMeters = safeDistance,
            relativeSpeedMps = closingSpeed,
            ttcSeconds = ttc,
            state = state
        )
    }

    // --------------------------- HELPER FUNCTIONS ------------------------------------

    private fun computeClosingSpeed(
        selfSpeed: Double,
        otherSpeed: Double,
        headingDiff: Double
    ): Double {
        // If heading difference is large, treat as less risky.
        val directionalFactor = cos(Math.toRadians(headingDiff))
        return (selfSpeed - otherSpeed * directionalFactor)
    }

    private fun determineState(distance: Double, ttc: Double?): SafetyState {
        return when {
            distance < DIST_RED -> SafetyState.RED
            ttc != null && ttc < TTC_RED -> SafetyState.RED

            distance < DIST_YELLOW -> SafetyState.YELLOW
            ttc != null && ttc < TTC_YELLOW -> SafetyState.YELLOW

            else -> SafetyState.GREEN
        }
    }

    // --------------------------- HAVERSINE -------------------------------------------

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val R = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)

        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) *
                cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)

        val c = 2 * atan2(sqrt(a), sqrt(1 - a))

        return R * c
    }

    // --------------------------- EXTENSIONS ------------------------------------------

    private fun Double.normalizeHeading(): Double {
        var v = this % 360.0
        if (v < 0) v += 360.0
        return if (v > 180) 360 - v else v
    }
}
