package ru.piterkronstadt.guide.ui

import android.location.Location
import android.os.Bundle
import androidx.activity.compose.LocalActivity
import androidx.core.view.WindowCompat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.BottomSheetScaffold
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.core.content.edit
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.util.Collections
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import ru.piterkronstadt.guide.BuildConfig
import ru.piterkronstadt.guide.data.CatalogRepository
import ru.piterkronstadt.guide.data.CatalogTour
import ru.piterkronstadt.guide.data.DistrictCatalog
import ru.piterkronstadt.guide.data.GuideArea
import ru.piterkronstadt.guide.data.GuideCatalog
import ru.piterkronstadt.guide.data.GuideRoute
import ru.piterkronstadt.guide.data.MapPoint
import ru.piterkronstadt.guide.data.MeasuredTour
import ru.piterkronstadt.guide.data.Place
import ru.piterkronstadt.guide.data.PlaceFilters
import ru.piterkronstadt.guide.data.PlaceIndex
import ru.piterkronstadt.guide.data.RouteClient
import ru.piterkronstadt.guide.data.RouteException
import ru.piterkronstadt.guide.data.TourOption
import ru.piterkronstadt.guide.data.TourPlanner
import ru.piterkronstadt.guide.data.TourPreferences
import ru.piterkronstadt.guide.data.TravelMode
import ru.piterkronstadt.guide.data.TransitClient
import ru.piterkronstadt.guide.data.TransitJourney
import ru.piterkronstadt.guide.data.transitMapsUrl

