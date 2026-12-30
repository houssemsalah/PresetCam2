package com.presetcam.uitest

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import com.presetcam.domain.ShootingMode
import java.util.Locale
import java.util.regex.Pattern

/** Finds things on the camera screen the way a person does: the modes in the dock, the rest in the Controls sheet. */
internal object CameraUi {
    private const val WAIT_MS = 5_000L
    private const val CLOSE_MS = 1_000L
    private const val SCROLLS = 4

    /** [mode]'s name in the dock, when it is on the strip. */
    fun mode(device: UiDevice, mode: ShootingMode): UiObject2? = device.findObject(By.res("mode_" + mode.name.lowercase(Locale.ROOT)))

    /** Opens the Controls sheet and returns the control described by [description], scrolling to it if needed. */
    fun control(device: UiDevice, description: Pattern): UiObject2 {
        if (!device.hasObject(By.res("controls_sheet"))) {
            (device.wait(Until.findObject(By.res("quick_unfold")), WAIT_MS) ?: error("no controls button on the camera")).click()
            device.wait(Until.findObject(By.res("controls_sheet")), WAIT_MS) ?: error("the Controls sheet did not open")
            device.waitForIdle()
        }
        repeat(SCROLLS) {
            device.findObject(By.desc(description))?.let { return it }
            val x = device.displayWidth / 2
            device.swipe(x, device.displayHeight * 4 / 5, x, device.displayHeight / 2, 25)
            device.waitForIdle()
        }
        return device.findObject(By.desc(description)) ?: error("no control '$description' in the Controls sheet")
    }

    fun control(device: UiDevice, description: String): UiObject2 = control(device, Pattern.compile(Pattern.quote(description)))

    fun closeControls(device: UiDevice) {
        runCatching { device.findObject(By.res("controls_close"))?.click() }
        device.wait(Until.gone(By.res("controls_sheet")), WAIT_MS)
    }

    /**
     * Opens the presets page the way most people do, by tapping the preset's name over the
     * viewfinder; the Controls sheet's "Show presets" is the second way. On the tablet emulator the
     * sheet's control was not reached (Dec 30), while the name opened the page (V2PlusScreensTest).
     */
    fun openPresets(device: UiDevice) {
        if (device.hasObject(By.res("presets_screen"))) return
        device.findObject(By.res("preset_name"))?.let { name ->
            name.click()
            if (device.wait(Until.findObject(By.res("presets_screen")), WAIT_MS) != null) return
        }
        control(device, "Show presets").click()
        device.wait(Until.findObject(By.res("presets_screen")), WAIT_MS) ?: error("the presets page did not open")
    }

    /** Opens the presets page with its search field, holding [text]. */
    fun searchPresets(device: UiDevice, text: String) {
        openPresets(device)
        device.findObject(By.res("preset_search_open"))?.click()
        val field = device.wait(Until.findObject(By.res("preset_search")), WAIT_MS) ?: error("no search field")
        field.text = text
    }

    /** Closes the presets page: back leaves the keyboard, then the search, then the page. */
    fun closePresets(device: UiDevice) {
        repeat(3) {
            if (!device.hasObject(By.res("presets_screen"))) return
            device.pressBack()
            device.wait(Until.gone(By.res("presets_screen")), CLOSE_MS)
        }
    }

    /** [presetId]'s picture on the ring around the shutter, when it is one of those in sight. */
    fun orb(device: UiDevice, presetId: String): UiObject2? = device.findObject(By.res("orb_$presetId"))
}
