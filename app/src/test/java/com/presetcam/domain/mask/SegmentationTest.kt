package com.presetcam.domain.mask

import com.presetcam.domain.image.Plane
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.ln

class SegmentationTest {
    @Test
    fun softmaxLogitsBecomeProbabilities() {
        // Two pixels, three classes, NHWC.
        val out = floatArrayOf(2f, 0f, 0f, 0f, 0f, 5f)
        val p = SegmentationDecoder.classes(out, 2, 1, 3, Activation.AUTO)
        assertEquals(3, p.size)
        for (i in 0..1) assertEquals(1f, p[0].values[i] + p[1].values[i] + p[2].values[i], 1e-5f)
        assertTrue(p[0][0, 0] > 0.7f)
        assertTrue(p[2][1, 0] > 0.95f)
    }

    @Test
    fun probabilitiesArePassedThrough() {
        val out = floatArrayOf(0.2f, 0.8f, 0.6f, 0.4f)
        val p = SegmentationDecoder.classes(out, 2, 1, 2)
        assertEquals(0.2f, p[0][0, 0], 1e-6f)
        assertEquals(0.4f, p[1][1, 0], 1e-6f)
    }

    @Test
    fun nchwIsReadPlaneByPlane() {
        val out = floatArrayOf(0.1f, 0.2f, 0.9f, 0.8f)
        val p = SegmentationDecoder.classes(out, 2, 1, 2, Activation.PROBABILITIES, TensorLayout.NCHW)
        assertEquals(0.2f, p[0][1, 0], 1e-6f)
        assertEquals(0.9f, p[1][0, 0], 1e-6f)
    }

    @Test
    fun binaryLogitsUseSigmoid() {
        val p = SegmentationDecoder.binary(floatArrayOf(-4f, 0f, ln(3f)), 3, 1)
        assertEquals(0.018f, p[0, 0], 1e-3f)
        assertEquals(0.5f, p[1, 0], 1e-6f)
        assertEquals(0.75f, p[2, 0], 1e-5f)
    }

    @Test
    fun argmaxLabelsBecomeAHardPlane() {
        val p = SegmentationDecoder.labels(intArrayOf(2, 7, 3, 2), 2, 2, setOf(2, 3))
        assertEquals(listOf(1f, 0f, 1f, 1f), p.values.toList())
    }

    @Test
    fun letterboxCentresThePhoto() {
        val plan = InputPlan(256, 256, 4000, 3000, ResizeMode.LETTERBOX)
        assertEquals(256f, plan.contentWidth, 1e-3f)
        assertEquals(192f, plan.contentHeight, 1e-3f)
        assertEquals(32f, plan.contentTop, 1e-3f)
        assertEquals(0f, plan.contentLeft, 1e-3f)
        val stretch = InputPlan(256, 256, 4000, 3000, ResizeMode.STRETCH)
        assertEquals(256f, stretch.contentHeight, 1e-3f)
    }

    @Test
    fun inputIsNormalisedAndPaddedWithGrey() {
        val photo = MaskTestImages.rgb(40, 20) { _, _ -> floatArrayOf(1f, 0f, 0.5f) }
        val plan = InputPlan(8, 8, 40, 20, ResizeMode.LETTERBOX)
        val input = plan.input(photo, Normalisation.SIGNED)
        assertEquals(8 * 8 * 3, input.size)
        // Row 0 is padding: mid-grey maps to 0 with mean = std = 127.5.
        assertEquals(0f, input[0], 1e-3f)
        // Row 4 is photo: red 1 → +1, green 0 → −1, blue 0.5 → 0.
        val o = (4 * 8 + 4) * 3
        assertEquals(1f, input[o], 1e-3f)
        assertEquals(-1f, input[o + 1], 1e-3f)
        assertEquals(0f, input[o + 2], 1e-2f)
        val unit = plan.input(photo, Normalisation.UNIT)
        assertEquals(1f, unit[o], 1e-3f)
        assertEquals(0.5f, unit[0], 1e-3f)
    }

    @Test
    fun photoPartCutsTheLetterboxAway() {
        val plan = InputPlan(8, 8, 40, 20, ResizeMode.LETTERBOX)
        // Output marks the content rows (2..5) with 1, padding with 0.
        val output = Plane(8, 8, FloatArray(64) { if (it / 8 in 2..5) 1f else 0f })
        val part = plan.photoPart(output)
        assertEquals(8, part.width)
        assertEquals(4, part.height)
        assertTrue(part.values.all { it > 0.99f })
    }

    @Test
    fun selfieMulticlassComposesPeopleAndBackground() {
        // One pixel of each class 0..5, as already-softmaxed one-hot probabilities.
        val classes = List(6) { c -> Plane(6, 1, FloatArray(6) { if (it == c) 1f else 0f }) }
        val kinds = SegmentComposer.compose(classes, LabelMaps.SELFIE_MULTICLASS)
        assertEquals(1f, kinds.getValue(SegmentKind.HAIR)[1, 0], 0f)
        assertEquals(1f, kinds.getValue(SegmentKind.FACE_SKIN)[3, 0], 0f)
        assertEquals(1f, kinds.getValue(SegmentKind.BACKGROUND)[0, 0], 0f)
        val people = kinds.getValue(SegmentKind.PEOPLE)
        assertEquals(0f, people[0, 0], 0f)
        for (x in 1..5) assertEquals(1f, people[x, 0], 0f)
        assertEquals(people, kinds.getValue(SegmentKind.SUBJECT))
    }

    @Test
    fun subjectOnlyModelsGetABackground() {
        val subject = Plane(2, 1, floatArrayOf(0.9f, 0.2f))
        val kinds = SegmentComposer.compose(listOf(subject), LabelMaps.SUBJECT_BINARY)
        assertEquals(0.1f, kinds.getValue(SegmentKind.BACKGROUND)[0, 0], 1e-6f)
        assertEquals(0.8f, kinds.getValue(SegmentKind.BACKGROUND)[1, 0], 1e-6f)
    }

    @Test
    fun ade20kGroupsSceneClasses() {
        val classes = List(151) { c -> Plane(1, 1, floatArrayOf(if (c == 3 || c == 22 || c == 5) 0.3f else 0f)) }
        val kinds = SegmentComposer.compose(classes, LabelMaps.ADE20K)
        assertEquals(0.3f, kinds.getValue(SegmentKind.SKY)[0, 0], 1e-6f)
        assertEquals(0.3f, kinds.getValue(SegmentKind.WATER)[0, 0], 1e-6f)
        assertEquals(0.3f, kinds.getValue(SegmentKind.VEGETATION)[0, 0], 1e-6f)
        assertEquals(0f, kinds.getValue(SegmentKind.ARCHITECTURE)[0, 0], 0f)
    }

    @Test
    fun depthIsStretchedAndIgnoresOutliers() {
        val raw = FloatArray(200) { it.toFloat() }.also { it[199] = 1e6f }
        val c = DepthDecoder.closeness(raw, 200, 1)
        assertEquals(0f, c[0, 0], 1e-6f)
        assertEquals(1f, c[199, 0], 1e-6f)
        assertTrue("outlier doesn't squash the rest: ${c[150, 0]}", c[150, 0] > 0.7f)
        val far = DepthDecoder.closeness(raw, 200, 1, inverseDepth = false)
        assertEquals(1f, far[0, 0], 1e-6f)
    }
}
