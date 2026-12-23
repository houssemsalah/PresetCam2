package com.presetcam.uitest

import android.graphics.Bitmap
import android.os.Bundle
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.presetcam.ai.DeviceProfiler
import com.presetcam.ai.LiteRtInpaintModel
import com.presetcam.ai.LiteRtTileModel
import com.presetcam.ai.ModelStore
import com.presetcam.ai.SegmentationRunner
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.DeviceGate
import com.presetcam.domain.ai.GateDecision
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.ai.Inpaint
import com.presetcam.domain.edit.EditStep
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.Frame
import com.presetcam.domain.mask.SegmentKind
import com.presetcam.domain.retouch.RgbImage
import com.presetcam.domain.upscale.BlendTilePlan
import com.presetcam.processing.PhotoEditor
import java.io.File
import kotlin.math.min
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * What each AI tool costs and whether it runs, model by model (area 7 and 8, R-065): download,
 * opening the model the first time and again (the second open uses the compiled-program cache),
 * the time of one tile, how many tiles a 12 MP photo (4000 x 3000) needs, so the time a whole photo
 * takes on this machine, the gate's answer for that photo, and one run through the editor on a
 * crop. The emulator has no GPU or NPU, so times are CPU times: they show which tool is heavy and
 * whether each one fails, not the phone's seconds. Results go out as "ai-<model>" statuses.
 */
