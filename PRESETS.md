# PresetCam built-in presets and looks

Every preset is a real set of camera settings (lens, exposure, white balance, format, frame rate),
not an overlay. Values follow published pro guidance (sources below) and the S25 Ultra probe in
`device-profiles/SM-S938B_android17.json`:

- **Lenses:** 0.6x ultra-wide (camera 2, f/1.9, focuses to 5 cm), 1x main (camera 5, f/1.7, 10 cm),
  3x tele (camera 6, really 2.74x, f/2.4, 40 cm), 5x periscope (camera 7, really 5.06x, f/3.4, 80 cm).
- **2x and 10x are crops**, of the main lens and of the periscope. The zoom pills draw them with an
  outline, and a preset at a crop shows "Crop of the Nx lens".
- **Frame rates:** 4K records at most 30 fps (24 is native); 60 fps needs 1080p.
- **Exposure:** ISO runs 12–3200 on the main lens and 50–3200 elsewhere. The longest exposure is
  176 ms on the logical camera and 255 ms on the main lens.
- **No colour-temperature control:** the phone has no Kelvin white balance.

A preset asked for "3x" or "5x" runs at the real lens base (2.74x / 5.06x), so it never pays for a
small digital crop.

Every preset carries **options** that override the global settings for that preset only:

- self-timer;
- capture priority (speed or quality);
- flash or torch;
- video stabilisation and HDR (10-bit HLG) video;
- level, social safe zones and focus peaking;
- vendor-mode strength, where the phone offers it;
- lens choice. **Follow setting** follows "Auto lens switching". **Lock** always uses the lens at the
  preset's zoom. **Auto** lets the camera pick the lens, and the status line shows the lens it really uses.

## Photo

| Preset | Camera | Key settings | Why |
|---|---|---|---|
| Daily | Rear 1x | Auto, Natural look | Everyday baseline |
| Daylight RAW | Rear 1x | RAW+JPEG, daylight WB | Editable files, consistent colour |
| Portrait 3x | Rear 3x | Vendor Portrait (bokeh) | Flattering 61 mm-equivalent framing |
| Portrait 3x warm | Rear 3x | People hint (≥ 1/125 s), Warm film look | Real optics, no fake blur |
| Backlit portrait | Rear 3x | EV +2/3, people hint | Faces against a bright sky or window |
| Night | Rear 1x | Vendor Night | Multi-frame handheld night |
| Tripod night RAW | Rear 1x, lens locked | ISO 100, RAW+JPEG, 16-frame night stack, focus ∞, 2 s timer, level | Lowest noise on a tripod; each frame up to 255 ms on the main lens, then ISO rises. Keeps the first frame as DNG and saves the merged stack as JPEG |
| Night city | Rear 1x | EV −1/3, WB locked, Night tungsten look | Holds neon and street-lamp highlights |
| Moon | Rear 10x (crop of 5x) | ISO 50, 1/250 s, focus ∞, 2 s timer | The moon is sunlit: daylight exposure, not night |
| Golden hour | Rear 1x | RAW+JPEG, EV −1/3, daylight WB, Golden look at 60% | Keeps the warm light instead of auto-correcting it away |
| Landscape | Rear 1x | RAW+JPEG, EV −1/3, hyperfocal focus, level | Sharp from ~1.4 m to the horizon |
| Architecture 0.6x | Rear 0.6x | RAW+JPEG, EV −1/3, level | Wide interiors and buildings |
| Snow & beach | Rear 1x | EV +2/3 | Keeps snow and sand white instead of grey |
| Close-up / macro | Rear 1x, lens Auto | Focus peaking | Starts on the main lens; the Focus enhancer moves to the ultra-wide when you get closer than 10 cm |
| Food | Rear 2x (crop of 1x) | EV +1/3, Fresh food look | Less distortion, bright and appetising, no flash |
| Zoom 5x | Rear 5x | Periscope lens | Native optical stop |
| Action | Rear 1x | 1/1000 s, speed priority | Freezes fast motion |
| Sport 5x | Rear 5x | 1/1000 s, speed priority | Field sports from the stands |
| Kids & pets | Rear 1x | 1/320 s, speed priority | Shutter priority for small fast subjects |
| Concert | Rear 2x (crop of 1x) | RAW+JPEG, 1/250 s, EV −2/3 | The f/1.7 main lens beats the f/2.4 tele in stage light; stage lights clip easily |
| Street zone focus | Rear 1x | Focus fixed at 3 m, 1/500 s, speed priority | No focus hunting: everything from ~1.5 m to far is sharp |

