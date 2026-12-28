package com.presetcam.proof

import java.io.File
import java.io.FileInputStream
import kotlinx.coroutines.delay

/** Proof only (never merged): patterns detekt must reject. */
object DetektProof {
    /** Swallows CancellationException, so a cancelled coroutine keeps running. */
    suspend fun waitQuietly(ms: Long) {
        try {
            delay(ms)
        } catch (e: Exception) {
            println("ignored")
        }
    }

    /** Opens a stream and never closes it. */
    fun firstByte(file: File): Int = FileInputStream(file).read()
}
