package com.presetcam.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MotionPhotosOn
import androidx.compose.material.icons.outlined.PanTool
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.camera.GestureUiState
import com.presetcam.camera.PanoramaPhase
import com.presetcam.camera.PanoramaUiState
import com.presetcam.domain.panorama.SweepDirection
import com.presetcam.domain.panorama.SweepHint
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.Motion
import kotlin.math.abs

private const val LEVEL_OK_RAD = 0.035f
/** Turn left before the next frame that moves the target dot from the ring to the screen edge. */
private const val DOT_RANGE_RAD = 0.35f
private const val PITCH_RANGE_RAD = 0.18f

/**
 * The panorama guide over the viewfinder: a level line before the sweep; while sweeping, the
 * panorama so far at the top, a ring in the middle and a dot for the next frame (keep the dot in
 * the ring), and a plain hint when the phone tilts, turns too fast or goes the wrong way.
 */
@Composable
fun PanoramaGuide(state: PanoramaUiState, modifier: Modifier = Modifier) {
    if (!state.armed && state.phase !is PanoramaPhase.Stitching) return
    Box(modifier.fillMaxSize()) {
        when (val phase = state.phase) {
            PanoramaPhase.Ready, is PanoramaPhase.Saved, is PanoramaPhase.Failed -> ReadyGuide(state)
            PanoramaPhase.Sweeping -> SweepingGuide(state)
            is PanoramaPhase.Stitching -> StitchingBadge(phase.progress)
        }
    }
}

@Composable
private fun ReadyGuide(state: PanoramaUiState) {
    val level = abs(state.rollRad) < LEVEL_OK_RAD
    val tint = if (level) CamColors.Accent else Color.White
    Canvas(Modifier.fillMaxSize()) {
        val y = size.height / 2f
        val half = size.width * 0.32f
        drawLine(tint.copy(alpha = 0.9f), Offset(size.width / 2f - half, y), Offset(size.width / 2f - 18f, y), strokeWidth = 3f, cap = StrokeCap.Round)
        drawLine(tint.copy(alpha = 0.9f), Offset(size.width / 2f + 18f, y), Offset(size.width / 2f + half, y), strokeWidth = 3f, cap = StrokeCap.Round)
        drawCircle(tint, radius = 6f, center = Offset(size.width / 2f, y))
    }
    Hint(
        if (level) "Tap the shutter, then turn slowly to one side" else "Hold the phone straight up, then tap the shutter",
        Modifier.padding(bottom = 18.dp),
    )
}

@Composable
private fun SweepingGuide(state: PanoramaUiState) {
    val guide = state.guide
    val sign = if (guide.direction == SweepDirection.LEFT) -1f else 1f
    val dx by animateFloatAsState((guide.toNextRad / DOT_RANGE_RAD).coerceIn(-1f, 1f) * sign, motionTween(Motion.FOLLOW_MS), label = "dotX")
    // Phone pointing higher than at the start: the dot sits lower, so following it brings the phone back.
    val dy by animateFloatAsState((guide.pitchErrorRad / PITCH_RANGE_RAD).coerceIn(-1f, 1f), motionTween(Motion.FOLLOW_MS), label = "dotY")
    val good = guide.hint == SweepHint.NONE
    Column(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .fillMaxWidth(0.86f)
                .height(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(CamColors.Scrim)
                .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(10.dp)),
        ) {
            state.strip?.let { strip ->
                Image(
                    strip.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillHeight,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(3.dp),
                    alignment = if (guide.direction == SweepDirection.LEFT) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft,
                )
            }
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth(guide.progress.coerceIn(0f, 1f))
                    .height(3.dp)
                    .background(CamColors.Accent),
            )
        }
        Text(
            "${guide.frames} ${if (guide.frames == 1) "frame" else "frames"} · tap the shutter to finish",
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 11.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val reachX = maxWidth * 0.40f
        val reachY = maxHeight * 0.22f
        Box(
            Modifier
                .size(46.dp)
                .border(2.dp, if (good) CamColors.Accent else Color.White, CircleShape),
        )
        Box(
            Modifier
                .absoluteOffset(x = reachX * dx, y = reachY * dy)
                .size(18.dp)
                .clip(CircleShape)
                .background(if (good) CamColors.Accent else Color.White),
        )
        if (guide.direction == null) {
            Text("‹      ›", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Light)
        }
    }
    val hint = when (guide.hint) {
        SweepHint.NONE -> null
        SweepHint.START_TURNING -> "Turn slowly to the right or left"
        SweepHint.SLOW_DOWN -> "Slow down"
        SweepHint.TILT_UP -> "Tilt up a little"
        SweepHint.TILT_DOWN -> "Tilt down a little"
        SweepHint.KEEP_LEVEL -> "Keep the phone straight"
        SweepHint.WRONG_WAY -> "Turn the other way"
    }
    hint?.let { Hint(it, Modifier.padding(bottom = 18.dp), alert = guide.hint != SweepHint.START_TURNING) }
}

@Composable
private fun StitchingBadge(progress: Float) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(CamColors.Scrim)
                .padding(horizontal = 22.dp, vertical = 16.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircularProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                color = CamColors.Accent,
                trackColor = Color.White.copy(alpha = 0.2f),
                modifier = Modifier.size(40.dp),
            )
            Text("Joining the panorama", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun Hint(text: String, modifier: Modifier = Modifier, alert: Boolean = false) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        Text(
            text,
            color = if (alert) CamColors.OnAccent else Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            modifier = modifier
                .clip(RoundedCornerShape(10.dp))
                .background(if (alert) CamColors.Accent else CamColors.Scrim)
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * Small status chips for the hands-free extras: motion photo recording, the palm shutter (with a
 * ring that fills while a raised palm is held) and the voice shutter listening.
 */
@Composable
fun CaptureExtrasChips(motionLive: Boolean, gestures: GestureUiState, modifier: Modifier = Modifier) {
    if (!motionLive && !gestures.palmActive && !gestures.voiceListening && gestures.voiceProblem == null) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (motionLive) Chip(Icons.Outlined.MotionPhotosOn, "Motion photo on")
        if (gestures.palmActive) {
            Box(contentAlignment = Alignment.Center) {
                Chip(Icons.Outlined.PanTool, "Palm shutter on")
                if (gestures.palmProgress > 0f) {
                    Canvas(Modifier.size(30.dp)) {
                        drawArc(
                            CamColors.Accent, startAngle = -90f, sweepAngle = 360f * gestures.palmProgress, useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                        )
                    }
                }
            }
        }
        if (gestures.voiceListening) Chip(Icons.Outlined.Mic, "Voice shutter listening")
        gestures.voiceProblem?.let { InfoTag(it) }
    }
}

@Composable
private fun Chip(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(CamColors.Scrim)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}
