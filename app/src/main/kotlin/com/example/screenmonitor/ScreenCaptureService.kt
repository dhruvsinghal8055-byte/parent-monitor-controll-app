package com.example.screenmonitor

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class ScreenCaptureService : Service() {
    
    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var overlayView: OverlayView? = null
    private var windowManager: WindowManager? = null
    private var nsfwClassifier: NsfwClassifier? = null
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var captureJob: Job? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastCaptureTime = 0L
    
    companion object {
        const val ACTION_START = "com.example.screenmonitor.ACTION_START"
        const val ACTION_STOP = "com.example.screenmonitor.ACTION_STOP"
        var SERVICE_RUNNING = false
        
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "screen_monitor_channel"
        private const val FPS = 3
        private const val FRAME_INTERVAL_MS = 1000L / FPS
        private const val TAG = "ScreenCaptureService"
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "✅ Service onCreate called")
        try {
            createNotificationChannel()
            windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            nsfwClassifier = NsfwClassifier(this)
            Log.d(TAG, "✅ Service initialized successfully")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in onCreate: ${e.message}", e)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "📊 onStartCommand called with action: ${intent?.action}")
        val action = intent?.action

        return when (action) {
            ACTION_START -> {
                try {
                    Log.d(TAG, "🚀 Starting foreground service...")
                    startForeground(NOTIFICATION_ID, createNotification())
                    SERVICE_RUNNING = true
                    MainActivity.SERVICE_RUNNING = true
                    Log.d(TAG, "✅ Foreground service started")

                    // Launch coroutine to create MediaProjection after a small delay
                    serviceScope.launch {
                        delay(100)
                        Log.d(TAG, "✅ Delay completed")
                        createMediaProjectionSafely()
                    }
                    START_STICKY
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error in ACTION_START: ${e.message}", e)
                    e.printStackTrace()
                    SERVICE_RUNNING = false
                    MainActivity.SERVICE_RUNNING = false
                    stopSelf()
                    START_STICKY
                }
            }

            ACTION_STOP -> {
                Log.d(TAG, "⏹️ ACTION_STOP received")
                try {
                    stopCapture()
                    SERVICE_RUNNING = false
                    MainActivity.SERVICE_RUNNING = false
                    Log.d(TAG, "✅ SERVICE_RUNNING set to false")
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    Log.d(TAG, "✅ Foreground service stopped")
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error in ACTION_STOP: ${e.message}", e)
                }
                stopSelf()
                Log.d(TAG, "✅ Service stopping")
                START_NOT_STICKY
            }

            else -> {
                Log.d(TAG, "📍 Unknown action received")
                START_STICKY
            }
        }
    }

    private fun createMediaProjectionSafely() {
        try {
            Log.d(TAG, "🚀 Creating MediaProjection...")
            val projectionData = MainActivity.pendingProjectionData
            val projectionResultCode = MainActivity.pendingProjectionResultCode

            if (projectionData != null && projectionResultCode != null) {
                Log.d(TAG, "✅ Projection data and resultCode are not null, proceeding...")
                val mediaProjectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) 
                    as MediaProjectionManager

                try {
                    val mediaProjection = mediaProjectionManager.getMediaProjection(
                        projectionResultCode, 
                        projectionData
                    )

                    if (mediaProjection != null) {
                        this.mediaProjection = mediaProjection
                        MainActivity.currentMediaProjection = mediaProjection
                        Log.d(TAG, "✅ MediaProjection created successfully")

                        startCapture()
                        Log.d(TAG, "✅ Capture started successfully")
                    } else {
                        Log.e(TAG, "❌ Failed to create MediaProjection - returned null")
                        SERVICE_RUNNING = false
                        MainActivity.SERVICE_RUNNING = false
                        stopSelf()
                    }
                } catch (e: SecurityException) {
                    Log.e(TAG, "❌ SecurityException creating MediaProjection: ${e.message}", e)
                    SERVICE_RUNNING = false
                    MainActivity.SERVICE_RUNNING = false
                    stopSelf()
                }
            } else {
                Log.e(TAG, "❌ Pending projection data or resultCode is null")
                SERVICE_RUNNING = false
                MainActivity.SERVICE_RUNNING = false
                stopSelf()
            }
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in createMediaProjectionSafely: ${e.message}", e)
            e.printStackTrace()
            SERVICE_RUNNING = false
            MainActivity.SERVICE_RUNNING = false
            stopSelf()
        }
    }

    private fun startCapture() {
        Log.d(TAG, "🚀 startCapture called")
        try {
            val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
            val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
            
            val width = display?.width ?: 1080
            val height = display?.height ?: 2340
            val dpi = display?.refreshRate?.toInt() ?: 60
            
            Log.d(TAG, "📊 Display info: ${width}x${height} @ ${dpi}dpi")

            imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            Log.d(TAG, "✅ ImageReader created")
            
            // Register callback BEFORE creating virtual display
            mediaProjection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() {
                    Log.d(TAG, "📱 MediaProjection stopped")
                    stopCapture()
                }
            }, null)
            Log.d(TAG, "✅ MediaProjection callback registered")
            
            virtualDisplay = mediaProjection?.createVirtualDisplay(
                "ScreenCapture",
                width, 
                height,
                dpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader?.surface,
                null,
                null
            )
            
            if (virtualDisplay != null) {
                Log.d(TAG, "✅ Virtual display created")
            } else {
                Log.e(TAG, "❌ Failed to create virtual display")
                return
            }

            overlayView = OverlayView(this)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
                },
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
                PixelFormat.TRANSLUCENT
            )
            
            try {
                windowManager?.addView(overlayView, params)
                Log.d(TAG, "✅ Overlay view added")
            } catch (e: Exception) {
                Log.w(TAG, "⚠️ Could not add overlay view (permission may be denied): ${e.message}")
            }

            startFrameCapture()
            Log.d(TAG, "✅ Frame capture started")
            
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error in startCapture: ${e.message}", e)
            e.printStackTrace()
        }
    }

    private fun startFrameCapture() {
        Log.d(TAG, "🚀 Starting frame capture loop at ${FPS} FPS...")
        captureJob = serviceScope.launch {
            var frameCount = 0
            while (isActive && imageReader != null) {
                try {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastCaptureTime >= FRAME_INTERVAL_MS) {
                        lastCaptureTime = currentTime
                        
                        val image = imageReader?.acquireLatestImage()
                        if (image != null) {
                            try {
                                val bitmap = imageToBitmap(image)
                                if (bitmap != null) {
                                    frameCount++
                                    
                                    val result = nsfwClassifier?.detectNsfw(bitmap)
                                    if (result != null) {
                                        handler.post {
                                            overlayView?.updateDetections(result)
                                        }
                                    }
                                    bitmap.recycle()
                                    
                                    if (frameCount % 30 == 0) {
                                        Log.d(TAG, "📊 Processed $frameCount frames")
                                    }
                                }
                            } finally {
                                image.close()
                            }
                        }
                    }
                    delay(50)
                } catch (e: Exception) {
                    Log.e(TAG, "❌ Error in frame capture loop: ${e.message}", e)
                }
            }
        }
    }

    private fun imageToBitmap(image: android.media.Image): Bitmap? {
        return try {
            val planes = image.planes
            val buffer = planes[0].buffer
            val pixelStride = planes[0].pixelStride
            val width = image.width
            val height = image.height
            val rowPadding = planes[0].rowStride - pixelStride * width
            
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(buffer)
            bitmap
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error converting image to bitmap: ${e.message}")
            null
        }
    }

    private fun stopCapture() {
        Log.d(TAG, "⏹️ stopCapture called")
        try {
            captureJob?.cancel()
            Log.d(TAG, "✅ Capture job cancelled")
            
            virtualDisplay?.release()
            virtualDisplay = null
            Log.d(TAG, "✅ Virtual display released")
            
            imageReader?.close()
            imageReader = null
            Log.d(TAG, "✅ ImageReader closed")
            
            try {
                overlayView?.let { 
                    windowManager?.removeView(it)
                    Log.d(TAG, "✅ Overlay view removed")
                }
            } catch (e: Exception) {
                Log.e(TAG, "⚠️ Error removing overlay view: ${e.message}")
            }
            overlayView = null
            
            mediaProjection?.stop()
            mediaProjection = null
            Log.d(TAG, "✅ MediaProjection stopped")
            
            try {
                nsfwClassifier?.close()
            } catch (e: Exception) {
                Log.e(TAG, "⚠️ Error closing classifier: ${e.message}")
            }
            nsfwClassifier = null
            Log.d(TAG, "✅ NSFW classifier closed")
            
            Log.d(TAG, "✅ Capture stopped completely")
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error stopping capture: ${e.message}", e)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Screen Monitor")
            .setContentText("Monitoring for NSFW content...")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Screen Monitor",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
            Log.d(TAG, "✅ Notification channel created")
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "📱 Service onDestroy called")
        stopCapture()
        serviceScope.cancel()
    }
}