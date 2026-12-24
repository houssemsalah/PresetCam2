package com.presetcam.ui.components

import android.graphics.Bitmap
import android.view.OrientationEventListener
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.scale
import com.presetcam.domain.video.AudioLevel
import com.presetcam.domain.video.ExposureScopes
import com.presetcam.domain.video.FrameLines
import com.presetcam.domain.video.ProVideoSettings
import com.presetcam.domain.video.WaveformMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** One computed set of monitor images, from one viewfinder sample. */
@Immutable
private class MonitorFrame(
    val falseColour: ImageBitmap?,
    val zebraHigh: ImageBitmap?,
    val zebraLow: ImageBitmap?,
    val waveform: ImageBitmap?,
    val histogram: RgbHistogram?,
)

/** 64-bin per-channel histogram with the share of clipped pixels per channel. */
@Immutable
class RgbHistogram(val red: IntArray, val green: IntArray, val blue: IntArray, val clipped: FloatArray, val crushed: FloatArray) {
    val peak: Int = maxOf(red.maxOrNull() ?: 1, green.maxOrNull() ?: 1, blue.maxOrNull() ?: 1).coerceAtLeast(1)

    companion object {
        const val BINS: Int = 64
        private const val CLIP_CODE = 254
        private const val CRUSH_CODE = 1

        fun of(pixels: IntArray): RgbHistogram {
            val r = IntArray(BINS)
            val g = IntArray(BINS)
            val b = IntArray(BINS)
            val clip = IntArray(3)
            val crush = IntArray(3)
            for (p in pixels) {
                val rv = (p shr 16) and 0xFF
                val gv = (p shr 8) and 0xFF
                val bv = p and 0xFF
                r[rv * BINS / 256]++
                g[gv * BINS / 256]++
                b[bv * BINS / 256]++
                if (rv >= CLIP_CODE) clip[0]++
                if (gv >= CLIP_CODE) clip[1]++
                if (bv >= CLIP_CODE) clip[2]++
                if (rv <= CRUSH_CODE) crush[0]++
                if (gv <= CRUSH_CODE) crush[1]++
                if (bv <= CRUSH_CODE) crush[2]++
            }
            val n = pixels.size.coerceAtLeast(1).toFloat()
            return RgbHistogram(r, g, b, FloatArray(3) { clip[it] / n }, FloatArray(3) { crush[it] / n })
        }
    }
}

/**
 * Device rotation relative to the portrait-locked screen, snapped to 0, 90 or 270 (90 = the
 * phone's left side up). Scopes read the scene the right way round when the phone is on its side.
 */
@Composable
fun rememberDeviceQuarterTurn(): Int {
    val context = LocalContext.current
    var turn by remember { mutableIntStateOf(0) }
    DisposableEffect(context) {
        val listener = object : OrientationEventListener(context) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                turn = when (orientation) {
                    in 60..120 -> 90
                    in 240..300 -> 270
                    in 0..30, in 330..359 -> 0
                    else -> turn // hysteresis between quarters
                }
            }
        }
        if (listener.canDetectOrientation()) listener.enable()
        onDispose { listener.disable() }
    }
    return turn
}

/**
 * Pro exposure monitoring over the viewfinder: false colour, zebras (one or two thresholds),
 * waveform or RGB parade, RGB histogram, frame lines and audio meters. Everything is computed
 * from [sample] (the viewfinder as shown, so it matches what the user frames) about 6 times a
 * second, only while a tool that needs it is on.
 */
