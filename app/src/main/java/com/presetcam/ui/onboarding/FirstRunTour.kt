package com.presetcam.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.presetcam.domain.CameraPreset
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.halo.LightBackdrop
import com.presetcam.ui.halo.SceneLight
import com.presetcam.ui.halo.rememberPresetPicture
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import com.presetcam.ui.theme.rememberReduceMotion
import kotlinx.coroutines.launch

/**
 * The first-run tour: three cards (presets, looks, gallery and editing) and, on a first ever tour,
 * "What do you love to shoot?": six picture tiles, each a built-in preset that a pick puts at the
 * front of the ring (up to three). Shown once after the camera permission is granted; Skip, the
 * system Back gesture and the last button all end it the same way, through [onFinish], which the
 * caller uses to record the tour as seen ([FirstRunStore.markSeen]).
 *
 * [presets] feeds the last step; [onFavourites] receives the preset ids chosen there (possibly
 * empty) just before [onFinish].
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
    val tiles = remember(presets) {
        val byId = presets.associateBy { it.id }
        FirstRun.interestsFor(byId.keys).mapNotNull { interest -> byId[interest.presetId]?.let { interest to it } }
    }
    val withFavourites = remember(seenVersion, tiles) { FirstRun.offerFavouritesStep(seenVersion) && tiles.isNotEmpty() }
    val pageCount = cards.size + if (withFavourites) 1 else 0
    if (pageCount == 0) {
        // Nothing new to show (the caller should not have shown the tour): close it once, as a side effect.
        LaunchedEffect(Unit) { onFinish() }
        return
    }
    val pager = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val reduceMotion = rememberReduceMotion()
    var chosen by remember {
        mutableStateOf(presets.filter { it.favourite }.map { it.id }.filter { id -> tiles.any { it.first.presetId == id } }.take(FirstRun.MAX_FAVOURITES))
    }

    val finish = {
        if (withFavourites) onFavourites(chosen)
        onFinish()
    }
    BackHandler(onBack = finish)

    Box(modifier.fillMaxSize()) {
        LightBackdrop(SceneLight.last, veil = CamColors.Scrim85)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { page ->
                if (page < cards.size) {
                    TourCard(cards[page])
                } else {
                    InterestsStep(tiles = tiles, chosen = chosen, onToggle = { id -> chosen = FirstRun.toggle(chosen, id) })
                }
            }
            val last = pager.currentPage == pageCount - 1
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageDots(current = pager.currentPage, count = pageCount)
                Spacer(Modifier.weight(1f))
                if (!last) {
                    TextButton(onClick = finish, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("Skip", color = CamColors.TextSoft, style = HaloType.Label)
                    }
                    Spacer(Modifier.width(8.dp))
                }
                AccentButton(
                    label = if (last) "Start shooting" else "Next",
                    height = 52.dp,
                    side = 26.dp,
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
                )
            }
        }
    }
}

private data class CardContent(val icon: Duo, val title: String, val body: String)

private fun FirstRun.Card.content(): CardContent = when (this) {
    FirstRun.Card.PRESETS -> CardContent(
        icon = Duo.Aperture,
        title = "Presets set up the camera",
        body = "A preset is a whole camera setup for one kind of shot: lens, exposure, photo or video settings and a look. " +
            "Turn the ring around the shutter to pick one. Long-press a preset to star it and keep it at the front.",
    )
    FirstRun.Card.LOOKS -> CardContent(
        icon = Duo.Swatches,
        title = "Looks are the colour",
        body = "A look is a colour style, from natural to film and black and white. Each has an intensity, " +
            "so you can use it gently. Faces keep their natural colour in every look.",
    )
    FirstRun.Card.GALLERY -> CardContent(
        icon = Duo.Images,
        title = "Your photos, one tap away",
        body = "Tap the thumbnail next to the shutter to see your photos, edit them, or try other looks on them later. " +
            "A long press opens the phone's own gallery.",
    )
}

@Composable
private fun TourCard(card: FirstRun.Card) {
    val content = card.content()
    val accent = LocalAccent.current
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
            modifier = Modifier
                .size(120.dp)
                .clip(CircleShape)
                .background(CamColors.Glass)
                .border(1.dp, CamColors.GlassLine, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            DuoIcon(content.icon, tint = Color.White, accent = accent, size = 56.dp)
        }
        Spacer(Modifier.height(32.dp))
        Text(
            content.title,
            style = HaloType.Display,
            color = Color.White,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(14.dp))
        Text(
            content.body,
            style = HaloType.Body,
            color = CamColors.TextSoft,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun InterestsStep(tiles: List<Pair<FirstRun.Interest, CameraPreset>>, chosen: List<String>, onToggle: (String) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
    ) {
        Text(
            "What do you love to shoot?",
            style = HaloType.Display,
            color = Color.White,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Pick up to ${FirstRun.MAX_FAVOURITES}. Their presets go to the front of the ring, and you can change them any time.",
            style = HaloType.Body,
            color = CamColors.TextSoft,
        )
        Spacer(Modifier.height(6.dp))
        Text("${chosen.size} of ${FirstRun.MAX_FAVOURITES} chosen", style = HaloType.SmallStrong, color = LocalAccent.current)
        Spacer(Modifier.height(18.dp))
        tiles.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { (interest, preset) ->
                    val on = preset.id in chosen
                    InterestTile(
                        label = interest.label,
                        preset = preset,
                        on = on,
                        dimmed = !on && chosen.size >= FirstRun.MAX_FAVOURITES,
                        modifier = Modifier.weight(1f),
                    ) { onToggle(preset.id) }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

/** A picture tile: the preset's sample photo in its look, its name over a shade, a gold ring and tick once picked. */
@Composable
private fun InterestTile(label: String, preset: CameraPreset, on: Boolean, dimmed: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val accent = LocalAccent.current
    val picture = rememberPresetPicture(preset)
    val shape = RoundedCornerShape(TILE_CORNER)
    Box(
        modifier
            .aspectRatio(TILE_RATIO)
            .clip(shape)
            .background(CamColors.Card)
            .border(if (on) 3.dp else 1.dp, if (on) accent else CamColors.GlassLine, shape)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onClick() })
            .semantics { contentDescription = label },
    ) {
        picture?.let {
            Image(
                it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = if (dimmed) 0.45f else 1f,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.5f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.7f))),
        )
        Text(
            label,
            style = HaloType.Head,
            color = Color.White.copy(alpha = if (dimmed) 0.6f else 1f),
            modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
        )
        if (on) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(10.dp).size(30.dp).clip(CircleShape).background(accent),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(Duo.Check, tint = CamColors.OnAccent, accent = CamColors.OnAccent, size = 18.dp)
            }
        }
    }
}

@Composable
private fun PageDots(current: Int, count: Int) {
    val accent = LocalAccent.current
    Row(
        modifier = Modifier.semantics { contentDescription = "Page ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { i ->
            Box(
                Modifier
                    .height(6.dp)
                    .width(if (i == current) 18.dp else 6.dp)
                    .clip(CircleShape)
                    .background(if (i == current) accent else CamColors.GlassHigh),
            )
        }
    }
}

private val TILE_CORNER = 24.dp
private const val TILE_RATIO = 0.82f
