package com.presetcam.domain.scene

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** A face the camera's own detector reports, in active-array coordinates; score 1..100. */
data class FaceBox(val rect: SensorRect, val score: Int)

/** Fixed facts about the camera, read once per session. */
data class LensGeometry(
    /** Active array width in pixels; face boxes are measured against it. */
    val activeWidth: Int,
    /** Physical sensor width (mm) and focal length (mm) of the logical camera at 1x. */
    val sensorWidthMm: Float,
    val focalMm: Float,
    /** 35 mm equivalent focal length at 1x. */
    val equivalentFocalMm: Float,
    /** The lens reports focus distance in real diopters (calibration APPROXIMATE or CALIBRATED). */
    val focusCalibrated: Boolean,
    /** Closest focus in diopters; 0 means fixed focus. */
    val minFocusDiopters: Float,
)

/** One reading from the camera, a few times a second. */
data class GroupReading(
    val faces: List<FaceBox>,
    val zoomRatio: Float,
    /** Focal length and aperture of the lens producing the frame. */
    val activeFocalMm: Float?,
    val aperture: Float?,
    val focusDiopters: Float?,
    /** Autofocus reports a settled focus (passive or locked). */
    val afSettled: Boolean,
)

enum class GroupStatus {
    /** Focusing on any face keeps every face sharp. */
    ALL_SHARP,

    /** Faces are at different distances; focus sits between them so all stay sharp. */
    FOCUS_BETWEEN,

    /** The faces are spread over more depth than the lens can hold sharp at once. */
    TOO_DEEP,
}

/**
 * What to ask of the camera for a group: [aeRegions] and [afRegion] put exposure and focus on the
 * faces, and [pinDiopters] (when not null) holds the lens between the nearest and farthest face.
 */
data class GroupPlan(
    val faceCount: Int,
    val status: GroupStatus,
    val afRegion: SensorRect,
    val aeRegions: List<SensorRect>,
    val pinDiopters: Float?,
    val nearestMetres: Float,
    val farthestMetres: Float,
)

/**
 * Keeps every face in a group photo sharp and correctly exposed.
 *
 * Exposure: every face is metered (each its own region, or one region over all of them).
 *
 * Focus: autofocus normally settles on one face, usually the nearest. Each face's distance is
 * estimated from its size (an adult face box is about 16 cm wide), then corrected by the lens's
 * own reading whenever autofocus has settled on the largest face. Depth of field in diopters is
 * plus or minus 1/H around the focus distance (H the hyperfocal distance), so:
 *  - if the faces span less than 1/H, focus on any of them already covers all: nothing to do;
 *  - otherwise focus is held at the diopter midpoint of the nearest and farthest face, the one
 *    distance that blurs both ends equally, which keeps all of them sharp while the span is
 *    under 2/H. Beyond that the midpoint is still the best compromise and the photographer is
 *    told the group is too deep (step back or line up).
 * The lens is only held when it reports calibrated distances; otherwise only regions are set.
 *
 * Readings are smoothed and the decision has hysteresis so focus never hunts as people move.
 */
class GroupPortrait {
    private var groupFrames = 0
    private var aloneFrames = 0
    private var near = 0f // diopters, smoothed
    private var far = 0f
    private var scale = 1f // lens reading / size estimate
    private var pinned: Float? = null
    private var holding = false
    private var last: GroupPlan? = null

    fun reset() {
        groupFrames = 0
        aloneFrames = 0
        scale = 1f
        pinned = null
        holding = false
        last = null
    }

