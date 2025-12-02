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
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

class ScreenCaptureService : Service() {
    companion object {
        private const val NOTIFICATION_ID = 1
        private const val CHANNEL_ID = "screen_monitor_channel"
        private const val FPS = 3 // 3 FPS (capture every ~333ms)
        private const val FRAME_INTERVAL_MS = 1000L / FPS
    }

    private var mediaProjection: MediaProjection? = null
    private var imageReader: ImageReader? = null
    private var overlayView: OverlayView? = null
    private var windowManager: WindowManager? = null
    private var nsfwClassifier: NsfwClassifier? = null
    private val serviceScope = CoroutineScope(Dispatchers.Default + Job())
    private var captureJob: Job? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastCaptureTime = 0L

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        nsfwClassifier = NsfwClassifier(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        
        return when (action) {
            ACTION_START -> {
                val mediaProjection = intent.getParcelableExtra<MediaProjection>(EXTRA_MEDIA_PROJECTION)
                if (mediaProjection != null) {
                    this.mediaProjection = mediaProjection
                    startCapture()
                    startForeground(NOTIFICATION_ID, createNotification())
                    SERVICE_RUNNING = true
                }
                START_STICKY
            }
            ACTION_STOP -> {
                stopCapture()
                SERVICE_RUNNING = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                START_NOT_STICKY
            }
            else -> START_STICKY
        }
    }

    private fun startCapture() {
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
        
        val width = display?.width ?: 1080
        val height = display?.height ?: 2340

        imageReader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
        mediaProjection?.createVirtualDisplay(
            "ScreenCapture",
            width, height,
            display?.refreshRate?.toInt() ?: 60,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            imageReader?.surface,
            null,
            null
        )

        // Setup overlay
        overlayView = OverlayView(this)
        val params = WindowManager.LayoutParams().apply {
            type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_SYSTEM_OVERLAY
            }
            format = PixelFormat.TRANSLUCENT
            flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
        }
        windowManager?.addView(overlayView, params)

        startFrameCapture()
    }

    private fun startFrameCapture() {
        captureJob = serviceScope.launch {
            while (true) {
                try {
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastCaptureTime >= FRAME_INTERVAL_MS) {
                        lastCaptureTime = currentTime
                        
                        val image = imageReader?.acquireLatestImage()
                        if (image != null) {
                            val bitmap = imageToBitmap(image)
                            image.close()
                            
                            if (bitmap != null) {
                                val result = nsfwClassifier?.detectNsfw(bitmap)
                                if (result != null) {
                                    handler.post {
                                        overlayView?.updateDetections(result)
                                    }
                                }
                                bitmap.recycle()
                            }
                        }
                    }
                    kotlinx.coroutines.delay(50) // Small delay to prevent CPU spinning
                } catch (e: Exception) {
                    e.printStackTrace()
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
            val rowPadding = planes[0].rowPadding
            val bitmap = Bitmap.createBitmap(width + rowPadding / pixelStride, height, Bitmap.Config.ARGB_8888)
            bitmap.copyPixelsFromBuffer(buffer)
            
            // Crop to actual dimensions if needed
            if (rowPadding > 0) {
                Bitmap.createBitmap(bitmap, 0, 0, width, height)
            } else {
                bitmap
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun stopCapture() {
        captureJob?.cancel()
        imageReader?.close()
        imageReader = null
        
        overlayView?.let { windowManager?.removeView(it) }
        overlayView = null
        
        mediaProjection?.stop()
        mediaProjection = null
        
        nsfwClassifier?.close()
        nsfwClassifier = null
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
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        stopCapture()
        serviceScope.cancel()
    }

    companion object {
        const val ACTION_START = "com.example.screenmonitor.START"
        const val ACTION_STOP = "com.example.screenmonitor.STOP"
        const val EXTRA_MEDIA_PROJECTION = "media_projection"
        var SERVICE_RUNNING = false
    }
}
