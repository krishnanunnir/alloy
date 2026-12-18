package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import org.json.JSONArray

/**
 * The built-in widgets that ship in the APK (`assets/gallery`, written by `npm run build:app-gallery`
 * from src/engine/jsx-presets.ts). The Starters shelf lists them, and short `#p=<id>` links resolve to them.
 */
object GalleryCatalog {
    @Volatile private var cache: List<WidgetDocument>? = null

    fun all(context: Context): List<WidgetDocument> =
        cache ?: synchronized(this) {
            cache ?: load(context).also { cache = it }
        }

    fun find(context: Context, id: String): WidgetDocument? = all(context).firstOrNull { it.id == id }

    private fun load(context: Context): List<WidgetDocument> {
        val assets = context.assets
        fun read(name: String) = assets.open("gallery/$name").use { it.readBytes().toString(Charsets.UTF_8) }
        val ids = JSONArray(read("index.json"))
        return (0 until ids.length()).mapNotNull { i ->
            (WidgetCodec.decodeAny(read("${ids.getString(i)}.json")) as? CodecResult.Ok)?.value
        }
    }
}