## Selfie (front camera)

| Preset | Key settings | Why |
|---|---|---|
| Selfie natural | EV +1/3, Natural look | True skin tone, no smoothing |
| Selfie bright | EV +1/3, Bright & airy look | Clean feed / Stories style |
| Selfie warm glow | Golden look | Sunset glow on skin |
| Selfie portrait | Vendor Portrait (bokeh) | Background blur, front camera |
| Selfie night | Vendor Night | Low-light selfies |
| Selfie B&W | Rich, EV +1/3, B&W through an orange filter, grain 15 | Smooth skin tones in mono |

"Selfie natural" was always shipped with the Natural look. If yours shows Night tungsten, an earlier
edit was saved over it. Use **Settings → Reset built-in presets**. Version 0.2 stores only the fields
you change, so later app updates still reach every field you did not touch.

## Video

| Preset | Camera | Settings | Why |
|---|---|---|---|
| Reels 1080p | Rear | 1080p 30, Rich look, social safe zones | Reels/TikTok/Shorts spec (1080x1920 upright) |
| Vlog selfie | Front | 1080p 30, Bright look | Talking-head vlog. The front camera has no stabilisation; the app says so |
| Vlog walk | Rear 0.6x | 1080p 30, Super steady | Walking vlog: widest view, strongest stabilisation |
| Cinematic 24 | Rear | 4K 24, 1/48 s (180°), WB locked, Teal & orange | Film motion blur and a blockbuster grade |
| Cinematic flat | Rear | 4K 24, 1/48 s, WB locked, Flat, 10-bit HLG | Low-contrast base for your own grading/LUT |
| Cinematic night | Rear | 4K 24, 1/48 s, tungsten WB, Night tungsten | City lights without orange cast |
| Cinematic B&W | Rear | 4K 24, 1/48 s, Rich, B&W, grain 30 | Monochrome film look |
| Cinematic film | Rear | 4K 24, 1/48 s, Teal & orange, saturation 110%, grain 20 | Graded film look |
| Smooth 60 | Rear | 1080p 60, 1/120 s, WB locked | Slow motion (2.5x) in a 24 fps edit |
| Slow-mo 240 | Rear | 1080p, 240 fps high-speed session, plays 8x slower | Real slow motion; auto exposure only, needs strong light |
| Selfie beauty | Front | Phone's face retouch at strength 40, Soft glow tone curve | Smoothed, flattering selfies; strength adjustable live |
| Beauty portrait | Rear | Face retouch at strength 30, Soft glow | Flattering portraits on the sharper rear camera |
| Vivid everyday | Rear | Vivid pop look: bright shadows, punchy colour, skin protected | The bright phone-camera look |
| True tone | Rear | True tone look: natural contrast, a touch warm | Believable, rich colour |
| Slow-mo 120 | Rear + front | 1080p, 120 fps high-speed session, plays 4x slower | Slow motion indoors or on the selfie camera |
| HDR 60 | Rear | 1080p 60, 10-bit HLG, Super steady | Bright, high-range clips for HDR screens |
| Video 4K30 | Rear | 4K 30, WB locked | Highest resolution at the highest frame rate this phone records in 4K (was "Video 4K60", which this phone cannot do; id `builtin.video_4k30` since 0.7.1, old id migrated) |

A cinematic preset keeps its 180° shutter. In daylight a 1/48 s shutter lets in too much light, so
the app keeps the shutter and tells you how many stops of ND filter you need (for example
"Too bright by 3 stops: use an ND8 filter"). It never ruins the motion blur by speeding up the
shutter. In the dark it may open up to the whole frame time (1/24 s) once ISO reaches 1600.

