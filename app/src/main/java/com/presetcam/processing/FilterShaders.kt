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
uniform mat4 uTexMatrix;
uniform float uFaceOn;
uniform float uAspect;
uniform vec2 uEyeL;
uniform vec2 uEyeR;
uniform vec2 uMouth;
uniform float uUnderEye;
uniform float uSpots;
uniform float uEvenTone;
uniform float uKeepTexture;
uniform float uEyeClarity;
uniform float uTeeth;
uniform float uSlim;
uniform float uBigEyes;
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

// Face tools (viewfinder only). Positions are in output space with x scaled by the aspect
// ratio, so circles stay round: q = (vPos.x * uAspect, vPos.y).
vec2 toTexture(vec2 q) {
    return (uTexMatrix * vec4(q.x / uAspect, q.y, 0.0, 1.0)).xy;
}

// 1 inside an ellipse around c with half axes ra (along [across]) and rd (along [down]), fading out at the rim.
float ellipse(vec2 q, vec2 c, vec2 across, vec2 down, float ra, float rd) {
    vec2 d = q - c;
    float e = length(vec2(dot(d, across) / ra, dot(d, down) / rd));
    return 1.0 - smoothstep(0.45, 1.0, e);
}

// Big eyes: a smooth bulge that magnifies the middle and leaves the rim in place (never folds).
vec2 bulge(vec2 q, vec2 eye, float radius, float strength) {
    vec2 d = q - eye;
    float r = length(d) / radius;
    if (r >= 1.0) return q;
    return eye + d * (1.0 - strength * (1.0 - r * r));
}

