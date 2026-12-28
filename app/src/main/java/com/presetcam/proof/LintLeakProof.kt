package com.presetcam.proof

import android.app.Activity

/** Proof only (never merged): an Activity in a static field, which lint must reject. */
object LintLeakProof {
    var screen: Activity? = null
}
