# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). Build workflow added from Termux (commit e7b0e51). **First build result not yet checked; app not tested.**
- Next step: read `tdl-app/build-status.txt`, fix errors until it builds. APK = artifact `tdl-apk` on the Actions run: https://github.com/Jayco993/kisskh-nuvio/actions
- Pending: owner installs `tdl-app/handoff.yml` as `.github/workflows/handoff.yml` (auto log of commits and build result at the bottom of this file; not yet run).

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
1. 2026-12-23: added auto-handoff workflow copy (`tdl-app/handoff.yml`).
2. 2026-12-23: owner pushed the build workflow from Termux.
3. 2026-12-23: chose Termux to add the workflow.
4. 2026-12-23: researched the workflow 403; retried, still blocked.
5. 2026-12-23: pushed app code without the workflow (403).
