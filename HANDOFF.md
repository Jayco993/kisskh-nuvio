# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). **First build succeeded (commit e7b0e51). App not tested.**
- Next step: owner installs the APK (artifact `tdl-apk` on the successful run at https://github.com/Jayco993/kisskh-nuvio/actions) and tests a download.
- Pending: `tdl-app/handoff.yml` is not installed yet (connector got 403 again). Owner runs in Termux, in the repo folder:
  `git pull --rebase && cp tdl-app/handoff.yml .github/workflows/ && git add .github/workflows/handoff.yml && git commit -m "Add handoff workflow" && git push`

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
1. 2026-12-23: confirmed first build succeeded; retried adding the handoff workflow, still 403.
2. 2026-12-23: added auto-handoff workflow copy (`tdl-app/handoff.yml`).
3. 2026-12-23: owner pushed the build workflow from Termux.
4. 2026-12-23: chose Termux to add the workflow.
5. 2026-12-23: researched the workflow 403; retried, still blocked.
<!-- auto:start -->
## Auto log (written by GitHub, do not edit)
- Last build: result: success commit: e7b0e51deedcf872a8432c41342bb7fb9daa9948 
- 2026-12-23 30164d2 Add handoff workflow
- 2026-12-23 64c5ef9 Add auto-handoff workflow copy [skip ci]
- 2026-12-23 547bf2d tdl-app: build success [skip ci]
- 2026-12-23 e7b0e51 tdl-app: add build workflow
- 2026-12-23 f2e3d52 tdl-app: Go download engine and Android app (workflow copy to be moved)
