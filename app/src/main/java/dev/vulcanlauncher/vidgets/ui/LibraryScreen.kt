package dev.vulcanlauncher.vidgets.ui

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.vidgets.data.VulcanNotificationListener
import dev.vulcanlauncher.vidgets.formula.FormulaAnalyzer
import dev.vulcanlauncher.vidgets.formula.FormulaContext
import dev.vulcanlauncher.vidgets.formula.FormulaEngine
import dev.vulcanlauncher.vidgets.formula.WORLD_TIMEZONES
import dev.vulcanlauncher.vidgets.model.GlobalType
import dev.vulcanlauncher.vidgets.model.WidgetCodec
import dev.vulcanlauncher.vidgets.model.WidgetDocument
import dev.vulcanlauncher.vidgets.model.newLayerId
import dev.vulcanlauncher.vidgets.model.withGlobalValue
import dev.vulcanlauncher.vidgets.render.CanvasRenderer
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCanvas
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobalt
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltLine
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsCobaltSoft
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInk
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsInkMuted
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsOutline
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageBot
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageMid
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsStageTop
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurface
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsSurfaceTint
import dev.vulcanlauncher.vidgets.ui.theme.VidgetsWell
import java.util.Locale
import kotlin.math.absoluteValue
import kotlinx.coroutines.launch

