package com.presetcam.processing

import android.graphics.Bitmap
import android.graphics.Canvas
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.develop.BlockGrid
import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopCpu
import com.presetcam.domain.develop.DevelopFrame
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.geometry.CropVignette
import com.presetcam.domain.geometry.GeometrySettings
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Runs develop settings on a bitmap: on the GPU when the start-up check passed, otherwise with
 * the Kotlin reference. Both give the same pixels, so a photo saved on the CPU looks like the
 * preview drawn on the GPU.
 *
 * Every image goes through in tiles with [DevelopUniforms.pad] pixels of context, so a 200 MP
 * save never needs one huge texture and the tiles join without seams.
 */
class DevelopEngine(private val diagnostics: DiagnosticsLog?) {
    private val startLock = Mutex()
    private var started = false
    private var gpu: DevelopGpu? = null

    /** "GPU (renderer)" or "CPU (reason)", for diagnostics and the editor's info line. */
    var mode: String = "not started"
        private set

    /** Starts the GPU engine once; safe to call from anywhere. */
    suspend fun start() {
        startLock.withLock {
            if (started) return
            started = true
            when (val setup = runCatching { DevelopGpu.create() }.getOrElse { DevelopGpu.Setup.Failed(it.message ?: "GPU start failed") }) {
                is DevelopGpu.Setup.Ready -> {
                    gpu = setup.gpu
                    mode = "GPU (${setup.renderer})"
                }
                is DevelopGpu.Setup.Failed -> {
                    mode = "CPU (${setup.reason})"
                    diagnostics?.warn(TAG, "GPU develop engine off, using the CPU: ${setup.reason}")
                }
            }
        }
    }

    /** Finds the local tone and haze guides of the photo shown by [bitmap]. */
    suspend fun analyse(bitmap: Bitmap): DevelopAnalysis = withContext(Dispatchers.Default) {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        DevelopAnalysis.of(pixels, w, h)
    }

    /**
     * Develops all of [base], which shows the whole photo of [photoWidth]×[photoHeight] pixels.
     */
    suspend fun develop(
        base: Bitmap,
        settings: DevelopSettings,
        analysis: DevelopAnalysis,
        photoWidth: Int,
        photoHeight: Int,
        clipping: Boolean = false,
        tile: Int = PREVIEW_TILE,
        target: Bitmap? = null,
        geometry: GeometrySettings = GeometrySettings.NONE,
    ): Bitmap {
        val frame = frameFor(base.width / photoWidth.toFloat(), photoWidth.toFloat(), photoHeight.toFloat(), geometry)
        return developRegion(base, 0, 0, frame, settings, analysis, clipping, tile, target)
    }

    /** The develop frame for a [width]×[height] photo, with its vignette framing the crop of [geometry] (R-030). */
    fun frameFor(scale: Float, width: Float, height: Float, geometry: GeometrySettings): DevelopFrame =
        DevelopFrame(scale, width, height, CropVignette.window(width, height, geometry))

    /**
     * Develops [region], a piece of the photo drawn at [frame]'s scale whose pixel (0, 0) is
     * pixel ([originX], [originY]) of the whole photo at that scale. Used for the full-detail
     * patch when zoomed in, so what you see at 100 % is what is saved.
     */
    suspend fun developRegion(
        region: Bitmap,
        originX: Int,
        originY: Int,
        frame: DevelopFrame,
        settings: DevelopSettings,
        analysis: DevelopAnalysis,
        clipping: Boolean = false,
        tile: Int = PREVIEW_TILE,
        target: Bitmap? = null,
    ): Bitmap {
        val plain = DevelopUniforms(settings, frame, clipping)
        val framed = withBlocks(region, originX, originY, frame, plain.dehaze > 0f)
        val u = if (framed === frame) plain else DevelopUniforms(settings, framed, clipping)
        val w = region.width
        val h = region.height
        val out = target?.takeIf { it.width == w && it.height == h && it.isMutable && it.config == Bitmap.Config.ARGB_8888 }
            ?: Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (w <= tile && h <= tile) {
            developTile(region, originX, originY, u, analysis, 0, 0, w, h, out)
            return out
        }
        val canvas = Canvas(out)
        val pad = u.pad
        var top = 0
        while (top < h) {
            val coreH = min(tile, h - top)
            var left = 0
            while (left < w) {
                val coreW = min(tile, w - left)
                val l = max(0, left - pad)
                val t = max(0, top - pad)
                val r = min(w, left + coreW + pad)
                val b = min(h, top + coreH + pad)
                val piece = if (l == 0 && t == 0 && r == w && b == h) region else Bitmap.createBitmap(region, l, t, r - l, b - t)
                val tileOut = Bitmap.createBitmap(coreW, coreH, Bitmap.Config.ARGB_8888)
                developTile(piece, originX + l, originY + t, u, analysis, left - l, top - t, coreW, coreH, tileOut)
                canvas.drawBitmap(tileOut, left.toFloat(), top.toFloat(), null)
                tileOut.recycle()
                if (piece !== region) piece.recycle()
                left += coreW
            }
            top += coreH
        }
        return out
    }

