import SwiftUI
import BerryFilmCore

public struct CameraHeader: View {
    public let aspectRatioLabel: String
    public let isDateStampEnabled: Bool
    public let isVideoMode: Bool
    public let isRecording: Bool
    public let onRatioTap: () -> Void
    public let onDateStampTap: () -> Void
    public let onFlipTap: () -> Void
    public let onVideoModeTap: () -> Void
    public let onUploadTap: () -> Void

    public init(
        aspectRatioLabel: String,
        isDateStampEnabled: Bool,
        isVideoMode: Bool,
        isRecording: Bool,
        onRatioTap: @escaping () -> Void,
        onDateStampTap: @escaping () -> Void,
        onFlipTap: @escaping () -> Void,
        onVideoModeTap: @escaping () -> Void,
        onUploadTap: @escaping () -> Void
    ) {
        self.aspectRatioLabel = aspectRatioLabel
        self.isDateStampEnabled = isDateStampEnabled
        self.isVideoMode = isVideoMode
        self.isRecording = isRecording
        self.onRatioTap = onRatioTap
        self.onDateStampTap = onDateStampTap
        self.onFlipTap = onFlipTap
        self.onVideoModeTap = onVideoModeTap
        self.onUploadTap = onUploadTap
    }

    public var body: some View {
        HStack(spacing: 6) {
            HStack(spacing: 5) {
                Text("🍓")
                    .font(.system(size: 18))

                VStack(alignment: .leading, spacing: 1) {
                    Text(BerryFilmStrings.brandName)
                        .font(BerryFilmTokens.outfit(17.5, weight: .bold))
                        .foregroundColor(BerryFilmTokens.textPrimary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)

                    Text(BerryFilmStrings.modelTag)
                        .font(BerryFilmTokens.outfit(9.5, weight: .semibold))
                        .tracking(0.5)
                        .foregroundColor(BerryFilmTokens.primaryPink)
                        .padding(.horizontal, 6)
                        .padding(.vertical, 1.5)
                        .background(BerryFilmTokens.primaryPink.opacity(0.12))
                        .cornerRadius(20)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }
            }

            Spacer(minLength: 4)

            HStack(spacing: 6) {
                HeaderButton(
                    isActive: false,
                    isDisabled: isRecording,
                    minWidth: 38,
                    horizontalPadding: 9,
                    accessibilityLabel: BerryFilmStrings.cdRatioBtn,
                    action: onRatioTap
                ) {
                    Text(aspectRatioLabel)
                        .font(BerryFilmTokens.outfit(12, weight: .bold))
                        .foregroundColor(BerryFilmTokens.textPrimary)
                        .lineLimit(1)
                        .minimumScaleFactor(0.8)
                }

                HeaderButton(
                    isActive: isDateStampEnabled,
                    isDisabled: isRecording,
                    minWidth: 38,
                    horizontalPadding: 0,
                    accessibilityLabel: BerryFilmStrings.cdDateStampBtn,
                    action: onDateStampTap
                ) {
                    Text("'98")
                        .font(BerryFilmTokens.outfit(12.5, weight: .bold))
                        .foregroundColor(isDateStampEnabled ? .white : BerryFilmTokens.textPrimary)
                }

                HeaderButton(
                    isActive: false,
                    isDisabled: isRecording,
                    minWidth: 38,
                    horizontalPadding: 0,
                    accessibilityLabel: BerryFilmStrings.cdFlipCamBtn,
                    action: onFlipTap
                ) {
                    Text("🔄")
                        .font(.system(size: 16))
                }

                HeaderButton(
                    isActive: isVideoMode,
                    isDisabled: isRecording,
                    activeColor: BerryFilmTokens.recRed,
                    minWidth: 38,
                    horizontalPadding: 0,
                    accessibilityLabel: BerryFilmStrings.cdVideoModeBtn,
                    action: onVideoModeTap
                ) {
                    Text("🎥")
                        .font(.system(size: 16))
                }

                HeaderButton(
                    isActive: false,
                    isDisabled: isRecording,
                    minWidth: 38,
                    horizontalPadding: 0,
                    accessibilityLabel: BerryFilmStrings.cdUploadBtn,
                    action: onUploadTap
                ) {
                    Text("📁")
                        .font(.system(size: 16))
                }
            }
        }
        .opacity(isRecording ? 0.35 : 1.0)
    }
}

private struct HeaderButton<Content: View>: View {
    let isActive: Bool
    let isDisabled: Bool
    var activeColor: Color = BerryFilmTokens.primaryPink
    let minWidth: CGFloat
    let horizontalPadding: CGFloat
    let accessibilityLabel: String
    let action: () -> Void
    let content: () -> Content

    var body: some View {
        Button(action: action) {
            content()
                .padding(.horizontal, horizontalPadding)
                .frame(minWidth: minWidth, minHeight: 38, maxHeight: 38)
                .background(isActive ? activeColor : Color.white.opacity(0.8))
                .cornerRadius(BerryFilmTokens.radiusIconBtn)
                .overlay(
                    RoundedRectangle(cornerRadius: BerryFilmTokens.radiusIconBtn)
                        .stroke(isActive ? activeColor : BerryFilmTokens.inputBorder, lineWidth: 1)
                )
        }
        .buttonStyle(.plain)
        .disabled(isDisabled)
        .accessibilityLabel(accessibilityLabel)
    }
}

