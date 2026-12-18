package com.presetcam.domain

import com.presetcam.domain.settings.AssistantSettings

/** The planner's view of the global settings, plus the live camera state the engine observed. */
fun AssistantSettings.planContext(closeUp: Boolean = false, oisActiveLensIds: Set<String> = emptySet()): PlanContext =
    PlanContext(
        autoLensSwitching = autoLensSwitching,
        ultraHdrWanted = autoHdr,
        ultraHdrPriority = ultraHdrPriority,
        hdrVideo = hdrVideo,
        stabilization = videoStabilization,
        protectSkin = protectSkinTones,
        closeUp = closeUp && focusEnhancer,
        oisActiveLensIds = oisActiveLensIds,
        gradeVendorPhotos = gradeVendorPhotos,
        looksKeepUltraHdr = looksKeepUltraHdr,
    )
