# Screen Monitor - NSFW Detection App

## Overview
A lightweight Android Kotlin app that runs in the background and continuously monitors the screen for NSFW content using TensorFlow Lite. When detected, the app blurs the region and draws a red bounding box overlay.

## Features
- ✅ **Background Monitoring**: Runs as a foreground service with MediaProjection
- ✅ **Frame Capture**: 2-5 FPS screen capture (configurable)
- ✅ **NSFW Detection**: TFLite model inference on CPU
- ✅ **Live Overlay**: Full-screen transparent overlay with blur + red boxes
- ✅ **Lightweight**: No Jetpack Compose, minimal dependencies
- ✅ **Async Processing**: Kotlin Coroutines for non-blocking inference
- ✅ **Simple UI**: Start/Stop controls in MainActivity

## Architecture

### Core Components
1. **MainActivity.kt** - UI for starting/stopping monitoring
2. **ScreenCaptureService.kt** - Foreground service handling MediaProjection & frame capture
3. **NsfwClassifier.kt** - TFLite model inference
4. **OverlayView.kt** - WindowManager overlay drawing blur + red boxes
5. **DetectionResult.kt** - Data class for detection results

### Dependencies
- Kotlin Coroutines for async operations
- TensorFlow Lite (CPU + optional GPU delegate)
- Android Framework (MediaProjection, WindowManager)
- AndroidX AppCompat

## Requirements
- **API Level**: 26+ (Android 8.0+)
- **TFLite Model**: `nsfw_model.tflite` placed in `app/src/main/assets/`
- **Permissions**: 
  - `SYSTEM_ALERT_WINDOW` (overlay)
  - `FOREGROUND_SERVICE` (background service)
  - `POST_NOTIFICATIONS` (notifications)

## Setup Instructions

### 1. Add TFLite Model
Place your NSFW detection model at:
```
app/src/main/assets/nsfw_model.tflite
```

Recommended: 224x224 input, 2-class output (not_nsfw, nsfw)

### 2. Build & Deploy
```bash
# Clone/sync project
cd parent\ monitor\ controll\ app

# Build release APK
./gradlew assembleRelease

# Build debug APK
./gradlew assembleDebug

# Install to device
./gradlew installDebug
```

### 3. Runtime Permissions
The app requires:
- **Display over other apps** - Enable in Settings > Apps > Screen Monitor > Permissions
- **Notifications** - Grant on Android 13+

### 4. Usage
1. Launch the app
2. Grant MediaProjection permission (shows system dialog)
3. Tap **Start Monitoring**
4. NSFW regions will be blurred with red boxes overlay
5. Tap **Stop Monitoring** to disable

## Configuration

### Adjust FPS
Edit `ScreenCaptureService.kt`:
```kotlin
private const val FPS = 3 // Change to 2-5
private const val FRAME_INTERVAL_MS = 1000L / FPS
```

### Adjust Blur Radius
Edit `OverlayView.kt`:
```kotlin
private val blurPaint = Paint().apply {
    maskFilter = BlurMaskFilter(25f, BlurMaskFilter.Blur.NORMAL) // Increase radius
}
```

### Adjust Detection Threshold
Edit `NsfwClassifier.kt`:
```kotlin
if (nsfwConfidence > 0.5f) { // Lower = more sensitive
```

### Model Input Size
Edit `NsfwClassifier.kt`:
```kotlin
private val modelInputSize = 224 // Match your model
```

## Performance Notes
- Frame capture at 3 FPS = ~333ms per frame
- TFLite inference on CPU: ~50-200ms (depends on model)
- Overlay rendering: minimal overhead
- Memory: ~50-100MB typical

## Troubleshooting

### App crashes on start
- Check if `nsfw_model.tflite` exists in assets
- Verify model input size matches code (224x224)
- Check logcat: `adb logcat | grep screenmonitor`

### Overlay not showing
- Enable "Display over other apps" in Settings
- Check WindowManager permissions in manifest

### Frame capture is slow
- Reduce FPS in code
- Reduce model input size (e.g., 128x128)
- Use GPU delegate if available

### High CPU usage
- Reduce FPS (increase capture interval)
- Use smaller model
- Enable GPU acceleration

## File Structure
```
app/
├── src/main/
│   ├── kotlin/com/example/screenmonitor/
│   │   ├── MainActivity.kt
│   │   ├── ScreenCaptureService.kt
│   │   ├── NsfwClassifier.kt
│   │   ├── OverlayView.kt
│   │   └── DetectionResult.kt
│   ├── res/
│   │   ├── layout/activity_main.xml
│   │   ├── values/strings.xml
│   │   ├── values/themes.xml
│   │   └── (other resources)
│   ├── assets/
│   │   └── nsfw_model.tflite
│   └── AndroidManifest.xml
├── build.gradle.kts
└── proguard-rules.pro
```

## License
MIT

## Author
Generated with Android Kotlin best practices

---

**Note**: Ensure compliance with local laws regarding screen monitoring and content detection.