@RunWith(AndroidJUnit4::class)
class AiToolCostTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = Gallery.target
    private val diagnostics = DiagnosticsLog(context)
    private val gpuCache = File(context.noBackupFilesDir, "gpu-cache")

    private fun send(key: String, text: String) = instrumentation.sendStatus(0, Bundle().apply { putString(key, text) })

    private inline fun <T> timed(block: () -> T): Pair<T, Long> {
        val started = SystemClock.elapsedRealtime()
        val value = block()
        return value to SystemClock.elapsedRealtime() - started
    }

    private suspend fun installAll(store: ModelStore, failures: MutableList<String>): List<AcceptedModel> {
        val ready = store.manifest(refresh = true) as? ModelStore.ManifestResult.Ready
        if (ready == null) {
            failures += "model list not ready"
            return emptyList()
        }
        return ready.check.accepted.filter { model ->
            val (ok, ms) = timed { withTimeoutOrNull(DOWNLOAD_TIMEOUT_MS) { runCatching { if (!store.isInstalled(model)) store.download(model) { _, _ -> } } } }
            when {
                ok == null -> failures += "${model.spec.id}: download over ${DOWNLOAD_TIMEOUT_MS / 1000} s"
                ok.isFailure -> failures += "${model.spec.id}: download failed: ${ok.exceptionOrNull()?.message}"
                else -> send("ai-download-${model.spec.id}", "${model.spec.sizeBytes / 1_000_000} MB in ${ms / 1000} s")
            }
            ok?.isSuccess == true
        }
    }

    @Test
    fun everyAiToolRunsAndItsCostIsKnown() = runBlocking<Unit> {
        val failures = mutableListOf<String>()
        val store = ModelStore(context, diagnostics)
        val models = installAll(store, failures)
        val profile = DeviceProfiler(context).profile()
        val cacheKey = { m: AcceptedModel -> com.presetcam.ai.LiteRtSession.cacheKeyOf(m.spec.id, m.spec.version, m.spec.sha256) }

        models.filter { it.spec.task != ModelTask.INPAINT }.forEach { model ->
            val tile = model.spec.tile
            val (first, openMs) = timed { runCatching { LiteRtTileModel(store.file(model), tile, model.scale, Backend.GPU, model.spec.range, gpuCache, cacheKey(model)) } }
            val runner = first.getOrElse {
                failures += "${model.spec.id}: open failed: ${it.message}"
                return@forEach
            }
            val input = RgbImage.blank(tile, tile).also { img -> img.r.values.fill(0.5f); img.g.values.fill(0.4f); img.b.values.fill(0.3f) }
            val times = (0 until TILE_RUNS).map { timed { runner.run(input) }.second }
            val backend = runner.backend
            runner.close()
            val (again, reopenMs) = timed { runCatching { LiteRtTileModel(store.file(model), tile, model.scale, Backend.GPU, model.spec.range, gpuCache, cacheKey(model)) } }
            again.getOrNull()?.close()
            val perTile = times.drop(1).sorted().let { it[it.size / 2] }
            val tiles = BlendTilePlan(PHOTO_W, PHOTO_H, tile, model.spec.pad, BlendTilePlan.defaultOverlap(tile, model.spec.pad)).tiles
            val gate = when (val d = DeviceGate.decide(model, profile, PHOTO_W, PHOTO_H)) {
                is GateDecision.Allowed -> "allowed (app estimate ${d.estimatedSeconds ?: "none"} s)"
                is GateDecision.Blocked -> "blocked: ${d.reason}"
            }
            send(
                "ai-${model.spec.id}",
                "${model.spec.task.label}: open ${openMs} ms then ${reopenMs} ms, ${backend.label}, tile ${tile}px ${perTile} ms (first ${times.first()} ms), " +
                    "12 MP photo = $tiles tiles = ${tiles * perTile / 1000} s on this CPU; gate $gate",
            )
        }

        val editor = PhotoEditor(context, store, DeviceProfiler(context), diagnostics)
        val sample = Gallery.samples().maxByOrNull { it.bitmap.width * it.bitmap.height } ?: error("No sample")
        val side = min(CROP, min(sample.bitmap.width, sample.bitmap.height))
        val crop = Bitmap.createBitmap(sample.bitmap, 0, 0, side, side)
        val installed = models.associateBy { it.spec.task }
        listOf(EditTool.AI_DENOISE, EditTool.AI_UPSCALE_2X, EditTool.AI_UPSCALE_4X).forEach { tool ->
            if (tool.modelTask !in installed) {
                failures += "${tool.label}: no model installed"
                return@forEach
            }
            val (result, ms) = timed { withTimeoutOrNull(RUN_TIMEOUT_MS) { runCatching { editor.render(crop, Frame.IDENTITY, emptyList(), listOf(EditStep.of(tool)), installed, checkIdentity = true) } } }
            val r = result?.getOrNull()
            val report = r?.reports?.singleOrNull()
            val line = when {
                result == null -> "over ${RUN_TIMEOUT_MS / 1000} s"
                result.isFailure -> "threw ${result.exceptionOrNull()}"
                report == null -> "no report"
                else -> "applied ${report.applied}${report.note?.let { " ($it)" } ?: ""}, ${report.tiles} tiles in $ms ms, ${r.bitmap.width}x${r.bitmap.height}"
            }
            // A refusal is a failure unless it is the memory rule this device is under, word for word:
            // the emulator has under 8 GB, so 4x is refused there and allowed on a 12 GB phone.
            val model = installed.getValue(checkNotNull(tool.modelTask))
            val ruled = DeviceGate.decide(model, profile, side, side) as? GateDecision.Blocked
            val expected = report != null && !report.applied && ruled != null && report.note == ruled.reason && "memory" in ruled.reason
            if (report?.applied != true && !expected) failures += "${tool.label} on a ${side}px crop: $line"
            send("ai-editor-${tool.name}", "${tool.label} on a ${side}px crop: $line")
        }
        editor.close()

        installed[ModelTask.INPAINT]?.let { model ->
            val (made, openMs) = timed { runCatching { LiteRtInpaintModel(store.file(model), Backend.GPU, gpuCache, cacheKey(model)) } }
            val eraser = made.getOrElse {
                failures += "eraser: open failed: ${it.message}"
                null
            }
            if (eraser != null) {
                val input = FloatArray(4 * Inpaint.SIZE * Inpaint.SIZE)
                val times = (0 until TILE_RUNS).map { timed { eraser.fill(input) }.second }
                send("ai-${model.spec.id}", "AI eraser: open $openMs ms, ${eraser.backend.label}, one 512px fill ${times.drop(1).sorted()[TILE_RUNS / 2 - 1]} ms (first ${times.first()} ms)")
                eraser.close()
            }
        } ?: run { failures += "eraser: no model installed" }

        val masks = SegmentationRunner(context, diagnostics)
        val kinds = listOf(SegmentKind.PEOPLE, SegmentKind.SKY, SegmentKind.SUBJECT)
        val (why, prepMs) = timed { masks.prepare(kinds) }
        if (why != null) {
            failures += "masks: $why"
        } else {
            val (planes, firstMs) = timed { masks.planes(sample.bitmap, kinds) }
            send("ai-masks", "AI masks: ready in $prepMs ms, people, sky and subject on a ${sample.bitmap.width}x${sample.bitmap.height} photo in $firstMs ms, found ${planes.keys.joinToString()}")
            if (planes.isEmpty()) failures += "masks: no mask came back"
        }

        send("ai-failures", if (failures.isEmpty()) "none" else failures.joinToString("; "))
        assertTrue("AI tools failing: $failures", failures.isEmpty())
    }

    private companion object {
        const val PHOTO_W = 4000
        const val PHOTO_H = 3000
        const val TILE_RUNS = 4
        const val CROP = 384
        const val DOWNLOAD_TIMEOUT_MS = 300_000L
        const val RUN_TIMEOUT_MS = 600_000L
    }
}
