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
val Typography = Typography(
    displayLarge = wide(92, 96),
    displaySmall = wide(37, 47),
    headlineMedium = wide(26, 34),
    titleLarge = text(21, 27, FontWeight.Bold),
    titleMedium = text(18, 24, FontWeight.Bold),
    bodyLarge = text(18, 25),
    bodyMedium = text(16, 22),
    labelLarge = wide(19, 25),
    labelMedium = text(15, 20, FontWeight.Bold),
    labelSmall = text(14, 18),
)
