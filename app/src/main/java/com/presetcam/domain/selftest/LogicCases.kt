package com.presetcam.domain.selftest

import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.Look
import com.presetcam.domain.PhoneTurn
import com.presetcam.domain.motion.MotionPhotoReader
import com.presetcam.domain.motion.MotionPhotoWriter
import com.presetcam.domain.settings.SettingsQuery
import com.presetcam.domain.stack.MultiFrame
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cases that check the app's own rules on plain numbers, with no camera: which way up a photo is
 * saved for each way the phone is held, the motion photo's video found again after saving, the
 * Settings search, and the Original preset being plain.
 */
object LogicCases {

    fun run(case: TestCase): CaseOutcome = when (case.params["check"]) {
        "orientation" -> orientation(case.params["quarter"]?.toIntOrNull())
        "flat" -> flat()
        "motion" -> motion()
        "search" -> search()
        "original" -> original()
        "track" -> case.params["speed"]?.toFloatOrNull()?.let { SmartCases.tracking(it, case.params["name"] ?: "Moving subject") }
            ?: SmartCases.trackingStill()
        "scene_timing" -> SmartCases.suggestionSteadiness()
        else -> CaseOutcome.skip("Unknown check", "The plan and the app disagree; update the app")
    }

    private const val G = 9.81f

    /** Gravity for a phone turned [quarter] degrees clockwise and leaning [fromFlat] degrees up from flat. */
    fun gravity(quarter: Int, fromFlat: Double, twist: Double = 0.0): FloatArray {
        val side = (G * sin(Math.toRadians(fromFlat))).toFloat()
        val z = (G * cos(Math.toRadians(fromFlat))).toFloat()
        val a = Math.toRadians(quarter + twist)
        // Upright: gravity reads +y; turned clockwise by a, the reading turns the other way.
        return floatArrayOf((-side * sin(a)).toFloat(), (side * cos(a)).toFloat(), z)
    }

    private fun orientation(quarter: Int?): CaseOutcome {
        val q = quarter ?: return CaseOutcome.skip("No quarter given", "")
        val problems = mutableListOf<String>()
        // Held upright, a little leaning, and leaning with a small twist; from each other quarter.
        val poses = listOf(85.0 to 0.0, 65.0 to 0.0, 70.0 to 15.0, 50.0 to 0.0)
        for (from in listOf(0, 90, 180, 270).filter { it != q }) {
            for ((lean, twist) in poses) {
                val v = gravity(q, lean, twist)
                val got = PhoneTurn.quarterFromGravity(v[0], v[1], v[2], from)
                if (got != q) problems += "Held at $q° (leaning $lean° from flat, twisted $twist°), coming from $from°: saved as $got°"
            }
        }
        val name = when (q) { 0 -> "upright"; 90 -> "turned right"; 180 -> "upside down"; else -> "turned left" }
        return CaseOutcome(
            if (problems.isEmpty()) {
                Judgement(CaseStatus.PASS, null, "Phone $name: every pose saves the photo at $q°", emptyList(), listOf("12 poses from the 3 other quarters"), mapOf("poses" to 12.0))
            } else {
                Judgement(CaseStatus.FAIL, Severity.P1, "Phone $name: ${problems.size} of 12 poses save the photo the wrong way", problems, emptyList(), mapOf("wrong" to problems.size.toDouble()))
            },
        )
    }

