package com.presetcam.ai

import android.content.Context
import android.graphics.Bitmap
import com.presetcam.diagnostics.DiagnosticsLog
import com.presetcam.domain.ai.AcceptedModel
import com.presetcam.domain.ai.Backend
import com.presetcam.domain.ai.ModelTask
import com.presetcam.domain.image.Plane
import com.presetcam.domain.mask.Activation
import com.presetcam.domain.mask.InputPlan
import com.presetcam.domain.mask.LabelMaps
import com.presetcam.domain.mask.MaskRefine
import com.presetcam.domain.mask.Normalisation
import com.presetcam.domain.mask.ResizeMode
import com.presetcam.domain.mask.SegmentComposer
import com.presetcam.domain.mask.SegmentKind
import com.presetcam.domain.mask.SegmentationDecoder
import com.presetcam.domain.retouch.RgbImage
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Finds the editor's AI areas (Subject, Sky, People, Skin…) on the phone, like Lightroom's
 * Select Subject and Select Sky. Two small models, both Apache-2.0, listed in their own model
 * list (manifest-masks.json) and kept in their own folder:
 *
 * - People: MediaPipe Selfie Multiclass (256², 6 classes: background, hair, body skin, face skin,
 *   clothes, accessories).
 * - Scene: DeepLab v3 MobileNetV2 trained on ADE20K (513², 151 classes; only the groups the
 *   editor offers are kept, so the 151 class planes never sit in memory).
 *
 * Each map is computed once per photo at the model's size, then snapped to the photo's edges
 * with a guided filter at up to [GUIDE_LONG_SIDE] px, so hair and branches against the sky
 * follow the photo instead of the model's coarse grid.
 */
class SegmentationRunner(private val context: Context, private val diagnostics: DiagnosticsLog) {
    private val store = ModelStore(context, diagnostics, ModelStore.MASKS_MANIFEST_URL, "models-masks")
    private val gpuCache = File(context.noBackupFilesDir, "gpu-cache")
    private val lock = Mutex()

    private data class PhotoKey(val identity: Int, val generation: Int, val width: Int, val height: Int)

    private var key: PhotoKey? = null
    private var guide: RgbImage? = null
    private val raw = HashMap<SegmentKind, Plane>()
    private val refined = HashMap<SegmentKind, Plane>()
    private val ran = HashSet<ModelTask>()

    /** The size of the planes [planes] returns for [photo]. */
    fun guideSize(photo: Bitmap): Pair<Int, Int> {
        val s = minOf(1f, GUIDE_LONG_SIDE.toFloat() / max(photo.width, photo.height))
        return max(1, (photo.width * s).roundToInt()) to max(1, (photo.height * s).roundToInt())
    }

    /**
     * Makes sure the models [kinds] need are on the phone, downloading them (about 2 to 16 MB)
     * the first time. Returns null when ready, or why not.
     */
    suspend fun prepare(kinds: Collection<SegmentKind>, progress: (Float) -> Unit = {}): String? {
        val tasks = tasksFor(kinds)
        val list = when (val m = store.manifest(refresh = false)) {
            is ModelStore.ManifestResult.Ready -> m.check
            else -> (store.manifest(refresh = true) as? ModelStore.ManifestResult.Ready)?.check
                ?: return "The AI masks need a connection the first time"
        }
        tasks.forEachIndexed { i, task ->
            val model = list.accepted.firstOrNull { it.spec.task == task } ?: return "This mask isn't available yet"
            if (!store.isInstalled(model)) {
                runCatching {
                    store.download(model) { done, total -> if (total > 0) progress((i + done.toFloat() / total) / tasks.size) }
                }.onFailure {
                    diagnostics.warn(TAG, "Mask model download failed: ${it.message}")
                    return "Couldn't get the mask model: ${it.message ?: "no connection"}"
                }
            }
        }
        return null
    }

    /**
     * Drops what is kept for the last photo, so a short-lived bitmap (a face crop) that is then
     * recycled can never be mistaken for a later one of the same size.
     */
    suspend fun forget() = lock.withLock {
        key = null
        raw.clear()
        refined.clear()
        ran.clear()
        guide = null
    }

