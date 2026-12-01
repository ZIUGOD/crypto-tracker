# Working on Crypto Tracker

A light Kanban flow for a one-person project. The goal is to always know what is in progress, keep
`main` shippable and make every Play Store release repeatable.

## The board (GitHub Projects)

Columns: **Ideas → Doing → Testing → Done**.

| Column | Meaning |
|---|---|
| Ideas | Anything worth remembering. No commitment, no order. |
| Doing | Being built now. **At most 2 items** (WIP limit): finish before starting. |
| Testing | Built and merged into `dev`, waiting for a test on a real phone. |
| Done | Tested, merged into `main` and (if user-facing) released. |

Every card is an issue (use the templates in `.github/ISSUE_TEMPLATE`). A feature or bug issue has
an **acceptance criterion** written as an observable result, for example: *"the warning card shows
only after the user answers the permission dialog"*. It is Done when that sentence is true on a phone.

## Branches

- `main`: only what was tested on a real device. Tagged on release (`v1.1`).
- `dev`: where work lands first. Small changes are committed straight to it.
- Larger or risky work: a short-lived `feature/<name>` branch, merged into `dev` and deleted.

Promote `dev` → `main` only after the Testing column item passes on a phone.

## Commits

- English, imperative mood, one logical change each: `Pin the top coin by default`.
- No personal data in code, docs or commit messages (paths, e-mails, keys). Author e-mail is the
  GitHub no-reply address.
- Never commit `keystore.properties`, `*.jks`, `local.properties` or the internal planning docs.

## Before merging into `dev`

```
./gradlew :app:testDebugUnitTest :app:lintDebug
```

Tests must pass and lint must have no errors. New behaviour gets a test; strings go in both
`values/` and `values-pt-rBR/`; tweakable values go in `AppConfig`. See `DEVELOPMENT.md`.

## Releasing

Releases are automatic (`.github/workflows/release.yml`). Open a **Release** issue (template), then:

1. Write the release notes in `distribution/whatsnew/` (`whatsnew-en-US`, `whatsnew-pt-BR`, 500
   characters each) and merge `dev` into `main`.
2. Tag `main` and push the tag: `git tag v1.2 && git push origin v1.2`.
3. The workflow runs tests and lint, builds the signed bundle with `versionName` from the tag and a
   `versionCode` that always grows, and uploads it to the closed-test track. The bundle and
   `mapping.txt` are also kept as a download on the workflow run: copy them to the backup folder.

Do not upload a bundle built on your own machine: its `versionCode` is a fixed default. One-time
setup (service account and secrets) is in the "Set up automatic Play releases" issue.

## Rhythm

No sprints. Once per release, spend two minutes on a retro: what worked, what blocked, what moves up
from Ideas. Keep Ideas short; delete what no longer matters.
