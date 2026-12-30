package com.presetcam.domain.selftest

import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.DefaultPresets
import com.presetcam.domain.Look
import com.presetcam.domain.ShootingMode
import com.presetcam.domain.develop.DevelopParam
import com.presetcam.domain.edit.EditTool
import com.presetcam.domain.edit.ToolKind
import com.presetcam.domain.edit.ToolMode
import java.util.Locale

/**
 * The full self-test's plan: every case, in the order they run. It is built from the app's own
 * lists (presets, looks, sliders, tools, modes), so a new preset or tool gets its cases without
 * anyone writing them. Case ids stay the same between builds, which is what lets a paused run
 * carry on after an update and lets two reports be compared case by case.
 */
object FullTestPlan {
    /**
     * The quick run: the first [perGroup] cases of each kind in each area (and two preset shots),
     * so every area and kind of check runs once or twice in a few minutes.
     */
    fun quick(plan: List<TestCase>, perGroup: Int = 2): Set<String> =
        plan.groupBy { it.area to it.kind }.values.flatMap { it.take(if (it.first().area == TestArea.PRESET_CAPTURE) 2 else perGroup) }.mapTo(LinkedHashSet()) { it.id }

    /** Bump when a case's meaning changes, so an old paused run is not resumed with new cases under old ids. */
    const val VERSION: Int = 1

    /** Zoom steps tried in Photo mode. The run skips the ones the phone cannot reach. */
    val ZOOMS: List<Float> = listOf(0.6f, 1f, 2f, 3f, 5f, 10f, 30f, 100f)

    /** Camera modes tried as photos at 1x, in the order of the mode strip. */
    val PHOTO_MODES: List<ShootingMode> = listOf(
        ShootingMode.AUTO, ShootingMode.PHOTO, ShootingMode.PRO, ShootingMode.NIGHT,
        ShootingMode.PORTRAIT, ShootingMode.BEAUTY, ShootingMode.RAW_HDR,
    )

    val VIDEO_MODES: List<ShootingMode> = listOf(ShootingMode.VIDEO, ShootingMode.PRO_VIDEO, ShootingMode.SLOW_MOTION)

    /** Screens the user experience cases open. */
    enum class Screen(val label: String) {
        CAMERA("Camera"),
        SETTINGS("Settings"),
        EDITOR("Editor"),
        GALLERY("Gallery"),
        SELFTEST("Self-test"),
    }

    /** The usability rules, checked on the measurements the run already took. */
    enum class Rule(val title: String, val expected: String, val severity: Severity) {
        SHUTTER_REACH(
            "Shutter is in easy thumb reach",
            "The shutter's centre is in the lower third of the screen and within the middle 60% of its width",
            Severity.P2,
        ),
        ONE_TAP_ENTRY(
            "Main actions are one tap from the camera",
            "Gallery, mode switch, lens switch, flash, settings and preset strip are all visible on the camera screen without opening anything",
            Severity.P2,
        ),
        SHUTTER_TO_SAVED(
            "Shutter to saved photo is quick",
            "In Photo mode at 1x a photo is saved in under 1.5 s on average; over 3 s fails",
            Severity.P1,
        ),
        MODE_SWITCH_TIME(
            "Switching camera mode is quick",
            "Each mode switch is ready to shoot in under 1.2 s on average; over 2.5 s fails",
            Severity.P2,
        ),
        ZOOM_RESPONSE(
            "Zoom steps respond at once",
            "Each zoom step is applied in under 400 ms; over 1 s fails",
            Severity.P2,
        ),
        EDITOR_OPEN(
            "Editor opens quickly",
            "A 12 MP photo opens in the editor, ready to edit, in under 1.5 s",
            Severity.P2,
        ),
        SLIDER_LATENCY(
            "Editor sliders feel live",
            "A slider change renders the preview-size picture in under 120 ms on average",
            Severity.P2,
        ),
        CAPTURE_FEEDBACK(
            "Every capture gives feedback",
            "Every photo case reported a saved photo or a clear error; none was silent",
            Severity.P1,
        ),
        STEPS_TO_EDIT(
            "Few steps from shot to edit",
            "From the camera, the last photo opens in the editor in 2 taps or fewer (thumbnail, then Edit)",
            Severity.P3,
        ),
        CONSISTENT_STYLE(
            "Buttons follow one style",
            "Every screen's tap targets are at least 48 dp, have a name, and none overlap (Style A, clean line)",
            Severity.P3,
        ),
    }

    fun build(): List<TestCase> {
        val out = mutableListOf<TestCase>()
        out += cameraCases()
        out += presetCases()
        out += lookCases()
        out += developCases()
        out += toolCases()
        out += exportCases()
        out += engineCases()
        out += uxCases()
        out += usabilityCases()
        out += presetCaptureCases()
        out += robustCases()
        // Stable: the order inside each area stays as built.
        return out.sortedBy { it.area.ordinal }
    }

    /** The plan and the index of each case id. */
    val cases: List<TestCase> by lazy { build() }

    /** The settings stores that must come back after a restart: id to the name the report shows. */
    val SETTINGS_STORES: List<Pair<String, String>> = listOf(
        "settings" to "App settings",
        "session" to "Last preset, its edits and the mode",
        "pro_video" to "Pro video and camera extras",
        "smart_camera" to "Smart camera",
        "care" to "Battery care",
        "presets" to "Your own presets",
    )

