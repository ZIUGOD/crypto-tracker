package com.example.crypto_tracker.config

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Guards declarations that fail in silence: the app looks fine without them. */
class ManifestTest {

    @Test
    fun backgroundWorkSurvivesARestart() {
        // The ads library removes this permission unless the app itself asks for it.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""<uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />"""))
    }

    @Test
    fun theLivePriceServiceHasTheTypeAndthePermissionItNeeds() {
        // Android 14+ closes the app when any of the three is missing, but only once the service starts.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""android:foregroundServiceType="specialUse""""))
        assertTrue(manifest.contains("android.permission.FOREGROUND_SERVICE_SPECIAL_USE"))
        assertTrue(manifest.contains("android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"))
    }

    @Test
    fun aWalletHistoryCanBeSharedWithTheApp() {
        // Android's own name for the type of a .csv differs from the one the Phoenix wallet uses.
        val manifest = File("src/main/AndroidManifest.xml").readText()
        assertTrue(manifest.contains("""<action android:name="android.intent.action.SEND" />"""))
        assertTrue("only where the import is offered", manifest.contains("android:enabled=\"\${walletImport}\""))
        assertTrue(manifest.contains("""<data android:mimeType="text/csv" />"""))
        assertTrue(manifest.contains("""<data android:mimeType="text/comma-separated-values" />"""))
    }

    @Test
    fun adConsentIsLeftOutOfEveryBackup() {
        val files = listOf("com.cryptotrackerapp_preferences.xml", "__GOOGLE_FUNDING_CHOICE_SDK_INTERNAL__.xml")
        for (file in files) {
            val rule = """<exclude domain="sharedpref" path="$file"/>"""
            assertEquals(file, 1, count("backup_rules", rule))
            assertEquals(file, 2, count("data_extraction_rules", rule)) // Cloud backup and device transfer.
        }
    }

    @Test
    fun theSavedNetworkIsLeftOutOfEveryBackup() {
        val rule = """<exclude domain="sharedpref" path="${AppConfig.Storage.PREF_NAME_NETWORK_CACHE}.xml"/>"""
        assertEquals(1, count("backup_rules", rule))
        assertEquals(2, count("data_extraction_rules", rule))
    }

    private fun count(rules: String, text: String) = File("src/main/res/xml/$rules.xml").readText().split(text).size - 1
}
