package com.example.screenmonitor

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class NsfwClassifier(context: Context) {
    private var interpreter: Interpreter? = null
    private val modelInputSize = 224
    private val numThreads = 4
    private val TAG = "NsfwClassifier"
    
    init {
        try {
            Log.d(TAG, "🚀 Initializing NsfwClassifier...")
            Log.d(TAG, "Loading model from assets: nsfw_model.tflite")
            val modelBuffer = loadModelFile(context, "nsfw_model.tflite")
            Log.d(TAG, "✅ Model buffer loaded successfully")
            
            val options = Interpreter.Options().apply {
                setNumThreads(numThreads)
                Log.d(TAG, "Set threads to: $numThreads")
            }
            interpreter = Interpreter(modelBuffer, options)
            Log.d(TAG, "✅ TensorFlow Lite interpreter initialized successfully")
        } catch (e: java.io.FileNotFoundException) {
            Log.e(TAG, "❌ FATAL: Model file not found! Path: app/src/main/assets/nsfw_model.tflite", e)
        } catch (e: Exception) {
            Log.e(TAG, "❌ Error initializing classifier: ${e.message}", e)
            e.printStackTrace()
        }
    }

    private fun loadModelFile(context: Context, modelName: String): MappedByteBuffer {
        try {
            val assetFileDescriptor = context.assets.openFd(modelName)
            Log.d(TAG, "Asset file descriptor opened for $modelName")
            val fileInputStream = assetFileDescriptor.createInputStream()
            val fileChannel = fileInputStream.channel
            val startOffset = assetFileDescriptor.startOffset
            val declaredLength = assetFileDescriptor.declaredLength
            Log.d(TAG, "Model size: $declaredLength bytes")
            return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
        } catch (e: Exception) {
            Log.e(TAG, "Error loading model file: $modelName", e)
            throw e
        }
    }

    suspend fun detectNsfw(bitmap: Bitmap): DetectionResult = withContext(Dispatchers.Default) {
        if (interpreter == null) {
            return@withContext DetectionResult()
        }

        try {
            // Resize bitmap to model input size
            val resizedBitmap = Bitmap.createScaledBitmap(bitmap, modelInputSize, modelInputSize, true)
            
            // Convert bitmap to ByteBuffer
            val inputBuffer = ByteBuffer.allocateDirect(1 * modelInputSize * modelInputSize * 3 * 4)
            inputBuffer.order(ByteOrder.nativeOrder())
            
            val pixels = IntArray(modelInputSize * modelInputSize)
            resizedBitmap.getPixels(pixels, 0, modelInputSize, 0, 0, modelInputSize, modelInputSize)
            
            // Normalize pixels to [-1, 1] range (MobileNet preprocessing)
            for (pixel in pixels) {
                val r = ((pixel shr 16) and 0xFF) / 255.0f
                val g = ((pixel shr 8) and 0xFF) / 255.0f
                val b = (pixel and 0xFF) / 255.0f
                
                // Normalize using ImageNet statistics
                val normR = (r - 0.485f) / 0.229f
                val normG = (g - 0.456f) / 0.224f
                val normB = (b - 0.406f) / 0.225f
                
                inputBuffer.putFloat(normR)
                inputBuffer.putFloat(normG)
                inputBuffer.putFloat(normB)
            }
            inputBuffer.rewind()
            
            // Prepare output buffer (2 classes: [not_nsfw, nsfw])
            val outputBuffer = Array(1) { FloatArray(2) }
            
            // Run inference
            interpreter?.run(inputBuffer, outputBuffer)
            
            val nsfwConfidence = outputBuffer[0][1] // NSFW probability
            
            // If confidence > 0.5, create bounding boxes
            val boxes = mutableListOf<BoundingBox>()
            if (nsfwConfidence > 0.5f) {
                // Create multiple bounding boxes to cover detected regions
                boxes.add(
                    BoundingBox(
                        left = 0.1f,
                        top = 0.1f,
                        right = 0.9f,
                        bottom = 0.9f,
                        confidence = nsfwConfidence
                    )
                )
            }
            
            DetectionResult(
                boxes = boxes,
                hasDetection = boxes.isNotEmpty()
            )
        } catch (e: Exception) {
            e.printStackTrace()
            DetectionResult()
        }
    }

    fun close() {
        interpreter?.close()
        interpreter = null
    }
}
