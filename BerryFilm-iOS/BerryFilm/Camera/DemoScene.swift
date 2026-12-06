import Foundation
import CoreGraphics
import UIKit

public final class DemoScene {
    public static let width: Int = 1280
    public static let height: Int = 960

    public private(set) var pixelBuffer: [UInt8]
    private let colorSpace = CGColorSpaceCreateDeviceRGB()

    public init() {
        let bytesPerRow = Self.width * 4
        self.pixelBuffer = [UInt8](repeating: 0, count: bytesPerRow * Self.height)
    }

    public func render(timeMs: Double) {
        let bytesPerRow = Self.width * 4
        let bitmapInfo = CGBitmapInfo.byteOrder32Little.rawValue | CGImageAlphaInfo.premultipliedFirst.rawValue
        pixelBuffer.withUnsafeMutableBytes { ptr in
            guard let base = ptr.baseAddress,
                  let ctx = CGContext(
                    data: base,
                    width: Self.width,
                    height: Self.height,
                    bitsPerComponent: 8,
                    bytesPerRow: bytesPerRow,
                    space: colorSpace,
                    bitmapInfo: bitmapInfo
                  ) else {
                return
            }

            let w = CGFloat(Self.width)
            let h = CGFloat(Self.height)

            // Flip Y so coordinates match HTML5 Canvas top-left origin
            ctx.saveGState()
            ctx.translateBy(x: 0, y: h)
            ctx.scaleBy(x: 1, y: -1)

            // 1. Studio pastel gradient background
            let gradColors = [
                UIColor(red: 1.0, green: 238.0 / 255.0, blue: 242.0 / 255.0, alpha: 1.0).cgColor,
                UIColor(red: 253.0 / 255.0, green: 226.0 / 255.0, blue: 228.0 / 255.0, alpha: 1.0).cgColor,
                UIColor(red: 223.0 / 255.0, green: 231.0 / 255.0, blue: 253.0 / 255.0, alpha: 1.0).cgColor
            ] as CFArray
            if let gradient = CGGradient(colorsSpace: colorSpace, colors: gradColors, locations: [0.0, 0.5, 1.0]) {
                ctx.drawLinearGradient(gradient, start: .zero, end: CGPoint(x: w, y: h), options: [])
            }

            // 2. Moving soft radial light
            let lightX = w * 0.5 + CGFloat(sin(timeMs * 0.001) * 100.0)
            let lightY = h * 0.4 + CGFloat(cos(timeMs * 0.0012) * 60.0)
            let lightCenter = CGPoint(x: lightX, y: lightY)
            let radialColors = [
                UIColor(red: 1.0, green: 1.0, blue: 1.0, alpha: 0.8).cgColor,
                UIColor(red: 1.0, green: 220.0 / 255.0, blue: 230.0 / 255.0, alpha: 0.0).cgColor
            ] as CFArray
            if let radial = CGGradient(colorsSpace: colorSpace, colors: radialColors, locations: [0.0, 1.0]) {
                ctx.drawRadialGradient(
                    radial,
                    startCenter: lightCenter,
                    startRadius: 50,
                    endCenter: lightCenter,
                    endRadius: 400,
                    options: [.drawsAfterEndLocation]
                )
            }

            // 3. Cartoon portrait
            ctx.saveGState()
            ctx.translateBy(x: w * 0.5, y: h * 0.52)

            // Pastel shirt
            ctx.setFillColor(UIColor(red: 189.0 / 255.0, green: 224.0 / 255.0, blue: 254.0 / 255.0, alpha: 1.0).cgColor)
            ctx.fillEllipse(in: CGRect(x: -220, y: 260 - 160, width: 440, height: 320))

            // Neck
            ctx.setFillColor(UIColor(red: 1.0, green: 223.0 / 255.0, blue: 186.0 / 255.0, alpha: 1.0).cgColor)
            ctx.fill(CGRect(x: -35, y: 90, width: 70, height: 80))

            // Back hair
            ctx.setFillColor(UIColor(red: 43.0 / 255.0, green: 45.0 / 255.0, blue: 66.0 / 255.0, alpha: 1.0).cgColor)
            ctx.fillEllipse(in: CGRect(x: -140, y: 40 - 170, width: 280, height: 340))

            // Face
            ctx.setFillColor(UIColor(red: 1.0, green: 229.0 / 255.0, blue: 217.0 / 255.0, alpha: 1.0).cgColor)
            ctx.fillEllipse(in: CGRect(x: -95, y: 40 - 120, width: 190, height: 240))

            // Berry Pink cheeks
            ctx.setFillColor(UIColor(red: 1.0, green: 154.0 / 255.0, blue: 162.0 / 255.0, alpha: 0.45).cgColor)
            ctx.fillEllipse(in: CGRect(x: -45 - 25, y: 60 - 16, width: 50, height: 32))
            ctx.fillEllipse(in: CGRect(x: 45 - 25, y: 60 - 16, width: 50, height: 32))

            // Eyes & smile
            ctx.setStrokeColor(UIColor(red: 61.0 / 255.0, green: 64.0 / 255.0, blue: 91.0 / 255.0, alpha: 1.0).cgColor)
            ctx.setLineWidth(4.0)
            ctx.setLineCap(.round)

            ctx.beginPath()
            ctx.addArc(center: CGPoint(x: -35, y: 30), radius: 16, startAngle: 0.1 * .pi, endAngle: 0.9 * .pi, clockwise: false)
            ctx.strokePath()

            ctx.beginPath()
            ctx.addArc(center: CGPoint(x: 35, y: 30), radius: 16, startAngle: 0.1 * .pi, endAngle: 0.9 * .pi, clockwise: false)
            ctx.strokePath()

            ctx.beginPath()
            ctx.addArc(center: CGPoint(x: 0, y: 80), radius: 22, startAngle: 0.1 * .pi, endAngle: 0.9 * .pi, clockwise: false)
            ctx.strokePath()

            // Berry lips
            ctx.setFillColor(UIColor(red: 235.0 / 255.0, green: 87.0 / 255.0, blue: 87.0 / 255.0, alpha: 0.6).cgColor)
            ctx.fillEllipse(in: CGRect(x: -15, y: 95 - 8, width: 30, height: 16))

            // Bangs
            ctx.setFillColor(UIColor(red: 43.0 / 255.0, green: 45.0 / 255.0, blue: 66.0 / 255.0, alpha: 1.0).cgColor)
            ctx.fillEllipse(in: CGRect(x: -105, y: -50 - 55, width: 210, height: 110))

            // Strawberry hair clip
            UIGraphicsPushContext(ctx)
            let clipAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.systemFont(ofSize: 36)
            ]
            NSString(string: "🍓").draw(at: CGPoint(x: 40, y: -76), withAttributes: clipAttrs)
            UIGraphicsPopContext()

            ctx.restoreGState()

            // 4. Sample Mode Badge
            let badgeRect = CGRect(x: 30, y: 30, width: 240, height: 44)
            let badgePath = UIBezierPath(roundedRect: badgeRect, cornerRadius: 12)
            ctx.setFillColor(UIColor(red: 0, green: 0, blue: 0, alpha: 0.4).cgColor)
            ctx.addPath(badgePath.cgPath)
            ctx.fillPath()

            UIGraphicsPushContext(ctx)
            let badgeAttrs: [NSAttributedString.Key: Any] = [
                .font: UIFont.monospacedSystemFont(ofSize: 15, weight: .bold),
                .foregroundColor: UIColor.white
            ]
            NSString(string: "● SAMPLE MODE (DEMO)").draw(at: CGPoint(x: 44, y: 42), withAttributes: badgeAttrs)
            UIGraphicsPopContext()

            ctx.restoreGState()
        }
    }
}