    private fun robustCases(): List<TestCase> {
        val settings = SETTINGS_STORES.mapIndexed { i, (store, label) ->
            TestCase(
                "ROB-SET-%02d".format(Locale.US, i + 1), TestArea.ROBUST, TestKind.FUNCTION, "$label survive a restart",
                listOf("Open a throwaway copy of the $label store as the app does at start", "Change every setting in it", "Close it, as when the app is closed", "Open it again and read every setting back"),
                "Every setting reads back as it was changed", CaseExec.ROBUST_SETTINGS, Severity.P1,
                config = mapOf("Store" to store), params = mapOf("store" to store, "label" to label),
            )
        }
        val damaged = TestCase(
            "ROB-SET-%02d".format(Locale.US, settings.size + 1), TestArea.ROBUST, TestKind.FUNCTION, "A damaged settings file doesn't stop the app",
            listOf("Write unreadable bytes into a throwaway copy of each settings file", "Open it the way the app opens its own"),
            "Each store opens with its defaults instead of failing", CaseExec.ROBUST_DAMAGED, Severity.P1,
        )
        val interrupts = Interrupt.entries.mapIndexed { i, during ->
            TestCase(
                "ROB-INT-%02d".format(Locale.US, i + 1), TestArea.ROBUST, TestKind.FUNCTION, "Camera taken away ${during.label}",
                listOf(
                    "Open the camera in Photo mode" + if (during == Interrupt.VIDEO) " and start a video" else if (during == Interrupt.PHOTO) " and press the shutter" else "",
                    "Take the camera away, as a phone call or another app would",
                    "Give it back and time how long until it is ready",
                    "Take a photo",
                ),
                "The camera is back within 1.5 s, " + when (during) {
                    Interrupt.PREVIEW -> "and the next photo saves"
                    Interrupt.PHOTO -> "the photo is kept or the app says it was lost, and the next photo saves"
                    Interrupt.VIDEO -> "the clip so far is kept or the app says it was lost, and the next photo saves"
                },
                CaseExec.ROBUST_INTERRUPT, Severity.P1, config = mapOf("During" to during.label), params = mapOf("during" to during.name),
            )
        }
        val storage = listOf(
            Triple("free", "Free space on this phone", "Over 500 MB free, so photos and videos can save"),
            Triple("notes", "Low-space note on the viewfinder", "A note shows at low and no space in photo and video, and none with plenty of space"),
            Triple("recording", "Storage fills during a recording", "The message says the storage is full and whether the clip was kept"),
            Triple("temp", "Temporary files stay small", "Under 500 MB of temporary files after the run's edits and exports"),
        ).mapIndexed { i, (check, title, expected) ->
            TestCase(
                "ROB-STO-%02d".format(Locale.US, i + 1), TestArea.ROBUST, TestKind.FUNCTION, title,
                listOf(when (check) {
                    "free" -> "Read the free space and how many photos fit"
                    "notes" -> "Ask the viewfinder's note for 400 MB, 40 MB and no space, in photo and video"
                    "recording" -> "Ask what the app says when a recording stops because storage is full, kept and lost"
                    else -> "Measure the app's temporary files"
                }),
                expected, CaseExec.ROBUST_STORAGE, if (check == "free") Severity.P3 else Severity.P2, params = mapOf("check" to check),
            )
        }
        return settings + damaged + interrupts + storage
    }

    // --- Camera ---------------------------------------------------------------------------------------------

