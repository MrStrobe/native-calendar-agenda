# Native Calendar Agenda — development preview

Requires Kiosk Satellite 2026.12.10+ and Android 8+. This read-only plugin uses the existing Home Assistant connection. No credentials or real calendar events belong in this repository.

## Build
From the repository root, with JDK 17+ and Android SDK platform 35 and build-tools installed:
```sh
python3 tools/build.py agenda --android-platform 35
```
The package is written to agenda/dist/native-calendar-agenda-0.1.0.zip. Install using Plugin Manager > Developer Tools > Install from ZIP, enable the plugin, select two calendars and their colors in plugin settings, and add Kalender Agenda in the native dashboard editor.

The card shows the first ten events from the next 30 days. Tap to open a popup with up to 60 events. Polling every five minutes. Device timezone and German date labels. No editing or individual event popups yet. An oversized HA response may fail (SDK limit 32 KB). This is an untested preview.
