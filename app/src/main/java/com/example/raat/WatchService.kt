package com.example.raat

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

class Notifier(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun createChannels(s: Strings) {
        if (Build.VERSION.SDK_INT < 26) return
        manager.createNotificationChannels(listOf(
            NotificationChannel("offers", s.chOffers, NotificationManager.IMPORTANCE_HIGH).apply {
                enableVibration(true)
                vibrationPattern = BUZZ
            },
            NotificationChannel("updates", s.chUpdates, NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel("watching", s.chWatching, NotificationManager.IMPORTANCE_LOW),
        ))
    }

    private fun base(channel: String) = NotificationCompat.Builder(context, channel)
        .setSmallIcon(R.drawable.ic_notify)
        .setColor(0xFFFFB347.toInt())
        .setContentIntent(PendingIntent.getActivity(context, 0,
            Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))

    fun watching(s: Strings, onDuty: Boolean): Notification = base("watching")
        .setContentTitle(if (onDuty) s.ntOnDuty else s.ntWatching)
        .setContentText(if (onDuty) s.onDutyBody else null)
        .setOngoing(true).build()

    fun offer(o: Offer, lang: Lang) {
        val s = stringsFor(lang)
        val text = if (lang == Lang.HI) o.summaryHi else o.summaryEn
        manager.notify(OFFER, base("offers")
            .setContentTitle("${s.offerTitle} ${s.away(o.etaMin, o.distanceM)}")
            .setContentText(text).setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_MAX).setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVibrate(BUZZ).setAutoCancel(true)
            .setTimeoutAfter((o.expiresAt - System.currentTimeMillis()).coerceAtLeast(1)).build())
    }

    fun cancelOffer() = manager.cancel(OFFER)

    fun report(r: ReportView, s: Strings) {
        val (title, body) = headline(r, s) ?: return
        manager.notify(REPORT, base("updates").setContentTitle(title.replace('\n', ' ')).setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build())
    }

    /** A message from the other side of a job, while the app is closed. A photo is said, not shown. */
    fun chat(m: ChatMessage, volunteer: String, s: Strings) {
        val from = if (m.who == "volunteer") volunteer.ifBlank { s.chatVolunteer } else s.chatReporter
        val text = m.text.ifBlank { s.chatPhotoSent }
        manager.notify(CHAT, base("updates").setContentTitle(from).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build())
    }

    companion object {
        const val WATCHING = 1
        const val OFFER = 2
        const val REPORT = 3
        const val CHAT = 4
        private val BUZZ = longArrayOf(0, 600, 250, 600, 250, 900)
    }
}

/** What a reporter should hear about, in the same words as the screen. */
fun minutesLeft(r: ReportView, now: Long): Int {
    val gone = r.claimedAt?.let { (now / 1000 - it) / 60 } ?: 0
    return ((r.etaMin ?: 0) - gone).toInt()
}

fun headline(r: ReportView, s: Strings, now: Long = System.currentTimeMillis()): Pair<String, String>? = when {
    r.emergency && r.status == "EMERGENCY" -> s.emTitle to s.emBody
    r.status == "RECEIVED" -> s.stReceived to s.stReceivedBody
    r.status == "DISPATCHING" -> s.stLooking to s.stLookingBody
    r.status == "OFFERED" -> s.stOffered to s.stOfferedBody
    r.status == "CLAIMED" -> {
        val left = minutesLeft(r, now)
        s.stClaimed(r.volunteerName) to if (left >= 1) s.stClaimedBody(left) else s.stClaimedSoon
    }
    r.status == "ARRIVED" -> s.stArrived to s.stArrivedBody(r.volunteerName)
    r.status == "RESOLVED" -> s.stResolved to listOfNotNull(s.outcome(r.outcome), if (r.blanketsGiven > 1) s.givenHere(r.blanketsGiven) else null).joinToString(" ")
    r.status == "UNFILLED" -> s.stUnfilled to s.stUnfilledBody
    else -> null
}

/**
 * Keeps the process and its polling alive in the background. Polling is a deliberate choice: it needs
 * no Firebase project. Push would save battery and is the natural next step.
 */
class WatchService : Service() {
    private val scope = MainScope()
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?) = null

    @SuppressLint("WakelockTimeout")
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val repo = (application as RaatApp).repo
        val onDuty = intent?.getBooleanExtra("onDuty", false) == true
        val notifier = Notifier(this)
        val type = when {
            Build.VERSION.SDK_INT < 29 -> 0
            onDuty -> ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
            else -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }
        try {
            ServiceCompat.startForeground(this, Notifier.WATCHING,
                notifier.watching(stringsFor(repo.state.value.lang), onDuty), type)
        } catch (e: RuntimeException) {
            // Background start refused. Polling still runs while the app is open.
            stopSelf()
            return START_NOT_STICKY
        }
        if (onDuty) {
            // On-duty phones must wake for an offer even with the screen off.
            if (wakeLock == null) wakeLock = getSystemService(PowerManager::class.java)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "raat:duty").apply { acquire() }
        } else releaseWakeLock()
        if (startId == 1) scope.launch {
            repo.state.map { repo.needsWatching }.distinctUntilChanged().collect { if (!it) stopSelf() }
        }
        return START_NOT_STICKY
    }

    /** Android 15 ends data-sync services after six hours. */
    override fun onTimeout(startId: Int, fgsType: Int) = stopSelf()

    private fun releaseWakeLock() {
        wakeLock?.release()
        wakeLock = null
    }

    override fun onDestroy() {
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    companion object {
        fun start(context: Context, onDuty: Boolean) {
            runCatching {
                ContextCompat.startForegroundService(context,
                    Intent(context, WatchService::class.java).putExtra("onDuty", onDuty))
            }
        }
    }
}
