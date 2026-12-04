package ru.piterkronstadt.guide.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.RectF
import androidx.core.view.doOnLayout
import kotlin.math.roundToInt
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapLibreMapOptions
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.SymbolLayer
import org.maplibre.android.style.sources.GeoJsonOptions
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property.LINE_CAP_ROUND
import org.maplibre.android.style.layers.Property.LINE_JOIN_ROUND
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point
import ru.piterkronstadt.guide.data.MapPoint
import ru.piterkronstadt.guide.data.Place
import ru.piterkronstadt.guide.data.TransitKind
import ru.piterkronstadt.guide.data.TransitLeg

internal enum class MapStatus { Loading, Ready, Unavailable }

internal data class MapContent(
    val selectedPlaceId: String?,
    val stops: List<Place>,
    val start: MapPoint?,
    val device: MapPoint?,
    val route: List<MapPoint>,
    val pointPrompt: String?,
    val districtBoundaries: List<Feature> = emptyList(),
    val places: List<Place>,
    val transitLegs: List<TransitLeg> = emptyList(),
    val destination: MapPoint? = null,
)

internal sealed interface MapCamera {
    data class Focus(val point: MapPoint, val zoom: Double, val action: Int = 0) : MapCamera
    data class Fit(val points: List<MapPoint>, val action: Int) : MapCamera
}

