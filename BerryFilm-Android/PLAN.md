# BerryFilm — Native rewrite plan: Android (Kotlin + Jetpack Compose + CameraX + OpenGL ES)

Goal: convert the **BerryFilm** web/Capacitor app (plain JavaScript + WebGL, not React) into a native Android app. This file is meant to be given to Antigravity. It contains the full spec (Part A), the Android decisions (Part B) and ready-to-paste prompts for each phase.

## How to use

1. Create a new folder `BerryFilm-Android`. Inside it create `reference-web/` and copy from the old project: `public/js/` (all 6 files), `styles/main.css`, `index.html`, `package.json`, `capacitor.config.json`.
2. Put this file in the folder (e.g. `PLAN.md`) and open the folder in Antigravity.
3. Send **Prompt B0**, then **B1**. When a phase is finished and tested, send the next prompt (B2 → B7). Do not skip phases.
4. After each phase: build, run on a **real phone** (the camera and GPU filter cannot be judged on an emulator), and compare with the web app before continuing.

Phases: **B1** core logic + tests · **B2** camera + GPU filter pipeline · **B3** full UI + Adjust panel · **B4** photo, gallery, sounds, saving · **B5** Life4Cuts photobooth · **B6** video recording · **B7** polish and release.

---

## PART A — SHARED SPEC (identical for Android and iOS)

### A0. Context and rules for the agent

- **Existing app**: BerryFilm — "Korean Retro Cam & Life4Cuts Studio". It is **not React**: it is plain HTML/CSS/JavaScript built with Vite and wrapped by Capacitor (WebView). A live camera preview is processed by a **WebGL fragment shader** (3D colour LUT + bloom + grain + vignette + light leak), with photo capture, video recording, a 4-shot photobooth ("Life4Cuts") and a session gallery. App id `com.berryfilm.app`. UI language: Vietnamese (with Korean text in the photobooth).
- **Goal**: rebuild it as a **truly native** app. No WebView, no Capacitor, no JavaScript. The colour filter must run on the GPU in real time, like the web app.
- **Source of truth**: the web code, copied read-only into `reference-web/` (`public/js/*.js`, `styles/main.css`, `index.html`, `package.json`, `capacitor.config.json`). Behaviour must match it, except for the deliberate deviations in A11.
- **Rules**
  1. Never edit `reference-web/`. Read it whenever a detail is unclear. Copy Vietnamese UI strings from `index.html` / `app.js` **verbatim** into the string resources.
  2. Do not add features that are not in this spec. Do not remove any.
  3. Pure logic (LUT maths, presets, photobooth layout maths, date text, audio sample generation) lives in a "core" module with **no UI/camera imports** so it can be unit tested without a device.
  4. Work phase by phase (Part B/C). After each phase print: what was built, how to run it, which tests pass, what is left.
  5. If the spec conflicts with the reference code, stop and ask instead of guessing.
  6. The app works offline. **No network permission, no analytics.**

### A1. Features

1. Live camera viewfinder with real-time film look (GPU shader), front/back camera switch.
2. 7 colour presets (A4) and an "Adjust" panel with 6 sliders + light-leak type.
3. Aspect ratio button cycling 4:3 → 1:1 → 9:16.
4. Retro orange date stamp ("'26 11 25" style) shown on the viewfinder and burned into saved photos (toggle).
5. Single photo capture with shutter sound, haptics, flash animation, preview, save.
6. Video mode: record the filtered preview (with microphone audio if allowed) → preview → save.
7. Load a photo from the device to apply the filters (the app then edits that still instead of the camera).
8. Life4Cuts photobooth: 4 automatic shots with 3-2-1 countdown, composed into a pastel strip or 2×2 grid with title, sticker and date; save the result.
9. Gallery of this session's photos/videos (2-column grid).
10. If the camera is unavailable or permission is denied → **demo mode**: a drawn sample portrait scene is used as the video source and a "● SAMPLE MODE (DEMO)" badge is drawn on it (important for simulators and emulators).

### A2. Screen layout (single main screen + 4 modal sheets)

