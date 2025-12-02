package com.yourname.rorak.wifi

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.NetworkInfo
import android.net.wifi.p2p.*
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * WifiDirectManager
 *
 * - Explicitly checks runtime permissions before calling WifiP2p APIs to silence lint warnings
 * - Catches SecurityException around manager calls (in case permissions are revoked at runtime)
 * - Compatible Android 8..14 (handles NEARBY_WIFI_DEVICES on Android 13+)
 */
class WifiDirectManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val listener: Listener
) {

    interface Listener {
        fun onGroupOwnerAvailable(hostAddress: String, isGroupOwner: Boolean)
        fun onConnectionStatusChanged(connected: Boolean)
        fun onStatusMessage(msg: String)
    }

    private val manager =
        context.getSystemService(Context.WIFI_P2P_SERVICE) as WifiP2pManager

    private val channel =
        manager.initialize(context, Looper.getMainLooper(), null)

    // -------------------------------------------------------------------------
    // Permission helpers
    // -------------------------------------------------------------------------
    private fun hasNearbyWifiPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.NEARBY_WIFI_DEVICES
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            // Prior to Android 13, many devices require location permission for Wi-Fi scanning/discovery
            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION)
            fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED
        }
    }

    // -------------------------------------------------------------------------
    // Broadcast Receiver
    // -------------------------------------------------------------------------
    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context, intent: Intent) {

            when (intent.action) {

                WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION -> {
                    val state = intent.getIntExtra(WifiP2pManager.EXTRA_WIFI_STATE, -1)
                    listener.onStatusMessage(
                        if (state == WifiP2pManager.WIFI_P2P_STATE_ENABLED)
                            "Wi-Fi Direct enabled"
                        else "Wi-Fi Direct disabled"
                    )
                }

                WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION -> {
                    // Peer list changed; safe-check permission then request peers / discover
                    discoverPeers()
                }

                WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION -> {

                    // 1) network info (works across SDKs)
                    val networkInfo: NetworkInfo? =
                        if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO, NetworkInfo::class.java)
                        } else {
                            @Suppress("DEPRECATION")
                            intent.getParcelableExtra(WifiP2pManager.EXTRA_NETWORK_INFO)
                        }

                    if (networkInfo == null || !networkInfo.isConnected) {
                        listener.onConnectionStatusChanged(false)
                        return
                    }

                    // 2) request connection info (permission-checked inside)
                    safeRequestConnectionInfo()
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Start / Stop
    // -------------------------------------------------------------------------
    fun start() {
        val filter = IntentFilter().apply {
            addAction(WifiP2pManager.WIFI_P2P_STATE_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_PEERS_CHANGED_ACTION)
            addAction(WifiP2pManager.WIFI_P2P_CONNECTION_CHANGED_ACTION)
        }
        context.registerReceiver(receiver, filter)
        discoverPeers()
    }

    fun stop() {
        try {
            context.unregisterReceiver(receiver)
        } catch (_: Exception) {
        }
        try {
            manager.removeGroup(channel, null)
        } catch (e: SecurityException) {
            // permission may have been revoked; just notify and continue
            listener.onStatusMessage("removeGroup failed (no permission): ${e.message}")
        } catch (_: Exception) {
        }
    }

    // -------------------------------------------------------------------------
    // Peer discovery (permission-checked)
    // -------------------------------------------------------------------------
    private fun discoverPeers() {
        if (!hasNearbyWifiPermission()) {
            listener.onStatusMessage("Permission required for Wi-Fi Direct (NEARBY_WIFI_DEVICES or LOCATION).")
            return
        }

        try {
            manager.discoverPeers(channel, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    listener.onStatusMessage("Discovering peers...")
                    safeRequestPeers()
                }

                override fun onFailure(reason: Int) {
                    listener.onStatusMessage("Peer discovery failed: $reason")
                }
            })
        } catch (e: SecurityException) {
            listener.onStatusMessage("discoverPeers failed (no permission): ${e.message}")
        } catch (e: Exception) {
            listener.onStatusMessage("discoverPeers error: ${e.message}")
        }
    }

    // Request peers (permission-checked)
    private fun safeRequestPeers() {
        if (!hasNearbyWifiPermission()) {
            listener.onStatusMessage("Permission required to list peers.")
            return
        }
        try {
            manager.requestPeers(channel) { peers ->
                autoConnect(peers)
            }
        } catch (e: SecurityException) {
            listener.onStatusMessage("requestPeers failed (no permission): ${e.message}")
        } catch (e: Exception) {
            listener.onStatusMessage("requestPeers error: ${e.message}")
        }
    }

    // Request connection info safely
    private fun safeRequestConnectionInfo() {
        if (!hasNearbyWifiPermission()) {
            listener.onStatusMessage("Permission required to access connection info.")
            listener.onConnectionStatusChanged(false)
            return
        }
        try {
            manager.requestConnectionInfo(channel) { info ->
                if (info != null) handleConnectionInfo(info)
            }
        } catch (e: SecurityException) {
            listener.onStatusMessage("requestConnectionInfo failed (no permission): ${e.message}")
            listener.onConnectionStatusChanged(false)
        } catch (e: Exception) {
            listener.onStatusMessage("requestConnectionInfo error: ${e.message}")
            listener.onConnectionStatusChanged(false)
        }
    }

    // -------------------------------------------------------------------------
    // Auto-connect
    // -------------------------------------------------------------------------
    private fun autoConnect(peers: WifiP2pDeviceList?) {
        if (!hasNearbyWifiPermission()) {
            listener.onStatusMessage("Permission required to connect to peers.")
            return
        }

        val devices = peers?.deviceList ?: return
        if (devices.isEmpty()) {
            listener.onStatusMessage("No peers found")
            return
        }

        val device = devices.first()
        val config = WifiP2pConfig().apply {
            deviceAddress = device.deviceAddress
            // Use numeric PBC (avoid importing WpsInfo constant) — older APIs accept 0 for PBC
            @Suppress("DEPRECATION")
            wps.setup = 0
            // Prefer client (0) to reduce owner conflicts
            groupOwnerIntent = 0
        }

        try {
            manager.connect(channel, config, object : WifiP2pManager.ActionListener {
                override fun onSuccess() {
                    listener.onStatusMessage("Connecting to ${device.deviceName}")
                }

                override fun onFailure(reason: Int) {
                    listener.onStatusMessage("Connect failed: $reason")
                }
            })
        } catch (e: SecurityException) {
            listener.onStatusMessage("connect failed (no permission): ${e.message}")
        } catch (e: Exception) {
            listener.onStatusMessage("connect error: ${e.message}")
        }
    }

    // -------------------------------------------------------------------------
    // Handle connection info
    // -------------------------------------------------------------------------
    private fun handleConnectionInfo(info: WifiP2pInfo) {
        scope.launch(Dispatchers.IO) {
            if (!info.groupFormed) {
                listener.onConnectionStatusChanged(false)
                return@launch
            }
            val isOwner = info.isGroupOwner
            val host = info.groupOwnerAddress?.hostAddress ?: return@launch
            listener.onConnectionStatusChanged(true)
            listener.onGroupOwnerAvailable(host, isOwner)
        }
    }
}
