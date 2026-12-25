package com.presetcam.ui.halo

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.scale
import com.presetcam.R
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.Look
import com.presetcam.domain.PresetGroup
import com.presetcam.domain.PresetGroups
import com.presetcam.domain.PresetIds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The photo that stands for each preset: a night bridge for Night city, a plate for Food. Every
 * photo is shown through the preset's own look, so its picture says both what the preset is for
 * and what it does. Credits: res/raw/third_party_notices.txt.
 */
internal object PresetSamples {
    private val OWN: Map<String, Int> = mapOf(
        "builtin.original" to R.drawable.sample_meadow,
        "builtin.daily" to R.drawable.sample_valley,
        "builtin.daylight_raw" to R.drawable.sample_cactus,
        "builtin.action" to R.drawable.sample_car,
        "builtin.smart_photo" to R.drawable.sample_coast,
        "builtin.golden_hour" to R.drawable.sample_tent,
        "builtin.landscape" to R.drawable.sample_lake,
        "builtin.architecture" to R.drawable.sample_townhall,
        "builtin.food" to R.drawable.sample_food,
        "builtin.macro" to R.drawable.sample_flower,
        "builtin.kids_pets" to R.drawable.sample_dog,
        "builtin.night" to R.drawable.sample_street,
        "builtin.night_city" to R.drawable.sample_city,
        "builtin.night_stack" to R.drawable.sample_street,
        "builtin.tripod_night_raw" to R.drawable.sample_city,
        "builtin.moon" to R.drawable.sample_embers,
        "builtin.concert" to R.drawable.sample_jelly,
        "builtin.mono_street" to R.drawable.sample_arch,
        "builtin.street_zone" to R.drawable.sample_townhall,
        "builtin.film_400" to R.drawable.sample_moto,
        "builtin.cinematic_film" to R.drawable.sample_road,
        "builtin.cinematic_night" to R.drawable.sample_times,
        "builtin.cinematic_24" to R.drawable.sample_dunes,
        "builtin.cinematic_flat" to R.drawable.sample_autumn,
        "builtin.cinematic_mono" to R.drawable.sample_statue,
        "builtin.portrait_3x" to R.drawable.sample_walk,
        "builtin.portrait_natural" to R.drawable.sample_statue,
        "builtin.beauty_portrait" to R.drawable.sample_flower,
        "builtin.backlit_portrait" to R.drawable.sample_silhouette,
        "builtin.zoom_5x" to R.drawable.sample_peak,
        "builtin.sport_5x" to R.drawable.sample_stadium,
        "builtin.slow_mo_120" to R.drawable.sample_dog,
        "builtin.slow_mo_240" to R.drawable.sample_coaster,
        "builtin.smooth_60" to R.drawable.sample_car,
        "builtin.snow_beach" to R.drawable.sample_dunes,
        "builtin.true_tone" to R.drawable.sample_gourds,
        "builtin.vivid" to R.drawable.sample_anemone,
        "builtin.vivid_everyday" to R.drawable.sample_autumn,
        "builtin.muted" to R.drawable.sample_wheat,
        "builtin.hdr_60" to R.drawable.sample_embers,
        "builtin.hdr_merge" to R.drawable.sample_peak,
        "builtin.reels" to R.drawable.sample_dessert,
        "builtin.vlog_walk" to R.drawable.sample_road,
        "builtin.vlog_selfie" to R.drawable.sample_coast,
        "builtin.selfie_natural" to R.drawable.sample_meadow,
        "builtin.selfie_portrait" to R.drawable.sample_walk,
        "builtin.selfie_beauty" to R.drawable.sample_flower,
        "builtin.selfie_night" to R.drawable.sample_silhouette,
        "builtin.selfie_mono" to R.drawable.sample_statue,
        "builtin.selfie_bright" to R.drawable.sample_wheat,
        "builtin.selfie_warm" to R.drawable.sample_tent,
        PresetIds.VIDEO_4K30 to R.drawable.sample_valley,
    )

    /** The presets with a photo of their own; the rest take their group's. */
    val named: Set<String> get() = OWN.keys

