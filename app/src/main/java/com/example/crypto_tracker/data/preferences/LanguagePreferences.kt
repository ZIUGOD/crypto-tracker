package com.example.crypto_tracker.data.preferences

import android.content.Context
import com.example.crypto_tracker.config.AppConfig
import java.util.Locale

/**
 * Languages the user can pick in Settings. To add one: add an entry here and a matching
 * `res/values-<qualifier>/strings.xml` (e.g. `values-es` for "es", `values-pt-rBR` for "pt-BR").
 * [nativeName] is deliberately not translated, so every language stays recognisable in the picker.
 */
enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    /** Folder of the hosted legal pages for this language, relative to `AppConfig.Legal.SITE_URL`. */
    val legalPath: String
) {
    ENGLISH("en", "English", ""),
    PORTUGUESE_BRAZIL("pt-BR", "Português (Brasil)", "pt-br/");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        /** Used when the device language is not supported and whenever the stored value is unknown. Also the resource fallback (`res/values`). */
        val Default = ENGLISH

        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: Default

        /**
         * First-launch language: the first language in the device's preference list that the app
         * supports (any Portuguese variant maps to Brazilian Portuguese), otherwise [Default].
         */
        fun fromDevice(deviceLanguages: List<Locale>): AppLanguage {
            for (device in deviceLanguages) {
                entries.firstOrNull { it.locale.language == device.language }?.let { return it }
            }
            return Default
        }
    }
}

/** Contract for persisting the user's language choice. */
interface LanguageStore {
    fun getLanguage(): AppLanguage
    fun setLanguage(language: AppLanguage)
}

/**
 * SharedPreferences-backed [LanguageStore]. Until the user picks a language, it follows the device
 * (see [AppLanguage.fromDevice]); an explicit choice always wins.
 */
class LanguagePreferences(context: Context) : LanguageStore {
    private val prefs = context.getSharedPreferences(AppConfig.Storage.PREF_NAME_LANGUAGE, Context.MODE_PRIVATE)

    override fun getLanguage(): AppLanguage {
        val stored = prefs.getString(KEY_LANGUAGE_TAG, null) ?: return AppLanguage.fromDevice(deviceLocales())
        return AppLanguage.fromTag(stored)
    }

    /** System list, not the app's: [AppLocale] overrides `Locale.getDefault()` and the context configuration. */
    private fun deviceLocales(): List<Locale> {
        val list = android.content.res.Resources.getSystem().configuration.locales
        return List(list.size()) { list[it] }
    }

    override fun setLanguage(language: AppLanguage) {
        prefs.edit().putString(KEY_LANGUAGE_TAG, language.tag).apply()
    }

    private companion object {
        const val KEY_LANGUAGE_TAG = "language_tag"
    }
}
