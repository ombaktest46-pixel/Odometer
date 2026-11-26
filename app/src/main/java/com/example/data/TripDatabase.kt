package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.GpsAccuracyFilter
import com.example.model.MaintenanceSummary
import com.example.model.MaintenanceThresholds
import com.example.model.MaintenanceType
import com.example.model.PowerMode
import com.example.model.RoutePoint
import com.example.model.RouteMilestone
import com.example.model.SensitivityLevel
import com.example.model.SpeedUnit
import com.example.model.SpeedAlertMode
import com.example.model.ThemeMode
import com.example.model.WidgetThemeStyle
import com.example.model.MilestoneInterval
import com.example.model.calculateMaintenanceSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "trips")
data class TripEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val distanceKm: Double,
    val durationSeconds: Long,
    val avgSpeedKmh: Float,
    val maxSpeedKmh: Float,
    val startCoordLabel: String,
    val endCoordLabel: String,
    val routePointsJson: String,
    val isSimulated: Boolean = false,
    val minMovingSpeedKmh: Float = 0f,
    val rawPointCount: Int = 0
)

@Entity(
    tableName = "exploration_points",
    indices = [Index(value = ["tripId"]), Index(value = ["timestampMillis"]), Index(value = ["latitude", "longitude"])]
)
data class ExplorationPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tripId: Long?,
    val sessionStartMillis: Long,
    val sequence: Int,
    val latitude: Double,
    val longitude: Double,
    val speedKmh: Float,
    val timestampMillis: Long,
    val startsNewSegment: Boolean
)

@Entity(
    tableName = "milestones",
    indices = [Index(value = ["tripId"]), Index(value = ["sessionStartMillis"])]
)
data class MilestoneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val tripId: Long?,
    val sessionStartMillis: Long,
    val distanceMeters: Int,
    val latitude: Double,
    val longitude: Double,
    val timestampMillis: Long
)

@Entity(tableName = "maintenance_items")
data class MaintenanceItemEntity(
    @PrimaryKey val type: String,
    val yellowThresholdKm: Double,
    val orangeThresholdKm: Double,
    val redThresholdKm: Double,
    val lastServiceOdometerKm: Double,
    val lastServiceAtMillis: Long,
    val optionalIntervalDays: Int?
)

@Entity(tableName = "maintenance_history", indices = [Index(value = ["type"]), Index(value = ["performedAtMillis"])])
data class MaintenanceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: String,
    val performedAtOdometerKm: Double,
    val performedAtMillis: Long,
    val note: String
)

@Entity(tableName = "fuel_configs", indices = [Index(value = ["effectiveFromMillis"], unique = true)])
data class FuelConfigEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val effectiveFromMillis: Long,
    val kmPerLiter: Double,
    val pricePerLiter: Double,
    val fuelType: String?
)

@Dao
interface TripDao {
    @Query("SELECT * FROM trips ORDER BY startTimeMillis DESC")
    fun getAllTripsFlow(): Flow<List<TripEntity>>

    @Query("SELECT * FROM trips ORDER BY startTimeMillis DESC")
    suspend fun getAllTripsOnce(): List<TripEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTrip(trip: TripEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllTrips(trips: List<TripEntity>)

    @Query("DELETE FROM trips WHERE id = :tripId")
    suspend fun deleteTripById(tripId: Long)

    @Query("DELETE FROM trips WHERE isSimulated = 1")
    suspend fun deleteSimulatedTrips()

    @Query("DELETE FROM trips")
    suspend fun deleteAllTrips()
}

@Dao
interface V2Dao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExplorationPoints(points: List<ExplorationPointEntity>)

    @Query("SELECT * FROM exploration_points ORDER BY sessionStartMillis, sequence")
    fun getExplorationPointsFlow(): Flow<List<ExplorationPointEntity>>

    @Query("SELECT * FROM exploration_points ORDER BY sessionStartMillis, sequence")
    suspend fun getExplorationPointsOnce(): List<ExplorationPointEntity>

