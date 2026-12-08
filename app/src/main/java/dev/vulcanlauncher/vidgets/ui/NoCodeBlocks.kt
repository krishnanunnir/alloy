package dev.vulcanlauncher.vidgets.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Api
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RoundedCorner
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.vulcanlauncher.vidgets.model.Anchor
import dev.vulcanlauncher.vidgets.model.ChartKind
import dev.vulcanlauncher.vidgets.model.ClockStyle
import dev.vulcanlauncher.vidgets.model.FillMode
import dev.vulcanlauncher.vidgets.model.FillSpec
import dev.vulcanlauncher.vidgets.model.GlobalType
import dev.vulcanlauncher.vidgets.model.GlobalVar
import dev.vulcanlauncher.vidgets.model.LayerTransform
import dev.vulcanlauncher.vidgets.model.ProgressKind
import dev.vulcanlauncher.vidgets.model.ShapeKind
import dev.vulcanlauncher.vidgets.model.SizeSpec
import dev.vulcanlauncher.vidgets.model.StrokeSpec
import dev.vulcanlauncher.vidgets.model.TextAlignMode
import dev.vulcanlauncher.vidgets.model.TouchAction
import dev.vulcanlauncher.vidgets.model.TouchActionType
import dev.vulcanlauncher.vidgets.model.WidgetLayer
import dev.vulcanlauncher.vidgets.model.newLayerId

/** A ready-to-drop visual no-code widget block for drag-and-drop authoring. */
data class NoCodeBlockSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val tint: Color,
    val requiredGlobals: List<GlobalVar> = emptyList(),
    val create: (xDp: Int, yDp: Int) -> WidgetLayer,
)

