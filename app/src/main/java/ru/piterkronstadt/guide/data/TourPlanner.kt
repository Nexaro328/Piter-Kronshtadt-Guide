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

internal data class TourCandidate(val title: String, val stops: List<Place>)

internal data class TourTiming(val movement: Int, val visits: Int, val pauses: Int) {
    val total get() = movement + visits + pauses
}

internal enum class TourKind(val label: String, val benefit: String) {
    RECOMMENDED("Рекомендуемый", "Баланс времени, расстояния и количества мест."),
    FASTEST("Самый быстрый", "Минимальное общее время среди рассчитанных вариантов."),
    SHORTEST("Самый короткий", "Минимальное расстояние среди рассчитанных вариантов."),
    MOST_PLACES("Больше мест", "Максимальное число достопримечательностей за отведённое время."),
    COMFORT("Комфортный", "Меньше времени в движении на одну остановку, с дополнительными паузами для отдыха."),
}

internal data class MeasuredTour(
    val candidate: TourCandidate,
    val route: GuideRoute,
    val timing: TourTiming,
)

internal data class TourOption(val tour: MeasuredTour, val kinds: List<TourKind>) {
    val timing get() = if (TourKind.COMFORT in kinds) tour.timing.withRest(tour.candidate.stops.size) else tour.timing
}

private fun TourTiming.withRest(stops: Int) = copy(pauses = pauses + 5 * stops)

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

    private data class Ranked<T>(val value: T, val stops: List<Place>, val meters: Double, val timing: TourTiming)

    fun suggest(
        area: GuideArea,
        origin: MapPoint,
        mode: TravelMode,
        preferences: TourPreferences,
        scopePlaces: List<Place>? = null,
        theme: TourTheme? = null,
    ): List<TourCandidate> {
        val placesById = guidePlaces.associateBy(Place::id)
        val candidates = mutableListOf<Ranked<TourCandidate>>()
        val cityPatterns = if (scopePlaces == null) {
            patterns.filter { it.area == area && (preferences.weather != TourWeather.WET || it.indoor) }
        } else {
            val eligible = scopePlaces.filter { it.point != origin && (preferences.weather != TourWeather.WET || it.covered) }
            val nearby = nearbyStops(eligible, origin, 5)
            listOf(Pattern(area, theme?.label ?: "Прогулка по районам", nearby.map(Place::id)))
        }
        val metersPerSecond = if (mode == TravelMode.WALKING) 1.25 else 6.4
        for (pattern in cityPatterns) {
            val eligible = pattern.ids.mapNotNull(placesById::get).filter { place ->
                place.point != origin && (preferences.weather != TourWeather.WET || place.covered)
            }
            // Keep the published order and consider approaching it from either direction.
            for (mask in 1 until (1 shl eligible.size)) {
                val subset = eligible.filterIndexed { index, _ -> mask and (1 shl index) != 0 }
                for (stops in listOf(subset, subset.asReversed()).distinct()) {
                    val points = listOf(origin) + stops.map(Place::point)
                    val meters = points.zipWithNext(::distanceMeters).sum()
                    val timing = timing(meters / metersPerSecond, stops, mode, preferences)
                    if (timing.total <= preferences.availableMinutes) {
                        candidates += Ranked(TourCandidate(pattern.title, stops), stops, meters, timing)
                    }
                }
            }
        }
        // Request only a diverse shortlist from the rate-limited routing service.
        val distinct = candidates.sortedBy { it.meters }.distinctBy { stopSet(it.stops) }
        val rankings = TourKind.entries.map { rank(it, distinct, preferences) }
        return (0 until 8).asSequence()
            .flatMap { index -> rankings.mapNotNull { it.getOrNull(index) } }
            .distinctBy { stopSet(it.stops) }
            .take(8)
            .map { it.value }
            .toList()
    }

    fun options(tours: List<MeasuredTour>, preferences: TourPreferences): List<TourOption> {
        val candidates = tours.filter { it.timing.total <= preferences.availableMinutes }
            .map { Ranked(it, it.candidate.stops, it.route.meters, it.timing) }
        val chosen = linkedMapOf<MeasuredTour, MutableList<TourKind>>()
        for (kind in TourKind.entries) {
            val ranking = rank(kind, candidates, preferences)
            val best = ranking.firstOrNull() ?: continue
            val top = ranking.takeWhile { merit(kind, it, preferences) == merit(kind, best, preferences) }
            // Give tied winners to different routes where possible.
            val winner = if (kind == TourKind.COMFORT) {
                // A rest schedule changes the duration. Keep the existing estimates of any winners.
                ranking.firstOrNull { it.value !in chosen } ?: continue
            } else {
                top.firstOrNull { it.value !in chosen } ?: best
            }
            chosen.getOrPut(winner.value) { mutableListOf() } += kind
        }
        for (extra in rank(TourKind.RECOMMENDED, candidates, preferences)) {
            if (chosen.size == 5) break
            chosen.getOrPut(extra.value) { mutableListOf() }
        }
        return chosen.map { (tour, kinds) -> TourOption(tour, kinds) }
    }

    private fun stopSet(stops: List<Place>) = stops.map(Place::id).toSet()

    private fun <T> rank(kind: TourKind, candidates: List<Ranked<T>>, preferences: TourPreferences): List<Ranked<T>> =
        candidates.filter { kind != TourKind.COMFORT || it.timing.withRest(it.stops.size).total <= preferences.availableMinutes }
            .sortedWith(compareBy<Ranked<T>> { merit(kind, it, preferences) }.thenBy { it.timing.total }.thenBy { it.meters })

    private fun merit(kind: TourKind, candidate: Ranked<*>, preferences: TourPreferences): Double = when (kind) {
        TourKind.RECOMMENDED -> candidate.timing.total * 0.20 + candidate.meters / 1000 -
            candidate.stops.sumOf { priority(it, preferences) }
        TourKind.FASTEST -> candidate.timing.total.toDouble()
        TourKind.SHORTEST -> candidate.meters
        TourKind.MOST_PLACES -> -candidate.stops.size.toDouble()
        TourKind.COMFORT -> candidate.timing.movement.toDouble() / candidate.stops.size
    }

    fun timing(seconds: Double, stops: List<Place>, mode: TravelMode, preferences: TourPreferences): TourTiming {
        val groupPause = when (preferences.groupSize) {
            in 1..3 -> 0
            in 4..7 -> 2
            in 8..15 -> 5
            else -> 9
        }
        val agePause = preferences.ages.maxOf(AgeGroup::pauseMinutes)
        val parkingAndTransfer = if (mode == TravelMode.DRIVING) 6 else 0
        val groupPace = 1.0 + when (preferences.groupSize) {
            in 1..3 -> 0.0
            in 4..7 -> 0.07
            in 8..15 -> 0.15
            else -> 0.24
        }
        val walkingFactor = preferences.ages.maxOf(AgeGroup::walkingFactor) *
            preferences.weather.walkingFactor * groupPace
        val movement = seconds * (if (mode == TravelMode.WALKING) walkingFactor else 1.0)
        return TourTiming(
            movement = ceil(movement / 60).toInt(),
            visits = stops.sumOf(Place::visitMinutes),
            pauses = stops.size * (groupPause + agePause + parkingAndTransfer),
        )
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

    fun nearbyStops(places: List<Place>, origin: MapPoint, count: Int): List<Place> {
        val remaining = places.toMutableList()
        return buildList {
            var point = origin
            repeat(minOf(count, remaining.size)) {
                val nearest = remaining.minBy { distanceMeters(point, it.point) }
                add(nearest)
                remaining.remove(nearest)
                point = nearest.point
            }
        }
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
