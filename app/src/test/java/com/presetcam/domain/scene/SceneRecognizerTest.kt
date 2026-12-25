package com.presetcam.domain.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneRecognizerTest {
    private val noFaces = FaceHint(0, 0f)

    private fun labels(vararg pairs: Pair<String, Float>) = pairs.map { SceneLabelHit(it.first, it.second) }

    @Test
    fun `confident food labels make a food scene`() {
        assertEquals(SmartScene.FOOD, SceneTaxonomy.classify(labels("Food" to 0.9f, "Tableware" to 0.8f), noFaces))
    }

    @Test
    fun `weak or lone sky labels make nothing`() {
        assertNull(SceneTaxonomy.classify(labels("Food" to 0.55f), noFaces))
        assertNull(SceneTaxonomy.classify(labels("Sky" to 0.78f), noFaces))
        assertEquals(SmartScene.LANDSCAPE, SceneTaxonomy.classify(labels("Sky" to 0.95f, "Mountain" to 0.8f), noFaces))
    }

    @Test
    fun `a label just under its bar counts when a second label of the same place agrees`() {
        // Phone run 20261225_191955: coast and town hall made nothing.
        val coast = labels("Rock" to 0.87f, "Beach" to 0.79f, "Branch" to 0.78f, "Bird" to 0.67f, "Vacation" to 0.65f, "Sky" to 0.56f)
        assertEquals(SmartScene.SNOW_BEACH, SceneTaxonomy.classify(coast, noFaces))
        val townHall = labels("Crowd" to 0.89f, "Road" to 0.73f, "Building" to 0.73f, "Tower" to 0.73f, "Leisure" to 0.67f, "Sky" to 0.56f)
        assertEquals(SmartScene.BUILDING, SceneTaxonomy.classify(townHall, noFaces))
        // Alone, or too far under the bar, still nothing.
        assertNull(SceneTaxonomy.classify(labels("Beach" to 0.79f), noFaces))
        assertNull(SceneTaxonomy.classify(labels("Building" to 0.70f, "Tower" to 0.71f), noFaces))
        assertNull(SceneTaxonomy.classify(labels("Building" to 0.74f, "Road" to 0.6f), noFaces))
    }

    @Test
    fun `a sunset over a landscape is a sunset`() {
        assertEquals(SmartScene.SUNSET, SceneTaxonomy.classify(labels("Mountain" to 0.85f, "Sunset" to 0.84f), noFaces))
    }

    @Test
    fun `a close face is a portrait and a group is left alone`() {
        assertEquals(SmartScene.PORTRAIT, SceneTaxonomy.classify(labels("Food" to 0.9f), FaceHint(1, 0.2f)))
        assertEquals(SmartScene.FOOD, SceneTaxonomy.classify(labels("Food" to 0.9f, "Tableware" to 0.7f), FaceHint(1, 0.05f)))
        assertNull(SceneTaxonomy.classify(labels("Food" to 0.9f), FaceHint(4, 0.1f)))
    }

    @Test
    fun `presets that already suit the scene suppress it`() {
        assertTrue(SmartScene.LANDSCAPE.fits("builtin.golden_hour"))
        assertTrue(SmartScene.FOOD.fits("builtin.food"))
        assertFalse(SmartScene.FOOD.fits("builtin.daily"))
    }

    @Test
    fun `a scene shows after three of four samples`() {
        val r = SceneRecognizer()
        assertNull(r.offer(SmartScene.FOOD, 0))
        assertNull(r.offer(null, 1_000))
        assertNull(r.offer(SmartScene.FOOD, 2_000))
        assertEquals(SmartScene.FOOD, r.offer(SmartScene.FOOD, 3_000))
    }

    @Test
    fun `one or two flashes of a scene never show`() {
        val r = SceneRecognizer()
        assertNull(r.offer(SmartScene.PET, 0))
        assertNull(r.offer(SmartScene.PET, 700))
        assertNull(r.offer(null, 1_400))
        assertNull(r.offer(null, 2_100))
        assertNull(r.offer(SmartScene.PET, 2_800))
    }

    @Test
    fun `a lone doubtful pet label on a tiled floor makes nothing`() {
        // The phone case: a comb on floor tiles read as a pet.
        assertNull(SceneTaxonomy.classify(labels("Cat" to 0.78f, "Tile" to 0.7f), noFaces))
        assertNull(SceneTaxonomy.classify(labels("Dog" to 0.88f), noFaces))
        assertNull(SceneTaxonomy.classify(labels("Pet" to 0.88f, "Dog" to 0.7f, "Flooring" to 0.9f), noFaces))
        assertEquals(SmartScene.PET, SceneTaxonomy.classify(labels("Dog" to 0.9f, "Pet" to 0.8f), noFaces))
        assertEquals(SmartScene.PET, SceneTaxonomy.classify(labels("Dog" to 0.95f, "Flooring" to 0.97f), noFaces))
    }

    @Test
    fun `food and pet nearly tied makes nothing`() {
        assertNull(SceneTaxonomy.classify(labels("Food" to 0.9f, "Tableware" to 0.8f, "Dog" to 0.9f, "Pet" to 0.8f), noFaces))
    }

    @Test
    fun `a shown suggestion stays a few seconds, then leaves`() {
        val r = SceneRecognizer()
        r.offer(SmartScene.FOOD, 0)
        r.offer(SmartScene.FOOD, 1_000)
        r.offer(SmartScene.FOOD, 1_500)
        r.offer(null, 2_000)
        assertEquals(SmartScene.FOOD, r.offer(null, 3_000))
        assertNull(r.offer(null, 6_000))
    }

    @Test
    fun `dismissing silences the scene and briefly everything`() {
        val r = SceneRecognizer()
        r.offer(SmartScene.FOOD, 0)
        r.offer(SmartScene.FOOD, 500)
        r.offer(SmartScene.FOOD, 1_000)
        r.dismiss(1_500)
        repeat(5) { assertNull(r.offer(SmartScene.PET, 2_000L + it * 1_000)) }
        // After the quiet spell other scenes come back, food stays silent.
        r.offer(SmartScene.PET, 30_000)
        r.offer(SmartScene.PET, 30_500)
        assertEquals(SmartScene.PET, r.offer(SmartScene.PET, 31_000))
        r.clear()
        repeat(5) { assertNull(r.offer(SmartScene.FOOD, 40_000L + it * 1_000)) }
        r.offer(SmartScene.FOOD, 200_000)
        r.offer(SmartScene.FOOD, 200_500)
        assertEquals(SmartScene.FOOD, r.offer(SmartScene.FOOD, 201_000))
    }

    @Test
    fun `taking a suggestion does not offer it again straight away`() {
        val r = SceneRecognizer()
        r.offer(SmartScene.SUNSET, 0)
        r.offer(SmartScene.SUNSET, 500)
        r.offer(SmartScene.SUNSET, 1_000)
        r.accept(1_500)
        r.offer(SmartScene.SUNSET, 2_000)
        r.offer(SmartScene.SUNSET, 2_500)
        assertNull(r.offer(SmartScene.SUNSET, 3_000))
    }
}
