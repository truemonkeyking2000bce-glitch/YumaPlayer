# YumaPlayer for the web

A browser version of YumaPlayer: an installable PWA that works on iPhone (Safari → Share →
Add to Home Screen), Android and desktop.

## What it does

- **Your music.** Add audio files from the device (or drag them onto the page). Tags and cover
  art are read in the browser. Files are stored in IndexedDB and never uploaded.
- **Synced lyrics.** An `.lrc` file with the same name as the song is used first, including
  enhanced `<mm:ss.xx>` word timing. Otherwise lyrics come from [LRCLIB](https://lrclib.net)
  and are cached.
- **Mods.** The built-in styles, plus `.yumamod` packs from the Android app: same format, same
  limits, same validation. GIF backgrounds, thumbs and decorations play only while animations
  are on and the page is visible. `script.js` is kept but never run.
- **Your UI.** Home rows in your own order, a floating "For you" bubble (or a row), theme and
  accent colour, and animations Off / Subtle / Full. The device's reduce-motion setting turns
  animations off.
- **Lock-screen controls** through the Media Session API.

Other sources plug in through the `Source` interface in `src/lib/library.ts`.

## Develop

```sh
cd web
npm install
npm run dev      # http://localhost:5173
npm test         # unit tests (vitest)
npm run build    # production build in dist/
```

Pushes to `main` that touch `web/` deploy to GitHub Pages through `.github/workflows/web.yml`.
Turn this on once: repository **Settings → Pages → Source: GitHub Actions**.
