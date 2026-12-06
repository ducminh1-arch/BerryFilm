import XCTest
import BerryFilmCore

final class BerryFilmTests: XCTestCase {
    func testCorePresetsLoaded() {
        XCTAssertEqual(Presets.all.count, 7)
        XCTAssertEqual(Presets.defaultPreset.id, .berryPink)
    }
}
