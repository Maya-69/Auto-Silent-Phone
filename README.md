# ShutUp (Auto-Silent Phone)

An Android (15+) app that automatically switches your phone to **Vibrate**, **Silent**, or **Do Not Disturb (DND)** when you enter a saved room or location — and restores your previous sound mode when you leave — with minimal battery usage.

## Goal

Move beyond wide GPS radius geofencing by combining low-power building geofences, motion-gated scanning, and multi-AP Wi-Fi fingerprinting so your phone stays quiet in the exact rooms that matter (such as classrooms, libraries, or offices) without draining the battery.

## Planned Highlights

- **Room-level detection:** Building-level geofence + motion-gated multi-AP Wi-Fi RSSI fingerprinting (with optional barometer floor assist).
- **Low battery design:** Zero indoor scanning outside saved buildings and while stationary.
- **Flexible modes:** **Vibrate** by default, with per-room choice of **Silent**, **Vibrate**, or **DND**.
- **Smart safeguards:** Respects manual overrides until you leave and re-enter the room, and holds state if a router temporarily drops.
- **Privacy-first:** All saved locations and room fingerprints stay locally on your device.
- **OpenStreetMap picker:** Mark remote locations with OpenStreetMap + coordinates (no API key required).
