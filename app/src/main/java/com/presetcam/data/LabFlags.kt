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

    /** Open DNGs in the editor with PresetCam's own RAW developer (on by default; the phone's decoder is the fallback, spec B-08). */
    var ownRawDeveloper: Boolean
        get() = prefs.getBoolean(KEY_OWN_RAW, true)
        set(value) = prefs.edit { putBoolean(KEY_OWN_RAW, value) }

    /** Smart photo merges its burst by multi-frame super-resolution (spec B-29), only on a lens that passed the chart test (IQ3). */
    var superResolution: Boolean
        get() = prefs.getBoolean(KEY_SUPER_RES, false)
        set(value) = prefs.edit { putBoolean(KEY_SUPER_RES, value) }

    /** Night RAW bursts keep every frame's DNG in Pictures/PresetCam/Bursts (spec B-36). */
    var keepRawBursts: Boolean
        get() = prefs.getBoolean(KEY_KEEP_BURSTS, false)
        set(value) = prefs.edit { putBoolean(KEY_KEEP_BURSTS, value) }

    private companion object {
        const val KEY_OWN_RAW = "own_raw_developer"
        const val KEY_SUPER_RES = "super_resolution"
        const val KEY_KEEP_BURSTS = "keep_raw_bursts"
    }
}
