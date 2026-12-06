import XCTest
@testable import BerryFilmCore

final class CoreGoldenTests: XCTestCase {
    private struct LutSampleExpectation {
        let r: Double
        let g: Double
        let b: Double
        let expected: (UInt8, UInt8, UInt8)
    }

    func testPresetsCountAndDefaults() {
        XCTAssertEqual(Presets.all.count, 7)
        XCTAssertEqual(Presets.defaultPreset.id, .berryPink)

        var params = ShaderParams()
        XCTAssertEqual(params.lutIntensity, 1.0, accuracy: 0.0001)
        XCTAssertEqual(params.contrast, 1.04, accuracy: 0.0001)
        XCTAssertEqual(params.tint, 0.01, accuracy: 0.0001)
        XCTAssertEqual(params.lightLeakType, 0)
        XCTAssertEqual(params.lightLeakIntensity, 0.0, accuracy: 0.0001)

        params.contrast = 1.2
        params.lightLeakType = 2
        params.lightLeakIntensity = 0.4
        let updated = params.applyingPreset(Presets.find(.kodakGold))
        XCTAssertEqual(updated.grain, 0.12, accuracy: 0.0001)
        XCTAssertEqual(updated.warmth, 0.15, accuracy: 0.0001)
        XCTAssertEqual(updated.contrast, 1.2, accuracy: 0.0001)
        XCTAssertEqual(updated.lightLeakType, 2)
        XCTAssertEqual(updated.lightLeakIntensity, 0.4, accuracy: 0.0001)
    }

