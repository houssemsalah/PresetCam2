package com.presetcam.domain.geometry

import kotlin.math.pow
import kotlin.math.sqrt

/**
 * GLSL ES 3.00 shaders that draw a geometry edit live: the same maths as [GeometryTransform] and
 * [GeometryWarper], one fragment per output pixel, so the preview and the export match.
 *
 * Draw a quad with `aPos` covering 0..1 in both axes into an outputWidth × outputHeight target.
 * `vOut` is the output pixel position with row 0 at the top, and the source texture is expected
 * as android.opengl.GLUtils.texImage2D uploads a Bitmap (row 0 at t = 0), so no flips are needed
 * on screen. When reading the result back with glReadPixels, rows arrive bottom first.
 */
object GeometryShaders {
    const val VERTEX: String = """#version 300 es
in vec2 aPos;
uniform vec2 uOutputSize;
out vec2 vOut;
void main() {
    vOut = vec2(aPos.x, 1.0 - aPos.y) * uOutputSize;
    gl_Position = vec4(aPos * 2.0 - 1.0, 0.0, 1.0);
}
"""

    const val FRAGMENT: String = """#version 300 es
precision highp float;
in vec2 vOut;
uniform sampler2D uSource;
uniform vec2 uSourceSize;
uniform mat3 uMap;               // output pixel -> undistorted source pixel
uniform vec4 uLensCenterScale;   // cx, cy, scaleX, scaleY
uniform vec4 uRadial;            // k0, k1, k2, k3
uniform vec3 uTangentialAmount;  // p1, p2, profile distortion amount
uniform vec4 uManual;            // manual k1, width / 2, height / 2, half diagonal
uniform vec2 uCaScale;           // red, blue magnification
uniform vec4 uVignette;          // v1, v2, v3, profile vignetting amount
uniform vec2 uManualVignette;    // amount, midpoint
uniform vec4 uOutside;           // colour where the photo isn't
out vec4 fragColor;

vec2 lensDistort(vec2 p) {
    if (uTangentialAmount.z != 0.0) {
        vec2 n = (p - uLensCenterScale.xy) / uLensCenterScale.zw;
        float r2 = dot(n, n);
        float radial = uRadial.x + r2 * (uRadial.y + r2 * (uRadial.z + r2 * uRadial.w));
        float p1 = uTangentialAmount.x;
        float p2 = uTangentialAmount.y;
        vec2 d = vec2(
            n.x * radial + 2.0 * p1 * n.x * n.y + p2 * (r2 + 2.0 * n.x * n.x),
            n.y * radial + p1 * (r2 + 2.0 * n.y * n.y) + 2.0 * p2 * n.x * n.y);
        p = uLensCenterScale.xy + (n + (d - n) * uTangentialAmount.z) * uLensCenterScale.zw;
    }
    if (uManual.x != 0.0) {
        vec2 m = (p - uManual.yz) / uManual.w;
        p = uManual.yz + m * (1.0 + uManual.x * dot(m, m)) * uManual.w;
    }
    return p;
}

vec3 toLinear(vec3 c) {
    return mix(c / 12.92, pow((c + 0.055) / 1.055, vec3(2.4)), step(vec3(0.04045), c));
}

vec3 fromLinear(vec3 c) {
    c = clamp(c, 0.0, 1.0);
    return mix(c * 12.92, 1.055 * pow(c, vec3(1.0 / 2.4)) - 0.055, step(vec3(0.0031308), c));
}

float vignetteGain(vec2 p) {
    float g = 1.0;
    if (uVignette.w != 0.0) {
        vec2 n = (p - uLensCenterScale.xy) / uLensCenterScale.zw;
        float r2 = dot(n, n);
        float v = 1.0 + r2 * (uVignette.x + r2 * (uVignette.y + r2 * uVignette.z));
        if (v > 0.05) g *= pow(1.0 / v, uVignette.w);
    }
    if (uManualVignette.x != 0.0) {
        float r = min(length((p - uManual.yz) / uManual.w), 1.0);
        float start = uManualVignette.y * 0.9;
        float t = r <= start ? 0.0 : clamp((r - start) / (1.0 - start), 0.0, 1.0);
        g *= exp2(uManualVignette.x * 1.5 * smoothstep(0.0, 1.0, t));
    }
    return g;
}

void main() {
    vec3 h = uMap * vec3(vOut, 1.0);
    if (h.z <= 1e-9) { fragColor = uOutside; return; }
    vec2 p = lensDistort(h.xy / h.z);
    if (any(lessThan(p, vec2(-0.5))) || any(greaterThan(p, uSourceSize + 0.5))) { fragColor = uOutside; return; }
    vec4 c = texture(uSource, p / uSourceSize);
    vec2 centre = uLensCenterScale.xy;
    if (uCaScale.x != 1.0) c.r = texture(uSource, (centre + (p - centre) * uCaScale.x) / uSourceSize).r;
    if (uCaScale.y != 1.0) c.b = texture(uSource, (centre + (p - centre) * uCaScale.y) / uSourceSize).b;
    if (uVignette.w != 0.0 || uManualVignette.x != 0.0) c.rgb = fromLinear(toLinear(c.rgb) * vignetteGain(p));
    fragColor = c;
}
"""

    /** Every uniform the fragment shader reads, by name. */
    val UNIFORM_NAMES: List<String> = listOf(
        "uOutputSize", "uSource", "uSourceSize", "uMap", "uLensCenterScale", "uRadial", "uTangentialAmount",
        "uManual", "uCaScale", "uVignette", "uManualVignette", "uOutside",
    )
}