    private fun cameraCases(): List<TestCase> {
        val out = mutableListOf<TestCase>()
        PHOTO_MODES.forEachIndexed { i, mode ->
            out += TestCase(
                id = "CAM-MODE-%02d".format(Locale.US, i + 1),
                area = TestArea.CAMERA,
                kind = TestKind.FUNCTION,
                title = "${mode.label} mode takes a photo",
                steps = listOf(
                    "Open the camera on the back lens",
                    "Switch to ${mode.label}",
                    "Set zoom to 1x and wait for the camera to be ready",
                    "Press the shutter and wait for the save",
                    "Check the saved photo: size, brightness, sharpness and clipping",
                ),
                expected = "A ${mode.label} photo is saved; it is not black, white or blurred; time to save is reported",
                exec = CaseExec.CAMERA_PHOTO,
                severity = if (mode == ShootingMode.PHOTO || mode == ShootingMode.AUTO) Severity.P0 else Severity.P1,
                config = mapOf("mode" to mode.label, "zoom" to "1x", "lens" to "back"),
                params = mapOf("mode" to mode.name, "zoom" to "1"),
            )
        }
        ZOOMS.forEachIndexed { i, zoom ->
            val label = zoomLabel(zoom)
            out += TestCase(
                id = "CAM-ZOOM-%02d".format(Locale.US, i + 1),
                area = TestArea.CAMERA,
                kind = TestKind.QUALITY,
                title = "Photo at $label",
                steps = listOf(
                    "Switch to Photo",
                    "Set zoom to $label (skipped if the phone cannot reach it)",
                    "Wait for the lens switch and focus to settle",
                    "Press the shutter and wait for the save",
                    "Check which lens took it, sharpness, noise and time to save",
                ),
                expected = "A sharp, well-exposed photo at $label from the right lens",
                exec = CaseExec.CAMERA_PHOTO,
                severity = if (zoom <= 5f) Severity.P1 else Severity.P2,
                config = mapOf("mode" to "Photo", "zoom" to label),
                params = mapOf("mode" to ShootingMode.PHOTO.name, "zoom" to zoom.toString()),
            )
        }
        listOf(3f, 5f).forEachIndexed { i, zoom ->
            out += TestCase(
                id = "CAM-RAWZ-%02d".format(Locale.US, i + 1),
                area = TestArea.CAMERA,
                kind = TestKind.QUALITY,
                title = "RAW HDR at ${zoomLabel(zoom)}",
                steps = listOf("Switch to RAW HDR", "Set zoom to ${zoomLabel(zoom)}", "Press the shutter", "Check the merged photo"),
                expected = "The RAW burst is merged into a clean photo at ${zoomLabel(zoom)}",
                exec = CaseExec.CAMERA_PHOTO,
                severity = Severity.P2,
                config = mapOf("mode" to "RAW HDR", "zoom" to zoomLabel(zoom)),
                params = mapOf("mode" to ShootingMode.RAW_HDR.name, "zoom" to zoom.toString()),
            )
        }
        out += TestCase(
            id = "CAM-FRONT-01",
            area = TestArea.CAMERA,
            kind = TestKind.FUNCTION,
            title = "Front camera takes a selfie",
            steps = listOf("Switch to the front camera", "Switch to Photo", "Press the shutter", "Switch back to the back camera"),
            expected = "A selfie is saved and the camera returns to the back lens",
            exec = CaseExec.CAMERA_FRONT,
            severity = Severity.P1,
            config = mapOf("mode" to "Photo", "lens" to "front"),
        )
        // IQ3: Hi-Res saved 25 MP enlargements with no real detail. Until a lens passes the chart
        // test (SuperResGate), Hi-Res must save the lens's own size.
        listOf(1f, 3f).forEachIndexed { i, zoom ->
            out += TestCase(
                id = "CAM-HIRES-%02d".format(Locale.US, i + 1),
                area = TestArea.CAMERA,
                kind = TestKind.QUALITY,
                title = "Hi-Res at ${zoomLabel(zoom)} saves the lens's own size",
                steps = listOf(
                    "Switch to Photo at ${zoomLabel(zoom)}",
                    "Ask for Hi-Res for this photo only",
                    "Press the shutter and wait for the save",
                    "Check the saved size against the lens's own largest photo",
                ),
                expected = "No larger than the lens's own size until super-resolution passes the chart test on that lens",
                exec = CaseExec.CAMERA_PHOTO,
                severity = Severity.P1,
                config = mapOf("mode" to "Photo", "zoom" to zoomLabel(zoom), "hi-res" to "on"),
                params = mapOf("mode" to ShootingMode.PHOTO.name, "zoom" to zoom.toString(), CameraCases.HI_RES to "true"),
            )
        }
        out += TestCase(
            id = "CAM-SWITCH-01",
            area = TestArea.CAMERA,
            kind = TestKind.PERFORMANCE,
            title = "Mode switching speed",
            steps = listOf("Switch through every mode on the strip", "Time how long each switch takes until the camera is ready again"),
            expected = "Every switch is ready in under 1.2 s",
            exec = CaseExec.CAMERA_SWITCH,
            severity = Severity.P2,
        )
        VIDEO_MODES.forEachIndexed { i, mode ->
            out += TestCase(
                id = "CAM-VID-%02d".format(Locale.US, i + 1),
                area = TestArea.CAMERA,
                kind = TestKind.FUNCTION,
                title = "${mode.label} records a clip",
                steps = listOf(
                    "Switch to ${mode.label}",
                    "Press the shutter to start recording",
                    "Record for about 3 seconds",
                    "Press the shutter to stop and wait for the save",
                ),
                expected = "Recording starts and stops on the shutter, the clip is saved, start and stop times are reported",
                exec = CaseExec.CAMERA_VIDEO,
                severity = if (mode == ShootingMode.VIDEO) Severity.P0 else Severity.P1,
                config = mapOf("mode" to mode.label, "length" to "3 s"),
                params = mapOf("mode" to mode.name, "seconds" to "3"),
            )
        }
        out += TestCase(
            id = "CAM-PANO-01",
            area = TestArea.CAMERA,
            kind = TestKind.FUNCTION,
            title = "Panorama is offered",
            steps = listOf("Check Panorama is on the mode strip and can be selected"),
            expected = "Panorama can be selected; the sweep itself needs the phone to turn, so it is left for a hand test",
            exec = CaseExec.CAMERA_PANORAMA,
            severity = Severity.P3,
            config = mapOf("mode" to "Panorama"),
        )
        out += proLiveCases()
        return out
    }

    /** Pro dials on the live camera: each change timed until the viewfinder runs at it, as Samsung Pro does. */
    private fun proLiveCases(): List<TestCase> = listOf(
        Triple("PRO-LIVE-01", "ISO 200 to 800", Severity.P1),
        Triple("PRO-LIVE-02", "Shutter 1/100 to 1/30 s", Severity.P1),
        Triple("PRO-LIVE-03", "ISO and shutter together (ISO 1600, 1/500 s)", Severity.P1),
        Triple("PRO-LIVE-04", "A quick turn through eight ISO stops", Severity.P1),
        Triple("PRO-LIVE-05", "EV +1 with the shutter on Auto", Severity.P2),
        Triple("PRO-LIVE-06", "Shutter 1/125 to 1/250 s with ISO on Auto", Severity.P2),
        Triple("PRO-LIVE-07", "ISO change at a 1/4 s shutter", Severity.P2),
        Triple("PRO-LIVE-08", "Manual focus to 50 cm", Severity.P2),
        Triple("PRO-LIVE-09", "Back to Auto", Severity.P2),
    ).map { (id, what, sev) ->
        TestCase(
            id = id,
            area = TestArea.CAMERA,
            kind = TestKind.PERFORMANCE,
            title = "Pro: $what shows at once",
            steps = listOf("Open Pro and set the starting values", "Turn the dial: $what", "Time until the viewfinder's frames run at the new values"),
            expected = "The viewfinder shows it within about five frames (200 ms at 30 fps), like Samsung Pro",
            exec = CaseExec.PRO_LIVE,
            severity = sev,
            config = mapOf("mode" to "Pro", "change" to what),
        )
    }

