package com.example.raat

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.raat.ui.Actions
import com.example.raat.ui.LocalCalm
import com.example.raat.ui.Perm
import com.example.raat.ui.Perms
import com.example.raat.ui.RaatScreen
import com.example.raat.ui.phoneIsCalm
import com.example.raat.ui.theme.RaatTheme

class MainActivity : ComponentActivity(), Actions {
    private val repo by lazy { (application as RaatApp).repo }
    private var locationOn by mutableStateOf(false)
    private var micDenied by mutableStateOf(false)
    private var playing by mutableStateOf(false)
    private var perms by mutableStateOf(Perms())
    private var player: MediaPlayer? = null
    private val asked by lazy { getSharedPreferences("asked", MODE_PRIVATE) }

    private val askLocation = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        locate()
        answered(Perm.LOCATION)
    }
    /** Asked after tapping the ball of wool, a yes closes the pop-up and starts listening at once. */
    private val askMic = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        micDenied = !it
        answered(Perm.MIC)
        if (it && speakAfter) askedDone(Perm.MIC, true)
    }
    private val askNotify = registerForActivityResult(ActivityResultContracts.RequestPermission()) { answered(Perm.NOTIFY) }

    /**
     * The photo picker needs no permission: the person chooses up to four photos, and only those can be
     * shared. They wait in the chat's tray until Send.
     */
    private val pickPhotos = registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(4)) { uris ->
        if (uris.isNotEmpty()) repo.pickChat(uris.map { it.toString() })
    }

    /** The page asking for [p] plays its yes or no once Android's dialog has closed. */
    private fun answered(p: Perm) {
        checkPerms()
        perms = perms.copy(answers = perms.answers + (p to (perms.answers[p] ?: 0) + 1))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT), SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        setContent {
            val state by repo.state.collectAsState()
            val place by repo.locator.place.collectAsState()
            var volunteering by rememberSaveable { mutableStateOf(state.isVolunteer) }
            // Dark, light, or as the phone is set; the bars at the top and bottom of the screen follow.
            val dark = when (state.look) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
            LaunchedEffect(dark) {
                val bar = if (dark) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                enableEdgeToEdge(bar, bar)
            }
            RaatTheme(dark) {
                CompositionLocalProvider(LocalCalm provides phoneIsCalm()) {
                    RaatScreen(state, place, locationOn, micDenied, playing, volunteering, { volunteering = it }, this, perms)
                }
            }
        }
        if (savedInstanceState == null) openLink(intent)
        // Not over the first screen, which asks on its own way through.
        if (savedInstanceState == null && repo.state.value.welcomed && !repo.locator.allowed()) offer(Perm.LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)
    }

    override fun onStart() {
        super.onStart()
        repo.visible = true
        locate()
        checkPerms() // may have changed in settings while away
        fromSettings?.let { fromSettings = null; answered(it) }
        repo.resume()
    }

    override fun onStop() {
        repo.visible = false
        // Pocketing the phone mid-sentence sends what was said instead of losing it.
        if (repo.state.value.draft is Draft.Recording) repo.finishRecording()
        if (!repo.needsWatching && repo.state.value.draft != Draft.Sending) repo.locator.stop()
        stopPlaying()
        super.onStop()
    }

    private fun locate() {
        locationOn = repo.locator.allowed() && repo.locator.enabled()
        if (locationOn) repo.locator.start()
    }

    private fun askForLocation() = askLocation.launch(
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
    )

    private fun askToNotify() {
        if (Build.VERSION.SDK_INT >= 33) askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    private fun checkPerms() {
        perms = perms.copy(
            location = repo.locator.allowed(), notify = NotificationManagerCompat.from(this).areNotificationsEnabled(),
            mic = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED,
        )
    }

    /**
     * Asks with Android's dialog while it will still show; after that only settings can change it.
     * Coming back from settings counts as an answer, so the page shows what they chose there.
     */
    private fun ask(permission: String, launch: () -> Unit, settings: Intent, p: Perm) {
        val first = !asked.getBoolean(permission, false)
        if (first || shouldShowRequestPermissionRationale(permission)) {
            asked.edit().putBoolean(permission, true).apply()
            launch()
        } else {
            fromSettings = p
            open(settings)
        }
    }

    private var fromSettings: Perm? = null

    /**
     * Raat's pop-up for [p], when Android's dialog can still show and they have not said "Not now" in the
     * last twelve hours: asked when it helps, never nagged.
     */
    private fun offer(p: Perm, permission: String) {
        val first = !asked.getBoolean(permission, false)
        val snoozed = System.currentTimeMillis() - asked.getLong("later.$p", 0) < 12 * 3_600_000L
        if ((first || shouldShowRequestPermissionRationale(permission)) && !snoozed) popUp(p)
    }

    private fun popUp(p: Perm) { perms = perms.copy(asking = p, askingSince = perms.answers[p] ?: 0) }

    /** Tapped to speak without the microphone: once it is allowed, listening starts. */
    private var speakAfter = false

    override fun askedDone(p: Perm, allowed: Boolean) {
        perms = perms.copy(asking = null)
        if (!allowed && (perms.answers[p] ?: 0) <= perms.askingSince) asked.edit().putLong("later.$p", System.currentTimeMillis()).apply()
        if (p == Perm.MIC && speakAfter && allowed) repo.startRecording()
        speakAfter = false
    }

    private val appSettings get() = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))

    override fun allowLocation() = ask(Manifest.permission.ACCESS_FINE_LOCATION, ::askForLocation, appSettings, Perm.LOCATION)

    override fun allowMic() {
        ask(Manifest.permission.RECORD_AUDIO, { askMic.launch(Manifest.permission.RECORD_AUDIO) }, appSettings, Perm.MIC)
    }

    override fun allowNotify() {
        val settings = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        if (Build.VERSION.SDK_INT >= 33) ask(Manifest.permission.POST_NOTIFICATIONS, ::askToNotify, settings, Perm.NOTIFY)
        // Older Android grants it at install; if it is off, the person turned it off in settings.
        else { fromSettings = Perm.NOTIFY; open(settings) }
    }

    override fun setTravel(mode: String) { repo.setTravel(mode) }
    override fun finishSetup() = repo.finishSetup()

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
    }

    /** A link to Raat's site tapped somewhere else: an NGO's join link, a coordinator's, or the one to register an NGO. */
    private fun openLink(intent: Intent?) {
        val uri = intent?.data?.takeIf { intent.action == Intent.ACTION_VIEW } ?: return
        uri.getQueryParameter("join")?.let(repo::openJoin)
        uri.getQueryParameter("coord")?.let(repo::openCoord)
        if (uri.getQueryParameter("ngo") == "new") repo.openNgo(true)
    }

    private fun open(intent: Intent) {
        runCatching { startActivity(intent) }
    }

    override fun setLang(lang: Lang) = repo.setLang(lang)
    // Location and the microphone were asked on pages of their own just before.
    override fun welcomed(volunteer: Boolean) = repo.welcome()
    override fun dismissNotice() = repo.dismissNotice()

    override fun speak() {
        val ok = ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) repo.startRecording() else { speakAfter = true; popUp(Perm.MIC) }
    }

    override fun finishSpeaking() {
        repo.finishRecording()
        offerNotify()
    }

    /** After a report: Raat's pop-up first, so they know why before Android asks. */
    private fun offerNotify() {
        if (Build.VERSION.SDK_INT >= 33 && !perms.notify) offer(Perm.NOTIFY, Manifest.permission.POST_NOTIFICATIONS)
    }

    override fun cancelSpeaking() = repo.cancelRecording()

    override fun sendText(text: String) {
        repo.sendText(text)
        offerNotify()
    }

    override fun retry() = repo.retry()
    override fun discard() = repo.discardDraft()

    override fun turnOnLocation() = when {
        repo.locator.allowed() -> open(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
        // After two refusals Android stops showing the dialog; only settings can undo that.
        shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_COARSE_LOCATION) -> askForLocation()
        else -> open(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    /** Opens the dialler with the number filled in; the person presses call. */
    override fun call112() = open(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
    override fun dial(phone: String) = open(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null)))
    /** WhatsApp opens on the chat; the person taps its call button. Falls back to the browser without the app. */
    override fun whatsapp(phone: String) = open(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/${whatsappPhone(phone)}")))
    override fun setCallback(phone: String) { repo.setCallback(phone) }
    override fun volunteerToo() { repo.sendVolunteerToo() }
    override fun newReport() = repo.clearReport()

    override fun join(name: String, code: String, blankets: Int, phone: String) { repo.join(name, code, blankets, phone) }
    override fun sendCode(address: String, again: Boolean) { repo.sendCode(address, again) }
    override fun checkCode(code: String) { repo.checkCode(code) }
    override fun otherEmail() = repo.otherEmail()
    override fun dropEmail() = repo.dropEmail()
    override fun forgetMe() { repo.forgetMe() }
    override fun otherCode() = repo.otherCode()
    override fun setBlankets(n: Int) = repo.setBlankets(n)
    override fun setDuty(on: Boolean) {
        if (on) {
            if (!repo.locator.allowed()) return turnOnLocation()
            askToNotify()
        }
        repo.setDuty(on, repo.state.value.duty.blankets)
    }

    override fun accept() { repo.accept() }
    override fun decline() { repo.decline() }
    override fun arrived() { repo.arrived() }
    override fun shelterFull() { repo.shelterFull() }
    override fun resolve(outcome: String, bedsLeft: Int?, given: Int?) { repo.resolve(outcome, bedsLeft, given) }
    override fun moreBlankets(count: Int) { repo.moreBlankets(count) }
    override fun release() { repo.release() }

    /**
     * Google Maps, from wherever they are to the spot the report was sent from, the way they travel.
     * Opens the Maps app when it is there, and the website when it is not.
     */
    override fun navigate(lat: Double, lng: Double) {
        val mode = mapOf("foot" to "walking", "cycle" to "bicycling", "bike" to "two-wheeler", "car" to "driving")[repo.state.value.travel]
        open(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/dir/?api=1&destination=$lat,$lng" + (mode?.let { "&travelmode=$it" } ?: ""))))
    }

    override fun openChat(on: Boolean) = repo.openChat(on)
    override fun sendChat(job: Boolean, text: String) { repo.sendChat(job, text) }
    override fun sawChat(key: String, id: String) = repo.sawChat(key, id)
    override fun pickPhotos() {
        runCatching { pickPhotos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }
    override fun unpickPhoto(uri: String) = repo.unpickChat(uri)
    override fun setLook(look: String) = repo.setLook(look)
    override fun openNgo(on: Boolean) = repo.openNgo(on)
    override fun ngoRegistered(name: String) = repo.ngoRegistered(name)

    override fun play(url: String) {
        if (player != null) return stopPlaying()
        playing = true
        player = MediaPlayer().apply {
            setOnPreparedListener { it.start() }
            setOnCompletionListener { stopPlaying() }
            setOnErrorListener { _, _, _ -> stopPlaying(); true }
            runCatching { setDataSource(url); prepareAsync() }.onFailure { stopPlaying() }
        }
    }

    private fun stopPlaying() {
        player?.release()
        player = null
        playing = false
    }
}
