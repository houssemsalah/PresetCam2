package com.presetcam.domain.geometry

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class LensCorrectionTest {
    /** A phone main camera like a 12 MP 4:3 sensor with mild barrel distortion. */
    private val phone = LensProfile.fromCamera2(
        id = "main", name = "Main camera",
        intrinsics = floatArrayOf(3000f, 3000f, 2010f, 1490f, 0f),
        distortion = floatArrayOf(-0.08f, 0.02f, 0f, 0.0005f, -0.0003f),
        activeWidth = 4000, activeHeight = 3000, focalMm = 6.3f,
    )!!

    private val profileOn = LensCorrection(profileEnabled = true, profileId = "main")

    @Test
    fun camera2WithoutDistortionGivesNoProfile() {
        assertNull(LensProfile.fromCamera2("x", "x", floatArrayOf(1f, 1f, 0f, 0f, 0f), FloatArray(5), 10, 10, 4f))
    }

    @Test
    fun undistortInvertsDistort() {
        val lens = LensModel.of(4000, 3000, profileOn.copy(manualDistortion = 30f), phone)
        assertTrue(lens.hasWarp)
        for ((x, y) in listOf(0.0 to 0.0, 4000.0 to 3000.0, 1234.0 to 2500.0, 2010.0 to 1490.0, 3999.0 to 10.0)) {
            val d = lens.distort(x, y)
            val u = lens.undistort(d.x, d.y)
            assertEquals(x, u.x, 1e-3)
            assertEquals(y, u.y, 1e-3)
        }
    }

    @Test
    fun barrelCorrectionPullsCornerSamplesInward() {
        // Barrel distortion squeezes the corners, so the corrected corner reads from nearer the centre.
        val lens = LensModel.of(4000, 3000, profileOn, phone)
        val d = lens.distort(0.0, 0.0)
        assertTrue("corner sample should move inward, got $d", d.x > 0 && d.y > 0)
        // A positive manual slider also removes barrel.
        val manual = LensModel.of(4000, 3000, LensCorrection(manualDistortion = 100f), null)
        val m = manual.distort(0.0, 0.0)
        assertTrue(m.x > 0 && m.y > 0)
        val negative = LensModel.of(4000, 3000, LensCorrection(manualDistortion = -100f), null).distort(0.0, 0.0)
        assertTrue(negative.x < 0 && negative.y < 0)
    }

    @Test
    fun amountZeroDisablesAndAmountScales() {
        val off = LensModel.of(4000, 3000, profileOn.copy(profileDistortion = 0f, profileVignetting = 0f), phone)
        assertTrue(off.isIdentity)
        val half = LensModel.of(4000, 3000, profileOn.copy(profileDistortion = 50f), phone).distort(0.0, 0.0)
        val full = LensModel.of(4000, 3000, profileOn, phone).distort(0.0, 0.0)
        assertEquals(full.x / 2, half.x, full.x * 0.01)
    }

    @Test
    fun widescreenPhotoUsesTheCentreCropOfTheCalibration() {
        // A 16:9 video frame or photo from the same 4:3 sensor, scaled to 1920 wide.
        val lens = LensModel.of(1920, 1080, profileOn, phone)
        val scale = 1920.0 / 4000
        assertEquals(2010 * scale, lens.centerX, 1e-9)
        assertEquals(1490 * scale - (3000 * scale - 1080) / 2, lens.centerY, 1e-9)
        // The optical centre does not move.
        val c = lens.distort(lens.centerX, lens.centerY)
        assertEquals(lens.centerX, c.x, 1e-9)
        assertEquals(lens.centerY, c.y, 1e-9)
    }

    @Test
    fun profilesSurviveJson() {
        val zoom = phone.copy(
            calibrations = listOf(
                phone.calibrations[0],
                phone.calibrations[0].copy(focalMm = 12f, k1 = -0.02, v1 = -0.3, caRedScale = 1.001),
            ),
        )
        val back = LensProfile.fromJson(zoom.toJson())
        assertEquals(zoom, back)
        // Unknown fields from a newer version are ignored.
        val extra = zoom.toJson().replaceFirst("{", "{\"futureField\": 3,")
        assertEquals(zoom, LensProfile.fromJson(extra))
    }

    @Test
    fun zoomCalibrationsInterpolateByFocalLength() {
        val wide = phone.calibrations[0].copy(focalMm = 10f, k1 = -0.10)
        val tele = wide.copy(focalMm = 20f, k1 = 0.02)
        val p = phone.copy(calibrations = listOf(tele, wide))
        assertEquals(-0.04, p.calibrationFor(15f).k1, 1e-9)
        assertEquals(-0.10, p.calibrationFor(5f).k1, 1e-9)
        assertEquals(0.02, p.calibrationFor(40f).k1, 1e-9)
        assertEquals(-0.10, p.calibrationFor(null).k1, 1e-9)
    }

    @Test
    fun calibrationsPickNearestFocusAndAperture() {
        val base = phone.calibrations[0].copy(focalMm = 24f)
        val p = phone.copy(
            calibrations = listOf(
                base.copy(focusDistanceM = 0.5f, aperture = 2.8f, v1 = -0.9),
                base.copy(focusDistanceM = 0f, aperture = 2.8f, v1 = -0.8),
                base.copy(focusDistanceM = 0f, aperture = 8f, v1 = -0.2),
            ),
        )
        assertEquals(-0.9, p.calibrationFor(24f, focusDistanceM = 0.4f, aperture = 2.8f).v1, 1e-9)
        assertEquals(-0.2, p.calibrationFor(24f, focusDistanceM = null, aperture = 8f).v1, 1e-9)
        assertEquals(-0.8, p.calibrationFor(24f, focusDistanceM = 100f, aperture = 2f).v1, 1e-9)
    }

    @Test
    fun dngVignetteOpcodeBecomesTheInverseGain() {
        val g = doubleArrayOf(0.4, 0.1, 0.0, 0.0, 0.0)
        val p = LensProfile.fromDngOpcodes(
            "dng", "RAW", 4000, 3000,
            kr = doubleArrayOf(1.0, 0.0, 0.0, 0.0), kt = doubleArrayOf(0.0, 0.0),
            centerX = 0.5, centerY = 0.5, vignetteK = g,
        )
        val lens = LensModel.of(4000, 3000, profileOn, p)
        assertFalse(lens.hasWarp)
        // Half way to the corner: r = 0.5 of the centre-to-corner distance.
        val r = 0.5
        val expected = 1 + g[0] * r * r + g[1] * r.pow(4)
        assertEquals(expected, lens.vignetteGain(2000.0 + 1000.0, 1500.0 + 750.0), 0.01)
        assertEquals(1.0, lens.vignetteGain(2000.0, 1500.0), 1e-12)
    }

    @Test
    fun manualVignettingBrightensCornersOnly() {
        val lens = LensModel.of(4000, 3000, LensCorrection(manualVignetting = 50f), null)
        assertEquals(1.0, lens.vignetteGain(2000.0, 1500.0), 1e-12)
        assertTrue(lens.vignetteGain(0.0, 0.0) > 1.5)
        val darken = LensModel.of(4000, 3000, LensCorrection(manualVignetting = -50f), null)
        assertTrue(darken.vignetteGain(0.0, 0.0) < 0.7)
    }

    @Test
    fun manualFringeSlidersMagnifyChannels() {
        val lens = LensModel.of(4000, 3000, LensCorrection(manualRedCyan = 100f, manualBlueYellow = -100f), null)
        assertEquals(1.003, lens.redScale, 1e-12)
        assertEquals(0.997, lens.blueScale, 1e-12)
        assertFalse(lens.isIdentity)
    }

    // ---- CPU warper -------------------------------------------------------------------------

    private fun pattern(w: Int, h: Int) = IntArray(w * h) { i ->
        val x = i % w
        val y = i / w
        (0xFF shl 24) or (((x * 7 + y * 3) and 0xFF) shl 16) or (((x * 13) xor (y * 5) and 0xFF) shl 8) or ((x + y * 11) and 0xFF)
    }

    @Test
    fun noEditCopiesPixelsExactly() {
        val src = pattern(37, 23)
        val out = GeometryWarper(GeometryTransform(37, 23, GeometrySettings.NONE)).warp(src)
        assertTrue(src.contentEquals(out))
    }

    @Test
    fun quarterTurnRotatesPixels() {
        val w = 31
        val h = 17
        val src = pattern(w, h)
        val warper = GeometryWarper(GeometryTransform(w, h, GeometrySettings(quarterTurns = 1)))
        assertEquals(h, warper.outputWidth)
        assertEquals(w, warper.outputHeight)
        val out = warper.warp(src)
        // Clockwise: source (x, y) lands at (h - 1 - y, x).
        for (y in 0 until h) for (x in 0 until w) {
            assertEquals("at $x,$y", src[y * w + x], out[x * h + (h - 1 - y)])
        }
    }

    @Test
    fun cropTakesTheRightPixels() {
        val src = pattern(40, 30)
        val s = GeometrySettings(crop = CropRect(0.25f, 0.5f, 0.75f, 1f))
        val out = GeometryWarper(GeometryTransform(40, 30, s)).warp(src)
        assertEquals(20 * 15, out.size)
        assertEquals(src[15 * 40 + 10], out[0])
        assertEquals(src[29 * 40 + 29], out[14 * 20 + 19])
    }

    @Test
    fun rowsRenderedSeparatelyMatchOneCall() {
        val src = pattern(64, 48)
        val s = GeometrySettings(straighten = 7f, vertical = 20f, lens = LensCorrection(manualDistortion = 40f))
        val t = GeometryTransform(64, 48, CropSolver.refit(s, 64, 48, LensModel.of(64, 48, s.lens, null)), LensModel.of(64, 48, s.lens, null))
        val warper = GeometryWarper(t)
        val whole = warper.warp(src)
        val parts = IntArray(whole.size)
        warper.warp(src, parts, 0, 10)
        warper.warp(src, parts, 10, warper.outputHeight)
        assertTrue(whole.contentEquals(parts))
    }

    @Test
    fun warperFollowsTheTransformExactly() {
        val s = GeometrySettings(straighten = -4f, horizontal = 15f, lens = profileOn.copy(manualDistortion = -20f))
        val lens = LensModel.of(4000, 3000, s.lens, phone)
        val t = GeometryTransform(4000, 3000, CropSolver.refit(s, 4000, 3000, lens), lens)
        val mapper = PixelMapper(t)
        val out = DoubleArray(2)
        for ((ox, oy) in listOf(0.5 to 0.5, 1000.0 to 700.0, t.outputWidth - 0.5 to t.outputHeight - 0.5)) {
            val expected = t.outputToSource(ox, oy)!!
            assertTrue(mapper.map(ox, oy, out))
            assertEquals(expected.x, out[0], 1e-6)
            assertEquals(expected.y, out[1], 1e-6)
        }
    }

    @Test
    fun vignetteCorrectionFlattensAVignettedFrame() {
        // A grey frame darkened by V(r) = 1 - 0.5 r², which the profile then removes.
        val w = 80
        val h = 60
        val p = LensProfile(
            id = "v", name = "v", referenceWidth = w, referenceHeight = h,
            calibrations = listOf(LensCalibration(fx = 50.0, fy = 50.0, cx = 40.0, cy = 30.0, v1 = -0.5)),
        )
        val lens = LensModel.of(w, h, profileOn, p)
        val src = IntArray(w * h) { i ->
            val x = i % w + 0.5
            val y = i / w + 0.5
            val r2 = ((x - 40) / 50).pow(2) + ((y - 30) / 50).pow(2)
            val lin = GeometryWarper.srgbToLinear(0.6) * (1 - 0.5 * r2)
            val v = (GeometryWarper.linearToSrgb(lin) * 255).toInt()
            (0xFF shl 24) or (v shl 16) or (v shl 8) or v
        }
        val out = GeometryWarper(GeometryTransform(w, h, GeometrySettings(lens = profileOn), lens)).warp(src)
        val centre = out[30 * w + 40] and 0xFF
        val corner = out[1 * w + 1] and 0xFF
        assertEquals(153.0, centre.toDouble(), 2.0)
        assertTrue("corner $corner vs centre $centre", abs(corner - centre) <= 3)
        assertTrue((src[1 * w + 1] and 0xFF) < centre - 20)
    }

    @Test
    fun chromaticAberrationIsRealigned() {
        // A soft-edged white disc whose red channel the lens magnified by 5 %: removing it lines the red edge up again.
        val w = 101
        val h = 101
        val k = 1.05
        fun disc(x: Double, y: Double, s: Double): Int {
            val r = hypot((x - 50.5) / s, (y - 50.5) / s)
            return (((30 - r) / 3 + 0.5).coerceIn(0.0, 1.0) * 255).toInt()
        }
        val src = IntArray(w * h) { i ->
            val x = i % w + 0.5
            val y = i / w + 0.5
            val g = disc(x, y, 1.0)
            val r = disc(x, y, k)
            (0xFF shl 24) or (r shl 16) or (g shl 8) or g
        }
        val p = LensProfile(
            id = "ca", name = "ca", referenceWidth = w, referenceHeight = h,
            calibrations = listOf(LensCalibration(fx = 80.0, fy = 80.0, cx = 50.5, cy = 50.5, caRedScale = k)),
        )
        val on = profileOn.copy(removeChromaticAberration = true)
        val lens = LensModel.of(w, h, on, p)
        val out = GeometryWarper(GeometryTransform(w, h, GeometrySettings(lens = on), lens)).warp(src)
        var before = 0
        var after = 0
        for (i in src.indices) {
            before += abs(((src[i] shr 16) and 0xFF) - ((src[i] shr 8) and 0xFF))
            after += abs(((out[i] shr 16) and 0xFF) - ((out[i] shr 8) and 0xFF))
        }
        assertTrue("fringe before $before, after $after", after < before / 3)
    }

    @Test
    fun masksFollowTheSameMove() {
        val w = 40
        val h = 30
        val mask = FloatArray(20 * 15) { i -> if (i % 20 < 10) 1f else 0f } // left half, at half resolution
        val warper = GeometryWarper(GeometryTransform(w, h, GeometrySettings(quarterTurns = 2)))
        val out = warper.warpChannel(mask, 20, 15)
        assertEquals(0f, out[5 * w + 2], 1e-6f) // left of the turned picture was the right of the source
        assertEquals(1f, out[5 * w + 37], 1e-6f)
    }

    @Test
    fun shrinkingEditsSupersample() {
        assertEquals(1, GeometryWarper(GeometryTransform(400, 300, GeometrySettings.NONE)).supersample)
        val small = GeometrySettings(scale = 50f, constrainCrop = false)
        assertEquals(2, GeometryWarper(GeometryTransform(400, 300, small)).supersample)
    }

    // ---- Shader uniforms --------------------------------------------------------------------

    @Test
    fun shaderMathMatchesTheTransform() {
        val s = GeometrySettings(
            quarterTurns = 1, straighten = 3f, vertical = -25f,
            lens = profileOn.copy(manualDistortion = 15f, manualVignetting = 20f, profileVignetting = 100f),
        )
        val vig = phone.copy(calibrations = listOf(phone.calibrations[0].copy(v1 = -0.4, v2 = 0.1)))
        val lens = LensModel.of(4000, 3000, s.lens, vig)
        val t = GeometryTransform(4000, 3000, CropSolver.refit(s, 4000, 3000, lens), lens)
        val u = GeometryUniforms.of(t)
        assertEquals(t.outputWidth.toFloat(), u.outputSize[0])
        for ((ox, oy) in listOf(0.5 to 0.5, 800.5 to 1900.5, t.outputWidth - 0.5 to t.outputHeight - 0.5)) {
            val e = t.outputToSource(ox, oy)!!
            val a = u.mapToSource(ox.toFloat(), oy.toFloat())
            assertNotNull(a)
            // Float precision on a 12 MP frame: well under a tenth of a pixel.
            assertEquals(e.x, a!![0].toDouble(), 0.05)
            assertEquals(e.y, a[1].toDouble(), 0.05)
            assertEquals(lens.vignetteGain(e.x, e.y), u.vignetteGain(a[0], a[1]).toDouble(), 1e-3)
        }
        for (name in GeometryShaders.UNIFORM_NAMES) {
            assertTrue("$name missing from shaders", name in GeometryShaders.FRAGMENT || name in GeometryShaders.VERTEX)
        }
    }

    // ---- Adobe lens profiles ----------------------------------------------------------------

    private val lcpAttributes = """<?xml version="1.0" encoding="UTF-8"?>
<x:xmpmeta xmlns:x="adobe:ns:meta/">
 <rdf:RDF xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#">
  <rdf:Description rdf:about="" xmlns:photoshop="http://ns.adobe.com/photoshop/1.0/">
   <photoshop:CameraProfiles>
    <rdf:Seq>
     <rdf:li>
      <rdf:Description xmlns:stCamera="http://ns.adobe.com/photoshop/1.0/camera-profile"
        stCamera:Author="Someone" stCamera:Make="Acme" stCamera:Model="A1" stCamera:Lens="Acme 24-70mm &amp; more"
        stCamera:CameraPrettyName="Acme A1" stCamera:ProfileName="Acme 24-70 test"
        stCamera:FocalLength="24" stCamera:FocusDistance="10000" stCamera:ApertureValue="4"
        stCamera:ImageWidth="6000" stCamera:ImageLength="4000">
       <stCamera:PerspectiveModel>
        <rdf:Description stCamera:Version="2" stCamera:FocalLengthX="0.85" stCamera:FocalLengthY="0.85"
          stCamera:ImageXCenter="0.5" stCamera:ImageYCenter="0.333"
          stCamera:RadialDistortParam1="-0.12" stCamera:RadialDistortParam2="0.05" stCamera:RadialDistortParam3="-0.01">
         <stCamera:VignetteModel>
          <rdf:Description stCamera:FocalLengthX="0.85" stCamera:FocalLengthY="0.85"
            stCamera:VignetteModelParam1="-0.6" stCamera:VignetteModelParam2="0.2"/>
         </stCamera:VignetteModel>
        </rdf:Description>
       </stCamera:PerspectiveModel>
       <stCamera:ChromaticRedGreenModel>
        <rdf:Description stCamera:ScaleFactor="1.0004"/>
       </stCamera:ChromaticRedGreenModel>
      </rdf:Description>
     </rdf:li>
     <rdf:li>
      <rdf:Description stCamera:FocalLength="70" stCamera:FocusDistance="10000">
       <stCamera:PerspectiveModel>
        <rdf:Description stCamera:FocalLengthX="2.4" stCamera:FocalLengthY="2.4" stCamera:RadialDistortParam1="0.03"/>
       </stCamera:PerspectiveModel>
      </rdf:Description>
     </rdf:li>
    </rdf:Seq>
   </photoshop:CameraProfiles>
  </rdf:Description>
 </rdf:RDF>
</x:xmpmeta>"""

    @Test
    fun readsAdobeLensProfilesInAttributeForm() {
        val p = LcpImporter.parse(lcpAttributes, "acme")
        assertEquals("Acme 24-70 test", p.name)
        assertEquals("Acme 24-70mm & more", p.lensModel)
        assertEquals(LensProfileSource.LCP_IMPORT, p.source)
        assertEquals(6000, p.referenceWidth)
        assertEquals(2, p.calibrations.size)
        val wide = p.calibrations[0]
        assertEquals(24f, wide.focalMm)
        assertEquals(0f, wide.focusDistanceM) // 10000 means infinity
        assertEquals(4f, wide.aperture, 1e-4f) // APEX 4 = f/4
        assertEquals(0.85 * 6000, wide.fx, 1e-9)
        assertEquals(0.333 * 6000, wide.cy, 1e-9)
        assertEquals(-0.12, wide.k1, 1e-12)
        assertEquals(-0.6, wide.v1, 1e-12)
        assertEquals(1.0004, wide.caRedScale, 1e-12)
        assertEquals(1.0, wide.caBlueScale, 1e-12)
        val tele = p.calibrations[1]
        assertEquals(3000.0, tele.cx, 1e-9) // missing centre defaults to the middle
        assertEquals(0.03, tele.k1, 1e-12)
    }

    @Test
    fun readsTheElementFormAndIgnoresEntityTricks() {
        val text = """<?xml version="1.0"?>
<!DOCTYPE x [ <!ENTITY big "AAAAAAAAAAAAAAAAAAAAAAAA"> <!ENTITY ext SYSTEM "file:///etc/passwd"> ]>
<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF><rdf:Description><photoshop:CameraProfiles><rdf:Seq>
<rdf:li rdf:parseType="Resource">
  <stCamera:Make>&ext;</stCamera:Make>
  <stCamera:Model>Pocket</stCamera:Model>
  <stCamera:FocalLength>4.5</stCamera:FocalLength>
  <stCamera:PerspectiveModel rdf:parseType="Resource">
    <stCamera:FocalLengthX>0.9</stCamera:FocalLengthX>
    <stCamera:FocalLengthY>0.9</stCamera:FocalLengthY>
    <stCamera:RadialDistortParam1>-0.2</stCamera:RadialDistortParam1>
    <!-- a comment with <tags> inside -->
  </stCamera:PerspectiveModel>
</rdf:li>
</rdf:Seq></photoshop:CameraProfiles></rdf:Description></rdf:RDF></x:xmpmeta>"""
        val p = LcpImporter.parse(text, "pocket", imageWidth = 4000, imageHeight = 3000)
        assertEquals("&ext;", p.cameraMake) // left as text, never resolved
        assertEquals("Pocket", p.cameraModel)
        assertEquals(4000, p.referenceWidth)
        val c = p.calibrations.single()
        assertEquals(3600.0, c.fx, 1e-9)
        assertEquals(-0.2, c.k1, 1e-12)
        assertEquals(2000.0, c.cx, 1e-9)
    }

    @Test
    fun rejectsFilesThatAreNotLensProfiles() {
        for (bad in listOf("", "<html><body>hello</body></html>", "<a b=\"unterminated")) {
            try {
                LcpImporter.parse(bad, "x")
                fail("should have rejected: $bad")
            } catch (e: LcpImporter.LcpException) {
                assertTrue(e.message!!.isNotBlank())
            }
        }
    }
}
