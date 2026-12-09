package dev.vulcanlauncher.vidgets.ui

import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.data.ApiConnection
import dev.vulcanlauncher.vidgets.data.BUILTIN_API_TEMPLATES
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobalt
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltSoft
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsError
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsGreen
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInk
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInkMuted
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsOutline
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurfaceTint

/**
 * Local-only vault & live JSON path tester for 3rd-party REST APIs (GitHub, CoinGecko, Todoist,
 * Home Assistant LAN, custom webhooks). Auth headers stay strictly on-device and never export.
 */
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import dev.vulcanlauncher.vidgets.model.ApiBlueprint

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiConnectionsSheet(
    state: VidgetsUiState,
    vm: VidgetsViewModel,
    prefillBlueprint: ApiBlueprint? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var editing by remember(prefillBlueprint) {
        mutableStateOf(
            prefillBlueprint?.let { bp ->
                val existing = state.apiConnections.firstOrNull { it.id.equals(bp.id, true) }
                existing ?: ApiConnection(
                    id = bp.id,
                    name = bp.name.ifBlank { bp.id },
                    url = bp.url.ifBlank { "https://" },
                    method = bp.method.ifBlank { "GET" },
                    headers = bp.headerNames.associateWith { "" }.ifEmpty { mapOf("Authorization" to "") },
                    body = bp.body,
                    allowLocalLan = bp.allowLocalLan,
                )
            },
        )
    }
    var liveDraftId by remember(editing) { mutableStateOf(editing?.id ?: "api") }
    var pathSearch by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = {
            vm.clearApiTestResult()
            onDismiss()
        },
        containerColor = VidgetsSurface,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (editing == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("3rd-Party API Connections", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                        Text(
                            "Use in any widget via \$api(\"id\", \"json.path\")\$. Tokens stay local and never export.",
                            fontSize = 11.5.sp,
                            color = VidgetsInkMuted,
                        )
                    }
                    Button(
                        onClick = {
                            vm.clearApiTestResult()
                            editing = ApiConnection(id = "my_api", name = "Custom API", url = "https://")
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add", fontSize = 12.sp)
                    }
                }

                // 1-tap starter templates
                Text("Quick Templates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInkMuted)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    for (tpl in BUILTIN_API_TEMPLATES) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                vm.clearApiTestResult()
                                editing = tpl
                            },
                            label = { Text(tpl.name, fontSize = 11.5.sp) },
                        )
                    }
                }

                HorizontalDivider(color = VidgetsOutline)

                if (state.apiConnections.isEmpty()) {
                    Text(
                        "No API connections yet. Pick a template above (like CoinGecko, GitHub, Todoist, or Home Assistant) or tap + Add.",
                        fontSize = 13.sp,
                        color = VidgetsInkMuted,
                    )
                } else {
                    for (c in state.apiConnections) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VidgetsSurfaceTint,
                            border = BorderStroke(1.dp, VidgetsOutline),
                            modifier = Modifier.fillMaxWidth().clickable {
                                vm.clearApiTestResult()
                                editing = c
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.name}  ·  ${c.method}", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = VidgetsInk)
                                    Text(
                                        "\$api(\"${c.id}\", \"...\")\$  ·  ${c.url}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = VidgetsInkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { vm.testApiConnection(c) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Test API", tint = VidgetsCobalt)
                                }
                                IconButton(
                                    onClick = { vm.deleteApiConnection(c.id) },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete API", tint = VidgetsInkMuted)
                                }
                            }
                        }
                    }
                }
            } else {
                val cur = editing!!
                var id by remember(cur) { mutableStateOf(cur.id) }
                var name by remember(cur) { mutableStateOf(cur.name) }
                var url by remember(cur) { mutableStateOf(cur.url) }
                var method by remember(cur) { mutableStateOf(cur.method) }
                var headerRows by remember(cur) {
                    mutableStateOf(
                        cur.headers.entries.map { it.key to it.value }.ifEmpty { listOf("Authorization" to "") },
                    )
                }
                var revealSecrets by remember(cur) { mutableStateOf(false) }
                var body by remember(cur) { mutableStateOf(cur.body) }
                var allowLan by remember(cur) { mutableStateOf(cur.allowLocalLan) }

                fun buildDraft(): ApiConnection {
                    val hdrs = LinkedHashMap<String, String>()
                    for ((k, v) in headerRows) {
                        if (k.isNotBlank() && v.isNotBlank()) hdrs[k.trim()] = v.trim()
                    }
                    val cleanId = id.trim().lowercase().filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }.ifEmpty { "api" }
                    liveDraftId = cleanId
                    return ApiConnection(
                        id = cleanId,
                        name = name.trim().ifEmpty { cleanId },
                        url = url.trim(),
                        method = method,
                        headers = hdrs,
                        body = body,
                        allowLocalLan = allowLan,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { editing = null; vm.clearApiTestResult() }) { Text("← Connections") }
                    Button(
                        onClick = {
                            vm.saveApiConnection(buildDraft())
                            editing = null
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk),
                    ) { Text("Save") }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = {
                            id = it
                            liveDraftId = it.trim().lowercase().ifEmpty { "api" }
                        },
                        label = { Text("Formula ID") },
                        singleLine = true,
                        modifier = Modifier.weight(0.45f),
                    )
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.weight(0.55f),
                    )
                }

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Endpoint URL (HTTPS, or HTTP with LAN enabled)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (m in listOf("GET", "POST", "PUT", "PATCH", "DELETE")) {
                        FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m, fontSize = 11.sp) })
                    }
                }

                // Multi-Header Editor with local secret masking
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Headers (encrypted locally)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInkMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        TextButton(onClick = { revealSecrets = !revealSecrets }) {
                            Text(if (revealSecrets) "Hide" else "Show", fontSize = 11.sp)
                        }
                        TextButton(onClick = { headerRows = headerRows + ("" to "") }) {
                            Text("+ Header", fontSize = 11.sp)
                        }
                    }
                }
                headerRows.forEachIndexed { idx, (hk, hv) ->
                    val isSecret =
                        hk.contains("auth", true) || hk.contains("token", true) || hk.contains("key", true) ||
                            hk.contains("secret", true) || hk.contains("cookie", true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = hk,
                            onValueChange = { nk -> headerRows = headerRows.toMutableList().also { it[idx] = nk to hv } },
                            label = { Text("Header") },
                            singleLine = true,
                            modifier = Modifier.weight(0.4f),
                        )
                        OutlinedTextField(
                            value = hv,
                            onValueChange = { nv -> headerRows = headerRows.toMutableList().also { it[idx] = hk to nv } },
                            label = { Text("Value") },
                            singleLine = true,
                            visualTransformation = if (isSecret && !revealSecrets) PasswordVisualTransformation() else VisualTransformation.None,
                            modifier = Modifier.weight(0.52f),
                        )
                        if (headerRows.size > 1) {
                            IconButton(
                                onClick = { headerRows = headerRows.toMutableList().also { it.removeAt(idx) } },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(Icons.Default.Delete, contentDescription = "Remove header", tint = VidgetsInkMuted, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (method != "GET") {
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("JSON Request Body (optional)") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Allow Local LAN (Home Assistant / self-hosted)", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Text("Permits HTTP & 192.168.x.x / 10.x.x.x only for this connection.", fontSize = 11.sp, color = VidgetsInkMuted)
                    }
                    Switch(checked = allowLan, onCheckedChange = { allowLan = it })
                }

                OutlinedButton(
                    onClick = { vm.testApiConnection(buildDraft()) },
                    enabled = !state.testingApi,
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (state.testingApi) "Testing endpoint..." else "Test & Inspect JSON Paths")
                }
            }

            // Live API Test Result + Clickable JSON Path Copier
            state.apiTestResult?.let { res ->
                Column(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (res.ok) VidgetsCobaltSoft else Color(0xFFFEE2E2))
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        if (res.ok) "HTTP ${res.statusCode} · Tap any path to copy formula" else "Error: ${res.error ?: "Failed"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (res.ok) VidgetsGreen else VidgetsError,
                    )
                    if (res.ok && res.samplePaths.isNotEmpty()) {
                        val activeId = liveDraftId.trim().lowercase().ifEmpty { state.apiConnections.firstOrNull()?.id ?: "api" }
                        OutlinedTextField(
                            value = pathSearch,
                            onValueChange = { pathSearch = it },
                            placeholder = { Text("Filter ${res.samplePaths.size} JSON paths...", fontSize = 11.5.sp) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        val q = pathSearch.trim().lowercase()
                        val filtered = res.samplePaths.filter { (p, v) -> q.isEmpty() || p.lowercase().contains(q) || v.lowercase().contains(q) }
                        for ((path, previewVal) in filtered.take(16)) {
                            val cleanPath = path.removeSuffix(" (count)")
                            val formula =
                                if (path.endsWith(" (count)")) "\$api_len(\"$activeId\", \"$cleanPath\")\$"
                                else "\$api(\"$activeId\", \"$cleanPath\")\$"
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(VidgetsSurface)
                                        .clickable {
                                            ctx.getSystemService(ClipboardManager::class.java)
                                                ?.setPrimaryClip(ClipData.newPlainText("Vidgets API Formula", formula))
                                            vm.showMessage("Copied $formula")
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(path, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = VidgetsCobalt)
                                    Text(previewVal, fontSize = 11.sp, color = VidgetsInkMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy formula", modifier = Modifier.size(15.dp), tint = VidgetsInkMuted)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}
