package com.yourname.rorak.ui

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.yourname.rorak.R
import com.yourname.rorak.databinding.ActivityMainBinding
import com.yourname.rorak.models.SafetyState
import com.yourname.rorak.services.RorakService
import com.yourname.rorak.ui.viewmodel.RorakViewModel
import com.yourname.rorak.utils.DebugConfig
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    // use ViewModelProvider to avoid requiring the activity-ktx delegate
    private val viewModel: RorakViewModel by lazy {
        ViewModelProvider(this)[RorakViewModel::class.java]
    }

    private var service: RorakService? = null
    private var bound = false

    private val serviceConnection = object : ServiceConnection {

        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val b = binder as? RorakService.LocalBinder ?: return
            service = b.getService()
            bound = true

            // Observe service connection status
            service?.connectionStatus?.observe(this@MainActivity, Observer { status ->
                binding.textConnection.text = status
            })

            // Observe debug logs
            service?.debugPackets?.observe(this@MainActivity, Observer { list ->
                if (DebugConfig.loggingEnabled) {
                    binding.debugContainer.visibility = View.VISIBLE
                    binding.textDebug.text = list.joinToString("\n")
                } else {
                    binding.debugContainer.visibility = View.GONE
                }
            })
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            bound = false
            service = null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ------------------------ UI Button Navigation ------------------------
        binding.buttonNearby.setOnClickListener {
            startActivity(Intent(this, NearbyActivity::class.java))
        }

        binding.buttonSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        // ------------------------ Start Foreground Service ------------------------
        val serviceIntent = Intent(this, RorakService::class.java)

        // Android O (8.0) and later requires startForegroundService
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            startService(serviceIntent)
        }

        bindService(serviceIntent, serviceConnection, Context.BIND_AUTO_CREATE)

        // ------------------------ Collect Safety State ------------------------
        lifecycleScope.launch {
            viewModel.safetyState.collectLatest { state ->
                updateSafetyCircle(state)
            }
        }

        // ------------------------ Collect Nearby Vehicles ------------------------
        lifecycleScope.launch {
            viewModel.vehicles.collectLatest { list ->
                binding.textVehiclesCount.text = list.size.toString()

                val nearest = list.minByOrNull { it.distance }

                binding.textNearestDistance.text =
                    if (nearest != null && nearest.distance < Double.MAX_VALUE)
                        "${nearest.distance.roundToInt()} m"
                    else
                        "--"
            }
        }
    }

    // ------------------------------- UI Updates -------------------------------

    private fun updateSafetyCircle(state: SafetyState) {
        when (state) {
            SafetyState.GREEN -> {
                binding.safetyCircle.setBackgroundResource(R.drawable.bg_safety_circle_green)
                binding.textSafetyState.text = "SAFE"
            }
            SafetyState.YELLOW -> {
                binding.safetyCircle.setBackgroundResource(R.drawable.bg_safety_circle_yellow)
                binding.textSafetyState.text = "CAUTION"
            }
            SafetyState.RED -> {
                binding.safetyCircle.setBackgroundResource(R.drawable.bg_safety_circle_red)
                binding.textSafetyState.text = "DANGER"
            }
        }
    }

    // ----------------------------- Cleanup -----------------------------

    override fun onDestroy() {
        super.onDestroy()
        if (bound) {
            unbindService(serviceConnection)
            bound = false
        }
    }
}