    // --- Presets ---------------------------------------------------------------------------------------------

    /**
     * Every built-in preset in the order the case ids were first given out: Original came after
     * the first 51 and sits first on the camera's ring, so it is tested last (PRE-SHOT-52) and the
     * ids of earlier runs still name the same presets.
     */
    private val TESTED_PRESETS: List<CameraPreset> by lazy {
        DefaultPresets.ALL.filter { it.id != DefaultPresets.ORIGINAL.id } + DefaultPresets.ORIGINAL
    }

    private fun presetCases(): List<TestCase> {
        val out = mutableListOf<TestCase>()
        TESTED_PRESETS.forEachIndexed { i, p ->
            val n = "%02d".format(Locale.US, i + 1)
            val config = presetConfig(p)
            out += TestCase(
                id = "PRE-CHK-$n",
                area = TestArea.PRESET,
                kind = TestKind.FUNCTION,
                title = "${p.name}: settings work on this phone",
                steps = listOf(
                    "Read the preset's settings",
                    "Check them against each other (format, extension, merge, video)",
                    "Check them against this phone's camera (lenses, zoom, extensions, video sizes)",
                ),
                expected = "No conflicts; anything the phone cannot do is adjusted, not blocked",
                exec = CaseExec.PRESET_CHECK,
                severity = Severity.P1,
                config = config,
                params = mapOf("preset" to p.id),
            )
            out += TestCase(
                id = "PRE-RND-$n",
                area = TestArea.PRESET,
                kind = TestKind.QUALITY,
                title = "${p.name}: colour on the sample photos",
                steps = listOf(
                    "Apply the preset's look and filter to the four sample photos (portrait, landscape, food, object)",
                    "Measure brightness, contrast, colour, clipping and skin tones against the originals",
                    "Time the render",
                ),
                expected = "A natural result: no crushed blacks or blown highlights, skin tones stay skin tones",
                exec = CaseExec.PRESET_RENDER,
                severity = Severity.P2,
                config = config,
                params = mapOf("preset" to p.id),
            )
        }
        return out
    }

    private fun presetConfig(p: com.presetcam.domain.CameraPreset): Map<String, String> = linkedMapOf(
        "preset" to p.name,
        "id" to p.id,
        "category" to p.category.name.lowercase(Locale.US),
        "mode" to p.mode.name.lowercase(Locale.US),
        "zoom" to zoomLabel(p.zoomRatio),
        "format" to p.photoFormat.name,
        "extension" to p.extension.name,
        "look" to p.look.label,
        "merge" to p.multiFrame.name,
        "lens" to p.facing.name.lowercase(Locale.US),
        "smart auto" to p.smartAuto.toString(),
    ).also { if (p.mode == CaptureMode.VIDEO) it["video"] = p.video.toString() }

    private fun presetCaptureCases(): List<TestCase> = TESTED_PRESETS.mapIndexed { i, p ->
        TestCase(
            id = "PRE-SHOT-%02d".format(Locale.US, i + 1),
            area = TestArea.PRESET_CAPTURE,
            kind = TestKind.FUNCTION,
            title = "${p.name}: ${if (p.mode == CaptureMode.VIDEO) "records" else "takes a photo"} on the camera",
            steps = buildList {
                add("Pick the preset on the camera")
                if (p.facing == CameraFacing.FRONT) add("The camera turns to the front lens")
                add("Wait for the camera to be ready")
                add(if (p.mode == CaptureMode.VIDEO) "Record 2 seconds and stop" else "Press the shutter and wait for the save")
                add("Check the result and the time it took")
            },
            expected = "The preset ${if (p.mode == CaptureMode.VIDEO) "records and saves a clip" else "saves a photo in its format and look"}",
            exec = CaseExec.PRESET_SHOT,
            severity = Severity.P1,
            config = presetConfig(p),
            params = mapOf("preset" to p.id),
        )
    }

    // --- Looks -----------------------------------------------------------------------------------------------

    private fun lookCases(): List<TestCase> = Look.entries.filter { it != Look.NONE }.mapIndexed { i, look ->
        TestCase(
            id = "LOOK-%02d".format(Locale.US, i + 1),
            area = TestArea.LOOK,
            kind = TestKind.QUALITY,
            title = "Look ${look.label}",
            steps = listOf(
                "Apply ${look.label} the way the editor's Looks strip does",
                "Measure the change on the test chart and the sample photos",
                "Check clipping, banding on the smooth ramp and skin tones",
            ),
            expected = "${look.label} changes the photo visibly and naturally: no banding, clipping or skin hue shift",
            exec = CaseExec.LOOK_RENDER,
            severity = Severity.P2,
            config = mapOf("look" to look.label, "about" to look.description),
            params = mapOf("look" to look.name),
        )
    }

