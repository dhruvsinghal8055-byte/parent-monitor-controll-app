# 📋 Development Checklist & Deployment Guide

## ✅ Pre-Development Checklist

### **Environment Setup**
- [ ] Android Studio installed (Arctic Fox or newer)
- [ ] Android SDK 26-34 installed
- [ ] Gradle 8.1+ configured
- [ ] Java 11+ JDK installed
- [ ] Git configured locally

### **Project Setup**
- [ ] Repository cloned/synced
- [ ] Project opens in Android Studio without errors
- [ ] Gradle sync completes successfully
- [ ] All dependencies resolved

### **Model Preparation**
- [ ] NSFW detection TFLite model obtained
- [ ] Model input size known (usually 224x224)
- [ ] Model output format confirmed (2 classes)
- [ ] File placed at: `app/src/main/assets/nsfw_model.tflite`

---

## 🔨 Build & Test Checklist

### **Debug Build**
- [ ] Run: `./gradlew clean assembleDebug`
- [ ] Build completes without errors
- [ ] APK generated at: `app/build/outputs/apk/debug/app-debug.apk`
- [ ] APK size reasonable (~50-150MB with model)

### **Device/Emulator Setup**
- [ ] Android device connected via USB OR emulator running
- [ ] Developer Mode enabled (if device)
- [ ] USB debugging enabled (if device)
- [ ] Minimum API 26 running

### **Installation**
- [ ] Run: `./gradlew installDebug`
- [ ] Installation completes successfully
- [ ] App appears in launcher
- [ ] Can launch without crashing

### **Permission Testing**
- [ ] Grant MediaProjection permission (system dialog)
- [ ] Grant notifications permission (Settings)
- [ ] Enable "Display over other apps" (Settings)
- [ ] No crashes on permission requests

---

## 🧪 Functional Testing Checklist

### **UI Testing**
- [ ] Start button is clickable
- [ ] Stop button is clickable
- [ ] UI displays correctly at different screen sizes
- [ ] No visual glitches

### **Service Testing**
- [ ] "Start Monitoring" launches service
- [ ] Foreground notification appears
- [ ] "Stop Monitoring" stops service
- [ ] No crashes during start/stop

### **Frame Capture Testing**
- [ ] Screen frames are captured (check via logcat)
- [ ] Frame rate is ~3 FPS (adjustable)
- [ ] No UI freezing during capture
- [ ] Memory usage stable (~50-100MB)

### **Detection Testing**
- [ ] Model loads successfully
- [ ] Inference completes without errors
- [ ] Detection results returned (check logcat)
- [ ] Inference time reasonable (~50-200ms)

### **Overlay Testing**
- [ ] Overlay appears on screen when detection happens
- [ ] Red bounding boxes visible
- [ ] Blur effect visible
- [ ] Overlay is transparent (can see behind it)
- [ ] Overlay disappears when no detection
- [ ] Multiple boxes handled correctly

### **Performance Testing**
- [ ] CPU usage: 5-15% (normal)
- [ ] Memory: 50-100MB (stable)
- [ ] Battery drain: acceptable
- [ ] No visible lag or stuttering
- [ ] Frame rate maintains 3 FPS

---

## 🔧 Configuration Tuning Checklist

### **Performance Optimization**
- [ ] Adjust FPS if needed (edit ScreenCaptureService.kt)
  - Current: 3 FPS
  - Options: 2-5 FPS
- [ ] Adjust blur radius if needed (edit OverlayView.kt)
  - Current: 25f
  - Range: 10-50
- [ ] Adjust detection threshold (edit NsfwClassifier.kt)
  - Current: 0.5f (50% confidence)
  - Options: 0.3-0.8f
- [ ] Adjust model input size if using different model
  - Current: 224x224
  - Common: 128, 160, 224, 256

### **Advanced Tuning**
- [ ] Enable GPU acceleration (if device supports)
- [ ] Increase thread count (if CPU allows)
- [ ] Reduce model input size (if acceptable accuracy)
- [ ] Profile with Android Profiler (CPU, Memory)

---

## 📤 Release Build Checklist

### **Pre-Release**
- [ ] All tests passing
- [ ] No crashes or exceptions
- [ ] Performance acceptable
- [ ] All features working

### **Build Optimization**
- [ ] Run: `./gradlew assembleRelease`
- [ ] APK signed with keystore
- [ ] ProGuard rules applied
- [ ] Debug symbols stripped

### **Release APK Verification**
- [ ] APK generated: `app/build/outputs/apk/release/app-release.apk`
- [ ] Smaller size than debug APK
- [ ] Installs on device
- [ ] All features functional
- [ ] Performance verified

---

## 🚀 Production Deployment Checklist

### **Before Deployment**
- [ ] Version code incremented (build.gradle.kts)
- [ ] Version name updated (e.g., "1.0.0")
- [ ] Release notes prepared
- [ ] Changelog updated

### **Testing Before Release**
- [ ] Full device testing
- [ ] Multiple device types tested
- [ ] Different Android versions (26+)
- [ ] Different screen sizes

### **Distribution**
- [ ] APK signed with production key
- [ ] Uploaded to app store (if applicable)
- [ ] Documentation updated
- [ ] Changelog published

### **Post-Deployment**
- [ ] Monitor crash reports
- [ ] Check user feedback
- [ ] Monitor performance metrics
- [ ] Plan next update

