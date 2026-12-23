package com.presetcam.domain.develop

import kotlin.random.Random
import org.junit.Assert.assertTrue
import org.junit.Test

/** Auto and Enhance on night scenes and on bright saturated colour. */
class DevelopAutoNightTest {
    private fun px(r: Int, g: Int, b: Int): Int =
        (0xFF shl 24) or (r.coerceIn(0, 255) shl 16) or (g.coerceIn(0, 255) shl 8) or b.coerceIn(0, 255)

    /**
     * A night street as a phone's night mode leaves it (sRGB): a dark sky and walls, warm street
     * lights tone-mapped to about 0.75 rather than white, and a lit shop window.
     */
    private fun night(w: Int = 240, h: Int = 180): IntArray {
        val rnd = Random(3)
        return IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val n = (rnd.nextFloat() - 0.5f) * 6f
            when {
                (x % 60) in 24..35 && y in 38..56 -> px((200 + n).toInt(), (165 + n).toInt(), (105 + n).toInt()) // street lights
                x in 150..215 && y in 95..140 -> px((150 + n).toInt(), (115 + n).toInt(), (70 + n).toInt()) // shop window
                y < 70 -> px((14 + n).toInt(), (16 + n).toInt(), (30 + n).toInt()) // sky
                y < 150 -> px((38 + n).toInt(), (30 + n).toInt(), (24 + n).toInt()) // walls in warm light
                else -> px((26 + n).toInt(), (24 + n).toInt(), (24 + n).toInt()) // road
            }
        }
    }

    /** Red flowers in daylight: bright, saturated reds close to the top of the red channel. */
    private fun flowers(w: Int = 240, h: Int = 180): IntArray {
        val rnd = Random(5)
        return IntArray(w * h) { i ->
            val x = i % w
            val y = i / w
            val n = (rnd.nextFloat() - 0.5f) * 8f
            when {
                (x / 30 + y / 30) % 2 == 0 && y > 40 -> px((236 + n).toInt(), (40 + n).toInt(), (48 + n).toInt()) // petals
                y <= 40 -> px((150 + n).toInt(), (175 + n).toInt(), (205 + n).toInt()) // sky
                else -> px((60 + n).toInt(), (110 + n).toInt(), (45 + n).toInt()) // leaves
            }
        }
    }

    @Test
    fun autoKeepsANightSceneDark() {
        val work = DevelopAuto.work(night(), 240, 180)
        val before = work.measure(DevelopSettings.DEFAULT)
        val auto = DevelopAuto.auto(work)
        assertTrue("exposure ${auto[DevelopParam.EXPOSURE]}", auto.getValue(DevelopParam.EXPOSURE) <= 0.5f)
        val after = work.measure(DevelopSettings.DEFAULT.with(auto))
        assertTrue("median ${before.median} -> ${after.median}", after.median < before.median + 0.12f)
    }

    @Test
    fun enhanceKeepsMostOfANightScenesWarmth() {
        val work = DevelopAuto.work(night(), 240, 180)
        val full = DevelopAuto.whiteBalance(work).first
        val enhance = DevelopAuto.enhance(work).getValue(DevelopParam.TEMPERATURE)
        assertTrue("full $full", full < -10f)
        assertTrue("enhance $enhance vs full $full", enhance > full * 0.5f)
    }

    @Test
    fun autoDoesNotLiftBrightRedsIntoClipping() {
        val work = DevelopAuto.work(flowers(), 240, 180)
        val before = work.measure(DevelopSettings.DEFAULT)
        val auto = DevelopAuto.auto(work)
        val after = work.measure(DevelopSettings.DEFAULT.with(auto))
        assertTrue("clip ${before.clippedHigh} -> ${after.clippedHigh}", after.clippedHigh <= before.clippedHigh * 1.5f + 0.002f)
        assertTrue("whites ${auto[DevelopParam.WHITES]}", (auto[DevelopParam.WHITES] ?: 0f) > -30f)
    }
}
