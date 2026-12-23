package com.presetcam.processing

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbMatrix
import com.presetcam.domain.videoedit.ClipJoin
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Fades one clip's picture from and to a flat colour (black or white) at its start and end, for
 * the dip transitions in [ClipJoin]. The clock starts at the clip's first frame, so it doesn't
 * matter whether the frames arrive with the clip's own times or the joined video's.
 */
@OptIn(UnstableApi::class)
internal class DipToColor(
    private val durationUs: Long,
    private val fadeInUs: Long,
    private val fadeOutUs: Long,
    private val color: Float,
) : RgbMatrix {

    @Volatile private var firstUs = C.TIME_UNSET
    private val matrix = FloatArray(16)

    override fun getMatrix(presentationTimeUs: Long, useHdr: Boolean): FloatArray {
        if (firstUs == C.TIME_UNSET || presentationTimeUs < firstUs) firstUs = presentationTimeUs
        val v = ClipJoin.visibility(presentationTimeUs - firstUs, durationUs, fadeInUs, fadeOutUs)
        // Column-major 4x4: scale the colour by v and add (1 - v) of the dip colour.
        matrix.fill(0f)
        matrix[0] = v
        matrix[5] = v
        matrix[10] = v
        matrix[15] = 1f
        val offset = (1f - v) * color
        matrix[12] = offset
        matrix[13] = offset
        matrix[14] = offset
        return matrix.copyOf()
    }

    override fun isNoOp(inputWidth: Int, inputHeight: Int): Boolean = fadeInUs <= 0L && fadeOutUs <= 0L
}

/**
 * Dips one clip's sound to silence with its picture, so a dip transition has no click and the
 * joined video's start and end fade in and out. Works on 16-bit and float PCM; any other format
 * passes through unchanged.
 */
@OptIn(UnstableApi::class)
internal class EdgeFadeAudio(
    private val durationUs: Long,
    private val fadeInUs: Long,
    private val fadeOutUs: Long,
) : BaseAudioProcessor() {

    private var framesDone = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (fadeInUs <= 0L && fadeOutUs <= 0L) return AudioProcessor.AudioFormat.NOT_SET
        return when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT, C.ENCODING_PCM_FLOAT -> inputAudioFormat
            else -> AudioProcessor.AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val size = input.remaining()
        if (size == 0) return
        val format = inputAudioFormat
        val output = replaceOutputBuffer(size)
        val frameBytes = format.bytesPerFrame.coerceAtLeast(1)
        val channels = format.channelCount.coerceAtLeast(1)
        val rate = format.sampleRate.coerceAtLeast(1)
        val frames = size / frameBytes
        repeat(frames) {
            val timeUs = framesDone * 1_000_000L / rate
            val gain = ClipJoin.visibility(timeUs, durationUs, fadeInUs, fadeOutUs)
            repeat(channels) {
                if (format.encoding == C.ENCODING_PCM_FLOAT) {
                    output.putFloat(input.getFloat() * gain)
                } else {
                    output.putShort((input.getShort() * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                }
            }
            framesDone++
        }
        // Any odd bytes left over (there shouldn't be) pass through untouched.
        while (input.hasRemaining()) output.put(input.get())
        output.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        framesDone = 0L
    }

    override fun onReset() {
        framesDone = 0L
    }
}
