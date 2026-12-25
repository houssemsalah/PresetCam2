package com.presetcam.processing

import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SingleColorLut
import com.presetcam.domain.videoedit.QuickVideoEdit
import com.presetcam.domain.videoedit.VideoFinish
import com.presetcam.domain.videoedit.VideoGrade
import com.presetcam.domain.videoedit.VideoGradeBaker

/**
 * The picture side of a [QuickVideoEdit] as Media3 effects (R 1.23.15). The editor's preview and
 * the saved video use the same list, so what plays in the editor is what gets saved.
 */
@OptIn(UnstableApi::class)
object VideoEffects {
    /**
     * Rotation, then the crop to the chosen shape, then the grade as a 3D LUT, then the Detail tools
     * (sharpen, vignette, grain; [VideoFinishEffect]) on the final frame. [cube] is the baked
     * grade ([VideoGradeBaker.cube]); pass null for none. [withGrade] false leaves the grade out
     * (an HDR video's preview, which Media3's LUT can't draw).
     */
    fun of(edit: QuickVideoEdit, cube: Array<Array<IntArray>>?, withGrade: Boolean = true): List<Effect> = buildList {
        if (edit.rotation != 0) {
            // Media3 turns counter-clockwise; the editor's rotation is clockwise.
            add(ScaleAndRotateTransformation.Builder().setRotationDegrees((360 - edit.rotation).toFloat()).build())
        }
        edit.aspect.ratio?.let { add(Presentation.createForAspectRatio(it, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)) }
        if (withGrade && cube != null) add(SingleColorLut.createFromCube(cube))
        val finish = VideoFinish.uniforms(edit.grade)
        if (withGrade && finish.active) add(VideoFinishEffect(finish))
    }

    /** The grade's LUT, or null when it changes nothing. Bakes on the calling thread (tens of ms). */
    fun cube(grade: VideoGrade): Array<Array<IntArray>>? = if (grade.lutIdentity) null else VideoGradeBaker.cube(grade)
}