internal class GuideMapView(context: Context) : MapView(
    context,
    MapLibreMapOptions.createFromAttributes(context)
        .textureMode(true)
        .attributionEnabled(false)
        .logoEnabled(false),
) {
    var onPlaceSelected: (String) -> Unit = {}
    var onStartSelected: (MapPoint) -> Unit = {}
    var onMapStatus: (MapStatus) -> Unit = {}
    var status = MapStatus.Loading
        private set

    private fun reportStatus(newStatus: MapStatus) {
        status = newStatus
        onMapStatus(newStatus)
    }

    private var map: MapLibreMap? = null
    private var currentStyle: Style? = null
    private var content: MapContent? = null
    private var camera: MapCamera? = null
    private var cameraApplied = false
    private var bottomOcclusion = 0
    private var styleAttempt = 0
    private var styleName = "positron"
    private val stopLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }

    fun initialize() {
        addOnDidFailLoadingMapListener {
            val active = map ?: return@addOnDidFailLoadingMapListener
            if (currentStyle == null && status == MapStatus.Loading) showFallback(active)
        }
        getMapAsync { active ->
            map = active
            active.uiSettings.isRotateGesturesEnabled = false
            active.uiSettings.isTiltGesturesEnabled = false
            active.setMaxZoomPreference(19.0)
            active.addOnCameraMoveListener { postInvalidateOnAnimation() }
            active.addOnCameraIdleListener { postInvalidateOnAnimation() }
            active.addOnMapClickListener { position -> onTap(active, position) }
            active.addOnMapLongClickListener { position ->
                onStartSelected(MapPoint(position.latitude, position.longitude))
                true
            }
            reload()
            applyCamera()
        }
    }

    fun zoomBy(delta: Double) {
        val active = map ?: return
        val zoom = (active.cameraPosition.zoom + delta).coerceIn(0.0, 19.0)
        active.animateCamera(CameraUpdateFactory.zoomTo(zoom), 250)
    }

    fun setBasemap(style: String) {
        if (styleName == style) return
        styleName = style
        if (map != null) reload()
    }

    fun reload() {
        val active = map ?: return
        val attempt = ++styleAttempt
        currentStyle = null
        postInvalidateOnAnimation()
        reportStatus(MapStatus.Loading)
        active.setStyle(Style.Builder().fromUri("https://tiles.openfreemap.org/styles/$styleName")) { style ->
            if (attempt == styleAttempt) {
                installLayers(style)
                reportStatus(MapStatus.Ready)
            }
        }
        postDelayed({
            if (attempt == styleAttempt && currentStyle == null) showFallback(active)
        }, 15_000)
    }

    private fun showFallback(active: MapLibreMap) {
        if (status != MapStatus.Loading) return
        val attempt = ++styleAttempt
        reportStatus(MapStatus.Unavailable)
        active.setStyle(Style.Builder().fromJson(fallbackStyle())) { style ->
            if (attempt == styleAttempt) installLayers(style)
        }
    }

    fun update(content: MapContent, camera: MapCamera, bottomOcclusion: Int) {
        if (this.content != content) {
            val previous = this.content
            this.content = content
            renderContent(previous)
        }
        val shouldMove = this.camera != camera || (this.bottomOcclusion != bottomOcclusion && camera is MapCamera.Fit)
        this.camera = camera
        this.bottomOcclusion = bottomOcclusion
        if (shouldMove) applyCamera()
    }

    private fun applyCamera() {
        val active = map ?: return
        doOnLayout {
            if (active !== map) return@doOnLayout
            when (val target = camera) {
                is MapCamera.Focus -> {
                    val update = CameraUpdateFactory.newLatLngZoom(target.point.toLatLng(), target.zoom)
                    if (cameraApplied) active.animateCamera(update, 450) else active.moveCamera(update)
                    cameraApplied = true
                }
                is MapCamera.Fit -> {
                    val bounds = LatLngBounds.Builder().includes(target.points.map(MapPoint::toLatLng)).build()
                    val obscured = bottomOcclusion.coerceAtMost(height * 3 / 4)
                    val padding = (minOf(width, height - obscured) * 0.19f).roundToInt()
                    val update = CameraUpdateFactory.newLatLngBounds(bounds, padding, padding, padding, padding + obscured)
                    active.animateCamera(update, 550)
                    cameraApplied = true
                }
                null -> Unit
            }
        }
    }

    private fun onTap(active: MapLibreMap, position: LatLng): Boolean {
        if (content?.pointPrompt != null) {
            onStartSelected(MapPoint(position.latitude, position.longitude))
            return true
        }

        val pixel = active.projection.toScreenLocation(position)
        val touchRadius = 18 * resources.displayMetrics.density
        val target = RectF(pixel.x - touchRadius, pixel.y - touchRadius, pixel.x + touchRadius, pixel.y + touchRadius)
        val cluster = active.queryRenderedFeatures(target, CLUSTERS_LAYER).firstOrNull()
        val center = cluster?.geometry() as? Point
        if (center != null) {
            val zoom = (active.cameraPosition.zoom + 2.0).coerceAtMost(19.0)
            active.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(center.latitude(), center.longitude()), zoom), 450)
            return true
        }
        val feature = active.queryRenderedFeatures(target, SELECTED_LAYER, STOPS_LAYER, PLACES_LAYER).firstOrNull()
        val id = feature?.getStringProperty("id") ?: return false
        onPlaceSelected(id)
        return true
    }

    private fun installLayers(style: Style) {
        style.addSource(GeoJsonSource(ROUTE_SOURCE))
        style.addSource(GeoJsonSource(GUIDE_POINTS, GeoJsonOptions().withCluster(true).withClusterRadius(48)
            .withClusterMaxZoom(13)))
        style.addSource(GeoJsonSource(DISTRICTS_SOURCE))
        style.addSource(GeoJsonSource(DESTINATION_SOURCE))
        TransitKind.entries.forEach { style.addSource(GeoJsonSource(transitSource(it))) }
        style.addSource(GeoJsonSource(SELECTED_SOURCE))
        style.addSource(GeoJsonSource(STOPS_SOURCE))
        style.addSource(GeoJsonSource(START_SOURCE))
        style.addSource(GeoJsonSource(DEVICE_SOURCE))

        style.addLayer(routeLayer("district-borders", Color.rgb(135, 72, 96), 2.6f, DISTRICTS_SOURCE))
        style.addLayer(routeLayer("route-outline", Color.WHITE, 9f))
        style.addLayer(routeLayer("route-line", Color.rgb(69, 94, 116), 5.5f))
        TransitKind.entries.forEach {
            val source = transitSource(it)
            style.addLayer(routeLayer("$source-outline", Color.WHITE, 9f, source))
        }
        TransitKind.entries.forEach {
            val source = transitSource(it)
            style.addLayer(routeLayer("$source-line", it.color, if (it == TransitKind.WALK) 4f else 6f, source))
        }
        style.addLayer(dotLayer("transit-target-pin", DESTINATION_SOURCE, Color.rgb(145, 94, 68), 8f))
        val clustered = Expression.has("point_count")
        val single = Expression.not(clustered)
        style.addLayer(dotLayer(CLUSTERS_LAYER, GUIDE_POINTS, Color.rgb(69, 94, 116), 18f).withFilter(clustered))
        style.addLayer(SymbolLayer("guide-cluster-label", GUIDE_POINTS).withFilter(clustered).withProperties(
            PropertyFactory.textField(Expression.toString(Expression.get("point_count"))),
            PropertyFactory.textSize(13f),
            PropertyFactory.textColor(Color.WHITE),
            PropertyFactory.textAllowOverlap(true),
        ))
        style.addLayer(dotLayer(PLACES_LAYER, GUIDE_POINTS, Color.rgb(80, 100, 122), 5f).withFilter(single))
        style.addLayer(dotLayer(STOPS_LAYER, STOPS_SOURCE, Color.rgb(39, 76, 117), 13f))
        style.addLayer(dotLayer(SELECTED_LAYER, SELECTED_SOURCE, Color.rgb(145, 94, 68), 15f))
        style.addLayer(markerCenter("guide-destination-center", SELECTED_SOURCE))
        style.addLayer(dotLayer("route-start", START_SOURCE, Color.rgb(181, 131, 67), 7f))
        style.addLayer(CircleLayer("device-position-halo", DEVICE_SOURCE).withProperties(
            PropertyFactory.circleRadius(16f),
            PropertyFactory.circleColor(Color.rgb(49, 201, 173)),
            PropertyFactory.circleOpacity(0.26f),
        ))
        style.addLayer(dotLayer("device-position", DEVICE_SOURCE, Color.rgb(0, 125, 112), 9f))
        style.addLayer(CircleLayer("device-position-center", DEVICE_SOURCE).withProperties(
            PropertyFactory.circleRadius(3f),
            PropertyFactory.circleColor(Color.WHITE),
        ))
        currentStyle = style
        renderContent()
    }

    private fun renderContent(previous: MapContent? = null) {
        val state = content ?: return
        val style = currentStyle ?: return
        if (previous?.places != state.places || previous.selectedPlaceId != state.selectedPlaceId || previous.stops != state.stops) {
            val selected = state.places.firstOrNull { it.id == state.selectedPlaceId }
            val stopIds = state.stops.map(Place::id).toSet()
            val ordinary = state.places.filterNot { it.id == selected?.id || it.id in stopIds }
            fun feature(place: Place) = Feature.fromGeometry(place.point.toGeoPoint()).apply {
                addStringProperty("id", place.id)
            }
            style.setFeatures(GUIDE_POINTS, ordinary.map(::feature))
            style.setFeatures(STOPS_SOURCE, state.stops.map(::feature))
            style.setFeatures(SELECTED_SOURCE, listOfNotNull(selected?.let(::feature)))
        }
        val route = if (state.route.size >= 2 && state.transitLegs.isEmpty()) {
            listOf(Feature.fromGeometry(LineString.fromLngLats(state.route.map(MapPoint::toGeoPoint))))
        } else {
            emptyList()
        }
        style.setFeatures(ROUTE_SOURCE, route)
        if (previous?.districtBoundaries != state.districtBoundaries) {
            style.setFeatures(DISTRICTS_SOURCE, state.districtBoundaries)
        }
        val legsByKind = state.transitLegs.groupBy(TransitLeg::kind)
        for (kind in TransitKind.entries) {
            style.setFeatures(transitSource(kind), legsByKind[kind].orEmpty().map { leg ->
                Feature.fromGeometry(LineString.fromLngLats(leg.line.map(MapPoint::toGeoPoint)))
            })
        }
        style.setFeatures(DESTINATION_SOURCE, listOfNotNull(state.destination?.let { Feature.fromGeometry(it.toGeoPoint()) }))
        style.setFeatures(START_SOURCE, listOfNotNull(state.start?.let { Feature.fromGeometry(it.toGeoPoint()) }))
        style.setFeatures(DEVICE_SOURCE, listOfNotNull(state.device?.let { Feature.fromGeometry(it.toGeoPoint()) }))
        postInvalidateOnAnimation()
    }

    override fun dispatchDraw(canvas: Canvas) {
        super.dispatchDraw(canvas)
        if (currentStyle == null) return
        val projection = map?.projection ?: return
        val stops = content?.stops.orEmpty()
        if (stops.isEmpty()) return
        val density = resources.displayMetrics.density
        stops.forEachIndexed { index, stop ->
            val pixel = projection.toScreenLocation(stop.point.toLatLng())
            stopLabelPaint.textSize = (if (index < 9) 15 else 12) * density
            val offset = (stopLabelPaint.ascent() + stopLabelPaint.descent()) / 2
            canvas.drawText((index + 1).toString(), pixel.x, pixel.y - offset, stopLabelPaint)
        }
    }

    private fun fallbackStyle(): String {
        val background = if (styleName == "dark") "#232c35" else "#e4eaf1"
        return """{"version":8,"sources":{},"layers":[{"id":"background","type":"background","paint":{"background-color":"$background"}}]}"""
    }

    private fun Style.setFeatures(id: String, features: List<Feature>) {
        getSourceAs<GeoJsonSource>(id)?.setGeoJson(FeatureCollection.fromFeatures(features))
    }

    private fun transitSource(kind: TransitKind) = "transit-${kind.name.lowercase()}"

    private fun routeLayer(id: String, color: Int, width: Float, source: String = ROUTE_SOURCE) = LineLayer(id, source).withProperties(
        PropertyFactory.lineColor(color),
        PropertyFactory.lineWidth(width),
        PropertyFactory.lineCap(LINE_CAP_ROUND),
        PropertyFactory.lineJoin(LINE_JOIN_ROUND),
    )

    private fun dotLayer(id: String, source: String, color: Int, radius: Float) = CircleLayer(id, source).withProperties(
        PropertyFactory.circleRadius(radius),
        PropertyFactory.circleColor(color),
        PropertyFactory.circleStrokeColor(Color.WHITE),
        PropertyFactory.circleStrokeWidth(2.5f),
    )

    private fun markerCenter(id: String, source: String) = CircleLayer(id, source).withProperties(
        PropertyFactory.circleRadius(4f),
        PropertyFactory.circleColor(Color.WHITE),
    )
    fun release() {
        map = null
        currentStyle = null
        styleAttempt = 0
        onDestroy()
    }

    private companion object {
        const val GUIDE_POINTS = "guide-points"
        const val DISTRICTS_SOURCE = "spb-districts"
        const val DESTINATION_SOURCE = "transit-target"
        const val SELECTED_SOURCE = "guide-destination"
        const val ROUTE_SOURCE = "guide-route"
        const val START_SOURCE = "guide-start"
        const val STOPS_SOURCE = "guide-tour-stops"
        const val STOPS_LAYER = "guide-tour-stop-pins"
        const val DEVICE_SOURCE = "guide-device"
        const val CLUSTERS_LAYER = "guide-clusters"
        const val PLACES_LAYER = "guide-place-pins"
        const val SELECTED_LAYER = "guide-destination-pin"
    }
}

private fun MapPoint.toLatLng() = LatLng(latitude, longitude)
private fun MapPoint.toGeoPoint() = Point.fromLngLat(longitude, latitude)
