package dev.vulcanlauncher.alloy.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.R

// Android's system Noto Serif ships only Regular and Bold, so 600 rendered as Bold. This is a true 600, Latin subset;
// any other script falls back to the system font.
val AlloySerif = FontFamily(Font(R.font.noto_serif_semibold, FontWeight.SemiBold))

/** The app's one type scale (DESIGN.md, Typography). Use these instead of inline sizes. */
object AlloyType {
    private fun style(
        size: TextUnit,
        line: TextUnit,
        weight: FontWeight,
        family: FontFamily = FontFamily.Default,
        tracking: TextUnit = 0.sp,
        color: Color = Color.Unspecified,
    ) = TextStyle(
        fontFamily = family,
        fontWeight = weight,
        fontSize = size,
        lineHeight = line,
        letterSpacing = tracking,
        color = color,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
    )

    // Headings balance their lines, so a wrap never leaves one word alone on the last line.
    val PageTitle = style(38.sp, 40.sp, FontWeight.SemiBold, AlloySerif, (-0.022).em, AlloyInk).copy(lineBreak = LineBreak.Heading)
    val SheetTitle = style(30.sp, 34.sp, FontWeight.SemiBold, AlloySerif, (-0.018).em, AlloyInk).copy(lineBreak = LineBreak.Heading)
    val AddedTitle = style(27.sp, 32.sp, FontWeight.SemiBold, AlloySerif, (-0.01).em, AlloyInk).copy(lineBreak = LineBreak.Heading)
    val BarTitle = style(20.sp, 24.sp, FontWeight.SemiBold, AlloySerif, (-0.01).em)
    val WidgetName = style(16.sp, 19.sp, FontWeight.SemiBold, AlloySerif, color = AlloyInk)
    val Body = style(15.sp, 22.sp, FontWeight.Normal, color = AlloyInkMuted)
    val Meta = style(13.5.sp, 18.sp, FontWeight.Normal, color = AlloyInkMuted)
    val Label = style(14.sp, 20.sp, FontWeight.Medium, color = AlloyInk)
    val Small = style(12.5.sp, 17.sp, FontWeight.Normal, color = AlloyInkMuted)
    val Button = style(16.5.sp, 20.sp, FontWeight.SemiBold)
    val ButtonSmall = style(15.sp, 18.sp, FontWeight.SemiBold)
    val Callout = style(14.5.sp, 18.sp, FontWeight.SemiBold)
    val Action = style(13.sp, 16.sp, FontWeight.Medium)
    val Pill = style(13.5.sp, 16.sp, FontWeight.SemiBold)
    val Tab = style(11.5.sp, 14.sp, FontWeight.SemiBold)
    val Spec = style(10.5.sp, 13.sp, FontWeight.Medium, FontFamily.Monospace, 0.12.em, AlloyInkMuted)
    val Status = style(12.5.sp, 15.sp, FontWeight.SemiBold, color = AlloyGreen)
}
