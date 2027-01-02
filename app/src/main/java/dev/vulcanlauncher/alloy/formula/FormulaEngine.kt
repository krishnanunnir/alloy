package dev.vulcanlauncher.alloy.formula

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.random.Random
import org.json.JSONArray
import org.json.JSONObject

const val FORMULA_MAX_OPS = 2000
const val FORMULA_MAX_DEPTH = 24
const val FORMULA_MAX_SEGMENTS = 48
const val MAX_PARSE_DEPTH = 128

data class EvalResult(val value: String, val error: String? = null)

data class WorldTzInfo(val code: String, val label: String, val tzId: String)

val WORLD_TIMEZONES =
    listOf(
        WorldTzInfo("BLR", "Bengaluru (IST)", "Asia/Kolkata"),
        WorldTzInfo("TYO", "Tokyo (JST)", "Asia/Tokyo"),
        WorldTzInfo("LON", "London (GMT/BST)", "Europe/London"),
        WorldTzInfo("NYC", "New York (ET)", "America/New_York"),
        WorldTzInfo("SF", "San Francisco (PT)", "America/Los_Angeles"),
        WorldTzInfo("BER", "Berlin (CET)", "Europe/Berlin"),
        WorldTzInfo("DXB", "Dubai (GST)", "Asia/Dubai"),
        WorldTzInfo("SIN", "Singapore (SGT)", "Asia/Singapore"),
        WorldTzInfo("SYD", "Sydney (AEST)", "Australia/Sydney"),
        WorldTzInfo("PAR", "Paris (CET)", "Europe/Paris"),
        WorldTzInfo("TOR", "Toronto (ET)", "America/Toronto"),
        WorldTzInfo("SEL", "Seoul (KST)", "Asia/Seoul"),
        WorldTzInfo("UTC", "UTC", "UTC"),
    )

private val TZ_BY_CODE = WORLD_TIMEZONES.associateBy { it.code.uppercase(Locale.US) }
private val TZ_BY_ID = WORLD_TIMEZONES.associateBy { it.tzId }

/**
 * Pure-JVM KWGT-inspired expression & template engine.
 *
 * Supports:
 * - Inline `$...$` expressions (arithmetic, comparisons, boolean logic, lazy `if()`, math/text/color/palette/data fns)
 * - Legacy `{...}` token shorthand for seamless `vulcan-card-1` compatibility
 * - Bounded step & depth budgets (safe against hostile presets, zero reflection/code execution)
 */
object FormulaEngine {
    /** Evaluates a template string containing `$...$` formulas and/or `{...}` tokens. */
    fun evalTemplate(input: String, ctx: FormulaContext): String = evalTemplateInternal(input, ctx, globalDepth = 0)

    internal fun evalTemplateInternal(input: String, ctx: FormulaContext, globalDepth: Int): String {
        if (input.isEmpty()) return ""
        val cal by lazy { Calendar.getInstance().apply { timeInMillis = ctx.nowMs } }
        val sb = StringBuilder(input.length + 16)
        val mustacheLocals = LinkedHashMap<String, Val>()
        val dollarLocals = LinkedHashMap<String, Val>()
        var i = 0
        var mustacheSegs = 0
        var dollarSegs = 0
        var braceSegs = 0
        while (i < input.length) {
            val ch = input[i]
            if (ch == '{' && i + 1 < input.length && input[i + 1] == '{' && mustacheSegs < FORMULA_MAX_SEGMENTS) {
                val end = input.indexOf("}}", i + 2)
                if (end > i + 2) {
                    val rawExpr = input.substring(i + 2, end).trim()
                    sb.append(evalMustacheExpr(rawExpr, ctx, mustacheLocals, globalDepth))
                    mustacheSegs++
                    i = end + 2
                    continue
                }
            } else if (ch == '$' && dollarSegs < FORMULA_MAX_SEGMENTS) {
                if (i + 1 < input.length && input[i + 1] == '$') {
                    sb.append('$')
                    i += 2
                    continue
                }
                val end = findClosingDollar(input, i + 1)
                if (end > i + 1) {
                    val expr = input.substring(i + 1, end)
                    sb.append(evalStandaloneExpr(expr, ctx, dollarLocals, globalDepth).value)
                    dollarSegs++
                    i = end + 1
                    continue
                }
            } else if (ch == '{' && braceSegs < 64) {
                val limit = minOf(input.length - 1, i + 64)
                var end = -1
                var nested = false
                for (j in (i + 1)..limit) {
                    if (input[j] == '{') {
                        nested = true
                        break
                    }
                    if (input[j] == '}') {
                        end = j
                        break
                    }
                }
                if (!nested && end > i + 1) {
                    val token = input.substring(i + 1, end).trim()
                    sb.append(evalLegacyBraceToken(token, cal, ctx))
                    braceSegs++
                    i = end + 1
                    continue
                }
            }
            sb.append(ch)
            i++
        }
        return sb.toString()
    }

