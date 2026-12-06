import SwiftUI

public enum BerryFilmTokens {
    // Design tokens (A2)
    public static let bgMain = Color(hex: "#f5edf0")
    public static let bgPhone = Color(hex: "#fdfafb")
    public static let bgDark = Color(hex: "#121316")
    public static let cameraBody = Color(hex: "#fbf9fa")
    public static let cameraBorder = Color(hex: "#ebdce3")
    public static let primaryPink = Color(hex: "#ff85a1")
    public static let primaryPinkDark = Color(hex: "#ff506e")
    public static let accentPeach = Color(hex: "#ffafcc")
    public static let accentMint = Color(hex: "#bbf7d0")
    public static let accentLilac = Color(hex: "#e9d5ff")
    public static let textPrimary = Color(hex: "#2d2a32")
    public static let textSecondary = Color(hex: "#7e7a85")
    public static let dateOrange = Color(hex: "#ff7828")
    public static let shutterOuter = Color(hex: "#ffd6e0")
    public static let shutterOuterRim = Color(hex: "#ffc2d1")
    public static let shutterInner = Color(hex: "#ff758f")
    public static let recRed = Color(hex: "#ef4444")
    public static let recLightRed = Color(hex: "#f87171")
    public static let recOuterRed = Color(hex: "#fecaca")
    public static let recOuterDarkRed = Color(hex: "#fca5a5")
    public static let closeBtnBg = Color(hex: "#f1edf0")
    public static let inputBg = Color(hex: "#faf7f8")
    public static let inputBorder = Color(hex: "#e6dce2")

    // Radii
    public static let radiusCamera: CGFloat = 32
    public static let radiusLCD: CGFloat = 20
    public static let radiusModal: CGFloat = 28
    public static let radiusButton: CGFloat = 16
    public static let radiusIconBtn: CGFloat = 12

    // Page background gradient
    public static let pageGradient = LinearGradient(
        colors: [
            Color(hex: "#ffe5ec"),
            Color(hex: "#f0e6ef"),
            Color(hex: "#dbe4ee")
        ],
        startPoint: .topLeading,
        endPoint: .bottomTrailing
    )

    public static let primaryButtonGradient = LinearGradient(
        colors: [primaryPink, primaryPinkDark],
        startPoint: .topLeading,
        endPoint: .bottomTrailing
    )

    public enum OutfitWeight {
        case light
        case regular
        case medium
        case semibold
        case bold

        var fontName: String {
            switch self {
            case .light: return "Outfit-Light"
            case .regular: return "Outfit-Regular"
            case .medium: return "Outfit-Medium"
            case .semibold: return "Outfit-SemiBold"
            case .bold: return "Outfit-Bold"
            }
        }
    }

    public static func outfit(_ size: CGFloat, weight: OutfitWeight = .regular) -> Font {
        Font.custom(weight.fontName, size: size)
    }
}

public extension Color {
    init(hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let r, g, b, a: UInt64
        switch cleaned.count {
        case 6:
            (r, g, b, a) = ((int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF, 255)
        case 8:
            (r, g, b, a) = ((int >> 24) & 0xFF, (int >> 16) & 0xFF, (int >> 8) & 0xFF, int & 0xFF)
        default:
            (r, g, b, a) = (0, 0, 0, 255)
        }
        self.init(
            .sRGB,
            red: Double(r) / 255.0,
            green: Double(g) / 255.0,
            blue: Double(b) / 255.0,
            opacity: Double(a) / 255.0
        )
    }
}
