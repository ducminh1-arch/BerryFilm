import Foundation

public enum LutGenerator {
    public static let lutSize: Int = 64
    public static let texSize: Int = 512

    public static func smoothCurve(_ val: Double, strength: Double = 1.0) -> Double {
        let curved = val * val * (3.0 - 2.0 * val)
        return val * (1.0 - strength) + curved * strength
    }

    public static func applyPresetMath(
        r: Double,
        g: Double,
        b: Double,
        presetId: PresetID
    ) -> (r: Double, g: Double, b: Double) {
        var cr = r
        var cg = g
        var cb = b

        let luma = 0.299 * cr + 0.587 * cg + 0.114 * cb

        switch presetId {
        case .berryPink:
            let shadowLift = 0.07
            cr = cr * (1.0 - shadowLift) + shadowLift * 1.15
            cg = cg * (1.0 - shadowLift) + shadowLift * 0.95
            cb = cb * (1.0 - shadowLift) + shadowLift * 1.10

            let midMask = sin(luma * Double.pi)
            cr += midMask * 0.085
            cg += midMask * 0.025
            cb += midMask * 0.055

            if luma > 0.6 {
                let highMask = (luma - 0.6) / 0.4
                cr += highMask * 0.04
                cg += highMask * 0.02
                cb -= highMask * 0.02
            }

            cr = smoothCurve(cr, strength: 0.95)
            cg = smoothCurve(cg, strength: 0.95)
            cb = smoothCurve(cb, strength: 0.95)

        case .y2kDigicam:
            cr = cr * 0.94 + 0.03
            cg = cg * 0.95 + 0.045
            cb = cb * 0.96 + 0.06

            cr = pow(cr, 1.12) * 1.08
            cg = pow(cg, 1.08) * 1.05
            cb = pow(cb, 1.04) * 1.04

            if luma > 0.7 {
                let h = (luma - 0.7) / 0.3
                cr += h * 0.06
                cg += h * 0.06
                cb += h * 0.07
            }

        case .seoulPastel:
            let lift = 0.09
            cr = cr * (1.0 - lift) + lift * 1.05
            cg = cg * (1.0 - lift) + lift * 1.02
            cb = cb * (1.0 - lift) + lift * 1.12

            let avg = (cr + cg + cb) / 3.0
            cr = avg * 0.25 + cr * 0.75 + 0.02
            cg = avg * 0.20 + cg * 0.80 + 0.01
            cb = avg * 0.15 + cb * 0.85 + 0.04

        case .kodakGold:
            cr = pow(cr, 0.92) * 1.08 + 0.03
            cg = pow(cg, 0.96) * 1.02 + 0.02
            cb = pow(cb, 1.15) * 0.92

            if luma > 0.5 {
                let h = (luma - 0.5) / 0.5
                cr += h * 0.08
                cg += h * 0.05
                cb -= h * 0.04
            }

        case .life4cutsBw:
            var bw = 0.32 * cr + 0.55 * cg + 0.13 * cb
            bw = bw * 0.92 + 0.05
            bw = pow(bw, 0.95)
            if bw > 0.4 {
                bw += sin((bw - 0.4) * Double.pi) * 0.08
            }
            cr = bw
            cg = bw
            cb = bw

        case .summerBreeze:
            cr = pow(cr, 1.04) * 1.02
            cg = pow(cg, 0.95) * 1.05 + 0.02
            cb = pow(cb, 0.90) * 1.10 + 0.04

            if cg > cr && cb > cr {
                cb += 0.08
                cg += 0.04
            }
            if cr > cg && cb > cg {
                cr += 0.06
            }

        case .neutral:
            break
        }

        return (cr, cg, cb)
    }

    public static func lutByte(
        r: Double,
        g: Double,
        b: Double,
        presetId: PresetID
    ) -> (r: UInt8, g: UInt8, b: UInt8) {
        let t = applyPresetMath(r: r, g: g, b: b, presetId: presetId)
        return (
            clampToByte(t.r),
            clampToByte(t.g),
            clampToByte(t.b)
        )
    }

    public static func generateLutData(presetId: PresetID) -> [UInt8] {
        let size = lutSize
        let tex = texSize
        var buffer = [UInt8](repeating: 0, count: tex * tex * 4)

        for y in 0..<tex {
            let blockY = y / size
            let g = Double(y % size) / Double(size - 1)
            for x in 0..<tex {
                let blockX = x / size
                let blockIndex = blockY * 8 + blockX
                let r = Double(x % size) / Double(size - 1)
                let b = Double(blockIndex) / Double(size - 1)

                let transformed = applyPresetMath(r: r, g: g, b: b, presetId: presetId)
                let pixelIndex = (y * tex + x) * 4
                buffer[pixelIndex] = clampToByte(transformed.r)
                buffer[pixelIndex + 1] = clampToByte(transformed.g)
                buffer[pixelIndex + 2] = clampToByte(transformed.b)
                buffer[pixelIndex + 3] = 255
            }
        }

        return buffer
    }

    private static func clampToByte(_ value: Double) -> UInt8 {
        let clamped = min(1.0, max(0.0, value))
        return UInt8((clamped * 255.0).rounded())
    }
}
