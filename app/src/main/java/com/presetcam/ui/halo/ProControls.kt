package com.presetcam.ui.halo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.presetcam.ui.components.FitText
import com.presetcam.domain.CameraCapabilities
import com.presetcam.domain.CameraPreset
import com.presetcam.domain.ExposurePlanner
import com.presetcam.domain.FocusSetting
import com.presetcam.domain.ViewLocks
import com.presetcam.domain.WhiteBalance
import com.presetcam.ui.theme.CamColors
import com.presetcam.ui.theme.HaloType
import com.presetcam.ui.theme.LocalAccent

/** Pro's values on one glass card, lying on the photo's lower edge. The lit one is on the dial. */
@Composable
internal fun ProValues(values: List<ProValue>, chosen: ProParam, onChoose: (ProParam) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(64.dp)
            .clip(CARD)
            .background(CamColors.Glass)
            .padding(horizontal = 5.dp, vertical = 4.dp)
            .semantics { contentDescription = "Pro values" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        values.forEach { value ->
            val active = value.param == chosen
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(VALUE)
                    .background(if (active) Color.White else Color.Transparent)
                    .clickable(role = Role.Tab) { onChoose(value.param) }
                    .semantics(mergeDescendants = true) {
                        selected = active
                        contentDescription = "${value.param.label} ${value.text}"
                    },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                // Design 07: a small label over a medium-weight value; a long value shrinks to fit its cell.
                FitText(value.param.label, style = HaloType.Small, color = if (active) CamColors.OnAccent else CamColors.TextSoft, minSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
                FitText(
                    value.text,
                    style = HaloType.Body,
                    color = if (active) CamColors.OnAccent else Color.White,
                    minSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

/** The dial around the shutter: the chosen value large in its middle, turned with a sideways drag. */
@Composable
internal fun ProDial(scale: ProScale, onStop: (Int) -> Unit, modifier: Modifier = Modifier, sides: @Composable BoxScope.() -> Unit = {}, shutter: @Composable BoxScope.() -> Unit) {
    val count = scale.labels.size
    val index = scale.index ?: scale.startAt
    val shape = DialShape.aroundShutter(count)
    val state = rememberDialState(index, key = scale.param)
    Box(
        modifier.fillMaxWidth().dialDrag(state, shape, count, "${scale.name} dial", scale.title, scale.enabled, onStop).padding(bottom = 6.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        // On Auto nothing has been turned, so no part of the ring is lit.
        ArcDial(state, shape, count, if (scale.index == null) index else scale.origin, Modifier.fillMaxWidth().height(DIAL_HEIGHT), enabled = scale.enabled)
        Text(
            scale.title,
            style = HaloType.Title,
            color = LocalAccent.current.copy(alpha = if (scale.enabled) 1f else 0.6f),
            maxLines = 1,
            modifier = Modifier.padding(top = 42.dp).semantics { liveRegion = LiveRegionMode.Polite },
        )
        Box(Modifier.padding(top = 80.dp), contentAlignment = Alignment.TopCenter, content = shutter)
        Box(Modifier.fillMaxWidth().height(DIAL_HEIGHT)) { sides() }
    }
}

/** The light sources, the lock and the tint, for the white balance on the dial. */
@Composable
internal fun LightSources(
    param: ProParam,
    preset: CameraPreset,
    caps: CameraCapabilities,
    onParam: (ProParam) -> Unit,
    onChange: ((CameraPreset) -> CameraPreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        OverPhotoChip("Lock", preset.whiteBalance == WhiteBalance.Locked) { onParam(ProParam.WB); onChange { it.copy(whiteBalance = WhiteBalance.Locked) } }
        OverPhotoChip("Tint", param == ProParam.TINT) {
            onChange { it.copy(whiteBalance = ProScales.kelvin(it.whiteBalance)) }
            onParam(if (param == ProParam.TINT) ProParam.WB else ProParam.TINT)
        }
        ExposurePlanner.whiteBalanceChoices(caps).forEach { source ->
            OverPhotoChip(source.short(), (preset.whiteBalance as? WhiteBalance.Preset)?.illuminant == source) {
                onParam(ProParam.WB)
                onChange { it.copy(whiteBalance = WhiteBalance.Preset(source)) }
            }
        }
        if (caps.wbCalibration == null && preset.whiteBalance is WhiteBalance.Kelvin) GlassTag("Nearest preset on this camera")
    }
}

/** A round choice beside the shutter with its name under it: back to automatic, peaking, a lock. */
@Composable
internal fun SideDisc(label: String, active: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable (Color) -> Unit, onClick: () -> Unit) {
    val ink = (if (active) CamColors.OnAccent else Color.White).copy(alpha = if (enabled) 1f else 0.4f)
    Column(
        modifier
            .width(76.dp)
            .clip(VALUE)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { selected = active },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            // Style A: a white disc only for the lit choice; the others are bare icons.
            Modifier.size(52.dp).background(if (active) Color.White else Color.Transparent, CircleShape),
            contentAlignment = Alignment.Center,
        ) { content(ink) }
        Text(label, style = HaloType.Micro.copy(shadow = PhotoShadow), color = Color.White.copy(alpha = if (enabled) 1f else 0.5f), maxLines = 1)
    }
}

/** What stands beside the shutter for the value on the dial: automatic on the left, its own tool on the right. */
@Composable
internal fun BoxScope.ProSides(
    param: ProParam,
    preset: CameraPreset,
    manualExposure: Boolean,
    locks: ViewLocks,
    sourcesOpen: Boolean,
    onSources: () -> Unit,
    onLocks: (exposure: Boolean, focus: Boolean) -> Unit,
    onParam: (ProParam) -> Unit,
    onChange: ((CameraPreset) -> CameraPreset) -> Unit,
) {
    val left = Modifier.align(Alignment.BottomStart).padding(start = 26.dp)
    val right = Modifier.align(Alignment.BottomEnd).padding(end = 26.dp)
    val letter: @Composable (Color) -> Unit = { ink -> Text("A", style = HaloType.Head, color = ink) }
    when (param) {
        ProParam.ISO -> SideDisc("Auto", preset.exposure.iso == null, left, content = letter) { onChange { it.copy(exposure = it.exposure.copy(iso = null)) } }
        ProParam.SPEED -> SideDisc("Auto", preset.exposure.shutterNanos == null, left, content = letter) {
            onChange { it.copy(exposure = it.exposure.copy(shutterNanos = null)) }
        }
        ProParam.EV -> SideDisc("Reset", false, left, enabled = preset.exposure.evThirds != 0, content = { DuoIcon(Duo.ArrowUUpLeft, tint = it, size = 22.dp) }) {
            onChange { it.copy(exposure = it.exposure.copy(evThirds = 0)) }
        }
        ProParam.FOCUS -> {
            SideDisc("Auto", preset.focus == FocusSetting.Auto, left, content = letter) { onChange { it.copy(focus = FocusSetting.Auto) } }
            SideDisc("Peaking", preset.options.focusPeaking, right, content = { DuoIcon(Duo.Mountains, tint = it, accent = it, size = 24.dp) }) {
                onChange { it.copy(options = it.options.copy(focusPeaking = !it.options.focusPeaking)) }
            }
        }
        ProParam.WB, ProParam.TINT -> {
            SideDisc("Auto", preset.whiteBalance == WhiteBalance.Auto, left, content = letter) { onParam(ProParam.WB); onChange { it.copy(whiteBalance = WhiteBalance.Auto) } }
            SideDisc("Light", sourcesOpen, right, content = { DuoIcon(Duo.Sun, tint = it, accent = it, size = 24.dp) }, onClick = onSources)
        }
        ProParam.METER -> {
            SideDisc("Lock light", locks.exposure, left, enabled = !manualExposure, content = { DuoIcon(Duo.SunDim, tint = it, accent = it, size = 24.dp) }) {
                onLocks(!locks.exposure, locks.focus)
            }
            SideDisc("Lock focus", locks.focus, right, enabled = preset.focus == FocusSetting.Auto, content = { DuoIcon(Duo.Scan, tint = it, accent = it, size = 24.dp) }) {
                onLocks(locks.exposure, !locks.focus)
            }
        }
    }
}

/** A small choice on glass over the photo: 36 dp high in a 48 dp touch area. */
@Composable
internal fun OverPhotoChip(label: String, active: Boolean, modifier: Modifier = Modifier, enabled: Boolean = true, role: Role = Role.Button, onClick: () -> Unit) {
    Box(
        modifier
            .height(48.dp)
            .clip(CAPSULE)
            .clickable(enabled = enabled, role = role, onClick = onClick)
            .semantics(mergeDescendants = true) { selected = active },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .height(36.dp)
                .clip(CAPSULE)
                .background(if (active) Color.White else Color.Transparent)
                .padding(horizontal = 14.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label,
                style = if (active) HaloType.SmallStrong else HaloType.SmallStrong.copy(shadow = PhotoShadow),
                color = (if (active) CamColors.OnAccent else Color.White).copy(alpha = if (enabled) 1f else 0.5f),
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

private val CAPSULE = RoundedCornerShape(percent = 50)
private val CARD = RoundedCornerShape(24.dp)
private val VALUE = RoundedCornerShape(20.dp)
private val DIAL_HEIGHT = 176.dp
