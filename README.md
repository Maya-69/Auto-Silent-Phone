<p align="center">
  <img src="docs/assets/mascot.png" width="84" alt="ShutUp mascot logo" />
</p>

<h1 align="center">ShutUp</h1>

<p align="center">
  <b>Room-level auto-silent for Android 15+</b> — switches sound modes inside exact mapped rooms without draining your battery.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Android-15%2B-1A1D26?style=for-the-badge&logo=android&logoColor=0F9D76" height="28" alt="Android 15+" />
  <img src="https://img.shields.io/badge/Kotlin-2.2-1A1D26?style=for-the-badge&logo=kotlin&logoColor=FF7A28" height="28" alt="Kotlin 2.2" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3-1A1D26?style=for-the-badge&logo=jetpackcompose&logoColor=0F9D76" height="28" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/Release-v0.2.0-1A1D26?style=for-the-badge" height="28" alt="Latest release v0.2.0" />
  <img src="https://img.shields.io/badge/License-MIT-1A1D26?style=for-the-badge" height="28" alt="MIT License" />
  <img src="https://img.shields.io/badge/Privacy-On--Device_Only-1A1D26?style=for-the-badge" height="28" alt="On-device only" />
</p>

<p align="center">
  <a href="https://maya-69.github.io/Auto-Silent-Phone/">
    <img src="https://img.shields.io/badge/Download_APK-FF7A28?style=for-the-badge&logo=android&logoColor=white" height="30" alt="Download APK" />
  </a>
  &nbsp;
  <a href="https://github.com/Maya-69/Auto-Silent-Phone/releases/tag/v0.2.0">
    <img src="https://img.shields.io/badge/Release_Notes_%26_SHA--256-0F9D76?style=for-the-badge&logo=github&logoColor=white" height="30" alt="Release notes and SHA-256" />
  </a>
</p>

---

## Screenshots

Warm **Light Theme** (`#FF7A28` / `#0F9D76` / `#FFFBF6`) and crisp **Monochrome Dark Mode** (`#0A0A0D` / `#FFFFFF`), switchable anytime in Settings.

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/01-home-light.jpg" width="180" alt="Home screen in warm light mode" /><br/><sub><b>Home (Light)</b></sub></td>
    <td align="center"><img src="docs/screenshots/02-home-dark.png" width="180" alt="Home screen in monochrome dark mode" /><br/><sub><b>Home (Monochrome Dark)</b></sub></td>
    <td align="center"><img src="docs/screenshots/03-rooms-graph.jpg" width="180" alt="Rooms and live room graph" /><br/><sub><b>Rooms &amp; Live Graph</b></sub></td>
    <td align="center"><img src="docs/screenshots/04-mark-room.png" width="180" alt="Mark current room Wi-Fi scan" /><br/><sub><b>Mark Current Room</b></sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/05-mark-location.jpg" width="180" alt="OpenStreetMap location picker" /><br/><sub><b>Mark Other Location</b></sub></td>
    <td colspan="3" valign="middle">
      <b>Two distinct themes, one clean layout.</b><br/><br/>
      Default mode ships with the warm cream, orange, and teal palette for quick visual scanning. Toggle <b>Dark Mode</b> in Settings for a distraction-free black-and-white monochrome palette with high-contrast text and controls.
    </td>
  </tr>
</table>

---

## How It Works

ShutUp avoids wide GPS-only radius silencing by layering OS building geofences, hardware motion checks, and multi-AP Wi-Fi signal fingerprinting — using a predictable **3-tier sound hierarchy**:

1. **Inside a mapped room** — applies that room's mode (e.g., Library → Silent, Lecture Hall → Vibrate).
2. **Inside a saved building, outside mapped rooms** — applies that building's default mode (e.g., Campus → Vibrate, Home → Ring).
3. **Outside all saved locations** — restores your **App Default** mode.

```mermaid
flowchart LR
    A["Building Geofence"] -- "Outside" --> D["App Default Mode"]
    A -- "Inside" --> B["Motion & Wi-Fi Trigger"]
    B --> C{"Room Match?"}
    C -- "Yes" --> E["Room Mode"]
    C -- "No" --> F["Location Default"]
    E --> G{"Manual Change?"}
    G -- "Yes" --> H["Pause Until You Leave"]
```

---

## Features

