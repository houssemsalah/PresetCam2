package com.presetcam.processing

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLES30
import com.presetcam.domain.develop.CurveParts
import com.presetcam.domain.develop.DevelopAnalysis
import com.presetcam.domain.develop.DevelopSelfCheck
import com.presetcam.domain.develop.DevelopShaders
import com.presetcam.domain.develop.DevelopUniforms
import com.presetcam.domain.develop.GlUniform
import com.presetcam.domain.develop.ToneCurves
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import kotlin.math.max
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * The develop engine on the GPU: OpenGL ES 3 on a thread of its own, rendering off screen into
 * float textures and reading the result back into a bitmap, so the editor keeps drawing with
 * Compose. The shaders are [DevelopShaders]; [create] only returns an engine whose output
 * matched the Kotlin reference on the start-up check.
 *
 * The decoded image, the noise filter and the detail blurs are kept between calls and only run
 * again when the photo, its size or a detail slider changes, so a tone or colour slider costs
 * one pass.
 */
internal class DevelopGpu private constructor(
    private val dispatcher: CoroutineDispatcher,
    private val shutdown: () -> Unit,
) : Closeable {
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE

    private var noiseH = 0
    private var noiseV = 0
    private var decode = 0
    private var deblockH = 0
    private var deblockV = 0
    private var blurH = 0
    private var blurV = 0
    private var blurRgbH = 0
    private var blurRgbV = 0
    private var main = 0

    /**
     * [main] compiled without Dehaze's stage and its per-pixel reads (five texture reads and a
     * power), used whenever Dehaze is 0: at 0 that stage is skipped and its reads go unused, but the
     * full program still pays for them on every pixel. Linked on first use.
     */
    private var mainNoDehaze = 0

    /** True while [withMain] has swapped in a diagnosis variant, which must then be what draws. */
    private var variantActive = false
    private var vao = 0
    private var fbo = 0

    private var regionW = 0
    private var regionH = 0
    private var srcTex = 0
    private var yccTex = 0
    private var linTex = 0
    private var blurHTex = 0
    private var blurTex = 0
    private var hazeRgbHTex = 0
    private var hazeRgbTex = 0
    private var outTex = 0
    private var outW = 0
    private var outH = 0
    private var guideTex = 0
    private var hazeTex = 0
    private var skyTex = 0
    private var skinGuardTex = 0
    private var edgeTex = 0
    private var curveTex = 0
    private var curveKey: CurveParts? = null

    private var srcKey: Any? = null
    private var detailKey: Any? = null
    private var analysisKey: DevelopAnalysis? = null
    private var readBuffer: ByteBuffer? = null
    private var uploadBuffer: ByteBuffer? = null

    /** What the GPU reports itself as, for diagnostics. */
    var renderer: String = ""
        private set

    /**
     * Develops [region] (sRGB, opaque) and writes the [coreWidth]×[coreHeight] part at
     * ([coreLeft], [coreTop]) into [out], which must be that size and ARGB_8888. The region's
     * pixel (0, 0) is pixel ([originX], [originY]) of the whole developed image.
     */
    suspend fun develop(
        region: Bitmap,
        originX: Int,
        originY: Int,
        u: DevelopUniforms,
        analysis: DevelopAnalysis,
        coreLeft: Int,
        coreTop: Int,
        coreWidth: Int,
        coreHeight: Int,
        out: Bitmap,
    ) = withContext(dispatcher) {
        require(out.width == coreWidth && out.height == coreHeight && out.config == Bitmap.Config.ARGB_8888) { "Bad output bitmap" }
        val buffer = run(region, originX, originY, u, analysis, coreLeft, coreTop, coreWidth, coreHeight)
        out.copyPixelsFromBuffer(buffer)
    }

    /** As [develop], returning ARGB pixels (used by the start-up check). */
    private fun developPixels(region: Bitmap, u: DevelopUniforms, analysis: DevelopAnalysis): IntArray {
        val w = region.width
        val h = region.height
        val buffer = run(region, 0, 0, u, analysis, 0, 0, w, h)
        val out = IntArray(w * h)
        for (i in 0 until w * h) {
            val r = buffer.get(i * 4).toInt() and 0xFF
            val g = buffer.get(i * 4 + 1).toInt() and 0xFF
            val b = buffer.get(i * 4 + 2).toInt() and 0xFF
            out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
        }
        return out
    }

    private fun run(
        region: Bitmap,
        originX: Int,
        originY: Int,
        u: DevelopUniforms,
        analysis: DevelopAnalysis,
        coreLeft: Int,
        coreTop: Int,
        coreWidth: Int,
        coreHeight: Int,
    ): ByteBuffer {
        val w = region.width
        val h = region.height
        require(coreLeft >= 0 && coreTop >= 0 && coreLeft + coreWidth <= w && coreTop + coreHeight <= h) { "Core outside region" }
        ensureRegion(w, h)
        ensureOutput(coreWidth, coreHeight)

        val key = SourceKey(region, region.generationId, w, h)
        if (key != srcKey) {
            uploadSource(region)
            srcKey = key
            detailKey = null
        }
        // Dehaze turned on needs its base blurs too: without it in the key, moving Dehaze up from 0
        // left them as the plain pixel, so its detail and noise caps saw no detail until another
        // detail setting changed.
        val dKey = listOf(u.detailKey, u.nrOn, u.texture != 0f, u.sharpen > 0f, u.dehaze > 0f, u.deblock, if (u.deblock) originX else 0, if (u.deblock) originY else 0)
        if (dKey != detailKey) {
            detailPasses(u, w, h, originX, originY)
            detailKey = dKey
        }
        if (analysis !== analysisKey) {
            uploadAnalysis(analysis)
            analysisKey = analysis
        }

        val curves = u.curves ?: STRAIGHT_CURVES
        if (curveTex == 0 || curves != curveKey) {
            deleteTextures(curveTex)
            curveTex = texture(GLES30.GL_RGBA32F, GLES30.GL_RGBA, GLES30.GL_FLOAT, ToneCurves.SIZE, 3, floats(curves.texels()))
            curveKey = curves
            check("upload curve")
        }

        // Pass 4: the kernel.
        attach(outTex)
        GLES30.glViewport(0, 0, coreWidth, coreHeight)
        val kernel = if (u.dehaze == 0f && !variantActive) {
            if (mainNoDehaze == 0) mainNoDehaze = link(DevelopShaders.mainWithout("NO_DEHAZE"))
            mainNoDehaze
        } else {
            main
        }
        GLES30.glUseProgram(kernel)
        bind(kernel, "uLin", 0, linTex)
        bind(kernel, "uBlur", 1, blurTex)
        bind(kernel, "uGuide", 2, guideTex)
        bind(kernel, "uHaze", 3, hazeTex)
        bind(kernel, "uSky", 6, skyTex)
        bind(kernel, "uCurve", 4, curveTex)
        bind(kernel, "uEdge", 5, edgeTex)
        bind(kernel, "uHazeRgb", 7, hazeRgbTex)
        bind(kernel, "uSkinGuard", 8, skinGuardTex)
        set(kernel, DevelopShaders.mainUniforms(u, analysis, w, h, originX, originY, coreLeft, coreTop))
        draw()

        val bytes = coreWidth * coreHeight * 4
        val buffer = readBuffer?.takeIf { it.capacity() >= bytes } ?: ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also { readBuffer = it }
        buffer.clear()
        buffer.limit(bytes)
        GLES30.glPixelStorei(GLES30.GL_PACK_ALIGNMENT, 1)
        GLES30.glReadPixels(0, 0, coreWidth, coreHeight, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer)
        check("develop")
        buffer.rewind()
        return buffer
    }

    private data class SourceKey(val bitmap: Bitmap, val generation: Int, val width: Int, val height: Int) {
        override fun equals(other: Any?): Boolean =
            other is SourceKey && other.bitmap === bitmap && other.generation == generation && other.width == width && other.height == height

        override fun hashCode(): Int = System.identityHashCode(bitmap) * 31 + generation
    }

    /**
     * Pass 0 ([Deblock]): returns the texture passes 1 and 2 read, [srcTex] when there is no grid
     * to smooth. Its two textures are ones that are only written after pass 2 ([hazeRgbHTex],
     * [blurHTex]), so it needs no memory of its own.
     */
    private fun deblockPasses(u: DevelopUniforms, w: Int, h: Int, originX: Int, originY: Int): Int {
        if (!u.deblock) return srcTex
        var src = srcTex
        GLES30.glViewport(0, 0, w, h)
        val across = DevelopShaders.deblockUniforms(u, w, h, originX, originY, horizontal = true)
        if (across != null) {
            attach(hazeRgbHTex)
            GLES30.glUseProgram(deblockH)
            bind(deblockH, "uSrc", 0, src)
            set(deblockH, across)
            draw()
            src = hazeRgbHTex
        }
        val down = DevelopShaders.deblockUniforms(u, w, h, originX, originY, horizontal = false)
        if (down != null) {
            attach(blurHTex)
            GLES30.glUseProgram(deblockV)
            bind(deblockV, "uSrc", 0, src)
            set(deblockV, down)
            draw()
            src = blurHTex
        }
        check("deblock")
        return src
    }

    private fun detailPasses(u: DevelopUniforms, w: Int, h: Int, originX: Int, originY: Int) {
        val noise = DevelopShaders.noiseUniforms(u, w, h)
        val src = deblockPasses(u, w, h, originX, originY)
        if (u.nrOn) {
            attach(yccTex)
            GLES30.glViewport(0, 0, w, h)
            GLES30.glUseProgram(noiseH)
            bind(noiseH, "uSrc", 0, src)
            set(noiseH, noise)
            draw()
            attach(linTex)
            GLES30.glUseProgram(noiseV)
            bind(noiseV, "uSrc", 0, src)
            bind(noiseV, "uYcc", 1, yccTex)
            set(noiseV, noise)
            draw()
        } else {
            attach(linTex)
            GLES30.glViewport(0, 0, w, h)
            GLES30.glUseProgram(decode)
            bind(decode, "uSrc", 0, src)
            set(decode, noise)
            draw()
        }
        if (DevelopShaders.needsBlur(u)) {
            val blur = DevelopShaders.blurUniforms(u, w, h)
            attach(blurHTex)
            GLES30.glUseProgram(blurH)
            bind(blurH, "uLin", 0, linTex)
            set(blurH, blur)
            draw()
            attach(blurTex)
            GLES30.glUseProgram(blurV)
            bind(blurV, "uBlurH", 0, blurHTex)
            set(blurV, blur)
            draw()
        }
        if (u.dehaze > 0f) {
            // Passes 3c and 3d: the neighbourhood's own colour, for Dehaze's colour-noise cap.
            val blur = DevelopShaders.blurUniforms(u, w, h)
            attach(hazeRgbHTex)
            GLES30.glUseProgram(blurRgbH)
            bind(blurRgbH, "uLin", 0, linTex)
            set(blurRgbH, blur)
            draw()
            attach(hazeRgbTex)
            GLES30.glUseProgram(blurRgbV)
            bind(blurRgbV, "uHazeRgbH", 0, hazeRgbHTex)
            set(blurRgbV, blur)
            draw()
        }
        check("detail passes")
    }

    // --- GL plumbing --------------------------------------------------------------------

    private fun init() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize failed" }
        val attributes = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        check(EGL14.eglChooseConfig(display, attributes, 0, configs, 0, 1, count, 0) && count[0] > 0) { "No OpenGL ES 3 config" }
        val config = checkNotNull(configs[0])
        context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        check(context != EGL14.EGL_NO_CONTEXT) { "No OpenGL ES 3 context" }
        surface = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(surface != EGL14.EGL_NO_SURFACE) { "No pbuffer" }
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed" }

        renderer = "${GLES30.glGetString(GLES30.GL_RENDERER)} / ${GLES30.glGetString(GLES30.GL_VERSION)}"
        val extensions = GLES30.glGetString(GLES30.GL_EXTENSIONS).orEmpty()
        val glVersion = GLES30.glGetString(GLES30.GL_VERSION).orEmpty()
        val es32 = Regex("OpenGL ES (\\d+)\\.(\\d+)").find(glVersion)?.destructured?.let { (a, b) -> a.toInt() > 3 || (a.toInt() == 3 && b.toInt() >= 2) } ?: false
        check(es32 || "GL_EXT_color_buffer_half_float" in extensions || "GL_EXT_color_buffer_float" in extensions) {
            "This GPU can't render to float textures"
        }

        noiseH = link(DevelopShaders.NOISE_H)
        noiseV = link(DevelopShaders.NOISE_V_DECODE)
        decode = link(DevelopShaders.DECODE)
        deblockH = link(DevelopShaders.DEBLOCK_H)
        deblockV = link(DevelopShaders.DEBLOCK_V)
        blurH = link(DevelopShaders.BLUR_H)
        blurV = link(DevelopShaders.BLUR_V)
        blurRgbH = link(DevelopShaders.BLUR_RGB_H)
        blurRgbV = link(DevelopShaders.BLUR_RGB_V)
        main = link(DevelopShaders.MAIN)
        val ids = IntArray(1)
        GLES30.glGenVertexArrays(1, ids, 0)
        vao = ids[0]
        GLES30.glGenFramebuffers(1, ids, 0)
        fbo = ids[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glDisable(GLES30.GL_BLEND)
        GLES30.glDisable(GLES30.GL_DITHER)
        check("init")
    }

    /**
     * Textures at least [w]×[h]. They only ever grow: every read in the shaders is a texelFetch
     * clamped to uSize, the region's own size, so a larger texture reads the same. A save's tiles
     * differ in size at the photo's edges, and making all five textures again at each change cost
     * most of its tiles a fresh allocation (R-066).
     */
    private fun ensureRegion(w: Int, h: Int) {
        if (w <= regionW && h <= regionH && srcTex != 0) return
        val tw = max(w, regionW)
        val th = max(h, regionH)
        deleteTextures(srcTex, yccTex, linTex, blurHTex, blurTex, hazeRgbHTex, hazeRgbTex)
        srcTex = texture(GLES30.GL_RGBA8, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, tw, th)
        yccTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        linTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        blurHTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        blurTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        hazeRgbHTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        hazeRgbTex = texture(GLES30.GL_RGBA16F, GLES30.GL_RGBA, GLES30.GL_HALF_FLOAT, tw, th)
        regionW = tw
        regionH = th
        srcKey = null
        detailKey = null
        attach(linTex)
        val status = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER)
        check(status == GLES30.GL_FRAMEBUFFER_COMPLETE) { "Float framebuffer incomplete: 0x${Integer.toHexString(status)}" }
        check("allocate ${w}x$h")
    }

    /** The output texture, at least [w]×[h]; it grows only, as [ensureRegion]. The read-back takes the w×h corner. */
    private fun ensureOutput(w: Int, h: Int) {
        if (w <= outW && h <= outH && outTex != 0) return
        val tw = max(w, outW)
        val th = max(h, outH)
        deleteTextures(outTex)
        outTex = texture(GLES30.GL_RGBA8, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, tw, th)
        outW = tw
        outH = th
    }

    private fun uploadSource(region: Bitmap) {
        val bytes = region.width * region.height * 4
        val buffer = uploadBuffer?.takeIf { it.capacity() >= bytes } ?: ByteBuffer.allocateDirect(bytes).order(ByteOrder.nativeOrder()).also { uploadBuffer = it }
        buffer.clear()
        val source = if (region.config == Bitmap.Config.ARGB_8888) region else region.copy(Bitmap.Config.ARGB_8888, false)
        source.copyPixelsToBuffer(buffer)
        buffer.rewind()
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, srcTex)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexSubImage2D(GLES30.GL_TEXTURE_2D, 0, 0, 0, region.width, region.height, GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, buffer)
        if (source !== region) source.recycle()
        check("upload source")
    }

    private fun uploadAnalysis(a: DevelopAnalysis) {
        deleteTextures(guideTex, hazeTex, edgeTex, skyTex, skinGuardTex)
        val guide = DevelopShaders.guideTexels(a)
        guideTex = texture(GLES30.GL_RGBA32F, GLES30.GL_RGBA, GLES30.GL_FLOAT, a.toneA.width, a.toneA.height, floats(guide))
        hazeTex = texture(GLES30.GL_RGBA32F, GLES30.GL_RGBA, GLES30.GL_FLOAT, a.haze.width, a.haze.height, floats(DevelopShaders.hazeTexels(a)))
        skyTex = texture(GLES30.GL_RG32F, GLES30.GL_RG, GLES30.GL_FLOAT, a.haze.width, a.haze.height, floats(DevelopShaders.skyTexels(a)))
        edgeTex = texture(GLES30.GL_R32F, GLES30.GL_RED, GLES30.GL_FLOAT, a.clarityEdge.width, a.clarityEdge.height, floats(a.clarityEdge.values))
        // Dehaze's skin mask; a 1x1 zero without one (the kernel is told by uSkinGuardOn).
        val guard = a.skinGuard
        skinGuardTex = if (guard != null) {
            texture(GLES30.GL_R32F, GLES30.GL_RED, GLES30.GL_FLOAT, guard.width, guard.height, floats(guard.values))
        } else {
            texture(GLES30.GL_R32F, GLES30.GL_RED, GLES30.GL_FLOAT, 1, 1, floats(floatArrayOf(0f)))
        }
        check("upload analysis")
    }

    private fun floats(values: FloatArray): ByteBuffer =
        ByteBuffer.allocateDirect(values.size * 4).order(ByteOrder.nativeOrder()).also { it.asFloatBuffer().put(values) }

    private fun texture(internal: Int, format: Int, type: Int, w: Int, h: Int, data: ByteBuffer? = null): Int {
        val ids = IntArray(1)
        GLES30.glGenTextures(1, ids, 0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, ids[0])
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, internal, w, h, 0, format, type, data)
        check("texture ${w}x$h")
        return ids[0]
    }

    private fun deleteTextures(vararg ids: Int) {
        val live = ids.filter { it != 0 }.toIntArray()
        if (live.isNotEmpty()) GLES30.glDeleteTextures(live.size, live, 0)
    }

    private fun attach(texture: Int) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0, GLES30.GL_TEXTURE_2D, texture, 0)
    }

    private fun bind(program: Int, name: String, unit: Int, texture: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, texture)
        val loc = GLES30.glGetUniformLocation(program, name)
        if (loc >= 0) GLES30.glUniform1i(loc, unit)
    }

    /** GL errors raised while setting uniforms ("name 0x502"), kept for the start-up check's report. */
    private val uniformErrors = LinkedHashSet<String>()

    private fun set(program: Int, uniforms: List<GlUniform>) {
        while (GLES30.glGetError() != GLES30.GL_NO_ERROR) Unit
        for (u in uniforms) {
            val loc = GLES30.glGetUniformLocation(program, u.name)
            if (loc < 0) continue
            when (u.kind) {
                GlUniform.Kind.FLOAT -> GLES30.glUniform1f(loc, u.floats[0])
                GlUniform.Kind.VEC2 -> GLES30.glUniform2f(loc, u.floats[0], u.floats[1])
                GlUniform.Kind.VEC3 -> GLES30.glUniform3f(loc, u.floats[0], u.floats[1], u.floats[2])
                GlUniform.Kind.FLOAT_ARRAY -> GLES30.glUniform1fv(loc, u.floats.size, u.floats, 0)
                GlUniform.Kind.INT -> GLES30.glUniform1i(loc, u.ints[0])
                GlUniform.Kind.IVEC2 -> GLES30.glUniform2i(loc, u.ints[0], u.ints[1])
            }
            // A type that does not match the shader's declaration leaves the uniform unset (0).
            val err = GLES30.glGetError()
            if (err != GLES30.GL_NO_ERROR && uniformErrors.size < 20) uniformErrors += "${u.name} 0x${Integer.toHexString(err)}"
        }
    }

    private fun draw() {
        GLES30.glBindVertexArray(vao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3)
        GLES30.glBindVertexArray(0)
    }

    /**
     * Reads every kernel uniform back from the GL after [run] set it (the program is still in use) and
     * lists those that do not hold what was set: a driver or translator that maps uniform names to the
     * wrong places would make one setting land in another. Samplers are checked against their units.
     */
    private fun uniformReadback(uniforms: List<GlUniform>): String {
        val wrong = ArrayList<String>()
        val samplers = listOf("uLin" to 0, "uBlur" to 1, "uGuide" to 2, "uHaze" to 3, "uCurve" to 4, "uEdge" to 5, "uSky" to 6, "uHazeRgb" to 7, "uSkinGuard" to 8)
        val f = FloatArray(16)
        val i = IntArray(16)
        for ((name, unit) in samplers) {
            val loc = GLES30.glGetUniformLocation(main, name)
            if (loc < 0) continue
            GLES30.glGetUniformiv(main, loc, i, 0)
            if (i[0] != unit) wrong += "$name=${i[0]} (set $unit)"
        }
        for (u in uniforms) {
            val loc = GLES30.glGetUniformLocation(main, u.name)
            if (loc < 0) continue
            when (u.kind) {
                GlUniform.Kind.INT, GlUniform.Kind.IVEC2 -> {
                    GLES30.glGetUniformiv(main, loc, i, 0)
                    val n = if (u.kind == GlUniform.Kind.INT) 1 else 2
                    if ((0 until n).any { i[it] != u.ints[it] }) wrong += "${u.name}=${i.take(n)} (set ${u.ints.toList()})"
                }
                GlUniform.Kind.FLOAT_ARRAY -> {
                    for (k in u.floats.indices) {
                        val lk = GLES30.glGetUniformLocation(main, "${u.name}[$k]")
                        if (lk < 0) continue
                        GLES30.glGetUniformfv(main, lk, f, 0)
                        if (kotlin.math.abs(f[0] - u.floats[k]) > 1e-4f) wrong += "${u.name}[$k]=${f[0]} (set ${u.floats[k]})"
                    }
                }
                else -> {
                    GLES30.glGetUniformfv(main, loc, f, 0)
                    if (u.floats.indices.any { kotlin.math.abs(f[it] - u.floats[it]) > 1e-4f * maxOf(1f, kotlin.math.abs(u.floats[it])) }) {
                        wrong += "${u.name}=${f.take(u.floats.size)} (set ${u.floats.toList()})"
                    }
                }
            }
        }
        val active = IntArray(1).also { GLES30.glGetProgramiv(main, GLES30.GL_ACTIVE_UNIFORMS, it, 0) }[0]
        return "$active active uniforms; " + (if (wrong.isEmpty()) "all read back as set" else "read back wrong: " + wrong.take(12).joinToString())
    }

    /** Runs [block] with the kernel program built from [fragment] instead of the real one (start-up diagnosis only). */
    private fun <T> withMain(fragment: String, block: () -> T): T {
        val real = main
        val variant = link(fragment)
        main = variant
        variantActive = true
        return try {
            block()
        } finally {
            main = real
            variantActive = false
            GLES30.glDeleteProgram(variant)
        }
    }

    private fun link(fragment: String): Int {
        val vs = compile(GLES30.GL_VERTEX_SHADER, DevelopShaders.VERTEX)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, fragment)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetProgramInfoLog(program)
            GLES30.glDeleteProgram(program)
            error("Develop shader link failed: $log")
        }
        return program
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(shader)
            GLES30.glDeleteShader(shader)
            error("Develop shader compile failed: $log")
        }
        return shader
    }

    private fun check(op: String) {
        val code = GLES30.glGetError()
        check(code == GLES20.GL_NO_ERROR) { "$op: GL error 0x${Integer.toHexString(code)}" }
    }

    private fun releaseGl() {
        if (display == EGL14.EGL_NO_DISPLAY) return
        runCatching {
            deleteTextures(srcTex, yccTex, linTex, blurHTex, blurTex, hazeRgbHTex, hazeRgbTex, outTex, guideTex, hazeTex, edgeTex, skyTex, skinGuardTex, curveTex)
            listOf(noiseH, noiseV, decode, deblockH, deblockV, blurH, blurV, blurRgbH, blurRgbV, main, mainNoDehaze).filter { it != 0 }.forEach { GLES30.glDeleteProgram(it) }
            mainNoDehaze = 0
            if (fbo != 0) GLES30.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
            if (vao != 0) GLES30.glDeleteVertexArrays(1, intArrayOf(vao), 0)
        }
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (surface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, surface)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
        display = EGL14.EGL_NO_DISPLAY
    }

    /** Frees the region textures (they are rebuilt on the next call), keeping the shaders. */
    suspend fun trim() = withContext(dispatcher) {
        deleteTextures(srcTex, yccTex, linTex, blurHTex, blurTex, hazeRgbHTex, hazeRgbTex, outTex)
        srcTex = 0
        yccTex = 0
        linTex = 0
        blurHTex = 0
        blurTex = 0
        hazeRgbHTex = 0
        hazeRgbTex = 0
        outTex = 0
        regionW = 0
        regionH = 0
        outW = 0
        outH = 0
        srcKey = null
        detailKey = null
        readBuffer = null
        uploadBuffer = null
    }

    override fun close() {
        // Releases GL on its own thread, then that thread ends.
        shutdown()
    }

    /** What the start-up check found. */
    sealed interface Setup {
        class Ready(val gpu: DevelopGpu, val renderer: String, val check: DevelopSelfCheck.Result) : Setup
        class Failed(val reason: String) : Setup
    }

    companion object {
        /** Bound when no curve is on, so the shader always has a table. */
        private val STRAIGHT_CURVES = CurveParts(null, null, null)
        private const val EGL_OPENGL_ES3_BIT = 0x40

        /** Starts the GPU engine and checks it against the Kotlin reference. */
        /**
         * Where a failed start-up check comes from, in words for the report: the shader built without
         * one stage at a time at default settings (a stage whose absence makes the GPU match is code
         * its compiler gets wrong), each slider alone, GL errors while setting uniforms, and the
         * kernel uniforms at defaults. Runs on the GL thread, before the test image is released.
         */
        private fun diagnose(gpu: DevelopGpu, bitmap: Bitmap, analysis: DevelopAnalysis): String {
            val defaults = com.presetcam.domain.develop.DevelopSettings()
            val atDefaults = DevelopUniforms(defaults, DevelopSelfCheck.frame)
            val variants = runCatching {
                val reference = DevelopSelfCheck.reference(analysis, defaults)
                val cases = DevelopShaders.STAGE_SWITCHES.map { it to DevelopShaders.mainWithout(it) } +
                    listOf(
                        "ALL_STAGES_OUT" to DevelopShaders.mainWithout(*DevelopShaders.STAGE_SWITCHES.toTypedArray()),
                        "PASS_THROUGH" to DevelopShaders.PASS_THROUGH,
                    ) +
                    // With every new stage out, also one older section, then all of them.
                    DevelopShaders.BASE_SWITCHES.map { b -> "ALL+$b" to DevelopShaders.mainWithout(*(DevelopShaders.STAGE_SWITCHES + b).toTypedArray()) } +
                    listOf("EVERYTHING_OUT" to DevelopShaders.mainWithout(*(DevelopShaders.STAGE_SWITCHES + DevelopShaders.BASE_SWITCHES).toTypedArray()))
                cases.joinToString(" ") { (name, source) ->
                    val r = gpu.withMain(source) {
                        DevelopSelfCheck.compare(reference, gpu.developPixels(bitmap, atDefaults, analysis))
                    }
                    "$name:" + (if (r.passed) "MATCHES" else "%.0f%%".format(r.farShare * 100))
                }
            }.getOrElse { "failed: ${it.message}" }
            // The analysis values as the GPU reads them, against the CPU's.
            val probes = runCatching {
                listOf("tone slope/offset, clarity slope", "clarity offset, haze, clarity edge").mapIndexed { kind, name ->
                    val expected = DevelopShaders.probeExpected(
                        kind, analysis, DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT,
                        DevelopSelfCheck.frame.scale, DevelopSelfCheck.frame.photoWidth, DevelopSelfCheck.frame.photoHeight,
                    )
                    val got = gpu.withMain(DevelopShaders.probe(kind)) { gpu.developPixels(bitmap, atDefaults, analysis) }
                    val r = DevelopSelfCheck.compare(expected, got)
                    val at = intArrayOf(0, DevelopSelfCheck.WIDTH * DevelopSelfCheck.HEIGHT / 2 + DevelopSelfCheck.WIDTH / 2, expected.size - 1)
                    "$name: " + (if (r.passed) "match" else "%.0f%% off, worst %d".format(r.farShare * 100, r.worst)) +
                        " (cpu/gpu " + at.joinToString(" ") { "%06x/%06x".format(expected[it] and 0xFFFFFF, got[it] and 0xFFFFFF) } + ")"
                }.joinToString("; ")
            }.getOrElse { "probe failed: ${it.message}" }
            // Inside the kernel with Highlights alone: the tone base, the highlight position and the stops.
            val tone = runCatching {
                val s = com.presetcam.domain.develop.DevelopSettings().with(com.presetcam.domain.develop.DevelopParam.HIGHLIGHTS, -55f)
                val hu = DevelopUniforms(s, DevelopSelfCheck.frame)
                val expected = DevelopShaders.toneDebugExpected(hu, analysis, DevelopSelfCheck.pixels(), DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT)
                val got = gpu.withMain(DevelopShaders.mainWithout("DEBUG_TONE")) { gpu.developPixels(bitmap, hu, analysis) }
                val r = DevelopSelfCheck.compare(expected, got)
                val n = expected.size
                val at = intArrayOf(0, n / 4 + DevelopSelfCheck.WIDTH / 4, n / 2 + DevelopSelfCheck.WIDTH / 2, 3 * n / 4, n - 1)
                (if (r.passed) "match" else "%.0f%% off, worst %d".format(r.farShare * 100, r.worst)) +
                    " (cpu/gpu base,p,stops " + at.joinToString(" ") { "%06x/%06x".format(expected[it] and 0xFFFFFF, got[it] and 0xFFFFFF) } + ")"
            }.getOrElse { "tone probe failed: ${it.message}" }
            val culprits = runCatching {
                DevelopSelfCheck.culprits(analysis) { s -> gpu.developPixels(bitmap, DevelopUniforms(s, DevelopSelfCheck.frame), analysis) }
            }.getOrElse { listOf("per-slider check failed: ${it.message}") }
            val readback = runCatching {
                gpu.developPixels(bitmap, atDefaults, analysis)
                gpu.uniformReadback(DevelopShaders.mainUniforms(atDefaults, analysis, DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT, 0, 0, 0, 0))
            }.getOrElse { "read-back failed: ${it.message}" }
            val uniforms = DevelopShaders.mainUniforms(atDefaults, analysis, DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT, 0, 0, 0, 0)
                .filter { it.kind != GlUniform.Kind.FLOAT_ARRAY }
                .joinToString(" ") { v -> v.name + "=" + (if (v.floats.isNotEmpty()) v.floats.joinToString(",") { "%.4g".format(it) } else v.ints.joinToString(",")) }
            return "highlights inside: $tone; analysis read: $probes; uniforms: $readback; shader without one stage, at defaults: $variants; " +
                (if (culprits.isEmpty()) "only with sliders combined: " + runCatching {
                    DevelopSelfCheck.combinations(analysis) { s -> gpu.developPixels(bitmap, DevelopUniforms(s, DevelopSelfCheck.frame), analysis) }
                }.getOrElse { "combination check failed: ${it.message}" } else culprits.joinToString("; ")) +
                (if (gpu.uniformErrors.isEmpty()) "; no uniform errors" else "; uniform errors: ${gpu.uniformErrors.joinToString()}") +
                "; kernel uniforms at defaults: $uniforms"
        }

        /** The JPEG block smoothing case ([DevelopSelfCheck.deblockFrame]): null when the GPU matches. */
        private fun deblockFailure(gpu: DevelopGpu): String? {
            val pixels = DevelopSelfCheck.deblockPixels()
            val bitmap = Bitmap.createBitmap(pixels, DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT, Bitmap.Config.ARGB_8888)
            return try {
                val analysis = DevelopSelfCheck.deblockAnalysis()
                val u = DevelopUniforms(DevelopSelfCheck.deblockSettings, DevelopSelfCheck.deblockFrame)
                val r = DevelopSelfCheck.compare(DevelopSelfCheck.deblockReference(analysis), gpu.developPixels(bitmap, u, analysis))
                if (r.passed) null else "deblock ${"%.2f".format(r.farShare * 100)}% off, worst ${r.worst}"
            } finally {
                bitmap.recycle()
            }
        }

        suspend fun create(): Setup {
            val executor = Executors.newSingleThreadExecutor { r -> Thread(r, "develop-gpu") }
            val dispatcher = executor.asCoroutineDispatcher()
            lateinit var gpu: DevelopGpu
            gpu = DevelopGpu(dispatcher) {
                executor.execute { gpu.releaseGl() }
                executor.shutdown()
            }
            return try {
                withContext(dispatcher) {
                    gpu.init()
                    val pixels = DevelopSelfCheck.pixels()
                    val bitmap = Bitmap.createBitmap(pixels, DevelopSelfCheck.WIDTH, DevelopSelfCheck.HEIGHT, Bitmap.Config.ARGB_8888)
                    val analysis = DevelopSelfCheck.analysis()
                    val u = DevelopUniforms(DevelopSelfCheck.settings, DevelopSelfCheck.frame)
                    val result = DevelopSelfCheck.compare(DevelopSelfCheck.reference(analysis), gpu.developPixels(bitmap, u, analysis))
                    // The stages the main case leaves alone (grading, black and white) get their own cases (R-036).
                    val extraFailure = if (!result.passed) null else DevelopSelfCheck.extraCases.firstNotNullOfOrNull { (name, settings) ->
                        val r = DevelopSelfCheck.compare(
                            DevelopSelfCheck.reference(analysis, settings),
                            gpu.developPixels(bitmap, DevelopUniforms(settings, DevelopSelfCheck.frame), analysis),
                        )
                        if (r.passed) null else "$name ${"%.2f".format(r.farShare * 100)}% off, worst ${r.worst}"
                    } ?: if (!result.passed) null else deblockFailure(gpu)
                    // On a mismatch, find where it comes from while the GL context and the test image still
                    // exist: each slider alone, and the shader built without one stage at a time.
                    val diagnosis = when {
                        !result.passed -> diagnose(gpu, bitmap, analysis)
                        extraFailure != null -> "case $extraFailure"
                        else -> null
                    }
                    bitmap.recycle()
                    gpu.trim()
                    if (diagnosis == null) {
                        Setup.Ready(gpu, gpu.renderer, result)
                    } else {
                        gpu.close()
                        Setup.Failed("GPU result differs from the reference (${"%.2f".format(result.farShare * 100)}% off, worst ${result.worst}) on ${gpu.renderer}; differs in: $diagnosis")
                    }
                }
            } catch (e: Throwable) {
                runCatching { gpu.close() }
                if (e is kotlinx.coroutines.CancellationException) throw e
                Setup.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }
}
