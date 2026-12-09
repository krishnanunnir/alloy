package dev.vulcanlauncher.vidgets.model

import org.json.JSONArray
import org.json.JSONObject

/**
 * A single item in the Vidgets Marketplace (either built-in curated or fetched from a community catalog).
 */
data class MarketplaceItem(
    val id: String,
    val document: WidgetDocument,
    val author: String = "Vidgets",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val isCommunity: Boolean = false,
)

/**
 * Pure-JVM parser for static `vidgets-catalog-1` community marketplace feeds.
 *
 * Accepts either:
 * - `{ "schema": "vidgets-catalog-1", "widgets": [ { "id": "...", "author": "...", "description": "...", "tags": [...], "document": { ...vwgt-1... } | "shareLink": "...#w=..." } ] }`
 * - or a raw JSON array of `vwgt-1` widget documents.
 */
object MarketplaceCatalog {
    const val SCHEMA = "vidgets-catalog-1"
    const val MAX_ITEMS = 200

    fun parse(rawJson: String): List<MarketplaceItem> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        val arr: JSONArray =
            when {
                trimmed.startsWith("[") -> runCatching { JSONArray(trimmed) }.getOrNull() ?: return emptyList()
                trimmed.startsWith("{") -> {
                    val root = runCatching { JSONObject(trimmed) }.getOrNull() ?: return emptyList()
                    root.optJSONArray("widgets") ?: root.optJSONArray("items") ?: return emptyList()
                }
                else -> return emptyList()
            }

        val out = ArrayList<MarketplaceItem>(minOf(arr.length(), MAX_ITEMS))
        val seenIds = HashSet<String>()
        for (i in 0 until minOf(arr.length(), MAX_ITEMS)) {
            val o = arr.optJSONObject(i) ?: continue
            val docObj = o.optJSONObject("document")
            val shareLink = o.optString("shareLink", "").trim()
            val decoded =
                when {
                    docObj != null -> WidgetCodec.decodeAny(docObj.toString())
                    shareLink.isNotEmpty() -> WidgetCodec.decodeAny(shareLink)
                    o.has("root") -> WidgetCodec.decodeAny(o.toString())
                    else -> continue
                }
            val baseDoc = (decoded as? CodecResult.Ok)?.value ?: continue
            val rawId = o.optString("id", baseDoc.id).trim().ifEmpty { baseDoc.id }
            val safeId = sanitizeId(rawId).ifEmpty { "mkt_$i" }
            if (!seenIds.add(safeId)) continue

            val category = o.optString("category", baseDoc.category).trim().ifEmpty { baseDoc.category }
            val name = o.optString("name", baseDoc.name).trim().ifEmpty { baseDoc.name }
            val doc = baseDoc.copy(id = safeId, name = name, category = category)
            val author = o.optString("author", doc.author.ifEmpty { "Community" }).trim().ifEmpty { "Community" }
            val desc = o.optString("description", "").trim().take(240)
            val tagsArr = o.optJSONArray("tags")
            val tags =
                if (tagsArr != null) {
                    (0 until minOf(tagsArr.length(), 8)).mapNotNull { t ->
                        tagsArr.optString(t, "").trim().take(24).takeIf { it.isNotEmpty() }
                    }
                } else {
                    emptyList()
                }

            out +=
                MarketplaceItem(
                    id = safeId,
                    document = doc,
                    author = author,
                    description = desc,
                    tags = tags,
                    isCommunity = true,
                )
        }
        return out
    }
}
