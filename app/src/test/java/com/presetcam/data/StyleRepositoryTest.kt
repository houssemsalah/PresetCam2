package com.presetcam.data

import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.develop.DevelopSettings
import com.presetcam.domain.presetimport.CubeLut
import com.presetcam.domain.presetimport.StyleGroup
import com.presetcam.domain.presetimport.StyleSource
import com.presetcam.domain.presetimport.UserStyle
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleRepositoryTest {
    private fun tempDir(): File = Files.createTempDirectory("styles").toFile()

    @Test
    fun savedStylesAndLutsSurviveARestart() = runTest {
        val dir = tempDir()
        val repo = StyleRepository(dir)
        val lr = UserStyle(id = "a", name = "Punchy", group = StyleGroup.VIVID, settings = DevelopSettings().with(DevelopParam.CONTRAST, 30f))
        val cube = UserStyle(id = "b", name = "Warm LUT", group = StyleGroup.WARM, source = StyleSource.CUBE, amount = 0.6f)
        repo.save(listOf(lr to null, cube to CubeLut.identity(CubeLut.STORAGE_SIZE)))

        val again = StyleRepository(dir)
        val loaded = again.load()
        assertEquals(listOf("Punchy", "Warm LUT"), loaded.map { it.name })
        assertEquals(30f, loaded[0].settings[DevelopParam.CONTRAST], 0f)
        assertEquals(0.6f, loaded[1].amount, 0f)
        val lut = again.lut(loaded[1])
        assertNotNull(lut)
        assertEquals(CubeLut.STORAGE_SIZE, lut!!.size)
    }

    @Test
    fun replacingKeepsTheIdAndDropsTheOldLut() = runTest {
        val dir = tempDir()
        val repo = StyleRepository(dir)
        repo.save(listOf(UserStyle(id = "x", name = "One", source = StyleSource.CUBE) to CubeLut.identity(2)))
        repo.save(listOf(UserStyle(id = "x", name = "One (new)") to null))
        val loaded = StyleRepository(dir).load()
        assertEquals(1, loaded.size)
        assertEquals("One (new)", loaded[0].name)
        assertTrue(dir.listFiles().orEmpty().none { it.name.startsWith("lut-") })
    }

    @Test
    fun aDamagedFileIsSetAsideNotLost() = runTest {
        val dir = tempDir()
        File(dir, StyleRepository.FILE).writeText("{ not json")
        val loaded = StyleRepository(dir).load()
        assertTrue(loaded.isEmpty())
        assertTrue(File(dir, StyleRepository.FILE + ".bad").exists())
    }
}
