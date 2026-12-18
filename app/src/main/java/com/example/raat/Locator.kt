package com.example.raat

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/** The phone's own location and geocoder: free, unlike a server-side lookup. */
class Locator(private val context: Context, private val scope: CoroutineScope) {
    val place = MutableStateFlow<Place?>(null)
    private val manager = context.getSystemService(LocationManager::class.java)
    private var best: Location? = null
    private var namedAt: Location? = null
    private var listening = false

    private val listener = object : LocationListener {
        override fun onLocationChanged(location: Location) = consider(location)
        override fun onProviderEnabled(provider: String) = Unit
        override fun onProviderDisabled(provider: String) = Unit
        @Deprecated("Called on Android 9 and older")
        override fun onStatusChanged(p: String?, s: Int, e: android.os.Bundle?) = Unit
    }

    fun allowed() = listOf(
        Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
    ).any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    fun enabled() = LocationManagerCompat.isLocationEnabled(manager)

    @SuppressLint("MissingPermission")
    fun start(everyMs: Long = 2_000) {
        if (listening || !allowed()) return
        val providers = manager.getProviders(true) - LocationManager.PASSIVE_PROVIDER
        for (p in providers) runCatching {
            manager.getLastKnownLocation(p)?.let(::consider)
            manager.requestLocationUpdates(p, everyMs, 0f, listener, Looper.getMainLooper())
            listening = true
        }
    }

    fun stop() {
        if (listening) manager.removeUpdates(listener)
        listening = false
    }

    private fun consider(l: Location) {
        val old = best
        val age = System.currentTimeMillis() - l.time
        if (age > 120_000) return
        val stale = old == null || l.time - old.time > 20_000
        if (!stale && l.accuracy > old.accuracy) return
        best = l
        val keep = namedAt?.let { it.distanceTo(l) < 60 } == true
        place.update {
            Place(l.latitude, l.longitude, l.accuracy.toInt(), if (keep) it?.label.orEmpty() else "")
        }
        if (!keep) name(l)
    }

    private fun name(l: Location) {
        if (!Geocoder.isPresent()) return
        namedAt = l
        val geocoder = Geocoder(context, Locale("en", "IN"))
        fun done(a: android.location.Address?) {
            val label = a?.let {
                listOfNotNull(it.featureName.takeIf { f -> f != null && !f.contains('+') }, it.thoroughfare,
                    it.subLocality, it.locality).distinct().take(3).joinToString(", ")
            }
            if (label.isNullOrBlank()) namedAt = null else place.update { it?.copy(label = label) }
        }
        if (Build.VERSION.SDK_INT >= 33) {
            geocoder.getFromLocation(l.latitude, l.longitude, 1) { done(it.firstOrNull()) }
        } else scope.launch(Dispatchers.IO) {
            @Suppress("DEPRECATION")
            done(runCatching { geocoder.getFromLocation(l.latitude, l.longitude, 1) }.getOrNull()?.firstOrNull())
        }
    }
}
