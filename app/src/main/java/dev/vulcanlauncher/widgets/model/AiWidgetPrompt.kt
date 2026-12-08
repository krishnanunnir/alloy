package dev.vulcanlauncher.widgets.model

/**
 * Generates compact, high-precision prompts + schema instructions so any LLM (ChatGPT, Claude, Gemini)
 * can author or tweak a complete `vwgt-1` widget as a `.json` file or pasteable JSON block.
 */
object AiWidgetPrompt {
    fun buildNewWidgetPrompt(userIdea: String = "<describe the widget you want, e.g. 4x2 Swiss clock + battery ring + next calendar event>"): String =
        """
Create a Vulcan Widgets JSON file (`vwgt-1` format) for this widget idea:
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
    { "name": "accent", "type": "color|text|number|switch|list|tz", "label": "Accent", "value": "#E8721C" }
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
- "touch": { "type": "none|launch_app|toggle_global|cycle_global|counter_step|counter_reset|timer_toggle|timer_reset|media|refresh|copy|open_url|open_editor", "target": "...", "arg": "...", "label": "..." }

Layer types (all 10):
1. "overlap": { "clip": false, "clipRadius": 0, "children": [...] }
2. "stack": { "dir": "v|h", "align": "start|center|end", "dist": "packed|between|equal", "gap": 6, "children": [...] }
3. "text": { "text": "${'$'}df(HH:mm)${'$'}", "font": "sans|serif|mono|condensed", "weight": 400, "size": 24, "color": "#1A1B1D", "align": "left|center|right", "ls": 0.0, "maxLines": 1, "case": "none|upper|lower|cap", "arcR": 0 }
4. "shape": { "kind": "rect|round_rect|circle|oval|arc|pie|triangle|polygon|star|squircle|line", "radius": 16, "startAngle": "-90", "sweepAngle": "270", "fill": { "mode": "solid|linear|radial|none", "color": "#EDEAE4", "endColor": "#E8721C" }, "stroke": { "w": 0, "color": "#00000000" }, "clipMode": "normal|clip_next|clip_all|clear" }
5. "progress": { "kind": "linear|ring|arc|seg_bar|seg_ring|dots", "value": "${'$'}bi(level)${'$'}", "min": "0", "max": "100", "thickness": 8, "segments": 12, "track": "#241A1B1D", "fill": "#E8721C", "dotSeries": "year.months|week.days|counter.week:key", "dotLabels": ["J","F",...] }
6. "clock": { "style": "braun|swiss|minimal|dots", "tz": "", "brand": "VULCAN", "showDate": true, "showSec": false, "tick": "#1A1B1D", "hand": "#1A1B1D", "accent": "#E8721C" }
7. "chart": { "kind": "line|area|bars|step", "source": "battery.history|ram.history|weather.hourly_temp|weather.hourly_rain|weather.daily_max|10,20,15,30", "stroke": "#1A1B1D", "accent": "#E8721C", "smooth": true }
8. "icon": { "icon": "sun|moon|cloud|partly_cloudy|rain|storm|snow|wind|droplet|flame|bolt|battery|clock|alarm|calendar|play|pause|prev|next|music|bell|wifi|cpu|globe|refresh|plus|check|star|heart|rss|timer|coffee|svg:M...", "color": "#1A1B1D" }
9. "image": { "source": "${'$'}mi(cover)${'$'}", "scale": "cover|contain|fill", "mask": "none|round_rect|circle|squircle", "radius": 14 }
10. "komponent": { "globals": [...], "children": [...] }

Formulas (${'$'}...${'$'} — usable in text, color, value, x, y, rot, alpha, vis):
- Time: ${'$'}df(HH:mm)${'$'}, ${'$'}df("EEE, MMM d")${'$'}, ${'$'}dp(year1)${'$'}, ${'$'}dp(day)${'$'}, ${'$'}dp(greeting)${'$'}, ${'$'}tz("Asia/Tokyo", 24h)${'$'}, ${'$'}countdown("2026-12-31")${'$'}
- Battery: ${'$'}bi(level)${'$'}, ${'$'}bi(charging)${'$'}, ${'$'}bi(status)${'$'}, ${'$'}bi(bolt)${'$'}, ${'$'}bi(temp)${'$'}
- System: ${'$'}rm(mempct)${'$'}, ${'$'}rm(memused)${'$'}, ${'$'}rm(memtot)${'$'}, ${'$'}rm(stfree)${'$'}, ${'$'}rm(uptime)${'$'}, ${'$'}si(alarm)${'$'}, ${'$'}si(accent)${'$'}, ${'$'}si(surface)${'$'}
- Media/Notif/Cal: ${'$'}mi(title)${'$'}, ${'$'}mi(artist)${'$'}, ${'$'}mi(state)${'$'}, ${'$'}mi(icon)${'$'}, ${'$'}mi(cover)${'$'}, ${'$'}bp(dominant, "#1E2024")${'$'}, ${'$'}ni(count)${'$'}, ${'$'}ci(title, 0)${'$'}, ${'$'}ci(start, 0)${'$'}, ${'$'}ci(in, 0)${'$'}
- State/Globals: ${'$'}gv(accent)${'$'}, ${'$'}st(counter, water)${'$'}, ${'$'}st(streak, water)${'$'}, ${'$'}st(timer, focus)${'$'}, ${'$'}st(timer_state, focus)${'$'}
- Weather (Open-Meteo): ${'$'}wi(temp)${'$'}, ${'$'}wi(cond)${'$'}, ${'$'}wi(icon)${'$'}, ${'$'}wi(city)${'$'}, ${'$'}wi(rain)${'$'}, ${'$'}wf(0, max)${'$'}, ${'$'}wf(1, day)${'$'}
- Web/RSS: ${'$'}rss("https://...", 0, title)${'$'}, ${'$'}wg("https://...", "a.b.0")${'$'}
- Logic & Color: ${'$'}if(bi(level)<20, "#D93025", gv(accent))${'$'}, ${'$'}alpha("#1A1B1D", 60)${'$'}, ${'$'}mix("#000000","#FFFFFF",50)${'$'}, ${'$'}contrast("#1A1B1D")${'$'}

Design guidelines:
- Standard widget design sizes: 2x2 = 160x160, 4x1 = 328x82, 4x2 = 328x160, 4x4 = 328x328.
- Prefer StackGroup ("v" / "h") with "dist": "between" or "equal" so elements never overlap.
- Use Globals for accent color and key labels so the user can customize in 1 tap.
        """.trimIndent()

    fun buildTweakWidgetPrompt(doc: WidgetDocument, request: String = "<describe what to change>"): String {
        val currentJson = WidgetCodec.encodeJson(doc, pretty = true)
        return """
Update this Vulcan Widgets (`vwgt-1`) JSON according to my request:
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
The Vulcan Widgets (`vwgt-1`) JSON you gave failed validation with error: `$errorReason`.
Please fix it and return ONLY valid JSON with `"format": "vwgt"`, `"v": 1`, and a `"root"` OverlapGroup (`"type": "overlap"`, `"children": [...]`).

Previous output:
```
${badJson.take(4000)}
```
        """.trimIndent()
}
