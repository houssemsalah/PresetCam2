package com.presetcam.domain.upscale

/**
 * Random access to a model file's bytes. On the phone this wraps a memory-mapped file, so a
 * 100 MB model is scanned without being copied into the Java heap; tests use a byte array.
 */
interface ModelBytes {
    /** File length in bytes. */
    val size: Int

    /** The unsigned byte at [position]. */
    fun u8(position: Int): Int

    companion object {
        fun of(bytes: ByteArray): ModelBytes = object : ModelBytes {
            override val size: Int get() = bytes.size

            override fun u8(position: Int): Int = bytes[position].toInt() and 0xFF
        }
    }
}

/** Element types of a model tensor, numbered as in the LiteRT flatbuffer schema. */
enum class TensorKind(val code: Int, val label: String) {
    FLOAT32(0, "float32"),
    FLOAT16(1, "float16"),
    INT32(2, "int32"),
    UINT8(3, "uint8"),
    INT64(4, "int64"),
    STRING(5, "string"),
    BOOL(6, "bool"),
    INT16(7, "int16"),
    COMPLEX64(8, "complex64"),
    INT8(9, "int8"),
    FLOAT64(10, "float64"),
    COMPLEX128(11, "complex128"),
    UINT64(12, "uint64"),
    RESOURCE(13, "resource"),
    VARIANT(14, "variant"),
    UINT32(15, "uint32"),
    UINT16(16, "uint16"),
    INT4(17, "int4"),
    BFLOAT16(18, "bfloat16"),
    INT2(19, "int2"),
    UINT4(20, "uint4"),
    FLOAT8_E4M3FN(21, "float8 e4m3"),
    FLOAT8_E5M2(22, "float8 e5m2"),
    UNKNOWN(-1, "unknown"),
    ;

    companion object {
        fun of(code: Int): TensorKind = entries.firstOrNull { it.code == code } ?: UNKNOWN
    }
}

/** A graph input or output: its name, element type and shape. */
data class TensorInfo(val name: String, val kind: TensorKind, val shape: List<Int>)

/**
 * One kind of operator as the model uses it.
 *
 * @property code the builtin operator number, or [CUSTOM_CODE] for a custom op.
 * @property customName the custom op's name, such as "FlexConv2D"; null for builtins.
 * @property version the operator version the converter wrote; the runtime must support it.
 * @property uses how many nodes in the model use this operator code.
 * @property inputKinds element types seen on this operator's inputs, across all its nodes.
 * @property maxInputRank the largest input rank seen on any of its nodes.
 */
data class OpUse(
    val code: Int,
    val customName: String?,
    val version: Int,
    val uses: Int,
    val inputKinds: Set<TensorKind>,
    val maxInputRank: Int,
) {
    val name: String get() = customName ?: LiteRtOps.nameOf(code)

    companion object {
        const val CUSTOM_CODE: Int = 32
    }
}

/**
 * What a .tflite file contains, read without loading it into an interpreter: the operators and
 * versions it needs, the main graph's inputs and outputs, and the tensor types it uses. This is
 * enough to tell, before a download is run, whether LiteRT can load it at all.
 */
data class ModelScan(
    val schemaVersion: Int,
    val ops: List<OpUse>,
    val inputs: List<TensorInfo>,
    val outputs: List<TensorInfo>,
    val subgraphs: Int,
    val nodes: Int,
    val tensorKinds: Set<TensorKind>,
) {
    /** True when weights are stored as float16 and widened at load time. */
    val fp16Weights: Boolean get() = TensorKind.FLOAT16 in tensorKinds && ops.any { it.code == LiteRtOps.DEQUANTIZE }
}

/** The file is not a LiteRT model, or is damaged. */
class MalformedModel(message: String) : RuntimeException(message)

/**
 * Reads the parts of a LiteRT (.tflite) flatbuffer that decide whether it can run. Pure Kotlin
 * with bounds checks on every read, so a truncated or hostile file fails with [MalformedModel]
 * instead of crashing or reading out of range. Constant weight buffers are never touched.
 */
object TfliteModelScanner {
    private const val IDENTIFIER = "TFL3"
    private const val MAX_ITEMS = 1_000_000

    fun scan(bytes: ByteArray): ModelScan = scan(ModelBytes.of(bytes))

