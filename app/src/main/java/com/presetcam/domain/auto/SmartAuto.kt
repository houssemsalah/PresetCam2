package com.presetcam.domain.auto

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.Histogram
import com.presetcam.domain.Look
import com.presetcam.domain.SubjectHint
import com.presetcam.domain.stack.MultiFrame

/** What the image labeller recognised, reduced to the scene types Smart Auto acts on. */
enum class SceneLabel { FOOD, SUNSET, LANDSCAPE, SNOW_BEACH, PET, NONE }

/**
 * Everything Smart Auto measures, all on the phone:
 * @property iso and [exposureNanos] from the live capture results (scene brightness).
 * @property histogram viewfinder luminance with clipping shares (contrast and backlight).
 * @property faces faces the camera itself reports (STATISTICS_FACES).
 * @property shake device angular speed in rad/s from the gyroscope, smoothed.
 * @property steadySeconds how long the phone has been held still enough for a tripod-length stack.
 * @property subjectMotion mean frame-to-frame change of the viewfinder (0..1), only meaningful when steady.
 * @property label the scene type from on-device image labelling.
 */
data class SceneSignals(
    val iso: Int? = null,
    val exposureNanos: Long? = null,
    val histogram: Histogram? = null,
    val faces: Int = 0,
    val shake: Float = 0f,
    val steadySeconds: Float = 0f,
    val subjectMotion: Float = 0f,
    val label: SceneLabel = SceneLabel.NONE,
) {
    /** ISO x exposure time in seconds: about 0.05 in sun, 5-10 indoors, 60+ at night. */
    val lightLoad: Float?
        get() {
            val i = iso ?: return null
            val t = exposureNanos ?: return null
            return i * (t / NANOS_PER_SECOND)
        }

    private companion object {
        const val NANOS_PER_SECOND: Float = 1_000_000_000f
    }
}

/** The kind of scene Smart Auto decided it is looking at. */
enum class AutoScene(val label: String) {
    STANDARD("Standard"),
    PEOPLE("People"),
    BACKLIT_PEOPLE("Backlit people"),
    HIGH_CONTRAST("High contrast"),
    LOW_LIGHT("Low light"),
    NIGHT("Night"),
    NIGHT_TRIPOD("Night, steady"),
    ACTION("Action"),
    FOOD("Food"),
    SUNSET("Sunset"),
    LANDSCAPE("Landscape"),
    SNOW_BEACH("Snow / beach"),
    PET("Pet"),
}

/**
 * What Smart Auto does for the current scene. Every field maps to a real setting of the shot;
 * [reasons] is shown to the user, so the choice is never hidden.
 */
data class AutoDecision(
    val scene: AutoScene,
    val multiFrame: MultiFrame,
    val look: Look,
    val subject: SubjectHint,
    /** Exposure compensation in thirds of a stop, added to the user's own. */
    val evThirds: Int,
    /** True when the phone is still enough for the tripod-length night stack. */
    val tripod: Boolean,
    val reasons: List<String>,
) {
    /** The short line on the Auto chip, e.g. "Night · Night stack · 16 frames". */
    fun summary(): String = buildList {
        add(scene.label)
        add(multiFrame.label + if (multiFrame != MultiFrame.OFF) " ${multiFrame.frames(tripod)} fr" else "")
        add(look.label)
        if (evThirds != 0) add(String.format(java.util.Locale.US, "%+.1f EV", evThirds / 3f))
    }.joinToString(" · ")

    /**
     * The preset the shot really uses. The user's own choices win: a look they picked stays, and
     * their exposure compensation is kept and added to.
     */
    fun applyTo(preset: CameraPreset): CameraPreset = preset.copy(
        multiFrame = multiFrame,
        look = if (preset.look == Look.NONE) look else preset.look,
        subject = subject,
        onTripod = preset.onTripod || tripod,
        exposure = preset.exposure.copy(evThirds = preset.exposure.evThirds + evThirds),
    )

    companion object {
        val DEFAULT: AutoDecision = AutoDecision(
            AutoScene.STANDARD, MultiFrame.SMART, Look.TRUE_TONE, SubjectHint.GENERAL, 0, tripod = false,
            reasons = listOf("Measuring the scene"),
        )
    }
}

/**
 * Smart Auto's rules. Pure, so each rule is unit tested:
 * - Night (light load >= [NIGHT_LOAD]): night stack; 16 frames once the phone has been still for
 *   [TRIPOD_SECONDS] (on a tripod or propped up), else 8.
 * - Low light: Smart 4-frame merge for less noise.
 * - High contrast (highlights and shadows both clipping, or a bright background behind faces):
 *   HDR merge unless the subject or the phone is moving, then Smart; backlit faces get +2/3 EV.
 * - Fast subject motion: a single frame (no burst blur), subject marked as moving.
 * - Otherwise Smart, with the look matched to people, food, sunset, landscape, snow/beach or pets.
 * Looks are chosen only among graded looks, so the GPU stage never switches on and off (that
 * would restart the camera) as the scene changes.
 */
