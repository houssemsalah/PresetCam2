package com.presetcam.domain.sharing

import com.presetcam.data.PresetCodec
import com.presetcam.domain.DefaultPresets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ShareCodeTest {

    @Test
    fun `base45 matches the RFC 9285 examples`() {
        assertEquals("BB8", Base45.encode("AB".encodeToByteArray()))
        assertEquals("%69 VD92EX0", Base45.encode("Hello!!".encodeToByteArray()))
        assertEquals("UJCLQE7W581", Base45.encode("base-45".encodeToByteArray()))
        assertEquals("ietf!", Base45.decode("QED8WEX0")?.decodeToString())
    }

    @Test
    fun `base45 round-trips any bytes and refuses bad text`() {
        val random = Random(7)
        repeat(200) {
            val bytes = random.nextBytes(random.nextInt(0, 300))
            assertArrayEquals(bytes, Base45.decode(Base45.encode(bytes)))
        }
        assertNull(Base45.decode("GGW"))
        assertNull(Base45.decode("ZZZZ"))
        assertNull(Base45.decode("abc"))
    }

    @Test
    fun `every built-in preset fits one code that reads back exactly`() {
        for (preset in DefaultPresets.ALL) {
            val json = PresetCodec.encode(listOf(preset))
            val codes = (ShareCode.encode(json) as ShareCode.EncodeResult.Codes).parts
            assertEquals("${preset.name} needs ${codes.size} codes", 1, codes.size)
            val state = ShareCode.Assembler().add(codes.single())
            assertEquals(ShareCode.Assembler.State.Complete(json), state)
        }
    }

    @Test
    fun `share codes use only QR alphanumeric characters`() {
        val json = PresetCodec.encode(DefaultPresets.ALL.take(3))
        val codes = (ShareCode.encode(json) as ShareCode.EncodeResult.Codes).parts
        val alphanumeric = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ \$%*+-./:"
        assertTrue(codes.all { code -> code.all { it in alphanumeric } })
    }

    @Test
    fun `parts join in any order and repeats are ignored`() {
        val json = PresetCodec.encode(DefaultPresets.ALL)
        val result = ShareCode.encode(json)
        if (result is ShareCode.EncodeResult.TooLarge) return
        val codes = (result as ShareCode.EncodeResult.Codes).parts
        assertTrue("all built-ins should need several codes", codes.size > 1)
        val assembler = ShareCode.Assembler()
        val order = codes.reversed() + codes.first()
        var last: ShareCode.Assembler.State = ShareCode.Assembler.State.Empty
        for (code in order) last = assembler.add(code)
        assertEquals(ShareCode.Assembler.State.Complete(json), last)
    }

    @Test
    fun `collecting reports progress and a part of another share starts over`() {
        val a = (ShareCode.encode(long("a")) as ShareCode.EncodeResult.Codes).parts
        val b = (ShareCode.encode(long("b")) as ShareCode.EncodeResult.Codes).parts
        assertTrue(a.size > 1 && b.size > 1)
        val assembler = ShareCode.Assembler()
        assertEquals(ShareCode.Assembler.State.Collecting(1, a.size), assembler.add(a[0]))
        assertEquals(ShareCode.Assembler.State.Collecting(1, b.size), assembler.add(b[1]))
        assertEquals(listOf(1) + (3..b.size).toList(), assembler.missing)
    }

    @Test
    fun `damaged codes and other QR codes are refused`() {
        val code = (ShareCode.encode(PresetCodec.encode(listOf(DefaultPresets.DAILY))) as ShareCode.EncodeResult.Codes).parts.single()
        val tampered = code.dropLast(3) + if (code.endsWith("000")) "111" else "000"
        assertTrue(ShareCode.Assembler().add(tampered) is ShareCode.Assembler.State.Failed)
        assertTrue(ShareCode.Assembler().add("https://example.com") is ShareCode.Assembler.State.Failed)
        assertNull(ShareCode.parse("PCQ1:1234ABCD:3/2:XYZ"))
        assertNull(ShareCode.parse("PCQ1:1234abcd:1/1:XYZ"))
        assertNull(ShareCode.parse("PCQ1:1234ABCD:1/99:XYZ"))
    }

    @Test
    fun `text past the code limit asks for a file`() {
        val random = Random(3)
        val noise = (1..20_000).joinToString("") { random.nextInt(0, 1_000_000).toString(36) }
        assertTrue(ShareCode.encode(noise) is ShareCode.EncodeResult.TooLarge)
    }

    @Test
    fun `a crafted code cannot unpack past the size limit`() {
        val bomb = java.io.ByteArrayOutputStream().also { out ->
            java.util.zip.DeflaterOutputStream(out, java.util.zip.Deflater(9, true)).use { it.write(ByteArray(2_000_000)) }
        }.toByteArray()
        assertNull(ShareCode.inflate(bomb))
    }

    private fun long(seed: String): String {
        val random = Random(seed.hashCode())
        return (1..300).joinToString(",") { "\"$seed${random.nextInt()}\"" }
    }
}
