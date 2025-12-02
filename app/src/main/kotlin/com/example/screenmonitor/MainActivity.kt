package com.example.screenmonitor

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    companion object {
        private const val REQUEST_MEDIA_PROJECTION = 100
        private const val REQUEST_OVERLAY_PERMISSION = 101
        private const val REQUEST_POST_NOTIFICATIONS = 102
        private const val PERMISSION_OVERLAY = "android.permission.SYSTEM_ALERT_WINDOW"
    }

    private var mediaProjectionManager: MediaProjectionManager? = null
    private var isMonitoring = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        mediaProjectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val startBtn = findViewById<Button>(R.id.btn_start)
        val stopBtn = findViewById<Button>(R.id.btn_stop)

        startBtn.setOnClickListener {
            if (!isMonitoring) {
                requestPermissionsAndStart()
            }
        }

        stopBtn.setOnClickListener {
            if (isMonitoring) {
                stopMonitoring()
            }
        }

        updateButtonStates()
    }

    private fun requestPermissionsAndStart() {
        val permissionsNeeded = mutableListOf<String>()

        // Check SYSTEM_ALERT_WINDOW
        if (!canDrawOverlays()) {
            Toast.makeText(this, "Please enable 'Display over other apps' permission in Settings", Toast.LENGTH_LONG).show()
            return
        }

        // Check POST_NOTIFICATIONS for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED
            ) {
                permissionsNeeded.add("android.permission.POST_NOTIFICATIONS")
            }
        }

        if (permissionsNeeded.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, permissionsNeeded.toTypedArray(), REQUEST_POST_NOTIFICATIONS)
        } else {
            requestMediaProjection()
        }
    }

    private fun canDrawOverlays(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val appOps = getSystemService(APP_OPS_SERVICE)
            val packageName = packageName
            
            try {
                val method = appOps?.javaClass?.getMethod(
                    "checkOpNoThrow",
                    Int::class.java, Int::class.java, String::class.java
                )
                val op = android.provider.Settings.Secure.getInt(
                    contentResolver,
                    android.provider.Settings.Secure.LEGACY_RESTORE_ALLOWED, 0
                )
                method?.invoke(appOps, 24, android.os.Binder.getCallingUid(), packageName) as Int == 0
            } catch (e: Exception) {
                true // Assume permission granted if we can't check
            }
        } else {
            true
        }
    }

    private fun requestMediaProjection() {
        startActivityForResult(
            mediaProjectionManager?.createScreenCaptureIntent(),
            REQUEST_MEDIA_PROJECTION
        )
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == REQUEST_MEDIA_PROJECTION) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                val mediaProjection = mediaProjectionManager?.getMediaProjection(resultCode, data)
                if (mediaProjection != null) {
                    startMonitoring(mediaProjection)
                } else {
                    Toast.makeText(this, "Failed to get MediaProjection", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Permission denied", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        if (requestCode == REQUEST_POST_NOTIFICATIONS) {
            requestMediaProjection()
        }
    }

    private fun startMonitoring(mediaProjection: android.media.projection.MediaProjection) {
        val intent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_START
            putExtra(ScreenCaptureService.EXTRA_MEDIA_PROJECTION, mediaProjection)
        }
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            @Suppress("DEPRECATION")
            startService(intent)
        }
        
        isMonitoring = true
        updateButtonStates()
        Toast.makeText(this, "Monitoring started", Toast.LENGTH_SHORT).show()
    }

    private fun stopMonitoring() {
        val intent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        }
        startService(intent)
        
        isMonitoring = false
        updateButtonStates()
        Toast.makeText(this, "Monitoring stopped", Toast.LENGTH_SHORT).show()
    }

    private fun updateButtonStates() {
        findViewById<Button>(R.id.btn_start).isEnabled = !ScreenCaptureService.SERVICE_RUNNING
        findViewById<Button>(R.id.btn_stop).isEnabled = ScreenCaptureService.SERVICE_RUNNING
    }

    override fun onResume() {
        super.onResume()
        updateButtonStates()
    }
}
