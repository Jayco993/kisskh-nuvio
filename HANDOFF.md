# Handoff notes

## Current state (2026-12-23)
- DOING NOW: reviewing TMPlayer (dracu-lah/TMPlayer, GPL-3.0) code to decide whether to reuse it. No app code changed for this.
- DOING NOW: resume from old .part after reinstall (error "file exists"/"permission denied"). Files: AndroidManifest.xml, MainActivity.kt (All files access), engine/download.go (fallback .new.part). UNTESTED.
- Next step: check build, install OVER the app (first update test, UNTESTED), allow All files access, see if download resumes.
- Signing: build 53b5477 APK matched ~/tdl.keystore.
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

## For a new chat
- Rules: phone + Termux only; give copy-paste commands and wait for output; no GitHub connector unless told; write plan here and push before a task, update and push after; mark untested as UNTESTED.
- Attach: screenshot of the problem, tdl-code.txt if code is needed.
- Prompt: "Repo Jayco993/kisskh-nuvio (master): run cat HANDOFF.md with me and continue."

## Recent changes (last 5)
1. 2026-12-24: resume old partial files after reinstall, UNTESTED.
2. 2026-12-24: download retry fix in download.go, UNTESTED.
3. 2026-12-24: owner reported download error after closing app; investigating.
4. 2026-12-24: new v3 UI in MainActivity.kt; build UNTESTED.
5. 2026-12-24: owner rejected the redesigned UI; a new design is next.
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: 53b5477599c3306a59326e442feeebb40e6838a1 
- 2026-12-24 02ed384 tdl-app: all files access, resume old partial files
- 2026-12-24 ecfc3b1 handoff: plan resume of old partial files [skip ci]
- 2026-12-24 fd68885 handoff: old part file blocks download [skip ci]
- 2026-12-24 ccd3f83 handoff: check apk signing key [skip ci]
- 2026-12-24 84b7a85 tdl-app: build success [skip ci]
