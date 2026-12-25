package com.presetcam.domain.retouch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class FaceSteadierTest {
    private fun face(x: Float, y: Float, d: Float = 0.3f) = floatArrayOf(x, y, x + d, y, x + d / 2, y - 0.4f * d)

    @Test
    fun stillFaceWithDetectionNoiseHardlyMoves() {
        // 2% of the eye distance of noise per detection, 30 detections a second, as on his S25.
        val rnd = Random(7)
        val f = FaceSteadier()
        val d = 0.3f
        var rawSq = 0f
        var outSq = 0f
        var t = 0L
        repeat(150) { n ->
            val noisy = face(0.5f, 0.6f, d).map { it + (rnd.nextFloat() - 0.5f) * 2f * 0.02f * d }.toFloatArray()
            val out = f.update(noisy, t)
            if (n > 30) {
                rawSq += (noisy[1] - 0.6f) * (noisy[1] - 0.6f)
                outSq += (out[1] - 0.6f) * (out[1] - 0.6f)
                // A still face is never carried forward on noise.
                assertTrue(f.velocityPerMs().all { it == 0f })
            }
            t += 33
        }
        // At most a third of the wobble is left (root mean square).
        assertTrue("steadied $outSq vs raw $rawSq", outSq < 0.11f * rawSq)
    }

    @Test
    fun movingFaceKeepsUp() {
        // A head turn: 2 eye distances a second across the frame.
        val f = FaceSteadier()
        val d = 0.3f
        var t = 0L
        var x = 0.2f
        var out = f.update(face(x, 0.6f, d), t)
        repeat(30) {
            t += 33
            x += 2f * d * 0.033f
            out = f.update(face(x, 0.6f, d), t)
        }
        // Behind by well under a fifth of the eye distance, and the speed is known for prediction.
        assertTrue("lag ${x - out[0]}", x - out[0] < 0.2f * d)
        assertTrue(f.speed > 1.5f)
        val v = f.velocityPerMs()[0]
        assertEquals(2f * d / 1000f, v, 0.25f * 2f * d / 1000f)
    }

    @Test
    fun firstAnswerIsTakenAsIsAndResetForgets() {
        val f = FaceSteadier()
        val a = face(0.4f, 0.5f)
        assertTrue(f.update(a, 100).contentEquals(a))
        f.reset()
        val b = face(0.7f, 0.2f)
        assertTrue(f.update(b, 200).contentEquals(b))
    }
}
