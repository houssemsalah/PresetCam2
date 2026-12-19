# Video editor export with Media3 Transformer

This package is the pure Kotlin engine: the timeline model (`Timeline`, `VideoClip`, `AudioTrack`),
every edit (`TimelineEditor`), undo (`EditHistory`), the preview lookup (`TimelineQuery`), the sound
mix (`AudioMix`), transition maths (`TransitionMath`), project files (`TimelineCodec`) and the export
plan (`ExportPlanner` → `ExportPlan`). Nothing here imports Android or Media3, so all of it runs as
JVM unit tests.

This file is the plan for the Android side, which turns an `ExportPlan` into a Media3 `Composition`
and exports it with `Transformer`. It is not built yet because adding Media3 is a dependency change
the integration task owns.

## 1. Dependency (Apache 2.0)

Media3 is licensed Apache 2.0. Newest stable when this was written: **1.11.1** (Sep 2026). Use the
newest 1.11.x or later stable at integration time; keep every `media3-*` artifact on one version.

`gradle/libs.versions.toml`:

```toml
[versions]
media3 = "1.11.1"

[libraries]
media3-transformer = { module = "androidx.media3:media3-transformer", version.ref = "media3" }
media3-effect = { module = "androidx.media3:media3-effect", version.ref = "media3" }
media3-common = { module = "androidx.media3:media3-common", version.ref = "media3" }
# Preview of the same Composition (CompositionPlayer lives in transformer; the view in ui).
media3-ui = { module = "androidx.media3:media3-ui", version.ref = "media3" }
```

`app/build.gradle.kts`:

```kotlin
implementation(libs.media3.transformer)
implementation(libs.media3.effect)
implementation(libs.media3.common)
implementation(libs.media3.ui)
```

Media3 does not depend on CameraX, so the CameraX 1.5.1 pin is not affected. Check release
shrinking (R8) once with `assembleRelease`: Media3 ships its own consumer rules, nothing extra is
expected.

## 2. One `Composition` from one `ExportPlan`

| ExportPlan | Media3 |
|---|---|
| `videoLanes` (1, or 2 with overlapping transitions) | one `EditedMediaItemSequence` per lane |
| `audioLanes` (one per audible extra track) | one more sequence per lane, items with `setRemoveVideo(true)` |
| `LaneItem.Video` | `EditedMediaItem` from `MediaItem.Builder().setUri(sourceUri).setClippingConfiguration(start/end)` |
| `LaneItem.Video.sourceKind == IMAGE` | `MediaItem` with `setImageDurationMs(durationUs / 1000)`, `EditedMediaItem.Builder.setFrameRate(settings.frameRate)` |
| `LaneItem.Video.speed` | `EditedMediaItem.Builder.setSpeed(...)` (pitch kept, 1.11+) |
| `LaneItem.Video.removeAudio` | `EditedMediaItem.Builder.setRemoveAudio(true)` |
| `LaneItem.Gap` | a gap in the sequence (`EditedMediaItemSequence.Builder.addGap(durationUs)`) |
| `LaneItem.*.gain` | `GainEnvelopeAudioProcessor` (new, section 4) in the item's audio effects, after the speed change |
| `LaneItem.Video.dipIn / dipOut` | `DipEffect` (new `GlEffect`, section 3) in the item's video effects |
| `transitions` + `lanePlacement()` | `VideoCompositorSettings` on the `Composition` (section 3) |
| `outputSize`, `settings.frameRate` | `Presentation.createForWidthAndHeight(w, h, layout)` as a composition video effect; `FitMode.FIT` → `LAYOUT_SCALE_TO_FIT`, `FILL` → `LAYOUT_SCALE_TO_FIT_WITH_CROP` |
| `keepHdr` | `Composition.Builder.setHdrMode(HDR_MODE_KEEP_HDR)`, else `HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL` |
| `settings.codec`, `videoBitrate` | `Transformer.Builder.setVideoMimeType(codec.mimeType)`, `setEncoderFactory(DefaultEncoderFactory` with `VideoEncoderSettings.Builder().setBitrate(videoBitrate)`) |
| `settings.audioBitrate` | `AudioEncoderSettings` / `setAudioMimeType(AAC)` |

Points to check against the Media3 version picked (the API names above are from the 1.x line and
moved between minor releases):

1. **Gaps.** If a sequence can't start with a gap in that version, put a short black image item
   (a 16×16 black bitmap through `setImageDurationMs`) in its place. The planner already gives the
   exact length.
2. **Mixed audio in one lane.** Items without sound (photos, muted clips) next to items with sound
   need the sequence's forced audio track option (`experimentalSetForceAudioTrack(true)` in older
   versions); otherwise Media3 refuses mixed track sets.
3. **Draw order.** Confirm which input `VideoCompositorSettings` draws on top. `lanePlacement()`
   takes `higherLaneOnTop`; flip it if lane 0 is drawn last.
