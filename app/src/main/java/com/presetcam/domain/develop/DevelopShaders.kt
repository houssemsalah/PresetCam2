package com.presetcam.domain.develop

import com.presetcam.domain.edit.Adjust
import com.presetcam.domain.edit.ColorMath
import java.util.Locale

/** One uniform value for a develop shader. [values] holds 1 to 4 numbers, or a whole array. */
class GlUniform(val name: String, val kind: Kind, val floats: FloatArray = FLOATS, val ints: IntArray = INTS) {
    enum class Kind { FLOAT, VEC2, VEC3, FLOAT_ARRAY, INT, IVEC2 }

    private companion object {
        val FLOATS = FloatArray(0)
        val INTS = IntArray(0)
    }
}

/**
 * GLSL ES 3.00 sources for the GPU develop engine, and the uniform values that drive them.
 * Every pass is a copy of the Kotlin reference ([DevelopCpu], [DevelopKernel]): same order,
 * same constants (written in from the Kotlin ones, so they can't drift), same edge handling.
 *
 * Passes, all on images in pixel coordinates (row 0 is the top row of the image):
 * 0. [DEBLOCK_H], [DEBLOCK_V] (Dehaze at full size on a JPEG with a block grid only): [Deblock]'s
 *    smoothing of block steps, in encoded colour; passes 1 and 2 then read its result.
 * 1. [NOISE_H]: horizontal edge-aware noise filter on encoded luma and colour difference.
 * 2. [NOISE_V_DECODE] (or [DECODE] when noise reduction is off): vertical filter, blend with the
 *    original, decode to linear light; alpha holds perceptual luminance.
 * 3. [BLUR_H], [BLUR_V]: the texture and sharpening blurs of perceptual luminance (R and G).
 *    [BLUR_RGB_H], [BLUR_RGB_V] (Dehaze only): the linear colour blurred to Dehaze's base scale.
 * 4. [MAIN]: [DevelopKernel] per pixel, rounded to 8 bits with dither.
 *
 * Passes 1 to 3 only depend on [DevelopUniforms.detailKey], so moving a tone or colour slider
 * only runs pass 4.
 */
object DevelopShaders {
    const val VERTEX: String = """#version 300 es
void main() {
    vec2 p = vec2(float((gl_VertexID << 1) & 2), float(gl_VertexID & 2));
    gl_Position = vec4(p * 2.0 - 1.0, 0.0, 1.0);
}
"""

    private fun f(v: Float): String = String.format(Locale.US, "%.9e", v)

    private val HEADER = """#version 300 es
precision highp float;
precision highp int;
precision highp sampler2D;
const float LR = ${f(ColorMath.LR)};
const float LG = ${f(ColorMath.LG)};
const float LB = ${f(ColorMath.LB)};
const float INV_GAMMA = ${f(DevelopKernel.INV_GAMMA)};
uniform ivec2 uSize;
float lum(vec3 c) { return LR * c.r + LG * c.g + LB * c.b; }
float sstep(float e0, float e1, float x) {
    float t = clamp((x - e0) / (e1 - e0), 0.0, 1.0);
    return t * t * (3.0 - 2.0 * t);
}
float srgbToLinear(float v) { return v <= 0.04045 ? v / 12.92 : pow((v + 0.055) / 1.055, 2.4); }
float linearToSrgb(float v) { return v <= 0.0031308 ? v * 12.92 : 1.055 * pow(v, 1.0 / 2.4) - 0.055; }
ivec2 at(ivec2 p, int d, bool horizontal) {
    return horizontal ? ivec2(clamp(p.x + d, 0, uSize.x - 1), p.y) : ivec2(p.x, clamp(p.y + d, 0, uSize.y - 1));
}
"""

    private val NOISE_BODY = """
uniform int uLumaOn;
uniform int uChromaOn;
uniform int uLumaTaps;
uniform int uLumaStride;
uniform int uChromaTaps;
uniform int uChromaStride;
uniform float uLumaW[${BlurKernel.MAX_TAPS + 1}];
uniform float uChromaW[${BlurKernel.MAX_TAPS + 1}];
uniform float uInvL;
uniform float uInvC;
vec3 bilateral(ivec2 p) {
    vec3 c0 = ycc(p);
    float ref = c0.x;
    vec3 o = c0;
    if (uLumaOn == 1) {
        float sum = 0.0;
        float wsum = 0.0;
        for (int t = -uLumaTaps; t <= uLumaTaps; t++) {
            float yy = ycc(at(p, t * uLumaStride, HORIZONTAL)).x;
            float dy = yy - ref;
            float w = uLumaW[abs(t)] * exp(-dy * dy * uInvL);
            sum += w * yy;
            wsum += w;
        }
        o.x = sum / wsum;
    }
    if (uChromaOn == 1) {
        float sb = 0.0;
        float sr = 0.0;
        float wsum = 0.0;
        for (int t = -uChromaTaps; t <= uChromaTaps; t++) {
            vec3 q = ycc(at(p, t * uChromaStride, HORIZONTAL));
            float dy = q.x - ref;
            float w = uChromaW[abs(t)] * exp(-dy * dy * uInvC);
            sb += w * q.y;
            sr += w * q.z;
            wsum += w;
        }
        o.y = sb / wsum;
        o.z = sr / wsum;
    }
    return o;
}
"""

    private val DECODE_TAIL = """
out vec4 outColor;
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 e = texelFetch(uSrc, p, 0).rgb;
#ifdef NOISE
    vec3 v = bilateral(p);
    float y0 = lum(e);
    float cb0 = e.b - y0;
    float cr0 = e.r - y0;
    float yy = y0 + (v.x - y0) * uLumaBlend;
    float cb = cb0 + (v.y - cb0) * uChromaBlend;
    float cr = cr0 + (v.z - cr0) * uChromaBlend;
    float r = clamp(yy + cr, 0.0, 1.0);
    float b = clamp(yy + cb, 0.0, 1.0);
    e = vec3(r, clamp((yy - LR * r - LB * b) / LG, 0.0, 1.0), b);
#endif
    vec3 lin = vec3(srgbToLinear(e.r), srgbToLinear(e.g), srgbToLinear(e.b));
    outColor = vec4(lin, pow(max(lum(lin), 0.0), INV_GAMMA));
}
"""

    private val DEBLOCK_BODY = """
uniform sampler2D uSrc;
uniform int uOffset;
const float DB_STEP_MAX = ${f(Deblock.STEP_MAX_LEVELS / 255f)};
const float DB_FLAT_MAX = ${f(Deblock.FLAT_MAX_LEVELS / 255f)};
float dbStep(float a, float b, float c, float d) { return clamp((c - b) - ((b - a) + (d - c)) * 0.5, -DB_STEP_MAX, DB_STEP_MAX); }
out vec4 outColor;
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 c = texelFetch(uSrc, p, 0).rgb;
    int coord = HORIZONTAL ? p.x : p.y;
    int size = HORIZONTAL ? uSize.x : uSize.y;
    int j = (coord + uOffset + ${Deblock.BLOCK / 2}) % ${Deblock.BLOCK} - ${Deblock.BLOCK / 2};
    int e = coord - j;
    if (e - 2 >= 0 && e + 1 <= size - 1) {
        ivec2 d = HORIZONTAL ? ivec2(1, 0) : ivec2(0, 1);
        ivec2 q = HORIZONTAL ? ivec2(e, p.y) : ivec2(p.x, e);
        vec3 p1 = texelFetch(uSrc, q - 2 * d, 0).rgb;
        vec3 p0 = texelFetch(uSrc, q - d, 0).rgb;
        vec3 q0 = texelFetch(uSrc, q, 0).rgb;
        vec3 q1 = texelFetch(uSrc, q + d, 0).rgb;
        float lp1 = lum(p1);
        float lp0 = lum(p0);
        float lq0 = lum(q0);
        float lq1 = lum(q1);
        float sp = lp0 - lp1;
        float sq = lq1 - lq0;
        float dl = (lq0 - lp0) - (sp + sq) * 0.5;
        float w = (1.0 - sstep(DB_STEP_MAX * 0.5, DB_STEP_MAX, abs(dl))) * (1.0 - sstep(DB_FLAT_MAX * 0.5, DB_FLAT_MAX, max(abs(sp), abs(sq))));
        if (w > 0.0) {
            float ramp = w * ((float(j) + 0.5) / ${f(Deblock.BLOCK.toFloat())} + 0.5 - (j >= 0 ? 1.0 : 0.0));
            c += ramp * vec3(dbStep(p1.r, p0.r, q0.r, q1.r), dbStep(p1.g, p0.g, q0.g, q1.g), dbStep(p1.b, p0.b, q0.b, q1.b));
        }
    }
    outColor = vec4(c, 1.0);
}
"""

    /** Pass 0a: [Deblock] across the block edges between columns. */
    val DEBLOCK_H: String = HEADER + """
#define HORIZONTAL true
""" + DEBLOCK_BODY

    /** Pass 0b: [Deblock] across the block edges between rows, on pass 0a's result. */
    val DEBLOCK_V: String = HEADER + """
#define HORIZONTAL false
""" + DEBLOCK_BODY

    /** Pass 1: horizontal noise filter from the sRGB source to (Y, Cb, Cr) in a float texture. */
    val NOISE_H: String = HEADER + """
#define HORIZONTAL true
uniform sampler2D uSrc;
vec3 ycc(ivec2 p) {
    vec3 e = texelFetch(uSrc, p, 0).rgb;
    float y = lum(e);
    return vec3(y, e.b - y, e.r - y);
}
""" + NOISE_BODY + """
out vec4 outColor;
void main() {
    outColor = vec4(bilateral(ivec2(gl_FragCoord.xy)), 0.0);
}
"""

    /** Pass 2 with noise reduction: vertical filter, blend, decode. */
    val NOISE_V_DECODE: String = HEADER + """
#define HORIZONTAL false
#define NOISE
uniform sampler2D uSrc;
uniform sampler2D uYcc;
uniform float uLumaBlend;
uniform float uChromaBlend;
vec3 ycc(ivec2 p) { return texelFetch(uYcc, p, 0).rgb; }
""" + NOISE_BODY + DECODE_TAIL

    /** Pass 2 without noise reduction: decode only. */
    val DECODE: String = HEADER + """
uniform sampler2D uSrc;
""" + DECODE_TAIL

