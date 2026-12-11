package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
import dev.vulcanlauncher.alloy.formula.FormulaContext
import dev.vulcanlauncher.alloy.formula.TimerSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveWidgetMotionTest {
    @Test
    fun codecRoundTripsAllLauncherDrivenMotionFields() {
        val doc =
            WidgetDocument(
                id = "live_motion_doc",
                name = "Live Motion Demo",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ClockLayer(
                                    id = "ck_live",
                                    style = ClockStyle.SWISS,
                                    timezone = "Asia/Tokyo",
                                    showSeconds = true,
                                    live = true,
                                ),
                                WidgetLayer.TextLayer(
                                    id = "tx_timer",
                                    text = "\$st(timer, focus)\$",
                                    liveTimer = "focus",
                                    liveTimerFormat = "Focus %s",
                                    touch = TouchAction(TouchActionType.TIMER_TOGGLE, target = "focus", arg = "25"),
                                ),
                                WidgetLayer.RepeatLayer(
                                    id = "rp_scroll",
                                    source = "api.hn.items",
                                    limit = 12,
                                    scrollable = true,
                                    children = listOf(WidgetLayer.TextLayer(id = "row_tx", text = "{{ item.title }}")),
                                ),
                                WidgetLayer.OverlapGroup(
                                    id = "pg_group",
                                    pager = true,
                                    pagerIntervalMs = 5_500,
                                    clipToBounds = true,
                                    clipRadiusDp = 14f,
                                    children =
                                        listOf(
                                            WidgetLayer.TextLayer(id = "p0", text = "Page 1"),
                                            WidgetLayer.TextLayer(id = "p1", text = "Page 2"),
                                            WidgetLayer.TextLayer(id = "p2", text = "Page 3"),
                                        ),
                                ),
                            ),
                    ),
            )

        val json = WidgetCodec.encodeJson(doc)
        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value

        val clock = decoded.root.findById("ck_live") as WidgetLayer.ClockLayer
        assertTrue(clock.live)
        assertTrue(clock.showSeconds)
        assertEquals("Asia/Tokyo", clock.timezone)

        val timer = decoded.root.findById("tx_timer") as WidgetLayer.TextLayer
        assertEquals("focus", timer.liveTimer)
        assertEquals("Focus %s", timer.liveTimerFormat)

        val list = decoded.root.findById("rp_scroll") as WidgetLayer.RepeatLayer
        assertTrue(list.scrollable)
        assertEquals(12, list.limit)

        val pager = decoded.root.findById("pg_group") as WidgetLayer.OverlapGroup
        assertTrue(pager.pager)
        assertEquals(5_500, pager.pagerIntervalMs)
        assertEquals(3, pager.children.size)

        // Share link & ZIP round-trip preserve all fields too
        val link = WidgetCodec.encodeShareLink(doc)!!
        val fromLink = (WidgetCodec.decodeAny(link) as CodecResult.Ok).value
        assertTrue((fromLink.root.findById("ck_live") as WidgetLayer.ClockLayer).live)
        assertEquals("focus", (fromLink.root.findById("tx_timer") as WidgetLayer.TextLayer).liveTimer)
        assertTrue((fromLink.root.findById("rp_scroll") as WidgetLayer.RepeatLayer).scrollable)
        assertTrue((fromLink.root.findById("pg_group") as WidgetLayer.OverlapGroup).pager)
    }

    @Test
    fun defaultStaticDocumentsOmitNewFieldsAndDecodeWithSafeDefaults() {
        val doc =
            WidgetDocument(
                id = "static_doc",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ClockLayer(id = "ck1"),
                                WidgetLayer.TextLayer(id = "tx1", text = "Hello"),
                                WidgetLayer.RepeatLayer(id = "rp1", source = "calendar.events"),
                                WidgetLayer.OverlapGroup(id = "ov1"),
                            ),
                    ),
            )
        val json = WidgetCodec.encodeJson(doc)
        assertFalse(json.contains("\"live\""))
        assertFalse(json.contains("\"handShape\""))
        assertFalse(json.contains("\"hourLen\""))
        assertFalse(json.contains("\"liveTimer\""))
        assertFalse(json.contains("\"scroll\""))
        assertFalse(json.contains("\"pager\""))

        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        assertFalse((decoded.root.findById("ck1") as WidgetLayer.ClockLayer).live)
        assertEquals("", (decoded.root.findById("tx1") as WidgetLayer.TextLayer).liveTimer)
        assertFalse((decoded.root.findById("rp1") as WidgetLayer.RepeatLayer).scrollable)
        assertFalse((decoded.root.findById("ov1") as WidgetLayer.OverlapGroup).pager)
        assertEquals(VWGT_DEFAULT_PAGER_INTERVAL_MS, (decoded.root.findById("ov1") as WidgetLayer.OverlapGroup).pagerIntervalMs)
    }

    @Test
    fun pagerCapsPageCountAndClampsFlipInterval() {
        val pagesJson = (1..14).joinToString(",") { """{"id":"p$it","type":"text","text":"Page $it"}""" }
        val rawTooFast =
            """{
              "v": 2,
              "id": "pager_cap",
              "root": {
                "id": "root",
                "type": "overlap",
                "children": [
                  {"id": "pg", "type": "overlap", "pager": true, "interval": 250, "children": [$pagesJson]}
                ]
              }
            }"""
        val decodedFast = (WidgetCodec.decodeAny(rawTooFast) as CodecResult.Ok).value
        val pgFast = decodedFast.root.findById("pg") as WidgetLayer.OverlapGroup
        assertTrue(pgFast.pager)
        assertEquals(VWGT_MAX_PAGER_PAGES, pgFast.children.size)
        assertEquals(VWGT_MIN_PAGER_INTERVAL_MS, pgFast.pagerIntervalMs)
        assertEquals("p1", pgFast.children.first().id)
        assertEquals("p8", pgFast.children.last().id)

        val rawTooSlow = rawTooFast.replace("250", "999999")
        val decodedSlow = (WidgetCodec.decodeAny(rawTooSlow) as CodecResult.Ok).value
        val pgSlow = decodedSlow.root.findById("pg") as WidgetLayer.OverlapGroup
        assertEquals(VWGT_MAX_PAGER_INTERVAL_MS, pgSlow.pagerIntervalMs)

        // Non-pager overlap groups are NOT truncated to 8 children
        val nonPager = rawTooFast.replace("\"pager\": true,", "\"pager\": false,")
        val decodedRegular = (WidgetCodec.decodeAny(nonPager) as CodecResult.Ok).value
        val regularGroup = decodedRegular.root.findById("pg") as WidgetLayer.OverlapGroup
        assertFalse(regularGroup.pager)
        assertEquals(14, regularGroup.children.size)
    }

    @Test
    fun fallbackSelectionRespectsApiLevelOrientationRotationAndPageCount() {
        // AnalogClock live mode
        assertFalse(canUseLiveAnalogClock(apiLevel = 30, live = true))
        assertFalse(canUseLiveAnalogClock(apiLevel = 31, live = false))
        assertFalse(canUseLiveAnalogClock(apiLevel = 35, live = true, rotationDeg = 15f))
        assertTrue(canUseLiveAnalogClock(apiLevel = 31, live = true))

        // Chronometer live timer
        assertFalse(canUseLiveChronometer(apiLevel = 30, liveTimerKey = "focus"))
        assertFalse(canUseLiveChronometer(apiLevel = 31, liveTimerKey = ""))
        assertFalse(canUseLiveChronometer(apiLevel = 34, liveTimerKey = "focus", rotationDeg = -5f))
        assertTrue(canUseLiveChronometer(apiLevel = 31, liveTimerKey = "focus"))

        // Scrollable RepeatLayer (API 31+ and vertical only)
        assertFalse(canUseScrollableRepeat(apiLevel = 30, scrollable = true, orientation = StackOrientation.VERTICAL))
        assertFalse(canUseScrollableRepeat(apiLevel = 31, scrollable = false, orientation = StackOrientation.VERTICAL))
        assertFalse(canUseScrollableRepeat(apiLevel = 36, scrollable = true, orientation = StackOrientation.HORIZONTAL))
        assertFalse(canUseScrollableRepeat(apiLevel = 31, scrollable = true, orientation = StackOrientation.VERTICAL, rotationDeg = 90f))
        assertTrue(canUseScrollableRepeat(apiLevel = 31, scrollable = true, orientation = StackOrientation.VERTICAL))

        // Auto-cycling ViewFlipper pager (API 31+ and >= 2 pages)
        assertFalse(canUseAutoPager(apiLevel = 30, pager = true, visiblePageCount = 3))
        assertFalse(canUseAutoPager(apiLevel = 31, pager = false, visiblePageCount = 3))
        assertFalse(canUseAutoPager(apiLevel = 31, pager = true, visiblePageCount = 1))
        assertFalse(canUseAutoPager(apiLevel = 31, pager = true, visiblePageCount = 3, rotationDeg = 10f))
        assertTrue(canUseAutoPager(apiLevel = 31, pager = true, visiblePageCount = 2))
    }

    @Test
    fun computeChronometerStateHandlesRunningPausedExpiredAndIdle() {
        val nowWall = 1_700_000_000_000L
        val elapsed = 500_000L

        // Idle (null) -> fallback to static Skia text
        assertFalse(computeChronometerState(null, nowWall, elapsed).useChronometer)

        // Running with 90s left -> ticking countdown Chronometer
        val running = computeChronometerState(TimerSnapshot(targetMs = nowWall + 90_000L, remainingMs = 90_000L, running = true), nowWall, elapsed)
        assertTrue(running.useChronometer)
        assertTrue(running.running)
        assertTrue(running.countDown)
        assertEquals(90_000L, running.remainingMs)
        assertEquals(elapsed + 90_000L, running.baseElapsedMs)

        // Paused with 45s left -> frozen countdown Chronometer
        val paused = computeChronometerState(TimerSnapshot(targetMs = 0L, remainingMs = 45_000L, running = false), nowWall, elapsed)
        assertTrue(paused.useChronometer)
        assertFalse(paused.running)
        assertTrue(paused.countDown)
        assertEquals(45_000L, paused.remainingMs)
        assertEquals(elapsed + 45_000L, paused.baseElapsedMs)

        // Expired running timer -> static Skia fallback (avoids negative Chronometer display)
        val expired = computeChronometerState(TimerSnapshot(targetMs = nowWall - 5_000L, remainingMs = 0L, running = true), nowWall, elapsed)
        assertFalse(expired.useChronometer)
    }

    @Test
    fun clockHandStylingRoundTripsAndClampsHostileValues() {
        val styled =
            WidgetLayer.ClockLayer(
                id = "ck",
                live = true,
                handShape = ClockHandShape.TAPER,
                handWidth = 1.5f,
                hourLenPct = 45f,
                minuteLenPct = 90f,
                secondLenPct = 95f,
            )
        val doc = WidgetDocument(id = "hands", root = WidgetLayer.OverlapGroup(id = "root", children = listOf(styled)))
        val back = (WidgetCodec.decodeAny(WidgetCodec.encodeJson(doc)) as CodecResult.Ok).value.root.findById("ck")
        assertEquals(styled, back)

        val hostile = """{"format":"vwgt","v":2,"id":"h","root":{"id":"root","type":"overlap","children":[
            {"id":"ck","type":"clock","handShape":"zigzag","handWidth":99,"hourLen":-5,"minLen":500}]}}"""
        val ck = (WidgetCodec.decodeAny(hostile) as CodecResult.Ok).value.root.findById("ck") as WidgetLayer.ClockLayer
        assertEquals(ClockHandShape.ROUND, ck.handShape)
        assertEquals(4f, ck.handWidth)
        assertEquals(10f, ck.hourLenPct)
        assertEquals(100f, ck.minuteLenPct)
    }

    @Test
    fun resolveAnalogClockTimeZoneIdMapsPresetsAndIanaIds() {
        assertNull(resolveAnalogClockTimeZoneId(""))
        assertNull(resolveAnalogClockTimeZoneId("   "))
        assertEquals("America/New_York", resolveAnalogClockTimeZoneId("NYC"))
        assertEquals("Asia/Tokyo", resolveAnalogClockTimeZoneId("tyo"))
        assertEquals("Europe/Paris", resolveAnalogClockTimeZoneId("Europe/Paris"))
    }

    @Test
    fun formulaAnalyzerAvoidsWakeupsForLiveClockAndLiveTimer() {
        val liveOnlyDoc =
            WidgetDocument(
                id = "zero_wakeup",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ClockLayer(id = "ck", live = true, showSeconds = true),
                                WidgetLayer.TextLayer(id = "tm", text = "\$st(timer, focus)\$", liveTimer = "focus"),
                            ),
                    ),
            )
        val liveDeps = FormulaAnalyzer.analyze(liveOnlyDoc)
        assertTrue(liveDeps.hasLiveClock)
        assertTrue(liveDeps.hasLiveTimer)
        assertFalse(liveDeps.needsTime)
        assertFalse(liveDeps.needsSeconds)
        assertFalse(liveDeps.needsState)

        // Non-live clock & timer preserve original dependency flags
        val staticDoc =
            WidgetDocument(
                id = "static_clock_timer",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.ClockLayer(id = "ck", live = false),
                                WidgetLayer.TextLayer(id = "tm", text = "\$st(timer, focus)\$"),
                            ),
                    ),
            )
        val staticDeps = FormulaAnalyzer.analyze(staticDoc)
        assertFalse(staticDeps.hasLiveClock)
        assertFalse(staticDeps.hasLiveTimer)
        assertTrue(staticDeps.needsTime)
        assertTrue(staticDeps.needsState)
    }

    @Test
    fun manualPagerAndTransitionsRoundTripAndPreserveDefaultOmission() {
        val doc =
            WidgetDocument(
                id = "tap_pager_doc",
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.OverlapGroup(
                                    id = "pg_manual_flip",
                                    pager = true,
                                    pagerIntervalMs = 0,
                                    pagerTransition = PagerTransition.FLIP,
                                    touch = TouchAction(TouchActionType.PAGER, target = "next", haptic = true),
                                    children =
                                        listOf(
                                            WidgetLayer.TextLayer(id = "f1", text = "Clock"),
                                            WidgetLayer.TextLayer(id = "f2", text = "Calendar"),
                                        ),
                                ),
                                WidgetLayer.OverlapGroup(
                                    id = "pg_auto_fade",
                                    pager = true,
                                    pagerIntervalMs = 4_000,
                                    pagerTransition = PagerTransition.FADE,
                                    children =
                                        listOf(
                                            WidgetLayer.TextLayer(id = "a1", text = "One"),
                                            WidgetLayer.TextLayer(id = "a2", text = "Two"),
                                        ),
                                ),
                            ),
                    ),
            )
        val json = WidgetCodec.encodeJson(doc)
        assertTrue(json.contains("\"interval\":0"))
        assertTrue(json.contains("\"transition\":\"flip\""))
        assertFalse("Default FADE transition should be omitted", json.contains("\"transition\":\"fade\""))

        val decoded = (WidgetCodec.decodeAny(json) as CodecResult.Ok).value
        val manual = decoded.root.findById("pg_manual_flip") as WidgetLayer.OverlapGroup
        assertTrue(manual.pager)
        assertEquals(0, manual.pagerIntervalMs)
        assertFalse(isPagerAutoStart(manual.pagerIntervalMs))
        assertEquals(PagerTransition.FLIP, manual.pagerTransition)
        assertEquals(TouchActionType.PAGER, manual.touch.type)
        assertEquals("next", manual.touch.target)

        val auto = decoded.root.findById("pg_auto_fade") as WidgetLayer.OverlapGroup
        assertEquals(4_000, auto.pagerIntervalMs)
        assertTrue(isPagerAutoStart(auto.pagerIntervalMs))
        assertEquals(PagerTransition.FADE, auto.pagerTransition)

        // String "manual" interval in JSON also decodes to 0 (tap-only)
        val rawManualStr =
            """{"v":2,"id":"m_str","root":{"id":"root","type":"overlap","children":[
              {"id":"pg","type":"overlap","pager":true,"interval":"manual","transition":"slide","children":[
                {"id":"p0","type":"text","text":"A"},{"id":"p1","type":"text","text":"B"}
              ]}
            ]}}"""
        val decodedManualStr = (WidgetCodec.decodeAny(rawManualStr) as CodecResult.Ok).value
        val pgStr = decodedManualStr.root.findById("pg") as WidgetLayer.OverlapGroup
        assertEquals(0, pgStr.pagerIntervalMs)
        assertFalse(isPagerAutoStart(pgStr.pagerIntervalMs))
        assertEquals(PagerTransition.SLIDE, pgStr.pagerTransition)
    }

    @Test
    fun pagerIntervalClampingAndCommandMathWorkCorrectly() {
        assertEquals(0, clampPagerIntervalMs(0))
        assertEquals(0, clampPagerIntervalMs(-500))
        assertEquals(VWGT_MIN_PAGER_INTERVAL_MS, clampPagerIntervalMs(1))
        assertEquals(VWGT_MIN_PAGER_INTERVAL_MS, clampPagerIntervalMs(500))
        assertEquals(3_500, clampPagerIntervalMs(3_500))
        assertEquals(VWGT_MAX_PAGER_INTERVAL_MS, clampPagerIntervalMs(120_000))
        assertFalse(isPagerAutoStart(0))
        assertTrue(isPagerAutoStart(1_500))

        // Parse commands
        assertEquals(ParsedPagerAction(PagerCommand.Next, ""), parsePagerAction("next"))
        assertEquals(ParsedPagerAction(PagerCommand.Next, ""), parsePagerAction(""))
        assertEquals(ParsedPagerAction(PagerCommand.Previous, "1"), parsePagerAction("prev", "1"))
        assertEquals(ParsedPagerAction(PagerCommand.Previous, "deck"), parsePagerAction("previous", "deck"))
        assertEquals(ParsedPagerAction(PagerCommand.SetPage(2), ""), parsePagerAction("2"))
        assertEquals(ParsedPagerAction(PagerCommand.SetPage(7), "0"), parsePagerAction("99", "0"))

        // Wrap-around & direct index
        assertEquals(1, computeNextPagerPage(0, 3, PagerCommand.Next))
        assertEquals(0, computeNextPagerPage(2, 3, PagerCommand.Next))
        assertEquals(2, computeNextPagerPage(0, 3, PagerCommand.Previous))
        assertEquals(1, computeNextPagerPage(2, 3, PagerCommand.Previous))
        assertEquals(2, computeNextPagerPage(0, 3, PagerCommand.SetPage(2)))
        assertEquals(2, computeNextPagerPage(0, 3, PagerCommand.SetPage(7)))
        assertEquals(0, computeNextPagerPage(0, 1, PagerCommand.Next))
    }

    @Test
    fun collectWidgetPagersAndResolveTargetRespectSlotsVisibilityRotationAndApiLevel() {
        val doc =
            WidgetDocument(
                id = "multi_pager",
                designWidthDp = 320f,
                designHeightDp = 160f,
                root =
                    WidgetLayer.OverlapGroup(
                        id = "root",
                        children =
                            listOf(
                                WidgetLayer.OverlapGroup(
                                    id = "pg_clock",
                                    name = "Clock Face",
                                    pager = true,
                                    pagerIntervalMs = 0,
                                    pagerTransition = PagerTransition.FLIP,
                                    children =
                                        listOf(
                                            WidgetLayer.TextLayer(id = "c0", text = "Clock"),
                                            WidgetLayer.TextLayer(id = "c1", text = "Cal"),
                                            WidgetLayer.TextLayer(id = "c_hidden", text = "Hidden", transform = LayerTransform(visible = "0")),
                                        ),
                                ),
                                WidgetLayer.OverlapGroup(
                                    id = "pg_music",
                                    name = "Music Deck",
                                    pager = true,
                                    pagerIntervalMs = 5_000,
                                    pagerTransition = PagerTransition.SLIDE,
                                    transform = LayerTransform(rotationDeg = "15"),
                                    children =
                                        listOf(
                                            WidgetLayer.TextLayer(id = "m0", text = "Art"),
                                            WidgetLayer.TextLayer(id = "m1", text = "Controls"),
                                        ),
                                ),
                            ),
                    ),
            )
        val ctx = FormulaContext()
        val pagers31 = collectWidgetPagers(doc, ctx, apiLevel = 31)
        assertEquals(2, pagers31.size)

        // Slot 0: 2 visible pages (hidden filtered out), manual flip, eligible for live ViewFlipper on API 31
        assertEquals(0, pagers31[0].slot)
        assertEquals(2, pagers31[0].pageCount)
        assertFalse(pagers31[0].autoStart)
        assertEquals(PagerTransition.FLIP, pagers31[0].transition)
        assertTrue(pagers31[0].canUseLiveFlipper)

        // Slot 1: rotated 15 deg -> cannot use live ViewFlipper (falls back to static bitmap redraw)
        assertEquals(1, pagers31[1].slot)
        assertEquals(2, pagers31[1].pageCount)
        assertTrue(pagers31[1].autoStart)
        assertEquals(PagerTransition.SLIDE, pagers31[1].transition)
        assertFalse(pagers31[1].canUseLiveFlipper)

        // Below API 31 -> no live flipper on slot 0 either (bitmap redraw fallback)
        val pagers30 = collectWidgetPagers(doc, ctx, apiLevel = 30)
        assertFalse(pagers30[0].canUseLiveFlipper)

        // Target resolution by empty, numeric slot, layer id, and name
        assertEquals("pg_clock", resolvePagerTarget(pagers31, "")?.layerId)
        assertEquals("pg_music", resolvePagerTarget(pagers31, "1")?.layerId)
        assertEquals("pg_music", resolvePagerTarget(pagers31, "pg_music")?.layerId)
        assertEquals("pg_music", resolvePagerTarget(pagers31, "Music Deck")?.layerId)
        assertNull(resolvePagerTarget(pagers31, "nonexistent"))

        // Implicit pager slot binding preserves explicit args and fills empty ones recursively
        val chained =
            TouchAction(
                type = TouchActionType.PAGER,
                target = "next",
                arg = "",
                chain = listOf(TouchAction(TouchActionType.PAGER, target = "0", arg = "0")),
            )
        val bound = bindImplicitPagerSlot(chained, slotIndex = 1)
        assertEquals("1", bound.arg)
        assertEquals("0", bound.chain[0].arg)
    }
}
