package com.example.raat.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.raat.EmailText
import com.example.raat.LocalStrings
import com.example.raat.Notice
import com.example.raat.R
import com.example.raat.State
import com.example.raat.ui.theme.Lichen
import kotlinx.coroutines.delay

/** What is typed, kept by whoever shows [EmailPart], with the one button it needs: send the code, then confirm it. */
@Stable
class EmailForm(address: MutableState<String>, code: MutableState<String>) {
    var address by address
    var code by code

    fun ready(s: State) = !s.busy && if (s.codeTo.isEmpty()) ADDRESS.matches(address.trim()) else code.length == 6
    fun press(s: State, go: VolunteerActions) = if (s.codeTo.isEmpty()) go.sendCode(address) else go.checkCode(code)

    private companion object { val ADDRESS = Regex("""\S+@\S+\.\S+""") }
}

@Composable
fun rememberEmailForm(): EmailForm {
    val address = rememberSaveable { mutableStateOf("") }
    val code = rememberSaveable { mutableStateOf("") }
    return remember { EmailForm(address, code) }
}

/** What went wrong with the email or its code, said beside the field. */
private fun wrong(n: Notice?, t: EmailText) = when (n) {
    Notice.BAD_EMAIL -> t.badEmail
    Notice.BAD_CODE -> t.badCode
    Notice.OLD_CODE -> t.oldCode
    Notice.TOO_MANY_CODES -> t.tooManyCodes
    Notice.TOO_MANY_TRIES -> t.tooManyTries
    Notice.NO_CODES -> t.noCodes
    else -> null
}

@Composable
fun EmailButton(s: State, form: EmailForm, go: VolunteerActions) {
    val t = LocalStrings.current.email
    MainButton(if (s.codeTo.isEmpty()) t.send else t.check, { form.press(s, go) }, enabled = form.ready(s))
}

/**
 * Where the code goes, then the code: an envelope that opens once it is sent, one box, one button. On a page of its
 * own at sign-up ([big]), and in the pop-up for those who joined before Raat asked.
 */
@Composable
fun EmailPart(s: State, form: EmailForm, go: VolunteerActions, big: Boolean) {
    val t = LocalStrings.current.email
    val type = MaterialTheme.typography
    val sent = s.codeTo.isNotEmpty()
    @Composable fun Title(text: String) = if (big) Rising(text, type.displaySmall) else
        Text(text, Modifier.fillMaxWidth(), textAlign = TextAlign.Center, style = type.titleLarge.copy(fontSize = 26.sp, lineHeight = 32.sp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val wrong = wrong(s.notice, t)
        Lottie(
            R.raw.mail, if (LocalConfiguration.current.screenHeightDp < 700) 100.dp else 180.dp, Modifier.align(Alignment.CenterHorizontally),
            intro = "open".takeIf { sent }, loop = if (sent) "code" else "ask",
        )
        if (!sent) {
            Title(t.title)
            Field(t.yours, form.address, KeyboardCapitalization.None, wrong, wrong != null, KeyboardType.Email) { form.address = it.trim().take(254) }
        } else {
            // Counts down to when another code may be asked for.
            var left by remember(s.codeAt) { mutableIntStateOf(secondsLeft(s.codeAt)) }
            LaunchedEffect(s.codeAt) { while (left > 0) { delay(1000); left = secondsLeft(s.codeAt) } }
            Title(t.codeTitle)
            Text(t.codeBody(s.codeTo), if (big) Modifier else Modifier.fillMaxWidth(), color = Lichen, textAlign = if (big) null else TextAlign.Center, style = type.bodyMedium)
            Field(t.codeLabel, form.code, KeyboardCapitalization.None, wrong, wrong != null, KeyboardType.Number) {
                val new = it.filter(Char::isDigit).take(6)
                // The sixth figure sends it: nothing more to press.
                val full = new.length == 6 && new != form.code
                form.code = new
                if (full && !s.busy) go.checkCode(new)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LinkButton(if (left > 0) t.againIn(left) else t.again, { form.code = ""; go.sendCode(s.codeTo) }, enabled = left == 0 && !s.busy)
                LinkButton(t.other, { form.code = ""; go.otherEmail() })
            }
        }
    }
}

private fun secondsLeft(sentAt: Long) = ((sentAt + 60_999 - System.currentTimeMillis()) / 1000).toInt().coerceIn(0, 60)

/** At sign-up, between their details and joining. Back goes to the address, then to the details. */
@Composable
fun EmailPage(s: State, go: VolunteerActions) {
    val form = rememberEmailForm()
    BackHandler { leaveEmail(s, go) }
    Page(bottom = { EmailButton(s, form, go) }) { EmailPart(s, form, go, big = true) }
}

internal fun leaveEmail(s: State, go: VolunteerActions) = if (s.codeTo.isEmpty()) go.dropEmail() else go.otherEmail()

/** What is kept about them, and a way to have it deleted: asks once more, then does it. */
@Composable
fun YourDetails(s: State, forget: () -> Unit) {
    val t = LocalStrings.current.email
    var armed by remember { mutableStateOf(false) }
    LaunchedEffect(armed) { if (armed) { delay(3000); armed = false } }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(t.yourDetails.uppercase(), color = Lichen, style = MaterialTheme.typography.labelMedium)
        if (s.email.isNotEmpty()) Note(t.confirmed(s.email))
        Note(t.forgetNote)
        LinkButton(if (armed) t.sure else t.forget, { if (armed) forget() else armed = true })
    }
}