@Composable
fun BoxScope.ExposureMonitorLayer(
    settings: ProVideoSettings,
    active: Boolean,
    video: Boolean,
    sample: suspend () -> Bitmap?,
    levels: AudioLevel?,
    audioInput: String?,
    status: String?,
) {
    val turn = rememberDeviceQuarterTurn()
    val sideways = turn != 0
    val needsPixels = active && (settings.falseColour || settings.zebras || settings.waveform != WaveformMode.OFF || settings.rgbHistogram)
    var frame by remember { mutableStateOf<MonitorFrame?>(null) }
    val currentSettings by rememberUpdatedState(settings)
    val currentTurn by rememberUpdatedState(turn)
    val currentSample by rememberUpdatedState(sample)
    LaunchedEffect(needsPixels) {
        frame = null
        if (!needsPixels) return@LaunchedEffect
        while (true) {
            val bitmap = currentSample()
            if (bitmap != null) {
                val s = currentSettings
                val t = currentTurn
                frame = withContext(Dispatchers.Default) { compute(bitmap, s, t) }
            }
            delay(SAMPLE_INTERVAL_MS)
        }
    }

    val data = frame
    if (active && settings.falseColour && data?.falseColour != null) {
        Image(
            bitmap = data.falseColour,
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            filterQuality = FilterQuality.None,
            modifier = Modifier.fillMaxSize(),
        )
    }
    if (active && settings.zebras && data != null) {
        ZebraStripes(data.zebraHigh, data.zebraLow)
    }
    if (active && settings.frameLines != FrameLines.OFF) {
        FrameLineOverlay(settings.frameLines, sideways, settings.frameLineShade)
    }
    if (!active) return

    val rotation = when (turn) {
        90 -> -90f
        270 -> 90f
        else -> 0f
    }
    // One stack at the top right, under the RAW chip: the scopes and the false colour key never sit
    // on each other, on the middle of the picture or on the controls at the bottom.
    if (settings.waveform != WaveformMode.OFF || settings.rgbHistogram || settings.falseColour) {
        Column(
            Modifier.align(Alignment.TopEnd).padding(top = MONITOR_TOP, end = 10.dp).width(SCOPE_WIDTH).rotate(rotation),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (settings.waveform != WaveformMode.OFF) WaveformScope(data?.waveform, settings.waveform)
            if (settings.rgbHistogram) RgbHistogramView(data?.histogram)
            if (settings.falseColour) FalseColourLegend()
        }
    }
    if (video && settings.audioMeters && levels != null) {
        AudioMeterView(levels, audioInput, Modifier.align(Alignment.CenterStart).padding(start = 8.dp).rotate(rotation))
    }
    status?.let { InfoTag(it, Modifier.align(Alignment.BottomStart).padding(10.dp)) }
}

private fun compute(source: Bitmap, s: ProVideoSettings, turn: Int): MonitorFrame {
    val w = SAMPLE_WIDTH
    val h = (source.height.toLong() * w / source.width.coerceAtLeast(1)).toInt().coerceIn(1, MAX_SAMPLE_HEIGHT)
    val small = source.scale(w, h, filter = true)
    val pixels = IntArray(w * h)
    small.getPixels(pixels, 0, w, 0, 0, w, h)
    if (small !== source) small.recycle()
    source.recycle()

    val falseColour = if (s.falseColour) image(ExposureScopes.falseColour(pixels), w, h) else null
    var zebraHigh: ImageBitmap? = null
    var zebraLow: ImageBitmap? = null
    if (s.zebras) {
        val mask = ExposureScopes.zebraMask(pixels, s.zebraIre, s.zebraLowIre)
        zebraHigh = image(IntArray(mask.size) { if (mask[it].toInt() == 2) OPAQUE else 0 }, w, h)
        if (s.zebraLowIre > 0) zebraLow = image(IntArray(mask.size) { if (mask[it].toInt() == 1) OPAQUE else 0 }, w, h)
    }
    val histogram = if (s.rgbHistogram) RgbHistogram.of(pixels) else null
    val waveform = if (s.waveform != WaveformMode.OFF) {
        val (scene, sw, sh) = toScene(pixels, w, h, turn)
        waveformImage(scene, sw, sh, s.waveform)
    } else {
        null
    }
    return MonitorFrame(falseColour, zebraHigh, zebraLow, waveform, histogram)
}

/** Turns the portrait sample into the scene's orientation (see [rememberDeviceQuarterTurn]). */
private fun toScene(pixels: IntArray, w: Int, h: Int, turn: Int): Triple<IntArray, Int, Int> {
    if (turn == 0) return Triple(pixels, w, h)
    // Scene is h wide and w tall.
    val out = IntArray(pixels.size)
    for (v in 0 until w) {
        for (u in 0 until h) {
            out[v * h + u] = if (turn == 90) pixels[(h - 1 - u) * w + v] else pixels[u * w + (w - 1 - v)]
        }
    }
    return Triple(out, h, w)
}

private fun waveformImage(pixels: IntArray, w: Int, h: Int, mode: WaveformMode): ImageBitmap {
    val levels = ExposureScopes.DEFAULT_LEVELS
    return if (mode == WaveformMode.PARADE) {
        val columns = WAVEFORM_COLUMNS / 3
        val counts = ExposureScopes.parade(pixels, w, h, columns, levels)
        val intensity = ExposureScopes.traceIntensity(counts, h * w / columns)
        val out = IntArray(columns * 3 * levels)
        val tints = intArrayOf(0xFF5A5A, 0x5AFF6E, 0x5A8CFF)
        for (channel in 0 until 3) {
            for (c in 0 until columns) {
                for (l in 0 until levels) {
                    val a = intensity[channel * columns * levels + c * levels + l]
                    if (a > 0) out[(levels - 1 - l) * columns * 3 + channel * columns + c] = (a shl 24) or tints[channel]
                }
            }
        }
        image(out, columns * 3, levels)
    } else {
        val columns = WAVEFORM_COLUMNS
        val counts = ExposureScopes.waveform(pixels, w, h, columns, levels)
        val intensity = ExposureScopes.traceIntensity(counts, h * w / columns)
        val out = IntArray(columns * levels)
        for (c in 0 until columns) {
            for (l in 0 until levels) {
                val a = intensity[c * levels + l]
                if (a > 0) out[(levels - 1 - l) * columns + c] = (a shl 24) or LUMA_TRACE
            }
        }
        image(out, columns, levels)
    }
}

