package com.example.raat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.raat.BuildConfig
import com.example.raat.LocalStrings
import com.example.raat.State
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Pine
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Wool
import kotlin.math.roundToInt

/*
 * Everything is knitted, like a sweater: plain stockinette on every surface, Fair Isle bands where things
 * are divided, and a ribbed hem along the bottom. The art matches web/app.css (--knit, --band).
 */

/** One knit stitch: a V of two legs leaning in, filling a [w] by [h] cell. */
private fun DrawScope.stitch(x: Float, y: Float, w: Float, h: Float, fill: Color, line: Color, lineWidth: Float, plump: Float) {
    val rx = w * plump
    val ry = h * .58f
    val cy = y + h / 2
    for ((cx, turn) in listOf(x + w * .3f to -32f, x + w * .7f to 32f)) {
        rotate(turn, Offset(cx, cy)) {
            drawOval(fill, Offset(cx - rx, cy - ry), Size(2 * rx, 2 * ry))
            drawOval(line, Offset(cx - rx, cy - ry), Size(2 * rx, 2 * ry), style = Stroke(lineWidth))
        }
    }
}

private fun tile(w: Int, h: Int, density: Density, draw: DrawScope.() -> Unit): ImageBitmap {
    val bitmap = ImageBitmap(w, h)
    CanvasDrawScope().draw(density, LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(w.toFloat(), h.toFloat()), draw)
    return bitmap
}

private val knits = HashMap<Float, ShaderBrush>()
private val bands = HashMap<Float, ShaderBrush>()

/** Plain stockinette, laid over whatever colour is under it. Stitches 12 by 10 dp, as on the web. */
private fun knitBrush(d: Density) = knits.getOrPut(d.density) {
    val w = (12 * d.density).roundToInt()
    val h = (10 * d.density).roundToInt()
    ShaderBrush(ImageShader(tile(w, h, d) {
        drawRect(Color.Black.copy(alpha = .16f))
        for (dy in listOf(-h, 0, h)) stitch(0f, dy.toFloat(), w.toFloat(), h.toFloat(), Color.White.copy(alpha = .07f), Color.Black.copy(alpha = .34f), .7f * d.density, .22f)
    }, TileMode.Repeated, TileMode.Repeated))
}

/** Every surface is knitted: the stitches over the background already drawn. */
fun Modifier.knitted() = drawBehind { drawRect(knitBrush(this)) }

/** A Fair Isle motif, six stitches by three rows: a haldi diamond round a rani heart, then a wool cross. */
private val MOTIF = listOf(". H . . W .", "H R H W . W", ". H . . W .").map { it.split(" ") }
private val YARN = mapOf("." to Color(0xFF082B22), "H" to Haldi, "R" to Rani, "W" to Wool)
private const val BAND_ROWS = 5

private fun bandBrush(d: Density) = bands.getOrPut(d.density) {
    val w = 7 * d.density
    val h = 6 * d.density
    val rows = listOf(List(6) { "R" }) + MOTIF + listOf(List(6) { "R" })
    ShaderBrush(ImageShader(tile((w * 6).roundToInt(), (h * BAND_ROWS).roundToInt(), d) {
        drawRect(Color(0xFF06241C))
        rows.forEachIndexed { j, row ->
            row.forEachIndexed { i, c -> stitch(i * w, j * h, w, h, YARN.getValue(c), Color.Black.copy(alpha = .4f), .6f * d.density, .27f) }
        }
    }, TileMode.Repeated, TileMode.Clamp))
}

/** A band of Fair Isle knitting, as across a sweater's chest, between one thing and the next. */
@Composable
fun FairIsle(modifier: Modifier = Modifier) = Canvas(modifier.fillMaxWidth().padding(vertical = 4.dp).height((6 * BAND_ROWS).dp)) {
    val r = CornerRadius(3.dp.toPx())
    drawRoundRect(Color.Black.copy(alpha = .3f), Offset(0f, 1.5f.dp.toPx()), size, r)
    drawRoundRect(bandBrush(this), cornerRadius = r)
}

/** The ribbed hem a sweater is finished with, along the bottom of the screen. */
fun Modifier.ribbed(ground: Color) = drawBehind {
    drawRect(ground)
    val rib = 6.dp.toPx()
    var x = 0f
    while (x < size.width) {
        drawRect(Color.Black.copy(alpha = .42f), Offset(x, 0f), Size(1.5f.dp.toPx(), size.height))
        drawRect(Color.White.copy(alpha = .07f), Offset(x + 2.5f.dp.toPx(), 0f), Size(2.dp.toPx(), size.height))
        x += rib
    }
    drawRect(Color.Black.copy(alpha = .35f), size = Size(size.width, 1.5f.dp.toPx()))
}

