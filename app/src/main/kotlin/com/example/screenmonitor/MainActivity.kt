package com.example.screenmonitor

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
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
        // Store MediaProjection for passing to service
        var currentMediaProjection: android.media.projection.MediaProjection? = null
        // Store intent data for deferred MediaProjection creation
        var pendingProjectionData: Intent? = null
        var pendingProjectionResultCode: Int? = null
        private const val TAG = "MainActivity"

        // Add SERVICE_RUNNING variable
        var SERVICE_RUNNING = false

        // Add missing REQUEST_CODE_SCREEN_CAPTURE constant
        const val REQUEST_CODE_SCREEN_CAPTURE = 100
    }

    private var mediaProjectionManager: MediaProjectionManager? = null
    private var isMonitoring = false
    private val handler = Handler(Looper.getMainLooper())
    private val buttonUpdateRunnable = object : Runnable {
        override fun run() {
            updateButtonStates()
            // Update every 500ms to catch state changes
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "✅ onCreate called")
        
        try {
            Log.d(TAG, "Setting content view...")
            setContentView(R.layout.activity_main)
            Log.d(TAG, "✅ Content view set")

            Log.d(TAG, "Getting MediaProjectionManager...")
            mediaProjectionManager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            Log.d(TAG, "✅ MediaProjectionManager obtained")

            Log.d(TAG, "Finding buttons...")
            val startBtn = findViewById<Button>(R.id.btn_start)
            val stopBtn = findViewById<Button>(R.id.btn_stop)
            Log.d(TAG, "✅ Buttons found")

            if (startBtn == null) {
                Log.e(TAG, "❌ btn_start button not found!")
                Toast.makeText(this, "ERROR: Start button not found in layout", Toast.LENGTH_LONG).show()
                return
            }
            if (stopBtn == null) {
                Log.e(TAG, "❌ btn_stop button not found!")
                Toast.makeText(this, "ERROR: Stop button not found in layout", Toast.LENGTH_LONG).show()
                return
            }

            startBtn.setOnClickListener {
                Log.d(TAG, "▶️ Start button clicked")
                if (!isMonitoring) {
                    requestPermissionsAndStart()
                }
            }

            stopBtn.setOnClickListener {
                Log.d(TAG, "⏹️ Stop button clicked")
                if (isMonitoring) {
                    stopMonitoring()
                }
            }

            updateButtonStates()
            Log.d(TAG, "✅ onCreate completed successfully")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ FATAL ERROR in onCreate: ${e.message}", e)
            e.printStackTrace()
            Toast.makeText(this, "Fatal error: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun requestPermissionsAndStart() {
        // Step 1: Request POST_NOTIFICATIONS permission for Android 13+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS")
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf("android.permission.POST_NOTIFICATIONS"),
                    REQUEST_POST_NOTIFICATIONS
                )
                return
            }
        }

        // Step 2: Request MediaProjection permission (screen capture)
        // Note: SYSTEM_ALERT_WINDOW permission is handled by the system when we add the overlay view
        requestMediaProjection()
    }

    private fun requestMediaProjection() {
        val intent = mediaProjectionManager?.createScreenCaptureIntent()
        if (intent != null) {
            startActivityForResult(intent, REQUEST_MEDIA_PROJECTION)
        } else {
            Toast.makeText(this, "Failed to create screen capture intent", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)

        Log.d(TAG, "📥 onActivityResult called with requestCode: $requestCode, resultCode: $resultCode")

        if (requestCode == REQUEST_MEDIA_PROJECTION) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                Log.d(TAG, "✅ Screen capture permission granted")
                Log.d(TAG, "🚀 Storing projection data for service...")
                // IMPORTANT: Only store the data - do NOT create MediaProjection here!
                // The service must create it after starting as a foreground service
                pendingProjectionData = data
                pendingProjectionResultCode = resultCode

                Log.d(TAG, "🚀 Starting ScreenCaptureService as foreground service...")
                val intent = Intent(this, ScreenCaptureService::class.java).apply {
                    action = ScreenCaptureService.ACTION_START
                }

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent)
                        Log.d(TAG, "✅ startForegroundService called")
                    } else {
                        @Suppress("DEPRECATION")
                        startService(intent)
                        Log.d(TAG, "✅ startService called")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error starting service: ${e.message}", e)
                    Toast.makeText(this, "Error starting service: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } else {
                Log.e(TAG, "❌ Screen capture permission denied or data is null")
                Toast.makeText(this, "Screen capture permission denied", Toast.LENGTH_SHORT).show()
            }
        } else if (requestCode == REQUEST_OVERLAY_PERMISSION) {
            // Handle the result of the overlay permission request
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                if (Settings.canDrawOverlays(this)) {
                    Log.d(TAG, "✅ Overlay permission granted")
                    // Permission granted, proceed with the action that requires it
                    requestMediaProjection()
                } else {
                    Log.e(TAG, "❌ Overlay permission denied")
                    Toast.makeText(this, "Overlay permission is required for this app to function.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        
        if (requestCode == REQUEST_POST_NOTIFICATIONS) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Notification permission granted, proceed to MediaProjection
                requestMediaProjection()
            } else {
                Toast.makeText(
                    this,
                    "Notification permission denied. App may not show notifications.",
                    Toast.LENGTH_SHORT
                ).show()
                // Still allow to proceed without notification permission
                requestMediaProjection()
            }
        }
    }


    private fun stopMonitoring() {
        val intent = Intent(this, ScreenCaptureService::class.java).apply {
            action = ScreenCaptureService.ACTION_STOP
        }
        startService(intent)
        
        isMonitoring = false
        SERVICE_RUNNING = false // Update SERVICE_RUNNING status
        Log.d(TAG, "Service stop requested")
        updateButtonStates()
        Toast.makeText(this, "Monitoring stopped", Toast.LENGTH_SHORT).show()
    }

    private fun updateButtonStates() {
        try {
            val startBtn = findViewById<Button>(R.id.btn_start)
            val stopBtn = findViewById<Button>(R.id.btn_stop)
            
            if (startBtn != null && stopBtn != null) {
                val isRunning = ScreenCaptureService.SERVICE_RUNNING
                Log.d(TAG, "Updating button states: SERVICE_RUNNING=$isRunning")
                
                startBtn.isEnabled = !isRunning
                stopBtn.isEnabled = isRunning
                
                // Update visual appearance
                startBtn.alpha = if (isRunning) 0.5f else 1.0f
                stopBtn.alpha = if (isRunning) 1.0f else 0.5f
                
                Log.d(TAG, "✅ Button states updated: Start enabled=${!isRunning}, Stop enabled=$isRunning")
            } else {
                Log.e(TAG, "❌ Cannot update button states: buttons are null")
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error updating button states: ${e.message}", e)
        }
    }

    private fun checkAndRequestPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf("android.permission.POST_NOTIFICATIONS"),
                    REQUEST_POST_NOTIFICATIONS
                )
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, REQUEST_OVERLAY_PERMISSION)
        }
    }

    override fun onResume() {
        super.onResume()
        Log.d(TAG, "onResume called, starting button state updates")
        updateButtonStates()
        // Start periodic updates
        handler.postDelayed(buttonUpdateRunnable, 500)
    }

    override fun onPause() {
        super.onPause()
        Log.d(TAG, "onPause called, stopping button state updates")
        // Stop periodic updates
        handler.removeCallbacks(buttonUpdateRunnable)
    }
}
