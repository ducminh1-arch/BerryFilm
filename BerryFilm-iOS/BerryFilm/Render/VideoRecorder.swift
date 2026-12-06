import Foundation
import AVFoundation
import CoreVideo
import UIKit

public struct RecordedVideoResult {
    public let url: URL
    public let thumbnail: UIImage
    public let durationSeconds: Int
}

public enum VideoRecorderError: Error {
    case failedToCreateWriter
    case notRecording
    case noFramesRecorded
}

public final class VideoRecorder {
    private let writerQueue = DispatchQueue(label: "com.berryfilm.video.writer")

    private var writer: AVAssetWriter?
    private var videoInput: AVAssetWriterInput?
    private var audioInput: AVAssetWriterInput?
    private var pixelBufferAdaptor: AVAssetWriterInputPixelBufferAdaptor?
    private var syntheticTimer: DispatchSourceTimer?

    private var outputURL: URL?
    private var videoWidth: Int = 720
    private var videoHeight: Int = 960
    private var isRecording: Bool = false
    private var useSyntheticClock: Bool = false
    private var sessionStarted: Bool = false
    private var sessionStartTime: CMTime = .zero
    private var lastVideoTime: CMTime = .invalid
    private var syntheticFrameIndex: Int64 = 0
    private weak var renderEngine: RenderEngine?

    public init() {}

    public func startRecording(
        width: Int,
        height: Int,
        includeAudio: Bool,
        useSyntheticClock: Bool,
        renderEngine: RenderEngine,
        completion: @escaping (Bool) -> Void
    ) {
        writerQueue.async { [weak self] in
            guard let self = self else {
                DispatchQueue.main.async { completion(false) }
                return
            }

            if self.isRecording {
                DispatchQueue.main.async { completion(false) }
                return
            }

            let tempURL = FileManager.default.temporaryDirectory
                .appendingPathComponent("berryfilm_\(UUID().uuidString).mp4")
            try? FileManager.default.removeItem(at: tempURL)

            guard let assetWriter = try? AVAssetWriter(outputURL: tempURL, fileType: .mp4) else {
                DispatchQueue.main.async { completion(false) }
                return
            }

            let videoSettings: [String: Any] = [
                AVVideoCodecKey: AVVideoCodecType.h264,
                AVVideoWidthKey: width,
                AVVideoHeightKey: height,
                AVVideoCompressionPropertiesKey: [
                    AVVideoAverageBitRateKey: 5_000_000,
                    AVVideoExpectedSourceFrameRateKey: 30,
                    AVVideoMaxKeyFrameIntervalKey: 30
                ]
            ]

            let vInput = AVAssetWriterInput(mediaType: .video, outputSettings: videoSettings)
            vInput.expectsMediaDataInRealTime = true

            let sourceAttributes: [String: Any] = [
                kCVPixelBufferPixelFormatTypeKey as String: Int(kCVPixelFormatType_32BGRA),
                kCVPixelBufferWidthKey as String: width,
                kCVPixelBufferHeightKey as String: height,
                kCVPixelBufferMetalCompatibilityKey as String: true,
                kCVPixelBufferIOSurfacePropertiesKey as String: [:]
            ]
            let adaptor = AVAssetWriterInputPixelBufferAdaptor(
                assetWriterInput: vInput,
                sourcePixelBufferAttributes: sourceAttributes
            )

            guard assetWriter.canAdd(vInput) else {
                DispatchQueue.main.async { completion(false) }
                return
            }
            assetWriter.add(vInput)

            var aInput: AVAssetWriterInput? = nil
            if includeAudio {
                let audioSettings: [String: Any] = [
                    AVFormatIDKey: kAudioFormatMPEG4AAC,
                    AVSampleRateKey: 44_100,
                    AVNumberOfChannelsKey: 1,
                    AVEncoderBitRateKey: 128_000
                ]
                let candidate = AVAssetWriterInput(mediaType: .audio, outputSettings: audioSettings)
                candidate.expectsMediaDataInRealTime = true
                if assetWriter.canAdd(candidate) {
                    assetWriter.add(candidate)
                    aInput = candidate
                }
            }

            guard assetWriter.startWriting() else {
                DispatchQueue.main.async { completion(false) }
                return
            }

            self.writer = assetWriter
            self.videoInput = vInput
            self.audioInput = aInput
            self.pixelBufferAdaptor = adaptor
            self.outputURL = tempURL
            self.videoWidth = width
            self.videoHeight = height
            self.renderEngine = renderEngine
            self.useSyntheticClock = useSyntheticClock
            self.sessionStarted = false
            self.sessionStartTime = .zero
            self.lastVideoTime = .invalid
            self.syntheticFrameIndex = 0
            self.isRecording = true

            if useSyntheticClock {
                self.startSyntheticTimer()
            }

            DispatchQueue.main.async {
                completion(true)
            }
        }
    }

    public func appendLiveVideoSampleBuffer(_ sampleBuffer: CMSampleBuffer) {
        let pts = CMSampleBufferGetPresentationTimeStamp(sampleBuffer)
        writerQueue.async { [weak self] in
            guard let self = self, self.isRecording, !self.useSyntheticClock else { return }
            self.appendVideoFrame(presentationTime: pts)
        }
    }

