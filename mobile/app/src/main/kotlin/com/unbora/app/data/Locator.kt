package com.unbora.app.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.unbora.core.Point
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull

/** Localização aproximada, lida uma vez por toque. Não é gravada. */
class Locator(private val context: Context) {
    fun allowed(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    suspend fun find(): Point? {
        if (!allowed()) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null
        val provider = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }.firstOrNull { it in manager.allProviders && manager.isProviderEnabled(it) } ?: return null
        val fresh = withTimeoutOrNull(12_000) {
            suspendCancellableCoroutine<Location?> { next ->
                val signal = CancellationSignal()
                next.invokeOnCancellation { signal.cancel() }
                LocationManagerCompat.getCurrentLocation(manager, provider, signal, ContextCompat.getMainExecutor(context)) {
                    if (next.isActive) next.resume(it)
                }
            }
        }
        return (fresh ?: manager.getLastKnownLocation(provider))?.let { Point(it.latitude, it.longitude) }
    }
}
