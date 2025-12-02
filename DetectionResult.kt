package com.example.screenmonitor

data class BoundingBox(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val confidence: Float
)

data class DetectionResult(
    val timestamp: Long = System.currentTimeMillis(),
    val boxes: List<BoundingBox> = emptyList(),
    val hasDetection: Boolean = boxes.isNotEmpty()
)