Main screen = a "camera device" card, max width 440, centred; on phones (≤ 480 wide) it fills the screen with no border/radius and background `#fdfafb`. Padding 18 (phones: 12/14/20/14), vertical gap 14. Top to bottom:

1. **Header**: left = 🍓 + "BerryFilm" (bold, 1.15rem) + pink tag "DIGI-CAM 2000"; right = five 38×38 buttons (radius 12, white 80%, 1 px border): ratio pill (text "4:3", auto width), date-stamp toggle (text `'98`, active by default, active = pink fill + white text), flip camera 🔄, video-mode 🎥, upload 📁.
2. **Viewfinder** (black, radius 20, shows the GPU output, aspect = current ratio) with a HUD overlay (padding 14/16): top row = badges "REC 60FPS" (pulsing live indicator), recording timer "● 00:00" (visible only while recording, red), live FPS badge "NN FPS"; centre = 44×44 reticle (1.5 px white 40% border, radius 8, thin cross); bottom row = badge "ISO 200 • F2.8" and the date text (orange monospace). Badges: black 45%, blur 8, white monospace 0.72rem, bold, padding 3/8, radius 6. A white **flash overlay** animates (350 ms) on every shutter.
3. **Preset carousel**: horizontal scroll, gap 8; each pill = colour dot (14, white border) + name (0.78rem bold) + Korean name (0.62rem secondary); active pill = white, pink border, lifted and scaled 1.03.
4. **Control deck**: GALLERY 🖼️ · big **shutter button** (76 outer, 50 inner; pink; in video mode the shutter turns red ("armed"); while recording it pulses red and the inner shape becomes a 30 px rounded square) · 4-CUTS 🎞️ · ADJUST ⚙️. While recording, all other buttons are dimmed (35%) and disabled.

Modal sheets (overlay `rgba(18,19,22,.6)` + blur 12; card white, radius 28, padding 22, max width 440, max height 90%, scrollable, header = title + circular ✕ button): **Photobooth**, **Adjust**, **Preview**, **Gallery**. Exact content in A4, A7, A8; copy the structure from `index.html`.

Design tokens: `--bg-main #f5edf0`, `--bg-dark #121316`, `--camera-body #fbf9fa`, `--camera-border #ebdce3`, `--primary-pink #ff85a1`, `--accent-peach #ffafcc`, `--accent-mint #bbf7d0`, `--accent-lilac #e9d5ff`, `--text-primary #2d2a32`, `--text-secondary #7e7a85`, `--date-orange #ff7828`, `--shutter-outer #ffd6e0`, `--shutter-inner #ff758f`, radius camera 32, radius LCD 20. Page background: radial gradient `#ffe5ec → #f0e6ef → #dbe4ee`. Primary button = linear gradient 135° `#ff85a1 → #ff506e`, white bold 0.95rem, radius 16, padding 14, pink shadow. Read `reference-web/styles/main.css` for all remaining spacing, shadows and animations.

Fonts: **Outfit** (300–700) for UI — bundle the open-source font files (the web app loaded it from Google Fonts; there is no network now). Korean text and emoji use the system fonts (they cover Hangul and emoji). Monospace for badges and date.

### A3. Render pipeline (GPU) — port verbatim from `reference-web/public/js/webgl-engine.js`

One full-screen quad, one fragment pass. Input textures: the current video frame (or still image) and the 512×512 RGBA LUT texture (bilinear, clamp). Per pixel, in this order:

1. `col = frame.rgb * (1 + exposure)`; `col.r += warmth`; `col.b -= warmth`; `col.g += tint`; clamp 0..1.
2. 3D LUT lookup (64³ cube laid out as 8×8 tiles of 64×64 inside 512×512, manual trilinear along blue with the exact tile maths in the reference) and `col = mix(col, lut, lutIntensity)`.
3. If `bloom > 0`: 9-tap bloom of the **original frame** (offset `2.5 / resolution`, threshold 0.45, weights 0.09/0.12/0.09, 0.12/0.16/0.12, 0.09/0.12/0.09) added as `col += bloom * bloomIntensity * vec3(1.08, 1.02, 1.05)`.
4. Contrast `col = (col - 0.5) * contrast + 0.5`, clamp.
5. Light leak (types 1–3, procedural formulas in the reference) added as `col += leak * leakIntensity` when intensity > 0.
6. Film grain: `luma` mask `max(0.25, 1 - |luma - 0.5| * 1.8)`, noise `rand(uv * resolution * 0.5, time) - 0.5) * 2`, `col += n * grain * mask`. `time` increases by 0.016 per rendered frame. Use **high precision** floats for `rand` (the web shader used `mediump`, which makes the pattern unstable).
7. Vignette `smoothstep(0.75, 0.45, dist * (1 + vignette * 0.8))` multiplies colour.
8. Output `clamp(col, 0, 1)`.

Default parameters: `lutIntensity 1.0`, `contrast 1.04`, `tint 0.01`, `lightLeakType 0`, `lightLeakIntensity 0`. Choosing a preset overwrites `grain, bloom, vignette, exposure, warmth` with the preset's values (A4), and does not touch contrast/tint/leak.

`resolution` = size of the render target in pixels. Vertical flip must give an upright image.

### A4. Presets, parameters, sliders

Preset order (id → name / Korean / dot colour → grain, bloom, vignette, exposure, warmth). The LUT maths per preset is in `lut-generator.js` (`_applyPresetMath`, `_smoothCurve`); port it exactly, including the 512×512 table generation (`blockIndex = blockY*8 + blockX`, `r = (x%64)/63`, `g = (y%64)/63`, `b = blockIndex/63`, bytes = `round(clamp(v)*255)`, alpha 255).

| id | name | Korean | dot | grain | bloom | vignette | exposure | warmth |
|---|---|---|---|---|---|---|---|---|
| berry_pink | Berry Pink | 베리 핑크 | #ffb6c1 | 0.07 | 0.18 | 0.15 | 0.06 | 0.04 |
| y2k_digicam | Digi-Cam 2000 | 디카 2000 | #6ee7b7 | 0.05 | 0.22 | 0.22 | 0.08 | −0.05 |
| seoul_pastel | Seoul Mood | 서울 무드 | #c4b5fd | 0.06 | 0.16 | 0.12 | 0.05 | 0.02 |
| kodak_gold | Classic 35mm | 필름 골드 | #fcd34d | 0.12 | 0.14 | 0.30 | 0.02 | 0.15 |
| life4cuts_bw | Life4Cuts Mono | 인생네컷 흑백 | #9ca3af | 0.09 | 0.20 | 0.25 | 0.05 | 0.00 |
| summer_breeze | Summer Breeze | 청량 여름 | #38bdf8 | 0.06 | 0.15 | 0.18 | 0.07 | −0.04 |
| neutral | Original Clean | 원본 | #e2e8f0 | 0 | 0 | 0 | 0 | 0 |

Initial state: preset `berry_pink`, parameters = that preset's values.

Adjust sheet ("⚙️ Tinh chỉnh Hiệu ứng & Shader"): sliders (label as in `index.html`, value shown as `round(value*100)` plus `%` where marked):

| Slider | range | step | shown |
|---|---|---|---|
| Grain | 0 – 0.35 | 0.01 | % |
| Bloom | 0 – 0.5 | 0.01 | % |
| Vignette | 0 – 0.6 | 0.01 | % |
| Exposure | −0.3 – 0.3 | 0.01 | plain integer (value×100) |
| Warmth | −0.15 – 0.15 | 0.01 | plain integer (value×100) |
| Light-leak intensity | 0 – 0.8 | 0.02 | % |

plus a "Kiểu vệt sáng" picker: 0 none, 1 warm peach top-right corner, 2 magenta streak left, 3 golden horizon (labels in `index.html`). Opening the sheet syncs sliders to the current parameters. Slider changes apply live.

### A5. Camera, ratio, demo mode, uploaded photo