---

## 🐛 Debugging Checklist

### **Logcat Monitoring**
```bash
# Monitor app logs in real-time
adb logcat | grep screenmonitor

# Save logs to file
adb logcat > logs.txt

# Clear logcat
adb logcat -c
```

### **Common Issues & Solutions**
- [ ] Model not loading?
  - Check: File exists at `app/src/main/assets/nsfw_model.tflite`
  - Check: File is readable
  - Check: Model size < device storage

- [ ] Inference crashing?
  - Check: Model input size matches code (224x224)
  - Check: Model output format (2 classes)
  - Check: Normalization values correct

- [ ] Overlay not showing?
  - Check: "Display over other apps" permission granted
  - Check: SYSTEM_ALERT_WINDOW permission in manifest
  - Check: No exceptions in logcat

- [ ] High CPU usage?
  - Check: FPS setting (reduce if >3)
  - Check: Model size (use smaller model)
  - Check: Thread count (reduce if high)

### **Profiling**
- [ ] Use Android Profiler → CPU graph
- [ ] Monitor Memory → Heap size
- [ ] Check Network → None (offline app)
- [ ] Monitor Battery → Drain rate

---

## 📝 Git Workflow Checklist

### **Local Development**
- [ ] Create feature branch: `git checkout -b feature/your-feature`
- [ ] Make changes to code
- [ ] Test changes locally
- [ ] Commit with meaningful message: `git commit -m "Description"`

### **Before Pushing**
- [ ] Run tests: `./gradlew test`
- [ ] Check code: `./gradlew lint`
- [ ] No uncommitted changes: `git status`
- [ ] Commits are clean: `git log --oneline`

### **Version Control**
- [ ] Commit messages follow convention
- [ ] Large files not committed (check .gitignore)
- [ ] .gradle/ not tracked
- [ ] build/ not tracked
- [ ] .idea/ not tracked

---

## 🔐 Security Checklist

### **Code Security**
- [ ] No hardcoded credentials
- [ ] No API keys in code
- [ ] No debug logging in production
- [ ] ProGuard obfuscation enabled

### **Permissions**
- [ ] Only required permissions requested
- [ ] Runtime permissions handled properly
- [ ] No permission misuse
- [ ] User informed of permissions

### **Data Privacy**
- [ ] No screen data stored locally
- [ ] No captured frames logged
- [ ] No sensitive data in logs
- [ ] Privacy policy prepared (if needed)

---

## 📊 Final Verification Checklist

### **Code Quality**
- [ ] No syntax errors
- [ ] No compilation warnings
- [ ] All imports used
- [ ] No dead code
- [ ] Proper error handling

### **Performance**
- [ ] Frame rate: 2-5 FPS ✓
- [ ] Inference time: 50-200ms ✓
- [ ] Memory: 50-100MB ✓
- [ ] CPU: 5-15% ✓
- [ ] Battery: acceptable ✓

### **Features**
- [ ] Screen capture working ✓
- [ ] Model inference working ✓
- [ ] Detection working ✓
- [ ] Overlay rendering working ✓
- [ ] Service lifecycle working ✓

### **Documentation**
- [ ] README.md complete ✓
- [ ] QUICKSTART.md complete ✓
- [ ] MODEL_SETUP.md complete ✓
- [ ] Code comments added ✓
- [ ] Git history clean ✓

### **Deployment Readiness**
- [ ] All items checked ✓
- [ ] Ready for production ✓
- [ ] Backup created ✓
- [ ] Release notes prepared ✓

---

## 🎯 Deployment Steps

### **Step 1: Prepare**
```bash
cd "/Users/dxd/parent monitor controll app"
git status  # Ensure clean
git log --oneline -5  # Check history
```

### **Step 2: Build Release**
```bash
./gradlew clean
./gradlew assembleRelease
# APK at: app/build/outputs/apk/release/app-release.apk
```

### **Step 3: Test**
```bash
./gradlew installRelease
# Test on actual device/emulator
```

### **Step 4: Deploy**
```bash
# Upload to Play Store or distribute APK
# Monitor crash reports and feedback
```

### **Step 5: Monitor**
```bash
# Check logcat on production devices
# Monitor user feedback
# Track performance metrics
```

---

## 📞 Quick Reference

### **Essential Commands**
```bash
# Build
./gradlew assembleDebug          # Debug APK
./gradlew assembleRelease        # Release APK

# Test
./gradlew test                   # Run tests
./gradlew installDebug           # Install debug
./gradlew installRelease         # Install release

# Clean
./gradlew clean                  # Clean build
./gradlew cleanBuildCache        # Clear cache

# Git
git add -A                       # Stage all
git commit -m "message"          # Commit
git push origin main             # Push to remote
git log --oneline                # View history
```

### **Useful ADB Commands**
```bash
adb devices                      # List devices
adb shell pm list packages       # List apps
adb logcat                       # View logs
adb push file device_path        # Send file
adb pull device_path file        # Get file
adb shell screencap -p /sdcard/screen.png  # Screenshot
```

---

## ✨ Success Criteria

✅ **All items checked** = Project ready for production

Your Android NSFW detection app is production-ready when:
1. All build checks pass
2. All functional tests pass
3. Performance metrics acceptable
4. Documentation complete
5. Git history clean
6. Security verified

---

**Status: Ready for Deployment** 🚀
