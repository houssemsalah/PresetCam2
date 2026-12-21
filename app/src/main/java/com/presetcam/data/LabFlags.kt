package com.presetcam.data

import android.content.Context
import androidx.core.content.edit

/**
 * Switches for new algorithms that stay opt-in until they beat the existing path in a side-by-side
 * comparison on real photos (spec §19 rule 7). Plain SharedPreferences, so they are not part of
 * the config or extract formats.
 */
class LabFlags(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("presetcam_lab", Context.MODE_PRIVATE)

    /** Open DNGs in the editor with PresetCam's own RAW developer instead of the phone's decoder (spec B-08). */
    var ownRawDeveloper: Boolean
        get() = prefs.getBoolean(KEY_OWN_RAW, false)
        set(value) = prefs.edit { putBoolean(KEY_OWN_RAW, value) }

    private companion object {
        const val KEY_OWN_RAW = "own_raw_developer"
    }
}
