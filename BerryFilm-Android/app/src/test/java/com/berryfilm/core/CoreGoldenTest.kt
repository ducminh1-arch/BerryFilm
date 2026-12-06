package com.berryfilm.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * Golden tests covering all tables and specifications in Section A12.
 */
class CoreGoldenTest {

    private val lutGen = LutGenerator()

    data class LutCase(
        val preset: String,
        val r: Float,
        val g: Float,
        val b: Float,
        val expectedR: Int,
        val expectedG: Int,
        val expectedB: Int
    )

    private fun assertLutMatch(case: LutCase, tolerance: Int = 1) {
        val (actualR, actualG, actualB) = lutGen.lutByte(case.r, case.g, case.b, case.preset)
        assertTrue(
            "Preset ${case.preset} at (${case.r},${case.g},${case.b}) Red: expected ${case.expectedR} but got $actualR",
            abs(actualR - case.expectedR) <= tolerance
        )
        assertTrue(
            "Preset ${case.preset} at (${case.r},${case.g},${case.b}) Green: expected ${case.expectedG} but got $actualG",
            abs(actualG - case.expectedG) <= tolerance
        )
        assertTrue(
            "Preset ${case.preset} at (${case.r},${case.g},${case.b}) Blue: expected ${case.expectedB} but got $actualB",
            abs(actualB - case.expectedB) <= tolerance
        )
    }

    // =========================================================================
    // 1. LUT Golden Tests (Section A12)
    // =========================================================================