- Camera starts on the **front** camera, target about 1920×1080. Flip button switches front/back.
- Ratio button cycles `4:3 → 1:1 → 9:16`. These are **portrait** shapes: width : height = 3 : 4, 1 : 1, 9 : 16 (the web app labels the first one "4:3" but makes it taller than wide; keep the label and the shape).
- Output size (photos and photobooth shots): width 1080; height 1440 (4:3), 1080 (1:1), 1920 (9:16). The viewfinder shows the same shape.
- Demo mode: when the camera cannot start, render the sample scene from `camera-controller.js` (`_drawSampleScene`: pastel gradient, moving soft light, cartoon portrait, 🍓 hair clip, "● SAMPLE MODE (DEMO)" badge) at 1280×960, animated with time, as the frame source.
- Upload button opens the system image picker. The chosen image replaces the frame source (same path as demo mode: it becomes the still frame, filters stay live); photos taken afterwards use it.
- Camera permission denied or no camera → demo mode, no error dialog. Microphone permission is requested only when recording starts; if denied, record without sound.

### A6. Capture

- **Photo**: play shutter sound + haptic, flash animation, render the current frame at output size (A5) through the pipeline, burn the date stamp if enabled, encode JPEG quality 0.95, add an entry to the session gallery, open the Preview sheet (title "✨ Ảnh chụp BerryFilm", save button "💾 Lưu ảnh độ phân giải cao"), then 400 ms later play the film-wind sound.
- **Date stamp** (when the toggle is on): text from the current date as `'YY MM DD` (e.g. `'26 11 25`); bold monospace, size `max(22, round(width * 0.038))`, right/bottom aligned with padding `5%` of width and `4%` of height, fill `#ff7b25` with an orange glow (`rgba(255,120,40,0.85)`, blur 8). The same text is shown live on the viewfinder; toggling off hides it (opacity 0).
- **Video mode** (🎥 toggles photo/video; the shutter then starts/stops recording): record the **filtered** output (same ratio/size as the viewfinder) at 30 fps, about 5 Mbps, container MP4 (H.264 + AAC) on both platforms, microphone audio if permitted; timer badge updates every 0.5 s as `● mm:ss`; start haptic 30 ms; on stop → add a video entry (with duration) to the gallery, open the Preview sheet with a video player and the button "💾 Tải video về máy", play the film-wind sound. Other controls are locked during recording. The date stamp is **not** drawn into videos.
- **Haptics** (ms patterns): shutter [40,25,30]; beep [25], final beep [60]; preset change [20]; flip camera [25]; date toggle [15]; ratio [20]; video-mode toggle [20]; recording start [30].
- **Preview sheet**: image (or video player with controls), save button. Saving writes to the device photo library (album "BerryFilm" where the platform supports albums) and shows a short confirmation.
- **Gallery sheet** ("🖼️ Bộ sưu tập của bạn"): 2-column grid, cards 4:3 cover-cropped with a bottom info bar: photos show the preset id upper-cased, videos show `🎥 mm:ss`, plus a 💾 button that saves that item. Tap a card → Preview sheet. Empty state: "Chưa có ảnh nào được chụp." / "Hãy bấm nút chụp để lưu giữ khoảnh khắc phong cách BerryFilm!". The list is kept for the current session only (as in the web app).

### A7. Photobooth (Life4Cuts) — port from `photobooth.js`

Sheet "🎞️ Life4Cuts (인생네컷) Studio": strip preview (with a round countdown badge over it), theme picker, layout picker, title text field (default `인생네컷`; empty → default), sticker picker (🍓 🎀 ✨ 💖 📸 🌸), "⚡ Bắt đầu chụp 4 ảnh tự động", "💾 Tải ảnh Dải Photobooth (HD)". Opening the sheet renders the strip with placeholders; every change re-renders the preview (composed at width 900); the save button composes at width 1200 and saves JPEG 0.98.

