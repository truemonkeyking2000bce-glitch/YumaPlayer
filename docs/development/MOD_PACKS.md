# Mod packs (`.yumamod`)

A mod pack restyles the lyrics view and the playbar. It is a plain zip file with the extension
`.yumamod`. Install one from **Settings → Appearance → Mods**, or build one in
**Settings → Appearance → Lyrics & playbar studio** and export it from the ⋮ menu.

## Layout

```
my-pack.yumamod
├── manifest.json     required
├── style.json        required
├── assets/           optional: images, GIFs, fonts (flat, no sub-folders)
└── script.js         optional: stored, but not run yet (scripted mods are a later level)
```

Any other file in the zip is ignored.

## `manifest.json`

```json
{
  "formatVersion": 1,
  "id": "aurora-drift",
  "name": "Aurora Drift",
  "version": "1.0",
  "author": "You",
  "description": "One or two sentences shown in the Mods list."
}
```

- `id` is the pack's identity: lowercase letters, digits, `.`, `_` and `-`, starting with a letter or
  digit, at most 64 characters. Installing a pack with an id that is already installed **updates** it.
- `name` is required. Everything else is optional.

## `style.json`

Every field is optional; anything left out keeps the app's own look or the user's own setting.
Numbers outside the allowed range are clamped, unknown fields are ignored, and invalid colours are
dropped. Colours are `#RRGGBB` or `#AARRGGBB`.

```json
{
  "formatVersion": 1,
  "name": "Aurora Drift",
  "lyrics": {
    "presentation": "glow_pulse",
    "font": { "source": "asset", "asset": "assets/MyFont.ttf" },
    "sizeScale": 1.0,
    "weight": 700,
    "lineSpacing": 1.33,
    "align": "auto",
    "activeColor": "#FFF2FFFB",
    "inactiveColor": "#FF9FD8D0",
    "inactiveAlpha": 0.3,
    "glowColor": "#FF5CF2D0",
    "glowStrength": 1.5,
    "blur": true,
    "blurStrength": 1.0,
    "animationSpeed": 1.0,
    "background": { "type": "gradient", "colors": ["#FF04202B", "#FF3A1F5C"] }
  },
  "playbar": {
    "background": { "type": "gif", "asset": "assets/bar.gif", "dim": 0.35 },
    "sliderStyle": "Stardust",
    "progressColor": "#FF5CF2D0",
    "thickness": 1.2,
    "thumbGif": "assets/spark.gif",
    "decorationGif": "assets/spark_small.gif"
  }
}
```

### Lyrics

| Field | Values |
| --- | --- |
| `presentation` | `classic`, `karaoke`, `focus`, `typewriter`, `glow_pulse`, `minimal` |
| `font.source` | `app`, `sans`, `serif`, `mono`, `asset` (with `font.asset`) |
| `sizeScale` | 0.6 – 1.6 (multiplies the user's lyrics size) |
| `weight` | 300 – 900 in steps of 100 |
| `lineSpacing` | 1.0 – 2.0; omit to keep the user's setting |
| `align` | `auto`, `start`, `center`, `end` |
| `inactiveAlpha` | 0 – 1; omit to keep the presentation's own value |
| `glowStrength`, `blurStrength` | 0 – 2 (1 = as designed) |
| `blur` | `true` / `false`; omit to keep the user's setting |
| `animationSpeed` | 0.5 – 2 |

### Backgrounds (`lyrics.background`, `playbar.background`)

| `type` | Needs |
| --- | --- |
| `none` | nothing |
| `solid` | `colors`: one colour |
| `gradient` | `colors`: two to four colours (top to bottom) |
| `image` | `asset`: PNG, JPEG, WebP or GIF (shown as a still) |
| `gif` | `asset`: GIF, animated WebP or PNG |

`dim` (0 – 0.9) darkens images and GIFs so text stays readable.

### Playbar

- `sliderStyle`: one of the app's slider styles (`Standard`, `Wavy`, `Thick`, `Circular`, `Simple`,
  `Stardust`); omit to keep the user's choice.
- `thumbGif`: a small GIF that rides along the progress bar (shown at 28dp).
- `decorationGif`: a GIF beside the mini player buttons (shown at 32dp).

## Assets

- Refer to assets as `assets/<file>`. Only files that the style refers to are installed.
- Images and GIFs: PNG, JPEG, WebP, GIF; at most 4096 px on either side.
- Fonts: TTF or OTF.
- Files are checked by their real content, not their name.

## Limits

| | |
| --- | --- |
| Whole pack | 20 MB |
| One file | 8 MB (fonts: 4 MB) |
| Files in the zip | 64 |
| `manifest.json`, `style.json` | 64 KB each |
| `script.js` | 256 KB |

## What the app enforces

- The user's **Animations** setting always wins. With *Off*, lyrics do not animate and GIFs show their
  first frame; *Subtle* reduces movement.
- GIFs also pause under battery saver and when the thing they decorate is off-screen.
- One mod is active at a time. **Off** in the Mods screen restores the normal look and keeps packs
  installed.
- A pack can only change the styling described here. It cannot read files, use the network, or change
  playback.

## Tips for low-end phones

- Keep GIFs small: the thumb and decoration are shown tiny, so 64–128 px sources are plenty.
- Prefer `gradient` or `solid` backgrounds over full-screen GIFs.
- `minimal` is the lightest presentation.
