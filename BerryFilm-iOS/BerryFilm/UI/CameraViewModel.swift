import SwiftUI
import Combine
import AVFoundation
import BerryFilmCore

public enum AspectRatioOption: String, CaseIterable {
    case ratio4x3 = "4:3"
    case ratio1x1 = "1:1"
    case ratio9x16 = "9:16"

    public var aspectValue: CGFloat {
        switch self {
        case .ratio4x3: return 3.0 / 4.0
        case .ratio1x1: return 1.0
        case .ratio9x16: return 9.0 / 16.0
        }
    }

    public var outputWidth: Int { 1080 }

    public var outputHeight: Int {
        switch self {
        case .ratio4x3: return 1440
        case .ratio1x1: return 1080
        case .ratio9x16: return 1920
        }
    }

    public var videoWidth: Int { 720 }

    public var videoHeight: Int {
        switch self {
        case .ratio4x3: return 960
        case .ratio1x1: return 720
        case .ratio9x16: return 1280
        }
    }

    public func next() -> AspectRatioOption {
        switch self {
        case .ratio4x3: return .ratio1x1
        case .ratio1x1: return .ratio9x16
        case .ratio9x16: return .ratio4x3
        }
    }
}

public enum ActiveSheet: Equatable {
    case adjust
    case photobooth
    case preview
    case gallery
}

@MainActor
public final class CameraViewModel: ObservableObject {
    public let captureSession: CaptureSession
    public let renderEngine: RenderEngine
    public let audioEngine: AudioEngine
    public let mediaLibrary: MediaLibrary

    @Published public var aspectRatio: AspectRatioOption = .ratio4x3
    @Published public var isDateStampEnabled: Bool = true
    @Published public var isVideoMode: Bool = false
    @Published public var isRecording: Bool = false
    @Published public var recordingElapsedSeconds: Int = 0
    @Published public var flashVisible: Bool = false
    @Published public var activeSheet: ActiveSheet? = nil
    @Published public var showPhotoPicker: Bool = false
    @Published public var currentPresetId: PresetID = Presets.defaultPreset.id
    @Published public var shaderParams: ShaderParams = ShaderParams.fromPreset(Presets.defaultPreset)
    @Published public var fps: Int = 0
    @Published public var galleryItems: [GalleryItem] = []
    @Published public var previewItem: GalleryItem? = nil
    @Published public var toastMessage: String? = nil

    // Photobooth state (A7)
    @Published public var pbThemeId: PhotoboothThemeID = .peachBerry
    @Published public var pbLayout: PhotoboothLayoutKind = .strip4
    @Published public var pbTitle: String = PhotoboothLayout.defaultTitle
    @Published public var pbSticker: String = PhotoboothLayout.defaultSticker
    @Published public var pbPreviewImage: UIImage? = nil
    @Published public var pbIsShooting: Bool = false
    @Published public var pbCountdownText: String? = nil

    private let videoRecorder = VideoRecorder()
    private var cancellables = Set<AnyCancellable>()
    private var recordingTimer: Timer?
    private var recordingStartDate: Date?
    private var pbShots: [UIImage?] = [nil, nil, nil, nil]
    private var pbTask: Task<Void, Never>?

    public init(
        captureSession: CaptureSession = CaptureSession(),
        renderEngine: RenderEngine = RenderEngine(),
        audioEngine: AudioEngine = AudioEngine(),
        mediaLibrary: MediaLibrary? = nil
    ) {
        let resolvedMediaLibrary = mediaLibrary ?? MediaLibrary()
        self.captureSession = captureSession
        self.renderEngine = renderEngine
        self.audioEngine = audioEngine
        self.mediaLibrary = resolvedMediaLibrary

        captureSession.onPixelBuffer = { [weak renderEngine] pixelBuffer in
            renderEngine?.updateCameraPixelBuffer(pixelBuffer)
        }
        captureSession.onVideoSampleBuffer = { [weak videoRecorder] sampleBuffer in
            videoRecorder?.appendLiveVideoSampleBuffer(sampleBuffer)
        }
        captureSession.onAudioSampleBuffer = { [weak videoRecorder] sampleBuffer in
            videoRecorder?.appendAudioSampleBuffer(sampleBuffer)
        }

        renderEngine.$fps
            .receive(on: DispatchQueue.main)
            .assign(to: &$fps)

        resolvedMediaLibrary.$items
            .receive(on: DispatchQueue.main)
            .assign(to: &$galleryItems)

        resolvedMediaLibrary.$toastMessage
            .receive(on: DispatchQueue.main)
            .assign(to: &$toastMessage)

        NotificationCenter.default.publisher(for: UIApplication.willResignActiveNotification)
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in
                if self?.isRecording == true {
                    self?.stopVideoRecording()
                }
            }
            .store(in: &cancellables)