    /** The last grid found, for the bitmap it was found on (held weakly: a full-size photo is large). */
    private class FoundBlocks(val bitmap: java.lang.ref.WeakReference<Bitmap>, val generation: Int, val originX: Int, val originY: Int, val grid: BlockGrid?) {
        fun matches(b: Bitmap, x: Int, y: Int): Boolean = bitmap.get() === b && b.generationId == generation && x == originX && y == originY
    }

    @Volatile private var blockCache: FoundBlocks? = null

    /**
     * [frame] with the JPEG block grid of [region] when Dehaze runs on the photo's own pixels, so
     * [com.presetcam.domain.develop.Deblock] can smooth it first. Found once per bitmap (about
     * 2 million pixel reads on a 12 MP photo, every 64th band of rows) and kept for the next call.
     */
    private suspend fun withBlocks(region: Bitmap, originX: Int, originY: Int, frame: DevelopFrame, dehaze: Boolean): DevelopFrame {
        if (frame.blocks != null || !dehaze) return frame
        if (kotlin.math.abs(frame.scale - 1f) >= DevelopUniforms.DEBLOCK_SCALE_TOLERANCE) return frame
        val cached = blockCache
        val grid = if (cached != null && cached.matches(region, originX, originY)) {
            cached.grid
        } else {
            withContext(Dispatchers.Default) {
                val w = region.width
                BlockGrid.detect(w, region.height, originX, originY) { y, row -> region.getPixels(row, 0, w, 0, y, w, 1) }
            }.also { blockCache = FoundBlocks(java.lang.ref.WeakReference(region), region.generationId, originX, originY, it) }
        }
        return if (grid == null) frame else frame.copy(blocks = grid)
    }

    private suspend fun developTile(
        piece: Bitmap,
        originX: Int,
        originY: Int,
        u: DevelopUniforms,
        analysis: DevelopAnalysis,
        coreLeft: Int,
        coreTop: Int,
        coreW: Int,
        coreH: Int,
        out: Bitmap,
    ) {
        val engine = gpu
        if (engine != null) {
            val done = runCatching {
                engine.develop(piece, originX, originY, u, analysis, coreLeft, coreTop, coreW, coreH, out)
            }
            if (done.isSuccess) return
            val failure = done.exceptionOrNull()
            if (failure is kotlinx.coroutines.CancellationException) throw failure
            val reason = failure?.message ?: "GPU develop failed"
            diagnostics?.error(TAG, "GPU develop failed, switching to the CPU: $reason")
            gpu = null
            mode = "CPU ($reason)"
            runCatching { engine.close() }
        }
        withContext(Dispatchers.Default) {
            val w = piece.width
            val h = piece.height
            val pixels = IntArray(w * h)
            piece.getPixels(pixels, 0, w, 0, 0, w, h)
            val result = IntArray(coreW * coreH)
            DevelopCpu.develop(pixels, w, h, originX, originY, u, analysis, result, coreLeft, coreTop, coreW, coreH)
            out.setPixels(result, 0, coreW, 0, 0, coreW, coreH)
        }
    }

    /** Frees the GPU's per-image textures when the editor closes. */
    suspend fun trim() {
        runCatching { gpu?.trim() }
    }

    /** Ends the GPU thread; the engine is not used after this. */
    fun close() {
        gpu?.let { runCatching { it.close() } }
        gpu = null
    }

    private companion object {
        const val TAG = "Develop"
        const val PREVIEW_TILE = 2048
    }
}
