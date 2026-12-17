package dev.vulcanlauncher.alloy.model

import java.util.Base64
import kotlin.math.abs
import kotlin.math.roundToInt
import org.json.JSONObject

data class IconOverride(
    val palette: String? = null,
    val finish: String? = null,
    val radius: Int? = null,
    val weight: Int? = null,
    val color: String? = null,
)

data class AlloyTheme(
    val v: Int = 1,
    val name: String = "Afterglow",
    val palette: String = "Dusk",
    val wall: Int = 0,
    val seed: Int = 812,
    val horizon: Int = 53,
    val wallPalette: String? = null,
    val widget: Int = 0,
    val hours: Int = 0,
    val weather: Int = 0,
    val player: Int = 0,
    val opacity: Int = 92,
    val clockHidden: Boolean = false,
    val musicHidden: Boolean = false,
    val clockPalette: String? = null,
    val musicPalette: String? = null,
    val finish: String = "porcelain",
    val iconsRadius: Int = 30,
    val iconsWeight: Int = 20,
    val variation: Int = 100,
    val iconsPalette: String? = null,
    val appColors: Boolean = true,
    val overrides: Map<String, IconOverride> = emptyMap(),
)

/** Portable, data-only recipe. Keep in sync with src/engine/theme.ts. */
object ThemeCodec {
    val starters = listOf(
        AlloyTheme(),
        AlloyTheme(name = "Flower market", palette = "Candy Shop", wall = 1, widget = 1, finish = "pals"),
        AlloyTheme(name = "Blue hour", palette = "Coast", wall = 2, widget = 2, finish = "glaze"),
    )
    val finishes = listOf("porcelain", "pals", "glaze", "ink", "sticker", "solid", "press")
    val palettes = mapOf(
        "Pop" to listOf("#80e68d", "#ffa352", "#fe94be", "#ac9aff", "#94dbff", "#ff8591", "#65d9c8", "#ffcd49", "#bc93ff", "#a5de54", "#ffc76d", "#ff98bb"),
        "Sorbet" to listOf("#e35938", "#7755c8", "#287ade", "#da8220", "#229568", "#e45176", "#3860bd", "#e99a19", "#b750a3", "#267f89", "#638840", "#dc414b"),
        "Coast" to listOf("#19597d", "#228780", "#4589b5", "#596cb5"),
        "Orchard" to listOf("#b44f22", "#ca7922", "#708137", "#a63b50"),
        "Iris" to listOf("#4f46b1", "#865cb7", "#bf5383", "#5668b4"),
        "Frog Radio" to listOf("#71da79", "#ff986d", "#b6ee76", "#53caa1"),
        "Candy Shop" to listOf("#ff5395", "#52def0", "#ffd042", "#a880ff"),
        "Sunny Side" to listOf("#ffb51b", "#fa6570", "#ffda72", "#ff934b"),
        "Berry Milk" to listOf("#ff7999", "#ffb6bb", "#bc82c8", "#f55b79"),
        "Bubble Tea" to listOf("#c99776", "#ffba80", "#a5c68e", "#d3a8cc"),
        "Laser Lime" to listOf("#c5fa38", "#34e3ac", "#fc753d", "#6cc5ff"),
        "Paper Parade" to listOf("#ff754f", "#30beb1", "#f2bf40", "#528add"),
        "Arcade" to listOf("#ff3975", "#5634cd", "#00c3bf", "#ff9d12"),
        "Pool Party" to listOf("#32b9ef", "#ff886b", "#48d8bb", "#ffcd58"),
        "Sakura" to listOf("#f3a5bb", "#d6688b", "#926491", "#ffcbbe"),
        "Matcha" to listOf("#94b672", "#b1d282", "#527f55", "#d2d894"),
        "Monsoon" to listOf("#426884", "#759da2", "#3a8485", "#8b93b1"),
        "Lagoon" to listOf("#0086ac", "#1bb9ab", "#006586", "#52d7ca"),
        "Alpine" to listOf("#286252", "#82b594", "#557ba3", "#acc6db"),
        "Desert" to listOf("#c36642", "#e39a51", "#9b5147", "#e4b883"),
        "Dusk" to listOf("#7660b0", "#d35680", "#f48863", "#5755a3"),
        "Blueprint" to listOf("#16499e", "#2b70c4", "#193574", "#438bcc"),
        "Sepia" to listOf("#704d3f", "#9f7456", "#815440", "#b49375"),
        "Graphite" to listOf("#364049", "#5b6370", "#222932", "#828c96"),
    )