    @Test
    fun testBerryPinkLut() {
        val cases = listOf(
            LutCase("berry_pink", 0.0f, 0.0f, 0.0f, 5, 4, 5),
            LutCase("berry_pink", 1.0f, 1.0f, 1.0f, 254, 255, 255),
            LutCase("berry_pink", 0.5f, 0.5f, 0.5f, 176, 149, 164),
            LutCase("berry_pink", 0.8f, 0.4f, 0.3f, 248, 114, 94),
            LutCase("berry_pink", 0.2f, 0.6f, 0.9f, 73, 182, 254),
            LutCase("berry_pink", 1.0f, 0.0f, 0.0f, 251, 6, 11)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testY2kDigicamLut() {
        val cases = listOf(
            LutCase("y2k_digicam", 0.0f, 0.0f, 0.0f, 5, 9, 14),
            LutCase("y2k_digicam", 1.0f, 1.0f, 1.0f, 255, 255, 255),
            LutCase("y2k_digicam", 0.5f, 0.5f, 0.5f, 127, 132, 140),
            LutCase("y2k_digicam", 0.8f, 0.4f, 0.3f, 209, 106, 88),
            LutCase("y2k_digicam", 0.2f, 0.6f, 0.9f, 50, 158, 244),
            LutCase("y2k_digicam", 1.0f, 0.0f, 0.0f, 255, 9, 14)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testSeoulPastelLut() {
        val cases = listOf(
            LutCase("seoul_pastel", 0.0f, 0.0f, 0.0f, 29, 26, 36),
            LutCase("seoul_pastel", 1.0f, 1.0f, 1.0f, 255, 255, 255),
            LutCase("seoul_pastel", 0.5f, 0.5f, 0.5f, 145, 142, 152),
            LutCase("seoul_pastel", 0.8f, 0.4f, 0.3f, 198, 124, 112),
            LutCase("seoul_pastel", 0.2f, 0.6f, 0.9f, 97, 164, 233),
            LutCase("seoul_pastel", 1.0f, 0.0f, 0.0f, 223, 42, 47)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testKodakGoldLut() {
        val cases = listOf(
            LutCase("kodak_gold", 0.0f, 0.0f, 0.0f, 8, 5, 0),
            LutCase("kodak_gold", 1.0f, 1.0f, 1.0f, 255, 255, 224),
            LutCase("kodak_gold", 0.5f, 0.5f, 0.5f, 153, 139, 106),
            LutCase("kodak_gold", 0.8f, 0.4f, 0.3f, 232, 113, 59),
            LutCase("kodak_gold", 0.2f, 0.6f, 0.9f, 71, 165, 208),
            LutCase("kodak_gold", 1.0f, 0.0f, 0.0f, 255, 5, 0)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testLife4cutsBwLut() {
        val cases = listOf(
            LutCase("life4cuts_bw", 0.0f, 0.0f, 0.0f, 15, 15, 15),
            LutCase("life4cuts_bw", 1.0f, 1.0f, 1.0f, 255, 255, 255),
            LutCase("life4cuts_bw", 0.5f, 0.5f, 0.5f, 142, 142, 142),
            LutCase("life4cuts_bw", 0.8f, 0.4f, 0.3f, 147, 147, 147),
            LutCase("life4cuts_bw", 0.2f, 0.6f, 0.9f, 146, 146, 146),
            LutCase("life4cuts_bw", 1.0f, 0.0f, 0.0f, 93, 93, 93)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testSummerBreezeLut() {
        val cases = listOf(
            LutCase("summer_breeze", 0.0f, 0.0f, 0.0f, 0, 15, 31),
            LutCase("summer_breeze", 1.0f, 1.0f, 1.0f, 255, 255, 255),
            LutCase("summer_breeze", 0.5f, 0.5f, 0.5f, 126, 154, 181),
            LutCase("summer_breeze", 0.8f, 0.4f, 0.3f, 206, 117, 105),
            LutCase("summer_breeze", 0.2f, 0.6f, 0.9f, 49, 180, 255),
            LutCase("summer_breeze", 1.0f, 0.0f, 0.0f, 255, 5, 10)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testNeutralLut() {
        val cases = listOf(
            LutCase("neutral", 0.0f, 0.0f, 0.0f, 0, 0, 0),
            LutCase("neutral", 1.0f, 1.0f, 1.0f, 255, 255, 255),
            LutCase("neutral", 0.5f, 0.5f, 0.5f, 128, 128, 128),
            LutCase("neutral", 0.8f, 0.4f, 0.3f, 204, 102, 77),
            LutCase("neutral", 0.2f, 0.6f, 0.9f, 51, 153, 230),
            LutCase("neutral", 1.0f, 0.0f, 0.0f, 255, 0, 0)
        )
        cases.forEach { assertLutMatch(it) }
    }

    @Test
    fun testWholeTableChecks() {
        val expectedSums = mapOf(
            "berry_pink" to 184_989_657L,
            "y2k_digicam" to 172_944_787L,
            "seoul_pastel" to 181_967_658L,
            "kodak_gold" to 171_297_290L,
            "life4cuts_bw" to 178_824_255L,
            "summer_breeze" to 181_780_620L,
            "neutral" to 167_116_800L
        )

        for ((presetId, expectedSum) in expectedSums) {
            val buffer = lutGen.getLutData(presetId)
            assertEquals("Buffer length must be 1,048,576", 1_048_576, buffer.size)

            var sum = 0L
            for (i in buffer.indices) {
                val unsignedByte = buffer[i].toInt() and 0xFF
                sum += unsignedByte
                // Check alpha channel
                if (i % 4 == 3) {
                    assertEquals("Alpha channel must always be 255", 255, unsignedByte)
                }
            }

            val diffPercent = abs(sum - expectedSum).toDouble() / expectedSum.toDouble() * 100.0
            assertTrue(
                "Preset $presetId whole-table sum $sum differs by $diffPercent% from expected $expectedSum (tolerance <= 0.1%)",
                diffPercent <= 0.1
            )
        }
    }

    // =========================================================================
    // 2. Photobooth Sizes Golden Tests (Section A12)
    // =========================================================================

    @Test
    fun testPhotoboothSizesStrip4() {
        // strip_4 at W=1200 -> photo 1100x792, canvas 1200x3733
        val dim1200 = PhotoboothLayout.calculateDimensions(1200, PhotoboothLayoutType.STRIP_4)
        assertEquals(1200, dim1200.canvasWidth)
        assertEquals(3733, dim1200.canvasHeight)
        assertEquals(1100, dim1200.photoWidth)
        assertEquals(792, dim1200.photoHeight)
        assertEquals(4, dim1200.photoRects.size)

        // strip_4 at W=900 -> photo 800x576, canvas 900x2869
        val dim900 = PhotoboothLayout.calculateDimensions(900, PhotoboothLayoutType.STRIP_4)
        assertEquals(900, dim900.canvasWidth)
        assertEquals(2869, dim900.canvasHeight)
        assertEquals(800, dim900.photoWidth)
        assertEquals(576, dim900.photoHeight)
        assertEquals(4, dim900.photoRects.size)
    }

    @Test
    fun testPhotoboothSizesGrid2x2() {
        // grid_2x2 at W=1200 -> photo 540x421, canvas 1200x1222
        val dim1200 = PhotoboothLayout.calculateDimensions(1200, PhotoboothLayoutType.GRID_2X2)
        assertEquals(1200, dim1200.canvasWidth)
        assertEquals(1222, dim1200.canvasHeight)
        assertEquals(540, dim1200.photoWidth)
        assertEquals(421, dim1200.photoHeight)
        assertEquals(4, dim1200.photoRects.size)

        // grid_2x2 at W=900 -> photo 390x304, canvas 900x988
        val dim900 = PhotoboothLayout.calculateDimensions(900, PhotoboothLayoutType.GRID_2X2)
        assertEquals(900, dim900.canvasWidth)
        assertEquals(988, dim900.canvasHeight)
        assertEquals(390, dim900.photoWidth)
        assertEquals(304, dim900.photoHeight)
        assertEquals(4, dim900.photoRects.size)

        // Verify 4px theme border around each slot
        val border0 = dim1200.photoRects[0].borderRect
        assertEquals(41, border0.x)
        assertEquals(41, border0.y)
        assertEquals(548, border0.width)
        assertEquals(429, border0.height)
    }

    @Test
    fun testPhotoboothCoverCrop() {
        // Portrait shot (1080x1440) into landscape strip_4 slot (800x576) crops height centered
        val cropPortrait = PhotoboothLayout.computeCoverCropRect(1080, 1440, 800, 576)
        assertEquals(0, cropPortrait.x)
        assertEquals(1080, cropPortrait.width)
        assertEquals(778, cropPortrait.height)
        assertEquals(331, cropPortrait.y)

        // Tall 9:16 shot (1080x1920) into grid_2x2 slot (540x421)
        val cropTall = PhotoboothLayout.computeCoverCropRect(1080, 1920, 540, 421)
        assertEquals(0, cropTall.x)
        assertEquals(1080, cropTall.width)
        assertEquals(842, cropTall.height)
        assertEquals(539, cropTall.y)

        // Wide shot (1920x1080) into square/narrower slot (540x421) crops width centered
        val cropWide = PhotoboothLayout.computeCoverCropRect(1920, 1080, 540, 421)
        assertEquals(0, cropWide.y)
        assertEquals(1080, cropWide.height)
        assertEquals(1385, cropWide.width)
        assertEquals(267, cropWide.x)
    }

    // =========================================================================
    // 3. Date Text Golden Tests (Section A12)
    // =========================================================================

    @Test
    fun testDateStampFormatting() {
        assertEquals("'26 11 25", DateStamp.format(2026, 11, 25))
        assertEquals("'26 01 05", DateStamp.format(2026, 1, 5))
    }

    // =========================================================================
    // 4. Audio Buffers Golden Tests (Section A12)
    // =========================================================================

    private fun verifyAudioBuffer(
        name: String,
        buffer: FloatArray,
        expectedDurationSeconds: Double,
        toleranceSeconds: Double = 0.015
    ) {
        val actualDuration = buffer.size.toDouble() / AudioSynth.SAMPLE_RATE
        assertTrue(
            "$name duration $actualDuration s should be close to $expectedDurationSeconds s",
            abs(actualDuration - expectedDurationSeconds) <= toleranceSeconds
        )

        var maxPeak = 0.0f
        for (sample in buffer) {
            assertFalse("$name sample should not be NaN", sample.isNaN())
            assertFalse("$name sample should not be Infinite", sample.isInfinite())
            val a = abs(sample)
            if (a > maxPeak) maxPeak = a
        }

        assertTrue("$name peak should be non-zero (was $maxPeak)", maxPeak > 0.001f)
        assertTrue("$name peak should be <= 1.0 (was $maxPeak)", maxPeak <= 1.0f)
    }

    @Test
    fun testAudioShutter() {
        val shutter = AudioSynth.generateShutter()
        verifyAudioBuffer("Shutter", shutter, 0.13)
    }

    @Test
    fun testAudioFilmWind() {
        val filmWind = AudioSynth.generateFilmWind()
        verifyAudioBuffer("Film Wind", filmWind, 0.35)
    }

    @Test
    fun testAudioBeepNormal() {
        val beepNormal = AudioSynth.generateBeep(isFinal = false)
        verifyAudioBuffer("Beep Normal", beepNormal, 0.08, toleranceSeconds = 0.005)
    }

    @Test
    fun testAudioBeepFinal() {
        val beepFinal = AudioSynth.generateBeep(isFinal = true)
        verifyAudioBuffer("Beep Final", beepFinal, 0.15, toleranceSeconds = 0.005)
    }

    @Test
    fun testAudioFlashCharge() {
        val flashCharge = AudioSynth.generateFlashCharge()
        verifyAudioBuffer("Flash Charge", flashCharge, 0.65)
    }

    @Test
    fun testAudioToShortArray() {
        val floatBuf = AudioSynth.generateShutter()
        val shortBuf = AudioSynth.toShortArray(floatBuf)
        assertEquals(floatBuf.size, shortBuf.size)
        // Verify non-silent
        val hasSound = shortBuf.any { it != 0.toShort() }
        assertTrue("Converted ShortArray should have non-zero samples", hasSound)
    }
}