    // --- Editor sliders --------------------------------------------------------------------------------------

    private fun developCases(): List<TestCase> {
        val out = DevelopParam.entries.mapIndexed { i, p ->
            val e = SliderChecks.expectation(p)
            val v = SliderChecks.values(p)
            val ctx = e.context.entries.joinToString { "${it.key.label} ${fmt(it.value)}" }
            TestCase(
                id = "DEV-%03d".format(Locale.US, i + 1),
                area = TestArea.DEVELOP,
                kind = TestKind.QUALITY,
                title = "${p.group.label} > ${p.label}",
                steps = buildList {
                    add("Open the test chart in the editor's develop engine")
                    if (ctx.isNotEmpty()) add("Set $ctx so the slider has something to work on")
                    add("Set ${p.label} to ${fmt(v.low)}, then ${fmt(v.mid)}, then ${fmt(v.high)}${p.unit}")
                    add("Measure each result against the chart and time each render")
                },
                expected = "Going up, the picture gets ${e.effect.label}; no banding, clipping or skin shift at half strength",
                exec = CaseExec.DEVELOP_PARAM,
                severity = if (e.strict) Severity.P1 else Severity.P2,
                config = linkedMapOf(
                    "group" to p.group.label,
                    "slider" to p.label,
                    "range" to "${fmt(p.min)} to ${fmt(p.max)}${p.unit}",
                    "default" to fmt(p.default),
                    "values tried" to "${fmt(v.low)}, ${fmt(v.mid)}, ${fmt(v.high)}",
                ).also { if (ctx.isNotEmpty()) it["also set"] = ctx },
                params = mapOf("param" to p.name),
            )
        }.toMutableList()
        COMBOS.forEachIndexed { i, (name, settings) ->
            out += TestCase(
                id = "DEV-MIX-%02d".format(Locale.US, i + 1),
                area = TestArea.DEVELOP,
                kind = TestKind.QUALITY,
                title = "Combined edit: $name",
                steps = listOf(
                    "Set ${settings.entries.joinToString { "${it.key.label} ${fmt(it.value)}" }}",
                    "Render the test chart and the sample photos",
                    "Check clipping, banding, skin tones and time",
                ),
                expected = "A typical real edit stays natural: no banding, no hard clipping, skin stays natural",
                exec = CaseExec.DEVELOP_COMBO,
                severity = Severity.P2,
                config = settings.entries.associate { it.key.label to fmt(it.value) },
                params = mapOf("combo" to i.toString()),
            )
        }
        return out
    }

    /** Typical real edits, combined, as a photographer would set them. */
    val COMBOS: List<Pair<String, Map<DevelopParam, Float>>> = listOf(
        "Bright and airy" to mapOf(DevelopParam.EXPOSURE to 0.6f, DevelopParam.HIGHLIGHTS to -40f, DevelopParam.SHADOWS to 40f, DevelopParam.VIBRANCE to 20f),
        "Moody contrast" to mapOf(DevelopParam.EXPOSURE to -0.3f, DevelopParam.CONTRAST to 40f, DevelopParam.CLARITY to 25f, DevelopParam.VIGNETTE to -30f),
        "Warm sunset" to mapOf(DevelopParam.TEMPERATURE to 35f, DevelopParam.TINT to 8f, DevelopParam.SATURATION to 15f, DevelopParam.DEHAZE to 15f),
        "Film" to mapOf(DevelopParam.CONTRAST to -15f, DevelopParam.BLACKS to 25f, DevelopParam.GRAIN to 35f, DevelopParam.GRADE_SHADOW_SAT to 30f, DevelopParam.GRADE_SHADOW_HUE to 200f),
        "Night clean-up" to mapOf(DevelopParam.SHADOWS to 50f, DevelopParam.NOISE_REDUCTION to 60f, DevelopParam.COLOR_NOISE to 60f, DevelopParam.SHARPENING to 40f),
        "Black and white" to mapOf(DevelopParam.BW to 1f, DevelopParam.CONTRAST to 30f, DevelopParam.BW_RED to 30f, DevelopParam.BW_BLUE to -30f),
        "Strong (stress)" to mapOf(DevelopParam.EXPOSURE to 2f, DevelopParam.CONTRAST to 100f, DevelopParam.SATURATION to 100f, DevelopParam.CLARITY to 100f, DevelopParam.DEHAZE to 100f),
    )

    // --- Editor tools ----------------------------------------------------------------------------------------

