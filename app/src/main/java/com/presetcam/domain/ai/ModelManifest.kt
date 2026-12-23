package com.presetcam.domain.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** What a downloadable model does. The app only runs tasks it knows how to feed. */
@Serializable
enum class ModelTask(val label: String, val scale: Int) {
    @SerialName("denoise")
    DENOISE("AI denoise", 1),

    @SerialName("super_resolution_2x")
    SUPER_RESOLUTION_2X("AI 2x detail", 2),

    @SerialName("super_resolution_4x")
    SUPER_RESOLUTION_4X("AI 4x detail", 4),

    /** Fills a masked area from its surroundings (object eraser). Input is RGB plus the mask. */
    @SerialName("inpaint")
    INPAINT("AI eraser", 1),

    /** People, hair, skin and clothes masks for the editor's AI areas. Listed in manifest-masks.json. */
    @SerialName("segment_people")
    SEGMENT_PEOPLE("People masks", 1),

    /** Sky, greenery, water and buildings masks for the editor's AI areas. Listed in manifest-masks.json. */
    @SerialName("segment_scene")
    SEGMENT_SCENE("Scene masks", 1),
}

/** The value range a model's RGB tensors use. */
@Serializable
enum class ValueRange {
    /** 0..1, the default. */
    @SerialName("unit")
    UNIT,

    /** -1..1, common for GAN generators. */
    @SerialName("signed")
    SIGNED,
}

/**
 * Licences PresetCam accepts for a model's code and weights. Every one allows commercial use.
 * Anything else (CC BY-NC, S-Lab, research-only, unknown) is refused when the manifest is read,
 * so a model like CodeFormer can never be downloaded even if someone lists it.
 */
enum class CommercialLicence(val spdx: String) {
    APACHE_2_0("Apache-2.0"),
    MIT("MIT"),
    BSD_2_CLAUSE("BSD-2-Clause"),
    BSD_3_CLAUSE("BSD-3-Clause"),
    ;

    companion object {
        fun of(spdx: String): CommercialLicence? = entries.firstOrNull { it.spdx.equals(spdx.trim(), ignoreCase = true) }
    }
}

/**
 * Licences that allow private, non-commercial use only (spec B-32). PresetCam is a personal
 * project, so these may be offered, but only when the person turns them on, and they are marked
 * "personal use" wherever the model is listed. Research-only or unknown terms are never accepted.
 */
enum class PersonalLicence(val spdx: String) {
    CC_BY_NC_4_0("CC-BY-NC-4.0"),
    CC_BY_NC_SA_4_0("CC-BY-NC-SA-4.0"),

    /** The S-Lab License 1.0 (CodeFormer and other NTU S-Lab models): non-commercial use. */
    S_LAB_1_0("LicenseRef-S-Lab-1.0"),
    ;

    companion object {
        fun of(spdx: String): PersonalLicence? = entries.firstOrNull { it.spdx.equals(spdx.trim(), ignoreCase = true) }
    }
}

/**
 * One model as the manifest describes it. The model takes a float32 tile of [tile]×[tile] RGB
 * (NHWC or NCHW, read from the file) in [range] and returns ([tile]·scale)² RGB in the same range.
 * An [ModelTask.INPAINT] model takes one more channel, the mask, first.
 *
 * @property id stable identifier, also the file name on the phone.
 * @property licence SPDX id of the weights' licence; checked against [CommercialLicence].
 * @property source upstream project the weights come from, shown in the app.
 * @property tile the model's fixed input size in pixels.
 * @property pad context pixels kept around each tile and thrown away after inference, so
 *   tile seams fall outside what is kept. Must be at least the model's receptive radius.
 * @property minRamMb total phone memory below which the model is not offered.
 * @property msPerTileGpu measured time for one tile on a phone GPU, for the time estimate.
 * @property range value range of the RGB tensors.
 * @property runtime the LiteRT runtime the file was load-checked with when it was published.
 */
@Serializable
data class ModelSpec(
    val id: String,
    val task: ModelTask,
    val name: String,
    val version: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val licence: String,
    val source: String,
    val tile: Int,
    val pad: Int,
    val minRamMb: Int,
    val msPerTileGpu: Int? = null,
    val range: ValueRange = ValueRange.UNIT,
    val runtime: String? = null,
)

@Serializable
data class ModelManifest(val schema: Int, val models: List<ModelSpec>)

/**
 * A model that passed every check, with its licence resolved: [licence] for a commercial licence,
 * or [personal] for a personal-use-only one (offered only when the person allowed those).
 */
data class AcceptedModel(val spec: ModelSpec, val licence: CommercialLicence?, val personal: PersonalLicence? = null) {
    val scale: Int get() = spec.task.scale

    /** True when the weights may only be used privately and non-commercially. */
    val personalUseOnly: Boolean get() = licence == null && personal != null

    /** The licence's SPDX id for display. */
    val licenceSpdx: String get() = licence?.spdx ?: personal?.spdx ?: spec.licence

    /** Pixels of each tile that are kept: the tile minus its padding on both sides. */
    val core: Int get() = spec.tile - 2 * spec.pad
}

data class RejectedModel(val id: String, val reason: String)

data class ManifestCheck(val accepted: List<AcceptedModel>, val rejected: List<RejectedModel>)

