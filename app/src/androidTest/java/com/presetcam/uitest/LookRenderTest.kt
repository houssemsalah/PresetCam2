package com.presetcam.uitest

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.ImageResemblance
import com.presetcam.domain.Look
import com.presetcam.processing.PhotoFilter
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * R23 on the GPU itself: every look, at 0, 100 and 150 %, rendered by [PhotoFilter]'s GPU path on the
 * first use of the look in a fresh GL context (where the LUT used to replace the photo) and again with
 * the LUT cached, must match the CPU reference [GradeCpu] of the same photo. The GPU path must be the
 * one that produced it: the CPU fallback would hide a GPU fault.
 */
@RunWith(AndroidJUnit4::class)
class LookRenderTest {
    private val context = Gallery.target
    private val diagnostics = DiagnosticsLog(context)

    @Test
    fun everyLookOnTheGpuMatchesTheCpuReferenceOnFirstAndSecondUse() = runBlocking {
        val sample = Gallery.samples().first()
        val source = Gallery.fit(sample.bitmap, SIDE)
        val failures = mutableListOf<String>()
        for (strength in listOf(0f, 1f, 1.5f)) {
            // A new PhotoFilter is a new GL context: every look's first render uploads its LUT.
            val filter = PhotoFilter(context, diagnostics)
            try {
                for (look in Look.entries) for (use in 1..2) {
                    val grade = GradeParams.combine(look, FilterSettings(intensity = strength), protectSkin = true)
                    if (grade.isIdentity) continue
                    val file = jpeg(source, "look-${look.name}-$strength-$use")
                    val input = requireNotNull(BitmapFactory.decodeFile(file.path))
                    filter.apply(Uri.fromFile(file), grade)
                    val output = requireNotNull(BitmapFactory.decodeFile(file.path))
                    val label = "${look.label} ${(strength * 100).toInt()}% use $use"
                    if (filter.lastLookRenderer != PhotoFilter.LookRenderer.GPU) {
                        failures += "$label: rendered by ${filter.lastLookRenderer}, GPU output was rejected"
                        continue
                    }
                    val reference = cpuReference(input, grade)
                    val a = thumb(output)
                    val b = thumb(reference)
                    val r = ImageResemblance.correlation(a, b) ?: 1f
                    val meanDiff = a.indices.sumOf { abs(a[it] - b[it]).toDouble() } / a.size
                    if (r < MIN_CORRELATION || meanDiff > MAX_MEAN_DIFF) failures += "$label: correlation $r, mean difference $meanDiff"
                }
            } finally {
                filter.release()
            }
        }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private fun cpuReference(input: Bitmap, grade: GradeParams): Bitmap {
        val w = input.width
        val h = input.height
        val pixels = IntArray(w * h)
        input.getPixels(pixels, 0, w, 0, 0, w, h)
        GradeCpu.apply(pixels, w, h, 0, h, grade, PHOTO_SEED)
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun thumb(bitmap: Bitmap): FloatArray =
        ImageResemblance.thumbnail(bitmap.width, bitmap.height) { x, y -> bitmap.getPixel(x, y) }

    private fun jpeg(bitmap: Bitmap, name: String): File {
        val dir = File(context.cacheDir, "look-render").apply { mkdirs() }
        return File(dir, "$name.jpg").also { f -> f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) } }
    }

    private companion object {
        const val SIDE = 1024
        const val PHOTO_SEED = 7.31f
        /** GPU and CPU differ by the 8-bit atlas, float precision and JPEG; structure must still match closely. */
        const val MIN_CORRELATION = 0.97f
        const val MAX_MEAN_DIFF = 0.035
    }
}
