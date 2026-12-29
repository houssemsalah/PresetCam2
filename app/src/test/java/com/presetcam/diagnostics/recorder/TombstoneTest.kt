package com.presetcam.diagnostics.recorder

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class TombstoneTest {
    /** A small protobuf writer, enough to build a tombstone as debuggerd does. */
    private class Pb {
        val out = ByteArrayOutputStream()
        fun varint(v: Long) { var x = v; while (x and 0x7FL.inv() != 0L) { out.write(((x and 0x7F) or 0x80).toInt()); x = x ushr 7 }; out.write(x.toInt()) }
        fun int(field: Int, v: Long) = apply { varint((field shl 3).toLong()); varint(v) }
        fun bytes(field: Int, b: ByteArray) = apply { varint(((field shl 3) or 2).toLong()); varint(b.size.toLong()); out.write(b) }
        fun str(field: Int, s: String) = bytes(field, s.toByteArray())
        fun msg(field: Int, m: Pb) = bytes(field, m.out.toByteArray())
        fun fixed64(field: Int) = apply { varint(((field shl 3) or 1).toLong()); repeat(8) { out.write(0) } }
    }

    private fun frame(pc: Long, file: String, fn: String = "", id: String = "") =
        Pb().int(1, pc).int(2, pc + 0x7000_0000L).str(4, fn).int(5, 12).str(6, file).str(8, id)

    private fun tombstone(): ByteArray {
        val crashing = Pb().int(1, 4321).str(2, "LumoraMerge")
            .msg(4, frame(0xa1b2c3, "/data/app/~~x==/com.presetcam.debug-1/lib/arm64/libLiteRt.so", "TfLiteInvoke", "5f2e9d"))
            .msg(4, frame(0x1234, "/apex/com.android.art/lib64/libart.so"))
        val other = Pb().int(1, 4300).str(2, "main").msg(4, frame(0x99, "/system/lib64/libc.so", "__epoll_pwait"))
        return Pb()
            .int(1, 1) // arch
            .str(2, "samsung/pa3qxxx/pa3q:16/BP2A/S938BXXU:user/release-keys")
            .int(5, 4300).int(6, 4321)
            .str(9, "com.presetcam.debug")
            .msg(10, Pb().int(1, 11).str(2, "SIGSEGV").int(3, 1).str(4, "SEGV_MAPERR").int(8, 1).int(9, 0x10))
            .str(14, "")
            .msg(15, Pb().str(1, "null pointer dereference"))
            .msg(16, Pb().int(1, 4300).msg(2, other))
            .msg(16, Pb().int(1, 4321).msg(2, crashing))
            .fixed64(99) // a field from a newer Android, skipped
            .out.toByteArray()
    }

    @Test
    fun decodesSignalCauseAndTheCrashingThreadFirst() {
        val t = Tombstone.decode(tombstone())
        assertTrue(t, t.contains("SIGSEGV (11), SEGV_MAPERR, fault address 0x10"))
        assertTrue(t, t.contains("Cause: null pointer dereference"))
        assertTrue(t, t.indexOf("Thread 4321 \"LumoraMerge\"  <- crashed") < t.indexOf("Thread 4300 \"main\""))
        assertTrue(t, t.contains("libLiteRt.so (TfLiteInvoke+12) (BuildId: 5f2e9d)"))
        assertTrue(t, t.contains("pc 0000000000a1b2c3"))
        assertFalse("the install path is left out", t.contains("/data/app"))
    }

    @Test
    fun bytesThatAreNotATombstoneKeepTheirText() {
        val t = Tombstone.decode("*** *** *** backtrace:\n  #00 pc 0001 libfoo.so\u0000\u0001\u0002".toByteArray())
        assertTrue(t, t.contains("could not be decoded") && t.contains("libfoo.so"))
        assertTrue(Tombstone.decode(ByteArray(0)).contains("no tombstone"))
    }
}
