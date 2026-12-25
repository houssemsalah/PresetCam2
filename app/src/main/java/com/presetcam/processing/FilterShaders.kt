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
                vec2 dir = vec2(cos(a), sin(a)) * uSmoothTexel * 1.25;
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
            // Spots (R 1.23.14: caught earlier, so small marks go too): a pixel darker or redder than
            // the skin around it is a spot and takes the surrounding skin's value.
            float darker = dot(around - src, LUMA);
            float redder = (src.r - src.g) - (around.r - around.g);
            float spot = max(smoothstep(0.008, 0.035, darker), smoothstep(0.012, 0.05, redder));
            src = mix(src, around, spot * sm * uSpots);
            // Tone (R 1.23.14). Evening toward the few pixels nearby changed nothing you could see;
            // now the reference is the face's own skin (both cheeks and the forehead), so redness,
            // blotches and darker patches move toward it. The hue is evened fully, saturation only
            // partly (no orange cast), and darker patches come up a little; texture is kept.
            if (uEvenTone > 0.0) {
                float ys = dot(src, LUMA);
                vec3 chroma = src - vec3(ys);
                vec3 refSkin = around;
                if (faceOn > 0.0) {
                    refSkin = (texture2D(sTexture, toTexture(uEyeL + down * 0.55 * faceD)).rgb +
                        texture2D(sTexture, toTexture(uEyeR + down * 0.55 * faceD)).rgb +
                        texture2D(sTexture, toTexture(eyeMid - down * 0.55 * faceD)).rgb) / 3.0;
                    refSkin = mix(around, refSkin, faceOn * skinMask(refSkin));
                }
                float yr = dot(refSkin, LUMA);
                vec3 refChroma = refSkin - vec3(yr);
                float mag = length(chroma);
                float refMag = length(refChroma) + 0.0001;
                vec3 target = refChroma / refMag * mix(mag, refMag, 0.35);
                chroma = mix(chroma, target, 0.6 * uEvenTone * sm);
                float lift = max(yr * 0.92 - dot(around, LUMA), 0.0) * 0.3 * uEvenTone * sm;
                src = vec3(ys + lift) + chroma;
            }
            // Texture slider: how much pore-level detail goes back on top of the smoothing (0.72 at
            // the default 70), so the viewfinder never shows plastic skin.
            src = mix(src, base + uKeepTexture * (src - base), sm * uSmooth * 0.85);
        }
    }
    if (faceOn > 0.0) {
        float y = dot(src, LUMA);
        // Under-eye (R 1.23.14). On the phone the 1.23.13 version left the darkest part of the
        // circle dark: it took that part for lashes (anything under 60% of the cheek) and lifted
        // the lighter skin around it, so the circle read darker, like eyeliner. Now: a crescent
        // from the lower lash line to the top of the cheek, widest under the middle of the eye;
        // the shadow (a 4-tap local average, not each pixel) is brought up to the cheek just
        // below; the lift is added, not multiplied, so grain and pores are not amplified; only the
        // thin lash line right at the lid is protected; the colour moves part way to the cheek's.
        if (uUnderEye > 0.0) {
            float alL = dot(q - uEyeL, down) / faceD;
            float siL = dot(q - uEyeL, across) / faceD;
            float alR = dot(q - uEyeR, down) / faceD;
            float siR = dot(q - uEyeR, across) / faceD;
            float mL = smoothstep(0.07, 0.17, alL) * (1.0 - smoothstep(0.27 + 0.05 * (1.0 - smoothstep(0.0, 0.3, abs(siL))), 0.40, alL))
                * (1.0 - smoothstep(0.20, 0.36, abs(siL)));
            float mR = smoothstep(0.07, 0.17, alR) * (1.0 - smoothstep(0.27 + 0.05 * (1.0 - smoothstep(0.0, 0.3, abs(siR))), 0.40, alR))
                * (1.0 - smoothstep(0.20, 0.36, abs(siR)));
            float m = max(mL, mR) * faceOn;
            if (m > 0.0) {
                bool leftEye = mL >= mR;
                float al = leftEye ? alL : alR;
                vec2 c = (leftEye ? uEyeL : uEyeR) + down * 0.52 * faceD;
                vec2 side = across * 0.12 * faceD;
                vec3 cheek = (texture2D(sTexture, toTexture(c)).rgb + texture2D(sTexture, toTexture(c + side)).rgb +
                    texture2D(sTexture, toTexture(c - side)).rgb) / 3.0;
                float yc = dot(cheek, LUMA);
                vec2 o = uSmoothTexel * 1.5;
                vec3 b = 0.25 * (texture2D(sTexture, uv + vec2(o.x, 0.0)).rgb + texture2D(sTexture, uv - vec2(o.x, 0.0)).rgb +
                    texture2D(sTexture, uv + vec2(0.0, o.y)).rgb + texture2D(sTexture, uv - vec2(0.0, o.y)).rgb);
                float yb = dot(b, LUMA);
                float gain = clamp((yc + 0.01) / (yb + 0.01), 1.0, 1.0 + uUnderEye);
                float lash = (1.0 - smoothstep(0.4, 0.65, y / (yb + 0.001))) * (1.0 - smoothstep(0.13, 0.2, al));
                float w = m * max(skinMask(b), 0.8 * skinMask(cheek)) * (1.0 - lash);
                vec3 lifted = src + b * ((gain - 1.0) * 0.9 * uUnderEye);
                float yl = dot(lifted, LUMA);
                vec3 lch = lifted - vec3(yl);
                lifted = vec3(yl) + mix(lch, (cheek - vec3(yc)) * (yl / max(yc, 0.01)), 0.35 * uUnderEye);
                src = mix(src, clamp(lifted, 0.0, 1.0), w);
            }
        }
        // Eyes: clarity (local contrast) and a touch of brightness inside the eye opening. Dark
        // detail (lashes, the lid line) is boosted only half as much, so it never reads as eyeliner.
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
                float dl = dot(detail, LUMA);
                float floorK = smoothstep(0.01, 0.04, abs(dl)) * (dl < 0.0 ? 0.5 : 1.0);
                src += uEyeClarity * m * (0.8 * detail * floorK + 0.05 * smoothstep(0.25, 0.7, y));
            }
        }
        // Teeth (R 1.23.14). The old test let only near-white teeth through (it refused anything
        // with colour), so yellow teeth, the ones that need it, were never touched. Now teeth are
        // told from lips and gums by redness, not by colour as such: bright, not red, and not blue.
        // They lose most of their yellow and lift a little. The mouth area is wider and taller, for
        // a full smile.
        if (uTeeth > 0.0) {
            float m = ellipse(q, uMouth, across, down, 0.55 * faceD, 0.26 * faceD) * faceOn;
            float red = (src.r - src.g) / max(src.r, 0.001);
            float yellow = min(src.r, src.g) - src.b;
            float teeth = m * smoothstep(0.28, 0.42, y) * (1.0 - smoothstep(0.14, 0.24, red)) * smoothstep(0.0, 0.05, yellow + 0.03);
            vec3 white = vec3(y) + 0.2 * (src - vec3(y));
            src = mix(src, min(white * (1.0 + 0.12 * uTeeth), vec3(1.0)), 0.85 * uTeeth * teeth);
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
