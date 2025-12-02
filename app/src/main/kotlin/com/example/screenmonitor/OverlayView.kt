package com.example.screenmonitor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.Rect
import android.view.View

class OverlayView(context: Context) : View(context) {
    private var detectionResult: DetectionResult = DetectionResult()
    private val boxPaint = Paint().apply {
        color = Color.RED
        style = Paint.Style.STROKE
        strokeWidth = 4f
        isAntiAlias = true
    }
    
    private val blurPaint = Paint().apply {
        isAntiAlias = true
        maskFilter = BlurMaskFilter(25f, BlurMaskFilter.Blur.NORMAL)
    }

    fun updateDetections(result: DetectionResult) {
        this.detectionResult = result
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // Clear canvas
        canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)

        if (!detectionResult.hasDetection) {
            return
        }

        val screenWidth = width.toFloat()
        val screenHeight = height.toFloat()

        // Draw blur and boxes for each detection
        for (box in detectionResult.boxes) {
            val left = (box.left * screenWidth).toInt()
            val top = (box.top * screenHeight).toInt()
            val right = (box.right * screenWidth).toInt()
            val bottom = (box.bottom * screenHeight).toInt()

            // Draw blurred rectangle
            drawBlurredBox(canvas, left, top, right, bottom)

            // Draw red bounding box
            canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), boxPaint)
        }
    }

    private fun drawBlurredBox(canvas: Canvas, left: Int, top: Int, right: Int, bottom: Int) {
        val width = right - left
        val height = bottom - top
        
        if (width <= 0 || height <= 0) return

        try {
            // Create a temporary bitmap for blurring
            val tempBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val tempCanvas = Canvas(tempBitmap)
            
            // Draw semi-transparent black rectangle
            tempCanvas.drawColor(Color.argb(180, 0, 0, 0), PorterDuff.Mode.SRC)
            
            // Draw blurred semi-transparent overlay
            canvas.drawBitmap(tempBitmap, left.toFloat(), top.toFloat(), blurPaint)
            tempBitmap.recycle()
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: just draw a semi-transparent rectangle
            canvas.drawRect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat(), 
                Paint().apply { color = Color.argb(150, 0, 0, 0) })
        }
    }
}
