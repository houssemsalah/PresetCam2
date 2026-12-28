package com.presetcam.uitest

import android.app.Activity
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.presetcam.MainActivity
import leakcanary.DetectLeaksAfterTestSuccess
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Proof only (never merged): keeps the closed camera screen in a static field, so LeakCanary must fail this test. */
@RunWith(AndroidJUnit4::class)
class LeakProofTest {
    @get:Rule(order = Int.MIN_VALUE)
    val leaks = DetectLeaksAfterTestSuccess()

    @Test
    fun closedScreenKeptInStaticField() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { kept = it }
        }
    }

    companion object {
        var kept: Activity? = null
    }
}