    /**
     * Probability maps (0..1) for [kinds] over the whole of [photo], at [guideSize]. Kinds whose
     * model isn't on the phone are left out, so the caller can say so.
     */
    suspend fun planes(photo: Bitmap, kinds: Collection<SegmentKind>): Map<SegmentKind, Plane> = lock.withLock {
        val k = PhotoKey(System.identityHashCode(photo), photo.generationId, photo.width, photo.height)
        if (k != key) {
            key = k
            raw.clear()
            refined.clear()
            ran.clear()
            guide = guideOf(photo)
        }
        val g = requireNotNull(guide)
        val out = LinkedHashMap<SegmentKind, Plane>()
        kinds.forEach { kind ->
            refined[kind]?.let { out[kind] = it; return@forEach }
            val coarse = coarse(kind, g) ?: return@forEach
            val plane = MaskRefine.refineSegmentation(coarse, g, adherence(kind))
            refined[kind] = plane
            out[kind] = plane
        }
        out
    }

    /** The model-size map for [kind], running the model it comes from when needed. */
    private suspend fun coarse(kind: SegmentKind, g: RgbImage): Plane? {
        when (kind) {
            in PEOPLE_KINDS -> run(ModelTask.SEGMENT_PEOPLE, g)
            in SCENE_KINDS -> run(ModelTask.SEGMENT_SCENE, g)
            SegmentKind.SUBJECT, SegmentKind.BACKGROUND -> {
                run(ModelTask.SEGMENT_PEOPLE, g)
                val people = raw[SegmentKind.PEOPLE]
                if (people == null || coverage(people) < MIN_PEOPLE) {
                    // No one in the photo: the subject is what isn't sky, ground, walls or scenery.
                    run(ModelTask.SEGMENT_SCENE, g)
                    raw[SCENE_SUBJECT]?.let { s ->
                        raw[SegmentKind.SUBJECT] = s
                        raw[SegmentKind.BACKGROUND] = Plane(s.width, s.height, FloatArray(s.values.size) { 1f - s.values[it] })
                    }
                }
            }
            else -> Unit
        }
        return raw[kind]
    }

    private suspend fun run(task: ModelTask, g: RgbImage) {
        if (!ran.add(task)) return
        val model = installed(task) ?: run {
            ran.remove(task)
            return
        }
        val started = System.nanoTime()
        runCatching {
            LiteRtSession(store.file(model), Backend.GPU, gpuCache, LiteRtSession.cacheKeyOf(model.spec.id, model.spec.version, model.spec.sha256)).use { session ->
                val (mh, mw) = session.inputShape[1] to session.inputShape[2]
                val outShape = session.outputShape
                val oh = outShape[1]
                val ow = outShape[2]
                val classes = outShape[3]
                val mode = if (task == ModelTask.SEGMENT_PEOPLE) ResizeMode.STRETCH else ResizeMode.LETTERBOX
                val plan = InputPlan(mw, mh, g.width, g.height, mode)
                val input = LiteRtSession.floatBuffer(mw * mh * 3)
                input.asFloatBuffer().put(plan.input(g, Normalisation.SIGNED))
                val output = LiteRtSession.floatBuffer(ow * oh * classes)
                session.run(input, output)
                output.rewind()
                if (task == ModelTask.SEGMENT_PEOPLE) {
                    val values = FloatArray(ow * oh * classes).also { output.asFloatBuffer().get(it) }
                    val planes = SegmentationDecoder.classes(values, ow, oh, classes, Activation.SOFTMAX)
                    SegmentComposer.compose(planes, LabelMaps.SELFIE_MULTICLASS).forEach { (kind, p) -> if (kind in PEOPLE_KINDS) raw[kind] = plan.photoPart(p) }
                } else {
                    decodeScene(output, ow, oh, classes).forEach { (kind, p) -> raw[kind] = plan.photoPart(p) }
                }
            }
            diagnostics.event(TAG, "${task.label} in ${(System.nanoTime() - started) / 1_000_000} ms")
        }.onFailure {
            diagnostics.event(TAG, "${task.label} failed", it)
        }
    }

