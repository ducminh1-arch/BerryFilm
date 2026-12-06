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

    @discardableResult
    public func addVideo(
        url: URL,
        thumbnail: UIImage,
        durationSeconds: Int,
        presetId: PresetID
    ) -> GalleryItem {
        let thumb = PhotoCompositor.makeThumbnail(thumbnail, targetWidth: 360)
        let item = GalleryItem(
            kind: .video,
            presetId: presetId,
            thumbnail: thumb,
            videoURL: url,
            durationSeconds: durationSeconds
        )
        items.insert(item, at: 0)
        return item
    }

    public func savePhotoToLibrary(jpegData: Data) {
        requestAddOnlyAuthorization { [weak self] granted in
            if granted {
                self?.performAssetSave {
                    let request = PHAssetCreationRequest.forAsset()
                    request.addResource(with: .photo, data: jpegData, options: nil)
                    return request.placeholderForCreatedAsset
                }
            }
        }
    }

    public func saveVideoToLibrary(url: URL) {
        requestAddOnlyAuthorization { [weak self] granted in
            if granted {
                self?.performAssetSave {
                    let request = PHAssetCreationRequest.forAsset()
                    request.addResource(with: .video, fileURL: url, options: nil)
                    return request.placeholderForCreatedAsset
                }
            }
        }
    }

    private func requestAddOnlyAuthorization(completion: @escaping (Bool) -> Void) {
        let status = PHPhotoLibrary.authorizationStatus(for: .addOnly)
        switch status {
        case .authorized, .limited:
            completion(true)
        case .notDetermined:
            PHPhotoLibrary.requestAuthorization(for: .addOnly) { [weak self] newStatus in
                Task { @MainActor [weak self] in
                    let ok = (newStatus == .authorized || newStatus == .limited)
                    if !ok {
                        self?.showToast(BerryFilmStrings.toastPhotoPermissionDenied)
                    }
                    completion(ok)
                }
            }
        case .denied, .restricted:
            showToast(BerryFilmStrings.toastPhotoPermissionDenied)
            completion(false)
        @unknown default:
            showToast(BerryFilmStrings.toastPhotoPermissionDenied)
            completion(false)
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

    private func performAssetSave(createAsset: @escaping () -> PHObjectPlaceholder?) {
        let albumId = cachedAlbumLocalIdentifier
        PHPhotoLibrary.shared().performChanges({
            if let placeholder = createAsset() {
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
