package com.presetcam.ui.gallery

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.os.Handler
import android.os.Looper
import android.view.Surface
import com.presetcam.domain.videoedit.VideoFinish
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * The video editor's preview (R 1.23.16). The player decodes into this view's own texture and the
 * look, light and colour are drawn here as one 3D LUT, every frame, so every edit shows at once,
 * on every video. The 1.23.15 preview asked Media3's playback effects to rebuild their pipeline on
 * each change; on the S25 that showed nothing on most clips and could take the editor down.
 * Rotation and the crop to a shape are drawn here too, and the Detail tools (sharpen, vignette,
 * grain, R 1.23.17) with the same shader code the saved video uses ([VideoFinish]);
 * [setShowOriginal] shows the untouched clip for the before/after compare.
 */
internal class GradedVideoView(context: Context) : GLSurfaceView(context) {
    /** Called on the main thread with the surface the player should draw into, or null when it's gone. */
    var onSurface: ((Surface?) -> Unit)? = null

    private val main = Handler(Looper.getMainLooper())
    private val renderer = Renderer()

    init {
        setEGLContextClientVersion(2)
        setRenderer(renderer)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    /** The grade as a cube indexed `[red][green][blue]` of ARGB colours, or null for none. */
    fun setCube(cube: Array<Array<IntArray>>?) {
        queueEvent { renderer.pendingCube = cube ?: EMPTY; }
        requestRender()
    }

    /** Sharpen, vignette and grain, drawn on every frame after the grade. */
    fun setFinish(values: VideoFinish.Uniforms) {
        queueEvent { renderer.finish = values }
        requestRender()
    }

    fun setShowOriginal(on: Boolean) {
        queueEvent { renderer.original = on }
        requestRender()
    }

    /** Clockwise rotation in degrees (0, 90, 180, 270) and the shape to crop to (width / height), or null for the clip's own. */
    fun setGeometry(rotation: Int, aspect: Float?) {
        queueEvent {
            renderer.rotation = ((rotation % 360) + 360) % 360
            renderer.aspect = aspect
        }
        requestRender()
    }

    /** The clip's displayed size, so the crop is measured on the real picture. */
    fun setVideoSize(width: Int, height: Int) {
        if (width <= 0 || height <= 0) return
        queueEvent {
            renderer.videoAspect = width.toFloat() / height
            renderer.videoW = width
            renderer.videoH = height
        }
        requestRender()
    }

    /** An HDR (PQ) clip: its tones are mapped down here, as the saved video's are, so the preview isn't washed out. */
    fun setHdr(on: Boolean) {
        queueEvent { renderer.hdr = on }
        requestRender()
    }

    override fun onDetachedFromWindow() {
        main.post { onSurface?.invoke(null) }
        super.onDetachedFromWindow()
    }

    private inner class Renderer : GLSurfaceView.Renderer, SurfaceTexture.OnFrameAvailableListener {
        var pendingCube: Array<Array<IntArray>>? = null
        var original = false
        var rotation = 0
        var aspect: Float? = null
        var videoAspect = 1f
        var hdr = false
        var finish = VideoFinish.Uniforms.OFF
        var videoW = 1920
        var videoH = 1080

        private var program = 0
        private var videoTex = 0
        private var lutTex = 0
        private var lutSize = 0
        private var surfaceTexture: SurfaceTexture? = null
        private var surface: Surface? = null
        private val stMatrix = FloatArray(16)
        private val quad: FloatBuffer = ByteBuffer.allocateDirect(QUAD.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(QUAD)
            position(0)
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            program = link(VERTEX, FRAGMENT)
            val ids = IntArray(2)
            GLES20.glGenTextures(2, ids, 0)
            videoTex = ids[0]
            lutTex = ids[1]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTex)
            texParams(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTex)
            texParams(GLES20.GL_TEXTURE_2D)
            lutSize = 0
            surfaceTexture?.release()
            surface?.release()
            val st = SurfaceTexture(videoTex).also { it.setOnFrameAvailableListener(this) }
            val s = Surface(st)
            surfaceTexture = st
            surface = s
            android.opengl.Matrix.setIdentityM(stMatrix, 0)
            main.post { onSurface?.invoke(s) }
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
        }

        override fun onFrameAvailable(st: SurfaceTexture?) {
            requestRender()
        }

        override fun onDrawFrame(gl: GL10?) {
            val st = surfaceTexture ?: return
            var frameNs = 0L
            runCatching {
                st.updateTexImage()
                st.getTransformMatrix(stMatrix)
                frameNs = st.timestamp
            }
            pendingCube?.let { upload(it) }
            pendingCube = null
            GLES20.glClearColor(0f, 0f, 0f, 1f)
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
            GLES20.glUseProgram(program)
            val crop = crop()
            GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uSt"), 1, false, stMatrix, 0)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uRot"), (rotation / 90).toFloat())
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uCrop"), crop.first, crop.second)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLutOn"), if (!original && lutSize > 1) 1f else 0f)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uN"), lutSize.toFloat().coerceAtLeast(2f))
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uHdr"), if (hdr) 1f else 0f)
            val f = if (original) VideoFinish.Uniforms.OFF else finish
            // The output's own size decides the grain size, as the saved (cropped, turned) video's does.
            val turned = rotation == 90 || rotation == 270
            val outW = (if (turned) videoH else videoW) * crop.first
            val outH = (if (turned) videoW else videoH) * crop.second
            val (cx, cy) = VideoFinish.grainCells(outW.toInt().coerceAtLeast(1), outH.toInt().coerceAtLeast(1))
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVfSharpen"), f.sharpen)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVfVignette"), f.vignetteStops)
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uVfGrain"), f.grain)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uVfCells"), cx, cy)
            GLES20.glUniform2f(GLES20.glGetUniformLocation(program, "uTexel"), 1f / videoW.coerceAtLeast(1), 1f / videoH.coerceAtLeast(1))
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uSeed"), VideoFinish.seed(frameNs / 1000L))
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, videoTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "sVideo"), 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTex)
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "sLut"), 1)
            val aPos = GLES20.glGetAttribLocation(program, "aPos")
            GLES20.glEnableVertexAttribArray(aPos)
            GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 0, quad)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
            GLES20.glDisableVertexAttribArray(aPos)
        }

        /** How much of the turned picture each axis keeps so it fills the chosen shape. */
        private fun crop(): Pair<Float, Float> {
            val turned = if (rotation == 90 || rotation == 270) 1f / videoAspect else videoAspect
            val target = aspect ?: return 1f to 1f
            return if (turned > target) (target / turned) to 1f else 1f to (turned / target)
        }

        /** The cube as an (n·n) × n atlas: blue slices side by side, red across each, green down. */
        private fun upload(cube: Array<Array<IntArray>>) {
            val n = cube.size
            if (n < 2) {
                lutSize = 0
                return
            }
            val px = IntArray(n * n * n)
            for (r in 0 until n) for (g in 0 until n) for (b in 0 until n) px[g * n * n + b * n + r] = cube[r][g][b]
            val bmp = Bitmap.createBitmap(px, n * n, n, Bitmap.Config.ARGB_8888)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTex)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
            bmp.recycle()
            lutSize = n
        }

        private fun texParams(target: Int) {
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
    }

    private companion object {
        val EMPTY: Array<Array<IntArray>> = emptyArray()
        val QUAD = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)

        const val VERTEX = """
attribute vec2 aPos;
uniform mat4 uSt;
uniform float uRot;
uniform vec2 uCrop;
varying vec2 vUv;
varying vec2 vOut;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
    vOut = aPos * 0.5 + 0.5;
    // Output position -> the turned picture (cropped about its centre) -> the clip's own frame.
    vec2 o = 0.5 + (aPos * 0.5) * uCrop;
    vec2 s = o;
    if (uRot > 0.5 && uRot < 1.5) s = vec2(1.0 - o.y, o.x);
    else if (uRot > 1.5 && uRot < 2.5) s = vec2(1.0 - o.x, 1.0 - o.y);
    else if (uRot > 2.5) s = vec2(o.y, 1.0 - o.x);
    vUv = (uSt * vec4(s, 0.0, 1.0)).xy;
}
"""

        val FRAGMENT = """
#extension GL_OES_EGL_image_external : require
precision highp float;
uniform samplerExternalOES sVideo;
uniform vec2 uTexel;
uniform float uSeed;
varying vec2 vOut;
uniform sampler2D sLut;
uniform float uLutOn;
uniform float uN;
uniform float uHdr;
varying vec2 vUv;
vec3 lut(vec3 c) {
    float n = uN;
    vec3 s = clamp(c, 0.0, 1.0) * (n - 1.0);
    float b0 = floor(s.b);
    float b1 = min(b0 + 1.0, n - 1.0);
    float x = (s.r + 0.5) / (n * n);
    float y = (s.g + 0.5) / n;
    vec3 c0 = texture2D(sLut, vec2(x + b0 / n, y)).rgb;
    vec3 c1 = texture2D(sLut, vec2(x + b1 / n, y)).rgb;
    return mix(c0, c1, s.b - b0);
}
// PQ (BT.2100) to linear light, a soft roll-off to standard range, BT.2020 to BT.709, then gamma.
vec3 pqToSdr(vec3 e) {
    vec3 p = pow(max(e, 0.0), vec3(1.0 / 78.84375));
    vec3 l = pow(max(p - 0.8359375, 0.0) / (18.8515625 - 18.6875 * p), vec3(1.0 / 0.1593017578));
    vec3 nits = l * 10000.0 / 203.0;
    vec3 rgb = mat3(1.6605, -0.1246, -0.0182, -0.5876, 1.1329, -0.1006, -0.0728, -0.0083, 1.1187) * nits;
    rgb = max(rgb, 0.0);
    rgb = rgb * (1.0 + rgb / 16.0) / (1.0 + rgb);
    return pow(clamp(rgb, 0.0, 1.0), vec3(1.0 / 2.2));
}
""" + VideoFinish.GLSL + """
vec3 shown(vec2 uv) {
    vec3 c = texture2D(sVideo, uv).rgb;
    if (uHdr > 0.5) c = pqToSdr(c);
    return c;
}
void main() {
    vec3 c = shown(vUv);
    // Sharpening compares each pixel with its neighbours one source pixel away; they're only read when it's on.
    vec3 around = c;
    if (uVfSharpen > 0.0) {
        around = 0.25 * (shown(vUv + vec2(uTexel.x, 0.0)) + shown(vUv - vec2(uTexel.x, 0.0)) +
            shown(vUv + vec2(0.0, uTexel.y)) + shown(vUv - vec2(0.0, uTexel.y)));
    }
    if (uLutOn > 0.5) {
        vec3 g = lut(c);
        // The detail moves with the grade, as in the saved video, where sharpening runs after the LUT.
        around = around + (g - c);
        c = g;
    }
    gl_FragColor = vec4(videoFinish(c, around, vOut, uSeed), 1.0);
}
"""

        fun link(vs: String, fs: String): Int {
            fun compile(type: Int, src: String): Int {
                val s = GLES20.glCreateShader(type)
                GLES20.glShaderSource(s, src)
                GLES20.glCompileShader(s)
                val ok = IntArray(1)
                GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0)
                check(ok[0] != 0) { "Video preview shader: ${GLES20.glGetShaderInfoLog(s)}" }
                return s
            }
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, vs))
            GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, fs))
            GLES20.glLinkProgram(p)
            return p
        }
    }
}
