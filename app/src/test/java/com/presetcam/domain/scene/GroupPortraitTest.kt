package com.presetcam.domain.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GroupPortraitTest {
    // Roughly the Galaxy S25 Ultra main camera: 9.792 mm wide sensor, 6.3 mm, 23 mm equivalent.
    private val lens = LensGeometry(
        activeWidth = 4000,
        sensorWidthMm = 9.792f,
        focalMm = 6.3f,
        equivalentFocalMm = 23f,
        focusCalibrated = true,
        minFocusDiopters = 10f,
    )
    private val bounds = SensorRect(0, 0, 4000, 3000)

    /** A face box of the width an adult face has at [metres]. */
    private fun faceAt(metres: Float, x: Int): FaceBox {
        val width = (GroupPortrait.FACE_WIDTH_M / metres * lens.focalMm / lens.sensorWidthMm * lens.activeWidth).toInt()
        return FaceBox(SensorRect(x, 1000, x + width, 1000 + width), 100)
    }

    private fun reading(vararg faces: FaceBox, focus: Float? = null, settled: Boolean = false) =
        GroupReading(faces.toList(), zoomRatio = 1f, activeFocalMm = 6.3f, aperture = 1.7f, focusDiopters = focus, afSettled = settled)

    private fun run(portrait: GroupPortrait, reading: GroupReading, times: Int = 6): GroupPlan? {
        var plan: GroupPlan? = null
        repeat(times) { plan = portrait.update(reading, lens, maxAeRegions = 1, bounds = bounds) }
        return plan
    }

    @Test
    fun `face size gives the distance`() {
        val d = GroupPortrait.diopters(faceAt(2f, 0).rect, lens, 1f)
        assertEquals(0.5f, d, 0.02f)
    }

    @Test
    fun `hyperfocal distance of the main camera wide open is about three metres`() {
        assertEquals(2.9f, GroupPortrait.hyperfocalMetres(lens, 1f, 6.3f, 1.7f), 0.15f)
    }

    @Test
    fun `one face is not a group`() {
        assertNull(run(GroupPortrait(), reading(faceAt(1.5f, 500))))
    }

    @Test
    fun `a group needs a few readings before it counts`() {
        val portrait = GroupPortrait()
        val r = reading(faceAt(1.5f, 500), faceAt(1.6f, 2000))
        assertNull(portrait.update(r, lens, 1, bounds))
        assertNull(portrait.update(r, lens, 1, bounds))
        assertNotNull(portrait.update(r, lens, 1, bounds))
    }

    @Test
    fun `a row of faces at one distance needs no focus help`() {
        val plan = run(GroupPortrait(), reading(faceAt(1.5f, 500), faceAt(1.6f, 1500), faceAt(1.55f, 2500)))!!
        assertEquals(GroupStatus.ALL_SHARP, plan.status)
        assertNull(plan.pinDiopters)
        assertEquals(3, plan.faceCount)
        assertEquals(1, plan.aeRegions.size)
    }

    @Test
    fun `faces at 1 and 2 metres hold focus at the diopter midpoint`() {
        val plan = run(GroupPortrait(), reading(faceAt(1f, 500), faceAt(2f, 2500)))!!
        assertEquals(GroupStatus.FOCUS_BETWEEN, plan.status)
        assertEquals(0.75f, plan.pinDiopters!!, 0.05f)
        assertEquals(1f, plan.nearestMetres, 0.1f)
        assertEquals(2f, plan.farthestMetres, 0.2f)
    }

    @Test
    fun `faces at 0_6 and 4 metres are too deep but still get the best compromise`() {
        val plan = run(GroupPortrait(), reading(faceAt(0.6f, 200), faceAt(4f, 3000)))!!
        assertEquals(GroupStatus.TOO_DEEP, plan.status)
        assertNotNull(plan.pinDiopters)
    }

    @Test
    fun `an uncalibrated lens is never held`() {
        val plan = GroupPortrait().let { p ->
            var out: GroupPlan? = null
            val r = reading(faceAt(1f, 500), faceAt(2f, 2500))
            repeat(6) { out = p.update(r, lens.copy(focusCalibrated = false), 1, bounds) }
            out!!
        }
        assertNull(plan.pinDiopters)
        assertEquals(GroupStatus.TOO_DEEP, plan.status)
    }

    @Test
    fun `the lens reading corrects the size estimate`() {
        // Children: faces smaller than average, so the size estimate puts them too far away.
        val portrait = GroupPortrait()
        val small = FaceBox(faceAt(1f, 500).rect.let { SensorRect(it.left, it.top, it.left + (it.width * 0.75f).toInt(), it.bottom) }, 100)
        val smaller = FaceBox(faceAt(1.15f, 2500).rect.let { SensorRect(it.left, it.top, it.left + (it.width * 0.75f).toInt(), it.bottom) }, 100)
        // Autofocus settled on the nearest child at 1 m (1 diopter).
        val plan = run(portrait, reading(small, smaller, focus = 1f, settled = true), times = 20)!!
        assertEquals(1f, plan.nearestMetres, 0.08f)
    }

    @Test
    fun `small movements do not move a held focus`() {
        val portrait = GroupPortrait()
        val first = run(portrait, reading(faceAt(1f, 500), faceAt(2f, 2500)))!!.pinDiopters!!
        val next = run(portrait, reading(faceAt(1.02f, 520), faceAt(2.05f, 2480)), times = 2)!!.pinDiopters!!
        assertEquals(first, next, 0f)
    }

    @Test
    fun `the group ends a moment after faces leave`() {
        val portrait = GroupPortrait()
        assertNotNull(run(portrait, reading(faceAt(1f, 500), faceAt(2f, 2500))))
        assertNotNull(portrait.update(reading(faceAt(1f, 500)), lens, 1, bounds))
        assertNull(run(portrait, reading(faceAt(1f, 500)), times = 4))
    }

    @Test
    fun `low-score and tiny faces are ignored`() {
        val tiny = FaceBox(SensorRect(0, 0, 40, 40), 100)
        val unsure = faceAt(1.5f, 2000).copy(score = 5)
        assertNull(run(GroupPortrait(), reading(faceAt(1.5f, 500), tiny, unsure)))
    }
}
