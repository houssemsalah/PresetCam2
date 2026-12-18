# PresetCam built-in presets and looks

Every preset is a real set of camera settings (lens, exposure, white balance, format, frame rate),
not an overlay. Values follow published pro guidance (sources below) and the S25 Ultra probe in
`device-profiles/SM-S938B_android17.json`: 4K records at most 30 fps (24 is native), 60 fps needs
1080p, ISO runs 12–3200, and the phone has no colour-temperature (Kelvin) control.

## Photo

| Preset | Camera | Key settings | Why |
|---|---|---|---|
| Daily | Rear 1x | Auto, natural tone | Everyday baseline |
| Daylight RAW | Rear 1x | RAW+JPEG, daylight WB | Editable files, consistent colour |
| Portrait 3x | Rear 3x | Vendor Portrait (bokeh) | Flattering 70 mm-equivalent framing |
| Portrait 3x natural | Rear 3x | People hint (≥ 1/125 s), Warm film look | Real optics, no fake blur |
| Night | Rear 1x | Vendor Night | Multi-frame handheld night |
| Tripod night RAW | Rear 1x | ISO 100, 2 s, RAW | Lowest noise on a tripod |
| Night city | Rear 1x | EV −1/3, Night tungsten look | Holds neon and street-lamp highlights |
| Golden hour | Rear 1x | RAW+JPEG, EV −1/3, cloudy WB, Golden look | Keeps the warm sky, protects highlights |
| Landscape | Rear 1x | RAW+JPEG, EV −1/3, focus ∞ | Sharp to the horizon |
| Architecture 0.6x | Rear 0.6x | RAW+JPEG, EV −1/3 | Wide interiors and buildings |
| Close-up | Rear 0.6x | Natural look | The ultra-wide focuses closest |
| Food | Rear 2x | EV +1/3, Warm film look | Less distortion, warm and bright, no flash |
| Zoom 5x | Rear 5x | Periscope lens | Native optical stop |
| Action | Rear 1x | ISO 400, 1/1000 s | Freezes fast motion |
| Kids & pets | Rear 1x | 1/500 s, auto ISO | Shutter priority for small fast subjects |
| Concert | Rear 3x | RAW+JPEG, 1/250 s, EV −2/3 | Grain beats blur; stage lights clip easily |

## Selfie (front camera)

| Preset | Key settings | Why |
|---|---|---|
| Selfie natural | EV +1/3, Natural look | True skin tone, no smoothing |
| Selfie bright | Bright & airy look | Clean feed / Stories style |
| Selfie warm glow | Golden look | Sunset glow on skin |
| Selfie portrait | Vendor Portrait (bokeh) | Background blur, front camera |
| Selfie night | Vendor Night | Low-light selfies |

## Video

| Preset | Camera | Settings | Why |
|---|---|---|---|
| Reels 1080p | Rear | 1080p 30, Rich look | Reels/TikTok/Shorts spec (1080x1920 upright) |
| Vlog selfie | Front | 1080p 30, Bright look | Talking-head vlog |
| Cinematic 24 | Rear | 4K 24, 1/48 s (180°), WB locked, Teal & orange | Film motion blur and a blockbuster grade |
| Cinematic flat | Rear | 4K 24, 1/48 s, WB locked, Flat (log) | Low-contrast base for your own grading/LUT |
| Cinematic night | Rear | 4K 24, 1/48 s, tungsten WB, Night tungsten | City lights without orange cast |
| Smooth 60 | Rear | 1080p 60, 1/120 s, WB locked | Slow motion (2.5x) in a 24 fps edit |
| Video 4K60 | Rear | Asks for 4K 60 | The S25 Ultra records 4K at 30 max; the app shows this and records 30 |

In bright daylight a 1/48 s shutter overexposes. Use an ND filter (the standard cinema fix), or
let the app raise the shutter speed (it warns you).

## Looks

Every look is real processing in two stages, with no labels standing in for processing:

1. **Tone (ISP):** a luminance-only curve (`TONEMAP_MODE_CONTRAST_CURVE`): contrast, black lift,
   highlight shoulder. It's the same curve on R, G and B, so it never shifts hue or warms skin.
2. **Colour (GPU):** a `ColorGrade` (`domain/Grade.kt`) run by the shader: white-balance gains
   (warmth/tint), saturation, vibrance and split toning, then **skin-tone protection**. A YCbCr
   skin mask keeps the hue and saturation of skin as the camera captured them and takes only the
   new brightness. With "Protect skin tones" on (the default), every look protects skin at least 80%.

**Intensity** (0–100%) scales both stages; 0% is the camera's own image. Limits:

- The vendor Night and Portrait modes ignore looks: their own pipeline sets the tone.
- RAW (DNG) files are never affected.
- 10-bit HLG video gets the tone curve only; the colour stage is 8-bit and is off there.

| Look | Inspired by |
|---|---|
| Original | No curve |
| Natural | Flatter, highlight-friendly tone (the "natural look" option) |
| Rich | Rich contrast styles (iPhone "Rich Contrast") |
| Bright & airy | Bright feed/selfie edits |
| Warm film | Portra-style warm film emulation |
| Cool | Cool styles (iPhone "Cool") |
| Matte fade | Lifted-black matte (VSCO-style fades) |
| Teal & orange | Blockbuster colour grade |
| Night tungsten | Cool-cast night/street (CineStill-style) |
| Golden hour | Warm sunset tone |
| Flat (log) | Low-contrast base for grading |

## GPU filter: intensity, warmth, tint, saturation, vibrance, black & white, grain

