package dev.vulcanlauncher.widgets.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.widgets.formula.FormulaContext
import dev.vulcanlauncher.widgets.formula.FormulaEngine
import dev.vulcanlauncher.widgets.model.GlobalVar
import dev.vulcanlauncher.widgets.ui.theme.VulcanStage

private data class FormulaSnippet(val expr: String, val label: String)

/** KWGT-style modal Formula Editor with real-time evaluated output banner and categorized live-value chips. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FormulaEditorSheet(
    title: String,
    initialValue: String,
    globals: List<GlobalVar>,
    ctx: FormulaContext,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit,
) {
    var text by remember(initialValue) { mutableStateOf(initialValue) }
    val mergedCtx = remember(ctx, globals) {
        val gMap = LinkedHashMap<String, String>(ctx.globals)
        for (g in globals) gMap[g.name] = g.value
        ctx.copy(globals = gMap)
    }
    val diag = remember(text, mergedCtx) { FormulaEngine.evalWithDiagnostics(text, mergedCtx) }
    val categories = remember {
        listOf("Globals", "Time", "Battery", "System", "Weather", "Media", "Calendar", "State", "Logic & Color", "Web/RSS")
    }
    var selectedCat by remember { mutableStateOf("Time") }

    val snippets: List<FormulaSnippet> =
        remember(selectedCat, globals) {
            when (selectedCat) {
                "Globals" -> globals.map { g -> FormulaSnippet("\$gv(${g.name})\$", g.label) }
                "Time" ->
                    listOf(
                        FormulaSnippet("\$df(HH:mm)\$", "24-hour clock"),
                        FormulaSnippet("\$df(\"h:mm a\")\$", "12-hour clock"),
                        FormulaSnippet("\$df(\"EEE, MMM d\")\$", "Short date"),
                        FormulaSnippet("\$dp(year1)\$%", "Year progress %"),
                        FormulaSnippet("\$dp(day)\$%", "Day progress %"),
                        FormulaSnippet("\$dp(greeting)\$", "Time greeting"),
                        FormulaSnippet("\$tz(\"Asia/Tokyo\", 24h)\$", "World clock (Tokyo)"),
                        FormulaSnippet("\$countdown(\"2026-12-31\")\$", "Days until date"),
                    )
                "Battery" ->
                    listOf(
                        FormulaSnippet("\$bi(level)\$%", "Battery percent"),
                        FormulaSnippet("\$bi(status)\$", "Battery status"),
                        FormulaSnippet("\$bi(bolt)\$", "Charging bolt"),
                        FormulaSnippet("\$bi(temp)\$°C", "Battery temp °C"),
                        FormulaSnippet("\$bi(volts)\$V", "Battery voltage"),
                    )
                "System" ->
                    listOf(
                        FormulaSnippet("\$rm(mempct)\$%", "RAM used %"),
                        FormulaSnippet("\$rm(memused)\$/\$rm(memtot)\$ GB", "RAM used / total"),
                        FormulaSnippet("\$rm(stfree)\$ GB", "Free storage"),
                        FormulaSnippet("\$rm(uptime)\$", "Device uptime"),
                        FormulaSnippet("\$si(alarm)\$", "Next alarm"),
                        FormulaSnippet("\$si(accent)\$", "Material You accent"),
                        FormulaSnippet("\$si(surface)\$", "Material You surface"),
                    )
                "Weather" ->
                    listOf(
                        FormulaSnippet("\$wi(temp)\$°", "Current temp °C"),
                        FormulaSnippet("\$wi(cond)\$", "Condition text"),
                        FormulaSnippet("\$wi(icon)\$", "Weather icon key"),
                        FormulaSnippet("\$wi(city)\$", "Weather city"),
                        FormulaSnippet("\$wi(rain)\$%", "Rain probability"),
                        FormulaSnippet("\$wf(1, day)\$ \$wf(1, max)\$°", "Tomorrow forecast"),
                    )
                "Media" ->
                    listOf(
                        FormulaSnippet("\$mi(title)\$", "Track title"),
                        FormulaSnippet("\$mi(artist)\$", "Track artist"),
                        FormulaSnippet("\$mi(state)\$", "Playback state"),
                        FormulaSnippet("\$mi(icon)\$", "Play/Pause icon"),
                        FormulaSnippet("\$mi(cover)\$", "Album art key"),
                        FormulaSnippet("\$bp(vibrant)\$", "Album art vibrant color"),
                        FormulaSnippet("\$bp(dominant, \"#1E2024\")\$", "Album art dominant"),
                    )
                "Calendar" ->
                    listOf(
                        FormulaSnippet("\$ci(title, 0)\$", "Next event title"),
                        FormulaSnippet("\$ci(start, 0)\$", "Next event start"),
                        FormulaSnippet("\$ci(in, 0)\$", "Time until event"),
                        FormulaSnippet("\$ci(count)\$", "Events today count"),
                        FormulaSnippet("\$ni(count)\$", "Unread notifications"),
                    )
                "State" ->
                    listOf(
                        FormulaSnippet("\$st(counter, water)\$", "Counter value"),
                        FormulaSnippet("\$st(streak, water)\$d", "Counter streak"),
                        FormulaSnippet("\$st(timer, focus)\$", "Timer remaining"),
                        FormulaSnippet("\$st(timer_state, focus)\$", "Timer state"),
                    )
                "Logic & Color" ->
                    listOf(
                        FormulaSnippet("\$if(bi(level) < 20, \"#D93025\", \"#E8721C\")\$", "Conditional color"),
                        FormulaSnippet("\$alpha(gv(accent), 25)\$", "25% alpha tint"),
                        FormulaSnippet("\$mix(\"#1A1B1D\", \"#FFFFFF\", 50)\$", "Mix two colors"),
                        FormulaSnippet("\$contrast(\"#1A1B1D\")\$", "Auto contrast ink"),
                        FormulaSnippet("\$clamp(bi(level), 0, 100)\$", "Clamp number"),
                    )
                else ->
                    listOf(
                        FormulaSnippet("\$rss(\"https://hnrss.org/frontpage\", 0, title)\$", "RSS headline #1"),
                        FormulaSnippet("\$wg(\"https://api.example.com/data\", \"value\")\$", "JSON path fetch"),
                    )
            }
        }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Formula · $title", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                    Button(onClick = { onApply(text) }) { Text("Apply") }
                }
            }

            // Live evaluation preview bar (KWGT signature UX)
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (diag.error != null) Color(0xFFFDECEA) else VulcanStage)
                        .padding(12.dp),
            ) {
                Text(
                    if (diag.error != null) "SYNTAX ERROR" else "LIVE PREVIEW",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (diag.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = diag.error ?: diag.value.ifEmpty { "(empty)" },
                    fontFamily = FontFamily.Monospace,
                    fontSize = 14.sp,
                    color = if (diag.error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Expression (\$...\$)") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                minLines = 2,
                maxLines = 4,
            )

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                for (cat in categories) {
                    FilterChip(
                        selected = selectedCat == cat,
                        onClick = { selectedCat = cat },
                        label = { Text(cat, fontSize = 12.sp) },
                    )
                }
            }

            Spacer(Modifier.height(6.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
                items(snippets) { s ->
                    val liveVal = remember(s.expr, mergedCtx) { FormulaEngine.evalTemplate(s.expr, mergedCtx) }
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clickable { text += s.expr }
                                .padding(vertical = 8.dp, horizontal = 4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.label, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                            Text(
                                liveVal.take(24).ifEmpty { "—" },
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.primary,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                        Text(
                            s.expr,
                            fontSize = 11.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
