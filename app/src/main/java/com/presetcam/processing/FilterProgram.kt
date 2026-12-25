package com.presetcam.processing

import android.opengl.GLES11Ext
import android.opengl.GLES20
import com.presetcam.domain.FaceTools
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.look.LookLuts
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** The compiled filter shader plus a full-screen quad. Needs a current GL context. */
internal class FilterProgram(external: Boolean) {
    private val textureTarget: Int = if (external) GLES11Ext.GL_TEXTURE_EXTERNAL_OES else GLES20.GL_TEXTURE_2D
    private val program: Int = link(FilterShaders.VERTEX, if (external) FilterShaders.FRAGMENT_EXTERNAL else FilterShaders.FRAGMENT_2D)
    private val aPosition: Int = GLES20.glGetAttribLocation(program, "aPosition")
    private val aTexCoord: Int = GLES20.glGetAttribLocation(program, "aTexCoord")
    private val uTexMatrix: Int = GLES20.glGetUniformLocation(program, "uTexMatrix")
    private val uGains: Int = GLES20.glGetUniformLocation(program, "uGains")
    private val uSaturation: Int = GLES20.glGetUniformLocation(program, "uSaturation")
    private val uVibrance: Int = GLES20.glGetUniformLocation(program, "uVibrance")
    private val uShadowTint: Int = GLES20.glGetUniformLocation(program, "uShadowTint")
    private val uHighlightTint: Int = GLES20.glGetUniformLocation(program, "uHighlightTint")
    private val uSplit: Int = GLES20.glGetUniformLocation(program, "uSplit")
    private val uSkinProtect: Int = GLES20.glGetUniformLocation(program, "uSkinProtect")
    private val uMono: Int = GLES20.glGetUniformLocation(program, "uMono")
    private val uGrain: Int = GLES20.glGetUniformLocation(program, "uGrain")
    private val uSeed: Int = GLES20.glGetUniformLocation(program, "uSeed")
    private val uGrainCells: Int = GLES20.glGetUniformLocation(program, "uGrainCells")
    private val uMonoWeights: Int = GLES20.glGetUniformLocation(program, "uMonoWeights")
    private val uPeaking: Int = GLES20.glGetUniformLocation(program, "uPeaking")
    private val uTexel: Int = GLES20.glGetUniformLocation(program, "uTexel")
    private val uSmooth: Int = GLES20.glGetUniformLocation(program, "uSmooth")
    private val uSmoothTexel: Int = GLES20.glGetUniformLocation(program, "uSmoothTexel")
    private val uToneOn: Int = GLES20.glGetUniformLocation(program, "uToneOn")
    private val uTone: Int = GLES20.glGetUniformLocation(program, "uTone")
    private val toneValues: FloatArray = FloatArray(com.presetcam.domain.LookCurves.TONE_POINTS)
    private val uFaceOn: Int = GLES20.glGetUniformLocation(program, "uFaceOn")
    private val uAspect: Int = GLES20.glGetUniformLocation(program, "uAspect")
    private val uEyeL: Int = GLES20.glGetUniformLocation(program, "uEyeL")
    private val uEyeR: Int = GLES20.glGetUniformLocation(program, "uEyeR")
    private val uMouth: Int = GLES20.glGetUniformLocation(program, "uMouth")
    private val uUnderEye: Int = GLES20.glGetUniformLocation(program, "uUnderEye")
    private val uEyeClarity: Int = GLES20.glGetUniformLocation(program, "uEyeClarity")
    private val uTeeth: Int = GLES20.glGetUniformLocation(program, "uTeeth")
    private val uSpots: Int = GLES20.glGetUniformLocation(program, "uSpots")
    private val uEvenTone: Int = GLES20.glGetUniformLocation(program, "uEvenTone")
    private val uKeepTexture: Int = GLES20.glGetUniformLocation(program, "uKeepTexture")
    private val uSlim: Int = GLES20.glGetUniformLocation(program, "uSlim")
    private val uBigEyes: Int = GLES20.glGetUniformLocation(program, "uBigEyes")
    private val uTexture: Int = GLES20.glGetUniformLocation(program, "sTexture")
    private val uLut: Int = GLES20.glGetUniformLocation(program, "sLut")
    private val uLutStrength: Int = GLES20.glGetUniformLocation(program, "uLutStrength")
    private val uLutSize: Int = GLES20.glGetUniformLocation(program, "uLutSize")

    /** One GPU texture per look LUT used in this context, uploaded on first use. */
    private val lutTextures: MutableMap<Look, Int> = mutableMapOf()