    private fun evalMustacheExpr(raw: String, ctx: FormulaContext, locals: MutableMap<String, Val>, globalDepth: Int): String {
        // Split top-level pipes `expr | pipe1 | pipe2` (ignoring `||` or pipes inside quotes/parens).
        val parts = ArrayList<String>()
        val cur = StringBuilder()
        var inQ = false
        var qChar = ' '
        var parens = 0
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (inQ) {
                cur.append(ch)
                if (ch == qChar) inQ = false
            } else if (ch == '"' || ch == '\'') {
                inQ = true; qChar = ch; cur.append(ch)
            } else if (ch == '(') {
                parens++; cur.append(ch)
            } else if (ch == ')') {
                if (parens > 0) parens--; cur.append(ch)
            } else if (ch == '|' && parens == 0 && raw.getOrNull(i + 1) != '|' && raw.getOrNull(i - 1) != '|') {
                parts += cur.toString().trim()
                cur.setLength(0)
            } else {
                cur.append(ch)
            }
            i++
        }
        parts += cur.toString().trim()
        val head = parts.firstOrNull().orEmpty()
        var value =
            when {
                head.startsWith("vars.") -> ctx.globals[head.removePrefix("vars.").trim()] ?: ""
                head.startsWith("scene.") -> {
                    val key = head.removePrefix("scene.").trim()
                    val lower = key.lowercase(Locale.US)
                    ctx.sceneVars[key]
                        ?: ctx.sceneVars[lower]
                        ?: ctx.sceneVars.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.value
                        ?: ctx.scene.vars[key]
                        ?: ctx.scene.vars[lower]
                        ?: ctx.globals[key]
                        ?: ctx.globals[lower]
                        ?: ""
                }
                head.startsWith("state.") -> {
                    val key = head.removePrefix("state.").trim()
                    val lower = key.lowercase(Locale.US)
                    ctx.globals[key] ?: ctx.globals[lower] ?: ""
                }
                head.startsWith("api.") -> {
                    val rest = head.removePrefix("api.")
                    val dot = rest.indexOf('.')
                    if (dot > 0) {
                        val connId = rest.substring(0, dot).trim()
                        val path = rest.substring(dot + 1).trim()
                        val raw = ctx.apiFeeds[connId.lowercase(Locale.US)]
                        if (raw == null) "--" else extractJsonPath(raw, path).ifEmpty { "--" }
                    } else ""
                }
                head.matches(Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)*")) && ctx.globals.containsKey(head) ->
                    ctx.globals[head] ?: ""
                else -> evalStandaloneExpr(head, ctx, locals, globalDepth).value
            }
        for (pIdx in 1 until parts.size) {
            val pipeRaw = parts[pIdx]
            val pipe = pipeRaw.lowercase(Locale.US)
            fun finiteDouble(s: String): Double? = s.toDoubleOrNull()?.takeIf { it.isFinite() }
            value =
                when {
                    pipe == "compact" -> finiteDouble(value)?.let { compactNumber(it) } ?: value
                    pipe == "upper" || pipe == "uppercase" -> value.uppercase(Locale.US)
                    pipe == "lower" || pipe == "lowercase" -> value.lowercase(Locale.US)
                    pipe == "cap" || pipe == "capitalize" -> capitalizeWords(value)
                    pipe == "round" || pipe == "int" -> finiteDouble(value)?.roundToInt()?.toString() ?: value
                    pipe == "floor" -> finiteDouble(value)?.let { floor(it).toLong().toString() } ?: value
                    pipe == "ceil" -> finiteDouble(value)?.let { ceil(it).toLong().toString() } ?: value
                    pipe == "abs" -> finiteDouble(value)?.let { Val.Num(abs(it)).asString() } ?: value
                    pipe == "trim" -> value.trim()
                    pipe == "percent" -> finiteDouble(value)?.let { "${it.roundToInt()}%" } ?: value
                    pipe == "c2f" -> finiteDouble(value)?.let { (it * 9.0 / 5.0 + 32.0).roundToInt().toString() } ?: value
                    pipe == "f2c" -> finiteDouble(value)?.let { ((it - 32.0) * 5.0 / 9.0).roundToInt().toString() } ?: value
                    pipe == "km2mi" -> finiteDouble(value)?.let { Val.Num(kotlin.math.round(it / 1.609344 * 10.0) / 10.0).asString() } ?: value
                    pipe == "mi2km" -> finiteDouble(value)?.let { Val.Num(kotlin.math.round(it * 1.609344 * 10.0) / 10.0).asString() } ?: value
                    pipe == "dur" -> finiteDouble(value)?.let { formatDuration(it.toLong(), "short") } ?: value
                    pipe.startsWith("fixed:") -> {
                        val dec = pipe.removePrefix("fixed:").toIntOrNull()?.coerceIn(0, 6) ?: 2
                        finiteDouble(value)?.let { formatNumber(it, dec, false) } ?: value
                    }
                    pipe.startsWith("pad:") -> {
                        val width = pipe.removePrefix("pad:").toIntOrNull()?.coerceIn(0, 32) ?: 2
                        value.padStart(width, '0')
                    }
                    pipe.startsWith("truncate:") -> {
                        val len = (pipe.removePrefix("truncate:").toIntOrNull() ?: 16).coerceAtLeast(1)
                        if (value.length <= len) value else value.take(len - 1) + "…"
                    }
                    pipe.startsWith("default:") -> {
                        // Preserve original case of the default value (match Web: slice from raw pipe).
                        if (value.isEmpty()) pipeRaw.substring(8) else value
                    }
                    else -> value
                }
        }
        return value
    }

    /** Evaluates a template or standalone formula and reports parse/runtime errors for the Editor's live preview bar. */
    fun evalWithDiagnostics(input: String, ctx: FormulaContext): EvalResult {
        if (input.isEmpty()) return EvalResult("")
        val trimmed = input.trim()
        if (trimmed.contains('$') || trimmed.contains("{{")) {
            val cal by lazy { Calendar.getInstance().apply { timeInMillis = ctx.nowMs } }
            val sb = StringBuilder(input.length + 16)
            val mustacheLocals = LinkedHashMap<String, Val>()
            val dollarLocals = LinkedHashMap<String, Val>()
            var i = 0
            var mustacheSegs = 0
            var dollarSegs = 0
            var braceSegs = 0
            var firstErr: String? = null
            while (i < input.length) {
                val ch = input[i]
                if (ch == '{' && i + 1 < input.length && input[i + 1] == '{' && mustacheSegs < FORMULA_MAX_SEGMENTS) {
                    val end = input.indexOf("}}", i + 2)
                    if (end > i + 2) {
                        val rawExpr = input.substring(i + 2, end).trim()
                        sb.append(evalMustacheExpr(rawExpr, ctx, mustacheLocals, 0))
                        mustacheSegs++
                        i = end + 2
                        continue
                    }
                } else if (ch == '$' && dollarSegs < FORMULA_MAX_SEGMENTS) {
                    if (i + 1 < input.length && input[i + 1] == '$') {
                        sb.append('$')
                        i += 2
                        continue
                    }
                    val end = findClosingDollar(input, i + 1)
                    if (end > i + 1) {
                        val expr = input.substring(i + 1, end)
                        val res = evalStandaloneExpr(expr, ctx, dollarLocals, 0)
                        if (res.error != null && firstErr == null) firstErr = res.error
                        sb.append(res.value)
                        dollarSegs++
                        i = end + 1
                        continue
                    } else if (end == -1) {
                        firstErr = firstErr ?: "Unclosed '$'"
                    }
                } else if (ch == '{' && braceSegs < 64) {
                    val limit = minOf(input.length - 1, i + 64)
                    var end = -1
                    var nested = false
                    for (j in (i + 1)..limit) {
                        if (input[j] == '{') {
                            nested = true
                            break
                        }
                        if (input[j] == '}') {
                            end = j
                            break
                        }
                    }
                    if (!nested && end > i + 1) {
                        val token = input.substring(i + 1, end).trim()
                        sb.append(evalLegacyBraceToken(token, cal, ctx))
                        braceSegs++
                        i = end + 1
                        continue
                    }
                }
                sb.append(ch)
                i++
            }
            return EvalResult(sb.toString(), firstErr)
        }
        return EvalResult(evalTemplate(input, ctx))
    }

    fun evalNumber(input: String, ctx: FormulaContext, fallback: Float = 0f): Float {
        val s = evalTemplate(input, ctx).trim().removeSuffix("%").removeSuffix("°C").removeSuffix("°F").trim()
        return s.toFloatOrNull()?.takeIf { it.isFinite() } ?: fallback
    }

    fun evalBool(input: String, ctx: FormulaContext, fallback: Boolean = true): Boolean {
        val raw = input.trim()
        if (raw.isEmpty()) return fallback
        val s = evalTemplate(raw, ctx).trim().lowercase(Locale.US)
        if (s.isEmpty() || s == "0" || s == "false" || s == "no" || s == "off" || s == "never" || s == "0.0") return false
        return true
    }

    fun evalColorInt(input: String, ctx: FormulaContext, fallback: Int): Int {
        val s = evalTemplate(input, ctx).trim()
        return parseHexColor(s) ?: fallback
    }

    private val RGBA_RE = Regex("""rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)(?:\s*,\s*([0-9.]+))?\s*\)""", RegexOption.IGNORE_CASE)

    fun parseHexColor(raw: String?): Int? {
        val s = raw?.trim() ?: return null
        if (s.startsWith("rgb", ignoreCase = true)) {
            val m = RGBA_RE.matchEntire(s) ?: return null
            val r = m.groupValues[1].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val g = m.groupValues[2].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val b = m.groupValues[3].toIntOrNull()?.coerceIn(0, 255) ?: return null
            val aFloat = m.groupValues[4].takeIf { it.isNotEmpty() }?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
            val a = (aFloat * 255f).roundToInt().coerceIn(0, 255)
            return (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        if (!s.startsWith("#")) return null
        val hex = s.substring(1)
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return when (hex.length) {
            6 -> hex.toIntOrNull(16)?.let { (0xFF shl 24) or (it and 0x00FFFFFF) }
            8 -> hex.toLongOrNull(16)?.toInt()
            3 -> {
                val r = hex[0].digitToIntOrNull(16) ?: return null
                val g = hex[1].digitToIntOrNull(16) ?: return null
                val b = hex[2].digitToIntOrNull(16) ?: return null
                (0xFF shl 24) or ((r * 17) shl 16) or ((g * 17) shl 8) or (b * 17)
            }
            else -> null
        }
    }

    fun formatHexColor(argb: Int): String {
        val a = (argb ushr 24) and 0xFF
        val rgb = argb and 0x00FFFFFF
        return if (a == 0xFF) String.format(Locale.US, "#%06X", rgb)
        else String.format(Locale.US, "#%08X", argb)
    }

    private fun findClosingDollar(s: String, start: Int): Int {
        var inQuote = '\u0000'
        var i = start
        while (i < s.length) {
            val ch = s[i]
            if (inQuote != '\u0000') {
                if (ch == '\\' && i + 1 < s.length) {
                    i += 2
                    continue
                }
                if (ch == inQuote) inQuote = '\u0000'
            } else {
                if (ch == '"' || ch == '\'') inQuote = ch
                else if (ch == '$') return i
            }
            i++
        }
        return -1
    }

    fun evalStandaloneExpr(expr: String, ctx: FormulaContext): EvalResult =
        evalStandaloneExpr(expr, ctx, LinkedHashMap(), 0)

    private fun evalStandaloneExpr(
        expr: String,
        ctx: FormulaContext,
        localVars: MutableMap<String, Val>,
        globalDepth: Int,
    ): EvalResult {
        return try {
            val tokens = Lexer(expr).tokenize()
            if (tokens.isEmpty()) return EvalResult("")
            val parser = Parser(tokens)
            val ast = parser.parseExpression()
            if (!parser.isAtEnd()) {
                return EvalResult("", "Unexpected token '${parser.peek().text}'")
            }
            val evaluator = Evaluator(ctx, localVars, globalDepth)
            val value = evaluator.eval(ast, 0)
            EvalResult(value.asString())
        } catch (e: FormulaException) {
            EvalResult("", e.message ?: "Formula error")
        } catch (e: IllegalArgumentException) {
            EvalResult("", e.message ?: "Invalid argument")
        } catch (e: ArithmeticException) {
            EvalResult("", e.message ?: "Arithmetic error")
        } catch (e: StackOverflowError) {
            EvalResult("", "Expression too complex")
        }
    }

    // -------------------------------------------------------------------------
    // Legacy `{token}` shorthand compatibility (for vulcan-card-1 imports)
    // -------------------------------------------------------------------------

    private fun expandBraceTokens(input: String, ctx: FormulaContext, depth: Int = 0): String {
        if (depth >= 6) return input
        val sb = StringBuilder(input.length + 16)
        val cal = java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply { timeInMillis = ctx.nowMs }
        var i = 0
        var count = 0
        while (i < input.length) {
            if (input[i] == '{' && count < 64) {
                val limit = minOf(input.length - 1, i + 64)
                var end = -1
                var nested = false
                for (j in (i + 1)..limit) {
                    if (input[j] == '{') {
                        nested = true
                        break
                    }
                    if (input[j] == '}') {
                        end = j
                        break
                    }
                }
                if (!nested && end > i + 1) {
                    val token = input.substring(i + 1, end).trim()
                    sb.append(evalLegacyBraceToken(token, cal, ctx, depth))
                    count++
                    i = end + 1
                    continue
                }
            }
            sb.append(input[i])
            i++
        }
        return sb.toString()
    }

    private fun evalLegacyBraceToken(expr: String, cal: Calendar, ctx: FormulaContext, depth: Int = 0): String {
        if (expr.startsWith("param.")) {
            val k = expr.removePrefix("param.")
            val raw = ctx.globals[k] ?: ctx.globals[k.lowercase(Locale.US)].orEmpty()
            return if (raw.contains('{') && depth < 5) expandBraceTokens(raw, ctx, depth + 1) else raw
        }
        val year = cal.get(Calendar.YEAR)
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
        val monthIdx = cal.get(Calendar.MONTH)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val hour24 = cal.get(Calendar.HOUR_OF_DAY)
        val minute = cal.get(Calendar.MINUTE)
        val dayFrac = (hour24 * 60 + minute) / 1440.0
        val yearPct = (((dayOfYear - 1 + dayFrac) / daysInYear) * 100.0).coerceIn(0.0, 100.0)
        val use24h = ctx.globals["use24h"]?.lowercase(Locale.US) != "false"
        val useF = ctx.globals["fahrenheit"]?.lowercase(Locale.US) == "true"

        return when {
            expr == "date.year" -> year.toString()
            expr == "date.quarter" -> ((monthIdx / 3) + 1).toString()
            expr == "date.month" -> (monthIdx + 1).toString()
            expr == "date.month_short" -> SimpleDateFormat("MMM", Locale.US).format(cal.time).uppercase(Locale.US)
            expr == "date.month_name" -> SimpleDateFormat("MMMM", Locale.US).format(cal.time)
            expr == "date.day" -> day.toString()
            expr == "date.weekday_short" -> SimpleDateFormat("EEE", Locale.US).format(cal.time).uppercase(Locale.US)
            expr == "date.weekday" -> SimpleDateFormat("EEEE", Locale.US).format(cal.time)
            expr == "date.iso" -> SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
            expr == "date.week" -> cal.get(Calendar.WEEK_OF_YEAR).toString()
            expr == "date.weeks_in_year" -> cal.getActualMaximum(Calendar.WEEK_OF_YEAR).coerceAtLeast(52).toString()
            expr == "time.hour24" -> hour24.toString()
            expr == "time.minute" -> minute.toString()
            expr == "time.24h" -> String.format(Locale.US, "%02d:%02d", hour24, minute)
            expr == "time.12h" -> {
                val h = cal.get(Calendar.HOUR).let { if (it == 0) 12 else it }
                String.format(Locale.US, "%d:%02d", h, minute)
            }
            expr == "time.ampm" -> if (cal.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
            expr == "year.day" -> dayOfYear.toString()
            expr == "year.days" -> daysInYear.toString()
            expr == "year.days_left" -> (daysInYear - dayOfYear).coerceAtLeast(0).toString()
            expr == "year.pct" -> yearPct.roundToInt().toString()
            expr == "year.pct1" -> String.format(Locale.US, "%.1f", yearPct)
            expr == "month.pct" -> (((day - 1 + dayFrac) / daysInMonth) * 100.0).roundToInt().coerceIn(0, 100).toString()
            expr == "day.pct" -> (dayFrac * 100.0).roundToInt().coerceIn(0, 100).toString()
            expr == "battery.pct" -> ctx.batteryPct.toString()
            expr == "battery.charging_bolt" -> if (ctx.batteryCharging) "⚡ " else ""
            expr == "battery.temp" ->
                if (useF) String.format(Locale.US, "%.1f°F", ctx.batteryTempC * 9f / 5f + 32f)
                else String.format(Locale.US, "%.1f°C", ctx.batteryTempC)
            expr == "battery.watts" -> String.format(Locale.US, "%.1fW", ctx.batteryWatts)
            expr == "battery.current" -> "${ctx.batteryCurrentMa}mA"
            expr == "battery.eta" -> formatEtaMin(ctx.batteryChargeEtaMin)
            expr == "battery.fast" -> if (ctx.batteryCharging && ctx.batteryWatts >= 12f) "Fast" else if (ctx.batteryCharging) "Charging" else ""
            expr == "sys.dark" -> if (ctx.darkMode) "1" else "0"
            expr == "sys.torch" -> if (ctx.torchOn) "1" else "0"
            expr == "net.type" ->
                when {
                    ctx.network.airplaneMode -> "Airplane"
                    ctx.wifiConnected -> "Wi-Fi"
                    ctx.network.mobileConnected -> ctx.network.mobileType.ifEmpty { "Mobile" }
                    else -> "Offline"
                }
            expr == "alarm.next" ->
                if (ctx.nextAlarmMs > 0L) SimpleDateFormat("EEE HH:mm", Locale.US).format(Date(ctx.nextAlarmMs)) else ""
            expr == "time.sec" || expr == "time.s" -> String.format(Locale.US, "%02d", cal.get(Calendar.SECOND))
            expr == "battery.tone" ->
                when {
                    ctx.batteryPct <= 20 && !ctx.batteryCharging -> "warn"
                    ctx.batteryCharging || ctx.batteryFull -> "ok"
                    else -> "accent"
                }
            expr == "ram.pct" -> ctx.ramPct.toString()
            expr == "ram.used_gb" -> String.format(Locale.US, "%.1f", ctx.ramUsedGb)
            expr == "ram.total_gb" -> String.format(Locale.US, "%.1f", ctx.ramTotalGb)
            expr == "storage.free_gb" -> String.format(Locale.US, "%.1f", ctx.storageFreeGb)
            expr == "storage.pct" -> ctx.storagePct.toString()
            expr == "device.uptime" -> ctx.uptimeShort
            expr == "media.title" -> ctx.mediaTitle
            expr == "media.artist" -> ctx.mediaArtist
            expr == "media.playing" -> ctx.mediaPlaying.toString()
            expr == "notif.count" -> ctx.notifCount.toString()
            expr.startsWith("tz.") -> evalTzLegacy(expr.removePrefix("tz."), ctx.nowMs, use24h, ctx.globals)
            expr.startsWith("counter.") -> evalCounterLegacy(expr.removePrefix("counter."), ctx)
            expr.startsWith("timer.") -> evalTimerLegacy(expr.removePrefix("timer."), ctx)
            expr.startsWith("countdown.") -> evalCountdownLegacy(expr.removePrefix("countdown."), ctx)
            else -> ""
        }
    }

    internal fun formatEtaMin(mins: Int): String {
        if (mins <= 0) return ""
        val h = mins / 60
        val m = mins % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    internal fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "--"
        return when {
            bytes >= 1_000_000_000L -> {
                val tenths = floor(bytes / 100_000_000.0 + 0.5).toLong()
                val whole = tenths / 10L
                val frac = tenths % 10L
                if (frac == 0L) "$whole GB" else "$whole.$frac GB"
            }
            bytes >= 1_000_000L -> {
                val tenths = floor(bytes / 100_000.0 + 0.5).toLong()
                val whole = tenths / 10L
                val frac = tenths % 10L
                if (frac == 0L) "$whole MB" else "$whole.$frac MB"
            }
            bytes >= 1_000L -> "${floor(bytes / 1_000.0 + 0.5).toLong()} KB"
            else -> "$bytes B"
        }
    }

    private fun evalTzLegacy(rest: String, nowMs: Long, use24h: Boolean, globals: Map<String, String>): String {
        val dot = rest.lastIndexOf('.')
        if (dot <= 0) return ""
        val zoneRaw = rest.substring(0, dot)
        val field = rest.substring(dot + 1).lowercase(Locale.US)
        val zoneSpec = if (zoneRaw.startsWith("@")) globals[zoneRaw.removePrefix("@")].orEmpty() else zoneRaw
        val preset = TZ_BY_CODE[zoneSpec.uppercase(Locale.US)] ?: TZ_BY_ID[zoneSpec]
        val tz = TimeZone.getTimeZone(preset?.tzId ?: zoneSpec.ifEmpty { "UTC" })
        val c = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val min = c.get(Calendar.MINUTE)
        return when (field) {
            "code" -> preset?.code ?: tz.id.substringAfterLast('/').take(3).uppercase(Locale.US)
            "24h" -> String.format(Locale.US, "%02d:%02d", h24, min)
            "time" ->
                if (use24h) String.format(Locale.US, "%02d:%02d", h24, min)
                else String.format(Locale.US, "%d:%02d", c.get(Calendar.HOUR).let { if (it == 0) 12 else it }, min)
            "symbol" -> if (h24 in 6..18) "sun" else "moon"
            else -> ""
        }
    }

    private fun evalCounterLegacy(rest: String, ctx: FormulaContext): String {
        val dot = rest.lastIndexOf('.')
        if (dot <= 0) return ""
        val key = rest.substring(0, dot).lowercase(Locale.US)
        val field = rest.substring(dot + 1)
        val v = ctx.counters[key] ?: 0
        return when {
            field == "value" -> v.toString()
            field == "streak" -> (ctx.counterStreaks[key] ?: 0).toString()
            field.startsWith("pct:") -> {
                val gSpec = field.substringAfter(':')
                val goal = (if (gSpec.startsWith("@")) ctx.globals[gSpec.removePrefix("@")] else gSpec)?.toIntOrNull()
                    ?.takeIf { it > 0 } ?: return "0"
                ((v * 100.0) / goal).roundToInt().coerceIn(0, 100).toString()
            }
            else -> ""
        }
    }

    private fun evalTimerLegacy(rest: String, ctx: FormulaContext): String {
        val dot = rest.lastIndexOf('.')
        if (dot <= 0) return ""
        val key = rest.substring(0, dot).lowercase(Locale.US)
        val field = rest.substring(dot + 1).lowercase(Locale.US)
        return evalTimerField(key, field, ctx)
    }

    private fun evalCountdownLegacy(rest: String, ctx: FormulaContext): String {
        val dot = rest.lastIndexOf('.')
        if (dot <= 0) return ""
        val dSpec = rest.substring(0, dot)
        val field = rest.substring(dot + 1).lowercase(Locale.US)
        val dateStr = if (dSpec.startsWith("@")) ctx.globals[dSpec.removePrefix("@")].orEmpty() else dSpec
        val days = daysUntilIso(dateStr, ctx.nowMs) ?: return ""
        return when (field) {
            "days" -> days.toString()
            else -> ""
        }
    }
}

private class FormulaException(message: String) : RuntimeException(message)

private enum class TokType {
    NUMBER,
    STRING,
    IDENT,
    LPAREN,
    RPAREN,
    COMMA,
    PLUS,
    MINUS,
    STAR,
    SLASH,
    PERCENT,
    CARET,
    EQ,
    NEQ,
    LT,
    LTE,
    GT,
    GTE,
    AND,
    OR,
    BANG,
    EOF,
}

private data class Tok(val type: TokType, val text: String)

private class Lexer(private val s: String) {
    private var i = 0

    fun tokenize(): List<Tok> {
        val out = ArrayList<Tok>(16)
        while (i < s.length) {
            val ch = s[i]
            if (ch.isWhitespace()) {
                i++
                continue
            }
            when (ch) {
                '(' -> {
                    out += Tok(TokType.LPAREN, "(")
                    i++
                }
                ')' -> {
                    out += Tok(TokType.RPAREN, ")")
                    i++
                }
                ',' -> {
                    out += Tok(TokType.COMMA, ",")
                    i++
                }
                '+' -> {
                    out += Tok(TokType.PLUS, "+")
                    i++
                }
                '-' -> {
                    out += Tok(TokType.MINUS, "-")
                    i++
                }
                '*' -> {
                    out += Tok(TokType.STAR, "*")
                    i++
                }
                '/' -> {
                    out += Tok(TokType.SLASH, "/")
                    i++
                }
                '%' -> {
                    out += Tok(TokType.PERCENT, "%")
                    i++
                }
                '^' -> {
                    out += Tok(TokType.CARET, "^")
                    i++
                }
                '=' -> {
                    if (peek(1) == '=') {
                        out += Tok(TokType.EQ, "==")
                        i += 2
                    } else {
                        out += Tok(TokType.EQ, "=")
                        i++
                    }
                }
                '!' -> {
                    if (peek(1) == '=') {
                        out += Tok(TokType.NEQ, "!=")
                        i += 2
                    } else {
                        out += Tok(TokType.BANG, "!")
                        i++
                    }
                }
                '<' -> {
                    if (peek(1) == '=') {
                        out += Tok(TokType.LTE, "<=")
                        i += 2
                    } else {
                        out += Tok(TokType.LT, "<")
                        i++
                    }
                }
                '>' -> {
                    if (peek(1) == '=') {
                        out += Tok(TokType.GTE, ">=")
                        i += 2
                    } else {
                        out += Tok(TokType.GT, ">")
                        i++
                    }
                }
                '&' -> {
                    if (peek(1) == '&') i += 2 else i++
                    out += Tok(TokType.AND, "&&")
                }
                '|' -> {
                    if (peek(1) == '|') i += 2 else i++
                    out += Tok(TokType.OR, "||")
                }
                '"', '\'' -> out += readString(ch)
                '#' -> out += readHexLiteral()
                in '0'..'9' -> out += readNumber()
                else -> {
                    if (ch.isLetter() || ch == '_') {
                        out += readIdent()
                    } else {
                        throw FormulaException("Unexpected character '$ch'")
                    }
                }
            }
        }
        return out
    }

    private fun peek(offset: Int): Char = if (i + offset < s.length) s[i + offset] else '\u0000'

    private fun readString(quote: Char): Tok {
        i++
        val sb = StringBuilder()
        while (i < s.length && s[i] != quote) {
            if (s[i] == '\\' && i + 1 < s.length) {
                i++
                sb.append(
                    when (s[i]) {
                        'n' -> '\n'
                        't' -> '\t'
                        else -> s[i]
                    },
                )
            } else {
                sb.append(s[i])
            }
            i++
        }
        if (i >= s.length) throw FormulaException("Unterminated string")
        i++
        return Tok(TokType.STRING, sb.toString())
    }

    private fun readHexLiteral(): Tok {
        val start = i
        i++
        while (i < s.length && (s[i] in '0'..'9' || s[i] in 'a'..'f' || s[i] in 'A'..'F')) i++
        return Tok(TokType.STRING, s.substring(start, i))
    }

    private fun readNumber(): Tok {
        val start = i
        while (i < s.length && s[i] in '0'..'9') i++
        if (i < s.length && s[i] == '.' && peek(1) in '0'..'9') {
            i++
            while (i < s.length && s[i] in '0'..'9') i++
        }
        return Tok(TokType.NUMBER, s.substring(start, i))
    }

    private fun readIdent(): Tok {
        val start = i
        // Allow ':' and '.' inside bare identifiers so KWGT-style df(HH:mm) and bi(level) work unquoted!
        while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_' || s[i] == ':' || s[i] == '.')) i++
        return Tok(TokType.IDENT, s.substring(start, i))
    }
}

private sealed class Expr {
    data class NumLit(val v: Double) : Expr()

    data class StrLit(val v: String) : Expr()

    data class Ident(val name: String) : Expr()

    data class Unary(val op: TokType, val right: Expr) : Expr()

    data class Binary(val left: Expr, val op: TokType, val right: Expr) : Expr()

    data class Call(val name: String, val args: List<Expr>) : Expr()
}

private class Parser(private val toks: List<Tok>) {
    private var pos = 0
    private var depth = 0

    fun isAtEnd(): Boolean = pos >= toks.size

    fun peek(): Tok = if (pos < toks.size) toks[pos] else Tok(TokType.EOF, "")

    private fun advance(): Tok = if (pos < toks.size) toks[pos++] else Tok(TokType.EOF, "")

    private fun match(vararg types: TokType): Tok? {
        if (peek().type in types) return advance()
        return null
    }

    private inline fun <T> withDepth(block: () -> T): T {
        if (++depth > MAX_PARSE_DEPTH) throw FormulaException("Expression too deeply nested")
        try {
            return block()
        } finally {
            depth--
        }
    }

    fun parseExpression(): Expr = parseOr()

    private fun parseOr(): Expr {
        var left = parseAnd()
        while (match(TokType.OR) != null) {
            left = Expr.Binary(left, TokType.OR, parseAnd())
        }
        return left
    }

    private fun parseAnd(): Expr {
        var left = parseEquality()
        while (match(TokType.AND) != null) {
            left = Expr.Binary(left, TokType.AND, parseEquality())
        }
        return left
    }

    private fun parseEquality(): Expr {
        var left = parseComparison()
        while (true) {
            val op = match(TokType.EQ, TokType.NEQ) ?: break
            left = Expr.Binary(left, op.type, parseComparison())
        }
        return left
    }

    private fun parseComparison(): Expr {
        var left = parseAdditive()
        while (true) {
            val op = match(TokType.LT, TokType.LTE, TokType.GT, TokType.GTE) ?: break
            left = Expr.Binary(left, op.type, parseAdditive())
        }
        return left
    }

    private fun parseAdditive(): Expr {
        var left = parseMultiplicative()
        while (true) {
            val op = match(TokType.PLUS, TokType.MINUS) ?: break
            left = Expr.Binary(left, op.type, parseMultiplicative())
        }
        return left
    }

    private fun parseMultiplicative(): Expr {
        var left = parsePower()
        while (true) {
            val op = match(TokType.STAR, TokType.SLASH, TokType.PERCENT) ?: break
            left = Expr.Binary(left, op.type, parsePower())
        }
        return left
    }

    private fun parsePower(): Expr {
        var left = parseUnary()
        if (match(TokType.CARET) != null) {
            // Right-associative: recurse with depth guard.
            left = Expr.Binary(left, TokType.CARET, withDepth { parsePower() })
        }
        return left
    }

    private fun parseUnary(): Expr {
        val op = match(TokType.MINUS, TokType.BANG)
        if (op != null) return Expr.Unary(op.type, withDepth { parseUnary() })
        return parsePrimary()
    }

    private fun parsePrimary(): Expr {
        val tok = advance()
        return when (tok.type) {
            TokType.NUMBER -> Expr.NumLit(tok.text.toDoubleOrNull() ?: 0.0)
            TokType.STRING -> Expr.StrLit(tok.text)
            TokType.IDENT -> {
                if (match(TokType.LPAREN) != null) {
                    val args = ArrayList<Expr>()
                    if (peek().type != TokType.RPAREN) {
                        do {
                            args += withDepth { parseExpression() }
                        } while (match(TokType.COMMA) != null)
                    }
                    if (match(TokType.RPAREN) == null) throw FormulaException("Expected ')' after ${tok.text}(")
                    Expr.Call(tok.text.lowercase(Locale.US), args)
                } else {
                    Expr.Ident(tok.text)
                }
            }
            TokType.LPAREN -> {
                val inner = withDepth { parseExpression() }
                if (match(TokType.RPAREN) == null) throw FormulaException("Expected ')'")
                inner
            }
            else -> throw FormulaException("Unexpected '${tok.text}'")
        }
    }
}

private sealed class Val {
    data class Num(val v: Double) : Val()

    data class Str(val v: String) : Val()

    fun asDouble(): Double =
        when (this) {
            is Num -> if (v.isFinite()) v else 0.0
            is Str -> v.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
        }

    fun isNumeric(): Boolean =
        when (this) {
            is Num -> true
            is Str -> v.trim().toDoubleOrNull()?.isFinite() == true
        }

    fun asBool(): Boolean =
        when (this) {
            is Num -> v != 0.0 && v.isFinite()
            is Str -> {
                val s = v.trim().lowercase(Locale.US)
                s.isNotEmpty() && s != "0" && s != "false" && s != "no" && s != "off" && s != "never"
            }
        }

    fun asString(): String =
        when (this) {
            is Str -> v
            is Num -> {
                if (!v.isFinite()) "0"
                else if (v == floor(v) && abs(v) < 1e12) v.toLong().toString()
                else String.format(Locale.US, "%.2f", v).trimEnd('0').trimEnd('.')
            }
        }
}

private class Evaluator(
    private val ctx: FormulaContext,
    private val localVars: MutableMap<String, Val> = LinkedHashMap(),
    private val globalDepth: Int = 0,
) {
    private var ops = 0
    private val astroCache: AstronomySnapshot by lazy {
        AstronomyCalculator.compute(ctx.nowMs, ctx.location.lat, ctx.location.lon)
    }

    private fun tick(depth: Int) {
        if (depth > FORMULA_MAX_DEPTH) throw FormulaException("Formula too deep")
        if (++ops > FORMULA_MAX_OPS) throw FormulaException("Formula op limit reached")
    }

    fun eval(e: Expr, depth: Int): Val {
        tick(depth)
        return when (e) {
            is Expr.NumLit -> Val.Num(e.v)
            is Expr.StrLit -> Val.Str(e.v)
            is Expr.Ident -> {
                val lv = localVars[e.name]
                if (lv != null) lv
                else when (e.name.lowercase(Locale.US)) {
                    "true" -> Val.Num(1.0)
                    "false" -> Val.Num(0.0)
                    else -> Val.Str(e.name)
                }
            }
            is Expr.Unary -> {
                val r = eval(e.right, depth + 1)
                when (e.op) {
                    TokType.MINUS -> Val.Num(-r.asDouble())
                    TokType.BANG -> Val.Num(if (r.asBool()) 0.0 else 1.0)
                    else -> r
                }
            }
            is Expr.Binary -> evalBinary(e, depth + 1)
            is Expr.Call -> evalCall(e, depth + 1)
        }
    }

    private fun evalBinary(e: Expr.Binary, depth: Int): Val {
        if (e.op == TokType.AND) {
            val l = eval(e.left, depth)
            return if (!l.asBool()) Val.Num(0.0) else Val.Num(if (eval(e.right, depth).asBool()) 1.0 else 0.0)
        }
        if (e.op == TokType.OR) {
            val l = eval(e.left, depth)
            return if (l.asBool()) Val.Num(1.0) else Val.Num(if (eval(e.right, depth).asBool()) 1.0 else 0.0)
        }
        val l = eval(e.left, depth)
        val r = eval(e.right, depth)
        return when (e.op) {
            TokType.PLUS ->
                if (l.isNumeric() && r.isNumeric()) Val.Num(l.asDouble() + r.asDouble())
                else Val.Str(l.asString() + r.asString())
            TokType.MINUS -> Val.Num(l.asDouble() - r.asDouble())
            TokType.STAR -> Val.Num(l.asDouble() * r.asDouble())
            TokType.SLASH -> {
                val den = r.asDouble()
                Val.Num(if (abs(den) < 1e-12) 0.0 else l.asDouble() / den)
            }
            TokType.PERCENT -> {
                val den = r.asDouble()
                Val.Num(if (abs(den) < 1e-12) 0.0 else l.asDouble() % den)
            }
            TokType.CARET -> Val.Num(l.asDouble().pow(r.asDouble()))
            TokType.EQ -> Val.Num(if (valsEqual(l, r)) 1.0 else 0.0)
            TokType.NEQ -> Val.Num(if (!valsEqual(l, r)) 1.0 else 0.0)
            TokType.LT -> Val.Num(if (l.asDouble() < r.asDouble()) 1.0 else 0.0)
            TokType.LTE -> Val.Num(if (l.asDouble() <= r.asDouble()) 1.0 else 0.0)
            TokType.GT -> Val.Num(if (l.asDouble() > r.asDouble()) 1.0 else 0.0)
            TokType.GTE -> Val.Num(if (l.asDouble() >= r.asDouble()) 1.0 else 0.0)
            else -> Val.Str("")
        }
    }

    private fun valsEqual(l: Val, r: Val): Boolean =
        if (l.isNumeric() && r.isNumeric()) abs(l.asDouble() - r.asDouble()) < 1e-9
        else l.asString().equals(r.asString(), ignoreCase = true)

    private fun evalCall(c: Expr.Call, depth: Int): Val {
        // Lazy multi-branch if(c1, v1, [c2, v2, ...], elseVal)
        if (c.name == "if") {
            var idx = 0
            while (idx + 1 < c.args.size) {
                val cond = eval(c.args[idx], depth)
                if (cond.asBool()) return eval(c.args[idx + 1], depth)
                idx += 2
            }
            return if (idx < c.args.size) eval(c.args[idx], depth) else Val.Str("")
        }
        // KWGT for-loop: fl(init, stop, incExpr, bodyExpr[, sep]) — bounded to 64 iterations
        if (c.name == "fl") {
            return evalForLoop(c.args, depth)
        }
        // Local variables: lv(name, value) sets and returns ""; lv(name) reads (keep Ident arg as var name!)
        if (c.name == "lv") {
            val first = c.args.getOrNull(0) ?: return Val.Str("")
            val k = (first as? Expr.Ident)?.name ?: eval(first, depth).asString()
            return if (c.args.size >= 2) {
                localVars[k] = eval(c.args[1], depth)
                Val.Str("")
            } else {
                localVars[k] ?: Val.Str("")
            }
        }

        val args = c.args.map { eval(it, depth) }
        fun str(i: Int, def: String = ""): String = args.getOrNull(i)?.asString() ?: def
        fun num(i: Int, def: Double = 0.0): Double = args.getOrNull(i)?.asDouble() ?: def

        return when (c.name) {
            // Globals (supports formula-backed globals up to depth 3, matching KWGT!)
            "gv" -> {
                val key = str(0)
                val raw = ctx.globals[key] ?: ctx.globals[key.lowercase(Locale.US)] ?: str(1)
                if (globalDepth < 3 && (raw.contains('$') || raw.contains('{'))) {
                    Val.Str(FormulaEngine.evalTemplateInternal(raw, ctx, globalDepth + 1))
                } else {
                    Val.Str(raw)
                }
            }
            // Date / Time (with KWGT date math a1d/r2h/a1M + custom KWGT tokens S/o/f/e)
            "df" -> evalDateFormat(str(0, "HH:mm"), str(1))
            "tf" -> evalTimeRelative(str(0), str(1))
            "dp" -> evalDateProgress(str(0).lowercase(Locale.US))
            "tz" -> evalTzFn(str(0), str(1, "time"))
            "countdown" -> Val.Num((daysUntilIso(str(0), ctx.nowMs) ?: 0).toDouble())
            "since" -> Val.Num((daysSinceIso(str(0), ctx.nowMs) ?: 0).toDouble())
            // Astronomy (100% offline NOAA solar & lunar math — KWGT $ai()$)
            "ai" -> evalAstronomyFn(str(0).lowercase(Locale.US))
            // Air Quality (Open-Meteo — KWGT $aq()$)
            "aq" -> evalAirQualityFn(str(0).lowercase(Locale.US))
            // Connectivity / Network (KWGT $nc()$)
            "nc" -> evalNetworkFn(str(0).lowercase(Locale.US))
            // Traffic Stats / Data Usage (KWGT $ts()$)
            "ts" -> evalTrafficFn(str(0).lowercase(Locale.US))
            // Location (KWGT $li()$)
            "li" -> evalLocationFn(str(0).lowercase(Locale.US))
            // Tasker / MacroDroid / Termux external variable bridge (KWGT $br(tasker, var)$)
            "br" -> {
                val src = str(0, "tasker").lowercase(Locale.US)
                val key = str(1)
                Val.Str(ctx.externalVars["$src:$key"] ?: ctx.externalVars["$src:${key.lowercase(Locale.US)}"] ?: str(2))
            }
            // Battery
            "bi" -> evalBatteryFn(str(0).lowercase(Locale.US))
            // Connected Bluetooth accessories ($bt(count|name|bat|level|type|summary, [idx])$)
            "bt" -> evalBluetoothFn(str(0).lowercase(Locale.US), num(1, 0.0).toInt())
            // Digital Wellbeing / Screen Time ($ut(total|mins|hours|pickups|app|app_mins|app_time|app_pct, [idx])$)
            "ut" -> evalUsageFn(str(0).lowercase(Locale.US), num(1, 0.0).toInt())
            // Health & Activity ($hc(steps|goal|pct|hr|sleep|sleep_min|cal)$)
            "hc" -> evalHealthFn(str(0).lowercase(Locale.US))
            // System / RAM / Storage
            "rm" -> evalSystemFn(str(0).lowercase(Locale.US))
            // Device / Material You / Alarm
            "si" -> evalDeviceFn(str(0).lowercase(Locale.US))
            // Shared Cross-Surface Scene Bus ($sc(tap_age|tap_x|tap_y|tap_has_pos|tap_widget|tapped|audio|wall_primary|wall_secondary|wall_tertiary|accent|wp_active|event|event_payload|event_age|var)$)
            "sc" -> evalSceneFn(str(0).lowercase(Locale.US), str(1))
            // Shared scene variables ($sv(name[, fallback])$)
            "sv" -> {
                val name = str(0)
                val fallback = str(1)
                val lower = name.lowercase(Locale.US)
                Val.Str(
                    ctx.sceneVars[name]
                        ?: ctx.sceneVars[lower]
                        ?: ctx.sceneVars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                        ?: ctx.scene.vars[name]
                        ?: ctx.scene.vars[lower]
                        ?: ctx.scene.vars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                        ?: fallback,
                )
            }
            // Media
            "mi" -> evalMediaFn(str(0).lowercase(Locale.US), num(1, 0.0).toInt())
            // Notifications
            "ni" -> evalNotifFn(str(0).lowercase(Locale.US), str(1))
            // Calendar
            "ci" -> evalCalendarFn(str(0).lowercase(Locale.US), num(1, 0.0).toInt())
            // Local persistent counters & timers
            "st" -> evalStateFn(str(0).lowercase(Locale.US), str(1), str(2))
            // Dynamic Palette (album art / wallpaper / Material You)
            "bp" -> evalPaletteFn(str(0).lowercase(Locale.US), str(1, ctx.accentHex))
            // Optional network: Weather (Open-Meteo)
            "wi" -> evalWeatherCurrent(str(0).lowercase(Locale.US))
            "wf" -> evalWeatherDaily(num(0, 0.0).toInt(), str(1, "max").lowercase(Locale.US))
            "wfh" -> evalWeatherHourly(num(0, 0.0).toInt(), str(1, "temp").lowercase(Locale.US))
            // Named 3rd-party REST APIs (local credentials/headers, never exported in .vwgt)
            "api" -> evalNamedApiFn(str(0), str(1), str(2))
            "api_len" -> evalNamedApiLenFn(str(0), str(1))
            "api_age" -> evalNamedApiAgeFn(str(0))
            "api_sum" -> evalApiAggregation(str(0), str(1), str(2), "sum")
            "api_avg" -> evalApiAggregation(str(0), str(1), str(2), "avg")
            "api_min" -> evalApiAggregation(str(0), str(1), str(2), "min")
            "api_max" -> evalApiAggregation(str(0), str(1), str(2), "max")
            "api_join" -> evalApiJoin(str(0), str(1), str(2), str(3, ", "))
            "api_find" -> evalApiFind(str(0), str(1), str(2), str(3), str(4))
            "api_count_where" -> evalApiCountWhere(str(0), str(1), str(2), str(3), str(4))
            // Optional network: RSS & JSON (supports both wg(url, path) and KWGT wg(url, json|raw|rss, path))
            "rss" -> evalRssFn(str(0), num(1, 0.0).toInt(), str(2, "title").lowercase(Locale.US))
            "wg" -> {
                val u = str(0)
                val mode = str(1).lowercase(Locale.US)
                when {
                    mode == "json" && args.size >= 3 -> evalJsonFetchFn(u, str(2))
                    mode == "raw" || mode == "txt" -> Val.Str((ctx.jsonFeeds[u] ?: "").take(256))
                    mode == "rss" -> evalRssFn(u, num(2, 0.0).toInt(), str(3, "title").lowercase(Locale.US))
                    else -> evalJsonFetchFn(u, str(1))
                }
            }
            // Math
            "mu" -> evalMathFn(str(0).lowercase(Locale.US), args.drop(1))
            "num" -> Val.Num(num(0))
            "round" -> {
                val dec = num(1, 0.0).toInt().coerceIn(0, 6)
                if (dec == 0) Val.Num(num(0).roundToInt().toDouble())
                else {
                    val f = 10.0.pow(dec)
                    Val.Num(kotlin.math.round(num(0) * f) / f)
                }
            }
            "floor" -> Val.Num(floor(num(0)))
            "ceil" -> Val.Num(ceil(num(0)))
            "abs" -> Val.Num(abs(num(0)))
            "min" -> Val.Num(if (args.isEmpty()) 0.0 else args.minOf { it.asDouble() })
            "max" -> Val.Num(if (args.isEmpty()) 0.0 else args.maxOf { it.asDouble() })
            "clamp" -> {
                val lo = num(1)
                val hi = num(2)
                Val.Num(num(0).coerceIn(minOf(lo, hi), maxOf(lo, hi)))
            }
            "sqrt" -> Val.Num(sqrt(num(0).coerceAtLeast(0.0)))
            "sin" -> Val.Num(sin(Math.toRadians(num(0))))
            "cos" -> Val.Num(cos(Math.toRadians(num(0))))
            "lerp" -> Val.Num(num(0) + (num(1) - num(0)) * num(2))
            "map" -> {
                val v = num(0)
                val inMin = num(1)
                val inMax = num(2)
                val outMin = num(3)
                val outMax = num(4)
                if (kotlin.math.abs(inMax - inMin) < 1e-12) Val.Num(outMin)
                else {
                    val t = ((v - inMin) / (inMax - inMin)).coerceIn(0.0, 1.0)
                    Val.Num(outMin + (outMax - outMin) * t)
                }
            }
            "smoothstep" -> {
                val edge0 = num(0)
                val edge1 = num(1)
                val x = num(2)
                if (kotlin.math.abs(edge1 - edge0) < 1e-12) Val.Num(if (x < edge0) 0.0 else 1.0)
                else {
                    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0.0, 1.0)
                    Val.Num(t * t * (3.0 - 2.0 * t))
                }
            }
            "unit" -> Val.Num(convertUnit(num(0), str(1).lowercase(Locale.US), str(2).lowercase(Locale.US)))
            "fmt" -> {
                val dec = num(1, 0.0).toInt().coerceIn(0, 6)
                val grouping = args.getOrNull(2)?.asBool() == true
                Val.Str(formatNumber(num(0), dec, grouping))
            }
            "compact" -> Val.Str(compactNumber(num(0)))
            "dur" -> Val.Str(formatDuration(num(0).toLong(), str(1).lowercase(Locale.US)))
            // Text
            "tc" -> evalTextFn(str(0).lowercase(Locale.US), args.drop(1))
            "upper" -> Val.Str(str(0).uppercase(Locale.US))
            "lower" -> Val.Str(str(0).lowercase(Locale.US))
            "cap" -> Val.Str(capitalizeWords(str(0)))
            "len" -> Val.Num(str(0).length.toDouble())
            "trim" -> Val.Str(str(0).trim())
            "pad" -> Val.Str(str(0).padStart(num(1, 2.0).toInt().coerceIn(0, 32), str(2, "0").firstOrNull() ?: '0'))
            "substr" -> {
                val text = str(0)
                val start = num(1, 0.0).toInt().coerceIn(0, text.length)
                val len = num(2, (text.length - start).toDouble()).toInt().coerceAtLeast(0)
                val end = minOf(text.length.toLong(), start.toLong() + len.toLong()).toInt()
                Val.Str(text.substring(start, end))
            }
            "replace" -> Val.Str(str(0).replace(str(1), str(2)))
            // Color manipulation (KWGT ce())
            "ce" -> evalColorFn(str(0), str(1).lowercase(Locale.US), args.drop(2))
            "alpha" -> Val.Str(applyAlphaHex(str(0), num(1, 100.0).toFloat()))
            "mix" -> Val.Str(mixHex(str(0), str(1), num(2, 50.0).toFloat()))
            "contrast" -> Val.Str(contrastHex(str(0)))
            else -> Val.Str("")
        }
    }

    private fun resolveTimeZone(spec: String): TimeZone {
        if (spec.isBlank()) return TimeZone.getDefault()
        val preset = TZ_BY_CODE[spec.uppercase(Locale.US)] ?: TZ_BY_ID[spec]
        return TimeZone.getTimeZone(preset?.tzId ?: spec)
    }

    private fun evalDateProgress(field: String): Val {
        val cal = Calendar.getInstance().apply { timeInMillis = ctx.nowMs }
        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val min = cal.get(Calendar.MINUTE)
        val dayFrac = (hour * 60 + min) / 1440.0
        val monIdx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val yearPct = (((dayOfYear - 1 + dayFrac) / daysInYear) * 100.0).coerceIn(0.0, 100.0)
        return when (field) {
            "year" -> Val.Num(yearPct.roundToInt().toDouble())
            "year1" -> Val.Str(String.format(Locale.US, "%.1f", yearPct))
            "year_day" -> Val.Num(dayOfYear.toDouble())
            "year_days" -> Val.Num(daysInYear.toDouble())
            "year_left" -> Val.Num((daysInYear - dayOfYear).coerceAtLeast(0).toDouble())
            "quarter" -> Val.Num(((cal.get(Calendar.MONTH) / 3) + 1).toDouble())
            "month" -> Val.Num((((day - 1 + dayFrac) / daysInMonth) * 100.0).roundToInt().coerceIn(0, 100).toDouble())
            "week" -> Val.Num((((monIdx + dayFrac) / 7.0) * 100.0).roundToInt().coerceIn(0, 100).toDouble())
            "day" -> Val.Num((dayFrac * 100.0).roundToInt().coerceIn(0, 100).toDouble())
            "greeting" ->
                Val.Str(
                    when (hour) {
                        in 5..11 -> "Good morning"
                        in 12..16 -> "Good afternoon"
                        in 17..21 -> "Good evening"
                        else -> "Good night"
                    },
                )
            else -> Val.Num(0.0)
        }
    }

    private fun evalTzFn(zoneSpec: String, field: String): Val {
        val preset = TZ_BY_CODE[zoneSpec.uppercase(Locale.US)] ?: TZ_BY_ID[zoneSpec]
        val tz = TimeZone.getTimeZone(preset?.tzId ?: zoneSpec.ifEmpty { "UTC" })
        val c = Calendar.getInstance(tz).apply { timeInMillis = ctx.nowMs }
        val h24 = c.get(Calendar.HOUR_OF_DAY)
        val m = c.get(Calendar.MINUTE)
        return when (field.lowercase(Locale.US)) {
            "code" -> Val.Str(preset?.code ?: tz.id.substringAfterLast('/').take(3).uppercase(Locale.US))
            "24h", "time" -> Val.Str(String.format(Locale.US, "%02d:%02d", h24, m))
            "12h" -> {
                val h = c.get(Calendar.HOUR).let { if (it == 0) 12 else it }
                val ampm = if (c.get(Calendar.AM_PM) == Calendar.AM) "AM" else "PM"
                Val.Str(String.format(Locale.US, "%d:%02d %s", h, m, ampm))
            }
            "icon", "symbol" -> Val.Str(if (h24 in 6..18) "sun" else "moon")
            "offset" -> {
                val hrs = tz.getOffset(ctx.nowMs) / 3_600_000f
                Val.Str(
                    if (hrs % 1f == 0f) String.format(Locale.US, "UTC%+.0f", hrs)
                    else String.format(Locale.US, "UTC%+.1f", hrs),
                )
            }
            else -> Val.Str(String.format(Locale.US, "%02d:%02d", h24, m))
        }
    }

    private fun evalBatteryFn(field: String): Val =
        when (field) {
            "level", "pct" -> Val.Num(ctx.batteryPct.toDouble())
            "charging" -> Val.Num(if (ctx.batteryCharging) 1.0 else 0.0)
            "full" -> Val.Num(if (ctx.batteryFull) 1.0 else 0.0)
            "plugged" -> Val.Str(ctx.batteryPlugged)
            "status" ->
                Val.Str(
                    when {
                        ctx.batteryFull -> "Full"
                        ctx.batteryCharging -> "Charging"
                        ctx.batteryPct <= 20 -> "Low"
                        else -> "Discharging"
                    },
                )
            "bolt" -> Val.Str(if (ctx.batteryCharging) "⚡ " else "")
            "temp", "tempc" -> Val.Str(String.format(Locale.US, "%.1f", ctx.batteryTempC))
            "tempf" -> Val.Str(String.format(Locale.US, "%.1f", ctx.batteryTempC * 9f / 5f + 32f))
            "volts", "volt" -> Val.Str(String.format(Locale.US, "%.2f", ctx.batteryVolts))
            "current" -> Val.Num(ctx.batteryCurrentMa.toDouble())
            "watts", "watt" -> Val.Str(String.format(Locale.US, "%.1f", ctx.batteryWatts))
            "fast" -> Val.Num(if (ctx.batteryCharging && ctx.batteryWatts >= 12f) 1.0 else 0.0)
            "eta", "fullempty" -> Val.Str(FormulaEngine.formatEtaMin(ctx.batteryChargeEtaMin))
            "rem_min" -> {
                val eta = if (ctx.batteryCharging) ctx.batteryChargeEtaMin else ctx.batteryDischargeEtaMin
                Val.Num(eta.toDouble())
            }
            "rem_str" -> {
                val eta = if (ctx.batteryCharging) ctx.batteryChargeEtaMin else ctx.batteryDischargeEtaMin
                if (eta <= 0) Val.Str("--") else Val.Str(FormulaEngine.formatEtaMin(eta))
            }
            "cycles", "cycle_count" -> if (ctx.batteryCycles >= 0) Val.Num(ctx.batteryCycles.toDouble()) else Val.Str("--")
            "health" -> Val.Str(ctx.batteryHealth.ifEmpty { "--" })
            else -> Val.Num(ctx.batteryPct.toDouble())
        }

    private fun evalSystemFn(field: String): Val =
        when (field) {
            "memused" -> Val.Str(String.format(Locale.US, "%.1f", ctx.ramUsedGb))
            "memfree", "fmem" -> Val.Str(String.format(Locale.US, "%.1f", (ctx.ramTotalGb - ctx.ramUsedGb).coerceAtLeast(0f)))
            "memtot", "tmem" -> Val.Str(String.format(Locale.US, "%.1f", ctx.ramTotalGb))
            "mempct", "mpct" -> Val.Num(ctx.ramPct.toDouble())
            "stfree", "fsto" -> Val.Str(String.format(Locale.US, "%.1f", ctx.storageFreeGb))
            "stused" -> Val.Str(String.format(Locale.US, "%.1f", (ctx.storageTotalGb - ctx.storageFreeGb).coerceAtLeast(0f)))
            "sttot", "tsto" -> Val.Str(String.format(Locale.US, "%.0f", ctx.storageTotalGb))
            "stpct" -> Val.Num(ctx.storagePct.toDouble())
            "uptime" -> Val.Str(ctx.uptimeShort)
            "model" -> Val.Str(ctx.deviceModel)
            "android" -> Val.Str(ctx.androidRelease)
            "cores" -> Val.Num(ctx.cpuCores.toDouble())
            else -> Val.Str("")
        }

    private fun evalDeviceFn(field: String): Val =
        when (field) {
            "dark", "darkmode" -> Val.Num(if (ctx.darkMode) 1.0 else 0.0)
            "alarm_set" -> Val.Num(if (ctx.nextAlarmMs > ctx.nowMs) 1.0 else 0.0)
            "alarm", "alarm_time" ->
                if (ctx.nextAlarmMs > ctx.nowMs) {
                    Val.Str(SimpleDateFormat("HH:mm", Locale.US).format(Date(ctx.nextAlarmMs)))
                } else Val.Str("")
            "alarm_day" ->
                if (ctx.nextAlarmMs > ctx.nowMs) {
                    Val.Str(SimpleDateFormat("EEE", Locale.US).format(Date(ctx.nextAlarmMs)).uppercase(Locale.US))
                } else Val.Str("")
            "alarm_in" ->
                if (ctx.nextAlarmMs > ctx.nowMs) Val.Str(formatRelative(ctx.nextAlarmMs - ctx.nowMs)) else Val.Str("")
            "vol" -> Val.Num(ctx.mediaVolumePct.toDouble())
            "ringer" -> Val.Str(ctx.ringerMode)
            "bright" -> Val.Num(ctx.brightnessPct.toDouble())
            "wifi" -> Val.Num(if (ctx.wifiConnected) 1.0 else 0.0)
            "bt" -> Val.Num(if (ctx.btEnabled) 1.0 else 0.0)
            "torch", "flashlight" -> Val.Num(if (ctx.torchOn) 1.0 else 0.0)
            "accent", "mcolor" -> Val.Str(ctx.accentHex)
            "model" -> Val.Str(ctx.deviceModel)
            "surface" -> Val.Str(ctx.surfaceHex)
            "on_surface" -> Val.Str(ctx.onSurfaceHex)
            "surface_variant" -> Val.Str(ctx.surfaceVariantHex)
            // KLWP Live Wallpaper telemetry ($si(screen|screenc|scroll|gyrox|gyroy|wp)$)
            "screen" -> Val.Num(ctx.screenIndex.coerceAtLeast(1).toDouble())
            "screenc" -> Val.Num(ctx.screenCount.coerceAtLeast(1).toDouble())
            "scroll" -> Val.Num((ctx.scrollX.coerceIn(0f, 1f) * 100f).roundToInt().toDouble())
            "gyrox" -> Val.Num((ctx.gyroX.coerceIn(-1f, 1f) * 100f).roundToInt().toDouble())
            "gyroy" -> Val.Num((ctx.gyroY.coerceIn(-1f, 1f) * 100f).roundToInt().toDouble())
            "wp" -> Val.Num(if (ctx.isWallpaper) 1.0 else 0.0)
            // On-demand ambient sensors ($si(lux|pressure|altitude)$)
            "lux" -> {
                val v = ctx.ambientSensors.lux
                if (v.isFinite() && v >= 0f) Val.Num(floor(v.toDouble() + 0.5)) else Val.Str("--")
            }
            "pressure", "baro" -> {
                val p = ctx.ambientSensors.pressureHpa
                if (p.isFinite() && p > 0f) Val.Str(String.format(Locale.US, "%.1f", p)) else Val.Str("--")
            }
            "altitude", "alt" -> {
                val s = ctx.ambientSensors
                val a = if (s.altitudeM.isFinite()) s.altitudeM else pressureToAltitudeMeters(s.pressureHpa)
                if (a.isFinite()) Val.Num(floor(a.toDouble() + 0.5)) else Val.Str("--")
            }
            "dnd" -> Val.Num(if (ctx.dndActive) 1.0 else 0.0)
            "dnd_mode" -> Val.Str(ctx.dndMode)
            "audio_out" -> Val.Str(ctx.audioOutput)
            "screen_w" -> Val.Num(ctx.displayWidthPx.toDouble())
            "screen_h" -> Val.Num(ctx.displayHeightPx.toDouble())
            "dpi" -> Val.Num(ctx.displayDpi.toDouble())
            "refresh" -> Val.Str(String.format(Locale.US, "%.0f", ctx.displayRefreshHz))
            else -> Val.Str("")
        }

    private fun formatMmSs(ms: Long): String {
        val totalSec = (ms / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
    }

    private fun evalMediaFn(field: String, index: Int = 0): Val =
        when (field) {
            "title" -> Val.Str(ctx.mediaTitle.ifEmpty { "Not playing" })
            "title_raw" -> Val.Str(ctx.mediaTitle)
            "artist" -> Val.Str(ctx.mediaArtist)
            "album" -> Val.Str(ctx.mediaAlbum)
            "pkg" -> Val.Str(ctx.mediaPkg)
            "playing" -> Val.Num(if (ctx.mediaPlaying) 1.0 else 0.0)
            "state" ->
                Val.Str(
                    when {
                        ctx.mediaPlaying -> "PLAYING"
                        ctx.mediaTitle.isNotEmpty() -> "PAUSED"
                        else -> "STOPPED"
                    },
                )
            "pos" -> Val.Str(if (ctx.mediaDurMs > 0L) formatMmSs(ctx.mediaPosMs) else "")
            "len" -> Val.Str(if (ctx.mediaDurMs > 0L) formatMmSs(ctx.mediaDurMs) else "")
            "percent" -> Val.Num(if (ctx.mediaDurMs > 0L) ((ctx.mediaPosMs * 100.0) / ctx.mediaDurMs).coerceIn(0.0, 100.0).roundToInt().toDouble() else 0.0)
            "icon" -> Val.Str(if (ctx.mediaPlaying) "pause" else "play")
            "cover" -> Val.Str(ctx.mediaCoverKey)
            "fft" -> {
                val bins = ctx.audioFft
                val v = if (bins.isNotEmpty()) bins[index.coerceIn(0, bins.lastIndex)] else 0f
                Val.Num((v.coerceIn(0f, 1f) * 100.0).roundToInt().toDouble())
            }
            "peak" -> {
                val bins = ctx.audioFft
                val v = if (bins.isNotEmpty()) bins.max() else 0f
                Val.Num((v.coerceIn(0f, 1f) * 100.0).roundToInt().toDouble())
            }
            else -> Val.Str("")
        }

    private fun evalNotifFn(field: String, arg: String): Val =
        when (field) {
            "count", "scount" -> Val.Num(ctx.notifCount.toDouble())
            "pcount" -> Val.Num(ctx.notifications.count { it.pkg == arg }.toDouble())
            "title" -> Val.Str(ctx.notifications.getOrNull(arg.toIntOrNull() ?: 0)?.title.orEmpty())
            "text" -> Val.Str(ctx.notifications.getOrNull(arg.toIntOrNull() ?: 0)?.text.orEmpty())
            "app" -> Val.Str(ctx.notifications.getOrNull(arg.toIntOrNull() ?: 0)?.appName.orEmpty())
            else -> Val.Str("")
        }

    private fun evalCalendarFn(field: String, idx: Int): Val {
        if (field == "count") return Val.Num(ctx.eventsTodayCount.toDouble())
        val ev = ctx.calendarEvents.getOrNull(idx.coerceAtLeast(0)) ?: return Val.Str("")
        return when (field) {
            "title" -> Val.Str(ev.title)
            "loc", "location" -> Val.Str(ev.location)
            "start" -> Val.Str(CalendarSupport.formatEventStartLabel(ev, ctx.nowMs))
            "end" -> Val.Str(if (ev.allDay) "" else SimpleDateFormat("HH:mm", Locale.US).format(Date(ev.endMs)))
            "in" -> {
                val delta = ev.beginMs - ctx.nowMs
                Val.Str(if (delta <= 60_000L) "Now" else "in ${formatRelative(delta)}")
            }
            "has" -> Val.Num(1.0)
            else -> Val.Str("")
        }
    }

    private fun evalStateFn(kind: String, keyRaw: String, extra: String): Val {
        val key = dev.vulcanlauncher.alloy.model.sanitizeId(keyRaw).ifEmpty { keyRaw.lowercase(Locale.US) }
        return when (kind) {
            "counter" -> Val.Num((ctx.counters[key] ?: 0).toDouble())
            "streak" -> Val.Num((ctx.counterStreaks[key] ?: 0).toDouble())
            "counter_pct" -> {
                val goal = extra.toDoubleOrNull()?.takeIf { it > 0 } ?: 8.0
                val cur = (ctx.counters[key] ?: 0).toDouble()
                Val.Num(((cur * 100.0) / goal).roundToInt().coerceIn(0, 100).toDouble())
            }
            "timer", "timer_rem" -> Val.Str(evalTimerField(key, "remaining", ctx))
            "timer_state" -> Val.Str(evalTimerField(key, "state", ctx))
            "timer_running" -> Val.Num(if (evalTimerField(key, "running", ctx) == "true") 1.0 else 0.0)
            "timer_icon" -> Val.Str(if (evalTimerField(key, "running", ctx) == "true") "pause" else "play")
            else -> Val.Str("")
        }
    }

    private fun evalPaletteFn(role: String, fallback: String): Val =
        Val.Str(ctx.paletteColors[role] ?: fallback)

    private fun evalWeatherCurrent(field: String): Val {
        val w = ctx.weather
        if (w == null) {
            return when (field) {
                "temp", "tempf", "feels" -> Val.Str("--")
                "cond" -> Val.Str("Offline")
                "icon" -> Val.Str("cloud")
                else -> Val.Str("--")
            }
        }
        return when (field) {
            "temp" -> Val.Num(w.tempC.roundToInt().toDouble())
            "tempf" -> Val.Num((w.tempC * 9f / 5f + 32f).roundToInt().toDouble())
            "feels" -> Val.Num(w.feelsLikeC.roundToInt().toDouble())
            "cond" -> Val.Str(w.condition)
            "icon" -> Val.Str(w.icon)
            "hum" -> Val.Num(w.humidityPct.toDouble())
            "wind" -> Val.Num(w.windKmh.roundToInt().toDouble())
            "uv" -> Val.Str(String.format(Locale.US, "%.0f", w.uvIndex))
            "rain", "rain_pct" -> Val.Num(w.rainPct.toDouble())
            "hi", "max" -> Val.Num((w.daily.firstOrNull()?.maxC ?: w.tempC).roundToInt().toDouble())
            "lo", "min" -> Val.Num((w.daily.firstOrNull()?.minC ?: w.tempC).roundToInt().toDouble())
            "sunrise" -> Val.Str(w.sunrise)
            "sunset" -> Val.Str(w.sunset)
            "city" -> Val.Str(w.city.ifEmpty { "Local" })
            "is_day" -> Val.Num(if (w.isDay) 1.0 else 0.0)
            "updated" ->
                if (w.updatedMs > 0L) Val.Str(SimpleDateFormat("HH:mm", Locale.US).format(Date(w.updatedMs)))
                else Val.Str("")
            "pressure" -> {
                if (w.pressureHpa.isFinite() && w.pressureHpa > 0f) Val.Str(String.format(Locale.US, "%.0f", w.pressureHpa))
                else Val.Str("--")
            }
            "wind_dir" -> {
                if (w.windDirDeg >= 0) Val.Num(w.windDirDeg.toDouble()) else Val.Str("--")
            }
            "wind_cardinal" -> {
                if (w.windDirDeg >= 0) {
                    val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
                    Val.Str(dirs[(Math.round((w.windDirDeg % 360) / 22.5f)) % 16])
                } else Val.Str("--")
            }
            "precip" -> Val.Str(String.format(Locale.US, "%.1f", w.precipMm))
            else -> Val.Str(w.condition)
        }
    }

    private fun evalWeatherDaily(dayIdx: Int, field: String): Val {
        val d = ctx.weather?.daily?.getOrNull(dayIdx.coerceAtLeast(0))
            ?: return Val.Str(if (field == "icon") "cloud" else "--")
        return when (field) {
            "day", "name" -> Val.Str(d.dayName)
            "max", "hi" -> Val.Num(d.maxC.roundToInt().toDouble())
            "min", "lo" -> Val.Num(d.minC.roundToInt().toDouble())
            "maxf" -> Val.Num((d.maxC * 9f / 5f + 32f).roundToInt().toDouble())
            "minf" -> Val.Num((d.minC * 9f / 5f + 32f).roundToInt().toDouble())
            "cond" -> Val.Str(d.condition)
            "icon" -> Val.Str(d.icon)
            "rain", "rain_pct" -> Val.Num(d.rainPct.toDouble())
            else -> Val.Str("")
        }
    }

    private fun evalWeatherHourly(hourIdx: Int, field: String): Val {
        val h = ctx.weather?.hourly?.getOrNull(hourIdx.coerceAtLeast(0)) ?: return Val.Str("--")
        return when (field) {
            "hour" -> Val.Str(h.hourLabel)
            "temp" -> Val.Num(h.tempC.roundToInt().toDouble())
            "rain", "rain_pct" -> Val.Num(h.rainPct.toDouble())
            "icon" -> Val.Str(h.icon)
            else -> Val.Str("")
        }
    }

    private fun evalRssFn(url: String, idx: Int, field: String): Val {
        val items = ctx.rssFeeds[url] ?: return Val.Str("")
        val item = items.getOrNull(idx.coerceAtLeast(0)) ?: return Val.Str("")
        return when (field) {
            "title" -> Val.Str(item.title)
            "desc" -> Val.Str(item.description)
            "date" -> Val.Str(item.date)
            "link" -> Val.Str(item.link)
            else -> Val.Str(item.title)
        }
    }

    private fun evalJsonFetchFn(url: String, path: String): Val {
        val raw = ctx.jsonFeeds[url] ?: return Val.Str("")
        return Val.Str(extractJsonPath(raw, path))
    }

    private fun evalNamedApiFn(connId: String, path: String, fallback: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Str(fallback.ifEmpty { "--" })
        val v = extractJsonPath(raw, path)
        return Val.Str(v.ifEmpty { fallback.ifEmpty { "--" } })
    }

    private fun evalNamedApiLenFn(connId: String, path: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Num(0.0)
        val trimmed = raw.trim()
        if (path.isBlank()) {
            val len = runCatching { if (trimmed.startsWith("[")) JSONArray(trimmed).length() else JSONObject(trimmed).length() }.getOrDefault(0)
            return Val.Num(len.toDouble())
        }
        val normalized = path.trim().removePrefix("$.").removePrefix(".").replace(Regex("\\[(\\d+)]"), ".$1")
        var cur: Any? = runCatching { if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed) }.getOrNull() ?: return Val.Num(0.0)
        for (seg in normalized.split('.')) {
            if (seg.isEmpty()) continue
            cur =
                when (cur) {
                    is JSONObject -> cur.opt(seg)
                    is JSONArray -> seg.toIntOrNull()?.let { cur.opt(it) }
                    else -> null
                } ?: return Val.Num(0.0)
        }
        val len =
            when (cur) {
                is JSONArray -> cur.length()
                is JSONObject -> cur.length()
                else -> 0
            }
        return Val.Num(len.toDouble())
    }

    private fun evalNamedApiAgeFn(connId: String): Val {
        val ts = ctx.apiUpdatedMs[connId.trim().lowercase(Locale.US)] ?: 0L
        if (ts <= 0L) return Val.Str("Not synced")
        val diff = (ctx.nowMs - ts).coerceAtLeast(0L)
        return if (diff < 60_000L) Val.Str("Just now") else Val.Str("${formatRelative(diff)} ago")
    }

    private fun evalMathFn(op: String, rest: List<Val>): Val {
        fun n(i: Int, d: Double = 0.0) = rest.getOrNull(i)?.asDouble() ?: d
        return when (op) {
            "round" -> {
                val dec = n(1, 0.0).toInt().coerceIn(0, 6)
                if (dec == 0) Val.Num(n(0).roundToInt().toDouble())
                else {
                    val f = 10.0.pow(dec)
                    Val.Num(kotlin.math.round(n(0) * f) / f)
                }
            }
            "floor" -> Val.Num(floor(n(0)))
            "ceil" -> Val.Num(ceil(n(0)))
            "abs" -> Val.Num(abs(n(0)))
            "min" -> Val.Num(rest.minOfOrNull { it.asDouble() } ?: 0.0)
            "max" -> Val.Num(rest.maxOfOrNull { it.asDouble() } ?: 0.0)
            "clamp" -> Val.Num(n(0).coerceIn(kotlin.math.min(n(1), n(2)), kotlin.math.max(n(1), n(2))))
            "pow" -> Val.Num(n(0).pow(n(1, 1.0)))
            "sqrt" -> Val.Num(sqrt(n(0).coerceAtLeast(0.0)))
            "sin" -> Val.Num(sin(Math.toRadians(n(0))))
            "cos" -> Val.Num(cos(Math.toRadians(n(0))))
            "tan" -> Val.Num(tan(Math.toRadians(n(0))))
            "asin" -> Val.Num(Math.toDegrees(asin(n(0).coerceIn(-1.0, 1.0))))
            "acos" -> Val.Num(Math.toDegrees(acos(n(0).coerceIn(-1.0, 1.0))))
            "atan" -> Val.Num(Math.toDegrees(atan(n(0))))
            "ln" -> Val.Num(if (n(0) > 0) ln(n(0)) else 0.0)
            "log" -> Val.Num(if (n(0) > 0) log10(n(0)) else 0.0)
            "exp" -> Val.Num(exp(n(0).coerceIn(-50.0, 50.0)))
            "rnd" -> {
                val lo = n(0, 0.0).toInt()
                val hi = n(1, 100.0).toInt().coerceAtLeast(lo)
                Val.Num(Random.nextLong(lo.toLong(), hi.toLong() + 1L).toInt().toDouble())
            }
            "h2d" -> Val.Num((rest.getOrNull(0)?.asString()?.removePrefix("#")?.toLongOrNull(16) ?: 0L).toDouble())
            "d2h" -> Val.Str(n(0).toLong().toString(16).uppercase(Locale.US))
            else -> Val.Num(0.0)
        }
    }

    private fun evalTextFn(op: String, rest: List<Val>): Val {
        val s = rest.getOrNull(0)?.asString().orEmpty()
        return when (op) {
            "up", "upper" -> Val.Str(s.uppercase(Locale.US))
            "low", "lower" -> Val.Str(s.lowercase(Locale.US))
            "cap" -> Val.Str(capitalizeWords(s))
            "len" -> Val.Num(s.length.toDouble())
            "cut" -> {
                val startOrLen = rest.getOrNull(1)?.asDouble()?.toInt() ?: s.length
                if (rest.size >= 3) {
                    val len = rest[2].asDouble().toInt().coerceAtLeast(0)
                    val st = if (startOrLen < 0) (s.length + startOrLen).coerceAtLeast(0) else startOrLen.coerceIn(0, s.length)
                    val end = minOf(s.length.toLong(), st.toLong() + len.toLong()).toInt()
                    Val.Str(s.substring(st, end))
                } else {
                    Val.Str(if (startOrLen >= 0) s.take(startOrLen) else s.takeLast(-startOrLen))
                }
            }
            "ell" -> {
                val max = rest.getOrNull(1)?.asDouble()?.toInt()?.coerceAtLeast(1) ?: s.length
                Val.Str(if (s.length <= max) s else s.take(max - 1).trimEnd() + "…")
            }
            "lpad" -> {
                val w = rest.getOrNull(1)?.asDouble()?.toInt()?.coerceIn(0, 32) ?: 2
                val ch = rest.getOrNull(2)?.asString()?.firstOrNull() ?: '0'
                Val.Str(s.padStart(w, ch))
            }
            "rpad" -> {
                val w = rest.getOrNull(1)?.asDouble()?.toInt()?.coerceIn(0, 32) ?: 2
                val ch = rest.getOrNull(2)?.asString()?.firstOrNull() ?: ' '
                Val.Str(s.padEnd(w, ch))
            }
            "split" -> {
                val sep = rest.getOrNull(1)?.asString().orEmpty()
                val idx = rest.getOrNull(2)?.asDouble()?.toInt() ?: 0
                if (sep.isEmpty()) Val.Str(s) else Val.Str(s.split(sep).getOrElse(idx) { "" })
            }
            "count" -> {
                val sub = rest.getOrNull(1)?.asString().orEmpty()
                if (sub.isEmpty()) Val.Num(0.0)
                else {
                    var cnt = 0
                    var pos = 0
                    while (true) {
                        val f = s.indexOf(sub, pos)
                        if (f < 0) break
                        cnt++
                        pos = f + sub.length
                    }
                    Val.Num(cnt.toDouble())
                }
            }
            "reg" -> {
                val pat = rest.getOrNull(1)?.asString().orEmpty().take(128)
                val repl = rest.getOrNull(2)?.asString().orEmpty().take(128)
                if (pat.isEmpty()) Val.Str(s)
                else if (hasNestedQuantifiers(pat)) Val.Str(s)
                else Val.Str(runCatching { Regex(pat).replace(s.take(512), repl) }.getOrElse { s })
            }
            "slug" -> Val.Str(s.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "-").trim('-'))
            "reverse" -> Val.Str(s.reversed())
            "repeat" -> {
                val n = (rest.getOrNull(1)?.asDouble()?.toInt() ?: 1).coerceIn(0, 32)
                val base = s.take(4096)
                if (n == 0 || base.isEmpty()) Val.Str("")
                else {
                    val times = if (base.length >= 4096) 1 else minOf(n, 4096 / base.length + 1)
                    Val.Str(base.repeat(times).take(4096))
                }
            }
            "contains" -> {
                val sub = rest.getOrNull(1)?.asString().orEmpty()
                Val.Num(if (s.contains(sub)) 1.0 else 0.0)
            }
            "starts" -> {
                val sub = rest.getOrNull(1)?.asString().orEmpty()
                Val.Num(if (s.startsWith(sub)) 1.0 else 0.0)
            }
            "ends" -> {
                val sub = rest.getOrNull(1)?.asString().orEmpty()
                Val.Num(if (s.endsWith(sub)) 1.0 else 0.0)
            }
            "n2w" -> Val.Str(numberToWords(rest.getOrNull(0)?.asDouble()?.roundToInt() ?: 0))
            "ord" -> Val.Str(toOrdinal(rest.getOrNull(0)?.asDouble()?.roundToInt() ?: 0))
            else -> Val.Str(s)
        }
    }

    private fun evalBluetoothFn(k: String, idx: Int): Val {
        val list = ctx.bluetoothDevices
        val dev = list.getOrNull(idx.coerceAtLeast(0))
        return when (k) {
            "count" -> Val.Num(list.size.toDouble())
            "name" -> Val.Str(dev?.name.orEmpty())
            "bat", "level" -> {
                val b = dev?.batteryPct ?: -1
                if (b in 0..100) Val.Num(b.toDouble()) else Val.Str("")
            }
            "type" -> Val.Str(dev?.deviceType.orEmpty())
            "connected" -> Val.Num(if (dev?.connected == true) 1.0 else 0.0)
            "summary" -> {
                val first = list.firstOrNull { it.batteryPct in 0..100 } ?: list.firstOrNull()
                if (first == null) Val.Str("No BT devices")
                else if (first.batteryPct in 0..100) Val.Str("${first.name} ${first.batteryPct}%")
                else Val.Str(first.name)
            }
            else -> Val.Str("")
        }
    }

    private fun evalUsageFn(k: String, idx: Int): Val {
        val st = ctx.screenTime
        val app = st.topApps.getOrNull(idx.coerceAtLeast(0))
        return when (k) {
            "total", "time" -> Val.Str(if (st.totalMinutes <= 0) "0m" else FormulaEngine.formatEtaMin(st.totalMinutes))
            "mins", "minutes" -> Val.Num(st.totalMinutes.toDouble())
            "hours" -> Val.Num((st.totalMinutes / 60.0 * 10.0).roundToInt() / 10.0)
            "pickups", "unlocks" -> Val.Num(st.pickups.toDouble())
            "count" -> Val.Num(st.topApps.size.toDouble())
            "app", "name" -> Val.Str(app?.label.orEmpty())
            "app_mins", "app_min" -> Val.Num((app?.minutesToday ?: 0).toDouble())
            "app_time" -> {
                val m = app?.minutesToday ?: 0
                Val.Str(if (m <= 0) "" else FormulaEngine.formatEtaMin(m))
            }
            "app_pct" -> Val.Num((app?.pct ?: 0).toDouble())
            else -> Val.Str("")
        }
    }

    private fun evalHealthFn(k: String): Val {
        val h = ctx.health
        val goal = h.stepGoal.coerceAtLeast(1)
        val pct = ((h.stepsToday * 100.0) / goal).roundToInt().coerceIn(0, 100)
        return when (k) {
            "steps" -> Val.Num(h.stepsToday.toDouble())
            "goal" -> Val.Num(goal.toDouble())
            "pct", "percent" -> Val.Num(pct.toDouble())
            "hr", "bpm", "heart" -> Val.Num(h.heartRateBpm.toDouble())
            "sleep" -> Val.Str(if (h.sleepMinutes <= 0) "0m" else FormulaEngine.formatEtaMin(h.sleepMinutes))
            "sleep_min", "sleep_mins" -> Val.Num(h.sleepMinutes.toDouble())
            "cal", "kcal", "calories" -> Val.Num(h.activeCalories.toDouble())
            else -> Val.Str("")
        }
    }

    private fun evalColorFn(hex: String, op: String, rest: List<Val>): Val =
        when (op) {
            "alpha" -> Val.Str(applyAlphaHex(hex, (rest.getOrNull(0)?.asDouble() ?: 100.0).toFloat()))
            "mix" ->
                Val.Str(
                    mixHex(
                        hex,
                        rest.getOrNull(0)?.asString() ?: "#FFFFFF",
                        (rest.getOrNull(1)?.asDouble() ?: 50.0).toFloat(),
                    ),
                )
            "lum" -> Val.Str(adjustHslHex(hex, dLum = (rest.getOrNull(0)?.asDouble() ?: 0.0).toFloat() / 100f))
            "sat" -> Val.Str(adjustHslHex(hex, dSat = (rest.getOrNull(0)?.asDouble() ?: 0.0).toFloat() / 100f))
            "comp" -> Val.Str(adjustHslHex(hex, dHue = 180f))
            "contrast" -> Val.Str(contrastHex(hex))
            "invert" -> {
                val c = FormulaEngine.parseHexColor(hex) ?: 0xFF000000.toInt()
                val inv = (c and 0xFF000000.toInt()) or ((c.inv()) and 0x00FFFFFF)
                Val.Str(FormulaEngine.formatHexColor(inv))
            }
            "lighten" -> {
                val amt = (rest.getOrNull(0)?.asDouble() ?: 10.0).coerceIn(0.0, 100.0).toFloat()
                Val.Str(adjustHslHex(hex, dLum = amt / 100f))
            }
            "darken" -> {
                val amt = (rest.getOrNull(0)?.asDouble() ?: 10.0).coerceIn(0.0, 100.0).toFloat()
                Val.Str(adjustHslHex(hex, dLum = -amt / 100f))
            }
            "shift_hue", "hue" -> {
                val deg = (rest.getOrNull(0)?.asDouble() ?: 0.0).coerceIn(-360.0, 360.0).toFloat()
                Val.Str(adjustHslHex(hex, dHue = deg))
            }
            "hsl_h" -> {
                val hsl = hexToHsl(hex)
                Val.Num(hsl[0].roundToInt().toDouble())
            }
            "hsl_s" -> {
                val hsl = hexToHsl(hex)
                Val.Num((hsl[1] * 100f).roundToInt().toDouble())
            }
            "hsl_l" -> {
                val hsl = hexToHsl(hex)
                Val.Num((hsl[2] * 100f).roundToInt().toDouble())
            }
            else -> Val.Str(hex)
        }

    /** Returns [hue (0..360), saturation (0..1), lightness (0..1)] for a hex color. */
    private fun hexToHsl(hex: String): FloatArray {
        val c = FormulaEngine.parseHexColor(hex) ?: return floatArrayOf(0f, 0f, 0f)
        val r = ((c ushr 16) and 0xFF) / 255f
        val g = ((c ushr 8) and 0xFF) / 255f
        val b = (c and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        val l = (max + min) * 0.5f
        val s = if (d < 1e-5f) 0f else d / (1f - abs(2f * l - 1f))
        var h =
            when {
                d < 1e-5f -> 0f
                max == r -> 60f * (((g - b) / d) % 6f)
                max == g -> 60f * (((b - r) / d) + 2f)
                else -> 60f * (((r - g) / d) + 4f)
            }
        if (h < 0f) h += 360f
        return floatArrayOf(h, s, l)
    }

    private fun evalForLoop(argExprs: List<Expr>, depth: Int): Val {
        if (argExprs.size < 4) return Val.Str("")
        val init = eval(argExprs[0], depth).asDouble()
        val stop = eval(argExprs[1], depth).asDouble()
        val incRaw = eval(argExprs[2], depth).asString()
        val bodyRaw = eval(argExprs[3], depth).asString()
        val sep = if (argExprs.size >= 5) eval(argExprs[4], depth).asString() else ""
        val incNumeric = incRaw.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it != 0.0 }
        val incAst = if (incNumeric == null) runCatching { Parser(Lexer(incRaw).tokenize()).parseExpression() }.getOrNull() ?: return Val.Str("") else null
        val bodyAst = runCatching { Parser(Lexer(bodyRaw).tokenize()).parseExpression() }.getOrNull() ?: return Val.Str("")

        val sb = StringBuilder()
        var cur = init
        var iter = 0
        val prevI = localVars["i"]
        val ascending = stop >= init
        try {
            while (iter < 64 && sb.length < 4096 && (if (ascending) cur <= stop else cur >= stop)) {
                localVars["i"] = Val.Num(cur)
                if (iter > 0 && sep.isNotEmpty()) sb.append(sep)
                sb.append(eval(bodyAst, depth + 1).asString())
                val next =
                    if (incNumeric != null) {
                        cur + (if (ascending) abs(incNumeric) else -abs(incNumeric))
                    } else {
                        eval(incAst!!, depth + 1).asDouble()
                    }
                if (next == cur || !next.isFinite()) break
                cur = next
                iter++
            }
        } finally {
            if (prevI != null) localVars["i"] = prevI else localVars.remove("i")
        }
        return Val.Str(if (sb.length > 4096) sb.substring(0, 4096) else sb.toString())
    }

    private fun evalDateFormat(pattern: String, offsetOrTz: String): Val {
        var ms = ctx.nowMs
        var tz = TimeZone.getDefault()
        val arg = offsetOrTz.trim()
        if (arg.isNotEmpty()) {
            val shifted = applyKwgtDateOffset(ms, arg)
            if (shifted != null) ms = shifted else tz = resolveTimeZone(arg)
        }
        val cal = Calendar.getInstance(tz).apply { timeInMillis = ms }
        return when (pattern) {
            "S" -> Val.Num((ms / 1000L).toDouble())
            "o" -> Val.Num(cal.getActualMaximum(Calendar.DAY_OF_MONTH).toDouble())
            "f" -> Val.Num((((cal.get(Calendar.DAY_OF_WEEK) + 5) % 7) + 1).toDouble())
            "e" -> Val.Num(cal.get(Calendar.WEEK_OF_YEAR).toDouble())
            "H" -> Val.Num(cal.get(Calendar.HOUR_OF_DAY).toDouble())
            "h" -> Val.Num((((cal.get(Calendar.HOUR) + 11) % 12) + 1).toDouble())
            "m" -> Val.Num(cal.get(Calendar.MINUTE).toDouble())
            "s" -> Val.Num(cal.get(Calendar.SECOND).toDouble())
            "d" -> Val.Num(cal.get(Calendar.DAY_OF_MONTH).toDouble())
            "M" -> Val.Num((cal.get(Calendar.MONTH) + 1).toDouble())
            "yyyy" -> Val.Num(cal.get(Calendar.YEAR).toDouble())
            else -> {
                val formatted =
                    runCatching { SimpleDateFormat(pattern, Locale.US).apply { timeZone = tz }.format(Date(ms)) }
                        .getOrElse { "" }
                Val.Str(formatted)
            }
        }
    }

    private fun evalTimeRelative(targetSpec: String, fmt: String): Val {
        val targetMs =
            applyKwgtDateOffset(ctx.nowMs, targetSpec.trim())
                ?: parseIsoDateMs(targetSpec.trim())
                ?: targetSpec.trim().toLongOrNull()?.let {
                    if (it in -10_000_000_000L..10_000_000_000L) it * 1000L else it
                }
                ?: return Val.Str("")
        val delta = targetMs - ctx.nowMs
        val absMs = abs(delta)
        val totalSec = absMs / 1000L
        val days = totalSec / 86_400L
        val hours = (totalSec % 86_400L) / 3600L
        val mins = (totalSec % 3600L) / 60L
        val secs = totalSec % 60L
        if (fmt.isNotEmpty()) {
            return Val.Str(
                fmt.replace("D", days.toString())
                    .replace("H", (totalSec / 3600L).toString())
                    .replace("h", hours.toString())
                    .replace("M", (totalSec / 60L).toString())
                    .replace("m", mins.toString())
                    .replace("S", totalSec.toString())
                    .replace("s", secs.toString()),
            )
        }
        val core = formatRelative(absMs)
        return Val.Str(if (delta >= 0) "in $core" else "$core ago")
    }

    private fun evalAstronomyFn(field: String): Val {
        val a = astroCache
        return when (field) {
            "sunrise" -> Val.Str(a.sunrise)
            "sunset" -> Val.Str(a.sunset)
            "dawn" -> Val.Str(a.dawn)
            "dusk" -> Val.Str(a.dusk)
            "daylight" -> Val.Str(a.daylight)
            "isday" -> Val.Num(if (a.isDay) 1.0 else 0.0)
            "mphase" -> Val.Str(a.moonPhaseName)
            "millum" -> Val.Num(a.moonIllumPct.toDouble())
            "mage" -> Val.Str(String.format(Locale.US, "%.1f", a.moonAgeDays))
            "micon" -> Val.Str(a.moonIcon)
            "season" -> Val.Str(a.season)
            "sol_alt" -> Val.Str(String.format(Locale.US, "%.1f", a.solarAltitudeDeg))
            "sol_az" -> Val.Num(a.solarAzimuthDeg.roundToInt().toDouble())
            "sol_noon" -> Val.Str(a.solarNoon)
            "golden_am" -> Val.Str(a.goldenHourAm)
            "golden_pm" -> Val.Str(a.goldenHourPm)
            "day_pct" -> Val.Num(a.daylightPct.toDouble())
            "next_full" -> Val.Str(String.format(Locale.US, "%.1f", a.daysToFullMoon))
            "next_new" -> Val.Str(String.format(Locale.US, "%.1f", a.daysToNewMoon))
            else -> Val.Str(a.sunrise)
        }
    }

    private fun evalAirQualityFn(field: String): Val {
        val aq = ctx.airQuality ?: return Val.Str(if (field == "label") "Offline" else "--")
        return when (field) {
            "aqi", "usaqi", "us_aqi" -> Val.Num(aq.usAqi.toDouble())
            "euaqi", "eu_aqi" -> Val.Num(aq.euAqi.toDouble())
            "pm25" -> Val.Str(String.format(Locale.US, "%.1f", aq.pm25))
            "pm10" -> Val.Str(String.format(Locale.US, "%.1f", aq.pm10))
            "ozone" -> Val.Str(String.format(Locale.US, "%.0f", aq.ozone))
            "label" -> Val.Str(aq.label)
            else -> Val.Num(aq.usAqi.toDouble())
        }
    }

    private fun evalNetworkFn(field: String): Val {
        val n = ctx.network
        return when (field) {
            "wifi" -> Val.Str(if (n.wifiConnected) "CONNECTED" else "DISCONNECTED")
            "ssid" -> Val.Str(n.wifiSsid.ifEmpty { if (n.wifiConnected) "Wi-Fi" else "Offline" })
            "wsig" -> Val.Num(n.wifiSignalPct.toDouble())
            "wlevel" -> if (n.wifiLevel in 0..4) Val.Num(n.wifiLevel.toDouble()) else Val.Str("--")
            "wrssi" -> if (n.wifiRssi > -127 && n.wifiRssi <= 0) Val.Num(n.wifiRssi.toDouble()) else Val.Str("--")
            "csig", "clevel" -> if (n.cellLevel in 0..4) Val.Num(n.cellLevel.toDouble()) else Val.Str("--")
            "cell" -> Val.Str(if (n.mobileConnected) "ON" else "OFF")
            "dtypes" -> Val.Str(n.mobileType.ifEmpty { if (n.wifiConnected) "WIFI" else "NONE" })
            "operator" -> Val.Str(n.operatorName)
            "bt" -> Val.Num(if (n.btEnabled) 1.0 else 0.0)
            "airplane" -> Val.Num(if (n.airplaneMode) 1.0 else 0.0)
            else -> Val.Str(if (n.wifiConnected) "WIFI" else "OFFLINE")
        }
    }

    private fun evalTrafficFn(field: String): Val {
        val d = ctx.dataUsage
        fun sumBytes(a: Long, b: Long): Long =
            when {
                a >= 0L && b >= 0L -> a + b
                a >= 0L -> a
                b >= 0L -> b
                else -> -1L
            }
        val totToday = sumBytes(d.mobileTodayBytes, d.wifiTodayBytes)
        val totMonth = sumBytes(d.mobileMonthBytes, d.wifiMonthBytes)
        fun bytesVal(v: Long): Val = if (v >= 0L) Val.Num(v.toDouble()) else Val.Str("--")
        return when (field) {
            "mobile_today", "mt" -> Val.Str(FormulaEngine.formatBytes(d.mobileTodayBytes))
            "mobile_month", "mm" -> Val.Str(FormulaEngine.formatBytes(d.mobileMonthBytes))
            "wifi_today", "wt" -> Val.Str(FormulaEngine.formatBytes(d.wifiTodayBytes))
            "wifi_month", "wm" -> Val.Str(FormulaEngine.formatBytes(d.wifiMonthBytes))
            "total_today", "tt" -> Val.Str(FormulaEngine.formatBytes(totToday))
            "total_month", "tm" -> Val.Str(FormulaEngine.formatBytes(totMonth))
            "mobile_today_bytes", "mt_bytes" -> bytesVal(d.mobileTodayBytes)
            "mobile_month_bytes", "mm_bytes" -> bytesVal(d.mobileMonthBytes)
            "wifi_today_bytes", "wt_bytes" -> bytesVal(d.wifiTodayBytes)
            "wifi_month_bytes", "wm_bytes" -> bytesVal(d.wifiMonthBytes)
            "total_today_bytes", "tt_bytes" -> bytesVal(totToday)
            "total_month_bytes", "tm_bytes" -> bytesVal(totMonth)
            "source" -> Val.Str(d.source.ifEmpty { "boot" })
            else -> Val.Str("--")
        }
    }

    private fun evalLocationFn(field: String): Val {
        val l = ctx.location
        return when (field) {
            "city", "locality" -> Val.Str(l.city)
            "admin" -> Val.Str(l.admin)
            "country" -> Val.Str(l.country)
            "lat" -> Val.Str(if (l.lat.isFinite()) String.format(Locale.US, "%.4f", l.lat) else "")
            "lon" -> Val.Str(if (l.lon.isFinite()) String.format(Locale.US, "%.4f", l.lon) else "")
            else -> Val.Str(l.city)
        }
    }

    private fun evalSceneFn(field: String, fallback: String): Val {
        val sc = ctx.scene
        return when (field) {
            "tap_age" -> {
                if (sc.lastTapMs <= 0L) {
                    Val.Num(9999.0)
                } else {
                    val ageSec = ((ctx.nowMs - sc.lastTapMs).coerceAtLeast(0L) / 1000.0).coerceAtMost(9999.0)
                    Val.Num(floor(ageSec * 100.0 + 0.5) / 100.0)
                }
            }
            "tapped" -> {
                val windowSec = fallback.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 1.0
                val ageMs = ctx.nowMs - sc.lastTapMs
                val recent = sc.lastTapMs > 0L && ageMs >= 0L && ageMs < (windowSec * 1000.0)
                Val.Num(if (recent) 1.0 else 0.0)
            }
            "tap_x" -> {
                if (sc.tapX.isFinite()) Val.Num(floor(sc.tapX.coerceIn(0f, 1f) * 100.0 + 0.5))
                else Val.Str(fallback.ifEmpty { "--" })
            }
            "tap_y" -> {
                if (sc.tapY.isFinite()) Val.Num(floor(sc.tapY.coerceIn(0f, 1f) * 100.0 + 0.5))
                else Val.Str(fallback.ifEmpty { "--" })
            }
            "tap_has_pos" -> Val.Num(if (sc.tapX.isFinite() && sc.tapY.isFinite()) 1.0 else 0.0)
            "tap_widget" -> if (sc.tapWidgetId >= 0) Val.Num(sc.tapWidgetId.toDouble()) else Val.Str(fallback.ifEmpty { "--" })
            "audio" -> {
                val lv = if (sc.audioLevel.isFinite()) sc.audioLevel.coerceIn(0f, 1f) else 0f
                Val.Num(floor(lv * 100.0 + 0.5))
            }
            "wall_primary", "wp_primary" -> Val.Str(sc.wallPrimaryHex.ifEmpty { fallback.ifEmpty { ctx.accentHex } })
            "wall_secondary", "wp_secondary" ->
                Val.Str(sc.wallSecondaryHex.ifEmpty { fallback.ifEmpty { sc.wallPrimaryHex.ifEmpty { ctx.surfaceVariantHex } } })
            "wall_tertiary", "wp_tertiary" ->
                Val.Str(sc.wallTertiaryHex.ifEmpty { fallback.ifEmpty { sc.wallSecondaryHex.ifEmpty { sc.wallPrimaryHex.ifEmpty { ctx.surfaceHex } } } })
            "accent" -> Val.Str(sc.accentHex.ifEmpty { sc.wallPrimaryHex.ifEmpty { fallback.ifEmpty { ctx.accentHex } } })
            "wp_active", "active" -> Val.Num(if (sc.wallpaperActive) 1.0 else 0.0)
            "event" -> Val.Str(sc.lastEvent.ifEmpty { fallback })
            "event_payload" -> Val.Str(sc.lastEventPayload.ifEmpty { fallback })
            "event_age" -> {
                if (sc.lastEventMs <= 0L) Val.Num(9999.0)
                else {
                    val ageSec = ((ctx.nowMs - sc.lastEventMs).coerceAtLeast(0L) / 1000.0).coerceAtMost(9999.0)
                    Val.Num(floor(ageSec * 100.0 + 0.5) / 100.0)
                }
            }
            "var" -> {
                val name = fallback
                val lower = name.lowercase(Locale.US)
                Val.Str(
                    ctx.sceneVars[name]
                        ?: ctx.sceneVars[lower]
                        ?: ctx.sceneVars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                        ?: sc.vars[name]
                        ?: sc.vars[lower]
                        ?: sc.vars.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
                        ?: "",
                )
            }
            else -> Val.Str(fallback)
        }
    }

    // -------------------------------------------------------------------------
    // API array aggregations (bounded to 128 items)
    // -------------------------------------------------------------------------

    private fun walkJsonArray(raw: String, path: String): List<Any?>? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        val normalized = path.trim().removePrefix("$.").removePrefix(".").replace(Regex("\\[(\\d+)]"), ".$1")
        var cur: Any? =
            runCatching { if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONObject(trimmed) }.getOrNull()
                ?: return null
        if (normalized.isNotEmpty()) {
            for (seg in normalized.split('.')) {
                if (seg.isEmpty()) continue
                cur =
                    when (cur) {
                        is JSONObject -> cur.opt(seg)
                        is JSONArray -> seg.toIntOrNull()?.let { cur.opt(it) }
                        else -> null
                    } ?: return null
            }
        }
        return when (cur) {
            is JSONArray -> (0 until minOf(cur.length(), 128)).map { cur.opt(it) }
            is JSONObject -> listOf(cur)
            else -> null
        }
    }

    private fun evalApiAggregation(connId: String, path: String, field: String, op: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Num(0.0)
        val items = walkJsonArray(raw, path) ?: return Val.Num(0.0)
        val values =
            items.mapNotNull { item ->
                val v =
                    when (item) {
                        is JSONObject -> if (field.isBlank()) item.toString() else item.opt(field)?.toString()
                        else -> item?.toString()
                    }
                v?.toDoubleOrNull()?.takeIf { it.isFinite() }
            }
        if (values.isEmpty()) return Val.Num(0.0)
        return when (op) {
            "sum" -> Val.Num(values.sum())
            "avg" -> Val.Num(values.average())
            "min" -> Val.Num(values.minOrNull() ?: 0.0)
            "max" -> Val.Num(values.maxOrNull() ?: 0.0)
            else -> Val.Num(0.0)
        }
    }

    private fun evalApiJoin(connId: String, path: String, field: String, sep: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Str("")
        val items = walkJsonArray(raw, path) ?: return Val.Str("")
        val values =
            items.take(32).mapNotNull { item ->
                when (item) {
                    is JSONObject -> {
                        if (field.isBlank()) item.toString()
                        else {
                            val v = item.opt(field)
                            if (v == null || v === JSONObject.NULL) null else v.toString()
                        }
                    }
                    else -> {
                        if (item == null || item === JSONObject.NULL) null else item.toString()
                    }
                }
            }
        return Val.Str(values.joinToString(sep))
    }

    private fun evalApiFind(connId: String, path: String, field: String, match: String, outField: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Str("")
        val items = walkJsonArray(raw, path) ?: return Val.Str("")
        for (item in items) {
            if (item !is JSONObject) continue
            val fvRaw = item.opt(field)
            if (fvRaw == null || fvRaw === JSONObject.NULL) continue
            val fv = fvRaw.toString()
            val fvNum = fv.toDoubleOrNull()?.takeIf { it.isFinite() }
            val matchNum = match.toDoubleOrNull()?.takeIf { it.isFinite() }
            val matches =
                fv == match ||
                    fv.equals(match, ignoreCase = true) ||
                    (fvNum != null && matchNum != null && fvNum == matchNum)
            if (matches) {
                val outRaw = item.opt(outField)
                return Val.Str(if (outRaw == null || outRaw === JSONObject.NULL) "" else outRaw.toString())
            }
        }
        return Val.Str("")
    }

    private fun evalApiCountWhere(connId: String, path: String, field: String, op: String, value: String): Val {
        val raw = ctx.apiFeeds[connId.trim().lowercase(Locale.US)] ?: return Val.Num(0.0)
        val items = walkJsonArray(raw, path) ?: return Val.Num(0.0)
        val targetNum = value.toDoubleOrNull()
        // Normalize word aliases to symbolic ops (matching Web core.js).
        val normalizedOp =
            when (op.trim().lowercase(Locale.US)) {
                "eq" -> "="
                "ne" -> "!="
                "gt" -> ">"
                "gte" -> ">="
                "lt" -> "<"
                "lte" -> "<="
                else -> op.trim().lowercase(Locale.US)
            }
        var count = 0
        for (item in items) {
            val fv =
                when (item) {
                    is JSONObject -> item.opt(field)?.toString() ?: continue
                    else -> item?.toString() ?: continue
                }
            val fvNum = fv.toDoubleOrNull()
            val matches =
                when (normalizedOp) {
                    "=", "==" -> fv == value || fv.equals(value, ignoreCase = true) || (fvNum != null && targetNum != null && fvNum == targetNum)
                    "!=" -> !(fv == value || fv.equals(value, ignoreCase = true) || (fvNum != null && targetNum != null && fvNum == targetNum))
                    ">" -> fvNum != null && targetNum != null && fvNum > targetNum
                    ">=" -> fvNum != null && targetNum != null && fvNum >= targetNum
                    "<" -> fvNum != null && targetNum != null && fvNum < targetNum
                    "<=" -> fvNum != null && targetNum != null && fvNum <= targetNum
                    "contains" -> fv.contains(value, ignoreCase = true)
                    else -> false
                }
            if (matches) count++
        }
        return Val.Num(count.toDouble())
    }

    // -------------------------------------------------------------------------
    // Unit conversion, number formatting, duration formatting
    // -------------------------------------------------------------------------

    private fun convertUnit(value: Double, from: String, to: String): Double {
        if (from == to) return value
        return when {
            // Temperature
            from == "c" && to == "f" -> value * 9.0 / 5.0 + 32.0
            from == "c" && to == "k" -> value + 273.15
            from == "f" && to == "c" -> (value - 32.0) * 5.0 / 9.0
            from == "f" && to == "k" -> (value - 32.0) * 5.0 / 9.0 + 273.15
            from == "k" && to == "c" -> value - 273.15
            from == "k" && to == "f" -> (value - 273.15) * 9.0 / 5.0 + 32.0
            // Speed
            from == "kmh" && to == "mph" -> value / 1.609344
            from == "kmh" && to == "ms" -> value / 3.6
            from == "kmh" && to == "kt" -> value / 1.852
            from == "mph" && to == "kmh" -> value * 1.609344
            from == "mph" && to == "ms" -> value * 1.609344 / 3.6
            from == "mph" && to == "kt" -> value * 1.609344 / 1.852
            from == "ms" && to == "kmh" -> value * 3.6
            from == "ms" && to == "mph" -> value * 3.6 / 1.609344
            from == "ms" && to == "kt" -> value * 3.6 / 1.852
            from == "kt" && to == "kmh" -> value * 1.852
            from == "kt" && to == "mph" -> value * 1.852 / 1.609344
            from == "kt" && to == "ms" -> value * 1.852 / 3.6
            // Distance
            from == "km" && to == "mi" -> value / 1.609344
            from == "km" && to == "m" -> value * 1000.0
            from == "km" && to == "ft" -> value / 0.0003048
            from == "mi" && to == "km" -> value * 1.609344
            from == "mi" && to == "m" -> value * 1609.344
            from == "mi" && to == "ft" -> value * 5280.0
            from == "m" && to == "km" -> value / 1000.0
            from == "m" && to == "mi" -> value / 1609.344
            from == "m" && to == "ft" -> value / 0.3048
            from == "ft" && to == "km" -> value * 0.0003048
            from == "ft" && to == "mi" -> value / 5280.0
            from == "ft" && to == "m" -> value * 0.3048
            // Pressure
            from == "hpa" && to == "inhg" -> value / 33.8639
            from == "hpa" && to == "mmhg" -> value / 1.33322
            from == "inhg" && to == "hpa" -> value * 33.8639
            from == "inhg" && to == "mmhg" -> value * 33.8639 / 1.33322
            from == "mmhg" && to == "hpa" -> value * 1.33322
            from == "mmhg" && to == "inhg" -> value * 1.33322 / 33.8639
            // Data
            from == "b" && to == "kb" -> value / 1000.0
            from == "b" && to == "mb" -> value / 1_000_000.0
            from == "b" && to == "gb" -> value / 1_000_000_000.0
            from == "kb" && to == "b" -> value * 1000.0
            from == "kb" && to == "mb" -> value / 1000.0
            from == "kb" && to == "gb" -> value / 1_000_000.0
            from == "mb" && to == "b" -> value * 1_000_000.0
            from == "mb" && to == "kb" -> value * 1000.0
            from == "mb" && to == "gb" -> value / 1000.0
            from == "gb" && to == "b" -> value * 1_000_000_000.0
            from == "gb" && to == "kb" -> value * 1_000_000.0
            from == "gb" && to == "mb" -> value * 1000.0
            else -> value
        }
    }

}

