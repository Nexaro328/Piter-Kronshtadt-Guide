package ru.piterkronstadt.guide.data

import androidx.room.AutoMigration
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Upsert

@Entity(tableName = "regions")
internal data class RegionRow(@PrimaryKey val id: String, val name: String)

@Entity(
    tableName = "districts",
    foreignKeys = [ForeignKey(entity = RegionRow::class, parentColumns = ["id"], childColumns = ["regionId"])],
    indices = [Index("regionId")],
)
internal data class DistrictRow(@PrimaryKey val id: String, val regionId: String, val name: String)

@Entity(
    tableName = "settlements",
    foreignKeys = [ForeignKey(entity = RegionRow::class, parentColumns = ["id"], childColumns = ["regionId"])],
    indices = [Index("regionId")],
)
internal data class SettlementRow(
    @PrimaryKey val id: String, val regionId: String, val name: String, val latitude: Double,
    val longitude: Double, val zoom: Double, val sortOrder: Int,
)

@Entity(tableName = "categories")
internal data class CategoryRow(@PrimaryKey val id: String, val name: String)

@Entity(
    tableName = "places",
    foreignKeys = [
        ForeignKey(entity = SettlementRow::class, parentColumns = ["id"], childColumns = ["settlementId"]),
        ForeignKey(entity = DistrictRow::class, parentColumns = ["id"], childColumns = ["districtId"]),
        ForeignKey(entity = CategoryRow::class, parentColumns = ["id"], childColumns = ["categoryId"]),
    ],
    indices = [Index("settlementId"), Index("districtId"), Index("categoryId")],
)
internal data class PlaceRow(
    @PrimaryKey val id: String, val settlementId: String, val districtId: String?, val categoryId: String,
    val name: String, val shortName: String, val address: String, val description: String,
    val latitude: Double, val longitude: Double, val visitMinutes: Int, val covered: Boolean, val garden: Boolean,
    val themes: String, val source: String, val officialSource: String?, val photoUrl: String?, val hours: String?, val price: String?, val sortOrder: Int,
    val visitInfo: String?,
)

@Entity(
    tableName = "tour_routes",
    foreignKeys = [ForeignKey(entity = SettlementRow::class, parentColumns = ["id"], childColumns = ["settlementId"])],
    indices = [Index("settlementId")],
)
internal data class TourRouteRow(
    @PrimaryKey val id: String, val settlementId: String, val title: String, val indoor: Boolean,
    val isDefault: Boolean, val sortOrder: Int,
)

@Entity(
    tableName = "tour_stops", primaryKeys = ["routeId", "position"],
    foreignKeys = [
        ForeignKey(entity = TourRouteRow::class, parentColumns = ["id"], childColumns = ["routeId"], onDelete = ForeignKey.CASCADE),
        ForeignKey(entity = PlaceRow::class, parentColumns = ["id"], childColumns = ["placeId"]),
    ],
    indices = [Index("placeId")],
)
internal data class TourStopRow(val routeId: String, val position: Int, val placeId: String)

@Entity(
    tableName = "favorites",
    foreignKeys = [ForeignKey(entity = PlaceRow::class, parentColumns = ["id"], childColumns = ["placeId"])],
)
internal data class FavoriteRow(@PrimaryKey val placeId: String, val createdAt: Long)

@Entity(
    tableName = "saved_routes",
    foreignKeys = [ForeignKey(entity = TourRouteRow::class, parentColumns = ["id"], childColumns = ["routeId"])],
    indices = [Index("routeId")],
)
internal data class SavedRouteRow(@PrimaryKey val id: String, val routeId: String, val createdAt: Long)

@Entity(tableName = "catalog_revision")
internal data class CatalogRevisionRow(@PrimaryKey val id: Int = 0, val version: Int)

@Dao
internal interface CatalogDao {
    @Query("SELECT placeId FROM favorites ORDER BY createdAt DESC")
    fun favorites(): kotlinx.coroutines.flow.Flow<List<String>>

    @Upsert suspend fun addFavorite(row: FavoriteRow)

    @Query("DELETE FROM favorites WHERE placeId = :placeId")
    suspend fun removeFavorite(placeId: String)

    @Query("SELECT routeId FROM saved_routes ORDER BY createdAt DESC")
    fun savedRoutes(): kotlinx.coroutines.flow.Flow<List<String>>

    @Upsert suspend fun saveRoute(row: SavedRouteRow)

    @Query("DELETE FROM saved_routes WHERE id = :id")
    suspend fun removeSavedRoute(id: String)

    @Query("SELECT version FROM catalog_revision WHERE id = 0")
    suspend fun revision(): Int?

    @Upsert suspend fun upsertRegions(rows: List<RegionRow>)
    @Upsert suspend fun upsertDistricts(rows: List<DistrictRow>)
    @Upsert suspend fun upsertSettlements(rows: List<SettlementRow>)
    @Upsert suspend fun upsertCategories(rows: List<CategoryRow>)
    @Upsert suspend fun upsertPlaces(rows: List<PlaceRow>)
    @Upsert suspend fun upsertTours(rows: List<TourRouteRow>)
    @Upsert suspend fun setRevision(row: CatalogRevisionRow)

    @Query("DELETE FROM tour_stops WHERE routeId = :routeId")
    suspend fun deleteStops(routeId: String)
    @Insert suspend fun insertStops(rows: List<TourStopRow>)

    @Query("SELECT * FROM regions") suspend fun regions(): List<RegionRow>
    @Query("SELECT * FROM districts") suspend fun districts(): List<DistrictRow>
    @Query("SELECT * FROM settlements ORDER BY sortOrder, id") suspend fun settlements(): List<SettlementRow>
    @Query("SELECT * FROM categories") suspend fun categories(): List<CategoryRow>
    @Query("SELECT * FROM places ORDER BY sortOrder, id") suspend fun places(): List<PlaceRow>
    @Query("SELECT * FROM tour_routes ORDER BY sortOrder, id") suspend fun tours(): List<TourRouteRow>
    @Query("SELECT * FROM tour_stops ORDER BY position") suspend fun stops(): List<TourStopRow>
}

@Database(
    entities = [
        RegionRow::class, DistrictRow::class, SettlementRow::class, CategoryRow::class, PlaceRow::class,
        TourRouteRow::class, TourStopRow::class, FavoriteRow::class, SavedRouteRow::class, CatalogRevisionRow::class,
    ],
    version = 2,
    autoMigrations = [AutoMigration(from = 1, to = 2)],
)
internal abstract class GuideDatabase : RoomDatabase() {
    abstract fun catalog(): CatalogDao
}