    /**
     * The LUT texture for [look], uploaded on first use. The upload binds on [LUT_UNIT] and then
     * restores that unit's previous binding and the active unit, so it can never replace the input
     * bound on unit 0. On the photo path the input is also a GL_TEXTURE_2D; binding a new LUT on
     * unit 0 made the first photo of every look sample the LUT atlas instead of the picture (R23).
     */
    private fun lutTexture(look: Look): Int? {
        lutTextures[look]?.let { return it }
        val atlas = LookLuts.atlas(look) ?: return null
        val n = LookLuts.SIZE
        val saved = IntArray(2)
        GLES20.glGetIntegerv(GLES20.GL_ACTIVE_TEXTURE, saved, 0)
        GLES20.glActiveTexture(LUT_UNIT)
        GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, saved, 1)
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
        val buffer = ByteBuffer.allocateDirect(atlas.size).order(ByteOrder.nativeOrder()).put(atlas).apply { position(0) }
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, n * n, n, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, saved[1])
        GLES20.glActiveTexture(saved[0])
        checkGl("lutTexture")
        lutTextures[look] = ids[0]
        return ids[0]
    }

    fun createTexture(): Int {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        GLES20.glBindTexture(textureTarget, ids[0])
        GLES20.glTexParameteri(textureTarget, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(textureTarget, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(textureTarget, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(textureTarget, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        checkGl("createTexture")
        return ids[0]
    }

    fun deleteTexture(id: Int) {
        GLES20.glDeleteTextures(1, intArrayOf(id), 0)
    }

    /**
     * Draws [texture] into the current surface/framebuffer of [width] x [height]. [peaking]
     * overlays focus peaking; only ever true for a viewfinder-only output.
     */
    fun draw(
        texture: Int,
        texMatrix: FloatArray,
        grade: GradeParams,
        seed: Float,
        width: Int,
        height: Int,
        peaking: Boolean = false,
        face: LiveFace? = null,
    ) {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glUseProgram(program)
        // Resolve (and on first use upload) the LUT before anything is bound for this draw.
        val lutTex = grade.lut?.takeIf { grade.lutOn }?.let { lutTexture(it) }
        GLES20.glUniform1i(uTexture, 0)
        GLES20.glUniformMatrix4fv(uTexMatrix, 1, false, texMatrix, 0)
        GLES20.glUniform3f(uGains, grade.gains.r, grade.gains.g, grade.gains.b)
        GLES20.glUniform1f(uSaturation, grade.saturation)
        GLES20.glUniform1f(uVibrance, grade.vibrance)
        GLES20.glUniform3f(uShadowTint, grade.shadowTint.r, grade.shadowTint.g, grade.shadowTint.b)
        GLES20.glUniform3f(uHighlightTint, grade.highlightTint.r, grade.highlightTint.g, grade.highlightTint.b)
        GLES20.glUniform1f(uSplit, grade.split)
        GLES20.glUniform1f(uSkinProtect, grade.skinProtect)
        GLES20.glUniform1f(uMono, grade.monoAmount)
        GLES20.glUniform1f(uGrain, grade.grain)
        GLES20.glUniform1f(uSeed, seed)
        val (cellsX, cellsY) = FilterShaders.grainCells(width, height)
        GLES20.glUniform2f(uGrainCells, cellsX, cellsY)
        GLES20.glUniform3f(uMonoWeights, grade.monoWeights.r, grade.monoWeights.g, grade.monoWeights.b)
        GLES20.glUniform1f(uPeaking, if (peaking) 1f else 0f)
        GLES20.glUniform2f(uTexel, PEAKING_RADIUS / width.coerceAtLeast(1), PEAKING_RADIUS / height.coerceAtLeast(1))

        val toneOn = !grade.toneIsIdentity
        GLES20.glUniform1f(uToneOn, if (toneOn) 1f else 0f)
        if (toneOn) {
            grade.tone.forEachIndexed { i, v -> toneValues[i] = v }
            GLES20.glUniform1fv(uTone, toneValues.size, toneValues, 0)
        }

        // sLut always reads unit 1, so it never shares unit 0 with the input sampler.
        GLES20.glUniform1i(uLut, 1)
        if (lutTex != null) {
            GLES20.glActiveTexture(LUT_UNIT)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, lutTex)
            GLES20.glUniform1f(uLutSize, LookLuts.SIZE.toFloat())
            GLES20.glUniform1f(uLutStrength, grade.lutStrength)
        } else {
            GLES20.glUniform1f(uLutStrength, 0f)
        }
        // The input is bound last, on unit 0, right before the draw; nothing below may rebind unit 0.
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(textureTarget, texture)

        GLES20.glUniform1f(uSmooth, grade.skinSmooth)
        val smoothStep = FilterShaders.SMOOTH_STEP_SHORT_SIDE * minOf(width, height)
        GLES20.glUniform2f(uSmoothTexel, smoothStep / width.coerceAtLeast(1), smoothStep / height.coerceAtLeast(1))

        // Skin tools that need no face, only skin: spots, tone and how much texture is kept.
        val tools = grade.face
        GLES20.glUniform1f(uSpots, tools.spots)
        GLES20.glUniform1f(uEvenTone, tools.tone)
        GLES20.glUniform1f(uKeepTexture, FaceTools.keepTexture(tools.texture))
        // Face tools need a face: without one (or on photos) they are simply off.
        val shownFace = face?.takeIf { !tools.isOff && it.on > 0f }
        GLES20.glUniform1f(uFaceOn, shownFace?.on ?: 0f)
        if (shownFace != null) {
            GLES20.glUniform1f(uAspect, shownFace.aspect)
            GLES20.glUniform2f(uEyeL, shownFace.eyeL.x, shownFace.eyeL.y)
            GLES20.glUniform2f(uEyeR, shownFace.eyeR.x, shownFace.eyeR.y)
            GLES20.glUniform2f(uMouth, shownFace.mouth.x, shownFace.mouth.y)
            GLES20.glUniform1f(uUnderEye, tools.underEye)
            GLES20.glUniform1f(uEyeClarity, tools.eyes)
            GLES20.glUniform1f(uTeeth, tools.teeth)
            GLES20.glUniform1f(uSlim, tools.slim)
            GLES20.glUniform1f(uBigEyes, tools.bigEyes)
        } else {
            GLES20.glUniform1f(uAspect, 1f)
        }

        GLES20.glEnableVertexAttribArray(aPosition)
        GLES20.glVertexAttribPointer(aPosition, 2, GLES20.GL_FLOAT, false, 0, positions)
        GLES20.glEnableVertexAttribArray(aTexCoord)
        GLES20.glVertexAttribPointer(aTexCoord, 2, GLES20.GL_FLOAT, false, 0, texCoords)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, VERTEX_COUNT)
        GLES20.glDisableVertexAttribArray(aPosition)
        GLES20.glDisableVertexAttribArray(aTexCoord)
        checkGl("draw")
    }

    fun release() {
        if (lutTextures.isNotEmpty()) {
            GLES20.glDeleteTextures(lutTextures.size, lutTextures.values.toIntArray(), 0)
            lutTextures.clear()
        }
        GLES20.glDeleteProgram(program)
    }

    private companion object {
        const val VERTEX_COUNT = 4
        const val LUT_UNIT = GLES20.GL_TEXTURE1
        const val PEAKING_RADIUS = 1.5f
        val positions: FloatBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        val texCoords: FloatBuffer = floatBuffer(floatArrayOf(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f))

        fun floatBuffer(values: FloatArray): FloatBuffer =
            ByteBuffer.allocateDirect(values.size * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                put(values)
                position(0)
            }

        fun compile(type: Int, source: String): Int {
            val shader = GLES20.glCreateShader(type)
            GLES20.glShaderSource(shader, source)
            GLES20.glCompileShader(shader)
            val status = IntArray(1)
            GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetShaderInfoLog(shader)
                GLES20.glDeleteShader(shader)
                error("Shader compile failed: $log")
            }
            return shader
        }

        fun link(vertex: String, fragment: String): Int {
            val vs = compile(GLES20.GL_VERTEX_SHADER, vertex)
            val fs = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
            val program = GLES20.glCreateProgram()
            GLES20.glAttachShader(program, vs)
            GLES20.glAttachShader(program, fs)
            GLES20.glLinkProgram(program)
            GLES20.glDeleteShader(vs)
            GLES20.glDeleteShader(fs)
            val status = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, status, 0)
            if (status[0] == 0) {
                val log = GLES20.glGetProgramInfoLog(program)
                GLES20.glDeleteProgram(program)
                error("Program link failed: $log")
            }
            return program
        }

        fun checkGl(op: String) {
            val code = GLES20.glGetError()
            check(code == GLES20.GL_NO_ERROR) { "$op: GL error 0x${Integer.toHexString(code)}" }
        }
    }
}
