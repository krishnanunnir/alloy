package dev.vulcanlauncher.alloy.ui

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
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
import dev.vulcanlauncher.alloy.data.ApiConnection
import dev.vulcanlauncher.alloy.data.BUILTIN_API_TEMPLATES
import dev.vulcanlauncher.alloy.data.isAllowedApiUrl
import dev.vulcanlauncher.alloy.ui.theme.Dock
import dev.vulcanlauncher.alloy.ui.theme.Ink
import dev.vulcanlauncher.alloy.ui.theme.Soft
import dev.vulcanlauncher.alloy.ui.theme.Bad
import dev.vulcanlauncher.alloy.ui.theme.Good
import dev.vulcanlauncher.alloy.ui.theme.Ink
import dev.vulcanlauncher.alloy.ui.theme.Muted
import dev.vulcanlauncher.alloy.ui.theme.Line
import dev.vulcanlauncher.alloy.ui.theme.Ground
import dev.vulcanlauncher.alloy.ui.theme.Soft

/**
 * Local-only vault & live JSON path tester for 3rd-party REST APIs (GitHub, CoinGecko, Todoist,
 * Home Assistant LAN, custom webhooks). Auth headers stay strictly on-device and never export.
 */
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import java.util.Locale
import org.json.JSONObject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiConnectionsSheet(
    state: AlloyUiState,
    vm: AlloyViewModel,
    prefillBlueprint: ApiBlueprint? = null,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var editingJson by rememberSaveable(prefillBlueprint) {
        mutableStateOf(
            prefillBlueprint?.let { bp ->
                val existing = state.apiConnections.firstOrNull { it.id.equals(bp.id, true) }
                (existing ?: ApiConnection(
                    id = bp.id,
                    name = bp.name.ifBlank { bp.id },
                    url = bp.url.ifBlank { "https://" },
                    method = bp.method.ifBlank { "GET" },
                    headers = bp.headerNames.associateWith { "" }.ifEmpty { mapOf("Authorization" to "") },
                    body = bp.body,
                    allowLocalLan = bp.allowLocalLan,
                )).toJson()
            } ?: "",
        )
    }
    val editing: ApiConnection? = remember(editingJson) {
        editingJson.takeIf { it.isNotEmpty() }?.let(::apiConnectionFromJson)
    }
    fun setEditing(c: ApiConnection?) { editingJson = c?.toJson() ?: "" }
    var liveDraftId by rememberSaveable(editingJson) { mutableStateOf(editing?.id ?: "api") }
    var pathSearch by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = {
            vm.clearApiTestResult()
            onDismiss()
        },
        modifier = Modifier.statusBarsPadding(),
        containerColor = Ground,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!state.statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Dock,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        state.statusMessage,
                        fontSize = 12.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    )
                }
            }
            if (editing == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("3rd-Party API Connections", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Ink)
                        Text(
                            "Use in any widget via \$api(\"id\", \"json.path\")\$. Tokens stay local and never export.",
                            fontSize = 11.5.sp,
                            color = Muted,
                        )
                    }
                    Button(
                        onClick = {
                            vm.clearApiTestResult()
                            val existing = state.apiConnections.map { it.id }.toSet()
                            var nextId = "my_api"
                            var n = 2
                            while (nextId in existing) nextId = "my_api_${n++}"
                            setEditing(ApiConnection(id = nextId, name = "Custom API", url = "https://"))
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Add", fontSize = 12.sp)
                    }
                }

                // 1-tap starter templates
                Text("Quick Templates", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Muted)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    for (tpl in BUILTIN_API_TEMPLATES) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                vm.clearApiTestResult()
                                setEditing(tpl)
                            },
                            label = { Text(tpl.name, fontSize = 11.5.sp) },
                        )
                    }
                }

                HorizontalDivider(color = Line)

                if (state.apiConnections.isEmpty()) {
                    Text(
                        "No API connections yet. Pick a template above (like CoinGecko, GitHub, Todoist, or Home Assistant) or tap + Add.",
                        fontSize = 13.sp,
                        color = Muted,
                    )
                } else {
                    for (c in state.apiConnections) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Soft,
                            border = BorderStroke(1.dp, Line),
                            modifier = Modifier.fillMaxWidth().clickable {
                                vm.clearApiTestResult()
                                setEditing(c)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${c.name}  ·  ${c.method}", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, color = Ink)
                                    Text(
                                        "\$api(\"${c.id}\", \"...\")\$  ·  ${c.url}",
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace,
                                        color = Muted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        liveDraftId = c.id
                                        vm.testApiConnection(c)
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Test API", tint = Ink)
                                }
                                IconButton(
                                    onClick = {
                                        vm.clearApiTestResult()
                                        vm.deleteApiConnection(c.id)
                                    },
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete API", tint = Muted)
                                }
                            }
                        }
                    }
                }
            } else {
                val cur = editing!!
                var id by rememberSaveable(cur) { mutableStateOf(cur.id) }
                var name by rememberSaveable(cur) { mutableStateOf(cur.name) }
                var url by rememberSaveable(cur) { mutableStateOf(cur.url) }
                var method by rememberSaveable(cur) { mutableStateOf(cur.method) }
                var headerRows by rememberSaveable(
                    cur,
                    stateSaver = listSaver<List<Pair<String, String>>, String>(
                        save = { rows -> rows.flatMap { listOf(it.first, it.second) } },
                        restore = { flat -> flat.chunked(2).map { it[0] to it.getOrElse(1) { "" } } },
                    ),
                ) {
                    mutableStateOf(
                        cur.headers.entries.map { it.key to it.value }.ifEmpty { listOf("Authorization" to "") },
                    )
                }
                var revealSecrets by rememberSaveable(cur) { mutableStateOf(false) }
                var body by rememberSaveable(cur) { mutableStateOf(cur.body) }
                var allowLan by rememberSaveable(cur) { mutableStateOf(cur.allowLocalLan) }
                var validationError by rememberSaveable(cur) { mutableStateOf<String?>(null) }

                fun buildDraft(): ApiConnection {
                    val hdrs = LinkedHashMap<String, String>()
                    for ((k, v) in headerRows) {
                        if (k.isNotBlank() && v.isNotBlank()) hdrs[k.trim()] = v.trim()
                    }
                    val cleanId = cleanApiId(id)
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
                    TextButton(onClick = { setEditing(null); vm.clearApiTestResult() }) { Text("← Connections") }
                    Button(
                        onClick = {
                            val draft = buildDraft()
                            val collides = state.apiConnections.any { it.id == draft.id && it.id != cur.id }
                            if (!isAllowedApiUrl(draft.url, draft.allowLocalLan)) {
                                validationError = "Requires an HTTPS public URL (or enable Allow Local LAN below)."
                            } else if (collides) {
                                validationError = "A connection with ID \"${draft.id}\" already exists. Choose a different Formula ID."
                            } else {
                                validationError = null
                                val previousId = cur.id.takeIf { pid -> state.apiConnections.any { it.id.equals(pid, true) } }
                                vm.saveApiConnection(draft, previousId = previousId)
                                setEditing(null)
                            }
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Ink),
                    ) { Text("Save") }
                }
                if (validationError != null) {
                    Text(validationError!!, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = Bad)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = id,
                        onValueChange = {
                            id = it
                            liveDraftId = cleanApiId(it)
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
                    Text("Headers (encrypted locally)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Muted)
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
                                Icon(Icons.Default.Delete, contentDescription = "Remove header", tint = Muted, modifier = Modifier.size(16.dp))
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
                        Text("Permits HTTP for private LAN / .local hosts (192.168.x.x, 10.x.x.x, .local) only; public hosts require HTTPS.", fontSize = 11.sp, color = Muted)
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
                            .background(if (res.ok) Soft else Color(0xFFFEE2E2))
                            .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        if (res.ok) "HTTP ${res.statusCode} · Tap any path to copy formula" else "Error: ${res.error ?: "Failed"}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (res.ok) Good else Bad,
                    )
                    if (res.ok && res.samplePaths.isNotEmpty()) {
                        val activeId = cleanApiId(state.testedApiId ?: liveDraftId)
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
                                        .background(Ground)
                                        .clickable {
                                            ctx.getSystemService(ClipboardManager::class.java)
                                                ?.setPrimaryClip(ClipData.newPlainText("Alloy API Formula", formula))
                                            vm.showMessage("Copied $formula")
                                        }
                                        .padding(horizontal = 10.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(path, fontFamily = FontFamily.Monospace, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                                    Text(previewVal, fontSize = 11.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy formula", modifier = Modifier.size(15.dp), tint = Muted)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
        }
    }
}

/** Formula ID normalized the same way [dev.vulcanlauncher.alloy.data.WidgetRepository.saveApiConnection] stores it. */
private fun cleanApiId(raw: String): String =
    raw.trim().lowercase(Locale.US).filter { it in 'a'..'z' || it in '0'..'9' || it == '_' || it == '-' }.ifEmpty { "api" }

private fun ApiConnection.toJson(): String =
    JSONObject().apply {
        put("id", id)
        put("name", name)
        put("url", url)
        put("method", method)
        put("headers", JSONObject(headers))
        put("body", body)
        put("allowLocalLan", allowLocalLan)
    }.toString()

private fun apiConnectionFromJson(raw: String): ApiConnection? =
    runCatching {
        val o = JSONObject(raw)
        val h = o.optJSONObject("headers")
        val headers = LinkedHashMap<String, String>()
        if (h != null) {
            val keys = h.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                headers[k] = h.optString(k)
            }
        }
        ApiConnection(
            id = o.optString("id"),
            name = o.optString("name"),
            url = o.optString("url"),
            method = o.optString("method", "GET"),
            headers = headers,
            body = o.optString("body"),
            allowLocalLan = o.optBoolean("allowLocalLan", false),
        )
    }.getOrNull()