- **3-tier automatic sound control:** Choose **Vibrate** (default), **Silent**, **DND**, or **Ring** globally, per building, and per room.
- **Room-level Wi-Fi fingerprinting:** 5-second center scan with optional **rough room size** slider and **guided corner-walking** for better accuracy between nearby rooms.
- **Low-battery architecture:** Zero indoor scanning outside saved buildings or while stationary; reacts to steps, significant motion, and Wi-Fi roaming events.
- **OpenStreetMap location picker:** Search nearby places, drag the pin, or paste coordinates directly — no API key required.
- **Minimal onboarding & replayable tutorial:** Asks only for **3 core permissions** up front (optional reliability toggles stay collapsed), followed by a short animated walkthrough you can skip anytime or replay in Settings.
- **Smart safeguards:** Respects manual sound changes until you leave the room, and holds the current room state if a router restarts or drops.
- **Warm Light & Monochrome Dark Mode:** Switch between full color and crisp black-and-white themes with live device sensor and Wi-Fi throttling diagnostics.
- **Privacy-first:** All locations, rooms, and Wi-Fi fingerprints stay locally on your device (`allowBackup="false"`). No accounts, analytics, or ads.

---

## Limits

| Constraint | Why |
| :--- | :--- |
| **Android 15+ only** | Targets modern Android 15 permission, DND (`AutomaticZenRule`), and foreground/background APIs. |
| **No BLE beacons in v1** | Uses built-in Wi-Fi APs and phone sensors only; BLE beacons are kept out to stay simple and hardware-free. |
| **Android Wi-Fi scan throttling** | Some devices limit background scans (~4 per 2 min) unless *Wi-Fi scan throttling* is disabled in Developer Options. Settings includes a live check. |
| **Adjacent rooms (5–10 steps)** | Works best with multiple visible routers/APs. Walking corners during capture improves separation in tight layouts. |
| **OEM background killers** | Brands like Xiaomi, OnePlus, Oppo, Vivo, and Samsung may pause apps unless AutoStart / Unrestricted Battery is enabled. |

---

## Install

Download the signed **Android 15+** APK from the [download page](https://maya-69.github.io/Auto-Silent-Phone/) or directly from [Release v0.2.0](https://github.com/Maya-69/Auto-Silent-Phone/releases/tag/v0.2.0), and verify its checksum:

```powershell
# Windows
certutil -hashfile ShutUp-v0.2.0.apk SHA256
```

```bash
# macOS / Linux
sha256sum ShutUp-v0.2.0.apk
```

> **Switching from an earlier debug build?** Uninstall the old copy once before installing the signed release APK. Future signed releases update cleanly in place.

---

## Quick Usage

1. Complete the **3 core permissions** (Precise Location, Nearby Wi-Fi Devices, Do Not Disturb Access). Optional background permissions can be added anytime in Settings.
2. Tap **`+`** (or the Home hero cards) to **Mark Current Location**, **Mark Other Location**, or **Mark Current Room**.
3. Stand near the center of a room for the 5-second Wi-Fi scan, adjust rough room size, and optionally walk corners for tighter accuracy.
4. Pick your **App Default** on Home, tap any saved location under **My Locations** to set its building default or edit its rooms, and replay the walkthrough anytime via **Settings → Replay Quick Tutorial**.

---

## Under the Hood

- **UI:** Kotlin `2.2.10` · Jetpack Compose BOM `2025.12.00` · Material 3 · edge-to-edge custom `ShutUpPalette` (Warm Light & Monochrome Dark)
- **Persistence:** Local parameterized SQLite (WAL mode, foreign keys) for buildings, rooms, Wi-Fi fingerprints, transitions, and event logs
- **Positioning & audio:** Google Play Services Geofencing · motion-gated Multi-AP Wi-Fi RSSI classifier (weighted raw RMSE + relative pattern matching) · optional barometer floor check · `AudioManager` / `AutomaticZenRule`
- **Build & distribution:** Gradle `9.6.0` · AGP `9.4.1` · R8 release minification · automated GitHub Actions release signing, SHA-256 checksums, and GitHub Pages deployment

---

## Author

<p align="center">
  <img src="docs/assets/mascot.png" width="48" alt="ShutUp" /><br/>
  <b>ShutUp</b><br/>
  <sub>Built by</sub><br/>
  <b><a href="https://github.com/Maya-69">Mayuresh Sawant</a></b> · <a href="mailto:sawantmayuresh2006@gmail.com">sawantmayuresh2006@gmail.com</a>
</p>

## License

Licensed under the [MIT License](LICENSE) — © 2026 Mayuresh Sawant. Free to use, modify, and distribute.
