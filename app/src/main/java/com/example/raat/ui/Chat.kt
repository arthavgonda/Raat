package com.example.raat.ui

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.example.raat.ui.theme.Moss
import com.example.raat.ui.theme.Look
import com.example.raat.thumbnail
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.runtime.key
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.horizontalScroll
import android.net.Uri
import com.example.raat.ui.theme.Pine
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.raat.Chat
import com.example.raat.ChatMessage
import com.example.raat.LocalStrings
import com.example.raat.ui.theme.Fir
import com.example.raat.ui.theme.Haldi
import com.example.raat.ui.theme.Kohl
import com.example.raat.ui.theme.Lichen
import com.example.raat.ui.theme.OnRani
import com.example.raat.ui.theme.Rani
import com.example.raat.ui.theme.Seam
import com.example.raat.ui.theme.Wool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.text.DateFormat
import java.util.Date

interface ChatActions {
    fun openChat(on: Boolean) {}
    /** Sends the words, and the photos waiting in the tray. */
    fun sendChat(job: Boolean, text: String) {}
    /** Opens the phone's photo picker for up to four photos; they wait in the tray until Send. */
    fun pickPhotos() {}
    fun unpickPhoto(uri: String) {}
    fun sawChat(key: String, id: String) {}
}

/** The way into the chat, with how many messages are new. Shown once someone has said they will go. */
@Composable
fun ChatButton(chat: Chat?, job: Boolean, unread: Int, go: ChatActions) {
    if (chat == null || !chat.open && chat.messages.isEmpty()) return
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.squash(source).fillMaxWidth().heightIn(min = 54.dp).embroidered(Moss, 20.dp, edge(Moss))
            .clickable(source, null, role = Role.Button) { go.openChat(true) }.padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(Glyph.Chat, null, Modifier.size(22.dp), Wool)
        Text(if (job) s.chatWithReporter else s.chatWith(chat.volunteer.ifBlank { "?" }), Modifier.weight(1f, false), style = MaterialTheme.typography.titleMedium)
        if (unread > 0) Text(
            "$unread", Modifier.sizeIn(minWidth = 24.dp).clip(CircleShape).background(Rani).padding(horizontal = 7.dp, vertical = 1.dp),
            color = OnRani, style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * The anonymous chat between the volunteer on the job and whoever reported the person: words and photos,
 * never a number. Laid out like a messaging app: who it is with along the top, the thread filling the
 * screen from the bottom up, and the box to write in along the bottom, with the photos chosen waiting
 * above it until Send. [job]: this phone is the volunteer's.
 */
@Composable
fun ChatScreen(chat: Chat, job: Boolean, key: String, busy: Boolean, picked: List<String>, go: ChatActions) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    var draft by rememberSaveable(key) { mutableStateOf("") }
    val list = rememberLazyListState()
    BackHandler { go.openChat(false) }
    val last = chat.messages.lastOrNull()?.id
    LaunchedEffect(last) {
        if (last != null) {
            go.sawChat(key, last)
            list.animateScrollToItem(chat.messages.size)
        }
    }
    val them = if (job) s.chatReporter else chat.volunteer.ifBlank { "?" }
    Column(Modifier.fillMaxSize()) {
        // Who it is with.
        Row(
            Modifier.fillMaxWidth().zIndex(1f).shadow(6.dp).background(Fir).knitted().padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 10.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            Round(Glyph.Back, s.back, Wool, Pine, true, 44.dp) { go.openChat(false) }
            Box(Modifier.size(44.dp).sweaterButton(Wool), Alignment.Center) {
                if (job) Icon(Person, null, Modifier.size(24.dp), Pine)
                else Text(them.take(1).uppercase(), color = Pine, style = type.titleLarge)
            }
            Column(Modifier.weight(1f)) {
                Text(them, maxLines = 1, overflow = TextOverflow.Ellipsis, style = type.titleLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Glyph.Lock, null, Modifier.size(14.dp), Lichen)
                    Text(s.chatAnon, color = Lichen, style = type.bodySmall)
                }
            }
        }
        // The thread, from the bottom up.
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(), list, contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            item {
                Box(Modifier.fillMaxWidth().padding(bottom = 6.dp), Alignment.Center) {
                    Text(
                        s.chatNote, Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(12.dp)).background(Fir.copy(alpha = .9f))
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        color = Lichen, textAlign = TextAlign.Center, style = type.bodySmall,
                    )
                }
            }
            if (chat.messages.isEmpty()) item {
                Column(Modifier.fillParentMaxHeight(.8f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
                    Icon(Glyph.Chat, null, Modifier.size(40.dp), Lichen.copy(alpha = .7f))
                    Text(
                        if (job) s.chatStartVolunteer else s.chatStartReporter(chat.volunteer.ifBlank { "?" }),
                        Modifier.widthIn(max = 300.dp).padding(top = 10.dp), color = Lichen, textAlign = TextAlign.Center, style = type.bodyMedium,
                    )
                }
            }
            itemsIndexed(chat.messages, key = { _, m -> m.id }) { i, m ->
                // From the same side within a few minutes, messages sit together, the name only on the first.
                val prev = chat.messages.getOrNull(i - 1)
                val cont = prev != null && prev.mine == m.mine && m.at - prev.at < 300
                Bubble(m, chat.volunteer, cont)
            }
        }
        // The box to write in.
        Column(
            Modifier.fillMaxWidth().zIndex(1f).shadow(6.dp).background(Fir).knitted().padding(horizontal = 10.dp, vertical = 8.dp),
            Arrangement.spacedBy(8.dp),
        ) {
            if (!chat.open) Text(s.chatClosed, Modifier.padding(6.dp), color = Haldi, style = type.bodyMedium)
            else {
                if (picked.isNotEmpty()) Tray(picked, go)
                Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                    Round(Glyph.Photos, s.chatPhotos, Wool, Pine, !busy && picked.size < 4, 48.dp) { go.pickPhotos() }
                    TextField(
                        draft, { draft = it.take(500) }, Modifier.weight(1f).heightIn(min = 48.dp),
                        placeholder = { Text(s.chatHint, color = Lichen, style = type.bodyLarge) }, maxLines = 4, textStyle = type.bodyLarge,
                        shape = RoundedCornerShape(24.dp),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        colors = TextFieldDefaults.colors(
                            focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent, cursorColor = Rani,
                            focusedContainerColor = Pine, unfocusedContainerColor = Pine,
                        ),
                    )
                    val ready = !busy && (draft.isNotBlank() || picked.isNotEmpty())
                    Round(Glyph.Send, s.chatSend, if (ready) Rani else Wool, if (ready) OnRani else Pine, ready, 48.dp) {
                        go.sendChat(job, draft.trim())
                        draft = ""
                    }
                }
            }
        }
    }
}