private fun image(argb: IntArray, w: Int, h: Int): ImageBitmap =
    Bitmap.createBitmap(argb, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()

/** Diagonal stripes where the mask is set: white/black for the high band, amber the other way for the low band. */
@Composable
private fun ZebraStripes(high: ImageBitmap?, low: ImageBitmap?) {
    Canvas(Modifier.fillMaxSize().graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
        val period = 7.dp.toPx()
        low?.let { mask -> stripes(mask, period, Color(0xFFFFB020), mirrored = true) }
        high?.let { mask -> stripes(mask, period, Color.White, mirrored = false) }
    }
}

private fun DrawScope.stripes(mask: ImageBitmap, period: Float, color: Color, mirrored: Boolean) {
    drawImage(
        mask,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(mask.width, mask.height),
        dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        filterQuality = FilterQuality.Low,
    )
    val end = if (mirrored) Offset(-period, period) else Offset(period, period)
    drawRect(
        brush = Brush.linearGradient(
            0f to color, 0.5f to color, 0.5f to Color.Black.copy(alpha = 0.6f), 1f to Color.Black.copy(alpha = 0.6f),
            start = Offset.Zero,
            end = end,
            tileMode = TileMode.Repeated,
        ),
        blendMode = BlendMode.SrcIn,
    )
}

@Composable
private fun FrameLineOverlay(lines: FrameLines, sideways: Boolean, shade: Boolean) {
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = "${lines.label} frame lines" }) {
        val (l, t, r, b) = lines.rect(size.width, size.height, sideways).let { listOf(it[0], it[1], it[2], it[3]) }
        if (shade) {
            val dim = Color.Black.copy(alpha = SHADE_ALPHA)
            drawRect(dim, Offset.Zero, Size(size.width, t))
            drawRect(dim, Offset(0f, b), Size(size.width, size.height - b))
            drawRect(dim, Offset(0f, t), Size(l, b - t))
            drawRect(dim, Offset(r, t), Size(size.width - r, b - t))
        }
        drawRect(Color.White.copy(alpha = 0.8f), Offset(l, t), Size(r - l, b - t), style = Stroke(1.dp.toPx()))
    }
}

@Composable
private fun FalseColourLegend(modifier: Modifier = Modifier) {
    // Two columns of colour and name that fit the scope width, so the key never runs off screen.
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        ExposureScopes.Band.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth()) {
                pair.forEach { band ->
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(8.dp).background(Color(band.argb)))
                        FitText(band.label, color = Color.White, size = 10.sp, minSize = 7.sp, align = TextAlign.Start, modifier = Modifier.padding(start = 4.dp))
                    }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Waveform or RGB parade with 0, 50 and 100 IRE lines. */
@Composable
private fun WaveformScope(image: ImageBitmap?, mode: WaveformMode) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(SCOPE_HEIGHT)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .semantics { contentDescription = if (mode == WaveformMode.PARADE) "RGB parade" else "Waveform" },
    ) {
        image?.let {
            Image(it, contentDescription = null, contentScale = ContentScale.FillBounds, modifier = Modifier.fillMaxSize())
        }
        Canvas(Modifier.fillMaxSize()) {
            val grid = Color.White.copy(alpha = 0.25f)
            for (ire in intArrayOf(0, 10, 50, 90, 100)) {
                val y = size.height * (1f - ire / 100f)
                drawLine(grid, Offset(0f, y), Offset(size.width, y), if (ire == 50) 1.5f else 1f)
            }
            if (mode == WaveformMode.PARADE) {
                for (i in 1..2) {
                    val x = size.width * i / 3f
                    drawLine(grid, Offset(x, 0f), Offset(x, size.height), 1f)
                }
            }
        }
        Text("100", color = Color.White.copy(alpha = 0.6f), fontSize = 7.sp, modifier = Modifier.align(Alignment.TopEnd).padding(end = 2.dp))
        Text("0", color = Color.White.copy(alpha = 0.6f), fontSize = 7.sp, modifier = Modifier.align(Alignment.BottomEnd).padding(end = 2.dp))
    }
}

