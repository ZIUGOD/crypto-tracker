package com.example.crypto_tracker.data.preferences

import com.example.crypto_tracker.config.AppConfig
import com.example.crypto_tracker.ui.settings.legalUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/** How a stored choice becomes a language; the device only counts for "automatic". Legal links follow the app language. */
class AppLanguageDeviceTest {

    private fun detect(vararg tags: String) =
        AppLanguage.fromDevice(tags.map { Locale.forLanguageTag(it) })

    private val brazilianDevice = { listOf(Locale.forLanguageTag("pt-BR")) }

    @Test
    fun automatic_followsTheDevice() {
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, AppLanguage.resolve(AUTOMATIC, brazilianDevice))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolve(AUTOMATIC) { listOf(Locale.JAPAN) })
    }

    @Test
    fun anExplicitChoiceIgnoresTheDevice() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.resolve("en", brazilianDevice))
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, AppLanguage.resolve("pt-BR") { listOf(Locale.US) })
    }

    @Test
    fun brazilianDevice_getsPortugueseBrazil() {
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, detect("pt-BR"))
    }

    @Test
    fun otherPortugueseVariants_mapToPortugueseBrazil() {
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, detect("pt-PT"))
    }

    @Test
    fun everySpanishVariant_getsSpanish() {
        assertEquals(AppLanguage.SPANISH, detect("es-ES"))
        assertEquals(AppLanguage.SPANISH, detect("es-419"))
    }

    @Test
    fun internationalDevice_getsEnglish() {
        assertEquals(AppLanguage.ENGLISH, detect("en-US"))
        assertEquals(AppLanguage.ENGLISH, detect("ja-JP"))
        assertEquals(AppLanguage.ENGLISH, detect("de-DE"))
    }

    @Test
    fun emptyList_getsDefault() {
        assertEquals(AppLanguage.Default, AppLanguage.fromDevice(emptyList()))
    }

    @Test
    fun firstSupportedLanguageInThePreferenceListWins() {
        assertEquals(AppLanguage.PORTUGUESE_BRAZIL, detect("ja-JP", "pt-BR", "en-US"))
        assertEquals(AppLanguage.ENGLISH, detect("en-GB", "pt-BR"))
    }

    @Test
    fun legalUrls_followTheAppLanguage() {
        assertEquals(AppConfig.Legal.PRIVACY_POLICY_URL, legalUrl(AppConfig.Legal.PRIVACY_PAGE, AppLanguage.ENGLISH))
        assertEquals(
            "https://ziugod.github.io/crypto-tracker/pt-br/terms-of-use/",
            legalUrl(AppConfig.Legal.TERMS_PAGE, AppLanguage.PORTUGUESE_BRAZIL)
        )
    }

    @Test
    fun everyLanguage_hasItsLegalPagesInDocs() {
        val docs = listOf(File("../docs"), File("docs")).first { it.isDirectory }
        AppLanguage.entries.forEach { language ->
            listOf(AppConfig.Legal.PRIVACY_PAGE, AppConfig.Legal.TERMS_PAGE).forEach { page ->
                assertTrue("$language $page", File(docs, language.legalPath + page + "index.html").isFile)
            }
        }
    }
}
