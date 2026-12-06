import Foundation
import UIKit
import Photos
import BerryFilmCore

public enum GalleryMediaKind: Equatable {
    case photo
    case video
}

public struct GalleryItem: Identifiable, Equatable {
    public let id: UUID
    public let kind: GalleryMediaKind
    public let presetId: PresetID
    public let createdAt: Date
    public let thumbnail: UIImage
    public let image: UIImage?
    public let jpegData: Data?
    public let videoURL: URL?
    public let durationSeconds: Int?

    public init(
        id: UUID = UUID(),
        kind: GalleryMediaKind,
        presetId: PresetID,
        createdAt: Date = Date(),
        thumbnail: UIImage,
        image: UIImage? = nil,
        jpegData: Data? = nil,
        videoURL: URL? = nil,
        durationSeconds: Int? = nil
    ) {
        self.id = id
        self.kind = kind
        self.presetId = presetId
        self.createdAt = createdAt
        self.thumbnail = thumbnail
        self.image = image
        self.jpegData = jpegData
        self.videoURL = videoURL
        self.durationSeconds = durationSeconds
    }

    public static func == (lhs: GalleryItem, rhs: GalleryItem) -> Bool {
        lhs.id == rhs.id
    }
}

@MainActor
public final class MediaLibrary: ObservableObject {
    @Published public private(set) var items: [GalleryItem] = []
    @Published public var toastMessage: String? = nil

    private var cachedAlbumLocalIdentifier: String?
    private var toastDismissWorkItem: DispatchWorkItem?

    public init() {}

    @discardableResult
    public func addPhoto(image: UIImage, jpegData: Data, presetId: PresetID) -> GalleryItem {
        let thumb = PhotoCompositor.makeThumbnail(image, targetWidth: 360)
        let item = GalleryItem(
            kind: .photo,
            presetId: presetId,
            thumbnail: thumb,
            image: image,
            jpegData: jpegData
        )
        items.insert(item, at: 0)
        return item
    }

    public func savePhotoToLibrary(jpegData: Data) {
        let status = PHPhotoLibrary.authorizationStatus(for: .addOnly)
        switch status {
        case .authorized, .limited:
            performPhotoSave(jpegData: jpegData)
        case .notDetermined:
            PHPhotoLibrary.requestAuthorization(for: .addOnly) { [weak self] newStatus in
                Task { @MainActor [weak self] in
                    if newStatus == .authorized || newStatus == .limited {
                        self?.performPhotoSave(jpegData: jpegData)
                    } else {
                        self?.showToast(BerryFilmStrings.toastPhotoPermissionDenied)
                    }
                }
            }
        case .denied, .restricted:
            showToast(BerryFilmStrings.toastPhotoPermissionDenied)
        @unknown default:
            showToast(BerryFilmStrings.toastPhotoPermissionDenied)
        }
    }

    public func showToast(_ message: String) {
        toastDismissWorkItem?.cancel()
        toastMessage = message
        let work = DispatchWorkItem { [weak self] in
            self?.toastMessage = nil
        }
        toastDismissWorkItem = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 2.2, execute: work)
    }

    private func performPhotoSave(jpegData: Data) {
        let albumId = cachedAlbumLocalIdentifier
        PHPhotoLibrary.shared().performChanges({
            let request = PHAssetCreationRequest.forAsset()
            request.addResource(with: .photo, data: jpegData, options: nil)

            if let placeholder = request.placeholderForCreatedAsset {
                if let album = self.findBerryFilmAlbum(cachedId: albumId) {
                    let addRequest = PHAssetCollectionChangeRequest(for: album)
                    addRequest?.addAssets([placeholder] as NSArray)
                }
            }
        }) { [weak self] success, _ in
            Task { @MainActor [weak self] in
                if success {
                    self?.showToast(BerryFilmStrings.toastSavedSuccess)
                } else {
                    self?.showToast(BerryFilmStrings.toastSaveFailed)
                }
            }
        }
    }

    private func findBerryFilmAlbum(cachedId: String?) -> PHAssetCollection? {
        if let cachedId = cachedId {
            let fetched = PHAssetCollection.fetchAssetCollections(withLocalIdentifiers: [cachedId], options: nil)
            if let existing = fetched.firstObject {
                return existing
            }
        }
        let options = PHFetchOptions()
        options.predicate = NSPredicate(format: "title = %@", "BerryFilm")
        let collections = PHAssetCollection.fetchAssetCollections(with: .album, subtype: .any, options: options)
        if let found = collections.firstObject {
            Task { @MainActor [weak self] in
                self?.cachedAlbumLocalIdentifier = found.localIdentifier
            }
            return found
        }
        return nil
    }
}
