package dev.vulcanlauncher.alloy.model

import dev.vulcanlauncher.alloy.formula.FormulaAnalyzer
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
}
