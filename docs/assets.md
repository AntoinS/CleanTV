# Asset generation

The app includes all runtime JPEGs, thumbnails, registered material fields, public fonts and icons. A clone can preview the current app without the original Downloads folder or any generation step. Keep photo and icon credits and third-party licences with the assets. The private Pangram overlay is described in [development](development.md).

## Current List and Dock materials

The 0.6 runtime uses fifteen photographs. Each has a background, a thumbnail, a small panel backdrop and four full-stage material JPEGs. The runtime never generates blur or reads photo pixels. Generate selected materials with:

```sh
node scripts/build-materials.mjs summit,goldcoast,sydney,amber,mint,alpine
```

Omit the argument to regenerate every catalogue entry. Output goes to ignored `.local/materials/builder/`. Review it, then copy `*-panel.jpg` to `app/assets/wallpapers/` and the other four JPEGs to `app/assets/materials/`.

- `field-blur`: 28px blur, saturation .92, mirrored edge padding and highlight soft clipping.
- `field-frost`: the same registered crop with 42px blur.
- `field-clear`: 2px blur and saturation 1.06, with no baked veil.
- `study-soft`: the retained name for the reviewed Dock Soft recipe, including the lower scrim, 14px blur and compressed local variation. The original nine preserve their calibrated tint. New photos use a bounded tint selected from the dock band.

All fields use the centred 1920 x 1080 crop. The small panel backdrop comes from that same Frost field. The six new backgrounds use baseline sRGB JPEG at quality 90 with full chroma; thumbnails use quality 85. Their originals remain unchanged.

The Spotify player also uses the registered Frost field in both compact and expanded
surfaces. It loads atomically with the wallpaper and follows the final editor geometry.
Dark, light and cover colour remain separate tint layers; the existing transparency
setting fades both tint and diffusion to zero at 100%. Flat backgrounds omit the photo
field. Cover art and text are outside these layers and remain sharp and opaque.

`app/assets/wallpapers/catalog.js` stores names and surface parameters; `app/assets/adaptive-ink.js` stores offline colour choices. New photographs need a rendered review of their List, Dock, clock, controls and all three materials before their metadata is accepted. An average image colour alone does not establish readable text.

## Icon metrics

`node scripts/build-icon-metrics.mjs` measures the SVGs in an aspect-preserved 240px viewport, matching the CSS mask renderer. Output is ignored `.local/materials/metrics.js`; review before copying it into `app/assets/icons/metrics.js`. The TV reads these bounds and does not scan icon pixels.

## New or replacement photographs

Full-size original photographs are local inputs and are not required for glass regeneration: the bundled 1920px JPEGs are the rendering inputs. To recreate JPEGs/thumbnails from the original supplied filenames on a Mac:

```sh
python3 scripts/prepare-wallpapers.py /path/to/originals --ids summit,goldcoast,sydney,amber,mint,alpine
```

The retained generator covers all fifteen filenames and writes `.local/materials/wallpapers/`. The original nine keep their macOS `sips` recipe. The new six require Pillow and use the reviewed centred crop and JPEG settings; Pillow is a development dependency only. Supply Golden Hour as `big-sur-golden-hour.jpg` in the originals folder. Install Pillow in a local Python environment when using the six newer photos.

For another photo, add its source/credit to `SOURCES.json`, prepare its background and thumbnail, add the gallery entry in `catalog.js`, generate the four registered materials and panel backdrop, then measure and review its foreground metadata. Keep the crop identical across all assets. Run source and browser checks before packaging.

Source pages and licence observations are recorded in [asset sources](asset-sources.md).

## Time-based personal wallpapers and Apple video backgrounds (0.10.0)

The 24-hour clock and time-based wallpaper phases use the TV's local time zone.
A wallpaper may supply sorted `frames` with `minute` (0–1439), `asset` (local
JPEG/material prefix) and optional appearance metadata. The last phase wraps
through midnight. Images and all glass fields are still swapped atomically.
Hidden launchers stop updates and catch up on return. Selecting a dynamic or
video wallpaper pauses photo rotation without changing its saved interval.

Personal, purchased images stay under ignored `.local/personal-wallpapers/`.
`catalog.js` assigns `window.CleanFramePersonalWallpapers`; matching JPEGs and
precomputed materials live alongside it. Preview overlays these assets. Android
builds include them only with `-PpersonalWallpapers=true`. Editor release freezing
copies the private pack into its local snapshot and marks the resulting APK
`publicDistributionAllowed: false`. Never upload that APK. Public builds retain
an empty catalogue. The supplied coast pack has twelve explicit local-time phases;
its original HEIC uses solar angles, so these clock times are a deliberate local
schedule, not a location-based sunrise calculation.

`app/assets/aerials.js` contains references to the 139 videos returned by Benjamin
Mayo's linked gallery on 2 December 2026. Media and thumbnails load from Apple's
`sylvan.apple.com`, not from a copy hosted by CleanTV. No Apple video is bundled.
The catalogue preserves all videos exposed by that gallery, using its compatible
SDR AVC URLs; this is not a claim to cover every clip Apple has ever published.
A selected row plays a silent 12-second preview; OK keeps it as the moving Home
background. While video is playing, glass uses neutral tint layers rather than
misaligned static photo fields or live blur.

Android WebView streams each selected video directly from Apple, using its built-in
media buffering and HTTP byte-range support. There are no download or cache
management steps. The native request boundary allows only exact catalogue-listed
HTTPS media URLs on `sylvan.apple.com`; other remote WebView resources remain
blocked. An internet connection is required. App/standby transitions release the
video source. Failed streams show the static fallback and retry while visible;
Home has no loading overlay. This is not an offline-download guarantee.

The reference TV rejects Apple's CDN certificate with `SSL_UNTRUSTED`. The
domain-scoped Android network security configuration adds the official Apple
Root CA for `sylvan.apple.com` only. Android still checks the certificate chain,
hostname and validity. Other services retain the system trust store; no TLS
errors are bypassed. See the certificate source and fingerprint in
`THIRD_PARTY_NOTICES.md`.

Sources: [linked gallery](https://bzamayo.com/watch-all-the-apple-tv-aerial-video-screensavers),
[gallery data](https://bzamayo.com/extras/apple-tv-screensavers.json),
[Apple resources](https://configuration.apple.com/configurations/internetservices/aerials/resources-config-26-0.plist).
