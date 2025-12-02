package com.yourname.rorak.ui

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.yourname.rorak.databinding.ActivitySettingsBinding
import com.yourname.rorak.utils.DebugConfig

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Load saved settings
        binding.switchSound.isChecked = DebugConfig.soundEnabled
        binding.switchVibration.isChecked = DebugConfig.vibrationEnabled
        binding.switchLogging.isChecked = DebugConfig.loggingEnabled
        binding.editPacketInterval.setText(DebugConfig.packetIntervalMs.toString())

        // Listeners
        binding.switchSound.setOnCheckedChangeListener { _, isChecked ->
            DebugConfig.soundEnabled = isChecked
        }

        binding.switchVibration.setOnCheckedChangeListener { _, isChecked ->
            DebugConfig.vibrationEnabled = isChecked
        }

        binding.switchLogging.setOnCheckedChangeListener { _, isChecked ->
            DebugConfig.loggingEnabled = isChecked
        }

        binding.buttonApply.setOnClickListener {
            val text = binding.editPacketInterval.text.toString()
            val ms = text.toLongOrNull() ?: 300L
            DebugConfig.packetIntervalMs = ms
            finish()
        }
    }
}
