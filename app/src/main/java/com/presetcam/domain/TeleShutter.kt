package com.presetcam.domain

/**
 * The slowest shutter auto exposure may use on a long lens when nobody set a limit. The phone's own
 * auto exposure picks the same shutter at 10x as at 1x: the phone run's 10x photo was 1/50 s at
 * 230 mm and came out soft from hand shake. Stock cameras on long lenses keep the shutter near
 * 1/(focal length × [OIS_CREDIT]) and raise ISO instead, since grain can be cleaned and blur can't.
 */
object TeleShutter {
    /** Shorter lenses keep auto exposure's own shutter. */
    const val FROM_FOCAL_MM: Float = 90f

    /** One stop of credit for optical stabilisation over the 1/focal-length rule. */
    const val OIS_CREDIT: Float = 0.5f

    /** Never asks for faster than this: past it the ISO cost outweighs the shake it saves. */
    const val FASTEST_NANOS: Long = 4_000_000L

    private const val NANOS_PER_SECOND = 1_000_000_000.0

    /**
     * The slowest shutter for auto exposure at [equivalentFocalMm] (35 mm terms), combined with the
     * user's own limit [userSlowestNanos] (0 = none): the stricter of the two, or 0 when neither applies.
     */
    fun slowestAutoNanos(equivalentFocalMm: Float, userSlowestNanos: Long, onTripod: Boolean = false): Long {
        val tele = if (onTripod || equivalentFocalMm < FROM_FOCAL_MM) {
            0L
        } else {
            (NANOS_PER_SECOND / (equivalentFocalMm * OIS_CREDIT)).toLong().coerceAtLeast(FASTEST_NANOS)
        }
        return when {
            tele == 0L -> userSlowestNanos
            userSlowestNanos <= 0L -> tele
            else -> minOf(tele, userSlowestNanos)
        }
    }
}
