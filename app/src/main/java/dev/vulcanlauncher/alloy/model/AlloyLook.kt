package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.model.ThemeCodec.choice
import dev.vulcanlauncher.alloy.model.ThemeCodec.number
import java.net.URLDecoder
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

sealed interface LookWallpaper {
    data class Still(val scene: Int, val seed: Int, val horizon: Int, val palette: String? = null) : LookWallpaper
    /** A built-in live wallpaper, by preset id. */
    data class Preset(val id: String) : LookWallpaper
    /** An edited live wallpaper: the payload of a `#w=` link, decoded with [WidgetCodec]'s caps. */
    data class Doc(val payload: String) : LookWallpaper
    /** A picture the app downloads only while setting the look up; [sha256] is 64 lowercase hex digits. */
    data class Picture(val url: String, val sha256: String) : LookWallpaper
}

sealed interface LookWidget {
    /** A built-in widget, by preset id. [size] is a hint like "4x2". */
    data class Preset(val id: String, val size: String? = null) : LookWidget
    data class Clock(val style: Int, val hours: Int, val weather: Int, val opacity: Int, val palette: String? = null) : LookWidget
    data class Player(val style: Int, val opacity: Int, val palette: String? = null) : LookWidget
    /** An edited widget: the payload of a `#w=` link, decoded with [WidgetCodec]'s caps. */
    data class Doc(val payload: String) : LookWidget
}

data class LookIcons(
    val finish: String,
    val radius: Int,
    val weight: Int,
    val variation: Int,
    val palette: String? = null,
    val appColors: Boolean,
    val overrides: Map<String, IconOverride> = emptyMap(),
    /** A `vstyle-1` icon style; when set it replaces [finish]. */
    val style: IconStyle? = null,
)

/** A set of pieces plus a palette: the v2 `#theme=` payload. Keep in sync with src/engine/theme.ts and docs/LOOK-LINKS.md. */
data class AlloyLook(
    val name: String,
    val palette: String,
    val wallpaper: LookWallpaper? = null,
    val widgets: List<LookWidget> = emptyList(),
    val icons: LookIcons? = null,
)

object LookCodec {
    const val MAX_WIDGETS = 12
    /** Also the cap on a `#look=` file. */
    const val MAX_JSON = 18432 // 24576 base64 characters
    const val MAX_URL = 2048
    /** A picture wallpaper's download cap. */
    const val MAX_PICTURE_BYTES = 8 * 1024 * 1024
    private val presetId = Regex("[a-z0-9_]{1,64}")
    private val sizeHint = Regex("[1-8]x[1-8]")
    private val payload = Regex("[A-Za-z0-9_-]{8,}")
    private val sha256Hex = Regex("[0-9a-f]{64}")

    private fun safeUrl(url: String) = url.length <= MAX_URL && url.startsWith("https://") && isSafeHttpsUrl(url)

    // Reject deeply nested untrusted input before the platform JSON parser recurses.
    private fun checkStructure(json: String) {
        require(json.length in 2..MAX_JSON)
        var quoted = false
        var escaped = false
        var depth = 0
        for (c in json) {
            when {
                escaped -> escaped = false
                quoted && c == '\\' -> escaped = true
                c == '"' -> quoted = !quoted
                quoted -> continue
                c == '{' || c == '[' -> require(++depth <= 12)
                c == '}' || c == ']' -> require(--depth >= 0)
                c == '\'' || c == '/' || c == '#' -> error("Unexpected token")
            }
        }
        require(!quoted && depth == 0)
    }

    private fun JSONObject.only(vararg keys: String) = require(keys().asSequence().all { it in keys })
    private fun JSONObject.int(key: String, range: IntRange) = requireNotNull(number(key, range))
    private fun JSONObject.palette(key: String = "palette") = choice(key, ThemeCodec.palettes.keys)

    private fun parse(json: String): JSONObject {
        checkStructure(json)
        val tokener = JSONTokener(json)
        return (tokener.nextValue() as JSONObject).also { require(tokener.nextClean() == 0.toChar()) }
    }

    /** A v2 look, or null if anything is unknown, out of range or too long. */
    fun decode(json: String): AlloyLook? = runCatching { read(parse(json)) }.getOrNull()

