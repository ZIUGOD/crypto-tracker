package com.example.crypto_tracker.config

import com.example.crypto_tracker.BuildConfig
import com.example.crypto_tracker.data.model.NewsEdition
import com.example.crypto_tracker.data.model.NewsTopic
import com.example.crypto_tracker.data.model.PriceCurrency
import com.example.crypto_tracker.data.preferences.AppLanguage

/**
 * Centralized Application Configuration object.
 *
 * Stores all global constants, network endpoints, timing intervals, and business logic caps
 * in a single source of truth for easy future adjustments and long-term project maintainability.
 *
 * Rule of thumb: if a value is something a developer may want to tweak without reading the code
 * that uses it (a number, a flag, a URL, an ID), it belongs here.
 */
object AppConfig {

    // Strength (0 to 1) of the touch effects the app composes itself; the others are tuned by the phone (Haptics.kt)
    object Haptics {
        const val MOVEMENT_SCALE = 0.35f
        const val TICK_SCALE = 0.4f
    }

    // Layout and motion of the Material You design (colors live in ui/theme)
    object Design {
        /** Ask for the display's fastest refresh rate (90/120 Hz) instead of letting the system pick 60 Hz. */
        const val REQUEST_HIGH_REFRESH_RATE = true

        /** Empty space between the screen edges and the cards. */
        const val SCREEN_MARGIN_DP = 16

        /** Height of the "C" of the logo in the name of the app, on Home. In sp: it grows with the text. */
        const val TITLE_LOGO_SP = 22

        /** Widest the content grows on tablets and landscape; it stays centered beyond this. */
        const val MAX_CONTENT_WIDTH_DP = 640

        /** Corner radius at the outer ends of a card group. */
        const val GROUP_CORNER_DP = 20

        /** Corner radius where two cards of the same group meet. */
        const val GROUP_ITEM_CORNER_DP = 4

        /** Gap between two cards of the same group. */
        const val GROUP_ITEM_GAP_DP = 2

        /** Round tinted background behind a card's leading icon, and the icon inside it. */
        const val ICON_BADGE_SIZE_DP = 32

        /** The tree of options that depend on another (ui/components/Tree.kt), also the line beside an open article. */
        const val TREE_LINE_DP = 2

        /** From a line of the tree to what hangs from it: its step to the side. */
        const val TREE_BRANCH_DP = 20

        /** Radius of the curve where an item leaves the line. */
        const val TREE_BEND_DP = 10

        /** Logo of a coin that hangs from a line, smaller than that of a card. */
        const val TREE_COIN_SIZE_DP = 28
        const val ICON_BADGE_ICON_SIZE_DP = 18

        /** From this system font scale on, a coin row puts the price under the name instead of beside it. */
        const val COIN_ROW_STACK_FONT_SCALE = 1.3f

        /** Windows narrower than this also stack the coin row. */
        const val COIN_ROW_STACK_BELOW_WIDTH_DP = 360

        /** In windows lower than this (a phone in landscape) the price alert dialog puts its buttons beside the field. */
        const val SHORT_WINDOW_BELOW_HEIGHT_DP = 480

        /** How long a coin card takes to open its details. Higher = slower, softer. */
        const val CARD_EXPAND_DURATION_MS = 450

        /** How long a coin card takes to close its details; a bit shorter than opening feels natural. */
        const val CARD_COLLAPSE_DURATION_MS = 350

        /** Blocks shown while content loads: how faint they get and how long each fade takes. */
        const val SKELETON_MIN_ALPHA = 0.45f
        const val SKELETON_PULSE_MS = 900

        /** Coins drawn while the first list loads: enough to fill a tall screen. */
        const val SKELETON_COIN_ROWS = 12

        /** Height of the search bar above the coins. */
        const val SEARCH_BAR_HEIGHT_DP = 48

        /** Narrowest the position of a coin is drawn; three digits fit, so all rows line up. */
        const val RANK_MIN_WIDTH_DP = 21

        /** The row of a coin is kept narrow, so there is room for its name: gap between its parts, logo, and size of its switch. */
        const val COIN_ROW_GAP_DP = 6
        const val COIN_LOGO_SIZE_DP = 28
        const val COIN_SWITCH_SCALE = 0.8f

        /** While a coin is open the others step back: their opacity, and their blur from Android 12 on. */
        const val UNFOCUSED_ALPHA = 0.45f
        const val UNFOCUSED_BLUR_DP = 3

        /** How much of the coin above stays in sight when the open one is taller than the screen. */
        const val UNFOCUSED_PEEK_DP = 36

        /** Height of the 24h price chart inside an open coin card, and the thickness of its line. */
        const val PRICE_CHART_HEIGHT_DP = 72

