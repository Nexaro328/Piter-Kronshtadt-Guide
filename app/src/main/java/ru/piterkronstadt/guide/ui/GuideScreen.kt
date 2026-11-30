package ru.piterkronstadt.guide.ui

import android.location.Location
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Collections
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ru.piterkronstadt.guide.R
import ru.piterkronstadt.guide.data.GuideArea
import ru.piterkronstadt.guide.data.GuideRoute
import ru.piterkronstadt.guide.data.MapPoint
import ru.piterkronstadt.guide.data.Place
import ru.piterkronstadt.guide.data.RouteClient
import ru.piterkronstadt.guide.data.RouteException
import ru.piterkronstadt.guide.data.TourPlanner
import ru.piterkronstadt.guide.data.TourPreferences
import ru.piterkronstadt.guide.data.TravelMode
import ru.piterkronstadt.guide.data.guidePlaces

private val Navy = Color(0xFF142B45)
private val RouteBlue = Color(0xFF245DA3)
private val Ink = Color(0xFF172B41)
private val Muted = Color(0xFF4D5E73)
private val Paper = Color(0xFFF8F5EF)
private val Card = Color(0xFFFFFDF8)
private val Sand = Color(0xFFEBD5AC)
private val Mist = Color(0xFFE6EDF5)
private val Rule = Color(0xFFD5DDE8)
private val White = Color.White
private val Theme = lightColorScheme(
    primary = RouteBlue,
    onPrimary = White,
    primaryContainer = Sand,
    onPrimaryContainer = Navy,
    background = Paper,
    onBackground = Ink,
    surface = Card,
    surfaceContainerLow = Paper,
    surfaceContainer = Card,
    surfaceContainerHigh = Paper,
    surfaceContainerHighest = Mist,
    surfaceTint = RouteBlue,
    onSurface = Ink,
    surfaceVariant = Mist,
    onSurfaceVariant = Muted,
    outline = Color(0xFF75859A),
    outlineVariant = Rule,
)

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
    ) : LocationState {
        val point get() = MapPoint(latitude, longitude)
    }
}

private data class RouteStart(val label: String, val point: MapPoint, val area: GuideArea? = null)

private data class GuidedTour(
    val title: String,
    val totalMinutes: Int,
    val visitAndPauseMinutes: Int,
    val preferences: TourPreferences,
)

private sealed interface RouteState {
    data object Idle : RouteState
    data object Loading : RouteState
    data class Ready(
        val route: GuideRoute,
        val origin: MapPoint,
        val tour: GuidedTour? = null,
    ) : RouteState
    data class Error(val message: String) : RouteState
}

