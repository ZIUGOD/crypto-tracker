# Release criteria

What a version must meet before it goes to `dev` (testers) and to `main` (everyone). Read this before every
push to either branch. **One unmet item means no push.** An exception is the owner's decision and is written
down in the release issue.

The items marked 🤖 are checked by the release workflow, which uploads nothing when one fails. The others are
checked by whoever prepares the version, who writes the result in the release issue.

## To `dev`: internal, closed and open tests

**Works**
- 🤖 Every unit test passes and lint has no errors.
- 🤖 The release bundle builds (R8 included).
- Every screen test passes on the emulator (`node scripts/qa.mjs ui`): they use the Home screen at random and look for
  places the user cannot get out of.
- No known defect that loses data, crashes, shows a wrong price or blocks a feature. Smaller ones are fixed too,
  or listed in the release issue with the reason to wait.
- The release build was used on an emulator or phone: first run, list, alerts, news, settings, notification.
- Offline start, both price providers failing and coming back online all behave.

**Is light**
- 🤖 What the bundle sends to phones is no larger than the limit in `scripts/release-check.mjs`.
- Start-up, scrolling and memory were measured on the release build and are not worse than the last version.
- Nothing new runs in the background without a reason written in the release issue.

**Looks right**
- The Home screen is the coin list. Any other text there needs a reason: something the user must act on or know.
- Checked in light, dark and OLED themes, in every language of the app, on a narrow screen and with large text:
  nothing cut, overlapping or untranslated.

**Is honest and safe**
- 🤖 Test-only switches are off and no key, password or internal document is in the repository.
- 🤖 Release notes exist in both languages, up to 500 characters each, and the version is newer than the last tag.
- The privacy policy and the Play data safety form match what the app does.

## To `main`: production

Everything above, and:

- 🤖 The app code is exactly what is on `dev`, so testers had this same version.
- The version was installed from the Play Store test and used on a real phone.
- It spent at least 2 days in the tests, with no new crash or ANR in the Play Console and no open serious report.
- AdMob has no policy problem that this version would make worse, and the European consent message is published.
- The owner has not asked to hold this version.

Production goes to every user at once, as the owner decided on 2026-12-24. If something serious appears, halt the
release in the Play Console and send a fix with a higher version.

## Who decides

| Branch | Decision |
|---|---|
| `dev` | Automatic, once every item for `dev` is met |
| `main` | Automatic, once every item for `main` is met |

The owner is told what went out and when. Automatic does not mean assumed: an item counts as met only with
evidence (a test result, a measurement, a screenshot, what the Play Console shows). Items that only the owner
can see, such as the phone test, the Play Console and AdMob, wait for the owner's answer.