/** The photos chosen, waiting for Send, each with a way to take it out again. */
@Composable
private fun Tray(picked: List<String>, go: ChatActions) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val px = with(LocalDensity.current) { 72.dp.roundToPx() }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        for (uri in picked) key(uri) {
            val thumb by produceState<ImageBitmap?>(null, uri) {
                value = withContext(Dispatchers.IO) { thumbnail(context, Uri.parse(uri), px)?.asImageBitmap() }
            }
            Box(Modifier.size(72.dp).shadow(2.dp, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)).background(Seam)) {
                thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                Box(
                    Modifier.align(Alignment.TopEnd).size(40.dp).clickable(role = Role.Button) { go.unpickPhoto(uri) }
                        .semantics { contentDescription = s.chatRemove },
                    Alignment.Center,
                ) {
                    Box(Modifier.size(26.dp).clip(CircleShape).background(Color.Black.copy(alpha = .66f)), Alignment.Center) {
                        Icon(Glyph.Close, null, Modifier.size(16.dp), Color.White)
                    }
                }
            }
        }
        Text(s.chatPicked(picked.size), Modifier.padding(horizontal = 6.dp), color = Lichen, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
internal fun Round(icon: ImageVector, label: String, color: Color, onColor: Color, enabled: Boolean, size: Dp = 54.dp, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.squash(source).size(size).alpha(if (enabled) 1f else .5f).sweaterButton(color)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), onColor) }
}

/** My messages in pink: lighter in the light look, so the words on them are easy to read. */
private val Blush = Color(0xFFF7A8C6)

/** One message: mine in pink on the right, theirs in green on the left, knitted like everything else. */
@Composable
private fun Bubble(m: ChatMessage, volunteer: String, cont: Boolean) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val ink = if (m.mine) Kohl else Wool
    val tail = if (cont) 16.dp else 4.dp
    val shape = if (m.mine) RoundedCornerShape(16.dp, tail, 16.dp, 16.dp) else RoundedCornerShape(tail, 16.dp, 16.dp, 16.dp)
    Box(Modifier.fillMaxWidth().padding(top = if (cont) 3.dp else 8.dp), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 300.dp).then(if (m.photo != null) Modifier.fillMaxWidth(.8f) else Modifier).shadow(1.5.dp, shape).clip(shape)
                .background(if (!m.mine) Moss else if (Look.dark) Rani else Blush)
                .then(if (m.mine) Modifier.drawBehind { drawRect(knitBrush(this, LIGHT_YARN)) } else Modifier.knitted())
                .padding(start = 12.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            Arrangement.spacedBy(3.dp),
        ) {
            if (!m.mine && !cont) Text(if (m.who == "volunteer") volunteer.ifBlank { s.chatVolunteer } else s.chatReporter, color = Haldi, style = type.labelMedium)
            m.photo?.let { Photo(m.id, it) }
            if (m.text.isNotEmpty()) Text(m.text, color = ink, style = type.bodyLarge)
            Text(DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.at * 1000)), Modifier.align(Alignment.End), color = ink.copy(alpha = .7f), style = type.labelSmall)
        }
    }
}

/** Photos already loaded, by message: a link changes with every poll, the picture does not. */
private val photos = LruCache<String, ImageBitmap>(24)

@Composable
private fun Photo(id: String, url: String) {
    val bitmap by produceState(photos.get(id), id) {
        if (value != null) return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching { URL(url).openStream().use { BitmapFactory.decodeStream(it) }?.asImageBitmap() }.getOrNull()
        }?.also { photos.put(id, it) }
    }
    val b = bitmap
    val shape = RoundedCornerShape(12.dp)
    if (b == null) Box(Modifier.fillMaxWidth().height(170.dp).clip(shape).background(Seam))
    else Image(b, null, Modifier.fillMaxWidth().aspectRatio((b.width.toFloat() / b.height).coerceIn(.6f, 1.8f)).clip(shape), contentScale = ContentScale.Crop)
}
