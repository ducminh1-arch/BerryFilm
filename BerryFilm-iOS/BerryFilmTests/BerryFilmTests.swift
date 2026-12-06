import XCTest
import UIKit
import BerryFilmCore
@testable import BerryFilm

final class BerryFilmTests: XCTestCase {
    func testCorePresetsLoaded() {
        XCTAssertEqual(Presets.all.count, 7)
        XCTAssertEqual(Presets.defaultPreset.id, .berryPink)
    }

    func testPhotoboothComposerEmptyPlaceholdersPixelSizes() {
        let strip1200 = PhotoboothComposer.compose(
            shots: [nil, nil, nil, nil],
            themeId: .peachBerry,
            layout: .strip4,
            title: "",
            sticker: "🍓",
            enableDateStamp: true,
            targetWidth: 1200,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(strip1200.size.width * strip1200.scale), 1200)
        XCTAssertEqual(Int(strip1200.size.height * strip1200.scale), 3733)

        let strip900 = PhotoboothComposer.compose(
            shots: [nil, nil, nil, nil],
            themeId: .mintCloud,
            layout: .strip4,
            title: "인생네컷",
            sticker: "🎀",
            enableDateStamp: true,
            targetWidth: 900,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(strip900.size.width * strip900.scale), 900)
        XCTAssertEqual(Int(strip900.size.height * strip900.scale), 2869)

        let grid1200 = PhotoboothComposer.compose(
            shots: [nil, nil, nil, nil],
            themeId: .lavenderMist,
            layout: .grid2x2,
            title: "인생네컷",
            sticker: "✨",
            enableDateStamp: false,
            targetWidth: 1200,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(grid1200.size.width * grid1200.scale), 1200)
        XCTAssertEqual(Int(grid1200.size.height * grid1200.scale), 1222)

        let grid900 = PhotoboothComposer.compose(
            shots: [nil, nil, nil, nil],
            themeId: .matteCharcoal,
            layout: .grid2x2,
            title: "STUDIO",
            sticker: "🌸",
            enableDateStamp: true,
            targetWidth: 900,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(grid900.size.width * grid900.scale), 900)
        XCTAssertEqual(Int(grid900.size.height * grid900.scale), 988)
    }

    func testPhotoboothComposerWithPortraitShotsPixelSizes() {
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1.0
        format.opaque = true
        let samplePortrait = UIGraphicsImageRenderer(size: CGSize(width: 1080, height: 1440), format: format).image { ctx in
            UIColor.systemPink.setFill()
            ctx.fill(CGRect(x: 0, y: 0, width: 1080, height: 1440))
        }
        let shots: [UIImage?] = [samplePortrait, samplePortrait, samplePortrait, samplePortrait]

        let strip1200 = PhotoboothComposer.compose(
            shots: shots,
            themeId: .butterVanilla,
            layout: .strip4,
            title: "인생네컷",
            sticker: "💖",
            enableDateStamp: true,
            targetWidth: 1200,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(strip1200.size.width * strip1200.scale), 1200)
        XCTAssertEqual(Int(strip1200.size.height * strip1200.scale), 3733)

        let grid1200 = PhotoboothComposer.compose(
            shots: shots,
            themeId: .pureWhite,
            layout: .grid2x2,
            title: "인생네컷",
            sticker: "📸",
            enableDateStamp: true,
            targetWidth: 1200,
            dateText: "'26 11 25"
        )
        XCTAssertEqual(Int(grid1200.size.width * grid1200.scale), 1200)
        XCTAssertEqual(Int(grid1200.size.height * grid1200.scale), 1222)
    }
}