    @DrawableRes
    fun of(preset: CameraPreset): Int = OWN[preset.id] ?: when (PresetGroups.groupOf(preset)) {
        PresetGroup.EVERYDAY -> R.drawable.sample_valley
        PresetGroup.PORTRAIT -> R.drawable.sample_walk
        PresetGroup.NIGHT -> R.drawable.sample_city
        PresetGroup.LANDSCAPE -> R.drawable.sample_lake
        PresetGroup.ACTION -> R.drawable.sample_dog
        PresetGroup.FOOD_CLOSEUP -> R.drawable.sample_food
        PresetGroup.COLOUR_FILM -> R.drawable.sample_moto
        PresetGroup.CINEMATIC -> R.drawable.sample_road
        PresetGroup.SOCIAL -> R.drawable.sample_dessert
        PresetGroup.HDR -> R.drawable.sample_peak
        PresetGroup.MINE -> R.drawable.sample_flower
    }

    private data class Key(@param:DrawableRes val photo: Int, val look: Look, val filter: FilterSettings, val width: Int)

    private val made = object : LruCache<Key, ImageBitmap>(CACHE_KB) {
        override fun sizeOf(key: Key, value: ImageBitmap): Int = value.width * value.height * BYTES_PER_PIXEL / BYTES_PER_KB
    }

    private fun key(preset: CameraPreset, width: Int) = Key(of(preset), preset.look, preset.filter, width)

    /** The picture if it was already made, so a screen that opens again starts complete. */
    fun ready(preset: CameraPreset, width: Int): ImageBitmap? = made.get(key(preset, width))

    /** [preset]'s photo through its look, [width] pixels wide (3:4). */
    suspend fun picture(context: Context, preset: CameraPreset, width: Int): ImageBitmap {
        val key = key(preset, width)
        made.get(key)?.let { return it }
        val image = PresetPicture.render(photo(context, key.photo, width), preset).asImageBitmap()
        made.put(key, image)
        return image
    }

    private val plain = object : LruCache<Pair<Int, Int>, ImageBitmap>(PLAIN_CACHE_KB) {
        override fun sizeOf(key: Pair<Int, Int>, value: ImageBitmap): Int = value.width * value.height * BYTES_PER_PIXEL / BYTES_PER_KB
    }

    /**
     * [preset]'s photo as it is, shown while its look is being drawn, so a card never sits empty:
     * decoding is quick, the look takes longer on a slow phone.
     */
    suspend fun plainPicture(context: Context, preset: CameraPreset, width: Int): ImageBitmap {
        val key = of(preset) to width
        plain.get(key)?.let { return it }
        val image = photo(context, key.first, width).asImageBitmap()
        plain.put(key, image)
        return image
    }

    /** One of the sample photos as it is, [width] pixels wide. */
    suspend fun photo(context: Context, @DrawableRes id: Int, width: Int): Bitmap = withContext(Dispatchers.IO) {
        val full = BitmapFactory.decodeResource(context.resources, id, BitmapFactory.Options().apply { inScaled = false })
        if (full.width <= width) full else full.scale(width, full.height * width / full.width)
    }

    /** The ring's circles. */
    const val ORB_WIDTH = 168

    /** The cards of the presets page; the photos' own size. */
    const val CARD_WIDTH = 384

    private const val CACHE_KB = 32 * 1024
    private const val PLAIN_CACHE_KB = 12 * 1024
    private const val BYTES_PER_PIXEL = 4
    private const val BYTES_PER_KB = 1024
}

/** [preset]'s picture, or null while it is being made. */
@Composable
internal fun rememberPresetPicture(preset: CameraPreset, width: Int = PresetSamples.CARD_WIDTH): ImageBitmap? {
    val context = LocalContext.current
    val picture by produceState(PresetSamples.ready(preset, width), preset.id, preset.look, preset.filter, width) {
        if (value == null) value = PresetSamples.plainPicture(context, preset, width)
        value = PresetSamples.picture(context, preset, width)
    }
    return picture
}
