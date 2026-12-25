package com.presetcam.ui.onboarding

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Its own small store, apart from the camera settings, so the tour flag never takes part in
 * settings backup, restore or reset: resetting the camera settings does not replay the tour.
 */
private val Context.onboardingStore: DataStore<Preferences> by preferencesDataStore(name = "onboarding", corruptionHandler = com.presetcam.data.StoreRecovery.handler())

/** The tour version the person has seen (0 = never). */
class FirstRunStore(context: Context) {
    private val store = context.applicationContext.onboardingStore

    val seenVersion: Flow<Int> = store.data.map { it[SEEN_VERSION] ?: 0 }

    suspend fun seenVersionNow(): Int = seenVersion.first()

    /** Called when the tour ends, finished or skipped: it is not shown again for this version. */
    suspend fun markSeen(version: Int = FirstRun.CURRENT_VERSION) {
        store.edit { it[SEEN_VERSION] = maxOf(it[SEEN_VERSION] ?: 0, version) }
    }

    private companion object {
        val SEEN_VERSION = intPreferencesKey("first_run_seen_version")
    }
}
