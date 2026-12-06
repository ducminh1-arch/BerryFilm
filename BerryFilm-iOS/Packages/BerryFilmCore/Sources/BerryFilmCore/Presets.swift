import Foundation

public enum PresetID: String, CaseIterable, Sendable, Equatable, Hashable {
    case berryPink = "berry_pink"
    case y2kDigicam = "y2k_digicam"
    case seoulPastel = "seoul_pastel"
    case kodakGold = "kodak_gold"
    case life4cutsBw = "life4cuts_bw"
    case summerBreeze = "summer_breeze"
    case neutral = "neutral"
}

public struct Preset: Identifiable, Sendable, Equatable {
    public let id: PresetID
    public let name: String
    public let krName: String
    public let desc: String
    public let colorTagHex: String
    public let grain: Float
    public let bloom: Float
    public let vignette: Float
    public let exposure: Float
    public let warmth: Float

    public init(
        id: PresetID,
        name: String,
        krName: String,
        desc: String,
        colorTagHex: String,
        grain: Float,
        bloom: Float,
        vignette: Float,
        exposure: Float,
        warmth: Float
    ) {
        self.id = id
        self.name = name
        self.krName = krName
        self.desc = desc
        self.colorTagHex = colorTagHex
        self.grain = grain
        self.bloom = bloom
        self.vignette = vignette
        self.exposure = exposure
        self.warmth = warmth
    }
}

public enum Presets {
    public static let all: [Preset] = [
        Preset(
            id: .berryPink,
            name: "Berry Pink",
            krName: "베리 핑크",
            desc: "Tone da trắng hồng tự nhiên, highlight kem mộng mơ, bóng tím pastel nhẹ",
            colorTagHex: "#ffb6c1",
            grain: 0.07,
            bloom: 0.18,
            vignette: 0.15,
            exposure: 0.06,
            warmth: 0.04
        ),
        Preset(
            id: .y2kDigicam,
            name: "Digi-Cam 2000",
            krName: "디카 2000",
            desc: "Màu máy ảnh KTS Y2K cảm biến CCD, tương phản sắc nét, bóng ngả xanh cyan",
            colorTagHex: "#6ee7b7",
            grain: 0.05,
            bloom: 0.22,
            vignette: 0.22,
            exposure: 0.08,
            warmth: -0.05
        ),
        Preset(
            id: .seoulPastel,
            name: "Seoul Mood",
            krName: "서울 무드",
            desc: "Phong cách quán cafe Seoul trong trẻo, tương phản mềm mại, màu sắc êm dịu",
            colorTagHex: "#c4b5fd",
            grain: 0.06,
            bloom: 0.16,
            vignette: 0.12,
            exposure: 0.05,
            warmth: 0.02
        ),
        Preset(
            id: .kodakGold,
            name: "Classic 35mm",
            krName: "필름 골드",
            desc: "Chất film nhựa 35mm hoài cổ, ánh vàng hoàng hôn ấm áp, màu film đậm đà",
            colorTagHex: "#fcd34d",
            grain: 0.12,
            bloom: 0.14,
            vignette: 0.30,
            exposure: 0.02,
            warmth: 0.15
        ),
        Preset(
            id: .life4cutsBw,
            name: "Life4Cuts Mono",
            krName: "인생네컷 흑백",
            desc: "Đen trắng Photobooth studio Hàn Quốc, tone da sáng bừng, bóng nhung mềm",
            colorTagHex: "#9ca3af",
            grain: 0.09,
            bloom: 0.20,
            vignette: 0.25,
            exposure: 0.05,
            warmth: 0.00
        ),
        Preset(
            id: .summerBreeze,
            name: "Summer Breeze",
            krName: "청량 여름",
            desc: "Tone xanh ngọc bích biển đảo Jeju, nắng trong veo rực rỡ và tươi mát",
            colorTagHex: "#38bdf8",
            grain: 0.06,
            bloom: 0.15,
            vignette: 0.18,
            exposure: 0.07,
            warmth: -0.04
        ),
        Preset(
            id: .neutral,
            name: "Original Clean",
            krName: "원본",
            desc: "Màu sắc gốc không qua bộ lọc màu",
            colorTagHex: "#e2e8f0",
            grain: 0.00,
            bloom: 0.00,
            vignette: 0.00,
            exposure: 0.00,
            warmth: 0.00
        )
    ]

    public static let defaultPreset: Preset = all[0]

    public static func find(_ id: PresetID) -> Preset {
        all.first(where: { $0.id == id }) ?? defaultPreset
    }
}