    @Query("DELETE FROM exploration_points")
    suspend fun deleteAllExplorationPoints()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMilestones(milestones: List<MilestoneEntity>)

    @Query("SELECT * FROM milestones ORDER BY sessionStartMillis, distanceMeters")
    fun getMilestonesFlow(): Flow<List<MilestoneEntity>>

    @Query("SELECT * FROM milestones ORDER BY sessionStartMillis, distanceMeters")
    suspend fun getMilestonesOnce(): List<MilestoneEntity>

    @Query("DELETE FROM milestones")
    suspend fun deleteAllMilestones()

    @Query("SELECT * FROM maintenance_items ORDER BY type")
    fun getMaintenanceItemsFlow(): Flow<List<MaintenanceItemEntity>>

    @Query("SELECT * FROM maintenance_items ORDER BY type")
    suspend fun getMaintenanceItemsOnce(): List<MaintenanceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceItem(item: MaintenanceItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaintenanceItems(items: List<MaintenanceItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaintenanceHistory(entry: MaintenanceHistoryEntity)

    @Query("SELECT * FROM maintenance_history ORDER BY performedAtMillis DESC")
    fun getMaintenanceHistoryFlow(): Flow<List<MaintenanceHistoryEntity>>

    @Query("SELECT * FROM maintenance_history ORDER BY performedAtMillis DESC")
    suspend fun getMaintenanceHistoryOnce(): List<MaintenanceHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMaintenanceHistoryEntries(entries: List<MaintenanceHistoryEntity>)

    @Query("SELECT * FROM fuel_configs ORDER BY effectiveFromMillis DESC")
    fun getFuelConfigsFlow(): Flow<List<FuelConfigEntity>>

    @Query("SELECT * FROM fuel_configs ORDER BY effectiveFromMillis DESC")
    suspend fun getFuelConfigsOnce(): List<FuelConfigEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelConfig(config: FuelConfigEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFuelConfigs(configs: List<FuelConfigEntity>)
}

@Database(
    entities = [
        TripEntity::class,
        ExplorationPointEntity::class,
        MilestoneEntity::class,
        MaintenanceItemEntity::class,
        MaintenanceHistoryEntity::class,
        FuelConfigEntity::class
    ],
    version = 2,
    exportSchema = true
)
abstract class MotoOdoDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun v2Dao(): V2Dao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE trips ADD COLUMN minMovingSpeedKmh REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE trips ADD COLUMN rawPointCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE TABLE IF NOT EXISTS exploration_points (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER, sessionStartMillis INTEGER NOT NULL, sequence INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, speedKmh REAL NOT NULL, timestampMillis INTEGER NOT NULL, startsNewSegment INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exploration_points_tripId ON exploration_points (tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exploration_points_timestampMillis ON exploration_points (timestampMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_exploration_points_latitude_longitude ON exploration_points (latitude, longitude)")
                db.execSQL("CREATE TABLE IF NOT EXISTS milestones (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, tripId INTEGER, sessionStartMillis INTEGER NOT NULL, distanceMeters INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, timestampMillis INTEGER NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_tripId ON milestones (tripId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_milestones_sessionStartMillis ON milestones (sessionStartMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS maintenance_items (type TEXT NOT NULL, yellowThresholdKm REAL NOT NULL, orangeThresholdKm REAL NOT NULL, redThresholdKm REAL NOT NULL, lastServiceOdometerKm REAL NOT NULL, lastServiceAtMillis INTEGER NOT NULL, optionalIntervalDays INTEGER, PRIMARY KEY(type))")
                db.execSQL("CREATE TABLE IF NOT EXISTS maintenance_history (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, type TEXT NOT NULL, performedAtOdometerKm REAL NOT NULL, performedAtMillis INTEGER NOT NULL, note TEXT NOT NULL)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_maintenance_history_type ON maintenance_history (type)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_maintenance_history_performedAtMillis ON maintenance_history (performedAtMillis)")
                db.execSQL("CREATE TABLE IF NOT EXISTS fuel_configs (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, effectiveFromMillis INTEGER NOT NULL, kmPerLiter REAL NOT NULL, pricePerLiter REAL NOT NULL, fuelType TEXT)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_fuel_configs_effectiveFromMillis ON fuel_configs (effectiveFromMillis)")
            }
        }

        @Volatile private var INSTANCE: MotoOdoDatabase? = null

        fun getInstance(context: Context): MotoOdoDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext,
                MotoOdoDatabase::class.java,
                "moto_odo_trips.db"
            ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
        }
    }
}

object RouteJsonCodec {
    fun encodeRoutePoints(points: List<RoutePoint>): String = points.joinToString(
        prefix = "[",
        postfix = "]",
        separator = ","
    ) { point ->
        """{"lat":${point.lat},"lng":${point.lng},"spd":${point.speedKmh},"ts":${point.timestamp}}"""
    }