public struct ViewfinderViewport: View {
    public let renderEngine: RenderEngine
    public let aspectRatio: AspectRatioOption
    public let fps: Int
    public let isRecording: Bool
    public let recordingTimeText: String
    public let isDateStampEnabled: Bool
    public let dateStampText: String
    public let flashVisible: Bool

    @State private var pulseOpacity: Double = 1.0

    public var body: some View {
        ZStack {
            Color.black

            MetalView(renderEngine: renderEngine)

            // Viewfinder HUD Overlay
            VStack {
                HStack(spacing: 6) {
                    HStack(spacing: 5) {
                        Circle()
                            .fill(BerryFilmTokens.recRed)
                            .frame(width: 6, height: 6)
                            .opacity(pulseOpacity)
                        Text(BerryFilmStrings.hudRecLive)
                    }
                    .modifier(HudBadgeStyle())

                    if isRecording {
                        Text("● \(recordingTimeText)")
                            .font(.system(size: 11.5, weight: .bold, design: .monospaced))
                            .foregroundColor(.white)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(BerryFilmTokens.recRed.opacity(0.9))
                            .cornerRadius(6)
                    }

                    Spacer()

                    Text("\(fps) FPS")
                        .modifier(HudBadgeStyle())
                }

                Spacer()

                // Center 44x44 Reticle
                ZStack {
                    RoundedRectangle(cornerRadius: 8)
                        .stroke(Color.white.opacity(0.4), lineWidth: 1.5)
                        .frame(width: 44, height: 44)
                    Rectangle()
                        .fill(Color.white.opacity(0.35))
                        .frame(width: 14, height: 1)
                    Rectangle()
                        .fill(Color.white.opacity(0.35))
                        .frame(width: 1, height: 14)
                }

                Spacer()

                HStack {
                    Text(BerryFilmStrings.hudIso)
                        .modifier(HudBadgeStyle())

                    Spacer()

                    Text(dateStampText)
                        .font(.system(size: 13.5, weight: .bold, design: .monospaced))
                        .foregroundColor(BerryFilmTokens.dateOrange)
                        .shadow(color: BerryFilmTokens.dateOrange.opacity(0.85), radius: 4, x: 0, y: 0)
                        .opacity(isDateStampEnabled ? 1.0 : 0.0)
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)

            // 350ms White Flash Overlay
            Color.white
                .opacity(flashVisible ? 0.92 : 0.0)
                .animation(.easeOut(duration: 0.35), value: flashVisible)
                .allowsHitTesting(false)
        }
        .aspectRatio(aspectRatio.aspectValue, contentMode: .fit)
        .clipShape(RoundedRectangle(cornerRadius: BerryFilmTokens.radiusLCD))
        .onAppear {
            withAnimation(.easeInOut(duration: 0.9).repeatForever(autoreverses: true)) {
                pulseOpacity = 0.3
            }
        }
    }
}

private struct HudBadgeStyle: ViewModifier {
    func body(content: Content) -> some View {
        content
            .font(.system(size: 11.5, weight: .bold, design: .monospaced))
            .foregroundColor(.white)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(Color.black.opacity(0.45))
            .background(.ultraThinMaterial)
            .cornerRadius(6)
    }
}

public struct PresetCarousel: View {
    public let presets: [Preset]
    public let selectedPresetId: PresetID
    public let isDisabled: Bool
    public let onSelect: (Preset) -> Void

    public var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(presets) { preset in
                    let isSelected = preset.id == selectedPresetId
                    Button(action: {
                        onSelect(preset)
                    }) {
                        HStack(spacing: 7) {
                            Circle()
                                .fill(Color(hex: preset.colorTagHex))
                                .frame(width: 14, height: 14)
                                .overlay(
                                    Circle()
                                        .stroke(Color.white, lineWidth: 1.5)
                                )
                                .shadow(color: Color.black.opacity(0.12), radius: 2, x: 0, y: 1)

                            VStack(alignment: .leading, spacing: 1) {
                                Text(preset.name)
                                    .font(BerryFilmTokens.outfit(12.5, weight: .bold))
                                    .foregroundColor(BerryFilmTokens.textPrimary)
                                    .lineLimit(1)

                                Text(preset.krName)
                                    .font(.system(size: 10, weight: .medium))
                                    .foregroundColor(BerryFilmTokens.textSecondary)
                                    .lineLimit(1)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(isSelected ? Color.white : Color.white.opacity(0.7))
                        .cornerRadius(16)
                        .overlay(
                            RoundedRectangle(cornerRadius: 16)
                                .stroke(
                                    isSelected ? BerryFilmTokens.primaryPink : BerryFilmTokens.inputBorder,
                                    lineWidth: isSelected ? 1.5 : 1
                                )
                        )
                        .shadow(
                            color: isSelected ? BerryFilmTokens.primaryPink.opacity(0.22) : Color.black.opacity(0.04),
                            radius: isSelected ? 6 : 2,
                            x: 0,
                            y: isSelected ? 3 : 1
                        )
                        .scaleEffect(isSelected ? 1.03 : 1.0)
                        .animation(.spring(response: 0.25, dampingFraction: 0.75), value: isSelected)
                    }
                    .buttonStyle(.plain)
                    .accessibilityLabel("\(preset.name), \(preset.krName)")
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
            .padding(.horizontal, 4)
            .padding(.vertical, 4)
        }
        .disabled(isDisabled)
        .opacity(isDisabled ? 0.35 : 1.0)
    }
}

public struct ControlDeck: View {
    public let isVideoMode: Bool
    public let isRecording: Bool
    public let onGalleryTap: () -> Void
    public let onShutterTap: () -> Void
    public let onPhotoboothTap: () -> Void
    public let onAdjustTap: () -> Void

