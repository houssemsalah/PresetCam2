package com.presetcam.ui.halo

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.CameraPreset
import com.presetcam.ui.components.LocalIconRotation
import com.presetcam.ui.components.rotateWithPhone
import com.presetcam.ui.theme.Accents
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion
import com.presetcam.ui.theme.ringSpring
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * The preset ring's position and what the finger is doing to it. The camera screen keeps one, so
 * a drag on the photo and a drag on the ring turn the same thing.
 */
@Stable
internal class HaloState(count: Int, index: Int, private val scope: CoroutineScope, private val calm: Boolean, private val dpPx: Float) {
    var count by mutableIntStateOf(count)
        private set
    private val position = Animatable(index.coerceAtLeast(0).toFloat())
    private var from = 0f
    private var travelDp = 0f

    /** The finger is turning the ring. */
    var dragging by mutableStateOf(false)
        private set

    val value: Float get() = position.value

    /** The preset nearest the shutter now, which may not be chosen yet. */
    val centred: Int get() = HaloMath.indexAt(position.value, count)

    /** 0 while the ring rests, 1 while it is half way between two presets: fades what sits around it. */
    val turning: Float get() = (abs(HaloMath.offCentre(position.value)) * 2f).coerceIn(0f, 1f)

    fun distanceOf(index: Int): Float = HaloMath.distance(index, position.value, count)

    fun begin() {
        from = position.value
        travelDp = 0f
        dragging = true
    }

    fun dragBy(px: Float) {
        if (count < 2) return
        travelDp += px / dpPx
        val target = from - travelDp / HaloMath.STEP_DP
        scope.launch { position.snapTo(target) }
    }

    /** The finger lifted at [velocityPx] px/s. Returns the preset the ring will rest on. */
    fun release(velocityPx: Float): Int {
        dragging = false
        if (count < 2) return centred
        val velocity = -velocityPx / dpPx / HaloMath.STEP_DP
        val target = HaloMath.settle(from, position.value, velocity, travelDp)
        run(target, HaloMath.springVelocity(velocity))
        return HaloMath.indexAt(target, count)
    }

    fun turnTo(index: Int) {
        if (count == 0 || index < 0 || dragging) return
        val target = HaloMath.nearest(index, position.targetValue, count)
        if (target != position.targetValue) run(target, 0f)
    }

    /** The ring holds other presets now (another mode, a preset added): no motion, just the new place. */
    suspend fun reset(newCount: Int, index: Int) {
        count = newCount
        dragging = false
        position.snapTo(index.coerceAtLeast(0).toFloat())
    }

    private fun run(target: Float, velocity: Float) {
        scope.launch {
            position.animateTo(target, ringSpring(calm), velocity)
        }
    }
}

@Composable
internal fun rememberHaloState(presets: List<CameraPreset>, selectedId: String?): HaloState {
    val scope = rememberCoroutineScope()
    val calm = rememberReduceMotion()
    val density = LocalDensity.current.density
    val ids = remember(presets) { presets.map { it.id } }
    val state = remember(scope, calm, density) { HaloState(ids.size, ids.indexOf(selectedId), scope, calm, density) }
    val lastIds = remember(state) { arrayOf(ids) }
    LaunchedEffect(state, ids, selectedId) {
        if (lastIds[0] != ids) {
            lastIds[0] = ids
            state.reset(ids.size, ids.indexOf(selectedId))
        } else {
            state.turnTo(ids.indexOf(selectedId))
        }
    }
    return state
}

/**
 * The Halo: the user's presets on an arc around the shutter, each a small live picture of the
 * scene through that preset. Drag to turn (it wraps and snaps with the finger's speed), or tap one.
 *
 * @param pictures the scene through each preset, by preset id; without one the preset's icon shows.
 * @param onSelect a preset came to rest under the shutter, or was tapped.
 * @param onTick one preset passed the shutter: a small haptic.
 * @param shutter the shutter button, drawn in the middle.
 */
