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

Looks are per-channel tone curves applied by the camera's ISP (`TONEMAP_MODE_CONTRAST_CURVE`). They
are real: they reach the preview, the photo and the video file. Limits:

- A tone curve can change contrast, brightness and colour balance per channel. It **cannot** change
  saturation, make black and white, add grain or halation. Those need the GPU stage (planned).
- The vendor Night and Portrait modes ignore looks: their own pipeline sets the tone.
- RAW (DNG) files are never affected.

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

## Sources

- Pro mode basics: [Samsung](https://www.samsung.com/my/support/mobile-devices/how-to-use-pro-mode-for-my-samsung-mobile-device), [Android Central](https://www.androidcentral.com/how-use-your-android-phones-pro-or-manual-camera-mode), [Android Authority](https://www.androidauthority.com/manual-mode-mobile-photography-984189/)
- Cinematic video, 180° shutter: [CineD](https://www.cined.com/10-tips-shoot-cinematic-smartphone-video/), [ProVideo Coalition](https://www.provideocoalition.com/get-180-shutter-speed-smartphone-videos/), [Freewell](https://freewellgear.com/blogs/news/blackmagic-camera-iphone-18-pro-max-log-2-prores-raw-settings)
- Selfies: [Insta360](https://www.insta360.com/blog/tips/8-tips-for-better-smartphone-selfies.html), [Popular Science](https://www.popsci.com/story/diy/take-better-selfies/), [Adorama](https://www.adorama.com/alc/how-to-take-a-better-selfie)
- Looks and film emulation: [VSCO](https://www.vsco.co/features/photo-filters), [Adobe Lightroom film presets](https://www.adobe.com/uk/products/photoshop-lightroom/lightroom-presets/film.html), [Envato Tuts+](https://photography.tutsplus.com/articles/top-film-look-presets-lightroom--cms-37855), [Fuji X Weekly](https://fujixweekly.com/2019/01/06/fujifilm-classic-chrome-film-simulation-recipes/)
- iPhone Photographic Styles: [Cult of Mac](https://www.cultofmac.com/how-to/iphone-photo-styles), [MacRumors](https://www.macrumors.com/guide/iphone-16-photographic-styles/), [Trusted Reviews](https://www.trustedreviews.com/explainer/what-are-ios-photographic-styles-4263951)
- Social video specs: [SocialPilot](https://www.socialpilot.co/blog/social-media-video-sizes), [Influencer Marketing Hub](https://influencermarketinghub.com/instagram-video-size/), [Wyzowl](https://wyzowl.com/social-media-video-specs/)
- Concert and action: [PetaPixel](https://petapixel.com/2017/03/23/camera-settings-concert-photography-beginners/), [DIYPhotography](https://www.diyphotography.net/camera-settings-tips-concert-photography-beginners/), [Nikon](https://imaging.nikon.com/support/digitutor/d500/techniques/201501_12_01_sl.html)
- Food: [Google Store](https://store.google.com/au/magazine/take-great-food-shots-with-pixel?hl=en-GB), [TechRadar](https://www.techradar.com/news/how-to-take-professional-food-photos-with-your-iphone-or-android-phone)
