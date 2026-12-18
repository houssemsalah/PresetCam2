package com.presetcam.processing

/**
 * GLSL ES 1.00 sources for the GPU filter. One fragment body serves the camera stream
 * (external OES texture) and still photos (2D texture), so preview, video and the saved
 * photo get identical maths.
 *
 * Grain cells are sized against the output's short side ([GRAIN_CELLS_SHORT_SIDE]), so the
 * grain looks the same on a 1080p preview and a 12 MP photo.
 */
object FilterShaders {
    const val GRAIN_CELLS_SHORT_SIDE: Float = 1000f

    const val VERTEX: String = """
attribute vec4 aPosition;
attribute vec4 aTexCoord;
uniform mat4 uTexMatrix;
varying vec2 vTexCoord;
varying vec2 vPos;
void main() {
    gl_Position = aPosition;
    vTexCoord = (uTexMatrix * aTexCoord).xy;
    vPos = aTexCoord.xy;
}
"""

    private const val BODY: String = """
precision highp float;
uniform float uSaturation;
uniform float uMono;
uniform float uGrain;
uniform float uSeed;
uniform vec2 uGrainCells;
varying vec2 vTexCoord;
varying vec2 vPos;

float hash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

void main() {
    vec3 rgb = texture2D(sTexture, vTexCoord).rgb;
    float luma = dot(rgb, vec3(0.2126, 0.7152, 0.0722));
    rgb = mix(vec3(luma), rgb, uSaturation);
    rgb = mix(rgb, vec3(luma), uMono);
    if (uGrain > 0.0) {
        vec2 cell = floor(vPos * uGrainCells);
        float noise = hash(cell + uSeed) + hash(cell * 1.7 + uSeed + 19.19) - 1.0;
        float midtones = 1.0 - pow(abs(2.0 * luma - 1.0), 2.0);
        rgb += noise * uGrain * 0.22 * (0.35 + 0.65 * midtones);
    }
    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

    const val FRAGMENT_EXTERNAL: String =
        "#extension GL_OES_EGL_image_external : require\n" +
            "precision highp float;\nuniform samplerExternalOES sTexture;\n" + BODY

    const val FRAGMENT_2D: String = "precision highp float;\nuniform sampler2D sTexture;\n" + BODY

    /** Grain cell counts for an output of [width] x [height] pixels. */
    fun grainCells(width: Int, height: Int): Pair<Float, Float> {
        val short = minOf(width, height).coerceAtLeast(1).toFloat()
        return GRAIN_CELLS_SHORT_SIDE * width / short to GRAIN_CELLS_SHORT_SIDE * height / short
    }
}
