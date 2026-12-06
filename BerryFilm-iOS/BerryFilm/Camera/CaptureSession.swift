import Foundation
import AVFoundation

public final class CaptureSession: NSObject, ObservableObject, AVCaptureVideoDataOutputSampleBufferDelegate, AVCaptureAudioDataOutputSampleBufferDelegate {
    private let session = AVCaptureSession()
    private let sessionQueue = DispatchQueue(label: "com.berryfilm.camera.session")
    private let videoOutputQueue = DispatchQueue(label: "com.berryfilm.camera.video")
    private let audioOutputQueue = DispatchQueue(label: "com.berryfilm.camera.audio")
    private let videoOutput = AVCaptureVideoDataOutput()
    private let audioOutput = AVCaptureAudioDataOutput()

    private var currentInput: AVCaptureDeviceInput?
    private var currentAudioInput: AVCaptureDeviceInput?
    private var isConfigured = false

    @Published public private(set) var isFrontCamera: Bool = true
    @Published public private(set) var isDemoMode: Bool = false
    @Published public private(set) var isRunning: Bool = false

    public var onPixelBuffer: ((CVPixelBuffer) -> Void)?
    public var onVideoSampleBuffer: ((CMSampleBuffer) -> Void)?
    public var onAudioSampleBuffer: ((CMSampleBuffer) -> Void)?

    public func start() {
        let status = AVCaptureDevice.authorizationStatus(for: .video)
        switch status {
        case .authorized:
            startSessionAsync()
        case .notDetermined:
            AVCaptureDevice.requestAccess(for: .video) { [weak self] granted in
                guard let self = self else { return }
                if granted {
                    self.startSessionAsync()
                } else {
                    self.enterDemoMode()
                }
            }
        case .denied, .restricted:
            enterDemoMode()
        @unknown default:
            enterDemoMode()
        }
    }

    public func stop() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            if self.session.isRunning {
                self.session.stopRunning()
            }
            DispatchQueue.main.async {
                self.isRunning = false
            }
        }
    }

    public func flipCamera() {
        let nextFront = !isFrontCamera
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            let position: AVCaptureDevice.Position = nextFront ? .front : .back
            guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position),
                  let newInput = try? AVCaptureDeviceInput(device: device) else {
                self.enterDemoMode()
                return
            }

            self.session.beginConfiguration()
            if let existing = self.currentInput {
                self.session.removeInput(existing)
            }
            if self.session.canAddInput(newInput) {
                self.session.addInput(newInput)
                self.currentInput = newInput
                self.applyConnectionSettings()
                DispatchQueue.main.async {
                    self.isFrontCamera = nextFront
                }
            } else if let existing = self.currentInput, self.session.canAddInput(existing) {
                self.session.addInput(existing)
            }
            self.session.commitConfiguration()
        }
    }

    public func setAudioCaptureEnabled(_ enabled: Bool) {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            self.session.beginConfiguration()
            if enabled {
                if self.currentAudioInput == nil,
                   let audioDevice = AVCaptureDevice.default(for: .audio),
                   let audioInput = try? AVCaptureDeviceInput(device: audioDevice),
                   self.session.canAddInput(audioInput) {
                    self.session.addInput(audioInput)
                    self.currentAudioInput = audioInput
                }
                self.audioOutput.setSampleBufferDelegate(self, queue: self.audioOutputQueue)
                if !self.session.outputs.contains(self.audioOutput), self.session.canAddOutput(self.audioOutput) {
                    self.session.addOutput(self.audioOutput)
                }
            } else {
                if self.session.outputs.contains(self.audioOutput) {
                    self.session.removeOutput(self.audioOutput)
                }
                self.audioOutput.setSampleBufferDelegate(nil, queue: nil)
                if let audioInput = self.currentAudioInput {
                    self.session.removeInput(audioInput)
                    self.currentAudioInput = nil
                }
            }
            self.session.commitConfiguration()
        }
    }

    private func startSessionAsync() {
        sessionQueue.async { [weak self] in
            guard let self = self else { return }
            if !self.isConfigured {
                guard self.configureSession() else {
                    self.enterDemoMode()
                    return
                }
                self.isConfigured = true
            }
            if !self.session.isRunning {
                self.session.startRunning()
            }
            DispatchQueue.main.async {
                self.isDemoMode = false
                self.isRunning = self.session.isRunning
            }
        }
    }

    private func configureSession() -> Bool {
        let position: AVCaptureDevice.Position = isFrontCamera ? .front : .back
        guard let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: position),
              let input = try? AVCaptureDeviceInput(device: device) else {
            return false
        }

        session.beginConfiguration()
        if session.canSetSessionPreset(.hd1920x1080) {
            session.sessionPreset = .hd1920x1080
        } else {
            session.sessionPreset = .high
        }

        guard session.canAddInput(input) else {
            session.commitConfiguration()
            return false
        }
        session.addInput(input)
        currentInput = input

        videoOutput.videoSettings = [
            kCVPixelBufferPixelFormatTypeKey as String: Int(kCVPixelFormatType_32BGRA)
        ]
        videoOutput.alwaysDiscardsLateVideoFrames = true
        videoOutput.setSampleBufferDelegate(self, queue: videoOutputQueue)

        guard session.canAddOutput(videoOutput) else {
            session.commitConfiguration()
            return false
        }
        session.addOutput(videoOutput)
        applyConnectionSettings()
        session.commitConfiguration()
        return true
    }

    private func applyConnectionSettings() {
        guard let connection = videoOutput.connection(with: .video) else { return }
        if connection.isVideoOrientationSupported {
            connection.videoOrientation = .portrait
        }
        if connection.isVideoMirroringSupported {
            connection.automaticallyAdjustsVideoMirroring = false
            connection.isVideoMirrored = false
        }
    }

    private func enterDemoMode() {
        DispatchQueue.main.async {
            self.isDemoMode = true
            self.isRunning = false
        }
    }

    public func captureOutput(
        _ output: AVCaptureOutput,
        didOutput sampleBuffer: CMSampleBuffer,
        from connection: AVCaptureConnection
    ) {
        if output === videoOutput {
            guard let pixelBuffer = CMSampleBufferGetImageBuffer(sampleBuffer) else { return }
            onPixelBuffer?(pixelBuffer)
            onVideoSampleBuffer?(sampleBuffer)
        } else if output === audioOutput {
            onAudioSampleBuffer?(sampleBuffer)
        }
    }
}
