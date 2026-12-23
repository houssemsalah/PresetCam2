package com.presetcam.processing

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.presetcam.diagnostics.DiagnosticsLog
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Runs one Media3 Transformer export on the calling (main) looper and reports progress from 0 to
 * 1. Returns null when it finished, or a sentence saying why it didn't. Cancelling the coroutine
 * cancels the export.
 */
@OptIn(UnstableApi::class)
internal suspend fun runTransformer(
    context: Context,
    diagnostics: DiagnosticsLog,
    tag: String,
    progress: (Float) -> Unit,
    start: (Transformer) -> Unit,
): String? = coroutineScope {
    var transformer: Transformer? = null
    val ticker = launch {
        val holder = ProgressHolder()
        while (true) {
            delay(PROGRESS_TICK_MS)
            val t = transformer ?: continue
            if (t.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) progress(holder.progress / 100f)
        }
    }
    try {
        suspendCancellableCoroutine<String?> { cont ->
            val t = Transformer.Builder(context.applicationContext)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        if (cont.isActive) cont.resume(null)
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        diagnostics.warn(tag, "Video export failed: ${exportException.errorCodeName} ${exportException.message.orEmpty()}")
                        if (cont.isActive) cont.resume(exportFailureReason(exportException))
                    }
                })
                .build()
            transformer = t
            cont.invokeOnCancellation { runCatching { t.cancel() } }
            try {
                start(t)
            } catch (e: RuntimeException) {
                diagnostics.warn(tag, "Video export couldn't start: ${e.message.orEmpty()}")
                if (cont.isActive) cont.resume("The video couldn't be saved")
            }
        }
    } finally {
        ticker.cancel()
    }
}

@OptIn(UnstableApi::class)
internal fun exportFailureReason(e: ExportException): String = when (e.errorCode) {
    ExportException.ERROR_CODE_IO_FILE_NOT_FOUND, ExportException.ERROR_CODE_IO_NO_PERMISSION -> "The video can't be read any more"
    ExportException.ERROR_CODE_ENCODER_INIT_FAILED, ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED ->
        "This phone can't encode a video like this one"
    ExportException.ERROR_CODE_DECODER_INIT_FAILED, ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED ->
        "This phone can't decode this video"
    else -> "The video couldn't be saved"
}

private const val PROGRESS_TICK_MS = 250L