    private val BLUR_BODY = """
uniform int uTexOn;
uniform int uShOn;
uniform int uTexTaps;
uniform int uTexStride;
uniform int uShTaps;
uniform int uShStride;
uniform int uFineTaps;
uniform int uFineStride;
uniform float uTexW[${BlurKernel.MAX_TAPS + 1}];
uniform float uShW[${BlurKernel.MAX_TAPS + 1}];
uniform float uFineW[${BlurKernel.MAX_TAPS + 1}];
uniform int uHzOn;
uniform int uHzTaps;
uniform int uHzStride;
uniform float uHzW[${BlurKernel.MAX_TAPS + 1}];
out vec4 outColor;
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    float tex = valueAt(p).x;
    float sh = valueAt(p).y;
    float fine = valueAt(p).z;
    float hz = valueAt(p).w;
    if (uTexOn == 1) {
        float sum = uTexW[0] * tex;
        for (int t = 1; t <= uTexTaps; t++) {
            int d = t * uTexStride;
            sum += uTexW[t] * (valueAt(at(p, -d, HORIZONTAL)).x + valueAt(at(p, d, HORIZONTAL)).x);
        }
        tex = sum;
    }
    if (uShOn == 1) {
        float sum = uShW[0] * sh;
        for (int t = 1; t <= uShTaps; t++) {
            int d = t * uShStride;
            sum += uShW[t] * (valueAt(at(p, -d, HORIZONTAL)).y + valueAt(at(p, d, HORIZONTAL)).y);
        }
        sh = sum;
    }
    if (uTexOn == 1) {
        float sum = uFineW[0] * fine;
        for (int t = 1; t <= uFineTaps; t++) {
            int d = t * uFineStride;
            sum += uFineW[t] * (valueAt(at(p, -d, HORIZONTAL)).z + valueAt(at(p, d, HORIZONTAL)).z);
        }
        fine = sum;
    }
    if (uHzOn == 1) {
        float sum = uHzW[0] * hz;
        for (int t = 1; t <= uHzTaps; t++) {
            int d = t * uHzStride;
            sum += uHzW[t] * (valueAt(at(p, -d, HORIZONTAL)).w + valueAt(at(p, d, HORIZONTAL)).w);
        }
        hz = sum;
    }
    outColor = vec4(tex, sh, fine, hz);
}
"""

    /** Pass 3a: horizontal blurs of perceptual luminance (alpha of the decoded image): Texture's (R), Sharpen's (G), Texture's fine band (B) and Dehaze's base (A). */
    val BLUR_H: String = HEADER + """
#define HORIZONTAL true
uniform sampler2D uLin;
vec4 valueAt(ivec2 p) { float v = texelFetch(uLin, p, 0).a; return vec4(v, v, v, v); }
""" + BLUR_BODY

    /** Pass 3b: vertical blurs. */
    val BLUR_V: String = HEADER + """
#define HORIZONTAL false
uniform sampler2D uBlurH;
vec4 valueAt(ivec2 p) { return texelFetch(uBlurH, p, 0); }
""" + BLUR_BODY

    private val BLUR_RGB_BODY = """
uniform int uHzTaps;
uniform int uHzStride;
uniform float uHzW[${BlurKernel.MAX_TAPS + 1}];
out vec4 outColor;
void main() {
    ivec2 p = ivec2(gl_FragCoord.xy);
    vec3 sum = uHzW[0] * valueAt(p);
    for (int t = 1; t <= uHzTaps; t++) {
        int d = t * uHzStride;
        sum += uHzW[t] * (valueAt(at(p, -d, HORIZONTAL)) + valueAt(at(p, d, HORIZONTAL)));
    }
    outColor = vec4(sum, 1.0);
}
"""

    /** Pass 3c: horizontal blur of the linear colour at Dehaze's base scale, the neighbourhood's own colour. */
    val BLUR_RGB_H: String = HEADER + """
#define HORIZONTAL true
uniform sampler2D uLin;
vec3 valueAt(ivec2 p) { return texelFetch(uLin, p, 0).rgb; }
""" + BLUR_RGB_BODY

    /** Pass 3d: its vertical blur. */
    val BLUR_RGB_V: String = HEADER + """
#define HORIZONTAL false
uniform sampler2D uHazeRgbH;
vec3 valueAt(ivec2 p) { return texelFetch(uHazeRgbH, p, 0).rgb; }
""" + BLUR_RGB_BODY

    /** Pass 4: the develop kernel. Mirrors [DevelopKernel.develop] and [DevelopKernel.quantize]. */
    /**
     * The switches [MAIN] understands, each leaving one stage out of the compiled shader. Used only
     * to find which stage a GPU's compiler gets wrong (see DevelopSelfCheck.culprits); never in use.
     */
    val STAGE_SWITCHES: List<String> = listOf("NO_DEHAZE", "NO_TONE", "NO_CURVE", "NO_COLOUR", "NO_GRADE")

    /** Switches for the stages that were there before (on top of all of [STAGE_SWITCHES] in the diagnosis). */
    val BASE_SWITCHES: List<String> = listOf("NO_EXPOSURE", "NO_GUIDE", "NO_DETAIL", "NO_VIGNETTE", "NO_GRAIN", "NO_DITHER")

    /** [MAIN] compiled with each of [switches] defined (from [STAGE_SWITCHES]). */
    fun mainWithout(vararg switches: String): String =
        MAIN.replaceFirst("#version 300 es\n", "#version 300 es\n" + switches.joinToString("") { "#define $it\n" })

    /** The smallest kernel: decoded input straight to the output, to tell the input passes from the kernel. */
    val PASS_THROUGH: String = HEADER + """
uniform sampler2D uLin;
uniform ivec2 uCore;
out vec4 outColor;
void main() {
    vec3 c = clamp(texelFetch(uLin, ivec2(gl_FragCoord.xy) + uCore, 0).rgb, 0.0, 1.0);
    outColor = vec4(floor(vec3(linearToSrgb(c.r), linearToSrgb(c.g), linearToSrgb(c.b)) * 255.0 + 0.5) / 255.0, 1.0);
}
"""

    /**
     * Start-up diagnosis only: writes the analysis values the kernel reads at each pixel, so a GPU
     * that reads the guide or haze textures wrongly shows up apart from the kernel's arithmetic.
     * [kind] 0 writes the tone slope, tone offset and clarity slope; 1 the clarity offset, haze and clarity edge.
     * Offsets are written as 0.5 + v / 16. [probeExpected] is the same on the CPU.
     */
    fun probe(kind: Int): String = HEADER + """
uniform sampler2D uGuide;
uniform sampler2D uHaze;
uniform sampler2D uEdge;
uniform ivec2 uOrigin;
uniform ivec2 uCore;
uniform float uScale;
uniform vec2 uPhoto;
uniform vec2 uGuideCells;
uniform vec2 uHazeCells;
out vec4 outColor;
vec4 bilinear4(sampler2D s, float gx, float gy) {
    ivec2 size = textureSize(s, 0);
    float x = clamp(gx, 0.0, float(size.x - 1));
    float y = clamp(gy, 0.0, float(size.y - 1));
    int x0 = int(floor(x));
    int y0 = int(floor(y));
    int x1 = min(x0 + 1, size.x - 1);
    int y1 = min(y0 + 1, size.y - 1);
    float fx = x - float(x0);
    float fy = y - float(y0);
    vec4 a = texelFetch(s, ivec2(x0, y0), 0);
    vec4 b = texelFetch(s, ivec2(x1, y0), 0);
    vec4 c = texelFetch(s, ivec2(x0, y1), 0);
    vec4 d = texelFetch(s, ivec2(x1, y1), 0);
    vec4 top = a + (b - a) * fx;
    vec4 bottom = c + (d - c) * fx;
    return top + (bottom - top) * fy;
}
void main() {
    ivec2 g = uOrigin + ivec2(gl_FragCoord.xy) + uCore;
    float pu = (float(g.x) + 0.5) / uScale / uPhoto.x;
    float pv = (float(g.y) + 0.5) / uScale / uPhoto.y;
    vec4 gd = bilinear4(uGuide, pu * uGuideCells.x - 0.5, pv * uGuideCells.y - 0.5);
    float t = bilinear4(uHaze, pu * uHazeCells.x - 0.5, pv * uHazeCells.y - 0.5).x;
    float e = bilinear4(uEdge, pu * uGuideCells.x - 0.5, pv * uGuideCells.y - 0.5).x;
    vec3 v = ${if (kind == 0) "vec3(gd.x, 0.5 + gd.y / 16.0, gd.z)" else "vec3(0.5 + gd.w / 16.0, t, e)"};
    outColor = vec4(floor(clamp(v, 0.0, 1.0) * 255.0 + 0.5) / 255.0, 1.0);
}
"""

    /** What [probe] of [kind] should write for a [width] x [height] image developed whole at [scale] of a [photoWidth] x [photoHeight] photo. */
    fun probeExpected(kind: Int, a: DevelopAnalysis, width: Int, height: Int, scale: Float, photoWidth: Float, photoHeight: Float): IntArray =
        IntArray(width * height) { i ->
            val pu = (i % width + 0.5f) / scale / photoWidth
            val pv = (i / width + 0.5f) / scale / photoHeight
            fun guide(p: com.presetcam.domain.image.Plane) = DevelopAnalysis.bilinear(p, pu * a.guideCellsX - 0.5f, pv * a.guideCellsY - 0.5f)
            val v = if (kind == 0) {
                floatArrayOf(guide(a.toneA), 0.5f + guide(a.toneB) / 16f, guide(a.clarityA))
            } else {
                floatArrayOf(0.5f + guide(a.clarityB) / 16f, DevelopAnalysis.bilinear(a.haze, pu * a.hazeCellsX - 0.5f, pv * a.hazeCellsY - 0.5f), guide(a.clarityEdge))
            }
            val q = IntArray(3) { kotlin.math.floor(v[it].coerceIn(0f, 1f) * 255f + 0.5f).toInt() }
            (0xFF shl 24) or (q[0] shl 16) or (q[1] shl 8) or q[2]
        }

    /**
     * Start-up diagnosis only: what [MAIN] built with DEBUG_TONE writes for Highlights alone at [u] on the
     * self-check image [pixels]: the tone base (0.5 + v / 16), the highlight position p and the stops
     * (0.5 + v / 4), computed the CPU kernel's way.
     */
    fun toneDebugExpected(u: DevelopUniforms, a: DevelopAnalysis, pixels: IntArray, width: Int, height: Int): IntArray =
        IntArray(width * height) { i ->
            val px = pixels[i]
            val r = com.presetcam.domain.edit.ColorMath.srgbToLinearExact(((px shr 16) and 0xFF) / 255f)
            val g = com.presetcam.domain.edit.ColorMath.srgbToLinearExact(((px shr 8) and 0xFF) / 255f)
            val b = com.presetcam.domain.edit.ColorMath.srgbToLinearExact((px and 0xFF) / 255f)
            val logY = kotlin.math.log2(maxOf(com.presetcam.domain.edit.ColorMath.luminance(r, g, b), DevelopKernel.MIN_LUM))
            val pu = (i % width + 0.5f) / u.frame.scale / u.frame.photoWidth
            val pv = (i / width + 0.5f) / u.frame.scale / u.frame.photoHeight
            val ta = a.sample(a.toneA, a.guideCellsX, a.guideCellsY, pu, pv)
            val tb = a.sample(a.toneB, a.guideCellsX, a.guideCellsY, pu, pv)
            val base = DevelopKernel.toneAtEdge(ta * logY + tb + u.ev * (1f - ta), logY, ta)
            val p = DevelopKernel.perceptual(base) / DevelopKernel.highlightRef(a.top, u.expGainP)
            var stops = 0f
            if (u.highlights < 0f) {
                val w = com.presetcam.domain.edit.ColorMath.smoothstep(0.55f, 0.97f, p) *
                    (1f - DevelopKernel.HIGHLIGHTS_TOP * com.presetcam.domain.edit.ColorMath.smoothstep(0.9f, 1f, p))
                val detail = (logY - base).coerceIn(-1f, 1f)
                stops = u.highlights * DevelopKernel.HIGHLIGHTS_DOWN * w - u.highlights * 0.25f * w * detail
            }
            val v = floatArrayOf(0.5f + base / 16f, p, 0.5f + stops / 4f)
            val q = IntArray(3) { kotlin.math.floor(v[it].coerceIn(0f, 1f) * 255f + 0.5f).toInt() }
            (0xFF shl 24) or (q[0] shl 16) or (q[1] shl 8) or q[2]
        }

