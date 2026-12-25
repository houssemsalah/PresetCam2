package com.presetcam.processing

import android.content.Context
import android.opengl.GLES20
import androidx.media3.common.VideoFrameProcessingException
import androidx.media3.common.util.GlProgram
import androidx.media3.common.util.GlUtil
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BaseGlShaderProgram
import androidx.media3.effect.GlEffect
import androidx.media3.effect.GlShaderProgram
import com.presetcam.domain.videoedit.VideoFinish

/**
 * The video editor's Detail tools (sharpen, vignette, grain) for the saved video (R 1.23.17), as a
 * Media3 effect after the colour LUT. It runs [VideoFinish.GLSL], the same shader code the editor's
 * preview draws with, so the saved video matches what was shown.
 */
@UnstableApi
class VideoFinishEffect(private val values: VideoFinish.Uniforms) : GlEffect {

    override fun toGlShaderProgram(context: Context, useHdr: Boolean): GlShaderProgram = Program(useHdr, values)

    private class Program(useHdr: Boolean, private val values: VideoFinish.Uniforms) :
        BaseGlShaderProgram(useHdr, 1) {

        private val glProgram: GlProgram = try {
            GlProgram(VERTEX, FRAGMENT)
        } catch (e: GlUtil.GlException) {
            throw VideoFrameProcessingException(e)
        }
        private var width = 1
        private var height = 1

        init {
            glProgram.setBufferAttribute(
                "aFramePosition",
                GlUtil.getNormalizedCoordinateBounds(),
                GlUtil.HOMOGENEOUS_COORDINATE_VECTOR_SIZE,
            )
        }

        override fun configure(inputWidth: Int, inputHeight: Int): Size {
            width = inputWidth.coerceAtLeast(1)
            height = inputHeight.coerceAtLeast(1)
            return Size(inputWidth, inputHeight)
        }

        override fun drawFrame(inputTexId: Int, presentationTimeUs: Long) {
            try {
                val (cx, cy) = VideoFinish.grainCells(width, height)
                glProgram.use()
                glProgram.setSamplerTexIdUniform("uTex", inputTexId, 0)
                glProgram.setFloatsUniform("uTexel", floatArrayOf(1f / width, 1f / height))
                glProgram.setFloatUniform("uSeed", VideoFinish.seed(presentationTimeUs))
                glProgram.setFloatUniform("uVfSharpen", values.sharpen)
                glProgram.setFloatUniform("uVfVignette", values.vignetteStops)
                glProgram.setFloatUniform("uVfGrain", values.grain)
                glProgram.setFloatsUniform("uVfCells", floatArrayOf(cx, cy))
                glProgram.bindAttributesAndUniforms()
                GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
                GlUtil.checkGlError()
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e, presentationTimeUs)
            }
        }

        override fun release() {
            super.release()
            try {
                glProgram.delete()
            } catch (e: GlUtil.GlException) {
                throw VideoFrameProcessingException(e)
            }
        }
    }

    private companion object {
        const val VERTEX = """
attribute vec4 aFramePosition;
varying vec2 vUv;
void main() {
    gl_Position = aFramePosition;
    vUv = aFramePosition.xy * 0.5 + 0.5;
}
"""

        val FRAGMENT = """
precision highp float;
uniform sampler2D uTex;
uniform vec2 uTexel;
uniform float uSeed;
varying vec2 vUv;
""" + VideoFinish.GLSL + """
void main() {
    vec4 src = texture2D(uTex, vUv);
    vec3 around = 0.25 * (texture2D(uTex, vUv + vec2(uTexel.x, 0.0)).rgb + texture2D(uTex, vUv - vec2(uTexel.x, 0.0)).rgb +
        texture2D(uTex, vUv + vec2(0.0, uTexel.y)).rgb + texture2D(uTex, vUv - vec2(0.0, uTexel.y)).rgb);
    gl_FragColor = vec4(videoFinish(src.rgb, around, vUv, uSeed), src.a);
}
"""
    }
}
