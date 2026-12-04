package ru.piterkronstadt.guide.data

import java.io.Serializable
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.*

internal enum class Admission(val label: String) { FREE("Бесплатно"), PAID("Платно") }
internal enum class Shelter(val label: String) { INDOOR("Есть крытая часть"), OUTDOOR("Открытые места") }

internal fun moscowCalendar() = Calendar.getInstance(TimeZone.getTimeZone("Europe/Moscow"))

internal data class VisitInfo(
    val admission: Admission?,
    val days: Set<Int>,
    val fromDate: Int,
    val throughDate: Int,
    val opens: Int,
    val lastEntry: Int,
) {
    fun admitsAt(millis: Long): Boolean {
        val time = moscowCalendar().apply { timeInMillis = millis }
        val date = time[Calendar.YEAR] * 10000 + (time[Calendar.MONTH] + 1) * 100 + time[Calendar.DAY_OF_MONTH]
        val minute = time[Calendar.HOUR_OF_DAY] * 60 + time[Calendar.MINUTE]
        return date in fromDate..throughDate && time[Calendar.DAY_OF_WEEK] in days && minute in opens until lastEntry
    }
}

internal data class PlaceFilters(
    val regionId: String? = null,
    val areaId: String? = null,
    val cityDistricts: Set<String> = emptySet(),
    val theme: TourTheme? = null,
    val district: String? = null,
    val category: String? = null,
    val radiusKm: Int? = null,
    val shelter: Shelter? = null,
    val admission: Admission? = null,
    val maxMinutes: Int? = null,
    val visitAt: Long? = null,
) : Serializable {
    val count get() = listOf(regionId, areaId, district, theme, category, radiusKm, shelter, admission, maxMinutes, visitAt)
        .count { it != null } + cityDistricts.size
}

internal class PlaceIndex(places: List<Place>) {
    private val rows = places.map { place ->
        place to listOfNotNull(place.name, place.shortName, place.address, place.area.label, place.region, place.district, place.category)
            .joinToString(" ").normalized()
    }

    fun find(text: String, filters: PlaceFilters, location: MapPoint?): List<Place> {
        val terms = text.normalized().trim().split(Regex("\\s+")).filter(String::isNotBlank)
        return rows.mapNotNull { (place, index) ->
            place.takeIf {
                terms.all(index::contains) &&
                    (filters.regionId == null || filters.regionId == place.area.regionId) &&
                    (filters.areaId == null || filters.areaId == place.area.id) &&
                    (filters.theme == null || filters.theme in place.themes) &&
                    (filters.district == null || filters.district == place.district) &&
                    (filters.category == null || filters.category == place.category) &&
                    (filters.shelter == null || place.covered == (filters.shelter == Shelter.INDOOR)) &&
                    (filters.admission == null || filters.admission == place.visitInfo?.admission) &&
                    (filters.maxMinutes == null || place.visitMinutes <= filters.maxMinutes) &&
                    (filters.visitAt == null || place.visitInfo?.admitsAt(filters.visitAt) == true) &&
                    (filters.radiusKm == null || (location != null && distanceKm(location, place.point) <= filters.radiusKm))
            }
        }
    }

    private fun String.normalized() = lowercase().replace('ё', 'е')

    private fun distanceKm(a: MapPoint, b: MapPoint): Double {
        val latA = Math.toRadians(a.latitude)
        val latB = Math.toRadians(b.latitude)
        val h = sin((latB - latA) / 2).pow(2) +
            cos(latA) * cos(latB) * sin(Math.toRadians(b.longitude - a.longitude) / 2).pow(2)
        return 12_742 * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }
}
