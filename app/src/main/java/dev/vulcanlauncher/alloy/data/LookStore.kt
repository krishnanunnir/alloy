package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.LookCodec
import org.json.JSONArray

/** Looks saved for later and the look being set up, as look JSON in private prefs. Offline, never exported. */
class LookStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("alloy_looks", Context.MODE_PRIVATE)

    fun saved(): List<AlloyLook> = synchronized(STORE_LOCK) {
        val arr = runCatching { JSONArray(prefs.getString(KEY_SAVED, "[]")) }.getOrElse { JSONArray() }
        (0 until arr.length()).mapNotNull { i -> LookCodec.decode(arr.optString(i)) }
    }

    fun writeSaved(list: List<AlloyLook>) = synchronized(STORE_LOCK) {
        prefs.edit().putString(KEY_SAVED, JSONArray(list.map(LookCodec::encode)).toString()).apply()
    }

    /** The setup's JSON (ui.LookSetup), or null when none was started. */
    fun setup(): String? = synchronized(STORE_LOCK) { prefs.getString(KEY_SETUP, null) }

    fun writeSetup(json: String?) = synchronized(STORE_LOCK) { prefs.edit().putString(KEY_SETUP, json).apply() }

    private companion object {
        const val KEY_SAVED = "saved"
        const val KEY_SETUP = "setup"
    }
}
