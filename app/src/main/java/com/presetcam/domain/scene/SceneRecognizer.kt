package com.presetcam.domain.scene

/**
 * Scenes the camera can recognise and the built-in preset that suits each. [alsoFits] lists
 * presets that already handle the scene well, so nothing is suggested while one of them is on.
 */
enum class SmartScene(val title: String, val presetId: String, val alsoFits: Set<String> = emptySet()) {
    FOOD("Food", "builtin.food"),
    SUNSET("Sunset", "builtin.golden_hour"),
    SNOW_BEACH("Snow or beach", "builtin.snow_beach"),
    PET("Pet", "builtin.kids_pets", setOf("builtin.action", "builtin.sport_5x")),
    STAGE("Stage", "builtin.concert", setOf("builtin.night", "builtin.night_city", "builtin.night_stack")),
    BUILDING("Building", "builtin.architecture", setOf("builtin.landscape", "builtin.night_city")),
    LANDSCAPE("Landscape", "builtin.landscape", setOf("builtin.golden_hour", "builtin.architecture", "builtin.snow_beach")),
    PORTRAIT(
        "Portrait",
        "builtin.portrait_natural",
        setOf("builtin.portrait_3x", "builtin.beauty_portrait", "builtin.backlit_portrait", "builtin.kids_pets"),
    ),
    ;

    fun fits(presetId: String): Boolean = presetId == this.presetId || presetId in alsoFits
}

/** An on-device image label (ML Kit) with its confidence 0..1. */
data class SceneLabelHit(val text: String, val confidence: Float)

/** The camera's own face detector, as a share of the frame: how many faces and the widest. */
data class FaceHint(val count: Int, val largestWidth: Float)

/**
 * Turns image labels and face hints into one [SmartScene]. Conservative on purpose: a wrong
 * suggestion costs more trust than a missed one, so labels need high confidence and a lone
 * "Sky" is weighed down (it shows up in half of all outdoor frames).
 */
object SceneTaxonomy {
    const val MIN_CONFIDENCE: Float = 0.7f

    /** A face this wide (share of the frame) or wider makes a portrait. */
    const val PORTRAIT_FACE: Float = 0.12f

    private val WORDS: Map<SmartScene, Set<String>> = mapOf(
        SmartScene.FOOD to setOf(
            "food", "dish", "cuisine", "meal", "dessert", "cake", "pizza", "bread", "breakfast", "lunch", "dinner",
            "sushi", "salad", "pasta", "burger", "hamburger", "sandwich", "soup", "noodle", "bento", "fast food",
            "baked goods", "cookie", "ice cream", "fruit", "vegetable", "coffee", "tableware",
        ),
        SmartScene.SUNSET to setOf("sunset", "sunrise", "dusk", "afterglow", "twilight", "red sky"),
        SmartScene.SNOW_BEACH to setOf("snow", "beach", "ski", "glacier", "iceberg", "winter"),
        SmartScene.PET to setOf("dog", "cat", "pet", "bird", "horse", "puppy", "kitten"),
        SmartScene.STAGE to setOf("concert", "stage", "musician", "musical instrument", "guitar", "performance", "musical"),
        SmartScene.BUILDING to setOf("building", "skyscraper", "tower", "church", "bridge", "castle", "monument", "temple", "mosque", "cathedral"),
        SmartScene.LANDSCAPE to setOf(
            "mountain", "landscape", "lake", "river", "sea", "ocean", "waterfall", "field", "forest", "cliff", "canyon",
            "hill", "desert", "sky", "cloud",
        ),
    )

    /** Words that alone are weak evidence. */
    private val WEAK: Set<String> = setOf("sky", "cloud", "winter", "fruit", "vegetable", "coffee", "tableware")
    private const val WEAK_FACTOR = 0.85f

    /** Order wins ties: the more specific scene first. */
    private val PRIORITY: List<SmartScene> = listOf(
        SmartScene.SUNSET, SmartScene.FOOD, SmartScene.PET, SmartScene.SNOW_BEACH,
        SmartScene.STAGE, SmartScene.BUILDING, SmartScene.LANDSCAPE,
    )

    fun classify(labels: List<SceneLabelHit>, faces: FaceHint): SmartScene? {
        // Groups are handled by the group portrait mode; a close face is a portrait whatever else is seen.
        if (faces.count >= 3) return null
        if (faces.count >= 1 && faces.largestWidth >= PORTRAIT_FACE) return SmartScene.PORTRAIT
        var best: SmartScene? = null
        var bestScore = 0f
        for (scene in PRIORITY) {
            val words = WORDS.getValue(scene)
            var score = 0f
            for (hit in labels) {
                if (hit.confidence < MIN_CONFIDENCE) continue
                val t = hit.text.lowercase()
                if (t in words) {
                    val s = if (t in WEAK) hit.confidence * WEAK_FACTOR else hit.confidence
                    if (s > score) score = s
                }
            }
            if (score >= MIN_CONFIDENCE * WEAK_FACTOR && score > bestScore + TIE) {
                best = scene
                bestScore = score
            }
        }
        // A lone weak word (just "Sky") is not enough on its own.
        return best?.takeIf { bestScore >= MIN_CONFIDENCE }
    }

    private const val TIE = 0.02f
}

/**
 * Decides when to show a scene suggestion, from one classification about every second.
 *
 * A scene must win two of the last three samples before it shows, stays at least
 * [Timing.minShowMs] so it doesn't flicker, and leaves once it no longer wins. Dismissing a
 * suggestion silences that scene for [Timing.dismissCooldownMs] and every scene for
 * [Timing.quietAfterDismissMs]; taking one silences it for [Timing.acceptCooldownMs]. The
 * suggestion only ever offers a preset: nothing changes until the photographer taps it.
 */
class SceneRecognizer(private val timing: Timing = Timing()) {
    data class Timing(
        val minShowMs: Long = 4_000,
        val dismissCooldownMs: Long = 180_000,
        val quietAfterDismissMs: Long = 20_000,
        val acceptCooldownMs: Long = 60_000,
    )

    private val history = ArrayDeque<SmartScene?>()
    private val silencedUntil = mutableMapOf<SmartScene, Long>()
    private var quietUntil = 0L
    private var shownAt = 0L

    var current: SmartScene? = null
        private set

    fun offer(scene: SmartScene?, nowMs: Long): SmartScene? {
        history.addLast(scene)
        while (history.size > WINDOW) history.removeFirst()
        val winner = history.filterNotNull().groupingBy { it }.eachCount()
            .filter { it.value >= NEEDED }
            .keys.maxByOrNull { s -> history.lastIndexOf(s) }
        val allowed = winner?.takeIf { nowMs >= quietUntil && nowMs >= (silencedUntil[it] ?: 0L) }
        val shown = current
        current = when {
            shown != null && shown != allowed && nowMs - shownAt < timing.minShowMs -> shown
            allowed != shown -> allowed.also { if (it != null) shownAt = nowMs }
            else -> shown
        }
        return current
    }

    fun dismiss(nowMs: Long) {
        current?.let { silencedUntil[it] = nowMs + timing.dismissCooldownMs }
        quietUntil = nowMs + timing.quietAfterDismissMs
        current = null
        history.clear()
    }

    fun accept(nowMs: Long) {
        current?.let { silencedUntil[it] = nowMs + timing.acceptCooldownMs }
        current = null
        history.clear()
    }

    /** Forget recent samples (camera switched, mode changed); cooldowns stay. */
    fun clear() {
        current = null
        history.clear()
    }

    private companion object {
        const val WINDOW = 3
        const val NEEDED = 2
    }
}