        /** Home with Bitcoin alone: its chart and logo, the gap between its cards, and the dot of the price of the day. */
        const val BITCOIN_CHART_HEIGHT_DP = 180
        const val BITCOIN_LOGO_SIZE_DP = 40
        const val BITCOIN_SECTION_GAP_DP = 12
        const val DAY_RANGE_DOT_DP = 12
        const val PRICE_CHART_LINE_DP = 2

        /** Opacity of the tint under the chart line, at its strongest (top). */
        const val PRICE_CHART_FILL_ALPHA = 0.25f

        /**
         * Smallest price swing the chart's height stands for, as a percentage of the price. Without it a
         * stablecoin moving 0.05% would be drawn like a crash.
         */
        const val PRICE_CHART_MIN_RANGE_PERCENT = 1.0
    }

    // Welcome screen of the first start
    object Onboarding {
        /** False never shows it by itself; Settings can still open it. */
        const val WELCOME_ENABLED = true

        /** How long its button takes to fill up before it works, so a stray tap does not skip the screen. */
        const val BUTTON_DELAY_MS = 2_000L

        /** How dark the app gets behind the tour, from 0 to 1. */
        const val TOUR_SCRIM_ALPHA = 0.72f

        /** Room between what the tour points at and the edge of the light around it. */
        const val TOUR_HOLE_MARGIN_DP = 4
        const val TOUR_CARD_MAX_WIDTH_DP = 420

        /** Half a beat of the outline around what the portfolio guide points at. */
        const val POINTER_BEAT_MS = 800

        /** "Start here" tells how much bitcoin this is, in the user's currency, with this many decimals. */
        const val EXAMPLE_MONEY = 50.0
        const val EXAMPLE_DECIMALS = 6
    }

    /** The card in Settings that asks for a rating on Google Play. It shows until it is answered once, then never again. */
    object Rating {
        const val REMINDER_ENABLED = true

        /** Days since the installation before it shows: only someone who knows the app can rate it. */
        const val REMINDER_AFTER_DAYS = 5L

        /** Lowest window in which the card hangs from the top, out of the scrolling settings. */
        const val HANGING_MIN_HEIGHT_DP = 480
    }

    /** The Fear & Greed index above the search. Its source asks for its name right beside the number. */
    object FearGreed {
        const val URL = "https://api.alternative.me/fng/?limit=1"
        const val SOURCE_NAME = "alternative.me"

        /** Width of the half circle and thickness of its band. */
        const val GAUGE_WIDTH_DP = 88
        const val GAUGE_THICKNESS_DP = 8

        /** It is of one day; older than this it is not shown. */
        const val MAX_AGE_HOURS = 48L

        /** Least time between two questions while the source has nothing new or does not answer. */
        const val RETRY_INTERVAL_MS = 900_000L
    }

    /** The network section of the Bitcoin Home. Bitview is CC BY 4.0: its name and the license must stay beside the data. */
    object BitcoinNetwork {
        const val API_URL = "https://bitview.space/api/v1/"
        const val SOURCE_NAME = "Bitview"
        const val SOURCE_PAGE_URL = "https://bitview.space"
        const val LICENSE_NAME = "CC BY 4.0"
        const val LICENSE_URL = "https://creativecommons.org/licenses/by/4.0/"

        /** How often it is asked for, only with the section or its screen in sight. */
        const val POLL_INTERVAL_MS = 60_000L

        /** An answer younger than this is not asked for again, such as when the user goes from tab to tab. */
        const val MIN_INTERVAL_MS = 30_000L

        /** Older than this it is shown as saved data. Allows one failed question. */
        const val RECENT_FOR_MS = 150_000L

        /** Older than this a fee is not shown. */
        const val FEES_MAX_AGE_MS = 3_600_000L

        /** Average time between blocks, kept by the rules of Bitcoin. */
        const val BLOCK_INTERVAL_MS = 600_000L

        /** A simple transfer (one input, two outputs, SegWit), to show a fee as money. */
        const val TRANSFER_SIZE_VBYTES = 140

        /** Lines of the lists on the full screen. */
        const val BLOCKS_SHOWN = 6
        const val MINERS_SHOWN = 6
        const val MINER_BAR_HEIGHT_DP = 6
    }

    /** The dialog about battery optimization, shown only after Android stopped the fixed notification. */
    object BatteryReminder {
        const val ENABLED = true

        /** The first start already has the welcome and the notification permission. */
        const val QUIET_HOURS_AFTER_INSTALL = 24L
        const val DAYS_BETWEEN = 7L

        /** After this many "Not now" it never comes back. */
        const val MAX_REFUSALS = 2
    }

    /** The converter in an open coin card. */
    object Converter {
        /** Decimals of an amount of money, and of an amount of coins, from 1 up. */
        const val MONEY_DECIMALS = 2
        const val COIN_DECIMALS = 6

