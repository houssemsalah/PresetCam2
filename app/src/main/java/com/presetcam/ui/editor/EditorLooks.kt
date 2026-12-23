package com.presetcam.ui.editor

import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import com.presetcam.domain.LookGroup
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.pointerInput
import com.presetcam.domain.FilterSettings
import com.presetcam.domain.GradeCpu
import com.presetcam.domain.GradeParams
import com.presetcam.domain.Look
import com.presetcam.domain.look.LookLuts
import com.presetcam.domain.presetimport.CubeLut
import com.presetcam.domain.presetimport.UserStyle
import com.presetcam.processing.WorkingGamut
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * A look on an edited photo: which one, and how strongly. [strength] is 0..1 (0–100 %): in the
 * editor a look can only be taken down from the designed look, never pushed past it (UX analysis
 * §B8, the same rule as the gallery's intensity slider).
 */
@Immutable
data class LookChoice(
    val look: Look = Look.NONE,
    val strength: Float = EditorLookMath.FULL,
    /**
     * An imported .cube style in the look's place (R-053): its style id and name, and its table
     * once loaded. [look] is [Look.NONE] while it is set.
     */
    val lutId: String? = null,
    val lutName: String? = null,
    val lut: CubeLut? = null,
) {
    /** True when the photo is changed by the look at all. */
    val active: Boolean get() = (lut != null || EditorLookMath.changes(look)) && EditorLookMath.clamp(strength) > 0f

    /** What is drawn, at full strength: the key for the overlay, which applies strength as alpha. */
    val atFull: LookChoice get() = copy(strength = EditorLookMath.FULL)

    /** The same choice with its strength in range. */
    fun clamped(): LookChoice = copy(strength = EditorLookMath.clamp(strength))
}

/** Pure rules of the editor's Looks tab, unit tested. */
object EditorLookMath {
    const val FULL: Float = 1f

    /** 0..1; anything else (NaN included) is brought back into range, NaN to full. */
    fun clamp(value: Float): Float = if (value.isNaN()) FULL else value.coerceIn(0f, FULL)

    /** Whole percent, as the label and TalkBack say it. */
    fun percent(strength: Float): Int = (clamp(strength) * 100f).roundToInt()

    /** "Warm film 60 %", or "Warm film" at full; the history label and the saved copy's summary. */
    fun label(choice: LookChoice): String {
        val p = percent(choice.strength)
        val name = choice.lutName ?: choice.look.label
        return if (p >= 100) name else "$name $p %"
    }

    /** True when [look] changes pixels (Original and Natural keep the photo as it is). */
    fun changes(look: Look): Boolean = LookLuts.has(look) || look.grade.mono != null

    /** Picking a look starts it at full strength; picking the one already on keeps its strength. */
    fun pick(current: LookChoice, look: Look): LookChoice =
        if (current.look == look && current.lutId == null) current else LookChoice(look, FULL)
}

/**
 * What the editor screen needs from the view model for the Looks tab and Share, kept as an
 * interface so the screen compiles and works before the view model implements it (see
 * [LocalEditorHooks]). The look is drawn over the preview by the screen ([EditorLookRender]); the
 * view model stores the choice and applies the same [EditorLookRender.apply] when saving.
 */
interface EditorHooks {
    val lookChoice: StateFlow<LookChoice>

    /** While the intensity slider moves: shown at once, no history step. */
    fun previewLook(choice: LookChoice)

    /** A finished choice (a look tapped, the slider let go, a reset): one history step. */
    fun commitLook(choice: LookChoice)

    /** The copy that Save wrote for what is on screen now, or null when there is none yet. */
    val savedCopy: StateFlow<android.net.Uri?>

    /** Saves when nothing saved matches the screen, then calls [then] with the saved copy. */
    fun saveForShare(then: (android.net.Uri) -> Unit)
}

/**
 * The stand-in used until the view model implements [EditorHooks]: the look is previewed on
 * screen but not saved, and an edited photo cannot be shared yet; the Looks panel says so.
 */
internal class LocalEditorHooks : EditorHooks {
    private val look = MutableStateFlow(LookChoice())
    override val lookChoice: StateFlow<LookChoice> = look.asStateFlow()
    override fun previewLook(choice: LookChoice) { look.value = choice.clamped() }
    override fun commitLook(choice: LookChoice) { look.value = choice.clamped() }
    override val savedCopy: StateFlow<android.net.Uri?> = MutableStateFlow<android.net.Uri?>(null).asStateFlow()
    override fun saveForShare(then: (android.net.Uri) -> Unit) = Unit
}

/**
 * The look on the CPU, through the camera's own photo path ([GradeCpu] with the look's LUT, black
 * and white and grain), so a look in the editor matches the same look on a taken photo. Strength
 * below full blends the graded pixels back towards the photo, which is exactly how the LUT's own
 * strength works below 100 %, and also takes black and white and grain down with it.
 */
object EditorLookRender {
    /** Same grain seed as the camera's photo path, so a look's grain matches a taken photo's. */
    private const val SEED = 7.31f
    private const val STRIP_ROWS = 128

    /** The look's shader parameters at its designed strength. */
    fun params(look: Look): GradeParams = GradeParams.combine(look, FilterSettings(intensity = 1f), protectSkin = false)

    /** [source] through [look] at full strength, as a new bitmap; null when there is nothing to do or it failed. */
    suspend fun full(source: Bitmap, look: Look): Bitmap? {
        if (!EditorLookMath.changes(look) || source.isRecycled) return null
        val grade = params(look)
        if (grade.isIdentity) return null
        val width = source.width
        val height = source.height
        val out = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            return null
        }
        val strips = (0 until height step STRIP_ROWS).toList()
        val ok = try {
            coroutineScope {
                strips.map { row ->
                    async(Dispatchers.Default) {
                        val rows = minOf(STRIP_ROWS, height - row)
                        val px = IntArray(width * rows)
                        source.getPixels(px, 0, width, 0, row, width, rows)
                        GradeCpu.apply(px, width, height, row, rows, grade, SEED)
                        synchronized(out) { out.setPixels(px, 0, width, 0, row, width, rows) }
                    }
                }.awaitAll()
            }
            true
        } catch (e: IllegalStateException) {
            // The preview was recycled while it was being read: a newer one is on its way.
            false
        } catch (e: IllegalArgumentException) {
            false
        }
        if (!ok) {
            out.recycle()
            return null
        }
        return out
    }

    /** [source] through [choice] at full strength: its imported .cube table, or its look. */
    suspend fun full(source: Bitmap, choice: LookChoice): Bitmap? {
        val lut = choice.lut ?: return full(source, choice.look)
        if (source.isRecycled) return null
        val width = source.width
        val height = source.height
        val out = try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        } catch (e: OutOfMemoryError) {
            return null
        }
        val ok = try {
            coroutineScope {
                (0 until height step STRIP_ROWS).map { row ->
                    async(Dispatchers.Default) {
                        val rows = minOf(STRIP_ROWS, height - row)
                        val px = IntArray(width * rows)
                        source.getPixels(px, 0, width, 0, row, width, rows)
                        lut.applyTo(px, px)
                        synchronized(out) { out.setPixels(px, 0, width, 0, row, width, rows) }
                    }
                }.awaitAll()
            }
            true
        } catch (e: IllegalStateException) {
            false
        } catch (e: IllegalArgumentException) {
            false
        }
        if (!ok) {
            out.recycle()
            return null
        }
        return out
    }

    /**
     * [source] with [choice] applied, for the saved copy: [source] itself when the look changes
     * nothing, else a new bitmap. The caller recycles the result when it is not [source].
     */
    suspend fun apply(source: Bitmap, choice: LookChoice): Bitmap {
        val c = choice.clamped()
        if (!c.active) return source
        val graded = full(source, c) ?: return source
        if (c.strength >= EditorLookMath.FULL) return graded
        blendInto(graded, source, c.strength)
        return graded
    }

    /** [graded] becomes `source + strength × (graded − source)`, row strip by row strip. */
    private fun blendInto(graded: Bitmap, source: Bitmap, strength: Float) {
        val width = graded.width
        val height = graded.height
        val a = IntArray(width * STRIP_ROWS)
        val b = IntArray(width * STRIP_ROWS)
        var row = 0
        while (row < height) {
            val rows = minOf(STRIP_ROWS, height - row)
            source.getPixels(a, 0, width, 0, row, width, rows)
            graded.getPixels(b, 0, width, 0, row, width, rows)
            for (i in 0 until width * rows) b[i] = mix(a[i], b[i], strength)
            graded.setPixels(b, 0, width, 0, row, width, rows)
            row += rows
        }
    }

    internal fun mix(from: Int, to: Int, t: Float): Int {
        fun ch(shift: Int): Int {
            val x = (from shr shift) and 0xFF
            val y = (to shr shift) and 0xFF
            return (x + (y - x) * t + 0.5f).toInt().coerceIn(0, 255) shl shift
        }
        return (from and 0xFF000000.toInt()) or ch(16) or ch(8) or ch(0)
    }

    /** A small copy of [source] (long side [longSide]) for look thumbnails. */
    fun thumbnailBase(source: Bitmap, longSide: Int): Bitmap? = try {
        if (source.isRecycled) {
            null
        } else {
            val scale = longSide.toFloat() / max(source.width, source.height)
            if (scale >= 1f) {
                source.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                Bitmap.createScaledBitmap(source, max(1, (source.width * scale).roundToInt()), max(1, (source.height * scale).roundToInt()), true)
            }
        }
    } catch (e: RuntimeException) {
        null
    }
}

