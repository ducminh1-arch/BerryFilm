import UIKit

public enum HapticsHelper {
    public static func shutter() {
        let heavy = UIImpactFeedbackGenerator(style: .heavy)
        let light = UIImpactFeedbackGenerator(style: .light)
        heavy.prepare()
        light.prepare()
        heavy.impactOccurred(intensity: 0.9)
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.065) {
            light.impactOccurred(intensity: 0.7)
        }
    }

    public static func beep(isFinal: Bool) {
        let generator = UIImpactFeedbackGenerator(style: isFinal ? .heavy : .light)
        generator.prepare()
        generator.impactOccurred(intensity: isFinal ? 1.0 : 0.6)
    }

    public static func presetChange() {
        impact(.light, intensity: 0.55)
    }

    public static func flipCamera() {
        impact(.medium, intensity: 0.65)
    }

    public static func dateToggle() {
        impact(.light, intensity: 0.45)
    }

    public static func ratio() {
        impact(.light, intensity: 0.55)
    }

    public static func videoModeToggle() {
        impact(.medium, intensity: 0.55)
    }

    public static func recordingStart() {
        impact(.medium, intensity: 0.8)
    }

    private static func impact(_ style: UIImpactFeedbackGenerator.FeedbackStyle, intensity: CGFloat) {
        let generator = UIImpactFeedbackGenerator(style: style)
        generator.prepare()
        generator.impactOccurred(intensity: intensity)
    }
}
