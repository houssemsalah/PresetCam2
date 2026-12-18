package com.presetcam.data

import com.presetcam.domain.CameraPreset
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.ExposureSettings
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.Look
import com.presetcam.domain.PresetLimits
import com.presetcam.domain.PresetIds
import com.presetcam.domain.PhotoFormat
import com.presetcam.domain.PresetOptions
import com.presetcam.domain.sanitized
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PresetStoreTest {

    @Test
    fun `an edited built-in is stored as its changed fields only`() {
        val edited = DefaultPresets.DAILY.copy(look = Look.RICH, options = PresetOptions(timerSeconds = 3))
        val store = PresetStore.save(PresetStore.decode(null), edited)
        val override = store.overrides.single()
        assertEquals(setOf("id", "look", "options"), override.keys)
        assertEquals(edited, PresetStore.merge(store).first { it.id == edited.id })
    }

    @Test
    fun `fields the user did not touch follow the app's defaults`() {
        val override = JsonObject(mapOf("id" to JsonPrimitive(DefaultPresets.DAILY.id), "name" to JsonPrimitive("Mine")))
        val merged = PresetStore.merge(PresetStore.decode(null).copy(overrides = listOf(override)))
        val daily = merged.first { it.id == DefaultPresets.DAILY.id }
        assertEquals("Mine", daily.name)
        assertEquals(DefaultPresets.DAILY.copy(name = "Mine"), daily)
    }

    @Test
    fun `saving a built-in back to its default removes the override`() {
        val store = PresetStore.save(PresetStore.decode(null), DefaultPresets.DAILY.copy(name = "Mine"))
        assertEquals(1, store.overrides.size)
        assertTrue(PresetStore.save(store, DefaultPresets.DAILY).overrides.isEmpty())
    }

    @Test
    fun `reset and delete drop the stored edits`() {
        val store = PresetStore.save(PresetStore.decode(null), DefaultPresets.SELFIE_NATURAL.copy(look = Look.NIGHT_TUNGSTEN))
        assertEquals(Look.NIGHT_TUNGSTEN, PresetStore.merge(store).first { it.id == DefaultPresets.SELFIE_NATURAL.id }.look)
        val reset = PresetStore.delete(store, DefaultPresets.SELFIE_NATURAL.id)
        assertEquals(DefaultPresets.SELFIE_NATURAL, PresetStore.merge(reset).first { it.id == DefaultPresets.SELFIE_NATURAL.id })
    }

    @Test
    fun `user presets are kept in full and never marked built-in`() {
        val mine = DefaultPresets.DAILY.copy(id = "user.1", name = "Mine", builtIn = true)
        val merged = PresetStore.merge(PresetStore.save(PresetStore.decode(null), mine))
        assertEquals(DefaultPresets.ALL.size + 1, merged.size)
        assertFalse(merged.last().builtIn)
        assertEquals("user.1", merged.last().id)
    }

    @Test
    fun `version 1 storage migrates full copies into overrides`() {
        val v1 = PresetCodec.encode(listOf(DefaultPresets.DAILY.copy(name = "Old edit"), DefaultPresets.NIGHT))
        val store = PresetStore.decode(v1)
        val daily = store.overrides.single { PresetOverrides.idOf(it) == DefaultPresets.DAILY.id }
        assertEquals(JsonPrimitive("Old edit"), daily["name"])
        assertEquals("Old edit", PresetStore.merge(store).first { it.id == DefaultPresets.DAILY.id }.name)
    }

    @Test
    fun `store round-trips through its own format`() {
        val store = PresetStore.save(PresetStore.decode(null), DefaultPresets.NIGHT.copy(name = "N"))
        assertEquals(store, PresetStore.decode(PresetStore.encode(store)))
    }

    @Test
    fun `junk overrides and junk storage are ignored`() {
        val bad = JsonObject(mapOf("id" to JsonPrimitive(DefaultPresets.DAILY.id), "zoomRatio" to JsonPrimitive("far")))
        assertNull(PresetOverrides.apply(DefaultPresets.DAILY, bad))
        assertEquals(DefaultPresets.ALL, PresetStore.merge(PresetStore.decode("not json")))
        assertEquals(DefaultPresets.ALL, PresetStore.merge(PresetStore.withOverrides(PresetStore.decode(null), listOf(bad))))
    }

    @Test
    fun `imported values are clamped to documented limits`() {
        val wild = CameraPreset(
            id = "user.x",
            name = "   ",
            zoomRatio = Float.NaN,
            exposure = ExposureSettings(iso = 0, shutterNanos = Long.MAX_VALUE, evThirds = 99),
            focus = FocusSetting.Manual(Float.POSITIVE_INFINITY),
        ).sanitized()
        assertEquals(PresetLimits.FALLBACK_NAME, wild.name)
        assertEquals(1f, wild.zoomRatio, 0f)
        assertEquals(PresetLimits.MIN_ISO, wild.exposure.iso)
        assertEquals(PresetLimits.MAX_SHUTTER_NANOS, wild.exposure.shutterNanos)
        assertEquals(PresetLimits.MAX_EV_THIRDS, wild.exposure.evThirds)
        assertEquals(FocusSetting.Manual(0f), wild.focus)
    }

    @Test
    fun `edits stored under the old 4K video id follow the renamed preset`() {
        val old = JsonObject(mapOf("id" to JsonPrimitive("builtin.video_4k60"), "name" to JsonPrimitive("My 4K")))
        val text = PresetStore.encode(StoredPresets(overrides = listOf(old)))
        val store = PresetStore.decode(text)
        assertEquals(PresetIds.VIDEO_4K30, PresetOverrides.idOf(store.overrides.single()))
        assertEquals(JsonPrimitive(PresetIds.VIDEO_4K30), store.overrides.single()["id"])
        val merged = PresetStore.merge(store)
        assertEquals("My 4K", merged.first { it.id == PresetIds.VIDEO_4K30 }.name)
        assertTrue(merged.none { it.id == "builtin.video_4k60" })
        // Saving again replaces the old entry instead of keeping two.
        val saved = PresetStore.save(store, DefaultPresets.VIDEO_4K30.copy(name = "Mine again"))
        assertEquals(1, saved.overrides.size)
    }

    @Test
    fun `full copies and imports with the old 4K video id map to the renamed preset`() {
        val copy = DefaultPresets.VIDEO_4K30.copy(id = "builtin.video_4k60", look = Look.RICH)
        val store = PresetStore.fromFullPresets(listOf(copy))
        assertTrue(store.custom.isEmpty())
        val merged = PresetStore.merge(store).first { it.id == PresetIds.VIDEO_4K30 }
        assertEquals(Look.RICH, merged.look)
        assertEquals(PresetIds.VIDEO_4K30, copy.sanitized().id)
    }

    @Test
    fun `import screening refuses contradictory presets and built-in edits`() {
        val good = DefaultPresets.DAILY.copy(id = "user.good", name = "Good")
        val bad = DefaultPresets.NIGHT.copy(id = "user.bad", name = "Bad", photoFormat = PhotoFormat.RAW)
        // An edit that gives the Night built-in (Samsung Night processing) manual ISO.
        val badEdit = JsonObject(mapOf("id" to JsonPrimitive(DefaultPresets.NIGHT.id), "exposure" to JsonObject(mapOf("iso" to JsonPrimitive(800)))))
        val goodEdit = JsonObject(mapOf("id" to JsonPrimitive(DefaultPresets.DAILY.id), "name" to JsonPrimitive("Mine")))
        val screened = PresetStore.screenImport(listOf(good, bad), listOf(badEdit, goodEdit))
        assertEquals(listOf(good), screened.presets)
        assertEquals(listOf(goodEdit), screened.overrides)
        assertEquals(listOf("Bad", DefaultPresets.NIGHT.name), screened.refused.map { it.presetName })
    }
}
