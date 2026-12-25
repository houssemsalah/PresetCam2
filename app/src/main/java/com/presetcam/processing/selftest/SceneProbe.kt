package com.presetcam.processing.selftest

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.presetcam.R
import com.presetcam.domain.scene.SceneLabelHit
import com.presetcam.domain.scene.SmartScene
import com.presetcam.domain.selftest.CaseOutcome
import com.presetcam.domain.selftest.Picture
import com.presetcam.domain.selftest.SmartCases
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/**
 * Runs the camera's own scene labeller (ML Kit, same floor as the camera) on sample photos with a
 * known scene and on ordinary scenes, and judges each with the app's own rules (R 1.23.9). The
 * pictures are scaled to the width the camera labels its preview at, so the labels match what the
 * viewfinder sees.
 */
internal class SceneProbe(private val context: Context) {

    private val labeler by lazy {
        ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(LABEL_FLOOR).build())
    }
    private var readings: List<SmartCases.Reading>? = null

    suspend fun run(positive: Boolean): CaseOutcome {
        val all = readings ?: withContext(Dispatchers.Default) {
            SmartCases.read(pictures(), ::label)
        }.also { readings = it }
        return SmartCases.accuracy(all, positive).copy(images = all.filter { it.item.positive == positive && !it.right }.map { it.item.picture })
    }

    private suspend fun pictures(): List<SmartCases.Labelled> = withContext(Dispatchers.IO) {
        val known = listOf(
            Triple(R.drawable.sample_dog, "dog", setOf(SmartScene.PET)),
            Triple(R.drawable.sample_food, "food", setOf(SmartScene.FOOD)),
            Triple(R.drawable.sample_dessert, "dessert", setOf(SmartScene.FOOD)),
            Triple(R.drawable.sample_lake, "lake", setOf(SmartScene.LANDSCAPE, SmartScene.SUNSET, SmartScene.SNOW_BEACH)),
            Triple(R.drawable.sample_peak, "mountain peak", setOf(SmartScene.LANDSCAPE, SmartScene.SNOW_BEACH, SmartScene.SUNSET)),
            Triple(R.drawable.sample_valley, "valley", setOf(SmartScene.LANDSCAPE, SmartScene.SUNSET)),
            Triple(R.drawable.sample_coast, "coast", setOf(SmartScene.LANDSCAPE, SmartScene.SNOW_BEACH, SmartScene.SUNSET)),
            Triple(R.drawable.sample_townhall, "town hall", setOf(SmartScene.BUILDING, SmartScene.LANDSCAPE)),
        ).mapNotNull { (id, what, scenes) -> drawable(id, what)?.let { SmartCases.Labelled(what.replace(' ', '_'), it, scenes, what) } }
        val cat = asset("chelsea.png")?.let { SmartCases.Labelled("cat", it, setOf(SmartScene.PET), "cat close up") }
        val ordinary = listOf(
            Triple(R.drawable.sample_car, "car in a street", setOf(SmartScene.BUILDING, SmartScene.LANDSCAPE)),
            Triple(R.drawable.sample_moto, "motorbike", setOf(SmartScene.BUILDING, SmartScene.LANDSCAPE)),
            Triple(R.drawable.sample_statue, "statue", setOf(SmartScene.BUILDING, SmartScene.LANDSCAPE)),
            Triple(R.drawable.sample_cactus, "cactus", setOf(SmartScene.LANDSCAPE)),
        ).mapNotNull { (id, what, scenes) -> drawable(id, what)?.let { SmartCases.Labelled(what.replace(' ', '_'), it, scenes, what, positive = false) } }
        val astronaut = asset("astronaut.png")?.let { SmartCases.Labelled("astronaut", it, emptySet(), "astronaut portrait", positive = false) }
        val coffee = asset("coffee.png")?.let { SmartCases.Labelled("coffee", it, setOf(SmartScene.FOOD), "cup of coffee", positive = false) }
        known + listOfNotNull(cat) + ordinary + listOfNotNull(astronaut, coffee) +
            SmartCases.ordinaryScenes(WIDTH, WIDTH * 4 / 3).map { SmartCases.Labelled(it.name, Picture(it.name, it.picture.px, it.picture.w, it.picture.h), emptySet(), it.description, positive = false) }
    }

    private fun drawable(id: Int, what: String): Picture? = runCatching {
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeResource(context.resources, id, opts)?.let { toPicture(what.replace(' ', '_'), it) }
    }.getOrNull()

    private fun asset(name: String): Picture? = runCatching {
        context.assets.open("selftest/$name").use { BitmapFactory.decodeStream(it) }?.let { toPicture(name.substringBefore('.'), it) }
    }.getOrNull()

    private fun toPicture(name: String, source: Bitmap): Picture {
        val h = (source.height.toLong() * WIDTH / source.width).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createScaledBitmap(source, WIDTH, h, true)
        val px = IntArray(WIDTH * h)
        bmp.getPixels(px, 0, WIDTH, 0, 0, WIDTH, h)
        return Picture(name, px, WIDTH, h)
    }

    private suspend fun label(p: Picture): List<SceneLabelHit> {
        val bmp = Bitmap.createBitmap(p.px, 0, p.w, p.w, p.h, Bitmap.Config.ARGB_8888)
        return suspendCancellableCoroutine { cont ->
            labeler.process(InputImage.fromBitmap(bmp, 0))
                .addOnSuccessListener { labels -> if (cont.isActive) cont.resume(labels.map { SceneLabelHit(it.text, it.confidence) }) }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
        }
    }

    private companion object {
        /** The width the camera labels the preview at (SmartCameraController.SCENE_WIDTH). */
        const val WIDTH = 320
        const val LABEL_FLOOR = 0.5f
    }
}
