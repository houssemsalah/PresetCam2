package com.presetcam.domain.selftest

import com.presetcam.domain.storage.StorageNote
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull
import java.util.Locale

/** When the camera is taken away in an interrupt case. */
enum class Interrupt(val label: String) {
    PREVIEW("while the viewfinder runs"),
    PHOTO("while a photo is saving"),
    VIDEO("while a video records"),
}

/** What happened in an interrupt case. [backMs] is null when the camera never came back. */
data class InterruptShot(
    val backMs: Long? = null,
    /** Whether what was in progress was kept (a photo saved, a clip finished), when that can be told. */
    val keptDuring: Boolean? = null,
    /** What the app said about the interrupted photo or clip. */
    val duringNote: String? = null,
    /** The photo taken once the camera was back. */
    val after: PhotoShot? = null,
    val error: String? = null,
    val timings: Map<String, Long> = emptyMap(),
)

/** One settings store written, closed and opened again, as JSON so the fields can be compared. */
data class RoundTrip(val written: JsonObject?, val read: JsonObject?, val error: String? = null)

/** What opening a damaged settings file did: [opened] is false when it threw instead of starting fresh. */
data class DamagedOpen(val opened: Boolean, val error: String? = null)

/** The settings stores, written to throwaway copies so the person's own settings are never touched. */
interface SettingsProbe {
    val stores: List<String>
    suspend fun roundTrip(store: String): RoundTrip
    suspend fun damaged(store: String): DamagedOpen
}

/** Storage facts for the storage cases. */
interface StorageProbe {
    fun freeBytes(): Long?
    /** The app's own temporary files (cache), in bytes. */
    fun tempBytes(): Long?
    fun bytesPerPhoto(): Long
    /** What the app says when a recording ends with recorder error [code]. */
    fun recordingMessage(code: Int, saved: Boolean): String?
}

/** Changes every field of a settings object and lists the fields that differ between two of them. */
object JsonTweak {
    /** Every boolean flipped, every number moved; strings (often enum names) and lists stay. Returns the object and how many fields changed. */
    fun changeEvery(obj: JsonObject): Pair<JsonObject, Int> {
        var changed = 0
        fun tweak(e: JsonElement): JsonElement = when (e) {
            is JsonObject -> JsonObject(e.mapValues { (_, v) -> tweak(v) })
            is JsonPrimitive -> when {
                e.isString -> e
                e.booleanOrNull != null -> { changed++; JsonPrimitive(!e.booleanOrNull!!) }
                e.longOrNull != null -> { changed++; JsonPrimitive(e.longOrNull!! + 1) }
                e.doubleOrNull != null -> { changed++; val d = e.doubleOrNull!!; JsonPrimitive(if (d > 0.6) d - 0.25 else d + 0.25) }
                else -> e
            }
            else -> e
        }
        return (tweak(obj) as JsonObject) to changed
    }

    /** The paths of the fields whose values differ. */
    fun differences(a: JsonObject, b: JsonObject): List<String> {
        val out = mutableListOf<String>()
        fun same(x: JsonElement?, y: JsonElement?): Boolean {
            if (x is JsonPrimitive && y is JsonPrimitive && !x.isString && !y.isString) {
                val dx = x.doubleOrNull
                val dy = y.doubleOrNull
                if (dx != null && dy != null) return kotlin.math.abs(dx - dy) < 1e-4
            }
            return x == y
        }
        fun walk(path: String, x: JsonElement?, y: JsonElement?) {
            if (x is JsonObject && y is JsonObject) {
                (x.keys + y.keys).forEach { k -> walk(if (path.isEmpty()) k else "$path.$k", x[k], y[k]) }
            } else if (!same(x ?: JsonNull, y ?: JsonNull)) {
                out += path
            }
        }
        walk("", a, b)
        return out
    }

    fun leafCount(e: JsonElement): Int = when (e) {
        is JsonObject -> e.values.sumOf { leafCount(it) }
        is JsonArray -> 1
        else -> 1
    }
}