/** Round, on the top bar: the volunteer's initial, or a person for someone who only reports. */
@Composable
fun ProfileButton(initial: String?, open: () -> Unit) {
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.squash(source).size(48.dp).embroidered(Wool, 24.dp, edge(Wool))
            .clickable(source, null, role = Role.Button, onClick = open).semantics { contentDescription = s.profile },
        Alignment.Center,
    ) {
        if (initial != null) Text(initial, color = Pine, style = MaterialTheme.typography.titleLarge)
        else Icon(Person, null, Modifier.size(24.dp), Pine)
    }
}

internal val Person = ImageVector.Builder("person", 24.dp, 24.dp, 24f, 24f).apply {
    addPath(androidx.compose.ui.graphics.vector.addPathNodes("M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"),
        fill = androidx.compose.ui.graphics.SolidColor(Color.Black))
}.build()

/** The first letter of a volunteer's name, once they have joined. */
fun initialOf(s: State) = s.duty.name.trim().takeIf { s.joined && it.isNotEmpty() }?.let { it.substring(0, it.offsetByCodePoints(0, 1)).uppercase() }

/**
 * Who you are, and the way between reporting someone and volunteering. There is no switch on the
 * screen: most people only ever do one of the two.
 */
@Composable
fun ProfileSheet(s: State, volunteering: Boolean, choose: (Boolean) -> Unit, close: () -> Unit) {
    val str = LocalStrings.current
    val type = MaterialTheme.typography
    val uri = LocalUriHandler.current
    BackHandler(onBack = close)
    Box(
        Modifier.fillMaxSize().background(Kohl.copy(alpha = .72f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = close).statusBarsPadding().padding(top = 28.dp),
        Alignment.BottomCenter,
    ) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(Pine).knitted()
                .stitched(Rani, 28.dp, 6.dp).clickable(remember { MutableInteractionSource() }, null) {}
                .navigationBarsPadding().semantics { paneTitle = str.profile }
                .padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 10.dp),
        ) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    val initial = initialOf(s)
                    Box(Modifier.size(56.dp).clip(CircleShape).background(Wool).stitched(Pine.copy(alpha = .5f), 28.dp, 4.dp), Alignment.Center) {
                        if (initial != null) Text(initial, color = Pine, style = type.headlineSmall) else Icon(Person, null, Modifier.size(28.dp), Pine)
                    }
                    Column {
                        Text(if (initial != null) s.duty.name else str.profile, style = type.headlineSmall)
                        Note(when {
                            s.pending.isNotEmpty() -> str.waitingFor(s.pending)
                            s.isVolunteer -> str.volunteerAt(s.memberOrg)
                            else -> str.noAccount
                        })
                    }
                }
                FairIsle()
                MenuRow(Glyph.Mic, str.meReport, str.meReportSub, !volunteering) { choose(false) }
                MenuRow(
                    modeIcon.getValue("bike"), if (s.joined) str.meVolunteering else str.firstVolunteer,
                    if (s.joined) str.meVolunteeringSub else str.meJoinSub, volunteering,
                ) { choose(true) }
                LinkButton(str.registerNgo, { close(); uri.openUri(BuildConfig.API_URL + "/?ngo=new") }, Modifier.align(Alignment.CenterHorizontally))
            }
            LinkButton(str.close, close, Modifier.align(Alignment.CenterHorizontally).padding(top = 4.dp))
        }
    }
}

@Composable
private fun MenuRow(icon: ImageVector, title: String, sub: String, here: Boolean, pick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val ink = if (here) Kohl else Wool
    Row(
        Modifier.squash(source).fillMaxWidth().heightIn(min = 72.dp)
            .embroidered(if (here) Rani else Fir, 20.dp, edge(if (here) Rani else Fir), if (here) Kohl.copy(alpha = .45f) else null)
            .clickable(source, null, role = Role.Button, onClick = pick).padding(horizontal = 20.dp, vertical = 12.dp),
        Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(26.dp), ink)
        Column(Modifier.weight(1f)) {
            Text(title, color = ink, style = MaterialTheme.typography.titleMedium)
            Text(sub, color = ink.copy(alpha = .8f), style = MaterialTheme.typography.bodyMedium)
        }
        if (here) Icon(Check, null, Modifier.size(22.dp), ink)
    }
}
