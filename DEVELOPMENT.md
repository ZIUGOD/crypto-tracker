# Crypto Tracker - Development Guide

## Run / verify
```
./gradlew :app:assembleDebug        # build
./gradlew :app:testDebugUnitTest    # unit tests (parser, formatters, ViewModels)
./gradlew :app:lintDebug            # lint (report in app/build/reports)
node scripts/qa.mjs ui               # screen tests (app/src/androidTest), on the emulator only and keeping the data of the app
```
Optional Gradle properties (see `app/build.gradle.kts`):
- `GOOGLE_WEB_CLIENT_ID` overrides the OAuth web client ID.
- `COINGECKO_API_KEY` is a free CoinGecko **Demo** key (never a paid one: an APK can be unpacked). Put it in `~/.gradle/gradle.properties`, not in the repo. For local builds only: the published app is keyless on purpose. Keyless access is limited per IP address, so each user has their own allowance, while a Demo key has 10,000 calls a month for all users together (about 167 hours of the app open).

## Project layout (feature-first)
```
AppNavigationBar.kt  Floating bottom bar, as wide as what it shows (sizes in AppConfig.Navigation). Screens go on behind it: end what scrolls with `screenEndRoom()` and raise what sits at the bottom by `LocalBarRoom`
config/        AppConfig - every tweakable number, flag, URL and ID
auth/          GoogleSignIn (interface) + GoogleSignInClient (Credential Manager)
data/          model/, repository/ (CryptoRepository, CachingCryptoRepository, CoinParser, CoinDescriptions, NewsRepository, NewsParser), cache/ (CoinCache, NewsCache: last results saved offline), preferences/
background/    BackgroundWork: how every WorkManager job is scheduled and retried
live/          Prices to the minute in the fixed notification: LivePriceService (Android side), LivePriceUpdater (when to update), BinanceFeed (connection), LiveMarket (pure: messages, prices), BinanceSymbols (generated)
posting/       What a notification is made of and how it is shown: PriceNotifier (interface) + CryptoNotificationManager, layouts, logos, groups, whether Android allows it
notification/  What decides when to post: the WorkManager workers of prices, news and daily summary, PriceSync (turns the background sync on only while a coin is pinned; its cadence follows the notification mode in `data/preferences/NotificationMode.kt`: 15 min beside the live price service for the fixed notification, the chosen interval for periodic ones) + the Refresh action receiver
alerts/        PriceAlert, PriceAlertStore (one shared instance for screens and worker), checkPriceAlerts + PriceAlertWorker (own 15 min schedule, only while an alert is on), Android notifier
widget/        Home-screen widget with the favorite coins: PriceWidget (interface), PriceWidgetProvider + AndroidPriceWidget (when it is drawn), WidgetSync (its own 15-minute job), PriceWidgetViews, WidgetContent (pure rules)
               Each of these only uses the ones before it: posting, widget, alerts, live, notification (PackageOrderTest)
ui/alerts/     CoinAlerts (in the coin card), PriceAlertsSection (in Settings), PriceAlertDialog, PriceAlertsViewModel
update/        AppUpdateChecker (asks Google Play whether a newer version exists; shown in the Version row of Settings)
ui/theme/      Color.kt (fallback + OLED), Theme.kt (dynamic color, modes), Type.kt (+ FinancialText)
ui/components/ GroupedList.kt (cards, switches), ScreenHeader, UserAccountHeader, BannerAdView, InAppBrowser (pages in a window over the app)
ui/home/       HomeScreen (+ stateless HomeContent), HomeViewModel, CryptoRankCard (+ CoinCardDetails), CoinFormatters
ui/effects/    MarketBackground (colors of the market), SeasonalEffect (snow and others), Season (dates), EffectsState (their switches)
ui/simple/     SimpleModeState + `LocalHiddenParts`: what the user took out, chosen under the switch of `SimpleModeCard` (Settings and last step of the tour). Nothing else is left out. A hidden part must not run: anything that fetches or notifies asks `SimpleModePreferences.hides`, and `applyHiddenParts` cancels its jobs
ui/settings/   SettingsScreen, SettingsViewModel, ThemeSection, AccountSection, ProjectSection
ui/onboarding/ WelcomeScreen (first start; reopened from Settings), switched by `MainActivity`; texts `welcome_*`, delay of its buttons in `AppConfig.Onboarding`; StartHereScreen (fears of who never bought crypto, texts `start_here_*` and `fear_*`)
ui/tour/       The optional tour: steps in `TourStep`, `Modifier.tourTarget` marks what a step points at; ads and the notification question wait for its end
ui/news/       NewsScreen, NewsSkeleton, NewsCard, NewsViewModel (headlines from a public RSS feed, cached per language and topic)
```