4. **Times.** `getOverlaySettings(inputId, presentationTimeUs)` must receive composition time. If
   the version passes item time, add the item's `timelineStartUs` from the plan.

## 3. Picture: transitions and dips

**Overlapping transitions (crossfade, slides, zoom)** use the two-lane A/B layout the planner makes.
A `VideoCompositorSettings` implementation returns, for each lane and time,
`StaticOverlaySettings.Builder().setAlphaScale(p.alpha).setBackgroundFrameAnchor(p.translateX, p.translateY).setScale(p.scale, p.scale)`
from `plan.lanePlacement(lane, presentationTimeUs)`. Outside transition windows every lane gets
the default placement, and the lane that is in a gap has no frame, so the other lane shows alone.

**Wipes** need one small shader on top: a `GlEffect` on the lane that is wiped in or out, which
keeps pixels on one side of `wipeFraction` (from `LanePlacement`) and makes the rest transparent.
Until it exists, draw wipes as crossfades; the plan says so with `ExportWarning.WIPE_NEEDS_SHADER`.

**Dips** (fade through black or white) never need a second lane. `DipEffect` is a time-based effect
on the item: for black, an `RgbMatrix` that scales colour by `1 - amount`; for white, a small
`GlEffect` mixing toward white, because `RgbMatrix` can't add an offset. `amount` rises from 0 to 1
over the last `dipOut.durationUs` of the item and falls from 1 to 0 over the first
`dipIn.durationUs`. These match `TimelineQuery.frameAt`, so preview and export look the same.

## 4. Sound

`GainEnvelopeAudioProcessor` (new, extends `BaseAudioProcessor`) multiplies 16-bit or float PCM by
`envelope.gainAt(positionUs)`, counting position from the item's first output sample. It goes after
the speed change in the item's audio processors, because the envelopes are in output time. When
`envelope.isConstant`, use Media3's own volume handling or skip the processor.

The envelopes already include: clip and track volume, master volume, equal-power crossfades at
overlapping transitions (8 straight segments of a sine/cosine curve), silence through dips, fades on
sound clips, and ducking of the clips' own sound under voiceover tracks with 250 ms ramps.

Media3 mixes all sequences' audio into one track (`AudioMixer`), so music and voice lanes play over
the picture lanes with no extra work. Sound past the end of the video is cut by the planner.

## 5. Running an export

```kotlin
// Media3Exporter (new, Android side). Sketch only.
val plan = (ExportPlanner.plan(timeline, settings) as ExportPlanResult.Ready).plan
val composition = CompositionBuilder(plan, context).build()      // section 2 table
val transformer = Transformer.Builder(context)
    .setVideoMimeType(plan.settings.codec.mimeType)
    .setEncoderFactory(encoderFactory(plan))
    .addListener(listener)                                        // completion and errors
    .build()
transformer.start(composition, outputPath)                       // on the main looper
// Progress: poll transformer.getProgress(ProgressHolder) every 250 ms for the sheet's bar.
```

- Export to app storage first, then insert into MediaStore (`Movies/PresetCam`) with
  `IS_PENDING`, so a failed export leaves nothing in the gallery.
- Show `plan.warnings` and `plan.estimatedBytes` on the export sheet before starting; refuse when
  free space is below 1.2 × the estimate.
- Check the encoder before starting: `EncoderUtil.getSupportedEncoders(mimeType)` and the size and
  frame rate it reports. On the S25 Ultra, HEVC 4K60 10-bit should be available; fall back to
  H.264 or a lower size if not, and tell the user.
- Run as a foreground service (`dataSync` type) with a notification for exports longer than a few
  seconds, so leaving the app doesn't stop it.
- On failure, report `ExportException.errorCode` in plain words (unsupported format, encoder
  failed, out of space) and keep the project.

## 6. Preview

`CompositionPlayer` plays the same `Composition`, so what you see is what exports. For scrubbing
and thumbnails, `TimelineQuery.frameAt` and `thumbnailTimes` give the clip and source time without
building a composition; rebuild the composition only when the timeline changes (debounced about
150 ms during drags), and seek to the playhead after rebuilding.

## 7. Tests at integration

- JVM: everything in this package (already covered).
- Instrumented, on the emulator workflow: export a 3-clip project with a crossfade and a dip and a
  music track; check the output duration equals `plan.durationUs` within one frame, the size equals
  `plan.outputSize`, there is one audio track, and a frame in the middle of the crossfade differs
  from both clips' frames.
- On the phone: an HLG clip from the camera kept as HDR with HEVC, and tone-mapped with H.264.

## 8. Not covered yet

Reverse playback, speed curves (ramps), freeze frames, picture-in-picture and text or sticker
layers. The model leaves room for them: a curve would replace `VideoClip.speed` with keyframes and
`Speed.timelineDuration` with an integral; overlays would be new track types beside `audioTracks`.
