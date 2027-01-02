package dev.vulcanlauncher.alloy.model

import kotlin.math.roundToInt

/** Resolved widget size in dp. */
data class WidgetSizeDp(val widthDp: Float, val heightDp: Float)

/** Resolved canvas transform for placing a [WidgetDocument] inside a `(widthDp, heightDp)` launcher slot. */
data class WidgetViewport(
    val logicalW: Float,
    val logicalH: Float,
    val scaleX: Float,
    val scaleY: Float,
    val offsetX: Float,
    val offsetY: Float,
)

/**
 * Pure-JVM AppWidget size & viewport scaling resolver.
 *
 * Handles Android's orientation-dependent `OPTION_APPWIDGET_*` bounds (`(MIN_WIDTH, MAX_HEIGHT)` in portrait,
 * `(MAX_WIDTH, MIN_HEIGHT)` in landscape), synthesizes portrait + landscape `RemoteViews(Map)` size variants
 * when a launcher omits `OPTION_APPWIDGET_SIZES`, and computes non-clipping `FIT`/`fillWidth` viewports.
 */
object WidgetSizeResolver {
    const val MIN_WIDTH_DP = 48f
    const val MIN_HEIGHT_DP = 40f
    const val MAX_SIDE_DP = 1200f
    const val MIN_USER_SCALE = 0.5f
    const val MAX_USER_SCALE = 2.0f
    const val MIN_USER_SCALE_PCT = 50
    const val MAX_USER_SCALE_PCT = 200
    const val MAX_SIZE_VARIANTS = 16

    fun clampSize(widthDp: Float, heightDp: Float): WidgetSizeDp =
        WidgetSizeDp(
            widthDp = widthDp.coerceIn(MIN_WIDTH_DP, MAX_SIDE_DP),
            heightDp = heightDp.coerceIn(MIN_HEIGHT_DP, MAX_SIDE_DP),
        )

    /**
     * Resolves the single best dp size for the device's current orientation from AppWidget options.
     * Uses `OPTION_APPWIDGET_SIZES` when provided; otherwise uses `(MAX_WIDTH, MIN_HEIGHT)` in landscape
     * and `(MIN_WIDTH, MAX_HEIGHT)` in portrait.
     */
    fun resolveCurrentSize(
        minW: Int,
        maxW: Int,
        minH: Int,
        maxH: Int,
        optionSizes: List<WidgetSizeDp>,
        isLandscape: Boolean,
        fallbackW: Float,
        fallbackH: Float,
    ): WidgetSizeDp {
        val validOptions = optionSizes.filter { it.widthDp > 20f && it.heightDp > 20f }
        if (validOptions.isNotEmpty()) {
            val chosen =
                if (validOptions.size == 1) {
                    validOptions[0]
                } else if (isLandscape) {
                    validOptions.maxWith(compareBy<WidgetSizeDp> { it.widthDp }.thenBy { it.widthDp / it.heightDp })
                } else {
                    validOptions.minWith(compareBy<WidgetSizeDp> { it.widthDp }.thenBy { -it.heightDp })
                }
            return clampSize(chosen.widthDp, chosen.heightDp)
        }

        val pW = minW.takeIf { it > 20 }?.toFloat()
        val pH = maxH.takeIf { it > 20 }?.toFloat()
        val lW = maxW.takeIf { it > 20 }?.toFloat()
        val lH = minH.takeIf { it > 20 }?.toFloat()

        val w = if (isLandscape) (lW ?: pW ?: fallbackW) else (pW ?: lW ?: fallbackW)
        val h = if (isLandscape) (lH ?: pH ?: fallbackH) else (pH ?: lH ?: fallbackH)
        return clampSize(w, h)
    }

