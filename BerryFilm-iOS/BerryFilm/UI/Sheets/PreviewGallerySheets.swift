import SwiftUI
import AVKit
import BerryFilmCore

public struct PreviewSheet: View {
    public let item: GalleryItem
    public let onSave: (GalleryItem) -> Void
    public let onDismiss: () -> Void

    @State private var player: AVPlayer? = nil

    public init(
        item: GalleryItem,
        onSave: @escaping (GalleryItem) -> Void,
        onDismiss: @escaping () -> Void
    ) {
        self.item = item
        self.onSave = onSave
        self.onDismiss = onDismiss
    }

    public var body: some View {
        BerryFilmModalOverlay(
            title: BerryFilmStrings.previewTitle,
            onDismiss: {
                player?.pause()
                onDismiss()
            }
        ) {
            VStack(spacing: 16) {
                if item.kind == .video, let videoURL = item.videoURL {
                    Group {
                        if let activePlayer = player {
                            VideoPlayer(player: activePlayer)
                        } else {
                            Color.black
                        }
                    }
                    .frame(height: 360)
                    .cornerRadius(16)
                    .shadow(color: Color.black.opacity(0.1), radius: 8, x: 0, y: 4)
                    .onAppear {
                        let avPlayer = AVPlayer(url: videoURL)
                        self.player = avPlayer
                        avPlayer.play()
                    }
                    .onDisappear {
                        player?.pause()
                        player = nil
                    }
                } else if let image = item.image {
                    Image(uiImage: image)
                        .resizable()
                        .aspectRatio(contentMode: .fit)
                        .frame(maxHeight: 420)
                        .cornerRadius(16)
                        .shadow(color: Color.black.opacity(0.1), radius: 8, x: 0, y: 4)
                }

                Button(action: {
                    onSave(item)
                }) {
                    Text(item.kind == .video ? BerryFilmStrings.previewSaveVideo : BerryFilmStrings.previewSavePhoto)
                        .font(BerryFilmTokens.outfit(15, weight: .bold))
                        .foregroundColor(.white)
                        .frame(maxWidth: .infinity)
                        .padding(14)
                        .background(BerryFilmTokens.primaryButtonGradient)
                        .cornerRadius(BerryFilmTokens.radiusButton)
                        .shadow(color: BerryFilmTokens.primaryPink.opacity(0.35), radius: 10, x: 0, y: 4)
                }
                .buttonStyle(.plain)
            }
        }
    }
}

public struct GallerySheet: View {
    public let items: [GalleryItem]
    public let onSelect: (GalleryItem) -> Void
    public let onSave: (GalleryItem) -> Void
    public let onDismiss: () -> Void

    private let columns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    public init(
        items: [GalleryItem],
        onSelect: @escaping (GalleryItem) -> Void,
        onSave: @escaping (GalleryItem) -> Void,
        onDismiss: @escaping () -> Void
    ) {
        self.items = items
        self.onSelect = onSelect
        self.onSave = onSave
        self.onDismiss = onDismiss
    }

    public var body: some View {
        BerryFilmModalOverlay(
            title: BerryFilmStrings.galleryTitle,
            onDismiss: onDismiss
        ) {
            if items.isEmpty {
                VStack(spacing: 10) {
                    Text("📷")
                        .font(.system(size: 36))
                    Text(BerryFilmStrings.galleryEmptyTitle)
                        .font(BerryFilmTokens.outfit(15, weight: .bold))
                        .foregroundColor(BerryFilmTokens.textPrimary)
                        .multilineTextAlignment(.center)
                    Text(BerryFilmStrings.galleryEmptySubtitle)
                        .font(BerryFilmTokens.outfit(13, weight: .regular))
                        .foregroundColor(BerryFilmTokens.textSecondary)
                        .multilineTextAlignment(.center)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 36)
            } else {
                LazyVGrid(columns: columns, spacing: 10) {
                    ForEach(items) { item in
                        GalleryCard(
                            item: item,
                            onSelect: { onSelect(item) },
                            onSave: { onSave(item) }
                        )
                    }
                }
                .padding(.bottom, 4)
            }
        }
    }
}

private struct GalleryCard: View {
    let item: GalleryItem
    let onSelect: () -> Void
    let onSave: () -> Void

    var body: some View {
        VStack(spacing: 0) {
            Color.clear
                .aspectRatio(4.0 / 3.0, contentMode: .fit)
                .overlay(
                    Image(uiImage: item.thumbnail)
                        .resizable()
                        .scaledToFill()
                )
                .clipped()
                .contentShape(Rectangle())
                .onTapGesture {
                    onSelect()
                }

            HStack(spacing: 6) {
                Text(labelText)
                    .font(.system(size: 10, weight: .bold, design: .monospaced))
                    .foregroundColor(BerryFilmTokens.textPrimary)
                    .lineLimit(1)

                Spacer(minLength: 2)

                Button(action: onSave) {
                    Text("💾")
                        .font(.system(size: 14))
                        .padding(4)
                }
                .buttonStyle(.plain)
                .accessibilityLabel(BerryFilmStrings.gallerySaveItem)
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 6)
            .background(BerryFilmTokens.cameraBody)
        }
        .cornerRadius(14)
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(BerryFilmTokens.inputBorder, lineWidth: 1)
        )
        .shadow(color: Color.black.opacity(0.05), radius: 4, x: 0, y: 2)
    }

    private var labelText: String {
        if item.kind == .video {
            let secs = item.durationSeconds ?? 0
            return String(format: "🎥 %02d:%02d", secs / 60, secs % 60)
        }
        return item.presetId.rawValue.uppercased()
    }
}