/**
 * [base] through [look] at full strength, for drawing over the preview; the strength is applied
 * when drawing (as alpha), so the intensity slider moves with no new render. While a new render is
 * on its way the last one stays, so the photo does not flash between look and no look while a
 * slider moves.
 */
@Composable
internal fun rememberLookOverlay(base: Bitmap?, look: LookChoice, wideGamut: Boolean = false): ImageBitmap? {
    var shown by remember { mutableStateOf<Pair<LookChoice, ImageBitmap>?>(null) }
    // The newest preview waits here; one being graded is finished rather than dropped, so the
    // look follows a slider drag frame after frame instead of only once the finger stops.
    val requests = remember { Channel<Pair<Bitmap?, LookChoice>>(Channel.CONFLATED) }
    val drawn = look.atFull
    val wideNow by rememberUpdatedState(wideGamut)
    LaunchedEffect(base, drawn) { requests.trySend(base to drawn) }
    LaunchedEffect(requests) {
        for ((b, l) in requests) {
            if (b == null || !l.active) {
                shown = null
                continue
            }
            // A picture graded from another frame (before a crop or a turn) would sit misaligned
            // over this one, so it goes at once rather than waiting for the new one (R-036).
            val last = shown?.second
            if (last != null && !com.presetcam.domain.develop.OverlayFit.sameFrame(last.width, last.height, b.width, b.height)) {
                shown = null
            }
            val graded = withContext(Dispatchers.Default) { EditorLookRender.full(b, l) }
            if (graded != null) shown = l to WorkingGamut.labelForScreen(graded, wideNow).asImageBitmap()
        }
    }
    // Until the new look is ready the last one stays, rather than flashing the photo without a look.
    return shown?.second
}

