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

// One tap of the under-eye local mean (R 1.23.25): a tap much darker than the pixel itself (a lash,
// the lid line) counts as the pixel.
vec3 underEyeTap(vec2 at, vec3 here, float yHere) {
    vec3 t = texture2D(sTexture, at).rgb;
    return dot(t, LUMA) < yHere - 0.06 ? here : t;
}

// The dark-circle area under one eye (R 1.23.25): nothing above the lashes, fading in over 0.05 eye
// distances below the lower lid (an arc 0.075 below the eye's centre, rising to the corners), held
// in a soft ellipse that leans toward the nose ([inward] is +1 or -1 along [across]). No edge is
// harder than 0.05 eye distances, so a detection a few pixels off moves it without showing a line.
float underEyeMask(vec2 q, vec2 eye, float inward, vec2 across, vec2 down, float faceD) {
    float al = dot(q - eye, down) / faceD;
    float si = dot(q - eye, across) / faceD;
    float lid = 0.075 * sqrt(max(0.0, 1.0 - (si / 0.27) * (si / 0.27)));
    float top = smoothstep(-0.005, 0.045, al - lid);
    vec2 e = vec2((si * inward - 0.03) / 0.31, (al - 0.13) / 0.17);
    return top * (1.0 - smoothstep(0.55, 1.0, length(e)));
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
    // Skin (R 1.23.16). The live preview now does what the saved photo does: frequency separation
    // at a scale set by the face (rings at 3%, 6% and 11% of the eye distance), so a close selfie
    // and a small face get the same look. The old preview smoothed over a fixed 7-15 px and then
    // gave back 72% of it (Texture), so Skin 30 changed about 6% of the face: nothing to see.
    if (uSmooth > 0.0 || uSpots > 0.0 || uEvenTone > 0.0) {
        float ySrc = dot(src, LUMA);
        // The face's own skin (both cheeks and the forehead) when a face is known.
        vec3 refSkin = src;
        float hasRef = 0.0;
        if (faceOn > 0.0) {
            refSkin = (texture2D(sTexture, toTexture(uEyeL + down * 0.68 * faceD)).rgb +
                texture2D(sTexture, toTexture(uEyeR + down * 0.68 * faceD)).rgb +
                texture2D(sTexture, toTexture(eyeMid - down * 0.55 * faceD)).rgb) / 3.0;
            hasRef = skinMask(refSkin);
        }
        float yRef = mix(0.45, dot(refSkin, LUMA), hasRef);
        // Beard, stubble, brows and hair are much darker than the face's skin: they keep their
        // texture. Relative to the face, so skin in dim light is still smoothed.
        float gate = hasRef > 0.0 ? smoothstep(0.42, 0.62, ySrc / max(yRef, 0.02)) : smoothstep(0.12, 0.22, ySrc);
        float sm = skinMask(src) * gate;
        if (sm > 0.0) {
            vec2 bx = vec2(uSmoothTexel.x, 0.0);
            vec2 by = vec2(0.0, uSmoothTexel.y);
            float rF = 1.5;
            float rN = 3.0;
            float rB = 5.0;
            if (faceOn > 0.0) {
                bx = (uTexMatrix * vec4(1.0 / uAspect, 0.0, 0.0, 0.0)).xy;
                by = (uTexMatrix * vec4(0.0, 1.0, 0.0, 0.0)).xy;
                float minR = 0.25 * uSmoothTexel.y;
                rF = max(0.028 * faceD, minR);
                rN = max(0.06 * faceD, 2.0 * minR);
                rB = max(0.11 * faceD, 3.0 * minR);
            }
            float a = uSmooth;
            float sigma = 0.06 + 0.04 * a;
            vec3 fineAcc = src;
            float fineW = 1.0;
            vec3 nearAcc = vec3(0.0);
            float nearW = 0.0;
            vec3 baseAcc = vec3(0.0);
            float baseW = 0.0;
            for (int i = 0; i < 8; i++) {
                float ang = float(i) * 0.7853982;
                vec2 d = cos(ang) * bx + sin(ang) * by;
                vec2 d2 = cos(ang + 0.3926991) * bx + sin(ang + 0.3926991) * by;
                vec3 cF = texture2D(sTexture, uv + d * rF).rgb;
                vec3 cN = texture2D(sTexture, uv + d2 * rN).rgb;
                vec3 cB = texture2D(sTexture, uv + d * rB).rgb;
                float dF = dot(cF - src, LUMA);
                float kF = skinMask(cF) * exp(-dF * dF * 300.0);
                fineAcc += cF * kF;
                fineW += kF;
                float sN = skinMask(cN);
                nearAcc += cN * sN;
                nearW += sN;
                float dN = dot(cN, LUMA) - ySrc;
                float dB = dot(cB, LUMA) - ySrc;
                float kN = sN * exp(-dN * dN / (2.0 * sigma * sigma));
                float kB = skinMask(cB) * exp(-dB * dB / (2.0 * sigma * sigma));
                baseAcc += cN * kN + cB * kB;
                baseW += kN + kB;
            }
            // Pores and fine lines removed; the spot-size surround; the face's light (edge-aware).
            vec3 noFine = fineAcc / fineW;
            vec3 ring = nearW > 0.05 ? nearAcc / nearW : noFine;
            vec3 base = (baseAcc + noFine) / (baseW + 1.0);
            float yF = dot(noFine, LUMA);
            float yN = dot(ring, LUMA);
            float yB = dot(base, LUMA);
            // Spots: a blob darker or redder than the skin around it is shifted up to it; pores and
            // texture inside it are kept, so the patch never looks smudged.
            if (uSpots > 0.0) {
                float darker = yN - yF;
                float redder = (noFine.r - noFine.g) - (ring.r - ring.g);
                float spot = max(smoothstep(0.012, 0.045, darker), smoothstep(0.015, 0.06, redder));
                vec3 shift = (ring - noFine) * spot * sm * min(1.0, 1.2 * uSpots);
                src += shift;
                noFine += shift;
                yF = dot(noFine, LUMA);
            }
            // Smooth and Texture: unevenness (bumps, blotches, shine) goes first; pores and fine lines
            // are softened only by how low Texture is, as the saved photo does.
            if (a > 0.0) {
                float y = dot(src, LUMA);
                float detail = y - yF;
                float uneven = clamp(yF - yB, -0.12, 0.12);
                float evenOut = min(1.0, 1.25 * a);
                float detailGain = 1.0 - (0.35 + 0.4 * a) * (1.0 - uKeepTexture);
                float dy = -sm * (evenOut * uneven + (1.0 - detailGain) * detail);
                vec3 chroma = src - vec3(y);
                chroma = mix(chroma, ring - vec3(yN), min(1.0, 0.9 * a) * sm * 0.7);
                src = vec3(y + dy) + chroma;
            }
            // Tone: colour blotches (redness, patches) come out against the broader skin, the hue
            // moves toward the face's own skin, and darker patches come up part way.
            if (uEvenTone > 0.0) {
                float t = uEvenTone;
                float y = dot(src, LUMA);
                vec3 chroma = src - vec3(y);
                vec3 blotch = clamp((ring - vec3(yN)) - (base - vec3(yB)), -0.1, 0.1);
                chroma -= sm * min(1.0, 1.15 * t) * blotch;
                if (hasRef > 0.0) {
                    vec3 refChroma = refSkin - vec3(yRef);
                    vec3 target = refChroma / (length(refChroma) + 0.0001) * mix(length(chroma), length(refChroma), 0.35);
                    chroma = mix(chroma, target, sm * hasRef * 0.6 * t);
                }
                float lift = max(yRef * 0.92 - yN, 0.0) * 0.35 * t * sm * hasRef;
                src = vec3(y + lift - sm * 0.6 * t * clamp(yN - yB, -0.1, 0.1)) + chroma;
            }
        }
    }
    if (faceOn > 0.0) {
        float y = dot(src, LUMA);
        // Under-eye (R 1.23.25). His S25 at 100 (1.23.21 and 1.23.24): a pale, flat, orange band
        // with a hard top edge on the lower lash line and a straight cut at eye height beside the
        // nose, and the lashes, kept out of the lift, stood dark against it like eyeliner. Three
        // causes: the mask was a box (sides cut at eye height, 0.035 eye distances of feather at the
        // lid), the lift was a gain of up to 5x on a 4-tap mean, so every pixel went to the cheek's
        // level and texture went flat, and lashes were held back while the skin around them rose.
        // Now: a soft crescent hung under each eye (an ellipse leaning toward the nose, fading in
        // over 0.05 eye distances from the lid, no straight edge anywhere); the shadow is measured
        // as a 9-tap mean at 3% of the eye distance and only its shortfall against the cheek is
        // added, the same to every pixel nearby, so pores, lashes and creases keep their contrast;
        // the cast moves toward the cheek's colour as much as the circle was dark. Checked on his
        // own frames, with the eye points moved 6% of the eye distance up and down.
        if (uUnderEye > 0.0) {
            float inward = dot(uEyeR - uEyeL, across) >= 0.0 ? 1.0 : -1.0;
            float mL = underEyeMask(q, uEyeL, inward, across, down, faceD);
            float mR = underEyeMask(q, uEyeR, -inward, across, down, faceD);
            float m = max(mL, mR) * faceOn;
            if (m > 0.002) {
                vec2 e = mL >= mR ? uEyeL : uEyeR;
                // The cheek under the circle: the middle of three samples, so a beard edge, a shadow
                // or a highlight never sets it.
                vec2 c = e + down * 0.62 * faceD;
                vec2 side = across * 0.12 * faceD;
                vec3 c0 = texture2D(sTexture, toTexture(c)).rgb;
                vec3 c1 = texture2D(sTexture, toTexture(c + side)).rgb;
                vec3 c2 = texture2D(sTexture, toTexture(c - side)).rgb;
                float y0 = dot(c0, LUMA);
                float y1 = dot(c1, LUMA);
                float y2 = dot(c2, LUMA);
                vec3 cheek = (y0 - y1) * (y1 - y2) >= 0.0 ? c1 : ((y1 - y0) * (y0 - y2) >= 0.0 ? c0 : c2);
                float yc = dot(cheek, LUMA);
                vec2 tx = (uTexMatrix * vec4(0.03 * faceD / uAspect, 0.0, 0.0, 0.0)).xy;
                vec2 ty = (uTexMatrix * vec4(0.0, 0.03 * faceD, 0.0, 0.0)).xy;
                vec2 d1 = 0.7071 * (tx + ty);
                vec2 d2 = 0.7071 * (tx - ty);
                // A tap that is much darker than this pixel (a lash, the lid line) counts as this
                // pixel, so the skin beside the lashes is not lifted extra into a pale line.
                vec3 here = texture2D(sTexture, uv).rgb;
                float yHere = dot(here, LUMA);
                vec3 low = here + underEyeTap(uv + tx, here, yHere) + underEyeTap(uv - tx, here, yHere) +
                    underEyeTap(uv + ty, here, yHere) + underEyeTap(uv - ty, here, yHere) +
                    underEyeTap(uv + d1, here, yHere) + underEyeTap(uv - d1, here, yHere) +
                    underEyeTap(uv + d2, here, yHere) + underEyeTap(uv - d2, here, yHere);
                low /= 9.0;
                float yLow = dot(low, LUMA);
                float deficit = clamp(yc * 0.97 - yLow, 0.0, 0.26);
                float w = m * min(1.0, uUnderEye) * (0.55 + 0.45 * smoothstep(0.05, 0.4, skinMask(low)));
                // The iris and pupil are never lifted, even when the eye points sit a little low.
                w *= 1.0 - smoothstep(0.38, 0.28, yLow / max(yc, 0.001));
                vec3 lifted = src + vec3(w * deficit);
                float yo = dot(lifted, LUMA);
                vec3 chroma = lifted - vec3(yo);
                vec3 cheekChroma = (cheek - vec3(yc)) * (yo / max(yc, 0.01));
                chroma = mix(chroma, cheekChroma, w * smoothstep(0.0, 0.08, deficit) * 0.75);
                src = clamp(vec3(yo) + chroma, 0.0, 1.0);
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
