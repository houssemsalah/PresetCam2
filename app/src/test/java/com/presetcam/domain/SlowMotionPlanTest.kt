package com.presetcam.domain

import com.presetcam.domain.settings.VideoStabilization
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Slow-motion planning against the S25 Ultra's probed high-speed list (1080p/720p at 120 and 240). */
class SlowMotionPlanTest {

    private val rear: CameraCapabilities = s25UltraRear().copy(
        highSpeedFps = mapOf(VideoQuality.FHD to setOf(120, 240), VideoQuality.HD to setOf(120, 240)),
    )
    private val front: CameraCapabilities = s25UltraFront().copy(highSpeedFps = mapOf(VideoQuality.FHD to setOf(120)))

    @Test
    fun slowMo240BindsHighSpeedAtFullHd() {
        val plan = ExposurePlanner.plan(DefaultPresets.SLOW_MO_240, rear)
        assertTrue(plan.slowMotion)
        assertEquals(240, plan.preset.video.fps)
        assertEquals(VideoQuality.FHD, plan.preset.video.quality)
        assertFalse(plan.gpuGrade)
        assertFalse(plan.hdrVideo)
        assertEquals(VideoStabilization.OFF, plan.stabilization)
        assertNull(plan.lens)
    }

    @Test
    fun frontCameraFallsBackTo120WithWarning() {
        val plan = ExposurePlanner.plan(DefaultPresets.SLOW_MO_240, front)
        assertTrue(plan.slowMotion)
        assertEquals(120, plan.preset.video.fps)
        assertTrue(plan.warnings.contains(PlanWarning.FpsFallback(240, 120)))
    }

    @Test
    fun uhdSlowMotionDropsToHighSpeedQuality() {
        val preset = DefaultPresets.SLOW_MO_120.copy(video = DefaultPresets.SLOW_MO_120.video.copy(quality = VideoQuality.UHD))
        val plan = ExposurePlanner.plan(preset, rear)
        assertTrue(plan.slowMotion)
        assertEquals(VideoQuality.FHD, plan.preset.video.quality)
        assertTrue(plan.warnings.contains(PlanWarning.VideoQualityFallback(VideoQuality.UHD, VideoQuality.FHD)))
    }

    @Test
    fun manualValuesAreDroppedAndReported() {
        val preset = DefaultPresets.SLOW_MO_240.copy(
            exposure = ExposureSettings(iso = 400, shutterNanos = 2_000_000L),
            focus = FocusSetting.Manual(2f),
        )
        val plan = ExposurePlanner.plan(preset, rear)
        assertNull(plan.manual)
        assertEquals(FocusSetting.Auto, plan.preset.focus)
        assertTrue(plan.warnings.contains(PlanWarning.SlowMotionAutoOnly))
    }

    @Test
    fun withoutHighSpeedModesItIsNormalVideo() {
        val plan = ExposurePlanner.plan(DefaultPresets.SLOW_MO_240, s25UltraRear())
        assertFalse(plan.slowMotion)
        assertTrue(plan.preset.video.fps <= ExposurePlanner.MAX_NORMAL_FPS)
    }
}
