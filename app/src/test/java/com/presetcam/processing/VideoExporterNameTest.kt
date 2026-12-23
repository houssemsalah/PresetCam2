package com.presetcam.processing

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoExporterNameTest {
    @Test
    fun editedNameKeepsTheOriginalAndEndsInMp4() {
        assertEquals("Trip edited.mp4", VideoExporter.outputName("Trip.mp4"))
        assertEquals("VID_2026 edited.mp4", VideoExporter.outputName("VID_2026.MOV"))
        assertEquals("clip edited.mp4", VideoExporter.outputName("clip"))
        assertEquals("Video edited.mp4", VideoExporter.outputName(".mp4"))
    }
}
