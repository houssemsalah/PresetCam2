package com.presetcam.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.presetcam.R
import com.presetcam.domain.CameraPreset
import com.presetcam.ui.halo.AccentButton
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.DuoIcon
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType

/**
 * The welcome screen (docs/v2-plus, screen 01, in the "Clean line" style of STYLE-A.md):
 * "What do you love to shoot?" over six photo tiles in two staggered columns, and one white
 * "Start shooting" button. Each tile is a built-in preset; picked tiles (up to
 * [FirstRun.MAX_FAVOURITES]) get a white border and tick, and their presets go to the front of the
 * ring. Shown once, after the camera permission is granted. "Start shooting" and the system Back
 * gesture both end it through [onFinish], which the caller uses to record it as seen
 * ([FirstRunStore.markSeen]); [onFavourites] receives the picks just before.
 *
 * Accessibility: each tile is a checkbox with its name; the title is a heading; the button is
 * 56 dp high; the page scrolls instead of clipping with large fonts.
 */
@Composable
fun FirstRunTour(
    seenVersion: Int,
    presets: List<CameraPreset>,
    onFavourites: (List<String>) -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tiles = remember(presets) { FirstRun.interestsFor(presets.map { it.id }.toSet()) }
    val show = FirstRun.offerFavouritesStep(seenVersion) && tiles.isNotEmpty()
    if (!show) {
        // Nothing to show (the caller should not have shown it): close it once, as a side effect.
        LaunchedEffect(Unit) { onFinish() }
        return
    }
    var chosen by remember {
        mutableStateOf(FirstRun.initialPicks(presets.filter { it.favourite }.map { it.id }.toSet(), tiles))
    }
    val finish = {
        onFavourites(chosen)
        onFinish()
    }
    BackHandler(onBack = finish)

    Box(modifier.fillMaxSize().background(CamColors.Ink)) {
        Image(
            painterResource(R.drawable.v2_welcome_backdrop),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(Modifier.fillMaxSize().background(CamColors.Ink.copy(alpha = BACKDROP_SCRIM)))
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = SIDE),
            ) {
                Spacer(Modifier.height(TITLE_TOP))
                Text(
                    "What do you love\nto shoot?",
                    style = HaloType.Display,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "We set up your Halo with presets to match.",
                    style = HaloType.Body,
                    color = CamColors.TextSoft,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
                Spacer(Modifier.height(16.dp))
                WelcomeTiles(tiles = tiles, chosen = chosen, onToggle = { id -> chosen = FirstRun.toggle(chosen, id) })
                Spacer(Modifier.height(16.dp))
            }
            AccentButton(
                label = "Start shooting",
                height = 56.dp,
                side = 28.dp,
                modifier = Modifier.fillMaxWidth().padding(start = SIDE, end = SIDE, top = 16.dp, bottom = 16.dp),
                onClick = finish,
            )
        }
    }
}

/** The two staggered columns of the design: tall, short, short on the left; short, tall, short on the right. */
@Composable
private fun WelcomeTiles(tiles: List<FirstRun.Interest>, chosen: List<String>, onToggle: (String) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val column = (maxWidth - GAP) / 2
        val byLabel = tiles.associateBy { it.label }
        Row(horizontalArrangement = Arrangement.spacedBy(GAP)) {
            Column(Modifier.width(column), verticalArrangement = Arrangement.spacedBy(GAP)) {
                LEFT.forEach { (label, height) -> byLabel[label]?.let { Tile(it, height, chosen, onToggle) } }
            }
            Column(Modifier.width(column), verticalArrangement = Arrangement.spacedBy(GAP)) {
                RIGHT.forEach { (label, height) -> byLabel[label]?.let { Tile(it, height, chosen, onToggle) } }
            }
        }
    }
}

@Composable
private fun Tile(interest: FirstRun.Interest, height: Dp, chosen: List<String>, onToggle: (String) -> Unit) {
    val on = interest.presetId in chosen
    val dimmed = !on && chosen.size >= FirstRun.MAX_FAVOURITES
    val shape = RoundedCornerShape(TILE_CORNER)
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(CamColors.Card)
            .then(if (on) Modifier.border(PICKED_BORDER, Color.White, shape) else Modifier)
            .toggleable(value = on, role = Role.Checkbox, onValueChange = { onToggle(interest.presetId) })
            .semantics { contentDescription = interest.label },
    ) {
        Image(
            painterResource(photoOf(interest.label)),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = if (dimmed) DIMMED else 1f,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(SHADE)
                .background(Brush.verticalGradient(0f to Color.Transparent, 1f to CamColors.Ink.copy(alpha = 0.8f))),
        )
        Text(
            interest.label,
            style = HaloType.Head,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = 12.dp),
        )
        if (on) {
            Box(
                Modifier.align(Alignment.TopEnd).padding(12.dp).size(34.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                DuoIcon(Duo.Check, tint = CamColors.OnAccent, size = 20.dp)
            }
        }
    }
}

@DrawableRes
private fun photoOf(label: String): Int = when (label) {
    "Sunsets" -> R.drawable.v2_welcome_sunsets
    "Pets" -> R.drawable.v2_welcome_pets
    "Night" -> R.drawable.v2_welcome_night
    "Food" -> R.drawable.v2_welcome_food
    "Travel" -> R.drawable.v2_welcome_travel
    else -> R.drawable.v2_welcome_street
}

/** Tile heights from the design (dp at 412 dp wide), by column. */
private val LEFT = listOf("Sunsets" to 220.dp, "Food" to 160.dp, "Travel" to 172.dp)
private val RIGHT = listOf("Pets" to 160.dp, "Night" to 220.dp, "Street" to 172.dp)

private val SIDE = 16.dp
private val GAP = 12.dp
private val TITLE_TOP = 24.dp
private val TILE_CORNER = 32.dp
private val PICKED_BORDER = 4.dp
private val SHADE = 70.dp
private const val DIMMED = 0.45f
private const val BACKDROP_SCRIM = 0.6f
