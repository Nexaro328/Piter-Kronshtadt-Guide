package ru.piterkronstadt.guide.data

data class MapPoint(val latitude: Double, val longitude: Double) : java.io.Serializable

internal const val PETERSBURG_REGION = "spb"
internal const val LENINGRAD_REGION = "lo"

internal data class GuideArea(
    val id: String,
    val label: String,
    val regionId: String,
    val center: MapPoint,
    val zoom: Double,
)

internal data class Place(
    val id: String,
    val name: String,
    val shortName: String,
    val area: GuideArea,
    val address: String,
    val description: String,
    val point: MapPoint,
    val visitMinutes: Int,
    val covered: Boolean,
    val garden: Boolean,
    val themes: Set<TourTheme>,
    val region: String,
    val district: String?,
    val category: String,
    val source: String,
    val officialSource: String?,
    val photoUrl: String?,
    val hours: String?,
    val price: String?,
    val visitInfo: VisitInfo?,
)

internal data class CatalogTour(
    val id: String,
    val areaId: String,
    val title: String,
    val stopIds: List<String>,
    val indoor: Boolean,
    val isDefault: Boolean,
)

internal data class GuideCatalog(
    val areas: List<GuideArea>,
    val places: List<Place>,
    val tours: List<CatalogTour>,
) {
    fun defaultStops(area: GuideArea): List<String> =
        tours.firstOrNull { it.areaId == area.id && it.isDefault }?.stopIds
            ?: places.asSequence().filter { it.area == area }.take(4).map(Place::id).toList()
}
