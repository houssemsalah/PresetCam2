package com.presetcam.ui.halo

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.Motion
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

/** The last light the camera saw, so the pages opened from it glow in the same colours. */
internal object SceneLight {
    var last: ImageBitmap? by mutableStateOf(null)
}

/** A page's ground: ink, the soft light of a photo or the scene, and a [veil] that keeps text readable. */
@Composable
internal fun LightBackdrop(light: ImageBitmap?, modifier: Modifier = Modifier, veil: Color = CamColors.Scrim60) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(CamColors.Ink)
        light?.let {
            drawImage(it, dstSize = IntSize(size.width.toInt() + 1, size.height.toInt() + 1), filterQuality = FilterQuality.High)
            drawRect(veil)
        }
    }
}

/** The fade that keeps white text readable on the lower part of a photo. */
@Composable
internal fun BoxScope.PhotoShade(height: Dp, strength: Float = 0.88f) {
    Box(
        Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(height)
            .background(Brush.verticalGradient(listOf(CamColors.Ink.copy(alpha = 0f), CamColors.Ink.copy(alpha = strength)))),
    )
}

/** The row at the top of a page: 48 dp high, under the status bar. */
@Composable
internal fun PageTop(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 4.dp).height(48.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

/** An icon without a disc, as the back arrow beside a page's title. */
@Composable
internal fun PlainIconButton(icon: Duo, label: String, modifier: Modifier = Modifier, tint: Color = Color.White, accent: Color = tint, size: Dp = 48.dp, iconSize: Dp = 28.dp, onClick: () -> Unit) {
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { DuoIcon(icon, tint = tint, accent = accent, size = iconSize) }
}

/** The filled action of a card or a page, in the accent of what it acts on. */
@Composable
internal fun AccentButton(
    label: String,
    modifier: Modifier = Modifier,
    @Suppress("UNUSED_PARAMETER") color: Color = Color.White,
    height: Dp = 48.dp,
    side: Dp = 22.dp,
    icon: Duo? = null,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .height(height)
            .defaultMinSize(minWidth = 48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = if (enabled) 1f else 0.4f))
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = side),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { DuoIcon(it, tint = CamColors.OnAccent, size = 20.dp) }
        Text(label, style = HaloType.Label, color = CamColors.OnAccent, maxLines = 1, softWrap = false)
    }
}

/** A choice in a row of choices. The disc is 36 dp high inside a 48 dp touch area. */
@Composable
internal fun HaloChip(label: String, active: Boolean, modifier: Modifier = Modifier, @Suppress("UNUSED_PARAMETER") color: Color = Color.White, icon: Duo? = null, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) { selected = active },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(36.dp).clip(CircleShape).background(if (active) Color.White else Color.Transparent).padding(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = if (active) CamColors.OnAccent else Color.White
            icon?.let { DuoIcon(it, tint = ink, size = 18.dp) }
            Text(label, style = HaloType.SmallStrong, color = ink, maxLines = 1, softWrap = false)
        }
    }
}

/** Style A shadow for white text and icons on a photo: y 1, blur 5, black 80%. */
internal val PhotoShadow = androidx.compose.ui.graphics.Shadow(Color.Black.copy(alpha = 0.8f), Offset(0f, 1f), 5f)

/** A small label over a photo ("Before", "Live"). */
@Composable
internal fun GlassTag(label: String, modifier: Modifier = Modifier, color: Color = Color.White, dot: Color? = null) {
    Row(
        modifier.height(28.dp).padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        dot?.let { Box(Modifier.size(7.dp).background(if (it == CamColors.Record) it else Color.White, CircleShape)) }
        Text(label, style = HaloType.SmallStrong.copy(shadow = PhotoShadow), color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * Lets a page that slid up be pulled down again: at the top of its list a further pull moves the
 * page a little, and letting go after [PULL_CLOSE] closes it.
 */
internal fun Modifier.pullToClose(onClose: () -> Unit): Modifier = composed {
    val close by rememberUpdatedState(onClose)
    val scope = rememberCoroutineScope()
    val calm = rememberReduceMotion()
    val limit = with(LocalDensity.current) { PULL_CLOSE.toPx() }
    val pulled = remember { Animatable(0f) }
    val connection = remember(limit) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (pulled.value <= 0f || available.y >= 0f) return Offset.Zero
                val used = maxOf(available.y, -pulled.value)
                scope.launch { pulled.snapTo((pulled.value + used).coerceAtLeast(0f)) }
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                scope.launch { pulled.snapTo(pulled.value + available.y) }
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled.value <= 0f) return Velocity.Zero
                if (pulled.value > limit) close() else pulled.animateTo(0f, motionTween(calm, Motion.MEDIUM_MS, Motion.EmphasizedDecelerate))
                return available
            }
        }
    }
    nestedScroll(connection).graphicsLayer { translationY = pulled.value * PULL_SHARE }
}

private val PULL_CLOSE = 110.dp
private const val PULL_SHARE = 0.35f

/** Hides controls that make no sense right now without moving anything: faded out, and deaf to touches. */
internal fun Modifier.putAway(away: Boolean, alpha: Float): Modifier =
    graphicsLayer { this.alpha = alpha }.then(
        if (!away) {
            Modifier
        } else {
            Modifier.clearAndSetSemantics { }.pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        },
    )
