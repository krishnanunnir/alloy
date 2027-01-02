package dev.vulcanlauncher.alloy.formula

import dev.vulcanlauncher.alloy.model.ShaderRegistry
import dev.vulcanlauncher.alloy.model.VWGT_MAX_PARTICLE_LAYERS
import dev.vulcanlauncher.alloy.model.VWGT_MAX_SHADER_LAYERS
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.WidgetLayer
import dev.vulcanlauncher.alloy.model.childrenOf

const val DEP_TIME = 1 shl 0
const val DEP_BATTERY = 1 shl 1
const val DEP_SYSTEM = 1 shl 2
const val DEP_MEDIA = 1 shl 3
const val DEP_NOTIFS = 1 shl 4
const val DEP_CALENDAR = 1 shl 5
const val DEP_WEATHER = 1 shl 6
const val DEP_RSS = 1 shl 7
const val DEP_JSON = 1 shl 8
const val DEP_STATE = 1 shl 9
const val DEP_AQI = 1 shl 10
const val DEP_REMOTE_IMAGE = 1 shl 11
const val DEP_API = 1 shl 12
const val DEP_SECONDS = 1 shl 13
const val DEP_GYRO = 1 shl 14
const val DEP_AUDIO_FFT = 1 shl 15
const val DEP_BLUETOOTH = 1 shl 16
const val DEP_USAGE = 1 shl 17
const val DEP_HEALTH = 1 shl 18
const val DEP_LIVE_CLOCK = 1 shl 19
const val DEP_LIVE_TIMER = 1 shl 20
const val DEP_SCENE = 1 shl 21
const val DEP_SCENE_TAP = 1 shl 22
const val DEP_SHADER = 1 shl 23
const val DEP_ASTRONOMY = 1 shl 24

/**
 * Static dependency report for a [WidgetDocument] so background tickers, battery/media listeners,
 * and WorkManager network syncs ONLY run for data the widget actually references.
 */
data class DataDependencies(
    val flags: Int = 0,
    val rssUrls: Set<String> = emptySet(),
    val jsonUrls: Set<String> = emptySet(),
    val imageUrls: Set<String> = emptySet(),
    val apiNames: Set<String> = emptySet(),
    val warnings: List<String> = emptyList(),
    /** API connections referenced by display/formula reads (excludes tap-only API_CALL actions). */
    val formulaApiNames: Set<String> = emptySet(),
) {
    val needsTime: Boolean get() = (flags and DEP_TIME) != 0
    val needsSeconds: Boolean get() = (flags and DEP_SECONDS) != 0
    val needsState: Boolean get() = (flags and DEP_STATE) != 0
    val needsBattery: Boolean get() = (flags and DEP_BATTERY) != 0
    val needsSystem: Boolean get() = (flags and DEP_SYSTEM) != 0
    val needsMedia: Boolean get() = (flags and DEP_MEDIA) != 0
    val needsNotifs: Boolean get() = (flags and DEP_NOTIFS) != 0
    val needsCalendar: Boolean get() = (flags and DEP_CALENDAR) != 0
    val needsWeather: Boolean get() = (flags and DEP_WEATHER) != 0
    val needsAqi: Boolean get() = (flags and DEP_AQI) != 0
    val needsApi: Boolean get() = (flags and DEP_API) != 0 || apiNames.isNotEmpty()
    val needsGyro: Boolean get() = (flags and DEP_GYRO) != 0
    val needsAudioFft: Boolean get() = (flags and DEP_AUDIO_FFT) != 0
    val needsBluetooth: Boolean get() = (flags and DEP_BLUETOOTH) != 0
    val needsUsage: Boolean get() = (flags and DEP_USAGE) != 0
    val needsHealth: Boolean get() = (flags and DEP_HEALTH) != 0
    val hasLiveClock: Boolean get() = (flags and DEP_LIVE_CLOCK) != 0
    val hasLiveTimer: Boolean get() = (flags and DEP_LIVE_TIMER) != 0
    val needsScene: Boolean get() = (flags and DEP_SCENE) != 0
    val needsSceneTap: Boolean get() = (flags and DEP_SCENE_TAP) != 0
    val hasShaders: Boolean get() = (flags and DEP_SHADER) != 0
    val needsAstronomy: Boolean get() = (flags and DEP_ASTRONOMY) != 0
    val needsNetwork: Boolean get() = needsWeather || needsAqi || needsApi || rssUrls.isNotEmpty() || jsonUrls.isNotEmpty() || imageUrls.isNotEmpty()

    fun summaryBadges(): List<String> {
        val out = ArrayList<String>()
        if (needsTime) out += "Clock"
        if (needsBattery) out += "Battery"
        if (needsBluetooth) out += "Bluetooth"
        if (needsUsage) out += "Screen Time"
        if (needsHealth) out += "Health"
        if (needsSystem) out += "System"
        if (needsMedia) out += "Media"
        if (needsNotifs) out += "Notifications"
        if (needsCalendar) out += "Calendar"
        if (needsWeather) out += "Weather (Open-Meteo)"
        if (needsAqi) out += "Air Quality"
        if (apiNames.isNotEmpty()) out += "API (${apiNames.joinToString(",")})"
        if (rssUrls.isNotEmpty()) out += "RSS (${rssUrls.size})"
        if (jsonUrls.isNotEmpty()) out += "Web JSON (${jsonUrls.size})"
        if (imageUrls.isNotEmpty()) out += "Web Images (${imageUrls.size})"
        if (!needsNetwork) out += "Offline"
        return out
    }
}