        /** Digits kept below 1, where decimals alone would turn a small amount into zero. */
        const val MONEY_SMALL_DIGITS = 4
        const val COIN_SMALL_DIGITS = 6

        /** Highest amount accepted. A little money buys trillions of the cheapest coins. */
        const val MAX_AMOUNT = 1e18
    }

    // Bottom Navigation Bar Configuration
    object Navigation {
        const val ICON_SIZE_DP = 26

        /** Height of a tab, and the width of one that shows only its icon. */
        const val TAB_HEIGHT_DP = 48

        /** From the floating bar to the bottom of the screen, or to the buttons of Android. */
        const val BAR_MARGIN_DP = 12

        /** Largest text size of the name of the open tab, so that the bar still fits on a narrow phone. */
        const val LABEL_MAX_FONT_SCALE = 1.3f
    }

    // Market data
    object Market {
        /** Its id for CoinGecko, which is the one the app uses. */
        const val BITCOIN_ID = "bitcoin"

        /** How many top-ranked coins are requested and can be searched. 250 is the most CoinGecko sends in one request. */
        const val TOP_COINS_COUNT = 250

        /** How many of them the list shows before any search. The user's own coins are listed whatever their rank. */
        const val LISTED_COINS_COUNT = 100

        /**
         * Show a 24h price chart in the open coin card and the notification. The history is asked from CoinGecko
         * only for the open and the pinned coins: for the whole list it would be nine times the size of the prices.
         */
        const val SHOW_PRICE_CHART = true

        /** Hourly prices kept per coin for the chart. */
        const val PRICE_HISTORY_HOURS = 24

        /** Least share of the market value whose prices of the day must be known to draw its line. */
        const val TOTAL_TREND_MIN_SHARE = 0.8

        /** Least width of the market value on Home, and height of the line under it. */
        const val TOTAL_TREND_WIDTH_DP = 124
        const val TOTAL_TREND_HEIGHT_DP = 24

        /** How long a history is reused before it is asked again; the provider adds one price per hour. */
        const val PRICE_HISTORY_INTERVAL_MS = 1_800_000L

        /** While a new history cannot be had, the last one still serves until this old. */
        const val PRICE_HISTORY_MAX_AGE_MS = 7_200_000L

        /** A card has to stay open this long before its chart is asked for, so flicking through coins asks for nothing. */
        const val PRICE_HISTORY_DELAY_MS = 250L

        /** Charts asked for in one request: those of the coins on screen and the next ones. About 1.6 KB each. */
        const val PRICE_HISTORY_PAGE_SIZE = 25

        /** The list has to rest this long before the charts of the coins on screen are asked for. */
        const val PRICE_HISTORY_REST_MS = 600L

        /** Shortest time between two of those requests: CoinGecko refuses more than a few per minute. */
        const val PRICE_HISTORY_PAGE_INTERVAL_MS = 12_000L

        /** Waits before an open card asks again for a chart that did not come. */
        val PRICE_HISTORY_RETRY_DELAYS_MS = listOf(4_000L, 15_000L, 35_000L)

        /** With fewer valid prices than this there is no chart, rather than a misleading one. */
        const val PRICE_HISTORY_MIN_POINTS = 12

        /** Days of the long history, asked for only when the user picks a longer chart. One request serves them all. */
        const val LONG_HISTORY_DAYS = 30

        /** Most points drawn of a long chart: more than the screen can show would only cost time. */
        const val LONG_CHART_MAX_POINTS = 120

        /** A coin younger than this part of a period has no chart of it, which would say it goes back further. */
        const val LONG_CHART_MIN_COVERAGE = 0.95
    }

    /** The picture of a coin the user sends to others. Colors are in res/values/colors.xml (share_*). */
    object Share {
        const val WIDTH_PX = 1080
        const val HEIGHT_PX = 1080

        /** Without a chart to show there is less to fill. */
        const val HEIGHT_WITHOUT_CHART_PX = 620

        /** Folder in the app's cache; the same one is in res/xml/shared_files.xml. */
        const val FOLDER = "shared"

        /** Pictures older than this are deleted when a new one is made: by then the other app has read them. */
        const val KEEP_MS = 3_600_000L

        /** Added to the application id; the same one is in the manifest. */
        const val AUTHORITY_SUFFIX = ".share"
    }

    // Network & API Endpoints
    object Network {
        const val CONNECT_TIMEOUT_MS = 8_000
        const val READ_TIMEOUT_MS = 8_000

        /** How often a request is sent again at once when the connection drops before the answer, common on mobile networks. */
        const val DROPPED_CONNECTION_RETRIES = 2

