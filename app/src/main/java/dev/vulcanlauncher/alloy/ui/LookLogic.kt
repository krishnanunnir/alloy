package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.LookCodec
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import dev.vulcanlauncher.alloy.model.newLayerId
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

// Looks, setup steps, Starters search and Your screen rows, with no Android or Compose dependencies (LookLogicTest).

// ---------- Setup steps (A5) ----------

enum class StepKind { WALLPAPER, WIDGET, ICONS }

enum class StepState { PENDING, DONE, SKIPPED }

/** One Android confirm. [widget] indexes the look's widgets; [docId] is the widget Alloy asked Android to pin. */
data class SetupStep(val kind: StepKind, val widget: Int = -1, val state: StepState = StepState.PENDING, val docId: String? = null)

/** Putting a look on the phone: one step per piece, walked in order (wallpaper, icons, widgets), kept across app restarts. */
data class LookSetup(val look: AlloyLook, val steps: List<SetupStep>) {
    /** The first step still waiting, or -1 when every step is done or skipped. */
    val current: Int get() = steps.indexOfFirst { it.state == StepState.PENDING }
    val finished: Boolean get() = current < 0
    val done: Int get() = steps.count { it.state == StepState.DONE }
    val pending: Int get() = steps.count { it.state == StepState.PENDING }

    fun with(i: Int, state: StepState, docId: String? = steps.getOrNull(i)?.docId) =
        copy(steps = steps.mapIndexed { j, s -> if (j == i) s.copy(state = state, docId = docId) else s })

    /** A tap on Your screen authorizes only this piece. The other gaps stay available. */
    fun onlyStep(index: Int): LookSetup {
        if (index !in steps.indices) return this
        return copy(steps = steps.mapIndexed { i, step ->
            when {
                i == index -> step.copy(state = StepState.PENDING)
                step.state == StepState.PENDING -> step.copy(state = StepState.SKIPPED)
                else -> step
            }
        })
    }

    companion object {
        fun start(look: AlloyLook) =
            LookSetup(
                look,
                listOfNotNull(look.wallpaper?.let { SetupStep(StepKind.WALLPAPER) }, look.icons?.let { SetupStep(StepKind.ICONS) }) +
                    look.widgets.mapIndexed { i, w -> SetupStep(StepKind.WIDGET, i, docId = (w as? LookWidget.Preset)?.id) },
            )

        fun encode(s: LookSetup): String =
            JSONObject().put("look", LookCodec.encode(s.look)).put(
                "steps",
                JSONArray(s.steps.map { JSONObject().put("k", it.kind.name).put("s", it.state.name).put("id", it.docId) }),
            ).toString()

        /** The saved setup, or null if it can't be read. Step states only apply when they still fit the look and the step order. */
        fun decode(json: String): LookSetup? =
            runCatching {
                val o = JSONObject(json)
                val base = start(LookCodec.decode(o.getString("look")) ?: return null)
                val saved = o.getJSONArray("steps")
                if (saved.length() != base.steps.size || base.steps.indices.any { saved.getJSONObject(it).optString("k") != base.steps[it].kind.name }) return base
                base.copy(
                    steps = base.steps.mapIndexed { i, step ->
                        val e = saved.getJSONObject(i)
                        step.copy(state = StepState.valueOf(e.getString("s")), docId = e.optString("id").takeIf { it.isNotEmpty() } ?: step.docId)
                    },
                )
            }.getOrNull()
    }
}

/**
 * Marks waiting steps done when Android shows they happened, even while Alloy was away: a widget step once its widget
 * is bound on Home, a live wallpaper step once Alloy is the live wallpaper with that preset or edited doc.
 */
