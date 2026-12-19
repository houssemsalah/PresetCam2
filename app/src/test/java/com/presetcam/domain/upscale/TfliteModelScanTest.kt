package com.presetcam.domain.upscale

import com.presetcam.domain.upscale.TinyTflite.Code
import com.presetcam.domain.upscale.TinyTflite.Node
import com.presetcam.domain.upscale.TinyTflite.Tensor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import kotlin.random.Random

class TfliteModelScanTest {
    private val image = listOf(1, 256, 256, 3)

    private fun convModel(): ByteArray = TinyTflite.model(
        codes = listOf(Code(3, version = 3), Code(0, version = 2), Code(150, version = 1)),
        tensors = listOf(
            Tensor(image, name = "input"),
            Tensor(listOf(16, 3, 3, 3), TensorKind.FLOAT16, "weights"),
            Tensor(image, name = "conv"),
            Tensor(image, name = "output"),
        ),
        nodes = listOf(Node(0, listOf(0, 1, -1)), Node(1, listOf(2, 0)), Node(1, listOf(2, 2))),
        inputs = listOf(0),
        outputs = listOf(3),
    )

    @Test
    fun readsOperatorsVersionsAndUses() {
        val scan = TfliteModelScanner.scan(convModel())
        assertEquals(3, scan.schemaVersion)
        assertEquals(1, scan.subgraphs)
        assertEquals(3, scan.nodes)
        val conv = scan.ops.single { it.name == "CONV_2D" }
        assertEquals(3, conv.version)
        assertEquals(1, conv.uses)
        assertEquals(setOf(TensorKind.FLOAT32, TensorKind.FLOAT16), conv.inputKinds)
        assertEquals(4, conv.maxInputRank)
        assertEquals(2, scan.ops.single { it.name == "ADD" }.uses)
    }

    @Test
    fun leavesOutOperatorCodesNoNodeUses() {
        val scan = TfliteModelScanner.scan(convModel())
        assertTrue(scan.ops.none { it.name == "GELU" })
    }

    @Test
    fun readsGraphInputsAndOutputs() {
        val scan = TfliteModelScanner.scan(convModel())
        assertEquals(listOf(TensorInfo("input", TensorKind.FLOAT32, image)), scan.inputs)
        assertEquals("output", scan.outputs.single().name)
        assertEquals(setOf(TensorKind.FLOAT32, TensorKind.FLOAT16), scan.tensorKinds)
        assertFalse(scan.fp16Weights)
    }

    @Test
    fun spotsFloat16WeightsWidenedAtLoad() {
        val bytes = TinyTflite.model(
            codes = listOf(Code(LiteRtOps.DEQUANTIZE), Code(3)),
            tensors = listOf(Tensor(image), Tensor(listOf(8, 3, 3, 3), TensorKind.FLOAT16), Tensor(listOf(8, 3, 3, 3)), Tensor(image)),
            nodes = listOf(Node(0, listOf(1)), Node(1, listOf(0, 2))),
        )
        assertTrue(TfliteModelScanner.scan(bytes).fp16Weights)
    }

    @Test
    fun usesTheLargerOfTheOldAndNewOperatorCodeFields() {
        // Ops past 127 store 127 in the old byte field and the real code in the new one.
        val bytes = TinyTflite.model(listOf(Code(152)), listOf(Tensor(image), Tensor(image)), listOf(Node(0, listOf(0))))
        val op = TfliteModelScanner.scan(bytes).ops.single()
        assertEquals(152, op.code)
        assertEquals("RELU_0_TO_1", op.name)
    }

    @Test
    fun namesCustomOps() {
        val bytes = TinyTflite.model(listOf(Code(OpUse.CUSTOM_CODE, custom = "FlexErf")), listOf(Tensor(image), Tensor(image)), listOf(Node(0, listOf(0))))
        val op = TfliteModelScanner.scan(bytes).ops.single()
        assertEquals("FlexErf", op.customName)
        assertEquals("FlexErf", op.name)
        assertNull(TfliteModelScanner.scan(convModel()).ops.first().customName)
    }

    @Test
    fun recordsTrueFalseInputsAndHighRanks() {
        val bytes = TinyTflite.model(
            codes = listOf(Code(LiteRtOps.PAD, version = 5)),
            tensors = listOf(Tensor(listOf(1, 8, 8, 8, 8, 1), TensorKind.BOOL), Tensor(listOf(6, 2), TensorKind.INT32), Tensor(listOf(1, 9, 9, 8, 8, 1), TensorKind.BOOL)),
            nodes = listOf(Node(0, listOf(0, 1))),
            inputs = listOf(0),
            outputs = listOf(2),
        )
        val pad = TfliteModelScanner.scan(bytes).ops.single()
        assertEquals(5, pad.version)
        assertEquals(setOf(TensorKind.BOOL, TensorKind.INT32), pad.inputKinds)
        assertEquals(6, pad.maxInputRank)
    }

    @Test
    fun refusesFilesThatAreNotModels() {
        expectMalformed(ByteArray(0))
        expectMalformed(ByteArray(7))
        expectMalformed("PK\u0003\u0004 this is a zip".toByteArray())
        val other = TinyTflite.model(listOf(Code(3)), listOf(Tensor(image), Tensor(image)), listOf(Node(0, listOf(0))), identifier = "ABCD")
        expectMalformed(other)
    }

    @Test
    fun refusesNodesThatPointOutsideTheGraph() {
        expectMalformed(TinyTflite.model(listOf(Code(3)), listOf(Tensor(image), Tensor(image)), listOf(Node(4, listOf(0)))))
        expectMalformed(TinyTflite.model(listOf(Code(3)), listOf(Tensor(image), Tensor(image)), listOf(Node(0, listOf(9)))))
        expectMalformed(TinyTflite.model(listOf(Code(3)), listOf(Tensor(image), Tensor(image)), listOf(Node(0, listOf(0))), inputs = listOf(7)))
    }

    @Test
    fun aTruncatedFileFailsCleanlyAtEveryLength() {
        val full = convModel()
        for (n in 0 until full.size) {
            try {
                TfliteModelScanner.scan(full.copyOf(n))
            } catch (_: MalformedModel) {
                // expected for most lengths
            }
        }
    }

    @Test
    fun corruptedBytesNeverCrashTheReader() {
        val full = convModel()
        val random = Random(20261219)
        repeat(3000) {
            val bytes = full.copyOf()
            repeat(1 + random.nextInt(4)) { bytes[8 + random.nextInt(bytes.size - 8)] = random.nextInt(256).toByte() }
            try {
                TfliteModelScanner.scan(bytes)
            } catch (_: MalformedModel) {
                // a clean refusal is fine; any other exception fails the test
            }
        }
    }

    @Test
    fun readsThroughTheByteInterface() {
        val bytes = convModel()
        val viaInterface = TfliteModelScanner.scan(object : ModelBytes {
            override val size = bytes.size

            override fun u8(position: Int) = bytes[position].toInt() and 0xFF
        })
        assertEquals(TfliteModelScanner.scan(bytes), viaInterface)
    }

    private fun expectMalformed(bytes: ByteArray) {
        try {
            TfliteModelScanner.scan(bytes)
            fail("Expected MalformedModel")
        } catch (_: MalformedModel) {
        }
    }
}
