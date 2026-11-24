package ru.piterkronstadt.guide.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.withTimeoutOrNull

class DeviceLocation(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)
    private val executor = ContextCompat.getMainExecutor(context)

    fun isEnabled(): Boolean = manager?.let(LocationManagerCompat::isLocationEnabled) == true

    // The caller checks the runtime permission. Android can still revoke it during the request.
    @SuppressLint("MissingPermission")
    suspend fun current(preferPrecise: Boolean): Location? {
        val manager = manager ?: return null
        val candidates = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            if (preferPrecise) add(LocationManager.GPS_PROVIDER)
        }
        val providers = candidates.filter { it in manager.allProviders && manager.isProviderEnabled(it) }
        if (providers.isEmpty()) return null

        val results = Channel<Location?>(providers.size)
        val requests = mutableListOf<CancellationSignal>()
        var best: Location? = null
        try {
            for (provider in providers) {
                val signal = CancellationSignal()
                try {
                    LocationManagerCompat.getCurrentLocation(manager, provider, signal, executor) {
                        results.trySend(it)
                    }
                    requests.add(signal)
                } catch (_: IllegalArgumentException) {
                    // The provider may have gone away after listing enabled providers.
                    results.trySend(null)
                }
            }

            return withTimeoutOrNull(15_000) {
                repeat(providers.size) {
                    val fix = results.receive() ?: return@repeat
                    if (fix.estimatedError() < (best?.estimatedError() ?: Float.MAX_VALUE) || best == null) {
                        best = fix
                    }
                    if (!preferPrecise || fix.estimatedError() <= 50f) return@withTimeoutOrNull fix
                }
                best
            } ?: best
        } finally {
            requests.forEach { it.cancel() }
            results.cancel()
        }
    }

    private fun Location.estimatedError(): Float = if (hasAccuracy()) accuracy else Float.MAX_VALUE
}
