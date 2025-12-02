<!-- Use this file to provide workspace-specific custom instructions to Copilot. For more details, visit https://code.visualstudio.com/docs/copilot/copilot-customization#_use-a-githubcopilotinstructionsmd-file -->

# Screen Monitor - Development Guidelines

This is an Android Kotlin project for NSFW detection using TensorFlow Lite.

## Technology Stack
- **Language**: Kotlin
- **Framework**: Android SDK 26+
- **ML**: TensorFlow Lite (CPU)
- **Architecture**: Service + Coroutines
- **UI**: Traditional Android Views (no Compose)

## Key Components

### ScreenCaptureService.kt
- Handles MediaProjection for screen capture
- Runs frame capture at 2-5 FPS
- Processes frames with NsfwClassifier
- Updates OverlayView with results

### NsfwClassifier.kt
- Loads TFLite model from assets
- Performs inference on Dispatchers.Default
- Returns BoundingBox detections
- Supports GPU delegate if available

### OverlayView.kt
- Custom View for WindowManager overlay
- Draws blurred regions
- Draws red bounding boxes
- Responsive to detection updates

## Development Tips

1. **Testing on Device**: Connect via USB, run `./gradlew installDebug`
2. **Debugging**: Use Android Studio or `adb logcat`
3. **Model Updates**: Replace nsfw_model.tflite in assets/
4. **Performance**: Adjust FPS and model size for optimal performance
5. **Permissions**: Handle runtime permissions for API 26+

## Important Notes
- Model must be in `app/src/main/assets/nsfw_model.tflite`
- Input size should match NsfwClassifier (224x224)
- Service runs as foreground service with notification
- Overlay requires SYSTEM_ALERT_WINDOW permission