        /**
         * CoinGecko's keyless access is rate-limited and not meant for production (see docs/TECHNICAL_AUDIT.md, F-01).
         * With a free Demo key (build property `COINGECKO_API_KEY`) the request carries it; without one the app still works.
         * A key inside an APK can be extracted, so only ever use the free Demo key here.
         */
        fun coinGeckoTopCoinsUrl(
            currency: PriceCurrency = PriceCurrency.Default,
            apiKey: String = BuildConfig.COINGECKO_API_KEY
        ): String = withCoinGeckoKey(
            "https://api.coingecko.com/api/v3/coins/markets?vs_currency=${currency.code.lowercase()}&order=market_cap_desc" +
                "&per_page=${Market.TOP_COINS_COUNT}&page=1&sparkline=false&price_change_percentage=30d",
            apiKey
        )

        /** Only these coins, wherever they are in the ranking, with the price history when the chart is on. */
        fun coinGeckoCoinsUrl(
            coinIds: Collection<String>,
            currency: PriceCurrency = PriceCurrency.Default,
            apiKey: String = BuildConfig.COINGECKO_API_KEY
        ): String = withCoinGeckoKey(
            "https://api.coingecko.com/api/v3/coins/markets?vs_currency=${currency.code.lowercase()}" +
                "&ids=${idList(coinIds)}&sparkline=${Market.SHOW_PRICE_CHART}&price_change_percentage=30d",
            apiKey
        )

        private fun idList(coinIds: Collection<String>) =
            coinIds.joinToString(",") { java.net.URLEncoder.encode(it, "UTF-8") }

        /**
         * Bitcoin in US dollars and in [currency]; dividing the two gives the dollar rate. Needed because
         * CoinGecko's price history is always in dollars, whatever currency the list is asked in.
         */
        fun coinGeckoUsdRateUrl(currency: PriceCurrency, apiKey: String = BuildConfig.COINGECKO_API_KEY): String =
            withCoinGeckoKey(
                "https://api.coingecko.com/api/v3/simple/price?ids=bitcoin&vs_currencies=usd,${currency.code.lowercase()}",
                apiKey
            )

        /** Hourly prices of the last days of one coin, already in [currency]. */
        fun coinGeckoLongHistoryUrl(
            coinId: String,
            currency: PriceCurrency,
            apiKey: String = BuildConfig.COINGECKO_API_KEY
        ): String = withCoinGeckoKey(
            "https://api.coingecko.com/api/v3/coins/${java.net.URLEncoder.encode(coinId, "UTF-8")}/market_chart" +
                "?vs_currency=${currency.code.lowercase()}&days=${Market.LONG_HISTORY_DAYS}",
            apiKey
        )

        /** Prices of any coins by CoinGecko id, listed on screen or not, in every currency at once. */
        fun coinGeckoPricesUrl(
            coinIds: Collection<String>,
            currencies: Collection<PriceCurrency>,
            apiKey: String = BuildConfig.COINGECKO_API_KEY
        ): String {
            val codes = currencies.joinToString(",") { it.code.lowercase() }
            return withCoinGeckoKey(
                "https://api.coingecko.com/api/v3/simple/price?ids=${idList(coinIds)}&vs_currencies=$codes&precision=full",
                apiKey
            )
        }

        private fun withCoinGeckoKey(url: String, apiKey: String): String =
            if (apiKey.isBlank()) url else "$url&x_cg_demo_api_key=${java.net.URLEncoder.encode(apiKey, "UTF-8")}"

        /** Fallback provider (free, no API key). Its ids differ from CoinGecko's; see [CoinParser]. */
        fun coinPaprikaTopCoinsUrl(vararg currencies: PriceCurrency = arrayOf(PriceCurrency.Default)): String =
            "https://api.coinpaprika.com/v1/tickers?quotes=${currencies.joinToString(",") { it.code }}&limit=${Market.TOP_COINS_COUNT}"

        /** Public web page of a coin; append the coin id. */
        const val COIN_DETAILS_PAGE_URL = "https://www.coingecko.com/en/coins/"

        /** Where the credit that CoinGecko asks for leads. */
        const val COINGECKO_API_PAGE_URL = "https://www.coingecko.com/en/api"

        fun coinpaprikaIconUrl(paprikaId: String): String =
            "https://static.coinpaprika.com/coin/$paprikaId/logo.png"
    }

    // Protection against excessive requests to the price providers (see CryptoRepository)
    object RateLimit {
        /** A fetch this soon after the last good one returns that result instead of calling a provider. */
        const val MIN_FETCH_INTERVAL_MS = 15_000L

        /** The backup provider does not know every coin: the others stay in the list with their last price until it is this old. */
        const val MISSING_PRICE_MAX_AGE_MS = 86_400_000L

        /** First wait after a provider fails; it doubles on each further failure. Also the minimum wait. */
        const val BACKOFF_INITIAL_MS = 30_000L

        /** Longest a failing provider is left alone (also caps a server's Retry-After). */
        const val BACKOFF_MAX_MS = 600_000L