    fun decodeRoutePoints(json: String): List<RoutePoint> {
        if (json.isBlank() || json.trim() == "[]") return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val point = array.getJSONObject(index)
                RoutePoint(
                    lat = point.getDouble("lat"),
                    lng = point.getDouble("lng"),
                    speedKmh = point.optDouble("spd", 0.0).toFloat(),
                    timestamp = point.optLong("ts", 0L)
                )
            }
        }.getOrElse { emptyList() }
    }
}

object MilestoneJsonCodec {
    fun encode(milestones: List<RouteMilestone>): String = milestones.joinToString(
        prefix = "[",
        postfix = "]",
        separator = ","
    ) { milestone ->
        """{"m":${milestone.distanceMeters},"lat":${milestone.lat},"lng":${milestone.lng},"ts":${milestone.timestamp}}"""
    }

    fun decode(json: String): List<RouteMilestone> {
        if (json.isBlank() || json.trim() == "[]") return emptyList()
        return runCatching {
            val array = JSONArray(json)
            List(array.length()) { index ->
                val value = array.getJSONObject(index)
                RouteMilestone(
                    distanceMeters = value.getInt("m"),
                    lat = value.getDouble("lat"),
                    lng = value.getDouble("lng"),
                    timestamp = value.getLong("ts")
                )
            }
        }.getOrElse { emptyList() }
    }
}