    private fun read(o: JSONObject): AlloyLook {
        require(o.number("v", 2..2) == 2)
        o.only("v", "name", "palette", "wallpaper", "widgets", "icons")
        val name = o.get("name") as String
        require(name.length <= 48 && name.isNotBlank() && name.none { it.code < 32 })
        val wallpaper = if (!o.has("wallpaper")) null else o.getJSONObject("wallpaper").let { w ->
            if (w.has("preset")) {
                w.only("preset")
                LookWallpaper.Preset((w.get("preset") as String).also { require(presetId.matches(it)) })
            } else if (w.has("w")) {
                w.only("w")
                LookWallpaper.Doc((w.get("w") as String).also { require(payload.matches(it)) })
            } else if (w.has("image")) {
                w.only("image", "sha256")
                LookWallpaper.Picture((w.get("image") as String).also { require(safeUrl(it)) }, (w.get("sha256") as String).also { require(sha256Hex.matches(it)) })
            } else {
                w.only("scene", "seed", "horizon", "palette")
                LookWallpaper.Still(w.int("scene", 0..2), w.int("seed", 0..999999), w.int("horizon", 38..66), w.palette())
            }
        }
        val list = o.get("widgets") as JSONArray
        require(list.length() <= MAX_WIDGETS)
        val widgets = (0 until list.length()).map { i ->
            val w = list.get(i) as JSONObject
            when {
                w.has("preset") -> {
                    w.only("preset", "size")
                    LookWidget.Preset(
                        (w.get("preset") as String).also { require(presetId.matches(it)) },
                        if (w.has("size")) (w.get("size") as String).also { require(sizeHint.matches(it)) } else null,
                    )
                }
                w.has("clock") -> {
                    w.only("clock", "hours", "weather", "opacity", "palette")
                    LookWidget.Clock(w.int("clock", 0..2), w.int("hours", 0..1), w.int("weather", 0..1), w.int("opacity", 50..100), w.palette())
                }
                w.has("player") -> {
                    w.only("player", "opacity", "palette")
                    LookWidget.Player(w.int("player", 0..1), w.int("opacity", 50..100), w.palette())
                }
                else -> {
                    w.only("w")
                    LookWidget.Doc((w.get("w") as String).also { require(payload.matches(it)) })
                }
            }
        }
        require(widgets.count { it is LookWidget.Clock } <= 1 && widgets.count { it is LookWidget.Player } <= 1)
        val icons = if (!o.has("icons")) null else o.getJSONObject("icons").let { i ->
            i.only("finish", "radius", "weight", "variation", "palette", "appColors", "overrides", "style")
            LookIcons(
                requireNotNull(i.choice("finish", ThemeCodec.finishes)), i.int("radius", 0..50), i.int("weight", 10..30),
                i.int("variation", 0..100), i.palette(), i.get("appColors") as Boolean,
                if (i.has("overrides")) ThemeCodec.decodeOverrides(i.getJSONObject("overrides")) else emptyMap(),
                if (i.has("style")) requireNotNull(IconStyle.from(i.get("style") as JSONObject)) else null,
            )
        }
        return AlloyLook(name.trim(), requireNotNull(o.palette()), wallpaper, widgets, icons)
    }

    fun encode(l: AlloyLook): String {
        val widgets = JSONArray()
        for (w in l.widgets) {
            widgets.put(
                when (w) {
                    is LookWidget.Preset -> JSONObject().put("preset", w.id).put("size", w.size)
                    is LookWidget.Clock -> JSONObject().put("clock", w.style).put("hours", w.hours).put("weather", w.weather).put("opacity", w.opacity).put("palette", w.palette)
                    is LookWidget.Player -> JSONObject().put("player", w.style).put("opacity", w.opacity).put("palette", w.palette)
                    is LookWidget.Doc -> JSONObject().put("w", w.payload)
                },
            )
        }
        val wall = when (val w = l.wallpaper) {
            is LookWallpaper.Preset -> JSONObject().put("preset", w.id)
            is LookWallpaper.Doc -> JSONObject().put("w", w.payload)
            is LookWallpaper.Picture -> JSONObject().put("image", w.url).put("sha256", w.sha256)
            is LookWallpaper.Still -> JSONObject().put("scene", w.scene).put("seed", w.seed).put("horizon", w.horizon).put("palette", w.palette)
            null -> null
        }
        val icons = l.icons?.let {
            JSONObject().put("finish", it.finish).put("radius", it.radius).put("weight", it.weight).put("variation", it.variation)
                .put("palette", it.palette).put("appColors", it.appColors).put("overrides", ThemeCodec.encodeOverrides(it.overrides))
                .put("style", it.style?.let { s -> JSONObject(s.json) })
        }
        return JSONObject().put("v", 2).put("name", l.name).put("palette", l.palette)
            .put("wallpaper", wall).put("widgets", widgets).put("icons", icons).toString()
    }

    /** Every v1 theme as a look. Settings of a hidden v1 widget are not part of the look. */
    fun fromTheme(t: AlloyTheme) = AlloyLook(
        name = t.name,
        palette = t.palette,
        wallpaper = LookWallpaper.Still(t.wall, t.seed, t.horizon, t.wallPalette),
        widgets = listOfNotNull(
            LookWidget.Clock(t.widget, t.hours, t.weather, t.opacity, t.clockPalette).takeIf { !t.clockHidden },
            LookWidget.Player(t.player, t.opacity, t.musicPalette).takeIf { !t.musicHidden },
        ),
        icons = LookIcons(t.finish, t.iconsRadius, t.iconsWeight, t.variation, t.iconsPalette, t.appColors, t.overrides, t.iconStyle?.let(IconStyle::parse)),
    )

