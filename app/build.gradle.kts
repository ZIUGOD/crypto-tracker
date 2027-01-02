import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.baselineprofile)
}

android {
    namespace = "com.example.crypto_tracker"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        // Production package. It must be registered in the Android OAuth client.
        applicationId = "com.cryptotrackerapp"
        minSdk = 28
        targetSdk = 37
        // The release workflow (.github/workflows/release.yml) passes -PVERSION_CODE (a number that
        // only grows) and, for a tag, -PVERSION_NAME. A push to main keeps the default name below, so bump it
        // here for a new user-visible version. The code default is for local builds only: a local bundle must
        // never be uploaded unless it was bumped by hand.
        versionCode = providers.gradleProperty("VERSION_CODE").map(String::toInt).orElse(18).get()
        versionName = providers.gradleProperty("VERSION_NAME").orElse("1.20").get()

        // The import of a wallet history is only in the test versions ("1.20-dev", "1.20-dev.1") until the owner approves it.
        val offersWalletImport = versionName.orEmpty().contains("-dev")
        buildConfigField("boolean", "WALLET_IMPORT", "$offersWalletImport")
        manifestPlaceholders["walletImport"] = offersWalletImport

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // A Web OAuth client ID identifies the backend that receives the Google ID
        // token. Keep it configurable per developer/CI environment: an OAuth client
        // from another Google Cloud project will fail after the account is selected.
        val defaultGoogleWebClientId = "991627423046-1h46ij6ki5f4722t3bqbar13euvbq80m.apps.googleusercontent.com"
        val googleWebClientId = providers.gradleProperty("GOOGLE_WEB_CLIENT_ID")
            .orElse(defaultGoogleWebClientId)
            .get()
        resValue("string", "google_web_client_id", googleWebClientId)

        // Optional free CoinGecko Demo key (never a paid key: an APK can be unpacked). Put it in
        // ~/.gradle/gradle.properties as COINGECKO_API_KEY=... so it stays out of git. Empty = keyless.
        val coinGeckoApiKey = providers.gradleProperty("COINGECKO_API_KEY").orElse("").get()
        buildConfigField("String", "COINGECKO_API_KEY", "\"$coinGeckoApiKey\"")
    }

    // Upload key for the Play Store. Credentials live in keystore.properties (project root, git-ignored);
    // without that file the release build is simply left unsigned. See PLAY_RELEASE.md.
    val keystoreProperties = Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.isFile) file.inputStream().use { load(it) }
    }
    signingConfigs {
        if (keystoreProperties.containsKey("storeFile")) {
            create("release") {
                storeFile = rootProject.file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        // AdMob: real ads only in what the release workflow builds for production, which passes a version name of
        // numbers alone. Debug, local builds and the test versions ("1.20-dev") use Google's sample IDs: the few people
        // who test would otherwise be most of the traffic, and AdMob suspends accounts for that.
        val hasRealAds = providers.gradleProperty("VERSION_NAME").orNull.orEmpty().matches(Regex("[0-9.]+"))
        val sampleAdMobApp = "ca-app-pub-3940256099942544~3347511713"
        val sampleRewarded = "ca-app-pub-3940256099942544/5224354917"
        val sampleBanner = "ca-app-pub-3940256099942544/6300978111"
        debug {
            // -PWALLET_IMPORT=false shows what production shows, for the pictures of the store.
            buildConfigField("boolean", "WALLET_IMPORT", providers.gradleProperty("WALLET_IMPORT").orElse("true").get())
            manifestPlaceholders["walletImport"] = true
            manifestPlaceholders["admobAppId"] = sampleAdMobApp
            buildConfigField("String", "ADMOB_REWARDED_UNIT", "\"$sampleRewarded\"")
            for (screen in listOf("HOME", "PORTFOLIO", "NEWS", "SETTINGS")) {
                buildConfigField("String", "ADMOB_BANNER_UNIT_$screen", "\"$sampleBanner\"")
            }
        }
        release {
            manifestPlaceholders["admobAppId"] = if (hasRealAds) "ca-app-pub-9399548772812079~1855065116" else sampleAdMobApp
            // The rewarded video (24 hours without ads). When this is empty it is not offered.
            val rewarded = if (hasRealAds) "ca-app-pub-9399548772812079/1277731993" else sampleRewarded
            buildConfigField("String", "ADMOB_REWARDED_UNIT", "\"$rewarded\"")
            // One banner per screen. They all use the same production unit until dedicated units are
            // created in AdMob (one per screen gives per-screen reports): replace the ID of each screen.
            val bannerUnits = mapOf(
                "HOME" to "ca-app-pub-9399548772812079/3355763327",
                "PORTFOLIO" to "ca-app-pub-9399548772812079/3355763327",
                "NEWS" to "ca-app-pub-9399548772812079/3355763327",
                "SETTINGS" to "ca-app-pub-9399548772812079/3355763327"
            )
            bannerUnits.forEach { (screen, id) ->
                buildConfigField("String", "ADMOB_BANNER_UNIT_$screen", "\"${if (hasRealAds) id else sampleBanner}\"")
            }
            signingConfigs.findByName("release")?.let { signingConfig = it }
            optimization {
                enable = true
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    // The user picks the language inside the app (Settings), so every language must ship in the base
    // APK. With Play's per-language splits, a language the device did not request would be missing.
    bundle {
        language {
            enableSplit = false
        }
    }
    androidResources {
        // Only the languages of the app (AppLanguage). Libraries bring texts in about 85, and Play refuses a bundle with
        // one it cannot translate ("languages are not supported for translation: pt").
        localeFilters += listOf("en", "pt-rBR", "es")
        // The filter keeps the plain "pt" of the libraries along with pt-BR; they have both, so nothing is lost.
        additionalParameters += listOf("--exclude-configs", "pt")
    }
    buildFeatures {
        compose = true
        resValues = true
        buildConfig = true
    }
}

kotlin {
    compilerOptions {
        // The tests drive the main dispatcher by hand, which the coroutines library still marks as experimental.
        optIn.add("kotlinx.coroutines.ExperimentalCoroutinesApi")
    }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.browser)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.okhttp)
    implementation(libs.googleid)
    implementation(libs.play.services.ads)
    implementation(libs.ump)
    implementation(libs.play.app.update)
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
