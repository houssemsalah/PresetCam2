package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import com.presetcam.domain.image.Raster
import com.presetcam.domain.retouch.PortraitFixture.SIZE
import com.presetcam.domain.retouch.PortraitFixture.bottomEdge
import com.presetcam.domain.retouch.PortraitFixture.contours
import com.presetcam.domain.retouch.PortraitFixture.eyeCentroid
import com.presetcam.domain.retouch.PortraitFixture.leftEdge
import com.presetcam.domain.retouch.PortraitFixture.nostril
import com.presetcam.domain.retouch.PortraitFixture.portrait
import com.presetcam.domain.retouch.PortraitFixture.rightEdge
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FaceReshaperTest {
    private val c = contours()

    /** The person as the lock sees it without a people mask: face outline and neck, feather included. */
    private fun clearBackground(neck: Boolean = true): Plane {
        val m = FaceReshaper.subject(portrait(), FaceFrame(c), null, neck)
        for (i in 0 until m.size) m.values[i] = if (m.values[i] > 0.002f) 1f else 0f
        return m
    }

    private fun changedBackgroundPixels(before: RgbImage, after: RgbImage, face: Plane): Int {
        var n = 0
        for (i in 0 until SIZE * SIZE) {
            if (face.values[i] > 0f) continue
            if (before.r.values[i] != after.r.values[i] || before.g.values[i] != after.g.values[i]) n++
        }
        return n
    }

    @Test
    fun mlsWithOnlyAnchorsIsTheIdentity() {
        val field = MlsWarp.field(200, 200, listOf(Handle.anchor(Pt(50f, 50f)), Handle.anchor(Pt(150f, 120f))), 4, 10f)
        assertTrue(field.isIdentity)
    }

    @Test
    fun mlsMovesAHandleToItsTarget() {
        val handles = listOf(Handle(Pt(100f, 100f), Pt(106f, 100f)), Handle.anchor(Pt(40f, 40f)), Handle.anchor(Pt(160f, 160f)), Handle.anchor(Pt(40f, 160f)), Handle.anchor(Pt(160f, 40f)))
        val field = MlsWarp.field(200, 200, handles, 2, 10f)
        // Backward map: the target pixel samples the source point.
        val source = field.source(106f, 100f)
        assertEquals(100f, source.x, 0.6f)
        assertEquals(100f, source.y, 0.6f)
    }

    @Test
    fun backgroundLockKeepsTheBackgroundExactWhileTheJawSlims() {
        val before = portrait()
        val locked = portrait()
        assertTrue(FaceReshaper.slim(locked, c, 1f).moved)
        assertEquals(0, changedBackgroundPixels(before, locked, clearBackground()))
    }

    @Test
    fun withAPeopleMaskClothesBesideTheJawStayStill() {
        // A people mask covers the whole body: suit, collar, anything held. Only the face moves.
        val people = Plane(SIZE, SIZE, FloatArray(SIZE * SIZE) { 1f })
        val moving = FaceReshaper.subject(portrait(), FaceFrame(c), people, true)
        val before = portrait()
        val after = portrait()
        assertTrue(FaceReshaper.slim(after, c, 1f, people).moved)
        var outside = 0
        var inside = 0
        for (i in 0 until SIZE * SIZE) {
            val changed = before.r.values[i] != after.r.values[i] || before.g.values[i] != after.g.values[i]
            if (!changed) continue
            if (moving.values[i] < 0.004f) outside++ else inside++
        }
        assertEquals("pixels changed away from the face", 0, outside)
        assertTrue("the jaw itself moved: $inside", inside > 100)
    }

    @Test
    fun slimMovesTheJawInwardVisiblyAt100AndAboutHalfAt50() {
        val before = portrait()
        val full = portrait().also { FaceReshaper.slim(it, c, 1f) }
        val half = portrait().also { FaceReshaper.slim(it, c, 0.5f) }
        val row = 300
        val shiftFull = (leftEdge(full, row) - leftEdge(before, row)) + (rightEdge(before, row) - rightEdge(full, row))
        val shiftHalf = (leftEdge(half, row) - leftEdge(before, row)) + (rightEdge(before, row) - rightEdge(half, row))
        assertTrue("full slim narrows the jaw by $shiftFull px", shiftFull in 6f..30f)
        assertTrue("half slim $shiftHalf vs full $shiftFull", shiftHalf in shiftFull * 0.3f..shiftFull * 0.75f)
    }

    @Test
    fun everyReshapeKeepsTheEyesWhereTheyAre() {
        val reference = eyeCentroid(portrait())
        val skin = RetouchEngine.skinMask(portrait(), FaceLandmarks(Box(70f, 40f, 330f, 380f), c), c, 260f)
        val tools: List<Pair<String, (RgbImage) -> Unit>> = listOf(
            "slim" to { im -> FaceReshaper.slim(im, c, 1f) },
            "chin" to { im -> FaceReshaper.doubleChin(im, c, 1f) },
            "volume+" to { im -> FaceReshaper.volume(im, c, 1f) },
            "volume-" to { im -> FaceReshaper.volume(im, c, -1f) },
            "nose" to { im -> FaceReshaper.nose(im, c, 1f) },
            "firm" to { im -> FaceReshaper.firm(im, c, 1f, skin) },
        )
        tools.forEach { (name, run) ->
            val image = portrait()
            run(image)
            val moved = (eyeCentroid(image) - reference).length()
            assertTrue("$name moved the eye by $moved px", moved < 0.6f)
        }
    }

    @Test
    fun doubleChinLiftsTheChinLine() {
        val before = portrait()
        val after = portrait().also { FaceReshaper.doubleChin(it, c, 1f) }
        val lift = bottomEdge(before, 200) - bottomEdge(after, 200)
        assertTrue("chin lifted $lift px", lift in 3f..20f)
    }

    @Test
    fun headSizeGrowsAndShrinksTheWholeHead() {
        val before = portrait()
        val bigger = portrait().also { FaceReshaper.headSize(it, c, 1f) }
        val smaller = portrait().also { FaceReshaper.headSize(it, c, -1f) }
        val row = 210
        fun width(im: RgbImage) = rightEdge(im, row) - leftEdge(im, row)
        assertTrue("bigger ${width(bigger)} vs ${width(before)}", width(bigger) > width(before) + 8f)
        assertTrue("smaller ${width(smaller)} vs ${width(before)}", width(smaller) < width(before) - 8f)
        // Scaled about the chin, the chin itself stays put.
        assertEquals(bottomEdge(before, 200), bottomEdge(bigger, 200), 2.5f)
    }

    @Test
    fun volumeFillsOrSculptsTheCheeks() {
        val before = portrait()
        val fuller = portrait().also { FaceReshaper.volume(it, c, 1f) }
        val sculpted = portrait().also { FaceReshaper.volume(it, c, -1f) }
        val row = 225
        fun width(im: RgbImage) = rightEdge(im, row) - leftEdge(im, row)
        assertTrue("fuller ${width(fuller)} vs ${width(before)}", width(fuller) > width(before) + 3f)
        assertTrue("sculpted ${width(sculpted)} vs ${width(before)}", width(sculpted) < width(before) - 3f)
    }

    @Test
    fun noseNarrowsTheNostrilsAndLeavesTheJawAlone() {
        val before = portrait()
        val after = portrait().also { FaceReshaper.nose(it, c, 1f) }
        val gapBefore = nostril(before, false).x - nostril(before, true).x
        val gapAfter = nostril(after, false).x - nostril(after, true).x
        assertTrue("nostril gap $gapBefore → $gapAfter", gapAfter < gapBefore - 2f)
        assertEquals(leftEdge(before, 300), leftEdge(after, 300), 0.5f)
        assertTrue("nose stays centred", abs((nostril(after, false).x + nostril(after, true).x) / 2f - 200f) < 1f)
    }

    @Test
    fun firmLiftsTheJowls() {
        val before = portrait()
        val skin = RetouchEngine.skinMask(before, FaceLandmarks(Box(70f, 40f, 330f, 380f), c), c, 260f)
        val after = portrait().also { FaceReshaper.firm(it, c, 1f, skin) }
        val row = 320
        val inward = (leftEdge(after, row) - leftEdge(before, row)) + (rightEdge(before, row) - rightEdge(after, row))
        assertTrue("jowls tightened by $inward px", inward > 1.5f)
    }

    @Test
    fun aPeopleMaskLocksEverythingOutsideThePerson() {
        val before = portrait()
        val people = Plane(SIZE, SIZE).also { Raster.fillPolygon(it, c.ovalPolygon(), 1f) }
        val after = portrait().also { FaceReshaper.headSize(it, c, -1f, people) }
        assertEquals(0, changedBackgroundPixels(before, after, clearBackground(neck = false)))
    }
}
