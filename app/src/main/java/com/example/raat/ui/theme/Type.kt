package com.example.raat.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import com.example.raat.R

// Anek was drawn for Indian scripts and Latin together, so both languages get the same voice.
private val Anek = FontFamily(Font(R.font.anek_regular, FontWeight.Normal), Font(R.font.anek_bold, FontWeight.Bold))
private val AnekWide = FontFamily(Font(R.font.anek_display, FontWeight.ExtraBold))

private val Even = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)

private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(lineHeightStyle = Even, fontFamily = Anek, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private fun wide(size: Int, line: Int) =
    TextStyle(lineHeightStyle = Even, fontFamily = AnekWide, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight.ExtraBold)

// Line heights leave room for Devanagari vowel signs above and below.
// Six sizes, the same as the website's: a page's title 37, a sheet's 25, a heading 19, text 17, a note 15, small print 13.
// The wide face is for titles and the main button only. Every style in use is set here: one that is not falls back to Roboto.
val Typography = Typography(
    displayLarge = wide(92, 96),
    displaySmall = wide(37, 47),
    headlineMedium = wide(25, 32),
    headlineSmall = wide(25, 32),
    titleLarge = text(19, 25, FontWeight.Bold),
    titleMedium = text(17, 24, FontWeight.Bold),
    bodyLarge = text(17, 24),
    bodyMedium = text(15, 21),
    bodySmall = text(13, 17),
    labelLarge = wide(19, 25),
    labelMedium = text(15, 21, FontWeight.Bold),
    labelSmall = text(13, 17),
)
