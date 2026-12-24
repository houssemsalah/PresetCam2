package com.presetcam.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.domain.video.AudioChannels
import com.presetcam.domain.video.BitrateLevel
import com.presetcam.domain.video.FrameLines
import com.presetcam.domain.video.MicChoice
import com.presetcam.domain.video.MicProcessing
import com.presetcam.domain.video.ProVideoSettings
import com.presetcam.domain.video.RecorderPlan
import com.presetcam.domain.video.VideoBitrate
import com.presetcam.domain.video.VideoCodec
import com.presetcam.domain.video.WaveformMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import com.presetcam.ui.halo.Duo
import com.presetcam.ui.halo.PhotoShadow
import com.presetcam.ui.halo.PlainIconButton
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.styleASwitchColors
import com.presetcam.ui.theme.CamColors
import kotlin.math.roundToInt

/**
 * Quick monitoring toggles for the Pro HUD (photo and video): zebras, false colour, waveform /
 * parade, RGB histogram, frame lines, audio meters, and the sheet with every setting.
 */
@Composable
fun ProMonitorToggles(
    settings: ProVideoSettings,
    video: Boolean,
    plan: RecorderPlan,
    onChange: ((ProVideoSettings) -> ProVideoSettings) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The chips scroll; the button for every setting stays at the end, so it is never cut off.
    Row(modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Row(
        Modifier.weight(1f).horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HudChip("Zebra ${settings.zebraIre}", settings.zebras) { onChange { it.copy(zebras = !it.zebras) } }
        HudChip("False colour", settings.falseColour) { onChange { it.copy(falseColour = !it.falseColour) } }
        HudChip(
            when (settings.waveform) {
                WaveformMode.OFF, WaveformMode.LUMA -> "Waveform"
                WaveformMode.PARADE -> "Parade"
            },
            settings.waveform != WaveformMode.OFF,
        ) {
            onChange {
                it.copy(
                    waveform = when (it.waveform) {
                        WaveformMode.OFF -> WaveformMode.LUMA
                        WaveformMode.LUMA -> WaveformMode.PARADE
                        WaveformMode.PARADE -> WaveformMode.OFF
                    },
                )
            }
        }
        HudChip("RGB", settings.rgbHistogram) { onChange { it.copy(rgbHistogram = !it.rgbHistogram) } }
        HudChip(if (settings.frameLines == FrameLines.OFF) "Frame lines" else settings.frameLines.label, settings.frameLines != FrameLines.OFF) {
            onChange { it.copy(frameLines = FrameLines.entries[(it.frameLines.ordinal + 1) % FrameLines.entries.size]) }
        }
        if (video) {
            HudChip("Meters", settings.audioMeters) { onChange { it.copy(audioMeters = !it.audioMeters) } }
            HudChip(recordingSummary(settings, plan), settings.proAudio || settings.bitrate != BitrateLevel.AUTO, onClick = onOpenSettings)
        }
    }
    PlainIconButton(Duo.DotsThreeVertical, "More monitoring settings", iconSize = 24.dp, onClick = onOpenSettings)
    }
}

private fun recordingSummary(settings: ProVideoSettings, plan: RecorderPlan): String {
    val rate = if (plan.videoBitrate > 0) VideoBitrate.label(plan.videoBitrate) else "Auto bitrate"
    val audio = if (settings.proAudio) " · Pro audio" else ""
    return "$rate$audio"
}

@Composable
private fun HudChip(label: String, on: Boolean, onClick: () -> Unit) {
    // Style A: plain white text; a tool that is on is a white pill with near-black text.
    Box(
        Modifier
            .height(44.dp)
            .clip(RoundedCornerShape(22.dp))
            .clickable(role = Role.Switch, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = if (on) "On" else "Off" },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = HaloType.Small.copy(shadow = if (on) null else PhotoShadow),
            color = if (on) CamColors.OnAccent else Color.White,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(if (on) Color.White else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 7.dp),
        )
    }
}

