package com.presetcam.ui.halo

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.presetcam.camera.RecordingState
import com.presetcam.domain.video.AudioLevel
import com.presetcam.ui.components.RecordingClock
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent
import kotlinx.coroutines.delay

/** One fact about the photo to come; the [lit] ones wear the accent. */
internal data class InfoFact(val text: String, val lit: Boolean = false, val spoken: String = text)

/** The line above the photo: "Light +0.7 · 3:4 · HDR". Read out as one status. */
@Composable
internal fun CaptureInfo(facts: List<InfoFact>, modifier: Modifier = Modifier) {
    Row(
        modifier.clearAndSetSemantics { contentDescription = "Status: " + facts.joinToString(", ") { it.spoken } },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Facts(facts) }
}

@Composable
private fun RowScope.Facts(facts: List<InfoFact>, strong: Boolean = false) {
    facts.forEachIndexed { index, fact ->
        val style = if (strong) HaloType.SmallStrong else HaloType.Micro
        if (index > 0) Text("·", style = style, color = CamColors.TextFaint)
        Text(
            fact.text,
            style = style,
            color = if (fact.lit) LocalAccent.current else if (strong) Color.White else CamColors.TextSoft,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

/** What the video really records, on glass: "4K 30 · HLG · Steady". */
@Composable
internal fun FormatPill(facts: List<InfoFact>, modifier: Modifier = Modifier) {
    Row(
        modifier
            .height(32.dp)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .padding(horizontal = 16.dp)
            .clearAndSetSemantics { contentDescription = "Status: " + facts.joinToString(", ") { it.spoken } },
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Facts(facts, strong = true) }
}

/**
 * The recording time, there before the recording starts so the eye knows where to look. The time
 * shown ticks every second, but what TalkBack hears changes only every ten ([RecordingClock]).
 * It reads the recording itself, so a tick recomposes only this pill.
 */
@Composable
internal fun RecordingPill(recording: State<RecordingState>, modifier: Modifier = Modifier) {
    val elapsed = (recording.value as? RecordingState.Recording)?.elapsedNanos
    val running = elapsed != null
    Row(
        modifier
            .height(48.dp)
            .widthIn(min = 160.dp)
            .clip(CircleShape)
            .background(if (running) CamColors.Record else CamColors.Glass)
            .then(if (running) Modifier else Modifier.border(1.dp, CamColors.GlassLine, CircleShape))
            .padding(horizontal = 20.dp)
            .testTag(if (running) "recording_timer" else "recording_ready")
            .clearAndSetSemantics {
                if (elapsed != null) {
                    contentDescription = RecordingClock.spoken(elapsed)
                    liveRegion = LiveRegionMode.Polite
                }
            },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Ink on red reads better than white on it (5.9:1 against 3.4:1).
        val ink = if (running) CamColors.Ink else Color.White
        Box(Modifier.size(10.dp).background(if (running) ink else CamColors.Record, CircleShape))
        Text(RecordingClock.display(elapsed ?: 0L), style = HaloType.Head.copy(fontFeatureSettings = "tnum"), color = ink, maxLines = 1)
    }
}

/** The sound going into the video, as it is recorded: silence is a flat line. */
@Composable
internal fun SoundPill(level: State<AudioLevel?>, modifier: Modifier = Modifier) {
    val accent = LocalAccent.current
    var bars by remember { mutableStateOf(FloatArray(SOUND_BARS)) }
    LaunchedEffect(level) {
        while (true) {
            val db = level.value?.peakDb?.maxOrNull() ?: AudioLevel.SILENCE_DB
            bars = bars.copyOfRange(1, SOUND_BARS) + (1f - db / AudioLevel.SILENCE_DB).coerceIn(0f, 1f)
            delay(SOUND_STEP_MS)
        }
    }
    Row(
        modifier
            .size(220.dp, 52.dp)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .semantics { contentDescription = "Sound is being recorded" },
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(Duo.Microphone, accent = accent, size = 20.dp)
        Canvas(Modifier.width(150.dp).height(36.dp)) {
            val step = size.width / SOUND_BARS
            val width = 3.dp.toPx()
            bars.forEachIndexed { index, loud ->
                val half = (2.dp.toPx() + loud * (size.height - 4.dp.toPx())) / 2
                val x = index * step + width / 2
                val middle = size.height / 2
                drawLine(if (loud > 0f) accent else Color.White.copy(alpha = 0.35f), Offset(x, middle - half), Offset(x, middle + half), width, StrokeCap.Round)
            }
        }
    }
}

/** "Sunset found · Try Golden hour", on glass over the photo's lower edge. */
@Composable
internal fun SuggestionPill(
    icon: Duo,
    title: String,
    action: String,
    accent: Color,
    onUse: () -> Unit,
    modifier: Modifier = Modifier,
    onDismiss: (() -> Unit)? = null,
) {
    Row(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(CamColors.Glass)
            .border(1.dp, CamColors.GlassLine, CircleShape)
            .padding(start = 14.dp, end = if (onDismiss == null) 8.dp else 0.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DuoIcon(icon, accent = accent, size = 22.dp)
        Text(title, style = HaloType.Label, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
        // The disc is 34 dp high; the touch area takes the pill's full height.
        Box(Modifier.height(48.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onUse), contentAlignment = Alignment.Center) {
            Box(Modifier.height(34.dp).background(accent, CircleShape).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(action, style = HaloType.SmallStrong, color = CamColors.OnAccent, maxLines = 1, softWrap = false)
            }
        }
        onDismiss?.let { PlainIconButton(Duo.X, "Dismiss suggestion", Modifier.width(44.dp), tint = CamColors.TextSoft, iconSize = 18.dp, onClick = it) }
    }
}

private const val SOUND_BARS = 30
private const val SOUND_STEP_MS = 90L
