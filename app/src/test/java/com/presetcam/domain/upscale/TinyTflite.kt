package com.presetcam.domain.upscale

import java.io.ByteArrayOutputStream

/** A flatbuffer value for building small LiteRT models in tests. */
sealed interface Fb {
    data class I8(val value: Int) : Fb

    data class I32(val value: Int) : Fb

    data class Str(val value: String) : Fb

    data class Ints(val values: List<Int>) : Fb

    data class Tables(val tables: List<Table>) : Fb

    /** A table: field index to value. Absent fields take the schema default. */
    data class Table(val fields: Map<Int, Fb>) : Fb {
        constructor(vararg fields: Pair<Int, Fb>) : this(fields.toMap())
    }
}

/**
 * Writes a model the same way flatc lays it out where it matters to a reader: a root offset, the
 * "TFL3" identifier, tables reached through vtables, and unsigned offsets that always point
 * forwards. Children are written after their parent and patched in.
 */
object TinyTflite {
    data class Tensor(val shape: List<Int>, val kind: TensorKind = TensorKind.FLOAT32, val name: String = "t")

    data class Node(val opcode: Int, val inputs: List<Int>)

    data class Code(val builtin: Int, val version: Int = 1, val custom: String? = null)

    fun model(codes: List<Code>, tensors: List<Tensor>, nodes: List<Node>, inputs: List<Int> = listOf(0), outputs: List<Int> = listOf(tensors.lastIndex), identifier: String = "TFL3"): ByteArray {
        val opCodes = codes.map { c ->
            val fields = mutableMapOf<Int, Fb>(0 to Fb.I8(minOf(c.builtin, 127)), 2 to Fb.I32(c.version), 3 to Fb.I32(c.builtin))
            c.custom?.let { fields[1] = Fb.Str(it) }
            Fb.Table(fields)
        }
        val tensorTables = tensors.map { t -> Fb.Table(0 to Fb.Ints(t.shape), 1 to Fb.I8(t.kind.code), 3 to Fb.Str(t.name)) }
        val ops = nodes.map { n -> Fb.Table(0 to Fb.I32(n.opcode), 1 to Fb.Ints(n.inputs)) }
        val subgraph = Fb.Table(0 to Fb.Tables(tensorTables), 1 to Fb.Ints(inputs), 2 to Fb.Ints(outputs), 3 to Fb.Tables(ops))
        val root = Fb.Table(0 to Fb.I32(3), 1 to Fb.Tables(opCodes), 2 to Fb.Tables(listOf(subgraph)))
        return write(root, identifier)
    }

    fun write(root: Fb.Table, identifier: String = "TFL3"): ByteArray {
        val w = Writer()
        w.i32(0)
        identifier.padEnd(4).take(4).forEach { w.u8(it.code) }
        val at = w.table(root)
        w.patch(0, at)
        return w.bytes()
    }

    private class Writer {
        private val out = ArrayList<Byte>()

        fun bytes(): ByteArray = out.toByteArray()

        val pos: Int get() = out.size

        fun u8(v: Int) {
            out += v.toByte()
        }

        fun u16(v: Int) {
            u8(v and 0xFF)
            u8((v shr 8) and 0xFF)
        }

        fun i32(v: Int) {
            for (k in 0 until 4) u8((v shr (8 * k)) and 0xFF)
        }

        fun set32(at: Int, v: Int) {
            for (k in 0 until 4) out[at + k] = ((v shr (8 * k)) and 0xFF).toByte()
        }

        /** Points the offset slot at [slot] to [target]. */
        fun patch(slot: Int, target: Int) = set32(slot, target - slot)

        fun table(t: Fb.Table): Int {
            val maxIndex = t.fields.keys.maxOrNull() ?: -1
            val vtable = pos
            u16(4 + 2 * (maxIndex + 1))
            u16(4 + 4 * (maxIndex + 1))
            for (i in 0..maxIndex) u16(if (i in t.fields) 4 + 4 * i else 0)
            val table = pos
            i32(table - vtable)
            val slots = mutableMapOf<Int, Fb>()
            for (i in 0..maxIndex) {
                val slot = pos
                when (val v = t.fields[i]) {
                    is Fb.I8 -> i32(v.value and 0xFF)
                    is Fb.I32 -> i32(v.value)
                    null -> i32(0)
                    else -> {
                        i32(0)
                        slots[slot] = v
                    }
                }
            }
            slots.forEach { (slot, v) -> patch(slot, child(v)) }
            return table
        }

        private fun child(v: Fb): Int = when (v) {
            is Fb.Table -> table(v)
            is Fb.Str -> {
                val at = pos
                val b = v.value.toByteArray(Charsets.UTF_8)
                i32(b.size)
                b.forEach { u8(it.toInt()) }
                u8(0)
                at
            }
            is Fb.Ints -> {
                val at = pos
                i32(v.values.size)
                v.values.forEach { i32(it) }
                at
            }
            is Fb.Tables -> {
                val at = pos
                i32(v.tables.size)
                val slots = v.tables.map { pos.also { i32(0) } }
                v.tables.forEachIndexed { i, t -> patch(slots[i], table(t)) }
                at
            }
            else -> error("Scalar $v cannot be a child")
        }
    }
}