        NotificationCenter.default.publisher(for: AVAudioSession.interruptionNotification)
            .receive(on: DispatchQueue.main)
            .sink { [weak self] notification in
                guard let info = notification.userInfo,
                      let typeRaw = info[AVAudioSessionInterruptionTypeKey] as? UInt,
                      let type = AVAudioSession.InterruptionType(rawValue: typeRaw),
                      type == .began else {
                    return
                }
                if self?.isRecording == true {
                    self?.stopVideoRecording()
                }
            }
            .store(in: &cancellables)

        captureSession.$isFrontCamera
            .receive(on: DispatchQueue.main)
            .sink { [weak self] isFront in
                self?.renderEngine.isFrontCamera = isFront
            }
            .store(in: &cancellables)

        captureSession.$isDemoMode
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in
                self?.syncFrameSourceMode()
            }
            .store(in: &cancellables)

        captureSession.$isRunning
            .receive(on: DispatchQueue.main)
            .sink { [weak self] _ in
                self?.syncFrameSourceMode()
            }
            .store(in: &cancellables)
    }

    public func onAppear() {
        if ProcessInfo.processInfo.arguments.contains("-UITestingDemoMode") {
            renderEngine.frameSourceMode = .demo
            return
        }
        captureSession.start()
        syncFrameSourceMode()
    }

    public func handleScenePhase(_ phase: ScenePhase) {
        if ProcessInfo.processInfo.arguments.contains("-UITestingDemoMode") {
            return
        }
        if phase == .active {
            captureSession.start()
        } else if phase == .background {
            if isRecording {
                stopVideoRecording()
            }
            captureSession.stop()
        }
    }

    public func cycleAspectRatio() {
        guard !isRecording else { return }
        aspectRatio = aspectRatio.next()
        HapticsHelper.ratio()
    }

    public func toggleDateStamp() {
        guard !isRecording else { return }
        isDateStampEnabled.toggle()
        HapticsHelper.dateToggle()
    }

    public func flipCamera() {
        guard !isRecording else { return }
        if renderEngine.frameSourceMode == .staticImage {
            renderEngine.clearStaticImage(useLiveCamera: !captureSession.isDemoMode && captureSession.isRunning)
        }
        captureSession.flipCamera()
        HapticsHelper.flipCamera()
    }

    public func toggleVideoMode() {
        guard !isRecording else { return }
        isVideoMode.toggle()
        HapticsHelper.videoModeToggle()
    }

    public func openUpload() {
        guard !isRecording else { return }
        showPhotoPicker = true
    }

    public func onImagePicked(_ image: UIImage?) {
        guard let image = image else { return }
        renderEngine.setStaticImage(image)
        audioEngine.playFilmWind()
    }

    public func selectPreset(_ preset: Preset) {
        guard !isRecording else { return }
        currentPresetId = preset.id
        renderEngine.selectPreset(preset)
        shaderParams = renderEngine.shaderParams
        HapticsHelper.presetChange()
    }

    public func updateShaderParams(_ updated: ShaderParams) {
        shaderParams = updated
        renderEngine.shaderParams = updated
    }

    public func triggerShutter() {
        if isVideoMode {
            if isRecording {
                stopVideoRecording()
            } else {
                requestMicAndStartRecording()
            }
        } else {
            captureSinglePhoto()
        }
    }

    public func openPreview(item: GalleryItem) {
        previewItem = item
        activeSheet = .preview
    }

    public func saveGalleryItem(_ item: GalleryItem) {
        if item.kind == .video, let url = item.videoURL {
            mediaLibrary.saveVideoToLibrary(url: url)
        } else if let jpegData = item.jpegData {
            mediaLibrary.savePhotoToLibrary(jpegData: jpegData)
        }
    }

    private func captureSinglePhoto() {
        audioEngine.playShutter()
        HapticsHelper.shutter()
        triggerFlashAnimation()

        guard let rawImage = renderEngine.captureFrame(
            outputWidth: aspectRatio.outputWidth,
            outputHeight: aspectRatio.outputHeight
        ) else {
            return
        }

        let stampedImage = PhotoCompositor.burnDateStampIfNeeded(
            rawImage,
            enabled: isDateStampEnabled,
            dateText: formattedDateStamp()
        )

        guard let jpegData = stampedImage.jpegData(compressionQuality: 0.95) else {
            return
        }

        let item = mediaLibrary.addPhoto(
            image: stampedImage,
            jpegData: jpegData,
            presetId: currentPresetId
        )
        previewItem = item
        activeSheet = .preview

        DispatchQueue.main.asyncAfter(deadline: .now() + 0.4) { [weak self] in
            self?.audioEngine.playFilmWind()
        }
    }

    public func openAdjust() {
        guard !isRecording else { return }
        shaderParams = renderEngine.shaderParams
        activeSheet = .adjust
    }

    public func openPhotobooth() {
        guard !isRecording else { return }
        pbShots = [nil, nil, nil, nil]
        pbCountdownText = nil
        pbIsShooting = false
        renderPhotoboothPreview()
        activeSheet = .photobooth
    }

    public func openGallery() {
        guard !isRecording else { return }
        activeSheet = .gallery
    }

    public func dismissSheet() {
        pbTask?.cancel()
        pbTask = nil
        pbIsShooting = false
        pbCountdownText = nil
        activeSheet = nil
    }

    public func renderPhotoboothPreview() {
        pbPreviewImage = PhotoboothComposer.compose(
            shots: pbShots,
            themeId: pbThemeId,
            layout: pbLayout,
            title: pbTitle,
            sticker: pbSticker,
            enableDateStamp: isDateStampEnabled,
            targetWidth: 900,
            dateText: formattedDateStamp()
        )
    }

    public func startPhotoboothSequence() {
        guard !pbIsShooting else { return }
        pbTask?.cancel()
        pbIsShooting = true
        pbShots = [nil, nil, nil, nil]
        renderPhotoboothPreview()

        pbTask = Task { @MainActor [weak self] in
            guard let self = self else { return }
            for i in 0..<4 {
                for count in stride(from: 3, through: 1, by: -1) {
                    if Task.isCancelled { return }
                    self.pbCountdownText = "\(count)"
                    self.audioEngine.playBeep(isFinal: false)
                    HapticsHelper.beep(isFinal: false)
                    try? await Task.sleep(nanoseconds: 1_000_000_000)
                }

                if Task.isCancelled { return }
                self.pbCountdownText = "📸 #\(i + 1)"
                self.audioEngine.playBeep(isFinal: true)
                HapticsHelper.beep(isFinal: true)
                self.audioEngine.playShutter()
                self.triggerFlashAnimation()

                if let shot = self.renderEngine.captureFrame(
                    outputWidth: self.aspectRatio.outputWidth,
                    outputHeight: self.aspectRatio.outputHeight
                ) {
                    self.pbShots[i] = shot
                    self.renderPhotoboothPreview()
                }

                if i < 3 {
                    self.audioEngine.playFilmWind()
                    try? await Task.sleep(nanoseconds: 1_200_000_000)
                }
            }

            if !Task.isCancelled {
                self.pbCountdownText = nil
                self.pbIsShooting = false
            }
        }
    }

    public func savePhotoboothHD() {
        let hdImage = PhotoboothComposer.compose(
            shots: pbShots,
            themeId: pbThemeId,
            layout: pbLayout,
            title: pbTitle,
            sticker: pbSticker,
            enableDateStamp: isDateStampEnabled,
            targetWidth: 1200,
            dateText: formattedDateStamp()
        )
        guard let jpegData = hdImage.jpegData(compressionQuality: 0.98) else { return }
        mediaLibrary.addPhoto(image: hdImage, jpegData: jpegData, presetId: currentPresetId)
        mediaLibrary.savePhotoToLibrary(jpegData: jpegData)
    }

    public func formattedDateStamp() -> String {
        DateStamp.format()
    }

    public func formattedRecordingTime() -> String {
        let mins = recordingElapsedSeconds / 60
        let secs = recordingElapsedSeconds % 60
        return String(format: "%02d:%02d", mins, secs)
    }

    private func triggerFlashAnimation() {
        flashVisible = true
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.35) { [weak self] in
            self?.flashVisible = false
        }
    }

    private func requestMicAndStartRecording() {
        let status = AVCaptureDevice.authorizationStatus(for: .audio)
        switch status {
        case .authorized:
            beginVideoRecording(includeAudio: true)
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .audio) { [weak self] granted in
                Task { @MainActor [weak self] in
                    self?.beginVideoRecording(includeAudio: granted)
                }
            }
        case .denied, .restricted:
            beginVideoRecording(includeAudio: false)
        @unknown default:
            beginVideoRecording(includeAudio: false)
        }
    }

    private func beginVideoRecording(includeAudio: Bool) {
        let useSyntheticClock = (renderEngine.frameSourceMode != .liveCamera)
        let canAttachAudio = includeAudio && !useSyntheticClock

        if canAttachAudio {
            audioEngine.configureForRecording(true)
            captureSession.setAudioCaptureEnabled(true)
        }

        HapticsHelper.recordingStart()

        videoRecorder.startRecording(
            width: aspectRatio.videoWidth,
            height: aspectRatio.videoHeight,
            includeAudio: canAttachAudio,
            useSyntheticClock: useSyntheticClock,
            renderEngine: renderEngine
        ) { [weak self] started in
            guard let self = self else { return }
            if started {
                self.isRecording = true
                self.recordingElapsedSeconds = 0
                self.recordingStartDate = Date()
                self.recordingTimer?.invalidate()
                self.recordingTimer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
                    Task { @MainActor [weak self] in
                        guard let self = self, self.isRecording, let start = self.recordingStartDate else { return }
                        self.recordingElapsedSeconds = max(0, Int(Date().timeIntervalSince(start)))
                    }
                }
            } else {
                self.captureSession.setAudioCaptureEnabled(false)
                self.audioEngine.configureForRecording(false)
            }
        }
    }

    private func stopVideoRecording() {
        guard isRecording else { return }
        recordingTimer?.invalidate()
        recordingTimer = nil
        recordingStartDate = nil
        isRecording = false
        recordingElapsedSeconds = 0

        captureSession.setAudioCaptureEnabled(false)
        audioEngine.configureForRecording(false)

        videoRecorder.stopRecording { [weak self] result in
            guard let self = self else { return }
            if case .success(let recorded) = result {
                self.audioEngine.playFilmWind()
                let item = self.mediaLibrary.addVideo(
                    url: recorded.url,
                    thumbnail: recorded.thumbnail,
                    durationSeconds: recorded.durationSeconds,
                    presetId: self.currentPresetId
                )
                self.previewItem = item
                self.activeSheet = .preview
            }
        }
    }

    private func syncFrameSourceMode() {
        if renderEngine.frameSourceMode == .staticImage {
            return
        }
        if captureSession.isDemoMode || !captureSession.isRunning {
            renderEngine.frameSourceMode = .demo
        } else {
            renderEngine.frameSourceMode = .liveCamera
        }
        renderEngine.isFrontCamera = captureSession.isFrontCamera
    }
}