object SmartAuto {
    const val NIGHT_LOAD: Float = 60f
    const val LOW_LIGHT_LOAD: Float = 8f
    /** HDR needs both ends clipping by this share, or a bright background behind people. */
    const val CLIP_SHARE: Float = 0.03f
    const val BACKLIGHT_SHARE: Float = 0.08f
    /** rad/s above which the phone is moving too much for a bracket (HDR) to align well. */
    const val SHAKE_LIMIT: Float = 0.35f
    const val ACTION_MOTION: Float = 0.06f
    const val TRIPOD_SECONDS: Float = 2f

    fun decide(s: SceneSignals): AutoDecision {
        val load = s.lightLoad ?: return AutoDecision.DEFAULT
        val reasons = mutableListOf<String>()
        val people = s.faces > 0
        val hist = s.histogram
        val tripod = s.steadySeconds >= TRIPOD_SECONDS
        val moving = s.subjectMotion >= ACTION_MOTION && !tripod
        reasons += "Light: ISO ${s.iso} × ${exposureText(s.exposureNanos)}"
        if (people) reasons += "${s.faces} face${if (s.faces > 1) "s" else ""} in frame"

        if (load >= NIGHT_LOAD) {
            reasons += if (tripod) "Phone held still: long stack" else "Handheld: shorter stack"
            return AutoDecision(
                if (tripod) AutoScene.NIGHT_TRIPOD else AutoScene.NIGHT, MultiFrame.NIGHT, Look.TRUE_TONE,
                if (people) SubjectHint.PEOPLE else SubjectHint.STATIC, 0, tripod, reasons,
            )
        }
        if (moving) {
            reasons += "Subject moving: one fast frame"
            return AutoDecision(AutoScene.ACTION, MultiFrame.OFF, lookFor(s.label, people), SubjectHint.MOTION, 0, false, reasons)
        }
        val highlights = hist?.clippedHighlights ?: 0f
        val shadows = hist?.clippedShadows ?: 0f
        val backlitPeople = people && highlights >= BACKLIGHT_SHARE
        val highContrast = highlights >= CLIP_SHARE && shadows >= CLIP_SHARE
        if (backlitPeople || highContrast) {
            val steadyEnough = s.shake < SHAKE_LIMIT
            reasons += "Highlights ${percent(highlights)} and shadows ${percent(shadows)} clipping"
            if (!steadyEnough) reasons += "Phone moving: Smart merge instead of a bracket"
            return AutoDecision(
                if (backlitPeople) AutoScene.BACKLIT_PEOPLE else AutoScene.HIGH_CONTRAST,
                if (steadyEnough) MultiFrame.HDR else MultiFrame.SMART,
                if (people) Look.TRUE_TONE else Look.RICH,
                if (people) SubjectHint.PEOPLE else SubjectHint.GENERAL,
                if (backlitPeople) BACKLIT_EV_THIRDS else 0,
                false,
                reasons,
            )
        }
        if (load >= LOW_LIGHT_LOAD) {
            reasons += "Dim light: 4 frames merged for less noise"
            return AutoDecision(
                if (people) AutoScene.PEOPLE else AutoScene.LOW_LIGHT, MultiFrame.SMART, lookFor(s.label, people),
                if (people) SubjectHint.PEOPLE else SubjectHint.GENERAL, 0, false, reasons,
            )
        }
        val scene = when {
            people -> AutoScene.PEOPLE
            s.label == SceneLabel.FOOD -> AutoScene.FOOD
            s.label == SceneLabel.SUNSET -> AutoScene.SUNSET
            s.label == SceneLabel.LANDSCAPE -> AutoScene.LANDSCAPE
            s.label == SceneLabel.SNOW_BEACH -> AutoScene.SNOW_BEACH
            s.label == SceneLabel.PET -> AutoScene.PET
            else -> AutoScene.STANDARD
        }
        if (s.label != SceneLabel.NONE) reasons += "Recognised: ${scene.label.lowercase()}"
        // Snow and sand fool metering into grey: lift by 2/3 stop unless highlights already clip.
        val ev = if (scene == AutoScene.SNOW_BEACH && highlights < CLIP_SHARE) SNOW_EV_THIRDS else 0
        return AutoDecision(
            scene, MultiFrame.SMART, lookFor(s.label, people),
            when {
                people -> SubjectHint.PEOPLE
                scene == AutoScene.PET -> SubjectHint.MOTION
                else -> SubjectHint.GENERAL
            },
            ev, false, reasons,
        )
    }