    private fun toolCases(): List<TestCase> {
        val out = mutableListOf<TestCase>()
        var adjust = 0
        var portrait = 0
        var ai = 0
        EditTool.entries.forEach { tool ->
            when {
                tool.modelTask != null -> {
                    ai++
                    out += TestCase(
                        id = "AI-%02d".format(Locale.US, ai),
                        area = TestArea.AI,
                        kind = TestKind.FUNCTION,
                        title = "AI tool ${tool.label}",
                        steps = buildList {
                            add("Check the model for ${tool.label} is on the phone (it is never downloaded by the test)")
                            add(if (tool.brushOnly) "Paint a stroke over a small object on the sample photo" else "Apply ${tool.label} to the sample photo")
                            add("Measure the change, time it and note which backend ran it")
                        },
                        expected = "${tool.label} runs and improves the photo; skipped when its model is not downloaded",
                        exec = CaseExec.TOOL_RENDER,
                        severity = Severity.P2,
                        config = mapOf("tool" to tool.label, "kind" to "AI", "model" to tool.modelTask!!.name),
                        params = mapOf("tool" to tool.name, "mode" to ToolMode.AUTO.name),
                    )
                }
                tool.kind == ToolKind.PORTRAIT || tool.kind == ToolKind.RESHAPE -> {
                    tool.modes.forEach { mode ->
                        portrait++
                        out += TestCase(
                            id = "POR-%02d".format(Locale.US, portrait),
                            area = TestArea.PORTRAIT,
                            kind = TestKind.QUALITY,
                            title = "${tool.label} (${mode.label})",
                            steps = buildList {
                                add("Open the portrait sample in the editor")
                                if (mode == ToolMode.AUTO) add("Find the face") else add("Paint a stroke over the cheek")
                                add("Apply ${tool.label} at ${tool.defaultIntensity}%")
                                add("Measure the change inside and outside the face, the identity check, and the time")
                            },
                            expected = "${tool.label} changes the face (or the painted area) naturally and leaves the rest of the photo alone",
                            exec = CaseExec.TOOL_RENDER,
                            severity = Severity.P2,
                            config = mapOf("tool" to tool.label, "kind" to tool.kind.name.lowercase(Locale.US), "mode" to mode.label, "intensity" to "${tool.defaultIntensity}%"),
                            params = mapOf("tool" to tool.name, "mode" to mode.name),
                        )
                    }
                }
                tool.brushOnly || tool.builtIn -> {
                    ai++
                    out += TestCase(
                        id = "AI-%02d".format(Locale.US, ai),
                        area = TestArea.AI,
                        kind = TestKind.QUALITY,
                        title = "${tool.label} (built in)",
                        steps = buildList {
                            add("Open the object sample in the editor")
                            add(if (tool.brushOnly) "Paint a stroke over a small detail" else "Apply ${tool.label}")
                            add("Measure the change in the painted area and outside it, and the time")
                        },
                        expected = if (tool == EditTool.LENS_BLUR) "The background gets softer and the subject stays sharp" else "The painted detail is removed cleanly and the rest stays the same",
                        exec = CaseExec.TOOL_RENDER,
                        severity = Severity.P2,
                        config = mapOf("tool" to tool.label, "kind" to "built in"),
                        params = mapOf("tool" to tool.name, "mode" to tool.modes.first().name),
                    )
                }
                else -> {
                    val e = SliderChecks.expectation(tool)
                    tool.modes.forEach { mode ->
                        adjust++
                        val manual = mode == ToolMode.MANUAL
                        out += TestCase(
                            id = "TOOL-%02d".format(Locale.US, adjust),
                            area = TestArea.TOOL,
                            kind = TestKind.QUALITY,
                            title = "Tool ${tool.label}${if (manual) " (painted)" else ""}",
                            steps = buildList {
                                add("Open the test chart in the editor")
                                if (manual) add("Paint ${tool.label} over the left half of the chart")
                                add("Apply ${tool.label} at ${tool.minIntensity}, 50 and 100")
                                add(if (manual) "Measure the change inside and outside the painted half, and time it" else "Measure the change and time it")
                            },
                            expected = when {
                                manual -> "${tool.label} changes only the painted half"
                                e != null -> "Going up, the picture gets ${e.effect.label}"
                                else -> "${tool.label} makes a visible change"
                            },
                            exec = CaseExec.TOOL_RENDER,
                            severity = Severity.P2,
                            config = mapOf("tool" to tool.label, "kind" to "adjust", "mode" to mode.label, "range" to "${tool.minIntensity} to 100"),
                            params = mapOf("tool" to tool.name, "mode" to mode.name),
                        )
                    }
                }
            }
        }
        return out
    }

    // --- Export ----------------------------------------------------------------------------------------------

    /** Formats tried when saving: name, Bitmap format name, quality. */
    val EXPORTS: List<Triple<String, String, Int>> = listOf(
        Triple("JPEG 95", "JPEG", 95),
        Triple("JPEG 80", "JPEG", 80),
        Triple("PNG", "PNG", 100),
        Triple("WEBP lossless", "WEBP_LOSSLESS", 100),
        Triple("WEBP 90", "WEBP_LOSSY", 90),
    )

    private fun exportCases(): List<TestCase> = EXPORTS.mapIndexed { i, (name, format, quality) ->
        TestCase(
            id = "EXP-%02d".format(Locale.US, i + 1),
            area = TestArea.EXPORT,
            kind = TestKind.QUALITY,
            title = "Save as $name",
            steps = listOf("Encode a 12 MP edited photo as $name", "Decode it back", "Compare with the original, and time both"),
            expected = "Saved in under 1.5 s; JPEG 95 is visually the same (PSNR over 38 dB); lossless formats are exact",
            exec = CaseExec.EXPORT_FORMAT,
            severity = if (i == 0) Severity.P1 else Severity.P2,
            config = mapOf("format" to name, "quality" to quality.toString(), "size" to "4000 x 3000"),
            params = mapOf("format" to format, "quality" to quality.toString()),
        )
    }

    // --- Engine ----------------------------------------------------------------------------------------------