/**
 * Every pro video and monitoring setting. Recording options show what the phone will really
 * record (bitrate after the encoder's cap, MB per minute) and why anything was changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProVideoSheet(
    settings: ProVideoSettings,
    plan: RecorderPlan,
    video: Boolean,
    hlg: Boolean,
    microphones: Set<MicChoice>,
    audioGranted: Boolean,
    onChange: ((ProVideoSettings) -> ProVideoSettings) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = CamColors.Card) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (video) {
                Section("Recording")
                Note(
                    buildString {
                        append(if (hlg) "HEVC 10-bit HLG" else "Codec: ${if (plan.videoMime == null) "H.264 (the phone's default)" else plan.codecLabel}")
                        append(" · ")
                        append(if (plan.videoBitrate > 0) VideoBitrate.label(plan.videoBitrate) else "the phone's own bitrate")
                        if (plan.videoBitrate > 0) append(" · about ${VideoBitrate.megabytesPerMinute(plan.videoBitrate, plan.audioBitrate)} MB per minute")
                    },
                )
                Choices("Codec", VideoCodec.entries, settings.codec, { it.label }) { codec -> onChange { it.copy(codec = codec) } }
                Choices("Bitrate", BitrateLevel.entries, settings.bitrate, { it.label }) { level -> onChange { it.copy(bitrate = level) } }
                if (hlg) {
                    Toggle(
                        "Rec.709 viewfinder for HLG",
                        "Shows a normal-contrast view while the file keeps the flat HLG signal for grading",
                        settings.rec709Monitor,
                    ) { on -> onChange { it.copy(rec709Monitor = on) } }
                }
                plan.notes.forEach { Note(it) }

                Section("Audio")
                if (!audioGranted) Note("Microphone permission is off, so videos have no sound")
                Toggle(
                    "Pro audio",
                    "Own input with gain, mic choice, low cut and limiter; mixed into the video when you stop",
                    settings.proAudio,
                ) { on -> onChange { it.copy(proAudio = on) } }
                if (settings.proAudio) {
                    SliderRow(
                        "Gain",
                        if (settings.gainDb > 0) "+${settings.gainDb} dB" else "${settings.gainDb} dB",
                        settings.gainDb.toFloat(),
                        ProVideoSettings.MIN_GAIN_DB.toFloat()..ProVideoSettings.MAX_GAIN_DB.toFloat(),
                    ) { v -> onChange { it.copy(gainDb = v.roundToInt()) } }
                    Choices("Microphone", MicChoice.entries.filter { it in microphones || it == settings.microphone }, settings.microphone, { it.label }) { mic ->
                        onChange { it.copy(microphone = mic) }
                    }
                    Choices("Phone mic sound", MicProcessing.entries, settings.micProcessing, { it.label }) { p -> onChange { it.copy(micProcessing = p) } }
                    Choices("Channels", AudioChannels.entries, settings.audioChannels, { it.label }) { ch -> onChange { it.copy(audioChannels = ch) } }
                    Choices("AAC bitrate", ProVideoSettings.AUDIO_BITRATES, settings.audioBitrateKbps, { "$it kbit/s" }) { kbps ->
                        onChange { it.copy(audioBitrateKbps = kbps) }
                    }
                    Toggle("Low cut (80 Hz)", "Cuts wind rumble and handling noise", settings.lowCut) { on -> onChange { it.copy(lowCut = on) } }
                    Toggle("Limiter", "Keeps loud peaks from clipping after gain", settings.limiter) { on -> onChange { it.copy(limiter = on) } }
                    SliderRow(
                        "Audio delay",
                        "${settings.audioOffsetMs} ms",
                        settings.audioOffsetMs.toFloat(),
                        -ProVideoSettings.MAX_AUDIO_OFFSET_MS.toFloat()..ProVideoSettings.MAX_AUDIO_OFFSET_MS.toFloat(),
                    ) { v -> onChange { it.copy(audioOffsetMs = (v / 10f).roundToInt() * 10) } }
                    Note("Sound is lined up with the picture automatically; use the delay only if a Bluetooth mic still sounds late.")
                }
                Toggle("Audio meters", null, settings.audioMeters) { on -> onChange { it.copy(audioMeters = on) } }
            }

            Section("Monitoring")
            Toggle("Zebras", null, settings.zebras) { on -> onChange { it.copy(zebras = on) } }
            Choices("Zebra level", ProVideoSettings.ZEBRA_STEPS, settings.zebraIre, { "$it IRE" }) { ire -> onChange { it.copy(zebraIre = ire) } }
            Choices("Second zebra (skin)", listOf(0, 55, 60, 65, 70, 75), settings.zebraLowIre, { if (it == 0) "Off" else "$it IRE" }) { ire ->
                onChange { it.copy(zebraLowIre = ire) }
            }
            Toggle("False colour", "Purple crushed, blue shadow, green middle grey, pink skin, yellow near clip, red clipped", settings.falseColour) { on ->
                onChange { it.copy(falseColour = on) }
            }
            Choices("Waveform", WaveformMode.entries, settings.waveform, { it.label }) { mode -> onChange { it.copy(waveform = mode) } }
            Toggle("RGB histogram", null, settings.rgbHistogram) { on -> onChange { it.copy(rgbHistogram = on) } }
            Choices("Frame lines", FrameLines.entries, settings.frameLines, { it.label }) { lines -> onChange { it.copy(frameLines = lines) } }
            Toggle("Shade outside frame lines", null, settings.frameLineShade) { on -> onChange { it.copy(frameLineShade = on) } }
            Note("Monitors read the viewfinder image, so they show what the camera's tone curve and look produce.")
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = CamColors.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun Note(text: String) {
    Text(text, color = CamColors.Secondary, fontSize = 12.sp)
}

@Composable
private fun Toggle(title: String, detail: String?, on: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Switch) { onToggle(!on) },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 14.sp)
            detail?.let { Text(it, color = CamColors.Secondary, fontSize = 11.sp) }
        }
        Switch(
            checked = on,
            onCheckedChange = null,
            colors = styleASwitchColors(),
        )
    }
}

@Composable
private fun <T> Choices(title: String, options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Color.White, fontSize = 14.sp)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { option ->
                val on = option == selected
                Text(
                    label(option),
                    color = if (on) CamColors.OnAccent else Color.White,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (on) CamColors.Accent else Color.White.copy(alpha = 0.1f))
                        .clickable(role = Role.RadioButton) { onSelect(option) }
                        .semantics { contentDescription = "$title ${label(option)}" }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun SliderRow(title: String, value: String, current: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
            Text(value, color = CamColors.Secondary, fontSize = 13.sp)
        }
        ThinSlider(
            value = current,
            onValueChange = onChange,
            valueRange = range,
            modifier = Modifier.semantics {
                contentDescription = title
                stateDescription = value
            },
        )
    }
}
