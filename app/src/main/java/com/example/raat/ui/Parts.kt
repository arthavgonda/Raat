package com.example.raat.ui

import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.raat.LocalStrings
import com.example.raat.Said
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.OnRani
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Moss
import com.example.raat.ui.theme.Siren
import com.example.raat.ui.theme.Wool

private fun icon(name: String, path: String) = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    .addPath(addPathNodes(path), fill = SolidColor(Color.White)).build()

/** The few Material icons in use, inline, instead of a dependency. */
object Glyph {
    val Mic = icon("mic", "M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11L5,11c0,3.41 2.72,6.23 6,6.72L11,21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z")
    val Call = icon("call", "M6.62,10.79c1.44,2.83 3.76,5.14 6.59,6.59l2.2,-2.2c0.27,-0.27 0.67,-0.36 1.02,-0.24 1.12,0.37 2.33,0.57 3.57,0.57 0.55,0 1,0.45 1,1V20c0,0.55 -0.45,1 -1,1 -9.39,0 -17,-7.61 -17,-17 0,-0.55 0.45,-1 1,-1h3.5c0.55,0 1,0.45 1,1 0,1.25 0.2,2.45 0.57,3.57 0.11,0.35 0.03,0.74 -0.25,1.02l-2.2,2.2z")
    val Pin = icon("pin", "M12,2C8.13,2 5,5.13 5,9c0,5.25 7,13 7,13s7,-7.75 7,-13c0,-3.87 -3.13,-7 -7,-7zM12,11.5c-1.38,0 -2.5,-1.12 -2.5,-2.5s1.12,-2.5 2.5,-2.5 2.5,1.12 2.5,2.5 -1.12,2.5 -2.5,2.5z")
    val Plus = icon("plus", "M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    val Minus = icon("minus", "M19,13H5v-2h14v2z")
    val Play = icon("play", "M8,5v14l11,-7z")
    val Stop = icon("stop", "M6,6h12v12H6z")
    val Back = icon("back", "M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z")
    val Route = icon("route", "M12,2L4.5,20.29l0.71,0.71L12,18l6.79,3 0.71,-0.71z")
    val Chat = icon("chat", "M20,2H4c-1.1,0 -2,0.9 -2,2v18l4,-4h14c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM6,9h12v2H6V9zM14,14H6v-2h8v2zM18,8H6V6h12v2z")
    val Camera = icon("camera", "M12,15.2a3.2,3.2 0,1 0,0 -6.4,3.2 3.2,0 0,0 0,6.4zM9,2L7.17,4H4c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V6c0,-1.1 -0.9,-2 -2,-2h-3.17L15,2H9zM12,17c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5z")
    val Send = icon("send", "M2.01,21L23,12 2.01,3 2,10l15,2 -15,2z")
    val Close = icon("close", "M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z")
    val Photos = icon("photos", "M22,16V4c0,-1.1 -0.9,-2 -2,-2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2zM11,12l2.03,2.71L16,11l4,5H8l3,-4zM2,6v14c0,1.1 0.9,2 2,2h14v-2H4V6H2z")
    val Group = icon("group", "M16,11c1.66,0 2.99,-1.34 2.99,-3S17.66,5 16,5c-1.66,0 -3,1.34 -3,3s1.34,3 3,3zM8,11c1.66,0 2.99,-1.34 2.99,-3S9.66,5 8,5C6.34,5 5,6.34 5,8s1.34,3 3,3zM8,13c-2.33,0 -7,1.17 -7,3.5V19h14v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5zM16,13c-0.29,0 -0.62,0.02 -0.97,0.05 1.16,0.84 1.97,1.97 1.97,3.45V19h6v-2.5c0,-2.33 -4.67,-3.5 -7,-3.5z")
    val Lock = icon("lock", "M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8H8.9V6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z")
    val WhatsApp = icon("whatsapp", "M12 3a9 9 0 0 0-7.8 13.5L3 21l4.6-1.2A9 9 0 1 0 12 3zm0 1.8a7.2 7.2 0 1 1-3.7 13.4l-.3-.2-2.7.7.7-2.6-.2-.3A7.2 7.2 0 0 1 12 4.8zM9.2 7.6c-.2-.4-.4-.4-.6-.4h-.5c-.2 0-.5.1-.7.3-.3.3-.9.9-.9 2.2s.9 2.5 1 2.7c.1.2 1.8 2.9 4.5 3.9 2.2.9 2.7.7 3.2.7.5 0 1.6-.7 1.8-1.3.2-.6.2-1.2.2-1.3-.1-.1-.3-.2-.6-.3l-1.9-.9c-.3-.1-.5-.1-.7.1l-.8 1c-.1.2-.3.2-.6.1-.3-.1-1.1-.4-2.1-1.3-.8-.7-1.3-1.5-1.4-1.8-.1-.3 0-.4.1-.5l.4-.5.3-.4c.1-.2 0-.3 0-.5z")
    val Bed = icon("bed", "M7 13c1.66 0 3-1.34 3-3S8.66 7 7 7s-3 1.34-3 3 1.34 3 3 3zm12-6h-8v7H3V5H1v15h2v-3h18v3h2v-9c0-2.21-1.79-4-4-4z")
    val Keyboard = icon("keyboard", "M20,5H4c-1.1,0 -1.99,0.9 -1.99,2L2,17c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V7c0,-1.1 -0.9,-2 -2,-2zM11,8h2v2h-2V8zM11,11h2v2h-2v-2zM8,8h2v2H8V8zM8,11h2v2H8v-2zM7,13H5v-2h2v2zM7,10H5V8h2v2zM16,17H8v-2h8v2zM16,13h-2v-2h2v2zM16,10h-2V8h2v2zM19,13h-2v-2h2v2zM19,10h-2V8h2v2z")
}

/** Content that scrolls when it must, with the actions pinned where a thumb reaches. */
@Composable
fun Page(bottom: @Composable ColumnScope.() -> Unit, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        Column(
            Modifier.weight(1f).fillMaxWidth().fadeBelow(scroll).verticalScroll(scroll).padding(top = 10.dp, bottom = 10.dp),
            Arrangement.spacedBy(8.dp), content = content,
        )
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp), content = bottom)
    }
}

