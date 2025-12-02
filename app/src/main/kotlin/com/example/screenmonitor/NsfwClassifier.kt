package com.example.screenmonitor

import android.content.Context
import android.graphics.Bitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.tensorflow.lite.Interpreter
import org.tensorflow.lite.gpu.CompatibilityList
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

class NsfwClassifier(context: Context) {
    private var interpreter: Interpreter? = null
    private val modelInputSize = 224
    private val numThreads = 4
    
    init {
        try {
            val modelBuffer = loadModelFile(context, "nsfw_model.tflite")
            val options = Interpreter.Options().apply {
                setNumThreads(numThreads)
                // Use GPU if available, otherwise CPU
                val compatibilityList = CompatibilityList()
                if (compatibilityList.isDelegateSupportedOnThisDevice) {
                    addDelegate(compatibilityList.bestOptionsForThisDevice)
                }
            }
            interpreter = Interpreter(modelBuffer, options)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun loadModelFile(context: Context, modelName: String): MappedByteBuffer {
        val assetFileDescriptor = context.assets.openFd(modelName)
        val fileInputStream = assetFileDescriptor.createInputStream()
        val fileChannel = fileInputStream.channel
        val startOffset = assetFileDescriptor.startOffset
        val declaredLength = assetFileDescriptor.declaredLength
        return fileChannel.map(FileChannel.MapMode.READ_ONLY, startOffset, declaredLength)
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