The same OpenGL ES shader (`processing/FilterShaders.kt`) adds the preset's own filter on top of the look's colour grade:

- **Viewfinder and video:** CameraX streams every frame through the shader, so the recorded file
  matches the viewfinder. Grain is animated on video, like film.
- **Photos:** CameraX lets only its own built-in processor filter photos inside its effect pipeline,
  so the saved JPEG goes through the same shader on the GPU right after capture, at full
  resolution. EXIF (orientation, settings, location) is kept, and so is the Ultra HDR gain map on
  Android 14+.
- Grain is sized against the picture's short side, so it looks the same in the viewfinder and in
  a 12 MP photo.
- **Off in:** Night and Portrait (vendor processing), RAW-only photos, and 10-bit HLG video (the
  shader is 8-bit). RAW + JPEG filters the JPEG; the DNG is never touched.

| Preset | Look | Filter |
|---|---|---|
| Mono street | Rich, EV −1/3 | B&W, grain 35 |
| Film 400 | Warm film | Saturation 90%, grain 25 |
| Vivid | Rich | Saturation 125% |
| Muted fade | Matte fade | Saturation 75% |
| Selfie B&W (front) | Rich, EV +1/3 | B&W, grain 15 |
| Cinematic B&W (4K 24, 1/48) | Rich | B&W, grain 30 |
| Cinematic film (4K 24, 1/48) | Teal & orange | Saturation 110%, grain 20 |

## Defaults tuned for natural results

- **Noise reduction: Adaptive.** It follows the live ISO (`SENSOR_SENSITIVITY`) and face detection
  (`STATISTICS_FACES`):
  - ≤ ISO 200: minimal NR, which keeps pores, hair and fabric.
  - ≤ ISO 800: fast NR, with sharpening capped at light on faces.
  - Above ISO 800: high-quality NR, light sharpening, and none on faces.

  It switches only after 15 stable frames, with 20% hysteresis, and never sharpens more than your
  sharpening setting.
- **Flash: Auto.**
- **Shutter priority** (Action 1/1000, Kids & pets 1/500, Concert, cinematic 1/48) adapts to the
  light:
  - In dim light, a photo's shutter slows by at most one stop, and only until ISO 1600. It never
    goes slower than 1/250 for motion, 1/125 for people, or the handheld limit.
  - In very bright light it speeds up instead of overexposing.
  - Video never slows below its set speed.
- **ISO priority** (Tripod night RAW, ISO 100) lengthens the shutter up to the sensor's maximum
  (176 ms on the S25 Ultra), then raises ISO. Handheld, it holds the handheld shutter limit and
  raises ISO (up to 1600) instead.
- **White balance presets** are checked against `CONTROL_AWB_AVAILABLE_MODES`. A preset the camera
  doesn't list falls back to auto, with a notice.
- **Golden hour** uses auto white balance. The warmth comes from the Golden look, which protects
  skin, so faces don't turn orange.

## Sources

- Pro mode basics: [Samsung](https://www.samsung.com/my/support/mobile-devices/how-to-use-pro-mode-for-my-samsung-mobile-device), [Android Central](https://www.androidcentral.com/how-use-your-android-phones-pro-or-manual-camera-mode), [Android Authority](https://www.androidauthority.com/manual-mode-mobile-photography-984189/)
- Cinematic video, 180° shutter: [CineD](https://www.cined.com/10-tips-shoot-cinematic-smartphone-video/), [ProVideo Coalition](https://www.provideocoalition.com/get-180-shutter-speed-smartphone-videos/), [Freewell](https://freewellgear.com/blogs/news/blackmagic-camera-iphone-18-pro-max-log-2-prores-raw-settings)
- Selfies: [Insta360](https://www.insta360.com/blog/tips/8-tips-for-better-smartphone-selfies.html), [Popular Science](https://www.popsci.com/story/diy/take-better-selfies/), [Adorama](https://www.adorama.com/alc/how-to-take-a-better-selfie)
- Looks and film emulation: [VSCO](https://www.vsco.co/features/photo-filters), [Adobe Lightroom film presets](https://www.adobe.com/uk/products/photoshop-lightroom/lightroom-presets/film.html), [Envato Tuts+](https://photography.tutsplus.com/articles/top-film-look-presets-lightroom--cms-37855), [Fuji X Weekly](https://fujixweekly.com/2019/01/06/fujifilm-classic-chrome-film-simulation-recipes/)
- iPhone Photographic Styles: [Cult of Mac](https://www.cultofmac.com/how-to/iphone-photo-styles), [MacRumors](https://www.macrumors.com/guide/iphone-16-photographic-styles/), [Trusted Reviews](https://www.trustedreviews.com/explainer/what-are-ios-photographic-styles-4263951)
- Social video specs: [SocialPilot](https://www.socialpilot.co/blog/social-media-video-sizes), [Influencer Marketing Hub](https://influencermarketinghub.com/instagram-video-size/), [Wyzowl](https://wyzowl.com/social-media-video-specs/)
- Concert and action: [PetaPixel](https://petapixel.com/2017/03/23/camera-settings-concert-photography-beginners/), [DIYPhotography](https://www.diyphotography.net/camera-settings-tips-concert-photography-beginners/), [Nikon](https://imaging.nikon.com/support/digitutor/d500/techniques/201501_12_01_sl.html)
- Food: [Google Store](https://store.google.com/au/magazine/take-great-food-shots-with-pixel?hl=en-GB), [TechRadar](https://www.techradar.com/news/how-to-take-professional-food-photos-with-your-iphone-or-android-phone)
