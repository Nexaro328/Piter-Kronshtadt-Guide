package ru.piterkronstadt.guide

import android.Manifest.permission.ACCESS_COARSE_LOCATION
import android.Manifest.permission.ACCESS_FINE_LOCATION
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.util.Log
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CancellationException
import ru.piterkronstadt.guide.data.CatalogRepository
import ru.piterkronstadt.guide.data.GuideCatalog
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.maplibre.android.MapLibre
import ru.piterkronstadt.guide.location.DeviceLocation
import ru.piterkronstadt.guide.ui.GuideMapView
import ru.piterkronstadt.guide.ui.GuideScreen
import ru.piterkronstadt.guide.ui.LocationState

class MainActivity : ComponentActivity() {
    private lateinit var mapView: GuideMapView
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
        val barStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = barStyle,
        )
        MapLibre.getInstance(this)
        mapView = GuideMapView(this).apply {
            onCreate(savedInstanceState?.getBundle("guide-map"))
            initialize()
        }
        setContent {
            var catalog by remember { mutableStateOf<GuideCatalog?>(null) }
            var catalogFailed by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                try {
                    catalog = CatalogRepository(applicationContext).load()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Log.e("NevskyCatalog", "Cannot open the local catalog", error)
                    catalogFailed = true
                }
            }
            val ready = catalog
            if (ready == null) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (catalogFailed) Text("Не удалось открыть каталог мест. Перезапустите приложение.")
                    else CircularProgressIndicator()
                }
            } else GuideScreen(
                mapView = mapView,
                catalog = ready,
                locationState = locationState,
                onLocate = ::requestLocation,
                onOpenAppSettings = {
                    startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
                },
                onOpenLocationSettings = { startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS)) },
            )
        }
    }

    override fun onStart() {
        super.onStart()
        mapView.onStart()
    }

    override fun onResume() {
        super.onResume()
        mapView.onResume()
    }

    override fun onPause() {
        mapView.onPause()
        super.onPause()
    }

    override fun onStop() {
        mapView.onStop()
        super.onStop()
        if (locationJob?.isActive == true) {
            locationJob?.cancel()
            locationState = LocationState.Idle
        }
    }

    override fun onDestroy() {
        mapView.release()
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val mapState = Bundle()
        mapView.onSaveInstanceState(mapState)
        outState.putBundle("guide-map", mapState)
    }

    @Suppress("DEPRECATION")
    override fun onLowMemory() {
        super.onLowMemory()
        mapView.onLowMemory()
    }

    private fun requestLocation() {
        if (canReadLocation()) {
            locate()
        } else if (locationState != LocationState.Loading) {
            locationState = LocationState.Loading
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
