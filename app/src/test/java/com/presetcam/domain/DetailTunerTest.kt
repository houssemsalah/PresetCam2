package com.presetcam.domain

import com.presetcam.domain.settings.Sharpening
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DetailTunerTest {
    private val allNr = setOf(Camera2Modes.NR_OFF, Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.NR_MINIMAL)
    private val allEdge = setOf(Camera2Modes.EDGE_OFF, Camera2Modes.EDGE_FAST, Camera2Modes.EDGE_HIGH_QUALITY)

    @Test
    fun firstFrameSetsTheBandImmediately() {
        val tuner = DetailTuner()
        assertEquals(IsoBand.HIGH, tuner.update(1600))
    }

    @Test
    fun bandChangesOnlyAfterStableFrames() {
        val tuner = DetailTuner()
        tuner.update(100)
        repeat(DetailTuner.STABLE_FRAMES - 1) { assertNull(tuner.update(1600)) }
        assertEquals(IsoBand.HIGH, tuner.update(1600))
    }

    @Test
    fun aSingleSpikeDoesNotSwitch() {
        val tuner = DetailTuner()
        tuner.update(100)
        repeat(5) { tuner.update(1600) }
        tuner.update(100)
        repeat(DetailTuner.STABLE_FRAMES - 1) { tuner.update(1600) }
        assertEquals(IsoBand.LOW, tuner.band)
    }

    @Test
    fun hysteresisHoldsTheHigherBandJustBelowItsThreshold() {
        val tuner = DetailTuner()
        tuner.update(1000)
        repeat(DetailTuner.STABLE_FRAMES * 2) { tuner.update(700) }
        assertEquals(IsoBand.HIGH, tuner.band)
        repeat(DetailTuner.STABLE_FRAMES) { tuner.update(600) }
        assertEquals(IsoBand.MID, tuner.band)
    }

    @Test
    fun lowIsoKeepsTextureWithMinimalNoiseReduction() {
        val modes = DetailTuner.modesFor(IsoBand.LOW, facesInFrame = true, Sharpening.FULL, allNr, allEdge)
        assertEquals(DetailModes(Camera2Modes.NR_MINIMAL, Camera2Modes.EDGE_HIGH_QUALITY), modes)
    }

    @Test
    fun midIsoSoftensSharpeningOnFaces() {
        val faces = DetailTuner.modesFor(IsoBand.MID, facesInFrame = true, Sharpening.FULL, allNr, allEdge)
        assertEquals(DetailModes(Camera2Modes.NR_FAST, Camera2Modes.EDGE_FAST), faces)
        val none = DetailTuner.modesFor(IsoBand.MID, facesInFrame = false, Sharpening.FULL, allNr, allEdge)
        assertEquals(Camera2Modes.EDGE_HIGH_QUALITY, none.edge)
    }

    @Test
    fun highIsoCleansAndNeverSharpensFaces() {
        val faces = DetailTuner.modesFor(IsoBand.HIGH, facesInFrame = true, Sharpening.FULL, allNr, allEdge)
        assertEquals(DetailModes(Camera2Modes.NR_HIGH_QUALITY, Camera2Modes.EDGE_OFF), faces)
        val none = DetailTuner.modesFor(IsoBand.HIGH, facesInFrame = false, Sharpening.FULL, allNr, allEdge)
        assertEquals(Camera2Modes.EDGE_FAST, none.edge)
    }

    @Test
    fun adaptationNeverSharpensMoreThanTheUserChose() {
        val modes = DetailTuner.modesFor(IsoBand.LOW, facesInFrame = false, Sharpening.OFF, allNr, allEdge)
        assertEquals(Camera2Modes.EDGE_OFF, modes.edge)
    }

    @Test
    fun onlyModesTheHalListsAreReturned() {
        val modes = DetailTuner.modesFor(
            IsoBand.LOW,
            facesInFrame = false,
            Sharpening.LIGHT,
            nrModes = setOf(Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY),
            edgeModes = setOf(Camera2Modes.EDGE_HIGH_QUALITY),
        )
        assertEquals(DetailModes(Camera2Modes.NR_FAST, Camera2Modes.EDGE_HIGH_QUALITY), modes)
        val nothing = DetailTuner.modesFor(IsoBand.HIGH, facesInFrame = false, Sharpening.LIGHT, emptySet(), emptySet())
        assertEquals(DetailModes(null, null), nothing)
    }
}
