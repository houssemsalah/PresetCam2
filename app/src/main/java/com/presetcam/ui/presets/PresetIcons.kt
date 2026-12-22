package com.presetcam.ui.presets

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.AcUnit
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Brightness6
import androidx.compose.material.icons.outlined.CameraFront
import androidx.compose.material.icons.outlined.CameraRoll
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FilterBAndW
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Flare
import androidx.compose.material.icons.outlined.HdrOn
import androidx.compose.material.icons.outlined.Landscape
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocationCity
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Portrait
import androidx.compose.material.icons.outlined.RawOn
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.SlowMotionVideo
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoCameraFront
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.WbTwilight
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.ui.graphics.vector.ImageVector
import com.presetcam.domain.CameraFacing
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.CaptureMode
import com.presetcam.domain.LookGroup
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.domain.PresetIds
import com.presetcam.domain.stack.MultiFrame

/**
 * Icons that say at a glance what a preset is for (UX analysis §B3). A built-in gets its own
 * icon; any other preset gets its group's icon, refined by what it records (RAW, slow motion,
 * selfie). All from material-icons-extended, which the app already ships.
 */
object PresetIcons {

    private val BY_ID: Map<String, ImageVector> = mapOf(
        "builtin.daily" to Icons.Outlined.PhotoCamera,
        "builtin.smart_photo" to Icons.Outlined.AutoAwesome,
        "builtin.daylight_raw" to Icons.Outlined.RawOn,
        "builtin.tripod_night_raw" to Icons.Outlined.RawOn,
        "builtin.portrait_3x" to Icons.Outlined.Portrait,
        "builtin.portrait_natural" to Icons.Outlined.Portrait,
        "builtin.beauty_portrait" to Icons.Outlined.Face,
        "builtin.backlit_portrait" to Icons.Outlined.Brightness6,
        "builtin.night" to Icons.Outlined.NightsStay,
        "builtin.night_stack" to Icons.Outlined.Layers,
        "builtin.moon" to Icons.Outlined.DarkMode,
        "builtin.night_city" to Icons.Outlined.LocationCity,
        "builtin.concert" to Icons.Outlined.MusicNote,
        "builtin.landscape" to Icons.Outlined.Landscape,
        "builtin.golden_hour" to Icons.Outlined.WbTwilight,
        "builtin.architecture" to Icons.Outlined.Apartment,
        "builtin.snow_beach" to Icons.Outlined.AcUnit,
        "builtin.action" to Icons.AutoMirrored.Outlined.DirectionsRun,
        "builtin.kids_pets" to Icons.Outlined.Pets,
        "builtin.zoom_5x" to Icons.Outlined.ZoomIn,
        "builtin.sport_5x" to Icons.Outlined.ZoomIn,
        "builtin.slow_mo_120" to Icons.Outlined.SlowMotionVideo,
        "builtin.slow_mo_240" to Icons.Outlined.SlowMotionVideo,
        "builtin.smooth_60" to Icons.Outlined.Speed,
        "builtin.food" to Icons.Outlined.Restaurant,
        "builtin.macro" to Icons.Outlined.FilterVintage,
        "builtin.film_400" to Icons.Outlined.CameraRoll,
        "builtin.mono_street" to Icons.Outlined.FilterBAndW,
        "builtin.selfie_mono" to Icons.Outlined.FilterBAndW,
        "builtin.cinematic_mono" to Icons.Outlined.FilterBAndW,
        "builtin.street_zone" to Icons.AutoMirrored.Outlined.DirectionsWalk,
        "builtin.vivid" to Icons.Outlined.Palette,
        "builtin.vivid_everyday" to Icons.Outlined.Palette,
        PresetIds.VIDEO_4K30 to Icons.Outlined.Videocam,
        "builtin.reels" to Icons.Outlined.SmartDisplay,
        "builtin.vlog_selfie" to Icons.Outlined.VideoCameraFront,
        "builtin.vlog_walk" to Icons.Outlined.VideoCameraFront,
        "builtin.hdr_60" to Icons.Outlined.HdrOn,
        "builtin.hdr_merge" to Icons.Outlined.HdrOn,
    )

    /** The icon of one preset. */
    fun of(preset: CameraPreset): ImageVector {
        BY_ID[preset.id]?.let { return it }
        val group = PresetGroups.groupOf(preset)
        return when {
            group == PresetGroup.MINE && preset.photoFormat.includesRaw && preset.mode == CaptureMode.PHOTO -> Icons.Outlined.RawOn
            preset.mode == CaptureMode.VIDEO && preset.video.fps > SLOW_MOTION_FPS -> Icons.Outlined.SlowMotionVideo
            preset.facing == CameraFacing.FRONT && group in SELFIE_FALLBACK_GROUPS -> Icons.Outlined.CameraFront
            preset.mode == CaptureMode.PHOTO && preset.multiFrame == MultiFrame.NIGHT -> Icons.Outlined.Layers
            else -> of(group)
        }
    }

    /** The icon of a group (tabs, headers, and presets without their own). */
    fun of(group: PresetGroup): ImageVector = when (group) {
        PresetGroup.EVERYDAY -> Icons.Outlined.PhotoCamera
        PresetGroup.PORTRAIT -> Icons.Outlined.Portrait
        PresetGroup.NIGHT -> Icons.Outlined.NightsStay
        PresetGroup.LANDSCAPE -> Icons.Outlined.Landscape
        PresetGroup.ACTION -> Icons.AutoMirrored.Outlined.DirectionsRun
        PresetGroup.FOOD_CLOSEUP -> Icons.Outlined.Restaurant
        PresetGroup.COLOUR_FILM -> Icons.Outlined.CameraRoll
        PresetGroup.CINEMATIC -> Icons.Outlined.Movie
        PresetGroup.SOCIAL -> Icons.Outlined.SmartDisplay
        PresetGroup.HDR -> Icons.Outlined.HdrOn
        PresetGroup.MINE -> Icons.Outlined.Person
    }

    /** Icon for an imported preset in lists that know where it came from. */
    val Imported: ImageVector get() = Icons.Outlined.FileDownload

    /** The icon of a look group. */
    fun of(group: LookGroup): ImageVector = when (group) {
        LookGroup.NATURAL -> Icons.Outlined.WbSunny
        LookGroup.VIVID -> Icons.Outlined.Palette
        LookGroup.WARM -> Icons.Outlined.Flare
        LookGroup.SOFT -> Icons.Outlined.BlurOn
        LookGroup.CINEMATIC -> Icons.Outlined.Movie
        LookGroup.BW -> Icons.Outlined.FilterBAndW
        LookGroup.PRO -> Icons.Outlined.Tune
    }

    private const val SLOW_MOTION_FPS = 60
    private val SELFIE_FALLBACK_GROUPS = setOf(PresetGroup.EVERYDAY, PresetGroup.PORTRAIT, PresetGroup.MINE)
}