object NoCodeBlockCatalog {
    val ALL: List<NoCodeBlockSpec> =
        listOf(
            NoCodeBlockSpec(
                id = "blk_clock",
                title = "Digital Clock",
                subtitle = "Live 24h time",
                category = "Time",
                icon = Icons.Default.AccessTime,
                tint = Color(0xFF2563EB),
            ) { x, y ->
                WidgetLayer.TextLayer(
                    id = newLayerId("tx"),
                    name = "Digital Clock",
                    transform = LayerTransform(anchor = Anchor.CENTER, xDp = x.toString(), yDp = y.toString()),
                    text = "\$df(HH:mm)\$",
                    sizeSp = 36f,
                    weight = 300,
                    color = "#121417",
                )
            },
            NoCodeBlockSpec(
                id = "blk_analog",
                title = "Analog Dial",
                subtitle = "Braun watch",
                category = "Time",
                icon = Icons.Default.Schedule,
                tint = Color(0xFF121417),
            ) { x, y ->
                WidgetLayer.ClockLayer(
                    id = newLayerId("ck"),
                    name = "Analog Dial",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(92f),
                            height = SizeSpec.Fixed(92f),
                        ),
                    style = ClockStyle.BRAUN,
                    brandLabel = "VIDGETS",
                    showDate = true,
                    tickColor = "#121417",
                    handColor = "#121417",
                    accentColor = "#2563EB",
                )
            },
            NoCodeBlockSpec(
                id = "blk_date",
                title = "Date Line",
                subtitle = "Day & ordinal",
                category = "Time",
                icon = Icons.Default.Event,
                tint = Color(0xFF0D9488),
            ) { x, y ->
                WidgetLayer.TextLayer(
                    id = newLayerId("tx"),
                    name = "Date Line",
                    transform = LayerTransform(anchor = Anchor.CENTER, xDp = x.toString(), yDp = y.toString()),
                    text = "\$df(EEE)\$, \$df(MMM)\$ \$tc(ord, df(d))\$",
                    sizeSp = 13f,
                    weight = 600,
                    color = "#5F6673",
                )
            },
            NoCodeBlockSpec(
                id = "blk_battery",
                title = "Battery Ring",
                subtitle = "Live % gauge",
                category = "Live",
                icon = Icons.Default.BatteryChargingFull,
                tint = Color(0xFF16A34A),
            ) { x, y ->
                val ringId = newLayerId("bat")
                WidgetLayer.OverlapGroup(
                    id = ringId,
                    name = "Battery Ring",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(68f),
                            height = SizeSpec.Fixed(68f),
                        ),
                    children =
                        listOf(
                            WidgetLayer.ProgressLayer(
                                id = "${ringId}_p",
                                name = "Ring Gauge",
                                transform = LayerTransform(anchor = Anchor.CENTER, width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ProgressKind.RING,
                                value = "\$bi(level)\$",
                                min = "0",
                                max = "100",
                                thicknessDp = 6f,
                                trackColor = "#DDE4F0",
                                fillColor = "\$if(bi(charging), \"#16A34A\", if(bi(level) <= 20, \"#DC2626\", \"#2563EB\"))\$",
                            ),
                            WidgetLayer.TextLayer(
                                id = "${ringId}_t",
                                name = "Battery %",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "\$bi(level)\$%",
                                sizeSp = 14f,
                                weight = 700,
                                color = "#121417",
                                align = TextAlignMode.CENTER,
                            ),
                        ),
                )
            },
            NoCodeBlockSpec(
                id = "blk_weather",
                title = "Weather Pill",
                subtitle = "Temp & sky",
                category = "Live",
                icon = Icons.Default.Cloud,
                tint = Color(0xFF0284C7),
            ) { x, y ->
                val wid = newLayerId("wx")
                WidgetLayer.OverlapGroup(
                    id = wid,
                    name = "Weather Pill",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(132f),
                            height = SizeSpec.Fixed(34f),
                        ),
                    touch = TouchAction(TouchActionType.REFRESH, label = "Refresh Weather"),
                    children =
                        listOf(
                            WidgetLayer.ShapeLayer(
                                id = "${wid}_bg",
                                name = "Pill Surface",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ShapeKind.ROUND_RECT,
                                cornerRadiusDp = 17f,
                                fill = FillSpec(FillMode.SOLID, "#F1F5FB"),
                                stroke = StrokeSpec(1f, "#DDE2EC"),
                            ),
                            WidgetLayer.TextLayer(
                                id = "${wid}_tx",
                                name = "Weather Text",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "\$wi(temp)\$° · \$wi(cond)\$",
                                sizeSp = 12f,
                                weight = 600,
                                color = "#121417",
                                align = TextAlignMode.CENTER,
                                maxLines = 1,
                            ),
                        ),
                )
            },
            NoCodeBlockSpec(
                id = "blk_sun",
                title = "Sun & Moon",
                subtitle = "Offline NOAA",
                category = "Live",
                icon = Icons.Default.WbSunny,
                tint = Color(0xFFD97706),
            ) { x, y ->
                WidgetLayer.TextLayer(
                    id = newLayerId("tx"),
                    name = "Sun & Moon",
                    transform = LayerTransform(anchor = Anchor.CENTER, xDp = x.toString(), yDp = y.toString()),
                    text = "↑\$ai(sunrise)\$  ↓\$ai(sunset)\$ · \$ai(mphase)\$",
                    sizeSp = 11.5f,
                    weight = 600,
                    color = "#5F6673",
                )
            },
            NoCodeBlockSpec(
                id = "blk_calendar",
                title = "Month Grid",
                subtitle = "Live calendar",
                category = "Live",
                icon = Icons.Default.CalendarMonth,
                tint = Color(0xFF7C3AED),
            ) { x, y ->
                WidgetLayer.CalendarLayer(
                    id = newLayerId("cal"),
                    name = "Month Calendar",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(152f),
                            height = SizeSpec.Fixed(116f),
                        ),
                    accentColor = "#2563EB",
                    textColor = "#121417",
                    mutedColor = "#8B93A1",
                    todayTextColor = "#FFFFFF",
                )
            },
            NoCodeBlockSpec(
                id = "blk_focus",
                title = "Focus Button",
                subtitle = "1-tap toggle",
                category = "Action",
                icon = Icons.Default.PlayCircle,
                tint = Color(0xFF2563EB),
                requiredGlobals = listOf(GlobalVar("focus_mode", GlobalType.SWITCH, "Focus Mode", "false")),
            ) { x, y ->
                val fid = newLayerId("btn")
                WidgetLayer.OverlapGroup(
                    id = fid,
                    name = "Focus Button",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(96f),
                            height = SizeSpec.Fixed(34f),
                        ),
                    touch = TouchAction(TouchActionType.TOGGLE_GLOBAL, "focus_mode", label = "Toggle Focus"),
                    children =
                        listOf(
                            WidgetLayer.ShapeLayer(
                                id = "${fid}_bg",
                                name = "Button Pill",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ShapeKind.ROUND_RECT,
                                cornerRadiusDp = 12f,
                                fill = FillSpec(FillMode.SOLID, "\$if(gv(focus_mode), \"#2563EB\", \"#121417\")\$"),
                            ),
                            WidgetLayer.TextLayer(
                                id = "${fid}_tx",
                                name = "Button Label",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "\$if(gv(focus_mode), \"Focus ON\", \"▶ Focus\")\$",
                                sizeSp = 11.5f,
                                weight = 700,
                                color = "#FFFFFF",
                                align = TextAlignMode.CENTER,
                            ),
                        ),
                )
            },
            NoCodeBlockSpec(
                id = "blk_habit",
                title = "Habit +1",
                subtitle = "Tap counter",
                category = "Action",
                icon = Icons.Default.CheckCircle,
                tint = Color(0xFF16A34A),
            ) { x, y ->
                val hid = newLayerId("hab")
                WidgetLayer.OverlapGroup(
                    id = hid,
                    name = "Habit Counter",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(96f),
                            height = SizeSpec.Fixed(34f),
                        ),
                    touch = TouchAction(TouchActionType.COUNTER_STEP, "habit", "1", label = "Increment Habit"),
                    children =
                        listOf(
                            WidgetLayer.ShapeLayer(
                                id = "${hid}_bg",
                                name = "Habit Pill",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ShapeKind.ROUND_RECT,
                                cornerRadiusDp = 17f,
                                fill = FillSpec(FillMode.SOLID, "#EBF5EE"),
                                stroke = StrokeSpec(1f, "#BBF7D0"),
                            ),
                            WidgetLayer.TextLayer(
                                id = "${hid}_tx",
                                name = "Habit Count",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "✓ \$st(counter, habit)\$  +1",
                                sizeSp = 12f,
                                weight = 700,
                                color = "#15803D",
                                align = TextAlignMode.CENTER,
                            ),
                        ),
                )
            },
            NoCodeBlockSpec(
                id = "blk_chart",
                title = "RAM Graph",
                subtitle = "Live sparkline",
                category = "Live",
                icon = Icons.AutoMirrored.Filled.ShowChart,
                tint = Color(0xFFE8721C),
            ) { x, y ->
                WidgetLayer.ChartLayer(
                    id = newLayerId("ch"),
                    name = "RAM Sparkline",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(124f),
                            height = SizeSpec.Fixed(44f),
                        ),
                    kind = ChartKind.AREA,
                    source = "ram.history",
                    strokeColor = "#2563EB",
                    accentColor = "#2563EB",
                )
            },
            NoCodeBlockSpec(
                id = "blk_card",
                title = "Bento Card",
                subtitle = "Rounded box",
                category = "Shape",
                icon = Icons.Default.RoundedCorner,
                tint = Color(0xFF475569),
            ) { x, y ->
                WidgetLayer.ShapeLayer(
                    id = newLayerId("sh"),
                    name = "Bento Card",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(116f),
                            height = SizeSpec.Fixed(72f),
                        ),
                    kind = ShapeKind.ROUND_RECT,
                    cornerRadiusDp = 18f,
                    fill = FillSpec(FillMode.SOLID, "#F1F5FB"),
                    stroke = StrokeSpec(1f, "#DDE2EC"),
                )
            },
            NoCodeBlockSpec(
                id = "blk_api",
                title = "3rd-Party API",
                subtitle = "Live JSON tile",
                category = "Live",
                icon = Icons.Default.Api,
                tint = Color(0xFF2563EB),
            ) { x, y ->
                val aid = newLayerId("api")
                WidgetLayer.OverlapGroup(
                    id = aid,
                    name = "API Data Tile",
                    transform =
                        LayerTransform(
                            anchor = Anchor.CENTER,
                            xDp = x.toString(),
                            yDp = y.toString(),
                            width = SizeSpec.Fixed(138f),
                            height = SizeSpec.Fixed(40f),
                        ),
                    touch = TouchAction(TouchActionType.REFRESH, label = "Refresh APIs"),
                    children =
                        listOf(
                            WidgetLayer.ShapeLayer(
                                id = "${aid}_bg",
                                name = "API Surface",
                                transform = LayerTransform(width = SizeSpec.MatchParent, height = SizeSpec.MatchParent),
                                kind = ShapeKind.ROUND_RECT,
                                cornerRadiusDp = 12f,
                                fill = FillSpec(FillMode.SOLID, "#EEF4FF"),
                                stroke = StrokeSpec(1f, "#C5D8FD"),
                            ),
                            WidgetLayer.TextLayer(
                                id = "${aid}_tx",
                                name = "API Value",
                                transform = LayerTransform(anchor = Anchor.CENTER),
                                text = "\$if(api(btc, \"bitcoin.usd\") != \"\", \"BTC $\" + api(btc, \"bitcoin.usd\"), \"Connect API →\")\$",
                                sizeSp = 11.5f,
                                weight = 700,
                                color = "#1D4ED8",
                                align = TextAlignMode.CENTER,
                                maxLines = 1,
                            ),
                        ),
                )
            },
        )
}