        /** How long a dollar rate is reused. It converts the price charts and the live prices, which come in dollars. */
        const val USD_RATE_INTERVAL_MS = 900_000L

        /** While a new rate cannot be had, the last one still converts live prices until this old. */
        const val USD_RATE_MAX_AGE_MS = 86_400_000L
    }

    // Polling & Background Sync Timings
    object Timing {
        /** UI Auto-refresh interval in milliseconds (1 minute) */
        const val UI_POLLING_INTERVAL_MS = 60_000L

        /** Prices on screen older than this count as saved data, not as the current price. Allows one failed refresh. */
        const val PRICES_RECENT_FOR_MS = 120_000L

        /** Background WorkManager periodic sync interval in minutes (WorkManager's minimum is 15) */
        const val BACKGROUND_SYNC_INTERVAL_MINUTES = 15L

        /** Unique work names: the periodic sync (only scheduled while a coin is pinned) and the manual refresh. */
        /** Quick retries of a failed background fetch, before waiting for its next regular run. */
        const val MAX_SYNC_RETRIES = 3

        const val PERIODIC_SYNC_WORK_NAME = "CryptoPriceSyncWork"
        const val REFRESH_WORK_NAME = "CryptoPriceRefreshWork"

        /** Pattern of the "Updated: ..." timestamp shown on the Home screen. */
        const val LAST_UPDATED_TIME_PATTERN = "HH:mm:ss"

        /** Same label for cached data saved on an earlier day, where the time alone would mislead. */
        const val CACHED_DATE_TIME_PATTERN = "dd/MM HH:mm"
    }

    // News tab
    object News {
        /**
         * Where the news come from in each language of the app. A language without an entry reads the English one.
         * Bitcoin Optech publishes everything under the MIT license, which allows commercial use; the notice is in
         * docs/licenses. Do not add a source whose terms were not read: most news sites forbid use beside ads.
         */
        val EDITIONS = mapOf(
            AppLanguage.ENGLISH to NewsEdition("optech-en", "Bitcoin Optech", "https://bitcoinops.org/en/newsletters/"),
            AppLanguage.PORTUGUESE_BRAZIL to NewsEdition("optech-pt", "Bitcoin Optech", "https://bitcoinops.org/pt/newsletters/")
        )

        fun editionFor(language: AppLanguage): NewsEdition = EDITIONS[language] ?: EDITIONS.getValue(AppLanguage.Default)

        /** An article this much older than the newest is left out: a translation may stop for a long time and come back. */
        const val MAX_GAP_DAYS = 120L

        /** Headlines kept and shown per topic. */
        const val ARTICLES_PER_TOPIC = 5

        /**
         * Saved news younger than this are shown as they are, without a request. They are only refreshed when
         * the user comes to the tab, so nothing changes under someone who is reading.
         */
        const val REFRESH_INTERVAL_HOURS = 12L

        /** Always listed first and loaded when the tab opens. */
        const val DEFAULT_TOPIC_ID = "bitcoin"

        /** With only one, the app offers no choice. */
        val TOPICS = listOf(NewsTopic("bitcoin", "Bitcoin"))

        /** Size of the topic's coin logo at the start of each headline. */
        const val TOPIC_LOGO_SIZE_DP = 28

        /** Longest lead shown for an article, in characters; a longer one ends in an ellipsis. */
        const val SUMMARY_MAX_CHARS = 900

        /** How often followed topics are checked for new headlines while news notifications are on. */
        const val NOTIFY_INTERVAL_HOURS = 6L

        const val CHECK_WORK_NAME = "NewsCheckWork"

        /** Separate from prices and alerts, so news can be silenced on their own. */
        const val CHANNEL_ID = "crypto_news"

        /** The single notification with the new headlines. */
        const val NOTIFICATION_ID = 2002

        /** Its group summary, which Android shows only if there were several (AndroidNewsNotifier). */
        const val GROUP_SUMMARY_ID = 2003

        /** Links of sent headlines kept to never repeat one; more than all topics can hold at once. */
        const val NOTIFIED_MEMORY = 60
    }

    // Notification & Portfolio Limits
    object Notifications {
        /** Maximum number of cryptocurrencies allowed for notification pinning */
        const val MAX_NOTIFIED_COINS = 5

        /**
         * How many top-ranked coins start pinned, until the user changes the selection. 0 pins nothing.
         * Applied once, to the first list that loads.
         */
        const val DEFAULT_PINNED_TOP_COINS = 1

        /**
         * While notifications are blocked, also open a reminder dialog once per app session (the card on
         * the Home screen and the reminder shown when pinning a coin stay either way).
         */
        const val REMIND_BLOCKED_ON_LAUNCH = true


        /** A channel's importance cannot change after creation, so raising it required a new ID. */
        const val CHANNEL_ID = "crypto_price_status"

        /** Draw the trend of the last 24 hours in the price notification. */
        const val SHOW_CHART = true