object FormulaAnalyzer {
    private val RSS_URL_RE = Regex("""rss\s*\(\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val WG_URL_RE = Regex("""wg\s*\(\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
    private val API_NAME_RE = Regex("""api(?:_len|_age|_sum|_avg|_min|_max|_join|_find|_count_where)?\s*\(\s*(?:["']([^"']+)["']|([A-Za-z0-9_-]+))""", RegexOption.IGNORE_CASE)
    private val MUSTACHE_SPACE_RE = Regex("""\{\{?\s+""")
    private val DF_SECONDS_RE = Regex("""df\s*\(\s*(?:"[^"]*[sS][^"]*"|'[^']*[sS][^']*'|[^"'),]*[sS][^"'),]*)(?:\s*,[^)]*)?\)""")
    private val MI_AUDIO_RE = Regex("""\bmi\s*\(\s*["']?(?:fft|peak)\b""", RegexOption.IGNORE_CASE)
    private val SI_GYRO_RE = Regex("""\bsi\s*\(\s*["']?gyro""", RegexOption.IGNORE_CASE)
    private val SC_AUDIO_RE = Regex("""\bsc\s*\(\s*["']?audio\b""", RegexOption.IGNORE_CASE)
    private val SC_TAP_RE = Regex("""\bsc\s*\(\s*["']?tap""", RegexOption.IGNORE_CASE)
    private val SC_TIME_RE = Regex("""\bsc\s*\(\s*["']?(?:tap_age|tapped|event_age)\b""", RegexOption.IGNORE_CASE)
    private val SI_ALARM_IN_RE = Regex("""\bsi\s*\(\s*["']?alarm_in\b""", RegexOption.IGNORE_CASE)
    private val CI_IN_RE = Regex("""\bci\s*\(\s*["']?in\b""", RegexOption.IGNORE_CASE)
    private val RSS_CALL_RE = Regex("""\brss\s*\(""", RegexOption.IGNORE_CASE)
    private val WG_CALL_RE = Regex("""\bwg\s*\(""", RegexOption.IGNORE_CASE)
    // Matches gv(name) or vars.name inside rss(...)/wg(...) first-argument position.
    private val RSS_GV_RE = Regex("""rss\s*\(\s*(?:gv\s*\(\s*["']?([A-Za-z0-9_-]+)["']?\s*\)|vars\.([A-Za-z0-9_-]+))""", RegexOption.IGNORE_CASE)
    private val WG_GV_RE = Regex("""wg\s*\(\s*(?:gv\s*\(\s*["']?([A-Za-z0-9_-]+)["']?\s*\)|vars\.([A-Za-z0-9_-]+))""", RegexOption.IGNORE_CASE)
    // Matches api.<name> shorthand anywhere in a string (mustache or bare).
    private val API_SHORTHAND_RE = Regex("""\bapi\.([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    // Matches gv(name) anywhere (for indirect rss/wg argument extraction).
    private val GV_REF_RE = Regex("""gv\s*\(\s*["']?([A-Za-z0-9_-]+)["']?\s*\)""", RegexOption.IGNORE_CASE)
    // Matches vars.name anywhere.
    private val VARS_DOT_RE = Regex("""vars\.([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
    // Matches vars["name"] or vars['name'] anywhere.
    private val VARS_BRACKET_RE = Regex("""vars\[\s*["']([A-Za-z0-9_-]+)["']\s*\]""", RegexOption.IGNORE_CASE)

    /**
     * Extracts all global variable names referenced inside the arguments of [funcName](...)
     * calls within [raw]. Handles nested parens (e.g. rss(if(c,gv(a),gv(b)),0)).
     * Returns the set of referenced global names (gv(name), vars.name, vars["name"]).
     */
    private fun extractGlobalRefsFromCall(raw: String, funcName: String): Set<String> {
        val refs = LinkedHashSet<String>()
        val callRe = Regex("""$funcName\s*\(""", RegexOption.IGNORE_CASE)
        for (match in callRe.findAll(raw)) {
            val start = match.range.last + 1
            var depth = 1
            var i = start
            var inQuote = '\u0000'
            while (i < raw.length && depth > 0) {
                val ch = raw[i]
                if (inQuote != '\u0000') {
                    if (ch == '\\' && i + 1 < raw.length) {
                        i += 2
                        continue
                    }
                    if (ch == inQuote) inQuote = '\u0000'
                } else {
                    when (ch) {
                        '"', '\'' -> inQuote = ch
                        '(' -> depth++
                        ')' -> depth--
                    }
                }
                i++
            }
            if (depth != 0) continue // unbalanced parens, skip
            val argContent = raw.substring(start, i - 1)
            GV_REF_RE.findAll(argContent).forEach { refs += it.groupValues[1] }
            VARS_DOT_RE.findAll(argContent).forEach { refs += it.groupValues[1] }
            VARS_BRACKET_RE.findAll(argContent).forEach { refs += it.groupValues[1] }
        }
        return refs
    }

    fun analyze(doc: WidgetDocument): DataDependencies {
        var flags = 0
        val rssUrls = LinkedHashSet<String>()
        val jsonUrls = LinkedHashSet<String>()
        val imageUrls = LinkedHashSet<String>()
        val apiNames = LinkedHashSet<String>()
        val formulaApiNames = LinkedHashSet<String>()
        val warnings = ArrayList<String>()
        var shaderLayerCount = 0
        var particleLayerCount = 0
        val globalsMap = doc.globals.associate { it.name to it.value }

        fun inspectString(raw: String) {
            if (raw.isEmpty()) return
            val s = raw.lowercase(java.util.Locale.US)
            val hasFormulaSyntax = raw.contains('$') || raw.contains('{')
            val isKnownSource =
                s == "calendar.events" || s == "weather.daily" || s == "weather.hourly" ||
                    s == "battery.history" || s == "ram.history" || s == "system.ram" ||
                    s == "bluetooth.devices" || s == "usage.topapps" ||
                    s == "health.steps_week" || s == "health.steps" ||
                    s.startsWith("rss.") || (s.startsWith("api.") && !s.contains("://") && !s.contains(' '))
            if (!hasFormulaSyntax && !isKnownSource) return
            // Normalize `{{ time.24 }}` -> `{time.24 }}` so mustache whitespace never hides dependencies.
            val norm = MUSTACHE_SPACE_RE.replace(s, "{")
            if (
                norm.contains("df(") ||
                norm.contains("tf(") ||
                norm.contains("dp(") ||
                norm.contains("tz(") ||
                norm.contains("ai(") ||
                norm.contains("countdown(") ||
                norm.contains("since(") ||
                norm.contains("{time.") ||
                norm.contains("{date.") ||
                norm.contains("{year.") ||
                norm.contains("{month.pct") ||
                norm.contains("{day.pct") ||
                norm.contains("{countdown.") ||
                norm.contains("{tz.") ||
                norm.contains("{sun.") ||
                norm.contains("{moon.") ||
                norm.contains("time.hour") ||
                norm.contains("time.min") ||
                norm.contains("time.24") ||
                norm.contains("time.12") ||
                norm.contains("time.sec") ||
                norm.contains("alarm.")
            ) {
                flags = flags or DEP_TIME
            }
            if (norm.contains("ai(") || norm.contains("li(") || norm.contains("{sun.") || norm.contains("{moon.")) {
                flags = flags or DEP_ASTRONOMY
            }
            if (norm.contains("time.sec") || norm.contains("{time.s}") || DF_SECONDS_RE.containsMatchIn(raw)) {
                flags = flags or DEP_TIME or DEP_SECONDS
            }
            if (SI_ALARM_IN_RE.containsMatchIn(s) || CI_IN_RE.containsMatchIn(s)) {
                flags = flags or DEP_TIME
            }
            if (SC_TIME_RE.containsMatchIn(s)) {
                flags = flags or DEP_TIME or DEP_SECONDS
            }
            if (norm.contains("bi(") || norm.contains("{battery.") || norm.contains("battery.") || s == "battery.history") {
                flags = flags or DEP_BATTERY
            }
            if (norm.contains("rm(") || norm.contains("si(") || norm.contains("nc(") || norm.contains("ts(") ||
                norm.contains("{ram.") || norm.contains("{storage.") || norm.contains("{sys.") ||
                norm.contains("{net.") || norm.contains("{device.") ||
                s == "ram.history" || s == "system.ram"
            ) {
                flags = flags or DEP_SYSTEM
            }
            if (SI_GYRO_RE.containsMatchIn(s)) {
                flags = flags or DEP_GYRO
            }
            if (norm.contains("mi(") || norm.contains("{media.") || norm.contains("media.") || norm.contains("bp(")) {
                flags = flags or DEP_MEDIA
            }
            if (MI_AUDIO_RE.containsMatchIn(s)) {
                flags = flags or DEP_MEDIA or DEP_AUDIO_FFT
            }
            if (norm.contains("ni(") || norm.contains("{notif.") || norm.contains("notif.")) {
                flags = flags or DEP_NOTIFS
            }
            if (norm.contains("ci(") || norm.contains("{next_event.") || norm.contains("{events.") || norm.contains("calendar.")) {
                flags = flags or DEP_CALENDAR
            }
            if (norm.contains("wi(") || norm.contains("wf(") || norm.contains("wfh(") || norm.contains("{weather.") || norm.contains("weather.") || norm.contains("forecast.")) {
                flags = flags or DEP_WEATHER
            }
            if (norm.contains("aq(") || norm.contains("{aqi.") || norm.contains("aqi.")) {
                flags = flags or DEP_AQI
            }
            if (norm.contains("st(") || norm.contains("{counter.") || norm.contains("{timer.") || norm.contains("counter.") || norm.contains("timer.")) {
                flags = flags or DEP_STATE
            }
            if (norm.contains("bt(") || s == "bluetooth.devices") {
                flags = flags or DEP_BLUETOOTH or DEP_BATTERY
            }
            if (norm.contains("ut(") || s == "usage.topapps") {
                flags = flags or DEP_USAGE or DEP_SYSTEM
            }
            if (norm.contains("hc(") || s == "health.steps_week" || s == "health.steps") {
                flags = flags or DEP_HEALTH
            }
            if (norm.contains("sc(") || norm.contains("sv(")) {
                flags = flags or DEP_SCENE
                if (SC_AUDIO_RE.containsMatchIn(s)) {
                    flags = flags or DEP_AUDIO_FFT
                }
                if (SC_TAP_RE.containsMatchIn(s)) {
                    flags = flags or DEP_SCENE_TAP
                }
            }
            // {{ scene.* }} and {{ state.* }} mustache shorthand
            if (norm.contains("{scene.") || norm.contains("{{scene.")) {
                flags = flags or DEP_SCENE
            }
            if (norm.contains("{state.") || norm.contains("{{state.")) {
                flags = flags or DEP_STATE
            }
            // API aggregation functions
            if (norm.contains("api_sum(") || norm.contains("api_avg(") || norm.contains("api_min(") ||
                norm.contains("api_max(") || norm.contains("api_join(") || norm.contains("api_find(") ||
                norm.contains("api_count_where(")
            ) {
                flags = flags or DEP_API
            }
            RSS_URL_RE.findAll(raw).forEach { m ->
                val u = m.groupValues[1].trim()
                if (u.startsWith("https://", ignoreCase = true)) {
                    flags = flags or DEP_RSS
                    rssUrls += u
                }
            }
            WG_URL_RE.findAll(raw).forEach { m ->
                val u = m.groupValues[1].trim()
                if (u.startsWith("https://", ignoreCase = true)) {
                    flags = flags or DEP_JSON
                    jsonUrls += u
                }
            }
            API_NAME_RE.findAll(raw).forEach { m ->
                val n = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim().lowercase(java.util.Locale.US)
                if (n.isNotEmpty()) {
                    flags = flags or DEP_API
                    apiNames += n
                    formulaApiNames += n
                }
            }
            // Detect api.<name> shorthand in mustache or api.* data sources (skip plain URLs like https://api.open-meteo.com).
            if (!s.contains("://")) {
                API_SHORTHAND_RE.findAll(raw).forEach { m ->
                    val id = m.groupValues[1].trim().lowercase(java.util.Locale.US)
                    if (id.isNotEmpty()) {
                        flags = flags or DEP_API
                        apiNames += id
                        formulaApiNames += id
                    }
                }
            }
            if (s == "calendar.events") flags = flags or DEP_CALENDAR
            if (s == "weather.daily") flags = flags or DEP_WEATHER
            if (s.startsWith("rss.")) {
                val u = raw.substring(4).trim()
                if (u.startsWith("https://", ignoreCase = true)) {
                    flags = flags or DEP_RSS
                    rssUrls += u
                }
            }
            // Detect rss(gv(feed), ...) / rss(vars.feed, ...) — only the specific globals referenced.
            var rssResolved = false
            var wgResolved = false
            RSS_GV_RE.findAll(raw).forEach { m ->
                val name = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
                val u = globalsMap[name] ?: globalsMap[name.lowercase()]
                if (u != null && u.startsWith("https://", ignoreCase = true)) {
                    flags = flags or DEP_RSS
                    rssUrls += u
                    rssResolved = true
                } else if (u != null) {
                    flags = flags or DEP_RSS
                    rssResolved = true
                }
            }
            WG_GV_RE.findAll(raw).forEach { m ->
                val name = (m.groupValues[1].ifEmpty { m.groupValues[2] }).trim()
                val u = globalsMap[name] ?: globalsMap[name.lowercase()]
                if (u != null && u.startsWith("https://", ignoreCase = true)) {
                    flags = flags or DEP_JSON
                    jsonUrls += u
                    wgResolved = true
                } else if (u != null) {
                    flags = flags or DEP_JSON
                    wgResolved = true
                }
            }
            // Indirect forms: rss(if(c,gv(a),gv(b)),0), rss(vars["feed"],0), rss({{gv(feed)}},0), etc.
            // Only inside genuine $...$ or {{...}} formula spans to avoid dumping globals for plain text.
            if (hasDelimitedFormulaCall(raw, "rss") && !rssResolved) {
                val refs = extractGlobalRefsFromCall(raw, "rss")
                for (name in refs) {
                    val u = globalsMap[name] ?: globalsMap[name.lowercase()]
                    if (u != null && u.startsWith("https://", ignoreCase = true)) {
                        flags = flags or DEP_RSS
                        rssUrls += u
                        rssResolved = true
                    } else if (u != null) {
                        flags = flags or DEP_RSS
                        rssResolved = true
                    }
                }
                // Fall back to all https globals for genuine formulas we cannot statically resolve.
                if (!rssResolved && refs.isEmpty()) {
                    for ((_, value) in globalsMap) {
                        if (value.startsWith("https://", ignoreCase = true)) {
                            flags = flags or DEP_RSS
                            rssUrls += value
                        }
                    }
                }
            }
            if (hasDelimitedFormulaCall(raw, "wg") && !wgResolved) {
                val refs = extractGlobalRefsFromCall(raw, "wg")
                for (name in refs) {
                    val u = globalsMap[name] ?: globalsMap[name.lowercase()]
                    if (u != null && u.startsWith("https://", ignoreCase = true)) {
                        flags = flags or DEP_JSON
                        jsonUrls += u
                        wgResolved = true
                    } else if (u != null) {
                        flags = flags or DEP_JSON
                        wgResolved = true
                    }
                }
                // Fall back to all https globals for genuine formulas we cannot statically resolve.
                if (!wgResolved && refs.isEmpty()) {
                    for ((_, value) in globalsMap) {
                        if (value.startsWith("https://", ignoreCase = true)) {
                            flags = flags or DEP_JSON
                            jsonUrls += value
                        }
                    }
                }
            }
            // Still set the dependency flag when rss(/wg( appears, even if we can't resolve the URL.
            if (RSS_CALL_RE.containsMatchIn(s)) flags = flags or DEP_RSS
            if (WG_CALL_RE.containsMatchIn(s)) flags = flags or DEP_JSON
        }

        fun inspectTouch(touch: dev.vulcanlauncher.alloy.model.TouchAction, depth: Int = 0) {
            if (depth > 3) return
            inspectString(touch.target)
            inspectString(touch.arg)
            inspectString(touch.intentData)
            inspectString(touch.condition)
            for (v in touch.intentExtras.values) inspectString(v)
            if (touch.type == dev.vulcanlauncher.alloy.model.TouchActionType.API_CALL) {
                val n = touch.target.trim().lowercase()
                if (n.isNotEmpty()) {
                    flags = flags or DEP_API
                    apiNames += n
                }
            }
            for (ch in touch.chain) inspectTouch(ch, depth + 1)
        }

        fun inspectImageSource(source: String) {
            inspectString(source)
            val trimmed = source.trim()
            if (trimmed.startsWith("https://", ignoreCase = true)) {
                flags = flags or DEP_REMOTE_IMAGE
                imageUrls += trimmed
            } else if (trimmed.contains('$') || trimmed.contains("{{")) {
                val refs = LinkedHashSet<String>()
                GV_REF_RE.findAll(trimmed).forEach { refs += it.groupValues[1] }
                VARS_DOT_RE.findAll(trimmed).forEach { refs += it.groupValues[1] }
                VARS_BRACKET_RE.findAll(trimmed).forEach { refs += it.groupValues[1] }
                for (name in refs) {
                    val u = globalsMap[name] ?: globalsMap[name.lowercase()]
                    if (u != null && u.trim().startsWith("https://", ignoreCase = true)) {
                        flags = flags or DEP_REMOTE_IMAGE
                        imageUrls += u.trim()
                    }
                }
            }
        }

        inspectTouch(doc.rootTouch)
        // A flow's trigger must refresh the widget when its data changes, like any formula on screen.
        for (f in doc.flows) {
            inspectString(f.on)
            inspectString(f.condition)
            inspectTouch(f.action)
        }

        fun inspectFill(fill: dev.vulcanlauncher.alloy.model.FillSpec) {
            inspectString(fill.color)
            inspectString(fill.endColor)
            inspectString(fill.midColor)
            for (stop in fill.stops) inspectString(stop.color)
        }

        fun inspectStroke(stroke: dev.vulcanlauncher.alloy.model.StrokeSpec) {
            inspectString(stroke.color)
            stroke.fill?.let { inspectFill(it) }
        }

        fun inspectShadow(shadow: dev.vulcanlauncher.alloy.model.ShadowSpec) {
            inspectString(shadow.color)
        }

        fun walk(layer: WidgetLayer) {
            inspectString(layer.transform.xDp)
            inspectString(layer.transform.yDp)
            inspectString(layer.transform.rotationDeg)
            inspectString(layer.transform.rotXDeg)
            inspectString(layer.transform.rotYDeg)
            inspectString(layer.transform.opacity)
            inspectString(layer.transform.visible)
            for (a in layer.transform.animations) {
                if (a.trigger == dev.vulcanlauncher.alloy.model.AnimTrigger.GYRO) flags = flags or DEP_GYRO
                if (a.trigger == dev.vulcanlauncher.alloy.model.AnimTrigger.AUDIO) flags = flags or DEP_AUDIO_FFT or DEP_MEDIA
                if (a.trigger == dev.vulcanlauncher.alloy.model.AnimTrigger.EVENT) flags = flags or DEP_SCENE
                if (a.trigger == dev.vulcanlauncher.alloy.model.AnimTrigger.TIME) {
                    flags = flags or DEP_TIME
                    if (a.globalName.equals("second", ignoreCase = true)) flags = flags or DEP_SECONDS
                }
                if (a.globalName.isNotEmpty()) inspectString(a.globalName)
                // Scan keyframe colors for formula references
                for (kf in a.keyframes) {
                    if (kf.color.isNotEmpty()) inspectString(kf.color)
                }
            }
            inspectTouch(layer.touch)
            when (layer) {
                is WidgetLayer.TextLayer -> {
                    if (layer.liveTimer.isNotBlank()) {
                        flags = flags or DEP_LIVE_TIMER
                        inspectString(layer.liveTimer)
                        inspectString(layer.liveTimerFormat)
                    } else {
                        inspectString(layer.text)
                    }
                    inspectString(layer.color)
                    inspectStroke(layer.stroke)
                    inspectShadow(layer.shadow)
                    for (s in layer.shadows) inspectShadow(s)
                    layer.textFill?.let { inspectFill(it) }
                    layer.decoration?.let { inspectString(it.color) }
                    if (layer.textImage.isNotEmpty()) inspectImageSource(layer.textImage)
                }
                is WidgetLayer.ShapeLayer -> {
                    inspectFill(layer.fill)
                    for (f in layer.fills) inspectFill(f)
                    inspectStroke(layer.stroke)
                    inspectShadow(layer.shadow)
                    for (s in layer.shadows) inspectShadow(s)
                    layer.sideBorders?.let { sb ->
                        sb.top?.let { inspectStroke(it) }
                        sb.right?.let { inspectStroke(it) }
                        sb.bottom?.let { inspectStroke(it) }
                        sb.left?.let { inspectStroke(it) }
                    }
                    inspectStroke(layer.outline)
                    inspectString(layer.startAngleDeg)
                    inspectString(layer.sweepAngleDeg)
                    if (layer.glowColor.isNotEmpty()) inspectString(layer.glowColor)
                }
                is WidgetLayer.ProgressLayer -> {
                    if (layer.kind == dev.vulcanlauncher.alloy.model.ProgressKind.DOTS) {
                        inspectString(layer.dotSeries)
                        for (lbl in layer.dotLabels) inspectString(lbl)
                    } else {
                        inspectString(layer.value)
                        inspectString(layer.min)
                        inspectString(layer.max)
                    }
                    inspectString(layer.fillColor)
                    inspectString(layer.trackColor)
                    inspectString(layer.endFillColor)
                    // Scan multi-value progress fields (activity rings, gauge)
                    for (v in layer.values) inspectString(v)
                    for (c in layer.colors) inspectString(c)
                    for (mv in layer.maxValues) inspectString(mv)
                    if (layer.needleColor.isNotEmpty()) inspectString(layer.needleColor)
                }
                is WidgetLayer.ClockLayer -> {
                    flags = flags or (if (layer.live) DEP_LIVE_CLOCK else DEP_TIME)
                    inspectString(layer.timezone)
                    inspectString(layer.brandLabel)
                    inspectString(layer.dialColor)
                    inspectString(layer.tickColor)
                    inspectString(layer.handColor)
                    inspectString(layer.accentColor)
                }
                is WidgetLayer.ChartLayer -> {
                    inspectString(layer.source)
                    inspectString(layer.strokeColor)
                    inspectString(layer.accentColor)
                    inspectString(layer.minLabel)
                    inspectString(layer.maxLabel)
                    // Scan chart colors, labels, and threshold color for formula references
                    for (c in layer.colors) inspectString(c)
                    for (lbl in layer.labels) inspectString(lbl)
                    if (layer.thresholdColor.isNotEmpty()) inspectString(layer.thresholdColor)
                }
                is WidgetLayer.IconLayer -> {
                    inspectString(layer.icon)
                    inspectString(layer.color)
                }
                is WidgetLayer.ImageLayer -> {
                    inspectImageSource(layer.source)
                    inspectString(layer.tintColor)
                    if (layer.glowColor.isNotEmpty()) inspectString(layer.glowColor)
                }
                is WidgetLayer.KomponentLayer -> {
                    for (g in layer.globals) inspectString(g.value)
                }
                is WidgetLayer.CalendarLayer -> {
                    flags = flags or DEP_TIME or DEP_CALENDAR
                    inspectString(layer.headerFormat)
                    inspectString(layer.textColor)
                    inspectString(layer.mutedColor)
                    inspectString(layer.accentColor)
                    inspectString(layer.todayTextColor)
                    inspectString(layer.weekendColor)
                }
                is WidgetLayer.PathLayer -> {
                    inspectString(layer.pathData)
                    inspectFill(layer.fill)
                    inspectStroke(layer.stroke)
                    inspectShadow(layer.shadow)
                    inspectString(layer.trimStart)
                    inspectString(layer.trimEnd)
                    if (layer.glowColor.isNotEmpty()) inspectString(layer.glowColor)
                }
                is WidgetLayer.RepeatLayer -> {
                    inspectString(layer.source)
                    inspectString(layer.filterExpr)
                    inspectString(layer.sortBy)
                    inspectString(layer.emptyText)
                }
                is WidgetLayer.HeatmapLayer -> {
                    inspectString(layer.source)
                    inspectString(layer.emptyColor)
                    inspectString(layer.accentColor)
                }
                is WidgetLayer.QrLayer -> {
                    inspectString(layer.value)
                    inspectString(layer.fgColor)
                    inspectString(layer.bgColor)
                }
                is WidgetLayer.VisualizerLayer -> {
                    flags = flags or DEP_MEDIA or DEP_AUDIO_FFT
                    inspectFill(layer.fill)
                }
                is WidgetLayer.ShaderLayer -> {
                    shaderLayerCount++
                    if (shaderLayerCount > VWGT_MAX_SHADER_LAYERS) {
                        val msg = "Document exceeds $VWGT_MAX_SHADER_LAYERS GPU shader layer budget — extra shader skipped"
                        if (msg !in warnings) warnings += msg
                    } else if (!ShaderRegistry.isKnown(layer.shader)) {
                        val label = layer.shader.ifBlank { "(empty)" }
                        val msg = "Unknown shader \"$label\" — skipped"
                        if (msg !in warnings) warnings += msg
                    } else {
                        flags = flags or DEP_SHADER
                    }
                    for (c in layer.colors) inspectString(c)
                    inspectString(layer.speed)
                    inspectString(layer.intensity)
                    inspectString(layer.scale)
                }
                is WidgetLayer.ParticleLayer -> {
                    particleLayerCount++
                    if (particleLayerCount > VWGT_MAX_PARTICLE_LAYERS) {
                        val msg = "Document exceeds $VWGT_MAX_PARTICLE_LAYERS particle layer budget — extra particle layer skipped"
                        if (msg !in warnings) warnings += msg
                    }
                    if (layer.audioReact) {
                        flags = flags or DEP_AUDIO_FFT or DEP_MEDIA
                    }
                    if (layer.touchReact != "none") {
                        flags = flags or DEP_SCENE
                    }
                    if (layer.gyroReact) {
                        flags = flags or DEP_GYRO
                    }
                    inspectString(layer.speed)
                    for (c in layer.colors) inspectString(c)
                }
                else -> Unit
            }
            for (child in layer.childrenOf()) walk(child)
        }

        inspectFill(doc.background.fill)
        inspectStroke(doc.background.stroke)
        if (doc.scene.ripple) {
            flags = flags or DEP_SCENE
            inspectString(doc.scene.rippleColor)
        }
        for (g in doc.globals) inspectString(g.value)
        walk(doc.root)
        return DataDependencies(flags, rssUrls, jsonUrls, imageUrls, apiNames, warnings, formulaApiNames)
    }

    /**
     * Returns true iff [fnName]`(...)` appears inside a properly delimited `$...$` or `{{...}}`
     * formula span, preventing plain text containing a currency `$` and literal `rss(` from
     * triggering dynamic global fallback.
     */
    private fun hasDelimitedFormulaCall(raw: String, fnName: String): Boolean {
        val callRe = Regex("""\b${Regex.escape(fnName)}\s*\(""", RegexOption.IGNORE_CASE)
        var pos = 0
        while (pos < raw.length) {
            val start = raw.indexOf('$', pos)
            if (start < 0) break
            val end = raw.indexOf('$', start + 1)
            if (end < 0) break
            val span = raw.substring(start + 1, end)
            val m = callRe.find(span)
            if (m != null && span.indexOf(')', m.range.last + 1) > m.range.last) return true
            pos = end + 1
        }
        pos = 0
        while (pos < raw.length) {
            val start = raw.indexOf("{{", pos)
            if (start < 0) break
            val end = raw.indexOf("}}", start + 2)
            if (end < 0) break
            val span = raw.substring(start + 2, end)
            val m = callRe.find(span)
            if (m != null && span.indexOf(')', m.range.last + 1) > m.range.last) return true
            pos = end + 2
        }
        return false
    }
}
