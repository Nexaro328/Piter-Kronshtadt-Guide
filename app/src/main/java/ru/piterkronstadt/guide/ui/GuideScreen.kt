package ru.piterkronstadt.guide.ui

import android.location.Location
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.util.Locale
import ru.piterkronstadt.guide.R
import ru.piterkronstadt.guide.data.Place
import ru.piterkronstadt.guide.data.testPlaces

sealed interface LocationState {
    data object Idle : LocationState
    data object Loading : LocationState
    data object PermissionDenied : LocationState
    data object Disabled : LocationState
    data object Unavailable : LocationState
    data class Found(
        val latitude: Double,
        val longitude: Double,
        val accuracyMeters: Float?,
        val approximatePermission: Boolean,
    ) : LocationState
}

@Composable
fun GuideScreen(
    locationState: LocationState,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val colors = if (isSystemInDarkTheme()) {
        darkColorScheme(primary = Color(0xFF95D4E1))
    } else {
        lightColorScheme(primary = Color(0xFF006878), background = Color(0xFFF6FAFA))
    }
    MaterialTheme(colorScheme = colors) {
        Surface(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium)
                    LocationCard(locationState, onLocate, onOpenAppSettings, onOpenLocationSettings)
                    Text("Тестовые места", style = MaterialTheme.typography.titleLarge)
                    testPlaces.forEach { place -> PlaceCard(place, locationState as? LocationState.Found) }
                }
            }
        }
    }
}

@Composable
private fun LocationCard(
    state: LocationState,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val status = when (state) {
                LocationState.Idle -> "Определите своё положение, чтобы увидеть расстояния до мест."
                LocationState.Loading -> "Определяем местоположение…"
                LocationState.PermissionDenied -> "Нет доступа к геолокации. Его можно разрешить в настройках приложения."
                LocationState.Disabled -> "Геолокация отключена в настройках устройства."
                LocationState.Unavailable -> "Местоположение пока недоступно. Попробуйте ещё раз, при возможности на открытом воздухе."
                is LocationState.Found -> {
                    val latitude = number(state.latitude, if (state.approximatePermission) 2 else 5)
                    val longitude = number(state.longitude, if (state.approximatePermission) 2 else 5)
                    val label = if (state.approximatePermission) "Приблизительные координаты" else "Координаты"
                    val accuracy = state.accuracyMeters?.let { "\nТочность устройства около ${number(it, 0)} м" }.orEmpty()
                    "$label: $latitude / $longitude$accuracy"
                }
            }
            Text(
                status,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.bodyMedium,
            )
            if (state == LocationState.Loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Button(onClick = onLocate, enabled = state != LocationState.Loading) {
                Text(if (state is LocationState.Found) "Обновить местоположение" else "Моё местоположение")
            }
            when (state) {
                LocationState.PermissionDenied -> TextButton(onClick = onOpenAppSettings) { Text("Настройки приложения") }
                LocationState.Disabled -> TextButton(onClick = onOpenLocationSettings) { Text("Настройки геолокации") }
                else -> Unit
            }
        }
    }
}

@Composable
private fun PlaceCard(place: Place, fix: LocationState.Found?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(place.area, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            Text(place.name, style = MaterialTheme.typography.titleLarge)
            Text(place.address, style = MaterialTheme.typography.bodyMedium)
            Text(place.description, style = MaterialTheme.typography.bodyMedium)
            if (fix != null) {
                Text(distanceLabel(place, fix), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun distanceLabel(place: Place, fix: LocationState.Found): String {
    val results = FloatArray(1)
    Location.distanceBetween(fix.latitude, fix.longitude, place.latitude, place.longitude, results)
    val distanceMeters = results[0]
    val distance = when {
        fix.approximatePermission && distanceMeters < 1000 -> return "По прямой менее 1 км"
        fix.approximatePermission -> "${number(distanceMeters / 1000, 0)} км"
        distanceMeters < 1000 -> "${number(distanceMeters, 0)} м"
        else -> "${number(distanceMeters / 1000, 1)} км"
    }
    return "По прямой ≈ $distance"
}

private val russianLocale = Locale.forLanguageTag("ru-RU")

private fun number(value: Number, decimals: Int): String =
    String.format(russianLocale, "%.${decimals}f", value.toDouble())
