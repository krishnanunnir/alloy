package dev.vulcanlauncher.alloy.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import dev.vulcanlauncher.alloy.R

// Static Latin subsets of Mona Sans (renamed "Alloy UI", as the OFL asks for modified copies). Other scripts fall back
// to the system font.
private val Display = FontFamily(Font(R.font.alloy_display, FontWeight.ExtraBold))
private val Heading = FontFamily(Font(R.font.alloy_heading, FontWeight.Bold))
private val Text = FontFamily(Font(R.font.alloy_text, FontWeight.Normal), Font(R.font.alloy_text_bold, FontWeight.SemiBold))

/** The app's one type scale. Use these instead of inline sizes. Color comes from LocalContentColor unless set. */
object AlloyType {
    private fun style(size: TextUnit, line: TextUnit, weight: FontWeight, family: FontFamily = Text, tracking: TextUnit = 0.sp) =
        TextStyle(
            fontFamily = family,
            fontWeight = weight,
            fontSize = size,
            lineHeight = line,
            letterSpacing = tracking,
            color = Color.Unspecified,
            platformStyle = PlatformTextStyle(includeFontPadding = false),
            lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        )

    // Titles wrap, balanced and hyphenated, so a long name never clips.
    private val title = TextStyle(lineBreak = LineBreak.Heading, hyphens = Hyphens.Auto, textAlign = TextAlign.Start)
    val Title = style(46.sp, 46.sp, FontWeight.ExtraBold, Display, (-0.035).em).merge(title)
    val TitleSmall = style(36.sp, 37.sp, FontWeight.ExtraBold, Display, (-0.035).em).merge(title)
    val Heading1 = style(24.sp, 27.sp, FontWeight.Bold, Heading, (-0.02).em).merge(title)
    val Heading2 = style(20.sp, 24.sp, FontWeight.Bold, Heading, (-0.015).em).merge(title)
    val Sub = style(16.sp, 22.7.sp, FontWeight.Normal)
    val Body = style(15.sp, 21.sp, FontWeight.Normal)
    val Button = style(18.sp, 22.sp, FontWeight.SemiBold)
    val Action = style(16.sp, 20.sp, FontWeight.SemiBold)
    val Dock = style(15.5.sp, 19.sp, FontWeight.SemiBold)
    val Tab = style(17.5.sp, 21.sp, FontWeight.SemiBold)
    val RowTitle = style(17.sp, 21.sp, FontWeight.SemiBold)
    val RowSmall = style(14.5.sp, 19.sp, FontWeight.Normal)
    val State = style(15.sp, 19.sp, FontWeight.SemiBold)
    val Label = style(12.5.sp, 16.sp, FontWeight.SemiBold)
    val Small = style(13.sp, 17.sp, FontWeight.Normal)
    val Mono = style(12.sp, 16.sp, FontWeight.Normal, FontFamily.Monospace)
}
