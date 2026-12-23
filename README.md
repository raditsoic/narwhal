# narwhal

Offline-first Android microkernel shell for **narwhal** (`raditsoic/narwhal`) built with Kotlin, Jetpack Compose, Room SQLite, and a strict Server-Driven UI (SDUI) renderer.
There is no AI chat or AI UI inside the app — external coding agents push plugins and SDUI layouts to the companion Rust Hub, and this app renders them cleanly with zero bloat.

- **Rust Hub companion repository:** [`raditsoic/narwhal-server`](https://github.com/raditsoic/narwhal-server)
- **Visual design system & themes:** [DESIGN.md](DESIGN.md)
- **System architecture & phased roadmap:** [docs/architecture-spec.md](docs/architecture-spec.md)
- **Shared v1 JSON Schemas & fixtures:** [schema/](schema/)
- **Pixel sprite preview sheet:** [assets/sprites/preview-sheet.png](assets/sprites/preview-sheet.png)

---

## Visual System & Themes

`narwhal` ships with three built-in, WCAG AA–verified themes (tap the theme pill in the top bar to cycle):

| Theme | Background | Surface | Ink | Accent | Tusk |
| --- | --- | --- | --- | --- | --- |
| **Polar Night** *(default)* | `#000000` | `#0D1117` | `#F0F6FC` | `#5EEAD4` | `#E2C799` |
| **Deep Sea** | `#0B1220` | `#131E32` | `#E6EDF5` | `#38BDF8` | `#F5C77E` |
| **Iceberg** | `#F3F6FA` | `#FFFFFF` | `#0F1B2D` | `#0284C7` | `#D97706` |

Semantic status tokens: Success `#34D399`, Warning `#FBBF24`, Alert `#F87171`.

---

## Phase 1 `Today` MVP Widgets

Rendered from cached Room SQLite widgets and synced with `narwhal-hub`:
1. **`#9` Commute Checker** — Live transit/weather readout and quick status badge.
2. **`#2` Personal Ops / Actionable Brief** — Scannable checklist items with one-tap mutations.
3. **`#1` Minimal Habit Bar** — Wrap-flow habit chips with offline-first outbox queueing (`outbox_ops`) and automatic sync retry.

Navigation uses the customizable 4A bottom tab bar (`today`, `read`, `spend`, plus dynamic custom tabs) with crisp pixel sprites from `assets/sprites/`.

---

## Sprites & Launcher Icons

Editable `.aseprite` sources, the Play Store `512×512` icon, and the multi-theme preview sheet live in [`assets/sprites/`](assets/sprites/).
To regenerate sprites after editing [`scripts/generate_sprites.py`](scripts/generate_sprites.py) (pure Python 3, zero third-party deps):

```bash
python3 scripts/generate_sprites.py
```

Android launcher mipmaps (`mdpi` 48px through `xxxhdpi` 192px) and pixel drawables (`narwhal_mark`, `tab_today`, `tab_read`, `tab_spend`, `tab_custom`, `weather_rain`) are wired in `app/src/main/res/`.

---

## Configuring the Hub URL

`BuildConfig.HUB_BASE_URL` defaults to `http://10.0.2.2:8080` in [`app/build.gradle.kts`](app/build.gradle.kts) so an Android Emulator connects directly to `narwhal-hub` running on the host machine.
To point to a LAN or Tailscale hub instance, update `HUB_BASE_URL` in `app/build.gradle.kts` before building.

When offline or if the Hub is unreachable, the app renders cached Room widgets (seeded with the 3 `Today` MVP widgets) and queues mutations in `outbox_ops` with a `Retry sync` notice card.

---

## Building Locally

### Prerequisites
- JDK 17 or JDK 21
- Android SDK Platform 34 (`android-34`) and Build Tools `34.0.0+`
- Gradle 8.9+ (via included `./gradlew` / `gradlew.bat`) or Android Studio

### Local SDK Configuration
Create a git-ignored `local.properties` file in the repository root:

- **Linux / macOS:**
  ```properties
  sdk.dir=/home/<user>/Android/Sdk
  ```
- **Windows:**
  ```properties
  sdk.dir=C\:\\Users\\<user>\\AppData\\Local\\Android\\Sdk
  ```

### Build & Test Commands
```bash
# Linux / macOS
./gradlew testDebugUnitTest assembleDebug

# Windows PowerShell / CMD
.\gradlew.bat testDebugUnitTest assembleDebug
```

> **WSL2 Note:** If you are on WSL2 and only have the Windows Android SDK installed, run `.\gradlew.bat` from Windows (or Android Studio), as Linux Gradle requires Linux `aapt2` binaries.

---

## License

MIT License — see [LICENSE](LICENSE).