    val MAIN: String = HEADER + """
const float MIN_LUM = ${f(DevelopKernel.MIN_LUM)};
const float MIN_P = ${f(DevelopKernel.MIN_P)};
const float HIGHLIGHTS_DOWN = ${f(DevelopKernel.HIGHLIGHTS_DOWN)};
const float HIGHLIGHTS_TOP = ${f(DevelopKernel.HIGHLIGHTS_TOP)};
const float HIGHLIGHTS_UP = ${f(DevelopUniforms.HIGHLIGHTS_UP)};
const float SHADOWS_UP = ${f(DevelopKernel.SHADOWS_UP)};
const float SHADOWS_DOWN = ${f(DevelopKernel.SHADOWS_DOWN)};
const float CLARITY_UP = ${f(DevelopKernel.CLARITY_UP)};
const float CLARITY_DOWN = ${f(DevelopKernel.CLARITY_DOWN)};
const float CLARITY_LIMIT = ${f(DevelopKernel.CLARITY_LIMIT)};
const float EDGE_CALM_FROM = ${f(DevelopKernel.EDGE_CALM_FROM)};
const float EDGE_CALM_TO = ${f(DevelopKernel.EDGE_CALM_TO)};
const float CLARITY_DETAIL = ${f(DevelopKernel.CLARITY_DETAIL)};
const float CURVE_KNEE = ${f(DevelopKernel.CURVE_KNEE)};
const float CURVE_WHITE_FROM = ${f(DevelopKernel.CURVE_WHITE_FROM)};
const float MIX_LIFT = ${f(DevelopKernel.MIX_LIFT)};
const float MONO_LIFT = ${f(DevelopKernel.MONO_LIFT)};
const float CLARITY_CALM_FROM = ${f(DevelopKernel.CLARITY_CALM_FROM)};
const float CLARITY_CALM_TO = ${f(DevelopKernel.CLARITY_CALM_TO)};
const float TONE_EDGE = ${f(DevelopKernel.TONE_EDGE)};
const float TEXTURE_UP = ${f(DevelopKernel.TEXTURE_UP)};
const float TEXTURE_DOWN = ${f(DevelopKernel.TEXTURE_DOWN)};
const float TEXTURE_LIMIT = ${f(DevelopKernel.TEXTURE_LIMIT)};
const float TEXTURE_GATE = ${f(DevelopKernel.TEXTURE_GATE)};
const float SHARPEN_GAIN = ${f(DevelopKernel.SHARPEN_GAIN)};
const float HALO_SLACK = ${f(DevelopKernel.HALO_SLACK)};
const float WHITES_UP = ${f(DevelopUniforms.WHITES_UP)};
const float WHITES_DOWN = ${f(DevelopKernel.WHITES_DOWN)};
const float BLACKS_DOWN = ${f(DevelopKernel.BLACKS_DOWN)};
const float BLACKS_UP = ${f(DevelopKernel.BLACKS_UP)};
const float VIGNETTE_DARK = ${f(DevelopKernel.VIGNETTE_DARK)};
const float VIGNETTE_LIGHT = ${f(DevelopUniforms.VIGNETTE_LIGHT)};
const float SATURATION_UP = ${f(DevelopKernel.SATURATION_UP)};
const float VIBRANCE_UP = ${f(DevelopKernel.VIBRANCE_UP)};
const float VIBRANCE_DOWN = ${f(DevelopKernel.VIBRANCE_DOWN)};
const float GAMUT_KNEE = ${f(DevelopKernel.GAMUT_KNEE)};
const int GAMUT_STEPS = ${DevelopKernel.GAMUT_STEPS};
${mixCentres()}
const float SKIN_HUE = ${f(DevelopKernel.SKIN_HUE)};
const float MIN_TRANSMISSION = ${f(DevelopKernel.MIN_TRANSMISSION)};
const float DEHAZE_COLOUR = ${f(DevelopKernel.DEHAZE_COLOUR)};
const float HIGHLIGHTS_UP_TOP = ${f(DevelopKernel.HIGHLIGHTS_UP_TOP)};
const float GRADE_ROOM = ${f(DevelopColour.GRADE_ROOM)};
const float DEHAZE_BLACK = ${f(DevelopKernel.DEHAZE_BLACK)};
const float DEHAZE_EVEN = ${f(DevelopKernel.DEHAZE_EVEN)};
const float DEHAZE_SHADOW_KEEP = ${f(DevelopKernel.DEHAZE_SHADOW_KEEP)};
const float DEHAZE_SOFT = ${f(DevelopKernel.DEHAZE_SOFT)};
const float DEHAZE_CLEAR_VEIL = ${f(DevelopKernel.DEHAZE_CLEAR_VEIL)};
const float DEHAZE_HAZY_VEIL = ${f(DevelopKernel.DEHAZE_HAZY_VEIL)};
const float DEHAZE_CLEAR_DEPTH = ${f(DevelopKernel.DEHAZE_CLEAR_DEPTH)};
const float DEHAZE_FLOOR = ${f(DevelopKernel.DEHAZE_FLOOR)};
const float DEHAZE_FLOOR_SOFT = ${f(DevelopKernel.DEHAZE_FLOOR_SOFT)};
const float DEHAZE_VEIL = ${f(DevelopKernel.DEHAZE_VEIL)};
const float DEHAZE_SKIN_KEEP = ${f(DevelopKernel.DEHAZE_SKIN_KEEP)};
const float DEHAZE_GUARD_L = ${f(DevelopKernel.DEHAZE_GUARD_L)};
const float DEHAZE_GUARD_CHROMA = ${f(DevelopKernel.DEHAZE_GUARD_CHROMA)};
const float DEHAZE_GUARD_HUE = ${f(DevelopKernel.DEHAZE_GUARD_HUE)};
const float GUARD_GREY = ${f(DevelopKernel.GUARD_GREY)};
const float GUARD_PI = 3.14159265;
const float DEHAZE_VEIL_MAX = ${f(DevelopKernel.DEHAZE_VEIL_MAX)};
const float DEHAZE_COLOUR_SHARE = ${f(DevelopKernel.DEHAZE_COLOUR_SHARE)};
const float DH_GAMMA = ${f(DevelopKernel.GAMMA)};
const float DH_INV_GAMMA = ${f(DevelopKernel.INV_GAMMA)};
const float DEHAZE_CLEAR_DARK = ${f(DevelopKernel.DEHAZE_CLEAR_DARK)};
const float DEHAZE_T_MIN = ${f(DevelopKernel.DEHAZE_T_MIN)};
const float DEHAZE_MODEL_SOFT = ${f(DevelopKernel.DEHAZE_MODEL_SOFT)};
const float DEHAZE_KNEE = ${f(DevelopKernel.DEHAZE_KNEE)};
const float DEHAZE_SKIN_HAZE_LOW = ${f(DevelopKernel.DEHAZE_SKIN_HAZE_LOW)};
const float DEHAZE_SKIN_HAZE_HIGH = ${f(DevelopKernel.DEHAZE_SKIN_HAZE_HIGH)};
const float DEHAZE_DETAIL_LOW = ${f(DevelopKernel.DEHAZE_DETAIL_LOW)};
const float DEHAZE_DETAIL_HIGH = ${f(DevelopKernel.DEHAZE_DETAIL_HIGH)};
const float DEHAZE_DETAIL_BUDGET = ${f(DevelopKernel.DEHAZE_DETAIL_BUDGET)};
const float DEHAZE_DETAIL_GAIN_MIN = ${f(DevelopKernel.DEHAZE_DETAIL_GAIN_MIN)};
const float DEHAZE_STEP = ${f(DevelopKernel.DEHAZE_STEP)};
const float DEHAZE_COLOUR_LOW = ${f(DevelopKernel.DEHAZE_COLOUR_LOW)};
const float DEHAZE_COLOUR_HIGH = ${f(DevelopKernel.DEHAZE_COLOUR_HIGH)};
const float DEHAZE_COLOUR_NOISE = ${f(DevelopKernel.DEHAZE_COLOUR_NOISE)};
const float DEHAZE_COLOUR_P_MIN = ${f(DevelopKernel.DEHAZE_COLOUR_P_MIN)};
const float DETAIL_EPS = ${f(DevelopKernel.DETAIL_EPS)};
const float SKY_MATTE_LO = ${f(DevelopAnalysis.SKY_MATTE_LO)};
const float SKY_MATTE_HI = ${f(DevelopAnalysis.SKY_MATTE_HI)};
const float GRAIN_STRENGTH = ${f(DevelopKernel.GRAIN_STRENGTH)};
const float DITHER = ${f(DevelopKernel.DITHER)};
const float WHITES_LIFT = ${f(DevelopKernel.WHITES_LIFT)};
const float WHITES_REF_MIN = ${f(DevelopKernel.WHITES_REF_MIN)};
const float HIGHLIGHT_REF_MIN = ${f(DevelopKernel.HIGHLIGHT_REF_MIN)};
const float CLIP_HIGH = ${f(DevelopKernel.CLIP_HIGH)};
const float CLIP_LOW = ${f(DevelopKernel.CLIP_LOW)};
const float MID_GREY = ${f(ColorMath.MID_GREY_PERCEPTUAL)};
const float CONTRAST_K = ${f(Adjust.CONTRAST_K)};
const float CONTRAST_DOWN = ${f(Adjust.CONTRAST_DOWN)};

uniform sampler2D uLin;
uniform sampler2D uBlur;
uniform sampler2D uGuide;
uniform sampler2D uHaze;
uniform sampler2D uSky;
uniform sampler2D uEdge;
uniform sampler2D uHazeRgb;
uniform sampler2D uSkinGuard;
uniform vec2 uSkinGuardCells;
uniform int uSkinGuardOn;
uniform ivec2 uOrigin;
uniform ivec2 uCore;
uniform float uScale;
uniform vec2 uPhoto;
uniform vec2 uGuideCells;
uniform vec2 uHazeCells;
uniform vec3 uAir;
uniform float uVeil;
uniform vec3 uClearAir;
uniform float uPeak;
uniform float uSkinAir;
uniform float uDehazeGain;
uniform float uNoiseGain;
uniform float uBaseShare;
uniform float uSigmaBins[8];
uniform float uTopNow;

uniform int uWbOn;
uniform vec3 uWb0;
uniform vec3 uWb1;
uniform vec3 uWb2;
uniform float uEv;
uniform float uExpGain;
uniform float uDehaze;
uniform float uHighlights;
uniform float uShadows;
uniform float uClarity;
uniform float uTexture;
uniform float uContrast;
uniform float uWhites;
uniform float uBlacks;
uniform float uVibrance;
uniform float uSaturation;
uniform float uSharpen;
uniform float uSharpenGate;
uniform int uMaskingOn;
uniform float uMaskLow;
uniform float uMaskHigh;
uniform float uVignette;
uniform float uVigMid;
uniform float uVigFeather;
uniform float uVigRound;
uniform float uVigHighlights;
uniform vec2 uVigCentre;
uniform vec2 uVigInvA;
uniform vec2 uVigInvB;
uniform vec2 uVigSize;
uniform float uGrain;
uniform float uGrainRough;
uniform float uGrainCell;
uniform int uNeedSkin;
uniform int uNeedTone;
uniform int uNeedClarity;
uniform int uNeedDetail;
uniform int uNeedCurve;
uniform int uNeedChroma;
uniform int uShoulderOn;
uniform float uKnee;
uniform float uHeadroom;
uniform float uShoulderWidth;
uniform int uClipping;
uniform int uMono;
uniform int uMonoMixOn;
uniform float uMonoMix[8];
uniform int uMixOn;
uniform float uMixHue[8];
uniform float uMixSat[8];
uniform float uMixLum[8];
uniform int uGradeOn;
uniform vec3 uGradeS;
uniform vec3 uGradeM;
uniform vec3 uGradeH;
uniform vec3 uGradeG;
uniform vec3 uGradeZones;
uniform int uCurveOn;
uniform int uCurvePre;
uniform int uCurveTone;
uniform int uCurvePost;
uniform sampler2D uCurve;

out vec4 outColor;

float hash(int x, int y) {
    uint h = uint(x) * 374761393u + uint(y) * 668265263u;
    h = (h ^ (h >> 13)) * 1274126177u;
    h = h ^ (h >> 16);
    return float(h & 0xFFFFFFu) / 8388607.5 - 1.0;
}

float valueNoise(float x, float y) {
    int x0 = int(floor(x));
    int y0 = int(floor(y));
    float fx = x - float(x0);
    float fy = y - float(y0);
    float sx = fx * fx * (3.0 - 2.0 * fx);
    float sy = fy * fy * (3.0 - 2.0 * fy);
    float top = hash(x0, y0) + (hash(x0 + 1, y0) - hash(x0, y0)) * sx;
    float bottom = hash(x0, y0 + 1) + (hash(x0 + 1, y0 + 1) - hash(x0, y0 + 1)) * sx;
    return top + (bottom - top) * sy;
}

${bilinearFor("guideAt", "uGuide")}
${bilinearFor("hazeAt", "uHaze")}
${bilinearFor("skyMatteAt", "uSky")}
${bilinearFor("edgeAt", "uEdge")}
${bilinearFor("skinGuardAt", "uSkinGuard")}

// tanh(x) on some GPUs is (e^2x - 1) / (e^2x + 1), which turns into inf / inf, NaN and then black
// once x is large. Past 10, tanh is 1 to float precision, so the clamp changes nothing else.
float tanhSafe(float x) { return tanh(clamp(x, -10.0, 10.0)); }
float cbrtPos(float v) { return v <= 0.0 ? 0.0 : pow(v, 1.0 / 3.0); }

vec3 toOklab(vec3 c) {
    float l = cbrtPos(0.4122214708 * c.r + 0.5363325363 * c.g + 0.0514459929 * c.b);
    float m = cbrtPos(0.2119034982 * c.r + 0.6806995451 * c.g + 0.1073969566 * c.b);
    float s = cbrtPos(0.0883024619 * c.r + 0.2817188376 * c.g + 0.6299787005 * c.b);
    return vec3(
        0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
        1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
        0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s);
}

vec3 fromOklab(float lab0, float a, float b) {
    float l = lab0 + 0.3963377774 * a + 0.2158037573 * b;
    float m = lab0 - 0.1055613458 * a - 0.0638541728 * b;
    float s = lab0 - 0.0894841775 * a - 1.2914855480 * b;
    float l3 = l * l * l;
    float m3 = m * m * m;
    float s3 = s * s * s;
    return vec3(
        4.0767416621 * l3 - 3.3077115913 * m3 + 0.2309699292 * s3,
        -1.2684380046 * l3 + 2.6097574011 * m3 - 0.3413193965 * s3,
        -0.0041960863 * l3 - 0.7034186147 * m3 + 1.7076147010 * s3);
}

// Dehaze's skin guard (DevelopKernel.guardSkin): on the skin mask, Dehaze's change from before to c
// is held in OKLab to a share of the lightness and chroma and a turn of hue, blended in by w.
vec3 guardSkin(vec3 before, vec3 c, float w) {
    vec3 l0 = toOklab(max(before, vec3(0.0)));
    vec3 l1 = toOklab(max(c, vec3(0.0)));
    float lt = clamp(l1.x, l0.x * (1.0 - DEHAZE_GUARD_L), l0.x * (1.0 + DEHAZE_GUARD_L));
    float c0 = sqrt(l0.y * l0.y + l0.z * l0.z);
    float c1 = sqrt(l1.y * l1.y + l1.z * l1.z);
    float ct = clamp(c1, c0 * (1.0 - DEHAZE_GUARD_CHROMA), c0 * (1.0 + DEHAZE_GUARD_CHROMA));
    float h0 = atan(l0.z, l0.y);
    float h1 = atan(l1.z, l1.y);
    float dh = h1 - h0;
    if (dh > GUARD_PI) dh -= 2.0 * GUARD_PI;
    if (dh < -GUARD_PI) dh += 2.0 * GUARD_PI;
    float ht = c0 < GUARD_GREY ? h1 : (c1 < GUARD_GREY ? h0 : h0 + clamp(dh, -DEHAZE_GUARD_HUE, DEHAZE_GUARD_HUE));
    float ta = ct * cos(ht);
    float tb = ct * sin(ht);
    return fromOklab(l1.x + (lt - l1.x) * w, l1.y + (ta - l1.y) * w, l1.z + (tb - l1.z) * w);
}

float hueDistance(float a, float b) {
    float d = mod(abs(a - b), 360.0);
    return d > 180.0 ? 360.0 - d : d;
}

float skinWeight(vec3 c) {
    vec3 lab = toOklab(max(c, vec3(0.0)));
    float chroma = sqrt(lab.y * lab.y + lab.z * lab.z);
    if (chroma < 1e-4) return 0.0;
    float hue = degrees(atan(lab.z, lab.y));
    float hueW = 1.0 - sstep(14.0, 34.0, hueDistance(hue, SKIN_HUE));
    float chromaW = sstep(0.02, 0.05, chroma) * (1.0 - sstep(0.18, 0.26, chroma));
    float lightW = sstep(0.25, 0.4, lab.x) * (1.0 - sstep(0.92, 0.99, lab.x));
    return hueW * chromaW * lightW;
}

vec3 liftNegative(vec3 c) {
    float low = min(c.r, min(c.g, c.b));
    if (low >= 0.0) return c;
    float y = max(0.0, lum(c));
    float t = y - low > 1e-6 ? y / (y - low) : 0.0;
    return max(vec3(0.0), y + (c - y) * t);
}

float perceptual(float logY) { return clamp(exp2(logY * INV_GAMMA), 0.0, 1.0); }

float gate(float d, float floorV) { return abs(d) < floorV ? d * abs(d) / floorV : d; }

float logistic(float t) { return 1.0 / (1.0 + exp(-t)); }

float contrastCurve(float v, float a) {
    float c = clamp(v, 0.0, 1.0);
    float p = MID_GREY;
    if (a < 0.0) return p + (c - p) * (1.0 + a * CONTRAST_DOWN);
    float s;
    if (c < p) {
        float lo = logistic(-CONTRAST_K * p);
        s = p * (logistic(CONTRAST_K * (c - p)) - lo) / (0.5 - lo);
    } else {
        float hi = logistic(CONTRAST_K * (1.0 - p));
        s = p + (1.0 - p) * (logistic(CONTRAST_K * (c - p)) - 0.5) / (hi - 0.5);
    }
    return c + a * (s - c);
}

float softMax(float a, float b, float k) { return 0.5 * (a + b + sqrt((a - b) * (a - b) + k * k)); }

float hazeBlack(float a, float t0) {
    float t = clamp(t0, MIN_TRANSMISSION, 1.0);
    return DEHAZE_BLACK * abs(a) * (DEHAZE_EVEN + (1.0 - DEHAZE_EVEN) * (1.0 - t));
}

float floorJoin(float v, float g) { return softMax((v - g) / (1.0 - g), 0.0, DEHAZE_FLOOR_SOFT); }

float clearHaze(float y, float g, float b, float k) {
    float v = max(y, 0.0);
    float q = v;
    if (g > 0.0) {
        float s0 = floorJoin(0.0, g);
        q = (floorJoin(v, g) - s0) / (floorJoin(1.0, g) - s0);
    }
    float p = pow(max(q, 0.0), DH_INV_GAMMA);
    float level = (p - b) / (1.0 - b);
    float depth = p - DEHAZE_CLEAR_DEPTH * b * (1.0 - p) * (1.0 - p) * (1.0 - p);
    return pow(max(softMax(mix(depth, level, k), p * DEHAZE_SHADOW_KEEP, DEHAZE_SOFT) / softMax(1.0, DEHAZE_SHADOW_KEEP, DEHAZE_SOFT), 0.0), DH_GAMMA);
}

float hazeFloor(float a, float veil) {
    float s = clamp(a, 0.0, 1.0);
    return s * (2.0 - s) * DEHAZE_FLOOR * pow(max(veil, 0.0), DH_GAMMA);
}

float airMin(vec3 air) { return max(min(air.r, min(air.g, air.b)), 0.05); }

float veilShare(float veil, vec3 air) { return srgbToLinear(clamp(veil, 0.0, 1.0)) / airMin(air); }

float modelTransmission(float s, float veil) {
    float d = veilShare(veil, uClearAir);
    float d0 = min(min(srgbToLinear(clamp(uVeil, 0.0, 1.0)), DEHAZE_CLEAR_DARK) / airMin(uClearAir), 0.5);
    float t = clamp((1.0 - d) / (1.0 - d0), 0.0, 1.0);
    return max(1.0 - clamp(s, 0.0, 1.0) * (1.0 - t), max(DEHAZE_T_MIN, 1.0 / max(uDehazeGain, 1.0)));
}

float clearByModel(float v, float air, float ta) {
    if (ta >= 1.0) return v;
    float haze = air * (1.0 - ta);
    float j = softMax((v - haze) / ta, 0.0, DEHAZE_MODEL_SOFT);
    float top = softMax((max(uPeak, air) - haze) / ta, 0.0, DEHAZE_MODEL_SOFT);
    if (top <= 1.0) return j;
    float knee = min(DEHAZE_KNEE, max(0.0, 2.0 - top));
    if (j <= knee) return j;
    if (j >= top) return 1.0 + (j - top);
    float x = (j - knee) / (top - knee);
    float m = (top - knee) / (1.0 - knee);
    return knee + (1.0 - knee) * (1.0 - pow(1.0 - x, m));
}

vec3 clearColour(vec3 c, vec3 full, float kl, float kf, float m, float e, float ta) {
    vec3 lumOnly = c * kl;
    vec3 v = lumOnly + (full * kf - lumOnly) * m;
    vec3 curve = clamp(v, lumOnly * (1.0 - DEHAZE_COLOUR), lumOnly * (1.0 + DEHAZE_COLOUR));
    if (e > 0.0) {
        vec3 model = vec3(clearByModel(c.r, uClearAir.r, ta), clearByModel(c.g, uClearAir.g, ta), clearByModel(c.b, uClearAir.b, ta));
        return curve + (model - curve) * e;
    }
    return curve;
}

float lumP(float y) { return pow(max(y, 0.0), DH_INV_GAMMA); }

// Mirrors DevelopKernel.dehazeSigma: the noise where the photo's neighbourhood reads [p].
float sigmaAt(float p) {
    float x = clamp(clamp(p, 0.0, 1.0) * 8.0 - 0.5, 0.0, 7.0);
    int k = min(int(x), 6);
    return uSigmaBins[k] + (uSigmaBins[k + 1] - uSigmaBins[k]) * (x - float(k));
}

vec3 capDetail(vec3 c, vec3 b, float detail, float sigma, float gain) {
    if (abs(detail) < DETAIL_EPS) return c;
    float pc = lumP(lum(c));
    float pb = lumP(lum(b));
    float slope = (pc - pb) / detail;
    if (slope <= gain) return c;
    float keep = sstep(DEHAZE_DETAIL_LOW * sigma, DEHAZE_DETAIL_HIGH * sigma, abs(detail));
    float target = pb + detail * (gain + (slope - gain) * keep);
    float yc = lum(c);
    if (yc <= MIN_LUM) return c;
    return c * (pow(max(target, 0.0), DH_GAMMA) / yc);
}

// Mirrors DevelopKernel.capColour: [c0] and [b0] are the pixel's and the neighbourhood's colour before clearing.
vec3 capColour(vec3 c, vec3 b, vec3 c0, vec3 b0, float sigma, float p) {
    float yin = lum(c0);
    float ybin = lum(b0);
    float yo = lum(c);
    float ybo = lum(b);
    if (yin <= MIN_LUM || ybin <= MIN_LUM || yo <= MIN_LUM || ybo <= MIN_LUM) return c;
    vec3 d = c0 / yin - b0 / ybin;
    float din = length(d);
    if (din < DETAIL_EPS) return c;
    vec3 q = b / ybo;
    vec3 e = c / yo - q;
    float slope = length(e) / din;
    float gain = max(DEHAZE_DETAIL_BUDGET / sigma, DEHAZE_DETAIL_GAIN_MIN);
    if (slope <= gain) return c;
    float noise = DEHAZE_COLOUR_NOISE * sigma / max(p, DEHAZE_COLOUR_P_MIN);
    float keep = sstep(DEHAZE_COLOUR_LOW * noise, DEHAZE_COLOUR_HIGH * noise, din);
    vec3 r = max(q + e * ((gain + (slope - gain) * keep) / slope), vec3(0.0));
    float yr = lum(r);
    if (yr <= MIN_LUM) return c;
    return r * (yo / yr);
}

// Mirrors DevelopKernel.dehaze: [veil], [sky] and [e] are the region's floor, sky share and
// evidence at this pixel, [shift] its neighbourhood's perceptual brightness over its own.
vec3 dehaze(float a, float t0, float skin, vec3 c, float veil, float sky, float e, float shift, float near, vec3 nearC) {
    if (a > 0.0) {
        float s = a * (1.0 - sky);
        if (s <= 0.0) return c;
        float y = lum(c);
        float cv = uVeil + (veil - uVeil) * e;
        float skinHere = skin;
        if (skin > 0.0 && e > 0.0) {
            float t1 = modelTransmission(s, veil);
            vec3 j = vec3(clearByModel(c.r, uClearAir.r, t1), clearByModel(c.g, uClearAir.g, t1), clearByModel(c.b, uClearAir.b, t1));
            skinHere = skin + (min(skin, skinWeight(j)) - skin) * e;
        }
        float hold = DEHAZE_SKIN_KEEP * skinHere * (1.0 - uSkinAir * e * sstep(DEHAZE_SKIN_HAZE_LOW, DEHAZE_SKIN_HAZE_HIGH, veilShare(veil, uClearAir)));
        float g = hazeFloor(s, cv) * (1.0 - hold);
        float b = hazeBlack(s, t0) * (1.0 - cv);
        float k = sstep(DEHAZE_CLEAR_VEIL, DEHAZE_HAZY_VEIL, cv);
        float yd = clearHaze(y, g, b, k);
        vec3 full = vec3(clearHaze(c.r, g, b, k), clearHaze(c.g, g, b, k), clearHaze(c.b, g, b, k));
        float fy = lum(full);
        float kf = fy > MIN_LUM ? yd / fy : 0.0;
        float kl = y > MIN_LUM ? yd / y : 0.0;
        float m = DEHAZE_COLOUR_SHARE * (1.0 - 0.8 * skinHere);
        float ta = e > 0.0 ? modelTransmission(s * (1.0 - hold), veil) : 1.0;
        float yb = pow(max(lumP(y) + shift, 0.0), DH_GAMMA);
        float share = y > MIN_LUM ? yb / y : 1.0;
        float ny = lum(nearC);
        bool hasNear = uDehaze > 0.0 && ny > MIN_LUM;
        vec3 cb = hasNear ? max(nearC, vec3(0.0)) * (yb / ny) : c * share;
        vec3 o = clearColour(c, full, kl, kf, m, e, ta);
        if (uNoiseGain < 1.0e37 && y > MIN_LUM) {
            vec3 cb0 = cb;
            float ydb = clearHaze(yb, g, b, k);
            vec3 fullB = vec3(clearHaze(cb.r, g, b, k), clearHaze(cb.g, g, b, k), clearHaze(cb.b, g, b, k));
            float fyb = lum(fullB);
            float kfb = fyb > MIN_LUM ? ydb / fyb : 0.0;
            float klb = yb > MIN_LUM ? ydb / yb : 0.0;
            vec3 bc = clearColour(cb, fullB, klb, kfb, m, e, ta);
            // Mirrors DevelopKernel.dehaze: the base's own noise, lifted by its clearing slope,
            // takes its share of the budget first.
            float sg = sigmaAt(near);
            float ng = max(DEHAZE_DETAIL_BUDGET / sg, DEHAZE_DETAIL_GAIN_MIN);
            float dg = ng;
            if (yb > MIN_LUM) {
                float pbOut = lumP(lum(bc));
                float ys = pow(lumP(yb) + DEHAZE_STEP, DH_GAMMA);
                vec3 cs = cb0 * (ys / yb);
                float yds = clearHaze(ys, g, b, k);
                vec3 fullS = vec3(clearHaze(cs.r, g, b, k), clearHaze(cs.g, g, b, k), clearHaze(cs.b, g, b, k));
                float fys = lum(fullS);
                vec3 sc = clearColour(cs, fullS, ys > MIN_LUM ? yds / ys : 0.0, fys > MIN_LUM ? yds / fys : 0.0, m, e, ta);
                float rb = max(lumP(lum(sc)) - pbOut, 0.0) / DEHAZE_STEP * uBaseShare;
                dg = sqrt(max(ng * ng - rb * rb, 1.0));
            }
            o = capDetail(o, bc, lumP(y) - lumP(yb), sg, dg);
            if (hasNear) o = capColour(o, bc, c, cb0, sigmaAt(near), near);
        }
        return o;
    }
    float cover = min(hazeBlack(a, t0) * DEHAZE_VEIL, DEHAZE_VEIL_MAX);
    vec3 p = pow(max(c, vec3(0.0)), vec3(DH_INV_GAMMA));
    vec3 pa = pow(max(uAir, vec3(0.0)), vec3(DH_INV_GAMMA));
    return pow(max(p + (pa - p) * cover, vec3(0.0)), vec3(DH_GAMMA));
}

float vignetteStops(float px, float py) {
    float longSide = max(uVigSize.x, uVigSize.y);
    float circle = max(uVigRound, 0.0);
    float sx = 1.0 + (uVigSize.x / longSide - 1.0) * circle;
    float sy = 1.0 + (uVigSize.y / longSide - 1.0) * circle;
    float e = 2.0 + 6.0 * max(-uVigRound, 0.0);
    vec2 q = vec2(px, py) * uPhoto - uVigCentre;
    float dx = abs(dot(uVigInvA, q) * sx);
    float dy = abs(dot(uVigInvB, q) * sy);
    float d = pow(pow(dx, e) + pow(dy, e), 1.0 / e) / pow(pow(sx, e) + pow(sy, e), 1.0 / e);
    float start = 0.15 + 0.75 * uVigMid;
    float width = 0.05 + 0.9 * uVigFeather;
    float fall = sstep(start - width * 0.5, start + width * 0.5 + 0.15, d);
    return uVignette * (uVignette < 0.0 ? VIGNETTE_DARK : VIGNETTE_LIGHT) * fall;
}

vec3 shoulder(vec3 c) {
    float peak = max(c.r, max(c.g, c.b));
    if (peak <= uKnee) return c;
    float range = 1.0 - uKnee;
    float x = clamp((peak - uKnee) / range, 0.0, uShoulderWidth);
    float compressed = uKnee + range * x * (1.0 + x / (uShoulderWidth * uShoulderWidth)) / (1.0 + x);
    float k = compressed / peak;
    float whiten = clamp((peak - 1.0) / (uHeadroom - 1.0), 0.0, 1.0) * 0.6;
    vec3 v = c * k;
    return v + (compressed - v) * whiten;
}

bool inGamut(vec3 c) {
    return c.r >= -1e-4 && c.r <= 1.0001 && c.g >= -1e-4 && c.g <= 1.0001 && c.b >= -1e-4 && c.b <= 1.0001;
}

// The mixer's weight on colour k at [hue]: 1 at its centre, easing to 0 at the next centre either
// side, as DevelopColour.band and blend. Written as a weight per colour, read with the loop index, so
// no out parameter and no computed index into a uniform array: the emulator's GLSL translator got
// those wrong on bright saturated colours (the hue shift went missing).
float mixWeight(float h, int k) {
    float c = mixC(k);
    float next = k == 7 ? mixC(0) + 360.0 : mixC(k + 1);
    float prev = k == 0 ? mixC(7) : mixC(k - 1);
    float prevEnd = k == 0 ? mixC(0) + 360.0 : c;
    float w = 0.0;
    if (h >= c && h < next) {
        float t = clamp((h - c) / (next - c), 0.0, 1.0);
        w = 1.0 - t * t * (3.0 - 2.0 * t);
    }
    if (h >= prev && h < prevEnd) {
        float t = clamp((h - prev) / (prevEnd - prev), 0.0, 1.0);
        w = t * t * (3.0 - 2.0 * t);
    }
    return w;
}

float mixHue01(float hue) {
    float h = mod(hue, 360.0);
    if (h < 0.0) h += 360.0;
    if (h < mixC(0)) h += 360.0;
    return h;
}

vec3 mixAt(float hue) {
    float h = mixHue01(hue);
    vec3 r = vec3(0.0);
    for (int k = 0; k < 8; k++) {
        float w = mixWeight(h, k);
        r += w * vec3(uMixHue[k], uMixSat[k], uMixLum[k]);
    }
    return r;
}

float monoAt(float hue) {
    float h = mixHue01(hue);
    float r = 0.0;
    for (int k = 0; k < 8; k++) r += mixWeight(h, k) * uMonoMix[k];
    return r;
}

float fitChromaRoom(float l, float ha, float hb, float target, float base, float room) {
    float lo = 0.0;
    float hi = 0.5;
    for (int i = 0; i < GAMUT_STEPS + 2; i++) {
        float mid = 0.5 * (lo + hi);
        if (inGamut(fromOklab(l, ha * mid, hb * mid))) lo = mid; else hi = mid;
    }
    float cMax = max(min(base, lo), room * lo);
    float knee = min(GAMUT_KNEE * cMax, base);
    if (target > knee && cMax > knee + 1e-5) {
        return knee + (cMax - knee) * tanhSafe((target - knee) / (cMax - knee));
    }
    return min(target, max(cMax, knee));
}

float fitChroma(float l, float ha, float hb, float target, float base) { return fitChromaRoom(l, ha, hb, target, base, 1.0); }

float lighten(float v, float gain) { return gain * v / (1.0 + (gain - 1.0) * v); }

vec3 colourAdjust(float skin, vec3 c) {
    vec3 lab = toOklab(c);
    float chroma = sqrt(lab.y * lab.y + lab.z * lab.z);
    if (uMono == 1) {
        float y = lum(c);
        if (uMonoMixOn == 1 && chroma > 1e-5) {
            float hue = degrees(atan(lab.z, lab.y));
            float stops = monoAt(hue) * sstep(0.02, 0.15, chroma);
            y = stops > 0.0 ? lighten(y, exp2(stops * MONO_LIFT)) : y * exp2(stops);
        }
        return vec3(clamp(y, 0.0, 1.0));
    }
    if (chroma < 1e-5) return c;
    float l = lab.x;
    float ha = lab.y / chroma;
    float hb = lab.z / chroma;
    float fac = 1.0;
    if (uMixOn == 1) {
        float hue = degrees(atan(lab.z, lab.y));
        vec3 mixed = mixAt(hue);
        float colourful = sstep(0.01, 0.06, chroma);
        float shifted = radians(hue + mixed.x * colourful);
        ha = cos(shifted);
        hb = sin(shifted);
        fac = 1.0 + mixed.y;
        float mixLum = mixed.z * colourful;
        l = clamp(mixLum > 0.0 ? lighten(l, exp2(mixLum * MIX_LIFT)) : l * exp2(mixLum / 3.0), 0.0, 1.0);
    }
    fac *= uSaturation > 0.0 ? 1.0 + uSaturation * SATURATION_UP * (1.0 - 0.45 * skin) : 1.0 + uSaturation;
    if (uVibrance > 0.0) {
        float muted = 1.0 - sstep(0.02, 0.2, chroma);
        fac *= 1.0 + uVibrance * VIBRANCE_UP * muted * (1.0 - 0.7 * skin);
    } else {
        fac *= 1.0 + uVibrance * VIBRANCE_DOWN;
    }
    float target = chroma * fac;
    if (fac > 1.0 || uMixOn == 1) target = fitChroma(l, ha, hb, target, chroma);
    return clamp(fromOklab(l, ha * target, hb * target), 0.0, 1.0);
}

vec3 grade(vec3 c) {
    float y = lum(c);
    float p = pow(max(y, 0.0), INV_GAMMA);
    float w = uGradeZones.z;
    float sW = 1.0 - sstep(uGradeZones.x - w, uGradeZones.x + w, p);
    float hW = sstep(uGradeZones.y - w, uGradeZones.y + w, p);
    float mW = max(0.0, 1.0 - sW - hW);
    float total = sW + mW + hW;
    vec3 d = (sW * uGradeS + mW * uGradeM + hW * uGradeH) / total + uGradeG;
    vec3 lab = toOklab(c);
    float l0 = lab.x;
    float chroma0 = sqrt(lab.y * lab.y + lab.z * lab.z);
    float fade = sstep(0.0, 0.25, l0) * (1.0 - 0.6 * sstep(0.85, 1.0, l0));
    float a = lab.y + d.x * fade;
    float b = lab.z + d.y * fade;
    float l = clamp(l0 + d.z * 4.0 * l0 * (1.0 - l0), 0.0, 1.0);
    float chroma = sqrt(a * a + b * b);
    vec3 outC;
    if (chroma > 1e-5) {
        float ha = a / chroma;
        float hb = b / chroma;
        float target = fitChromaRoom(l, ha, hb, chroma, min(chroma, chroma0), GRADE_ROOM);
        outC = fromOklab(l, ha * target, hb * target);
    } else {
        outC = fromOklab(l, 0.0, 0.0);
    }
    return clamp(outC, 0.0, 1.0);
}

// The tone curves: a SIZE x 3 float texture (base curve, brightness curve, channel curves), read on sRGB brightness.
float curveTap(float e, int ch, int row) {
    float t = clamp(e, 0.0, 1.0) * ${ToneCurves.SIZE - 1}.0;
    int i0 = min(int(floor(t)), ${ToneCurves.SIZE - 2});
    float f = t - float(i0);
    vec4 a = texelFetch(uCurve, ivec2(i0, row), 0);
    vec4 b = texelFetch(uCurve, ivec2(i0 + 1, row), 0);
    float av = ch == 0 ? a.r : (ch == 1 ? a.g : a.b);
    float bv = ch == 0 ? b.r : (ch == 1 ? b.g : b.b);
    return av + (bv - av) * f;
}

vec3 curveRow(vec3 c, int row) {
    return vec3(
        srgbToLinear(curveTap(linearToSrgb(c.r), 0, row)),
        srgbToLinear(curveTap(linearToSrgb(c.g), 1, row)),
        srgbToLinear(curveTap(linearToSrgb(c.b), 2, row)));
}

// DevelopKernel.brightnessCurve: the curve's gain on luminance for every channel, colour kept.
vec3 brightnessCurve(vec3 c) {
    float y = lum(c);
    if (y <= MIN_LUM) {
        float y0 = max(y, 0.0);
        float add = srgbToLinear(curveTap(linearToSrgb(y0), 0, 1)) - y0;
        return clamp(c + vec3(add), 0.0, 1.0);
    }
    float y2 = srgbToLinear(curveTap(linearToSrgb(min(y, 1.0)), 0, 1));
    float top = max(c.r, max(c.g, c.b));
    float gain = y2 / y;
    float v = gain * top;
    float knee = max(y2, CURVE_KNEE);
    if (v > knee) gain = knee < 0.999 ? (knee + (1.0 - knee) * tanhSafe((v - knee) / (1.0 - knee))) / top : 1.0 / top;
    c = clamp(c * gain, 0.0, 1.0);
    float yc = lum(c);
    if (yc < y2 && yc < 1.0) {
        float t = sstep(CURVE_WHITE_FROM, 1.0, y2) * (y2 - yc) / (1.0 - yc);
        c += (vec3(1.0) - c) * t;
    }
    return c;
}

vec3 applyCurve(vec3 c) {
    if (uCurvePre == 1) c = curveRow(c, 0);
    if (uCurveTone == 1) c = brightnessCurve(c);
    if (uCurvePost == 1) c = curveRow(c, 2);
    return c;
}

void main() {
    ivec2 lp = ivec2(gl_FragCoord.xy) + uCore;
    ivec2 g = uOrigin + lp;
    vec4 base = texelFetch(uLin, lp, 0);
    vec4 blurs = texelFetch(uBlur, lp, 0);
    float ip = base.a;
    float textureBlur = uTexture != 0.0 ? blurs.x : ip;
    float textureFine = uTexture != 0.0 ? blurs.z : ip;
    float sharpenBlur = uSharpen > 0.0 ? blurs.y : ip;
    float pMin = ip;
    float pMax = ip;
    float gradient = 0.0;
    if (uSharpen > 0.0) {
        pMin = 3.402823e38;
        pMax = -3.402823e38;
        for (int dy = -1; dy <= 1; dy++) {
            int yy = clamp(lp.y + dy, 0, uSize.y - 1);
            for (int dx = -1; dx <= 1; dx++) {
                float v = texelFetch(uLin, ivec2(clamp(lp.x + dx, 0, uSize.x - 1), yy), 0).a;
                pMin = min(pMin, v);
                pMax = max(pMax, v);
            }
        }
        if (uMaskingOn == 1) {
            float gx = texelFetch(uBlur, ivec2(min(lp.x + 1, uSize.x - 1), lp.y), 0).g - texelFetch(uBlur, ivec2(max(lp.x - 1, 0), lp.y), 0).g;
            float gy = texelFetch(uBlur, ivec2(lp.x, min(lp.y + 1, uSize.y - 1)), 0).g - texelFetch(uBlur, ivec2(lp.x, max(lp.y - 1, 0)), 0).g;
            gradient = 0.5 * sqrt(gx * gx + gy * gy);
        }
    }
    float pu = (float(g.x) + 0.5) / uScale / uPhoto.x;
    float pv = (float(g.y) + 0.5) / uScale / uPhoto.y;
    // The analysis textures are read here, for every pixel, and only used inside the branches below:
    // the Android emulator's GLSL translator returned wrong values for these reads made inside a branch
    // (Highlights, Shadows, Clarity and Dehaze were off while the same reads outside one were exact).
    vec4 guideHere = guideAt(pu * uGuideCells.x - 0.5, pv * uGuideCells.y - 0.5);
#ifndef NO_DEHAZE
    // Dehaze's reads, left out of the program compiled for Dehaze at 0 (DevelopGpu's mainNoDehaze),
    // which then does not pay for five texture reads and a power per pixel it would not use.
    vec4 hazeHere = hazeAt(pu * uHazeCells.x - 0.5, pv * uHazeCells.y - 0.5);
    vec4 skyHere = skyMatteAt(pu * uHazeCells.x - 0.5, pv * uHazeCells.y - 0.5);
    // The region's floor and sky are read off the photo's own pixel, before white balance and exposure.
    float guideY = linearToSrgb(clamp(lum(base.rgb), 0.0, 1.0));
    float veilHere = clamp(hazeHere.z * guideY + hazeHere.w, 0.0, 1.0);
    float skyShare = sstep(SKY_MATTE_LO, SKY_MATTE_HI, skyHere.x * guideY + skyHere.y);
    float hazeShift = (uDehaze > 0.0 ? blurs.w : ip) - ip;
    // The neighbourhood's own colour at Dehaze's base scale (passes 3c and 3d), read outside any branch.
    vec3 nearC = texelFetch(uHazeRgb, lp, 0).rgb;
    // The skin mask (1x1 zero without one), read outside any branch like the reads above.
    float skinGuard = clamp(skinGuardAt(pu * uSkinGuardCells.x - 0.5, pv * uSkinGuardCells.y - 0.5).x, 0.0, 1.0);
#endif
    float edgeHere = edgeAt(pu * uGuideCells.x - 0.5, pv * uGuideCells.y - 0.5).x;

    vec3 c = base.rgb;
    // 1. White balance and exposure.
#ifndef NO_EXPOSURE
    if (uWbOn == 1) {
        c = liftNegative(vec3(dot(uWb0, c), dot(uWb1, c), dot(uWb2, c)));
#ifndef NO_DEHAZE
        nearC = liftNegative(vec3(dot(uWb0, nearC), dot(uWb1, nearC), dot(uWb2, nearC)));
#endif
    }
    c *= uExpGain;
#ifndef NO_DEHAZE
    nearC *= uExpGain;
#endif
#endif

    float skin = uNeedSkin == 1 ? skinWeight(c) : 0.0;
    float y0 = lum(c);
    float logY = log2(max(y0, MIN_LUM));
    float toneBase = 0.0;
    float clarityBase = 0.0;
    float clarityEdge = 0.0;
#ifndef NO_GUIDE
    if (uNeedTone == 1 || uNeedClarity == 1) {
        vec4 gd = guideHere;
        if (uNeedTone == 1) {
            toneBase = gd.x * logY + gd.y + uEv * (1.0 - gd.x);
            toneBase += (logY - toneBase) * TONE_EDGE * sstep(EDGE_CALM_FROM, EDGE_CALM_TO, gd.x);
        }
        if (uNeedClarity == 1) {
            clarityBase = gd.z * logY + gd.w + uEv * (1.0 - gd.z);
            clarityEdge = edgeHere;
        }
    }
#endif

    // 2. Dehaze.
#ifndef NO_DEHAZE
    if (uDehaze != 0.0) {
        vec3 beforeDehaze = c;
        c = dehaze(uDehaze, hazeHere.x, skin, c, veilHere, skyShare, clamp(hazeHere.y, 0.0, 1.0), hazeShift, ip + hazeShift, nearC);
        if (uSkinGuardOn == 1 && uDehaze > 0.0 && skinGuard > 0.0) c = guardSkin(beforeDehaze, c, skinGuard);
    }
#endif

    // 3. Highlights, shadows, clarity.
    float stops = 0.0;
#ifndef NO_TONE
    if (uNeedTone == 1) {
        float p = perceptual(toneBase) / clamp(uTopNow, HIGHLIGHT_REF_MIN, 1.0);
        if (uHighlights < 0.0) {
            float w = sstep(0.55, 0.97, p) * (1.0 - HIGHLIGHTS_TOP * sstep(0.9, 1.0, p));
            float detail = clamp(logY - toneBase, -1.0, 1.0);
            stops += uHighlights * HIGHLIGHTS_DOWN * w - uHighlights * 0.25 * w * detail;
        } else if (uHighlights > 0.0) {
            float w = sstep(0.45, 0.85, p) * (1.0 - HIGHLIGHTS_UP_TOP * sstep(0.8, 1.0, p));
            stops += uHighlights * HIGHLIGHTS_UP * w;
        }
        if (uShadows != 0.0) {
            float w = 1.0 - sstep(0.04, 0.6, p);
            stops += uShadows * (uShadows > 0.0 ? SHADOWS_UP : SHADOWS_DOWN) * w;
        }
    }
    if (uNeedClarity == 1) {
        float p = perceptual(clarityBase);
        float mid = sstep(0.02, 0.2, p) * (1.0 - sstep(0.8, 0.98, p));
        float k = uClarity > 0.0 ? CLARITY_UP : CLARITY_DOWN;
        float detail = CLARITY_DETAIL * tanhSafe((logY - clarityBase) / CLARITY_DETAIL);
        float boost = uClarity * k * detail * mid
            * (1.0 - sstep(CLARITY_CALM_FROM, CLARITY_CALM_TO, clarityEdge));
        stops += CLARITY_LIMIT * tanhSafe(boost / CLARITY_LIMIT);
    }
#endif
    if (stops != 0.0) c *= exp2(stops);
#ifdef DEBUG_TONE
    {
        vec3 dv = vec3(0.5 + toneBase / 16.0, perceptual(toneBase) / clamp(uTopNow, HIGHLIGHT_REF_MIN, 1.0), 0.5 + stops / 4.0);
        outColor = vec4(floor(clamp(dv, 0.0, 1.0) * 255.0 + 0.5) / 255.0, 1.0);
        return;
    }
#endif

    // 4. Texture and sharpening.
#ifndef NO_DETAIL
    if (uNeedDetail == 1 && ip > MIN_P) {
        float delta = 0.0;
        if (uTexture != 0.0) {
            float d = textureFine - textureBlur;
            float gated = gate(d, TEXTURE_GATE);
            float k = uTexture > 0.0 ? TEXTURE_UP : TEXTURE_DOWN * exp(-(d / 0.12) * (d / 0.12));
            delta += TEXTURE_LIMIT * tanhSafe(uTexture * k * gated / TEXTURE_LIMIT);
        }
        if (uSharpen > 0.0) {
            float d = ip - sharpenBlur;
            float mask = uMaskingOn == 1 ? sstep(uMaskLow, uMaskHigh, gradient) : 1.0;
            float target = ip + uSharpen * SHARPEN_GAIN * gate(d, uSharpenGate) * mask;
            float slack = HALO_SLACK * (pMax - pMin) + 0.01;
            delta += clamp(target, pMin - slack, pMax + slack) - ip;
        }
        if (delta != 0.0) c *= pow(max(ip + delta, 0.0) / ip, 2.2);
    }
#endif

    // 5. Contrast, whites, blacks.
#ifndef NO_CURVE
    if (uNeedCurve == 1) {
        float y = lum(c);
        float v = pow(max(y, 0.0), INV_GAMMA);
        float v2 = v;
        if (uContrast != 0.0 && v2 <= 1.0) v2 = contrastCurve(v2, uContrast);
        if (uWhites != 0.0) {
            float ref = clamp(uTopNow, WHITES_REF_MIN, 1.0);
            float w = sstep(0.5, 1.0, min(v2 / ref, 1.0));
            v2 = uWhites > 0.0
                ? v2 * (1.0 + uWhites * WHITES_UP * w) + uWhites * WHITES_LIFT * (1.0 - ref) * w * max(1.0 - v2, 0.0)
                : v2 + uWhites * WHITES_DOWN * w * v2;
        }
        if (uBlacks != 0.0) {
            float w = 1.0 - sstep(0.0, 0.45, v2);
            v2 = uBlacks < 0.0 ? v2 * (1.0 + uBlacks * BLACKS_DOWN * w) : v2 + uBlacks * BLACKS_UP * w * (1.0 - min(v2, 1.0));
        }
        if (v2 != v) {
            if (y > MIN_LUM) c *= pow(max(v2, 0.0) / v, 2.2);
            else c += pow(max(v2, 0.0), 2.2) - y;
        }
    }

#endif
    // 6. Vignette and shoulder.
#ifndef NO_VIGNETTE
    if (uVignette != 0.0) {
        float vs = vignetteStops(pu, pv);
        if (uVignette < 0.0 && uVigHighlights > 0.0) {
            float bright = perceptual(log2(max(lum(c), MIN_LUM)));
            vs *= 1.0 - uVigHighlights * sstep(0.55, 1.0, bright);
        }
        c *= exp2(vs);
    }
    if (uShoulderOn == 1) c = shoulder(c);
#endif
    c = clamp(c, 0.0, 1.0);

    // 6b. Tone curves.
    if (uCurveOn == 1) c = applyCurve(c);

    // 7. Colour: black and white or the colour mixer, vibrance and saturation, then grading.
#ifndef NO_COLOUR
    if (uNeedChroma == 1) c = colourAdjust(skin, c);
#endif
#ifndef NO_GRADE
    if (uGradeOn == 1) c = grade(c);
#endif

    // 8. Encode and grain.
    c = clamp(c, 0.0, 1.0);
    vec3 e = vec3(linearToSrgb(c.r), linearToSrgb(c.g), linearToSrgb(c.b));
#ifndef NO_GRAIN
    if (uGrain > 0.0) {
        float gx = (float(g.x) + 0.5) / uGrainCell;
        float gy = (float(g.y) + 0.5) / uGrainCell;
        float n1 = valueNoise(gx, gy);
        float n2 = valueNoise(gx * 2.3 + 17.3, gy * 2.3 + 5.7);
        float n = n1 + (0.6 * n1 + 0.5 * n2 - n1) * uGrainRough;
        float l = lum(e);
        float d = uGrain * GRAIN_STRENGTH * (0.3 + 0.7 * clamp(4.0 * l * (1.0 - l), 0.0, 1.0)) * n;
        e += d;
    }
#endif
    e = clamp(e, 0.0, 1.0);

    // Quantize with dither, and the clipping warning.
#ifdef NO_DITHER
    float dt = 0.0;
#else
    float dt = hash(g.x + 7919, g.y + 104729) * DITHER;
#endif
    vec3 q = clamp(e + dt, 0.0, 1.0);
    if (uClipping == 1) {
        float peak = max(e.r, max(e.g, e.b));
        if (peak >= CLIP_HIGH) q = vec3(1.0, 0.15, 0.15);
        else if (min(e.r, min(e.g, e.b)) <= CLIP_LOW) q = vec3(0.15, 0.4, 1.0);
    }
    outColor = vec4(floor(q * 255.0 + 0.5) / 255.0, 1.0);
}
"""

