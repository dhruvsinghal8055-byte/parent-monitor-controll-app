# TFLite Model Setup Guide

## 📌 Model Requirements

The app expects a TensorFlow Lite model file at:
```
app/src/main/assets/nsfw_model.tflite
```

### Input Specification
- **Shape**: `[1, 224, 224, 3]` (batch=1, width=224, height=224, channels=RGB)
- **Type**: `FLOAT32`
- **Normalization**: ImageNet statistics
  - R: (R - 0.485) / 0.229
  - G: (G - 0.456) / 0.224
  - B: (B - 0.406) / 0.225

### Output Specification
- **Shape**: `[1, 2]` (batch=1, 2 classes)
- **Type**: `FLOAT32`
- **Classes**: `[not_nsfw_probability, nsfw_probability]`

---

## 🔍 Recommended Models

### Option 1: MobileNetV2 (Recommended)
- **Size**: ~9MB
- **Latency**: 50-100ms (mobile CPU)
- **Accuracy**: ~90-95%
- **Source**: TensorFlow Model Zoo

```bash
# Example download (if available)
# wget https://storage.googleapis.com/download.tensorflow.org/models/.../model.tflite
# mv model.tflite app/src/main/assets/nsfw_model.tflite
```

### Option 2: EfficientNet-Lite
- **Size**: ~5-15MB
- **Latency**: 100-200ms
- **Accuracy**: ~92-96%

### Option 3: SqueezeNet
- **Size**: ~3-5MB
- **Latency**: 30-50ms
- **Accuracy**: ~88-92%

---

## 📥 How to Add Your Model

### Step 1: Obtain TFLite Model
Either download from:
- TensorFlow Hub: https://tfhub.dev/
- TensorFlow Model Zoo
- Hugging Face Models with TFLite export
- Train your own model and export to TFLite

### Step 2: Create Assets Directory (if needed)
```bash
mkdir -p app/src/main/assets
```

### Step 3: Copy Model File
```bash
cp /path/to/your/model.tflite app/src/main/assets/nsfw_model.tflite
```

### Step 4: Verify
```bash
# Check file exists
ls -lh app/src/main/assets/nsfw_model.tflite

# Should show: -rw-r--r-- ... nsfw_model.tflite
```

---

## 🔧 Adjust Code for Your Model

If your model has different specifications, update `NsfwClassifier.kt`:

### Different Input Size
```kotlin
// Change from:
private val modelInputSize = 224

// To your model's size, e.g.:
private val modelInputSize = 160
```

### Different Output Format
If your model outputs different class counts:
```kotlin
// Modify output buffer:
val outputBuffer = Array(1) { FloatArray(2) } // Change 2 to your class count

// Adjust confidence extraction:
val nsfwConfidence = outputBuffer[0][1] // Change index if needed
```

### Different Normalization
If your model uses different normalization:
```kotlin
// Modify in NsfwClassifier.kt's detectNsfw() method:
val normR = (r - 0.485f) / 0.229f  // Change these values
val normG = (g - 0.456f) / 0.224f
val normB = (b - 0.406f) / 0.225f

// Or for no normalization:
val normR = r
val normG = g
val normB = b
```

---

## 🧪 Testing Your Model

### Verify Model File
```bash
# Check if TFLite file is valid
file app/src/main/assets/nsfw_model.tflite

# Output should show: data (TensorFlow Lite format)
```

### Check Model Info
```bash
# Use TensorFlow Lite Interpreter CLI (if available)
tflite_convert --help  # Requires TensorFlow tools installed
```

### Build & Test
```bash
# Build debug APK
./gradlew assembleDebug

# Install to device
./gradlew installDebug

# Check logcat for errors
adb logcat | grep -i nsfw
```

---

## 📊 Performance Optimization

### Reduce Model Size
- Quantize to INT8 (3-4x smaller, 5-10% accuracy loss)
- Use MobileNet/EfficientNet-Lite
- Prune unused layers

### Reduce Input Size
```kotlin
// Smaller input = faster inference
private val modelInputSize = 160  // Instead of 224
```

### Enable GPU Acceleration
Already supported in code via:
```kotlin
val compatibilityList = CompatibilityList()
if (compatibilityList.isDelegateSupportedOnThisDevice) {
    addDelegate(compatibilityList.bestOptionsForThisDevice)
}
```

### Multi-Threading
```kotlin
// Already configured for 4 threads:
setNumThreads(numThreads)  // Change to 2-4 for balance
```

---

## 🐛 Troubleshooting

### "Model file not found"
- Verify file at: `app/src/main/assets/nsfw_model.tflite`
- Check file size: should be > 1MB
- Rebuild APK: `./gradlew clean assembleDebug`

### "Inference crashes or gives garbage output"
- Check input size matches model expectation
- Verify normalization values
- Check output buffer size matches model output
- Inspect logcat for TFLite error messages

### "Model is too slow"
- Use smaller input size
- Use smaller/faster model
- Enable GPU delegate
- Reduce FPS in ScreenCaptureService

### "Accuracy is poor"
- Use larger/better model
- Verify input preprocessing is correct
- Check if model is quantized (may lose accuracy)
- Retrain model with your dataset

---

## 📚 Useful Resources

- **TensorFlow Lite Guide**: https://www.tensorflow.org/lite/guide
- **Model Zoo**: https://github.com/tensorflow/models
- **Hugging Face**: https://huggingface.co/models?library=tflite
- **Conversion Guide**: https://www.tensorflow.org/lite/convert

---

## ✅ Checklist

- [ ] Model file placed in `app/src/main/assets/nsfw_model.tflite`
- [ ] Input size verified (usually 224x224)
- [ ] Output format confirmed (2 classes)
- [ ] Code updated if needed (input size, normalization, output index)
- [ ] APK built and tested on device
- [ ] Detection working correctly

---

Once complete, the app will automatically load and use the model at startup!