    public func appendAudioSampleBuffer(_ sampleBuffer: CMSampleBuffer) {
        writerQueue.async { [weak self] in
            guard let self = self,
                  self.isRecording,
                  self.sessionStarted,
                  let writer = self.writer,
                  writer.status == .writing,
                  let audioInput = self.audioInput,
                  audioInput.isReadyForMoreMediaData else {
                return
            }

            let pts = CMSampleBufferGetPresentationTimeStamp(sampleBuffer)
            if CMTimeCompare(pts, self.sessionStartTime) >= 0 {
                audioInput.append(sampleBuffer)
            }
        }
    }

    public func stopRecording(completion: @escaping (Result<RecordedVideoResult, Error>) -> Void) {
        writerQueue.async { [weak self] in
            guard let self = self else {
                DispatchQueue.main.async { completion(.failure(VideoRecorderError.notRecording)) }
                return
            }

            self.syntheticTimer?.cancel()
            self.syntheticTimer = nil

            guard self.isRecording, let writer = self.writer, let url = self.outputURL else {
                self.isRecording = false
                DispatchQueue.main.async { completion(.failure(VideoRecorderError.notRecording)) }
                return
            }

            self.isRecording = false

            if !self.sessionStarted || writer.status != .writing {
                writer.cancelWriting()
                self.cleanupReferences()
                try? FileManager.default.removeItem(at: url)
                DispatchQueue.main.async { completion(.failure(VideoRecorderError.noFramesRecorded)) }
                return
            }

            self.videoInput?.markAsFinished()
            self.audioInput?.markAsFinished()

            writer.finishWriting { [weak self] in
                guard let self = self else { return }
                let status = writer.status
                let writerError = writer.error
                self.cleanupReferences()

                if status == .completed {
                    let result = self.buildVideoResult(url: url)
                    DispatchQueue.main.async {
                        completion(.success(result))
                    }
                } else {
                    try? FileManager.default.removeItem(at: url)
                    DispatchQueue.main.async {
                        completion(.failure(writerError ?? VideoRecorderError.failedToCreateWriter))
                    }
                }
            }
        }
    }

    private func startSyntheticTimer() {
        syntheticTimer?.cancel()
        let timer = DispatchSource.makeTimerSource(queue: writerQueue)
        timer.schedule(deadline: .now(), repeating: .nanoseconds(33_333_333))
        timer.setEventHandler { [weak self] in
            guard let self = self, self.isRecording else { return }
            let pts = CMTime(value: self.syntheticFrameIndex, timescale: 30)
            self.syntheticFrameIndex += 1
            self.appendVideoFrame(presentationTime: pts)
        }
        syntheticTimer = timer
        timer.resume()
    }

    private func appendVideoFrame(presentationTime: CMTime) {
        guard isRecording,
              let writer = writer,
              writer.status == .writing,
              let videoInput = videoInput,
              let adaptor = pixelBufferAdaptor,
              let engine = renderEngine,
              videoInput.isReadyForMoreMediaData else {
            return
        }

        if lastVideoTime.isValid {
            let delta = CMTimeGetSeconds(CMTimeSubtract(presentationTime, lastVideoTime))
            if delta < (1.0 / 32.0) {
                return
            }
        }

        if !sessionStarted {
            writer.startSession(atSourceTime: presentationTime)
            sessionStartTime = presentationTime
            sessionStarted = true
        }

        guard let pool = adaptor.pixelBufferPool else { return }
        var pooledBuffer: CVPixelBuffer?
        let status = CVPixelBufferPoolCreatePixelBuffer(kCFAllocatorDefault, pool, &pooledBuffer)
        guard status == kCVReturnSuccess, let pixelBuffer = pooledBuffer else { return }

        guard engine.renderFilteredFrame(into: pixelBuffer, width: videoWidth, height: videoHeight) else {
            return
        }

        if adaptor.append(pixelBuffer, withPresentationTime: presentationTime) {
            lastVideoTime = presentationTime
        }
    }

    private func buildVideoResult(url: URL) -> RecordedVideoResult {
        let asset = AVURLAsset(url: url)
        let rawDuration = CMTimeGetSeconds(asset.duration)
        let durationSeconds = rawDuration.isFinite && rawDuration > 0 ? Int(rawDuration.rounded()) : 0

        let generator = AVAssetImageGenerator(asset: asset)
        generator.appliesPreferredTrackTransform = true
        generator.maximumSize = CGSize(width: 720, height: 1280)

        let thumbnail: UIImage
        if let cgImage = try? generator.copyCGImage(at: .zero, actualTime: nil) {
            thumbnail = UIImage(cgImage: cgImage)
        } else {
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1.0
            thumbnail = UIGraphicsImageRenderer(size: CGSize(width: 360, height: 480), format: format).image { ctx in
                UIColor.black.setFill()
                ctx.fill(CGRect(x: 0, y: 0, width: 360, height: 480))
            }
        }

        return RecordedVideoResult(url: url, thumbnail: thumbnail, durationSeconds: durationSeconds)
    }

    private func cleanupReferences() {
        writer = nil
        videoInput = nil
        audioInput = nil
        pixelBufferAdaptor = nil
        outputURL = nil
    }
}