    /**
     * The colour mixer band centres as a function, not a constant array: some GLSL translators (the
     * Android emulator) mishandle global arrays and globals written in functions.
     */
    private fun mixCentres(): String = "float mixC(int k) {\n" +
        DevelopColour.CENTRES.dropLast(1).mapIndexed { i, c -> "    if (k == $i) return ${f(c)};\n" }.joinToString("") +
        "    return ${f(DevelopColour.CENTRES.last())};\n}"

    /**
     * Bilinear read of one analysis texture as [name](gx, gy), with clamped edges as
     * DevelopAnalysis.bilinear. One function per texture, naming its sampler directly: the Android
     * emulator's GLSL translator returned wrong values from a shared function taking the sampler as a
     * parameter (Highlights, Shadows, Clarity and Dehaze off on API 35, depending on code layout on 34).
     */
    private fun bilinearFor(name: String, sampler: String): String = """
vec4 $name(float gx, float gy) {
    ivec2 size = textureSize($sampler, 0);
    float x = clamp(gx, 0.0, float(size.x - 1));
    float y = clamp(gy, 0.0, float(size.y - 1));
    int x0 = int(floor(x));
    int y0 = int(floor(y));
    int x1 = min(x0 + 1, size.x - 1);
    int y1 = min(y0 + 1, size.y - 1);
    float fx = x - float(x0);
    float fy = y - float(y0);
    vec4 t00 = texelFetch($sampler, ivec2(x0, y0), 0);
    vec4 t10 = texelFetch($sampler, ivec2(x1, y0), 0);
    vec4 t01 = texelFetch($sampler, ivec2(x0, y1), 0);
    vec4 t11 = texelFetch($sampler, ivec2(x1, y1), 0);
    vec4 upper = t00 + (t10 - t00) * fx;
    vec4 lower = t01 + (t11 - t01) * fx;
    return upper + (lower - upper) * fy;
}
"""

