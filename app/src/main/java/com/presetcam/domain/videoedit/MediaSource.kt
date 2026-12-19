package com.presetcam.domain.videoedit

import kotlinx.serialization.Serializable

/** What a source file holds. A photo becomes a still clip that can be held for any length. */
@Serializable
enum class SourceKind { VIDEO, IMAGE, AUDIO }

/**
 * A file the project uses. Clips point at sources by [id]; the file itself is never changed.
 *
 * [durationUs] is the file's own length. For [SourceKind.IMAGE] it is ignored: a still can be
 * held for up to [MediaSource.MAX_IMAGE_DURATION_US].
 */
@Serializable
data class MediaSource(
    val id: String,
    val uri: String,
    val kind: SourceKind = SourceKind.VIDEO,
    val durationUs: Long,
    val hasAudio: Boolean = kind != SourceKind.IMAGE,
    val width: Int = 0,
    val height: Int = 0,
    val rotationDegrees: Int = 0,
    val frameRate: Float = 0f,
    /** HLG or PQ video. The exporter must keep it HDR or tone-map it. */
    val isHdr: Boolean = false,
    val mimeType: String? = null,
) {
    init {
        require(id.isNotBlank()) { "source id must not be blank" }
        require(durationUs >= 0) { "durationUs must not be negative" }
        require(rotationDegrees % 90 == 0) { "rotationDegrees must be a multiple of 90" }
    }

    val hasVideo: Boolean get() = kind != SourceKind.AUDIO

    /** Longest span a clip may take from this source. */
    val usableDurationUs: Long get() = if (kind == SourceKind.IMAGE) MAX_IMAGE_DURATION_US else durationUs

    /** Width and height as shown, after the rotation in the file is applied. */
    val displayWidth: Int get() = if (rotationDegrees % 180 == 0) width else height
    val displayHeight: Int get() = if (rotationDegrees % 180 == 0) height else width

    companion object {
        /** A photo clip may be held up to one minute. */
        const val MAX_IMAGE_DURATION_US: Long = 60L * Us.PER_SECOND

        /** Length a photo gets when it is first added. */
        const val DEFAULT_IMAGE_DURATION_US: Long = 3L * Us.PER_SECOND
    }
}
