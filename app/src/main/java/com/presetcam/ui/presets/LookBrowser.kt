package com.presetcam.ui.presets

import android.graphics.Bitmap
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.Look
import com.presetcam.domain.LookGroup
import com.presetcam.ui.components.LocalIconRotation
import com.presetcam.ui.components.rotateWithPhone
import com.presetcam.ui.editor.EditorLookRender
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Looks as the stock camera shows its filters: a filmstrip of small pictures of what the camera
 * sees, each through its look, the one in use larger and outlined with its name above it. Looks
 * stay grouped by feel (Natural, Vivid, Warm…), each group under a small heading.
 *
 * @param selected the look in use.
 * @param onSelect a look was tapped.
 * @param frame a small recent viewfinder frame for the pictures; null shows plain tiles.
 * @param looks the looks to offer (all by default), in any order; the groups set the order.
 */
@Composable
fun LookBrowser(
    selected: Look,
    onSelect: (Look) -> Unit,
    modifier: Modifier = Modifier,
    frame: Bitmap? = null,
    looks: List<Look> = Look.entries,
) {
    val sections = remember(looks) { LookGroup.grouped(looks) }
    val listState = rememberLazyListState()
    val reduceMotion = rememberReduceMotion()
    LaunchedEffect(selected, sections) {
        val index = sections.indexOfFirst { (_, inGroup) -> selected in inGroup }
        if (index >= 0) {
            if (reduceMotion) listState.scrollToItem(index) else listState.animateScrollToItem(index)
        }
    }
    // Every look's picture from the same frame, made off the main thread whenever the frame changes.
    // Each picture replaces its old one as soon as it is ready, so a slow phone (or a frame that
    // changes before all are made) never leaves the strip blank, and the main thread never renders.
    val thumbs by produceState(emptyMap<Look, ImageBitmap>(), frame, looks) {
        val source = frame?.takeIf { !it.isRecycled } ?: return@produceState
        val copy = withContext(Dispatchers.Default) { source.copy(source.config ?: Bitmap.Config.ARGB_8888, false) } ?: return@produceState
        val plain = copy.asImageBitmap()
        // Pictures arrive a few at a time, not one by one: each change recomposes the whole strip and
        // rebuilds what screen readers see, so one change per look kept TalkBack's view churning (R-078).
        val ready = mutableMapOf<Look, ImageBitmap>()
        for ((index, look) in looks.withIndex()) {
            ready[look] = withContext(Dispatchers.Default) { EditorLookRender.full(copy, look)?.asImageBitmap() } ?: plain
            if (ready.size == LOOK_PICTURE_BATCH || index == looks.lastIndex) {
                value = value + ready
                ready.clear()
            }
        }
    }
    val turn = LocalIconRotation.current
    LazyRow(
        state = listState,
        modifier = modifier.testTag("looks_strip"),
        contentPadding = PaddingValues(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        items(sections, key = { it.first.name }) { (group, inGroup) ->
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.padding(start = 2.dp).semantics(mergeDescendants = true) { heading() },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(PresetIcons.of(group), contentDescription = null, tint = CamColors.Secondary, modifier = Modifier.size(14.dp))
                    Text(group.label, style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary)
                    group.caption?.let { Text("· $it", style = MaterialTheme.typography.labelMedium, color = CamColors.Secondary) }
                }
                Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    inGroup.forEach { look ->
                        LookThumb(look, look == selected, thumbs[look], turn, onSelect)
                    }
                }
            }
        }
    }
}

@Composable
private fun LookThumb(
    look: Look,
    active: Boolean,
    picture: ImageBitmap?,
    turn: androidx.compose.runtime.State<Float>,
    onSelect: (Look) -> Unit,
) {
    val size by animateDpAsState(if (active) THUMB_ACTIVE else THUMB, label = "lookThumb")
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // The name sits above the one in use only, as on the stock camera; the others say it aloud.
        Box(Modifier.height(20.dp), contentAlignment = Alignment.BottomCenter) {
            if (active) {
                Text(
                    look.label,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Visible,
                    softWrap = false,
                )
            }
        }
        Box(
            Modifier
                .padding(top = 4.dp)
                .size(size)
                .clip(SHAPE)
                .background(CamColors.Card)
                .then(if (active) Modifier.border(2.dp, Color.White, SHAPE) else Modifier)
                .clickable(role = Role.RadioButton, onClickLabel = "Use ${look.label}") { onSelect(look) }
                .testTag("look_${look.name.lowercase(Locale.ROOT)}")
                .semantics(mergeDescendants = true) {
                    contentDescription = look.label
                    selected = active
                },
            contentAlignment = Alignment.Center,
        ) {
            if (picture != null) {
                Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().rotateWithPhone(turn))
            } else {
                Text(look.label.take(2), color = CamColors.Secondary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** Looks pictured between two updates of the strip (R-078). */
internal const val LOOK_PICTURE_BATCH = 8

private val THUMB = 58.dp
private val THUMB_ACTIVE = 68.dp
private val SHAPE = RoundedCornerShape(12.dp)