## Where to change things
| Need to change... | Go to |
|---|---|
| A number, flag, URL, ID, interval, limit | `config/AppConfig.kt` |
| Colors | Wallpaper colors (Android 12+, Material You); fallback palette and OLED surfaces in `ui/theme/Color.kt`, chosen in `ui/theme/Theme.kt` |
| Appearance modes (Auto, Light, Dark, OLED) | `ThemeMode` in `data/preferences/ThemePreferences.kt`; picker: `ui/settings/ThemeSection.kt` |
| Type scale / figures | `ui/theme/Type.kt` (Material 3 defaults; `FinancialText` uses tabular digits) |
| App icon | `res/drawable/ic_launcher_foreground.xml` (color), `ic_launcher_background.xml`, `ic_launcher_monochrome.xml` (themed icons) and `ic_notification.xml` (status bar): the same drawing, change them together. For the store: `distribution/store/icon-512.png`, made from `icon.svg` beside it |
| Store page | `PLAY_LISTING.md` (texts) and `distribution/store/` (icon, feature graphic, screenshots per language): a push to `main` that changes them publishes them (`scripts/play-listing.mjs`). The pictures are made with `node scripts/store-pictures.mjs`: `capture` on the emulator, `compose` on the PC; the titles are in the script |
| Name on Home and its seasonal ornaments | `ui/home/AppTitle.kt`; the logo is `res/drawable/logo.xml`, one ornament per season in `logo_*.xml` (same units, 250 lower). A new season needs one: `Season` in `ui/effects/Season.kt` asks for it |
| Cards, section headers, switches | `ui/components/GroupedList.kt` |
| Options that depend on another | **Always a tree**, `ui/components/Tree.kt`: `SwitchTree` (the root is a switch), `TreeCard` (any other root), `TreeItem` and `TreeBranch` for what hangs from it by a line. Never a separate card under the one it depends on. Sizes in `AppConfig.Design.TREE_*` |
| Touch feedback (haptics) | `ui/components/Haptics.kt`: pick a `Haptic` by what the user did and play it with `rememberHaptics()`. `AppSwitch`, `SwitchCard` and `OptionRow` already do it. Strength of the composed effects: `AppConfig.Haptics` |
| Corner radii, spacing, content width | `AppConfig.Design` |
| Provider JSON mapping | `data/repository/CoinParser.kt` (pure, unit-tested) |
| Coin blurbs | `data/repository/CoinDescriptions.kt` |
| Loading blocks | `ui/components/Skeleton.kt` (lines, blocks and `SkeletonOf`, as big as the real content); used by `CoinListSkeleton`, `NewsSkeleton`, `MarketSummary` and `PriceChart`. No spinners: a wait says what is being done |
| Number fields | `format/PriceInput.kt` (what is accepted, and `isWrongPriceInput`, which leaves a number still being typed alone), `format/Thousands.kt` (thousands marks while typing) |
| News source of each language, refresh interval | `AppConfig.News` (`EDITIONS`, only sources whose license allows use beside ads); parsing in `data/repository/NewsParser.kt` (pure, unit-tested); the screen only renders `NewsViewModel` state |
| Import of a wallet history | `wallet/WalletCsv.kt` (one reader for each wallet, found by its columns), `PhoenixCsv.kt`; offered only in `-dev` versions (`WALLET_IMPORT`) |
| Fixed vs periodic notification | `NotificationMode` + `NotificationSettingsStore`; section in `ui/settings/NotificationSection.kt`; intervals in `AppConfig.Notifications` |
| Look of the price notification | `posting/PriceNotificationViews.kt` (what goes where), `NotificationArt.kt` (logos and chart as bitmaps), `NotificationText.kt` (texts); layouts `res/layout/notification_*.xml`, colors and sizes in `res/values/colors.xml` and `dimens.xml`; switches in `AppConfig.Notifications` |
| The notification coming back after a swipe | `notification/PriceReturnReceiver.kt`; delay in `AppConfig.Notifications.RETURN_DELAY_MS` |
| Home-screen widget | `widget/WidgetContent.kt` (which prices, how many rows fit, time; pure, unit-tested), `PriceWidgetViews.kt` (what goes where); layouts `res/layout/widget_*.xml`, sizes offered `res/xml/price_widget_info.xml`, colors in `colors.xml` (`-v31` for Material You), measures in `AppConfig.Widget` |
| Pin/notification rules | `HomeViewModel` (`togglePinned`); the top coin starts pinned and starred until the user changes it (`AppConfig.Notifications.DEFAULT_PINNED_TOP_COINS`) |
| Price alerts | Rules in `alerts/PriceAlertCheck.kt`; limits in `AppConfig.Alerts`. Prices are fetched by coin id (`CoinPriceRepository`), never from the list on screen, so any coin CoinGecko knows can have an alert |
| Alert of big moves | `alerts/MoveAlerts.kt` (rules, store, own worker), limits and suggested percentage in `AppConfig.MoveAlerts`; section in `ui/settings/MoveAlertSection.kt`. It looks at prices fetched for the pinned coins anyway; only with periodic notifications does it have a 15-minute job of its own. A coin is told about at most once in 24 hours |
| Daily summary | `notification/DailySummary.kt` (when, what, worker), time suggested in `AppConfig.DailySummary`; section in `ui/settings/DailySummarySection.kt`. Each run schedules the next one, so the time does not drift |
| Favorites | `data/preferences/FavoritePreferences.kt`, rules in `HomeViewModel`; apart from the pins, which became favorites once, on the first start of 1.12 |
| Portfolio | `portfolio/Portfolio.kt` (value, profit, change of the day; pure, unit-tested), `PortfolioStore.kt` (one shared instance, saved as JSON); screen and dialog in `ui/portfolio/`. Profit exists only in the currency of the purchase price |
| Bitcoin history from the Phoenix wallet | `wallet/PhoenixCsv.kt` (reads the CSV Phoenix shares), `WalletHistory.kt` (moving average price, transfers, merging; both pure, unit-tested), `BitcoinDayPrices.kt` (price on the day of each purchase, to convert currencies), `WalletStore.kt`; screens in `ui/wallet/`, share entry in the manifest. `WalletViewModel` writes the result to `PortfolioStore` as bitcoin's holding, so nothing else knows about it |
| 7 and 30 day charts | One request of 30 days per coin, asked for when the user picks a period (`CryptoRepository.fetchLongHistory`); cut and thinned in `data/model/LongHistory.kt`; limits in `AppConfig.Market` |
| Picture of a shared coin | `share/CoinPicture.kt` (what goes where), `share/CoinShare.kt` (file and share sheet); sizes in `AppConfig.Share`, colors `share_*` in `colors.xml`. Other apps read it through the `FileProvider`, which opens only `cache/shared` (`res/xml/shared_files.xml`) |
| How many coins the list shows | `AppConfig.Market.LISTED_COINS_COUNT`; `CoinFilter` adds the user's own coins, and a search looks at all of `TOP_COINS_COUNT` |
| Alerts bundled with other notifications | `posting/NotificationGroups.kt`: every alert posts in a complete group, or Android 16+ hides the pinned prices behind it |
| "Notifications are off" card and reminder | State: `HomeViewModel.onNotificationAccessChecked`; UI: `ui/home/NotificationReminder.kt`; system checks: `posting/NotificationAccess.kt` |
| UI text (any language) | `res/values/strings.xml` (English, default + fallback) and `res/values-<lang>/strings.xml` |
| Number / currency formats | `format/CoinFormatters.kt` (take a `Locale`) |
| News notifications | `notification/NewsCheck.kt` (what counts as new, worker, schedule), `AndroidNewsNotifier.kt` (channel `crypto_news`), `data/preferences/NewsNotificationPreferences.kt`; section in `ui/settings/NewsNotificationSection.kt`; interval and ids in `AppConfig.News`. Off by default |
| Notification groups in Android settings | `posting/NotificationCategory.kt` (Prices, Alerts, News) |
| Currencies offered | `PriceCurrency` in `data/model/`; names in `ui/settings/CurrencySection.kt` |
| Google sign-in on/off | `AppConfig.Account.LOGIN_ENABLED` (off: no badge, no Account section, only the legal links in Settings) |
| "About the project" rows | `ui/settings/ProjectSection.kt`; pages are in `docs/`. A new library must be added to both `licenses` pages (`LicensesPageTest` checks it) |
| Consent for ads (Europe, UK, Switzerland) | `ads/AdConsent.kt`; the form itself is a message in AdMob > Privacy & messaging. To see it in a debug build on an emulator: `AppConfig.Ads.DEBUG_CONSENT_AS_IN_EUROPE` |
| 24 hours without ads for one video | `ads/AdFreeOffer.kt` (the video), `AdFreePass.kt` (the time; pure, unit-tested), `ui/components/AdFreeStrip.kt` (line under the banner and its question); length in `AppConfig.Ads.AD_FREE_MS`. Offered only with a rewarded unit: `ADMOB_REWARDED_UNIT` in `app/build.gradle.kts`, empty in release until it is created in AdMob |
| Colors of the market behind the screens | `data/model/MarketMood.kt` (pure, unit-tested; the 30-day change comes with the prices, so it costs no request), `ui/effects/MarketBackground.kt`; strength and speed in `AppConfig.Effects` |
| Effects of the season | A new one: an entry in `ui/effects/Season.kt` and its dates in `seasonOn` (unit-tested). They are drawn over the content only: AdMob forbids covering an ad |
| Focus on the open coin | `CoinList.kt` (`bringToMiddle`, `steppedBack`); values `UNFOCUSED_*` in `AppConfig.Design` |
| Icons of the bottom bar | `NavigationIcon.kt` (how each one moves), icons and motion of each tab in `AppDestinations`; size and labels in `AppConfig.Navigation` |
| Ad IDs (production only in production, samples elsewhere) | `hasRealAds` and `buildTypes` in `app/build.gradle.kts` (feeds the manifest and `AppConfig.Ads`) |

