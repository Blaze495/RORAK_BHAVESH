package com.yourname.rorak.services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.location.Location
import android.os.Binder
import android.os.IBinder
import android.os.PowerManager
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import com.yourname.rorak.models.*
import com.yourname.rorak.sensors.IMUData
import com.yourname.rorak.sensors.IMUProvider
import com.yourname.rorak.sensors.LocationProvider
import com.yourname.rorak.utils.*
import com.yourname.rorak.wifi.SocketManager
import com.yourname.rorak.wifi.WifiDirectManager
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.coroutines.coroutineContext

class RorakService : Service(), WifiDirectManager.Listener, SocketManager.Listener {

    inner class LocalBinder : Binder() {
        fun getService(): RorakService = this@RorakService
    }

    private val binder = LocalBinder()

    private lateinit var locationProvider: LocationProvider
    private lateinit var imuProvider: IMUProvider

    private lateinit var wifiDirectManager: WifiDirectManager
    private lateinit var socketManager: SocketManager

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val wakelock: PowerManager.WakeLock by lazy {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        // acquire with a timeout when acquiring manually below
        pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "RORAK::ServiceWakelock")
    }

    private val _connectionStatus = MutableLiveData<String>("Idle")
    val connectionStatus: LiveData<String> = _connectionStatus

    private val _debugPackets = MutableLiveData<List<String>>(emptyList())
    val debugPackets: LiveData<List<String>> = _debugPackets

    private val isRunning = AtomicBoolean(false)

    private var lastLocation: Location? = null
    private var lastImu: IMUData? = null

    private var vehicleId: String = Constants.VEHICLE_ID_PREFIX + (100..999).random()

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onCreate() {
        super.onCreate()

        // init providers and managers
        locationProvider = LocationProvider(this)
        imuProvider = IMUProvider(this)

        socketManager = SocketManager(scope, Constants.SOCKET_PORT).also {
            it.listener = this
        }

        wifiDirectManager = WifiDirectManager(this, scope, this)

        // Acquire partial wakelock with timeout to avoid permanent lock if forgotten.
        // 10 minutes in ms:
        try {
            wakelock.acquire(10 * 60 * 1000L)
        } catch (e: Exception) {
            // If acquire fails (permissions etc.), just log to debug packets
            appendDebugPacket("Wakelock acquire failed: ${e.message}")
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (isRunning.compareAndSet(false, true)) {
            startForeground(
                Constants.NOTIFICATION_ID_SERVICE,
                NotificationUtils.buildServiceNotification(this, "Starting")
            )
            startCore()
        }
        return START_STICKY
    }

    private fun startCore() {
        // start wifi direct discovery / lifecycle
        wifiDirectManager.start()

        // Launch coroutines to collect sensors and run logic loops
        scope.launch {
            // collect location updates
            launch {
                locationProvider.locationFlow().collectLatest { loc ->
                    lastLocation = loc
                }
            }

            // collect IMU updates
            launch {
                imuProvider.imuFlow().collectLatest { imu ->
                    lastImu = imu
                }
            }

            // packet transmission loop
            launch { packetLoop() }

            // pruning stale vehicles
            launch { pruningLoop() }
        }
    }

    private suspend fun packetLoop() {
        while (coroutineContext.isActive) {
            val interval = DebugConfig.packetIntervalMs.coerceAtLeast(150L)
            val loc = lastLocation

            if (loc != null) {
                val imu = lastImu
                val nowSec = System.currentTimeMillis() / 1000L

                val speedMps = loc.speed.toDouble()
                val heading = loc.bearing.toDouble()

                val outgoing = OutgoingPacket(
                    id = vehicleId,
                    lat = loc.latitude,
                    lon = loc.longitude,
                    speed = speedMps,
                    heading = heading,
                    accel = imu?.accelMag,
                    timeSeconds = nowSec,
                    accMag = imu?.accelMag,
                    gyroMag = imu?.gyroMag
                )

                val json = PacketBuilder.build(outgoing)
                try {
                    socketManager.send(json)
                } catch (e: Exception) {
                    appendDebugPacket("Socket send error: ${e.message}")
                }

                if (DebugConfig.loggingEnabled) {
                    appendDebugPacket("TX: $json")
                }

                // run safety evaluation using fresh location/heading
                evaluateSafetyForAll(loc, speedMps, heading)
            }

            delay(interval)
        }
    }

    private fun evaluateSafetyForAll(loc: Location, speedMps: Double, heading: Double) {
        val vehicles = NearbyVehiclesRepository.vehiclesFlow.value
        var worstState = SafetyState.GREEN
        var nearestDistance = Double.MAX_VALUE
        val now = System.currentTimeMillis()

        vehicles.forEach { ve ->
            if (ve.id == vehicleId) return@forEach

            val headingDiff = abs(heading - ve.heading)
            val result = SafetyEngine.evaluate(
                selfLat = loc.latitude,
                selfLon = loc.longitude,
                selfSpeedMps = speedMps,
                otherLat = ve.lat,
                otherLon = ve.lon,
                otherSpeedMps = ve.speed,
                headingDiffDeg = headingDiff
            )

            if (result.distanceMeters < nearestDistance) {
                nearestDistance = result.distanceMeters
            }
            if (result.state.ordinal > worstState.ordinal) {
                worstState = result.state
            }

            val updated = ve.copy(
                distance = result.distanceMeters,
                safetyState = result.state,
                lastSeen = now
            )
            NearbyVehiclesRepository.updateVehicle(updated)
        }

        NearbyVehiclesRepository.setSafetyState(worstState)
    }

    private suspend fun pruningLoop() {
        while (coroutineContext.isActive) {
            NearbyVehiclesRepository.pruneStale(
                nowMs = System.currentTimeMillis(),
                staleMs = Constants.STALE_TIMEOUT_MS
            )
            delay(500L)
        }
    }

    private fun appendDebugPacket(entry: String) {
        val list = _debugPackets.value?.toMutableList() ?: mutableListOf()
        list.add(0, entry)
        if (list.size > 100) {
            // remove last element in an API-safe way
            list.removeAt(list.lastIndex)
        }
        _debugPackets.postValue(list)
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning.set(false)

        try { wifiDirectManager.stop() } catch (_: Exception) {}
        try { socketManager.stop() } catch (_: Exception) {}
        scope.cancel()

        if (wakelock.isHeld) {
            try { wakelock.release() } catch (_: Exception) { }
        }

        NearbyVehiclesRepository.clear()
    }

    // WifiDirectManager.Listener
    override fun onGroupOwnerAvailable(hostAddress: String, isGroupOwner: Boolean) {
        _connectionStatus.postValue(if (isGroupOwner) "Group Owner ($hostAddress)" else "Client ($hostAddress)")
        if (isGroupOwner) socketManager.startAsServer() else socketManager.startAsClient(hostAddress)
    }

    override fun onConnectionStatusChanged(connected: Boolean) {
        _connectionStatus.postValue(if (connected) "Connected" else "Disconnected")
    }

    override fun onStatusMessage(msg: String) {
        if (DebugConfig.loggingEnabled) appendDebugPacket("WIFI: $msg")
        _connectionStatus.postValue(msg)
    }

    // SocketManager.Listener
    override fun onPacketReceived(json: String) {
        if (DebugConfig.loggingEnabled) appendDebugPacket("RX: $json")
        val parsed: IncomingPacket = PacketParser.parse(json) ?: return
        val now = System.currentTimeMillis()

        val entry = VehicleEntry(
            id = parsed.id,
            lat = parsed.lat,
            lon = parsed.lon,
            speed = parsed.speed,
            heading = parsed.heading,
            lastSeen = now,
            distance = 0.0,
            safetyState = SafetyState.GREEN
        )

        NearbyVehiclesRepository.updateVehicle(entry)
    }

    override fun onSocketStatus(msg: String) {
        if (DebugConfig.loggingEnabled) appendDebugPacket("SOCK: $msg")
        _connectionStatus.postValue(msg)
    }
}