/**
 * Uniform values for [GeometryShaders] for one edit. Upload with glUniform*: [map] is column-major
 * for glUniformMatrix3fv with transpose = false. [mapToSource] and [vignetteGain] repeat the shader's
 * float maths in Kotlin, so tests can check the preview against the export.
 */
class GeometryUniforms private constructor(
    val outputSize: FloatArray,
    val sourceSize: FloatArray,
    val map: FloatArray,
    val lensCenterScale: FloatArray,
    val radial: FloatArray,
    val tangentialAmount: FloatArray,
    val manual: FloatArray,
    val caScale: FloatArray,
    val vignette: FloatArray,
    val manualVignette: FloatArray,
) {
    /** The shader's source point for output pixel ([ox], [oy]), or null where it draws [GeometryShaders]'s outside colour. */
    fun mapToSource(ox: Float, oy: Float): FloatArray? {
        val m = map // column-major
        val hx = m[0] * ox + m[3] * oy + m[6]
        val hy = m[1] * ox + m[4] * oy + m[7]
        val hz = m[2] * ox + m[5] * oy + m[8]
        if (hz <= 1e-9f) return null
        var x = hx / hz
        var y = hy / hz
        if (tangentialAmount[2] != 0f) {
            val nx = (x - lensCenterScale[0]) / lensCenterScale[2]
            val ny = (y - lensCenterScale[1]) / lensCenterScale[3]
            val r2 = nx * nx + ny * ny
            val rad = radial[0] + r2 * (radial[1] + r2 * (radial[2] + r2 * radial[3]))
            val p1 = tangentialAmount[0]
            val p2 = tangentialAmount[1]
            val dx = nx * rad + 2 * p1 * nx * ny + p2 * (r2 + 2 * nx * nx)
            val dy = ny * rad + p1 * (r2 + 2 * ny * ny) + 2 * p2 * nx * ny
            x = lensCenterScale[0] + (nx + (dx - nx) * tangentialAmount[2]) * lensCenterScale[2]
            y = lensCenterScale[1] + (ny + (dy - ny) * tangentialAmount[2]) * lensCenterScale[3]
        }
        if (manual[0] != 0f) {
            val mx = (x - manual[1]) / manual[3]
            val my = (y - manual[2]) / manual[3]
            val f = 1 + manual[0] * (mx * mx + my * my)
            x = manual[1] + mx * f * manual[3]
            y = manual[2] + my * f * manual[3]
        }
        if (x < -0.5f || y < -0.5f || x > sourceSize[0] + 0.5f || y > sourceSize[1] + 0.5f) return null
        return floatArrayOf(x, y)
    }

    /** The shader's vignetting gain at source point ([x], [y]). */
    fun vignetteGain(x: Float, y: Float): Float {
        var g = 1.0
        if (vignette[3] != 0f) {
            val nx = ((x - lensCenterScale[0]) / lensCenterScale[2]).toDouble()
            val ny = ((y - lensCenterScale[1]) / lensCenterScale[3]).toDouble()
            val r2 = nx * nx + ny * ny
            val v = 1 + r2 * (vignette[0] + r2 * (vignette[1] + r2 * vignette[2]))
            if (v > 0.05) g *= (1 / v).pow(vignette[3].toDouble())
        }
        if (manualVignette[0] != 0f) {
            val mx = ((x - manual[1]) / manual[3]).toDouble()
            val my = ((y - manual[2]) / manual[3]).toDouble()
            val r = sqrt(mx * mx + my * my).coerceAtMost(1.0)
            val start = manualVignette[1] * 0.9
            val t = if (r <= start) 0.0 else ((r - start) / (1 - start)).coerceIn(0.0, 1.0)
            g *= 2.0.pow(manualVignette[0] * 1.5 * t * t * (3 - 2 * t))
        }
        return g.toFloat()
    }

    companion object {
        fun of(transform: GeometryTransform): GeometryUniforms {
            val mapper = PixelMapper(transform)
            val l = mapper.lens
            return GeometryUniforms(
                outputSize = floatArrayOf(transform.outputWidth.toFloat(), transform.outputHeight.toFloat()),
                sourceSize = floatArrayOf(transform.sourceWidth.toFloat(), transform.sourceHeight.toFloat()),
                map = mapper.matrix.toGlColumnMajor(),
                lensCenterScale = floatArrayOf(l.centerX.toFloat(), l.centerY.toFloat(), l.scaleX.toFloat(), l.scaleY.toFloat()),
                radial = floatArrayOf(l.k0.toFloat(), l.k1.toFloat(), l.k2.toFloat(), l.k3.toFloat()),
                tangentialAmount = floatArrayOf(l.p1.toFloat(), l.p2.toFloat(), l.distortionAmount.toFloat()),
                manual = floatArrayOf(l.manualK1.toFloat(), l.width / 2f, l.height / 2f, l.halfDiag.toFloat()),
                caScale = floatArrayOf(l.redScale.toFloat(), l.blueScale.toFloat()),
                vignette = floatArrayOf(l.v1.toFloat(), l.v2.toFloat(), l.v3.toFloat(), l.vignetteAmount.toFloat()),
                manualVignette = floatArrayOf(l.manualVignette.toFloat(), l.manualMidpoint.toFloat()),
            )
        }
    }
}