    private fun flat(): CaseOutcome {
        val problems = mutableListOf<String>()
        for (held in listOf(0, 90, 180, 270)) {
            // Pointing at the floor (screen up) or the ceiling (screen down), twisted any way.
            for (twist in 0 until 360 step 30) {
                for (lean in listOf(5.0, 20.0, 30.0)) {
                    val v = gravity(twist, lean)
                    val up = PhoneTurn.quarterFromGravity(v[0], v[1], v[2], held)
                    val down = PhoneTurn.quarterFromGravity(v[0], v[1], -v[2], held)
                    if (up != held) problems += "Held at $held°, then pointed down ($lean° from flat, twist $twist°): turned to $up°"
                    if (down != held) problems += "Held at $held°, then pointed up ($lean° from flat, twist $twist°): turned to $down°"
                }
            }
        }
        return CaseOutcome(
            if (problems.isEmpty()) {
                Judgement(CaseStatus.PASS, null, "Pointed at the floor or ceiling, the photo keeps the way the phone was last held", emptyList(), listOf("288 poses"), mapOf("poses" to 288.0))
            } else {
                Judgement(CaseStatus.FAIL, Severity.P1, "${problems.size} flat poses turn the photo", problems.take(10), emptyList(), mapOf("wrong" to problems.size.toDouble()))
            },
        )
    }

    private fun motion(): CaseOutcome {
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xDA.toByte(), 0, 4, 1, 2, 0xFF.toByte(), 0xD9.toByte())
        val video = ByteArray(4096).also { b -> b[3] = 24; "ftyp".forEachIndexed { i, c -> b[4 + i] = c.code.toByte() } }
        val started = System.nanoTime()
        val file = MotionPhotoWriter.write(jpeg, video, 750_000L)
        val clip = MotionPhotoReader.find(file)
        val ms = (System.nanoTime() - started) / 1_000_000L
        val ok = clip != null && clip.length == video.size && file.copyOfRange(clip.start, clip.end).contentEquals(video) && clip.photoTimeUs == 750_000L
        return CaseOutcome(
            if (ok) {
                Judgement(CaseStatus.PASS, null, "A motion photo's video and key-frame time are found again after saving", emptyList(), listOf("Google Motion Photo format 1"), emptyMap())
            } else {
                Judgement(CaseStatus.FAIL, Severity.P1, "The motion photo's video could not be found again", listOf("Found: $clip"), emptyList(), emptyMap())
            },
            timingsMs = mapOf("write_and_read" to ms),
        )
    }

    private fun search(): CaseOutcome {
        val checks = listOf(
            Triple("motion", arrayOf("Motion photos", "Saves 1.5 seconds of video", "Shooting"), true),
            Triple("HDR video", arrayOf("Video HDR", "10-bit", "Video"), true),
            Triple("noise minimal", arrayOf("Noise reduction", "Adaptive", "Adaptive Minimal Fast"), true),
            Triple("sound", arrayOf("Sharpening", "Off", "Camera Assistant"), false),
        )
        val wrong = checks.filter { (q, texts, want) -> SettingsQuery.matches(q, *texts) != want }.map { "\"${it.first}\" ${if (it.third) "missed" else "wrongly found"} ${it.second[0]}" }
        return CaseOutcome(
            if (wrong.isEmpty()) Judgement(CaseStatus.PASS, null, "Settings search finds rows by title, summary, group and choices", emptyList(), emptyList(), emptyMap())
            else Judgement(CaseStatus.FAIL, Severity.P2, "Settings search is wrong for ${wrong.size} queries", wrong, emptyList(), emptyMap()),
        )
    }

    private fun original(): CaseOutcome {
        val p = DefaultPresets.ORIGINAL
        val problems = buildList {
            if (DefaultPresets.ALL.firstOrNull()?.id != p.id) add("Original is not first on the ring")
            if (p.look != Look.NONE) add("It has a look: ${p.look}")
            if (!p.filter.isIdentity) add("It has a filter")
            if (!p.retouch.isNoOp) add("It retouches skin")
            if (p.multiFrame != MultiFrame.OFF) add("It merges frames: ${p.multiFrame}")
        }
        return CaseOutcome(
            if (problems.isEmpty()) Judgement(CaseStatus.PASS, null, "Original is first and plain: no look, filter, retouch or merge", emptyList(), emptyList(), emptyMap())
            else Judgement(CaseStatus.FAIL, Severity.P1, "Original is not a plain camera", problems, emptyList(), emptyMap()),
        )
    }
}