    /**
     * Resolves the multi-size variants to supply to API 31+ `RemoteViews(Map<SizeF, RemoteViews>)`.
     * When the launcher omits `OPTION_APPWIDGET_SIZES` (common on tablets and third-party launchers),
     * synthesizes both portrait `(MIN_WIDTH, MAX_HEIGHT)` and landscape `(MAX_WIDTH, MIN_HEIGHT)` variants
     * whenever they are valid and distinct so orientation changes render sharply at full scale.
     *
     * Returns an empty list if fewer than 2 synthesized sizes exist and `optionSizes` was empty,
     * signaling the caller to push a single RemoteViews.
     */
    fun resolveSynthesizedBoundsVariants(
        minW: Int,
        maxW: Int,
        minH: Int,
        maxH: Int,
    ): List<WidgetSizeDp> {
        val portrait =
            if (minW > 20 && maxH > 20) clampSize(minW.toFloat(), maxH.toFloat()) else null
        val landscape =
            if (maxW > 20 && minH > 20) clampSize(maxW.toFloat(), minH.toFloat()) else null
        if (portrait == null || landscape == null) return emptyList()
        if (portrait.widthDp.roundToInt() == landscape.widthDp.roundToInt() &&
            portrait.heightDp.roundToInt() == landscape.heightDp.roundToInt()
        ) {
            return emptyList()
        }
        return listOf(portrait, landscape)
    }

    /**
     * Computes the canvas logical size, scale factors, and centering offsets for [scaleMode].
     *
     * In `ScaleMode.FIT` with [fillWidth] enabled, horizontal scale expands to fill the cell width while
     * vertical scale never exceeds the slot height (at `userScale == 1f`), preventing vertical clipping
     * on wide/short phone and tablet grid cells.
     */
    fun computeViewport(
        scaleMode: ScaleMode,
        designWidthDp: Float,
        designHeightDp: Float,
        widthDp: Float,
        heightDp: Float,
        userScale: Float = 1f,
        fillWidth: Boolean = false,
    ): WidgetViewport {
        val safeUserScale = userScale.coerceIn(MIN_USER_SCALE, MAX_USER_SCALE)
        return when (scaleMode) {
            ScaleMode.RESPONSIVE -> {
                val offsetX = (widthDp - widthDp * safeUserScale) * 0.5f
                val offsetY = (heightDp - heightDp * safeUserScale) * 0.5f
                WidgetViewport(widthDp, heightDp, safeUserScale, safeUserScale, offsetX, offsetY)
            }
            ScaleMode.FILL -> {
                val logicalW = designWidthDp.coerceAtLeast(40f)
                val logicalH = designHeightDp.coerceAtLeast(40f)
                val base = if (fillWidth) widthDp / logicalW else maxOf(widthDp / logicalW, heightDp / logicalH)
                val s = base * safeUserScale
                WidgetViewport(
                    logicalW = logicalW,
                    logicalH = logicalH,
                    scaleX = s,
                    scaleY = s,
                    offsetX = (widthDp - logicalW * s) * 0.5f,
                    offsetY = (heightDp - logicalH * s) * 0.5f,
                )
            }
            ScaleMode.FIT -> {
                val logicalW = designWidthDp.coerceAtLeast(40f)
                val logicalH = designHeightDp.coerceAtLeast(40f)
                val wScale = widthDp / logicalW
                val hScale = heightDp / logicalH
                val scaleX: Float
                val scaleY: Float
                if (fillWidth) {
                    scaleX = wScale * safeUserScale
                    scaleY = minOf(wScale, hScale) * safeUserScale
                } else {
                    val s = minOf(wScale, hScale) * safeUserScale
                    scaleX = s
                    scaleY = s
                }
                WidgetViewport(
                    logicalW = logicalW,
                    logicalH = logicalH,
                    scaleX = scaleX,
                    scaleY = scaleY,
                    offsetX = (widthDp - logicalW * scaleX) * 0.5f,
                    offsetY = (heightDp - logicalH * scaleY) * 0.5f,
                )
            }
        }
    }
}
