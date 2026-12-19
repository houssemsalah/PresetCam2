package com.presetcam.domain.mask

import com.presetcam.domain.edit.Frame
import com.presetcam.domain.image.Plane
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MaskRendererTest {
    private val target = MaskTestImages.whole(100, 50)

    /** Left half of the frame (x < 50), hard edged. */
    private val leftHalf = MaskShape.LinearGradient(MaskPoint(49f, 25f), MaskPoint(51f, 25f))

    /** A hard disc around (50, 25) with radius 15. */
    private val disc = MaskShape.RadialGradient(MaskPoint(50f, 25f), 15f, 15f, feather = 0f)

    private fun render(vararg components: MaskComponent, feather: Float = 0f, invert: Boolean = false, opacity: Float = 1f, sources: MaskSources = MaskSources()) =
        MaskRenderer.render(Mask(components.toList(), feather = feather, invert = invert, opacity = opacity), target, sources)

    @Test
    fun addIsTheUnion() {
        val m = render(MaskComponent(leftHalf), MaskComponent(disc))
        assertEquals(1f, m[10, 25], 1e-5f)
        assertEquals(1f, m[60, 25], 1e-5f)
        assertEquals(0f, m[90, 25], 1e-5f)
    }

    @Test
    fun subtractCutsOut() {
        val m = render(MaskComponent(leftHalf), MaskComponent(disc, MaskOp.SUBTRACT))
        assertEquals(1f, m[10, 25], 1e-5f)
        assertEquals(0f, m[45, 25], 1e-5f)
        assertEquals(0f, m[60, 25], 1e-5f)
    }

    @Test
    fun intersectKeepsTheOverlap() {
        val m = render(MaskComponent(leftHalf), MaskComponent(disc, MaskOp.INTERSECT))
        assertEquals(0f, m[10, 25], 1e-5f)
        assertEquals(1f, m[45, 25], 1e-5f)
        assertEquals(0f, m[60, 25], 1e-5f)
    }

    @Test
    fun theFirstComponentAlwaysAdds() {
        val m = render(MaskComponent(disc, MaskOp.SUBTRACT))
        assertEquals(1f, m[50, 25], 1e-5f)
    }

    @Test
    fun componentInvertAndAmount() {
        val inverted = render(MaskComponent(disc, invert = true))
        assertEquals(0f, inverted[50, 25], 1e-5f)
        assertEquals(1f, inverted[5, 5], 1e-5f)
        val half = render(MaskComponent(disc, amount = 0.5f))
        assertEquals(0.5f, half[50, 25], 1e-5f)
    }

    @Test
    fun maskInvertAndOpacity() {
        val m = render(MaskComponent(disc), invert = true, opacity = 0.8f)
        assertEquals(0f, m[50, 25], 1e-5f)
        assertEquals(0.8f, m[5, 5], 1e-5f)
    }

    @Test
    fun invertingTheSubjectGivesTheBackgroundEvenWithSubtractions() {
        // Invert applies after the join, like Lightroom's mask-level invert.
        val m = render(MaskComponent(leftHalf), MaskComponent(disc, MaskOp.SUBTRACT), invert = true)
        assertEquals(0f, m[10, 25], 1e-5f)
        assertEquals(1f, m[60, 25], 1e-5f)
    }

    @Test
    fun featherSoftensAHardEdgeSmoothly() {
        val m = render(MaskComponent(leftHalf), feather = 12f)
        assertEquals(1f, m[5, 25], 1e-4f)
        assertEquals(0f, m[95, 25], 1e-4f)
        var last = 2f
        for (x in 30..70) {
            assertTrue("monotonic at $x", m[x, 25] <= last + 1e-5f)
            last = m[x, 25]
        }
        assertEquals(0.5f, (m[49, 25] + m[50, 25]) / 2f, 0.06f)
        assertTrue(m[44, 25] in 0.6f..0.99f)
    }

    @Test
    fun featherIsInPhotoPixelsSoPreviewAndExportMatch() {
        val mask = Mask(listOf(MaskComponent(leftHalf)), feather = 12f)
        val full = MaskRenderer.render(mask, MaskTarget.wholePhoto(100, 50, 100, 50))
        val preview = MaskRenderer.render(mask, MaskTarget.wholePhoto(100, 50, 50, 25))
        for (x in 0 until 50) assertEquals("x=$x", (full[2 * x, 24] + full[2 * x + 1, 24]) / 2f, preview[x, 12], 0.05f)
    }

    @Test
    fun aTileMatchesTheWholeRender() {
        val image = MaskTestImages.rgb(120, 80) { x, y ->
            if ((x - 60) * (x - 60) + (y - 40) * (y - 40) < 500) floatArrayOf(0.9f, 0.2f, 0.1f) else floatArrayOf(0.15f, 0.5f, 0.2f)
        }
        val red = ColourSampler.sample(image, 60, 40, MaskPoint(60f, 40f))
        val stroke = MaskStroke(listOf(MaskPoint(40f, 30f), MaskPoint(70f, 45f)), 12f, autoMask = true)
        val mask = Mask(
            listOf(
                MaskComponent(MaskShape.ColourRange(listOf(red))),
                MaskComponent(MaskShape.Brush(listOf(stroke))),
                MaskComponent(MaskShape.RadialGradient(MaskPoint(60f, 40f), 50f, 30f), MaskOp.INTERSECT),
            ),
            feather = 6f,
        )
        val whole = MaskTarget.wholePhoto(120, 80, 120, 80)
        val full = MaskRenderer.render(mask, whole, MaskSources(image))
        val tile = MaskTarget(Frame(48f, 24f, 1f), 30, 30, 120f, 80f)
        val pad = MaskRenderer.padding(mask, 1f)
        val padded = tile.padded(pad)
        val crop = crop(image, padded.frame.left.toInt(), padded.frame.top.toInt(), padded.width, padded.height)
        val part = MaskRenderer.renderTile(mask, tile, MaskSources(crop), pad)
        var worst = 0f
        for (y in 0 until 30) for (x in 0 until 30) worst = maxOf(worst, kotlin.math.abs(part[x, y] - full[x + 48, y + 24]))
        assertTrue("worst difference $worst", worst < 0.02f)
    }

    @Test
    fun needsListsWhatMustBeLoaded() {
        assertTrue(MaskRenderer.needs(Mask(listOf(MaskComponent(disc)))).ready)
        val n = MaskRenderer.needs(
            Mask(
                listOf(
                    MaskComponent(MaskShape.LuminanceRange(0.2f, 0.4f)),
                    MaskComponent(MaskShape.DepthRange(0.5f, 1f)),
                    MaskComponent(MaskShape.Segment(SegmentKind.SKY)),
                ),
            ),
        )
        assertTrue(n.image)
        assertTrue(n.depth)
        assertEquals(setOf(SegmentRef(SegmentKind.SKY)), n.segments)
        assertFalse(n.ready)
        val plainBrush = Mask(listOf(MaskComponent(MaskShape.Brush(listOf(MaskStroke(listOf(MaskPoint(1f, 1f)), 3f))))))
        assertFalse(MaskRenderer.needs(plainBrush).image)
    }

    @Test
    fun segmentsComeFromTheLookupAndFollowTheFrame() {
        // A low-res sky map for a 200×100 photo: top half sky.
        val sky = PhotoPlane(Plane(20, 10, FloatArray(200) { if (it / 20 < 5) 1f else 0f }), 200f, 100f)
        val sources = MaskSources(segments = SegmentLookup { ref -> if (ref.kind == SegmentKind.SKY) sky else null })
        val mask = Mask(listOf(MaskComponent(MaskShape.Segment(SegmentKind.SKY))))
        val crop = MaskRenderer.render(mask, MaskTarget(Frame(100f, 0f, 0.5f), 40, 50, 200f, 100f), sources)
        assertEquals(1f, crop[20, 5], 1e-4f)
        assertEquals(0f, crop[20, 45], 1e-4f)
        val missing = MaskRenderer.render(Mask(listOf(MaskComponent(MaskShape.Segment(SegmentKind.PEOPLE)))), target, sources)
        assertEquals(0f, MaskRenderer.coverage(missing), 0f)
    }

    @Test
    fun missingPixelsGiveAnEmptyMaskInsteadOfACrash() {
        val m = render(MaskComponent(MaskShape.ColourRange(emptyList())), MaskComponent(MaskShape.LuminanceRange(0f, 1f)))
        assertEquals(0f, MaskRenderer.coverage(m), 0f)
    }

    @Test
    fun masksRoundTripThroughJson() {
        val mask = Mask(
            listOf(
                MaskComponent(MaskShape.Brush(listOf(MaskStroke(listOf(MaskPoint(1f, 2f), MaskPoint(3f, 4f)), 9f, erase = true, autoMask = true)))),
                MaskComponent(leftHalf, MaskOp.SUBTRACT, invert = true, amount = 0.7f),
                MaskComponent(disc, MaskOp.INTERSECT),
                MaskComponent(MaskShape.ColourRange(listOf(ColourSample(MaskPoint(5f, 6f), 0.6f, 0.1f, 0.05f)), 30f)),
                MaskComponent(MaskShape.LuminanceRange(0.1f, 0.3f, 0f, 0.2f)),
                MaskComponent(MaskShape.DepthRange(0.4f, 0.9f)),
                MaskComponent(MaskShape.Segment(SegmentKind.OBJECT, objectId = 3)),
            ),
            name = "Sky and face",
            feather = 15f,
            invert = true,
            opacity = 0.6f,
        )
        val json = Json { ignoreUnknownKeys = true }
        val text = json.encodeToString(Mask.serializer(), mask)
        assertEquals(mask, json.decodeFromString(Mask.serializer(), text))
        assertTrue(text.contains("\"luminance_range\""))
    }

    @Test
    fun sanitizedClampsBadValues() {
        val bad = Mask(
            listOf(
                MaskComponent(MaskShape.LuminanceRange(0.8f, 0.2f, -1f, 5f), amount = 3f),
                MaskComponent(MaskShape.ColourRange(List(9) { ColourSample(MaskPoint(0f, 0f), 0.5f, 0f, 0f) }, 400f)),
            ),
            feather = -4f,
            opacity = 2f,
        ).sanitized()
        val lum = bad.components[0].shape as MaskShape.LuminanceRange
        assertTrue(lum.low <= lum.high)
        assertTrue(lum.lowFalloff >= 0f && lum.highFalloff <= 1f)
        assertEquals(1f, bad.components[0].amount, 0f)
        val colour = bad.components[1].shape as MaskShape.ColourRange
        assertEquals(MAX_COLOUR_SAMPLES, colour.samples.size)
        assertEquals(100f, colour.refine, 0f)
        assertEquals(0f, bad.feather, 0f)
        assertEquals(1f, bad.opacity, 0f)
    }

    @Test
    fun paddingCoversFeatherAndAutoMask() {
        val mask = Mask(listOf(MaskComponent(MaskShape.Brush(listOf(MaskStroke(listOf(MaskPoint(0f, 0f)), 40f, autoMask = true))))), feather = 10f)
        assertTrue(MaskRenderer.padding(mask, 0.5f) >= 22)
        assertNotNull(MaskRenderer.padding(Mask(listOf(MaskComponent(disc))), 1f).takeIf { it == 0 })
    }

    private fun crop(image: com.presetcam.domain.retouch.RgbImage, left: Int, top: Int, w: Int, h: Int) =
        MaskTestImages.rgb(w, h) { x, y ->
            val sx = (left + x).coerceIn(0, image.width - 1)
            val sy = (top + y).coerceIn(0, image.height - 1)
            floatArrayOf(image.r[sx, sy], image.g[sx, sy], image.b[sx, sy])
        }
}