Themes (bg / border / text / sub): peach_berry `#ffd1dc/#ffb3c1/#592938/#8c485c`; mint_cloud `#d8f3dc/#b7e4c7/#1b4332/#40916c`; lavender_mist `#e2d9f3/#cbb2fe/#3c2a63/#684d9f`; butter_vanilla `#fefae0/#faedcd/#5c4d28/#9c824a`; matte_charcoal `#1e2022/#2d3033/#f0f0f0/#a0a5aa`; pure_white `#ffffff/#eef0f2/#1e293b/#64748b`. Default theme peach_berry, default layout `strip_4`, subtitle `BERRYFILM STUDIO`, sticker 🍓, date stamp on.

**Sequence** (start button disabled while running): for shot 1..4: for count 3,2,1 → show the number, beep (880 Hz), wait 1000 ms; then show `📸 #n`, final beep (1760 Hz) + shutter sound + flash, capture the current filtered frame (output size A5) and re-render the strip; between shots (not after the 4th) play film wind and wait 1200 ms. When done hide the badge and re-enable the button.

**Composition maths** (width W = 1200 or 900):
- `strip_4`: margin 50, gap 35, photoW = W − 100, photoH = round(photoW × 0.72), footer 360, height = 100 + 4·photoH + 3·35 + 360. Photos stacked vertically at x = 50, y = 50 + i·(photoH + 35).
- `grid_2x2`: margin 45, gap 30, photoW = round((W − 90 − 30) / 2), photoH = round(photoW × 0.78), footer 260, height = 90 + 2·photoH + 30 + 260. Photos at (45 + col·(photoW+30), 45 + row·(photoH+30)).
- Background = theme bg; behind each photo a rectangle of theme border colour, 4 px larger on every side. Missing shots show a `#f3f4f6` placeholder with `Shot #n` (bold, `#9ca3af`, centred).
- Footer (centre X, centre Y of the footer area): sticker (48 px) at Y−60; title bold 44 px, letter-spacing 4, theme text colour, at Y−8; subtitle 600 20 px, letter-spacing 6, theme sub colour, at Y+36; date `'YY MM DD` in `#ff6b35` bold 24 px monospace at Y+74.
- Each shot is **aspect-fill cropped** into its slot (see A11.2).

### A8. Audio (synthesised, no audio files) and haptics — port from `audio-fx.js`

Generate PCM at 44.1 kHz. Exponential ramps follow `v(t) = v0 · (v1/v0)^(t/T)`. `osc` waveforms: triangle, sine, sawtooth.

| Sound | Recipe |
|---|---|
| Shutter | (1) triangle, freq 1400→120 Hz exp over 0.04 s, gain 0.7→0.001 exp over 0.045 s, length 0.05 s. (2) white noise 0.08 s × `exp(−i/(N·0.25))`, band-pass 2200 Hz Q 3 (peak gain 1), gain 0.9→0.01 exp over 0.07 s. (3) at t = 0.06 s: sine 800→80 Hz exp over 0.05 s, gain 0.5→0.001 over 0.06 s, length 0.07 s. Mix all three. |
| Film wind | starts 0.08 s after trigger; 5 clicks every 0.06 s (i = 0..4): sawtooth, freq `600 + 80·i` → 200 Hz exp over 0.025 s, gain 0.25→0.001 exp over 0.025 s, length 0.03 s. |
| Beep | sine; normal 880 Hz, 0.08 s; final 1760 Hz, 0.15 s; gain 0.3→0.001 exp over the duration. |
| Flash charge (defined in the web code but not used by any screen; implement, do not wire) | sine 200→3200 Hz exp over 0.6 s; gain 0.08 → 0.18 linear at 0.45 s → 0.001 exp at 0.65 s; length 0.65 s. |

Pre-generate the buffers once at start-up (pure functions in the core module) and play them with low latency. Respect the device silent switch/ringer normally.

### A9. Persistence

Nothing is persisted between launches (the web app stored nothing): no settings, no gallery. Saved photos/videos live in the device library.

### A10. Permissions

Camera, microphone (only when recording), photo-library add-only access. No location, no contacts, no network. Android storage: use MediaStore (no permission on Android 10+; `WRITE_EXTERNAL_STORAGE` with `maxSdkVersion="28"` only if minSdk < 29). iOS: usage strings for camera, microphone and "add photos" in Vietnamese (copy the meaning from the existing Capacitor `Info.plist`).

