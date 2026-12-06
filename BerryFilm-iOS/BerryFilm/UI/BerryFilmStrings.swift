import Foundation

public enum BerryFilmStrings {
    public static func str(_ key: String, fallback: String) -> String {
        NSLocalizedString(key, tableName: nil, bundle: .main, value: fallback, comment: "")
    }

    public static let brandName = str("brand_name", fallback: "BerryFilm")
    public static let modelTag = str("model_tag", fallback: "DIGI-CAM 2000")
    public static let cdRatioBtn = str("cd_ratio_btn", fallback: "Đổi tỉ lệ khung hình")
    public static let cdDateStampBtn = str("cd_date_stamp_btn", fallback: "Bật/Tắt Dấu Ngày Giờ Retro")
    public static let cdFlipCamBtn = str("cd_flip_cam_btn", fallback: "Chuyển Camera Trước/Sau")
    public static let cdVideoModeBtn = str("cd_video_mode_btn", fallback: "Chuyển chế độ Ảnh/Video")
    public static let cdUploadBtn = str("cd_upload_btn", fallback: "Tải ảnh từ máy lên để chỉnh màu")
    public static let hudRecLive = str("hud_rec_live", fallback: "REC 60FPS")
    public static let hudIso = str("hud_iso", fallback: "ISO 200 • F2.8")
    public static let deckGalleryLabel = str("deck_gallery_label", fallback: "GALLERY")
    public static let cdGalleryBtn = str("cd_gallery_btn", fallback: "Thư viện ảnh")
    public static let cdShutterPhoto = str("cd_shutter_photo", fallback: "Chụp ảnh")
    public static let cdShutterVideoArmed = str("cd_shutter_video_armed", fallback: "Bắt đầu quay video")
    public static let cdShutterRecording = str("cd_shutter_recording", fallback: "Dừng quay video")
    public static let deck4CutsLabel = str("deck_4cuts_label", fallback: "4-CUTS")
    public static let cdPhotoboothBtn = str("cd_photobooth_btn", fallback: "Life4Cuts 4-Shot Studio")
    public static let deckAdjustLabel = str("deck_adjust_label", fallback: "ADJUST")
    public static let cdAdjustBtn = str("cd_adjust_btn", fallback: "Tinh chỉnh Shader & Hiệu ứng")
    public static let cdCloseModal = str("cd_close_modal", fallback: "Đóng hộp thoại")

    public static let adjustTitle = str("adjust_title", fallback: "⚙️ Tinh chỉnh Hiệu ứng & Shader")
    public static let adjustGrainLabel = str("adjust_grain_label", fallback: "Hạt film động (Dynamic Grain)")
    public static let adjustBloomLabel = str("adjust_bloom_label", fallback: "Loang sáng mộng mơ (Dreamy Bloom)")
    public static let adjustVignetteLabel = str("adjust_vignette_label", fallback: "Tối 4 góc (Retro Vignette)")
    public static let adjustExposureLabel = str("adjust_exposure_label", fallback: "Độ phơi sáng (Exposure)")
    public static let adjustWarmthLabel = str("adjust_warmth_label", fallback: "Nhiệt độ màu (Warmth)")
    public static let adjustLeakTypeLabel = str("adjust_leak_type_label", fallback: "Kiểu vệt sáng (Light Leak)")
    public static let adjustLeakNone = str("adjust_leak_none", fallback: "Tắt (None)")
    public static let adjustLeak1 = str("adjust_leak_1", fallback: "Góc trên phải (Warm Peach Corner)")
    public static let adjustLeak2 = str("adjust_leak_2", fallback: "Vệt sọc bên trái (Magenta Streak)")
    public static let adjustLeak3 = str("adjust_leak_3", fallback: "Vùng sáng chân trời (Golden Horizon)")
    public static let adjustLeakIntensityLabel = str("adjust_leak_intensity_label", fallback: "Cường độ vệt sáng (Leak Intensity)")
}
