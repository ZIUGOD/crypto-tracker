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
    fun adConsentIsLeftOutOfEveryBackup() {
        val files = listOf("com.cryptotrackerapp_preferences.xml", "__GOOGLE_FUNDING_CHOICE_SDK_INTERNAL__.xml")
        for (file in files) {
            val rule = """<exclude domain="sharedpref" path="$file"/>"""
            assertEquals(file, 1, count("backup_rules", rule))
            assertEquals(file, 2, count("data_extraction_rules", rule)) // Cloud backup and device transfer.
        }
    }

    private fun count(rules: String, text: String) = File("src/main/res/xml/$rules.xml").readText().split(text).size - 1
}