    /** The plan for this reading, or null while there is no group. */
    fun update(reading: GroupReading, lens: LensGeometry, maxAeRegions: Int, bounds: SensorRect): GroupPlan? {
        val faces = reading.faces.filter { it.score >= MIN_SCORE && it.rect.width >= lens.activeWidth * MIN_FACE_WIDTH }
        if (faces.size < 2) {
            groupFrames = 0
            aloneFrames++
            if (aloneFrames >= LEAVE_AFTER) {
                last = null
                pinned = null
                holding = false
            }
            return last
        }
        aloneFrames = 0
        groupFrames++
        if (groupFrames < ENTER_AFTER && last == null) return null

        val zoom = reading.zoomRatio.coerceAtLeast(0.1f)
        val estimates = faces.map { diopters(it.rect, lens, zoom) }
        val largest = estimates.maxOrNull()!!
        val measured = reading.focusDiopters
        if (pinned == null && reading.afSettled && lens.focusCalibrated && measured != null && measured > 0f && largest > 0f) {
            val sample = (measured / largest).coerceIn(0.5f, 2f)
            scale = scale * (1 - SCALE_RATE) + sample * SCALE_RATE
        }
        val newNear = estimates.maxOrNull()!! * scale
        val newFar = estimates.minOrNull()!! * scale
        if (last == null) {
            near = newNear
            far = newFar
        } else {
            near += (newNear - near) * SMOOTH
            far += (newFar - far) * SMOOTH
        }

        val invH = 1f / hyperfocalMetres(lens, zoom, reading.activeFocalMm, reading.aperture)
        val spread = near - far
        holding = if (holding) spread > invH * LEAVE_RATIO else spread > invH * ENTER_RATIO
        val status = when {
            !holding -> GroupStatus.ALL_SHARP
            spread <= 2f * invH * DEPTH_MARGIN -> GroupStatus.FOCUS_BETWEEN
            else -> GroupStatus.TOO_DEEP
        }
        val canHold = lens.focusCalibrated && lens.minFocusDiopters > 0f
        pinned = if (holding && canHold) {
            val midpoint = ((near + far) / 2f).coerceIn(0f, lens.minFocusDiopters)
            val previous = pinned
            if (previous != null && abs(previous - midpoint) < PIN_STEP) previous else midpoint
        } else {
            null
        }

        val rects = faces.map { it.rect }
        val plan = GroupPlan(
            faceCount = faces.size,
            status = if (status == GroupStatus.FOCUS_BETWEEN && pinned == null) GroupStatus.TOO_DEEP else status,
            afRegion = rects.reduce { a, b -> a.union(b) }.expand(0.05f, bounds),
            aeRegions = MeteringMath.regionsFor(rects, maxAeRegions, bounds),
            pinDiopters = pinned,
            nearestMetres = 1f / max(near, MIN_DIOPTERS),
            farthestMetres = 1f / max(far, MIN_DIOPTERS),
        )
        last = plan
        return plan
    }

    companion object {
        /** Typical width of the box a camera's face detector draws around an adult face. */
        const val FACE_WIDTH_M: Float = 0.16f

        /** Circle of confusion for a full-frame equivalent (mm). */
        const val COC_MM: Float = 0.029f

        const val MIN_SCORE: Int = 20
        const val MIN_FACE_WIDTH: Float = 0.025f
        private const val ENTER_AFTER = 3
        private const val LEAVE_AFTER = 4
        private const val SCALE_RATE = 0.2f
        private const val SMOOTH = 0.4f
        private const val ENTER_RATIO = 1.0f
        private const val LEAVE_RATIO = 0.8f
        private const val DEPTH_MARGIN = 0.95f
        private const val PIN_STEP = 0.06f
        private const val MIN_DIOPTERS = 0.01f

        /** Distance estimate in diopters (1 / metres) from the face box width. */
        fun diopters(face: SensorRect, lens: LensGeometry, zoom: Float): Float {
            if (lens.activeWidth <= 0 || lens.focalMm <= 0f) return 0f
            // Angle the face subtends: its share of the (zoomed) field of view.
            val angle = face.width.toFloat() / lens.activeWidth * lens.sensorWidthMm / (lens.focalMm * zoom)
            return angle / FACE_WIDTH_M
        }

        /**
         * Hyperfocal distance in metres for the framing at [zoom], using full-frame equivalents so
         * a cropped or smaller-sensor lens is judged by how the photo will be seen.
         */
        fun hyperfocalMetres(lens: LensGeometry, zoom: Float, activeFocalMm: Float?, aperture: Float?): Float {
            val fEq = lens.equivalentFocalMm * zoom
            val actual = activeFocalMm?.takeIf { it > 0f } ?: (lens.focalMm * zoom)
            val n = aperture?.takeIf { it > 0f } ?: DEFAULT_APERTURE
            val nEq = n * fEq / actual
            val h = fEq * fEq / (nEq * COC_MM) / 1000f
            return min(max(h, 0.1f), 1000f)
        }

        private const val DEFAULT_APERTURE = 1.8f
    }
}