        /** Above this system text size, the small charts next to the prices are left out so the prices fit. */
        const val CHART_MAX_FONT_SCALE = 1.15f

        /** Largest text size of the prices in the notification; above it the end of the line would be cut. */
        const val LINE_MAX_FONT_SCALE = 1.25f

        /** The background job waits at most this long for coin logos; a missing one shows the coin's letter. */
        const val LOGO_TIMEOUT_MS = 5_000L

        /** How long the price notification stays away after the user swipes it. Android gives this less than 10 s. */
        const val RETURN_DELAY_MS = 3_000L

        /** The single notification that summarizes every pinned coin. */
        const val SUMMARY_NOTIFICATION_ID = 2000

        /**
         * Intervals offered for periodic notifications, in minutes. WorkManager cannot go below 15, and
         * Android may delay a run by a few minutes to save battery, so shorter steps would be a promise
         * the system does not keep; the fixed notification is the choice for always-fresh prices.
         */
        val PERIODIC_INTERVAL_OPTIONS_MINUTES = listOf(30L, 60L, 180L, 360L, 720L)

        /** Interval preselected when the user switches to periodic notifications. */
        const val DEFAULT_PERIODIC_INTERVAL_MINUTES = 60L
    }

    // The fixed notification with prices to the minute (live/LivePriceService.kt)
    object LivePrices {
        /** False leaves the fixed notification to the background job, every [Timing.BACKGROUND_SYNC_INTERVAL_MINUTES]. */
        const val ENABLED = true

        /** Binance's address for market data only, without accounts; the streams follow it. */
        const val STREAM_URL = "wss://data-stream.binance.vision/stream?streams="

        /** The notification changes this often, however many prices arrive. */
        const val UPDATE_INTERVAL_MS = 60_000L

        /** How long an update waits for the first prices of a new connection. */
        const val FIRST_PRICES_TIMEOUT_MS = 8_000L

        /** After the connection drops, its last prices still count as current for this long. */
        const val MAX_AGE_MS = 90_000L

        /** Coins without a live price are asked for again once theirs is this old: just under the interval above. */
        const val PROVIDER_PRICE_AGE_MS = 50_000L

        const val PING_INTERVAL_MS = 20_000L

        /** Wait before connecting again; doubles with each failure in a row. */
        const val RECONNECT_MIN_MS = 1_000L
        const val RECONNECT_MAX_MS = 60_000L
    }

    // Home-screen widget with the favorite coins
    object Widget {
        /** Most coins it asks prices for and shows; its size on the screen decides how many of them fit. */
        const val MAX_COINS = 15

        /** How often it gets new prices by itself, in minutes (WorkManager's minimum is 15). */
        const val SYNC_INTERVAL_MINUTES = 15L

        const val SYNC_WORK_NAME = "WidgetSyncWork"
        const val REFRESH_WORK_NAME = "WidgetRefreshWork"

        /** From this width on, a row has the price and the change side by side; below it, one under the other. */
        const val WIDE_FROM_DP = 260

        /** Least height of a row of each kind. They decide how many coins fit; the rows then share the height. */
        const val ROW_HEIGHT_DP = 30
        const val STACKED_ROW_HEIGHT_DP = 42

        /** Text sizes at the normal system text size. A long price gets smaller, down to the minimum. */
        const val PRICE_TEXT_DP = 14f
        const val PRICE_MIN_TEXT_DP = 8f

        /** With Bitcoin alone: largest text of its price, and the share of the free height it may take. */
        const val ALONE_PRICE_TEXT_DP = 32f
        const val ALONE_PRICE_SHARE = 0.5f
        const val CHANGE_TEXT_DP = 13f
        const val TIME_TEXT_DP = 12f

        /** Room kept for the other texts of a row, and the width of a digit relative to its height. */
        const val SYMBOL_WIDTH_DP = 38
        const val CHANGE_WIDTH_DP = 70
        const val DIGIT_WIDTH_EM = 0.6f

        /** Measures of res/layout/widget_prices.xml and widget_row.xml; change them there too. */
        const val HEADER_HEIGHT_DP = 36
        const val PADDING_DP = 12
        const val LOGO_AND_GAPS_WIDTH_DP = 46
    }

    // Price alerts ("tell me when Bitcoin reaches $100,000")
    object Alerts {
        /** How many alerts can exist at once, switched on or off. */
        const val MAX_ALERTS = 5

        /** How often prices are checked while an alert is on, in minutes (WorkManager's minimum is 15). */
        const val CHECK_INTERVAL_MINUTES = 15L

        /** Changes from the current price offered as shortcuts for the price of a new alert, in percent. */
        val PERCENT_SHORTCUTS = listOf(-10, -5, 5, 10)

        /** Digits kept of the price a shortcut fills in. */
        const val SHORTCUT_PRICE_DIGITS = 5

