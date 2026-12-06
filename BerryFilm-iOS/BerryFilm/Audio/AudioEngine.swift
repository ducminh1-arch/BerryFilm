import Foundation
import AVFoundation
import BerryFilmCore

public final class AudioEngine {
    private let engine = AVAudioEngine()
    private let shutterPlayer = AVAudioPlayerNode()
    private let beepPlayer = AVAudioPlayerNode()
    private let format: AVAudioFormat?

    private var shutterBuffer: AVAudioPCMBuffer?
    private var filmWindBuffer: AVAudioPCMBuffer?
    private var beepNormalBuffer: AVAudioPCMBuffer?
    private var beepFinalBuffer: AVAudioPCMBuffer?

    public init() {
        let monoFormat = AVAudioFormat(
            standardFormatWithSampleRate: AudioSynth.sampleRate,
            channels: 1
        )
        self.format = monoFormat

        if let monoFormat = monoFormat {
            engine.attach(shutterPlayer)
            engine.attach(beepPlayer)
            engine.connect(shutterPlayer, to: engine.mainMixerNode, format: monoFormat)
            engine.connect(beepPlayer, to: engine.mainMixerNode, format: monoFormat)

            shutterBuffer = makeBuffer(from: AudioSynth.generateShutter(), format: monoFormat)
            filmWindBuffer = makeBuffer(from: AudioSynth.generateFilmWind(), format: monoFormat)
            beepNormalBuffer = makeBuffer(from: AudioSynth.generateBeep(isFinal: false), format: monoFormat)
            beepFinalBuffer = makeBuffer(from: AudioSynth.generateBeep(isFinal: true), format: monoFormat)
        }

        configureAudioSession()
    }

    public func playShutter() {
        play(buffer: shutterBuffer, on: shutterPlayer)
    }

    public func playFilmWind() {
        play(buffer: filmWindBuffer, on: shutterPlayer)
    }

    public func playBeep(isFinal: Bool) {
        let buffer = isFinal ? beepFinalBuffer : beepNormalBuffer
        play(buffer: buffer, on: beepPlayer)
    }

    public func configureForRecording(_ isRecording: Bool) {
        let session = AVAudioSession.sharedInstance()
        if isRecording {
            try? session.setCategory(
                .playAndRecord,
                mode: .videoRecording,
                options: [.defaultToSpeaker, .allowBluetooth, .mixWithOthers]
            )
        } else {
            try? session.setCategory(.ambient, options: [.mixWithOthers])
        }
        try? session.setActive(true)
    }

    private func configureAudioSession() {
        let session = AVAudioSession.sharedInstance()
        try? session.setCategory(.ambient, options: [.mixWithOthers])
        try? session.setActive(true)
    }

    private func play(buffer: AVAudioPCMBuffer?, on player: AVAudioPlayerNode) {
        guard let buffer = buffer else { return }
        if !engine.isRunning {
            configureAudioSession()
            try? engine.start()
        }
        guard engine.isRunning else { return }
        player.scheduleBuffer(buffer, at: nil, options: .interrupts, completionHandler: nil)
        if !player.isPlaying {
            player.play()
        }
    }

    private func makeBuffer(from samples: [Float], format: AVAudioFormat) -> AVAudioPCMBuffer? {
        let frameCount = AVAudioFrameCount(samples.count)
        guard let buffer = AVAudioPCMBuffer(pcmFormat: format, frameCapacity: frameCount) else {
            return nil
        }
        buffer.frameLength = frameCount
        guard let channelData = buffer.floatChannelData?[0] else {
            return nil
        }
        for i in 0..<samples.count {
            channelData[i] = samples[i]
        }
        return buffer
    }
}
