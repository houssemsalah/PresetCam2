package com.presetcam.uitest

import android.graphics.Bitmap
import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.processing.DevelopEngine
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A photo developed in tiles, as a save does, must equal the same photo developed in one pass,
 * also after the GPU's textures have grown past the tile size (R-066 keeps them instead of
 * remaking them for each tile size). Clarity, texture, sharpening and noise reduction are on,
 * since those passes read past the tile's edge.
 */
@RunWith(AndroidJUnit4::class)
class DevelopTilesMatchTest {
    private val context = Gallery.target

    private fun maxDifference(a: Bitmap, b: Bitmap): Int {
        assertEquals(a.width, b.width)
        assertEquals(a.height, b.height)
        val pa = IntArray(a.width * a.height).also { a.getPixels(it, 0, a.width, 0, 0, a.width, a.height) }
        val pb = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }
        var worst = 0
        for (i in pa.indices) {
            for (shift in intArrayOf(16, 8, 0)) {
                worst = max(worst, abs((pa[i] shr shift and 0xFF) - (pb[i] shr shift and 0xFF)))
            }
        }
        return worst
    }

    @Test
    fun tiledDevelopEqualsOnePass() = runBlocking<Unit> {
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val photo = Bitmap.createScaledBitmap(sample.bitmap, 1500, 1100, true)
        val engine = DevelopEngine(DiagnosticsLog(context)).also { it.start() }
        try {
            assertTrue("GPU engine not running: ${engine.mode}", engine.mode.startsWith("GPU"))
            val settings = DevelopSettings.DEFAULT
                .with(DevelopParam.EXPOSURE, 0.3f).with(DevelopParam.CLARITY, 40f).with(DevelopParam.TEXTURE, 30f)
                .with(DevelopParam.SHARPENING, 60f).with(DevelopParam.NOISE_REDUCTION, 40f).with(DevelopParam.VIGNETTE, -30f)
            val analysis = engine.analyse(photo)
            // Small tiles first (edge tiles differ in size), then one pass with larger textures, then small tiles again.
            val tiledFirst = engine.develop(photo, settings, analysis, photo.width, photo.height, tile = 512)
            val whole = engine.develop(photo, settings, analysis, photo.width, photo.height, tile = 4096)
            val tiledAfter = engine.develop(photo, settings, analysis, photo.width, photo.height, tile = 384)
            val first = maxDifference(tiledFirst, whole)
            val after = maxDifference(tiledAfter, whole)
            val line = "max difference, 512 px tiles vs one pass: $first; 384 px tiles after it: $after (of 255) on ${engine.mode}"
            InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("develop-tiles", line) })
            assertTrue("512 px tiles differ from one pass by $first", first <= 1)
            assertTrue("384 px tiles, after larger textures, differ from one pass by $after", after <= 1)
        } finally {
            engine.close()
        }
    }
}