private const val THUMB_LONG_SIDE = 160
private const val THUMB_SETTLE_MS = 400L

/** One thumbnail per look of [base] (the photo as edited), remade a moment after the photo settles. */
@Composable
private fun rememberLookThumbnails(base: Bitmap?, wideGamut: Boolean): Map<Look, ImageBitmap> {
    var thumbs by remember { mutableStateOf<Map<Look, ImageBitmap>>(emptyMap()) }
    LaunchedEffect(base, wideGamut) {
        if (base == null) return@LaunchedEffect
        if (thumbs.isNotEmpty()) delay(THUMB_SETTLE_MS)
        val made = withContext(Dispatchers.Default) {
            val small = EditorLookRender.thumbnailBase(base, THUMB_LONG_SIDE) ?: return@withContext null
            Look.entries.associateWith { look ->
                val graded = EditorLookRender.full(small, look)
                if (graded != null) WorkingGamut.labelForScreen(graded, wideGamut).asImageBitmap()
                else WorkingGamut.forScreen(small, wideGamut).asImageBitmap()
            }
        }
        if (made != null) thumbs = made
    }
    return thumbs
}

/**
 * The editor's Looks tab: every look on this photo in a strip, and an Intensity slider (0–100 %,
 * it only takes the look down; double tap sets 100 %).
 */
