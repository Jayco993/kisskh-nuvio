# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Owner chose an Android APK. No app code pushed yet.
- Next step: push `tdl-app/` (Go engine + Kotlin foreground service) and `.github/workflows/tdl-app.yml` that builds the APK.

## Build plan
- Go engine via gomobile, gotd/td v0.140.0, backoff/v4 v4.3.0, Go 1.25.8; tdl's Desktop app ID (tdl `pkg/tclient/app.go`).
- Retry forever, 60 s stall timeout, resume `.part` by offset, re-fetch message to refresh the file reference, queue saved to disk.
- Android: foreground service (targetSdk 34, avoids Android 15's 6 h limit), wake + Wi-Fi lock, battery exemption; save to Download/tdl.

## Why tdl downloads can stop (from the backup the owner uploaded in chat)
- Reconnect gives up after 5 min; failed `.tmp` is deleted; resume record cleared even when files fail; expired file reference not refreshed; no Android keep-alive.

## Recent changes (last 5)
1. 2026-12-23: recorded Android choice and build plan.
2. 2026-12-23: analysed tdl. No code changed.
3. 2026-12-23: GitHub connector test passed (secret word: mango).
