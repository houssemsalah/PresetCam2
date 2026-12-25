package com.presetcam.domain.videoedit

import kotlin.math.max
import kotlin.math.min

/**
 * The video editor's Detail tools (R 1.23.17): sharpen, vignette and grain. They need each pixel's
 * neighbours or its place in the frame, which a 3D LUT can't hold, so they run as one small
 * fragment shader after the LUT. [GLSL] is shared word for word by the editor's preview and the
 * saved video's Media3 effect, so what plays in the editor is what gets saved.
 *
 * The amounts follow the photo editor: the vignette is the same falloff and the same stops at the
 * slider's ends, the grain is the viewfinder's film grain, sized against the frame's short side.
 */
object VideoFinish {
    /** Grain cells across the frame's short side, the viewfinder's grain size. */
    const val GRAIN_CELLS_SHORT_SIDE: Float = 900f

    /** Sharpen at 100: the detail (pixel minus its neighbours' average) is added this many times over. */
    const val SHARPEN_MAX: Float = 1.6f

    /** Largest change sharpening makes to one pixel, so edges get crisper without white or black rims. */
    const val SHARPEN_LIMIT: Float = 0.08f

    /** Vignette at -100 darkens the corners by this many stops, as the photo editor's does. */
    const val VIGNETTE_DARK_STOPS: Float = 1.6f

    /** Vignette at +100 lightens the corners by this many stops. */
    const val VIGNETTE_LIGHT_STOPS: Float = 1.0f

    /** Grain at 100: the noise's peak change in display brightness, in the midtones. */
    const val GRAIN_MAX: Float = 0.2f

    /** The four shader values for [grade]; all zero when no Detail tool is on. */
    data class Uniforms(val sharpen: Float, val vignetteStops: Float, val grain: Float) {
        val active: Boolean get() = sharpen > 0f || vignetteStops != 0f || grain > 0f

        companion object {
            val OFF = Uniforms(0f, 0f, 0f)
        }
    }

    fun uniforms(grade: VideoGrade): Uniforms {
        val g = grade.normalized()
        if (!g.detailOn) return Uniforms.OFF
        val stops = g.vignette * if (g.vignette < 0f) VIGNETTE_DARK_STOPS else VIGNETTE_LIGHT_STOPS
        return Uniforms(g.sharpen * SHARPEN_MAX, stops, g.grain * GRAIN_MAX)
    }

    /** Grain cell counts across and down a frame of [width] x [height]. */
    fun grainCells(width: Int, height: Int): Pair<Float, Float> {
        val short = max(1, min(width, height)).toFloat()
        return GRAIN_CELLS_SHORT_SIDE * width / short to GRAIN_CELLS_SHORT_SIDE * height / short
    }

    /**
     * A new grain pattern for each frame, from the frame's time, kept small so the shader's float
     * maths stays exact. Frames 1/30 s apart get different seeds; the pattern repeats after 97.
     */
    fun seed(presentationTimeUs: Long): Float = (((presentationTimeUs / FRAME_US) % 97L + 97L) % 97L).toFloat()

    private const val FRAME_US = 33_333L

    /**
     * GLSL ES 1.0. Declares the uniforms `uVfSharpen`, `uVfVignette` (stops), `uVfGrain` and
     * `uVfCells` and the function `videoFinish(colour, neighbours' average, position 0..1, seed)`.
     * The caller samples the four neighbours one pixel away and passes their average.
     */
    const val GLSL: String = """
uniform float uVfSharpen;
uniform float uVfVignette;
uniform float uVfGrain;
uniform vec2 uVfCells;
float vfHash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}
float vfNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(vfHash(i), vfHash(i + vec2(1.0, 0.0)), u.x), mix(vfHash(i + vec2(0.0, 1.0)), vfHash(i + vec2(1.0, 1.0)), u.x), u.y);
}
vec3 videoFinish(vec3 c, vec3 around, vec2 o, float seed) {
    vec3 L = vec3(0.2126, 0.7152, 0.0722);
    if (uVfSharpen > 0.0) {
        // Luminance detail only, so colour edges don't fringe; detail below the noise floor is
        // left alone so flat walls and skies don't turn into grit.
        float d = dot(c - around, L);
        float gate = smoothstep(0.004, 0.014, abs(d));
        d = clamp(d * uVfSharpen * gate, -0.08, 0.08);
        c = clamp(c + vec3(d), 0.0, 1.0);
    }
    if (uVfVignette != 0.0) {
        // The photo editor's falloff: untouched in the middle, full at the corners, in linear light.
        vec2 dd = (o - 0.5) * 2.0;
        float r = sqrt(dot(dd, dd) * 0.5);
        float f = pow(smoothstep(0.32, 1.05, r), 1.4);
        vec3 lin = pow(max(c, 0.0), vec3(2.2)) * exp2(uVfVignette * f);
        c = pow(clamp(lin, 0.0, 1.0), vec3(1.0 / 2.2));
    }
    if (uVfGrain > 0.0) {
        // Film grain: clumped value noise plus a finer octave, the same on R, G and B, strongest
        // in the midtones and barely there in deep shadow and highlight.
        float luma = dot(c, L);
        vec2 p = o * uVfCells + vec2(seed * 37.0, seed * 59.0);
        float n = (vfNoise(p) - 0.5) * 1.4 + (vfHash(floor(p * 2.3) + seed) - 0.5) * 0.6;
        float mid = 1.0 - pow(abs(2.0 * luma - 1.0), 2.0);
        c = clamp(c + vec3(n * uVfGrain * (0.25 + 0.75 * mid)), 0.0, 1.0);
    }
    return c;
}
"""
}
