# BerryFilm iOS (`DIGI-CAM 2000`)

Native Swift + SwiftUI + AVFoundation + Metal Y2K retro camera, photo/video filter studio, and Life4Cuts (`인생네컷`) photobooth app.

- **Bundle ID:** `com.berryfilm.app`
- **Deployment Target:** `iOS 15.0`
- **Swift Version:** `5.0` (`BerryFilmCore` package tools version `5.9`)
- **Version:** `1.0` (`CURRENT_PROJECT_VERSION = 1`)
- **Privacy:** 100% offline — no network calls, no analytics, no WebView/Capacitor/JS.

---

## Build & Test (macOS / Xcode)

From `BerryFilm-iOS/`:

### 1. Generate the Xcode Project
```bash
xcodegen generate
```

### 2. Run Pure-Swift Core Golden Tests
```bash
cd Packages/BerryFilmCore
swift test
```

### 3. Build for iOS Simulator (Unsigned)
```bash
xcodebuild \
  -project BerryFilm.xcodeproj \
  -scheme BerryFilm \
  -destination 'generic/platform=iOS Simulator' \
  build \
  CODE_SIGNING_ALLOWED=NO
```

### 4. Run Unit & UI Screenshot Tests
```bash
xcodebuild \
  -project BerryFilm.xcodeproj \
  -scheme BerryFilm \
  -destination 'platform=iOS Simulator,name=iPhone 15' \
  test \
  CODE_SIGNING_ALLOWED=NO
```

---

## Architecture Overview

- `Packages/BerryFilmCore`: Pure Swift (`Foundation`-only) core module (`Presets`, `ShaderParams`, `LutGenerator`, `PhotoboothLayout`, `DateStamp`, `AudioSynth`) + `CoreGoldenTests`.
- `BerryFilm/Camera`: `CaptureSession` (`AVCaptureSession`, portrait orientation, front/back switch, dynamic audio capture, silent Demo Mode fallback) and `DemoScene` (`1280×960` animated studio portrait).
- `BerryFilm/Metal`: `Shaders.metal` (3D LUT, 9-tap bloom, contrast, 3 light leaks, `metal::precise::sin` grain, vignette, aspect-fill crop, front-only selfie mirroring) and `RenderEngine` (zero-copy `CVMetalTextureCache`, offscreen photo capture, pooled `CVPixelBuffer` video rendering).
- `BerryFilm/Render`: `VideoRecorder` (`AVAssetWriter` MP4 H.264/AAC at 30 fps, ~5 Mbps, live + synthetic clock).
- `BerryFilm/Audio`: `AudioEngine` (`AVAudioEngine` + `AVAudioPlayerNode` `.ambient` playback) and `HapticsHelper` (`UIImpactFeedbackGenerator`).
- `BerryFilm/Data`: `PhotoCompositor`, `PhotoboothComposer`, and `MediaLibrary` (session gallery + `.addOnly` Photos library saving).
- `BerryFilm/UI`: SwiftUI `CameraScreen`, `CameraComponents`, `AdjustSheet`, `PhotoboothSheet`, `PreviewGallerySheets`, `PhotoPicker`, `BerryFilmTheme`, and `BerryFilmStrings`.

---

## App Store Connect Privacy Disclosures

- **Privacy Manifest:** [PrivacyInfo.xcprivacy](BerryFilm/Resources/PrivacyInfo.xcprivacy)
  - `NSPrivacyTracking`: `false`
  - `NSPrivacyCollectedDataTypes`: `[]` (no user data is collected, stored off-device, or transmitted)
  - `NSPrivacyAccessedAPITypes`: `[]`
- **Permission Usage Strings (`Info.plist`):**
  - `NSCameraUsageDescription`: Camera access for live retro preview & capture (silently falls back to Demo Mode if denied).
  - `NSMicrophoneUsageDescription`: Microphone access requested only when starting video recording (silently records video-only if denied).
  - `NSPhotoLibraryAddUsageDescription`: Add-only Photos library access to save photos, photobooth strips, and MP4 videos.

---

## Definition of Done (A13)

- [x] **Live Filtered Viewfinder & Demo Mode:** All 7 presets, 6 live sliders, 3 light-leak modes, aspect-fill center crop, front-only selfie mirroring, and automatic Demo Mode fallback.
- [x] **Photo, Video, Upload, Photobooth, Gallery & Preview:** Full capture, MP4 recording (`H.264 + AAC`), `PHPickerViewController` upload flow, Life4Cuts (`인생네컷`) 4-shot studio, session gallery, and Photos library export.
- [x] **Audio & Haptics:** Synthesized 44.1 kHz shutter, film-wind, and countdown beeps + `UIImpactFeedbackGenerator` patterns matching A6/A8.
- [x] **Offline & Pure Native:** Zero WebView/Capacitor/JS, zero network code, `PrivacyInfo.xcprivacy` included, and golden unit tests + UI screenshot tests configured in CI.
- [x] **Accessibility & Responsive Layout:** Vietnamese VoiceOver labels, Dynamic Type scaling support, phone full-screen vs. iPad 440 pt centered card, and portrait lock.
