import re
def sub(f,pairs):
    s=open(f).read()
    for a,b in pairs:
        assert s.count(a)==1,(f,s.count(a),a[:70]); s=s.replace(a,b)
    open(f,'w').write(s)
sub('RawDenoise.kt',[
("""        /**
         * The noise of [mosaic] (raw levels 0..1, before white balance): variance against level
         * from the green pair of each quad, binned by level, with a robust (median) spread per bin
         * so edges and texture count little, fitted to S·x + O.
         */
        fun of(mosaic: FloatArray, w: Int, h: Int, cfa: IntArray, profile: DoubleArray?): RawDenoise {
""","""        /**
         * The noise of [mosaic] (raw levels 0..1, before white balance): variance against level
         * from the green pair of each quad, binned by level, with a robust (median) spread per bin
         * so edges and texture count little, fitted to S·x + O.
         *
         * Hair, skin and leaves fill whole photos with texture, which the green pair can't tell from
         * noise: a selfie read twice its real noise and its detail was smoothed away. So the camera's
         * own [profile], lowered by the [effectiveFrames] averaged into the photo, is the ceiling
         * (plus [PROFILE_ROOM]); 0 frames turns the ceiling off.
         */
        fun of(mosaic: FloatArray, w: Int, h: Int, cfa: IntArray, profile: DoubleArray?, effectiveFrames: Double = 1.0): RawDenoise {
            val ceiling = profileModel(profile)?.takeIf { effectiveFrames > 0.0 }?.let { (s, o) ->
                val share = PROFILE_ROOM / max(1.0, effectiveFrames)
                s * share to o * share
            }
"""),
("if (fitS > 0.0 || fitO > MIN_O) return RawDenoise(fitS, fitO)",
"""if (fitS > 0.0 || fitO > MIN_O) {
                        if (ceiling == null) return RawDenoise(fitS, fitO)
                        return RawDenoise(min(fitS, ceiling.first), min(fitO, max(MIN_O, ceiling.second)))
                    }"""),
("""            val planes = (profile?.size ?: 0) / 2
            if (profile != null && planes > 0) {
                return RawDenoise((0 until planes).sumOf { profile[it * 2] } / planes, (0 until planes).sumOf { profile[it * 2 + 1] } / planes)
            }
            return RawDenoise(DEFAULT_S, DEFAULT_O)
        }
""","""            return profileModel(profile)?.let { (s, o) -> RawDenoise(s, o) } ?: RawDenoise(DEFAULT_S, DEFAULT_O)
        }

        /** The camera's NoiseProfile (pairs S, O per plane) averaged over its planes; null without a usable one. */
        private fun profileModel(profile: DoubleArray?): Pair<Double, Double>? {
            val planes = (profile?.size ?: 0) / 2
            if (profile == null || planes == 0) return null
            val s = (0 until planes).sumOf { profile[it * 2] } / planes
            val o = (0 until planes).sumOf { profile[it * 2 + 1] } / planes
            return (s to o).takeIf { s > 0.0 && o >= 0.0 }
        }

        /** How far above the camera's own noise model the measured noise may go. */
        private const val PROFILE_ROOM = 1.2
"""),
])
sub('RawDng.kt',[("""            val pos = base + i * RATIONAL_SIZE
            put32(out, pos, read32(out, pos) * scale)
        }
""","""            val pos = base + i * RATIONAL_SIZE
            val numerator = read32(out, pos).toLong() and MASK32
            val denominator = read32(out, pos + 4).toLong() and MASK32
            val scaled = numerator * scale
            if (scaled <= MASK32) {
                put32(out, pos, scaled.toInt())
            } else if (denominator > 0) {
                // Some cameras store the level as a huge fraction (4294967295 / 82138896): times 4 it
                // overflowed 32 bits, black came out wrong and the whole photo turned purple.
                put32(out, pos, (scaled.toDouble() / denominator * BLACK_DENOMINATOR).roundToLong().coerceIn(0, MASK32).toInt())
                put32(out, pos + 4, BLACK_DENOMINATOR)
            }
        }
""")])
sub('RawDevelop.kt',[
("""        val look: Float = RawLook.DEFAULT_AMOUNT,
    )""","""        val look: Float = RawLook.DEFAULT_AMOUNT,
        /**
         * How many frames' worth of light were averaged into the file ([RawMerge.Result.effectiveFrames];
         * 1 = a single RAW): the camera's noise model divided by it is the most noise the photo can
         * hold (see [RawDenoise.of]). 0 turns that ceiling off.
         */
        val effectiveFrames: Double = 1.0,
    )"""),
("RawDenoise.of(mosaic, w, h, colour.cfa, dng.noiseProfile) else null","RawDenoise.of(mosaic, w, h, colour.cfa, dng.noiseProfile, settings.effectiveFrames) else null"),
("(denoise?.sigma(MID_GREY) ?: RawDenoise.of(mosaic, w, h, colour.cfa, dng.noiseProfile).sigma(MID_GREY))","(denoise ?: RawDenoise.of(mosaic, w, h, colour.cfa, dng.noiseProfile, settings.effectiveFrames)).sigma(MID_GREY)"),
])
sub('RawMerge.kt',[("""    class Result(val bytes: ByteArray, val frames: Int, val meanWeight: Float, val scale: Int)
""","""    class Result(val bytes: ByteArray, val frames: Int, val meanWeight: Float, val scale: Int) {
        /** Frames' worth of light in the average: rejected motion and bad alignment count less. */
        val effectiveFrames: Double get() = 1.0 + (frames - 1) * meanWeight.toDouble()
    }
""")])
sub('RawLook.kt',[("""    private const val SKY_TO = 272.0
    private const val SKY_TURN = 32.0
""","""    private const val SKY_TO = 292.0
    private const val SKY_TURN = 24.0
"""),("""    /** Sky band: hues from [SKY_FROM] to [SKY_TO] degrees, turned by up to [SKY_TURN] at [SKY_PEAK]. */
""","""    /**
     * Sky band: hues from [SKY_FROM] to [SKY_TO] degrees, turned by up to [SKY_TURN] at [SKY_PEAK].
     * The band must be wide against the turn: ended at 272° with a 32° turn, every blue from 236° up
     * landed on the same shade and some swapped order, so a blue shirt and a violet one matched.
     */
""")])
