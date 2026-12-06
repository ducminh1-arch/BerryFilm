import Foundation

public enum LightLeakType: Int, CaseIterable, Sendable {
    case none = 0
    case warmPeach = 1
    case magentaStreak = 2
    case goldenHorizon = 3
}

public struct ShaderParams: Sendable, Equatable {
    public var grain: Float
    public var bloom: Float
    public var vignette: Float
    public var exposure: Float
    public var warmth: Float
    public var lutIntensity: Float
    public var contrast: Float
    public var tint: Float
    public var lightLeakType: Int
    public var lightLeakIntensity: Float

    public init(
        grain: Float = Presets.defaultPreset.grain,
        bloom: Float = Presets.defaultPreset.bloom,
        vignette: Float = Presets.defaultPreset.vignette,
        exposure: Float = Presets.defaultPreset.exposure,
        warmth: Float = Presets.defaultPreset.warmth,
        lutIntensity: Float = 1.0,
        contrast: Float = 1.04,
        tint: Float = 0.01,
        lightLeakType: Int = 0,
        lightLeakIntensity: Float = 0.0
    ) {
        self.grain = grain
        self.bloom = bloom
        self.vignette = vignette
        self.exposure = exposure
        self.warmth = warmth
        self.lutIntensity = lutIntensity
        self.contrast = contrast
        self.tint = tint
        self.lightLeakType = lightLeakType
        self.lightLeakIntensity = lightLeakIntensity
    }

    public static func fromPreset(_ preset: Preset) -> ShaderParams {
        ShaderParams(
            grain: preset.grain,
            bloom: preset.bloom,
            vignette: preset.vignette,
            exposure: preset.exposure,
            warmth: preset.warmth
        )
    }

    public func applyingPreset(_ preset: Preset) -> ShaderParams {
        var copy = self
        copy.grain = preset.grain
        copy.bloom = preset.bloom
        copy.vignette = preset.vignette
        copy.exposure = preset.exposure
        copy.warmth = preset.warmth
        return copy
    }
}