/** Detects nested quantifiers like `(a+)+`, `(.*)*`, `(?:(a|aa))+` that cause catastrophic backtracking (ReDoS). */
private fun hasNestedQuantifiers(pattern: String): Boolean {
    val n = pattern.length

    fun groupBodyStart(open: Int, end: Int): Int {
        var b = open + 1
        if (b < end && pattern[b] == '?') {
            b++
            if (b < end && pattern[b] in ":=!<") b++
        }
        return b
    }

    fun quantifierAt(pos: Int, end: Int): Pair<Int, Boolean>? {
        if (pos >= end) return null
        val ch = pattern[pos]
        var next = -1
        var unbounded = false
        when (ch) {
            '*' -> { next = pos + 1; unbounded = true }
            '+' -> { next = pos + 1; unbounded = true }
            '?' -> { next = pos + 1 }
            '{' -> {
                var j = pos + 1
                val dStart = j
                while (j < end && pattern[j].isDigit()) j++
                if (j == dStart) return null
                if (j < end && pattern[j] == ',') {
                    j++
                    val uStart = j
                    while (j < end && pattern[j].isDigit()) j++
                    unbounded = j == uStart
                }
                if (j >= end || pattern[j] != '}') return null
                next = j + 1
            }
            else -> return null
        }
        if (next < end && pattern[next] == '?') next++
        return next to unbounded
    }

    fun containsQuantifier(start: Int, end: Int): Boolean {
        var i = start
        while (i < end) {
            val ch = pattern[i]
            if (ch == '\\') { i += 2; continue }
            if (ch == '[') {
                i++
                while (i < end && pattern[i] != ']') { if (pattern[i] == '\\') i++; i++ }
                if (i < end) i++
                val q = quantifierAt(i, end)
                if (q != null) return true
                continue
            }
            if (ch == '(') {
                i++
                if (i < end && pattern[i] == '?') i++ // skip group syntax marker
                continue
            }
            val q = quantifierAt(i + 1, end)
            if (q != null) return true
            i++
        }
        return false
    }

    fun findClose(open: Int, end: Int): Int {
        var depth = 0
        var i = open
        while (i < end) {
            val ch = pattern[i]
            if (ch == '\\') { i += 2; continue }
            if (ch == '[') {
                i++
                while (i < end && pattern[i] != ']') { if (pattern[i] == '\\') i++; i++ }
                if (i < end) i++
                continue
            }
            if (ch == '(') depth++
            else if (ch == ')') { depth--; if (depth == 0) return i }
            i++
        }
        return -1
    }

    fun splitAlternation(start: Int, end: Int): List<String> {
        val parts = ArrayList<String>()
        var depth = 0
        var i = start
        var segStart = start
        while (i < end) {
            val ch = pattern[i]
            if (ch == '\\') { i += 2; continue }
            if (ch == '[') {
                i++
                while (i < end && pattern[i] != ']') { if (pattern[i] == '\\') i++; i++ }
                if (i < end) i++
                continue
            }
            if (ch == '(') depth++
            else if (ch == ')') depth--
            else if (ch == '|' && depth == 0) {
                parts += pattern.substring(segStart, i)
                segStart = i + 1
            }
            i++
        }
        parts += pattern.substring(segStart, end)
        return parts
    }

    fun hasAmbiguousAlternation(start: Int, end: Int): Boolean {
        val parts = splitAlternation(start, end)
        if (parts.size > 1) {
            if (parts.any { it.isEmpty() }) return true
            for (a in parts.indices) for (b in a + 1 until parts.size) {
                val x = parts[a]
                val y = parts[b]
                if (x.startsWith(y) || y.startsWith(x)) return true
            }
        }
        var i = start
        while (i < end) {
            val ch = pattern[i]
            if (ch == '\\') { i += 2; continue }
            if (ch == '[') {
                i++
                while (i < end && pattern[i] != ']') { if (pattern[i] == '\\') i++; i++ }
                if (i < end) i++
                continue
            }
            if (ch == '(') {
                val close = findClose(i, end)
                if (close < 0) { i++; continue }
                if (hasAmbiguousAlternation(groupBodyStart(i, close), close)) return true
                i = close + 1
                continue
            }
            i++
        }
        return false
    }

    var prevWildcard = false
    var i = 0
    while (i < n) {
        val ch = pattern[i]
        if (ch == '\\') { prevWildcard = false; i += 2; continue }
        if (ch == '[') {
            prevWildcard = false
            i++
            while (i < n && pattern[i] != ']') { if (pattern[i] == '\\') i++; i++ }
            if (i < n) i++
            val q = quantifierAt(i, n)
            i = q?.first ?: i
            continue
        }
        if (ch == '(') {
            val close = findClose(i, n)
            if (close < 0) { prevWildcard = false; i++; continue }
            val q = quantifierAt(close + 1, n)
            if (q != null) {
                // A quantified group whose body contains a quantifier or ambiguous alternation is ReDoS-prone.
                val bodyStart = groupBodyStart(i, close)
                if (containsQuantifier(bodyStart, close) || hasAmbiguousAlternation(bodyStart, close)) return true
            }
            prevWildcard = false
            i = q?.first ?: (close + 1)
            continue
        }
        if (ch == '.') {
            val q = quantifierAt(i + 1, n)
            val unbounded = q != null && q.second
            if (unbounded && prevWildcard) return true
            prevWildcard = unbounded
            i = q?.first ?: (i + 1)
            continue
        }
        prevWildcard = false
        val q = quantifierAt(i + 1, n)
        i = q?.first ?: (i + 1)
    }
    return false
}

