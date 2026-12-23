# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only app based on the download logic of tdl (Telegram downloader). Top priority: downloads must not pause or stop on their own.
- No app code yet. Source is a backup the owner uploaded in chat (tdl-source-backup, not in this repo).
- Next step: owner picks the app form (Android APK or Termux tool), then build it in `tdl-app/`.

## Why tdl downloads can stop (from reading the backup)
- Reconnect gives up after 5 min by default (`--reconnect-timeout`, 0 = never).
- A failed file's `.tmp` is deleted and `os.Create` truncates, so it restarts from zero.
- A failed file is only logged; the run then "succeeds" and clears the resume record.
- Expired `FILE_REFERENCE` is not refreshed.
- Nothing stops Android from sleeping or killing the process.

## The app must
- Retry forever, resume by part offset, refresh file references, keep a persistent queue.
- On Android: foreground service, wake lock, Wi-Fi lock, battery optimisation exemption.

## Recent changes (last 5)
1. 2026-12-23: analysed tdl and recorded the above. No code changed.
2. 2026-12-23: GitHub connector test passed (secret word: mango).