    private fun engineCases(): List<TestCase> = listOf(
        TestCase(
            "ENG-01", TestArea.ENGINE, TestKind.FUNCTION, "Editor runs on the graphics chip",
            listOf("Start the develop engine", "Run its own check of the GPU against the CPU reference"),
            "The editor runs on the GPU and matches the reference", CaseExec.ENGINE_GPU, Severity.P1,
        ),
        TestCase(
            "ENG-02", TestArea.ENGINE, TestKind.PERFORMANCE, "Full-size develop speed",
            listOf("Develop a 12 MP picture with a typical edit at full size", "Time it and note the memory used"),
            "Under 2.5 s for 12 MP; no out-of-memory", CaseExec.ENGINE_LARGE, Severity.P1,
            config = mapOf("size" to "4000 x 3000"),
        ),
        TestCase(
            "ENG-03", TestArea.ENGINE, TestKind.FUNCTION, "Same edit, same result",
            listOf("Render the same edit twice", "Compare the two results pixel by pixel"),
            "Both results are identical (or within 1 level)", CaseExec.ENGINE_REPEAT, Severity.P2,
        ),
        TestCase(
            "ENG-04", TestArea.ENGINE, TestKind.PERFORMANCE, "Memory stays steady",
            listOf("Note the memory used", "Render 20 edits in a row", "Note the memory again"),
            "Memory grows by less than 64 MB over 20 edits (no leak)", CaseExec.ENGINE_MEMORY, Severity.P2,
        ),
        TestCase(
            "ENG-05", TestArea.ENGINE, TestKind.PERFORMANCE, "Slider preview speed",
            listOf("Render 30 slider changes at preview size (about 1.5 MP)", "Time each one"),
            "Under 120 ms each on average", CaseExec.ENGINE_REPEAT, Severity.P2,
            params = mapOf("preview" to "true"),
        ),
        TestCase(
            "ENG-06", TestArea.ENGINE, TestKind.PERFORMANCE, "Dehaze speed at full size",
            listOf(
                "Save a 12 MP picture as a JPEG and open it again",
                "Time the haze analysis, the JPEG block search, the full-size develop at Dehaze +100 and a preview develop",
            ),
            "Full-size develop under 3 s; each step's time in the report", CaseExec.ENGINE_LARGE, Severity.P2,
            config = mapOf("size" to "4000 x 3000", "dehaze" to "+100"),
            params = mapOf("dehaze" to "true"),
        ),
    ) + logicCases()

    /** App rules checked with no camera: photo orientation, motion photos, Settings search, Original. */
    private fun logicCases(): List<TestCase> = listOf(0, 90, 180, 270).mapIndexed { i, q ->
        val held = when (q) { 0 -> "upright"; 90 -> "turned right"; 180 -> "upside down"; else -> "turned left" }
        TestCase(
            "ORI-0${i + 1}", TestArea.ENGINE, TestKind.FUNCTION, "Photo saved the right way up: phone $held",
            listOf("Feed the gravity reading of a phone held $held ($q°), leaning and twisted a little", "Start from each of the other three ways", "Read the rotation the photo would be saved with"),
            "Every pose saves the photo at $q°", CaseExec.LOGIC, Severity.P1,
            config = mapOf("quarter" to q.toString()), params = mapOf("check" to "orientation", "quarter" to q.toString()),
        )
    } + listOf(
        TestCase(
            "ORI-05", TestArea.ENGINE, TestKind.FUNCTION, "Pointing at the floor keeps the photo's rotation",
            listOf("Hold the phone each of the four ways", "Point it at the floor or the ceiling, twisted any way", "Read the rotation the photo would be saved with"),
            "The rotation stays the way the phone was last held, as on Samsung's camera", CaseExec.LOGIC, Severity.P1,
            params = mapOf("check" to "flat"),
        ),
        TestCase(
            "MOT-01", TestArea.ENGINE, TestKind.FUNCTION, "Motion photo video can be played and its frame picked",
            listOf("Save a photo with a short video in the Motion Photo format", "Find the video again as the gallery does", "Compare it byte by byte and read the key-frame time"),
            "The same video and key-frame time come back", CaseExec.LOGIC, Severity.P1,
            params = mapOf("check" to "motion"),
        ),
        TestCase(
            "SET-01", TestArea.ENGINE, TestKind.FUNCTION, "Settings search finds the right rows",
            listOf("Search for motion, HDR video, noise minimal and sound", "Compare with the rows each should find"),
            "Each search finds its rows and nothing else", CaseExec.LOGIC, Severity.P2,
            params = mapOf("check" to "search"),
        ),
        TestCase(
            "PRE-ORIG", TestArea.PRESET, TestKind.FUNCTION, "Original is first and plain",
            listOf("Read the first preset on the ring", "Check it has no look, filter, retouch or merge"),
            "Original comes first, with the phone's own colours", CaseExec.LOGIC, Severity.P1,
            params = mapOf("check" to "original"),
        ),
    ) + smartCases()