## Localization (English + Portuguese-BR + Spanish)
- English (`res/values/strings.xml`) is the fallback, not the default: the app follows the phone ("Automatic") until the user picks a language in Settings (`AppLanguage.resolve`: any Portuguese becomes pt-BR, any Spanish becomes es, anything unsupported becomes English). Up to 1.6 it started in English and dollars for everyone; `migrateToAutomaticDefaults` keeps those for whoever already used the app. The choice is stored by `LanguagePreferences` and applied by `AppLocale.wrap(context)` in `MainActivity.attachBaseContext`. Changing it in Settings recreates the Activity.
- No UI text in Kotlin: use `stringResource(R.string.x)` (or `context.getString` for toasts/notifications). ViewModels never hold text - they emit typed state/events (`HomeError`, `SettingsEvent`) and the screen maps them to strings.
- Anything that runs without an Activity (notifications, the background worker) wraps its context with `AppLocale.wrap`, see `CryptoNotificationManager`.
- Prices and percentages are formatted with the selected locale (`US$1.234,50` in pt-BR). Never format with a hard-coded `Locale.US` in UI code; use `appLocale()` in composables.
- The currency (`PriceCurrency`, stored by `CurrencyPreferences`) is independent from the language: it follows the device region until the user picks one, and is US dollars where the region's currency is not supported. Every `CryptoCoin` carries the currency of its amounts, also in the cache; format with `coin.currency`, never with the stored choice.
- CoinGecko's price history is always in US dollars, so `CryptoRepository` converts it with a dollar rate refreshed at most every 15 minutes (`AppConfig.RateLimit.USD_RATE_INTERVAL_MS`). Without a rate there is no chart.
- **Add a language:** (1) add an entry to `AppLanguage` (tag + native name); (2) create `res/values-<qualifier>/strings.xml` (`es` -> `values-es`, `pt-BR` -> `values-pt-rBR`) with every key of the default file. `StringResourcesTest` fails when a key or a `%1$s` placeholder is missing. The language picker lists the new entry automatically. (3) Write its legal pages in `docs/<legalPath>` and its section in `PLAY_LISTING.md`.
- **Add a currency:** add an entry to `PriceCurrency` and its name in `CurrencySection.kt`. Check how Binance quotes it: `LiveMarket` needs `USDT` + code, or the other way around as with the euro (`EURUSDT`).