    private val idPattern = Regex("[a-zA-Z0-9_-]{1,128}")
    private val reserved = setOf("__proto__", "constructor", "prototype", "toString", "valueOf", "hasOwnProperty")
    private const val MAX_LINK = 24576
    private const val MAX_JSON = 18000

    fun encode(t: AlloyTheme): String {
        val items = JSONObject()
        t.overrides.forEach { (id, o) ->
            items.put(id, JSONObject().put("palette", o.palette).put("finish", o.finish)
                .put("radius", o.radius).put("weight", o.weight).put("color", o.color))
        }
        return JSONObject()
            .put("v", t.v).put("name", t.name).put("palette", t.palette)
            .put("wall", t.wall).put("horizon", t.horizon).put("seed", t.seed).put("wallPalette", t.wallPalette)
            .put("widget", t.widget).put("hours", t.hours).put("weather", t.weather)
            .put("player", t.player).put("opacity", t.opacity)
            .put("clockHidden", t.clockHidden).put("musicHidden", t.musicHidden)
            .put("clockPalette", t.clockPalette).put("musicPalette", t.musicPalette)
            .put("finish", t.finish).put("iconsPalette", t.iconsPalette)
            .put("iconsRadius", t.iconsRadius).put("iconsWeight", t.iconsWeight).put("variation", t.variation)
            .put("appColors", t.appColors)
            .put("overrides", items).toString()
    }

    private fun JSONObject.number(key: String, range: IntRange): Int? {
        if (!has(key)) return null
        val n = get(key) as Number
        return n.toInt().also { require(it in range && it.toDouble() == n.toDouble()) }
    }

