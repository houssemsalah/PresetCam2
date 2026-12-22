package com.presetcam.domain

import java.util.Locale
import kotlin.math.abs
import kotlin.math.min

/**
 * Warnings that only the bound camera session can tell (spec B-12). The planner already warns
 * when a frame rate or quality is known to be unavailable; this adds what the session really got
 * when it was bound: the recorder's quality fallback and the frame rate the camera runs. Smooth 60
 * once showed "FHD 60" and saved 30 fps, and 4K30 saved 2560x1440, each without a word (R5).
 */
object BoundSession {
    /**
     * [planned] plus an [PlanWarning.FpsFallback] when the session runs at [boundFps] instead of the
     * plan's [plannedFps] (lower or higher: Cinematic 24 that runs at 30 is no longer cinematic), and a
     * [PlanWarning.VideoQualityFallback] when the stream is a lower quality class than [plannedQuality].
     * A time-lapse binds at its own low rate on purpose, so it never warns about the rate.
     */
    fun warnings(
        planned: List<PlanWarning>,
        plannedFps: Int?,
        boundFps: Int?,
        timeLapse: Boolean,
        plannedQuality: VideoQuality? = null,
        boundQuality: VideoQuality? = null,
    ): List<PlanWarning> {
        val out = planned.toMutableList()
        if (!timeLapse && plannedFps != null && boundFps != null && boundFps != plannedFps &&
            planned.none { it is PlanWarning.FpsFallback && it.applied == boundFps }
        ) {
            out += PlanWarning.FpsFallback(plannedFps, boundFps)
        }
        if (plannedQuality != null && boundQuality != null && boundQuality < plannedQuality &&
            planned.none { it is PlanWarning.VideoQualityFallback && it.applied == boundQuality }
        ) {
            out += PlanWarning.VideoQualityFallback(plannedQuality, boundQuality)
        }
        return out
    }

    /** The quality class of a [width] x [height] video stream, by its short side. */
    fun qualityOf(width: Int, height: Int): VideoQuality {
        val short = min(width, height)
        return when {
            short >= UHD_SHORT -> VideoQuality.UHD
            short >= FHD_SHORT -> VideoQuality.FHD
            short >= HD_SHORT -> VideoQuality.HD
            else -> VideoQuality.SD
        }
    }

    /** "4K", "QHD", "FHD", "HD" or "480p": what a [width] x [height] stream really is, for the viewfinder label. */
    fun sizeLabel(width: Int, height: Int): String = when (val short = min(width, height)) {
        in UHD_SHORT..Int.MAX_VALUE -> "4K"
        in QHD_SHORT until UHD_SHORT -> "QHD"
        in FHD_SHORT until QHD_SHORT -> "FHD"
        in HD_SHORT until FHD_SHORT -> "HD"
        else -> "${short}p"
    }

    /**
     * A finished recording measured from its file ([frames] video samples over [durationMs]) against
     * the plan. Empty when it matches; frame rates within [FPS_TOLERANCE] are the encoder's timing.
     */
    fun recordedDifferences(
        plannedQuality: VideoQuality,
        plannedFps: Int,
        width: Int,
        height: Int,
        frames: Int?,
        durationMs: Long?,
    ): List<String> = buildList {
        val quality = qualityOf(width, height)
        if (quality < plannedQuality) add("saved ${width}x$height (${sizeLabel(width, height)}) instead of ${plannedQuality.name}")
        val fps = measuredFps(frames, durationMs)
        if (fps != null && abs(fps - plannedFps) > FPS_TOLERANCE) add(String.format(Locale.US, "saved at %.1f fps instead of %d", fps, plannedFps))
    }

    /** Frames per second of a file with [frames] video samples over [durationMs]; null when unknown. */
    fun measuredFps(frames: Int?, durationMs: Long?): Float? =
        if (frames == null || durationMs == null || frames <= 1 || durationMs <= 0L) null else frames * 1000f / durationMs

    /** Measured and planned frame rates closer than this are the same rate (30.01 for 30). */
    const val FPS_TOLERANCE: Float = 1.5f

    private const val UHD_SHORT = 2160
    private const val QHD_SHORT = 1440
    private const val FHD_SHORT = 1080
    private const val HD_SHORT = 720
}
