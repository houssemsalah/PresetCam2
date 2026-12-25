package com.presetcam.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.auto.AutoDecision
import com.presetcam.ui.theme.CamColors

/**
 * Smart Auto's current choice on the viewfinder. Tap to see why it chose it; "Keep these" moves
 * to Photo mode with exactly these settings, so they can be fine-tuned by hand.
 */
@Composable
fun AutoChip(decision: AutoDecision, onKeep: () -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // The tap area is 48 dp tall around the 27 dp chip (the phone run measured 233 x 27).
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable(onClickLabel = if (open) "Hide why" else "Show why") { open = !open }
                .semantics { contentDescription = "Smart Auto: ${decision.summary()}" },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "AUTO  ${decision.summary()}",
                color = Color.White,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(CamColors.Scrim)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        AnimatedVisibility(open) {
            Column(
                Modifier
                    .widthIn(max = 300.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(CamColors.Scrim)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                decision.reasons.forEach { reason -> Text("• $reason", color = Color.White, fontSize = 12.sp) }
                Text(
                    "Keep these settings in Photo",
                    color = CamColors.OnAccent,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(CamColors.Accent)
                        .clickable {
                            open = false
                            onKeep()
                        }
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                )
            }
        }
    }
}
