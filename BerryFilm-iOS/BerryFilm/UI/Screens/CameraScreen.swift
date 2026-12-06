import SwiftUI
import BerryFilmCore

public struct CameraScreen: View {
    @Environment(\.scenePhase) private var scenePhase
    @StateObject private var viewModel = CameraViewModel()

    public init() {}

    public var body: some View {
        GeometryReader { proxy in
            let isPhone = proxy.size.width <= 480

            ZStack {
                if isPhone {
                    BerryFilmTokens.bgPhone.ignoresSafeArea()
                } else {
                    BerryFilmTokens.pageGradient.ignoresSafeArea()
                }

                deviceBody(isPhone: isPhone)

                if let activeSheet = viewModel.activeSheet {
                    modalOverlay(for: activeSheet)
                }

                if let toast = viewModel.toastMessage {
                    VStack {
                        Spacer()
                        Text(toast)
                            .font(BerryFilmTokens.outfit(13.5, weight: .semibold))
                            .foregroundColor(.white)
                            .padding(.horizontal, 16)
                            .padding(.vertical, 10)
                            .background(BerryFilmTokens.bgDark.opacity(0.88))
                            .cornerRadius(20)
                            .shadow(color: Color.black.opacity(0.2), radius: 8, x: 0, y: 4)
                            .padding(.bottom, 28)
                    }
                    .transition(.opacity)
                    .allowsHitTesting(false)
                }
            }
        }
        .onAppear {
            viewModel.onAppear()
        }
        .onChange(of: scenePhase) { phase in
            viewModel.handleScenePhase(phase)
        }
        .sheet(isPresented: $viewModel.showPhotoPicker) {
            PhotoPicker { image in
                viewModel.onImagePicked(image)
            }
        }
    }

    @ViewBuilder
    private func deviceBody(isPhone: Bool) -> some View {
        let content = VStack(spacing: 14) {
            CameraHeader(
                aspectRatioLabel: viewModel.aspectRatio.rawValue,
                isDateStampEnabled: viewModel.isDateStampEnabled,
                isVideoMode: viewModel.isVideoMode,
                isRecording: viewModel.isRecording,
                onRatioTap: { viewModel.cycleAspectRatio() },
                onDateStampTap: { viewModel.toggleDateStamp() },
                onFlipTap: { viewModel.flipCamera() },
                onVideoModeTap: { viewModel.toggleVideoMode() },
                onUploadTap: { viewModel.openUpload() }
            )

            Spacer(minLength: 0)

            ViewfinderViewport(
                renderEngine: viewModel.renderEngine,
                aspectRatio: viewModel.aspectRatio,
                fps: viewModel.fps,
                isRecording: viewModel.isRecording,
                recordingTimeText: viewModel.formattedRecordingTime(),
                isDateStampEnabled: viewModel.isDateStampEnabled,
                dateStampText: viewModel.formattedDateStamp(),
                flashVisible: viewModel.flashVisible
            )

            Spacer(minLength: 0)

            PresetCarousel(
                presets: Presets.all,
                selectedPresetId: viewModel.currentPresetId,
                isDisabled: viewModel.isRecording,
                onSelect: { preset in viewModel.selectPreset(preset) }
            )

            ControlDeck(
                isVideoMode: viewModel.isVideoMode,
                isRecording: viewModel.isRecording,
                onGalleryTap: { viewModel.openGallery() },
                onShutterTap: { viewModel.triggerShutter() },
                onPhotoboothTap: { viewModel.openPhotobooth() },
                onAdjustTap: { viewModel.openAdjust() }
            )
        }

        if isPhone {
            content
                .padding(.top, 12)
                .padding(.horizontal, 14)
                .padding(.bottom, 16)
        } else {
            content
                .padding(18)
                .frame(maxWidth: 440)
                .background(BerryFilmTokens.cameraBody)
                .cornerRadius(BerryFilmTokens.radiusCamera)
                .overlay(
                    RoundedRectangle(cornerRadius: BerryFilmTokens.radiusCamera)
                        .stroke(BerryFilmTokens.cameraBorder, lineWidth: 1)
                )
                .shadow(color: Color.black.opacity(0.08), radius: 24, x: 0, y: 10)
                .padding(.vertical, 16)
        }
    }

    @ViewBuilder
    private func modalOverlay(for sheet: ActiveSheet) -> some View {
        switch sheet {
        case .adjust:
            AdjustSheet(
                params: Binding(
                    get: { viewModel.shaderParams },
                    set: { viewModel.updateShaderParams($0) }
                ),
                onDismiss: { viewModel.dismissSheet() }
            )
        case .photobooth:
            BerryFilmModalOverlay(
                title: "🎞️ Life4Cuts (인생네컷) Studio",
                onDismiss: { viewModel.dismissSheet() }
            ) {
                Text("Life4Cuts Studio sẽ hoàn thiện ở Phase 5.")
                    .font(BerryFilmTokens.outfit(14, weight: .medium))
                    .foregroundColor(BerryFilmTokens.textSecondary)
                    .padding(.vertical, 24)
            }
        case .preview:
            if let item = viewModel.previewItem {
                PreviewSheet(
                    item: item,
                    onSave: { viewModel.saveGalleryItem($0) },
                    onDismiss: { viewModel.dismissSheet() }
                )
            }
        case .gallery:
            GallerySheet(
                items: viewModel.galleryItems,
                onSelect: { viewModel.openPreview(item: $0) },
                onSave: { viewModel.saveGalleryItem($0) },
                onDismiss: { viewModel.dismissSheet() }
            )
        }
    }
}