void main() {
    vec2 uv = vTexCoord;
    // Face geometry, shared by the warp and the masks below.
    vec2 q = vec2(vPos.x * uAspect, vPos.y);
    vec2 eyeMid = 0.5 * (uEyeL + uEyeR);
    float faceD = max(distance(uEyeL, uEyeR), 0.0001);
    vec2 down = uMouth - eyeMid;
    down = length(down) > 0.0001 ? normalize(down) : vec2(0.0, -1.0);
    vec2 across = vec2(-down.y, down.x);
    float faceOn = uFaceOn * step(0.0001, faceD);
    if (faceOn > 0.0 && (uSlim > 0.0 || uBigEyes > 0.0)) {
        vec2 p = q;
        if (uSlim > 0.0) {
            // Lower face (cheeks to jaw) drawn in towards its middle line; the forehead, the eyes
            // and the background beyond the jaw stay put, and the warp never folds the picture.
            float along = dot(q - eyeMid, down) / faceD;
            float side = dot(q - eyeMid, across) / faceD;
            float band = smoothstep(0.15, 0.9, along) * (1.0 - smoothstep(1.9, 2.5, along));
            float sideW = smoothstep(0.3, 0.95, abs(side)) * (1.0 - smoothstep(1.35, 2.0, abs(side)));
            p += across * sign(side) * faceD * 0.09 * uSlim * band * sideW * faceOn;
        }
        if (uBigEyes > 0.0) {
            float s = 0.2 * uBigEyes * faceOn;
            p = bulge(p, uEyeL, 0.48 * faceD, s);
            p = bulge(p, uEyeR, 0.48 * faceD, s);
        }
        uv = toTexture(p);
    }
    vec3 src = texture2D(sTexture, uv).rgb;

    // Retouch preview (viewfinder only): edge-aware smoothing inside the skin mask. Neighbours
    // on 8 directions at 2 distances, weighted by luminance similarity, so edges stay sharp.
    // (12 directions cost 24 reads and 24 skin tests per skin pixel, every frame; with the
    // phone's own Portrait blur running too, that heated the S25 Ultra into saving power.)
    if (uSmooth > 0.0 || uSpots > 0.0 || uEvenTone > 0.0) {
        // Dark, low-chroma pixels inside the skin range are usually beard, stubble, brows or hair
        // edges: they are left alone so facial hair keeps its texture.
        float sm = skinMask(src) * smoothstep(0.2, 0.32, dot(src, LUMA));
        if (sm > 0.0) {
            vec3 acc = src;
            float wsum = 1.0;
            // The plain skin average around the pixel (no edge weighting), for spots and tone: an
            // edge-aware average refuses to pull in what differs, which is exactly what a spot does.
            vec3 around = src;
            float asum = 1.0;
            for (int i = 0; i < 8; i++) {
                float a = float(i) * 0.7853982 + 0.3926991;
                vec2 dir = vec2(cos(a), sin(a)) * uSmoothTexel;
                for (int j = 1; j <= 2; j++) {
                    vec3 c = texture2D(sTexture, uv + dir * float(j)).rgb;
                    float d = dot(c - src, LUMA);
                    float sk = skinMask(c);
                    float wgt = exp(-d * d * 900.0) * sk;
                    acc += c * wgt;
                    wsum += wgt;
                    around += c * sk;
                    asum += sk;
                }
            }
            // Neighbours outside the skin mask (hair, shirt, background) never bleed in, so edges
            // get no halo.
            vec3 base = acc / wsum;
            around /= asum;
            // Spots (R 1.23.12, live preview was missing): a pixel clearly darker or redder than
            // the skin around it is a spot and takes the surrounding skin's value.
            float darker = dot(around - src, LUMA);
            float redder = (src.r - src.g) - (around.r - around.g);
            float spot = max(smoothstep(0.012, 0.05, darker), smoothstep(0.02, 0.08, redder));
            src = mix(src, around, spot * sm * uSpots);
            // Tone (also missing live): blotchy colour moves toward the surrounding skin's colour;
            // brightness and texture are kept.
            float ys = dot(src, LUMA);
            vec3 evenChroma = mix(src - vec3(ys), around - vec3(dot(around, LUMA)), 0.8 * uEvenTone * sm);
            src = vec3(ys) + evenChroma;
            // Texture slider: how much pore-level detail goes back on top of the smoothing (0.6 at
            // the default 70, like the photo's frequency-separation retouch, so the viewfinder
            // never shows plastic skin the saved photo won't have).
            src = mix(src, base + uKeepTexture * (src - base), sm * uSmooth);
        }
    }
    if (faceOn > 0.0) {
        float y = dot(src, LUMA);
        // Under-eye (R 1.23.12): the dark circle is brought up to the cheek just below it, the way a
        // retoucher does it. The old version sat too low and too wide (on the cheekbone) and mixed
        // toward white, so in dim light it painted two flat grey patches. Now: a narrow band right
        // under the eye; only pixels darker than the cheek are lifted, by no more than the
        // difference; their colour moves toward the cheek's (circles lean blue or purple); skin
        // texture stays because the lift is a gain, and lashes or the lid line stay dark.
        if (uUnderEye > 0.0) {
            float mL = ellipse(q, uEyeL + down * 0.22 * faceD, across, down, 0.30 * faceD, 0.10 * faceD);
            float mR = ellipse(q, uEyeR + down * 0.22 * faceD, across, down, 0.30 * faceD, 0.10 * faceD);
            float m = max(mL, mR) * faceOn;
            if (m > 0.0) {
                vec2 c = (mL >= mR ? uEyeL : uEyeR) + down * 0.5 * faceD;
                vec2 side = across * 0.12 * faceD;
                vec3 cheek = (texture2D(sTexture, toTexture(c)).rgb + texture2D(sTexture, toTexture(c + side)).rgb +
                    texture2D(sTexture, toTexture(c - side)).rgb) / 3.0;
                float yc = dot(cheek, LUMA);
                float gain = clamp((yc + 0.01) / (y + 0.01), 1.0, 1.0 + 0.7 * uUnderEye);
                float notLash = smoothstep(0.35 * yc, 0.6 * yc, y);
                float w = m * max(skinMask(src), 0.7 * skinMask(cheek)) * notLash;
                vec3 lifted = src * mix(1.0, gain, 0.85 * uUnderEye);
                float yl = dot(lifted, LUMA);
                lifted = vec3(yl) + mix(lifted - vec3(yl), cheek - vec3(yc), 0.5 * uUnderEye);
                src = mix(src, clamp(lifted, 0.0, 1.0), w);
            }
        }
        // Eyes: more clarity (local contrast) and a touch of brightness inside the eye opening.
        if (uEyeClarity > 0.0) {
            float m = max(
                ellipse(q, uEyeL, across, down, 0.3 * faceD, 0.14 * faceD),
                ellipse(q, uEyeR, across, down, 0.3 * faceD, 0.14 * faceD)) * faceOn;
            if (m > 0.0) {
                vec3 blur = 0.25 * (
                    texture2D(sTexture, uv + vec2(uSmoothTexel.x, 0.0)).rgb + texture2D(sTexture, uv - vec2(uSmoothTexel.x, 0.0)).rgb +
                    texture2D(sTexture, uv + vec2(0.0, uSmoothTexel.y)).rgb + texture2D(sTexture, uv - vec2(0.0, uSmoothTexel.y)).rgb);
                // Detail below the noise floor is left alone, so dim light doesn't turn into grain.
                vec3 detail = src - blur;
                float floorK = smoothstep(0.01, 0.04, abs(dot(detail, LUMA)));
                src += uEyeClarity * m * (0.9 * detail * floorK + 0.04 * smoothstep(0.25, 0.7, y));
            }
        }
        // Teeth: bright, low-colour pixels inside the mouth lose their yellow and lift a little;
        // lips (strong red) and the dark inside of the mouth are left alone.
        if (uTeeth > 0.0) {
            float m = ellipse(q, uMouth, across, down, 0.42 * faceD, 0.17 * faceD) * faceOn;
            float chroma = max(max(src.r, src.g), src.b) - min(min(src.r, src.g), src.b);
            float teeth = m * smoothstep(0.38, 0.55, y) * (1.0 - smoothstep(0.18, 0.32, chroma));
            vec3 white = vec3(y) + 0.35 * (src - vec3(y));
            src = mix(src, min(white * 1.07, vec3(1.0)), 0.75 * uTeeth * teeth);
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
        float tl = dot(texture2D(sTexture, uv + vec2(-uTexel.x, -uTexel.y)).rgb, LUMA);
        float tr = dot(texture2D(sTexture, uv + vec2(uTexel.x, -uTexel.y)).rgb, LUMA);
        float bl = dot(texture2D(sTexture, uv + vec2(-uTexel.x, uTexel.y)).rgb, LUMA);
        float br = dot(texture2D(sTexture, uv + vec2(uTexel.x, uTexel.y)).rgb, LUMA);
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
    const val SMOOTH_STEP_SHORT_SIDE: Float = 0.0055f

    /** Grain cell counts for an output of [width] x [height] pixels. */
    fun grainCells(width: Int, height: Int): Pair<Float, Float> {
        val short = minOf(width, height).coerceAtLeast(1).toFloat()
        return GRAIN_CELLS_SHORT_SIDE * width / short to GRAIN_CELLS_SHORT_SIDE * height / short
    }
}