## Looks

Every look is real processing in two stages, with no labels standing in for processing:

1. **Tone (ISP):** a luminance-only curve (`TONEMAP_MODE_CONTRAST_CURVE`): contrast, black lift,
   highlight shoulder. It's the same curve on R, G and B, so it never shifts hue or warms skin.
   "Original" sends no curve: the camera's own high-quality tone map is used. 10-bit HLG video
   also keeps the camera's tone map, because a gamma-space curve would break the HLG transfer.
2. **Colour (GPU):** a `ColorGrade` (`domain/Grade.kt`) run by the shader: white-balance gains
   (warmth/tint), saturation, vibrance, split toning and a black-and-white mix with a colour
   filter (neutral, yellow, orange, red, green). Then comes **skin-tone protection**: a YCbCr skin
   mask keeps the hue and saturation of skin as the camera captured them and takes only the new
   brightness. With "Protect skin tones" on (the default), every look that shifts hue (warmth,
   tint or split toning) protects skin at least 80%. Neutral and black-and-white grades skip the
   mask, since there is no hue shift to protect against.

**Intensity** (0–100%) scales both stages; 0% is the camera's own image. Limits:

- The vendor Night and Portrait modes ignore looks: their own pipeline sets the tone.
- RAW (DNG) files are never affected.
- 10-bit HLG video gets no colour stage (the shader is 8-bit).
- Ultra HDR photos need CameraX's own pipeline. A preset whose look needs the GPU colour stage
  saves a standard JPEG, and the info sheet says why.

| Look | What it does |
|---|---|
| Original | The camera's own tone and contrast, unchanged |
| Natural | Gentle contrast, soft highlight roll-off, true colour |
| Rich contrast | Deeper shadows, punchier midtones, skin kept natural |
| Bright & airy | Lifted shadows and midtones for light, clean selfies and food |
| Warm film | Slightly warm, soft contrast, lifted blacks (Portra-style) |
| Cool | Clean, cooler whites |
| Matte fade | Faded blacks, soft whites, muted colour |
| Teal & orange | Cinematic split toning with skin tones protected |
| Night tungsten | Cool night shadows, warm lights, lifted blacks (CineStill-style) |
| Golden hour | Warm light without orange skin |
| Flat | Low-contrast, low-saturation base for grading later (PresetCam's own curve, not a camera Log profile) |
| Fresh food | Rich contrast, clean blacks, a touch warm and vivid |
| Soft pastel | Lifted shadows, early highlight roll-off, soft colour |
| Tungsten cinema | Cool balance, warm highlights, lifted blacks |
| Bleach bypass | High contrast, low saturation, silvery highlights |
| Mono red filter | Black and white through a red filter: dark skies, bright skin |
| Toned mono | Black and white with warm-toned shadows |

## GPU filter: intensity, warmth, tint, saturation, vibrance, black & white, grain

The same OpenGL ES shader (`processing/FilterShaders.kt`) adds the preset's own filter on top of the look's colour grade:

- **Viewfinder and video:** CameraX streams every frame through the shader, so the recorded file
  matches the viewfinder. Grain is animated on video, like film.
- **Photos:** the saved JPEG goes through the same shader on the GPU right after capture, at full
  resolution, and only when the grade really changes pixels. EXIF (orientation, settings,
  location) is kept, and the preset name is written into the EXIF description.
- Grain is sized against the picture's short side, so it looks the same in the viewfinder and in
  a 12 MP photo.
- **Off in:** Night and Portrait (vendor processing), RAW-only photos, and 10-bit HLG video (the
  shader is 8-bit). RAW + JPEG filters the JPEG; the DNG is never touched.

| Preset | Look | Filter |
|---|---|---|
| Mono street | Rich, EV −1/3 | B&W through a yellow filter, grain 35 |
| Film 400 | Warm film | Saturation 90%, grain 25 |
| Vivid | Rich | Saturation 106% |
| Muted fade | Matte fade | Saturation 75% |
| Selfie B&W (front) | Rich, EV +1/3 | B&W through an orange filter, grain 15 |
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
- **Flash: Auto** (kept as you asked). Any preset can set its own flash or torch.
- **Handheld rule:** the shutter is no longer than 1 / (2 × the 35 mm-equivalent focal length). For
  example, 1/44 s at 22 mm or 1/226 s at 113 mm. For a static subject on a lens whose optical
  stabilisation reports on, two stops longer.
- **Locked lenses use their own limits:** ISO and exposure range, aperture and closest focus. Metering
  taken on another lens is corrected for the aperture difference ((N_target / N_metered)²).
- **Shutter priority** (Action 1/1000, Kids & pets 1/320, Concert 1/250, Street 1/500):
  - In dim light, a photo's shutter slows by at most one stop, and only until ISO 1600. It never
    goes slower than 1/250 for motion, 1/125 for people, or the handheld limit.
  - In very bright light a photo's shutter speeds up instead of overexposing.
  - Video keeps its shutter; see the ND note above.
- **ISO priority** (Tripod night RAW, ISO 100) lengthens the shutter up to the lens's maximum (255 ms
  on the main lens), then raises ISO. Handheld, it holds the handheld shutter limit and raises ISO
  (up to 1600) instead.