/** Settings after a restart, interrupts and storage almost full. */
object RobustCases {
    suspend fun run(case: TestCase, host: CameraHost?, settings: SettingsProbe?, storage: StorageProbe?): CaseOutcome = when (case.exec) {
        CaseExec.ROBUST_SETTINGS -> settings?.let { settingsCase(case, it) } ?: skip("The settings stores are not open")
        CaseExec.ROBUST_DAMAGED -> settings?.let { damagedCase(case, it) } ?: skip("The settings stores are not open")
        CaseExec.ROBUST_INTERRUPT -> host?.let { interruptCase(case, it) } ?: CaseOutcome(
            Judgement(CaseStatus.SKIP, null, "The camera screen is not open", emptyList(), listOf("Keep PresetCam on the camera while the test runs"), mapOf(CameraCases.UNREACHABLE to 1.0)),
        )
        CaseExec.ROBUST_STORAGE -> storage?.let { storageCase(case, it) } ?: skip("Storage can't be read")
        else -> skip("Not a robustness case")
    }

    private fun skip(why: String) = CaseOutcome(Judgement(CaseStatus.SKIP, null, why, emptyList(), emptyList(), emptyMap()))

    // --- Settings ----------------------------------------------------------------------------------

    private suspend fun settingsCase(case: TestCase, probe: SettingsProbe): CaseOutcome {
        val store = case.params.getValue("store")
        val trip = probe.roundTrip(store)
        return CaseOutcome(judgeTrip(case.params["label"] ?: store, trip, case.severity))
    }

    fun judgeTrip(what: String, trip: RoundTrip, sev: Severity): Judgement {
        val written = trip.written
        val read = trip.read
        if (trip.error != null || written == null || read == null) {
            return Judgement(CaseStatus.FAIL, sev, "$what: ${trip.error ?: "nothing came back after reopening"}", listOf(trip.error ?: "The settings were lost when the app restarted"), emptyList(), emptyMap())
        }
        val fields = JsonTweak.leafCount(written)
        val lost = JsonTweak.differences(written, read)
        val metrics = mapOf("fields" to fields.toDouble(), "lost" to lost.size.toDouble())
        return if (lost.isEmpty()) {
            Judgement(CaseStatus.PASS, null, "$what: all $fields settings came back after a restart", emptyList(), emptyList(), metrics)
        } else {
            val shown = lost.take(MAX_LISTED).joinToString(", ") + if (lost.size > MAX_LISTED) " and ${lost.size - MAX_LISTED} more" else ""
            Judgement(CaseStatus.FAIL, sev, "$what: ${lost.size} of $fields settings changed after a restart", listOf("Not kept: $shown"), emptyList(), metrics)
        }
    }

    private suspend fun damagedCase(case: TestCase, probe: SettingsProbe): CaseOutcome {
        val bad = probe.stores.mapNotNull { s -> probe.damaged(s).takeIf { !it.opened }?.let { s to it.error } }
        val n = probe.stores.size
        val j = if (bad.isEmpty()) {
            Judgement(CaseStatus.PASS, null, "All $n settings files start fresh when damaged", emptyList(), emptyList(), mapOf("stores" to n.toDouble()))
        } else {
            Judgement(
                CaseStatus.FAIL, case.severity, "${bad.size} of $n damaged settings files stop the app reading them",
                bad.map { (s, e) -> "$s: ${e ?: "could not be read"}" }, listOf("A damaged file should be replaced by defaults, not stop the app"), mapOf("stores" to n.toDouble(), "failed" to bad.size.toDouble()),
            )
        }
        return CaseOutcome(j)
    }

    // --- Interrupts --------------------------------------------------------------------------------

    private suspend fun interruptCase(case: TestCase, host: CameraHost): CaseOutcome {
        if (!host.awaitReady(CameraCases.READY_MS)) {
            return CaseOutcome(Judgement(CaseStatus.SKIP, null, "The camera was not ready", emptyList(), listOf("Open the camera and try again"), mapOf(CameraCases.UNREACHABLE to 1.0)))
        }
        val during = Interrupt.valueOf(case.params.getValue("during"))
        return judgeInterrupt(during, host.interrupt(during), case.severity)
    }

