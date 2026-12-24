# Handoff notes

## Current state (2026-12-23)
- After reinstall: "permission denied" on old .part file; deleting it (UNTESTED). Later: app should handle this itself instead of retrying forever.
- Checking: APK signature matches ~/tdl.keystore (so updates install over the app). UNTESTED.
- DOING NOW: fix download stuck "retrying ... engine forcibly closed" after closing the app. Why: top priority. File: tdl-app/engine/download.go (chunk timeout 60s to 3 min; show progress and clear error per chunk). UNTESTED.
- Next step: check build, install new APK over the old one, repeat the close-app test. Exact cause not proven. Updating over old app also UNTESTED.
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). Latest build ab3227a succeeded; app installed, a download started.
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

## For a new chat
- Rules: phone + Termux only; give copy-paste commands and wait for output; no GitHub connector unless told; write plan here and push before a task, update and push after; mark untested as UNTESTED.
- Attach: screenshot of the problem, tdl-code.txt if code is needed.
- Prompt: "Repo Jayco993/kisskh-nuvio (master): run cat HANDOFF.md with me and continue."

## Recent changes (last 5)
1. 2026-12-24: download retry fix in download.go, UNTESTED.
2. 2026-12-24: owner reported download error after closing app; investigating.
3. 2026-12-24: new v3 UI in MainActivity.kt; build UNTESTED.
4. 2026-12-24: owner rejected the redesigned UI; a new design is next.
5. 2026-12-23: redesigned the UI (owner found it ugly), script via Termux; build not checked yet.
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: 53b5477599c3306a59326e442feeebb40e6838a1 
- 2026-12-24 84b7a85 tdl-app: build success [skip ci]
- 2026-12-24 53b5477 tdl-app: longer chunk timeout, per-chunk progress
- 2026-12-24 e5d2b89 handoff: plan download retry fix [skip ci]
- 2026-12-24 54e553e handoff: plan download-stop bug [skip ci]
- 2026-12-24 912a8f8 tdl-app: build success [skip ci]
