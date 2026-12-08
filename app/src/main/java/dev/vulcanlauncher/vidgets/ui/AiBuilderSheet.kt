package dev.vulcanlauncher.vidgets.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.model.AiWidgetPrompt
import dev.vulcanlauncher.vidgets.model.CodecResult
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface

/**
 * In-app "Build with AI" workflow:
 * 1. Copy a compact self-contained prompt + `vwgt-1` schema (or current widget JSON for tweaking) into ChatGPT/Claude/Gemini.
 * 2. Paste the AI's response (even wrapped in markdown code fences) or import a `.json` file.
 * 3. If anything fails validation, copy a 1-tap Fix Prompt right back to the AI.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiBuilderSheet(
    currentDoc: WidgetDocument?,
    onDismiss: () -> Unit,
    onImportFile: () -> Unit,
    onImported: (WidgetDocument) -> Unit,
    onToast: (String) -> Unit,
) {
    val ctx = LocalContext.current
    var idea by remember { mutableStateOf("") }
    var pasted by remember { mutableStateOf("") }
    var lastError by remember { mutableStateOf<String?>(null) }

    fun copyToClipboard(label: String, text: String) {
        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText(label, text))
        onToast("$label copied — paste into any AI chat")
    }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = VidgetsSurface) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                if (currentDoc != null) "Tweak with AI" else "Build Widget with AI",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                "Generate or edit any widget as a plain JSON file using ChatGPT, Claude, or Gemini — no tiny-screen layout fiddling required.",
                fontSize = 12.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            OutlinedTextField(
                value = idea,
                onValueChange = { idea = it },
                label = { Text(if (currentDoc != null) "What to change (optional)" else "Describe your widget (optional)") },
                placeholder = { Text("e.g. 4x2 Swiss clock + next calendar meeting + battery bar") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val prompt =
                            if (currentDoc != null) {
                                AiWidgetPrompt.buildTweakWidgetPrompt(
                                    currentDoc,
                                    idea.trim().ifEmpty { "<describe what to change>" },
                                )
                            } else {
                                AiWidgetPrompt.buildNewWidgetPrompt(
                                    idea.trim().ifEmpty { "<describe the widget you want>" },
                                )
                            }
                        copyToClipboard(if (currentDoc != null) "AI tweak prompt" else "AI widget prompt", prompt)
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (currentDoc != null) "Copy Tweak Prompt" else "Copy AI Prompt", fontSize = 12.5.sp)
                }
                OutlinedButton(onClick = {
                    onDismiss()
                    onImportFile()
                }) {
                    Text("Import .json", fontSize = 12.5.sp)
                }
            }

            HorizontalDivider()

            Text("Paste AI JSON Output", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            OutlinedTextField(
                value = pasted,
                onValueChange = {
                    pasted = it
                    lastError = null
                },
                placeholder = { Text("Paste the AI's reply here (markdown fences are stripped automatically)") },
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6,
            )

            if (lastError != null) {
                Text("Validation error: $lastError", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        when (val res = WidgetCodec.decodeAny(pasted)) {
                            is CodecResult.Ok -> {
                                onImported(res.value)
                                onDismiss()
                            }
                            is CodecResult.Error -> lastError = res.reason
                        }
                    },
                    enabled = pasted.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Load Widget")
                }
                if (lastError != null) {
                    OutlinedButton(
                        onClick = {
                            copyToClipboard("AI fix prompt", AiWidgetPrompt.buildFixPrompt(pasted, lastError!!))
                        },
                    ) {
                        Text("Copy Fix Prompt", fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
