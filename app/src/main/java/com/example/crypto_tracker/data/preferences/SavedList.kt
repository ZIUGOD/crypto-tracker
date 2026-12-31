package com.example.crypto_tracker.data.preferences

import android.content.SharedPreferences
import android.util.Log

/**
 * A list the user made, saved as JSON under [key]. What cannot be read is copied aside before the next [save] would
 * write over it, so a later version can still recover it.
 *
 * @param format Goes up when the JSON changes in a way that the older code cannot read. Lists saved up to 1.19 have none, which means 1.
 * @param decode Reads what it can, and tells its second parameter about everything it leaves out.
 */
internal class SavedList<T>(
    private val prefs: SharedPreferences,
    private val key: String,
    private val format: Int,
    private val encode: (List<T>) -> String,
    private val decode: (String?, (Exception) -> Unit) -> List<T>,
    private val log: (Exception) -> Unit = { Log.w("SavedList", "Kept aside what could not be read of $key", it) }
) {
    fun load(): List<T> {
        val json = prefs.getString(key, null) ?: return emptyList()
        var problem: Exception? = null
        val items = decode(json) { problem = it }
        problem?.let {
            // Named after its content: the same text is kept once, and another one does not take its place.
            prefs.edit().putString("$asidePrefix${json.hashCode()}", json).apply()
            log(it)
        }
        return items
    }

    fun save(items: List<T>) {
        val editor = prefs.edit().putString(key, encode(items)).putInt(key + FORMAT, format)
        // Whoever removed everything wants nothing of it left on the phone.
        if (items.isEmpty()) prefs.all.keys.filter { it.startsWith(asidePrefix) }.forEach(editor::remove)
        editor.apply()
    }

    private val asidePrefix get() = key + UNREADABLE

    private companion object {
        const val FORMAT = "_format"
        const val UNREADABLE = "_unreadable_"
    }
}
