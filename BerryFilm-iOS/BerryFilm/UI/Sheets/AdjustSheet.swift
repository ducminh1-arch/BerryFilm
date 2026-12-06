import SwiftUI
import BerryFilmCore

public struct BerryFilmModalOverlay<Content: View>: View {
    public let title: String
    public let onDismiss: () -> Void
    public let content: () -> Content

    public init(
        title: String,
        onDismiss: @escaping () -> Void,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self.title = title
        self.onDismiss = onDismiss
        self.content = content
    }

    public var body: some View {
        GeometryReader { proxy in
            ZStack {
                BerryFilmTokens.bgDark.opacity(0.6)
                    .background(.ultraThinMaterial)
                    .ignoresSafeArea()
                    .onTapGesture {
                        onDismiss()
                    }

                VStack(spacing: 16) {
                    HStack(spacing: 12) {
                        Text(title)
                            .font(BerryFilmTokens.outfit(18, weight: .bold))
                            .foregroundColor(BerryFilmTokens.textPrimary)
                            .lineLimit(2)

                        Spacer()

                        Button(action: onDismiss) {
                            Text("✕")
                                .font(.system(size: 15, weight: .semibold))
                                .foregroundColor(BerryFilmTokens.textSecondary)
                                .frame(width: 32, height: 32)
                                .background(BerryFilmTokens.closeBtnBg)
                                .clipShape(Circle())
                        }
                        .buttonStyle(.plain)
                        .accessibilityLabel(BerryFilmStrings.cdCloseModal)
                        .accessibilityIdentifier("btn_close_modal")
                    }

                    ScrollView(showsIndicators: false) {
                        content()
                    }
                }
                .padding(22)
                .frame(maxWidth: 440)
                .frame(maxHeight: proxy.size.height * 0.9)
                .background(Color.white)
                .cornerRadius(BerryFilmTokens.radiusModal)
                .shadow(color: Color.black.opacity(0.22), radius: 24, x: 0, y: 12)
                .padding(.horizontal, 16)
            }
        }
    }
}

public struct AdjustSheet: View {
    @Binding public var params: ShaderParams
    public let onDismiss: () -> Void

    public init(params: Binding<ShaderParams>, onDismiss: @escaping () -> Void) {
        self._params = params
        self.onDismiss = onDismiss
    }

    public var body: some View {
        BerryFilmModalOverlay(
            title: BerryFilmStrings.adjustTitle,
            onDismiss: onDismiss
        ) {
            VStack(spacing: 14) {
                AdjustSliderRow(
                    label: BerryFilmStrings.adjustGrainLabel,
                    valueText: "\(Int((params.grain * 100).rounded()))%",
                    value: Binding(
                        get: { Double(params.grain) },
                        set: { params.grain = Float($0) }
                    ),
                    range: 0.0...0.35,
                    step: 0.01
                )

                AdjustSliderRow(
                    label: BerryFilmStrings.adjustBloomLabel,
                    valueText: "\(Int((params.bloom * 100).rounded()))%",
                    value: Binding(
                        get: { Double(params.bloom) },
                        set: { params.bloom = Float($0) }
                    ),
                    range: 0.0...0.5,
                    step: 0.01
                )

                AdjustSliderRow(
                    label: BerryFilmStrings.adjustVignetteLabel,
                    valueText: "\(Int((params.vignette * 100).rounded()))%",
                    value: Binding(
                        get: { Double(params.vignette) },
                        set: { params.vignette = Float($0) }
                    ),
                    range: 0.0...0.6,
                    step: 0.01
                )

                AdjustSliderRow(
                    label: BerryFilmStrings.adjustExposureLabel,
                    valueText: "\(Int((params.exposure * 100).rounded()))",
                    value: Binding(
                        get: { Double(params.exposure) },
                        set: { params.exposure = Float($0) }
                    ),
                    range: -0.3...0.3,
                    step: 0.01
                )

                AdjustSliderRow(
                    label: BerryFilmStrings.adjustWarmthLabel,
                    valueText: "\(Int((params.warmth * 100).rounded()))",
                    value: Binding(
                        get: { Double(params.warmth) },
                        set: { params.warmth = Float($0) }
                    ),
                    range: -0.15...0.15,
                    step: 0.01
                )

                VStack(alignment: .leading, spacing: 6) {
                    Text(BerryFilmStrings.adjustLeakTypeLabel)
                        .font(BerryFilmTokens.outfit(13, weight: .semibold))
                        .foregroundColor(BerryFilmTokens.textPrimary)

                    Picker(BerryFilmStrings.adjustLeakTypeLabel, selection: $params.lightLeakType) {
                        Text(BerryFilmStrings.adjustLeakNone).tag(0)
                        Text(BerryFilmStrings.adjustLeak1).tag(1)
                        Text(BerryFilmStrings.adjustLeak2).tag(2)
                        Text(BerryFilmStrings.adjustLeak3).tag(3)
                    }
                    .pickerStyle(.menu)
                    .tint(BerryFilmTokens.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                    .background(BerryFilmTokens.inputBg)
                    .cornerRadius(12)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12)
                            .stroke(BerryFilmTokens.inputBorder, lineWidth: 1)
                    )
                }

                AdjustSliderRow(
                    label: BerryFilmStrings.adjustLeakIntensityLabel,
                    valueText: "\(Int((params.lightLeakIntensity * 100).rounded()))%",
                    value: Binding(
                        get: { Double(params.lightLeakIntensity) },
                        set: { params.lightLeakIntensity = Float($0) }
                    ),
                    range: 0.0...0.8,
                    step: 0.02
                )
            }
            .padding(.bottom, 6)
        }
    }
}

private struct AdjustSliderRow: View {
    let label: String
    let valueText: String
    @Binding var value: Double
    let range: ClosedRange<Double>
    let step: Double

    var body: some View {
        VStack(spacing: 4) {
            HStack {
                Text(label)
                    .font(BerryFilmTokens.outfit(13, weight: .semibold))
                    .foregroundColor(BerryFilmTokens.textPrimary)
                Spacer()
                Text(valueText)
                    .font(.system(size: 12.5, weight: .bold, design: .monospaced))
                    .foregroundColor(BerryFilmTokens.primaryPink)
            }

            Slider(value: $value, in: range, step: step)
                .tint(BerryFilmTokens.primaryPink)
        }
    }
}