    // --- Uniform values -------------------------------------------------------------------

    private fun fl(name: String, v: Float) = GlUniform(name, GlUniform.Kind.FLOAT, floatArrayOf(v))
    private fun v2(name: String, a: Float, b: Float) = GlUniform(name, GlUniform.Kind.VEC2, floatArrayOf(a, b))
    private fun v3(name: String, a: Float, b: Float, c: Float) = GlUniform(name, GlUniform.Kind.VEC3, floatArrayOf(a, b, c))
    private fun arr(name: String, v: FloatArray) = GlUniform(name, GlUniform.Kind.FLOAT_ARRAY, v.copyOf(BlurKernel.MAX_TAPS + 1))
    private fun eight(name: String, v: FloatArray) = GlUniform(name, GlUniform.Kind.FLOAT_ARRAY, v.copyOf(8))
    private fun i1(name: String, v: Int) = GlUniform(name, GlUniform.Kind.INT, ints = intArrayOf(v))
    private fun i1(name: String, v: Boolean) = i1(name, if (v) 1 else 0)
    private fun iv2(name: String, a: Int, b: Int) = GlUniform(name, GlUniform.Kind.IVEC2, ints = intArrayOf(a, b))

    /**
     * Uniforms for [DEBLOCK_H] ([horizontal]) or [DEBLOCK_V] on a region [width]×[height] whose
     * pixel (0, 0) is pixel ([originX], [originY]) of the photo; null when that axis has no grid.
     */
    fun deblockUniforms(u: DevelopUniforms, width: Int, height: Int, originX: Int, originY: Int, horizontal: Boolean): List<GlUniform>? {
        val grid = u.frame.blocks ?: return null
        val phase = if (horizontal) grid.phaseX else grid.phaseY
        if (!u.deblock || phase < 0) return null
        val offset = Math.floorMod((if (horizontal) originX else originY) - phase, Deblock.BLOCK)
        return listOf(iv2("uSize", width, height), i1("uOffset", offset))
    }