    public var body: some View {
        HStack {
            DeckButton(
                icon: "🖼️",
                label: BerryFilmStrings.deckGalleryLabel,
                accessibilityLabel: BerryFilmStrings.cdGalleryBtn,
                accessibilityId: "btn_gallery",
                isDisabled: isRecording,
                action: onGalleryTap
            )

            Spacer()

            ShutterButton(
                isVideoMode: isVideoMode,
                isRecording: isRecording,
                action: onShutterTap
            )

            Spacer()

            DeckButton(
                icon: "🎞️",
                label: BerryFilmStrings.deck4CutsLabel,
                accessibilityLabel: BerryFilmStrings.cdPhotoboothBtn,
                accessibilityId: "btn_photobooth",
                isDisabled: isRecording,
                action: onPhotoboothTap
            )

            Spacer()

            DeckButton(
                icon: "⚙️",
                label: BerryFilmStrings.deckAdjustLabel,
                accessibilityLabel: BerryFilmStrings.cdAdjustBtn,
                accessibilityId: "btn_adjust",
                isDisabled: isRecording,
                action: onAdjustTap
            )
        }
        .padding(.horizontal, 8)
    }
}

private struct DeckButton: View {
    let icon: String
    let label: String
    let accessibilityLabel: String
    let accessibilityId: String
    let isDisabled: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 3) {
                Text(icon)
                    .font(.system(size: 18))
                Text(label)
                    .font(BerryFilmTokens.outfit(9.5, weight: .bold))
                    .foregroundColor(BerryFilmTokens.textSecondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)
            }
            .frame(minWidth: 54, minHeight: 54)
            .padding(.horizontal, 4)
            .background(Color.white.opacity(0.85))
            .cornerRadius(16)
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(BerryFilmTokens.inputBorder, lineWidth: 1)
            )
            .shadow(color: Color.black.opacity(0.06), radius: 4, x: 0, y: 2)
        }
        .buttonStyle(.plain)
        .disabled(isDisabled)
        .opacity(isDisabled ? 0.35 : 1.0)
        .accessibilityLabel(accessibilityLabel)
        .accessibilityIdentifier(accessibilityId)
    }
}

private struct ShutterButton: View {
    let isVideoMode: Bool
    let isRecording: Bool
    let action: () -> Void

    @State private var pulseScale: CGFloat = 1.0

    var body: some View {
        let isRed = isVideoMode || isRecording
        let outerColor = isRed ? BerryFilmTokens.recOuterRed : BerryFilmTokens.shutterOuter
        let innerColor = isRed ? BerryFilmTokens.recRed : BerryFilmTokens.shutterInner
        let label = isRecording
            ? BerryFilmStrings.cdShutterRecording
            : (isVideoMode ? BerryFilmStrings.cdShutterVideoArmed : BerryFilmStrings.cdShutterPhoto)

        Button(action: action) {
            ZStack {
                if isRecording {
                    Circle()
                        .fill(BerryFilmTokens.recRed.opacity(0.28))
                        .frame(width: 76, height: 76)
                        .scaleEffect(pulseScale)
                }

                Circle()
                    .fill(outerColor)
                    .frame(width: 76, height: 76)
                    .overlay(
                        Circle()
                            .stroke(Color.white, lineWidth: 3.5)
                    )
                    .shadow(color: innerColor.opacity(0.35), radius: 8, x: 0, y: 4)

                RoundedRectangle(cornerRadius: isRecording ? 8 : 25)
                    .fill(innerColor)
                    .frame(width: isRecording ? 30 : 50, height: isRecording ? 30 : 50)
                    .animation(.easeInOut(duration: 0.16), value: isRecording)
            }
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
        .accessibilityIdentifier("btn_shutter")
        .onChange(of: isRecording) { recording in
            if recording {
                withAnimation(.easeInOut(duration: 0.7).repeatForever(autoreverses: true)) {
                    pulseScale = 1.12
                }
            } else {
                withAnimation(.easeOut(duration: 0.15)) {
                    pulseScale = 1.0
                }
            }
        }
    }
}
