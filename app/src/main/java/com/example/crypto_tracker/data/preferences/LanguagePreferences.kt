package com.example.crypto_tracker.data.preferences

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Resources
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
    PORTUGUESE_BRAZIL("pt-BR", "Português (Brasil)", "pt-br/"),
    SPANISH("es", "Español", "es/");

    val locale: Locale get() = Locale.forLanguageTag(tag)

    companion object {
        /** Used when the device speaks no supported language, and for unknown values. Also the resource fallback (`res/values`). */
        val Default = ENGLISH

        fun fromTag(tag: String?): AppLanguage = entries.firstOrNull { it.tag == tag } ?: Default

        /**
         * Language of the "automatic" option: the first one in the device's preference list that the app
         * supports (any Portuguese or Spanish variant maps to the one the app has), otherwise [Default].
         */
        fun fromDevice(deviceLanguages: List<Locale>): AppLanguage {
            for (device in deviceLanguages) {
                entries.firstOrNull { it.locale.language == device.language }?.let { return it }
            }
            return Default
        }

        /** Language for a [stored] choice: the device is only consulted for "automatic". */
        fun resolve(stored: String, deviceLanguages: () -> List<Locale>): AppLanguage =
            if (stored == AUTOMATIC) fromDevice(deviceLanguages()) else fromTag(stored)
    }
}

/** Contract for persisting the user's language choice. */
interface LanguageStore {
    /** The language to use now, with "automatic" already resolved. */
    fun getLanguage(): AppLanguage

    /** True when the app follows the device language: until the user chooses, or by their choice. */
    fun isAutomatic(): Boolean

    fun setLanguage(language: AppLanguage)
    fun setAutomatic()
}

/** Stands for a language or currency found from the device; also what a missing choice means. */
internal const val AUTOMATIC = "auto"

/** The device's own list, not the app's: [AppLocale] overrides `Locale.getDefault()` and the context configuration. */
internal fun deviceLocales(): List<Locale> {
    val list = Resources.getSystem().configuration.locales
    return List(list.size()) { list[it] }
}

/** SharedPreferences-backed [LanguageStore]; automatic until the user chooses. */
class LanguagePreferences(
    private val prefs: SharedPreferences,
    private val device: () -> List<Locale> = ::deviceLocales
) : LanguageStore {
    constructor(context: Context) :
        this(context.getSharedPreferences(AppConfig.Storage.PREF_NAME_LANGUAGE, Context.MODE_PRIVATE))

    /** False only while nothing was ever saved, neither a language nor "automatic". */
    fun hasChoice(): Boolean = prefs.contains(KEY_LANGUAGE_TAG)

    override fun getLanguage(): AppLanguage = AppLanguage.resolve(stored(), device)

    override fun isAutomatic(): Boolean = stored() == AUTOMATIC

    override fun setLanguage(language: AppLanguage) = store(language.tag)

    override fun setAutomatic() = store(AUTOMATIC)

    private fun stored(): String = prefs.getString(KEY_LANGUAGE_TAG, null) ?: AUTOMATIC

    private fun store(value: String) = prefs.edit().putString(KEY_LANGUAGE_TAG, value).apply()

    private companion object {
        const val KEY_LANGUAGE_TAG = "language_tag"
    }
}