    fun scan(bytes: ModelBytes): ModelScan {
        val r = Reader(bytes)
        if (bytes.size < 8) throw MalformedModel("File is too small to be a model")
        val id = (4 until 8).map { bytes.u8(it).toChar() }.joinToString("")
        if (id != IDENTIFIER) throw MalformedModel("Not a LiteRT model (identifier \"$id\")")
        val model = r.uoffsetTarget(0)
        val schema = r.scalarU32(model, 0, 0)

        val codes = r.vectorOfTables(model, 1).map { oc ->
            val deprecated = r.scalarI8(oc, 0, 0)
            val custom = r.string(oc, 1)
            val version = r.scalarI32(oc, 2, 1)
            val builtin = r.scalarI32(oc, 3, 0)
            // As LiteRT does: the larger of the old byte field and the new int field.
            Triple(maxOf(deprecated, builtin), custom, version)
        }

        val counts = IntArray(codes.size)
        val kinds = Array(codes.size) { mutableSetOf<TensorKind>() }
        val ranks = IntArray(codes.size)
        val allKinds = mutableSetOf<TensorKind>()
        var nodes = 0
        var inputs = emptyList<TensorInfo>()
        var outputs = emptyList<TensorInfo>()
        val subgraphs = r.vectorOfTables(model, 2)
        subgraphs.forEachIndexed { index, sg ->
            val tensors = r.vectorOfTables(sg, 0)
            val tensorKind = IntArray(tensors.size)
            val tensorRank = IntArray(tensors.size)
            tensors.forEachIndexed { t, table ->
                val kind = TensorKind.of(r.scalarI8(table, 1, 0))
                tensorKind[t] = kind.code
                tensorRank[t] = r.intVector(table, 0).size
                allKinds += kind
            }
            fun info(i: Int): TensorInfo {
                if (i !in tensors.indices) throw MalformedModel("Graph names tensor $i of ${tensors.size}")
                val table = tensors[i]
                return TensorInfo(r.string(table, 3) ?: "tensor$i", TensorKind.of(tensorKind[i]), r.intVector(table, 0))
            }
            if (index == 0) {
                inputs = r.intVector(sg, 1).map(::info)
                outputs = r.intVector(sg, 2).map(::info)
            }
            r.vectorOfTables(sg, 3).forEach { op ->
                val opcode = r.scalarU32(op, 0, 0)
                if (opcode !in codes.indices) throw MalformedModel("Node uses operator code $opcode of ${codes.size}")
                counts[opcode]++
                nodes++
                r.intVector(op, 1).forEach { t ->
                    if (t >= 0) {
                        if (t >= tensors.size) throw MalformedModel("Node reads tensor $t of ${tensors.size}")
                        kinds[opcode] += TensorKind.of(tensorKind[t])
                        ranks[opcode] = maxOf(ranks[opcode], tensorRank[t])
                    }
                }
            }
        }
        val ops = codes.mapIndexed { i, (code, custom, version) ->
            OpUse(code, if (code == OpUse.CUSTOM_CODE) custom ?: "unnamed" else null, version, counts[i], kinds[i], ranks[i])
        }.filter { it.uses > 0 }
        return ModelScan(schema, ops, inputs, outputs, subgraphs.size, nodes, allKinds)
    }

    /** Little-endian flatbuffer reads with bounds checks. Positions are absolute. */
    private class Reader(private val b: ModelBytes) {
        private fun need(pos: Int, len: Int) {
            if (pos < 0 || len < 0 || pos.toLong() + len > b.size) throw MalformedModel("Read past the end of the file at $pos")
        }

        fun u16(pos: Int): Int {
            need(pos, 2)
            return b.u8(pos) or (b.u8(pos + 1) shl 8)
        }

        fun i32(pos: Int): Int {
            need(pos, 4)
            return b.u8(pos) or (b.u8(pos + 1) shl 8) or (b.u8(pos + 2) shl 16) or (b.u8(pos + 3) shl 24)
        }

        fun uoffsetTarget(pos: Int): Int {
            val off = i32(pos).toLong() and 0xFFFFFFFFL
            val target = pos + off
            if (target >= b.size) throw MalformedModel("Offset at $pos points outside the file")
            return target.toInt()
        }

        /** Absolute position of field [index] of the table at [table], or -1 when absent. */
        fun field(table: Int, index: Int): Int {
            val vtable = table - i32(table)
            val vsize = u16(vtable)
            val slot = 4 + 2 * index
            if (slot + 2 > vsize) return -1
            val off = u16(vtable + slot)
            return if (off == 0) -1 else table + off
        }

        fun scalarI8(table: Int, index: Int, default: Int): Int {
            val p = field(table, index)
            if (p < 0) return default
            need(p, 1)
            return b.u8(p).toByte().toInt()
        }

        fun scalarI32(table: Int, index: Int, default: Int): Int = field(table, index).let { if (it < 0) default else i32(it) }

        fun scalarU32(table: Int, index: Int, default: Int): Int {
            val v = scalarI32(table, index, default)
            if (v < 0) throw MalformedModel("Value $v out of range")
            return v
        }

        private fun vector(table: Int, index: Int): Pair<Int, Int>? {
            val p = field(table, index)
            if (p < 0) return null
            val v = uoffsetTarget(p)
            val n = i32(v)
            if (n < 0 || n > MAX_ITEMS) throw MalformedModel("Vector of $n items")
            return v + 4 to n
        }

        fun vectorOfTables(table: Int, index: Int): List<Int> {
            val (start, n) = vector(table, index) ?: return emptyList()
            need(start, n * 4)
            return List(n) { uoffsetTarget(start + it * 4) }
        }

        fun intVector(table: Int, index: Int): List<Int> {
            val (start, n) = vector(table, index) ?: return emptyList()
            need(start, n * 4)
            return List(n) { i32(start + it * 4) }
        }

        fun string(table: Int, index: Int): String? {
            val p = field(table, index)
            if (p < 0) return null
            val s = uoffsetTarget(p)
            val n = i32(s)
            if (n < 0 || n > 4096) throw MalformedModel("String of $n bytes")
            need(s + 4, n)
            return ByteArray(n) { b.u8(s + 4 + it).toByte() }.toString(Charsets.UTF_8)
        }
    }
}