        /** Highest price accepted, only to refuse typing mistakes. */
        const val MAX_TARGET_PRICE = 1_000_000_000_000.0

        const val CHECK_WORK_NAME = "PriceAlertCheckWork"

        /** Separate from the price notification: this one makes a sound and can be silenced on its own. */
        const val CHANNEL_ID = "price_alerts"

        /** Shared by every alert notification; the alert's id is the tag that tells them apart. */
        const val NOTIFICATION_ID = 2001

        /** Header of several alerts (NotificationGroups.kt). */
        const val GROUP_SUMMARY_ID = 2007
    }

    /** One silent notification a day with the pinned coins, at a time the user chooses. */
    object DailySummary {
        /** Suggested time, in minutes from midnight: 9:00. */
        const val DEFAULT_MINUTE_OF_DAY = 9 * 60

        const val WORK_NAME = "DailySummaryWork"
        const val CHANNEL_ID = "daily_summary"
        const val NOTIFICATION_ID = 2005

        /** Its group summary, which nobody sees (AndroidDailySummaryNotifier). */
        const val GROUP_SUMMARY_ID = 2006
    }

    /** The alert for a pinned coin that moved a lot in 24 hours, up or down. Checked like the price alerts. */
    object MoveAlerts {
        /** Suggested change, in percent, and the ones offered beside it; any other can be typed. */
        const val DEFAULT_PERCENT = 5.0
        val PERCENT_OPTIONS = listOf(3.0, 5.0, 10.0)
        const val MIN_PERCENT = 1.0
        const val MAX_PERCENT = 100.0

        /** The same coin is not told about again before this, however much it goes on moving. */
        const val REPEAT_AFTER_MS = 86_400_000L

        const val CHECK_WORK_NAME = "MoveAlertCheckWork"
        const val CHANNEL_ID = "move_alerts"

        /** Shared by every one; the coin's id is the tag that tells them apart. */
        const val NOTIFICATION_ID = 2004
        const val GROUP_SUMMARY_ID = 2008
    }

    // Advertising
    object Ads {
        /**
         * Every screen shows a banner. Before a release: the terms of the publisher of the news for showing its
         * headlines next to ads are unverified. Without their permission, set this to false.
         */
        const val BANNER_ON_NEWS = true
        const val BANNER_HEIGHT_DP = 50

        /** Empty space under the banner that does nothing when touched: AdMob wants ads apart from what can be tapped. */
        const val BANNER_GAP_DP = 12

        /** How long one video keeps every ad away (AdFreeOffer), and the height of the line that offers it. */
        const val AD_FREE_MS = 24 * 3_600_000L
        const val AD_FREE_STRIP_HEIGHT_DP = 40

        /** The ad request waits this long after the first frame so it does not compete with the first draw. */
        const val BANNER_LOAD_DELAY_MS = 1_500L

        /**
         * Debug builds only: act as if the device were in Europe, to see the consent form (AdConsent). Works on
         * emulators; a phone also needs its test id, which the library writes to the log.
         */
        const val DEBUG_CONSENT_AS_IN_EUROPE = false
    }

    // Account
    object Account {
        /**
         * Master switch for Google sign-in. When false the app is guest-only: no account badge,
         * no Account section in Settings and no Google Credential Manager is created; the legal
         * links stay in Settings. Turning it on again needs the privacy policy to cover account data.
         */
        const val LOGIN_ENABLED = false
    }

    // Legal & External Policy Links
    object Legal {
        // Hosted from docs/ by GitHub Pages (repo ZIUGOD/crypto-tracker, see DEVELOPMENT.md).
        const val SITE_URL = "https://ziugod.github.io/crypto-tracker/"
        const val PRIVACY_PAGE = "privacy-policy/"
        const val TERMS_PAGE = "terms-of-use/"
        const val LICENSES_PAGE = "licenses/"
        const val PRIVACY_POLICY_URL = SITE_URL + PRIVACY_PAGE
        const val TERMS_OF_USE_URL = SITE_URL + TERMS_PAGE
    }

    // "About the project" block at the end of Settings
    object Project {
        const val SOURCE_CODE_URL = "https://github.com/ZIUGOD/crypto-tracker"
        const val STORE_PACKAGE = "com.android.vending"
        const val STORE_PAGE_URL = "https://play.google.com/store/apps/details?id="
        const val CONTACT_EMAIL = "ziugod.sh@gmail.com"
    }

    /** Decorations: the colors of the market behind the screens (MarketBackground) and those of the season (SeasonalEffect). */
    object Effects {
        /** Rise or fall in 30 days, in percent, from which the color of the market is at its strongest. */
        const val FULL_MOOD_PERCENT = 20.0

        /** Opacity of a light at its center; it fades out from there. */
        const val MARKET_COLOR_ALPHA = 0.10f