private val DATE_OFFSET_RE = Regex("^([ar])(\\d+)([smhdwMy])$")

private fun applyKwgtDateOffset(baseMs: Long, spec: String): Long? {
    val m = DATE_OFFSET_RE.matchEntire(spec) ?: return null
    val sign = if (m.groupValues[1] == "a") 1 else -1
    val amount = m.groupValues[2].toIntOrNull() ?: return null
    val unit = m.groupValues[3]
    val cal = java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply { timeInMillis = baseMs }
    when (unit) {
        "s" -> cal.add(Calendar.SECOND, sign * amount)
        "m" -> cal.add(Calendar.MINUTE, sign * amount)
        "h" -> cal.add(Calendar.HOUR_OF_DAY, sign * amount)
        "d" -> cal.add(Calendar.DAY_OF_YEAR, sign * amount)
        "w" -> cal.add(Calendar.WEEK_OF_YEAR, sign * amount)
        "M" -> cal.add(Calendar.MONTH, sign * amount)
        "y" -> cal.add(Calendar.YEAR, sign * amount)
    }
    return cal.timeInMillis
}

private fun parseIsoDateMs(dateStr: String): Long? {
    val p = dateStr.split('-')
    if (p.size != 3) return null
    val y = p[0].toIntOrNull() ?: return null
    val mo = (p[1].toIntOrNull() ?: return null) - 1
    val d = p[2].toIntOrNull() ?: return null
    return java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply {
        clear()
        set(y, mo, d, 0, 0, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

private val ONES_WORDS =
    arrayOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen", "sixteen", "seventeen", "eighteen", "nineteen")
private val TENS_WORDS = arrayOf("", "", "twenty", "thirty", "forty", "fifty", "sixty", "seventy", "eighty", "ninety")

fun numberToWords(nIn: Int): String = numberToWordsLong(nIn.toLong())

private fun numberToWordsLong(nIn: Long): String {
    if (nIn < 0) return "minus ${numberToWordsLong(-nIn)}"
    return when {
        nIn < 20 -> ONES_WORDS[nIn.toInt()]
        nIn < 100 -> {
            val t = TENS_WORDS[(nIn / 10).toInt()]
            val o = (nIn % 10).toInt()
            if (o == 0) t else "$t ${ONES_WORDS[o]}"
        }
        nIn < 1000 -> {
            val h = "${ONES_WORDS[(nIn / 100).toInt()]} hundred"
            val rem = (nIn % 100).toInt()
            if (rem == 0) h else "$h ${numberToWordsLong(rem.toLong())}"
        }
        nIn < 1_000_000 -> {
            val th = "${numberToWordsLong(nIn / 1000)} thousand"
            val rem = (nIn % 1000).toInt()
            if (rem == 0) th else "$th ${numberToWordsLong(rem.toLong())}"
        }
        else -> nIn.toString()
    }
}

private fun toOrdinal(n: Int): String {
    val mod100 = abs(n) % 100
    val suf =
        if (mod100 in 11..13) "th"
        else when (abs(n) % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
    return "$n$suf"
}

/** Pure-JVM HSL color adjustment for KWGT `ce(color, lum|sat|comp, delta)`. */
private fun adjustHslHex(hex: String, dHue: Float = 0f, dSat: Float = 0f, dLum: Float = 0f): String {
    val c = FormulaEngine.parseHexColor(hex) ?: return hex
    val a = (c ushr 24) and 0xFF
    val r = ((c ushr 16) and 0xFF) / 255f
    val g = ((c ushr 8) and 0xFF) / 255f
    val b = (c and 0xFF) / 255f
    val max = maxOf(r, g, b)
    val min = minOf(r, g, b)
    val d = max - min
    var l = (max + min) * 0.5f
    var s = if (d < 1e-5f) 0f else d / (1f - abs(2f * l - 1f))
    var h =
        when {
            d < 1e-5f -> 0f
            max == r -> 60f * (((g - b) / d) % 6f)
            max == g -> 60f * (((b - r) / d) + 2f)
            else -> 60f * (((r - g) / d) + 4f)
        }
    if (h < 0f) h += 360f
    h = (h + dHue) % 360f
    if (h < 0f) h += 360f
    s = (s + dSat).coerceIn(0f, 1f)
    l = (l + dLum).coerceIn(0f, 1f)

    val ch = (1f - abs(2f * l - 1f)) * s
    val x = ch * (1f - abs(((h / 60f) % 2f) - 1f))
    val m = l - ch * 0.5f
    val (r1, g1, b1) =
        when {
            h < 60f -> Triple(ch, x, 0f)
            h < 120f -> Triple(x, ch, 0f)
            h < 180f -> Triple(0f, ch, x)
            h < 240f -> Triple(0f, x, ch)
            h < 300f -> Triple(x, 0f, ch)
            else -> Triple(ch, 0f, x)
        }
    val ri = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val gi = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255)
    val bi = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255)
    return FormulaEngine.formatHexColor((a shl 24) or (ri shl 16) or (gi shl 8) or bi)
}

private fun evalTimerField(key: String, field: String, ctx: FormulaContext): String {
    val t = ctx.timers[key]
    val active = t != null && t.running && t.targetMs > ctx.nowMs
    val remMs =
        when {
            active -> (t!!.targetMs - ctx.nowMs).coerceAtLeast(0L)
            t != null && !t.running && t.remainingMs > 0L -> t.remainingMs
            else -> 0L
        }
    return when (field) {
        "running" -> active.toString()
        "state" ->
            when {
                active -> "RUNNING"
                t != null && !t.running && t.remainingMs > 0L -> "PAUSED"
                else -> "IDLE"
            }
        "remaining" -> {
            if (remMs <= 0L) "25:00"
            else {
                val sec = (remMs + 999L) / 1000L
                val h = sec / 3600L
                val m = (sec % 3600L) / 60L
                val s = sec % 60L
                if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
                else String.format(Locale.US, "%02d:%02d", m, s)
            }
        }
        else -> ""
    }
}

private fun formatRelative(deltaMs: Long): String {
    val totalMin = ((deltaMs + 59_999L) / 60_000L).coerceAtLeast(1L)
    val days = totalMin / 1440L
    val hours = (totalMin % 1440L) / 60L
    val mins = totalMin % 60L
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

private fun daysUntilIso(dateStr: String, nowMs: Long): Int? {
    val p = dateStr.trim().substringBefore('T').substringBefore(' ').split('-')
    if (p.size != 3) return null
    val y = p[0].toIntOrNull() ?: return null
    val m = (p[1].toIntOrNull() ?: return null) - 1
    val d = p[2].toIntOrNull() ?: return null
    val target =
        java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply {
            clear()
            set(y, m, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    val todayStart =
        java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    val days = kotlin.math.round((target.timeInMillis - todayStart.timeInMillis) / 86_400_000.0).toInt()
    return days.coerceAtLeast(0)
}

private fun daysSinceIso(dateStr: String, nowMs: Long): Int? {
    val p = dateStr.trim().substringBefore('T').substringBefore(' ').split('-')
    if (p.size != 3) return null
    val y = p[0].toIntOrNull() ?: return null
    val m = (p[1].toIntOrNull() ?: return null) - 1
    val d = p[2].toIntOrNull() ?: return null
    val start =
        java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply {
            clear()
            set(y, m, d, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
    val todayStart =
        java.util.GregorianCalendar(TimeZone.getDefault(), Locale.US).apply {
            timeInMillis = nowMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    val days = kotlin.math.round((todayStart.timeInMillis - start.timeInMillis) / 86_400_000.0).toInt()
    return days.coerceAtLeast(0)
}

private fun formatNumber(value: Double, decimals: Int, grouping: Boolean): String {
    if (!value.isFinite()) return "0"
    return if (grouping) {
        String.format(Locale.US, "%,.${decimals}f", value)
    } else {
        String.format(Locale.US, "%.${decimals}f", value)
    }
}

private fun compactNumber(value: Double): String {
    if (!value.isFinite()) return "0"
    val av = abs(value)
    return when {
        av >= 1_000_000_000.0 -> String.format(Locale.US, "%.1fB", value / 1_000_000_000.0).replace(".0B", "B")
        av >= 1_000_000.0 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0).replace(".0M", "M")
        av >= 1_000.0 -> String.format(Locale.US, "%.1fk", value / 1_000.0).replace(".0k", "k")
        else -> formatNumber(value, if (value == floor(value)) 0 else 1, false)
    }
}

private fun formatDuration(seconds: Long, style: String): String {
    val s = seconds.coerceAtLeast(0L)
    val h = s / 3600L
    val m = (s % 3600L) / 60L
    val sec = s % 60L
    return when (style) {
        "clock" ->
            if (h > 0L) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
            else String.format(Locale.US, "%d:%02d", m, sec)
        "long" -> {
            val parts = ArrayList<String>(3)
            if (h > 0L) parts += if (h == 1L) "1 hour" else "$h hours"
            if (m > 0L) parts += if (m == 1L) "1 minute" else "$m minutes"
            if (sec > 0L || parts.isEmpty()) parts += if (sec == 1L) "1 second" else "$sec seconds"
            parts.joinToString(" ")
        }
        else -> {
            val parts = ArrayList<String>(3)
            if (h > 0L) parts += "${h}h"
            if (m > 0L) parts += "${m}m"
            if (sec > 0L || parts.isEmpty()) parts += "${sec}s"
            parts.joinToString(" ")
        }
    }
}

private fun capitalizeWords(s: String): String =
    s.split(' ').joinToString(" ") { w ->
        w.lowercase(Locale.US).replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString() }
    }

private fun applyAlphaHex(hex: String, pct: Float): String {
    val argb = FormulaEngine.parseHexColor(hex) ?: return hex
    val a = ((pct.coerceIn(0f, 100f) / 100f) * 255f).roundToInt().coerceIn(0, 255)
    return FormulaEngine.formatHexColor((a shl 24) or (argb and 0x00FFFFFF))
}

private fun mixHex(hex1: String, hex2: String, pct: Float): String {
    val c1 = FormulaEngine.parseHexColor(hex1) ?: return hex1
    val c2 = FormulaEngine.parseHexColor(hex2) ?: return hex1
    val t = (pct.coerceIn(0f, 100f) / 100f)
    fun lerp(a: Int, b: Int) = (a + (b - a) * t).roundToInt().coerceIn(0, 255)
    val a = lerp((c1 ushr 24) and 0xFF, (c2 ushr 24) and 0xFF)
    val r = lerp((c1 ushr 16) and 0xFF, (c2 ushr 16) and 0xFF)
    val g = lerp((c1 ushr 8) and 0xFF, (c2 ushr 8) and 0xFF)
    val b = lerp(c1 and 0xFF, c2 and 0xFF)
    return FormulaEngine.formatHexColor((a shl 24) or (r shl 16) or (g shl 8) or b)
}

private fun contrastHex(bgHex: String): String {
    val c = FormulaEngine.parseHexColor(bgHex) ?: return "#1A1B1D"
    val r = ((c ushr 16) and 0xFF) / 255.0
    val g = ((c ushr 8) and 0xFF) / 255.0
    val b = (c and 0xFF) / 255.0
    val lum = 0.2126 * r + 0.7152 * g + 0.0722 * b
    return if (lum > 0.54) "#1A1B1D" else "#F7F5F0"
}

/** Extracts a simple dot/index path (`a.b.0.c` or `$.a.b[0].c`) from a JSON payload. */
fun extractJsonPath(rawJson: String, path: String): String {
    val cleaned = path.trim().removePrefix("$.").removePrefix("$")
    if (cleaned.isEmpty()) return rawJson.take(128)
    val parts = cleaned.replace("[", ".").replace("]", "").split('.').filter { it.isNotEmpty() }
    var cur: Any? =
        runCatching {
            val t = rawJson.trim()
            if (t.startsWith("[")) JSONArray(t) else JSONObject(t)
        }.getOrNull() ?: return ""
    for (p in parts) {
        cur =
            when (cur) {
                is JSONObject -> if (cur.has(p) && !cur.isNull(p)) cur.opt(p) else null
                is JSONArray -> p.toIntOrNull()?.let { idx -> if (idx in 0 until cur.length()) cur.opt(idx) else null }
                else -> null
            }
        if (cur == null) return ""
    }
    return cur.toString().take(160)
}