    private fun JSONObject.choice(key: String, options: Collection<String>): String? =
        if (!has(key)) null else (get(key) as String).also { require(it in options) }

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
                c == '{' -> require(++depth <= 3)
                c == '}' -> require(--depth >= 0)
                c == '[' || c == ']' || c == '\'' || c == '/' || c == '#' -> error("Unexpected token")
            }
        }
        require(!quoted && depth == 0)
    }

    fun decode(json: String): AlloyTheme? = runCatching {
        checkStructure(json)
        val tokener = org.json.JSONTokener(json)
        val obj = tokener.nextValue() as JSONObject
        require(tokener.nextClean() == 0.toChar() && obj.number("v", 1..1) == 1)
        val raw = if (obj.has("overrides")) obj.getJSONObject("overrides") else JSONObject()
        require(raw.length() <= 64)
        val items = mutableMapOf<String, IconOverride>()
        for (id in raw.keys()) {
            require(idPattern.matches(id) && id !in reserved)
            val entry = raw.getJSONObject(id)
            val item = IconOverride(entry.choice("palette", palettes.keys), entry.choice("finish", finishes),
                entry.number("radius", 0..50), entry.number("weight", 10..30),
                (entry.opt("color") as String?)?.also { require(Regex("#[0-9a-fA-F]{6}").matches(it)) })
            if (item != IconOverride()) items[id] = item
        }
        val standard = starters.first()
        val name = (obj.opt("name") ?: standard.name) as String
        require(name.length <= 48 && name.isNotBlank() && name.none { it.code < 32 })
        AlloyTheme(
            name = name.trim(),
            palette = obj.choice("palette", palettes.keys) ?: standard.palette,
            wall = obj.number("wall", 0..2) ?: standard.wall,
            seed = obj.number("seed", 0..999999) ?: standard.seed,
            horizon = obj.number("horizon", 38..66) ?: standard.horizon,
            wallPalette = obj.choice("wallPalette", palettes.keys),
            widget = obj.number("widget", 0..2) ?: standard.widget,
            hours = obj.number("hours", 0..1) ?: standard.hours,
            weather = obj.number("weather", 0..1) ?: standard.weather,
            player = obj.number("player", 0..1) ?: standard.player,
            opacity = obj.number("opacity", 50..100) ?: standard.opacity,
            clockHidden = (obj.opt("clockHidden") ?: false) as Boolean,
            musicHidden = (obj.opt("musicHidden") ?: false) as Boolean,
            clockPalette = obj.choice("clockPalette", palettes.keys),
            musicPalette = obj.choice("musicPalette", palettes.keys),
            finish = obj.choice("finish", finishes) ?: standard.finish,
            appColors = (obj.opt("appColors") ?: (!obj.has("variation") && !obj.has("iconsPalette"))) as Boolean,
            iconsPalette = obj.choice("iconsPalette", palettes.keys),
            iconsRadius = obj.number("iconsRadius", 0..50) ?: standard.iconsRadius,
            iconsWeight = obj.number("iconsWeight", 10..30) ?: standard.iconsWeight,
            variation = obj.number("variation", 0..100) ?: standard.variation,
            overrides = items,
        )
    }.getOrNull()

    fun link(t: AlloyTheme, parts: Collection<String> = PARTS): String =
        DEFAULT_STUDIO_BASE_URL + "open" + (if (parts.containsAll(PARTS)) "" else "?parts=" + PARTS.filter { it in parts }.joinToString(",")) + "#theme=" +
            Base64.getUrlEncoder().withoutPadding().encodeToString(encode(t).toByteArray())

    private fun linkJson(url: String): String? {
        if (url.length > MAX_LINK) return null
        val payload = url.trim().substringAfter("#theme=", "")
        if (payload.isEmpty() || !payload.all { it.isLetterOrDigit() || it == '-' || it == '_' }) return null
        return runCatching { Base64.getUrlDecoder().decode(payload).decodeToString(throwOnInvalidSequence = true) }.getOrNull()
    }

    fun parseLink(url: String): AlloyTheme? = linkJson(url)?.let(::decode)

    /** The parts of a set a link can carry, in the order the app lists them. */
    val PARTS = listOf("wallpaper", "widgets", "icons")

    /**
     * The link's optional `?parts=wallpaper,icons` hint (shared with the web): which parts to preselect. It sits in the
     * query, outside the theme JSON, so older apps still open the link. Unknown entries are skipped; a missing or
     * empty hint means all of them.
     */
    fun parseLinkParts(url: String): List<String> {
        val query = url.substringBefore('#').substringAfter('?', "")
        val named = query.split('&').firstOrNull { it.startsWith("parts=") }?.removePrefix("parts=")?.replace("%2C", ",", ignoreCase = true)?.split(',')?.toSet() ?: return PARTS
        return PARTS.filter { it in named }.ifEmpty { PARTS }
    }

    /**
     * [into] with [from]'s fields for the given parts. A part that followed [from]'s main palette keeps that palette
     * as its own, so it looks the same in [into]. All parts at once is simply [from].
     */
    fun mergeParts(into: AlloyTheme, from: AlloyTheme, parts: Collection<String>): AlloyTheme {
        if (parts.containsAll(PARTS)) return from
        fun own(p: String?) = (p ?: from.palette).takeIf { it != into.palette }
        var t = into
        if ("wallpaper" in parts) t = t.copy(wall = from.wall, seed = from.seed, horizon = from.horizon, wallPalette = own(from.wallPalette))
        if ("widgets" in parts) {
            t = t.copy(
                widget = from.widget, hours = from.hours, weather = from.weather, player = from.player, opacity = from.opacity,
                clockHidden = from.clockHidden, musicHidden = from.musicHidden, clockPalette = own(from.clockPalette), musicPalette = own(from.musicPalette),
            )
        }
        if ("icons" in parts) {
            t = t.copy(
                finish = from.finish, iconsRadius = from.iconsRadius, iconsWeight = from.iconsWeight, variation = from.variation,
                appColors = from.appColors, iconsPalette = own(from.iconsPalette), overrides = from.overrides,
            )
        }
        return t
    }

    // Mirrors the curated identity accents in icon-palettes.ts.
    private val appAccents = mapOf(
        "generic_files" to "#4285f4",
        "generic_camera" to "#465366",
        "generic_player" to "#ff0033",
        "generic_clock" to "#4285f4",
        "generic_settings" to "#607d8b",
        "instagram" to "#e03979",
        "spotify" to "#1db954",
        "gmail" to "#ea4335",
        "github" to "#34343e",
        "google_phone" to "#1475eb",
        "google_messages" to "#1a73e8",
        "firefox" to "#ff7139",
        "telegram" to "#229ed9",
        "whatsapp" to "#25b964",
        "discord" to "#5865f2",
        "youtube" to "#ff0033",
        "reddit" to "#ff4500",
        "google_maps" to "#2a9c62",
        "google_chrome" to "#4285f4",
        "google_photos" to "#fbbc05",
        "google_drive" to "#12a05c",
        "google_calendar" to "#4285f4",
        "google_keep" to "#fbbc05",
        "google_play_store" to "#00b59b",
        "google_meet" to "#00a76d",
        "google_contacts" to "#3478ea",
        "google_translate" to "#4285f4",
        "google_docs" to "#4285f4",
        "google_sheets" to "#0f9d58",
        "google_slides" to "#f4b400",
        "google" to "#4285f4",
        "signal" to "#3273e9",
        "facebook" to "#1877f2",
        "messenger" to "#0084ff",
        "linkedin" to "#0a66c2",
        "x" to "#25252a",
        "tiktok" to "#0abbc1",
        "netflix" to "#e50914",
        "snapchat" to "#ffdf00",
        "pinterest" to "#e60023",
        "twitch" to "#9146ff",
        "slack" to "#611f69",
        "notion" to "#303030",
        "chatgpt" to "#10a37f",
        "google_gemini" to "#6375e9",
        "brave" to "#fb542b",
        "opera" to "#ff1b2d",
        "duckduckgo" to "#de5833",
        "proton_mail" to "#6d4aff",
        "microsoft_outlook" to "#0078d4",
        "microsoft_teams" to "#6264a7",
        "microsoft_edge" to "#1189d1",
        "microsoft_word" to "#2056a7",
        "microsoft_excel" to "#217346",
        "microsoft_powerpoint" to "#c43e1c",
        "dropbox" to "#0061ff",
        "paypal" to "#0564ad",
        "amazon_prime_video" to "#00a8e1",
        "uber" to "#202020",
        "lyft" to "#ff00bf",
        "zomato" to "#e23744",
        "swiggy" to "#fc8019",
        "phonepe" to "#6739b7",
        "paytm" to "#00baf2",
        "google_pay" to "#4285f4",
        "flipkart" to "#2874f0",
        "duolingo" to "#58cc02",
        "vlc" to "#ff8800",
        "soundcloud" to "#ff5500",
        "apple_music" to "#fa355b",
        "shazam" to "#0088ff",
        "todoist" to "#e44332",
        "obsidian" to "#7c3aed",
        "mastodon" to "#6364ff",
        "bluesky" to "#1185fe",
        "threads" to "#242424",
        "zoom" to "#2d8cff",
        "steam" to "#18567d",
        "bitwarden" to "#175ddc",
        "f_droid" to "#75a641",
        "lawnchair" to "#4caf50",
    )

    fun defaultAppColor(id: String): String = appAccents[if (id.startsWith("themed_icon_calendar_")) "google_calendar" else id] ?: paletteColor("Sorbet", id, 100)

    /** Mirrors paletteColor, including signed Int overflow and zero-fill shifts. */
    fun iconColor(t: AlloyTheme, id: String): String {
        val item = t.overrides[id]
        item?.color?.let { return it }
        if (t.appColors && item?.palette == null) return defaultAppColor(id)
        return paletteColor(item?.palette ?: t.iconsPalette ?: t.palette, id, t.variation)
    }

    private fun paletteColor(palette: String, id: String, amount: Int): String {
        val colors = palettes.getValue(palette)
        var hash = 2166136261L.toInt()
        for (c in id) hash = (hash xor c.code) * 16777619
        hash = (hash xor (hash ushr 16)) * 0x85ebca6b.toInt()
        hash = (hash xor (hash ushr 13)) * 0xc2b2ae35.toInt()
        hash = hash xor (hash ushr 16)
        val base = colors[(hash ushr 16) * colors.size / 65536]
        val variation = amount / 100.0
        val hue = (((hash ushr 8) and 255) / 127.5 - 1) * .14 * variation
        val tone = ((hash and 255) / 127.5 - 1) * .16 * variation
        val rgb = IntArray(3) { i -> base.substring(i * 2 + 1, i * 2 + 3).toInt(16) }
        return buildString {
            append('#')
            for (i in rgb.indices) {
                val adjacent = rgb[(i + if (hue > 0) 1 else 2) % 3]
                val shifted = rgb[i] + (adjacent - rgb[i]) * abs(hue)
                val value = shifted + ((if (tone > 0) 255 else 0) - shifted) * abs(tone)
                append(value.roundToInt().toString(16).padStart(2, '0'))
            }
        }
    }
}