### A11. Deliberate deviations from the web app (bug fixes / platform fit)

1. **Aspect-fill instead of stretching.** The web shader draws the whole camera frame onto the output, so changing the ratio stretches the picture. Native must scale the frame uniformly and centre-crop (cover) to the output shape.
2. **Photobooth shots are cover-cropped.** The web composer squeezes a portrait capture into landscape slots (distorted). Native crops each shot to the slot's aspect, centred.
3. **Mirroring.** Mirror the live preview and the captured picture for the **front** camera only (selfie style); never mirror the back camera. (The web code toggles a flip flag on every press, so it ends up mirroring the wrong camera.)
4. **Fixed output size** (A5: width 1080) instead of "screen width × device pixel ratio capped at 1080 × 1920".
5. **Fonts bundled**; no Google Fonts download; **no INTERNET permission**.
6. **MP4 only** for video on both platforms (the web app produced webm on Android).
7. **Minimum OS**: Android minSdk 24; iOS 15.0 (the Capacitor project allowed older systems).
8. Camera frames are processed at the camera's native resolution and the pipeline stays at 30–60 fps on mid-range phones; if the device cannot keep up, lower the preview resolution rather than dropping the filter.

### A12. Golden tests (core module, tolerance ±1 per colour byte unless noted)

**LUT**: for each preset, `lutByte(r,g,b)` = bytes of `_applyPresetMath` followed by `round(clamp(v)*255)` for the input colours (inputs are 0..1 floats):

| preset | (0,0,0) | (1,1,1) | (.5,.5,.5) | (.8,.4,.3) | (.2,.6,.9) | (1,0,0) |
|---|---|---|---|---|---|---|
| berry_pink | 5/4/5 | 254/255/255 | 176/149/164 | 248/114/94 | 73/182/254 | 251/6/11 |
| y2k_digicam | 5/9/14 | 255/255/255 | 127/132/140 | 209/106/88 | 50/158/244 | 255/9/14 |
| seoul_pastel | 29/26/36 | 255/255/255 | 145/142/152 | 198/124/112 | 97/164/233 | 223/42/47 |
| kodak_gold | 8/5/0 | 255/255/224 | 153/139/106 | 232/113/59 | 71/165/208 | 255/5/0 |
| life4cuts_bw | 15/15/15 | 255/255/255 | 142/142/142 | 147/147/147 | 146/146/146 | 93/93/93 |
| summer_breeze | 0/15/31 | 255/255/255 | 126/154/181 | 206/117/105 | 49/180/255 | 255/5/10 |
| neutral | 0/0/0 | 255/255/255 | 128/128/128 | 204/102/77 | 51/153/230 | 255/0/0 |

Whole-table checks (informational; allow ±0.1 % because `pow`/`sin` may differ in the last bit): sum of all 1,048,576 bytes of the 512×512×4 buffer — berry_pink 184,989,657; y2k_digicam 172,944,787; seoul_pastel 181,967,658; kodak_gold 171,297,290; life4cuts_bw 178,824,255; summer_breeze 181,780,620; neutral 167,116,800. Buffer length is 1,048,576 and every alpha byte is 255.

**Photobooth sizes**: `strip_4` at W=1200 → photo 1100×792, canvas 1200×3733; at W=900 → photo 800×576, canvas 900×2869. `grid_2x2` at W=1200 → photo 540×421, canvas 1200×1222; at W=900 → photo 390×304, canvas 900×988.

**Date text**: 2026-11-25 → `'26 11 25`; 2026-01-05 → `'26 01 05`.

**Audio**: buffer lengths (44.1 kHz): shutter ≈ 0.13 s, film wind ≈ 0.35 s, beep 0.08 s / 0.15 s; every buffer has non-zero peak ≤ 1.0 and no NaN.

**Visual parity (manual)**: load the same still photo into the web app and the native app, select each preset with default sliders and compare screenshots side by side; colour, grain strength and vignette must look the same.