    /** Uniforms for [NOISE_H], [NOISE_V_DECODE] and [DECODE], on a region [width]×[height]. */
    fun noiseUniforms(u: DevelopUniforms, width: Int, height: Int): List<GlUniform> = listOf(
        iv2("uSize", width, height),
        i1("uLumaOn", u.lumaNoise > 0f),
        i1("uChromaOn", u.colorNoise > 0f),
        i1("uLumaTaps", u.lumaKernel.taps),
        i1("uLumaStride", u.lumaKernel.stride),
        arr("uLumaW", u.lumaKernel.weights),
        i1("uChromaTaps", u.chromaKernel.taps),
        i1("uChromaStride", u.chromaKernel.stride),
        arr("uChromaW", u.chromaKernel.weights),
        fl("uInvL", 1f / (2f * u.lumaRange * u.lumaRange)),
        fl("uInvC", 1f / (2f * u.chromaRange * u.chromaRange)),
        fl("uLumaBlend", u.lumaBlend),
        fl("uChromaBlend", u.chromaBlend),
    )

    /** Uniforms for [BLUR_H] and [BLUR_V]. */
    fun blurUniforms(u: DevelopUniforms, width: Int, height: Int): List<GlUniform> = listOf(
        iv2("uSize", width, height),
        i1("uTexOn", u.texture != 0f),
        i1("uShOn", u.sharpen > 0f),
        i1("uTexTaps", u.textureKernel.taps),
        i1("uTexStride", u.textureKernel.stride),
        arr("uTexW", u.textureKernel.weights),
        i1("uShTaps", u.sharpenKernel.taps),
        i1("uShStride", u.sharpenKernel.stride),
        arr("uShW", u.sharpenKernel.weights),
        i1("uFineTaps", u.textureFineKernel.taps),
        i1("uFineStride", u.textureFineKernel.stride),
        arr("uFineW", u.textureFineKernel.weights),
        i1("uHzOn", u.dehaze > 0f),
        i1("uHzTaps", u.dehazeKernel.taps),
        i1("uHzStride", u.dehazeKernel.stride),
        arr("uHzW", u.dehazeKernel.weights),
    )

