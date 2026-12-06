import XCTest

final class BerryFilmUITests: XCTestCase {
    override func setUpWithError() throws {
        continueAfterFailure = false
    }

    func testCapturePhase7Screenshots() throws {
        let app = XCUIApplication()
        app.launchArguments = ["-UITestingDemoMode"]
        app.launch()

        let shutter = app.buttons["btn_shutter"]
        XCTAssertTrue(shutter.waitForExistence(timeout: 10), "Main screen shutter button should appear")
        Thread.sleep(forTimeInterval: 0.8)
        attachScreenshot(named: "01_MainScreen")

        // 2. Adjust modal sheet
        let adjustBtn = app.buttons["btn_adjust"]
        XCTAssertTrue(adjustBtn.waitForExistence(timeout: 5))
        adjustBtn.tap()

        let closeBtn = app.buttons["btn_close_modal"]
        XCTAssertTrue(closeBtn.waitForExistence(timeout: 5), "Adjust sheet close button should appear")
        Thread.sleep(forTimeInterval: 0.4)
        attachScreenshot(named: "02_AdjustSheet")
        closeBtn.tap()

        // 3. Photobooth modal sheet
        let photoboothBtn = app.buttons["btn_photobooth"]
        XCTAssertTrue(photoboothBtn.waitForExistence(timeout: 5))
        photoboothBtn.tap()

        XCTAssertTrue(closeBtn.waitForExistence(timeout: 5), "Photobooth sheet close button should appear")
        Thread.sleep(forTimeInterval: 0.5)
        attachScreenshot(named: "03_PhotoboothSheet")
        closeBtn.tap()

        // 4. Gallery modal sheet
        let galleryBtn = app.buttons["btn_gallery"]
        XCTAssertTrue(galleryBtn.waitForExistence(timeout: 5))
        galleryBtn.tap()

        XCTAssertTrue(closeBtn.waitForExistence(timeout: 5), "Gallery sheet close button should appear")
        Thread.sleep(forTimeInterval: 0.4)
        attachScreenshot(named: "04_GallerySheet")
        closeBtn.tap()
    }

    private func attachScreenshot(named name: String) {
        let screenshot = XCUIScreen.main.screenshot()
        let attachment = XCTAttachment(screenshot: screenshot)
        attachment.name = name
        attachment.lifetime = .keepAlways
        add(attachment)
    }
}
