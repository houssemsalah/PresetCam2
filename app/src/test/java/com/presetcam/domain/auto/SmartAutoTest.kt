package com.presetcam.domain.auto

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.ExtensionKind
import com.presetcam.domain.Histogram
import com.presetcam.domain.Look
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PlanContext
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.SubjectHint
import com.presetcam.domain.s25UltraRear
import com.presetcam.domain.stack.MultiFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartAutoTest {
    private val flat = Histogram(List(Histogram.BIN_COUNT) { 1f }, clippedHighlights = 0f, clippedShadows = 0f)

    /** Daylight: ISO 50 at 1/1000 s is a light load of 0.05. */
    private fun day(
        faces: Int = 0,
        histogram: Histogram = flat,
        label: SceneLabel = SceneLabel.NONE,
        shake: Float = 0.05f,
        subjectMotion: Float = 0f,
    ) = SceneSignals(iso = 50, exposureNanos = 1_000_000L, histogram = histogram, faces = faces, shake = shake, subjectMotion = subjectMotion, label = label)

    @Test
    fun `without metering Auto waits with the safe default`() {
        assertEquals(AutoDecision.DEFAULT, SmartAuto.decide(SceneSignals()))
    }

    @Test
    fun `daylight gets the smart merge and a faithful look`() {
        val d = SmartAuto.decide(day())
        assertEquals(AutoScene.STANDARD, d.scene)
        assertEquals(MultiFrame.SMART, d.multiFrame)
        assertEquals(Look.TRUE_TONE, d.look)
        assertEquals(0, d.evThirds)
    }

    @Test
    fun `night picks the night stack, longer when the phone is held still`() {
        val handheld = SmartAuto.decide(SceneSignals(iso = 3200, exposureNanos = 66_000_000L, shake = 0.1f))
        assertEquals(AutoScene.NIGHT, handheld.scene)
        assertEquals(MultiFrame.NIGHT, handheld.multiFrame)
        assertFalse(handheld.tripod)

        val still = SmartAuto.decide(SceneSignals(iso = 3200, exposureNanos = 66_000_000L, shake = 0.005f, steadySeconds = 3f))
        assertEquals(AutoScene.NIGHT_TRIPOD, still.scene)
        assertTrue(still.tripod)
        assertTrue(still.summary().contains("${MultiFrame.NIGHT.frames(true)} fr"))
    }

    @Test
    fun `dim indoor light merges four frames`() {
        val d = SmartAuto.decide(SceneSignals(iso = 800, exposureNanos = 20_000_000L, histogram = flat))
        assertEquals(AutoScene.LOW_LIGHT, d.scene)
        assertEquals(MultiFrame.SMART, d.multiFrame)
    }

    @Test
    fun `high contrast uses the HDR merge only when the phone is steady`() {
        val contrasty = Histogram(List(Histogram.BIN_COUNT) { 1f }, clippedHighlights = 0.05f, clippedShadows = 0.05f)
        assertEquals(MultiFrame.HDR, SmartAuto.decide(day(histogram = contrasty, shake = 0.1f)).multiFrame)
        assertEquals(MultiFrame.SMART, SmartAuto.decide(day(histogram = contrasty, shake = 0.6f)).multiFrame)
        assertEquals(AutoScene.HIGH_CONTRAST, SmartAuto.decide(day(histogram = contrasty)).scene)
    }

    @Test
    fun `backlit faces get HDR and two thirds of a stop more exposure`() {
        val bright = Histogram(List(Histogram.BIN_COUNT) { 1f }, clippedHighlights = 0.12f, clippedShadows = 0f)
        val d = SmartAuto.decide(day(faces = 1, histogram = bright))
        assertEquals(AutoScene.BACKLIT_PEOPLE, d.scene)
        assertEquals(MultiFrame.HDR, d.multiFrame)
        assertEquals(2, d.evThirds)
        assertEquals(SubjectHint.PEOPLE, d.subject)
    }

    @Test
    fun `a moving subject gets one fast frame`() {
        val d = SmartAuto.decide(day(subjectMotion = 0.1f))
        assertEquals(AutoScene.ACTION, d.scene)
        assertEquals(MultiFrame.OFF, d.multiFrame)
        assertEquals(SubjectHint.MOTION, d.subject)
    }

    @Test
    fun `recognised scenes get their look and people always get true tone`() {
        assertEquals(Look.FRESH_FOOD, SmartAuto.decide(day(label = SceneLabel.FOOD)).look)
        assertEquals(Look.GOLDEN, SmartAuto.decide(day(label = SceneLabel.SUNSET)).look)
        assertEquals(Look.RICH, SmartAuto.decide(day(label = SceneLabel.LANDSCAPE)).look)
        assertEquals(Look.TRUE_TONE, SmartAuto.decide(day(label = SceneLabel.FOOD, faces = 2)).look)
        val snow = SmartAuto.decide(day(label = SceneLabel.SNOW_BEACH))
        assertEquals(Look.BRIGHT, snow.look)
        assertEquals(2, snow.evThirds)
    }

    @Test
    fun `every look Auto can pick is a graded look, so the GPU stage never toggles`() {
        SceneLabel.entries.forEach { label ->
            assertFalse(SmartAuto.lookFor(label, people = false) == Look.NONE)
            assertFalse(SmartAuto.lookFor(label, people = true) == Look.NONE)
        }
    }

    @Test
    fun `decision keeps a look chosen by hand and adds to the user's exposure`() {
        val auto = ShootingMode.AUTO.applyTo(DefaultPresets.DAILY)
        val decision = SmartAuto.decide(day(label = SceneLabel.SNOW_BEACH))
        assertEquals(Look.BRIGHT, decision.applyTo(auto).look)
        val mine = auto.copy(look = Look.MATTE, exposure = auto.exposure.copy(evThirds = -1))
        val applied = decision.applyTo(mine)
        assertEquals(Look.MATTE, applied.look)
        assertEquals(1, applied.exposure.evThirds)
    }

    @Test
    fun `stabilizer applies the first decision at once and holds later changes`() {
        val s = AutoStabilizer(holdNanos = 1_000L)
        val day = SmartAuto.decide(day())
        val food = SmartAuto.decide(day(label = SceneLabel.FOOD))
        assertEquals(day, s.update(day, 0L))
        assertEquals(day, s.update(food, 100L))
        assertEquals(day, s.update(food, 600L))
        assertEquals(food, s.update(food, 1_200L))
        // A flicker back resets the wait.
        assertEquals(food, s.update(day, 1_300L))
        assertEquals(food, s.update(food, 1_400L))
        assertEquals(food, s.update(day, 1_500L))
    }

    @Test
    fun `labels map to scenes above the confidence threshold`() {
        assertEquals(SceneLabel.FOOD, SceneLabels.classify(listOf("Food" to 0.9f, "Table" to 0.8f)))
        assertEquals(SceneLabel.NONE, SceneLabels.classify(listOf("Food" to 0.4f)))
        assertEquals(SceneLabel.SUNSET, SceneLabels.classify(listOf("Sky" to 0.7f, "Sunset" to 0.95f)))
        assertEquals(SceneLabel.NONE, SceneLabels.classify(emptyList()))
    }

    @Test
    fun `shake meter smooths speed and counts steady time`() {
        val meter = ShakeMeter()
        val second = 1_000_000_000L
        var motion = meter.update(0.5f, 0f, 0f, 1L)
        assertEquals(0.5f, motion.shake, 1e-4f)
        assertEquals(0f, motion.steadySeconds, 0f)
        var t = 1L
        repeat(40) {
            t += second / 10
            motion = meter.update(0.001f, 0f, 0f, t)
        }
        assertTrue(motion.shake < ShakeMeter.STEADY_RAD_S)
        assertTrue(motion.steadySeconds > 2f)
        motion = meter.update(2f, 0f, 0f, t + second / 2)
        assertEquals(0f, motion.steadySeconds, 0f)
    }

    @Test
    fun `subject motion is the mean luma change`() {
        val a = FloatArray(4) { 0.5f }
        val b = floatArrayOf(0.5f, 0.5f, 0.9f, 0.1f)
        assertEquals(0.2f, SubjectMotion.between(a, b), 1e-5f)
        assertEquals(0f, SubjectMotion.between(a, FloatArray(3)), 0f)
    }

    @Test
    fun `auto mode is a jpeg photo mode with the smart merge and no ultra hdr`() {
        val auto = ShootingMode.AUTO.applyTo(DefaultPresets.DAILY.copy(photoFormat = PhotoFormat.RAW_JPEG, extension = ExtensionKind.NIGHT))
        assertTrue(auto.smartAuto)
        assertEquals(PhotoFormat.JPEG, auto.photoFormat)
        assertEquals(ExtensionKind.NONE, auto.extension)
        assertEquals(MultiFrame.SMART, auto.multiFrame)
        assertEquals(ShootingMode.AUTO, ShootingMode.of(auto))
        assertFalse(ShootingMode.PHOTO.applyTo(auto).smartAuto)
        assertTrue(ShootingMode.AUTO in ShootingMode.available(emptySet()))
        val plan = ExposurePlanner.plan(auto.copy(multiFrame = MultiFrame.OFF), s25UltraRear(), null, PlanContext(ultraHdrWanted = true))
        assertFalse(plan.ultraHdr)
    }
}
