package dev.vulcanlauncher.alloy.data

import android.content.Context
import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import org.json.JSONArray
import org.json.JSONObject

/** A full-resolution picture wallpaper bundled offline in `assets/gallery/wallpapers/`. */
data class BundledPicture(
    val id: String,
    val name: String,
    val lookId: String,
    val sha256: String,
    val assetPath: String,
)

/**
 * The built-in widgets that ship in the APK (`assets/gallery`, written by `npm run build:app-gallery`
 * from src/engine/jsx-presets.ts). Starters lists them, and short `#p=<id>` links resolve to them.
 */
object GalleryCatalog {
    @Volatile private var cache: List<WidgetDocument>? = null
    @Volatile private var looksCache: List<Pair<String, AlloyLook>>? = null
    @Volatile private var metaCache: Map<String, Pair<List<String>, String?>>? = null
    @Volatile private var picturesCache: List<BundledPicture>? = null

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

    /** Each built-in piece's `does` tags and look id (`assets/gallery/meta.json`), by preset id. */
    fun meta(context: Context): Map<String, Pair<List<String>, String?>> =
        metaCache ?: synchronized(this) {
            metaCache ?: JSONObject(read(context, "meta.json")).let { o ->
                o.keys().asSequence().associateWith { id ->
                    val e = o.getJSONObject(id)
                    val does = e.optJSONArray("does")
                    (0 until (does?.length() ?: 0)).map { does!!.getString(it) } to e.optString("look").takeIf { it.isNotEmpty() }
                }
            }.also { metaCache = it }
        }

    /** Bundled offline picture wallpapers (`assets/gallery/pictures.json`), in display order. */
    fun pictures(context: Context): List<BundledPicture> =
        picturesCache ?: synchronized(this) {
            picturesCache ?: runCatching { JSONArray(read(context, "pictures.json")) }.getOrNull()?.let { list ->
                (0 until list.length()).mapNotNull { i ->
                    val o = list.optJSONObject(i) ?: return@mapNotNull null
                    val id = o.optString("id").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val name = o.optString("name").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    val look = o.optString("look")
                    val sha = o.optString("sha256")
                    val file = o.optString("file").takeIf { it.isNotEmpty() } ?: return@mapNotNull null
                    BundledPicture(id, name, look, sha, "gallery/$file")
                }
            }.orEmpty().also { picturesCache = it }
        }

    /** Matches a [LookWallpaper.Picture] against the offline bundled pictures by its SHA-256. */
    fun findBundledPicture(context: Context, pic: LookWallpaper.Picture): BundledPicture? =
        pictures(context).firstOrNull { it.sha256.equals(pic.sha256, ignoreCase = true) }

    /** Reads raw bytes of a bundled asset (e.g. `gallery/wallpapers/azulejo_tiles.webp`). */
    fun readAssetBytes(context: Context, assetPath: String): ByteArray? =
        runCatching { context.assets.open(assetPath).use { it.readBytes() } }.getOrNull()

    private fun read(context: Context, name: String) = context.assets.open("gallery/$name").use { it.readBytes().toString(Charsets.UTF_8) }

    private fun load(context: Context): List<WidgetDocument> {
        val ids = JSONArray(read(context, "index.json"))
        return (0 until ids.length()).mapNotNull { i ->
            (WidgetCodec.decodeAny(read(context, "${ids.getString(i)}.json")) as? CodecResult.Ok)?.value
        }
    }
}
