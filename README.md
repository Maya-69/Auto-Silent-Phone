# ShutUp (Auto-Silent Phone)

[![Download APK](https://img.shields.io/badge/Download_APK-Android_15%2B-FF6B35?style=for-the-badge&logo=android&logoColor=white)](https://maya-69.github.io/Auto-Silent-Phone/)

An Android (15+) app that automatically switches your phone to **Vibrate**, **Silent**, **Do Not Disturb (DND)**, or **Ring** when you enter a saved building or room — and restores your location or app default when you leave — with minimal battery usage.

> Get the latest APK and verify its SHA-256 checksum on the [Download Page](https://maya-69.github.io/Auto-Silent-Phone/).

## Goal

Move beyond wide GPS radius geofencing by combining OS building geofences, hardware motion gating, and multi-AP Wi-Fi fingerprinting so your phone stays quiet in the exact rooms that matter (classrooms, libraries, offices) without draining the battery.

## Highlights

- **Room-level detection:** Building-level geofence + motion-gated multi-AP Wi-Fi RSSI fingerprinting (with optional barometer floor assist).
- **Low battery design:** Zero indoor scanning outside saved buildings and while stationary.
- **Flexible sound modes:** **Vibrate** by default, with per-building and per-room choice of **Vibrate**, **Silent**, **DND**, or **Ring**.
- **OpenStreetMap picker:** Mark remote locations with native OpenStreetMap tiles, nearby-biased search, or pasted coordinates (no API key).
- **Room mapping & editing:** Guided 5 s Wi-Fi room capture, optional Walk-to-Map outline, live 2D room graph, and location detail screen for inline room editing and Wi-Fi re-scans.
- **Smart safeguards:** Respects manual overrides until you leave and re-enter the room, and holds state if a router temporarily drops.
- **Privacy-first:** All locations, rooms, and Wi-Fi fingerprints stay locally on your device (`allowBackup="false"`).
