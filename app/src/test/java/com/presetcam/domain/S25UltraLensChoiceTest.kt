package com.presetcam.domain

import com.presetcam.domain.probe.DeviceProfile
import com.presetcam.domain.settings.UltraHdrPriority
import com.presetcam.domain.stack.HiResPolicy
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * IQ2: which sensor takes a photo at each zoom on the S25 Ultra (SM-S938B), from the camera's own
 * characteristics (logical camera 0 over physical 2, 5, 6, 7; only lens 2 lists JPEG_R in its own
 * formats) and the self-test settings of run 20261225_202200
 * (Ultra HDR on, priority Ultra HDR, auto lens switching off).
 */
class S25UltraLensChoiceTest {

    /**
     * The four rear lenses built from the phone's own characteristics (device-profiles/SM-S938B_android17.json,
     * the Camera Lab export the profile test also reads): zoom base from the 35 mm-equivalent focal
     * length against the logical camera's, Ultra HDR where JPEG_R is in the lens's own formats.
     */
    private val probeLenses: List<PhysicalLens> = run {
        val json = Json { ignoreUnknownKeys = true }
        val stream = requireNotNull(javaClass.classLoader?.getResourceAsStream("SM-S938B_android17.json")) { "missing fixture" }
        val profile = stream.use { json.decodeFromString(DeviceProfile.serializer(), it.readBytes().decodeToString()) }
        val logical = profile.cameras.first { it.id == "0" }
        val oneX = requireNotNull(logical.equivalentFocalMm)
        logical.physicalIds.map { id ->
            val c = profile.cameras.first { it.id == id }
            PhysicalLens(
                id = id,
                zoomBase = requireNotNull(c.equivalentFocalMm) / oneX,
                equivalentFocalMm = requireNotNull(c.equivalentFocalMm),
                minFocusDiopters = c.minFocusDistanceDiopters ?: 0f,
                aperture = c.apertures.first(),
                focalLengthMm = c.focalLengthsMm.first(),
                sensorDiagonalMm = kotlin.math.hypot(requireNotNull(c.sensorWidthMm), requireNotNull(c.sensorHeightMm)),
                hasOis = "ON" in c.opticalStabilization,
                supportsUltraHdr = "JPEG_R" in c.outputFormats,
            )
        }
    }

    @Test
    fun `the fixture is the S25 Ultra's four rear lenses`() {
        assertEquals(listOf("2", "5", "6", "7"), probeLenses.map { it.id })
        assertEquals(listOf(0.599f, 1f, 2.741f, 5.061f), probeLenses.map { (it.zoomBase * 1000).roundToInt() / 1000f })
        assertEquals(listOf(true, false, false, false), probeLenses.map { it.supportsUltraHdr })
        assertEquals(listOf(20f, 10f, 2.5f, 1.25f), probeLenses.map { it.minFocusDiopters })
    }

    /** The probe lists BOKEH, NIGHT and FACE_RETOUCH with android.control.zoomRatio in their request keys. */
    private val caps = s25UltraRear(lenses = probeLenses).copy(
        zoomableExtensions = setOf(ExtensionKind.BOKEH, ExtensionKind.NIGHT, ExtensionKind.FACE_RETOUCH),
    )
    private val selfTest = PlanContext(ultraHdrWanted = true, ultraHdrPriority = UltraHdrPriority.ULTRA_HDR)