private val QUICK_SWATCHES =
    listOf("#2563EB", "#E8721C", "#121417", "#16A34A", "#DC2626", "#7C3AED", "#D97706", "#0D9488", "#FFFFFF")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: EditorUiState,
    vm: EditorViewModel,
    onImportFile: () -> Unit,
    onRequestCalendarPerm: () -> Unit,
    onConfiguredWidget: (Int) -> Unit = {},
) {
    val ctx = LocalContext.current
    val configuring = state.configureWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID
    // 0 = Deck (Full-Stage Snap Showcase), 1 = Grid (All presets + saved), 2 = Home (Placed widgets)
    var viewMode by remember { mutableIntStateOf(0) }
    var showPasteDialog by remember { mutableStateOf(false) }
    var aiTargetDoc by remember { mutableStateOf<WidgetDocument?>(null) }
    var showAiSheet by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showApiConnections by remember { mutableStateOf(false) }
    var quickGlobalsDoc by remember { mutableStateOf<WidgetDocument?>(null) }

    // Ordered showcase deck: Daily Command Bento + Editorial Word Clock lead for an unforgettable first impression, followed by user widgets & remaining presets
    val deckItems =
        remember(state.userPresets, state.builtinPresets) {
            val builtins = state.builtinPresets
            val heroIds = listOf("preset_daily_command_bento", "preset_word_clock")
            val heroes = heroIds.mapNotNull { id -> builtins.firstOrNull { it.id == id } }
            val orderedBuiltins = heroes + builtins.filterNot { it.id in heroIds }
            state.userPresets + orderedBuiltins
        }

    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(VidgetsCanvas)
                .statusBarsPadding()
                .navigationBarsPadding(),
    ) {
        // Airy daylight top bar: Vidgets wordmark + 3-way Deck | Grid | Home pill + Settings
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f, fill = false)) {
                Text(
                    text = if (configuring) "Choose" else "Vidgets",
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = VidgetsInk,
                    maxLines = 1,
                )
            }

            // Segmented Deck | Grid | Home pill switcher
            Row(
                modifier =
                    Modifier
                        .clip(RoundedCornerShape(99.dp))
                        .background(VidgetsWell)
                        .padding(3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val modes = listOf("Deck", "Grid", "Home")
                modes.forEachIndexed { idx, label ->
                    val active = viewMode == idx
                    val pillBg by animateColorAsState(if (active) VidgetsSurface else Color.Transparent, label = "pillBg")
                    val textCol by animateColorAsState(if (active) VidgetsInk else VidgetsInkMuted, label = "pillTxt")
                    Box(
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .background(pillBg)
                                .clickable { viewMode = idx }
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (idx == 2 && state.placedWidgets.isNotEmpty()) "$label (${state.placedWidgets.size})" else label,
                            fontSize = 12.5.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = textCol,
                            maxLines = 1,
                        )
                    }
                }
            }

            IconButton(
                onClick = { showSettings = true },
                modifier = Modifier.size(44.dp),
            ) {
                Icon(Icons.Default.Settings, contentDescription = "Data & Privacy Settings", tint = VidgetsInk, modifier = Modifier.size(21.dp))
            }
        }

        when (viewMode) {
            0 ->
                FullStageSnapDeck(
                    items = deckItems,
                    userPresetIds = remember(state.userPresets) { state.userPresets.map { it.id }.toSet() },
                    ctx = state.telemetry,
                    vm = vm,
                    configuring = configuring,
                    onEdit = { doc ->
                        val openDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
                        vm.openEditor(openDoc)
                    },
                    onQuickGlobals = { doc -> quickGlobalsDoc = doc },
                    onAi = { doc ->
                        aiTargetDoc = doc
                        showAiSheet = true
                    },
                    onShare = { doc ->
                        val link = WidgetCodec.encodeShareLink(doc)
                        if (link != null) {
                            ctx.getSystemService(ClipboardManager::class.java)
                                ?.setPrimaryClip(ClipData.newPlainText(doc.name, link))
                            vm.showMessage("Share link copied for \"${doc.name}\"")
                        } else {
                            vm.showMessage("Open in Editor → Data → Export .vwgt")
                        }
                    },
                    onPrimaryUse = { doc ->
                        if (configuring) {
                            vm.quickSaveOrApply(doc, onConfiguredWidget)
                        } else {
                            val openDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
                            vm.openEditor(openDoc)
                        }
                    },
                )
            1 ->
                LibraryGridView(
                    state = state,
                    vm = vm,
                    onNewBlank = { vm.createBlankWidget() },
                    onOpenAi = {
                        aiTargetDoc = null
                        showAiSheet = true
                    },
                    onImportFile = onImportFile,
                    onPasteLink = { showPasteDialog = true },
                    onOpenDoc = { doc ->
                        val openDoc = if (doc.id.startsWith("preset_")) doc.copy(id = newLayerId("vw")) else doc
                        vm.openEditor(openDoc)
                    },
                )
            else ->
                HomePlacedView(
                    state = state,
                    vm = vm,
                    onBrowseDeck = { viewMode = 0 },
                )
        }
    }

    // 1-Tap Quick Globals Bottom Sheet right over the Deck
    quickGlobalsDoc?.let { target ->
        QuickGlobalsSheet(
            initialDoc = target,
            ctx = state.telemetry,
            vm = vm,
            configuring = configuring,
            onDismiss = { quickGlobalsDoc = null },
            onSaveOrApply = { tweaked ->
                vm.quickSaveOrApply(tweaked, onConfiguredWidget)
                quickGlobalsDoc = null
            },
            onOpenInStudio = { tweaked ->
                val openDoc = if (tweaked.id.startsWith("preset_")) tweaked.copy(id = newLayerId("vw")) else tweaked
                quickGlobalsDoc = null
                vm.openEditor(openDoc)
            },
        )
    }

    if (showPasteDialog) {
        var raw by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPasteDialog = false },
            containerColor = VidgetsSurface,
            title = { Text("Import Link or JSON", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = raw,
                    onValueChange = { raw = it },
                    label = { Text("Paste #w= / #c= link, vwgt JSON, or vulcan-card-1") },
                    minLines = 4,
                    maxLines = 8,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.importFromText(raw)
                        showPasteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                ) { Text("Import") }
            },
            dismissButton = { TextButton(onClick = { showPasteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showAiSheet) {
        AiBuilderSheet(
            currentDoc = aiTargetDoc,
            onDismiss = { showAiSheet = false },
            onImportFile = onImportFile,
            onImported = { doc ->
                vm.openEditor(doc)
                vm.showMessage("Loaded AI widget \"${doc.name}\"")
            },
            onToast = { vm.showMessage(it) },
        )
    }

    if (showSettings) {
        SettingsSheet(
            state = state,
            vm = vm,
            onRequestCalendarPerm = onRequestCalendarPerm,
            onOpenApiConnections = {
                showSettings = false
                showApiConnections = true
            },
            onDismiss = { showSettings = false },
        )
    }

    if (showApiConnections) {
        ApiConnectionsSheet(
            state = state,
            vm = vm,
            onDismiss = { showApiConnections = false },
        )
    }
}

@Composable
private fun FullStageSnapDeck(
    items: List<WidgetDocument>,
    userPresetIds: Set<String>,
    ctx: FormulaContext,
    vm: EditorViewModel,
    configuring: Boolean,
    onEdit: (WidgetDocument) -> Unit,
    onQuickGlobals: (WidgetDocument) -> Unit,
    onAi: (WidgetDocument) -> Unit,
    onShare: (WidgetDocument) -> Unit,
    onPrimaryUse: (WidgetDocument) -> Unit,
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })
    val scope = rememberCoroutineScope()

    VerticalPager(
        state = pagerState,
        beyondViewportPageCount = 1,
        modifier = Modifier.fillMaxSize().padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 14.dp),
        pageSpacing = 14.dp,
    ) { page ->
        val doc = items[page]
        val nextDoc = items.getOrNull((page + 1) % items.size)
        val isSaved = doc.id in userPresetIds
        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
        val density = LocalDensity.current.density
        val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
        val preview =
            remember(doc, ctx, density) {
                CanvasRenderer.renderToBitmap(
                    doc = doc,
                    ctx = ctx,
                    widthDp = doc.designWidthDp,
                    heightDp = doc.designHeightDp,
                    density = density.coerceIn(1.75f, 2.5f),
                    imageResolver = { k -> vm.loadAssetBitmap(k) },
                    fontResolver = { k -> vm.loadCustomFont(k) },
                )
            }
        val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.65f, 4.2f)

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = 1f - 0.04f * pageOffset
                        scaleX = s
                        scaleY = s
                        alpha = 1f - 0.25f * pageOffset
                    }
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(VidgetsStageTop, VidgetsStageMid, VidgetsStageBot),
                        ),
                    )
                    .border(1.dp, VidgetsOutline, RoundedCornerShape(28.dp))
                    .padding(16.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                // Top showcase header: index + expanding cobalt progress dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val idxLabel = String.format(Locale.US, "%02d / %02d", page + 1, items.size)
                    val tag = if (isSaved) "SAVED" else doc.category.uppercase(Locale.US)
                    Text(
                        text = "$idxLabel · $tag",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = VidgetsInkMuted,
                    )
                    DeckProgressDots(current = page, total = items.size)
                }

                // Center full-stage live widget + right vertical action rail
                Row(
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val widthFraction = if (aspect <= 1.15f) 0.86f else 1f
                        Image(
                            bitmap = preview.bitmap.asImageBitmap(),
                            contentDescription = doc.name,
                            contentScale = ContentScale.Fit,
                            modifier =
                                Modifier
                                    .fillMaxWidth(widthFraction)
                                    .aspectRatio(aspect)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(doc.background.cornerRadiusDp.coerceIn(8f, 28f).dp),
                                        ambientColor = Color(0x1C121417),
                                        spotColor = Color(0x24121417),
                                    )
                                    .clickable { onEdit(doc) },
                        )
                    }

                    // Thumb-reachable vertical action rail (48dp touch targets)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        RailActionButton(
                            icon = Icons.Default.Edit,
                            label = "Edit",
                            primary = true,
                            onClick = { onEdit(doc) },
                        )
                        RailActionButton(
                            icon = Icons.Default.Tune,
                            label = "Globals",
                            badgeCount = doc.globals.size,
                            onClick = { onQuickGlobals(doc) },
                        )
                        RailActionButton(
                            icon = Icons.Default.AutoAwesome,
                            label = "AI",
                            tintOverride = VidgetsCobalt,
                            onClick = { onAi(doc) },
                        )
                        RailActionButton(
                            icon = Icons.Default.Share,
                            label = "Share",
                            onClick = { onShare(doc) },
                        )
                    }
                }

                // Anchored low pure-white Spec & CTA Dock + next-item cue
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = VidgetsSurface,
                        border = BorderStroke(1.dp, VidgetsOutline),
                        shadowElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = doc.name,
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = VidgetsInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = "${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp · ${deps.summaryBadges().take(3).joinToString(" · ")}",
                                    fontSize = 11.5.sp,
                                    color = VidgetsInkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Button(
                                onClick = { onPrimaryUse(doc) },
                                shape = RoundedCornerShape(99.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk, contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                            ) {
                                Text(if (configuring) "Use" else "Studio", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (nextDoc != null && items.size > 1) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable {
                                        scope.launch { pagerState.animateScrollToPage((page + 1) % items.size) }
                                    }
                                    .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.KeyboardArrowUp,
                                contentDescription = null,
                                tint = VidgetsInkMuted,
                                modifier = Modifier.size(15.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Swipe up · ${nextDoc.name}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                color = VidgetsInkMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeckProgressDots(current: Int, total: Int) {
    val window = minOf(total, 6)
    val start = (current - window / 2).coerceIn(0, (total - window).coerceAtLeast(0))
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        for (i in start until (start + window)) {
            val active = i == current
            val w by animateDpAsState(if (active) 20.dp else 6.dp, label = "dotW")
            Box(
                modifier =
                    Modifier
                        .height(6.dp)
                        .width(w)
                        .clip(RoundedCornerShape(99.dp))
                        .background(if (active) VidgetsCobalt else Color(0xFFC5CBD6)),
            )
        }
    }
}

@Composable
private fun RailActionButton(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    badgeCount: Int = 0,
    tintOverride: Color? = null,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Surface(
                onClick = onClick,
                shape = RoundedCornerShape(16.dp),
                color = if (primary) VidgetsCobalt else VidgetsSurface,
                border = if (primary) null else BorderStroke(1.dp, VidgetsOutline),
                shadowElevation = if (primary) 4.dp else 2.dp,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = tintOverride ?: if (primary) Color.White else VidgetsInk,
                        modifier = Modifier.size(21.dp),
                    )
                }
            }
            if (badgeCount > 0) {
                Box(
                    modifier =
                        Modifier
                            .offset(x = 5.dp, y = (-5).dp)
                            .size(19.dp)
                            .clip(CircleShape)
                            .background(VidgetsCobalt)
                            .border(1.5.dp, VidgetsSurface, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("$badgeCount", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1)
                }
            }
        }
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = VidgetsInkMuted,
            maxLines = 1,
        )
    }
}

