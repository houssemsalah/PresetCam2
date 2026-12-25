package com.presetcam.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences

/**
 * What every settings store does with a file it can't read (cut short by a full disk, a crash mid-write):
 * start again from the defaults instead of failing every read, which left the app unable to start.
 */
object StoreRecovery {
    fun handler(): ReplaceFileCorruptionHandler<Preferences> = ReplaceFileCorruptionHandler { emptyPreferences() }
}