    @Test
    fun `CAM-ZOOM-04 photo 3x locks the tele instead of leaving the framing to a main-sensor crop`() {
        // Old code: lens null (released for Ultra HDR), so the logical camera took 2.74x from lens 5 (EXIF 6.3 mm).
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 3f), caps, context = selfTest)
        assertEquals("6", plan.lens?.id)
        assertEquals("6", plan.opticalLens?.id)
        assertFalse(plan.ultraHdr)
        assertTrue(plan.warnings.any { it is PlanWarning.UltraHdrNotOnLens && abs(it.lensZoom - 2.741f) < 0.01f })
        assertFalse(plan.warnings.any { it is PlanWarning.LensUnlockedForUltraHdr })
    }

    @Test
    fun `every lens stop gets its own sensor, the 1x lens alone is left to the camera for Ultra HDR`() {
        val expected = mapOf(0.6f to "2", 1f to null, 3f to "6", 5f to "7")
        for ((zoom, lens) in expected) {
            val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = zoom), caps, context = selfTest)
            assertEquals("${zoom}x", lens, plan.lens?.id)
        }
        val wide = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 0.6f), caps, context = selfTest)
        assertTrue(wide.ultraHdr)
        val main = ExposurePlanner.plan(DefaultPresets.DAILY, caps, context = selfTest)
        assertTrue(main.ultraHdr)
        assertEquals("5", main.opticalLens?.id)
        // A crop zoom is checked against the lens it is cut from: 2x the main lens, 3.5x the tele, 10x the 5x.
        val crops = mapOf(2f to "5", 3.5f to "6", 10f to "7")
        for ((zoom, lens) in crops) {
            assertEquals("${zoom}x", lens, ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = zoom), caps, context = selfTest).opticalLens?.id)
        }
    }

    @Test
    fun `a crop zoom of the tele that the camera cut from the main sensor is reported`() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 3.5f), caps, context = selfTest)
        assertNull(plan.lens)
        val warning = CaptureReadback.visibleWarning(PlannedCapture.of(plan), ActualCapture("5", null, null, lensZoom = 1f))
        assertEquals("Saved differently from the preset: Taken with the 1x lens (a crop) instead of the 3x lens", warning)
    }

    @Test
    fun `Hi-Res never counts on a telephoto the camera may not use`() {
        val tele = probeLenses.first { it.id == "6" }
        // Locked: the frames are the tele's own, super-resolution has real samples to work with.
        val locked = LensMap.likelySource(tele.zoomBase, tele, closeUp = false, lenses = probeLenses)
        assertEquals(HiResPolicy.Decision.HI_RES, HiResPolicy.decide(false, tele.zoomBase, locked))
        // Old code judged the unlocked 3x (close-up, or auto lens switching) by the tele and ran
        // Hi-Res on what was a 1.4 MP crop of the main sensor. Now the 1x lens is assumed: digital crop.
        for (closeUp in listOf(true, false)) {
            val source = LensMap.likelySource(tele.zoomBase, null, closeUp = closeUp, lenses = probeLenses)
            assertEquals("closeUp=$closeUp", "5", source?.id)
            assertEquals(HiResPolicy.Decision.DIGITAL_CROP, HiResPolicy.decide(false, tele.zoomBase, source))
        }
        // 1x and 0.6x left to the camera are served from those lenses themselves.
        assertEquals("5", LensMap.likelySource(1f, null, closeUp = false, lenses = probeLenses)?.id)
        assertEquals("2", LensMap.likelySource(0.6f, null, closeUp = false, lenses = probeLenses)?.id)
        // Close-up at 1x hands over to the ultra-wide, which focuses at 5 cm.
        assertEquals("2", LensMap.likelySource(1f, null, closeUp = true, lenses = probeLenses)?.id)
    }

    @Test
    fun `PRE-SHOT-03 portrait 3x takes the tele without the vendor blur rather than a main-sensor crop with it`() {
        // Old code kept BOKEH on the logical camera at 2.74x: saved 4080x3060 with EXIF 6.3 mm.
        val plan = ExposurePlanner.plan(DefaultPresets.PORTRAIT_3X, caps, context = selfTest)
        assertEquals(ExtensionKind.NONE, plan.preset.extension)
        assertEquals("6", plan.lens?.id)
        assertTrue(plan.warnings.any { it is PlanWarning.ExtensionDroppedForZoom && it.kind == ExtensionKind.BOKEH })
    }

    @Test
    fun `close-up below the tele's 40 cm releases the lock and says so on the photo`() {
        val plan = ExposurePlanner.plan(DefaultPresets.DAILY.copy(zoomRatio = 3f), caps, context = selfTest.copy(closeUp = true))
        assertNull(plan.lens)
        assertTrue(plan.closeUp)
        val planned = PlannedCapture.of(plan)
        assertEquals("6", planned.opticalLensId)
        val note = CaptureReadback.visibleWarning(planned, ActualCapture("5", null, null, lensZoom = 1f))
        assertEquals("Close-up: the subject was nearer than the 3x lens can focus, so the 1x lens took this photo, cropped to the same framing", note)
    }

    @Test
    fun `a 3x photo the camera served from the main sensor is never silent`() {
        // The read-back used to compare lenses only for a locked plan, so the unlocked CAM-ZOOM-04 crop passed.
        val unlocked = PlannedCapture(
            presetId = "builtin.daily", presetName = "Daily", lensId = null, manual = null,
            multiFrame = com.presetcam.domain.stack.MultiFrame.OFF, zoom = 3f, look = "NONE",
            opticalLensId = "6", opticalLensZoom = 2.741f,
        )
        val warning = CaptureReadback.visibleWarning(unlocked, ActualCapture("5", null, null, lensZoom = 1f))
        assertEquals("Saved differently from the preset: Taken with the 1x lens (a crop) instead of the 3x lens", warning)
        assertNull(CaptureReadback.visibleWarning(unlocked, ActualCapture("6", null, null, lensZoom = 2.741f)))
    }

    @Test
    fun `the file's focal length names the sensor that took it`() {
        assertEquals("2", LensMap.lensByFocalLength(2.2f, probeLenses)?.id)
        assertEquals("5", LensMap.lensByFocalLength(6.3f, probeLenses)?.id)
        assertEquals("6", LensMap.lensByFocalLength(7.9f, probeLenses)?.id)
        assertEquals("7", LensMap.lensByFocalLength(18.6f, probeLenses)?.id)
        // EXIF rationals round: 7.89 is still the tele; nothing near 10 mm is any lens.
        assertEquals("6", LensMap.lensByFocalLength(7.89f, probeLenses)?.id)
        assertNull(LensMap.lensByFocalLength(10f, probeLenses))
        assertNull(LensMap.lensByFocalLength(null, probeLenses))
        assertNull(LensMap.lensByFocalLength(0f, probeLenses))
    }
}
