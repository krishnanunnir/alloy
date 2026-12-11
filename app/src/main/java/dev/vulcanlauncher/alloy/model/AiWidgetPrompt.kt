package dev.vulcanlauncher.alloy.model

/**
 * Generates compact, high-precision prompts + schema instructions so any LLM (ChatGPT, Claude, Gemini)
 * can author or tweak a complete `vwgt-1` widget as a `.json` file or pasteable JSON block.
 */
object AiWidgetPrompt {
    fun buildNewWidgetPrompt(userIdea: String = "<describe the widget you want, e.g. 4x2 Swiss clock + battery ring + next calendar event>"): String =
        """
Create a Alloy JSON file (`vwgt-1` format) for this widget idea:
$userIdea

Return ONLY valid JSON (no explanation). Follow this exact schema:

{
  "format": "vwgt",
  "v": 1,
  "id": "lowercase_id",
  "name": "Widget Name",
  "category": "Custom",
  "w": 328,
  "h": 160,
  "scaleMode": "fit",
  "bg": {
    "fill": { "mode": "solid|linear|radial|none", "color": "#F7F5F0", "endColor": "#EDEAE4", "angle": 135 },
    "radius": 24,
    "stroke": { "w": 1, "color": "#221A1B1D" },
    "pad": 16
  },
  "globals": [
    { "name": "accent", "type": "color|text|number|switch|list|tz|font|image", "label": "Accent", "value": "#E8721C" }
  ],
  "root": {
    "id": "root",
    "type": "overlap",
    "name": "Root",
    "t": { "anchor": "c", "w": "match", "h": "match" },
    "children": [ ...layers ]
  },
  "rootTouch": { "type": "open_editor" }
}

Layer common fields:
- "id": unique lowercase id, "name": readable label
- "t": { "anchor": "tl|tc|tr|cl|c|cr|bl|bc|br", "x": "0", "y": "0", "w": "wrap|match|120|50%", "h": "wrap|match|48|50%", "rot": "0", "alpha": "100", "vis": "1" }
- "touch": { "type": "none|launch_app|toggle_global|cycle_global|set_global|counter_step|counter_reset|timer_toggle|timer_reset|media|volume_step|broadcast|api_call|toggle_flashlight|launch_intent|pager|open_clock|open_calendar|refresh|copy|open_url|open_editor", "target": "...", "arg": "...", "label": "...", "haptic": false, "data": "...", "pkg": "...", "cls": "...", "extras": {}, "chain": [ ...extra TouchActions ] }

Layer types (all 11):
1. "overlap": { "clip": false, "clipRadius": 0, "children": [...] }
2. "stack": { "dir": "v|h", "align": "start|center|end", "dist": "packed|between|equal", "gap": 6, "children": [...] }
3. "text": { "text": "${'$'}df(HH:mm)${'$'} (supports BBCode: [b]bold[/b] [i]italic[/i] [u]under[/u] [s]strike[/s] [c=#E8721C]color[/c] [size=1.3]big[/size] [sup]x[/sup] [sub]y[/sub])", "font": "sans|serif|mono|condensed|asset:font.ttf", "weight": 400, "size": 24, "color": "#1A1B1D", "align": "left|center|right", "ls": 0.0, "maxLines": 1, "case": "none|upper|lower|cap", "arcR": 0 }
4. "shape": { "kind": "rect|round_rect|circle|oval|arc|pie|triangle|polygon|star|squircle|rhombus|capsule|line", "radius": 16, "radii": [16,16,4,4], "startAngle": "-90", "sweepAngle": "270", "fill": { "mode": "solid|linear|radial|none", "color": "#EDEAE4", "endColor": "#E8721C" }, "stroke": { "w": 0, "color": "#00000000" }, "clipMode": "normal|clip_next|clip_all|clear", "blend": "normal|multiply|screen|overlay|darken|lighten|add|xor" }
5. "progress": { "kind": "linear|ring|arc|seg_bar|seg_ring|dots", "value": "${'$'}bi(level)${'$'}", "min": "0", "max": "100", "thickness": 8, "segments": 12, "track": "#241A1B1D", "fill": "#E8721C", "dotSeries": "year.months|week.days|counter.week:key", "dotLabels": ["J","F",...] }
6. "clock": { "style": "braun|swiss|minimal|dots", "tz": "", "brand": "VULCAN", "showDate": true, "showSec": false, "tick": "#1A1B1D", "hand": "#1A1B1D", "accent": "#E8721C" }
7. "chart": { "kind": "line|area|bars|step", "source": "battery.history|ram.history|weather.hourly_temp|weather.hourly_rain|weather.daily_max|10,20,15,30", "stroke": "#1A1B1D", "accent": "#E8721C", "smooth": true }
8. "icon": { "icon": "sun|moon|cloud|partly_cloudy|rain|storm|snow|wind|droplet|flame|bolt|battery|clock|alarm|calendar|play|pause|prev|next|music|bell|wifi|cpu|globe|refresh|plus|check|star|heart|rss|timer|coffee|svg:M...", "color": "#1A1B1D" }
9. "image": { "source": "${'$'}mi(cover)${'$'} or https://... or asset:...", "scale": "cover|contain|fill", "mask": "none|round_rect|circle|squircle", "radius": 14, "blur": 0, "sat": 100, "bright": 0, "contrast": 100, "gray": false, "sepia": false, "invert": false, "blend": "normal|multiply|screen|overlay" }
10. "komponent": { "globals": [...], "children": [...] }
11. "calendar": { "monday": true, "header": true, "headerFmt": "MMMM yyyy", "text": "#1A1B1D", "muted": "#8862666D", "accent": "#E8721C", "todayText": "#FFFFFF", "weekend": "#62666D" }

Formulas (${'$'}...${'$'} — usable in text, color, value, x, y, rot, alpha, vis, and inside Globals):
- Time & Date Math: ${'$'}df(HH:mm)${'$'}, ${'$'}df("EEE", "a1d")${'$'} (a/r + s/m/h/d/w/M/y), ${'$'}tf("a3h")${'$'}, ${'$'}dp(year1)${'$'}, ${'$'}dp(day)${'$'}, ${'$'}dp(greeting)${'$'}, ${'$'}tz("Asia/Tokyo", 24h)${'$'}, ${'$'}countdown("2026-12-31")${'$'}
- Astronomy (offline): ${'$'}ai(sunrise)${'$'}, ${'$'}ai(sunset)${'$'}, ${'$'}ai(dawn)${'$'}, ${'$'}ai(dusk)${'$'}, ${'$'}ai(daylight)${'$'}, ${'$'}ai(isday)${'$'}, ${'$'}ai(mphase)${'$'}, ${'$'}ai(millum)${'$'}, ${'$'}ai(season)${'$'}
- Battery & System: ${'$'}bi(level)${'$'}, ${'$'}bi(charging)${'$'}, ${'$'}bi(status)${'$'}, ${'$'}bi(bolt)${'$'}, ${'$'}bi(temp)${'$'}, ${'$'}rm(mempct)${'$'}, ${'$'}rm(memused)${'$'}, ${'$'}rm(memtot)${'$'}, ${'$'}rm(stfree)${'$'}, ${'$'}rm(uptime)${'$'}, ${'$'}si(alarm)${'$'}, ${'$'}si(accent)${'$'}, ${'$'}si(surface)${'$'}, ${'$'}si(torch)${'$'}
- Connectivity & Location: ${'$'}nc(wifi)${'$'}, ${'$'}nc(dtypes)${'$'}, ${'$'}nc(bt)${'$'}, ${'$'}nc(airplane)${'$'}, ${'$'}li(city)${'$'}, ${'$'}li(lat)${'$'}, ${'$'}li(lon)${'$'}
- Media/Notif/Cal: ${'$'}mi(title)${'$'}, ${'$'}mi(artist)${'$'}, ${'$'}mi(state)${'$'}, ${'$'}mi(icon)${'$'}, ${'$'}mi(cover)${'$'}, ${'$'}bp(dominant, "#1E2024")${'$'}, ${'$'}ni(count)${'$'}, ${'$'}ci(title, 0)${'$'}, ${'$'}ci(start, 0)${'$'}, ${'$'}ci(in, 0)${'$'}
- State, Globals & Tasker: ${'$'}gv(accent)${'$'}, ${'$'}lv(x, 42)${'$'}, ${'$'}br(tasker, status)${'$'}, ${'$'}st(counter, water)${'$'}, ${'$'}st(streak, water)${'$'}, ${'$'}st(timer, focus)${'$'}, ${'$'}st(timer_state, focus)${'$'}
- Weather & AQI (Open-Meteo): ${'$'}wi(temp)${'$'}, ${'$'}wi(cond)${'$'}, ${'$'}wi(icon)${'$'}, ${'$'}wi(city)${'$'}, ${'$'}wi(rain)${'$'}, ${'$'}wf(0, max)${'$'}, ${'$'}wf(1, day)${'$'}, ${'$'}aq(aqi)${'$'}, ${'$'}aq(label)${'$'}, ${'$'}aq(pm25)${'$'}, ${'$'}aq(uv)${'$'}
- 3rd-Party APIs & Web/RSS: ${'$'}api("github", "stargazers_count")${'$'}, ${'$'}api_len("todoist", "")${'$'}, ${'$'}api_age("github")${'$'}, ${'$'}rss("https://...", 0, title)${'$'}, ${'$'}wg("https://...", json, "a.b.0")${'$'}
- Loops, Text, Math & Color: ${'$'}fl(1, 5, "i+1", "i", " · ")${'$'}, ${'$'}tc(n2w, df(h))${'$'}, ${'$'}tc(ord, df(d))${'$'}, ${'$'}tc(reg/split/count, ...)${'$'}, ${'$'}mu(sin/cos/tan/ln/log/h2d/d2h, ...)${'$'}, ${'$'}ce(gv(accent), lum, 15)${'$'}, ${'$'}if(bi(level)<20, "#D93025", gv(accent))${'$'}, ${'$'}alpha("#1A1B1D", 60)${'$'}, ${'$'}mix("#000000","#FFFFFF",50)${'$'}, ${'$'}contrast("#1A1B1D")${'$'}

Design guidelines:
- Standard widget design sizes: 1x1 = 80x80, 2x2 = 160x160, 4x1 = 328x82, 4x2 = 328x160, 4x4 = 328x328, 5x2 = 380x160.
- Prefer StackGroup ("v" / "h") with "dist": "between" or "equal" so elements never overlap.
- Use Globals for accent color and key labels so the user can customize in 1 tap.
        """.trimIndent()

    fun buildTweakWidgetPrompt(doc: WidgetDocument, request: String = "<describe what to change>"): String {
        val currentJson = WidgetCodec.encodeJson(doc, pretty = true)
        return """
Update this Alloy (`vwgt-1`) JSON according to my request:
$request

Return ONLY the complete updated valid JSON (keep `"format": "vwgt"` and `"v": 1`).

Current widget JSON:
```json
$currentJson
```
        """.trimIndent()
    }

    fun buildFixPrompt(badJson: String, errorReason: String): String =
        """
The Alloy (`vwgt-1`) JSON you gave failed validation with error: `$errorReason`.
Please fix it and return ONLY valid JSON with `"format": "vwgt"`, `"v": 1`, and a `"root"` OverlapGroup (`"type": "overlap"`, `"children": [...]`).

Previous output:
```
${badJson.take(4000)}
```
        """.trimIndent()
}