internal fun reconcile(s: LookSetup, placedDocIds: Set<String>, liveWallpaperId: String?): LookSetup {
    val livePreset = when (val w = s.look.wallpaper) {
        is LookWallpaper.Preset -> w.id
        is LookWallpaper.Doc -> (WidgetCodec.decodeAny("#w=" + w.payload) as? CodecResult.Ok)?.value?.id
        else -> null
    }
    return s.copy(
        steps = s.steps.map { step ->
            val happened =
                when (step.kind) {
                    StepKind.WIDGET -> step.docId != null && step.docId in placedDocIds
                    StepKind.WALLPAPER -> livePreset != null && livePreset == liveWallpaperId
                    StepKind.ICONS -> false
                }
            if (step.state == StepState.PENDING && happened) step.copy(state = StepState.DONE) else step
        },
    )
}

/** How a setup step runs: Alloy does it alone ([INSTANT]), or it waits on one of Android's confirms ([CONFIRM]). */
enum class StepRun { INSTANT, CONFIRM }

/** A live wallpaper and every widget need Android's confirm; a still or picture wallpaper and the icons don't. */
internal fun stepRun(s: SetupStep, look: AlloyLook): StepRun =
    when (s.kind) {
        StepKind.WALLPAPER -> if (look.wallpaper is LookWallpaper.Preset || look.wallpaper is LookWallpaper.Doc) StepRun.CONFIRM else StepRun.INSTANT
        StepKind.WIDGET -> StepRun.CONFIRM
        StepKind.ICONS -> StepRun.INSTANT
    }

/**
 * The step the running setup starts now, or -1: when the run is stopped (cancelled, failed, or resumed from Your
 * screen and not yet tapped), a step is still in flight, or nothing is left.
 */
internal fun nextToRun(s: LookSetup, running: Boolean, inFlight: Int?): Int = if (running && inFlight == null) s.current else -1

/** "Groove · 3 of 4 set up", or "Groove · all set up". */
internal fun setupLine(s: LookSetup): String =
    if (s.finished && s.done == s.steps.size) "${s.look.name} · all set up" else "${s.look.name} · ${s.done} of ${s.steps.size} set up"

internal fun piecesLeft(n: Int): String = if (n == 1) "One piece left" else "${countWord(n)} pieces left"

/**
 * [doc] with the id its setup step already remembers, or a fresh personal id for a built-in preset, so a widget saved
 * for manual placement is the same document Android later binds and the setup step can check.
 */
internal fun setupWidgetDoc(step: SetupStep?, doc: WidgetDocument): WidgetDocument {
    val existingId = step?.docId?.takeIf { it.isNotBlank() }
    return when {
        existingId != null && !existingId.startsWith("preset_") -> doc.copy(id = existingId)
        doc.id.startsWith("preset_") -> doc.copy(id = newLayerId("vw"))
        else -> doc
    }
}

/** How to place [widgetName] from Home when the launcher can't add widgets directly. */
internal fun manualPlacementSteps(widgetName: String): List<String> =
    listOf(
        "Touch and hold an empty spot on Home.",
        "Choose Widgets, then Alloy.",
        "Drag a widget onto Home and choose $widgetName.",
    )

// ---------- Looks ----------

internal fun pieceCount(l: AlloyLook): Int = (if (l.wallpaper != null) 1 else 0) + l.widgets.size + (if (l.icons != null) 1 else 0)

/** "A live wallpaper, 2 widgets and Sticker icons in Candy Shop." */
internal fun lookLine(l: AlloyLook): String {
    val parts = listOfNotNull(
        when (l.wallpaper) {
            is LookWallpaper.Preset -> "A live wallpaper"
            is LookWallpaper.Doc -> "A live wallpaper"
            is LookWallpaper.Still -> "A still wallpaper"
            is LookWallpaper.Picture -> "A picture wallpaper"
            null -> null
        },
        l.widgets.size.takeIf { it > 0 }?.let { if (it == 1) "1 widget" else "$it widgets" },
        l.icons?.let { "${iconsName(it)} icons" },
    )
    if (parts.isEmpty()) return ""
    val list = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    return "${list.replaceFirstChar { it.uppercase() }} in ${l.palette}."
}

