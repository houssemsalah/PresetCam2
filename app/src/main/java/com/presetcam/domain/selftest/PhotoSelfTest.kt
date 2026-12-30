package com.presetcam.domain.selftest

import com.presetcam.domain.ShootingMode
import kotlinx.serialization.Serializable
import java.util.Locale

/**
 * The one-tap photo self-test: the same scene shot in Photo (Daily) and RAW HDR at each rear zoom
 * the phone has, with timings, so a review can compare both modes without anyone picking settings.
 */
object PhotoSelfTest {
    /** Nominal zooms tried, in order; the planner snaps each to its lens ("3" is the 2.74x tele). */
    val ZOOMS: List<Float> = listOf(1f, 3f, 5f)

    /** The id of the preset the Photo shots use. */
    const val DAILY_PRESET_ID: String = "builtin.daily"

    /** RAW HDR keeps every frame of its burst at this zoom, and only the reference frame elsewhere. */
    const val FULL_BURST_ZOOM: Float = 1f

    /** Seconds the person gets to point the phone before the first shot. */
    const val COUNTDOWN_SECONDS: Int = 3

    /** One shot of the test. */
    data class Step(val mode: ShootingMode, val zoom: Float) {
        val label: String get() = "${mode.fileTag}_${zoomTag(zoom)}"
    }

    /**
     * Steps for a phone whose zoom runs to [maxZoom]: Photo then RAW HDR at each zoom, so the two
     * shots of a pair are seconds apart. RAW HDR is left out when the phone does not offer it.
     */
    fun plan(maxZoom: Float, modes: List<ShootingMode>): List<Step> {
        val raw = ShootingMode.RAW_HDR in modes
        return ZOOMS.filter { it <= maxZoom + ZOOM_SLACK }.flatMap { zoom ->
            listOfNotNull(Step(ShootingMode.PHOTO, zoom), Step(ShootingMode.RAW_HDR, zoom).takeIf { raw })
        }
    }

    /** Whether RAW HDR at [zoom] keeps every frame (true) or only the reference frame. */
    fun keepsFullBurst(zoom: Float): Boolean = kotlin.math.abs(zoom - FULL_BURST_ZOOM) < ZOOM_SLACK

    fun zoomTag(zoom: Float): String =
        if (zoom == zoom.toInt().toFloat()) "${zoom.toInt()}x" else String.format(Locale.US, "%.1fx", zoom)

    private val ShootingMode.fileTag: String get() = if (this == ShootingMode.RAW_HDR) "rawhdr" else "photo"

    /** The report's line for which sensor the saved file names against the plan, and the focus wait (IQ2, IQ6). */
    fun lensLine(c: LensCheck): String = buildString {
        append(c.focalMm?.let { "file %.1f mm".format(Locale.US, it) } ?: "no focal length in the file")
        append(", lens ${c.savedLens ?: "?"}")
        when {
            c.plannedLens == null || c.savedLens == null -> Unit
            c.plannedLens == c.savedLens -> append(" as planned")
            c.closeUp -> append(" (close-up hand-over from lens ${c.plannedLens})")
            else -> append(" INSTEAD OF lens ${c.plannedLens}")
        }
        c.focusWaitMs?.let { append(", focus wait $it ms") }
    }

    /** A small allowance so a 4.9x maximum still counts as having the 5x step. */
    private const val ZOOM_SLACK = 0.15f
}

/** What one shot of the self-test did. Times are milliseconds from the shutter. */
@Serializable
data class SelfTestShot(
    val label: String,
    val mode: String,
    val zoom: Float,
    val lensId: String? = null,
    val photoFormat: String? = null,
    /** Shutter to every frame being in hand (the person could move again). */
    val framesInHandMs: Long? = null,
    /** Shutter to the photo being saved, merge and develop included. */
    val savedMs: Long? = null,
    val mergeMs: Long? = null,
    val saveMs: Long? = null,
    val captureKind: String? = null,
    /** The saved file's lens against the plan, and the focus wait ([PhotoSelfTest.lensLine]). */
    val lensCheck: String? = null,
    /** Files written into the test folder for this shot. */
    val files: List<String> = emptyList(),
    val note: String? = null,
    val error: String? = null,
)

@Serializable
data class SelfTestReport(
    val appVersion: String,
    val device: String,
    val android: String,
    val startedAt: String,
    val shots: List<SelfTestShot>,
    /** Rear lenses as the camera reports them: id, zoom base, focal length, sensor size. */
    val lenses: List<String> = emptyList(),
    /** Set when the test stopped early. */
    val stoppedBecause: String? = null,
) {
    /** Plain text a chat app shows as the message beside the photos. */
    fun toText(): String = buildString {
        appendLine("Lumora photo self-test, $appVersion")
        appendLine("$device, Android $android, $startedAt")
        stoppedBecause?.let { appendLine("Stopped early: $it") }
        shots.forEach { shot ->
            append("- ${shot.label}: ")
            if (shot.error != null) {
                appendLine("failed, ${shot.error}")
                return@forEach
            }
            val parts = listOfNotNull(
                shot.lensId?.let { "lens $it" },
                shot.framesInHandMs?.let { "frames ${it} ms" },
                shot.savedMs?.let { "saved ${it} ms" },
                shot.mergeMs?.let { "merge ${it} ms" },
                shot.captureKind,
                shot.lensCheck,
                shot.note,
            )
            appendLine(parts.joinToString(", "))
        }
        if (lenses.isNotEmpty()) appendLine("Lenses: " + lenses.joinToString("; "))
    }.trimEnd()
}