@Composable
internal fun LooksPanel(
    preview: Bitmap?,
    /** The photo holds Display P3 values (R-052): thumbnails are drawn as P3. */
    wideGamut: Boolean = false,
    choice: LookChoice,
    enabled: Boolean,
    previewOnly: Boolean,
    onPreview: (LookChoice) -> Unit,
    onCommit: (LookChoice) -> Unit,
    modifier: Modifier = Modifier,
    /** Imported and saved styles (R-028): each sets its groups of sliders, as one history step. */
    styles: List<UserStyle> = emptyList(),
    styleThumbs: Map<String, Bitmap> = emptyMap(),
    onApplyStyle: (UserStyle) -> Unit = {},
    onNeedStyleThumbs: () -> Unit = {},
) {
    val thumbs = rememberLookThumbnails(preview, wideGamut)
    LaunchedEffect(preview, styles) {
        if (styles.isNotEmpty() && preview != null) {
            delay(THUMB_SETTLE_MS)
            onNeedStyleThumbs()
        }
    }
    // Editor Style A: group tabs (All, Warm, Vivid ...), a row of small photos 56 x 70 with the
    // look's name under each, then Strength. The look's own name shows large over the photo.
    val groups = remember { LookGroup.grouped().map { it.first } }
    var groupName by rememberSaveable { mutableStateOf<String?>(null) }
    val group = groups.firstOrNull { it.name == groupName }
    val looks = remember(group) { if (group == null) Look.entries else listOf(Look.NONE) + Look.entries.filter { it != Look.NONE && it.group == group } }
    val listState = rememberLazyListState()
    val current by rememberUpdatedState(choice)
    LaunchedEffect(group) {
        val i = looks.indexOf(choice.look)
        if (i > 0) listState.scrollToItem((i - 1).coerceAtLeast(0))
    }
    Column(modifier.fillMaxWidth().background(EditorColors.Panel).verticalScroll(rememberScrollState())) {
        LookGroupTabs(groups, group) { groupName = it?.name }
        LazyRow(
            state = listState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            modifier = Modifier.fillMaxWidth().selectableGroup(),
        ) {
            items(looks, key = { it.name }) { look ->
                LookCard(
                    look = look,
                    thumb = thumbs[look],
                    selected = look == choice.look && choice.lutId == null,
                    enabled = enabled,
                    // Original takes any look or imported style off the photo.
                    onClick = {
                        when {
                            look != Look.NONE -> onCommit(EditorLookMath.pick(current, look))
                            current.look != Look.NONE || current.lutId != null -> onCommit(LookChoice())
                        }
                    },
                )
            }
        }
        LookIntensityRow(
            choice,
            enabled && (choice.lutId != null || (choice.look != Look.NONE && EditorLookMath.changes(choice.look))),
            onPreview,
            onCommit,
        )
        if (previewOnly && choice.active) {
            Text(
                "Shown on screen only for now: Save keeps your other edits.",
                fontSize = 11.sp,
                color = EditorColors.Muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp),
            )
        }
        if (styles.isNotEmpty()) {
            Text(
                "Your styles",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp).semantics { heading() },
            )
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().testTag("user_styles"),
            ) {
                items(styles, key = { it.id }) { style ->
                    StyleCard(style, styleThumbs[style.id], selected = style.id == choice.lutId, enabled) { onApplyStyle(style) }
                }
            }
        }
    }
}

/**
 * One imported style: tapping it sets its sliders on the photo, or for a .cube style puts it in
 * the look's place (R-053); undo takes it back. [selected] marks the .cube style shown now.
 */
@Composable
private fun StyleCard(style: UserStyle, thumb: Bitmap?, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    val image = remember(thumb) { thumb?.asImageBitmap() }
    Column(
        Modifier
            .width(76.dp)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Apply ${style.name}", onClick = onClick)
            .semantics {
                contentDescription = "Style ${style.name}"
                if (selected) stateDescription = "Applied"
            },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = 76.dp, height = 76.dp)
                .clip(shape)
                .background(EditorColors.Chip)
                .then(if (selected) Modifier.border(2.dp, EditorColors.Accent, shape) else Modifier),
        ) {
            if (image != null) {
                Image(image, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(shape))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            style.name,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (selected) EditorColors.Accent else EditorColors.Ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = TextAlign.Center,
        )
    }
}

