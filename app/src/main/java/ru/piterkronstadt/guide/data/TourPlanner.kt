package ru.piterkronstadt.guide.data

import java.io.Serializable
import kotlin.math.asin
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

internal enum class TourWeather(val label: String, val walkingFactor: Double) {
    DRY("Сухо", 1.0),
    WET("Дождь или снег", 1.12),
    HOT("Жарко", 1.10),
    COLD("Холодно", 1.08),
}

internal enum class AgeGroup(val label: String, val walkingFactor: Double, val pauseMinutes: Int) {
    PRESCHOOL("До 7", 1.5, 5),
    CHILDREN("7–12", 1.25, 3),
    TEENS("13–17", 1.05, 1),
    ADULTS("18–64", 1.0, 0),
    SENIORS("65+", 1.35, 4),
}

internal data class TourPreferences(
    val weather: TourWeather = TourWeather.DRY,
    val groupSize: Int = 2,
    val ages: Set<AgeGroup> = setOf(AgeGroup.ADULTS),
    val availableMinutes: Int = 120,
) : Serializable {
    init {
        require(groupSize > 0 && ages.isNotEmpty() && ages.size <= groupSize && availableMinutes > 0)
    }
}

internal data class TourPlan(val title: String, val stops: List<Place>)

internal object TourPlanner {
    private data class Pattern(
        val area: GuideArea,
        val title: String,
        val ids: List<String>,
        val indoor: Boolean = false,
    )

    private val patterns = listOf(
        Pattern(GuideArea.PETERSBURG, "От Невы к Невскому", listOf(
            "bronze-horseman", "saint-isaacs-cathedral", "palace-square", "kazan-cathedral",
        )),
        Pattern(GuideArea.PETERSBURG, "Под сводами Петербурга", listOf(
            "museum-history-religion", "saint-isaacs-cathedral", "kazan-cathedral",
        ), indoor = true),
        Pattern(GuideArea.KRONSTADT, "Площади и сады Кронштадта", listOf(
            "kronstadt-gostiny-dvor", "naval-cathedral", "kronstadt-summer-garden", "kronstadt-petrovsky-park",
        )),
        Pattern(GuideArea.KRONSTADT, "Кронштадт под крышей", listOf(
            "naval-cathedral", "kronstadt-history-museum",
        ), indoor = true),
    )

    fun suggest(area: GuideArea, origin: MapPoint, mode: TravelMode, preferences: TourPreferences): TourPlan? {
        val placesById = guidePlaces.associateBy(Place::id)
        var bestPlan: TourPlan? = null
        var bestScore = Double.NEGATIVE_INFINITY
        val cityPatterns = patterns.filter { it.area == area && (preferences.weather != TourWeather.WET || it.indoor) }
        for (pattern in cityPatterns) {
            val eligible = pattern.ids.mapNotNull(placesById::get).filter { place ->
                place.point != origin && (preferences.weather != TourWeather.WET || place.covered)
            }
            // Preserve the itinerary order, with the reverse direction available for a closer start.
            for (mask in 1 until (1 shl eligible.size)) {
                val subset = eligible.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
                for (stops in listOf(subset, subset.asReversed())) {
                    val points = listOf(origin) + stops.map(Place::point)
                    val meters = points.zipWithNext(::distanceMeters).sum() * 1.35
                    val metersPerSecond = if (mode == TravelMode.WALKING) 1.25 else 6.4
                    val minutes = totalMinutes(meters / metersPerSecond, stops, mode, preferences)
                    if (minutes > preferences.availableMinutes) continue
                    val score = stops.sumOf { priority(it, preferences) } - minutes * 0.20
                    if (score > bestScore) {
                        bestScore = score
                        bestPlan = TourPlan(pattern.title, stops)
                    }
                }
            }
        }
        return bestPlan
    }

    fun visitAndPauseMinutes(stops: List<Place>, mode: TravelMode, preferences: TourPreferences): Int {
        val groupPause = when (preferences.groupSize) {
            in 1..3 -> 0
            in 4..7 -> 2
            in 8..15 -> 5
            else -> 9
        }
        val agePause = preferences.ages.maxOf(AgeGroup::pauseMinutes)
        val parkingAndTransfer = if (mode == TravelMode.DRIVING) 6 else 0
        return stops.sumOf { it.visitMinutes + groupPause + agePause + parkingAndTransfer }
    }

    fun totalMinutes(seconds: Double, stops: List<Place>, mode: TravelMode, preferences: TourPreferences): Int {
        val groupPace = when (preferences.groupSize) {
            in 1..3 -> 1.0
            in 4..7 -> 1.07
            in 8..15 -> 1.15
            else -> 1.24
        }
        val walkingFactor = preferences.ages.maxOf(AgeGroup::walkingFactor) *
            preferences.weather.walkingFactor * groupPace
        val movement = seconds * (if (mode == TravelMode.WALKING) walkingFactor else 1.0)
        return ceil(movement / 60).toInt() + visitAndPauseMinutes(stops, mode, preferences)
    }

    private fun priority(place: Place, preferences: TourPreferences): Int {
        val comfort = when (preferences.weather) {
            TourWeather.DRY -> if (place.covered) 0 else 5
            TourWeather.WET -> 9
            TourWeather.HOT -> when {
                place.covered -> 18
                place.garden -> 10
                else -> -8
            }
            TourWeather.COLD -> if (place.covered) 15 else -10
        }
        val family = if (AgeGroup.PRESCHOOL in preferences.ages || AgeGroup.CHILDREN in preferences.ages) {
            if (place.garden || place.visitMinutes <= 15) 4 else 0
        } else {
            0
        }
        return 22 + comfort + family
    }

    private fun distanceMeters(first: MapPoint, second: MapPoint): Double {
        val latitudeA = Math.toRadians(first.latitude)
        val latitudeB = Math.toRadians(second.latitude)
        val halfLat = sin((latitudeA - latitudeB) / 2)
        val halfLon = sin(Math.toRadians(first.longitude - second.longitude) / 2)
        val chord = halfLat * halfLat + cos(latitudeA) * cos(latitudeB) * halfLon * halfLon
        return 12_742_000 * asin(sqrt(chord.coerceIn(0.0, 1.0)))
    }
}
