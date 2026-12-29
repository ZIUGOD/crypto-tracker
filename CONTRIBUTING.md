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

- `main`: production. Only what was tested on a real device; a push that changes the app releases it to the public.
- `dev`: tests. Work lands here first, and a push that changes the app goes to the internal, closed and open tests.
- Larger or risky work: a short-lived `feature/<name>` branch, merged into `dev` and deleted.

What a version must meet before each push is in [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md). Both
are pushed as soon as every item is met, with evidence.

## From idea to release

Every change takes the same path, whatever its size:

1. **Issue** with an acceptance criterion.
2. **Branch** `feature/<name>` or `fix/<name>`, from `dev`.
3. **Build it with its test.** A fixed bug gets a test that failed before the fix.
4. **Checks**: unit tests, lint and `node scripts/release-check.mjs`. CI repeats them on every push of the branch.
5. **Use it** on the release build, as RELEASE_CRITERIA.md describes. What is found is fixed here, not later.
6. **`dev`**: merge and push. The internal, closed and open tests get it.
7. **`main`**: after its days in the tests, merge and push. Production gets it at once, for everyone.
8. **Learn**: a problem that reached users becomes a test, a script check or a new line in RELEASE_CRITERIA.md.

An urgent fix takes the same path; only the days in the tests may be shortened, by the owner.

Turn on the push guard once per clone. It refuses branches outside this flow, and runs the checks before a push
to `dev` or `main`:

```
git config core.hooksPath .githooks
```

## Commits

- English, imperative mood, one logical change each: `Pin the top coin by default`.
- No personal data in code, docs or commit messages (paths, e-mails, keys). Author e-mail is the
  GitHub no-reply address.
- Never commit `keystore.properties`, `*.jks`, `local.properties` or the internal planning docs.

## Before merging into `dev`

```
./gradlew :app:testDebugUnitTest :app:lintDebug
node scripts/release-check.mjs
```

Then go through [RELEASE_CRITERIA.md](RELEASE_CRITERIA.md).

Tests must pass and lint must have no errors. New behaviour gets a test; strings go in both
`values/` and `values-pt-rBR/`; tweakable values go in `AppConfig`. See `DEVELOPMENT.md`.

## Releasing

Releases are automatic (`.github/workflows/release.yml`) and the branch decides who gets them:

| Push to | Google Play track |
|---|---|
| `dev` | Internal, closed and open tests |
| `main` | Production, for every user |

Only pushes that change the app release something; texts, pages, tests and workflows do not. Open a
**Release** issue (template), then:

1. Run `node scripts/coin-ids.mjs`, which teaches the backup price provider the coins that are new in the ranking,
   and `node scripts/binance-symbols.mjs`, which does the same for the live prices.
   Raise the default `versionName` in `app/build.gradle.kts` and write the release notes in
   `distribution/whatsnew/` (`whatsnew-en-US`, `whatsnew-pt-BR`, 500 characters each).
2. Push to `dev`. The workflow runs tests and lint, builds the signed bundle with a `versionCode`
   that always grows, and uploads it to the tests. There the app calls itself `1.15-dev`. Tag
   the commit `v1.15-dev`, and `v1.15-dev.1` and so on (`TEST_FIX` in `gradle.properties`) if the same version goes to the tests again.
3. Try that version on a phone, installed from the Play Store.
4. Merge `dev` into `main` and push. The same code is built again, with a higher `versionCode`, and
   goes to production for everyone. Watch Android vitals for a day or two. Tag it with the numbers alone (`v1.15`); tags do not release anything.

The bundle and `mapping.txt` are also kept as a download on the workflow run: copy them to the backup
folder. To release a branch again without a new commit, use "Run workflow" and tick "publish".

Do not upload a bundle built on your own machine: its `versionCode` is a fixed default. One-time
setup (service account and secrets) is in the "Set up automatic Play releases" issue.

## Rhythm

No sprints. Once per release, spend two minutes on a retro: what worked, what blocked, what moves up
from Ideas. Keep Ideas short; delete what no longer matters.
