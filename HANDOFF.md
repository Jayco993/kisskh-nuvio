# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). **First build succeeded (commit e7b0e51). App installs and shows login; downloads not tested.**
- Owner has the redesign APK but dislikes the design (download test UNTESTED).
- Next step: restyle like github.com/dracu-lah/TMPlayer (look only, no GPL code): dark, sky-blue accent, filter pills, rounded cards, floating bottom bar. Owner attaches tdl-ui.zip.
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
1. 2026-12-24: owner rejected the redesigned UI; a new design is next.
2. 2026-12-23: redesigned the UI (owner found it ugly), script via Termux; build not checked yet.
3. 2026-12-23: owner installed the handoff workflow from Termux; confirmed it runs.
4. 2026-12-23: confirmed first build succeeded; retried adding the handoff workflow, still 403.
5. 2026-12-23: added auto-handoff workflow copy (`tdl-app/handoff.yml`).
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: 2b8735f9133fff7ac1613a55d48910e7b6f1f72b 
- 2026-12-23 549ad15 tdl-app: build success [skip ci]
- 2026-12-23 2b8735f tdl-app: redesign screens
- 2026-12-23 30164d2 Add handoff workflow
- 2026-12-23 64c5ef9 Add auto-handoff workflow copy [skip ci]
- 2026-12-23 547bf2d tdl-app: build success [skip ci]