    func testLutGoldenPointsAllPresets() {
        let table: [(PresetID, [LutSampleExpectation])] = [
            (.berryPink, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (5, 4, 5)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (254, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (176, 149, 164)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (248, 114, 94)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (73, 182, 254)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (251, 6, 11))
            ]),
            (.y2kDigicam, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (5, 9, 14)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (127, 132, 140)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (209, 106, 88)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (50, 158, 244)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (255, 9, 14))
            ]),
            (.seoulPastel, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (29, 26, 36)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (145, 142, 152)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (198, 124, 112)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (97, 164, 233)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (223, 42, 47))
            ]),
            (.kodakGold, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (8, 5, 0)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 224)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (153, 139, 106)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (232, 113, 59)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (71, 165, 208)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (255, 5, 0))
            ]),
            (.life4cutsBw, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (15, 15, 15)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (142, 142, 142)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (147, 147, 147)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (146, 146, 146)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (93, 93, 93))
            ]),
            (.summerBreeze, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (0, 15, 31)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (126, 154, 181)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (206, 117, 105)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (49, 180, 255)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (255, 5, 10))
            ]),
            (.neutral, [
                LutSampleExpectation(r: 0, g: 0, b: 0, expected: (0, 0, 0)),
                LutSampleExpectation(r: 1, g: 1, b: 1, expected: (255, 255, 255)),
                LutSampleExpectation(r: 0.5, g: 0.5, b: 0.5, expected: (128, 128, 128)),
                LutSampleExpectation(r: 0.8, g: 0.4, b: 0.3, expected: (204, 102, 77)),
                LutSampleExpectation(r: 0.2, g: 0.6, b: 0.9, expected: (51, 153, 230)),
                LutSampleExpectation(r: 1, g: 0, b: 0, expected: (255, 0, 0))
            ])
        ]

        for (presetId, cases) in table {
            for sample in cases {
                let actual = LutGenerator.lutByte(
                    r: sample.r,
                    g: sample.g,
                    b: sample.b,
                    presetId: presetId
                )
                XCTAssertTrue(
                    abs(Int(actual.r) - Int(sample.expected.0)) <= 1,
                    "\(presetId.rawValue) R mismatch for (\(sample.r),\(sample.g),\(sample.b)): got \(actual.r), expected \(sample.expected.0)"
                )
                XCTAssertTrue(
                    abs(Int(actual.g) - Int(sample.expected.1)) <= 1,
                    "\(presetId.rawValue) G mismatch for (\(sample.r),\(sample.g),\(sample.b)): got \(actual.g), expected \(sample.expected.1)"
                )
                XCTAssertTrue(
                    abs(Int(actual.b) - Int(sample.expected.2)) <= 1,
                    "\(presetId.rawValue) B mismatch for (\(sample.r),\(sample.g),\(sample.b)): got \(actual.b), expected \(sample.expected.2)"
                )
            }
        }
    }

    func testWholeLutTableChecksumsAndAlpha() {
        let expectedSums: [(PresetID, Int64)] = [
            (.berryPink, 184_989_657),
            (.y2kDigicam, 172_944_787),
            (.seoulPastel, 181_967_658),
            (.kodakGold, 171_297_290),
            (.life4cutsBw, 178_824_255),
            (.summerBreeze, 181_780_620),
            (.neutral, 167_116_800)
        ]

        for (presetId, expectedSum) in expectedSums {
            let data = LutGenerator.generateLutData(presetId: presetId)
            XCTAssertEqual(data.count, 1_048_576, "\(presetId.rawValue) length mismatch")

            var sum: Int64 = 0
            var i = 0
            while i < data.count {
                sum += Int64(data[i]) + Int64(data[i + 1]) + Int64(data[i + 2]) + Int64(data[i + 3])
                XCTAssertEqual(data[i + 3], 255, "\(presetId.rawValue) alpha must be 255")
                i += 4
            }

            let tolerance = Int64(Double(expectedSum) * 0.001)
            XCTAssertTrue(
                abs(sum - expectedSum) <= tolerance,
                "\(presetId.rawValue) checksum \(sum) outside ±0.1% of \(expectedSum)"
            )
        }
    }

    func testPhotoboothDimensionsAndCoverCrop() {
        XCTAssertEqual(PhotoboothThemes.all.count, 6)
        XCTAssertEqual(PhotoboothThemes.defaultTheme.id, .peachBerry)

        let strip1200 = PhotoboothLayout.computeGeometry(layout: .strip4, targetWidth: 1200)
        XCTAssertEqual(strip1200.photoWidth, 1100)
        XCTAssertEqual(strip1200.photoHeight, 792)
        XCTAssertEqual(strip1200.canvasWidth, 1200)
        XCTAssertEqual(strip1200.canvasHeight, 3733)
        XCTAssertEqual(strip1200.slots.count, 4)

        let strip900 = PhotoboothLayout.computeGeometry(layout: .strip4, targetWidth: 900)
        XCTAssertEqual(strip900.photoWidth, 800)
        XCTAssertEqual(strip900.photoHeight, 576)
        XCTAssertEqual(strip900.canvasWidth, 900)
        XCTAssertEqual(strip900.canvasHeight, 2869)

        let grid1200 = PhotoboothLayout.computeGeometry(layout: .grid2x2, targetWidth: 1200)
        XCTAssertEqual(grid1200.photoWidth, 540)
        XCTAssertEqual(grid1200.photoHeight, 421)
        XCTAssertEqual(grid1200.canvasWidth, 1200)
        XCTAssertEqual(grid1200.canvasHeight, 1222)
        XCTAssertEqual(grid1200.slots.count, 4)

        let grid900 = PhotoboothLayout.computeGeometry(layout: .grid2x2, targetWidth: 900)
        XCTAssertEqual(grid900.photoWidth, 390)
        XCTAssertEqual(grid900.photoHeight, 304)
        XCTAssertEqual(grid900.canvasWidth, 900)
        XCTAssertEqual(grid900.canvasHeight, 988)

        // Portrait 1080x1440 cropped into 1100x792 landscape slot
        let crop = PhotoboothLayout.coverCropRect(
            sourceWidth: 1080,
            sourceHeight: 1440,
            targetWidth: 1100,
            targetHeight: 792
        )
        XCTAssertEqual(crop.x, 0, accuracy: 0.001)
        XCTAssertEqual(crop.width, 1080, accuracy: 0.001)
        XCTAssertEqual(crop.width / crop.height, 1100.0 / 792.0, accuracy: 0.001)
        XCTAssertGreaterThan(crop.y, 0)
    }

    func testDateStampFormatting() {
        XCTAssertEqual(DateStamp.format(year: 2026, month: 11, day: 25), "'26 11 25")
        XCTAssertEqual(DateStamp.format(year: 2026, month: 1, day: 5), "'26 01 05")
        XCTAssertEqual(DateStamp.fontSize(forWidth: 1080), 41)
        XCTAssertEqual(DateStamp.fontSize(forWidth: 400), 22)
    }

    func testAudioSynthBuffers() {
        let shutter = AudioSynth.generateShutter()
        let filmWind = AudioSynth.generateFilmWind()
        let beepNormal = AudioSynth.generateBeep(isFinal: false)
        let beepFinal = AudioSynth.generateBeep(isFinal: true)
        let flashCharge = AudioSynth.generateFlashCharge()

        assertValidAudio(shutter, expectedSeconds: 0.13, toleranceSeconds: 0.01)
        assertValidAudio(filmWind, expectedSeconds: 0.35, toleranceSeconds: 0.01)
        assertValidAudio(beepNormal, expectedSeconds: 0.08, toleranceSeconds: 0.005)
        assertValidAudio(beepFinal, expectedSeconds: 0.15, toleranceSeconds: 0.005)
        assertValidAudio(flashCharge, expectedSeconds: 0.65, toleranceSeconds: 0.01)
    }

    private func assertValidAudio(
        _ samples: [Float],
        expectedSeconds: Double,
        toleranceSeconds: Double
    ) {
        let duration = Double(samples.count) / AudioSynth.sampleRate
        XCTAssertEqual(duration, expectedSeconds, accuracy: toleranceSeconds)

        var peak: Float = 0.0
        for sample in samples {
            XCTAssertFalse(sample.isNaN, "Audio sample must not be NaN")
            let mag = abs(sample)
            if mag > peak {
                peak = mag
            }
        }
        XCTAssertGreaterThan(peak, 0.0)
        XCTAssertLessThanOrEqual(peak, 1.0)
    }
}
