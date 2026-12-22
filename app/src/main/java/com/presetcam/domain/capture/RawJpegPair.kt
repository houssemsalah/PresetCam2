package com.presetcam.domain.capture

/**
 * The two reports of one RAW + JPEG capture. CameraX reports once per file, each either a saved
 * file or an error, in either order.
 *
 * Some cameras list RAW but cannot write its DNG (Android's emulator: DngCreator rejects it for a
 * missing BaselineExposure tag). Then one report is an error and the other a saved JPEG. That
 * photo is kept as [Result.Partial], not thrown away as failed while its JPEG sits in the gallery
 * unfinished. [U] is the saved file's id (a content Uri in the app).
 */
class RawJpegPair<U : Any> {
    private val saved = mutableListOf<U>()
    private var successes = 0
    private var error: String? = null

    /** Reports received so far. */
    var reports: Int = 0
        private set

    /** A file was written; [uri] is null when CameraX did not say where. */
    fun saved(uri: U?) {
        reports += 1
        successes += 1
        if (uri != null) saved += uri
    }

    /** A file could not be written. The first error is the one reported. */
    fun failed(message: String) {
        reports += 1
        if (error == null) error = message
    }

    /** Both reports are in. */
    val complete: Boolean get() = reports >= EXPECTED_REPORTS

    /** The outcome: when [complete], or when the second report never came. */
    fun result(): Result<U> = when {
        error == null && successes >= EXPECTED_REPORTS -> Result.Saved(saved.toList())
        saved.isEmpty() -> Result.Failed(error ?: "The camera did not finish the photo")
        else -> Result.Partial(saved.toList(), error)
    }

    sealed interface Result<U> {
        /** Both files were written. */
        data class Saved<U>(val uris: List<U>) : Result<U>

        /** One file was written; the other failed ([error]) or never reported (null). */
        data class Partial<U>(val uris: List<U>, val error: String?) : Result<U>

        /** Nothing was written. */
        data class Failed<U>(val message: String) : Result<U>
    }

    companion object {
        /** One report per file: the DNG and the JPEG. */
        const val EXPECTED_REPORTS = 2
    }
}