    /**
     * Softmax over ADE20K's 151 classes per pixel, summed into the editor's groups, straight from
     * the output buffer (39 M floats) so no per-class planes are made.
     */
    private fun decodeScene(output: ByteBuffer, w: Int, h: Int, classes: Int): Map<SegmentKind, Plane> {
        val groups = SCENE_GROUPS.keys.toList()
        val groupOf = IntArray(classes) { -1 }
        SCENE_GROUPS.values.forEachIndexed { g, ids -> ids.filter { it < classes }.forEach { groupOf[it] = g } }
        val indoor = groups.size
        INDOOR_SCENERY.filter { it < classes }.forEach { groupOf[it] = indoor }
        val n = w * h
        val sums = Array(groups.size + 1) { FloatArray(n) }
        val f = output.asFloatBuffer()
        val logits = FloatArray(classes)
        for (i in 0 until n) {
            f.get(logits)
            var m = Float.NEGATIVE_INFINITY
            for (c in 0 until classes) if (logits[c] > m) m = logits[c]
            var total = 0f
            for (c in 0 until classes) {
                val e = exp(logits[c] - m)
                total += e
                val gi = groupOf[c]
                if (gi >= 0) sums[gi][i] += e
            }
            val inv = 1f / total
            for (gi in sums.indices) sums[gi][i] *= inv
        }
        val out = LinkedHashMap<SegmentKind, Plane>()
        groups.forEachIndexed { gi, kind -> out[kind] = Plane(w, h, sums[gi]) }
        // Subject without people: everything that isn't sky, ground, scenery, walls or floors.
        out[SCENE_SUBJECT] = Plane(w, h, FloatArray(n) { i ->
            var s = 0f
            for (p in sums) s += p[i]
            (1f - s).coerceIn(0f, 1f)
        })
        return out
    }

    private suspend fun installed(task: ModelTask): AcceptedModel? {
        val list = (store.manifest(refresh = false) as? ModelStore.ManifestResult.Ready)?.check ?: return null
        return list.accepted.firstOrNull { it.spec.task == task && store.isInstalled(it) }
    }

    private fun guideOf(photo: Bitmap): RgbImage {
        val (w, h) = guideSize(photo)
        val small = if (w == photo.width && h == photo.height) photo else Bitmap.createScaledBitmap(photo, w, h, true)
        val px = IntArray(w * h)
        small.getPixels(px, 0, w, 0, 0, w, h)
        if (small !== photo) small.recycle()
        return RgbImage(
            Plane(w, h, FloatArray(px.size) { ((px[it] shr 16) and 0xFF) / 255f }),
            Plane(w, h, FloatArray(px.size) { ((px[it] shr 8) and 0xFF) / 255f }),
            Plane(w, h, FloatArray(px.size) { (px[it] and 0xFF) / 255f }),
        )
    }

    private fun coverage(p: Plane): Float = p.values.average().toFloat()

    private fun adherence(kind: SegmentKind): Float = when (kind) {
        SegmentKind.HAIR -> 0.85f
        SegmentKind.SKY, SegmentKind.VEGETATION -> 0.75f
        else -> 0.6f
    }

    companion object {
        private const val TAG = "Masks"
        const val GUIDE_LONG_SIDE: Int = 1024
        private const val MIN_PEOPLE = 0.02f

        /** Internal key for the scene model's "not scenery" map, used for Subject when no one is in the photo. */
        private val SCENE_SUBJECT = SegmentKind.OBJECT

        private val PEOPLE_KINDS = setOf(
            SegmentKind.PEOPLE, SegmentKind.HAIR, SegmentKind.FACE_SKIN, SegmentKind.BODY_SKIN,
            SegmentKind.CLOTHES, SegmentKind.ACCESSORIES,
        )
        private val SCENE_KINDS = setOf(
            SegmentKind.SKY, SegmentKind.VEGETATION, SegmentKind.WATER, SegmentKind.MOUNTAINS,
            SegmentKind.ARCHITECTURE, SegmentKind.GROUND,
        )

        /** ADE20K groups (index 0 is "other"); walls, floors and ceilings count as scenery for Subject. */
        private val SCENE_GROUPS: Map<SegmentKind, Set<Int>> = LabelMaps.ADE20K.kinds.filterKeys { it in SCENE_KINDS }

        /** "Other", wall, floor and ceiling: scenery for Subject, but no area of their own. */
        private val INDOOR_SCENERY = setOf(0, 1, 4, 6)

        fun tasksFor(kinds: Collection<SegmentKind>): List<ModelTask> = buildList {
            if (kinds.any { it in PEOPLE_KINDS || it == SegmentKind.SUBJECT || it == SegmentKind.BACKGROUND }) add(ModelTask.SEGMENT_PEOPLE)
            if (kinds.any { it in SCENE_KINDS || it == SegmentKind.SUBJECT || it == SegmentKind.BACKGROUND }) add(ModelTask.SEGMENT_SCENE)
        }
    }
}