@Composable
private fun LibraryGridView(
    state: EditorUiState,
    vm: EditorViewModel,
    onNewBlank: () -> Unit,
    onOpenAi: () -> Unit,
    onImportFile: () -> Unit,
    onPasteLink: () -> Unit,
    onOpenDoc: (WidgetDocument) -> Unit,
) {
    val categories = remember(state.userPresets, state.builtinPresets) {
        val cats = linkedSetOf("All")
        if (state.userPresets.isNotEmpty()) cats += "Saved"
        state.builtinPresets.forEach { cats += it.category }
        cats.toList()
    }
    var selectedCat by remember { mutableStateOf("All") }

    val filtered =
        remember(selectedCat, state.userPresets, state.builtinPresets) {
            when (selectedCat) {
                "All" -> state.userPresets.map { it to true } + state.builtinPresets.map { it to false }
                "Saved" -> state.userPresets.map { it to true }
                else -> state.builtinPresets.filter { it.category.equals(selectedCat, true) }.map { it to false }
            }
        }

    Column(modifier = Modifier.fillMaxSize()) {
        // Quick creation & import action strip
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GridActionPill(Icons.Default.Add, "New Blank", primary = true, onClick = onNewBlank)
            GridActionPill(Icons.Default.AutoAwesome, "Build AI", tint = VidgetsCobalt, onClick = onOpenAi)
            GridActionPill(Icons.Default.FileOpen, "Import File", onClick = onImportFile)
            GridActionPill(Icons.Default.Link, "Paste JSON", onClick = onPasteLink)
        }

        // Category filter row
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (cat in categories) {
                FilterChip(
                    selected = selectedCat == cat,
                    onClick = { selectedCat = cat },
                    label = { Text(cat, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                    shape = RoundedCornerShape(99.dp),
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = VidgetsInk,
                            selectedLabelColor = Color.White,
                            containerColor = VidgetsSurface,
                            labelColor = VidgetsInkMuted,
                        ),
                    border = FilterChipDefaults.filterChipBorder(enabled = true, selected = selectedCat == cat, borderColor = VidgetsOutline),
                )
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(filtered, key = { (doc, saved) -> "${if (saved) "u_" else "b_"}${doc.id}" }) { (doc, saved) ->
                WidgetPreviewCard(
                    doc = doc,
                    ctx = state.telemetry,
                    vm = vm,
                    badge = "${if (saved) "Saved" else doc.category} · ${doc.designWidthDp.toInt()}×${doc.designHeightDp.toInt()} dp",
                    deletable = saved,
                    onOpen = { onOpenDoc(doc) },
                    onDelete = { vm.deletePreset(doc.id) },
                )
            }
        }
    }
}

