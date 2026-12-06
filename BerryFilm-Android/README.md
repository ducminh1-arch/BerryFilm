# BerryFilm Android (`DIGI-CAM 2000`)

Native Kotlin + Jetpack Compose + OpenGL ES 2.0/3.0 + CameraX Y2K retro camera, photo/video filter studio, and Life4Cuts (`인생네컷`) photobooth app.

- **Package ID:** `com.berryfilm.app`
- **Min SDK:** 24 (Android 7.0)
- **Target / Compile SDK:** 36
- **Version:** `1.0` (`versionCode = 1`)
- **Privacy:** 100% offline processing — no `INTERNET` permission, no analytics, no telemetry.

---

## Build, Test & Install

Run all commands from `BerryFilm-Android/` (Windows PowerShell):

### 1. Run Unit Tests
```powershell
.\gradlew.bat testDebugUnitTest
```

### 2. Build Debug APK & Install to Connected Device
```powershell
.\gradlew.bat assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

### 3. Build Release APK (R8 Minified + Resource Shrunk)
By default, `assembleRelease` falls back to the debug signing key if no release keystore is configured so local verification builds work out of the box.

To sign with a production release keystore, provide the following in `local.properties` (git-ignored) or as environment variables:
- `BERRYFILM_KEYSTORE_PATH`
- `BERRYFILM_KEYSTORE_PASSWORD`
- `BERRYFILM_KEY_ALIAS`
- `BERRYFILM_KEY_PASSWORD`

Then run:
```powershell
.\gradlew.bat assembleRelease
```
Output APK: `app\build\outputs\apk\release\app-release.apk`

---

## Architecture Overview

- `com.berryfilm.core`: Presets (`Presets`), 7 deterministic 3D LUT generators (`Lut3DGenerator`), shader uniforms (`ShaderParams`), and PCM audio synthesis (`AudioSynth`).
- `com.berryfilm.gl`: OpenGL ES renderer (`CameraRenderer`), GLSL shaders (`GLShaderUtil`), texture/GLSurfaceView host (`CameraTextureView`), offscreen FBO photo capture, and Y2K `'98` date stamp compositor.
- `com.berryfilm.camera`: CameraX lifecycle & `Preview` + automatic `ImageAnalysis` (`RGBA_8888`) fallback for `INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY` HALs (`CameraXManager`).
- `com.berryfilm.video`: GPU-filtered MP4 recording via `MediaCodec` (`H.264/AVC`) + optional `AudioRecord` (`AAC`) + `MediaMuxer` (`FilteredVideoRecorder`).
- `com.berryfilm.audio`: Low-latency `AudioTrack` (`MODE_STATIC`) playback (`SoundEngine`) and tactile haptics (`HapticsHelper`).
- `com.berryfilm.data`: MediaStore persistence (`Pictures/BerryFilm` & `Movies/BerryFilm`) and in-session gallery state (`MediaStoreRepository`).
- `com.berryfilm.ui`: Jetpack Compose UI (`CameraScreen`, `CameraComponents`, `AdjustSheet`, `PhotoboothSheet`, `PreviewGallerySheets`).

---

## Definition of Done (A13)

- [x] **Camera & Fallback:** Live CameraX preview with `Preview` OES `SurfaceTexture` and automatic `ImageAnalysis` fallback on `LEGACY` Camera2 devices, plus clean Demo Mode fallback if camera permission is denied.
- [x] **7 Film Presets & Live Shaders:** `berry98`, `tokyo2000`, `fuji_velvet`, `milk_dream`, `bw_noir`, `cyber_y2k`, and `golden_hour` with real-time 3D LUTs, dynamic grain, bloom, vignette, exposure, warmth, and 4 light-leak modes.
- [x] **Main UI & Adjust Modal:** Pastel-retro header (`4:3` / `1:1` / `9:16`, `'98` date-stamp toggle, flip, video mode, upload), viewfinder HUD, preset carousel, tactile control deck, and 6-slider Adjust sheet.
- [x] **Photo Capture & `'98` Date Stamp:** Offscreen FBO capture at exact target resolutions (`1080x1440`, `1080x1080`, `1080x1920`), Y-flip correction, optional orange monospace date stamp, MediaStore export, and synthesized shutter + film-wind audio.
- [x] **Life4Cuts (`인생네컷`) Photobooth:** Automated 4-shot countdown sequence (`1000 ms` countdown, `1200 ms` inter-shot delay), 6 pastel/studio themes, `strip_4` and `grid_2x2` layouts, custom Hangul/sticker footer, and HD MediaStore saving.
- [x] **Filtered Video Recording:** Armed red shutter, `● mm:ss` HUD timer, locked secondary controls (`35%` alpha), filtered GPU MP4 recording (with silent fallback if `RECORD_AUDIO` is denied), no date stamp in video, and Preview playback.
- [x] **Accessibility, Font Scaling & Release Hygiene:** TalkBack `contentDescription` on all icon-only controls, 130% font-scale-safe layout, zero `INTERNET` permission in merged manifest, R8 minification + resource shrinking, and passing unit tests.