/** The parts ("wallpaper", "widgets", "icons") [l] has. */
internal fun offeredParts(l: AlloyLook): List<String> =
    dev.vulcanlauncher.alloy.model.ThemeCodec.PARTS.filter {
        when (it) {
            "wallpaper" -> l.wallpaper != null
            "widgets" -> l.widgets.isNotEmpty()
            else -> l.icons != null
        }
    }

/**
 * The initially ticked parts when a look screen opens at [start]: the offered parts of the look at that page,
 * filtered to the link's [preselected] hint. [start] is coerced into the list bounds. A default selection (every
 * offered part is allowed) leaves [occupiedParts] unticked so setup does not replace them; a narrower explicit
 * scanned/import hint keeps its parts even when occupied.
 */
internal fun initialParts(
    looks: List<AlloyLook>,
    start: Int,
    preselected: List<String>,
    occupiedParts: Set<String> = emptySet(),
): Set<String> {
    if (looks.isEmpty()) return emptySet()
    val look = looks[start.coerceIn(0, looks.lastIndex)]
    val offered = offeredParts(look)
    val picked = offered.filter { it in preselected }
    val explicit = picked.size < offered.size
    return picked.filter { explicit || it !in occupiedParts }.toSet()
}

/** [l] keeping only the parts ("wallpaper", "widgets", "icons") the user ticked. */
internal fun AlloyLook.only(parts: Collection<String>) =
    copy(
        wallpaper = wallpaper.takeIf { "wallpaper" in parts },
        widgets = if ("widgets" in parts) widgets else emptyList(),
        icons = icons.takeIf { "icons" in parts },
    )

/** What Save for later keeps: a scanned look saves its ticked parts; a built-in or saved look keeps the whole look. */
internal fun lookToSave(look: AlloyLook, selected: Collection<String>, scanned: Boolean): AlloyLook =
    if (scanned) look.only(selected) else look

/**
 * The line under a built-in or saved look's part checkboxes explaining occupied parts. Null when none are occupied
 * or for a scanned look, whose parts come from its link.
 */
internal fun partsNote(look: AlloyLook, occupiedParts: Set<String>, scanned: Boolean): String? {
    if (scanned) return null
    val offered = offeredParts(look)
    val occupied = offered.count { it in occupiedParts }
    return when {
        occupied == 0 -> null
        occupied == offered.size -> "Everything in this look is already on your phone. Tick any pieces you want to replace."
        else -> "Pieces already on your phone stay as they are unless you tick them."
    }
}

/** [l] in another palette: the look, its still and its icons follow it. Built-in widgets keep their own colors. */
internal fun AlloyLook.inPalette(p: String) =
    copy(
        palette = p,
        wallpaper = (wallpaper as? LookWallpaper.Still)?.copy(palette = null) ?: wallpaper,
        widgets = widgets.map {
            when (it) {
                is LookWidget.Clock -> it.copy(palette = null)
                is LookWidget.Player -> it.copy(palette = null)
                else -> it
            }
        },
        icons = icons?.let { i -> i.copy(palette = null, appColors = false) },
    )

/** Palettes a look sheet offers: the look's own first, then a few that suit most looks. */
internal fun lookPalettes(l: AlloyLook): List<String> = (listOf(l.palette) + listOf("Dusk", "Candy Shop", "Sunny Side", "Coast", "Matcha")).distinct().take(4)

/** Colors › a palette: every palette-aware piece of the set follows [p] at once, the icons included. */
internal fun AlloyTheme.followingPalette(p: String) = copy(palette = p, wallPalette = null, clockPalette = null, musicPalette = null, iconsPalette = null, appColors = false)

/** Colors › Default: only the icons change, to each app's own color; the wallpaper, widgets and per-app styles stay. */
internal fun AlloyTheme.withAppIconColors() = copy(appColors = true)

/** What a colors row shows as chosen: Default ([APP_COLORS]) when the icons use app colors, else the palette. */
internal fun colorChoice(t: AlloyTheme): String = if (t.appColors) APP_COLORS else t.palette

