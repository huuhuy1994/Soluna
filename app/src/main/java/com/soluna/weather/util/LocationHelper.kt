package com.soluna.weather.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import java.util.Locale

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    fun getBestKnownLocation(context: Context): Location? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null
        var best: Location? = null
        for (provider in lm.getProviders(true)) {
            val l = runCatching { lm.getLastKnownLocation(provider) }.getOrNull() ?: continue
            if (best == null) {
                best = l
            } else {
                val timeDelta = l.time - best.time
                val isSignificantlyNewer = timeDelta > 15 * 60 * 1000L
                val isSignificantlyOlder = timeDelta < -15 * 60 * 1000L
                if (isSignificantlyNewer || (!isSignificantlyOlder && l.accuracy < best.accuracy)) {
                    best = l
                }
            }
        }
        return best
    }

    @Suppress("DEPRECATION")
    fun resolveLocationName(context: Context, lat: Double, lon: Double): String? {
        return runCatching {
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() ?: return null
            addr.subLocality ?: addr.subAdminArea ?: addr.locality ?: addr.adminArea
        }.getOrNull()
    }
}