@Composable
internal fun GuideScreen(
    mapView: GuideMapView,
    locationState: LocationState,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    var selectedPlaceId by rememberSaveable { mutableStateOf(guidePlaces.first().id) }
    var mode by rememberSaveable { mutableStateOf(TravelMode.WALKING) }
    var petersburgStops by rememberSaveable { mutableStateOf(ArrayList(cityTour(GuideArea.PETERSBURG))) }
    var kronstadtStops by rememberSaveable { mutableStateOf(ArrayList(cityTour(GuideArea.KRONSTADT))) }
    var useDeviceStart by remember { mutableStateOf(true) }
    var waitingForLocation by remember { mutableStateOf(false) }
    var pendingPreferences by remember { mutableStateOf<TourPreferences?>(null) }
    var lastPreferences by rememberSaveable { mutableStateOf(TourPreferences()) }
    var startOverride by remember { mutableStateOf<RouteStart?>(null) }
    var picking by remember { mutableStateOf(false) }
    var route by remember { mutableStateOf<RouteState>(RouteState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    var cameraRevision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val place = guidePlaces.firstOrNull { it.id == selectedPlaceId } ?: guidePlaces.first()
    val area = place.area
    val areaPlaces = guidePlaces.filter { it.area == area }
    val device = locationState as? LocationState.Found
    val start = if (useDeviceStart) {
        device?.let { RouteStart("Моё местоположение", it.point) }
    } else {
        startOverride
    }
    val readyRoute = route as? RouteState.Ready
    val originPoint = readyRoute?.origin ?: start?.point
    val stopIds = if (area == GuideArea.PETERSBURG) petersburgStops else kronstadtStops
    val itinerary = stopIds.mapNotNull { id -> areaPlaces.firstOrNull { it.id == id } }
    val stops = itinerary.filterNot { it.point == originPoint }
    var camera by remember { mutableStateOf<MapCamera>(MapCamera.Focus(area.center, area.zoom)) }
    var mapStatus by remember(mapView) { mutableStateOf(mapView.status) }

    fun clearRoute() {
        waitingForLocation = false
        pendingPreferences = null
        job?.cancel()
        job = null
        route = RouteState.Idle
    }

    fun goTo(point: MapPoint, zoom: Double) {
        camera = MapCamera.Focus(point, zoom, ++cameraRevision)
    }

    fun choosePlace(newPlace: Place) {
        if (newPlace.id == selectedPlaceId) return
        if (newPlace.area != area) clearRoute()
        selectedPlaceId = newPlace.id
    }

    fun setStops(ids: List<String>) {
        if (area == GuideArea.PETERSBURG) {
            petersburgStops = ArrayList(ids)
        } else {
            kronstadtStops = ArrayList(ids)
        }
    }

    fun changeStops(ids: List<String>) {
        clearRoute()
        setStops(ids)
    }

    fun chooseStart(origin: RouteStart) {
        clearRoute()
        useDeviceStart = false
        startOverride = origin
        picking = false
    }

    fun chooseDeviceStart() {
        clearRoute()
        useDeviceStart = true
        startOverride = null
        picking = false
    }

    fun buildRoute(origin: RouteStart, preferences: TourPreferences?) {
        if (mode == TravelMode.WALKING && origin.area != null && origin.area != area) {
            route = RouteState.Error("Для пешего маршрута выберите старт в том же городе.")
            return
        }
        val plan = preferences?.let { TourPlanner.suggest(area, origin.point, mode, it) }
        if (preferences != null && plan == null) {
            route = RouteState.Error("Подходящего маршрута на это время нет. Увеличьте время или выберите старт ближе.")
            return
        }
        val initialStops = (plan?.stops ?: itinerary).filterNot { it.point == origin.point }
        if (initialStops.isEmpty()) {
            route = RouteState.Error("Добавьте хотя бы одну остановку после старта.")
            return
        }
        val travelMode = mode
        route = RouteState.Loading
        job = scope.launch {
            try {
                var chosenStops = initialStops
                var points = listOf(origin.point) + chosenStops.map(Place::point)
                var result = RouteClient.load(points, travelMode)
                val summary = if (plan != null) {
                    var minutes = TourPlanner.totalMinutes(result.seconds, chosenStops, travelMode, preferences)
                    // One shorter retry accounts for detours that the local estimate could not see.
                    if (minutes > preferences.availableMinutes && chosenStops.size > 1) {
                        chosenStops = chosenStops.dropLast(1)
                        points = listOf(origin.point) + chosenStops.map(Place::point)
                        result = RouteClient.load(points, travelMode)
                        minutes = TourPlanner.totalMinutes(result.seconds, chosenStops, travelMode, preferences)
                    }
                    if (minutes > preferences.availableMinutes) {
                        route = RouteState.Error("По дорогам маршрут займёт около ${tourDuration(minutes)}. Увеличьте время или выберите старт ближе.")
                        return@launch
                    }
                    setStops(chosenStops.map(Place::id))
                    selectedPlaceId = chosenStops.first().id
                    GuidedTour(
                        plan.title, minutes,
                        TourPlanner.visitAndPauseMinutes(chosenStops, travelMode, preferences),
                        preferences,
                    )
                } else {
                    null
                }
                route = RouteState.Ready(result, origin.point, summary)
                camera = MapCamera.Fit(result.line + points, ++cameraRevision)
            } catch (error: RouteException) {
                route = RouteState.Error(error.message.orEmpty())
            }
        }
    }

    fun requestRoute(preferences: TourPreferences?) {
        clearRoute()
        if (useDeviceStart) {
            pendingPreferences = preferences
            waitingForLocation = true
            onLocate()
        } else {
            start?.let { buildRoute(it, preferences) }
        }
    }

    DisposableEffect(mapView) {
        mapView.onMapStatus = { mapStatus = it }
        onDispose {
            mapView.onMapStatus = {}
            mapView.onPlaceSelected = {}
            mapView.onStartSelected = {}
        }
    }
    LaunchedEffect(device) {
        if (device != null && !waitingForLocation && route != RouteState.Loading) {
            goTo(device.point, if (device.approximatePermission) 13.0 else 15.5)
        }
    }

    LaunchedEffect(locationState, waitingForLocation) {
        if (!waitingForLocation || locationState == LocationState.Loading) return@LaunchedEffect
        val preferences = pendingPreferences
        waitingForLocation = false
        pendingPreferences = null
        when (locationState) {
            is LocationState.Found -> buildRoute(RouteStart("Моё местоположение", locationState.point), preferences)
            LocationState.PermissionDenied -> route = RouteState.Error(
                "Разрешите геолокацию или выберите другой старт.",
            )
            LocationState.Disabled -> route = RouteState.Error(
                "Включите геолокацию или выберите другой старт.",
            )
            LocationState.Unavailable -> route = RouteState.Error(
                "Не удалось определить местоположение. Повторите попытку или выберите старт на карте.",
            )
            LocationState.Idle, LocationState.Loading -> Unit
        }
    }

    val map: @Composable (Modifier) -> Unit = { modifier ->
        MapPanel(
            modifier = modifier,
            mapView = mapView,
            content = MapContent(
                place.id, stops.map { it.id }.toSet(), originPoint, device?.point,
                readyRoute?.route?.line.orEmpty(), picking,
            ),
            camera = camera,
            status = mapStatus,
            area = area,
            locationState = locationState,
            onArea = { selectedArea ->
                if (selectedArea != area) {
                    choosePlace(guidePlaces.first { it.area == selectedArea })
                }
                goTo(selectedArea.center, selectedArea.zoom)
            },
            onPlace = { id -> guidePlaces.firstOrNull { it.id == id }?.let(::choosePlace) },
            onStart = { chooseStart(RouteStart("Точка на карте", it)) },
            onCancel = { picking = false },
            onLocate = onLocate,
            onOpenAppSettings = onOpenAppSettings,
            onOpenLocationSettings = onOpenLocationSettings,
        )
    }
    val panel: @Composable (Modifier) -> Unit = { modifier ->
        RoutePanel(
            modifier = modifier,
            place = place,
            areaPlaces = areaPlaces,
            stops = stops,
            hasStops = if (useDeviceStart) itinerary.isNotEmpty() else stops.isNotEmpty(),
            startPoint = originPoint,
            device = device,
            startLabel = if (useDeviceStart) "Моё местоположение" else start?.label,
            useDeviceStart = useDeviceStart,
            waitingForLocation = waitingForLocation,
            tourPreferences = lastPreferences,
            mode = mode,
            route = route,
            picking = picking,
            onPlace = { choosePlace(it); goTo(it.point, 15.0) },
            onStart = ::chooseStart,
            onAddStop = { changeStops(stopIds + it.id) },
            onRemoveStop = { changeStops(stopIds - it.id) },
            onMoveStop = { stop, neighbor ->
                val updated = ArrayList(stopIds)
                Collections.swap(updated, updated.indexOf(stop.id), updated.indexOf(neighbor.id))
                changeStops(updated)
            },
            onResetStops = { changeStops(cityTour(area)) },
            onDeviceStart = ::chooseDeviceStart,
            onPick = {
                clearRoute()
                picking = true
            },
            onMode = {
                if (it != mode) {
                    clearRoute()
                    mode = it
                }
            },
            onSuggest = {
                lastPreferences = it
                requestRoute(it)
            },
            onRoute = { requestRoute(readyRoute?.tour?.preferences) },
        )
    }

    MaterialTheme(colorScheme = Theme) {
        Surface(Modifier.fillMaxSize(), color = Paper) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                ),
            ) {
                GuideHeader()
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    if (maxWidth > maxHeight * 1.25f) {
                        Row(Modifier.fillMaxSize()) {
                            map(Modifier.weight(1.5f).fillMaxHeight())
                            panel(Modifier.weight(1f).fillMaxHeight())
                        }
                    } else {
                        val panelHeight = maxHeight * 0.55f
                        Column(Modifier.fillMaxSize()) {
                            map(Modifier.weight(1f).fillMaxWidth())
                            panel(Modifier.fillMaxWidth().heightIn(max = panelHeight))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuideHeader() {
    Row(
        Modifier.fillMaxWidth().background(Navy)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))
            .padding(horizontal = 18.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconShape = RoundedCornerShape(15.dp)
        Image(
            painterResource(R.drawable.nevsky_course_mark),
            contentDescription = null,
            modifier = Modifier.size(48.dp).clip(iconShape).border(1.dp, Color(0xFF6E859E), iconShape),
        )
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                stringResource(R.string.app_name),
                color = Card,
                style = MaterialTheme.typography.headlineSmall,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
            )
            Text("Петербург и Кронштадт", color = Color(0xFFD6E0EC), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun MapPanel(
    modifier: Modifier,
    mapView: GuideMapView,
    content: MapContent,
    camera: MapCamera,
    status: MapStatus,
    area: GuideArea,
    locationState: LocationState,
    onArea: (GuideArea) -> Unit,
    onPlace: (String) -> Unit,
    onStart: (MapPoint) -> Unit,
    onCancel: () -> Unit,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val mapShape = RoundedCornerShape(24.dp)
    Box(
        modifier.padding(horizontal = 12.dp, vertical = 9.dp)
            .clip(mapShape).background(Mist).border(1.dp, Rule, mapShape),
    ) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize(), update = { view ->
            view.onPlaceSelected = onPlace
            view.onStartSelected = onStart
            view.update(content, camera)
        })

        Row(
            Modifier.align(Alignment.TopStart).horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GuideArea.entries.forEach { option ->
                Choice(option.label, selected = option == area, floating = true, onClick = { onArea(option) })
            }
        }

        val notice = when {
            content.pickingStart -> "Нажмите на карту, чтобы выбрать старт" to ("Отмена" to onCancel)
            status == MapStatus.Unavailable -> "Подложка карты не загрузилась" to ("Повторить" to mapView::reload)
            status == MapStatus.Loading -> "Загрузка карты…" to null
            locationState == LocationState.PermissionDenied -> "Доступ к геолокации закрыт" to ("Настройки" to onOpenAppSettings)
            locationState == LocationState.Disabled -> "Геолокация отключена" to ("Настройки" to onOpenLocationSettings)
            locationState == LocationState.Unavailable -> "Местоположение пока недоступно" to null
            else -> null
        }
        if (notice != null) {
            Surface(
                modifier = Modifier.align(Alignment.TopCenter).padding(start = 14.dp, end = 14.dp, top = 65.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                color = White, shape = RoundedCornerShape(15.dp), shadowElevation = 4.dp,
            ) {
                Row(
                    Modifier.padding(start = 12.dp, end = if (notice.second == null) 12.dp else 2.dp).heightIn(min = 34.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(notice.first, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodySmall)
                    notice.second?.let { action -> TextButton(onClick = action.second) { Text(action.first) } }
                }
            }
        }

        Row(
            Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 31.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ZoomButton("−", "Отдалить карту") { mapView.zoomBy(-1.0) }
            ZoomButton("+", "Приблизить карту") { mapView.zoomBy(1.0) }
            val loadingLocation = locationState == LocationState.Loading
            Surface(
                onClick = onLocate, enabled = !loadingLocation, color = Sand, shadowElevation = 3.dp,
                shape = CircleShape,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Моё местоположение" },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (loadingLocation) {
                        CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp)
                    } else {
                        Canvas(Modifier.size(24.dp)) {
                            val radius = size.minDimension * .3f
                            val stroke = 1.8.dp.toPx()
                            drawCircle(RouteBlue, radius, style = Stroke(stroke))
                            drawCircle(RouteBlue, size.minDimension * .11f)
                            val axes = listOf(Offset(0f, 1f), Offset(0f, -1f), Offset(1f, 0f), Offset(-1f, 0f))
                            for (axis in axes) {
                                drawLine(RouteBlue, center + axis * radius, center + axis * (size.minDimension * .48f), stroke)
                            }
                        }
                    }
                }
            }
        }
        Attribution(Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun ZoomButton(symbol: String, label: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp).semantics { contentDescription = label },
        color = White,
        shape = CircleShape,
        shadowElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(symbol, color = RouteBlue, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun Attribution(modifier: Modifier) {
    val uri = LocalUriHandler.current
    Row(
        modifier.background(Card.copy(alpha = .95f), RoundedCornerShape(topEnd = 10.dp))
            .horizontalScroll(rememberScrollState()).padding(start = 8.dp),
    ) {
        Text(
            "OpenFreeMap · © OpenMapTiles",
            Modifier.clickable { uri.openUri("https://openfreemap.org/") }.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
        Text(
            "© OpenStreetMap",
            Modifier.clickable { uri.openUri("https://www.openstreetmap.org/copyright") }.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = Muted,
        )
    }
}

@Composable
private fun RoutePanel(
    modifier: Modifier,
    place: Place,
    areaPlaces: List<Place>,
    stops: List<Place>,
    hasStops: Boolean,
    startPoint: MapPoint?,
    device: LocationState.Found?,
    startLabel: String?,
    useDeviceStart: Boolean,
    waitingForLocation: Boolean,
    tourPreferences: TourPreferences,
    mode: TravelMode,
    route: RouteState,
    picking: Boolean,
    onPlace: (Place) -> Unit,
    onStart: (RouteStart) -> Unit,
    onAddStop: (Place) -> Unit,
    onRemoveStop: (Place) -> Unit,
    onMoveStop: (Place, Place) -> Unit,
    onResetStops: () -> Unit,
    onDeviceStart: () -> Unit,
    onPick: () -> Unit,
    onMode: (TravelMode) -> Unit,
    onSuggest: (TourPreferences) -> Unit,
    onRoute: () -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var editingStops by remember(place.area) { mutableStateOf(false) }
    var choosingTour by remember(place.area) { mutableStateOf(false) }
    if (choosingTour) {
        TourPreferencesDialog(
            initial = tourPreferences,
            areaLabel = place.area.label,
            modeLabel = mode.label,
            usesLocation = useDeviceStart,
            onDismiss = { choosingTour = false },
            onApply = {
                choosingTour = false
                onSuggest(it)
            },
        )
    }
    if (editingStops) {
        StopEditor(
            stops = stops,
            available = areaPlaces.filter { it.point != startPoint && it !in stops },
            onAdd = onAddStop,
            onRemove = onRemoveStop,
            onMove = onMoveStop,
            onReset = onResetStops,
            onDismiss = { editingStops = false },
        )
    }
    val uri = LocalUriHandler.current
    Column(
        modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp)
            .clip(RoundedCornerShape(24.dp)).background(Card)
            .border(1.dp, Rule, RoundedCornerShape(24.dp)).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            key(place.area) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (candidate in areaPlaces) {
                        Choice(candidate.shortName, selected = candidate.id == place.id, onClick = { onPlace(candidate) })
                    }
                }
            }
            Column(
                Modifier.fillMaxWidth().background(Paper, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(place.name, style = MaterialTheme.typography.headlineSmall.copy(fontSize = 22.sp),
                    fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold)
                if (place.address != place.name) {
                    Text(place.address, style = MaterialTheme.typography.bodyMedium, color = Muted)
                }
                Text(place.description, style = MaterialTheme.typography.bodySmall)
                if (device != null) Text(locationDetails(device, place), style = MaterialTheme.typography.labelSmall, color = Muted)
                if (place.point != startPoint && place !in stops) {
                    TextButton(onClick = { onAddStop(place) }) { Text("Добавить в маршрут") }
                }
            }
            HorizontalDivider(color = Rule)

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Маршрут", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                for (option in TravelMode.entries) Choice(option.label, selected = option == mode, onClick = { onMode(option) })
            }
            Box {
                Surface(
                    onClick = { menu = true }, shape = RoundedCornerShape(15.dp), color = White,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 47.dp), border = BorderStroke(1.dp, Rule),
                ) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Box(Modifier.size(9.dp).background(Color(0xFFB58343), CircleShape))
                        Column(Modifier.weight(1f)) {
                            Text("Старт", color = Muted, style = MaterialTheme.typography.labelSmall)
                            Text(startLabel ?: "Выбрать точку", fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium)
                        }
                        Text("Изменить", color = RouteBlue, style = MaterialTheme.typography.labelMedium)
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.heightIn(max = 310.dp)) {
                    DropdownMenuItem(
                        text = { Text("Моё местоположение") },
                        onClick = {
                            menu = false
                            onDeviceStart()
                        },
                    )
                    DropdownMenuItem(text = { Text("Выбрать на карте") }, onClick = { menu = false; onPick() })
                    val otherPlaces = guidePlaces.sortedBy { it.area != place.area }
                    for (item in otherPlaces) {
                        DropdownMenuItem(text = {
                            Column {
                                Text(item.name)
                                Text(item.area.label, color = Muted, style = MaterialTheme.typography.labelSmall)
                            }
                        }, onClick = { menu = false; onStart(item.asStart()) })
                    }
                }
            }

        }
        Surface(
            onClick = { editingStops = true },
            shape = RoundedCornerShape(15.dp),
            color = White,
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            border = BorderStroke(1.dp, Rule),
        ) {
            Row(
                Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Остановки (${stops.size})", color = Ink, fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium)
                    Text(
                        stops.joinToString(" → ") { it.shortName }.ifEmpty { "Добавьте места" },
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = Muted,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Text("Изменить", color = RouteBlue, style = MaterialTheme.typography.labelMedium)
            }
        }
        if (useDeviceStart) {
            Text("BRouter получит координаты старта и остановок.",
                color = Muted, style = MaterialTheme.typography.bodySmall)
        }
        val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        when (route) {
            is RouteState.Ready -> Column(
                status.fillMaxWidth().background(Mist, RoundedCornerShape(15.dp)).padding(start = 12.dp),
            ) {
                route.tour?.let { tour ->
                    Column(Modifier.padding(top = 9.dp, end = 12.dp)) {
                        Text(tour.title, color = Navy, style = MaterialTheme.typography.titleMedium)
                        Text("Всего ≈ ${tourDuration(tour.totalMinutes)} с осмотром и паузами",
                            color = Muted, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val travelMinutes = route.tour?.let { it.totalMinutes - it.visitAndPauseMinutes }
                    Text(routeSummary(route.route, travelMinutes), Modifier.weight(1f), color = RouteBlue,
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TextButton(onClick = { uri.openUri("https://brouter.de/brouter-web/") }) {
                        Text("BRouter", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            is RouteState.Error -> Text(route.message, status, color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall)
            else -> Unit
        }
        val label = if (waitingForLocation) "Определяем местоположение…" else when (route) {
            RouteState.Loading -> "Строим маршрут…"
            is RouteState.Ready -> "Перестроить маршрут"
            else -> "Построить маршрут"
        }
        val canRoute = startLabel != null && !picking && !waitingForLocation && route != RouteState.Loading
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(
                onClick = { choosingTour = true },
                enabled = canRoute,
                modifier = Modifier.heightIn(min = 49.dp),
                shape = RoundedCornerShape(15.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp),
            ) { Text("Подобрать") }
            Button(
                onClick = onRoute,
                enabled = hasStops && canRoute,
                modifier = status.weight(1f).heightIn(min = 49.dp),
                shape = RoundedCornerShape(15.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            ) { Text(label, fontWeight = FontWeight.SemiBold) }
        }
    }
}

@Composable
private fun StopEditor(
    stops: List<Place>,
    available: List<Place>,
    onAdd: (Place) -> Unit,
    onRemove: (Place) -> Unit,
    onMove: (Place, Place) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Остановки маршрута") },
        containerColor = Card,
        text = {
            Column(
                Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stops.isEmpty()) Text("Добавьте место из списка ниже.")
                stops.forEachIndexed { index, stop ->
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${index + 1}. ${stop.name}", Modifier.weight(1f), color = Ink)
                        IconButton(
                            onClick = { onMove(stop, stops[index - 1]) },
                            enabled = index > 0,
                            modifier = Modifier.semantics { contentDescription = "Поднять ${stop.name}" },
                        ) { Text("↑") }
                        IconButton(
                            onClick = { onMove(stop, stops[index + 1]) },
                            enabled = index < stops.lastIndex,
                            modifier = Modifier.semantics { contentDescription = "Опустить ${stop.name}" },
                        ) { Text("↓") }
                        IconButton(
                            onClick = { onRemove(stop) },
                            modifier = Modifier.semantics { contentDescription = "Убрать ${stop.name}" },
                        ) { Text("×") }
                    }
                }
                if (available.isNotEmpty()) {
                    HorizontalDivider(color = Rule)
                    for (place in available) {
                        TextButton(onClick = { onAdd(place) }) { Text("Добавить ${place.name}") }
                    }
                }
            }
        },
        dismissButton = { TextButton(onClick = onReset) { Text("Весь город") } },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Готово") } },
    )
}

private fun cityTour(area: GuideArea): List<String> = when (area) {
    GuideArea.PETERSBURG -> listOf("saint-isaacs-cathedral", "bronze-horseman", "palace-square", "kazan-cathedral")
    GuideArea.KRONSTADT -> listOf("kronstadt-gostiny-dvor", "kronstadt-petrovsky-park", "kronstadt-summer-garden", "naval-cathedral")
}

@Composable
private fun Choice(label: String, selected: Boolean, floating: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp).semantics { this.selected = selected },
        color = when {
            selected -> Sand
            floating -> Card
            else -> Paper
        },
        shape = CircleShape,
        border = BorderStroke(1.dp, if (selected) Color(0xFFC7A674) else Rule),
        shadowElevation = if (floating) 2.dp else 0.dp,
    ) {
        Box(Modifier.padding(horizontal = 11.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) Navy else Ink,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun Place.asStart() = RouteStart(name, point, area)

private fun routeSummary(route: GuideRoute, adjustedMinutes: Int? = null): String {
    val minutes = adjustedMinutes ?: (route.seconds / 60).roundToInt().coerceAtLeast(1)
    val time = tourDuration(minutes)
    val distance = if (route.meters < 1000) "${route.meters.roundToInt()} м" else "${number(route.meters / 1000, 1)} км"
    return "$distance  ·  ≈ $time"
}

private fun locationDetails(fix: LocationState.Found, place: Place): String {
    val distances = FloatArray(1)
    Location.distanceBetween(fix.latitude, fix.longitude, place.point.latitude, place.point.longitude, distances)
    val digits = if (fix.approximatePermission) 2 else 5
    val accuracy = fix.accuracyMeters?.let { " · ±${number(it.toDouble(), 0)} м" }.orEmpty()
    val meters = distances[0].toDouble()
    val distance = when {
        fix.approximatePermission && meters < 1000 -> "менее 1 км"
        fix.approximatePermission -> "${number(meters / 1000, 0)} км"
        meters < 1000 -> "${meters.roundToInt()} м"
        else -> "${number(meters / 1000, 1)} км"
    }
    return "${number(fix.latitude, digits)} / ${number(fix.longitude, digits)}$accuracy · по прямой $distance"
}

private val russianLocale = Locale.forLanguageTag("ru-RU")
private fun number(value: Double, decimals: Int) = String.format(russianLocale, "%.${decimals}f", value)