@Composable
internal fun PresetHalo(
    presets: List<CameraPreset>,
    state: HaloState,
    pictures: Map<String, ImageBitmap>,
    enabled: Boolean,
    shown: Boolean,
    onSelect: (CameraPreset) -> Unit,
    onTick: () -> Unit,
    modifier: Modifier = Modifier,
    shutter: @Composable BoxScope.() -> Unit,
) {
    val select by rememberUpdatedState(onSelect)
    val tick by rememberUpdatedState(onTick)
    LaunchedEffect(state) {
        snapshotFlow { state.centred }.distinctUntilChanged().drop(1).collect { if (state.dragging) tick() }
    }
    val active = enabled && shown && presets.size > 1
    Box(
        modifier
            .fillMaxWidth()
            .height(HALO_HEIGHT)
            .draggable(
                state = rememberDraggableState { state.dragBy(it) },
                orientation = Orientation.Horizontal,
                enabled = active,
                onDragStarted = { state.begin() },
                onDragStopped = { velocity -> presets.getOrNull(state.release(velocity))?.let(select) },
            )
            .testTag("halo"),
        contentAlignment = Alignment.TopCenter,
    ) {
        if (shown) {
            val visible by remember(state, presets) {
                derivedStateOf { presets.indices.filter { abs(state.distanceOf(it)) < HaloMath.REACH } }
            }
            visible.forEach { index ->
                presets.getOrNull(index)?.let { preset ->
                    key(preset.id) {
                        Orb(preset, index, state, pictures[preset.id], active) { state.turnTo(index); select(preset) }
                        OrbName(preset, index, state)
                    }
                }
            }
        }
        shutter()
    }
}

