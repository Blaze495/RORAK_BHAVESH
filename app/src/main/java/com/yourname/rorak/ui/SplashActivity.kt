package com.yourname.rorak.ui

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.yourname.rorak.databinding.ActivitySplashBinding

class SplashActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySplashBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Simple splash delay; in production prefer a more robust approach.
        binding.root.postDelayed({
            startActivity(Intent(this, PermissionsActivity::class.java))
            finish()
        }, 1200L)
    }
}

