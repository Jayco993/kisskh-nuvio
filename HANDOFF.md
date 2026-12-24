# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). **First build succeeded (commit e7b0e51). App installs and shows login; downloads not tested.**
- Next step: test v4 (Saved Messages main screen, tap to download, retry), UNTESTED. Then folder choice and UI refine. Files: engine/saved.go, engine/download.go, MainActivity.kt.
- DOING NOW: fixed signing key so updates install over the old app. Why: owner had to reinstall and log in. Files: tdl-app.yml, app/build.gradle.kts, secret TDL_KEYSTORE_B64, key at ~/tdl.keystore (UNTESTED).
- Auto log workflow is installed and working (bottom of this file).

## Workflow file changes
- The connector gets 403 on `.github/workflows/` (likely no `Workflows` permission). Owner pushes such changes from Termux (`gh` is logged in with `workflow` scope): edit the copy in `tdl-app/`, then copy it into `.github/workflows/`, commit and push.

## How it works
- gotd/td client with tdl's Desktop app ID; reconnects forever; 60 s per-chunk timeout; 4 x 512 KB parallel; resumes `.part`; re-fetches the message each retry; queue on disk.
- Permanent errors mark the item failed; paste the link again to retry. Long-press removes.
- Foreground service (targetSdk 34), wake + Wi-Fi lock while busy, battery exemption; saves to Download/tdl.

## Known limits
- Channel/group links only; one file at a time; albums: one link per file.
- No restart after phone reboot (open the app).
- Signing key is cached by Actions (dropped after 7 idle days); then uninstall before updating.

## Recent changes (last 5)
1. 2026-12-24: new v3 UI in MainActivity.kt; build UNTESTED.
2. 2026-12-24: owner rejected the redesigned UI; a new design is next.
3. 2026-12-23: redesigned the UI (owner found it ugly), script via Termux; build not checked yet.
4. 2026-12-23: owner installed the handoff workflow from Termux; confirmed it runs.
5. 2026-12-23: confirmed first build succeeded; retried adding the handoff workflow, still 403.
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: 70c5f0d7f320c538c3c7c3b9f2e16310c745654b 
- 2026-12-24 9375e91 tdl-app: build success [skip ci]
- 2026-12-24 70c5f0d tdl-app: v4 saved messages
- 2026-12-24 8844936 handoff: saved messages is priority [skip ci]
- 2026-12-24 d6cbfce handoff: plan saved messages, retry, folder [skip ci]
- 2026-12-24 402a8e4 handoff: testing v3 APK [skip ci]