@Composable
private fun Orb(preset: CameraPreset, index: Int, state: HaloState, picture: ImageBitmap?, enabled: Boolean, onClick: () -> Unit) {
    val style = remember(preset) { PresetStyles.of(preset) }
    val turn = LocalIconRotation.current
    // The one under the shutter is spoken and pressed as the shutter, never as a second button.
    val behindShutter by remember(state, index) { derivedStateOf { abs(state.distanceOf(index)) < BEHIND_SHUTTER } }
    Box(
        Modifier
            .size(ORB)
            .graphicsLayer {
                val place = HaloMath.place(state.distanceOf(index))
                translationX = place.x.dp.toPx()
                // Around the shutter's centre, which sits half a shutter below the top.
                translationY = (SHUTTER / 2 - ORB / 2).toPx() + place.y.dp.toPx()
                val scale = place.size / ORB.value
                scaleX = scale
                scaleY = scale
                alpha = place.alpha
            }
            .clip(CircleShape)
            .background(CamColors.Card)
            .then(
                if (behindShutter) {
                    Modifier
                } else {
                    Modifier
                        .clickable(enabled = enabled, role = Role.Button, onClickLabel = "Use ${preset.name}", onClick = onClick)
                        .testTag("orb_${preset.id}")
                        .semantics { contentDescription = "Preset ${preset.name}" }
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (picture != null) {
            Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().rotateWithPhone(turn))
        } else {
            DuoIcon(style.icon, Modifier.rotateWithPhone(turn), tint = Color.White, accent = style.accent, size = 32.dp)
        }
    }
}

/**
 * The preset's name under its picture on the ring, so the next presets can be read before the
 * ring is turned to them. It follows the picture's place, size and fade.
 */
@Composable
private fun OrbName(preset: CameraPreset, index: Int, state: HaloState) {
    val shadow = Shadow(Color.Black.copy(alpha = 0.6f), blurRadius = 8f)
    Text(
        preset.name,
        color = Color.White,
        fontSize = 10.sp,
        lineHeight = 12.sp,
        fontWeight = FontWeight.SemiBold,
        // Two short lines, no wider than the gap to the next picture: on a 360 dp screen
        // (Galaxy S25 Ultra) one long line ran into its neighbours' names.
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center,
        style = LocalTextStyle.current.copy(shadow = shadow),
        modifier = Modifier
            .width(NAME_WIDTH)
            .graphicsLayer {
                val place = HaloMath.place(state.distanceOf(index))
                val scale = (place.size / NAME_SIZE).coerceIn(0.8f, 1f)
                translationX = place.x.dp.toPx()
                translationY = (SHUTTER / 2).toPx() + place.y.dp.toPx() + (place.size / 2f + 3f).dp.toPx()
                scaleX = scale
                scaleY = scale
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                // Only the two nearest pictures each side are named; further ones sit too close.
                val far = kotlin.math.abs(state.distanceOf(index))
                alpha = place.alpha * ((NAME_REACH - far) / 0.5f).coerceIn(0f, 1f)
            }
            .clearAndSetSemantics { },
    )
}

/** The preset's icon inside the shutter; it changes as the ring turns. */
@Composable
internal fun ShutterGlyph(presets: List<CameraPreset>, state: HaloState) {
    val index by remember(state, presets) { derivedStateOf { state.centred } }
    val style = presets.getOrNull(index)?.let { preset -> remember(preset) { PresetStyles.of(preset) } } ?: return
    val turn = LocalIconRotation.current
    DuoIcon(
        style.icon,
        Modifier.graphicsLayer { alpha = 1f - state.turning }.rotateWithPhone(turn),
        tint = CamColors.OnAccent,
        accent = if (style.accent == Accents.Mono) CamColors.OnAccent else style.accent,
        size = 30.dp,
    )
}

/**
 * The preset's name in white with its one-line promise, above the ring. It slides with the
 * finger and fades half way between two presets. A tap opens the presets page.
 */
@Composable
internal fun HaloName(
    presets: List<CameraPreset>,
    state: HaloState,
    compact: Boolean,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    strength: Float? = null,
    onStrength: () -> Unit = {},
) {
    val index by remember(state, presets) { derivedStateOf { state.centred } }
    val preset = presets.getOrNull(index) ?: return
    val style = remember(preset) { PresetStyles.of(preset) }
    val shadow = PhotoShadow
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        // R 1.23.24 (phone self-test UX-CAM-TAP / UX-CAM-OVERLAP): the tap area ran the full width
        // at 30 dp high, under the 48 dp minimum and over the strength chip at its right. The side
        // room now sits outside the tap area and the area is at least 48 dp high.
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (strength != null) NAME_SIDE_ROOM else 16.dp)
                .heightIn(min = 48.dp)
                .clickable(role = Role.Button, onClickLabel = "Show presets", onClick = onOpen)
                .testTag("preset_name")
                .semantics(mergeDescendants = true) {
                    contentDescription = "Preset ${preset.name}. Show presets"
                    liveRegion = LiveRegionMode.Polite
                }
                .graphicsLayer {
                    val off = HaloMath.offCentre(state.value)
                    alpha = 1f - state.turning
                    translationX = -off * NAME_TRAVEL.toPx()
                }
                .padding(horizontal = if (strength != null) 0.dp else 40.dp, vertical = 2.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                preset.name,
                // Style A: the preset's name is white; colour comes only from the photos.
                color = Color.White,
                fontSize = 20.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = LocalTextStyle.current.copy(shadow = shadow),
            )
            if (!compact) {
                Text(
                    style.line,
                    color = Color.White,
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    style = LocalTextStyle.current.copy(shadow = shadow),
                )
            }
        }
        // The strength of the chosen preset, at the name's right; it fades while the ring turns.
        if (strength != null) {
            StrengthChip(
                strength,
                onClick = onStrength,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 8.dp)
                    .graphicsLayer { alpha = 1f - state.turning },
            )
        }
    }
}

internal val SHUTTER = 88.dp
private val ORB = 76.dp

/** Names under the ring's pictures: as wide as the gap between two pictures, full size beside the shutter. */
private val NAME_WIDTH = 56.dp
private const val NAME_REACH = 2.5f
private const val NAME_SIZE = 58f

/** The shutter and the lowest preset in sight (48 dp lower, 26 dp across). */
private val HALO_HEIGHT = 106.dp
private val NAME_TRAVEL = 92.dp

/** Room each side of the name when the strength sits at its right, so the name stays centred. */
private val NAME_SIDE_ROOM = 92.dp
private const val BEHIND_SHUTTER = 0.45f