class TripRepository(
    private val tripDao: TripDao,
    private val v2Dao: V2Dao,
    private val odometerPreferences: OdometerPreferences
) {
    val allTripsFlow: Flow<List<TripEntity>> = tripDao.getAllTripsFlow()
    val explorationPointsFlow: Flow<List<ExplorationPointEntity>> = v2Dao.getExplorationPointsFlow()
    val milestonesFlow: Flow<List<MilestoneEntity>> = v2Dao.getMilestonesFlow()
    val maintenanceHistoryFlow: Flow<List<MaintenanceHistoryEntity>> = v2Dao.getMaintenanceHistoryFlow()
    val fuelConfigsFlow: Flow<List<FuelConfigEntity>> = v2Dao.getFuelConfigsFlow()
    val maintenanceStateFlow: Flow<List<MaintenanceSummary>> = combine(
        v2Dao.getMaintenanceItemsFlow(),
        odometerPreferences.persistedDataFlow
    ) { items, persisted ->
        items.mapNotNull { item ->
            runCatching {
                val type = MaintenanceType.valueOf(item.type)
                calculateMaintenanceSummary(
                    type = type,
                    thresholds = MaintenanceThresholds(item.yellowThresholdKm, item.orangeThresholdKm, item.redThresholdKm),
                    lastServiceOdometerKm = item.lastServiceOdometerKm,
                    lastServiceAtMillis = item.lastServiceAtMillis,
                    optionalIntervalDays = item.optionalIntervalDays,
                    currentOdometerKm = persisted.totalOdometerKm
                )
            }.getOrNull()
        }.sortedBy { it.type.ordinal }
    }

    suspend fun ensureV2Defaults() {
        val snapshot = odometerPreferences.getSnapshot()
        val now = System.currentTimeMillis()
        if (v2Dao.getMaintenanceItemsOnce().isEmpty()) {
            v2Dao.upsertMaintenanceItems(defaultMaintenanceItems(snapshot.totalOdometerKm, now))
        }
        if (v2Dao.getFuelConfigsOnce().isEmpty()) {
            v2Dao.insertFuelConfig(FuelConfigEntity(effectiveFromMillis = now, kmPerLiter = 40.0, pricePerLiter = 10_000.0, fuelType = null))
        }
    }

    suspend fun insertTrip(trip: TripEntity): Long = tripDao.insertTrip(trip)

    @Transaction
    suspend fun insertCompletedTrip(trip: TripEntity, points: List<RoutePoint>, milestones: List<MilestoneEntity>): Long {
        val tripId = tripDao.insertTrip(trip.copy(rawPointCount = points.size))
        if (points.isNotEmpty()) {
            v2Dao.insertExplorationPoints(points.mapIndexed { index, point ->
                ExplorationPointEntity(
                    tripId = tripId,
                    sessionStartMillis = trip.startTimeMillis,
                    sequence = index,
                    latitude = point.lat,
                    longitude = point.lng,
                    speedKmh = point.speedKmh,
                    timestampMillis = point.timestamp,
                    startsNewSegment = index == 0 || point.timestamp - points[index - 1].timestamp > 30_000L
                )
            })
        }
        if (milestones.isNotEmpty()) {
            v2Dao.insertMilestones(milestones.map { it.copy(tripId = tripId) })
        }
        return tripId
    }

    suspend fun deleteSimulatedTrips() = tripDao.deleteSimulatedTrips()
    suspend fun deleteTripById(id: Long) = tripDao.deleteTripById(id)
    suspend fun deleteAllTripsHistoryOnly() = tripDao.deleteAllTrips()
    suspend fun deleteExplorationData() {
        v2Dao.deleteAllExplorationPoints()
        v2Dao.deleteAllMilestones()
    }

    suspend fun upsertMaintenanceItem(item: MaintenanceItemEntity) = v2Dao.upsertMaintenanceItem(item)

    suspend fun maintenanceSummariesOnce(currentOdometerKm: Double): List<MaintenanceSummary> =
        v2Dao.getMaintenanceItemsOnce().mapNotNull { item ->
            runCatching {
                calculateMaintenanceSummary(
                    type = MaintenanceType.valueOf(item.type),
                    thresholds = MaintenanceThresholds(item.yellowThresholdKm, item.orangeThresholdKm, item.redThresholdKm),
                    lastServiceOdometerKm = item.lastServiceOdometerKm,
                    lastServiceAtMillis = item.lastServiceAtMillis,
                    optionalIntervalDays = item.optionalIntervalDays,
                    currentOdometerKm = currentOdometerKm
                )
            }.getOrNull()
        }

    suspend fun resetMaintenance(type: MaintenanceType, currentOdometerKm: Double, note: String = "") {
        val current = v2Dao.getMaintenanceItemsOnce().firstOrNull { it.type == type.name } ?: return
        val now = System.currentTimeMillis()
        v2Dao.insertMaintenanceHistory(MaintenanceHistoryEntity(type = type.name, performedAtOdometerKm = currentOdometerKm, performedAtMillis = now, note = note))
        v2Dao.upsertMaintenanceItem(current.copy(lastServiceOdometerKm = currentOdometerKm, lastServiceAtMillis = now))
    }

    suspend fun setFuelConfig(kmPerLiter: Double, pricePerLiter: Double, fuelType: String?) {
        v2Dao.insertFuelConfig(FuelConfigEntity(effectiveFromMillis = System.currentTimeMillis(), kmPerLiter = kmPerLiter.coerceAtLeast(0.1), pricePerLiter = pricePerLiter.coerceAtLeast(0.0), fuelType = fuelType?.trim()?.takeIf { it.isNotEmpty() }))
    }

    suspend fun exportBackupJson(): String {
        val snapshot = odometerPreferences.getSnapshot()
        val root = JSONObject()
        root.put("app", "MOTO_ODO_BACKUP")
        root.put("version", 2)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("totalOdometerKm", snapshot.totalOdometerKm)
        root.put("tripOdometerKm", snapshot.tripOdometerKm)
        root.put("tripDurationSeconds", snapshot.tripDurationSeconds)
        root.put("tripMaxSpeedKmh", snapshot.tripMaxSpeedKmh.toDouble())
        root.put("settings", JSONObject().apply {
            put("calibrationFactor", snapshot.settings.calibrationFactor.toDouble())
            put("sensitivityLevel", snapshot.settings.sensitivityLevel.name)
            put("gpsAccuracyFilter", snapshot.settings.gpsAccuracyFilter.name)
            put("powerMode", snapshot.settings.powerMode.name)
            put("speedUnit", snapshot.settings.speedUnit.name)
            put("notificationsEnabled", snapshot.settings.notificationsEnabled)
            put("themeMode", snapshot.settings.themeMode.name)
            put("bikeName", snapshot.settings.bikeName)
            put("widgetTheme", snapshot.settings.widgetTheme.name)
            put("speedLimitEnabled", snapshot.settings.isSpeedLimitEnabled)
            put("speedLimitKmh", snapshot.settings.speedLimitKmh.toDouble())
            put("speedAlertMode", snapshot.settings.speedAlertMode.name)
            put("milestoneInterval", snapshot.settings.milestoneInterval.name)
        })
        root.put("trips", JSONArray().apply { tripDao.getAllTripsOnce().forEach { put(it.toJson()) } })
        root.put("explorationPoints", JSONArray().apply { v2Dao.getExplorationPointsOnce().forEach { put(it.toJson()) } })
        root.put("milestones", JSONArray().apply { v2Dao.getMilestonesOnce().forEach { put(it.toJson()) } })
        root.put("maintenance", JSONArray().apply { v2Dao.getMaintenanceItemsOnce().forEach { put(it.toJson()) } })
        root.put("maintenanceHistory", JSONArray().apply { v2Dao.getMaintenanceHistoryOnce().forEach { put(it.toJson()) } })
        root.put("fuelConfigs", JSONArray().apply { v2Dao.getFuelConfigsOnce().forEach { put(it.toJson()) } })
        return root.toString(2)
    }

    suspend fun importBackupJson(jsonString: String): Result<Int> = runCatching {
        val root = JSONObject(jsonString)
        require(root.optString("app") == "MOTO_ODO_BACKUP") { "Format file backup MOTO ODO tidak valid" }
        val settings = root.optJSONObject("settings")
        odometerPreferences.restoreFromBackup(
            totalOdometerKm = root.optDouble("totalOdometerKm", 0.0),
            tripOdometerKm = root.optDouble("tripOdometerKm", 0.0),
            tripDurationSeconds = root.optLong("tripDurationSeconds", 0L),
            tripMaxSpeedKmh = root.optDouble("tripMaxSpeedKmh", 0.0).toFloat(),
            calibrationFactor = settings?.optDouble("calibrationFactor", 1.0)?.toFloat() ?: 1f,
            sensitivityLevel = enumValueOrDefault(settings?.optString("sensitivityLevel"), SensitivityLevel.MEDIUM),
            gpsAccuracyFilter = enumValueOrDefault(settings?.optString("gpsAccuracyFilter"), GpsAccuracyFilter.BALANCED_22M),
            powerMode = enumValueOrDefault(settings?.optString("powerMode"), PowerMode.HIGH_PRECISION),
            speedUnit = enumValueOrDefault(settings?.optString("speedUnit"), SpeedUnit.KMH),
            notificationsEnabled = settings?.optBoolean("notificationsEnabled", true) ?: true,
            themeMode = enumValueOrDefault(settings?.optString("themeMode"), ThemeMode.DARK),
            bikeName = settings?.optString("bikeName", "Motor Saya") ?: "Motor Saya",
            widgetTheme = enumValueOrDefault(settings?.optString("widgetTheme"), WidgetThemeStyle.LAVENDER),
            speedLimitEnabled = settings?.optBoolean("speedLimitEnabled", false) ?: false,
            speedLimitKmh = settings?.optDouble("speedLimitKmh", 80.0)?.toFloat() ?: 80f,
            speedAlertMode = enumValueOrDefault(settings?.optString("speedAlertMode"), SpeedAlertMode.VIBRATE_AND_SOUND),
            milestoneInterval = enumValueOrDefault(settings?.optString("milestoneInterval"), MilestoneInterval.KM1)
        )
        val trips = root.optJSONArray("trips").toObjects { tripFromJson(it) }
        if (trips.isNotEmpty()) tripDao.insertAllTrips(trips)
        root.optJSONArray("explorationPoints").toObjects(::explorationFromJson).takeIf { it.isNotEmpty() }?.let { v2Dao.insertExplorationPoints(it) }
        root.optJSONArray("milestones").toObjects(::milestoneFromJson).takeIf { it.isNotEmpty() }?.let { v2Dao.insertMilestones(it) }
        root.optJSONArray("maintenance").toObjects(::maintenanceFromJson).takeIf { it.isNotEmpty() }?.let { v2Dao.upsertMaintenanceItems(it) }
        root.optJSONArray("maintenanceHistory").toObjects(::maintenanceHistoryFromJson).takeIf { it.isNotEmpty() }?.let { v2Dao.insertMaintenanceHistoryEntries(it) }
        root.optJSONArray("fuelConfigs").toObjects(::fuelConfigFromJson).takeIf { it.isNotEmpty() }?.let { v2Dao.insertFuelConfigs(it) }
        ensureV2Defaults()
        trips.size
    }

    private fun defaultMaintenanceItems(odometerKm: Double, now: Long) = listOf(
        MaintenanceItemEntity(MaintenanceType.OIL.name, 1_000.0, 1_500.0, 2_000.0, odometerKm, now, null),
        MaintenanceItemEntity(MaintenanceType.BRAKE.name, 3_000.0, 4_000.0, 5_000.0, odometerKm, now, null),
        MaintenanceItemEntity(MaintenanceType.TIRE.name, 5_000.0, 7_500.0, 10_000.0, odometerKm, now, null),
        MaintenanceItemEntity(MaintenanceType.SERVICE.name, 2_000.0, 3_000.0, 4_000.0, odometerKm, now, null)
    )
}