    /** True when a v1 theme holds the whole look (mirrors lookToTheme in theme.ts). */
    fun fitsTheme(l: AlloyLook): Boolean {
        val clock = l.widgets.filterIsInstance<LookWidget.Clock>().firstOrNull()
        val player = l.widgets.filterIsInstance<LookWidget.Player>().firstOrNull()
        return l.wallpaper is LookWallpaper.Still && l.icons != null &&
            l.widgets.size == listOfNotNull(clock, player).size &&
            (clock == null || l.widgets.first() == clock) &&
            (clock == null || player == null || clock.opacity == player.opacity)
    }

    /**
     * The pieces of [l] a v1 theme can hold (still, theme clock and player, icons), with the v1 defaults for the rest.
     * Equals the original theme when [fitsTheme]; preset and edited pieces are left to the caller.
     */
    fun toTheme(l: AlloyLook): AlloyTheme {
        val d = AlloyTheme()
        val still = l.wallpaper as? LookWallpaper.Still
        val clock = l.widgets.filterIsInstance<LookWidget.Clock>().firstOrNull()
        val player = l.widgets.filterIsInstance<LookWidget.Player>().firstOrNull()
        val i = l.icons
        return AlloyTheme(
            name = l.name, palette = l.palette,
            wall = still?.scene ?: d.wall, seed = still?.seed ?: d.seed, horizon = still?.horizon ?: d.horizon, wallPalette = still?.palette,
            widget = clock?.style ?: d.widget, hours = clock?.hours ?: d.hours, weather = clock?.weather ?: d.weather,
            clockPalette = clock?.palette, clockHidden = clock == null,
            player = player?.style ?: d.player, musicPalette = player?.palette, musicHidden = player == null,
            opacity = clock?.opacity ?: player?.opacity ?: d.opacity,
            finish = i?.finish ?: d.finish, iconsRadius = i?.radius ?: d.iconsRadius, iconsWeight = i?.weight ?: d.iconsWeight,
            variation = i?.variation ?: d.variation, iconsPalette = i?.palette, appColors = i?.appColors ?: d.appColors,
            overrides = i?.overrides ?: emptyMap(), iconStyle = i?.style?.json,
        )
    }

    /** A v1 or v2 `#theme=` link as a look, or null (also for a newer `v` this app can't read). */
    fun parseLink(url: String): AlloyLook? = ThemeCodec.linkJson(url)?.let(::decodeFile)

    private fun checkDepth(json: String, maxDepth: Int): Boolean {
        var quoted = false
        var escaped = false
        var depth = 0
        for (c in json) {
            when {
                escaped -> escaped = false
                quoted && c == '\\' -> escaped = true
                c == '"' -> quoted = !quoted
                quoted -> continue
                c == '{' || c == '[' -> if (++depth > maxDepth) return false
                c == '}' || c == ']' -> if (--depth < 0) return false
            }
        }
        return !quoted && depth == 0
    }

    /** A v1 or v2 look as plain JSON (a `#theme=` payload or a `#look=` file), or null. */
    fun decodeFile(json: String): AlloyLook? {
        // Sniff the version with the larger of the two format caps so valid v1 theme JSONs
        // (up to ThemeCodec.MAX_JSON) are not rejected by the smaller v2 look cap.
        val sniffCap = maxOf(MAX_JSON, ThemeCodec.MAX_JSON)
        if (json.length !in 2..sniffCap || !checkDepth(json, 12)) return null
        val v = runCatching {
            val tokener = JSONTokener(json)
            (tokener.nextValue() as JSONObject).get("v")
        }.getOrNull() ?: return null
        return if (v == 1) ThemeCodec.decode(json)?.let(::fromTheme) else decode(json)
    }

    /**
     * The look file a `#look=<url>` link names (percent-decoded once if it was encoded), or null when the link has none
     * or the URL isn't a safe https URL of at most [MAX_URL] characters.
     */
    fun lookFileUrl(link: String): String? {
        val raw = link.trim().substringAfter("#look=", "").ifEmpty { return null }
        val url = if (raw.startsWith("https%3A", ignoreCase = true)) runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrNull() ?: return null else raw
        return url.takeIf(::safeUrl)
    }

    /** True when [bytes] hash to [sha256] (64 lowercase hex digits). */
    fun pictureMatches(bytes: ByteArray, sha256: String): Boolean {
        val actual = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        return MessageDigest.isEqual(actual.toByteArray(Charsets.US_ASCII), sha256.toByteArray(Charsets.US_ASCII))
    }
}
