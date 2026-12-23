package com.presetcam.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.camera.GroupUi
import com.presetcam.camera.TrackingUi
import com.presetcam.domain.scene.GroupStatus
import com.presetcam.domain.scene.SmartScene
import com.presetcam.domain.scene.TrackState
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.motionTween
import com.presetcam.ui.theme.Motion
import kotlinx.coroutines.delay

/**
 * Offers the preset that suits the recognised scene: "Food · Use Food" with a close button.
 * Nothing changes until it is tapped; closing it keeps that scene quiet for a few minutes.
 */
@Composable
fun SceneChip(scene: SmartScene, presetName: String, onUse: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(CamColors.Scrim)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier
                .clickable(onClickLabel = "Use the $presetName preset", onClick = onUse)
                .padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = CamColors.Accent, modifier = Modifier.size(14.dp))
            Text(scene.title, color = Color.White, fontSize = 12.sp)
            Text(
                "Use $presetName",
                color = CamColors.OnAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(CamColors.Accent)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Icon(
            Icons.Outlined.Close,
            contentDescription = "Dismiss suggestion",
            tint = CamColors.Secondary,
            modifier = Modifier
                .clickable(onClick = onDismiss)
                .padding(start = 2.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
                .size(16.dp),
        )
    }
}

/**
 * Says what the group portrait mode is doing. It shows for a few seconds whenever the situation
 * changes; the "too deep" advice stays while it holds, since only the photographer can fix it.
 */
@Composable
fun GroupChip(group: GroupUi, modifier: Modifier = Modifier) {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(group.status, group.faces) {
        visible = true
        if (group.status != GroupStatus.TOO_DEEP) {
            delay(GROUP_CHIP_MS)
            visible = false
        }
    }
    if (!visible) return
    val text = when (group.status) {
        GroupStatus.ALL_SHARP -> "${group.faces} faces in focus"
        GroupStatus.FOCUS_BETWEEN -> "${group.faces} faces · focus set between them"
        GroupStatus.TOO_DEEP -> "Faces at different distances · step back or line up"
    }
    InfoTag(text, modifier.semantics { liveRegion = LiveRegionMode.Polite }, highlight = group.status == GroupStatus.TOO_DEEP)
}

/**
 * The tracked subject's box: accent corner brackets while focus and exposure follow it, dimmed
 * while the match is unsure, and a "Looking for subject" note while it is hidden.
 */
@Composable
fun TrackingOverlay(tracking: TrackingUi?, modifier: Modifier = Modifier) {
    if (tracking == null) return
    val box = tracking.box
    val searching = tracking.state == TrackState.SEARCHING
    val alpha by animateFloatAsState(if (tracking.confident) 1f else 0.5f, motionTween(Motion.SHORT_MS), label = "trackAlpha")
    BoxWithConstraints(
        modifier.fillMaxSize().semantics { contentDescription = if (searching) "Looking for the tracked subject" else "Tracking subject" },
        contentAlignment = AbsoluteAlignment.TopLeft,
    ) {
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        Canvas(Modifier.fillMaxSize().alpha(alpha)) {
            val left = box.left.coerceIn(0f, 1f) * w
            val top = box.top.coerceIn(0f, 1f) * h
            val right = box.right.coerceIn(0f, 1f) * w
            val bottom = box.bottom.coerceIn(0f, 1f) * h
            val arm = minOf(right - left, bottom - top) * 0.28f
            val color = if (searching) Color.White else CamColors.Accent
            val stroke = Stroke(2.dp.toPx(), cap = StrokeCap.Round)
            fun corner(x: Float, y: Float, dx: Float, dy: Float) {
                drawLine(color, Offset(x, y), Offset(x + dx, y), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(x, y), Offset(x, y + dy), stroke.width, StrokeCap.Round)
            }
            corner(left, top, arm, arm)
            corner(right, top, -arm, arm)
            corner(left, bottom, arm, -arm)
            corner(right, bottom, -arm, -arm)
        }
        if (searching) {
            val density = androidx.compose.ui.platform.LocalDensity.current
            val x = with(density) { (box.cx.coerceIn(0f, 1f) * w).toDp() }
            val y = with(density) { (box.bottom.coerceIn(0f, 1f) * h).toDp() }
            Box(Modifier.absoluteOffset(x = x - 60.dp, y = y + 6.dp)) {
                InfoTag("Looking for subject")
            }
        }
    }
}

private const val GROUP_CHIP_MS = 4_000L
