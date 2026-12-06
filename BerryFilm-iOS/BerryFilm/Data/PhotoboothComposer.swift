import UIKit
import BerryFilmCore

public enum PhotoboothComposer {
    public static func compose(
        shots: [UIImage?],
        themeId: PhotoboothThemeID,
        layout: PhotoboothLayoutKind,
        title: String,
        sticker: String,
        enableDateStamp: Bool,
        targetWidth: Int,
        dateText: String = DateStamp.format()
    ) -> UIImage {
        let theme = PhotoboothThemes.find(themeId)
        let geometry = PhotoboothLayout.computeGeometry(layout: layout, targetWidth: targetWidth)

        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true

        let canvasSize = CGSize(width: geometry.canvasWidth, height: geometry.canvasHeight)
        let renderer = UIGraphicsImageRenderer(size: canvasSize, format: format)

        return renderer.image { ctx in
            let cgCtx = ctx.cgContext

            // 1. Background
            cgCtx.setFillColor(uiColor(hex: theme.bgHex).cgColor)
            cgCtx.fill(CGRect(origin: .zero, size: canvasSize))

            // 2. Photo slots
            let borderColor = uiColor(hex: theme.borderHex)
            let placeholderBg = uiColor(hex: "#f3f4f6")
            let placeholderTextColor = uiColor(hex: "#9ca3af")
            let placeholderFontSize: CGFloat = (layout == .strip4) ? 32 : 28

            for i in 0..<4 {
                let slot = geometry.slots[i]
                let borderRect = CGRect(
                    x: slot.x - 4,
                    y: slot.y - 4,
                    width: slot.width + 8,
                    height: slot.height + 8
                )
                cgCtx.setFillColor(borderColor.cgColor)
                cgCtx.fill(borderRect)

                let slotRect = CGRect(x: slot.x, y: slot.y, width: slot.width, height: slot.height)
                let shotImage: UIImage? = (i < shots.count) ? shots[i] : nil

                if let shot = shotImage, let cgShot = shot.cgImage {
                    let crop = PhotoboothLayout.coverCropRect(
                        sourceWidth: Double(cgShot.width),
                        sourceHeight: Double(cgShot.height),
                        targetWidth: Double(slot.width),
                        targetHeight: Double(slot.height)
                    )
                    let cropRect = CGRect(x: crop.x, y: crop.y, width: crop.width, height: crop.height)
                    if let croppedCg = cgShot.cropping(to: cropRect) {
                        UIImage(cgImage: croppedCg, scale: 1.0, orientation: .up).draw(in: slotRect)
                    } else {
                        shot.draw(in: slotRect)
                    }
                } else {
                    cgCtx.setFillColor(placeholderBg.cgColor)
                    cgCtx.fill(slotRect)

                    let label = "Shot #\(i + 1)"
                    let attrs: [NSAttributedString.Key: Any] = [
                        .font: UIFont.systemFont(ofSize: placeholderFontSize, weight: .bold),
                        .foregroundColor: placeholderTextColor
                    ]
                    drawCenteredText(
                        label,
                        attributes: attrs,
                        centerX: slotRect.midX,
                        centerY: slotRect.midY
                    )
                }
            }

            // 3. Footer
            let centerX = CGFloat(geometry.canvasWidth) * 0.5
            let centerY = CGFloat(geometry.footerCenterY)

            if !sticker.isEmpty {
                let stickerAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.systemFont(ofSize: 48)
                ]
                drawCenteredText(
                    sticker,
                    attributes: stickerAttrs,
                    centerX: centerX,
                    centerY: centerY - 60
                )
            }

            let trimmedTitle = title.trimmingCharacters(in: .whitespacesAndNewlines)
            let effectiveTitle = trimmedTitle.isEmpty ? PhotoboothLayout.defaultTitle : trimmedTitle
            let titleFont = UIFont(name: "Outfit-Bold", size: 44) ?? UIFont.systemFont(ofSize: 44, weight: .bold)
            let titleAttrs: [NSAttributedString.Key: Any] = [
                .font: titleFont,
                .foregroundColor: uiColor(hex: theme.textHex),
                .kern: 4.0
            ]
            drawCenteredText(
                effectiveTitle,
                attributes: titleAttrs,
                centerX: centerX,
                centerY: centerY - 8
            )

            let subFont = UIFont(name: "Outfit-SemiBold", size: 20) ?? UIFont.systemFont(ofSize: 20, weight: .semibold)
            let subAttrs: [NSAttributedString.Key: Any] = [
                .font: subFont,
                .foregroundColor: uiColor(hex: theme.subHex),
                .kern: 6.0
            ]
            drawCenteredText(
                PhotoboothLayout.defaultSubtitle,
                attributes: subAttrs,
                centerX: centerX,
                centerY: centerY + 36
            )

            if enableDateStamp {
                let dateAttrs: [NSAttributedString.Key: Any] = [
                    .font: UIFont.monospacedSystemFont(ofSize: 24, weight: .bold),
                    .foregroundColor: uiColor(hex: "#ff6b35")
                ]
                drawCenteredText(
                    dateText,
                    attributes: dateAttrs,
                    centerX: centerX,
                    centerY: centerY + 74
                )
            }
        }
    }

    private static func drawCenteredText(
        _ text: String,
        attributes: [NSAttributedString.Key: Any],
        centerX: CGFloat,
        centerY: CGFloat
    ) {
        let attrStr = NSAttributedString(string: text, attributes: attributes)
        let size = attrStr.size()
        let origin = CGPoint(
            x: centerX - size.width * 0.5,
            y: centerY - size.height * 0.5
        )
        attrStr.draw(at: origin)
    }

    private static func uiColor(hex: String) -> UIColor {
        let cleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let r = CGFloat((int >> 16) & 0xFF) / 255.0
        let g = CGFloat((int >> 8) & 0xFF) / 255.0
        let b = CGFloat(int & 0xFF) / 255.0
        return UIColor(red: r, green: g, blue: b, alpha: 1.0)
    }
}
