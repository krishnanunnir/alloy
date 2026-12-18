package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import org.json.JSONArray

/**
 * The built-in widgets that ship in the APK (`assets/gallery`, written by `npm run build:app-gallery`
 * from src/engine/jsx-presets.ts). The Starters shelf lists them, and short `#p=<id>` links resolve to them.
 */
object GalleryCatalog {
    @Volatile private var cache: List<WidgetDocument>? = null
    @Volatile private var looksCache: List<Pair<String, AlloyLook>>? = null

    fun all(context: Context): List<WidgetDocument> =
        cache ?: synchronized(this) {
            cache ?: load(context).also { cache = it }
        }

    fun find(context: Context, id: String): WidgetDocument? = all(context).firstOrNull { it.id == id }

    /** The built-in looks (`assets/gallery/looks.json`, from src/engine/looks.ts) as (id, look), in order. */
    fun looks(context: Context): List<Pair<String, AlloyLook>> =
        looksCache ?: synchronized(this) {
            looksCache ?: JSONArray(read(context, "looks.json")).let { list ->
                (0 until list.length()).mapNotNull { i ->
                    val entry = list.getJSONObject(i)
                    LookCodec.decode(entry.getJSONObject("look").toString())?.let { entry.getString("id") to it }
                }
            }.also { looksCache = it }
        }

    private fun read(context: Context, name: String) = context.assets.open("gallery/$name").use { it.readBytes().toString(Charsets.UTF_8) }

    private fun load(context: Context): List<WidgetDocument> {
        val ids = JSONArray(read(context, "index.json"))
        return (0 until ids.length()).mapNotNull { i ->
            (WidgetCodec.decodeAny(read(context, "${ids.getString(i)}.json")) as? CodecResult.Ok)?.value
        }
    }
}