internal fun colorChoice(l: AlloyLook): String = if (l.icons?.appColors == true) APP_COLORS else l.palette

/**
 * [start] as the person chose on its colors row: Default keeps [current] and only gives its icons app colors; a palette
 * recolors the look (its own palette just makes the icons follow it).
 */
internal fun lookInChoice(start: AlloyLook, current: AlloyLook, choice: String): AlloyLook =
    when (choice) {
        APP_COLORS -> current.copy(icons = current.icons?.copy(appColors = true))
        start.palette -> start.copy(icons = start.icons?.copy(appColors = false))
        else -> start.inPalette(choice)
    }

/** The line under Colors while Default is chosen. */
internal const val DEFAULT_COLORS_LINE = "Each app keeps its own icon color. Your wallpaper stays as it is."

/** Four real app colors, for Default's swatch, so it does not read as a palette. */
internal val DEFAULT_SWATCH_APPS = listOf("spotify", "instagram", "whatsapp", "youtube")

/**
 * Which of [s]'s pieces are on the phone now, per step, as far as Android lets Alloy check: a widget is on Home, the
 * live wallpaper is Alloy's with that piece, a still or picture wallpaper Alloy set is still the Home wallpaper. Icons
 * can't be checked, so they count once their step is done.
 */
internal fun piecesOnPhone(s: LookSetup, placedDocIds: Set<String>, liveWallpaperId: String?, stillOn: Boolean?, pictureOn: Boolean): List<Boolean> {
    val live = reconcile(s.copy(steps = s.steps.map { it.copy(state = StepState.PENDING) }), placedDocIds, liveWallpaperId)
    return s.steps.mapIndexed { i, step ->
        when (step.kind) {
            StepKind.WIDGET -> if (step.docId != null) step.docId in placedDocIds else step.state == StepState.DONE
            StepKind.WALLPAPER -> when (s.look.wallpaper) {
                is LookWallpaper.Preset, is LookWallpaper.Doc -> live.steps[i].state == StepState.DONE
                is LookWallpaper.Picture -> step.state == StepState.DONE && pictureOn
                else -> step.state == StepState.DONE && stillOn != false
            }
            StepKind.ICONS -> step.state == StepState.DONE
        }
    }
}

/** "4 of 5 pieces are on your phone", or "Everything is on your phone". */
internal fun piecesLine(on: List<Boolean>): String {
    val n = on.count { it }
    return when {
        n == on.size -> "Everything is on your phone"
        n == 1 && on.size == 1 -> "Everything is on your phone"
        else -> "$n of ${on.size} ${if (on.size == 1) "piece is" else "pieces are"} on your phone"
    }
}

// ---------- Starters search (A2/A3) ----------

/** What the "does" chips say, in their order. */
internal val DOES = listOf("clock", "date", "weather", "music", "calendar", "battery", "steps", "tasks", "web", "tools")

/** The "does" chips for [pieces]: only the ones some piece does. */
internal fun doesChips(pieces: Collection<Collection<String>>): List<String> {
    val all = pieces.flatten().toSet()
    return DOES.filter { it in all }
}

/** Lower-case words one search looks through: name, what it does, size ("4x2") and look. */
internal fun searchText(vararg words: String?): String = words.filterNotNull().joinToString(" ").lowercase(Locale.ROOT).replace('×', 'x')

/** True when every word of [query] is somewhere in [text] (from [searchText]). */
internal fun matches(query: String, text: String): Boolean =
    query.lowercase(Locale.ROOT).replace('×', 'x').split(' ', '\t').filter { it.isNotEmpty() }.all { it in text }

/** The Starters filter: a "does" chip, then the search. */
internal fun <T> filterStarters(items: List<T>, query: String, does: String?, doesOf: (T) -> Collection<String>, text: (T) -> String): List<T> =
    items.filter { (does == null || does in doesOf(it)) && matches(query, text(it)) }

