import UIKit
import BerryFilmCore

public enum PhotoCompositor {
    public static func burnDateStampIfNeeded(
        _ image: UIImage,
        enabled: Bool,
        dateText: String = DateStamp.format()
    ) -> UIImage {
        guard enabled else { return image }

        let width = image.size.width
        let height = image.size.height
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true

        let renderer = UIGraphicsImageRenderer(size: CGSize(width: width, height: height), format: format)
        return renderer.image { _ in
            image.draw(in: CGRect(x: 0, y: 0, width: width, height: height))

            let fontSize = CGFloat(DateStamp.fontSize(forWidth: Int(width.rounded())))
            let font = UIFont.monospacedSystemFont(ofSize: fontSize, weight: .bold)

            let shadow = NSShadow()
            shadow.shadowColor = UIColor(red: 1.0, green: 120.0 / 255.0, blue: 40.0 / 255.0, alpha: 0.85)
            shadow.shadowBlurRadius = 8.0
            shadow.shadowOffset = .zero

            let attrs: [NSAttributedString.Key: Any] = [
                .font: font,
                .foregroundColor: UIColor(red: 1.0, green: 123.0 / 255.0, blue: 37.0 / 255.0, alpha: 1.0),
                .shadow: shadow
            ]

            let attrString = NSAttributedString(string: dateText, attributes: attrs)
            let textSize = attrString.size()
            let padX = width * 0.05
            let padY = height * 0.04
            let origin = CGPoint(
                x: width - padX - textSize.width,
                y: height - padY - textSize.height
            )
            attrString.draw(at: origin)
        }
    }

    public static func makeThumbnail(_ image: UIImage, targetWidth: CGFloat = 360) -> UIImage {
        let srcW = image.size.width
        let srcH = image.size.height
        guard srcW > 0, srcH > 0, srcW > targetWidth else { return image }

        let scale = targetWidth / srcW
        let targetSize = CGSize(width: targetWidth, height: (srcH * scale).rounded())
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true

        let renderer = UIGraphicsImageRenderer(size: targetSize, format: format)
        return renderer.image { _ in
            image.draw(in: CGRect(origin: .zero, size: targetSize))
        }
    }
}