    fun judgeInterrupt(during: Interrupt, shot: InterruptShot, sev: Severity): CaseOutcome {
        val problems = mutableListOf<String>()
        val remarks = mutableListOf<String>()
        val metrics = linkedMapOf<String, Double>()
        var status = CaseStatus.PASS
        fun worse(s: CaseStatus) { if (s.ordinal > status.ordinal) status = s }
        shot.error?.let { problems += it; worse(CaseStatus.FAIL) }
        val back = shot.backMs
        if (back == null) {
            if (shot.error == null) problems += "The camera did not come back after it was taken away"
            worse(CaseStatus.FAIL)
        } else {
            metrics["back_ms"] = back.toDouble()
            if (back > BACK_SLOW_MS) { problems += "The camera took $back ms to come back (aim under $BACK_AIM_MS ms)"; worse(CaseStatus.WARN) }
        }
        when (shot.keptDuring) {
            true -> remarks += when (during) { Interrupt.PHOTO -> "The photo being saved was kept"; Interrupt.VIDEO -> "The clip recorded so far was kept"; else -> "Nothing was lost" }
            false -> if (shot.duringNote.isNullOrBlank()) {
                problems += "What was in progress was lost and the app said nothing"
                worse(CaseStatus.FAIL)
            } else {
                remarks += "Lost, and the app said: ${shot.duringNote}"
                worse(CaseStatus.WARN)
            }
            null -> Unit
        }
        shot.duringNote?.takeIf { shot.keptDuring != false }?.let { remarks += "The app said: $it" }
        val after = shot.after
        when {
            after == null -> if (back != null) { problems += "No photo was tried after the camera came back"; worse(CaseStatus.WARN) }
            !after.saved -> { problems += "The first photo after the interrupt failed: ${after.error ?: "no answer"}"; worse(CaseStatus.FAIL) }
            else -> after.timings["shutter_to_saved"]?.let { metrics["after_shutter_to_saved_ms"] = it.toDouble() }
        }
        if (after?.unbound == true || (back == null && shot.error == null)) metrics[CameraCases.UNREACHABLE] = 1.0
        val actual = buildString {
            append("Camera taken away ${during.label}: ")
            append(if (back != null) "back in $back ms" else "never came back")
            if (after != null) append(if (after.saved) ", next photo saved" else ", next photo failed")
        }
        val severity = when (status) { CaseStatus.PASS -> null; CaseStatus.WARN -> Severity.P2; else -> sev }
        return CaseOutcome(Judgement(status, severity, actual, problems, remarks, metrics), shot.timings + (after?.timings.orEmpty().mapKeys { "after_${it.key}" }))
    }

    // --- Storage -----------------------------------------------------------------------------------

    private fun storageCase(case: TestCase, probe: StorageProbe): CaseOutcome = CaseOutcome(
        when (case.params.getValue("check")) {
            "free" -> free(probe, case.severity)
            "temp" -> temp(probe)
            "notes" -> notes(probe, case.severity)
            "recording" -> recording(probe, case.severity)
            else -> Judgement(CaseStatus.SKIP, null, "Unknown storage check", emptyList(), emptyList(), emptyMap())
        },
    )

    private fun gb(bytes: Long): String = "%.1f GB".format(Locale.US, bytes / GB)

    private fun free(probe: StorageProbe, sev: Severity): Judgement {
        val free = probe.freeBytes() ?: return Judgement(CaseStatus.SKIP, null, "Free space can't be read", emptyList(), emptyList(), emptyMap())
        val photos = free / probe.bytesPerPhoto().coerceAtLeast(1)
        val m = mapOf("free_gb" to free / GB, "photos_left" to photos.toDouble())
        return when {
            free < LOW_BYTES -> Judgement(CaseStatus.WARN, Severity.P2, "${gb(free)} free, about $photos photos", listOf("Space is low: photos and long videos may not save"), listOf("This is the phone's storage, not a fault in the app"), m)
            else -> Judgement(CaseStatus.PASS, null, "${gb(free)} free, about $photos photos", emptyList(), emptyList(), m)
        }
    }

