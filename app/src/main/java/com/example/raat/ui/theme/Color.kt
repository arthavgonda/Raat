package com.example.raat.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/**
 * Dark (a bottle-green sweater with cream words) or light (a cream sweater with bottle-green words). Every
 * colour by job below reads it, so whatever drew with one is drawn again when it changes.
 */
object Look {
    var dark by mutableStateOf(true)
}

private fun by(dark: Long, light: Long): () -> Color {
    val d = Color(dark)
    val l = Color(light)
    return { if (Look.dark) d else l }
}

// The colours by job, in each look. The same as the web app's.
private val pine = by(0xFF0B3A2E, 0xFFF1E8D8)
private val fir = by(0xFF124B3C, 0xFFE6DAC4)
private val moss = by(0xFF2A6A56, 0xFFCADFCB)
private val seam = by(0xFF2E6A57, 0xFFC3B497)
private val wool = by(0xFFF6EEDF, 0xFF0B3A2E)
private val lichen = by(0xFFAFCFC0, 0xFF4A665A)
private val rani = by(0xFFFF86B4, 0xFFE2588F)
private val haldi = by(0xFFF9C846, 0xFF8F5B00)

/** The cloth everything is knitted on. */
val Pine: Color get() = pine()
/** Pockets and sheets on it. */
val Fir: Color get() = fir()
/** The yarn of the plain buttons: lighter than the cloth, so they stand off it. */
val Moss: Color get() = moss()
/** Lines. */
val Seam: Color get() = seam()
/** Words. */
val Wool: Color get() = wool()
/** Quieter words. */
val Lichen: Color get() = lichen()
/** The one thing to do, and what is happening now. Deeper in the light look, to read on cream. */
val Rani: Color get() = rani()
/** Warnings, and good news. Deeper in the light look. */
val Haldi: Color get() = haldi()

// The same in both looks.
val Kohl = Color(0xFF33071C)
val Madder = Color(0xFF8C1D3F)
val Tangerine = Color(0xFFFF7136)
val Sky = Color(0xFF8CCFEA)
val Cream = Color(0xFFF6EEDF)
val Bottle = Color(0xFF0B3A2E)
/** Yellow to fill a notice with, behind Kohl. */
val Sun = Color(0xFFF9C846)

/** The wools of a Kullu shawl, for the blanket and the Fair Isle bands: drawings, so the same in both looks. */
val YarnPine = Bottle
val YarnWool = Cream
val YarnRani = Color(0xFFFF86B4)
val YarnHaldi = Sun

/** Danger only. Nothing else in the app is red. */
val Siren = Color(0xFFD9231A)
