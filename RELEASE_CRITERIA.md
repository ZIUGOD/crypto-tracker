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

**Keeps to Google's rules**
- Every item of "Never punished by Google" below is met.

## To `main`: production

Everything above, and:

- 🤖 The app code is exactly what is on `dev`, so testers had this same version.
- The version was installed from the Play Store test and used on a real phone.
- It spent at least 2 days in the tests, with no new crash or ANR in the Play Console and no open serious report.
- AdMob > Policy center and the Play Console > Policy status were opened this week by the owner: no open warning, or
  each one written in the release issue with how this version deals with it. A suspended AdMob account does not stop a
  release that makes the ads safer; it stops any other change to the ads.
- The European consent message is published.
- The owner has not asked to hold this version.

Production goes to every user at once, as the owner decided on 2026-12-24. If something serious appears, halt the
release in the Play Console and send a fix with a higher version.

## Never punished by Google

AdMob suspended the account for invalid traffic around 2027-01-02. These items exist so that it does not happen again, on
AdMob or on Google Play. They have **no exceptions**, not even the owner's: a rule that seems wrong is changed here first,
with the official page that allows it.

**Ads are only seen by real users**
- 🤖 The built bundle of a test version has no real ad unit, and that of production has no sample one.
- Nobody of the project clicks a real ad, watches the real video for hours without ads, or asks anyone to. [1]
- The phones of the owner and of the family are in AdMob > Settings > Test devices before they get a production version. An
  ad there says "Test Ad"; if it does not, close the app and fix that first. A new phone or a reset advertising ID needs it again. [2]
- Real ads are never opened by a script, and the emulator is the only device scripts use.
- No paid installs, exchanges of installs or reviews, or traffic bought for the app.

**Ads cannot be tapped by mistake**
- 🤖 At least 12 dp that do nothing when tapped, and a line, between the banner and anything else. [3] (Google gives no number; 12 is ours.)
- 🤖 Ads are asked for in two places only: one banner per screen and the video. A new kind of ad needs its own review.
- The banner neither floats over content, moves with the scrolling nor is covered: not by effects, the tour, dialogs or the
  bottom bar. [3] Seen on the emulator with the sample ad showing (`node scripts/qa.mjs start -dns-server 8.8.8.8`), on a
  normal and a narrow screen, on every tab that changed.
- The video starts only after the user asks and was told the reward; they can refuse; the reward is used inside the app and
  is never money or crypto. [4]
- No ad, and nothing that looks like one, in the widget, the notifications or outside the app. [5]
- After an ad fails, it is asked for again only when the screen is opened again, never in a loop.

**Payments**
- 🤖 No Bitcoin address, payment link or donation page in the app or in the store page.
- Nothing in the app is unlocked by a payment made in it outside Google Play's billing, donations included. [6]

**What we declare is what the app does**
- 🤖 The bundle names no permission that was not reviewed.
- A change to a permission, library, service contacted or data kept: compare the Data safety form, the privacy policy in
  the three languages and the foreground service declaration, and write the result in the release issue. [7] [8]
- The Financial features declaration is filled in. The app gives no advice, sells nothing, and never says to buy, sell or
  that someone will gain. [9]
- News and prices are used as their licence allows, with the credit on screen. **Open:** CoinGecko asks for a paid plan (task 3).

**Store page**
- 🤖 The name has no emoji and no words such as "best", "free" or "#1"; `play-listing.mjs` checks the lengths. [10]
- The pictures come from this version, and every feature in the text exists in production, not only in `-dev`. [10]
- No anonymous praise, no repeated keywords, no logo of another company used as ours. [10]

**After each release to production**
- On days 1, 3 and 7 the owner looks at AdMob (clicks, click rate, policy center) and at the Play Console (policy status, crashes).
- Clicks far above the usual, or many from one place: take the banner out with a new version first, look for the reason after.
  With this few impressions, 3 clicks in a day already deserve a look. (The number is ours, not Google's.)
- A message from Google is answered within its deadline, and nothing that touches what it is about is released before that.
- Never a second AdMob or Play account to get around a punishment. [11]

Pages read on 2027-01-02; read them again every 3 months or before a change to ads, payments or permissions:
[1] support.google.com/admob/answer/3342054 · [2] …/admob/answer/9691433 · [3] …/admob/answer/6275345 and 6275335 ·
[4] …/admob/answer/7313578 · [5] …/googleplay/android-developer/answer/9857753 · [6] …/android-developer/answer/9858738 and 10281818 ·
[7] …/android-developer/answer/10787469 · [8] …/android-developer/answer/13392821 · [9] …/android-developer/answer/9876821 and 13849271 ·
[10] …/android-developer/answer/9898842 · [11] …/admob/answer/9686306 and …/android-developer/answer/9899234

## Who decides

| Branch | Decision |
|---|---|
| `dev` | Automatic, once every item for `dev` is met |
| `main` | Automatic, once every item for `main` is met |

The owner is told what went out and when. Automatic does not mean assumed: an item counts as met only with
evidence (a test result, a measurement, a screenshot, what the Play Console shows). Items that only the owner
can see, such as the phone test, the Play Console and AdMob, wait for the owner's answer.
