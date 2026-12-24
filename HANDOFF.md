# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). Latest build ab3227a succeeded; app installed, a download started.
- Problem: after closing the app, download at 14% (56 of 380 MB) showed "retrying: invoke pool: rpcDoRequest: retryUntilAck: engine forcibly closed: context canceled". Cause unknown.
- DOING NOW: find why closing the app breaks the download (top priority). Read tdl-app engine + android code. No code changed yet.
- Next step: send /sdcard/Download/tdl-code.txt to Claude.
- Signing key fix: built; updating over the old app UNTESTED.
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
1. 2026-12-24: owner reported download error after closing app; investigating.
2. 2026-12-24: new v3 UI in MainActivity.kt; build UNTESTED.
3. 2026-12-24: owner rejected the redesigned UI; a new design is next.
4. 2026-12-23: redesigned the UI (owner found it ugly), script via Termux; build not checked yet.
5. 2026-12-23: owner installed the handoff workflow from Termux; confirmed it runs.
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: ab3227a2da80ef5d01d557e6219e4b6b10a7475d 
- 2026-12-24 912a8f8 tdl-app: build success [skip ci]
- 2026-12-24 ab3227a tdl-app: fixed signing key
- 2026-12-24 a1b77ae handoff: plan fixed signing key [skip ci]
- 2026-12-24 9375e91 tdl-app: build success [skip ci]
- 2026-12-24 70c5f0d tdl-app: v4 saved messages
