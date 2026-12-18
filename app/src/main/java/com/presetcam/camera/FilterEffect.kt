package com.presetcam.camera

import androidx.camera.core.CameraEffect
import androidx.core.util.Consumer
import com.presetcam.processing.FilterSurfaceProcessor

/**
 * Plugs [FilterSurfaceProcessor] into CameraX. [targets] is [CameraEffect.PREVIEW] for photo
 * sessions (photos are filtered after capture, see PhotoFilter) and
 * [CameraEffect.PREVIEW] | [CameraEffect.VIDEO_CAPTURE] for video sessions.
 */
class FilterEffect(targets: Int, processor: FilterSurfaceProcessor, onError: Consumer<Throwable>) :
    CameraEffect(targets, processor.executor, processor, onError)
