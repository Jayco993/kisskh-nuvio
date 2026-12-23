# Handoff notes

## Current state (2026-12-23)
- Goal: simple download-only Android app based on tdl's download logic. Top priority: downloads must not pause or stop on their own.
- Code pushed: `tdl-app/engine` (Go), `tdl-app/android` (Kotlin). **Not yet compiled or tested.**
- Blocked: writing `.github/workflows/` through the connector returns 403 (retried, same). Likely cause: the "Claude Github MCP Connector" app has no `Workflows` permission, so re-selecting the repo will not fix it.
- Next step: owner creates `.github/workflows/tdl-app.yml` on github.com with the contents of `tdl-app/workflow.yml`. Then read `tdl-app/build-status.txt`, fix errors until it builds. APK = artifact `tdl-apk` on the Actions run.
- Untried alternative: a push session through the "Claude" GitHub App (github.com/apps/claude), reported to have `Workflows` write.

## How it works
- gotd/td client with tdl's Desktop app ID; reconnects forever; 60 s per-chunk timeout; 4 x 512 KB parallel; resumes `.part`; re-fetches the message each retry; queue on disk.
- Permanent errors mark the item failed; paste the link again to retry. Long-press removes.
- Foreground service (targetSdk 34), wake + Wi-Fi lock while busy, battery exemption; saves to Download/tdl.

## Known limits
- Channel/group links only; one file at a time; albums: one link per file.
- No restart after phone reboot (open the app).
- Signing key is cached by Actions (dropped after 7 idle days); then uninstall before updating.

## Recent changes (last 5)
1. 2026-12-23: researched the workflow 403; retried, still blocked. No code changed.
2. 2026-12-23: pushed app code without the workflow (403); workflow copy at `tdl-app/workflow.yml`.
3. 2026-12-23: first push failed with 403.
4. 2026-12-23: recorded Android choice and build plan.
5. 2026-12-23: analysed tdl. No code changed.
