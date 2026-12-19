package com.presetcam.domain.sharing

import com.presetcam.data.PresetCodec
import com.presetcam.domain.DefaultPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QrCodesTest {

    @Test
    fun `a preset code survives drawing and reading back`() {
        val code = (ShareCode.encode(PresetCodec.encode(listOf(DefaultPresets.ALL.last()))) as ShareCode.EncodeResult.Codes).parts.first()
        val matrix = assertNotNullAndGet(QrCodes.encode(code))
        val scale = 4
        val side = matrix.size * scale
        val pixels = IntArray(side * side) { i ->
            if (matrix[(i % side) / scale, (i / side) / scale]) BLACK else WHITE
        }
        assertEquals(code, QrCodes.decodeArgb(pixels, side, side))
        val luma = ByteArray(side * side) { i -> if (pixels[i] == BLACK) 0 else -1 }
        assertEquals(code, QrCodes.decodeLuma(luma, side, side, side))
    }

    @Test
    fun `a light-on-dark code is read too`() {
        val matrix = assertNotNullAndGet(QrCodes.encode("PCQ1:00000000:1/1:ABC"))
        val side = matrix.size * 3
        val pixels = IntArray(side * side) { i -> if (matrix[(i % side) / 3, (i / side) / 3]) WHITE else BLACK }
        assertEquals("PCQ1:00000000:1/1:ABC", QrCodes.decodeArgb(pixels, side, side))
    }

    @Test
    fun `a blank picture has no code`() {
        assertNull(QrCodes.decodeArgb(IntArray(100 * 100) { WHITE }, 100, 100))
    }

    private fun <T> assertNotNullAndGet(value: T?): T {
        assertNotNull(value)
        return value!!
    }

    private companion object {
        const val BLACK = 0xFF000000.toInt()
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}
