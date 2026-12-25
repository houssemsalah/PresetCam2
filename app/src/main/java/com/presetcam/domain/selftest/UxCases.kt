package com.presetcam.domain.selftest

/** One read of a screen: its elements, the screen and how long it took to open. */
data class ScreenRead(val nodes: List<UiNode>, val screen: ScreenInfo, val openMs: Long?, val note: String? = null)

/** Reads screens for the user experience cases; the app's activity provides it. */
interface ScreenProbe {
    /** Opens [screen], waits for it to settle and reads it; null when it could not be shown. */
    suspend fun read(screen: FullTestPlan.Screen): ScreenRead?
}

/** The user experience cases, run on one read per screen. */
object UxCases {
    fun run(case: TestCase, read: ScreenRead?): CaseOutcome {
        val screenName = case.params["screen"].orEmpty()
        if (read == null) return CaseOutcome.skip("The ${screenName.lowercase()} screen could not be shown", "Open the app's camera once and run again")
        val code = case.params.getValue("check")
        var j = UxRules.check(code, read.nodes, read.screen, read.openMs)
        if (code == "TAP") {
            val extra = when (screenName) {
                FullTestPlan.Screen.CAMERA.name -> camera(read.nodes, read.screen)
                FullTestPlan.Screen.GALLERY.name -> gallery(read.nodes)
                else -> emptyMap()
            }
            j = j.copy(metrics = j.metrics + extra)
        }
        if (code == "OPEN" && read.openMs != null) j = j.copy(metrics = j.metrics + ("open_ms" to read.openMs.toDouble()))
        read.note?.let { j = j.copy(remarks = j.remarks + it) }
        return CaseOutcome(j, read.openMs?.let { mapOf("open" to it) } ?: emptyMap())
    }

    /** Where the shutter sits, and which main actions are one tap away on the camera screen. */
    fun camera(nodes: List<UiNode>, screen: ScreenInfo): Map<String, Double> {
        val out = linkedMapOf<String, Double>()
        fun has(test: (UiNode) -> Boolean) = if (nodes.any { it.clickable && test(it) }) 1.0 else 0.0
        nodes.firstOrNull { it.tag == "shutter" }?.let { s ->
            out["shutter_x_share"] = (s.left + s.right) / 2.0 / screen.widthPx
            out["shutter_y_share"] = (s.top + s.bottom) / 2.0 / screen.heightPx
        }
        out["entry_gallery"] = has { it.tag == "thumbnail" || it.name.contains("gallery", ignoreCase = true) }
        // The gear is "Camera settings" (tag camera_settings): an exact "Settings" missed it (R 1.23.24).
        out["entry_settings"] = has { it.tag == "camera_settings" || it.name.contains("settings", ignoreCase = true) }
        out["entry_switch_camera"] = has { it.tag == "switch_camera" || it.name.startsWith("Switch to", ignoreCase = true) }
        out["entry_modes"] = if (nodes.any { it.tag == "modes" }) 1.0 else has { it.name == "Video" || it.text == "Video" }
        out["entry_looks"] = has { it.name.contains("looks", ignoreCase = true) || it.tag == "looks_strip" }
        out["entry_presets"] = has { it.tag == "presets_toggle" || it.name.startsWith("Preset ") }
        return out
    }

    fun gallery(nodes: List<UiNode>): Map<String, Double> =
        mapOf("edit_button" to if (nodes.any { it.clickable && (it.name == "Edit" || it.text == "Edit") }) 1.0 else 0.0)
}
