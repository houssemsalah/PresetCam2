package com.presetcam.uitest

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.processing.DevelopGpu
import kotlinx.coroutines.runBlocking
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The photo editor's GPU develop engine must pass its own start-up check (the GPU result matches
 * the Kotlin reference). When it does not, the editor silently falls back to the much slower CPU
 * path, so this fails loudly instead, with the sliders the GPU gets wrong. Takes seconds, so it
 * can run on its own while a shader is being fixed.
 */
@RunWith(AndroidJUnit4::class)
class DevelopGpuCheckTest {
    @Test
    fun gpuMatchesTheReference() = runBlocking {
        when (val setup = DevelopGpu.create()) {
            is DevelopGpu.Setup.Ready -> {
                Gallery.note("develop-gpu", "- ok: ${setup.renderer}: ${setup.check}")
                setup.gpu.close()
            }
            is DevelopGpu.Setup.Failed -> {
                Gallery.note("develop-gpu", "- FAIL: ${setup.reason}")
                fail(setup.reason)
            }
        }
    }
}
