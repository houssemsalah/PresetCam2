package com.presetcam.processing

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.view.Surface

/**
 * Minimal EGL 1.4 environment. Not thread-safe: use it from one thread.
 *
 * With [preferEs3] it asks for an OpenGL ES 3 context (ES 2 shaders still run on it) and falls
 * back to ES 2 where the driver has none; [glesVersion] says which it got.
 */
internal class EglCore(recordable: Boolean, preferEs3: Boolean = false) {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private val config: EGLConfig
    private val context: EGLContext

    /** 3 when the context is OpenGL ES 3 (pixel-pack buffers work), otherwise 2. */
    val glesVersion: Int

    init {
        check(display != EGL14.EGL_NO_DISPLAY) { "No EGL display" }
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize failed: ${error()}" }
        val es3 = if (preferEs3) create(recordable, ES3_RENDERABLE, ES3) else null
        val (chosen, made) = es3 ?: checkNotNull(create(recordable, EGL14.EGL_OPENGL_ES2_BIT, ES2)) { "eglCreateContext failed: ${error()}" }
        config = chosen
        context = made
        glesVersion = if (es3 != null) ES3 else ES2
    }

    /** A config and context of [clientVersion], or null when the driver offers none. */
    private fun create(recordable: Boolean, renderable: Int, clientVersion: Int): Pair<EGLConfig, EGLContext>? {
        val attributes = mutableListOf(
            EGL14.EGL_RED_SIZE, CHANNEL_BITS,
            EGL14.EGL_GREEN_SIZE, CHANNEL_BITS,
            EGL14.EGL_BLUE_SIZE, CHANNEL_BITS,
            EGL14.EGL_ALPHA_SIZE, CHANNEL_BITS,
            EGL14.EGL_RENDERABLE_TYPE, renderable,
            EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
        )
        // Lets the surface feed MediaCodec (the video encoder).
        if (recordable) attributes += listOf(EGL_RECORDABLE_ANDROID, 1)
        attributes += EGL14.EGL_NONE
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        if (!EGL14.eglChooseConfig(display, attributes.toIntArray(), 0, configs, 0, 1, count, 0) || count[0] <= 0) return null
        val chosen = configs[0] ?: return null
        val made = EGL14.eglCreateContext(
            display,
            chosen,
            EGL14.EGL_NO_CONTEXT,
            intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, clientVersion, EGL14.EGL_NONE),
            0,
        )
        return if (made == EGL14.EGL_NO_CONTEXT) null else chosen to made
    }

    fun createWindowSurface(surface: Surface): EGLSurface {
        val eglSurface = EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface failed: ${error()}" }
        return eglSurface
    }

    fun createPbufferSurface(width: Int, height: Int): EGLSurface {
        val eglSurface = EGL14.eglCreatePbufferSurface(
            display,
            config,
            intArrayOf(EGL14.EGL_WIDTH, width, EGL14.EGL_HEIGHT, height, EGL14.EGL_NONE),
            0,
        )
        check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreatePbufferSurface failed: ${error()}" }
        return eglSurface
    }

    fun makeCurrent(surface: EGLSurface) {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent failed: ${error()}" }
    }

    fun setPresentationTime(surface: EGLSurface, nanos: Long) {
        EGLExt.eglPresentationTimeANDROID(display, surface, nanos)
    }

    /** @return false when the consumer is gone (e.g. the encoder stopped). */
    fun swap(surface: EGLSurface): Boolean = EGL14.eglSwapBuffers(display, surface)

    fun releaseSurface(surface: EGLSurface) {
        EGL14.eglDestroySurface(display, surface)
    }

    fun release() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
        EGL14.eglTerminate(display)
    }

    private fun error(): String = "0x" + Integer.toHexString(EGL14.eglGetError())

    private companion object {
        const val CHANNEL_BITS = 8
        const val EGL_RECORDABLE_ANDROID = 0x3142
        /** EGL_OPENGL_ES3_BIT_KHR. */
        const val ES3_RENDERABLE = 0x40
        const val ES2 = 2
        const val ES3 = 3
    }
}