    /** The look for a recognised scene; people always get the flattering, faithful look. */
    fun lookFor(label: SceneLabel, people: Boolean): Look = when {
        people -> Look.TRUE_TONE
        label == SceneLabel.FOOD -> Look.FRESH_FOOD
        label == SceneLabel.SUNSET -> Look.GOLDEN
        label == SceneLabel.LANDSCAPE -> Look.RICH
        label == SceneLabel.SNOW_BEACH -> Look.BRIGHT
        else -> Look.TRUE_TONE
    }

    private fun percent(share: Float): String = "${(share * 100).toInt()}%"

    private fun exposureText(nanos: Long?): String {
        val t = nanos ?: return "?"
        return if (t >= 1_000_000_000L) "${t / 1_000_000_000L} s" else "1/${(1_000_000_000L / t.coerceAtLeast(1L))} s"
    }

    private const val BACKLIT_EV_THIRDS: Int = 2
    private const val SNOW_EV_THIRDS: Int = 2
}

/**
 * Keeps Smart Auto from flickering between decisions: a new scene must hold for [holdNanos]
 * before it replaces the current one. Time is passed in, so it is testable.
 */
class AutoStabilizer(private val holdNanos: Long = DEFAULT_HOLD_NANOS) {
    private var current: AutoDecision = AutoDecision.DEFAULT
    private var candidate: AutoDecision? = null
    private var candidateSince: Long = 0L
    private var settled = false

    fun update(proposal: AutoDecision, nowNanos: Long): AutoDecision {
        // The first real measurement replaces the placeholder at once.
        if (!settled && proposal !== AutoDecision.DEFAULT) {
            settled = true
            current = proposal
            candidate = null
            return current
        }
        if (sameChoice(proposal, current)) {
            current = proposal
            candidate = null
            return current
        }
        val pending = candidate
        if (pending == null || !sameChoice(pending, proposal)) {
            candidate = proposal
            candidateSince = nowNanos
        } else if (nowNanos - candidateSince >= holdNanos) {
            current = proposal
            candidate = null
        }
        return current
    }

    private fun sameChoice(a: AutoDecision, b: AutoDecision): Boolean =
        a.scene == b.scene && a.multiFrame == b.multiFrame && a.look == b.look && a.evThirds == b.evThirds && a.tripod == b.tripod

    companion object {
        const val DEFAULT_HOLD_NANOS: Long = 1_500_000_000L
    }
}

/** Maps image-labeller output (English labels with confidence) to the scenes Smart Auto acts on. */
object SceneLabels {
    const val MIN_CONFIDENCE: Float = 0.6f

    private val FOOD = setOf("food", "dish", "cuisine", "meal", "dessert", "cake", "fruit", "vegetable", "pizza", "bread", "breakfast", "lunch", "dinner", "sushi", "salad", "coffee", "drink")
    private val SUNSET = setOf("sunset", "sunrise", "dusk", "afterglow", "twilight")
    private val SNOW_BEACH = setOf("snow", "beach", "sand", "ski", "winter", "glacier")
    private val LANDSCAPE = setOf("sky", "mountain", "landscape", "lake", "river", "sea", "ocean", "plant", "flower", "tree", "forest", "field", "grass", "garden", "cloud", "waterfall", "building", "skyscraper", "city")
    private val PET = setOf("dog", "cat", "pet", "bird", "horse", "animal")

    fun classify(labels: List<Pair<String, Float>>): SceneLabel {
        val strong = labels.filter { it.second >= MIN_CONFIDENCE }.sortedByDescending { it.second }
        for ((text, _) in strong) {
            val t = text.lowercase()
            when {
                t in FOOD -> return SceneLabel.FOOD
                t in SUNSET -> return SceneLabel.SUNSET
                t in SNOW_BEACH -> return SceneLabel.SNOW_BEACH
                t in PET -> return SceneLabel.PET
                t in LANDSCAPE -> return SceneLabel.LANDSCAPE
            }
        }
        return SceneLabel.NONE
    }
}

/** Mean absolute change between two small viewfinder luma samples (0..1). */
object SubjectMotion {
    fun between(previous: FloatArray, current: FloatArray): Float {
        if (previous.size != current.size || current.isEmpty()) return 0f
        var sum = 0f
        for (i in current.indices) sum += kotlin.math.abs(current[i] - previous[i])
        return sum / current.size
    }
}