    /** The tracking box and the scene suggestions (R 1.23.9). */
    private fun smartCases(): List<TestCase> = listOf(
        Triple("TRK-01", 0.006f, "slow (a fifth of the frame a second)"),
        Triple("TRK-02", 0.02f, "walking pace (more than half the frame a second)"),
        Triple("TRK-03", 0.04f, "fast (more than the whole frame a second)"),
    ).map { (id, speed, how) ->
        TestCase(
            id, TestArea.ENGINE, TestKind.PERFORMANCE, "Tracking box follows a subject moving $how",
            listOf("Start tracking a textured subject on a textured background at the tracker's size (160 px)", "Move it along a curving path for 90 frames (3 s at 30 fps)", "Time each update and measure how far the box is from the subject"),
            "Every update under 8 ms, box centre within 35% of the subject on average, never lost", CaseExec.LOGIC, Severity.P1,
            config = mapOf("speed" to "%.1f%% of the width a frame".format(java.util.Locale.US, speed * 100)),
            params = mapOf("check" to "track", "speed" to speed.toString(), "name" to how.substringBefore(" (").replaceFirstChar { it.uppercase() }),
        )
    } + listOf(
        TestCase(
            "TRK-04", TestArea.ENGINE, TestKind.UX, "Tracking box holds still on a still subject",
            listOf("Track a subject that does not move for 90 frames", "Measure how far the box wanders"),
            "The box moves less than 6% of its size", CaseExec.LOGIC, Severity.P2,
            params = mapOf("check" to "track"),
        ),
        TestCase(
            "SCN-01", TestArea.ENGINE, TestKind.QUALITY, "Scene suggestions are right on photos with a clear scene",
            listOf("Run the camera's scene labeller on a dog, a cat, two dishes, four landscapes and a town hall", "Judge each with the camera's rules", "List every label it saw"),
            "At least 8 of 10 photos get the right suggestion", CaseExec.SCENE, Severity.P1,
            params = mapOf("side" to "known"),
        ),
        TestCase(
            "SCN-02", TestArea.ENGINE, TestKind.QUALITY, "No false suggestions on ordinary scenes",
            listOf("Run the labeller on floor tiles with a comb, patterned tiles, a wall, wood, jeans cloth and concrete", "And on a car, a motorbike, a statue, a cactus, an astronaut and a coffee", "Judge each with the camera's rules"),
            "No pet, food or stage suggestion on any of them", CaseExec.SCENE, Severity.P1,
            params = mapOf("side" to "ordinary"),
        ),
        TestCase(
            "SCN-03", TestArea.ENGINE, TestKind.UX, "A scene glimpsed for a moment never pops up",
            listOf("Offer pet and food for one or two samples at a time", "Offer a steady food scene"),
            "Flashes show nothing; a steady scene shows within about 2 s", CaseExec.LOGIC, Severity.P2,
            params = mapOf("check" to "scene_timing"),
        ),
    )

    // --- User experience ------------------------------------------------------------------------------------

    /** The checks run on every screen, as (id suffix, title, expected, severity). */
    val UX_CHECKS: List<UxCheck> = listOf(
        UxCheck("OPEN", "opens quickly", "The screen is drawn and ready in under 800 ms", Severity.P2, TestKind.PERFORMANCE),
        UxCheck("TAP", "tap targets are big enough", "Every button and control is at least 48 x 48 dp", Severity.P2, TestKind.USABILITY),
        UxCheck("NAME", "every control has a name", "Every button has a label or a description for TalkBack", Severity.P2, TestKind.UX),
        UxCheck("TEXT", "text fits", "No text is cut off or overflows its box", Severity.P2, TestKind.UX),
        UxCheck("SIZE", "text is readable", "No text is smaller than 11 sp", Severity.P3, TestKind.UX),
        UxCheck("CONTRAST", "text has enough contrast", "Text stands out from what is behind it (contrast 4.5:1, 3:1 for large text)", Severity.P2, TestKind.UX),
        UxCheck("BOUNDS", "nothing is off screen", "Every control is fully on the screen, clear of the system bars", Severity.P2, TestKind.UX),
        UxCheck("OVERLAP", "controls do not overlap", "No two tap targets overlap", Severity.P2, TestKind.USABILITY),
    )

    data class UxCheck(val code: String, val title: String, val expected: String, val severity: Severity, val kind: TestKind)

    private fun uxCases(): List<TestCase> = Screen.entries.flatMap { screen ->
        UX_CHECKS.map { check ->
            TestCase(
                id = "UX-${screen.name.take(3)}-${check.code}",
                area = TestArea.UX,
                kind = check.kind,
                title = "${screen.label} ${check.title}",
                steps = listOf(
                    "Open the ${screen.label} screen${if (screen == Screen.EDITOR) " on a sample photo" else ""}",
                    "Read the screen's layout as TalkBack sees it",
                    "Check: ${check.expected.replaceFirstChar { it.lowercase() }}",
                ),
                expected = check.expected,
                exec = CaseExec.UX_SCREEN,
                severity = check.severity,
                config = mapOf("screen" to screen.label, "check" to check.title),
                params = mapOf("screen" to screen.name, "check" to check.code),
            )
        }
    }

    private fun usabilityCases(): List<TestCase> = Rule.entries.mapIndexed { i, rule ->
        TestCase(
            id = "USE-%02d".format(Locale.US, i + 1),
            area = TestArea.USABILITY,
            kind = TestKind.USABILITY,
            title = rule.title,
            steps = listOf("Use the measurements the run took on the camera, editor and screens", "Check: ${rule.expected.replaceFirstChar { it.lowercase() }}"),
            expected = rule.expected,
            exec = CaseExec.USABILITY_RULE,
            severity = rule.severity,
            params = mapOf("rule" to rule.name),
        )
    }

    fun zoomLabel(zoom: Float): String = if (zoom == zoom.toInt().toFloat()) "${zoom.toInt()}x" else "${fmt(zoom)}x"

    fun fmt(v: Float): String = if (v == v.toInt().toFloat()) v.toInt().toString() else "%.2f".format(Locale.US, v).trimEnd('0').trimEnd('.')
}
