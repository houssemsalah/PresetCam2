package com.presetcam.processing

/**
 * GLSL ES 1.00 sources for the GPU colour stage (look LUT + filter). The look itself is a baked
 * 33-point 3D LUT ([com.presetcam.domain.look.LutBaker]) stored as a 2D atlas on texture unit 1
 * and read with manual tetrahedral filtering (four texel-centre reads mixed in float, as
 * [com.presetcam.domain.look.LutBaker.sample] does on the CPU), which works on every GLES 2.0 GPU and for both the camera's external texture and photos. One fragment body serves the camera stream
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
// Tone's skin field (T4): the saved photo's skin mask, blotch baseline, zone colour and redness
// field, measured on the detector's frame and kept on a grid in the face's own frame (SkinField).
uniform float uFieldOn;
uniform sampler2D sSkinField;
uniform vec4 uFieldGrid;
uniform vec2 uFieldHalf;
uniform vec4 uFieldRange;
uniform vec3 uFieldTypR;
uniform vec2 uFieldMean;
uniform float uPixelQ;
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

// Skin pigments in ln(RGB), as in SkinPigment: what more melanin or blood absorbs per channel.
const vec3 MELANIN = vec3(-0.30, -0.52, -1.0);
const vec3 MEL_C = vec3(-0.30, -0.52, -1.0) - vec3(-0.6066667);
const vec3 HAEMOGLOBIN = vec3(-0.06, -1.0, -0.78);
// Where Tone reads the face's own colour, in eye distances (across, down) from between the eyes:
// both cheeks near and far, the forehead in three places, the nose and the chin.
vec2 facePoint(int i) {
    if (i == 0) return vec2(-0.45, 0.42);
    if (i == 1) return vec2(0.45, 0.42);
    if (i == 2) return vec2(-0.55, 0.68);
    if (i == 3) return vec2(0.55, 0.68);
    if (i == 4) return vec2(0.0, 0.30);
    if (i == 5) return vec2(-0.35, 0.85);
    if (i == 6) return vec2(0.35, 0.85);
    if (i == 7) return vec2(0.0, 0.45);
    return vec2(0.0, 1.5);
}
const vec3 BT601 = vec3(0.299, 0.587, 0.114);

// The saved photo's skin colour test (RetouchEngine.skinLikelihood), in the same BT.601 terms.
float skinLike(vec3 c) {
    float y = dot(c, BT601);
    float cb = (c.b - y) * 0.564;
    float cr = (c.r - y) * 0.713;
    float inCr = smoothstep(-0.005, 0.03, cr) * (1.0 - smoothstep(0.19, 0.26, cr));
    float inCb = smoothstep(-0.25, -0.17, cb) * (1.0 - smoothstep(0.01, 0.05, cb));
    float inY = smoothstep(0.04, 0.12, y) * (1.0 - smoothstep(0.96, 0.995, y));
    return inCr * inCb * inY;
}

// A 16-bit value from the skin field's two bytes (high, low), 0..1.
float unpack16(vec2 b) {
    return (b.x * 65280.0 + b.y * 255.0) / 65535.0;
}

vec2 ycc(vec3 c) {
    float y = dot(c, BT601);
    return vec2((c.b - y) / 1.772, (c.r - y) / 1.402);
}

float softLimit(float v, float limit) {
    float e = exp(2.0 * clamp(v / limit, -9.0, 9.0));
    return limit * (e - 1.0) / (e + 1.0);
}

float det3(vec3 a, vec3 b, vec3 c) {
    return a.x * (b.y * c.z - b.z * c.y) - b.x * (a.y * c.z - a.z * c.y) + c.x * (a.y * b.z - a.z * b.y);
}

// The pigment share of a deviation d in ln(RGB) from skin whose ln colour is base: solves
// d = light (1, 1, 1) + shine (1 / colour) + pigment, by Cramer's rule (SkinPigment.share).
float pigmentShare(vec3 d, vec3 base, vec3 p) {
    vec3 shine = 1.0 / max(exp(base), vec3(0.05));
    vec3 one = vec3(1.0);
    float det = det3(one, shine, p);
    if (abs(det) < 1e-6) return 0.0;
    return det3(one, shine, d) / det;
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
// graded colour, alpha how much the input colour is skin. Read tetrahedrally, as
// LutBaker.sample does on the CPU: the four corners of the tetrahedron the colour falls in,
// each read at its texel centre so the texture filter adds nothing, mixed in full float. A grey
// reads only grey-axis lattice points and stays as neutral as the look made it.
vec4 lutAt(vec3 p) {
    float n = uLutSize;
    return texture2D(sLut, vec2((p.r + 0.5) / (n * n) + p.b / n, (p.g + 0.5) / n));
}

vec4 lookLut(vec3 c) {
    float n = uLutSize;
    vec3 s = clamp(c, 0.0, 1.0) * (n - 1.0);
    vec3 p0 = min(floor(s), vec3(n - 2.0));
    vec3 f = s - p0;
    vec3 d1;
    vec3 d2;
    if (f.r >= f.g) {
        if (f.g >= f.b) { d1 = vec3(1.0, 0.0, 0.0); d2 = vec3(1.0, 1.0, 0.0); }
        else if (f.r >= f.b) { d1 = vec3(1.0, 0.0, 0.0); d2 = vec3(1.0, 0.0, 1.0); }
        else { d1 = vec3(0.0, 0.0, 1.0); d2 = vec3(1.0, 0.0, 1.0); }
    } else {
        if (f.b > f.g) { d1 = vec3(0.0, 0.0, 1.0); d2 = vec3(0.0, 1.0, 1.0); }
        else if (f.b > f.r) { d1 = vec3(0.0, 1.0, 0.0); d2 = vec3(0.0, 1.0, 1.0); }
        else { d1 = vec3(0.0, 1.0, 0.0); d2 = vec3(1.0, 1.0, 0.0); }
    }
    float hi = dot(f, d1);
    float mid = dot(f, d2) - hi;
    float lo = f.r + f.g + f.b - hi - mid;
    return (1.0 - hi) * lutAt(p0) + (hi - mid) * lutAt(p0 + d1) + (mid - lo) * lutAt(p0 + d2) + lo * lutAt(p0 + vec3(1.0));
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

// 0 on the lips, 1 elsewhere (R 1.24.0): the lips' red is theirs, not redness to take out, and
// the saved photo's skin mask leaves them out too. Soft over a fifth of their size, so a mouth
// found a little off shows no edge.
float offLips(vec2 p, vec2 across, vec2 down, float faceD, float faceOn) {
    if (faceOn <= 0.0) return 1.0;
    vec2 d = p - uMouth;
    float e = length(vec2(dot(d, across) / (0.5 * faceD), dot(d, down) / (0.24 * faceD)));
    return smoothstep(0.85, 1.15, e);
}

// How much one tap counts toward Tone's baseline (R 1.24.0): skin coloured, and not an eye, a
// brow, a nostril or hair, which are all far darker than the face's own skin.
float toneTap(vec3 c, float yFace) {
    return skinMask(c) * smoothstep(0.45, 0.65, dot(c, LUMA) / max(yFace, 0.02));
}

// How far a colour's hue turns from the face's, as the sine of the angle in the Cb-Cr plane:
// negative toward yellow (hair), positive toward red (blood).
float hueOff(vec3 c, vec3 face) {
    vec2 a = ycc(c);
    vec2 b = ycc(face);
    return (a.x * b.y - a.y * b.x) / max(length(a) * length(b), 1e-6);
}

// 0 for hair, 1 for skin: hair passes the skin colour test but turns yellower than the face's own
// skin by 7 degrees or more, or is both darker and a little yellower (a fringe in shade).
float hairless(vec3 c, vec3 face, float known) {
    float s = hueOff(c, face);
    float k = known * smoothstep(0.01, 0.03, length(ycc(c)));
    float ratio = dot(c, LUMA) / max(dot(face, LUMA), 0.02);
    return mix(1.0, smoothstep(-0.225, -0.122, s), k) * (1.0 - k * (1.0 - smoothstep(0.6, 0.85, ratio)) * (1.0 - smoothstep(-0.208, -0.105, s)));
}

// The face's oval (Tone's baseline, R 1.24.0): 1 over the face from the brows to the chin and
// out to the cheeks, 0 past the jaw and the hairline. With no face known every tap counts.
float faceOval(vec2 p, vec2 eyeMid, vec2 across, vec2 down, float faceD, float faceOn) {
    if (faceOn <= 0.0) return 1.0;
    vec2 d = p - (eyeMid + down * 0.45 * faceD);
    float e = length(vec2(dot(d, across) / (1.0 * faceD), dot(d, down) / (1.15 * faceD)));
    return 1.0 - smoothstep(0.8, 1.0, e);
}

// Where Tone works (R 1.24.0), like the saved photo's face outline: out to the ears, up to the
// hairline and down to the chin, set from the eyes-to-mouth distance (the chin sits about 1.85 of
// it below the eyes), so the neck under the jaw is left alone. The sides draw in toward the jaw.
float toneArea(vec2 p, vec2 eyeMid, vec2 across, vec2 down, float faceD) {
    float em = max(dot(uMouth - eyeMid, down), 0.5 * faceD);
    vec2 d = p - eyeMid;
    float y = dot(d, down);
    float x = abs(dot(d, across));
    float halfW = faceD * (1.20 - 0.30 * clamp((y - em) / em, 0.0, 1.0));
    return smoothstep(-1.25 * faceD, -0.95 * faceD, y) * (1.0 - smoothstep(1.75 * em, 2.05 * em, y)) *
        (1.0 - smoothstep(halfW - 0.25 * faceD, halfW + 0.05 * faceD, x));
}

// The brows, which the saved photo cuts out of its skin mask: a soft ellipse over each eye.
float browCut(vec2 p, vec2 eye, vec2 across, vec2 down, float faceD) {
    vec2 d = p - (eye - down * 0.24 * faceD);
    float u = dot(d, across) / (0.38 * faceD);
    float v = dot(d, down) / (0.10 * faceD);
    return smoothstep(0.75, 1.15, sqrt(u * u + v * v));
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
    // Where the pixel drawn here comes from: the warps below move it, and the skin field
    // describes the unwarped frame.
    vec2 srcQ = q;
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
        srcQ = p;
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
        if (sm > 0.0 || (uEvenTone > 0.0 && faceOn > 0.0)) {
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
            vec3 boxAcc = src;
            for (int i = 0; i < 8; i++) {
                float ang = float(i) * 0.7853982;
                vec2 d = cos(ang) * bx + sin(ang) * by;
                vec2 d2 = cos(ang + 0.3926991) * bx + sin(ang + 0.3926991) * by;
                vec3 cF = texture2D(sTexture, uv + d * rF).rgb;
                vec3 cN = texture2D(sTexture, uv + d2 * rN).rgb;
                vec3 cB = texture2D(sTexture, uv + d * rB).rgb;
                float dF = dot(cF - src, LUMA);
                boxAcc += cF;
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
            // Tone (R 1.24.0): the same model as the saved photo (RetouchEngine.evenTone, then
            // FaceTone.reduceRedness), so the viewfinder shows what Tone will save. The old preview
            // only nudged colour toward a three-tap average and lifted dark patches: on a test face
            // with planted sun spots and red patches it removed 0-3% of either, while the saved
            // photo removed 34-70% of the brown and 46-77% of the red, and at 100 the preview made
            // the skin darker and blotchier. A pixel differs from the skin around it by light (all
            // channels alike), shine (adds white) and pigment; in ln(RGB) each has its own
            // direction, so only the melanin and haemoglobin shares are taken out.
            // With no face found the saved photo isn't retouched at all, so neither is the preview.
            if (uEvenTone > 0.0 && faceOn > 0.0) {
                float t = uEvenTone;
                // Tone's strength follows the softened pixel's skin test, so it doesn't flicker with
                // grain, and a brown spot (which reads a little less skin-like) is still taken out.
                vec3 boxF = boxAcc / 9.0;
                if (uFieldOn > 0.5) {
                    // The skin field (T4, supervisor's changes): the saved photo's own skin mask and
                    // whole-face measurements, taken on the detector's frame by the saved photo's
                    // code (SkinField) and read here at this pixel's place in the face. The per-pixel
                    // estimate below (rings of taps, a hue test for hair) left the top of a paler
                    // the band above the brows out and sat a little browner than the saved baseline: the
                    // preview came out 0.27 L darker than the saved photo there. With the field it
                    // is within 0.05 L on every test face, and the 16 ring taps are not needed.
                    vec2 fd = srcQ - eyeMid;
                    vec2 fc = (vec2(dot(fd, across), dot(fd, down)) / faceD - uFieldGrid.xy) * uFieldGrid.zw;
                    float inField = step(0.0, fc.x) * step(fc.x, 1.0) * step(0.0, fc.y) * step(fc.y, 1.0);
                    fc = clamp(fc, uFieldHalf, vec2(1.0) - uFieldHalf);
                    vec4 f0 = texture2D(sSkinField, vec2(fc.x, fc.y * 0.2));
                    vec4 f1 = texture2D(sSkinField, vec2(fc.x, (fc.y + 1.0) * 0.2));
                    vec4 f2 = texture2D(sSkinField, vec2(fc.x, (fc.y + 2.0) * 0.2));
                    vec4 f3 = texture2D(sSkinField, vec2(fc.x, (fc.y + 3.0) * 0.2));
                    vec4 f4 = texture2D(sSkinField, vec2(fc.x, (fc.y + 4.0) * 0.2));
                    // The saved mask is read on a small box blur, as the softened pixel here.
                    float smT = inField * unpack16(f0.rg) * skinLike(boxF);
                    vec3 typ = uFieldRange.x + uFieldRange.y * vec3(unpack16(f0.ba), unpack16(f1.rg), unpack16(f1.ba));
                    vec3 fR = uFieldRange.x + uFieldRange.y * vec3(unpack16(f2.rg), unpack16(f2.ba), unpack16(f3.rg));
                    vec2 far = uFieldRange.z + uFieldRange.w * vec2(unpack16(f3.ba), unpack16(f4.rg));
                    // Melanin, read as the saved photo reads it: the pixel softened over a pixel or
                    // two (a 3x3 binomial, from four reads half a pixel off on the diagonals) and
                    // the nine fine taps, against the typical skin around it.
                    float dT = 0.5 * uPixelQ;
                    vec3 nearT = 0.25 * (texture2D(sTexture, uv + (bx + by) * dT).rgb + texture2D(sTexture, uv + (bx - by) * dT).rgb +
                        texture2D(sTexture, uv - (bx + by) * dT).rgb + texture2D(sTexture, uv - (bx - by) * dT).rgb);
                    vec3 dm = log(max(0.5 * (nearT + boxF), vec3(1.0 / 512.0))) - typ;
                    float tm = dot(dm - vec3((dm.r + dm.g + dm.b) / 3.0), MEL_C) / dot(MEL_C, MEL_C);
                    float peak = max(max(noFine.r, noFine.g), noFine.b);
                    float clipped = tm < 0.0 ? smoothstep(0.985, 1.0, peak) : 0.0;
                    float take = min(1.0, 2.0 * t) * softLimit(tm, 0.25) * (1.0 - clipped);
                    vec3 melFix = exp(-take * MELANIN);
                    src = mix(src, min(src * melFix, vec3(1.0)), smT);
                    vec3 soft = min(noFine * melFix, vec3(1.0));
                    // Colour: fine chroma noise toward the softened skin, and the zones part way to
                    // the face's mean zone colour, both as the saved photo.
                    vec2 here = ycc(src);
                    vec2 near = ycc(soft);
                    vec2 zoneShift = 0.6 * t * t * (far - uFieldMean);
                    vec2 shift = 0.5 * t * (here - near) + zoneShift;
                    here -= smT * shift;
                    float yy = dot(src, BT601);
                    src = vec3(yy + 1.402 * here.y, yy - 0.344136 * here.x - 0.714136 * here.y, yy + 1.772 * here.x);
                    // Redness on what those steps left of the softened skin (both rings, so the
                    // surround is smooth), against the saved photo's redness field and typical skin.
                    vec3 dR = log(max((noFine + ring) * 0.5, vec3(1.0 / 512.0))) - typ;
                    float tmR = dot(dR - vec3((dR.r + dR.g + dR.b) / 3.0), MEL_C) / dot(MEL_C, MEL_C);
                    float takeS = min(1.0, 2.0 * t) * softLimit(tmR, 0.25) * (1.0 - clipped);
                    vec3 bR = exp(dR + typ - takeS * MELANIN);
                    vec2 cR = ycc(bR) - smT * zoneShift;
                    float yR = dot(bR, BT601);
                    bR = max(vec3(yR + 1.402 * cR.y, yR - 0.344136 * cR.x - 0.714136 * cR.y, yR + 1.772 * cR.x), vec3(1.0 / 512.0));
                    float local = pigmentShare(log(bR) - fR, fR, HAEMOGLOBIN);
                    float broad = pigmentShare(fR - uFieldTypR, uFieldTypR, HAEMOGLOBIN);
                    float zone = 0.3 + 0.5 * t;
                    float takeR = min(1.0, 1.8 * t) * (smoothstep(0.0, 0.025, local) * local + zone * smoothstep(0.0, 0.025, broad) * broad);
                    src = mix(src, min(src * exp(-takeR * HAEMOGLOBIN), vec3(1.0)), smT);
                } else {
                // Without a field (no face outline yet, or a face too small for one): the estimate
                // from taps around the pixel.
                    float smT = skinMask(boxF) * offLips(q, across, down, faceD, faceOn) *
                        (hasRef > 0.0 ? smoothstep(0.42, 0.62, dot(boxF, LUMA) / max(yRef, 0.02)) : smoothstep(0.12, 0.22, dot(boxF, LUMA)));
                    // The face's own colour, which zones move toward and hair is told apart from: nine
                    // points over the cheeks, nose and chin (the same texels for every pixel, so they come
                    // from the cache), taken again with any point far from the rest (a shadow, shine)
                    // weighted down. None on the forehead: a fringe covers it often enough that three
                    // forehead points of nine pulled the face's colour toward the hair, and then hair
                    // passed as skin. The three points the smoothing uses leaned toward whichever cheek
                    // was lit, and the whole face drifted toward that cheek's colour.
                    vec3 faceLog = log(max(refSkin, vec3(1.0 / 512.0)));
                    float faceW = 0.0;
                    {
                        vec3 pl[9];
                        float pw[9];
                        vec3 sumP = vec3(0.0);
                        for (int i = 0; i < 9; i++) {
                            vec2 at = facePoint(i);
                            vec3 c = texture2D(sTexture, toTexture(eyeMid + across * at.x * faceD + down * at.y * faceD)).rgb;
                            pw[i] = skinMask(c);
                            pl[i] = log(max(c, vec3(1.0 / 512.0)));
                            sumP += pl[i] * pw[i];
                            faceW += pw[i];
                        }
                        if (faceW > 0.5) {
                            vec3 m0 = sumP / faceW;
                            vec3 sumQ = vec3(0.0);
                            float wQ = 0.0;
                            for (int i = 0; i < 9; i++) {
                                vec3 e = abs(pl[i] - m0);
                                float z = (e.r + e.g + e.b) / 0.08;
                                float k = pw[i] / (1.0 + z * z);
                                sumQ += pl[i] * k;
                                wQ += k;
                            }
                            faceLog = wQ > 0.05 ? sumQ / wQ : m0;
                        }
                    }
                    float faceKnown = smoothstep(0.5, 2.0, faceW);
                    vec3 faceRgb = exp(faceLog);
                    // Where the saved photo works: inside the face's outline (not the neck), not the brows,
                    // and not hair, which can pass the colour test. All of it is read on the plain mean of
                    // the nine fine taps, as the saved photo reads its gates on a small box blur, so a
                    // single strand doesn't stand out against skin evened around it. Measured on the
                    // sample face at 100 (R 1.24.0 review at 200%): the light fringe went grey, the brows
                    // broke into dashes and the neck took a pink band before these.
                    smT *= toneArea(q, eyeMid, across, down, faceD);
                    smT *= browCut(q, uEyeL, across, down, faceD) * browCut(q, uEyeR, across, down, faceD);
                    // Dark hair: under half to 0.7 of the face's light (the saved photo's limits), read on
                    // the brightest channel, so a red patch (darker only in green and blue) still counts.
                    if (faceKnown > 0.0) smT *= mix(1.0, smoothstep(0.5, 0.7, max(max(boxF.r, boxF.g), boxF.b) / max(max(max(faceRgb.r, faceRgb.g), faceRgb.b), 0.02)), faceKnown);
                    smT *= hairless(boxF, faceRgb, faceKnown);
                    float ratio = dot(boxF, LUMA) / max(dot(faceRgb, LUMA), 0.02);
                    float chroma = smoothstep(0.01, 0.03, length(ycc(boxF)));
                    // Above the brows the hairline varies most: past 0.7 eye distances up Tone carries on
                    // only over colour that is plainly the face's own (a high bare forehead).
                    float yUp = dot(q - eyeMid, down);
                    float sure = smoothstep(-0.174, -0.087, hueOff(boxF, faceRgb)) * smoothstep(0.75, 0.9, ratio);
                    smT *= mix(smoothstep(-1.0 * faceD, -0.7 * faceD, yUp), 1.0, mix(1.0, sure, faceKnown * chroma));
                    // Two rings of skin around the pixel, at 0.22 and 0.45 eye distances, near the
                    // saved photo's blotch baseline and redness field (a sixth and a quarter of the face).
                    vec3 lowLog = log(max(noFine, vec3(1.0 / 512.0)));
                    vec3 aLog[8];
                    vec3 bLog[8];
                    float aW[8];
                    float bW[8];
                    vec3 sumA = vec3(0.0);
                    vec3 sumB = vec3(0.0);
                    float wA = 0.0;
                    float wB = 0.0;
                    float yFace = faceKnown > 0.0 ? dot(faceRgb, LUMA) : ySrc;
                    float rA = 0.22 * faceD;
                    float rB2 = 0.45 * faceD;
                    for (int i = 0; i < 8; i++) {
                        float ang = float(i) * 0.7853982;
                        vec2 da = cos(ang) * bx + sin(ang) * by;
                        vec2 db = cos(ang + 0.3926991) * bx + sin(ang + 0.3926991) * by;
                        vec3 ca = texture2D(sTexture, uv + da * rA).rgb;
                        vec3 cb = texture2D(sTexture, uv + db * rB2).rgb;
                        // Only skin inside the face's oval counts: hair, a brown wall or a tan neck
                        // can pass the colour test, and a baseline drawn from them made all skin browner.
                        vec2 ua = vec2(cos(ang), sin(ang));
                        vec2 ub = vec2(cos(ang + 0.3926991), sin(ang + 0.3926991));
                        aW[i] = toneTap(ca, yFace) * faceOval(q + ua * rA, eyeMid, across, down, faceD, faceOn) * offLips(q + ua * rA, across, down, faceD, faceOn);
                        bW[i] = toneTap(cb, yFace) * faceOval(q + ub * rB2, eyeMid, across, down, faceD, faceOn) * offLips(q + ub * rB2, across, down, faceD, faceOn);
                        aLog[i] = log(max(ca, vec3(1.0 / 512.0)));
                        bLog[i] = log(max(cb, vec3(1.0 / 512.0)));
                        sumA += aLog[i] * aW[i];
                        sumB += bLog[i] * bW[i];
                        wA += aW[i];
                        wB += bW[i];
                    }
                    // The typical skin: both rings, taken twice more with every tap that stands out
                    // from the last estimate (a blotch, a highlight, an eye's white) weighted down, so
                    // neither the flaw nor a feature beside it pulls the baseline it is judged against.
                    // Single taps are few, so one left in would show as a faint copy of the feature
                    // at the ring's distance from it. The weights stay gentle (a tap counts half once it
                    // is 0.5 off in summed log colour): sharper ones swung with every tap's noise and
                    // made the baseline, and so the correction, grainy.
                    vec3 typ = (wA + wB) > 0.05 ? (sumA + sumB) / (wA + wB) : lowLog;
                    // Judge the taps first against the face's own colour, not their plain mean: where the
                    // rings hold two kinds of colour (skin and a brow or fringe), the plain mean flips from
                    // one to the other between neighbouring pixels and drew blotches with hard edges.
                    if (faceKnown > 0.0) typ = mix(typ, faceLog, faceKnown);
                    vec3 fieldA = wA > 0.05 ? sumA / wA : typ;
                    for (int pass = 0; pass < 2; pass++) {
                        vec3 sumT = vec3(0.0);
                        vec3 sumTA = vec3(0.0);
                        vec3 sumTB = vec3(0.0);
                        float wTA = 0.0;
                        float wTB = 0.0;
                        for (int i = 0; i < 8; i++) {
                            vec3 ea = abs(aLog[i] - typ);
                            vec3 eb = abs(bLog[i] - typ);
                            float za = (ea.r + ea.g + ea.b) / 0.5;
                            float zb = (eb.r + eb.g + eb.b) / 0.5;
                            float ta = aW[i] / (1.0 + za * za);
                            float tb = bW[i] / (1.0 + zb * zb);
                            sumTA += aLog[i] * ta;
                            sumTB += bLog[i] * tb;
                            wTA += ta;
                            wTB += tb;
                        }
                        if (wTA + wTB > 0.02) typ = (sumTA + sumTB) / (wTA + wTB);
                        if (wTA > 0.02) fieldA = sumTA / wTA;
                    }
                    // Melanin: its share of the difference from the typical skin, softly limited so a
                    // mole or a brow is held back; full at 50. A paler patch near clipping is left alone.
                    // Read on the pixel itself, as the saved photo does: a share read on the pore-free
                    // estimate changed from pixel to pixel with its few taps and laid new grain over the
                    // skin (+9% fine texture at 100); on the pixel it also lifts a browner pore a little.
                    vec3 dm = log(max(src, vec3(1.0 / 512.0))) - typ;
                    float tm = dot(dm - vec3((dm.r + dm.g + dm.b) / 3.0), MEL_C) / dot(MEL_C, MEL_C);
                    float peak = max(max(noFine.r, noFine.g), noFine.b);
                    float clipped = tm < 0.0 ? smoothstep(0.985, 1.0, peak) : 0.0;
                    float take = min(1.0, 2.0 * t) * softLimit(tm, 0.25) * (1.0 - clipped);
                    vec3 melFix = exp(-take * MELANIN);
                    src = mix(src, min(src * melFix, vec3(1.0)), smT);
                    vec3 soft = min(noFine * melFix, vec3(1.0));
                    // Colour: fine chroma noise toward the softened skin, and at higher settings the
                    // zones (a redder nose, a darker forehead) part way to the face's own colour.
                    vec2 here = ycc(src);
                    vec2 near = ycc(soft);
                    vec2 far = ycc(exp(fieldA));
                    vec2 shift = 0.5 * t * (here - near);
                    shift += 0.6 * t * t * (far - ycc(faceRgb)) * faceKnown;
                    here -= smT * shift;
                    float yy = dot(src, BT601);
                    src = vec3(yy + 1.402 * here.y, yy - 0.344136 * here.x - 0.714136 * here.y, yy + 1.772 * here.x);
                    // Redness: the extra blood in each patch against the skin around it, and in broad
                    // rosy zones against the face's own colour; shadows and shine carry none. The saved
                    // photo measures it after the steps above, so here it is read on the softened pixel
                    // less the melanin just taken out, and a zone counts only what the zone evening left
                    // of it (measured before, both steps took the same red and the cheeks went grey).
                    // The surround is both rings: one ring of single pixels made the skin grainier.
                    float local = pigmentShare(log(max((noFine + ring) * 0.5, vec3(1.0 / 512.0))) - take * MELANIN - typ, typ, HAEMOGLOBIN);
                    float broad = faceKnown * (1.0 - 0.6 * t * t) * pigmentShare(typ - faceLog, faceLog, HAEMOGLOBIN);
                    float zone = 0.3 + 0.5 * t;
                    float takeR = min(1.0, 1.8 * t) * (smoothstep(0.0, 0.025, local) * local + zone * smoothstep(0.0, 0.025, broad) * broad);
                    src = mix(src, min(src * exp(-takeR * HAEMOGLOBIN), vec3(1.0)), smT);
                }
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
