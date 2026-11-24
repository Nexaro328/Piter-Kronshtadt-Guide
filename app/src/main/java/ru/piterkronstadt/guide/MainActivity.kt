package ru.piterkronstadt.guide

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ru.piterkronstadt.guide.location.DeviceLocation
import ru.piterkronstadt.guide.ui.GuideScreen
import ru.piterkronstadt.guide.ui.LocationState

class MainActivity : ComponentActivity() {
    private val deviceLocation by lazy { DeviceLocation(this) }
    private var locationState by mutableStateOf<LocationState>(LocationState.Idle)
    private var locationJob: Job? = null

    private val locationPermission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (canReadLocation()) locate() else locationState = LocationState.PermissionDenied
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            GuideScreen(
                locationState = locationState,
                onLocate = ::requestLocation,
                onOpenAppSettings = {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                },
                onOpenLocationSettings = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            )
        }
    }

    override fun onStop() {
        super.onStop()
        locationJob?.cancel()
        if (locationState == LocationState.Loading) locationState = LocationState.Idle
    }

    private fun requestLocation() {
        if (canReadLocation()) {
            locate()
        } else {
            locationPermission.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
        }
    }

    private fun locate() {
        if (locationJob?.isActive == true) return
        if (!deviceLocation.isEnabled()) {
            locationState = LocationState.Disabled
            return
        }

        val precise = hasPermission(ACCESS_FINE_LOCATION)
        locationState = LocationState.Loading
        locationJob = lifecycleScope.launch {
            locationState = try {
                deviceLocation.current(precise)?.toState(precise) ?: LocationState.Unavailable
            } catch (_: SecurityException) {
                LocationState.PermissionDenied
            }
        }
    }

    private fun canReadLocation() = hasPermission(ACCESS_FINE_LOCATION) || hasPermission(ACCESS_COARSE_LOCATION)

    private fun hasPermission(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun Location.toState(precise: Boolean) = LocationState.Found(
        latitude = latitude,
        longitude = longitude,
        accuracyMeters = accuracy.takeIf { hasAccuracy() },
        approximatePermission = !precise,
    )
}