/** The look groups as text tabs; the one in use is a white pill. "All" shows every look. */
@Composable
private fun LookGroupTabs(groups: List<LookGroup>, selected: LookGroup?, onSelect: (LookGroup?) -> Unit) {
    val all = listOf<LookGroup?>(null) + groups
    Row(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 12.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        all.forEach { g ->
            val on = g == selected
            Box(
                Modifier
                    .heightIn(min = 48.dp)
                    .selectable(selected = on, role = Role.Tab) { onSelect(g) },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    g?.let(::shortLabel) ?: "All",
                    fontSize = 15.sp,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    color = if (on) EditorColors.OnAccent else EditorColors.Ink,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) Color.White else Color.Transparent)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

private fun shortLabel(group: LookGroup): String = if (group == LookGroup.BW) "B&W" else group.label

@Composable
private fun LookCard(look: Look, thumb: ImageBitmap?, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Column(
        Modifier
            .width(LOOK_CARD_WIDTH)
            .clip(shape)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = "${look.label}. ${look.description}" },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(width = LOOK_CARD_WIDTH, height = 70.dp)
                .clip(shape)
                .background(EditorColors.Chip)
                .then(if (selected) Modifier.border(2.dp, EditorColors.Accent, shape) else Modifier),
        ) {
            if (thumb != null) {
                Image(thumb, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(shape))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            look.label,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = EditorColors.Ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

/** A look's small photo: 56 dp wide, 70 high (4:5), as in the design. */
private val LOOK_CARD_WIDTH = 56.dp

/** Intensity 0–100 %: moving previews, letting go commits; a double tap anywhere on it sets 100 %. */
@Composable
private fun LookIntensityRow(choice: LookChoice, enabled: Boolean, onPreview: (LookChoice) -> Unit, onCommit: (LookChoice) -> Unit) {
    var local by remember(choice.look, choice.lutId, choice.strength) { mutableStateOf(EditorLookMath.clamp(choice.strength)) }
    val latest by rememberUpdatedState(choice)
    val commit by rememberUpdatedState(onCommit)
    val spoken = "Strength ${EditorLookMath.percent(local)} percent"
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Strength", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = EditorColors.Ink, modifier = Modifier.width(80.dp))
        Slider(
            value = local,
            onValueChange = {
                local = EditorLookMath.clamp(it)
                onPreview(latest.copy(strength = local))
            },
            onValueChangeFinished = { commit(latest.copy(strength = local)) },
            valueRange = 0f..EditorLookMath.FULL,
            enabled = enabled,
            colors = accentSlider(),
            modifier = Modifier
                .weight(1f)
                .semantics {
                    contentDescription = "Look strength"
                    stateDescription = spoken
                    customActions = listOf(
                        CustomAccessibilityAction("Full strength") {
                            commit(latest.copy(strength = EditorLookMath.FULL))
                            true
                        },
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    // Watches taps without taking them from the slider; the second quick tap's lift
                    // (after the slider has handled it) sets full intensity.
                    var lastUp = 0L
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                        val quick = down.uptimeMillis - lastUp < viewConfiguration.doubleTapTimeoutMillis
                        var moved = false
                        var upAt = 0L
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Final)
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if ((c.position - down.position).getDistance() > viewConfiguration.touchSlop) moved = true
                            if (!c.pressed) {
                                upAt = c.uptimeMillis
                                break
                            }
                        }
                        if (moved) {
                            lastUp = 0L
                        } else if (quick) {
                            lastUp = 0L
                            local = EditorLookMath.FULL
                            commit(latest.copy(strength = EditorLookMath.FULL))
                        } else {
                            lastUp = upAt
                        }
                    }
                },
        )
        Text(
            "${EditorLookMath.percent(local)}%",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.End,
            color = EditorColors.Ink,
            modifier = Modifier.width(52.dp).alpha(if (enabled) 1f else 0.45f),
        )
    }
}

/** Draw alpha of the full-strength look over the preview, for [choice]. */
internal fun overlayAlpha(choice: LookChoice): Float = if (choice.active) EditorLookMath.clamp(choice.strength) else 0f
