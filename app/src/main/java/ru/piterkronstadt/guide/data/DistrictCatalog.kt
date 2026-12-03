package ru.piterkronstadt.guide.data

import android.content.Context
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.MultiPolygon
import org.maplibre.geojson.Point
import org.maplibre.geojson.Polygon

internal enum class TourTheme(val label: String) {
    HISTORY("История"), ARCHITECTURE("Архитектура"), CULTURE("Культура"), MUSEUM("Музеи"),
    PARK("Парки"), FAMILY("Семейные"), MILITARY("Военная история"), OVERVIEW("Обзорные"),
}

internal data class GuideDistrict(val id: String, val name: String, val boundary: Feature) {
    private val polygons: List<List<List<Point>>> = when (val shape = boundary.geometry()) {
        is Polygon -> listOf(shape.coordinates())
        is MultiPolygon -> shape.coordinates()
        else -> error("Invalid district geometry: $name")
    }

    private val points = polygons.flatten().flatten()
    val bounds = listOf(
        MapPoint(points.minOf(Point::latitude), points.minOf(Point::longitude)),
        MapPoint(points.maxOf(Point::latitude), points.maxOf(Point::longitude)),
    )

    fun contains(point: MapPoint): Boolean {
        if (point.latitude !in bounds.first().latitude..bounds.last().latitude ||
            point.longitude !in bounds.first().longitude..bounds.last().longitude
        ) return false
        return polygons.any { rings ->
            rings.first().containsPoint(point) && rings.drop(1).none { it.containsPoint(point) }
        }
    }

    private fun List<Point>.containsPoint(point: MapPoint): Boolean {
        var inside = false
        for ((a, b) in zipWithNext()) {
            if ((a.latitude() > point.latitude) != (b.latitude() > point.latitude)) {
                val crossing = a.longitude() + (b.longitude() - a.longitude()) *
                    (point.latitude - a.latitude()) / (b.latitude() - a.latitude())
                if (point.longitude < crossing) inside = !inside
            }
        }
        return inside
    }
}

internal class DistrictCatalog(context: Context, places: List<Place>) {
    val districts = context.assets.open("spb-districts.geojson").bufferedReader().use { reader ->
        FeatureCollection.fromJson(reader.readText()).features().orEmpty().map { feature ->
            GuideDistrict(feature.getStringProperty("id"), feature.getStringProperty("name"), feature)
        }
    }

    private val cityPlaces = places.filter { it.area.regionId == PETERSBURG_REGION }
    private val byPlace = cityPlaces.associate { place ->
        place.id to districts.firstOrNull { it.contains(place.point) }
    }

    fun districtOf(place: Place): GuideDistrict? = byPlace[place.id]

    fun places(ids: Set<String>, theme: TourTheme?): List<Place> = cityPlaces.filter { place ->
        (ids.isEmpty() || districtOf(place)?.id in ids) && (theme == null || theme in place.themes)
    }

    fun selected(ids: Set<String>) = districts.filter { ids.isEmpty() || it.id in ids }
}
