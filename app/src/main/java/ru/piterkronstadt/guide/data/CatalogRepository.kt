package ru.piterkronstadt.guide.data

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal class CatalogRepository(context: Context) {
    private val appContext = context.applicationContext

    private val dao get() = database(appContext).catalog()
    val favorites get() = dao.favorites()
    val savedRoutes get() = dao.savedRoutes()

    suspend fun setFavorite(id: String, selected: Boolean) {
        if (selected) dao.addFavorite(FavoriteRow(id, System.currentTimeMillis())) else dao.removeFavorite(id)
    }

    suspend fun setSavedRoute(id: String, selected: Boolean) {
        if (selected) dao.saveRoute(SavedRouteRow(id, id, System.currentTimeMillis())) else dao.removeSavedRoute(id)
    }


    suspend fun load(): GuideCatalog = withContext(Dispatchers.IO) {
        database(appContext).run {
            val seed = appContext.assets.open("catalog.json").bufferedReader().use { JSONObject(it.readText()) }
            withTransaction {
                val dao = catalog()
                val version = seed.getInt("version")
                if ((dao.revision() ?: 0) < version) {
                    seedCatalog(dao, seed)
                    dao.setRevision(CatalogRevisionRow(version = version))
                }
                readCatalog(dao)
            }
        }
    }

    private suspend fun seedCatalog(dao: CatalogDao, seed: JSONObject) {
        dao.upsertRegions(seed.rows("regions") { _, row -> RegionRow(row.getString("id"), row.getString("name")) })
        dao.upsertDistricts(seed.rows("districts") { _, row ->
            DistrictRow(row.getString("id"), row.getString("regionId"), row.getString("name"))
        })
        dao.upsertSettlements(seed.rows("settlements") { order, row ->
            SettlementRow(
                row.getString("id"), row.getString("regionId"), row.getString("name"),
                row.getDouble("latitude"), row.getDouble("longitude"), row.getDouble("zoom"), order,
            )
        })
        dao.upsertCategories(seed.rows("categories") { _, row -> CategoryRow(row.getString("id"), row.getString("name")) })
        dao.upsertPlaces(seed.rows("places") { order, row ->
            PlaceRow(
                id = row.getString("id"), settlementId = row.getString("settlementId"), districtId = row.text("districtId"),
                categoryId = row.getString("categoryId"), name = row.getString("name"), shortName = row.getString("shortName"),
                address = row.getString("address"), description = row.getString("description"),
                latitude = row.getDouble("latitude"), longitude = row.getDouble("longitude"),
                visitMinutes = row.getInt("visitMinutes"), covered = row.getBoolean("covered"),
                garden = row.getBoolean("garden"), themes = row.getJSONArray("themes").strings().joinToString(","),
                source = row.getString("source"), officialSource = row.text("officialSource"), photoUrl = row.text("photoUrl"), hours = row.text("hours"),
                price = row.text("price"), sortOrder = order,
                visitInfo = row.optJSONObject("visitInfo")?.toString(),
            )
        })
        val routes = seed.rows("routes") { order, row ->
            TourRouteRow(row.getString("id"), row.getString("settlementId"), row.getString("title"),
                row.optBoolean("indoor"), row.optBoolean("isDefault"), order) to row.getJSONArray("stops").strings()
        }
        dao.upsertTours(routes.map { it.first })
        for ((route, stops) in routes) {
            dao.deleteStops(route.id)
            dao.insertStops(stops.mapIndexed { position, placeId -> TourStopRow(route.id, position, placeId) })
        }
    }

    private suspend fun readCatalog(dao: CatalogDao): GuideCatalog {
        val regions = dao.regions().associate { it.id to it.name }
        val districtNames = dao.districts().associate { it.id to it.name }
        val categories = dao.categories().associate { it.id to it.name }
        val areas = dao.settlements().map {
            GuideArea(it.id, it.name, it.regionId, MapPoint(it.latitude, it.longitude), it.zoom)
        }
        val byArea = areas.associateBy(GuideArea::id)
        val themes = TourTheme.entries.associateBy(TourTheme::name)
        val places = dao.places().map { row ->
            val area = byArea.getValue(row.settlementId)
            Place(
                row.id, row.name, row.shortName, area, row.address, row.description, MapPoint(row.latitude, row.longitude),
                row.visitMinutes, row.covered, row.garden, row.themes.split(',').mapNotNull(themes::get).toSet(),
                regions.getValue(area.regionId), districtNames[row.districtId], categories.getValue(row.categoryId),
                row.source, row.officialSource, row.photoUrl, row.hours, row.price,
                row.visitInfo?.let { parseVisitInfo(JSONObject(it)) },
            )
        }
        val stops = dao.stops().groupBy(TourStopRow::routeId)
        val tours = dao.tours().map { row ->
            CatalogTour(row.id, row.settlementId, row.title, stops[row.id].orEmpty().map(TourStopRow::placeId), row.indoor, row.isDefault)
        }
        check(areas.isNotEmpty() && places.isNotEmpty())
        return GuideCatalog(areas, places, tours)
    }

    private fun parseVisitInfo(json: JSONObject): VisitInfo {
        val days = json.optJSONArray("days")
        return VisitInfo(
            Admission.entries.firstOrNull { it.name == json.optString("admission") },
            (0 until (days?.length() ?: 0)).map { requireNotNull(days).getInt(it) }.toSet(),
            json.optInt("fromDate"), json.optInt("throughDate"), json.optInt("opens"), json.optInt("lastEntry"),
        )
    }

    private fun JSONObject.text(key: String) = if (isNull(key)) null else getString(key)
    private fun JSONArray.strings() = List(length(), ::getString)
    private fun <T> JSONObject.rows(key: String, map: (Int, JSONObject) -> T): List<T> {
        val rows = getJSONArray(key)
        return List(rows.length()) { index -> map(index, rows.getJSONObject(index)) }
    }

    private companion object {
        @Volatile private var instance: GuideDatabase? = null

        fun database(context: Context): GuideDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context, GuideDatabase::class.java, "nevsky-guide.db").build()
                .also { instance = it }
        }
    }
}