/**
 * Reads and checks the model manifest. Nothing in it is trusted: the licence must allow
 * commercial use, the file must come from an allowed https host, the checksum must be a full
 * SHA-256 and the size and tiling must be sane. A model that fails any check is left out with
 * its reason.
 */
object ModelManifestReader {
    /** Newest manifest schema this app reads. Schema 2 adds the eraser, [ValueRange] and runtime. */
    const val SCHEMA: Int = 2

    /** Oldest schema still read; its models are the same shape as before. */
    const val MIN_SCHEMA: Int = 1
    const val MAX_MODEL_BYTES: Long = 400L * 1024 * 1024
    private const val MIN_TILE = 64
    private const val MAX_TILE = 1024

    /** Hosts a model file may be downloaded from. GitHub release downloads redirect to the second. */
    val allowedHosts: Set<String> = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")

    private val json = Json { ignoreUnknownKeys = true }
    private val sha256Pattern = Regex("^[0-9a-f]{64}$")
    private val idPattern = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")

    /**
     * Reads the manifest one model at a time, so a model of a kind this version doesn't know
     * (a newer task, say) is left out on its own instead of making the whole list unreadable.
     */
    fun parse(text: String, allowPersonal: Boolean = false): ManifestCheck {
        fun invalid(why: String?) = ManifestCheck(emptyList(), listOf(RejectedModel("manifest", "Manifest is not valid: $why")))
        val root = runCatching { json.parseToJsonElement(text).jsonObject }.getOrElse { return invalid(it.message) }
        val schema = root["schema"]?.jsonPrimitive?.intOrNull ?: return invalid("no schema")
        val items = runCatching { root["models"]?.jsonArray ?: JsonArray(emptyList()) }.getOrElse { return invalid(it.message) }
        val specs = mutableListOf<ModelSpec>()
        val unreadable = mutableListOf<RejectedModel>()
        items.forEachIndexed { i, item ->
            runCatching { json.decodeFromJsonElement(ModelSpec.serializer(), item) }
                .onSuccess { specs += it }
                .onFailure {
                    val id = runCatching { item.jsonObject["id"]?.jsonPrimitive?.content }.getOrNull() ?: "model ${i + 1}"
                    unreadable += RejectedModel(id, "Not supported by this version of PresetCam")
                }
        }
        val checked = check(ModelManifest(schema, specs), allowPersonal)
        return checked.copy(rejected = checked.rejected + unreadable)
    }

    fun check(manifest: ModelManifest, allowPersonal: Boolean = false): ManifestCheck {
        if (manifest.schema !in MIN_SCHEMA..SCHEMA) {
            return ManifestCheck(emptyList(), listOf(RejectedModel("manifest", "Manifest schema ${manifest.schema} is not supported; update PresetCam")))
        }
        val accepted = mutableListOf<AcceptedModel>()
        val rejected = mutableListOf<RejectedModel>()
        val seen = mutableSetOf<String>()
        manifest.models.forEach { spec ->
            val reason = problem(spec, allowPersonal) ?: if (!seen.add(spec.id)) "Listed twice" else null
            val licence = CommercialLicence.of(spec.licence)
            val personal = if (allowPersonal && licence == null) PersonalLicence.of(spec.licence) else null
            if (reason == null && (licence != null || personal != null)) {
                accepted += AcceptedModel(spec, licence, personal)
            } else {
                rejected += RejectedModel(spec.id, reason ?: "Licence")
            }
        }
        return ManifestCheck(accepted, rejected)
    }

    /** Why [spec] cannot be used, or null when it can. */
    fun problem(spec: ModelSpec, allowPersonal: Boolean = false): String? = when {
        !idPattern.matches(spec.id) -> "Id must be 3 to 64 lower-case letters, digits, dots, dashes or underscores"
        CommercialLicence.of(spec.licence) == null && !(allowPersonal && PersonalLicence.of(spec.licence) != null) ->
            if (PersonalLicence.of(spec.licence) != null) {
                "Licence ${spec.licence} does not allow commercial use; turn on personal-use models to get it"
            } else {
                "Licence ${spec.licence} does not allow commercial use"
            }
        hostOf(spec.url)?.let { it in allowedHosts } != true -> "Download must be https from GitHub"
        !sha256Pattern.matches(spec.sha256) -> "Checksum must be a lower-case SHA-256"
        spec.sizeBytes <= 0 || spec.sizeBytes > MAX_MODEL_BYTES -> "Size ${spec.sizeBytes} bytes is out of range"
        spec.tile !in MIN_TILE..MAX_TILE -> "Tile ${spec.tile} px is out of range"
        spec.pad < 0 || spec.tile - 2 * spec.pad < MIN_TILE / 2 -> "Padding ${spec.pad} px leaves too little of each tile"
        spec.minRamMb < 0 -> "Memory requirement is negative"
        spec.task == ModelTask.INPAINT && spec.pad != 0 -> "The eraser model takes the whole tile, so its padding must be 0"
        else -> null
    }

    /** Lower-case host of an https URL without user info or port, or null. */
    fun hostOf(url: String): String? {
        if (!url.startsWith("https://")) return null
        val rest = url.removePrefix("https://")
        val authority = rest.substringBefore('/').substringBefore('?').substringBefore('#')
        if (authority.isEmpty() || '@' in authority || ':' in authority) return null
        return authority.lowercase()
    }
}
