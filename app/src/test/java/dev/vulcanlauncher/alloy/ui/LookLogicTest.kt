package dev.vulcanlauncher.alloy.ui

import dev.vulcanlauncher.alloy.model.AlloyLook
import dev.vulcanlauncher.alloy.model.CodecResult
import dev.vulcanlauncher.alloy.model.DocumentKind
import dev.vulcanlauncher.alloy.model.LookIcons
import dev.vulcanlauncher.alloy.model.LookWallpaper
import dev.vulcanlauncher.alloy.model.LookWidget
import dev.vulcanlauncher.alloy.model.WidgetCodec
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
        assertEquals(listOf(StepKind.WALLPAPER, StepKind.WIDGET, StepKind.WIDGET, StepKind.ICONS), s.steps.map { it.kind })
        assertEquals("pop_groove_clock", s.steps[1].docId)
        assertNull(s.steps[2].docId)
        assertEquals(0, s.current)
        assertEquals("Groove · 0 of 4 set up", setupLine(s))

        // Done, then skipped: the current step moves past both; a skipped step is not "done".
        val half = s.with(0, StepState.DONE).with(1, StepState.SKIPPED).with(2, StepState.PENDING, "personal_1")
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
    }

    @Test
    fun reconcileOnlyTicksWhatAndroidShows() {
        val s = LookSetup.start(look).with(2, StepState.PENDING, "personal_1")
        val r = reconcile(s, placedDocIds = setOf("pop_groove_clock", "personal_1"), liveWallpaperId = "pop_groove_wallpaper")
        assertEquals(listOf(StepState.DONE, StepState.DONE, StepState.DONE, StepState.PENDING), r.steps.map { it.state })
        // Nothing placed, another wallpaper live: nothing changes. A skipped step stays skipped.
        assertEquals(s, reconcile(s, emptySet(), "other"))
        val skipped = s.with(1, StepState.SKIPPED)
        assertEquals(StepState.SKIPPED, reconcile(skipped, setOf("pop_groove_clock"), null).steps[1].state)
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
        val docs = File("src/main/assets/gallery").listFiles().orEmpty().filter { it.extension == "json" && it.name !in setOf("index.json", "meta.json", "looks.json") }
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
}