    /** Whether the blur passes have anything to do. */
    fun needsBlur(u: DevelopUniforms): Boolean = u.texture != 0f || u.sharpen > 0f || u.dehaze > 0f

    /**
     * Uniforms for [MAIN]. The region is [width]×[height]; its pixel (0, 0) is pixel
     * ([originX], [originY]) of the whole developed image, and the pass writes the part that
     * starts at ([coreLeft], [coreTop]).
     */
    fun mainUniforms(
        u: DevelopUniforms,
        a: DevelopAnalysis,
        width: Int,
        height: Int,
        originX: Int,
        originY: Int,
        coreLeft: Int,
        coreTop: Int,
    ): List<GlUniform> {
        val w = u.wb
        return listOf(
            iv2("uSize", width, height),
            iv2("uOrigin", originX, originY),
            iv2("uCore", coreLeft, coreTop),
            fl("uScale", u.frame.scale),
            v2("uPhoto", u.frame.photoWidth, u.frame.photoHeight),
            v2("uGuideCells", a.guideCellsX, a.guideCellsY),
            v2("uHazeCells", a.hazeCellsX, a.hazeCellsY),
            v3("uAir", a.air[0], a.air[1], a.air[2]),
            fl("uVeil", a.veil),
            v3("uClearAir", a.clearAir[0], a.clearAir[1], a.clearAir[2]),
            fl("uPeak", a.peak),
            fl("uSkinAir", a.skinAir),
            i1("uSkinGuardOn", a.skinGuard != null),
            v2("uSkinGuardCells", (a.skinGuard?.width ?: 1).toFloat(), (a.skinGuard?.height ?: 1).toFloat()),
            fl("uDehazeGain", DevelopKernel.dehazeGain(a, u)),
            fl("uNoiseGain", DevelopKernel.dehazeNoiseGain(a, u)),
            fl("uBaseShare", DevelopKernel.baseNoiseShare(u.dehazeKernel)),
            eight("uSigmaBins", DevelopKernel.dehazeSigmaBins(a, u)),
            fl("uTopNow", a.top * u.expGainP),
            i1("uWbOn", u.wbOn),
            v3("uWb0", w[0], w[1], w[2]),
            v3("uWb1", w[3], w[4], w[5]),
            v3("uWb2", w[6], w[7], w[8]),
            fl("uEv", u.ev),
            fl("uExpGain", u.expGain),
            fl("uDehaze", u.dehaze),
            fl("uHighlights", u.highlights),
            fl("uShadows", u.shadows),
            fl("uClarity", u.clarity),
            fl("uTexture", u.texture),
            fl("uContrast", u.contrast),
            fl("uWhites", u.whites),
            fl("uBlacks", u.blacks),
            fl("uVibrance", u.vibrance),
            fl("uSaturation", u.saturation),
            fl("uSharpen", u.sharpen),
            fl("uSharpenGate", u.sharpenGate),
            i1("uMaskingOn", u.maskingOn),
            fl("uMaskLow", u.maskLow),
            fl("uMaskHigh", u.maskHigh),
            fl("uVignette", u.vignette),
            fl("uVigMid", u.vignetteMidpoint),
            fl("uVigFeather", u.vignetteFeather),
            fl("uVigRound", u.vignetteRoundness),
            fl("uVigHighlights", u.vignetteHighlights),
            v2("uVigCentre", u.vigCx, u.vigCy),
            v2("uVigInvA", u.vigInv[0], u.vigInv[1]),
            v2("uVigInvB", u.vigInv[2], u.vigInv[3]),
            v2("uVigSize", u.vigWidth, u.vigHeight),
            fl("uGrain", u.grain),
            fl("uGrainRough", u.grainRoughness),
            fl("uGrainCell", u.grainCell),
            i1("uNeedSkin", u.needSkin),
            i1("uNeedTone", u.needTone),
            i1("uNeedClarity", u.needClarity),
            i1("uNeedDetail", u.needDetail),
            i1("uNeedCurve", u.needCurve),
            i1("uNeedChroma", u.needChroma),
            i1("uShoulderOn", u.shoulderOn),
            fl("uKnee", u.knee),
            fl("uHeadroom", u.headroom),
            fl("uShoulderWidth", u.shoulderWidth),
            i1("uClipping", u.clipping),
            i1("uMono", u.mono),
            i1("uMonoMixOn", u.monoMixOn),
            eight("uMonoMix", u.monoMix),
            i1("uMixOn", u.mixOn),
            eight("uMixHue", u.mixHue),
            eight("uMixSat", u.mixSaturation),
            eight("uMixLum", u.mixLuminance),
            i1("uGradeOn", u.gradeOn),
            v3("uGradeS", u.gradeShadows[0], u.gradeShadows[1], u.gradeShadows[2]),
            v3("uGradeM", u.gradeMidtones[0], u.gradeMidtones[1], u.gradeMidtones[2]),
            v3("uGradeH", u.gradeHighlights[0], u.gradeHighlights[1], u.gradeHighlights[2]),
            v3("uGradeG", u.gradeGlobal[0], u.gradeGlobal[1], u.gradeGlobal[2]),
            v3("uGradeZones", u.gradeLow, u.gradeHigh, u.gradeWidth),
            i1("uCurveOn", u.curveOn),
            i1("uCurvePre", u.curves?.pre != null),
            i1("uCurveTone", u.curves?.tone != null),
            i1("uCurvePost", u.curves?.post != null),
        )
    }

