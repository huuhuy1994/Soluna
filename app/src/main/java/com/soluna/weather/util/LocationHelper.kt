package com.soluna.weather.util

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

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

    /**
     * Vị trí vừa biết (dưới 10 phút) thì dùng luôn; nếu không thì chủ động xin một lần định vị mới.
     * Máy vừa khởi động hoặc vừa bật GPS thường chưa có "vị trí gần nhất", nên chỉ đọc bộ nhớ là không đủ.
     */
    @SuppressLint("MissingPermission")
    suspend fun awaitCurrentLocation(context: Context, timeoutMs: Long = 12_000L): Location? {
        if (!hasLocationPermission(context)) return null
        val lastKnown = getBestKnownLocation(context)
        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time < 10 * 60 * 1000L) return lastKnown
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return lastKnown
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
            ?: return lastKnown

        val fresh = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine<Location?> { cont ->
                val signal = CancellationSignal()
                cont.invokeOnCancellation { signal.cancel() }
                runCatching {
                    LocationManagerCompat.getCurrentLocation(
                        lm, provider, signal, ContextCompat.getMainExecutor(context)
                    ) { location -> if (cont.isActive) cont.resume(location) }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
        return fresh ?: lastKnown
    }

    /** Gọi mạng đồng bộ, chỉ dùng ngoài luồng giao diện. */
    @Suppress("DEPRECATION")
    fun resolveLocationName(context: Context, lat: Double, lon: Double): String? {
        return runCatching {
            val geocoder = Geocoder(context, Locale("vi", "VN"))
            val addr = geocoder.getFromLocation(lat, lon, 1)?.firstOrNull() ?: return null
            addr.subLocality ?: addr.subAdminArea ?: addr.locality ?: addr.adminArea
        }.getOrNull()
    }
}