        /** How much of the background a card hides while those colors are on. */
        const val CARD_ALPHA = 0.82f

        /** How far the lights drift, as a share of the screen, and how long a change of color takes. */
        const val DRIFT = 0.12f
        const val MOOD_CHANGE_MS = 1_500

        /** Pause between two steps of the decorations: about 25 a second, to spare the battery. */
        const val FRAME_DELAY_MS = 32L

        /** The lights are so soft and slow that far fewer steps look the same. */
        const val LIGHTS_DELAY_MS = 120L

        const val SNOWFLAKES = 26
        const val SEASON_SYMBOLS = 9
        const val SEASON_ALPHA = 0.45f

        /** Fireworks of the New Year (Fireworks): how many places they go up from, and the time of one, with its way up. */
        const val FIREWORK_LAUNCHERS = 4
        const val FIREWORK_SECONDS = 4.2f
        const val FIREWORK_RISE_SECONDS = 1.7f
        const val FIREWORK_SPARKS = 60
        const val FIREWORK_RADIUS_DP = 66
        const val FIREWORK_ALPHA = 0.9f

        /** They move faster than the rest, so they take about twice as many steps. */
        const val FIREWORK_DELAY_MS = 12L

        /** The ornament on the logo: how far it rocks, and the little shake it gives every so often. */
        const val ORNAMENT_SWAY_DEGREES = 3f
        const val ORNAMENT_SHAKE_DEGREES = 9f
        const val ORNAMENT_SHAKE_SECONDS = 6f

        /** Time the nearest of them take from top to bottom. */
        const val FALL_SECONDS = 14f
    }

    // Bitcoin history imported from another wallet
    object Wallet {
        /** Largest file accepted: tens of thousands of payments. */
        const val MAX_FILE_CHARS = 10_000_000

        /** Bitcoin at the end of each day from [fromMillis] on, 1,000 days at most per request. */
        fun dayPricesUrl(currency: PriceCurrency, fromMillis: Long): String {
            val quote = if (currency == PriceCurrency.USD) "USDT" else currency.code
            return "https://data-api.binance.vision/api/v3/klines?symbol=BTC$quote&interval=1d&startTime=$fromMillis&limit=1000"
        }
    }

    // SharedPreferences Keys
    object Storage {
        const val PREF_NAME_THEME = "theme_prefs"
        const val PREF_NAME_LANGUAGE = "language_prefs"
        const val PREF_NAME_CURRENCY = "currency_prefs"
        const val PREF_NAME_NOTIFICATIONS = "crypto_notif_prefs"
        const val PREF_NAME_FAVORITES = "favorite_prefs"
        const val PREF_NAME_PORTFOLIO = "portfolio_prefs"
        const val PREF_NAME_AD_FREE = "ad_free_prefs"
        const val PREF_NAME_WALLET = "wallet_prefs"
        const val PREF_NAME_PRICE_ALERTS = "price_alerts_prefs"
        const val PREF_NAME_DAILY_SUMMARY = "daily_summary_prefs"
        const val PREF_NAME_MOVE_ALERTS = "move_alerts_prefs"
        const val PREF_NAME_NEWS_NOTIFICATIONS = "news_notif_prefs"
        const val PREF_NAME_SESSION = "session_prefs"
        const val PREF_NAME_COIN_CACHE = "coin_cache_prefs"

        /** The pinned coins alone, as the background job last saw them. */
        const val PREF_NAME_PINNED_CACHE = "pinned_cache_prefs"

        /** The favorites alone, as the widget's own job last saw them. */
        const val PREF_NAME_WIDGET_CACHE = "widget_cache_prefs"
        const val PREF_NAME_NEWS_CACHE = "news_cache_prefs"
        const val PREF_NAME_NETWORK_CACHE = "network_cache_prefs"

        /** Left out of Android's backup (res/xml), so a new installation shows the welcome again. */
        const val PREF_NAME_ONBOARDING = "onboarding_prefs"

        /** What the app remembers about itself, not a choice of the user. */
        const val PREF_NAME_APP_STATE = "app_state_prefs"

        /** Set once the installation was checked for the automatic language and currency (AutomaticDefaultsMigration). */
        const val KEY_AUTOMATIC_DEFAULTS_MIGRATED = "prefs_migrated_v2"

        /** Files that existed up to version 1.6: data in any of them means the app was already in use. Do not add new ones. */
        val PREF_NAMES_BEFORE_MIGRATION = listOf(
            PREF_NAME_THEME, PREF_NAME_LANGUAGE, PREF_NAME_CURRENCY, PREF_NAME_NOTIFICATIONS,
            PREF_NAME_PRICE_ALERTS, PREF_NAME_SESSION, PREF_NAME_COIN_CACHE, PREF_NAME_NEWS_CACHE
        )
    }
}
