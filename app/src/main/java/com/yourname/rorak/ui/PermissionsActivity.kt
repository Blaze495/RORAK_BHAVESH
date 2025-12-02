package com.yourname.rorak.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.yourname.rorak.databinding.ActivityPermissionsBinding
import com.yourname.rorak.utils.PermissionUtils

class PermissionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPermissionsBinding

    private val requestPermissionsLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
            if (hasAllRequiredPermissions()) {
                goToMain()
            } else {
                binding.textStatus.text = "Permissions denied. App may not function correctly."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityPermissionsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.buttonGrant.setOnClickListener {
            requestPermissionsLauncher.launch(PermissionUtils.requiredPermissions())
        }

        // Auto proceed if already granted
        if (hasAllRequiredPermissions()) {
            goToMain()
        }
    }

    private fun hasAllRequiredPermissions(): Boolean {
        val perms = PermissionUtils.requiredPermissions()
        return perms.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun goToMain() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
