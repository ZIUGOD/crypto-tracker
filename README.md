<h1 align="center">Crypto Tracker</h1>

<p align="center">
  Live prices for the top 100 cryptocurrencies, pinned to your notification bar.<br>
  Fast, private and made by hand. No account, no sign-up, no clutter.
</p>

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="Android 9+" src="https://img.shields.io/badge/Android-9%2B%20(API%2028)-3DDC84?logo=android&logoColor=white">
  <img alt="Languages" src="https://img.shields.io/badge/Languages-English%20%C2%B7%20Portugu%C3%AAs%20(BR)%20%C2%B7%20Espa%C3%B1ol-orange">
  <img alt="Privacy" src="https://img.shields.io/badge/Account-none-success">
</p>

<p align="center">
  <img src=".github/images/home.png" width="250" alt="Home: the ranking, with Bitcoin and Ethereum pinned">
  &nbsp;
  <img src=".github/images/settings.png" width="250" alt="Settings: the simple mode and what it hides">
  &nbsp;
  <img src=".github/images/start-here.png" width="250" alt="Start here: short answers for who never bought crypto">
</p>

## What it does

- **Top 100 ranking** with price and 24 h change, refreshed every minute while the app is open, and search by name or
  symbol among the top 250. Your own coins are always listed.
- **Bitcoin only.** One switch, also offered on the first start, makes the whole app about Bitcoin: Home, portfolio, widget
  and notifications. The other coins are kept for when it is switched off.
- **Simple mode.** A switch with what it hides right under it: most of the ranking, the market numbers, the news,
  the portfolio and the alerts. What is hidden stops running, and its settings leave too.
- **For beginners.** An optional tour on the first start, "Start here" with short answers to the most common fears, coins in
  plain words, and an explanation of each market number at a tap.
- **Portfolio.** Note down how much you have of each coin, and what you paid if you like, to see its value, the change
  of the day and since you bought. It stays on the phone.
- **Prices in your notification bar.** Pin up to 5 coins and read them without opening the app. The
  top coin comes pinned by default; unpin it any time.
- **A notification your way.** Keep it fixed in the status bar (default, refreshed every minute while the
  screen is on), or switch to a periodic one every 30 minutes to 12 hours. The background check runs
  only while a coin is pinned.
- **Home-screen widget** with your favorite coins, their price and 24 h change. It updates by itself about every 15
  minutes, with or without the notification.
- **Price alerts.** Choose a price for a coin and get one notification, with sound, when it is reached. Checked
  about every 15 minutes, also with the app closed; pinned coins, usually every minute while the fixed
  notification is on and the screen is lit.
- **Alert of big moves.** Know when a pinned coin rises or falls 5% in 24 hours, or any percentage you choose. Off by
  default, at most once a day per coin.
- **Daily summary.** One silent notification a day with your pinned coins, at the time you choose. Off by default.
- **Favorites.** Mark any number of coins with a star to list only those and see them in the widget.
- **Market summary.** The Fear & Greed index, by alternative.me, beside the value of the 100 biggest coins. You can switch
  it off in Settings.
- **Share a coin** as a picture with its price and chart.
- **Price charts of 24 hours, 7 and 30 days** and market stats in each coin's details, with text you can select and copy.
- **Converter** in each coin's details, from coins to money and back.
- **News.** The latest editions of the weekly Bitcoin Optech newsletter, in Portuguese or English,
  refreshed at most every 12 hours. Read them in the app (Chrome Custom Tabs) or in your browser.
- **Works offline** by showing the last prices it received.
- **Material You design.** Follows your wallpaper colors on Android 12+, with Auto, Light, Dark and
  true-black **OLED** themes.
- **English, Brazilian Portuguese and Spanish; dollars, reais and euros.** Language and currency follow your phone; you can choose others in
  Settings.
- **Private by design.** No account, no analytics of its own, preferences stay on the device. See the
  [Privacy Policy](https://ziugod.github.io/crypto-tracker/privacy-policy/) and
  [Terms of Use](https://ziugod.github.io/crypto-tracker/terms-of-use/).

## Under the hood

| | |
|---|---|
| Language / UI | Kotlin, Jetpack Compose, Material 3 |
| Structure | Feature-first packages, `ViewModel` + `StateFlow`, repositories behind small interfaces |
| Data | [CoinGecko](https://www.coingecko.com/) with [CoinPaprika](https://coinpaprika.com/) as a fallback, and [Binance](https://www.binance.com/) for the live prices of the fixed notification; news from [Bitcoin Optech](https://bitcoinops.org/) (MIT license); both cached locally |
| Background work | WorkManager (periodic price check at the chosen cadence, only while a coin is pinned; a separate check for price alerts, only while one is on) |
| Images | Coil |
| Ads | Google AdMob banners (test ads in debug builds) |
| Build | Gradle (Kotlin DSL), R8 optimization, baseline profile |
| Tests | JUnit unit tests for parsing (prices, price history, RSS), formatting, view models and notification logic |

Every tweakable value (number of coins, refresh intervals, limits, links) lives in
[`AppConfig`](app/src/main/java/com/example/crypto_tracker/config/AppConfig.kt). The architecture and
conventions are described in [`DEVELOPMENT.md`](DEVELOPMENT.md).

## Build and run

You need Android Studio (or a JDK 17+ and the Android SDK).

```bash
./gradlew :app:installDebug          # build and install on a connected device or emulator
./gradlew :app:testDebugUnitTest     # unit tests
./gradlew :app:lintDebug             # lint
```

Optional: a free CoinGecko *Demo* API key raises the rate limit. Put
`COINGECKO_API_KEY=...` in `~/.gradle/gradle.properties` so it never reaches git. Without it the app
runs keyless.

Release builds are signed with a key kept outside the repository (`keystore.properties`, git-ignored).
Without that file a release build is simply left unsigned.

## Contributing and workflow

This is a one-person project run as a light Kanban board. The flow, branches and commit conventions
are in [`CONTRIBUTING.md`](CONTRIBUTING.md); ideas and bugs go in the
[issues](../../issues) with the provided templates.

## Disclaimer

Crypto Tracker is for information only and is **not financial advice**. Prices come from third
parties and may be delayed or wrong.

---

<p align="center">Made with ☕ by ZIUGOD<br><sub>For my people of light ✨</sub></p>
