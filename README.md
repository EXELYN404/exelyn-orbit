# Exelyn Orbit

A private, lightweight Android browser with a Dark Obsidian interface inspired by Safari and modern macOS. Built on the Android WebView engine, with no backend, no accounts, and no analytics.

Presented by **EXELYN**.

## Highlights

- Dark Obsidian design: flat `#09090B` canvas, `#111114` surfaces, frosted floating toolbars, and a crisp silver accent.
- Safari-style layout: floating capsule address bar, bottom navigation capsule, and a compact tab switcher with a live tab count.
- Quiver Guard ad and tracker blocking, website categories, and per-site controls.
- Profiles, private tabs, userscripts, media capture, downloads, and backup/restore.
- Low-memory defaults: 2 GB RAM friendly, no background services beyond the browser engine.

## Requirements

- Android 8.0 (API 26) or newer.
- A system WebView provider.

## Build

```bash
./gradlew assembleGithubDebug
```

The debug APK is written to `app/build/outputs/apk/github/debug/`.

Release builds use R8, resource shrinking, and the ABI split configuration defined in `app/build.gradle.kts`.

## License

Exelyn Orbit is distributed under the GNU General Public License v3.0. See [LICENSE](LICENSE).

This project is a modified fork of a GPLv3 Android browser. Upstream source and authors are credited in [Attribution.md](Attribution.md). Exelyn Orbit is not affiliated with the upstream maintainer.

The Exelyn Orbit name, monochrome mark, and Dark Obsidian interface are original to this fork.
