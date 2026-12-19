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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
    fun sendChat(job: Boolean, text: String) {}
    /** Opens the phone's photo picker; the photo chosen is made small and sent. */
    fun pickPhoto(job: Boolean) {}
    fun sawChat(key: String, id: String) {}
}

/** The way into the chat, with how many messages are new. Shown once someone has said they will go. */
@Composable
fun ChatButton(chat: Chat?, job: Boolean, unread: Int, go: ChatActions) {
    if (chat == null || !chat.open && chat.messages.isEmpty()) return
    val s = LocalStrings.current
    val source = remember { MutableInteractionSource() }
    Row(
        Modifier.squash(source).fillMaxWidth().heightIn(min = 54.dp).embroidered(Fir, 20.dp, edge(Fir))
            .clickable(source, null, role = Role.Button) { go.openChat(true) }.padding(horizontal = 18.dp, vertical = 10.dp),
        Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), Alignment.CenterVertically,
    ) {
        Icon(Glyph.Chat, null, Modifier.size(22.dp), Wool)
        Text(if (job) s.chatWithReporter else s.chatWith(chat.volunteer.ifBlank { "?" }), Modifier.weight(1f, false), style = MaterialTheme.typography.titleMedium)
        if (unread > 0) Text(
            "$unread", Modifier.sizeIn(minWidth = 24.dp).clip(CircleShape).background(Rani).padding(horizontal = 7.dp, vertical = 1.dp),
            color = Kohl, style = MaterialTheme.typography.labelLarge,
        )
    }
}

/**
 * The anonymous chat between the volunteer on the job and whoever reported the person: words and photos,
 * never a number. [job]: this phone is the volunteer's.
 */
@Composable
fun ChatScreen(chat: Chat, job: Boolean, key: String, busy: Boolean, go: ChatActions) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    var draft by rememberSaveable(key) { mutableStateOf("") }
    val list = rememberLazyListState()
    BackHandler { go.openChat(false) }
    val last = chat.messages.lastOrNull()?.id
    LaunchedEffect(last) {
        if (last != null) {
            go.sawChat(key, last)
            list.animateScrollToItem(chat.messages.size + 1)
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 22.dp)) {
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), list, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LinkButton("← ${s.back}", { go.openChat(false) })
                    Rising(s.chatTitle, type.headlineMedium)
                    Note(s.chatNote)
                }
            }
            if (chat.messages.isEmpty()) item { Text(if (job) s.chatStartVolunteer else s.chatStartReporter(chat.volunteer.ifBlank { "?" }), color = Lichen, style = type.bodyLarge) }
            items(chat.messages, key = { it.id }) { Bubble(it, chat.volunteer) }
            item { Box(Modifier.heightIn(min = 4.dp)) }
        }
        Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 12.dp), Arrangement.spacedBy(8.dp)) {
            if (!chat.open) Text(s.chatClosed, color = Haldi, style = type.bodyMedium)
            else Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.Bottom) {
                Round(Glyph.Camera, s.chatPhoto, Wool, Pine, !busy) { go.pickPhoto(job) }
                OutlinedTextField(
                    draft, { draft = it.take(500) }, Modifier.weight(1f).heightIn(min = 54.dp),
                    placeholder = { Text(s.chatHint, color = Lichen, style = type.bodyLarge) }, maxLines = 4, textStyle = type.bodyLarge,
                    shape = RoundedCornerShape(20.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Rani, unfocusedBorderColor = Seam, cursorColor = Rani,
                        focusedContainerColor = Fir, unfocusedContainerColor = Fir,
                    ),
                )
                val ready = !busy && draft.isNotBlank()
                Round(Glyph.Send, s.chatSend, if (ready) Rani else Wool, if (ready) Kohl else Pine, ready) {
                    go.sendChat(job, draft.trim())
                    draft = ""
                }
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, color: androidx.compose.ui.graphics.Color, onColor: androidx.compose.ui.graphics.Color, enabled: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        Modifier.squash(source).size(54.dp).alpha(if (enabled) 1f else .5f).sweaterButton(color)
            .clickable(source, null, enabled, role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        Alignment.Center,
    ) { Icon(icon, null, Modifier.size(22.dp), onColor) }
}

/** One message, sewn on like a patch: mine in pink on the right, theirs in green on the left. */
@Composable
private fun Bubble(m: ChatMessage, volunteer: String) {
    val s = LocalStrings.current
    val type = MaterialTheme.typography
    val ink = if (m.mine) Kohl else Wool
    val shape = if (m.mine) RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp) else RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
    Box(Modifier.fillMaxWidth(), if (m.mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 300.dp).clip(shape).background(if (m.mine) Rani else Fir).stitched(ink.copy(alpha = .3f), 18.dp)
                .padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp),
            Arrangement.spacedBy(4.dp),
        ) {
            if (!m.mine) Text(if (m.who == "volunteer") volunteer.ifBlank { s.chatVolunteer } else s.chatReporter, color = Haldi, style = type.labelLarge)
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
    if (b == null) Box(Modifier.size(220.dp, 160.dp).clip(RoundedCornerShape(12.dp)).background(Seam))
    else Image(b, null, Modifier.widthIn(max = 272.dp).aspectRatio(b.width.toFloat() / b.height).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
}
