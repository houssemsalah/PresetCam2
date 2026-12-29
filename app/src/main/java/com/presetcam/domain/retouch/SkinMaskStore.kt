package com.presetcam.domain.retouch

import com.presetcam.domain.image.Plane
import kotlin.math.max
import kotlin.math.min

/**
 * The face and body skin masks of one photo, kept for the whole editing session so the skin model
 * runs once per face and not on every slider move (Contour now; the live Beauty preview can read
 * the same masks, so preview and saved use one skin).
 *
 * Each face's masks come from a run of the model on that face's own crop of the unedited photo
 * and are kept at crop size, in photo coordinates. Where two faces' crops overlap, [skinFor] takes
 * the larger of the two masks at each pixel, never their sum, so a group photo's shared cheek is
 * not counted twice.
 *
 * The store holds the masks of [capacity] photos (the preview size and the full size of the same
 * photo are two), dropping the one used longest ago.
 */
class SkinMaskStore(private val capacity: Int = 2) {
    /** A crop of the photo, in pixels of the photo the masks were made at. */
    data class Crop(val left: Int, val top: Int, val width: Int, val height: Int) {
        val right: Int get() = left + width
        val bottom: Int get() = top + height
    }

    /** One face's masks: [face], [body] and [hair] cover [crop] at their own size. */
    class Entry(val crop: Crop, val face: Plane, val body: Plane?, val hair: Plane? = null)

    /** Face skin, body skin and hair for one crop, at the crop's size. */
    data class Skin(val face: Plane, val body: Plane?, val hair: Plane? = null)

    private class Photo(val key: Any, val width: Int, val height: Int) {
        val faces = LinkedHashMap<Crop, Entry?>()
    }

    private val photos = ArrayList<Photo>()

    /** Model runs since the store was made, for tests and the gate's timing line. */
    var runs: Int = 0
        private set

    private fun photo(key: Any, width: Int, height: Int): Photo {
        val i = photos.indexOfFirst { it.key == key && it.width == width && it.height == height }
        val p = if (i >= 0) photos.removeAt(i) else Photo(key, width, height)
        photos.add(p)
        while (photos.size > capacity) photos.removeAt(0)
        return p
    }

    /**
     * Makes sure every crop in [crops] of the photo [key] (sized [width] by [height]) has its masks,
     * running [run] only for a crop not seen before. [run] returns null when the model can't run;
     * that answer is kept too, so a phone without the model isn't asked again on every move.
     */
    suspend fun ensure(key: Any, width: Int, height: Int, crops: List<Crop>, run: suspend (Crop) -> Entry?) {
        val p = photo(key, width, height)
        for (c in crops) {
            if (p.faces.containsKey(c)) continue
            runs++
            p.faces[c] = run(c)
        }
    }

    /**
     * The skin of the photo [key] over [target] (in that photo's pixels), resampled to
     * [outWidth] by [outHeight]: the largest mask value of every stored face crop that covers each
     * pixel, 0 where none does. Null when no stored crop overlaps [target] or none has a mask.
     */
    fun skinFor(key: Any, width: Int, height: Int, target: Crop, outWidth: Int = target.width, outHeight: Int = target.height): Skin? {
        val p = photos.firstOrNull { it.key == key && it.width == width && it.height == height } ?: return null
        val hits = p.faces.values.filterNotNull().filter { overlaps(it.crop, target) }
        if (hits.isEmpty()) return null
        val n = outWidth * outHeight
        val face = FloatArray(n)
        val body = if (hits.any { it.body != null }) FloatArray(n) else null
        val hair = if (hits.any { it.hair != null }) FloatArray(n) else null
        val sx = target.width.toFloat() / outWidth
        val sy = target.height.toFloat() / outHeight
        for (e in hits) {
            val ex = e.face.width.toFloat() / e.crop.width
            val ey = e.face.height.toFloat() / e.crop.height
            val x0 = max(0, ((e.crop.left - target.left) / sx).toInt())
            val x1 = min(outWidth, ((e.crop.right - target.left) / sx).toInt() + 1)
            val y0 = max(0, ((e.crop.top - target.top) / sy).toInt())
            val y1 = min(outHeight, ((e.crop.bottom - target.top) / sy).toInt() + 1)
            for (y in y0 until y1) {
                val py = target.top + (y + 0.5f) * sy
                if (py < e.crop.top || py >= e.crop.bottom) continue
                val my = (py - e.crop.top) * ey - 0.5f
                for (x in x0 until x1) {
                    val px = target.left + (x + 0.5f) * sx
                    if (px < e.crop.left || px >= e.crop.right) continue
                    val mx = (px - e.crop.left) * ex - 0.5f
                    val i = y * outWidth + x
                    face[i] = max(face[i], e.face.sample(mx, my))
                    if (body != null && e.body != null) body[i] = max(body[i], e.body.sample(mx, my))
                    if (hair != null && e.hair != null) hair[i] = max(hair[i], e.hair.sample(mx, my))
                }
            }
        }
        return Skin(Plane(outWidth, outHeight, face), body?.let { Plane(outWidth, outHeight, it) }, hair?.let { Plane(outWidth, outHeight, it) })
    }

    /**
     * Dehaze's skin guard for the photo [key] (sized [width] by [height]): face and body skin of
     * every stored face crop over the whole photo, at [GUARD_LONG] cells on its long side (cell
     * centres at ((i + 0.5) / cells) of the photo, as [com.presetcam.domain.develop.DevelopAnalysis.skinGuard]
     * reads it). It is feathered inwards: the mask softened over [GUARD_FEATHER] cells, then held
     * to the mask grown by one cell, so the ramp lies on the skin and the hazy background next to a
     * cheek gets no ring of held-back Dehaze. Null when no crop has a mask.
     */
    fun guardFor(key: Any, width: Int, height: Int): Plane? {
        val long = max(width, height)
        val gw = max(1, (GUARD_LONG.toLong() * width / long).toInt())
        val gh = max(1, (GUARD_LONG.toLong() * height / long).toInt())
        val skin = skinFor(key, width, height, Crop(0, 0, width, height), gw, gh) ?: return null
        val raw = Plane(gw, gh, FloatArray(gw * gh) { i -> max(skin.face.values[i], skin.body?.values?.get(i) ?: 0f).coerceIn(0f, 1f) })
        if (raw.values.all { it <= 0f }) return null
        val soft = com.presetcam.domain.image.Raster.softBlur(raw, GUARD_FEATHER)
        val grown = com.presetcam.domain.image.Raster.maxFilter(raw, 1)
        return Plane(gw, gh, FloatArray(gw * gh) { i -> min(soft.values[i], grown.values[i]) })
    }

    fun clear() {
        photos.clear()
    }

    companion object {
        /** Cells on the long side of Dehaze's skin guard. */
        const val GUARD_LONG: Int = 320

        /** The guard's inward feather, in cells (each pass of the soft blur). */
        const val GUARD_FEATHER: Int = 3
    }

    private fun overlaps(a: Crop, b: Crop): Boolean = a.left < b.right && b.left < a.right && a.top < b.bottom && b.top < a.bottom
}
