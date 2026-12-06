import SwiftUI
import BerryFilmCore

public struct PhotoboothSheet: View {
    @ObservedObject public var viewModel: CameraViewModel

    public init(viewModel: CameraViewModel) {
        self.viewModel = viewModel
    }

    public var body: some View {
        BerryFilmModalOverlay(
            title: BerryFilmStrings.pbTitle,
            onDismiss: { viewModel.dismissSheet() }
        ) {
            VStack(spacing: 14) {
                // Live strip/grid preview with centered circular countdown badge
                ZStack {
                    RoundedRectangle(cornerRadius: 16)
                        .stroke(style: StrokeStyle(lineWidth: 1.5, dash: [6, 4]))
                        .foregroundColor(BerryFilmTokens.inputBorder)
                        .background(
                            RoundedRectangle(cornerRadius: 16)
                                .fill(BerryFilmTokens.inputBg)
                        )

                    if let previewImage = viewModel.pbPreviewImage {
                        Image(uiImage: previewImage)
                            .resizable()
                            .aspectRatio(contentMode: .fit)
                            .frame(maxHeight: 290)
                            .cornerRadius(12)
                            .padding(10)
                    }

                    if let badgeText = viewModel.pbCountdownText {
                        Text(badgeText)
                            .font(BerryFilmTokens.outfit(24, weight: .bold))
                            .foregroundColor(.white)
                            .frame(width: 78, height: 78)
                            .background(BerryFilmTokens.primaryPink.opacity(0.92))
                            .clipShape(Circle())
                            .overlay(
                                Circle()
                                    .stroke(Color.white, lineWidth: 3)
                            )
                            .shadow(color: BerryFilmTokens.primaryPink.opacity(0.45), radius: 10, x: 0, y: 4)
                    }
                }
                .frame(minHeight: 190)

                // Theme picker
                LabeledControlRow(label: BerryFilmStrings.pbThemeLabel) {
                    Picker(BerryFilmStrings.pbThemeLabel, selection: $viewModel.pbThemeId) {
                        Text(BerryFilmStrings.pbThemePeachBerry).tag(PhotoboothThemeID.peachBerry)
                        Text(BerryFilmStrings.pbThemeMintCloud).tag(PhotoboothThemeID.mintCloud)
                        Text(BerryFilmStrings.pbThemeLavenderMist).tag(PhotoboothThemeID.lavenderMist)
                        Text(BerryFilmStrings.pbThemeButterVanilla).tag(PhotoboothThemeID.butterVanilla)
                        Text(BerryFilmStrings.pbThemeMatteCharcoal).tag(PhotoboothThemeID.matteCharcoal)
                        Text(BerryFilmStrings.pbThemePureWhite).tag(PhotoboothThemeID.pureWhite)
                    }
                    .pickerStyle(.menu)
                    .tint(BerryFilmTokens.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                // Layout picker
                LabeledControlRow(label: BerryFilmStrings.pbLayoutLabel) {
                    Picker(BerryFilmStrings.pbLayoutLabel, selection: $viewModel.pbLayout) {
                        Text(BerryFilmStrings.pbLayoutStrip4).tag(PhotoboothLayoutKind.strip4)
                        Text(BerryFilmStrings.pbLayoutGrid2x2).tag(PhotoboothLayoutKind.grid2x2)
                    }
                    .pickerStyle(.menu)
                    .tint(BerryFilmTokens.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                // Custom title field
                VStack(alignment: .leading, spacing: 6) {
                    Text(BerryFilmStrings.pbCustomTitleLabel)
                        .font(BerryFilmTokens.outfit(13, weight: .semibold))
                        .foregroundColor(BerryFilmTokens.textPrimary)

                    TextField(BerryFilmStrings.pbCustomTitlePlaceholder, text: $viewModel.pbTitle)
                        .font(BerryFilmTokens.outfit(14, weight: .medium))
                        .foregroundColor(BerryFilmTokens.textPrimary)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 10)
                        .background(BerryFilmTokens.inputBg)
                        .cornerRadius(12)
                        .overlay(
                            RoundedRectangle(cornerRadius: 12)
                                .stroke(BerryFilmTokens.inputBorder, lineWidth: 1)
                        )
                }

                // Sticker picker
                LabeledControlRow(label: BerryFilmStrings.pbStickerLabel) {
                    Picker(BerryFilmStrings.pbStickerLabel, selection: $viewModel.pbSticker) {
                        Text(BerryFilmStrings.pbStickerBerry).tag("🍓")
                        Text(BerryFilmStrings.pbStickerRibbon).tag("🎀")
                        Text(BerryFilmStrings.pbStickerSparkles).tag("✨")
                        Text(BerryFilmStrings.pbStickerHeart).tag("💖")
                        Text(BerryFilmStrings.pbStickerCamera).tag("📸")
                        Text(BerryFilmStrings.pbStickerCherry).tag("🌸")
                    }
                    .pickerStyle(.menu)
                    .tint(BerryFilmTokens.textPrimary)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }

                // Start 4-shot sequence button
                Button(action: {
                    viewModel.startPhotoboothSequence()
                }) {
                    Text(BerryFilmStrings.pbStartBtn)
                        .font(BerryFilmTokens.outfit(15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(14)
                        .background(BerryFilmTokens.primaryButtonGradient)
                        .cornerRadius(BerryFilmTokens.radiusButton)
                        .shadow(color: BerryFilmTokens.primaryPink.opacity(0.35), radius: 10, x: 0, y: 4)
                }
                .buttonStyle(.plain)
                .disabled(viewModel.pbIsShooting)
                .opacity(viewModel.pbIsShooting ? 0.5 : 1.0)

                // Download HD Photobooth strip button
                Button(action: {
                    viewModel.savePhotoboothHD()
                }) {
                    Text(BerryFilmStrings.pbDownloadBtn)
                        .font(BerryFilmTokens.outfit(15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(14)
                        .background(Color(hex: "#2b2d42"))
                        .cornerRadius(BerryFilmTokens.radiusButton)
                }
                .buttonStyle(.plain)
            }
            .padding(.bottom, 6)
        }
        .onChange(of: viewModel.pbThemeId) { _ in
            viewModel.renderPhotoboothPreview()
        }
        .onChange(of: viewModel.pbLayout) { _ in
            viewModel.renderPhotoboothPreview()
        }
        .onChange(of: viewModel.pbTitle) { _ in
            viewModel.renderPhotoboothPreview()
        }
        .onChange(of: viewModel.pbSticker) { _ in
            viewModel.renderPhotoboothPreview()
        }
    }
}

private struct LabeledControlRow<Content: View>: View {
    let label: String
    let content: () -> Content

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(BerryFilmTokens.outfit(13, weight: .semibold))
                .foregroundColor(BerryFilmTokens.textPrimary)

            content()
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(BerryFilmTokens.inputBg)
                .cornerRadius(12)
                .overlay(
                    RoundedRectangle(cornerRadius: 12)
                        .stroke(BerryFilmTokens.inputBorder, lineWidth: 1)
                )
        }
    }
}
