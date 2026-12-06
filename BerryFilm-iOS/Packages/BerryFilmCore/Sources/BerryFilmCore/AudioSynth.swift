import Foundation

public enum AudioSynth {
    public static let sampleRate: Double = 44_100.0

    public static func generateShutter() -> [Float] {
        let totalSamples = Int((0.13 * sampleRate).rounded())
        var out = [Double](repeating: 0.0, count: totalSamples)

        // 1. Triangle: 1400 -> 120 Hz exp over 0.04 s, gain 0.7 -> 0.001 exp over 0.045 s, length 0.05 s
        let len1 = Int((0.05 * sampleRate).rounded())
        var phase1 = 0.0
        for i in 0..<min(len1, totalSamples) {
            let t = Double(i) / sampleRate
            let freq = expRamp(from: 1400.0, to: 120.0, t: t, duration: 0.04)
            let gain = expRamp(from: 0.7, to: 0.001, t: t, duration: 0.045)
            phase1 += freq / sampleRate
            phase1 -= floor(phase1)
            out[i] += triangleWave(phase: phase1) * gain
        }

        // 2. White noise 0.08 s * exp(-i / (N * 0.25)), band-pass 2200 Hz Q 3, gain 0.9 -> 0.01 exp over 0.07 s
        let len2 = Int((0.08 * sampleRate).rounded())
        var rawNoise = [Double](repeating: 0.0, count: len2)
        var rngState: UInt64 = 0x5EED_BEEF_1234_5678
        for i in 0..<len2 {
            let white = nextRandomSigned(&rngState)
            let env = exp(-Double(i) / (Double(len2) * 0.25))
            rawNoise[i] = white * env
        }
        let filteredNoise = bandPassBiquad(
            input: rawNoise,
            centerFreq: 2200.0,
            q: 3.0,
            sampleRate: sampleRate
        )
        for i in 0..<min(len2, totalSamples) {
            let t = Double(i) / sampleRate
            let gain = expRamp(from: 0.9, to: 0.01, t: t, duration: 0.07)
            out[i] += filteredNoise[i] * gain
        }

        // 3. At t = 0.06 s: sine 800 -> 80 Hz exp over 0.05 s, gain 0.5 -> 0.001 over 0.06 s, length 0.07 s
        let start3 = Int((0.06 * sampleRate).rounded())
        let len3 = Int((0.07 * sampleRate).rounded())
        var phase3 = 0.0
        for j in 0..<len3 {
            let idx = start3 + j
            if idx >= totalSamples { break }
            let t = Double(j) / sampleRate
            let freq = expRamp(from: 800.0, to: 80.0, t: t, duration: 0.05)
            let gain = expRamp(from: 0.5, to: 0.001, t: t, duration: 0.06)
            phase3 += freq / sampleRate
            phase3 -= floor(phase3)
            out[idx] += sin(2.0 * Double.pi * phase3) * gain
        }

        return toFloatSamples(out)
    }

    public static func generateFilmWind() -> [Float] {
        let totalSamples = Int((0.35 * sampleRate).rounded())
        var out = [Double](repeating: 0.0, count: totalSamples)
        let clickLen = Int((0.03 * sampleRate).rounded())

        for clickIdx in 0..<5 {
            let startTime = 0.08 + Double(clickIdx) * 0.06
            let startSample = Int((startTime * sampleRate).rounded())
            let startFreq = 600.0 + Double(clickIdx) * 80.0
            var phase = 0.0
            for j in 0..<clickLen {
                let idx = startSample + j
                if idx >= totalSamples { break }
                let t = Double(j) / sampleRate
                let freq = expRamp(from: startFreq, to: 200.0, t: t, duration: 0.025)
                let gain = expRamp(from: 0.25, to: 0.001, t: t, duration: 0.025)
                phase += freq / sampleRate
                phase -= floor(phase)
                out[idx] += sawtoothWave(phase: phase) * gain
            }
        }

        return toFloatSamples(out)
    }

    public static func generateBeep(isFinal: Bool) -> [Float] {
        let duration = isFinal ? 0.15 : 0.08
        let freq = isFinal ? 1760.0 : 880.0
        let totalSamples = Int((duration * sampleRate).rounded())
        var out = [Double](repeating: 0.0, count: totalSamples)
        var phase = 0.0

        for i in 0..<totalSamples {
            let t = Double(i) / sampleRate
            let gain = expRamp(from: 0.3, to: 0.001, t: t, duration: duration)
            phase += freq / sampleRate
            phase -= floor(phase)
            out[i] = sin(2.0 * Double.pi * phase) * gain
        }

        return toFloatSamples(out)
    }

    public static func generateFlashCharge() -> [Float] {
        let duration = 0.65
        let totalSamples = Int((duration * sampleRate).rounded())
        var out = [Double](repeating: 0.0, count: totalSamples)
        var phase = 0.0

        for i in 0..<totalSamples {
            let t = Double(i) / sampleRate
            let freq = expRamp(from: 200.0, to: 3200.0, t: t, duration: 0.6)
            let gain: Double
            if t <= 0.45 {
                gain = 0.08 + (0.18 - 0.08) * (t / 0.45)
            } else {
                gain = expRamp(from: 0.18, to: 0.001, t: t - 0.45, duration: 0.20)
            }
            phase += freq / sampleRate
            phase -= floor(phase)
            out[i] = sin(2.0 * Double.pi * phase) * gain
        }

        return toFloatSamples(out)
    }

    private static func expRamp(from v0: Double, to v1: Double, t: Double, duration: Double) -> Double {
        guard duration > 0 else { return v1 }
        let clampedT = min(max(t, 0.0), duration)
        return v0 * pow(v1 / v0, clampedT / duration)
    }

    private static func triangleWave(phase: Double) -> Double {
        2.0 * abs(2.0 * (phase - floor(phase + 0.5))) - 1.0
    }

    private static func sawtoothWave(phase: Double) -> Double {
        2.0 * (phase - floor(phase + 0.5))
    }

    private static func bandPassBiquad(
        input: [Double],
        centerFreq: Double,
        q: Double,
        sampleRate: Double
    ) -> [Double] {
        let w0 = 2.0 * Double.pi * centerFreq / sampleRate
        let alpha = sin(w0) / (2.0 * q)
        let a0 = 1.0 + alpha
        let b0 = alpha / a0
        let b1 = 0.0
        let b2 = -alpha / a0
        let a1 = (-2.0 * cos(w0)) / a0
        let a2 = (1.0 - alpha) / a0

        var output = [Double](repeating: 0.0, count: input.count)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        for i in 0..<input.count {
            let x0 = input[i]
            let y0 = b0 * x0 + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2
            output[i] = y0
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
        }

        return output
    }

    private static func nextRandomSigned(_ state: inout UInt64) -> Double {
        state &+= 0x9E37_79B9_7F4A_7C15
        var z = state
        z = (z ^ (z >> 30)) &* 0xBF58_476D_1CE4_E5B9
        z = (z ^ (z >> 27)) &* 0x94D0_49BB_1331_11EB
        z = z ^ (z >> 31)
        let unit = Double(z >> 11) / Double(1 << 53)
        return unit * 2.0 - 1.0
    }

    private static func toFloatSamples(_ samples: [Double]) -> [Float] {
        samples.map { value in
            let clamped = min(1.0, max(-1.0, value))
            return Float(clamped)
        }
    }
}