- **Exposure warnings:** when the fixed values miss the metered exposure by a third of a stop or
  more, the plan says "Too dark by N stops" or "Too bright by N stops".
- **White balance presets** are checked against `CONTROL_AWB_AVAILABLE_MODES`. A preset the camera
  doesn't list falls back to auto, with a notice.

## Sources

- Pro mode basics: [Samsung](https://www.samsung.com/my/support/mobile-devices/how-to-use-pro-mode-for-my-samsung-mobile-device), [Android Central](https://www.androidcentral.com/how-use-your-android-phones-pro-or-manual-camera-mode), [Android Authority](https://www.androidauthority.com/manual-mode-mobile-photography-984189/)
- Cinematic video, 180° shutter: [CineD](https://www.cined.com/10-tips-shoot-cinematic-smartphone-video/), [ProVideo Coalition](https://www.provideocoalition.com/get-180-shutter-speed-smartphone-videos/), [Freewell](https://freewellgear.com/blogs/news/blackmagic-camera-iphone-18-pro-max-log-2-prores-raw-settings)
- Selfies: [Insta360](https://www.insta360.com/blog/tips/8-tips-for-better-smartphone-selfies.html), [Popular Science](https://www.popsci.com/story/diy/take-better-selfies/), [Adorama](https://www.adorama.com/alc/how-to-take-a-better-selfie)
- Looks and film emulation: [VSCO](https://www.vsco.co/features/photo-filters), [Adobe Lightroom film presets](https://www.adobe.com/uk/products/photoshop-lightroom/lightroom-presets/film.html), [Envato Tuts+](https://photography.tutsplus.com/articles/top-film-look-presets-lightroom--cms-37855), [Fuji X Weekly](https://fujixweekly.com/2019/01/06/fujifilm-classic-chrome-film-simulation-recipes/)
- iPhone Photographic Styles: [Cult of Mac](https://www.cultofmac.com/how-to/iphone-photo-styles), [MacRumors](https://www.macrumors.com/guide/iphone-16-photographic-styles/), [Trusted Reviews](https://www.trustedreviews.com/explainer/what-are-ios-photographic-styles-4263951)
- Social video specs: [SocialPilot](https://www.socialpilot.co/blog/social-media-video-sizes), [Influencer Marketing Hub](https://influencermarketinghub.com/instagram-video-size/), [Wyzowl](https://wyzowl.com/social-media-video-specs/)
- Concert and action: [PetaPixel](https://petapixel.com/2017/03/23/camera-settings-concert-photography-beginners/), [DIYPhotography](https://www.diyphotography.net/camera-settings-tips-concert-photography-beginners/), [Nikon](https://imaging.nikon.com/support/digitutor/d500/techniques/201501_12_01_sl.html)
- Food: [Google Store](https://store.google.com/au/magazine/take-great-food-shots-with-pixel?hl=en-GB), [TechRadar](https://www.techradar.com/news/how-to-take-professional-food-photos-with-your-iphone-or-android-phone)