private inline fun <T> JSONArray?.toObjects(block: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return List(length()) { index -> block(getJSONObject(index)) }
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String?, default: T): T =
    runCatching { enumValueOf<T>(value.orEmpty()) }.getOrDefault(default)

private fun TripEntity.toJson() = JSONObject().apply {
    put("id", id); put("startTimeMillis", startTimeMillis); put("endTimeMillis", endTimeMillis); put("distanceKm", distanceKm)
    put("durationSeconds", durationSeconds); put("avgSpeedKmh", avgSpeedKmh.toDouble()); put("maxSpeedKmh", maxSpeedKmh.toDouble())
    put("minMovingSpeedKmh", minMovingSpeedKmh.toDouble()); put("startCoordLabel", startCoordLabel); put("endCoordLabel", endCoordLabel)
    put("routePointsJson", routePointsJson); put("isSimulated", isSimulated); put("rawPointCount", rawPointCount)
}

private fun tripFromJson(value: JSONObject) = TripEntity(
    id = value.optLong("id", 0L), startTimeMillis = value.getLong("startTimeMillis"), endTimeMillis = value.getLong("endTimeMillis"), distanceKm = value.getDouble("distanceKm"),
    durationSeconds = value.getLong("durationSeconds"), avgSpeedKmh = value.getDouble("avgSpeedKmh").toFloat(), maxSpeedKmh = value.getDouble("maxSpeedKmh").toFloat(),
    minMovingSpeedKmh = value.optDouble("minMovingSpeedKmh", 0.0).toFloat(), startCoordLabel = value.optString("startCoordLabel", "Rute Tersimpan"),
    endCoordLabel = value.optString("endCoordLabel", "Titik Akhir"), routePointsJson = value.optString("routePointsJson", "[]"), isSimulated = value.optBoolean("isSimulated", false),
    rawPointCount = value.optInt("rawPointCount", RouteJsonCodec.decodeRoutePoints(value.optString("routePointsJson", "[]")).size)
)

