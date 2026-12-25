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
 * suggestion costs more trust than a missed one.
 *
 * R 1.23.9 (phone: "Pet found" for a comb on a tiled floor, and "many suggestions get wrong"):
 * ML Kit's general labeller often gives a wrong animal or food label 0.7 to 0.85 on textures, so one
 * label above 0.7 was not enough. Now each scene has its own bar, the specific scenes (pet, food,
 * stage) need a second label that agrees or one very sure label, a stronger label that says "just a
 * floor, a wall, cloth" vetoes them, and two specific scenes that are nearly tied make nothing.
 */
object SceneTaxonomy {
    /** The lowest bar of any scene; kept for callers and tests. */
    const val MIN_CONFIDENCE: Float = 0.75f

    /** A face this wide (share of the frame) or wider makes a portrait. */
    const val PORTRAIT_FACE: Float = 0.12f

    /** A label this sure needs no second label. */
    const val SUPPORT: Float = 0.6f

    /** [min]: the main label's bar; [strong]: alone enough, and above any veto; [needsSupport]: a second agreeing label is required below [strong]. */
    data class Rule(val min: Float, val strong: Float, val needsSupport: Boolean)

    val RULES: Map<SmartScene, Rule> = mapOf(
        SmartScene.FOOD to Rule(0.8f, 0.92f, needsSupport = true),
        SmartScene.PET to Rule(0.85f, 0.93f, needsSupport = true),
        SmartScene.STAGE to Rule(0.8f, 0.92f, needsSupport = true),
        SmartScene.SUNSET to Rule(0.75f, 0.9f, needsSupport = false),
        SmartScene.SNOW_BEACH to Rule(0.8f, 0.92f, needsSupport = false),
        SmartScene.BUILDING to Rule(0.78f, 0.92f, needsSupport = false),
        SmartScene.LANDSCAPE to Rule(0.75f, 0.9f, needsSupport = false),
    )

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

    /** Labels that back a scene up but never start one on their own. */
    private val BACKING: Map<SmartScene, Set<String>> = mapOf(
        SmartScene.PET to setOf("fur", "whiskers", "snout", "paw", "animal", "mammal", "carnivore", "canine", "feline", "dog breed", "pet supply", "leash"),
        SmartScene.FOOD to setOf("plate", "bowl", "recipe", "ingredient", "cutlery", "fork", "spoon", "restaurant", "baking", "produce", "drink"),
        SmartScene.STAGE to setOf("crowd", "event", "music", "light", "night", "entertainment", "microphone", "drum"),
    )

    /**
     * R 1.23.24 (phone run 20261225_191955): a coast with "Beach 79%, Rock 87%" and a town hall with
     * "Building 73%, Tower 73%, Road 73%" made nothing, each just under its scene's bar. For the broad
     * scenes a label up to [CORROBORATE_MARGIN] under the bar counts when a second, different label of
     * the same place is at least [CORROBORATE_MIN]: two agreeing labels are surer than one alone.
     */
    private val CONTEXT: Map<SmartScene, Set<String>> = mapOf(
        SmartScene.SNOW_BEACH to setOf("sea", "ocean", "coast", "shore", "sand", "wave", "rock", "water", "vacation", "ski", "ice"),
        SmartScene.BUILDING to setOf("architecture", "facade", "city", "town", "road", "street", "plaza", "landmark"),
        SmartScene.LANDSCAPE to setOf("nature", "valley", "rock", "grass", "tree", "plain", "prairie", "mountain range", "highland"),
    )
    const val CORROBORATE_MARGIN: Float = 0.06f
    const val CORROBORATE_MIN: Float = 0.7f

    /** Labels that mean "an ordinary surface or thing", which out-vote a doubtful pet, food or stage. */
    private val PLAIN: Set<String> = setOf(
        "floor", "flooring", "tile", "tiles", "wall", "bathroom", "room", "textile", "pattern", "wood", "metal", "concrete",
        "shoe", "jeans", "denim", "plumbing", "comb", "tool", "paper", "carpet", "rug", "stone", "rock", "pavement", "road",
        "toy", "plastic", "cushion", "sitting", "hand", "leg", "furniture", "couch", "bed", "curtain", "window", "door",
    )