/** The launcher's configure picker: saved widgets first, then built-ins, once each and never a wallpaper. */
internal fun pickerWidgets(builtins: List<WidgetDocument>, saved: List<WidgetDocument>, placed: List<WidgetDocument> = emptyList()): List<WidgetDocument> =
    (saved + placed + builtins).filter { it.kind != dev.vulcanlauncher.alloy.model.DocumentKind.WALLPAPER }.distinctBy { it.id }

// ---------- Your screen (A1) ----------

internal enum class RowKind { LIVE_WALLPAPER, STILL, PICTURE, WIDGET, ICONS }

/** One thing on the phone, with the state Alloy can check. [status] null means Android doesn't say. */
internal data class ScreenRow(val kind: RowKind, val id: String, val name: String, val detail: String, val status: String?, val on: Boolean, val placedId: Int? = null)

/**
 * Your screen's list: wallpapers, then widgets on Home before the ones waiting, then icons.
 * [placed] maps a widget's doc id to a Home id; [liveId] is the live wallpaper's doc id when Alloy's is live;
 * [still] is the set's still wallpaper (name, on Home or not or unknown) when Alloy has set one, left out once a live one took its place; [picture] is a look's
 * picture wallpaper (look name, on Home or not), and replaces the still row when it was set after it (see [pictureIsNewer]).
 */
internal fun screenRows(
    docs: List<WidgetDocument>,
    placed: Map<String, Int>,
    liveId: String?,
    still: Pair<String, Boolean?>?,
    iconLine: String,
    iconsDetail: String,
    shortcutsOnHome: Int,
    picture: Pair<String, Boolean>? = null,
): List<ScreenRow> {
    val walls = docs.filter { it.kind == dev.vulcanlauncher.alloy.model.DocumentKind.WALLPAPER }
        .map { ScreenRow(RowKind.LIVE_WALLPAPER, it.id, it.name, "Live wallpaper", if (it.id == liveId) "Live now" else "Not set", it.id == liveId) }
        .sortedByDescending { it.on }
    val stillRow = picture?.let { (name, on) -> ScreenRow(RowKind.PICTURE, "picture", name, "Picture wallpaper", if (on) "On Home" else "Not set", on) }
        ?: still?.takeIf { (_, on) -> on != false || liveId == null }?.let { (name, on) ->
            ScreenRow(RowKind.STILL, "still", name, "Still wallpaper", on?.let { if (it) "On Home" else "Not set" }, on == true)
        }
    val widgets = docs.filter { it.kind != dev.vulcanlauncher.alloy.model.DocumentKind.WALLPAPER }
        .map { ScreenRow(RowKind.WIDGET, it.id, it.name, gridLabel(it), if (it.id in placed) "On Home" else "Not placed", it.id in placed, placed[it.id]) }
        .sortedByDescending { it.on }
    val icons = ScreenRow(RowKind.ICONS, "icons", iconLine, iconsDetail, if (shortcutsOnHome > 0) "${countWord(shortcutsOnHome)} on Home" else null, shortcutsOnHome > 0)
    return walls + listOfNotNull(stillRow) + widgets + icons
}

/** Android numbers each wallpaper it sets upward, so the higher system id is the one set last. */
internal fun pictureIsNewer(pictureId: Int?, stillId: Int?): Boolean = pictureId != null && (stillId == null || pictureId > stillId)

/** Open on Your screen once anything is set up, else on Starters. */
internal fun opensOnYourScreen(docs: Int, stillSet: Boolean, savedLooks: Int, setup: LookSetup?): Boolean = docs > 0 || stillSet || savedLooks > 0 || setup != null

/** Saving a look whose name is already saved replaces it and moves it to the front. */
internal fun upsertLook(list: List<AlloyLook>, l: AlloyLook): List<AlloyLook> = (listOf(l) + list.filterNot { it.name == l.name }).take(MAX_SAVED_LOOKS)

internal const val MAX_SAVED_LOOKS = 24
