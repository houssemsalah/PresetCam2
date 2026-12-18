package com.presetcam.domain.ai

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** What a downloadable model does. The app only runs tasks it knows how to feed. */
@Serializable
enum class ModelTask(val label: String, val scale: Int) {
    @SerialName("denoise")
    DENOISE("AI denoise", 1),

    @SerialName("super_resolution_2x")
    SUPER_RESOLUTION_2X("AI 2x detail", 2),

    @SerialName("super_resolution_4x")
    SUPER_RESOLUTION_4X("AI 4x detail", 4),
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
 * One model as the manifest describes it. The model takes a float32 NHWC tile of
 * [tile]×[tile]×3 RGB in 0..1 and returns ([tile]·scale)² × 3 in 0..1.
 *
 * @property id stable identifier, also the file name on the phone.
 * @property licence SPDX id of the weights' licence; checked against [CommercialLicence].
 * @property source upstream project the weights come from, shown in the app.
 * @property tile the model's fixed input size in pixels.
 * @property pad context pixels kept around each tile and thrown away after inference, so
 *   tile seams fall outside what is kept. Must be at least the model's receptive radius.
 * @property minRamMb total phone memory below which the model is not offered.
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
)

@Serializable
data class ModelManifest(val schema: Int, val models: List<ModelSpec>)

/** A model that passed every check, with its licence resolved. */
data class AcceptedModel(val spec: ModelSpec, val licence: CommercialLicence) {
    val scale: Int get() = spec.task.scale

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
    const val SCHEMA: Int = 1
    const val MAX_MODEL_BYTES: Long = 400L * 1024 * 1024
    private const val MIN_TILE = 64
    private const val MAX_TILE = 1024

    /** Hosts a model file may be downloaded from. GitHub release downloads redirect to the second. */
    val allowedHosts: Set<String> = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")

    private val json = Json { ignoreUnknownKeys = true }
    private val sha256Pattern = Regex("^[0-9a-f]{64}$")
    private val idPattern = Regex("^[a-z0-9][a-z0-9._-]{2,63}$")

    fun parse(text: String): ManifestCheck {
        val manifest = runCatching { json.decodeFromString(ModelManifest.serializer(), text) }
            .getOrElse { return ManifestCheck(emptyList(), listOf(RejectedModel("manifest", "Manifest is not valid: ${it.message}"))) }
        return check(manifest)
    }

    fun check(manifest: ModelManifest): ManifestCheck {
        if (manifest.schema != SCHEMA) {
            return ManifestCheck(emptyList(), listOf(RejectedModel("manifest", "Manifest schema ${manifest.schema} is not supported; update PresetCam")))
        }
        val accepted = mutableListOf<AcceptedModel>()
        val rejected = mutableListOf<RejectedModel>()
        val seen = mutableSetOf<String>()
        manifest.models.forEach { spec ->
            val reason = problem(spec) ?: if (!seen.add(spec.id)) "Listed twice" else null
            val licence = CommercialLicence.of(spec.licence)
            if (reason == null && licence != null) accepted += AcceptedModel(spec, licence) else rejected += RejectedModel(spec.id, reason ?: "Licence")
        }
        return ManifestCheck(accepted, rejected)
    }

    /** Why [spec] cannot be used, or null when it can. */
    fun problem(spec: ModelSpec): String? = when {
        !idPattern.matches(spec.id) -> "Id must be 3 to 64 lower-case letters, digits, dots, dashes or underscores"
        CommercialLicence.of(spec.licence) == null -> "Licence ${spec.licence} does not allow commercial use"
        hostOf(spec.url)?.let { it in allowedHosts } != true -> "Download must be https from GitHub"
        !sha256Pattern.matches(spec.sha256) -> "Checksum must be a lower-case SHA-256"
        spec.sizeBytes <= 0 || spec.sizeBytes > MAX_MODEL_BYTES -> "Size ${spec.sizeBytes} bytes is out of range"
        spec.tile !in MIN_TILE..MAX_TILE -> "Tile ${spec.tile} px is out of range"
        spec.pad < 0 || spec.tile - 2 * spec.pad < MIN_TILE / 2 -> "Padding ${spec.pad} px leaves too little of each tile"
        spec.minRamMb < 0 -> "Memory requirement is negative"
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
