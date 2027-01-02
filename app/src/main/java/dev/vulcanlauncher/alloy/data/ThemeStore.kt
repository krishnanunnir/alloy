package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ThemeCodec
import org.json.JSONArray

/** Shared process-wide lock for read-modify-write of ThemeStore/LookStore prefs. */
internal val STORE_LOCK = Any()

/** The set being edited and the user's saved sets, as ThemeCodec JSON in private prefs. Offline, never exported except by an explicit share. */
class ThemeStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("alloy_themes", Context.MODE_PRIVATE)

    fun iconsChosen() = prefs.getBoolean("icons_chosen", false)

    fun recordIconsChosen(chosen: Boolean) = prefs.edit().putBoolean("icons_chosen", chosen).apply()

    fun current(): AlloyTheme = synchronized(STORE_LOCK) { prefs.getString(KEY_CURRENT, null)?.let(ThemeCodec::decode) ?: ThemeCodec.starters.first() }

    fun saveCurrent(t: AlloyTheme) = synchronized(STORE_LOCK) { prefs.edit().putString(KEY_CURRENT, ThemeCodec.encode(t)).apply() }

    fun saved(): List<AlloyTheme> = synchronized(STORE_LOCK) {
        val arr = runCatching { JSONArray(prefs.getString(KEY_SAVED, "[]")) }.getOrElse { JSONArray() }
        (0 until arr.length()).mapNotNull { i -> arr.optString(i).takeIf { it.isNotEmpty() }?.let(ThemeCodec::decode) }
    }

    fun save(t: AlloyTheme): List<AlloyTheme> = synchronized(STORE_LOCK) { write(upsert(saved(), t)) }

    fun delete(name: String): List<AlloyTheme> = synchronized(STORE_LOCK) {
        val norm = name.trim()
        write(saved().filterNot { it.name.trim() == norm })
    }

    /** The system wallpaper id Android gave the still wallpaper Alloy last set, and which scene it was. */
    fun wallpaperRecord(): Pair<Int, String>? =
        prefs.getString(KEY_WALL_SCENE, null)?.let { prefs.getInt(KEY_WALL_ID, -1) to it }?.takeIf { it.first >= 0 }

    fun recordWallpaper(id: Int, scene: String) = prefs.edit().putInt(KEY_WALL_ID, id).putString(KEY_WALL_SCENE, scene).apply()

    /** The system wallpaper id Android gave the picture wallpaper Alloy last set, and the look it came from. */
    fun pictureRecord(): Pair<Int, String>? =
        prefs.getString(KEY_PICTURE_LOOK, null)?.let { prefs.getInt(KEY_PICTURE_ID, -1) to it }?.takeIf { it.first >= 0 }

    fun recordPicture(id: Int, look: String) = prefs.edit().putInt(KEY_PICTURE_ID, id).putString(KEY_PICTURE_LOOK, look).apply()

    private fun write(list: List<AlloyTheme>): List<AlloyTheme> {
        prefs.edit().putString(KEY_SAVED, JSONArray(list.map(ThemeCodec::encode)).toString()).apply()
        return list
    }

    companion object {
        private const val KEY_CURRENT = "current"
        private const val KEY_SAVED = "saved"
        private const val KEY_WALL_ID = "wallpaperId"
        private const val KEY_WALL_SCENE = "wallpaperScene"
        private const val KEY_PICTURE_ID = "pictureId"
        private const val KEY_PICTURE_LOOK = "pictureLook"
        const val MAX_SAVED = 48

        /** Saving a set with a name already in the list replaces it and moves it to the front. */
        fun upsert(list: List<AlloyTheme>, t: AlloyTheme): List<AlloyTheme> {
            val norm = t.name.trim()
            return (listOf(t.copy(name = norm)) + list.filterNot { it.name.trim() == norm }).take(MAX_SAVED)
        }
    }
}
