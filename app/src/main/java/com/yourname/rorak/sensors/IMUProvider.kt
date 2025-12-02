package com.yourname.rorak.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.sqrt

/**
 * Stable IMU provider with smoothing + noise filtering.
 * Works on Android 8–14.
 */
data class IMUData(
    val accelMag: Double?,
    val gyroMag: Double?
)

class IMUProvider(context: Context) {

    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

    // Low-pass filter constant
    private val alpha = 0.15f    // lower = smoother

    fun imuFlow(): Flow<IMUData> = callbackFlow {

        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

        if (accelSensor == null && gyroSensor == null) {
            close(Exception("IMU not available"))
            return@callbackFlow
        }

        var filteredAccel: Double? = null
        var filteredGyro: Double? = null

        var lastSentTime = 0L
        val sendInterval = 50L   // 20 Hz = ideal for V2V

        val listener = object : SensorEventListener {

            override fun onSensorChanged(event: SensorEvent) {

                val now = System.currentTimeMillis()
                if (now - lastSentTime < sendInterval) return

                when (event.sensor.type) {

                    Sensor.TYPE_ACCELEROMETER -> {
                        val rawMag = magnitude(event.values)

                        // Smooth accelerometer (gravity included)
                        filteredAccel = if (filteredAccel == null) {
                            rawMag
                        } else {
                            lowPass(rawMag, filteredAccel!!)
                        }
                    }

                    Sensor.TYPE_GYROSCOPE -> {
                        val rawMag = magnitude(event.values)

                        filteredGyro = if (filteredGyro == null) {
                            rawMag
                        } else {
                            lowPass(rawMag, filteredGyro!!)
                        }
                    }
                }

                lastSentTime = now
                trySend(IMUData(filteredAccel, filteredGyro)).isSuccess
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) { }
        }

        val rateUs = SensorManager.SENSOR_DELAY_GAME

        accelSensor?.let { sensorManager.registerListener(listener, it, rateUs) }
        gyroSensor?.let { sensorManager.registerListener(listener, it, rateUs) }

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    // Calculate magnitude of vector
    private fun magnitude(values: FloatArray): Double {
        val x = values[0].toDouble()
        val y = values[1].toDouble()
        val z = values[2].toDouble()
        return sqrt(x * x + y * y + z * z)
    }

    // Low-pass smoothing
    private fun lowPass(newValue: Double, oldValue: Double): Double {
        return oldValue + alpha * (newValue - oldValue)
    }
}