private fun ExplorationPointEntity.toJson() = JSONObject().apply { put("tripId", tripId); put("sessionStartMillis", sessionStartMillis); put("sequence", sequence); put("latitude", latitude); put("longitude", longitude); put("speedKmh", speedKmh.toDouble()); put("timestampMillis", timestampMillis); put("startsNewSegment", startsNewSegment) }
private fun explorationFromJson(v: JSONObject) = ExplorationPointEntity(tripId = v.optLong("tripId").takeIf { v.has("tripId") && !v.isNull("tripId") }, sessionStartMillis = v.getLong("sessionStartMillis"), sequence = v.getInt("sequence"), latitude = v.getDouble("latitude"), longitude = v.getDouble("longitude"), speedKmh = v.optDouble("speedKmh", 0.0).toFloat(), timestampMillis = v.getLong("timestampMillis"), startsNewSegment = v.optBoolean("startsNewSegment", false))
private fun MilestoneEntity.toJson() = JSONObject().apply { put("tripId", tripId); put("sessionStartMillis", sessionStartMillis); put("distanceMeters", distanceMeters); put("latitude", latitude); put("longitude", longitude); put("timestampMillis", timestampMillis) }
private fun milestoneFromJson(v: JSONObject) = MilestoneEntity(tripId = v.optLong("tripId").takeIf { v.has("tripId") && !v.isNull("tripId") }, sessionStartMillis = v.getLong("sessionStartMillis"), distanceMeters = v.getInt("distanceMeters"), latitude = v.getDouble("latitude"), longitude = v.getDouble("longitude"), timestampMillis = v.getLong("timestampMillis"))
private fun MaintenanceItemEntity.toJson() = JSONObject().apply { put("type", type); put("yellowThresholdKm", yellowThresholdKm); put("orangeThresholdKm", orangeThresholdKm); put("redThresholdKm", redThresholdKm); put("lastServiceOdometerKm", lastServiceOdometerKm); put("lastServiceAtMillis", lastServiceAtMillis); put("optionalIntervalDays", optionalIntervalDays) }
private fun maintenanceFromJson(v: JSONObject) = MaintenanceItemEntity(v.getString("type"), v.getDouble("yellowThresholdKm"), v.getDouble("orangeThresholdKm"), v.getDouble("redThresholdKm"), v.getDouble("lastServiceOdometerKm"), v.getLong("lastServiceAtMillis"), v.optInt("optionalIntervalDays").takeIf { v.has("optionalIntervalDays") && !v.isNull("optionalIntervalDays") })
private fun MaintenanceHistoryEntity.toJson() = JSONObject().apply { put("type", type); put("performedAtOdometerKm", performedAtOdometerKm); put("performedAtMillis", performedAtMillis); put("note", note) }
private fun maintenanceHistoryFromJson(v: JSONObject) = MaintenanceHistoryEntity(type = v.getString("type"), performedAtOdometerKm = v.getDouble("performedAtOdometerKm"), performedAtMillis = v.getLong("performedAtMillis"), note = v.optString("note"))
private fun FuelConfigEntity.toJson() = JSONObject().apply { put("effectiveFromMillis", effectiveFromMillis); put("kmPerLiter", kmPerLiter); put("pricePerLiter", pricePerLiter); put("fuelType", fuelType) }
private fun fuelConfigFromJson(v: JSONObject) = FuelConfigEntity(effectiveFromMillis = v.getLong("effectiveFromMillis"), kmPerLiter = v.getDouble("kmPerLiter"), pricePerLiter = v.getDouble("pricePerLiter"), fuelType = v.optString("fuelType").takeIf { it.isNotBlank() })