### A13. Definition of done (both platforms)

- [ ] Live filtered viewfinder for all 7 presets; sliders and light leaks work; demo mode works without a camera.
- [ ] Photo, video, upload, photobooth, gallery and preview work, and saved files appear in the system photo library.
- [ ] Sounds and haptics match A8 / A6.
- [ ] No WebView / Capacitor / JS, no network permission; builds from a clean checkout; core unit tests pass.
- [ ] Visual parity check against the web app done for every preset.

---

## PART B — ANDROID (Kotlin + Jetpack Compose + CameraX + OpenGL ES)

### B1. Decisions

| Topic | Decision |
|---|---|
| Language / UI | Kotlin, Jetpack Compose (Material 3 only as a base; the look is custom per A2) |
| SDK | `minSdk 24`, `compileSdk 36`, `targetSdk 36`; latest stable AGP / Gradle / Kotlin / Compose BOM that work together |
| Package / id | `com.berryfilm.app` (same as the Capacitor app) |
| Camera | **CameraX** (`Preview` use case with a custom `SurfaceProvider` feeding a `SurfaceTexture`) |
| GPU | **OpenGL ES 3.0** (fall back to 2.0 shader syntax if needed) in a dedicated GL thread with its own EGL context. Camera frames arrive as `GL_TEXTURE_EXTERNAL_OES` (`samplerExternalOES`); demo/uploaded stills use a normal `GL_TEXTURE_2D`. Keep **one fragment shader source** with a compile-time switch for the sampler type. The viewfinder is a `GLSurfaceView`/`TextureView` embedded in Compose via `AndroidView` |
| Offscreen | An FBO at the output size (A5) renders photos and photobooth shots; read back with `glReadPixels` (or `ImageReader`) → `Bitmap` → draw the date stamp with `Canvas` → JPEG |
| Video | `MediaRecorder` with `VideoSource.SURFACE` (+ `AudioSource.MIC` when permitted), MPEG-4 / H.264 / AAC, 30 fps, 5 Mbps; render each frame a second time into the recorder's input surface through an `EGLSurface` that shares the GL context. If a device rejects this, fall back to `MediaCodec` + `MediaMuxer` and tell the owner |
| Audio | Pure-Kotlin synthesis of the sounds in A8 into `ShortArray`s, played with `AudioTrack` (static mode, low-latency) or `SoundPool`. Haptics: `VibrationEffect.createWaveform` |
| Saving | `MediaStore` (Pictures/BerryFilm, Movies/BerryFilm) with `IS_PENDING` while writing |
| Image picker | Photo Picker (`ActivityResultContracts.PickVisualMedia`) |
| Architecture | Single Activity, MVVM. `CameraViewModel` holds UI state as `StateFlow` (preset, params, ratio, facing, date-stamp on/off, video mode, recording state, gallery list, sheet visibility) |
| Core module | Package `com.berryfilm.core` (pure Kotlin, **no android.\* imports**): `Presets`, `LutGenerator`, `ShaderParams`, `PhotoboothLayout` (rect/size maths), `DateStamp`, `AudioSynth` |
| Tests | JUnit for `core` (A12). Optional instrumented smoke test that the shader compiles |
| Fonts | Outfit `.ttf` in `res/font` |
| Orientation | Portrait only (camera app); handle rotation of the sensor correctly |
| Permissions | `CAMERA`, `RECORD_AUDIO`; **no INTERNET**; `uses-feature camera` `required=false` |

### B2. Folder layout (new project)

```
BerryFilm-Android/            <- Android Studio project (Kotlin DSL)
  reference-web/              <- copy of the web project's public/js, styles/main.css, index.html, package.json (READ ONLY)
  app/src/main/java/com/berryfilm/
    core/  camera/  gl/  audio/  ui/theme/  ui/components/  ui/screens/  ui/sheets/  data/
  app/src/main/assets/shaders/   <- fragment/vertex shader text files
  app/src/test/java/com/berryfilm/core/   <- golden tests
```
