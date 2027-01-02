package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.AlloyTheme
import dev.vulcanlauncher.alloy.model.ApiBlueprint
import dev.vulcanlauncher.alloy.model.IconOverride
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookIcons
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.WidgetCodec
import dev.vulcanlauncher.alloy.model.WidgetDocument
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LookLogicTest {
    private val icons = LookIcons("sticker", 20, 18, 0, palette = "Coast", appColors = true)
    private val look = AlloyLook(
        name = "Groove",
        palette = "Candy Shop",
        wallpaper = LookWallpaper.Preset("pop_groove_wallpaper"),
        widgets = listOf(LookWidget.Preset("pop_groove_clock", "4x2"), LookWidget.Clock(1, 0, 1, 100, palette = "Matcha")),
        icons = icons,
    )

    @Test
    fun setupWalksOneStepPerPieceAndSurvivesARestart() {
        val s = LookSetup.start(look)
        assertEquals(listOf(StepKind.WALLPAPER, StepKind.ICONS, StepKind.WIDGET, StepKind.WIDGET), s.steps.map { it.kind })
        assertEquals("pop_groove_clock", s.steps[2].docId)
        assertNull(s.steps[3].docId)
        assertEquals(0, s.current)
        assertEquals("Groove · 0 of 4 set up", setupLine(s))

        // Done, then skipped: the current step moves past both; a skipped step is not "done".
        val half = s.with(0, StepState.DONE).with(1, StepState.SKIPPED).with(3, StepState.PENDING, "personal_1")
        assertEquals(2, half.current)
        assertEquals(1, half.done)
        assertEquals(2, half.pending)
        assertEquals("Two pieces left", piecesLeft(half.pending))
        assertEquals(half, LookSetup.decode(LookSetup.encode(half)))

        val all = half.with(1, StepState.DONE).with(2, StepState.DONE).with(3, StepState.DONE)
        assertTrue(all.finished)
        assertEquals("Groove · all set up", setupLine(all))
        assertEquals("Groove · 3 of 4 set up", setupLine(all.with(1, StepState.SKIPPED)))
        assertTrue(all.with(1, StepState.SKIPPED).finished)

        // Unreadable or out-of-date saves never crash: garbage is dropped, a changed look starts over.
        assertNull(LookSetup.decode("{nope"))
        val stale = LookSetup.encode(half).replace("\"steps\":[", "\"steps\":[{\"s\":\"DONE\"},")
        assertEquals(LookSetup.start(look), LookSetup.decode(stale))
        // A save from the old order (wallpaper, widgets, icons, no kinds) starts over.
        val old = LookSetup.encode(half).replace(Regex("\"k\":\"[A-Z]+\","), "")
        assertEquals(LookSetup.start(look), LookSetup.decode(old))
    }

    @Test
    fun setupRunsAloneUntilAndroidMustConfirm() {
        val s = LookSetup.start(look)
        // Live wallpaper and widgets wait on Android; icons never do, nor does a still or picture wallpaper.
        assertEquals(listOf(StepRun.CONFIRM, StepRun.INSTANT, StepRun.CONFIRM, StepRun.CONFIRM), s.steps.map { stepRun(it, look) })
        val picture = look.copy(wallpaper = LookWallpaper.Picture("https://example.com/a.webp", "ab".repeat(32)))
        assertEquals(StepRun.INSTANT, stepRun(LookSetup.start(picture).steps[0], picture))
        val still = look.copy(wallpaper = LookWallpaper.Still(1, 2, 3))
        assertEquals(StepRun.INSTANT, stepRun(LookSetup.start(still).steps[0], still))

        assertEquals(0, nextToRun(s, running = true, inFlight = null))
        assertEquals(-1, nextToRun(s, running = true, inFlight = 0))
        // Stopped (a cancel, a failure, or a resume not yet tapped): nothing opens by itself.
        assertEquals(-1, nextToRun(s, running = false, inFlight = null))
        assertEquals(2, nextToRun(s.with(0, StepState.DONE).with(1, StepState.SKIPPED), running = true, inFlight = null))
        assertEquals(-1, nextToRun(s.copy(steps = s.steps.map { it.copy(state = StepState.DONE) }), running = true, inFlight = null))
    }

    @Test
    fun reconcileOnlyTicksWhatAndroidShows() {
        val s = LookSetup.start(look).with(3, StepState.PENDING, "personal_1")
        val r = reconcile(s, placedDocIds = setOf("pop_groove_clock", "personal_1"), liveWallpaperId = "pop_groove_wallpaper")
        assertEquals(listOf(StepState.DONE, StepState.PENDING, StepState.DONE, StepState.DONE), r.steps.map { it.state })
        // Nothing placed, another wallpaper live: nothing changes. A skipped step stays skipped.
        assertEquals(s, reconcile(s, emptySet(), "other"))
        val skipped = s.with(2, StepState.SKIPPED)
        assertEquals(StepState.SKIPPED, reconcile(skipped, setOf("pop_groove_clock"), null).steps[2].state)
        // A still wallpaper is only ticked by the app when it sets it.
        val still = LookSetup.start(look.copy(wallpaper = LookWallpaper.Still(1, 2, 3)))
        assertEquals(StepState.PENDING, reconcile(still, emptySet(), "pop_groove_wallpaper").steps[0].state)
    }

    @Test
    fun looksDescribeAndNarrowThemselves() {
        assertEquals(4, pieceCount(look))
        assertEquals("A live wallpaper, 2 widgets and Sticker icons in Candy Shop.", lookLine(look))
        assertEquals("1 widget in Dusk.", lookLine(AlloyLook("x", "Dusk", widgets = listOf(LookWidget.Player(0, 100)))).replaceFirstChar { it.lowercaseChar() })
        assertEquals("", lookLine(AlloyLook("x", "Dusk")))
        assertEquals(listOf("wallpaper", "widgets", "icons"), offeredParts(look))
        val icOnly = look.only(listOf("icons"))
        assertNull(icOnly.wallpaper)
        assertTrue(icOnly.widgets.isEmpty())
        assertEquals(listOf("icons"), offeredParts(icOnly))

        // A palette change reaches the still, clock, player and icons; built-in widgets keep theirs.
        val p = look.copy(wallpaper = LookWallpaper.Still(0, 1, 2, palette = "Sepia")).inPalette("Dusk")
        assertEquals("Dusk", p.palette)
        assertNull((p.wallpaper as LookWallpaper.Still).palette)
        assertEquals(look.widgets[0], p.widgets[0])
        assertNull((p.widgets[1] as LookWidget.Clock).palette)
        assertNull(p.icons!!.palette)
        assertFalse(p.icons!!.appColors)
        assertEquals("Candy Shop", lookPalettes(look).first())
        assertEquals(4, lookPalettes(look).distinct().size)
    }

    @Test
    fun oneSearchCoversNamesDoesAndSize() {
        data class P(val name: String, val size: String, val does: List<String>)
        val items = listOf(P("Vinyl Deck", "4×2", listOf("music")), P("Horizon", "4×1", listOf("clock", "weather")), P("Tiny Date", "2×1", listOf("date")))
        val text = { p: P -> searchText(p.name, p.size, *p.does.toTypedArray()) }
        fun names(q: String, does: String? = null) = filterStarters(items, q, does, { it.does }, text).map { it.name }
        assertEquals(items.map { it.name }, names(""))
        assertEquals(listOf("Vinyl Deck"), names("4x2"))
        assertEquals(listOf("Vinyl Deck"), names("4×2"))
        assertEquals(listOf("Horizon"), names("WEATHER  4x"))
        assertEquals(listOf("Horizon", "Tiny Date"), names("", "clock") + names("", "date"))
        assertEquals(emptyList<String>(), names("vinyl", "clock"))
        assertEquals(listOf("clock", "date", "weather", "music"), doesChips(items.map { it.does }))
    }

    @Test
    fun yourScreenListsOnlyWhatAlloyCanCheck() {
        val docs = File("src/main/assets/gallery").listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json", "pictures.json") }
            .map { ((WidgetCodec.decodeAny(it.readText())) as CodecResult.Ok).value }
        val walls = docs.filter { it.kind == DocumentKind.WALLPAPER }.take(2)
        val widgets = docs.filter { it.kind != DocumentKind.WALLPAPER }.take(3)
        val rows = screenRows(walls + widgets, mapOf(widgets[2].id to 11), walls[1].id, "Dunes · Coast" to null, "Sticker icons", "App colors", 0)
        assertEquals(
            listOf(RowKind.LIVE_WALLPAPER, RowKind.LIVE_WALLPAPER, RowKind.STILL, RowKind.WIDGET, RowKind.WIDGET, RowKind.WIDGET, RowKind.ICONS),
            rows.map { it.kind },
        )
        // Live first, placed widgets first; the still and icons say nothing Android can't tell.
        assertEquals(walls[1].id to "Live now", rows[0].id to rows[0].status)
        assertEquals("Not set", rows[1].status)
        assertNull(rows[2].status)
        assertEquals(Triple(widgets[2].id, "On Home", 11), Triple(rows[3].id, rows[3].status, rows[3].placedId))
        assertEquals("Not placed", rows[4].status)
        assertNull(rows.last().status)
        val more = screenRows(emptyList(), emptyMap(), null, "Dunes" to true, "Ink icons", "", 3)
        assertEquals(listOf("On Home", "Three on Home"), more.map { it.status })
        assertEquals("Not set", screenRows(emptyList(), emptyMap(), null, "Dunes" to false, "", "", 0)[0].status)
        // A live wallpaper took the still one's place, so the still one isn't listed as on the phone.
        assertTrue(screenRows(emptyList(), emptyMap(), "live", "Dunes" to false, "", "", 0).none { it.kind == RowKind.STILL })

        // A picture set after the still takes its row; tapping it opens nothing.
        val pic = screenRows(emptyList(), emptyMap(), null, "Dunes" to true, "", "", 0, picture = "Azulejo Tiles" to true)
        assertEquals(listOf(RowKind.PICTURE, RowKind.ICONS), pic.map { it.kind })
        assertEquals(listOf("Azulejo Tiles", "Picture wallpaper", "On Home"), listOf(pic[0].name, pic[0].detail, pic[0].status))
        assertEquals("Not set", screenRows(emptyList(), emptyMap(), null, null, "", "", 0, picture = "A" to false)[0].status)
        assertTrue(pictureIsNewer(5, null))
        assertTrue(pictureIsNewer(7, 6))
        assertFalse(pictureIsNewer(6, 7))
        assertFalse(pictureIsNewer(null, 3))
    }

    @Test
    fun firstOpenAndSavedLooks() {
        assertFalse(opensOnYourScreen(0, false, 0, null))
        assertTrue(opensOnYourScreen(1, false, 0, null))
        assertTrue(opensOnYourScreen(0, true, 0, null))
        assertTrue(opensOnYourScreen(0, false, 1, null))
        assertTrue(opensOnYourScreen(0, false, 0, LookSetup.start(look)))

        val a = AlloyLook("A", "Dusk")
        val b = AlloyLook("B", "Dusk")
        assertEquals(listOf(b, a), upsertLook(listOf(a), b))
        assertEquals(listOf(a.copy(palette = "Coast"), b), upsertLook(listOf(b, a), a.copy(palette = "Coast")))
        assertEquals(MAX_SAVED_LOOKS, (1..40).fold(emptyList<AlloyLook>()) { l, i -> upsertLook(l, AlloyLook("$i", "Dusk")) }.size)
    }

    @Test
    fun choosingAPaletteMakesTheIconsFollowIt() {
        val t = AlloyTheme(palette = "Dusk", appColors = true)
        val next = t.followingPalette("Coast")
        assertFalse(next.appColors)
        assertEquals("Coast", colorChoice(next))
    }

    @Test
    fun paletteThenDefaultThenPalette() {
        val own = mapOf("spotify" to IconOverride(color = "#123456"))
        val t = AlloyTheme(palette = "Dusk", appColors = false, overrides = own)
        val def = t.followingPalette("Coast").withAppIconColors()
        assertTrue(def.appColors)
        assertEquals("Coast", def.palette)
        assertEquals(APP_COLORS, colorChoice(def))
        val back = def.followingPalette("Matcha")
        assertFalse(back.appColors)
        assertEquals("Matcha", colorChoice(back))
        assertEquals(own, def.overrides)
        assertEquals(own, back.overrides)
    }

    @Test
    fun defaultLeavesTheWallpaperAndWidgetsAlone() {
        val t = AlloyTheme(palette = "Dusk", wallPalette = "Sepia", clockPalette = "Matcha", appColors = false)
        val def = t.withAppIconColors()
        assertEquals("Sepia", def.wallPalette)
        assertEquals("Matcha", def.clockPalette)
        assertEquals("Dusk", def.palette)
    }

    @Test
    fun aLookWithAppColorsKeepsDefaultUntilAPaletteIsChosen() {
        val withApp = look.copy(icons = icons.copy(appColors = true))
        assertEquals(APP_COLORS, colorChoice(withApp))
        val coast = lookInChoice(withApp, withApp, "Coast")
        assertFalse(coast.icons!!.appColors)
        assertEquals("Coast", coast.palette)
        val def = lookInChoice(withApp, coast, APP_COLORS)
        assertTrue(def.icons!!.appColors)
        assertEquals("Coast", def.palette)
        val own = lookInChoice(withApp, def, withApp.palette)
        assertEquals(withApp.palette, colorChoice(own))
    }

    @Test
    fun piecesOnPhoneOnlyCountWhatAndroidShows() {
        val s = LookSetup.start(look).with(0, StepState.DONE).with(1, StepState.DONE).with(2, StepState.DONE)
        // The live wallpaper isn't Alloy's now and the clock widget was removed from Home.
        val on = piecesOnPhone(s, placedDocIds = emptySet(), liveWallpaperId = null, stillOn = null, pictureOn = false)
        assertEquals(listOf(false, true, false, false), on)
        assertEquals("1 of 4 pieces are on your phone", piecesLine(on))
        val all = piecesOnPhone(s.with(3, StepState.DONE), setOf("pop_groove_clock"), "pop_groove_wallpaper", null, false)
        assertEquals(listOf(true, true, true, true), all)
        assertEquals("Everything is on your phone", piecesLine(all))
    }

    @Test
    fun initialPartsPicksFromTheStartingLook() {
        val a = AlloyLook("A", "Dusk", wallpaper = LookWallpaper.Still(0, 1, 2), icons = icons)
        val b = AlloyLook("B", "Coast", widgets = listOf(LookWidget.Preset("w1", "4x2")))
        val looks = listOf(a, b)
        // Start at page 0: parts come from look A (wallpaper + icons, no widgets).
        assertEquals(setOf("wallpaper", "icons"), initialParts(looks, 0, listOf("wallpaper", "widgets", "icons")))
        // Start at page 1: parts come from look B (widgets only).
        assertEquals(setOf("widgets"), initialParts(looks, 1, listOf("wallpaper", "widgets", "icons")))
        // Out-of-bounds start is coerced: 99 -> lastIndex (look B), -1 -> 0 (look A).
        assertEquals(setOf("widgets"), initialParts(looks, 99, listOf("wallpaper", "widgets", "icons")))
        assertEquals(setOf("wallpaper", "icons"), initialParts(looks, -1, listOf("wallpaper", "widgets", "icons")))
        // Preselected hint filters the offered parts.
        assertEquals(setOf("icons"), initialParts(looks, 0, listOf("icons")))
        assertEquals(emptySet<String>(), initialParts(looks, 0, emptyList()))
        // Empty list is safe.
        assertEquals(emptySet<String>(), initialParts(emptyList(), 0, listOf("wallpaper")))
    }

    @Test
    fun occupiedPartsStartUntickedUnlessExplicitlyPreselected() {
        val a = AlloyLook("A", "Dusk", wallpaper = LookWallpaper.Still(0, 1, 2), icons = icons)
        val b = AlloyLook("B", "Coast", widgets = listOf(LookWidget.Preset("w1", "4x2")))
        val looks = listOf(a, b)
        val all = listOf("wallpaper", "widgets", "icons")
        // A default selection ticks only the parts not already on the phone.
        assertEquals(setOf("icons"), initialParts(looks, 0, all, occupiedParts = setOf("wallpaper")))
        assertEquals(setOf("widgets"), initialParts(looks, 1, all, occupiedParts = setOf("wallpaper", "icons")))
        // All parts occupied is safe: nothing is ticked by default, so setup replaces nothing by accident.
        assertEquals(emptySet<String>(), initialParts(looks, 0, all, occupiedParts = setOf("wallpaper", "icons")))
        // An explicit scanned/import preselection still ticks its parts even when occupied.
        assertEquals(setOf("icons"), initialParts(looks, 0, listOf("icons"), occupiedParts = setOf("icons")))
        // Occupied parts a look does not offer are ignored.
        assertEquals(setOf("widgets"), initialParts(looks, 1, all, occupiedParts = setOf("wallpaper", "icons")))
        // Existing behavior with no occupied parts is unchanged.
        assertEquals(setOf("wallpaper", "icons"), initialParts(looks, 0, all))

        // Explanation for occupied parts, including when everything is occupied.
        assertEquals("Pieces already on your phone stay as they are unless you tick them.", partsNote(a, setOf("wallpaper"), false))
        assertEquals("Everything in this look is already on your phone. Tick any pieces you want to replace.", partsNote(a, setOf("wallpaper", "icons"), false))
        assertNull(partsNote(a, emptySet(), false))
        assertNull(partsNote(a, setOf("wallpaper"), true))

        // Saving keeps the whole built-in/saved look even with a partial setup selection; a scanned look saves its ticked parts.
        val partial = look.only(listOf("icons"))
        assertEquals(look, lookToSave(look, listOf("icons"), scanned = false))
        assertEquals(partial, lookToSave(look, listOf("icons"), scanned = true))
        assertEquals(0, pieceCount(look.only(emptyList())))
    }

    @Test
    fun pieceNameStripsLookPrefixAndPreservesMultiWordTitles() {
        val baseDoc = (WidgetCodec.decodeAny(File("src/main/assets/gallery/pop_groove_clock.json").readText()) as CodecResult.Ok).value
        val groove = AlloyLook("Groove", "Candy Shop", wallpaper = LookWallpaper.Preset("pop_groove_wallpaper"), icons = icons)
        val resolved =
            ResolvedLook(
                wallpaper = null,
                widgets = listOf(
                    baseDoc.copy(name = "Groove Clock"),
                    baseDoc.copy(name = "Groove · Tape"),
                    baseDoc.copy(name = "Neon Drive"),
                ),
                theme = AlloyTheme(),
            )
        assertEquals("wallpaper", pieceName(SetupStep(StepKind.WALLPAPER), groove, resolved))
        assertEquals("sticker icons", pieceName(SetupStep(StepKind.ICONS), groove, resolved))
        assertEquals("clock", pieceName(SetupStep(StepKind.WIDGET, widget = 0), groove, resolved))
        assertEquals("tape", pieceName(SetupStep(StepKind.WIDGET, widget = 1), groove, resolved))
        assertEquals("Neon Drive", pieceName(SetupStep(StepKind.WIDGET, widget = 2), groove, resolved))
    }

    @Test
    fun setupWidgetKeepsItsIdForThePickerAndManualGuidance() {
        val base = WidgetDocument(id = "vw_clock", name = "Groove Clock")
        assertEquals("saved_id", setupWidgetDoc(SetupStep(StepKind.WIDGET, docId = "saved_id"), base).id)
        assertTrue(setupWidgetDoc(null, base.copy(id = "preset_clock")).id.startsWith("vw_"))
        assertEquals("vw_clock", setupWidgetDoc(SetupStep(StepKind.WIDGET), base).id)
        assertEquals(
            listOf(
                "Touch and hold an empty spot on Home.",
                "Choose Widgets, then Alloy.",
                "Drag a widget onto Home and choose Groove Clock.",
            ),
            manualPlacementSteps("Groove Clock"),
        )
    }

    @Test
    fun pickerShowsSavedWidgetsBeforeBuiltinsWithoutWallpapersOrDuplicates() {
        val builtin = WidgetDocument(id = "pop_groove_clock", name = "Groove Clock")
        val saved = WidgetDocument(id = "vw_saved", name = "My Clock")
        val savedOverride = WidgetDocument(id = "pop_groove_clock", name = "Tweaked Groove Clock")
        val wallpaper = WidgetDocument(id = "wall", name = "Wall", kind = DocumentKind.WALLPAPER)
        val list = pickerWidgets(listOf(builtin, wallpaper), listOf(saved, savedOverride))
        assertEquals(listOf("vw_saved", "pop_groove_clock"), list.map { it.id })
        assertEquals("Tweaked Groove Clock", list[1].name)
    }

    @Test
    fun missingApiPromptDistinguishesKeylessAndTokenApis() {
        val gh = (WidgetCodec.decodeAny(File("src/main/assets/gallery/github_api.json").readText()) as CodecResult.Ok).value
        val hn = (WidgetCodec.decodeAny(File("src/main/assets/gallery/hn_list.json").readText()) as CodecResult.Ok).value

        val (ghTitle, ghDetail) = missingApiPrompt(gh, listOf("github", "commits"))
        assertEquals("Needs API connection", ghTitle)
        assertFalse(ghDetail.contains("Token", ignoreCase = true))

        val (hnTitle, _) = missingApiPrompt(hn, listOf("hn"))
        assertEquals("Needs API connection", hnTitle)

        val tokenDoc = gh.copy(apiSpecs = listOf(ApiBlueprint(id = "private", name = "Private", headerNames = listOf("Authorization"))))
        val (tokTitle, tokDetail) = missingApiPrompt(tokenDoc, listOf("private"))
        assertEquals("Needs a token", tokTitle)
        assertTrue(tokDetail.contains("Tokens stay on this phone"))

        val (unknownTitle, _) = missingApiPrompt(gh, listOf("unspecified"))
        assertEquals("Needs a token", unknownTitle)
    }

    @Test
    fun tappingPlayerOnlyRunsPlayerEvenWithClockWaiting() {
        val s = LookSetup.start(look).with(1, StepState.DONE).with(2, StepState.PENDING, "saved_clock")
        val player = s.onlyStep(3)
        assertEquals(3, player.current)
        assertEquals(1, player.pending)
        assertEquals(StepState.DONE, player.steps[1].state)
        assertEquals("saved_clock", player.steps[2].docId)
        assertTrue(player.with(3, StepState.DONE).finished)
        assertEquals(2, player.onlyStep(2).current)
    }

    @Test
    fun tabletRowsMatchThePreviewAndKeepSavedCopies() {
        val clock = WidgetDocument(id = "pop_groove_clock", name = "Clock")
        val wall = WidgetDocument(id = "pop_groove_wallpaper", name = "Wall", kind = DocumentKind.WALLPAPER)
        val other = WidgetDocument(id = "other", name = "Personal")
        val setup = LookSetup.start(look)
        val saved = screenRows(listOf(other, clock.copy(name = "My clock")), emptyMap(), null, null, "Icons", "Coast", 0)
        val resolved = ResolvedLook(wall, listOf(clock, null), AlloyTheme())
        val entries = lookRows(saved, setup, listOf(false, true, false, false), resolved)
        assertEquals(listOf(0, 2, 3, null, null), entries.map { it.step })
        assertEquals(wall, entries.first().preview)
        assertEquals("My clock", entries[1].row.name)
        assertFalse(entries[1].suggested)
        assertTrue(entries[2].suggested)
        assertEquals("Personal", entries.last().row.name)
        assertNull(lookRows(saved, setup, listOf(false, true, true, false), resolved)[1].step)
    }
}