    private fun temp(probe: StorageProbe): Judgement {
        val bytes = probe.tempBytes() ?: return Judgement(CaseStatus.SKIP, null, "The app's temporary files can't be measured", emptyList(), emptyList(), emptyMap())
        val mb = bytes / MB
        val m = mapOf("temp_mb" to mb)
        val actual = "%.0f MB of temporary files".format(Locale.US, mb)
        return when {
            bytes > TEMP_FAIL_BYTES -> Judgement(CaseStatus.FAIL, Severity.P2, actual, listOf("Temporary files are taking more than 2 GB"), listOf("They should be cleared after each edit or export"), m)
            bytes > TEMP_WARN_BYTES -> Judgement(CaseStatus.WARN, Severity.P3, actual, listOf("Temporary files are over 500 MB"), emptyList(), m)
            else -> Judgement(CaseStatus.PASS, null, actual, emptyList(), emptyList(), m)
        }
    }

    /** The viewfinder note at low, very low and no space, for photos and video. */
    private fun notes(probe: StorageProbe, sev: Severity): Judgement {
        val per = probe.bytesPerPhoto().coerceAtLeast(1)
        val problems = mutableListOf<String>()
        val seen = mutableListOf<String>()
        for (free in listOf(400L * 1024 * 1024, 40L * 1024 * 1024, 0L)) {
            val photo = StorageNote.text(free, free / per, low = free < LOW_BYTES, video = false, overlay = false)
            val video = StorageNote.text(free, free / per, low = free < LOW_BYTES, video = true, overlay = false)
            if (photo == null) problems += "No note in photo mode with ${gb(free)} free"
            if (video == null) problems += "No note in video mode with ${gb(free)} free"
            else if (!video.contains("stop", ignoreCase = true)) problems += "The video note at ${gb(free)} doesn't say a recording may stop"
            photo?.let { seen += it }
        }
        val plenty = StorageNote.text(20L * 1024 * 1024 * 1024, 4000, low = false, video = false, overlay = false)
        if (plenty != null) problems += "A note shows even with plenty of space"
        val actual = if (problems.isEmpty()) "The free-space note shows at low space: ${seen.first()}" else "${problems.size} problems with the free-space note"
        return Judgement(if (problems.isEmpty()) CaseStatus.PASS else CaseStatus.FAIL, if (problems.isEmpty()) null else sev, actual, problems, emptyList(), emptyMap())
    }

    /** A recording that fills the phone: the person is told, and told whether the clip was kept. */
    private fun recording(probe: StorageProbe, sev: Severity): Judgement {
        val kept = probe.recordingMessage(STORAGE_FULL, saved = true)
        val lost = probe.recordingMessage(STORAGE_FULL, saved = false)
        val problems = mutableListOf<String>()
        if (kept == null || !kept.contains("full", true) || !kept.contains("saved", true)) problems += "When storage fills, the message doesn't say the clip was saved"
        if (lost == null || !lost.contains("full", true) || !lost.contains("not saved", true)) problems += "When storage fills and the clip is lost, the message doesn't say so"
        val actual = if (problems.isEmpty()) "Storage full while recording says: \"$kept\"" else "The storage-full message is unclear"
        return Judgement(if (problems.isEmpty()) CaseStatus.PASS else CaseStatus.FAIL, if (problems.isEmpty()) null else sev, actual, problems, listOfNotNull(lost?.let { "If the clip is lost: \"$it\"" }), emptyMap())
    }

    private const val MAX_LISTED = 8
    private const val BACK_AIM_MS = 1_500L
    private const val BACK_SLOW_MS = 3_000L
    private const val GB = 1024.0 * 1024 * 1024
    private const val MB = 1024.0 * 1024
    private const val LOW_BYTES = 500L * 1024 * 1024
    private const val TEMP_WARN_BYTES = 500L * 1024 * 1024
    private const val TEMP_FAIL_BYTES = 2L * 1024 * 1024 * 1024
    /** CameraX's VideoRecordEvent.Finalize.ERROR_INSUFFICIENT_STORAGE. */
    private const val STORAGE_FULL = 3
}