private val Navy = Color(0xFF303C47)
private val RouteBlue = Color(0xFF455E74)
private val Ink = Color(0xFF2A343D)
private val Muted = Color(0xFF52606A)
private val Paper = Color(0xFFF5F3EF)
private val Card = Color(0xFFFCFAF7)
private val Sand = Color(0xFFE7DFD1)
private val Mist = Color(0xFFEAEFF1)
private val Rule = Color(0xFFDDDCD7)
private val White = Color.White
private val LightTheme = lightColorScheme(
    primary = RouteBlue,
    onPrimary = White,
    secondaryContainer = Mist,
    onSecondaryContainer = Navy,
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

private val DarkTheme = darkColorScheme(
    primary = Color(0xFFB9C9D8), onPrimary = Color(0xFF263744),
    secondaryContainer = Color(0xFF3B4955), onSecondaryContainer = Color(0xFFDDE7EF),
    primaryContainer = Color(0xFFD7C8B2), onPrimaryContainer = Color(0xFF352C23),
    background = Color(0xFF191E24), onBackground = Color(0xFFF3EEE7),
    surface = Color(0xFF242A31), onSurface = Color(0xFFF3EEE7),
    surfaceContainer = Color(0xFF2B323A), surfaceContainerLow = Color(0xFF20262D),
    surfaceVariant = Color(0xFF333D46), onSurfaceVariant = Color(0xFFCDD3D7),
    outline = Color(0xFF94A2B6), outlineVariant = Color(0xFF495059),
)

private val uiAccent: Color @Composable get() = MaterialTheme.colorScheme.primary
private val uiInk: Color @Composable get() = MaterialTheme.colorScheme.onSurface
private val uiMuted: Color @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val uiPaper: Color @Composable get() = MaterialTheme.colorScheme.background
private val uiCard: Color @Composable get() = MaterialTheme.colorScheme.surface
private val uiMist: Color @Composable get() = MaterialTheme.colorScheme.surfaceVariant
private val uiRule: Color @Composable get() = MaterialTheme.colorScheme.outlineVariant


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

private data class RouteEndpoint(val label: String, val point: MapPoint?) : java.io.Serializable
private val currentLocation = RouteEndpoint("Моё местоположение", null)
private enum class GuidePanel { PLACE, TRIP, WALK }
internal enum class EndpointField(val label: String) { FROM("Откуда"), TO("Куда") }

private data class TourSelection(
    val options: List<TourOption>,
    val selectedIndex: Int,
    val preferences: TourPreferences,
    val mode: TravelMode,
) {
    val selected get() = options[selectedIndex]
}

private sealed interface RouteState {
    data object Idle : RouteState
    data class Loading(val choosingTour: Boolean) : RouteState
    data class Ready(
        val route: GuideRoute,
        val origin: MapPoint,
        val tours: TourSelection? = null,
        val transit: TransitJourney? = null,
        val accessNotice: String? = null,
    ) : RouteState
    data class Error(
        val message: String,
        val transitUrl: String? = null,
        val offerMapStart: Boolean = false,
    ) : RouteState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GuideScreen(
    mapView: GuideMapView,
    catalog: GuideCatalog,
    locationState: LocationState,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val guidePlaces = catalog.places
    val oreshek = guidePlaces.firstOrNull { it.id == "osm-r1732012" }
    val appContext = LocalContext.current.applicationContext
    val repository = remember(appContext) { CatalogRepository(appContext) }
    val settings = remember(appContext) { appContext.getSharedPreferences("guide-ui", 0) }
    var tab by rememberSaveable { mutableStateOf(GuideTab.MAP) }
    var appearance by remember { mutableStateOf(
        GuideAppearance.entries.firstOrNull { it.name == settings.getString("appearance", null) } ?: GuideAppearance.SYSTEM,
    ) }
    var search by rememberSaveable { mutableStateOf("") }
    var panelMode by rememberSaveable { mutableStateOf(GuidePanel.PLACE) }
    val planner = panelMode != GuidePanel.PLACE
    val trip = panelMode == GuidePanel.TRIP
    var placeFilters by rememberSaveable { mutableStateOf(PlaceFilters()) }
    var showingPlaceFilters by remember { mutableStateOf(false) }
    var showingAppearance by rememberSaveable { mutableStateOf(false) }
    var basemap by remember { mutableStateOf(settings.getString("basemap", "system") ?: "system") }
    val favorites by remember(repository) { repository.favorites }.collectAsState(emptyList())
    val savedRoutes by remember(repository) { repository.savedRoutes }.collectAsState(emptyList())
    val sheet = rememberBottomSheetScaffoldState()
    val dark = appearance == GuideAppearance.DARK || (appearance == GuideAppearance.SYSTEM && isSystemInDarkTheme())
    val mapStyle = if (basemap == "system") (if (dark) "dark" else "positron") else basemap
    LaunchedEffect(mapStyle) { mapView.setBasemap(mapStyle) }
    val view = LocalView.current
    val host = LocalActivity.current
    SideEffect {
        host?.let { WindowCompat.getInsetsController(it.window, view).isAppearanceLightStatusBars = !dark }
    }
    var selectedPlaceId by rememberSaveable { mutableStateOf(guidePlaces.first().id) }
    var placeOpenedExplicitly by rememberSaveable { mutableStateOf(false) }
    var tourAreaId by rememberSaveable { mutableStateOf(guidePlaces.first().area.id) }
    var walkMode by rememberSaveable { mutableStateOf(TravelMode.WALKING) }
    var tripMode by rememberSaveable { mutableStateOf(TravelMode.WALKING) }
    val mode = if (trip) tripMode else walkMode
    var storedStops by rememberSaveable { mutableStateOf(Bundle()) }
    var tripStart by rememberSaveable { mutableStateOf(currentLocation) }
    var walkStart by rememberSaveable { mutableStateOf(currentLocation) }
    val start = if (trip) tripStart else walkStart
    val useDeviceStart = start.point == null
    var waitingForLocation by remember { mutableStateOf(false) }
    var pendingPreferences by remember { mutableStateOf<TourPreferences?>(null) }
    var lastPreferences by rememberSaveable { mutableStateOf(TourPreferences()) }
    var destination by rememberSaveable { mutableStateOf<RouteEndpoint?>(null) }
    var selectingEndpoint by rememberSaveable { mutableStateOf<EndpointField?>(null) }
    var pickingField by rememberSaveable { mutableStateOf<EndpointField?>(null) }
    val picking = pickingField != null
    var districtBorders by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val districts = remember(context, catalog) { DistrictCatalog(context.applicationContext, guidePlaces) }
    var route by remember { mutableStateOf<RouteState>(RouteState.Idle) }
    var job by remember { mutableStateOf<Job?>(null) }
    var cameraRevision by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val place = guidePlaces.firstOrNull { it.id == selectedPlaceId } ?: guidePlaces.first()
    val area = catalog.areas.firstOrNull { it.id == tourAreaId } ?: place.area
    val device = locationState as? LocationState.Found
    val placeIndex = remember(guidePlaces) { PlaceIndex(guidePlaces) }
    fun matches(query: String, filters: PlaceFilters): List<Place> =
        placeIndex.find(query, filters, device?.point).filter {
            filters.cityDistricts.isEmpty() || districts.districtOf(it)?.id in filters.cityDistricts
        }
    val visibleOnMap = remember(placeFilters, device?.point, placeIndex, districts) { matches("", placeFilters) }
    val searchResults = remember(search, placeFilters, device?.point, placeIndex, districts) { matches(search, placeFilters) }
    val areaPlaces = remember(area, placeFilters, visibleOnMap) {
        if (placeFilters.cityDistricts.isNotEmpty()) visibleOnMap else visibleOnMap.filter { it.area == area }
    }
    val readyRoute = route as? RouteState.Ready
    val originPoint = readyRoute?.origin ?: start.point ?: device?.point
    val destinationPoint = destination?.let { it.point ?: device?.point }
    val tourScope = if (placeFilters.cityDistricts.isEmpty()) area.id
        else "districts:" + placeFilters.cityDistricts.sorted().joinToString(",")
    val stopIds = storedStops.getStringArrayList(tourScope)
        ?: if (placeFilters.cityDistricts.isEmpty()) catalog.defaultStops(area)
        else ArrayList(TourPlanner.nearbyStops(areaPlaces, area.center, 4).map(Place::id))
    val placesById = remember(guidePlaces) { guidePlaces.associateBy(Place::id) }
    val itinerary = stopIds.mapNotNull(placesById::get)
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

    fun openPlace(target: Place, focus: Boolean = true) {
        clearRoute()
        selectedPlaceId = target.id
        placeOpenedExplicitly = true
        if (focus) goTo(target.point, 15.0)
        search = ""
        panelMode = GuidePanel.PLACE
        tab = GuideTab.MAP
        scope.launch { sheet.bottomSheetState.expand() }
    }

    fun openPanel(next: GuidePanel) {
        if (panelMode != next) clearRoute()
        tab = GuideTab.MAP
        search = ""
        panelMode = next
        scope.launch { sheet.bottomSheetState.expand() }
    }

    fun openPlanner() = openPanel(GuidePanel.WALK)

    fun setStops(ids: List<String>) {
        storedStops = Bundle(storedStops).apply { putStringArrayList(tourScope, ArrayList(ids)) }
    }

    fun changeStops(ids: List<String>) {
        if (panelMode == GuidePanel.WALK) clearRoute()
        setStops(ids)
    }

    fun setEndpoint(field: EndpointField, endpoint: RouteEndpoint) {
        clearRoute()
        when {
            field == EndpointField.TO -> destination = endpoint
            trip -> tripStart = endpoint
            else -> walkStart = endpoint
        }
        selectingEndpoint = null
        if (picking) scope.launch { sheet.bottomSheetState.expand() }
        pickingField = null
    }

    fun pickOnMap(field: EndpointField) {
        selectingEndpoint = null
        clearRoute()
        pickingField = field
        scope.launch { sheet.bottomSheetState.partialExpand() }
    }

    BackHandler(tab != GuideTab.MAP || search.isNotBlank() || planner || picking) {
        when {
            picking -> {
                pickingField = null
                scope.launch { sheet.bottomSheetState.expand() }
            }
            tab != GuideTab.MAP -> tab = GuideTab.MAP
            search.isNotBlank() -> search = ""
            else -> {
                clearRoute()
                panelMode = GuidePanel.PLACE
            }
        }
    }

    fun oreshekAccessNotice(points: List<MapPoint>): String? {
        val fortress = oreshek ?: return null
        if (fortress.point !in points) return null
        val ferry = "К крепости Орешек нужна отдельная переправа. Уточните её работу перед поездкой."
        return listOfNotNull(ferry, fortress.hours).joinToString(" ")
    }

    fun showTour(origin: MapPoint, selection: TourSelection) {
        val tour = selection.selected.tour
        setStops(tour.candidate.stops.map(Place::id))
        val points = listOf(origin) + tour.candidate.stops.map(Place::point)
        route = RouteState.Ready(tour.route, origin, selection, accessNotice = oreshekAccessNotice(points))
        camera = MapCamera.Fit(tour.route.line + points, ++cameraRevision)
    }

    fun buildTransit(origin: MapPoint, target: MapPoint) {
        if (origin == target) {
            route = RouteState.Error("Выберите пункт назначения, отличный от старта.")
            return
        }
        route = RouteState.Loading(choosingTour = false)
        job = scope.launch {
            try {
                val journey = TransitClient.load(BuildConfig.OTP_ENDPOINT, origin, target)
                route = RouteState.Ready(journey.route, origin, transit = journey)
                camera = MapCamera.Fit(journey.route.line + origin + target, ++cameraRevision)
            } catch (error: RouteException) {
                route = RouteState.Error(error.message.orEmpty(), transitMapsUrl(origin, target), offerMapStart = useDeviceStart)
            }
        }
    }

    fun buildRoute(origin: MapPoint, target: MapPoint?, preferences: TourPreferences?) {
        if (trip && (target == null || target == origin)) {
            route = RouteState.Error("Выберите пункт назначения, отличный от старта.")
            return
        }
        if (mode == TravelMode.TRANSIT && target != null) {
            buildTransit(origin, target)
            return
        }
        val travelMode = mode
        val candidates = preferences?.let {
            TourPlanner.suggest(area, catalog, origin, travelMode, it, areaPlaces, placeFilters.theme)
        }
        val manualStops = if (trip) listOfNotNull(target) else itinerary.map(Place::point).filterNot { it == origin }
        val manuallySelectedPoints = listOf(origin) + manualStops
        if (candidates?.isEmpty() == true || (preferences == null && manualStops.isEmpty())) {
            route = RouteState.Error(
                if (preferences != null) "Подходящего маршрута на это время нет. Увеличьте время или выберите старт ближе."
                else "Добавьте хотя бы одну остановку после старта.",
            )
            return
        }
        if (travelMode == TravelMode.DRIVING &&
            (origin == oreshek?.point || (preferences == null && oreshek?.point in manuallySelectedPoints))
        ) {
            route = RouteState.Error(
                "Крепость Орешек на острове. На машине можно доехать до пристани, дальше нужна переправа.",
            )
            return
        }
        route = RouteState.Loading(choosingTour = preferences != null)
        job = scope.launch {
            try {
                if (preferences == null || candidates == null) {
                    val result = RouteClient.load(appContext, manuallySelectedPoints, travelMode)
                    route = RouteState.Ready(result, origin, accessNotice = oreshekAccessNotice(manuallySelectedPoints))
                    camera = MapCamera.Fit(result.line + manuallySelectedPoints, ++cameraRevision)
                } else {
                    val measured = mutableListOf<MeasuredTour>()
                    var serviceError: RouteException? = null
                    for (candidate in candidates) {
                        val points = listOf(origin) + candidate.stops.map(Place::point)
                        if (travelMode == TravelMode.DRIVING && oreshek?.point in points) continue
                        val result = try {
                            RouteClient.load(appContext, points, travelMode)
                        } catch (error: RouteException) {
                            if (error.noRoute) continue
                            serviceError = error
                            break
                        }
                        val timing = TourPlanner.timing(result.seconds, candidate.stops, travelMode, preferences)
                        measured += MeasuredTour(candidate, result, timing)
                    }
                    val options = TourPlanner.options(measured, preferences)
                    if (options.isEmpty()) {
                        route = RouteState.Error(
                            serviceError?.message ?: "Подходящего маршрута по дорогам нет. Увеличьте время или выберите старт ближе.",
                        )
                    } else {
                        showTour(origin, TourSelection(options, 0, preferences, travelMode))
                    }
                }
            } catch (error: RouteException) {
                route = RouteState.Error(error.message.orEmpty(), offerMapStart = useDeviceStart)
            }
        }
    }


    fun requestRoute(preferences: TourPreferences?) {
        if (job?.isActive == true || waitingForLocation) return
        clearRoute()
        val needsLocation = useDeviceStart || (trip && destination?.let { it.point == null } == true)
        if (needsLocation) {
            pendingPreferences = preferences
            waitingForLocation = true
            onLocate()
        } else {
            start.point?.let { buildRoute(it, destination?.point.takeIf { trip }, preferences) }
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
        if (device != null && !waitingForLocation && route !is RouteState.Loading) {
            goTo(device.point, if (device.approximatePermission) 13.0 else 15.5)
        }
    }

    LaunchedEffect(locationState, waitingForLocation) {
        if (!waitingForLocation || locationState == LocationState.Loading) return@LaunchedEffect
        val preferences = pendingPreferences
        waitingForLocation = false
        pendingPreferences = null
        when (locationState) {
            is LocationState.Found -> buildRoute(
                start.point ?: locationState.point,
                destination?.let { it.point ?: locationState.point }.takeIf { trip },
                preferences,
            )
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

    fun openTour(tour: CatalogTour) {
        val target = placesById[tour.stopIds.firstOrNull()] ?: return
        clearRoute()
        placeFilters = PlaceFilters(areaId = target.area.id)
        tourAreaId = tour.areaId
        selectedPlaceId = target.id
        storedStops = Bundle(storedStops).apply { putStringArrayList(tour.areaId, ArrayList(tour.stopIds)) }
        goTo(target.point, 14.0)
        openPlanner()
    }

    fun applyFilters(next: PlaceFilters) {
        if (placeFilters == next) return
        placeFilters = next
        placeOpenedExplicitly = false
        if (panelMode == GuidePanel.WALK) clearRoute()
        val chosenArea = catalog.areas.firstOrNull { it.id == next.areaId }
        val regionArea = catalog.areas.firstOrNull { it.regionId == next.regionId }
        val nextArea = chosenArea ?: if (next.regionId == null || area.regionId == next.regionId) area else regionArea
        tourAreaId = nextArea?.id ?: tourAreaId
        if (tab == GuideTab.MAP) {
            val points = matches(search, next).map(Place::point).distinct()
            when {
                points.size > 1 -> camera = MapCamera.Fit(points, ++cameraRevision)
                points.size == 1 -> goTo(points.single(), 15.0)
                chosenArea != null -> goTo(chosenArea.center, chosenArea.zoom)
            }
        }
    }

    val areaNames = remember(catalog) { catalog.areas.associate { it.id to it.label } }
    val saved = savedRoutes.toSet()
    val onSaveTour: (CatalogTour) -> Unit = { tour ->
        scope.launch { repository.setSavedRoute(tour.id, tour.id !in saved) }
    }

    val map: @Composable (Modifier, Int) -> Unit = { modifier, bottomOcclusion ->
        MapPanel(
            modifier = modifier,
            mapView = mapView,
            content = MapContent(
                selectedPlaceId = place.id.takeIf { !planner },
                stops = if (panelMode == GuidePanel.WALK) stops else emptyList(),
                start = originPoint.takeIf { planner },
                device = device?.point,
                route = readyRoute?.route?.line.orEmpty(),
                pointPrompt = pickingField?.let {
                    if (it == EndpointField.TO) "Выберите пункт назначения на карте" else "Выберите старт на карте"
                },
                districtBoundaries = if (districtBorders) districts.districts.map { it.boundary } else emptyList(),
                places = visibleOnMap,
                transitLegs = readyRoute?.transit?.legs.orEmpty(),
                destination = destinationPoint.takeIf { trip },
            ),
            camera = camera,
            bottomOcclusion = bottomOcclusion,
            status = mapStatus,
            locationState = locationState,
            basemap = basemap,
            onBasemap = {
                basemap = it
                settings.edit { putString("basemap", it) }
            },
            showBoundaries = districtBorders,
            onBoundaries = { districtBorders = !districtBorders },
            onPlace = { id -> placesById[id]?.let { openPlace(it, focus = false) } },
            onStart = { point ->
                val field = pickingField
                if (field == null && !planner) openPlanner()
                setEndpoint(field ?: EndpointField.FROM, RouteEndpoint("Точка на карте", point))
            },
            onCancel = {
                pickingField = null
                scope.launch { sheet.bottomSheetState.expand() }
            },
            onLocate = onLocate,
            onOpenAppSettings = onOpenAppSettings,
            onOpenLocationSettings = onOpenLocationSettings,
        )
    }
    val panel: @Composable (Modifier, Boolean) -> Unit = { modifier, wideLayout ->
        RoutePanel(
            modifier = modifier,
            panelMode = panelMode,
            loadPhoto = sheet.bottomSheetState.currentValue == androidx.compose.material3.SheetValue.Expanded || wideLayout,
            onPlan = ::openPlanner,
            onPickArea = { showingPlaceFilters = true },
            favorite = place.id in favorites,
            onFavorite = { scope.launch { repository.setFavorite(place.id, place.id !in favorites) } },
            onRouteToPlace = {
                clearRoute()
                destination = RouteEndpoint(place.name, place.point)
                openPanel(GuidePanel.TRIP)
            },
            place = place.takeIf { placeOpenedExplicitly || it in visibleOnMap },
            areaPlaces = areaPlaces,
            area = area,
            districtScopeLabel = placeFilters.cityDistricts.takeIf { it.isNotEmpty() }?.let { ids ->
                districts.selected(ids).joinToString(", ") { it.name }
            },
            destinationLabel = destination?.label,
            onEndpoint = { selectingEndpoint = it },
            onSwap = {
                destination?.let { target ->
                    clearRoute()
                    destination = tripStart
                    tripStart = target
                }
            },
            canSwap = destination != null,
            stops = stops,
            hasStops = if (trip) destination != null else if (useDeviceStart) itinerary.isNotEmpty() else stops.isNotEmpty(),
            startPoint = if (planner) originPoint else walkStart.point ?: device?.point,
            device = device,
            startLabel = start.label,
            useDeviceStart = useDeviceStart,
            waitingForLocation = waitingForLocation,
            tourPreferences = lastPreferences,
            mode = mode,
            route = route,
            picking = picking,
            onAddStop = { if (it.id !in stopIds) changeStops(stopIds + it.id) },
            onRemoveStop = { changeStops(stopIds - it.id) },
            onMoveStop = { stop, neighbor ->
                val updated = ArrayList(stopIds)
                Collections.swap(updated, updated.indexOf(stop.id), updated.indexOf(neighbor.id))
                changeStops(updated)
            },
            onResetStops = {
                val ids = if (placeFilters.cityDistricts.isEmpty()) catalog.defaultStops(area)
                    else TourPlanner.nearbyStops(areaPlaces, originPoint ?: area.center, 4).map(Place::id)
                changeStops(ids)
            },
            onPick = { pickOnMap(EndpointField.FROM) },
            onMode = {
                if (it != mode) {
                    clearRoute()
                    if (trip) tripMode = it else walkMode = it
                }
            },
            onSuggest = {
                lastPreferences = it
                requestRoute(it)
            },
            onSelectTour = { index ->
                readyRoute?.tours?.let { showTour(readyRoute.origin, it.copy(selectedIndex = index)) }
            },
            onRoute = { requestRoute(readyRoute?.tours?.preferences) },
        )
    }

    MaterialTheme(colorScheme = if (dark) DarkTheme else LightTheme) {
        selectingEndpoint?.let { field ->
            EndpointPicker(
                field = field,
                searchPlaces = { placeIndex.find(it, PlaceFilters(), null) },
                onPlace = { setEndpoint(field, RouteEndpoint(it.name, it.point)) },
                onLocation = { setEndpoint(field, currentLocation) },
                onMap = { pickOnMap(field) },
                onDismiss = { selectingEndpoint = null },
            )
        }
        if (showingPlaceFilters) {
            CatalogFilterDialog(guidePlaces, catalog.areas, districts.districts, placeFilters, locationState, onLocate,
                onDismiss = { showingPlaceFilters = false },
                onApply = { next ->
                    showingPlaceFilters = false
                    applyFilters(next)
                })
        }
        if (showingAppearance) {
            AlertDialog(
                onDismissRequest = { showingAppearance = false },
                title = { Text("Оформление") },
                text = {
                    GuideSettings(appearance) {
                        appearance = it
                        settings.edit { putString("appearance", it.name) }
                    }
                },
                confirmButton = { TextButton(onClick = { showingAppearance = false }) { Text("Готово") } },
            )
        }
        Surface(Modifier.fillMaxSize(), color = uiPaper) {
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
                ),
            ) {
                if (tab == GuideTab.MAP || tab == GuideTab.PLACES) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        CatalogSearch(search, { search = it }, Modifier.weight(1f))
                        TextButton(onClick = { showingPlaceFilters = true }) {
                            Text(if (placeFilters.count == 0) "Фильтры" else "Фильтры · ${placeFilters.count}")
                        }
                        if (tab == GuideTab.MAP) {
                            IconButton(onClick = { showingAppearance = true }) {
                                Icon(Icons.Default.Settings, "Настройки оформления")
                            }
                        }
                    }
                    if (placeFilters.count > 0) {
                        ActivePlaceFilters(placeFilters, guidePlaces, catalog.areas, districts.districts, ::applyFilters)
                        val count = if (tab == GuideTab.MAP && search.isBlank()) visibleOnMap.size else searchResults.size
                        Text("Найдено мест: $count", Modifier.padding(start = 16.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.labelMedium)
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val panelHeight = (maxHeight * 0.58f).coerceAtLeast(180.dp)
                    if (tab == GuideTab.MAP) {
                        if (maxWidth > maxHeight * 1.25f) {
                            Row(Modifier.fillMaxSize()) {
                                map(Modifier.weight(1.5f).fillMaxHeight(), 0)
                                panel(Modifier.weight(1f).fillMaxHeight(), true)
                            }
                        } else {
                            var sheetHeight by remember { mutableIntStateOf(0) }
                            val peekInPixels = with(LocalDensity.current) { 78.dp.roundToPx() }
                            val expanded = sheet.bottomSheetState.currentValue == androidx.compose.material3.SheetValue.Expanded
                            val occlusion = if (expanded && !picking) (sheetHeight - peekInPixels).coerceAtLeast(0) else 0
                            BottomSheetScaffold(
                                scaffoldState = sheet,
                                sheetPeekHeight = 78.dp,
                                sheetTonalElevation = 0.dp,
                                sheetDragHandle = {
                                    Box(Modifier.padding(top = 8.dp, bottom = 5.dp).size(28.dp, 3.dp)
                                        .background(uiRule, CircleShape))
                                },
                                sheetContainerColor = uiCard,
                                sheetContent = {
                                    if (picking) Text("Выберите точку на карте", Modifier.padding(horizontal = 18.dp))
                                    else {
                                        val collapsed = sheet.bottomSheetState.currentValue ==
                                            androidx.compose.material3.SheetValue.PartiallyExpanded
                                        if (collapsed) {
                                            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    when {
                                                        trip -> "Маршрут к месту"
                                                        planner -> "План прогулки"
                                                        placeOpenedExplicitly || place in visibleOnMap -> place.name
                                                        else -> "Выберите место"
                                                    },
                                                    Modifier.weight(1f).clickable { scope.launch { sheet.bottomSheetState.expand() } }
                                                        .padding(vertical = 8.dp),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                                                )
                                                if (planner) {
                                                    TextButton(onClick = { scope.launch { sheet.bottomSheetState.expand() } }) {
                                                        Text("Открыть")
                                                    }
                                                } else {
                                                    TextButton(onClick = ::openPlanner) { Text("Прогулка") }
                                                }
                                            }
                                        }
                                        panel(Modifier.fillMaxWidth().heightIn(max = panelHeight)
                                            .onSizeChanged { sheetHeight = it.height }, false)
                                    }
                                },
                            ) {
                                map(Modifier.fillMaxSize().padding(bottom = 78.dp), occlusion)
                            }
                        }
                        if (search.isNotBlank()) {
                            Surface(Modifier.fillMaxSize(), color = uiPaper) {
                                PlacesPage(searchResults, "Места не найдены") { openPlace(it) }
                            }
                        }
                    } else Crossfade(tab, label = "Раздел приложения") { page ->
                        when (page) {
                            GuideTab.ROUTES -> RoutesPage(
                                catalog.tours, areaNames, saved, ::openTour, onSaveTour,
                                onPlan = ::openPlanner, onTrip = { openPanel(GuidePanel.TRIP) },
                            )
                            GuideTab.PLACES -> PlacesPage(searchResults, "Места не найдены") { openPlace(it) }
                            GuideTab.FAVORITES -> FavoritesPage(
                                favorites.mapNotNull(placesById::get),
                                catalog.tours.filter { it.id in saved }, areaNames, saved,
                                onPlace = { openPlace(it) }, onTour = ::openTour, onSave = onSaveTour,
                            )
                            GuideTab.MAP -> Unit
                        }
                    }
                }
                GuideNavigation(tab) {
                    tab = it
                    search = ""
                }
            }
        }
    }
}


@Composable
private fun MapPanel(
    modifier: Modifier,
    mapView: GuideMapView,
    content: MapContent,
    camera: MapCamera,
    bottomOcclusion: Int,
    status: MapStatus,
    locationState: LocationState,
    basemap: String,
    onBasemap: (String) -> Unit,
    showBoundaries: Boolean,
    onBoundaries: () -> Unit,
    onPlace: (String) -> Unit,
    onStart: (MapPoint) -> Unit,
    onCancel: () -> Unit,
    onLocate: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenLocationSettings: () -> Unit,
) {
    val mapShape = RoundedCornerShape(18.dp)
    Box(
        modifier.padding(horizontal = 6.dp)
            .clip(mapShape).background(uiMist),
    ) {
        AndroidView(factory = { mapView }, modifier = Modifier.fillMaxSize(), update = { view ->
            view.onPlaceSelected = onPlace
            view.onStartSelected = onStart
            view.update(content, camera, bottomOcclusion)
        })

        Row(
            Modifier.align(Alignment.TopStart).horizontalScroll(rememberScrollState())
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            var layerMenu by remember { mutableStateOf(false) }
            Box {
                Choice("Слои", selected = false, floating = true, onClick = { layerMenu = true })
                DropdownMenu(expanded = layerMenu, onDismissRequest = { layerMenu = false }) {
                    listOf(
                        "system" to "Карта как в системе",
                        "liberty" to "Подробная карта",
                        "positron" to "Светлая карта",
                        "dark" to "Тёмная карта",
                        "bright" to "Контрастная карта",
                    )
                        .forEach { (id, label) ->
                            DropdownMenuItem(text = { Text(if (id == basemap) "✓ $label" else label) },
                                onClick = { layerMenu = false; onBasemap(id) })
                        }
                    DropdownMenuItem(text = { Text(if (showBoundaries) "✓ Границы районов" else "Границы районов") },
                        onClick = { layerMenu = false; onBoundaries() })
                }
            }
        }

        val notice = when {
            content.pointPrompt != null -> content.pointPrompt to ("Отмена" to onCancel)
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
                color = uiCard, shape = RoundedCornerShape(15.dp), shadowElevation = 2.dp,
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
            val loadingLocation = locationState == LocationState.Loading
            Surface(
                onClick = onLocate, enabled = !loadingLocation, color = uiCard, shadowElevation = 2.dp,
                shape = CircleShape,
                modifier = Modifier.size(48.dp).semantics { contentDescription = "Моё местоположение" },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (loadingLocation) {
                        CircularProgressIndicator(Modifier.size(21.dp), strokeWidth = 2.dp)
                    } else {
                        val locationInk = uiAccent
                        Canvas(Modifier.size(24.dp)) {
                            val radius = size.minDimension * .3f
                            val stroke = 1.8.dp.toPx()
                            drawCircle(locationInk, radius, style = Stroke(stroke))
                            drawCircle(locationInk, size.minDimension * .11f)
                            val axes = listOf(Offset(0f, 1f), Offset(0f, -1f), Offset(1f, 0f), Offset(-1f, 0f))
                            for (axis in axes) {
                                drawLine(locationInk, center + axis * radius, center + axis * (size.minDimension * .48f), stroke)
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
private fun Attribution(modifier: Modifier) {
    val uri = LocalUriHandler.current
    Row(
        modifier.background(uiCard.copy(alpha = .95f), RoundedCornerShape(topEnd = 10.dp))
            .horizontalScroll(rememberScrollState()).padding(start = 8.dp),
    ) {
        Text(
            "OpenFreeMap · © OpenMapTiles",
            Modifier.clickable { uri.openUri("https://openfreemap.org/") }.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = uiMuted,
        )
        Text(
            "© OpenStreetMap",
            Modifier.clickable { uri.openUri("https://www.openstreetmap.org/copyright") }.padding(horizontal = 4.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = uiMuted,
        )
    }
}

@Composable
private fun RoutePanel(
    modifier: Modifier,
    panelMode: GuidePanel,
    loadPhoto: Boolean,
    onPlan: () -> Unit,
    onPickArea: () -> Unit,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onRouteToPlace: () -> Unit,
    place: Place?,
    areaPlaces: List<Place>,
    area: GuideArea,
    districtScopeLabel: String?,
    destinationLabel: String?,
    onEndpoint: (EndpointField) -> Unit,
    onSwap: () -> Unit,
    canSwap: Boolean,
    stops: List<Place>,
    hasStops: Boolean,
    startPoint: MapPoint?,
    device: LocationState.Found?,
    startLabel: String,
    useDeviceStart: Boolean,
    waitingForLocation: Boolean,
    tourPreferences: TourPreferences,
    mode: TravelMode,
    route: RouteState,
    picking: Boolean,
    onAddStop: (Place) -> Unit,
    onRemoveStop: (Place) -> Unit,
    onMoveStop: (Place, Place) -> Unit,
    onResetStops: () -> Unit,
    onPick: () -> Unit,
    onMode: (TravelMode) -> Unit,
    onSuggest: (TourPreferences) -> Unit,
    onSelectTour: (Int) -> Unit,
    onRoute: () -> Unit,
) {
    val planner = panelMode != GuidePanel.PLACE
    val trip = panelMode == GuidePanel.TRIP
    var editingStops by remember(area) { mutableStateOf(false) }
    var choosingTour by rememberSaveable(area.id) { mutableStateOf(false) }
    val ready = route as? RouteState.Ready
    val selection = ready?.tours
    val transit = ready?.transit
    val panelScroll = rememberScrollState()
    LaunchedEffect(panelMode, place?.id, selection?.options, transit) {
        panelScroll.scrollTo(0)
    }
    if (choosingTour && panelMode == GuidePanel.WALK) {
        TourPreferencesDialog(
            initial = tourPreferences,
            areaLabel = districtScopeLabel ?: area.label,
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
        modifier.background(uiCard).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(panelScroll),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) scrollContent@{
            if (planner && selection != null) TourOptionsPanel(selection, onSelectTour)
            if (planner && transit != null) TransitJourneyPanel(transit)
            if (!planner && place != null) {
                PlaceDetails(place, favorite, onFavorite, loadPhoto, device, startPoint, stops, onAddStop)
            } else if (!planner) {
                Text("Выберите место на карте или в поиске.", color = uiMuted,
                    style = MaterialTheme.typography.bodySmall)
            }
            if (!planner) return@scrollContent
            Text(if (trip) "Маршрут к месту" else "План прогулки", style = MaterialTheme.typography.titleLarge)
            if (!trip) {
                TextButton(onClick = onPickArea) { Text(districtScopeLabel ?: area.label) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    EndpointButton(EndpointField.FROM, startLabel, onEndpoint)
                    if (trip) EndpointButton(EndpointField.TO, destinationLabel ?: "Выбрать место", onEndpoint)
                }
                if (trip) IconButton(onClick = onSwap, enabled = canSwap) {
                    Text("⇅", Modifier.semantics { contentDescription = "Поменять точки местами" },
                        style = MaterialTheme.typography.titleLarge)
                }
            }
            TravelModeButtons(mode, trip, onMode)
            if (!trip) Surface(
                onClick = { editingStops = true },
                shape = RoundedCornerShape(15.dp),
                color = uiCard,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                border = BorderStroke(1.dp, uiRule),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Остановки (" + stops.size + ")", color = uiInk, fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium)
                        Text(
                            stops.mapIndexed { index, stop -> (index + 1).toString() + ". " + stop.shortName }
                                .joinToString(" · ").ifEmpty { "Добавьте места" },
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = uiMuted,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                    Text("Изменить", color = uiAccent, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        if (!planner) {
            if (place != null) {
                Button(onClick = onRouteToPlace, modifier = Modifier.fillMaxWidth()) { Text("Маршрут сюда") }
            } else {
                TextButton(onClick = onPlan) { Text("Спланировать прогулку") }
            }
            return@Column
        }
        val status = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
        when (route) {
            is RouteState.Ready -> Row(
                status.fillMaxWidth().background(uiMist, RoundedCornerShape(15.dp)).padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val tour = route.tours?.selected
                val summary = if (tour == null) routeSummary(route.route)
                    else "Всего ≈ ${tourDuration(tour.timing.total)} · ${routeDistance(route.route)}"
                Text(summary, Modifier.weight(1f), color = uiAccent,
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (route.transit == null) {
                    if (route.route.offline) {
                        Text("Офлайн", Modifier.padding(horizontal = 12.dp, vertical = 16.dp), style = MaterialTheme.typography.labelSmall)
                    } else {
                        TextButton(onClick = { uri.openUri("https://brouter.de/brouter-web/") }) {
                            Text("BRouter", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }

            is RouteState.Error -> Column(status) {
                Text(route.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                if (route.offerMapStart) {
                    TextButton(onClick = onPick) { Text("Выбрать старт на карте") }
                }
                route.transitUrl?.let { url ->
                    TextButton(onClick = { uri.openUri(url) }) { Text("Открыть в Яндекс Картах") }
                }
            }
            else -> Unit
        }
        if (route is RouteState.Ready) {
            route.accessNotice?.let { Text(it, color = uiMuted, style = MaterialTheme.typography.bodySmall) }
            val startGap = route.route.startGapMeters
            val showLocationGap = useDeviceStart && startGap > 150
            if (showLocationGap) {
                Text(
                    "От метки GPS до начала маршрута $startGap м. Этот участок не рассчитан.",
                    color = uiMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
                TextButton(onClick = onPick) { Text("Выбрать старт на карте") }
            }
            val gap = route.route.offRoadMeters
            if (gap > 150 && (!showLocationGap || gap > startGap)) {
                Text(
                    "Между точкой и ближайшим участком маршрута до $gap м. Этот участок не рассчитан.",
                    color = uiMuted,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (waitingForLocation || route is RouteState.Loading) {
            androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        val label = if (waitingForLocation) "Определяем местоположение…" else when (route) {
            is RouteState.Loading -> if (route.choosingTour) "Сравниваем маршруты…" else "Строим маршрут…"
            is RouteState.Ready -> "Перестроить маршрут"
            else -> if (trip) "Построить маршрут" else "Построить прогулку"
        }
        val canRoute = !picking && !waitingForLocation && route !is RouteState.Loading
        if (!trip) {
            OutlinedButton(
                onClick = { choosingTour = true },
                enabled = canRoute,
                modifier = Modifier.fillMaxWidth().heightIn(min = 49.dp),
                shape = RoundedCornerShape(15.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Параметры прогулки", style = MaterialTheme.typography.labelLarge)
                    Text(
                        "${tourPreferences.weather.label} · Участники: ${tourPreferences.groupSize} · ${tourDuration(tourPreferences.availableMinutes)}",
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        }
        Button(
            onClick = onRoute,
            enabled = hasStops && canRoute,
            modifier = status.fillMaxWidth().heightIn(min = 49.dp),
            shape = RoundedCornerShape(15.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) { Text(label, fontWeight = FontWeight.SemiBold) }
    }
}

@Composable
private fun PlaceDetails(
    place: Place,
    favorite: Boolean,
    onFavorite: () -> Unit,
    loadPhoto: Boolean,
    device: LocationState.Found?,
    startPoint: MapPoint?,
    stops: List<Place>,
    onAddStop: (Place) -> Unit,
) {
    val uri = LocalUriHandler.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(place.name, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold)
        IconButton(onClick = onFavorite) {
            Icon(if (favorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                if (favorite) "Убрать из избранного" else "Добавить в избранное")
        }
    }
    Text(place.category + " · ≈ " + tourDuration(place.visitMinutes) + " на осмотр",
        color = uiMuted, style = MaterialTheme.typography.bodyMedium)
    if (place.address != place.name) Text(place.address, style = MaterialTheme.typography.bodyMedium)
    if (loadPhoto) CatalogPhoto(place.photoUrl, place.name)
    Text(place.description, style = MaterialTheme.typography.bodyMedium)
    place.hours?.let { Text("Часы работы · $it", style = MaterialTheme.typography.bodySmall) }
    place.price?.let { Text("Стоимость · $it", style = MaterialTheme.typography.bodySmall) }
    var details by remember(place.id) { mutableStateOf(false) }
    TextButton(onClick = { details = !details }) { Text(if (details) "Скрыть подробности" else "Подробности") }
    if (details) {
        Text(listOfNotNull(place.region, place.area.label.takeIf { it != place.region }, place.district)
            .joinToString(" · "), color = uiMuted, style = MaterialTheme.typography.bodySmall)
        if (device != null) Text(locationDetails(device, place), style = MaterialTheme.typography.bodySmall)
        if (place.point != startPoint) {
            TextButton(enabled = place !in stops, onClick = { onAddStop(place) }) {
                Text(if (place in stops) "В прогулке" else "Добавить в прогулку")
            }
        }
        TextButton(onClick = {
            uri.openUri("https://yandex.ru/maps/?rtext=~" + place.point.latitude + "," + place.point.longitude + "&mode=routes")
        }) { Text("Открыть в навигаторе") }
        place.photoUrl?.let { url -> TextButton(onClick = { uri.openUri(url) }) { Text("Фото и лицензия") } }
        TextButton(onClick = { uri.openUri(place.officialSource ?: place.source) }) { Text("Источник") }
    }
}

@Composable
private fun TourOptionsPanel(selection: TourSelection, onSelect: (Int) -> Unit) {
    var expanded by remember(selection.options) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Варианты прогулки · " + selection.options.size, style = MaterialTheme.typography.titleMedium)
        selection.options.forEachIndexed { index, option ->
            val chosen = index == selection.selectedIndex
            val stops = option.tour.candidate.stops
            val timing = option.timing
            Surface(
                onClick = {
                    expanded = !chosen || !expanded
                    if (!chosen) onSelect(index)
                },
                modifier = Modifier.fillMaxWidth().semantics { selected = chosen },
                color = if (chosen) MaterialTheme.colorScheme.primaryContainer else uiCard,
                contentColor = if (chosen) MaterialTheme.colorScheme.onPrimaryContainer else uiInk,
                shape = RoundedCornerShape(13.dp),
                border = BorderStroke(1.dp, uiRule),
            ) {
                Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(option.kinds.joinToString(" · ") { it.label }.ifEmpty { option.tour.candidate.title },
                        style = MaterialTheme.typography.labelLarge)
                    Text(tourDuration(timing.total) + " · " + routeDistance(option.tour.route) + " · остановок: " + stops.size,
                        style = MaterialTheme.typography.bodyMedium)
                    if (chosen && expanded) {
                        if (option.kinds.isNotEmpty()) Text(option.tour.candidate.title, style = MaterialTheme.typography.bodyMedium)
                        Text(selection.mode.label + " · В пути " + tourDuration(timing.movement) + " · Осмотр " +
                            tourDuration(timing.visits) + if (timing.pauses > 0) " · Паузы " + tourDuration(timing.pauses) else "",
                            style = MaterialTheme.typography.bodySmall)
                        stops.forEachIndexed { number, stop ->
                            Text((number + 1).toString() + ". " + stop.name, style = MaterialTheme.typography.bodySmall)
                        }
                        val benefits = option.kinds.joinToString(" ") { it.benefit }.ifEmpty {
                            if (stops.all(Place::covered)) "Остановки в крытых местах."
                            else "Другой набор остановок в пределах выбранного времени."
                        }
                        Text(benefits, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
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
    val currentStops by rememberUpdatedState(stops)
    val move by rememberUpdatedState(onMove)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Остановки маршрута") },
        containerColor = uiCard,
        text = {
            Column(
                Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (stops.isEmpty()) Text("Добавьте место из списка ниже.")
                stops.forEachIndexed { index, stop -> key(stop.id) {
                    var rowHeight by remember { mutableIntStateOf(1) }
                    Row(
                        Modifier.fillMaxWidth().onSizeChanged { rowHeight = it.height.coerceAtLeast(1) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("☰", Modifier.padding(end = 8.dp).semantics { contentDescription = "Перетащить ${stop.name}" }
                            .pointerInput(stop.id) {
                                var delta = 0f
                                detectDragGesturesAfterLongPress(onDragStart = { delta = 0f }) { change, amount ->
                                    change.consume()
                                    delta += amount.y
                                    if (kotlin.math.abs(delta) >= rowHeight) {
                                        val offset = if (delta > 0) 1 else -1
                                        val neighbor = currentStops.getOrNull(currentStops.indexOf(stop) + offset)
                                        if (neighbor != null && neighbor != stop) move(stop, neighbor)
                                        delta = 0f
                                    }
                                }
                            })
                        Text("${index + 1}. ${stop.name}", Modifier.weight(1f), color = uiInk)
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
                } }
                if (available.isNotEmpty()) {
                    HorizontalDivider(color = uiRule)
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

@Composable
private fun Choice(label: String, selected: Boolean, floating: Boolean = false, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp).semantics { this.selected = selected },
        color = when {
            selected -> MaterialTheme.colorScheme.primaryContainer
            floating -> uiCard
            else -> uiPaper
        },
        shape = CircleShape,
        border = if (floating) null else BorderStroke(1.dp, uiRule),
        shadowElevation = if (floating) 2.dp else 0.dp,
    ) {
        Box(Modifier.padding(horizontal = 11.dp, vertical = 6.dp), contentAlignment = Alignment.Center) {
            Text(label, color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else uiInk,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

private fun routeSummary(route: GuideRoute): String {
    val minutes = (route.seconds / 60).roundToInt().coerceAtLeast(1)
    val time = tourDuration(minutes)
    return "${routeDistance(route)}  ·  ≈ $time"
}

private fun routeDistance(route: GuideRoute) =
    if (route.meters < 1000) "${route.meters.roundToInt()} м" else "${number(route.meters / 1000, 1)} км"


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
