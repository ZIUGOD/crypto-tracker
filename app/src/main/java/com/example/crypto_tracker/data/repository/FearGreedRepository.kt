package com.example.crypto_tracker.data.repository

import android.content.Context
import android.content.SharedPreferences
import com.example.crypto_tracker.config.AppConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** What the source calls each part of the scale. */
enum class Mood(val sourceName: String) {
    EXTREME_FEAR("Extreme Fear"),
    FEAR("Fear"),
    NEUTRAL("Neutral"),
    GREED("Greed"),
    EXTREME_GREED("Extreme Greed")
}

/**
 * The Fear & Greed index of the crypto market, from 0 to 100.
 *
 * @param atMillis The day it is about.
 * @param nextAtMillis When the source will have a new one.
 */
data class FearGreed(val value: Int, val mood: Mood, val atMillis: Long, val nextAtMillis: Long)

/** The index of alternative.me, which has a new value once a day; it is asked for only when there should be one. */
class FearGreedRepository(
    private val prefs: SharedPreferences,
    private val http: HttpGet = RetryingGet(UrlConnectionGet),
    private val now: () -> Long = System::currentTimeMillis,
    private val dispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(AppConfig.Storage.PREF_NAME_COIN_CACHE, Context.MODE_PRIVATE)
    )

    private var lastTryAt = 0L

    /** The last known index, or null when there is none or it is too old to be shown. */
    fun saved(): FearGreed? {
        val json = prefs.getString(KEY_ANSWER, null) ?: return null
        val index = runCatching { parseFearGreed(json, prefs.getLong(KEY_SAVED_AT, 0L)) }.getOrNull() ?: return null
        return index.takeIf { now() - it.atMillis < TimeUnit.HOURS.toMillis(AppConfig.FearGreed.MAX_AGE_HOURS) }
    }

    /** The current index: the saved one while the source has no other, or when it does not answer. */
    suspend fun current(): FearGreed? = withContext(dispatcher) {
        val known = saved()
        if (known != null && now() < known.nextAtMillis) return@withContext known
        if (now() - lastTryAt in 0 until AppConfig.FearGreed.RETRY_INTERVAL_MS) return@withContext known
        lastTryAt = now()
        try {
            val json = http.get(AppConfig.FearGreed.URL)
            val at = now()
            parseFearGreed(json, at) // Only an answer that can be read replaces the saved one.
            prefs.edit().putString(KEY_ANSWER, json).putLong(KEY_SAVED_AT, at).apply()
            saved()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            known
        }
    }

    private companion object {
        const val KEY_ANSWER = "fear_greed_answer"
        const val KEY_SAVED_AT = "fear_greed_saved_at"
    }
}

/** @throws Exception when the answer is not the expected one. */
internal fun parseFearGreed(json: String, receivedAtMillis: Long): FearGreed {
    val latest = JSONObject(json).getJSONArray("data").getJSONObject(0)
    val value = latest.getInt("value")
    require(value in 0..100) { "Index out of range: $value" }
    val name = latest.getString("value_classification")
    return FearGreed(
        value = value,
        mood = Mood.entries.first { it.sourceName.equals(name, ignoreCase = true) },
        atMillis = TimeUnit.SECONDS.toMillis(latest.getLong("timestamp")),
        nextAtMillis = receivedAtMillis + TimeUnit.SECONDS.toMillis(latest.getLong("time_until_update"))
    )
}