    /** Words that alone are weak evidence. */
    private val WEAK: Set<String> = setOf("sky", "cloud", "winter", "fruit", "vegetable", "coffee", "tableware")
    private const val WEAK_FACTOR = 0.85f
    private val SPECIFIC = setOf(SmartScene.FOOD, SmartScene.PET, SmartScene.STAGE)

    /** Order wins ties: the more specific scene first. */
    private val PRIORITY: List<SmartScene> = listOf(
        SmartScene.SUNSET, SmartScene.FOOD, SmartScene.PET, SmartScene.SNOW_BEACH,
        SmartScene.STAGE, SmartScene.BUILDING, SmartScene.LANDSCAPE,
    )

    /** Why [classify] chose what it did, for the self-test report. */
    data class Verdict(val scene: SmartScene?, val score: Float, val why: String)

    fun classify(labels: List<SceneLabelHit>, faces: FaceHint): SmartScene? = explain(labels, faces).scene

    fun explain(labels: List<SceneLabelHit>, faces: FaceHint): Verdict {
        // Groups are handled by the group portrait mode; a close face is a portrait whatever else is seen.
        if (faces.count >= 3) return Verdict(null, 0f, "group of ${faces.count} faces")
        if (faces.count >= 1 && faces.largestWidth >= PORTRAIT_FACE) return Verdict(SmartScene.PORTRAIT, 1f, "close face")
        val hits = labels.map { it.text.lowercase() to it.confidence }
        val plain = hits.filter { it.first in PLAIN }.maxOfOrNull { it.second } ?: 0f
        val scored = mutableListOf<Pair<SmartScene, Float>>()
        val notes = mutableListOf<String>()
        for (scene in PRIORITY) {
            val rule = RULES.getValue(scene)
            val words = WORDS.getValue(scene)
            val mine = hits.filter { it.first in words }.sortedByDescending { it.second }
            val top = mine.firstOrNull() ?: continue
            val score = if (top.first in WEAK) top.second * WEAK_FACTOR else top.second
            if (score < rule.min) {
                val context = CONTEXT[scene].orEmpty()
                val second = (mine.drop(1) + hits.filter { it.first in context && it.first != top.first }).maxOfOrNull { it.second } ?: 0f
                val corroborated = top.first !in WEAK && score >= rule.min - CORROBORATE_MARGIN && second >= CORROBORATE_MIN
                if (!corroborated) {
                    notes += "${scene.title.lowercase()} ${top.first} ${pct(top.second)} below ${pct(rule.min)}"
                    continue
                }
                notes += "${scene.title.lowercase()} ${top.first} ${pct(top.second)} backed by a second label ${pct(second)}"
            }
            if (rule.needsSupport && score < rule.strong) {
                val backing = BACKING[scene].orEmpty()
                val support = mine.drop(1).any { it.second >= SUPPORT } || hits.any { it.first in backing && it.second >= SUPPORT }
                if (!support) {
                    notes += "${scene.title.lowercase()} ${top.first} ${pct(top.second)} with no second label"
                    continue
                }
                if (plain > score) {
                    notes += "${scene.title.lowercase()} ${top.first} ${pct(top.second)} out-voted by a plain surface ${pct(plain)}"
                    continue
                }
            }
            scored += scene to score
        }
        if (scored.isEmpty()) return Verdict(null, 0f, notes.joinToString("; ").ifEmpty { "no scene label" })
        // Earlier in PRIORITY wins unless a later scene is clearly surer.
        var best = scored.first()
        for (c in scored.drop(1)) if (c.second > best.second + TIE) best = c
        val rival = scored.filter { it.first != best.first && it.first in SPECIFIC && best.first in SPECIFIC }.maxOfOrNull { it.second }
        if (rival != null && best.second - rival < AMBIGUOUS) return Verdict(null, best.second, "two scenes nearly tied")
        return Verdict(best.first, best.second, "label ${pct(best.second)}")
    }

    private fun pct(v: Float) = "${(v * 100).toInt()}%"

    private const val TIE = 0.02f
    private const val AMBIGUOUS = 0.05f
}

/**
 * Decides when to show a scene suggestion, from one classification about every second.
 *
 * A scene must win three of the last four samples (about two seconds) before it shows, stays at least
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
        const val WINDOW = 4
        const val NEEDED = 3
    }
}
