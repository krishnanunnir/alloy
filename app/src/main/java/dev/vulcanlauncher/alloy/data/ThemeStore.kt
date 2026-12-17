package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ThemeCodec
import org.json.JSONArray

/** The set being edited and the user's saved sets, as ThemeCodec JSON in private prefs. Offline, never exported except by an explicit share. */
class ThemeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("alloy_themes", Context.MODE_PRIVATE)

    fun current(): AlloyTheme = prefs.getString(KEY_CURRENT, null)?.let(ThemeCodec::decode) ?: ThemeCodec.starters.first()

    fun saveCurrent(t: AlloyTheme) = prefs.edit().putString(KEY_CURRENT, ThemeCodec.encode(t)).apply()

    fun saved(): List<AlloyTheme> {
        val arr = runCatching { JSONArray(prefs.getString(KEY_SAVED, "[]")) }.getOrElse { JSONArray() }
        return (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotEmpty() }?.let(ThemeCodec::decode) }
    }

    fun save(t: AlloyTheme): List<AlloyTheme> = write(upsert(saved(), t))

    fun delete(name: String): List<AlloyTheme> = write(saved().filterNot { it.name == name })

    private fun write(list: List<AlloyTheme>): List<AlloyTheme> {
        prefs.edit().putString(KEY_SAVED, JSONArray(list.map(ThemeCodec::encode)).toString()).apply()
        return list
    }

    companion object {
        private const val KEY_CURRENT = "current"
        private const val KEY_SAVED = "saved"
        const val MAX_SAVED = 48

        /** Saving a set with a name already in the list replaces it and moves it to the front. */
        fun upsert(list: List<AlloyTheme>, t: AlloyTheme): List<AlloyTheme> = (listOf(t) + list.filterNot { it.name == t.name }).take(MAX_SAVED)
    }
}