@Composable
private fun RgbHistogramView(histogram: RgbHistogram?) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(HISTOGRAM_HEIGHT)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.6f))
            .semantics { contentDescription = "RGB histogram" },
    ) {
        val data = histogram ?: return@Box
        Canvas(Modifier.fillMaxSize().padding(2.dp).graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)) {
            channel(data.red, data.peak, Color(0xFFFF3B30))
            channel(data.green, data.peak, Color(0xFF34C759))
            channel(data.blue, data.peak, Color(0xFF3A82FF))
        }
        // Clip warnings: a channel with more than 0.5% of the frame at full scale.
        val names = arrayOf("R", "G", "B")
        val clipped = (0 until 3).filter { data.clipped[it] > CLIP_WARN }
        if (clipped.isNotEmpty()) {
            Text(
                "Clip " + clipped.joinToString("") { names[it] },
                color = Color(0xFFFF453A),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).padding(end = 3.dp),
            )
        }
    }
}

private fun DrawScope.channel(bins: IntArray, peak: Int, color: Color) {
    val path = Path()
    val step = size.width / (bins.size - 1)
    path.moveTo(0f, size.height)
    for (i in bins.indices) {
        // Square-root scale so small populations stay visible.
        val v = kotlin.math.sqrt(bins[i].toFloat() / peak)
        path.lineTo(i * step, size.height * (1f - v))
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path, color.copy(alpha = 0.55f), blendMode = BlendMode.Plus)
}

/** Peak/RMS meters per channel, -60..0 dBFS, with peak hold and a clip light. */
@Composable
fun AudioMeterView(level: AudioLevel, input: String?, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .padding(4.dp)
            .semantics {
                contentDescription = "Audio level " + level.peakDb.joinToString { "${it.toInt()} dB" }
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(10.dp).clip(RoundedCornerShape(5.dp))
                .background(if (level.clipped) Color(0xFFFF453A) else Color.White.copy(alpha = 0.15f)),
        )
        Spacer(Modifier.height(4.dp))
        Row(Modifier.height(METER_HEIGHT), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            for (c in 0 until level.channels) {
                Canvas(Modifier.width(6.dp).fillMaxHeight()) { meterBar(level.rmsDb[c], level.peakDb[c], level.holdDb[c]) }
            }
            Canvas(Modifier.width(12.dp).fillMaxHeight()) {
                for (db in intArrayOf(0, -6, -12, -20, -40)) {
                    val y = size.height * (-db / -AudioLevel.SILENCE_DB)
                    drawLine(Color.White.copy(alpha = 0.5f), Offset(0f, y), Offset(4.dp.toPx(), y), 1f)
                }
            }
        }
        val peak = level.holdDb.maxOrNull() ?: AudioLevel.SILENCE_DB
        Text(
            if (peak <= AudioLevel.SILENCE_DB) "-∞" else "${peak.toInt()}",
            color = Color.White,
            fontSize = 9.sp,
        )
        input?.let { Text(it.removeSuffix(" mic"), color = Color.White.copy(alpha = 0.7f), fontSize = 7.sp) }
    }
}

private fun DrawScope.meterBar(rmsDb: Float, peakDb: Float, holdDb: Float) {
    drawRect(Color.White.copy(alpha = 0.12f))
    fun y(db: Float): Float = size.height * (db.coerceIn(AudioLevel.SILENCE_DB, 0f) / AudioLevel.SILENCE_DB)
    val gradient = Brush.verticalGradient(
        0f to Color(0xFFFF453A),
        0.1f to Color(0xFFFFD60A), // -6 dB
        0.2f to Color(0xFF30D158), // -12 dB
        1f to Color(0xFF30D158),
        startY = 0f,
        endY = size.height,
    )
    val top = y(peakDb)
    drawRect(gradient, Offset(0f, top), Size(size.width, size.height - top), alpha = 0.55f)
    val rmsTop = y(rmsDb)
    drawRect(gradient, Offset(0f, rmsTop), Size(size.width, size.height - rmsTop))
    val holdY = y(holdDb)
    drawLine(Color.White, Offset(0f, holdY), Offset(size.width, holdY), 2f)
}

private const val SAMPLE_INTERVAL_MS = 160L
private const val SAMPLE_WIDTH = 270
private const val MAX_SAMPLE_HEIGHT = 720
private const val WAVEFORM_COLUMNS = 240
private const val OPAQUE = 0xFF000000.toInt()
private const val LUMA_TRACE = 0xC8FFD2
private const val SHADE_ALPHA = 0.55f
private const val CLIP_WARN = 0.005f
private val SCOPE_WIDTH = 136.dp

/** Under the RAW chip at the top right of the viewfinder. */
private val MONITOR_TOP = 68.dp
private val SCOPE_HEIGHT = 76.dp
private val HISTOGRAM_HEIGHT = 56.dp
private val METER_HEIGHT = 120.dp