## Checking a version
`node scripts/qa.mjs` runs the repeated steps with short output: `build` (tests, lint, APK and bundle), `start`, `install`, `tap`, `tabs`, `narrow` and others, listed at the top of the file. It only talks to the emulator.

## Architecture rules
- One-way data flow: `Repository/Store -> ViewModel (StateFlow) -> Composable`. Screens render state and forward events; they never touch SharedPreferences, repositories or the notification manager.
- Every screen has a stateful entry point (gets the ViewModel) and stateless content composables (take state + lambdas) - this keeps them previewable and testable.
- ViewModels depend on interfaces (`ICryptoRepository`, `PinnedCoinsStore`, `PriceNotifier`, `ThemeStore`, `SessionStore`, `GoogleSignIn`) and expose a `Factory` for production wiring. Tests construct them directly with fakes.
- Polling runs only while the app is in the foreground (`HomeViewModel.isAppActive`); background refresh belongs to WorkManager. Screens collect state with `collectAsStateWithLifecycle`.
- The list (`fetchTopCryptos`, 250 coins, some 43 KB) comes without price histories, which would make it nine times larger. They come by page: once the list rests, one request brings those of the 25 coins from the first one on screen without a chart (`HomeViewModel.onCoinsShown`); opening or pinning a coin asks at once, for it and its neighbours. They are reused for 30 minutes, and only those of the pinned and open coins are saved (`AppConfig.Market`). The background job asks for the pinned coins alone (`fetchCoins`).
- CoinPaprika, the fallback, has other ids. `CoinPaprikaIds.kt` pairs them with CoinGecko's and is generated by `node scripts/coin-ids.mjs`; a coin without a pair is left out, since a wrong id would show the price of another coin.
- Every successful fetch is saved by `CachingCryptoRepository` (used by the ViewModel and the worker), the pinned coins of the background job in a file of their own; `HomeViewModel` shows that list as `isStale` on start, so the app works offline. The cache and session prefs are excluded from backup.
- One ongoing notification summarizes all pinned coins (id `AppConfig.Notifications.SUMMARY_NOTIFICATION_ID`), re-posted on every update so its time is the fetch time; it has a Refresh action. A pinned coin outside the top 250 is asked for by id and listed too. One that no provider answers for is left out, and is forgotten once the pin limit is hit, so it never uses up a place.
- Background sync (WorkManager, 15 min) exists only while at least one coin is pinned (`PriceSync`); the worker makes no network call when nothing is pinned or when notifications are blocked. It never posts while the live price service runs.
- The fixed notification is kept to the minute by `live/LivePriceService`, a foreground service of type `specialUse` (`dataSync` is limited to 6 hours a day and may not start at boot). It exists only with a coin pinned, the fixed mode and notifications allowed, and its notification is the price notification itself. `LivePriceUpdater` has the rules: prices from Binance's `@miniTicker` stream (`BinanceFeed`: reconnects after the 24-hour limit, a drop or a change of network), one update a minute, nothing at all while the screen is off, and the usual providers for coins without a live price. Each update also checks the price alerts of the coins with a live price; the alerts' own 15-minute job covers the rest. Limits in `AppConfig.LivePrices`; `ENABLED = false` goes back to the 15-minute job. Google Play asks for a declaration of this service (App content > Foreground service permissions).
- The reminder to rate the app (`RatingReminder`, `RatingCard`) is a card at the top of Settings, some days after the first start, until it is dismissed or the store is opened. Its text stays neutral: Google Play does not allow asking for a given number of stars or offering anything for a review.
- The coin converter (`format/CoinConverter`) uses the price on the card and asks for nothing new; it says so when that price is an old one.
- `BinanceSymbols.kt` says which symbol each coin has on Binance and is generated by `node scripts/binance-symbols.mjs`, which only pairs coins whose symbol and price agree. Binance quotes in Tether, taken as a dollar; other currencies are converted with the dollar rate of the list's provider. Binance's own price of Tether in reais was 0.5% to 1% away from it, enough to set off an alert with nothing having happened. Without a rate from the last 24 hours the usual providers are asked instead.
- Android may stop the service while it optimizes the app's battery use. Settings and a dialog, once per session, send the user to the system page (`BatteryAccess.kt`; on Samsung since Android 15 to the page of the app, as their battery page crashes when an app opens it); the one-tap question is avoided because Google Play restricts its permission.
- Star = widget, bell = notification, and neither depends on the other. `widget/WidgetSync.kt` fetches the favorites every 15 minutes into a cache of its own, only while a widget is placed and a coin has a star, also with nothing pinned or notifications blocked. The widget draws, for each coin, the newest price of the three caches, so a favorite that is also pinned is fresher; it is redrawn when any of them, the favorites, the language or its size change.
- The battery dialog on Home needs a real sign: `LivePriceService.update` records when Android refuses to start the service, and `data/preferences/BatteryReminder.kt` decides (never on the first day, once a week, not after two refusals; `AppConfig.BatteryReminder`).
- The Fear & Greed index (`FearGreedRepository`, alternative.me) is asked for on Home only when the source said it would have a new value. Its terms ask for the source beside the number. It shares the market summary (`ui/home/MarketSummary.kt`) with the value of the 100 biggest coins (`LISTED_COINS_COUNT`, those of the list), added up from the list already fetched (`MarketTotal.kt`, no request of its own; its line of the day comes from the price histories of the coins on screen). Settings can switch the summary off, and then the index is not asked for.
- One-off messages (toasts) are `SharedFlow` events, not state.
- Never keep an Activity `Context` in a ViewModel: build `GoogleSignInClient` in the UI and pass it per call.

