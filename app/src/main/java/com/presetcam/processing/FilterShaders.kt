package com.presetcam.processing

/**
 * GLSL ES 1.00 sources for the GPU colour stage (look LUT + filter). The look itself is a baked
 * 33-point 3D LUT ([com.presetcam.domain.look.LutBaker]) stored as a 2D atlas on texture unit 1
 * and read with manual trilinear filtering (two bilinear reads blended across blue slices),
 * which works on every GLES 2.0 GPU and for both the camera's external texture and photos. One fragment body serves the camera stream
 * (external OES texture) and still photos (2D texture), so preview, video and the saved
 * photo get identical maths.
 *
 * Grain cells are sized against the output's short side ([GRAIN_CELLS_SHORT_SIDE]), so the
 * grain looks the same on a 1080p preview and a 12 MP photo.
 */
object FilterShaders {
    const val GRAIN_CELLS_SHORT_SIDE: Float = 900f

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
uniform vec3 uGains;
uniform float uSaturation;
uniform float uVibrance;
uniform vec3 uShadowTint;
uniform vec3 uHighlightTint;
uniform float uSplit;
uniform float uSkinProtect;
uniform float uMono;
uniform float uGrain;
uniform float uSeed;
uniform vec2 uGrainCells;
uniform vec3 uMonoWeights;
uniform float uPeaking;
uniform vec2 uTexel;
uniform float uSmooth;
uniform vec2 uSmoothTexel;
uniform float uToneOn;
uniform float uTone[33];
uniform sampler2D sLut;
uniform float uLutStrength;
uniform float uLutSize;
varying vec2 vTexCoord;
varying vec2 vPos;

const vec3 LUMA = vec3(0.2126, 0.7152, 0.0722);

float hash(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

// 1 for typical skin chroma (any complexion), 0 elsewhere; measured on the source pixel.
float skinMask(vec3 c) {
    float y = dot(c, LUMA);
    float cb = -0.1687 * c.r - 0.3313 * c.g + 0.5 * c.b;
    float cr = 0.5 * c.r - 0.4187 * c.g - 0.0813 * c.b;
    float inCr = smoothstep(0.015, 0.045, cr) * (1.0 - smoothstep(0.17, 0.22, cr));
    float inCb = smoothstep(-0.20, -0.15, cb) * (1.0 - smoothstep(-0.01, 0.02, cb));
    float inY = smoothstep(0.08, 0.18, y) * (1.0 - smoothstep(0.92, 0.98, y));
    return inCr * inCb * inY;
}

// The look's tone change: 33 points over 0..1, linear between them.
float toneCurve(float x) {
    float t = clamp(x, 0.0, 1.0) * 32.0;
    float v = uTone[32];
    for (int i = 0; i < 32; i++) {
        if (t <= float(i + 1)) {
            v = mix(uTone[i], uTone[i + 1], t - float(i));
            break;
        }
    }
    return v;
}

// The look's 3D LUT: n blue slices of n x n side by side in an (n*n) x n atlas. RGB is the
// graded colour, alpha how much the input colour is skin.
vec4 lookLut(vec3 c) {
    float n = uLutSize;
    vec3 s = clamp(c, 0.0, 1.0) * (n - 1.0);
    float b0 = floor(s.b);
    float b1 = min(b0 + 1.0, n - 1.0);
    float x = (s.r + 0.5) / (n * n);
    float y = (s.g + 0.5) / n;
    vec4 c0 = texture2D(sLut, vec2(x + b0 / n, y));
    vec4 c1 = texture2D(sLut, vec2(x + b1 / n, y));
    return mix(c0, c1, s.b - b0);
}

// Film-like grain: smooth value noise at the grain size plus a finer octave, so it clumps like
// silver grain instead of the square, per-pixel speckle of digital noise.
float valueNoise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash(i);
    float b = hash(i + vec2(1.0, 0.0));
    float c = hash(i + vec2(0.0, 1.0));
    float d = hash(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

void main() {
    vec3 src = texture2D(sTexture, vTexCoord).rgb;

    // Retouch preview (viewfinder only): edge-aware smoothing inside the skin mask. Neighbours
    // on 12 directions at 2 distances, weighted by luminance similarity, so edges stay sharp.
    if (uSmooth > 0.0) {
        // Dark, low-chroma pixels inside the skin range are usually beard, stubble, brows or hair
        // edges: they are left alone so facial hair keeps its texture.
        float sm = skinMask(src) * smoothstep(0.2, 0.32, dot(src, LUMA));
        if (sm > 0.0) {
            vec3 acc = src;
            float wsum = 1.0;
            for (int i = 0; i < 12; i++) {
                float a = float(i) * 0.5235988;
                vec2 dir = vec2(cos(a), sin(a)) * uSmoothTexel;
                for (int j = 1; j <= 2; j++) {
                    vec3 c = texture2D(sTexture, vTexCoord + dir * float(j)).rgb;
                    float d = dot(c - src, LUMA);
                    float wgt = exp(-d * d * 900.0) * skinMask(c);
                    acc += c * wgt;
                    wsum += wgt;
                }
            }
            // Keep 60% of the fine texture, like the photo's frequency-separation retouch, so the
            // viewfinder never shows plastic skin the saved photo won't have. Neighbours outside
            // the skin mask (hair, shirt, background) never bleed in, so edges get no halo.
            vec3 base = acc / wsum;
            src = mix(src, base + 0.6 * (src - base), sm * uSmooth);
        }
    }
    // The look: tone, white balance, HSL, split toning and skin handling, all baked in the LUT.
    // Strength above 100% pushes the look further, except on skin, which never gets more than
    // the designed look.
    if (uLutStrength > 0.0) {
        vec4 graded = lookLut(src);
        float k = mix(uLutStrength, min(uLutStrength, 1.0), graded.a);
        src = clamp(src + k * (graded.rgb - src), 0.0, 1.0);
    }

    // Look tone on top of the phone's own tone map: scale RGB by the luminance change so hue and
    // saturation stay; near black and near clipping the curve runs per channel instead.
    if (uToneOn > 0.5) {
        float y0 = dot(src, LUMA);
        vec3 scaled = src * (toneCurve(y0) / max(y0, 0.0001));
        vec3 perChannel = vec3(toneCurve(src.r), toneCurve(src.g), toneCurve(src.b));
        float edge = max(1.0 - smoothstep(0.0, 0.03, y0), smoothstep(0.9, 1.05, max(max(scaled.r, scaled.g), scaled.b)));
        src = mix(scaled, perChannel, edge);
    }
    float srcLuma = dot(src, LUMA);

    // White balance (warmth / tint) as channel gains, easing back to neutral in the highlights so
    // white shirts, walls and clouds stay white instead of turning cream or blue.
    vec3 gains = mix(uGains, vec3(1.0), 0.75 * smoothstep(0.7, 0.98, srcLuma));
    vec3 rgb = src * gains;

    // Split toning on colour: tint shadows and highlights separately. In black and white the
    // same tints are applied after the conversion instead (toned mono).
    float l = dot(rgb, LUMA);
    float preSplit = uSplit * (1.0 - uMono);
    // Highlight toning fades out above 0.88 and shadow toning below 0.03: true white and black stay neutral.
    float highTone = smoothstep(0.45, 0.95, l) * (1.0 - smoothstep(0.88, 1.0, l));
    float lowTone = (1.0 - smoothstep(0.05, 0.55, l)) * smoothstep(0.0, 0.03, l);
    rgb += preSplit * (uShadowTint * lowTone + uHighlightTint * highTone);

    // Saturation, then vibrance (stronger on muted colours). Extra colour fades out near white
    // and black, where it would only tint clipped areas and noise.
    l = dot(rgb, LUMA);
    float chroma = max(max(rgb.r, rgb.g), rgb.b) - min(min(rgb.r, rgb.g), rgb.b);
    float amount = uSaturation + uVibrance * (1.0 - clamp(chroma * 1.6, 0.0, 1.0));
    float extremes = smoothstep(0.88, 1.0, l) + 1.0 - smoothstep(0.0, 0.06, l);
    if (amount > 1.0) amount = mix(amount, 1.0, clamp(extremes, 0.0, 1.0));
    rgb = mix(vec3(l), rgb, max(amount, 0.0));

    // Skin protection: keep the source hue and saturation, accept only the new brightness.
    float newLuma = max(dot(rgb, LUMA), 0.0);
    vec3 skin = src * (newLuma / max(srcLuma, 0.001));
    rgb = mix(rgb, skin, uSkinProtect * skinMask(src));

    // Black and white through a colour filter (channel mix), then toning of the grey.
    float grey = dot(rgb, uMonoWeights);
    rgb = mix(rgb, vec3(grey), uMono);
    float postSplit = uSplit * uMono;
    rgb += postSplit * (uShadowTint * (1.0 - smoothstep(0.05, 0.55, grey)) + uHighlightTint * smoothstep(0.45, 0.95, grey));

    if (uGrain > 0.0) {
        float luma = dot(rgb, LUMA);
        vec2 p = vPos * uGrainCells + vec2(uSeed * 37.0, uSeed * 59.0);
        float noise = (valueNoise(p) - 0.5) * 1.4 + (hash(floor(p * 2.3) + uSeed) - 0.5) * 0.6;
        float midtones = 1.0 - pow(abs(2.0 * luma - 1.0), 2.0);
        // Same value on R, G and B: grain changes luminance only, never colour.
        // Film grain is strongest in the midtones and barely there in deep shadow and highlight.
        rgb += noise * uGrain * 0.2 * (0.25 + 0.75 * midtones);
    }

    // Focus peaking (viewfinder only): Sobel edge strength of the source luminance.
    if (uPeaking > 0.0) {
        float tl = dot(texture2D(sTexture, vTexCoord + vec2(-uTexel.x, -uTexel.y)).rgb, LUMA);
        float tr = dot(texture2D(sTexture, vTexCoord + vec2(uTexel.x, -uTexel.y)).rgb, LUMA);
        float bl = dot(texture2D(sTexture, vTexCoord + vec2(-uTexel.x, uTexel.y)).rgb, LUMA);
        float br = dot(texture2D(sTexture, vTexCoord + vec2(uTexel.x, uTexel.y)).rgb, LUMA);
        float gx = (tr + br) - (tl + bl);
        float gy = (bl + br) - (tl + tr);
        float edge = smoothstep(0.18, 0.32, sqrt(gx * gx + gy * gy));
        rgb = mix(rgb, vec3(1.0, 0.15, 0.55), edge * uPeaking);
    }
    // Dither below half an 8-bit step, so a graded sky does not band (R-013); GradeCpu does the same.
    rgb += (hash(gl_FragCoord.xy * 1.37 + 11.0) * 2.0 - 1.0) * (0.4 / 255.0);
    gl_FragColor = vec4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

    const val FRAGMENT_EXTERNAL: String =
        "#extension GL_OES_EGL_image_external : require\n" +
            "precision highp float;\nuniform samplerExternalOES sTexture;\n" + BODY

    const val FRAGMENT_2D: String = "precision highp float;\nuniform sampler2D sTexture;\n" + BODY

    /** Step of the retouch-preview blur, as a fraction of the output's short side. */
    const val SMOOTH_STEP_SHORT_SIDE: Float = 0.004f

    /** Grain cell counts for an output of [width] x [height] pixels. */
    fun grainCells(width: Int, height: Int): Pair<Float, Float> {
        val short = minOf(width, height).coerceAtLeast(1).toFloat()
        return GRAIN_CELLS_SHORT_SIDE * width / short to GRAIN_CELLS_SHORT_SIDE * height / short
    }
}
