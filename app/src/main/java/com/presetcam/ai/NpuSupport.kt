package com.presetcam.ai

import android.content.Context
import android.content.SharedPreferences
import com.qualcomm.qti.QnnDelegate
import java.io.File

/**
 * The phone's neural processor (Snapdragon Hexagon NPU) through Qualcomm's QNN delegate.
 *
 * A model runs there only when every check passes: the delegate loads, the chip has an FP16 NPU
 * runtime, the model opens on it, and on the first run it is faster than the GPU for that model
 * (the result of that race is remembered per model file). Anything else falls back to the GPU,
 * then the CPU, so a phone without a supported NPU behaves exactly as before.
 */
object NpuSupport {
    @Volatile private var nativeDir: String? = null
    @Volatile private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (nativeDir != null) return
        nativeDir = context.applicationInfo.nativeLibraryDir
        prefs = context.getSharedPreferences("npu-choice", Context.MODE_PRIVATE)
    }

    /** True when the QNN delegate loads and the chip reports an FP16 NPU runtime. */
    val available: Boolean by lazy {
        nativeDir != null && try {
            QnnDelegate.checkCapability(QnnDelegate.Capability.HTP_RUNTIME_FP16)
        } catch (e: Throwable) {
            false
        }
    }

    /** A new NPU delegate, or null when the NPU can't be used. Its compiled graph is cached in [cacheDir] under [cacheKey]. */
    fun create(cacheDir: File?, cacheKey: String?): QnnDelegate? {
        if (!available) return null
        return try {
            val options = QnnDelegate.Options().apply {
                setBackendType(QnnDelegate.Options.BackendType.HTP_BACKEND)
                setSkelLibraryDir(nativeDir)
                setHtpPerformanceMode(QnnDelegate.Options.HtpPerformanceMode.HTP_PERFORMANCE_BURST)
                setHtpPrecision(QnnDelegate.Options.HtpPrecision.HTP_PRECISION_FP16)
                if (cacheDir != null && cacheKey != null && (cacheDir.isDirectory || cacheDir.mkdirs())) {
                    setCacheDir(cacheDir.absolutePath)
                    setModelToken(cacheKey)
                }
            }
            QnnDelegate(options)
        } catch (e: Throwable) {
            null
        }
    }

    /** What the race between NPU and GPU decided for this model, or null before its first run. */
    fun choice(cacheKey: String?): String? = cacheKey?.let { prefs?.getString(it, null) }

    fun remember(cacheKey: String?, backend: String) {
        if (cacheKey != null) prefs?.edit()?.putString(cacheKey, backend)?.apply()
    }
}