## Code conventions
- Use theme tokens (`MaterialTheme.colorScheme.*`, `MaterialTheme.typography.*`) and the cards of `GroupedList.kt`; no literal colors or `fontSize` in screens.
- Financial figures use `FinancialText` styles; direction (up/down) is shown with arrow + sign, not color alone.
- Keep composables small and named for what they show (see `CryptoRankCard.kt`); a file over ~250 lines is a signal to split.
- No getters with side effects (`PinnedCoinsStore.getSelectedCoinIds` is a pure read).
- Every new parser, formatter or ViewModel behavior ships with a unit test.

## Before release checklist
- [x] AdMob: `app/build.gradle.kts` uses the production IDs only when the release workflow builds production (`-PVERSION_NAME` with numbers alone); debug, local and `-dev` versions keep the sample IDs.
- [ ] Publish `docs/` on GitHub Pages: repo Settings > Pages > Deploy from a branch, branch `main`, folder `/docs` (URL `https://ziugod.github.io/crypto-tracker/`; it must match `AppConfig.Legal`; the repo must stay public). The pages in `docs/` (English, `docs/pt-br/` and `docs/es/`) are written for `AppConfig.Account.LOGIN_ENABLED = false`; if login is turned on, add the account data back to the privacy policy first. They have not had a legal review.
- [x] Fallback price provider is CoinPaprika (CoinCap v2 was retired). Request limits live in `AppConfig.RateLimit`; behavior is in `CryptoRepository` / `ProviderGuard`.
- [x] User-facing strings live in `strings.xml` (English + pt-BR + es).
- [ ] Visual pass on a real device: Auto/Light/Dark/OLED, wallpaper colors on and off, small screens, font scale 1.3x, Android 11 (fallback colors).