    /** The guide planes packed for one RGBA float texture: tone A, tone B, clarity A, clarity B. */
    /**
     * The haze grid as RGBA texels for [MAIN]'s uHaze: the transmission, the evidence of haze, and
     * the region floor's slope and offset ([DevelopAnalysis.veilAt]). Without regions the floor is
     * the photo's own everywhere (slope 0, offset [DevelopAnalysis.veil]) and the evidence 0.
     */
    fun hazeTexels(a: DevelopAnalysis): FloatArray {
        val n = a.haze.size
        for (p in listOfNotNull(a.evidence, a.veilA, a.veilB)) require(p.size == n) { "haze planes must share the haze grid" }
        val out = FloatArray(n * 4)
        // The regional veil is used only when both of its planes are there; otherwise the flat one.
        val veilA = a.veilA
        val veilB = a.veilB
        val regions = veilA != null && veilB != null
        for (i in 0 until n) {
            out[i * 4] = a.haze.values[i]
            out[i * 4 + 1] = a.evidence?.values?.get(i) ?: 0f
            out[i * 4 + 2] = if (regions) veilA.values[i] else 0f
            out[i * 4 + 3] = if (regions) veilB.values[i] else a.veil
        }
        return out
    }

    /** The sky matte's slope and offset on the haze grid ([DevelopAnalysis.skyAt]) as RG texels; zero without a sky. */
    fun skyTexels(a: DevelopAnalysis): FloatArray {
        val n = a.haze.size
        val sa = a.skyA
        val sb = a.skyB
        val out = FloatArray(n * 2)
        if (sa == null || sb == null) return out
        require(sa.size == n && sb.size == n) { "sky planes must share the haze grid" }
        for (i in 0 until n) {
            out[i * 2] = sa.values[i]
            out[i * 2 + 1] = sb.values[i]
        }
        return out
    }

    fun guideTexels(a: DevelopAnalysis): FloatArray {
        val n = a.toneA.size
        val out = FloatArray(n * 4)
        for (i in 0 until n) {
            out[i * 4] = a.toneA.values[i]
            out[i * 4 + 1] = a.toneB.values[i]
            out[i * 4 + 2] = a.clarityA.values[i]
            out[i * 4 + 3] = a.clarityB.values[i]
        }
        return out
    }
}
