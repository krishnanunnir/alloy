package dev.vulcanlauncher.alloy.render

import dev.vulcanlauncher.alloy.formula.FormulaContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CanvasLayoutVizTest {

    // ===== computeAutoFitColumns =====

    @Test
    fun autoFitColumnsUsesExplicitColumnsWhenNoAutoFit() {
        assertEquals(3, computeAutoFitColumns(availW = 300f, minColW = 0f, gap = 8f, columns = 3, autoFitMinDp = 0f, dp = 1f))
        assertEquals(1, computeAutoFitColumns(availW = 300f, minColW = 0f, gap = 8f, columns = 1, autoFitMinDp = 0f, dp = 1f))
        assertEquals(12, computeAutoFitColumns(availW = 300f, minColW = 0f, gap = 8f, columns = 20, autoFitMinDp = 0f, dp = 1f))
    }

    @Test
    fun autoFitColumnsComputesFromMinWidth() {
        // availW=320, minCol=80dp, gap=8, dp=1 => floor((320+8)/(80+8)) = floor(328/88) = 3
        assertEquals(3, computeAutoFitColumns(availW = 320f, minColW = 80f, gap = 8f, columns = 0, autoFitMinDp = 80f, dp = 1f))
        // availW=100, minCol=80dp, gap=8 => floor(108/88) = 1
        assertEquals(1, computeAutoFitColumns(availW = 100f, minColW = 80f, gap = 8f, columns = 0, autoFitMinDp = 80f, dp = 1f))
        // availW=1000, minCol=50dp, gap=4 => floor(1004/54) = 18 -> capped at 12
        assertEquals(12, computeAutoFitColumns(availW = 1000f, minColW = 50f, gap = 4f, columns = 0, autoFitMinDp = 50f, dp = 1f))
    }

    @Test
    fun autoFitColumnsRespectsDensity() {
        // dp=2: minColPx = 80*2 = 160, availW=640 => floor((640+16)/(160+16)) = floor(656/176) = 3
        assertEquals(3, computeAutoFitColumns(availW = 640f, minColW = 80f, gap = 16f, columns = 0, autoFitMinDp = 80f, dp = 2f))
    }

    @Test
    fun autoFitColumnsClampsToMinimum1() {
        // Very narrow: availW=10, minCol=100 => floor(18/108) = 0 -> clamped to 1
        assertEquals(1, computeAutoFitColumns(availW = 10f, minColW = 100f, gap = 8f, columns = 0, autoFitMinDp = 100f, dp = 1f))
    }

    // ===== resolveConstrainedSize =====

    @Test
    fun constrainedSizeNoConstraintsReturnsInput() {
        val (w, h) = resolveConstrainedSize(100f, 50f, 0f, 0f, 0f, 0f, 0f, 1f)
        assertEquals(100f, w, 0.01f)
        assertEquals(50f, h, 0.01f)
    }

    @Test
    fun constrainedSizeAppliesMinWidth() {
        val (w, _) = resolveConstrainedSize(50f, 50f, minWidthDp = 80f, maxWidthDp = 0f, minHeightDp = 0f, maxHeightDp = 0f, aspectRatio = 0f, dp = 1f)
        assertEquals(80f, w, 0.01f)
    }

    @Test
    fun constrainedSizeAppliesMaxWidth() {
        val (w, _) = resolveConstrainedSize(200f, 50f, minWidthDp = 0f, maxWidthDp = 120f, minHeightDp = 0f, maxHeightDp = 0f, aspectRatio = 0f, dp = 1f)
        assertEquals(120f, w, 0.01f)
    }

    @Test
    fun constrainedSizeAppliesMinMaxHeight() {
        val (_, h1) = resolveConstrainedSize(100f, 10f, 0f, 0f, minHeightDp = 40f, maxHeightDp = 0f, 0f, 1f)
        assertEquals(40f, h1, 0.01f)
        val (_, h2) = resolveConstrainedSize(100f, 200f, 0f, 0f, 0f, maxHeightDp = 80f, 0f, 1f)
        assertEquals(80f, h2, 0.01f)
    }

    @Test
    fun constrainedSizeAspectRatioDerivesHeightFromWidth() {
        // Width explicit (200), height wrap (0), aspectRatio=2.0 => h = 200/2 = 100
        val (w, h) = resolveConstrainedSize(200f, 0f, 0f, 0f, 0f, 0f, aspectRatio = 2f, dp = 1f)
        assertEquals(200f, w, 0.01f)
        assertEquals(100f, h, 0.01f)
    }

    @Test
    fun constrainedSizeAspectRatioDerivesWidthFromHeight() {
        // Width wrap (0), height explicit (100), aspectRatio=2.0 => w = 100*2 = 200
        val (w, h) = resolveConstrainedSize(0f, 100f, 0f, 0f, 0f, 0f, aspectRatio = 2f, dp = 1f)
        assertEquals(200f, w, 0.01f)
        assertEquals(100f, h, 0.01f)
    }

    @Test
    fun constrainedSizeAspectRatioClampsBothExplicit() {
        // Both explicit 200x100, aspectRatio=1.0 (square) => should clamp to preserve ratio
        val (w, h) = resolveConstrainedSize(200f, 100f, 0f, 0f, 0f, 0f, aspectRatio = 1f, dp = 1f)
        // With aspect=1, h should become w/1 = 200, then w re-derived from h
        assertEquals(w, h, 0.01f)
    }

    @Test
    fun constrainedSizeRespectsDensity() {
        // dp=2: minWidthDp=40 => minW=80px
        val (w, _) = resolveConstrainedSize(50f, 50f, minWidthDp = 40f, maxWidthDp = 0f, minHeightDp = 0f, maxHeightDp = 0f, aspectRatio = 0f, dp = 2f)
        assertEquals(80f, w, 0.01f)
    }

    // ===== sortAndFilterRepeatItems =====

    private fun makeItemCtx(base: FormulaContext, itemVar: String, idx: Int, fields: Map<String, String>): FormulaContext {
        val merged = LinkedHashMap<String, String>(base.globals)
        val prefix = itemVar.ifBlank { "item" }
        merged["index"] = idx.toString()
        fields["value"]?.let { merged[prefix] = it }
        for ((k, v) in fields) merged["$prefix.$k"] = v
        return base.copy(globals = merged)
    }

    @Test
    fun sortRepeatItemsNumericAscending() {
        val items = listOf(
            mapOf("name" to "a", "score" to "30"),
            mapOf("name" to "b", "score" to "10"),
            mapOf("name" to "c", "score" to "20"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "score",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(listOf("10", "20", "30"), result.map { it["score"] })
    }

    @Test
    fun sortRepeatItemsNumericDescending() {
        val items = listOf(
            mapOf("name" to "a", "score" to "30"),
            mapOf("name" to "b", "score" to "10"),
            mapOf("name" to "c", "score" to "20"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "score",
            sortDir = "desc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(listOf("30", "20", "10"), result.map { it["score"] })
    }

    @Test
    fun sortRepeatItemsStringAscending() {
        val items = listOf(
            mapOf("name" to "Charlie"),
            mapOf("name" to "alice"),
            mapOf("name" to "Bob"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "name",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(listOf("alice", "Bob", "Charlie"), result.map { it["name"] })
    }

    @Test
    fun sortRepeatItemsStringDescending() {
        val items = listOf(
            mapOf("name" to "Charlie"),
            mapOf("name" to "alice"),
            mapOf("name" to "Bob"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "name",
            sortDir = "desc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(listOf("Charlie", "Bob", "alice"), result.map { it["name"] })
    }

    @Test
    fun filterRepeatItemsByExpression() {
        val items = listOf(
            mapOf("name" to "a", "level" to "5"),
            mapOf("name" to "b", "level" to "15"),
            mapOf("name" to "c", "level" to "25"),
        )
        // Filter: only items where level > 10 — evalBool checks the item's level field
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "level>10",
            sortBy = "",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, ctx -> (ctx.globals["item.level"]?.toDoubleOrNull() ?: 0.0) > 10.0 },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(listOf("b", "c"), result.map { it["name"] })
    }

    @Test
    fun filterRepeatItemsNoMatchReturnsEmpty() {
        val items = listOf(mapOf("name" to "a", "level" to "5"))
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "level>100",
            sortBy = "",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, ctx -> (ctx.globals["item.level"]?.toDoubleOrNull() ?: 0.0) > 100.0 },
            buildItemCtx = ::makeItemCtx,
        )
        assertTrue(result.isEmpty())
    }

    @Test
    fun filterRepeatItemsBlankExprKeepsAll() {
        val items = listOf(
            mapOf("name" to "a", "level" to "5"),
            mapOf("name" to "b", "level" to "15"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> false }, // should never be called for blank expr
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(2, result.size)
    }

    @Test
    fun sortAndFilterCombined() {
        val items = listOf(
            mapOf("name" to "a", "score" to "30", "active" to "1"),
            mapOf("name" to "b", "score" to "10", "active" to "0"),
            mapOf("name" to "c", "score" to "20", "active" to "1"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "active",
            sortBy = "score",
            sortDir = "desc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, ctx -> ctx.globals["item.active"] == "1" },
            buildItemCtx = ::makeItemCtx,
        )
        // Only a and c are active; sorted desc by score: a(30), c(20)
        assertEquals(listOf("a", "c"), result.map { it["name"] })
    }

    // ===== computePieSliceSweeps =====

    @Test
    fun pieSweepsProportionalAndSumTo360() {
        val sweeps = computePieSliceSweeps(listOf(1f, 1f, 2f))
        assertEquals(3, sweeps.size)
        val total = sweeps.sum()
        assertEquals(360f, total, 0.1f)
        assertEquals(90f, sweeps[0], 0.1f)
        assertEquals(90f, sweeps[1], 0.1f)
        assertEquals(180f, sweeps[2], 0.1f)
    }

    @Test
    fun pieSweepsEqualValues() {
        val sweeps = computePieSliceSweeps(listOf(5f, 5f, 5f, 5f))
        assertEquals(4, sweeps.size)
        for (s in sweeps) {
            assertEquals(90f, s, 0.1f)
        }
    }

    @Test
    fun pieSweepsZeroValuesAreSafe() {
        val sweeps = computePieSliceSweeps(listOf(0f, 0f, 0f))
        assertEquals(3, sweeps.size)
        assertEquals(0f, sweeps.sum(), 0.01f)
    }

    @Test
    fun pieSweepsNegativeValuesTreatedAsZero() {
        val sweeps = computePieSliceSweeps(listOf(-5f, 10f, -3f))
        assertEquals(3, sweeps.size)
        assertEquals(0f, sweeps[0], 0.01f)
        assertEquals(360f, sweeps[1], 0.1f)
        assertEquals(0f, sweeps[2], 0.01f)
    }

    @Test
    fun pieSweepsMixedPositiveAndZero() {
        val sweeps = computePieSliceSweeps(listOf(0f, 3f, 0f, 1f))
        assertEquals(4, sweeps.size)
        assertEquals(0f, sweeps[0], 0.01f)
        assertEquals(270f, sweeps[1], 0.1f)
        assertEquals(0f, sweeps[2], 0.01f)
        assertEquals(90f, sweeps[3], 0.1f)
    }

    @Test
    fun pieSweepsEmptyList() {
        val sweeps = computePieSliceSweeps(emptyList())
        assertTrue(sweeps.isEmpty())
    }

    // ===== computeRadarVertices =====

    @Test
    fun radarVerticesCountMatchesValues() {
        val vertices = computeRadarVertices(listOf(1f, 2f, 3f, 4f, 5f), maxVal = 5f, cx = 100f, cy = 100f, radius = 50f)
        assertEquals(10, vertices.size) // 5 points * 2 coords
    }

    @Test
    fun radarVerticesTooFewValuesReturnsEmpty() {
        assertEquals(0, computeRadarVertices(listOf(1f, 2f), 5f, 0f, 0f, 50f).size)
        assertEquals(0, computeRadarVertices(listOf(1f), 5f, 0f, 0f, 50f).size)
        assertEquals(0, computeRadarVertices(emptyList(), 5f, 0f, 0f, 50f).size)
    }

    @Test
    fun radarVerticesMaxValueAtFullRadius() {
        // All values at max => all vertices at full radius
        val cx = 100f
        val cy = 100f
        val radius = 50f
        val vertices = computeRadarVertices(listOf(10f, 10f, 10f), maxVal = 10f, cx = cx, cy = cy, radius = radius)
        for (i in 0 until 3) {
            val x = vertices[i * 2]
            val y = vertices[i * 2 + 1]
            val dist = kotlin.math.sqrt((x - cx) * (x - cx) + (y - cy) * (y - cy))
            assertEquals(radius, dist, 0.5f)
        }
    }

    @Test
    fun radarVerticesZeroValuesAtCenter() {
        val cx = 100f
        val cy = 100f
        val vertices = computeRadarVertices(listOf(0f, 0f, 0f), maxVal = 10f, cx = cx, cy = cy, radius = 50f)
        for (i in 0 until 3) {
            assertEquals(cx, vertices[i * 2], 0.01f)
            assertEquals(cy, vertices[i * 2 + 1], 0.01f)
        }
    }

    @Test
    fun radarVerticesHalfValueAtHalfRadius() {
        val cx = 0f
        val cy = 0f
        val radius = 100f
        val vertices = computeRadarVertices(listOf(5f, 5f, 5f), maxVal = 10f, cx = cx, cy = cy, radius = radius)
        for (i in 0 until 3) {
            val x = vertices[i * 2]
            val y = vertices[i * 2 + 1]
            val dist = kotlin.math.sqrt(x * x + y * y)
            assertEquals(50f, dist, 0.5f)
        }
    }

    @Test
    fun radarVerticesFirstVertexPointsUp() {
        // First vertex (i=0) should be at angle -PI/2 (straight up from center)
        val cx = 100f
        val cy = 100f
        val vertices = computeRadarVertices(listOf(10f, 5f, 5f), maxVal = 10f, cx = cx, cy = cy, radius = 50f)
        val x0 = vertices[0]
        val y0 = vertices[1]
        // At -90 degrees: x = cx, y = cy - radius
        assertEquals(cx, x0, 0.5f)
        assertEquals(cy - 50f, y0, 0.5f)
    }

    @Test
    fun radarVerticesClampsAboveMax() {
        val cx = 0f
        val cy = 0f
        val vertices = computeRadarVertices(listOf(20f, 20f, 20f), maxVal = 10f, cx = cx, cy = cy, radius = 50f)
        for (i in 0 until 3) {
            val x = vertices[i * 2]
            val y = vertices[i * 2 + 1]
            val dist = kotlin.math.sqrt(x * x + y * y)
            // Should be clamped to radius, not exceed it
            assertEquals(50f, dist, 0.5f)
        }
    }

    // ===== sortAndFilterRepeatItems: limit runs AFTER filter + sort (P1-12 regression) =====

    @Test
    fun sortAndFilterLimitAppliesAfterSorting() {
        // Raw source order is ascending, so the top-ranked items sit past the raw limit
        // index; limiting before sorting would lose them entirely.
        val items = (0 until 10).map { i -> mapOf("name" to "item$i", "score" to (i * 10).toString()) }
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "score",
            sortDir = "desc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
            limit = 3,
        )
        // Top 3 by score desc: item9(90), item8(80), item7(70) — item9 was at raw index 9.
        assertEquals(listOf("item9", "item8", "item7"), result.map { it["name"] })
    }

    @Test
    fun sortAndFilterLimitAppliesAfterFiltering() {
        val items = listOf(
            mapOf("name" to "a", "score" to "30", "active" to "0"),
            mapOf("name" to "b", "score" to "10", "active" to "1"),
            mapOf("name" to "c", "score" to "20", "active" to "1"),
            mapOf("name" to "d", "score" to "40", "active" to "1"),
        )
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "active",
            sortBy = "score",
            sortDir = "desc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, ctx -> ctx.globals["item.active"] == "1" },
            buildItemCtx = ::makeItemCtx,
            limit = 2,
        )
        // Filtered set = b(10), c(20), d(40); sorted desc -> d, c, b; limited to top 2 -> d, c.
        assertEquals(listOf("d", "c"), result.map { it["name"] })
    }

    @Test
    fun sortAndFilterDefaultLimitKeepsEverything() {
        val items = (0 until 50).map { i -> mapOf("name" to "item$i", "score" to i.toString()) }
        val result = sortAndFilterRepeatItems(
            items = items,
            filterExpr = "",
            sortBy = "score",
            sortDir = "asc",
            itemVar = "item",
            baseCtx = FormulaContext(),
            evalBool = { _, _ -> true },
            buildItemCtx = ::makeItemCtx,
        )
        assertEquals(50, result.size)
    }

    // ===== groupWrapLines: StackGroup two-pass wrap layout (P1-12 regression) =====

    @Test
    fun wrapLinesAddNoLeadingGapOnWrappedLines() {
        // 5 items of main size 40, gap 10, avail 100 -> lines [0,1], [2,3], [4].
        val sizes = List(5) { 40f to 10f }
        val lines = groupWrapLines(sizes, availMain = 100f, gap = 10f)
        assertEquals(3, lines.size)
        assertEquals(2, lines[0].count)
        assertEquals(2, lines[1].count)
        assertEquals(1, lines[2].count)
        // Line main size = sum(mains) + gap * (count - 1): no leading gap on wrapped lines.
        assertEquals(90f, lines[0].lineMainSize, 0.01f)
        assertEquals(90f, lines[1].lineMainSize, 0.01f)
        assertEquals(40f, lines[2].lineMainSize, 0.01f) // single-item line: no gap at all
        assertEquals(0, lines[0].startIndex)
        assertEquals(2, lines[1].startIndex)
        assertEquals(4, lines[2].startIndex)
    }

    @Test
    fun wrapLinesRecordTrueFinalizedLineCrossSize() {
        val sizes = listOf(40f to 10f, 40f to 30f, 40f to 20f)
        val lines = groupWrapLines(sizes, availMain = 100f, gap = 10f)
        assertEquals(2, lines.size)
        // First line holds items 0 and 1; its cross size is the max cross of its members (30),
        // finalized before any child is positioned so CENTER/END alignment is exact.
        assertEquals(0, lines[0].startIndex)
        assertEquals(2, lines[0].count)
        assertEquals(30f, lines[0].lineCrossSize, 0.01f)
        assertEquals(90f, lines[0].lineMainSize, 0.01f)
        assertEquals(2, lines[1].startIndex)
        assertEquals(1, lines[1].count)
        assertEquals(20f, lines[1].lineCrossSize, 0.01f)
        assertEquals(40f, lines[1].lineMainSize, 0.01f)
    }

    @Test
    fun wrapLinesOversizedItemGetsOwnLine() {
        val sizes = listOf(40f to 10f, 200f to 10f, 40f to 10f)
        val lines = groupWrapLines(sizes, availMain = 100f, gap = 10f)
        assertEquals(3, lines.size)
        assertEquals(1, lines[0].count)
        assertEquals(1, lines[1].count)
        assertEquals(200f, lines[1].lineMainSize, 0.01f)
        assertEquals(1, lines[2].count)
    }

    @Test
    fun wrapLinesEmptyInputProducesNoLines() {
        assertTrue(groupWrapLines(emptyList(), availMain = 100f, gap = 10f).isEmpty())
    }

    @Test
    fun wrapLinesAccountForGapWhenCheckingLineOverflow() {
        // 40 + 55 = 95 <= 100, but with gap=10 the real width is 105 > 100, so item 1 must wrap.
        val lines = groupWrapLines(listOf(40f to 10f, 55f to 12f), availMain = 100f, gap = 10f)
        assertEquals(2, lines.size)
        assertEquals(1, lines[0].count)
        assertEquals(40f, lines[0].lineMainSize, 0.01f)
        assertEquals(1, lines[1].count)
        assertEquals(55f, lines[1].lineMainSize, 0.01f)
    }

    @Test
    fun autoFitColumnsGuardsNegativeGapAndNonFiniteInputs() {
        // Negative gap clamps to 0f -> floor(320 / 80) = 4 (no div-by-zero when minColPx + gap <= 0).
        assertEquals(4, computeAutoFitColumns(availW = 320f, minColW = 0f, gap = -100f, columns = 0, autoFitMinDp = 80f, dp = 1f))
        assertEquals(2, computeAutoFitColumns(availW = 320f, minColW = 0f, gap = 8f, columns = 2, autoFitMinDp = Float.NaN, dp = 1f))
        assertEquals(1, computeAutoFitColumns(availW = 320f, minColW = 0f, gap = 8f, columns = 1, autoFitMinDp = 80f, dp = 0f))
    }

    @Test
    fun constrainedSizeGuardsNonFiniteAspectRatioAndConstraints() {
        val (w, h) = resolveConstrainedSize(100f, 50f, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, Float.NaN, Float.POSITIVE_INFINITY, 0f)
        assertEquals(100f, w, 0.01f)
        assertEquals(50f, h, 0.01f)
        assertTrue(w.isFinite() && h.isFinite())
    }
}
