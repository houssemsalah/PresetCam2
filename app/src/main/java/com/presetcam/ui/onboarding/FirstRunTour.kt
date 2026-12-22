package com.presetcam.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.presetcam.domain.CameraPreset
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

/**
 * The first-run tour: three cards (presets, looks, gallery and editing) and, on a first ever tour,
 * an optional step to star up to three favourite presets. Shown once after the camera permission
 * is granted; Skip, the system Back gesture and the last button all end it the same way, through
 * [onFinish], which the caller uses to record the tour as seen ([FirstRunStore.markSeen]).
 *
 * [presets] feeds the optional favourites step (built-in photo and video presets, in strip order);
 * [onFavourites] receives the ids chosen there (possibly empty) just before [onFinish].
 *
 * Accessibility: each card is one TalkBack stop with a heading; the page indicator reads
 * "Page n of m"; every button has a text label and a 48 dp minimum height; cards scroll with large
 * fonts instead of clipping. With "Remove animations" on, Next jumps instead of sliding.
 */
@Composable
fun FirstRunTour(
    seenVersion: Int,
    presets: List<CameraPreset>,
    onFavourites: (List<String>) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cards = remember(seenVersion) { FirstRun.cardsToShow(seenVersion) }
    val withFavourites = remember(seenVersion, presets) { FirstRun.offerFavouritesStep(seenVersion) && presets.isNotEmpty() }
    val pageCount = cards.size + if (withFavourites) 1 else 0
    if (pageCount == 0) {
        // Nothing new to show (the caller should not have shown the tour): close it once, as a side effect.
        LaunchedEffect(Unit) { onFinish() }
        return
    }
    val pager = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    var chosen by remember { mutableStateOf(presets.filter { it.favourite }.map { it.id }.take(FirstRun.MAX_FAVOURITES)) }

    val finish = {
        if (withFavourites) onFavourites(chosen)
        onFinish()
    }
    BackHandler(onBack = finish)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
            if (page < cards.size) {
                TourCard(cards[page])
            } else {
                FavouritesStep(presets = presets, chosen = chosen, onToggle = { id -> chosen = FirstRun.toggle(chosen, id) })
            }
        }
        val last = pager.currentPage == pageCount - 1
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PageDots(current = pager.currentPage, count = pageCount)
            Spacer(Modifier.weight(1f))
            if (!last) {
                TextButton(onClick = finish, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("Skip", color = CamColors.Secondary, style = MaterialTheme.typography.labelLarge)
                }
                Spacer(Modifier.width(8.dp))
            }
            Button(
                onClick = {
                    if (last) {
                        finish()
                    } else {
                        scope.launch {
                            val next = pager.currentPage + 1
                            if (reduceMotion) pager.scrollToPage(next) else pager.animateScrollToPage(next)
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CamColors.Accent, contentColor = CamColors.OnAccent),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Text(if (last) "Start" else "Next", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private data class CardContent(val icon: ImageVector, val title: String, val body: String)

private fun FirstRun.Card.content(): CardContent = when (this) {
    FirstRun.Card.PRESETS -> CardContent(
        icon = Icons.Outlined.CameraAlt,
        title = "Presets set up the camera",
        body = "A preset is a whole camera setup for one kind of shot: lens, exposure, photo or video settings and a look. " +
            "Pick one on the strip under the viewfinder. Long-press a preset to star it and keep it on the strip.",
    )
    FirstRun.Card.LOOKS -> CardContent(
        icon = Icons.Outlined.Palette,
        title = "Looks are the colour",
        body = "A look is a colour style, from natural to film and black and white. Each has an intensity, " +
            "so you can use it gently. Faces keep their natural colour in every look.",
    )
    FirstRun.Card.GALLERY -> CardContent(
        icon = Icons.Outlined.PhotoLibrary,
        title = "Your photos, one tap away",
        body = "Tap the thumbnail next to the shutter to see your photos, edit them, or try other looks on them later. " +
            "A long press opens the phone's own gallery.",
    )
}

@Composable
private fun TourCard(card: FirstRun.Card) {
    val content = card.content()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 28.dp, vertical = 32.dp)
            // One TalkBack stop per card: the title and the text are read together.
            .semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(112.dp).background(CamColors.Card, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(content.icon, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(56.dp))
        }
        Spacer(Modifier.height(28.dp))
        Text(
            content.title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(12.dp))
        Text(
            content.body,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FavouritesStep(presets: List<CameraPreset>, chosen: List<String>, onToggle: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            "Make it yours",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Star up to ${FirstRun.MAX_FAVOURITES} presets you use most. They stay at the front of the strip. " +
                "You can change this any time, or skip it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "${chosen.size} of ${FirstRun.MAX_FAVOURITES} chosen",
            style = MaterialTheme.typography.labelMedium,
            color = CamColors.Accent,
        )
        Spacer(Modifier.height(20.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            presets.forEach { preset ->
                val on = preset.id in chosen
                val full = !on && chosen.size >= FirstRun.MAX_FAVOURITES
                PresetChoice(name = preset.name, on = on, dimmed = full) { onToggle(preset.id) }
            }
        }
    }
}

@Composable
private fun PresetChoice(name: String, on: Boolean, dimmed: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .background(if (on) CamColors.Accent else CamColors.Card, shape)
            .border(1.dp, if (on) CamColors.Accent else CamColors.Divider, shape)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (on) {
            Icon(Icons.Outlined.Star, contentDescription = null, tint = CamColors.OnAccent, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = when {
                on -> CamColors.OnAccent
                dimmed -> CamColors.Secondary
                else -> MaterialTheme.colorScheme.onSurface
            },
        )
    }
}

@Composable
private fun PageDots(current: Int, count: Int) {
    Row(
        modifier = Modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .size(if (i == current) 8.dp else 6.dp)
                    .background(if (i == current) CamColors.Accent else CamColors.Divider, CircleShape),
            )
        }
    }
}
