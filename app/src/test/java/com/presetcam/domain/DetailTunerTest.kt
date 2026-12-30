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
    @Test
    fun smallerSensorsCountAsHigherIso() {
        // S25 Ultra sizes: main 1/1.3" (12.3 mm), 0.6x and 5x about 7.2 mm, 3x about 5.6 mm.
        val main = PhysicalLens("5", 1f, 23f, sensorDiagonalMm = 12.3f)
        val wide = PhysicalLens("2", 0.6f, 13f, sensorDiagonalMm = 7.2f)
        val tele = PhysicalLens("6", 2.74f, 67f, sensorDiagonalMm = 5.6f)
        val lenses = listOf(wide, main, tele)
        assertEquals(1f, DetailTuner.isoScale(main, lenses), 1e-4f)
        assertEquals(2.92f, DetailTuner.isoScale(wide, lenses), 0.01f)
        assertEquals(4.82f, DetailTuner.isoScale(tele, lenses), 0.01f)
        // Unknown size or no lens: no change.
        assertEquals(1f, DetailTuner.isoScale(PhysicalLens("9", 3f, 70f), lenses), 1e-4f)
        assertEquals(1f, DetailTuner.isoScale(null, lenses), 1e-4f)
        // ISO 100 on the 0.6x lens behaves like ISO 292 on the main lens: the middle band.
        val tuner = DetailTuner()
        assertEquals(IsoBand.MID, tuner.update((100 * DetailTuner.isoScale(wide, lenses)).toInt()))
    }

    // ---- IQ8: stills ask for the camera's full-quality noise reduction ----

    @Test
    fun stillsAskForHighQualityNoiseReductionWhenTheCameraHasIt() {
        assertEquals(Camera2Modes.NR_HIGH_QUALITY, DetailTuner.stillNoiseReduction(allNr))
        assertEquals(Camera2Modes.NR_HIGH_QUALITY, DetailTuner.stillNoiseReduction(setOf(Camera2Modes.NR_FAST, Camera2Modes.NR_HIGH_QUALITY)))
    }

    @Test
    fun stillsLeaveNoiseReductionAloneWhenHighQualityIsNotListed() {
        assertNull(DetailTuner.stillNoiseReduction(setOf(Camera2Modes.NR_OFF, Camera2Modes.NR_FAST)))
        assertNull(DetailTuner.stillNoiseReduction(emptySet()))
    }
}
