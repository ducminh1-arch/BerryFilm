import Foundation

public enum PhotoboothThemeID: String, CaseIterable, Sendable, Equatable, Hashable {
    case peachBerry = "peach_berry"
    case mintCloud = "mint_cloud"
    case lavenderMist = "lavender_mist"
    case butterVanilla = "butter_vanilla"
    case matteCharcoal = "matte_charcoal"
    case pureWhite = "pure_white"
}

public struct PhotoboothTheme: Identifiable, Sendable, Equatable {
    public let id: PhotoboothThemeID
    public let name: String
    public let bgHex: String
    public let borderHex: String
    public let textHex: String
    public let subHex: String

    public init(
        id: PhotoboothThemeID,
        name: String,
        bgHex: String,
        borderHex: String,
        textHex: String,
        subHex: String
    ) {
        self.id = id
        self.name = name
        self.bgHex = bgHex
        self.borderHex = borderHex
        self.textHex = textHex
        self.subHex = subHex
    }
}

public enum PhotoboothThemes {
    public static let all: [PhotoboothTheme] = [
        PhotoboothTheme(id: .peachBerry, name: "Peach Berry", bgHex: "#ffd1dc", borderHex: "#ffb3c1", textHex: "#592938", subHex: "#8c485c"),
        PhotoboothTheme(id: .mintCloud, name: "Mint Cloud", bgHex: "#d8f3dc", borderHex: "#b7e4c7", textHex: "#1b4332", subHex: "#40916c"),
        PhotoboothTheme(id: .lavenderMist, name: "Lavender Mist", bgHex: "#e2d9f3", borderHex: "#cbb2fe", textHex: "#3c2a63", subHex: "#684d9f"),
        PhotoboothTheme(id: .butterVanilla, name: "Butter Vanilla", bgHex: "#fefae0", borderHex: "#faedcd", textHex: "#5c4d28", subHex: "#9c824a"),
        PhotoboothTheme(id: .matteCharcoal, name: "Matte Charcoal", bgHex: "#1e2022", borderHex: "#2d3033", textHex: "#f0f0f0", subHex: "#a0a5aa"),
        PhotoboothTheme(id: .pureWhite, name: "Pure White", bgHex: "#ffffff", borderHex: "#eef0f2", textHex: "#1e293b", subHex: "#64748b")
    ]

    public static let defaultTheme: PhotoboothTheme = all[0]

    public static func find(_ id: PhotoboothThemeID) -> PhotoboothTheme {
        all.first(where: { $0.id == id }) ?? defaultTheme
    }
}

public enum PhotoboothLayoutKind: String, CaseIterable, Sendable, Equatable, Hashable {
    case strip4 = "strip_4"
    case grid2x2 = "grid_2x2"
}

public struct PhotoboothRect: Sendable, Equatable {
    public let x: Int
    public let y: Int
    public let width: Int
    public let height: Int

    public init(x: Int, y: Int, width: Int, height: Int) {
        self.x = x
        self.y = y
        self.width = width
        self.height = height
    }
}

public struct CoverCropRect: Sendable, Equatable {
    public let x: Double
    public let y: Double
    public let width: Double
    public let height: Double

    public init(x: Double, y: Double, width: Double, height: Double) {
        self.x = x
        self.y = y
        self.width = width
        self.height = height
    }
}

public struct PhotoboothGeometry: Sendable, Equatable {
    public let canvasWidth: Int
    public let canvasHeight: Int
    public let photoWidth: Int
    public let photoHeight: Int
    public let margin: Int
    public let gap: Int
    public let footerHeight: Int
    public let footerCenterY: Int
    public let slots: [PhotoboothRect]

    public init(
        canvasWidth: Int,
        canvasHeight: Int,
        photoWidth: Int,
        photoHeight: Int,
        margin: Int,
        gap: Int,
        footerHeight: Int,
        footerCenterY: Int,
        slots: [PhotoboothRect]
    ) {
        self.canvasWidth = canvasWidth
        self.canvasHeight = canvasHeight
        self.photoWidth = photoWidth
        self.photoHeight = photoHeight
        self.margin = margin
        self.gap = gap
        self.footerHeight = footerHeight
        self.footerCenterY = footerCenterY
        self.slots = slots
    }
}

public enum PhotoboothLayout {
    public static let defaultTitle = "인생네컷"
    public static let defaultSubtitle = "BERRYFILM STUDIO"
    public static let defaultSticker = "🍓"
    public static let stickers: [String] = ["🍓", "🎀", "✨", "💖", "📸", "🌸"]

    public static func computeGeometry(
        layout: PhotoboothLayoutKind,
        targetWidth: Int = 1200
    ) -> PhotoboothGeometry {
        switch layout {
        case .strip4:
            let margin = 50
            let gap = 35
            let photoWidth = targetWidth - margin * 2
            let photoHeight = Int((Double(photoWidth) * 0.72).rounded())
            let footerHeight = 360
            let totalHeight = margin * 2 + photoHeight * 4 + gap * 3 + footerHeight
            let slots = (0..<4).map { i in
                PhotoboothRect(
                    x: margin,
                    y: margin + i * (photoHeight + gap),
                    width: photoWidth,
                    height: photoHeight
                )
            }
            return PhotoboothGeometry(
                canvasWidth: targetWidth,
                canvasHeight: totalHeight,
                photoWidth: photoWidth,
                photoHeight: photoHeight,
                margin: margin,
                gap: gap,
                footerHeight: footerHeight,
                footerCenterY: totalHeight - (footerHeight / 2),
                slots: slots
            )

        case .grid2x2:
            let margin = 45
            let gap = 30
            let photoWidth = Int((Double(targetWidth - margin * 2 - gap) / 2.0).rounded())
            let photoHeight = Int((Double(photoWidth) * 0.78).rounded())
            let footerHeight = 260
            let totalHeight = margin * 2 + photoHeight * 2 + gap + footerHeight
            let slots = (0..<4).map { i in
                let col = i % 2
                let row = i / 2
                return PhotoboothRect(
                    x: margin + col * (photoWidth + gap),
                    y: margin + row * (photoHeight + gap),
                    width: photoWidth,
                    height: photoHeight
                )
            }
            return PhotoboothGeometry(
                canvasWidth: targetWidth,
                canvasHeight: totalHeight,
                photoWidth: photoWidth,
                photoHeight: photoHeight,
                margin: margin,
                gap: gap,
                footerHeight: footerHeight,
                footerCenterY: totalHeight - (footerHeight / 2),
                slots: slots
            )
        }
    }

    public static func coverCropRect(
        sourceWidth: Double,
        sourceHeight: Double,
        targetWidth: Double,
        targetHeight: Double
    ) -> CoverCropRect {
        guard sourceWidth > 0, sourceHeight > 0, targetWidth > 0, targetHeight > 0 else {
            return CoverCropRect(x: 0, y: 0, width: max(0, sourceWidth), height: max(0, sourceHeight))
        }
        let srcAspect = sourceWidth / sourceHeight
        let dstAspect = targetWidth / targetHeight
        if srcAspect > dstAspect {
            let cropHeight = sourceHeight
            let cropWidth = sourceHeight * dstAspect
            let x = (sourceWidth - cropWidth) * 0.5
            return CoverCropRect(x: x, y: 0, width: cropWidth, height: cropHeight)
        } else {
            let cropWidth = sourceWidth
            let cropHeight = sourceWidth / dstAspect
            let y = (sourceHeight - cropHeight) * 0.5
            return CoverCropRect(x: 0, y: y, width: cropWidth, height: cropHeight)
        }
    }
}