/** Text that continues below melts away instead of being cut through the middle. */
private fun Modifier.fadeBelow(scroll: ScrollState) =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val h = 44.dp.toPx() * ((scroll.maxValue - scroll.value) / 60f).coerceIn(0f, 1f)
        if (h > 0f) drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), size.height - h, size.height), blendMode = BlendMode.DstIn)
    }

/** The one thing to do on a screen: a pink patch, sewn on. Tall for cold hands and gloves. */
@Composable
fun MainButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true,
    icon: ImageVector? = null, color: Color = Rani, onColor: Color = OnRani,
) = Patch(text, onClick, modifier.fillMaxWidth().heightIn(min = 68.dp), enabled, icon, if (enabled) color else Moss, if (enabled) onColor else Lichen, enabled)

@Composable
fun QuietButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, icon: ImageVector? = null,
) = Patch(text, onClick, modifier.heightIn(min = 54.dp), enabled, icon, Moss, if (enabled) Wool else Lichen, false)

@Composable
private fun Patch(
    text: String, onClick: () -> Unit, modifier: Modifier, enabled: Boolean, icon: ImageVector?, color: Color, onColor: Color, sewn: Boolean,
) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.squash(source).then(modifier)
            .embroidered(color, 20.dp, if (enabled) edge(color) else Seam, if (sewn) onColor.copy(alpha = .5f) else null)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        if (icon != null) Icon(icon, null, Modifier.size(22.dp), onColor)
        Text(text, color = onColor, textAlign = TextAlign.Center, style = if (sewn) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val source = remember { MutableInteractionSource() }
    Box(Modifier.squash(source).then(modifier).clickable(source, null, enabled, role = Role.Button, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 4.dp), Alignment.Center) {
        Text(text, color = if (enabled) Lichen else Seam, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun Note(text: String, modifier: Modifier = Modifier) = Text(text, modifier, color = Lichen, style = MaterialTheme.typography.bodyMedium)

/**
 * The ridges of a knitted piece's ribbed rim. On plain buttons, a good way towards the words' colour, so the
 * button stands off the cloth in either look; on pink and white ones, a little lighter.
 */
/** A button's outline: the words' colour on the plain ones, so they stand clear of the cloth in either look. */
internal fun edge(fill: Color) = when (fill) {
    Moss, Fir -> Wool
    Rani -> lerp(Rani, Color.Black, .22f)
    else -> lerp(fill, Color.White, .25f)
}

/** A band of Fair Isle knitting between two things, in place of putting each in a box. */
@Composable
fun StitchRule(modifier: Modifier = Modifier) = FairIsle(modifier)

/**
 * What the reporter said, as chips: how many, awake or asleep, then what they need.
 * ask: also show what was not said, as dashed chips, so the volunteer knows to check.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Facts(said: Said, urgency: String = "", ask: Boolean = true, live: Boolean = false) {
    val s = LocalStrings.current
    val tags = said.tags.filter { it in s.tags }
    val awakeKnown = tags.any { it == "awake" || it == "asleep" }
    val chips = buildList {
        if (said.peopleSaid) add(s.people(said.people) to Seam) else if (ask) add(s.unsaidPeople to null)
        if (ask && urgency != "critical" && !awakeKnown) add(s.unsaidAwake to null)
        tags.forEach { add(s.tags.getValue(it) to if (it == "awake" || it == "asleep") Seam else Rani) }
    }
    if (chips.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((i, chip) in chips.withIndex()) Stamp(i, live) { val (text, edge) = chip; Text(
            text,
            Modifier.drawBehind {
                val w = 1.6.dp.toPx()
                drawRoundRect(
                    edge ?: Seam, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), CornerRadius(10.dp.toPx()),
                    Stroke(w, pathEffect = if (edge == null) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null),
                )
            }.padding(horizontal = 11.dp, vertical = 3.dp),
            color = if (edge == null) Lichen else Wool,
            style = MaterialTheme.typography.labelMedium,
        ) }
    }
}

/** Present on every reporting screen: danger never waits for the app. */
@Composable
fun EmergencyBar(onCall: () -> Unit, modifier: Modifier = Modifier) {
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.squash(source).then(modifier).fillMaxWidth().clickable(source, null, role = Role.Button, onClick = onCall),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Text(s.notWaking, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Row(
            Modifier.clip(CircleShape).background(Siren).heightIn(min = 48.dp).padding(horizontal = 18.dp),
            Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
        ) {
            Icon(Glyph.Call, null, Modifier.size(18.dp), Color.White)
            Text(s.call112, color = Color.White, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/**
 * Stops taps, for what lies behind a sheet and for the sheet itself. Not clickable(): that makes everything inside
 * one button to a screen reader, and a sheet's title inside it crashes the app while one is on.
 */
@Composable
fun Modifier.stopsTaps(onTap: () -> Unit = {}): Modifier {
    val now by rememberUpdatedState(onTap)
    return pointerInput(Unit) { detectTapGestures { now() } }
}