@Composable
private fun GridActionPill(
    icon: ImageVector,
    label: String,
    primary: Boolean = false,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (primary) VidgetsCobalt else VidgetsSurface,
        border = if (primary) null else BorderStroke(1.dp, VidgetsOutline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = tint ?: if (primary) Color.White else VidgetsInk,
                modifier = Modifier.size(16.dp),
            )
            Text(
                label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (primary) Color.White else VidgetsInk,
            )
        }
    }
}

@Composable
private fun HomePlacedView(
    state: EditorUiState,
    vm: EditorViewModel,
    onBrowseDeck: () -> Unit,
) {
    if (state.placedWidgets.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = VidgetsSurface,
                border = BorderStroke(1.dp, VidgetsOutline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("No Vidgets on Home yet", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
                    Text(
                        "Long-press your Home screen → Widgets → Vidgets (1×1 to 5×2), or browse the Deck to customize and save designs first.",
                        fontSize = 13.sp,
                        color = VidgetsInkMuted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onBrowseDeck,
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                    ) {
                        Text("Explore Showcase Deck", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(state.placedWidgets, key = { it.appWidgetId }) { b ->
                WidgetPreviewCard(
                    doc = b.document,
                    ctx = state.telemetry,
                    vm = vm,
                    badge = "Home #${b.appWidgetId} · ${b.widthDp.toInt()}×${b.heightDp.toInt()} dp",
                    deletable = false,
                    onOpen = { vm.openEditor(b.document, b.appWidgetId, b.widthDp, b.heightDp) },
                    onDelete = {},
                )
            }
        }
    }
}

@Composable
private fun WidgetPreviewCard(
    doc: WidgetDocument,
    ctx: FormulaContext,
    vm: EditorViewModel,
    badge: String,
    deletable: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
) {
    val density = LocalDensity.current.density
    val deps = remember(doc) { FormulaAnalyzer.analyze(doc) }
    val preview =
        remember(doc, ctx, density) {
            CanvasRenderer.renderToBitmap(
                doc = doc,
                ctx = ctx,
                widthDp = doc.designWidthDp,
                heightDp = doc.designHeightDp,
                density = density.coerceIn(1.5f, 2.25f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
            )
        }
    val aspect = (doc.designWidthDp / doc.designHeightDp).coerceIn(0.6f, 4.2f)

    Surface(
        onClick = onOpen,
        shape = RoundedCornerShape(22.dp),
        color = VidgetsSurface,
        border = BorderStroke(1.dp, VidgetsOutline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid)))
                        .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = doc.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(if (aspect <= 1.2f) 0.54f else 1f).aspectRatio(aspect),
                )
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(doc.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = VidgetsInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "$badge · ${deps.summaryBadges().take(3).joinToString(" · ")}",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (deletable) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete widget", tint = VidgetsInkMuted)
                    }
                }
                Button(
                    onClick = onOpen,
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsInk, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text("Edit", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** 1-tap Quick Globals customization sheet directly from the Deck — zero editor intimidation. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun QuickGlobalsSheet(
    initialDoc: WidgetDocument,
    ctx: FormulaContext,
    vm: EditorViewModel,
    configuring: Boolean,
    onDismiss: () -> Unit,
    onSaveOrApply: (WidgetDocument) -> Unit,
    onOpenInStudio: (WidgetDocument) -> Unit,
) {
    var draft by remember(initialDoc) { mutableStateOf(initialDoc) }
    val density = LocalDensity.current.density
    val preview =
        remember(draft, ctx, density) {
            CanvasRenderer.renderToBitmap(
                doc = draft,
                ctx = ctx,
                widthDp = draft.designWidthDp,
                heightDp = draft.designHeightDp,
                density = density.coerceIn(1.5f, 2.25f),
                imageResolver = { k -> vm.loadAssetBitmap(k) },
                fontResolver = { k -> vm.loadCustomFont(k) },
            )
        }
    val aspect = (draft.designWidthDp / draft.designHeightDp).coerceIn(0.65f, 4.2f)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Text("Quick Customize · ${draft.name}", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = VidgetsInk)
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(VidgetsStageTop, VidgetsStageMid)))
                        .border(1.dp, VidgetsOutline, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = preview.bitmap.asImageBitmap(),
                    contentDescription = draft.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth(if (aspect <= 1.2f) 0.52f else 0.95f).aspectRatio(aspect),
                )
            }

            if (draft.globals.isEmpty()) {
                Text(
                    "This widget has no preset Globals yet. Open Studio to add custom colors, toggles, or layers.",
                    fontSize = 13.sp,
                    color = VidgetsInkMuted,
                )
            } else {
                for (g in draft.globals) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(VidgetsSurfaceTint)
                                .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(g.label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = VidgetsInk)
                        when (g.type) {
                            GlobalType.COLOR -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                ) {
                                    for (hex in QUICK_SWATCHES) {
                                        val c = Color(FormulaEngine.parseHexColor(hex) ?: 0xFF121417.toInt())
                                        val sel = g.value.equals(hex, true)
                                        Box(
                                            modifier =
                                                Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(c)
                                                    .border(if (sel) 2.5.dp else 1.dp, if (sel) VidgetsCobalt else Color(0x33000000), CircleShape)
                                                    .clickable { draft = draft.withGlobalValue(g.name, hex) },
                                        )
                                    }
                                }
                            }
                            GlobalType.SWITCH -> {
                                val checked = g.value.equals("true", true) || g.value == "1"
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(if (checked) "On" else "Off", fontSize = 12.5.sp, color = VidgetsInkMuted)
                                    Switch(checked = checked, onCheckedChange = { draft = draft.withGlobalValue(g.name, if (it) "true" else "false") })
                                }
                            }
                            GlobalType.TIMEZONE -> {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                ) {
                                    for (tz in WORLD_TIMEZONES) {
                                        FilterChip(
                                            selected = g.value == tz.tzId,
                                            onClick = { draft = draft.withGlobalValue(g.name, tz.tzId) },
                                            label = { Text(tz.code, fontSize = 11.5.sp) },
                                        )
                                    }
                                }
                            }
                            else -> {
                                OutlinedTextField(
                                    value = g.value,
                                    onValueChange = { draft = draft.withGlobalValue(g.name, it) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { onOpenInStudio(draft) },
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Open Studio", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = { onSaveOrApply(draft) },
                    shape = RoundedCornerShape(99.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = VidgetsCobalt),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(if (configuring) "Apply to Home" else "Save Widget", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    state: EditorUiState,
    vm: EditorViewModel,
    onRequestCalendarPerm: () -> Unit,
    onOpenApiConnections: () -> Unit,
    onDismiss: () -> Unit,
) {
    val ctx = LocalContext.current
    var cityQuery by remember { mutableStateOf(state.prefs.weatherCity) }
    val hasCalendar = ctx.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = VidgetsSurface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Data & Privacy", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = VidgetsInk)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Offline-only mode", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text("Block all optional weather, AQI, RSS, and JSON network calls.", fontSize = 12.sp, color = VidgetsInkMuted)
                }
                Switch(
                    checked = state.prefs.offlineOnly,
                    onCheckedChange = { vm.updatePrefs(state.prefs.copy(offlineOnly = it)) },
                )
            }

            HorizontalDivider(color = VidgetsOutline)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("3rd-Party API Connections", fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    Text(
                        "${state.apiConnections.size} configured · GitHub, CoinGecko, Todoist, Home Assistant, Webhooks",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                    )
                }
                OutlinedButton(onClick = onOpenApiConnections, shape = RoundedCornerShape(99.dp)) {
                    Text("Manage")
                }
            }

            HorizontalDivider(color = VidgetsOutline)

            Text("Weather & AQI Location (Open-Meteo · No API Key)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = { cityQuery = it },
                    label = { Text("City") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    enabled = !state.prefs.offlineOnly,
                )
                Button(
                    onClick = { vm.searchCities(cityQuery) },
                    enabled = !state.prefs.offlineOnly && !state.searchingCities,
                    shape = RoundedCornerShape(99.dp),
                ) {
                    Text(if (state.searchingCities) "..." else "Search")
                }
            }
            for (c in state.citySearchResults.take(4)) {
                Text(
                    "${c.name}${if (c.admin.isNotEmpty()) ", ${c.admin}" else ""} (${c.country})",
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable {
                                cityQuery = c.name
                                vm.updatePrefs(state.prefs.copy(weatherCity = c.name, weatherLat = c.lat, weatherLon = c.lon))
                                vm.showMessage("Weather set to ${c.name}")
                            }
                            .padding(vertical = 6.dp),
                    fontSize = 13.sp,
                )
            }

            HorizontalDivider(color = VidgetsOutline)

            Text("Optional Permissions (Earned on Demand)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Media & Notifications", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(if (VulcanNotificationListener.isConnected) "Connected" else "Off · enables album art & media controls", fontSize = 11.5.sp, color = VidgetsInkMuted)
                }
                OutlinedButton(
                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } },
                    shape = RoundedCornerShape(99.dp),
                ) { Text("Configure") }
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Calendar Events", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(if (hasCalendar) "Granted" else "Off · enables monthly dots & next-event formulas", fontSize = 11.5.sp, color = VidgetsInkMuted)
                }
                OutlinedButton(onClick = onRequestCalendarPerm, enabled = !hasCalendar, shape = RoundedCornerShape(99.dp)) {
                    Text(if (hasCalendar) "Granted" else "Allow")
                }
            }
            val pm = ctx.getSystemService(PowerManager::class.java)
            val unrestricted = pm?.isIgnoringBatteryOptimizations(ctx.packageName) == true
            HorizontalDivider(color = VidgetsOutline)
            Text("Background Reliability (Zero Persistent Notification)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Battery Optimization", fontWeight = FontWeight.Medium, fontSize = 13.sp)
                    Text(
                        if (unrestricted) "Unrestricted · clocks & weather stay fresh"
                        else "Optimized · set Unrestricted if OEM kills updates",
                        fontSize = 11.5.sp,
                        color = VidgetsInkMuted,
                    )
                }
                OutlinedButton(
                    onClick = { runCatching { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                    shape = RoundedCornerShape(99.dp),
                ) { Text(if (unrestricted) "OK" else "Settings") }
            }
            Spacer(Modifier.height(18.dp))
        }
    }
}
