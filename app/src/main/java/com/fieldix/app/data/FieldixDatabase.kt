package com.fieldix.app.data

import android.content.Context
import android.util.Base64
import androidx.room.Dao
import androidx.room.ColumnInfo
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.withTransaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "waypoints")
data class WaypointEntity(
    @PrimaryKey val wptNo: String,
    val date: String,
    val geologist: String,
    val profileNo: String,
    val xUtm: String,
    val yUtm: String,
    val zUtm: String
)

@Entity(
    tableName = "lithology_records",
    foreignKeys = [ForeignKey(
        entity = WaypointEntity::class,
        parentColumns = ["wptNo"],
        childColumns = ["waypointNo"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["waypointNo"])]
)
data class LithologyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waypointNo: String,
    val lithology: String,
    val colour: String,
    val colourModifier: String,
    val contact: String
)

@Entity(
    tableName = "min_alt_records",
    foreignKeys = [ForeignKey(
        entity = WaypointEntity::class,
        parentColumns = ["wptNo"],
        childColumns = ["waypointNo"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["waypointNo"])]
)
data class MinAltEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waypointNo: String,
    val mineralization: String,
    val altWeak: String,
    val altModerate: String,
    val altStrong: String
)

@Entity(
    tableName = "structural_records",
    foreignKeys = [ForeignKey(
        entity = WaypointEntity::class,
        parentColumns = ["wptNo"],
        childColumns = ["waypointNo"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["waypointNo"])]
)
data class StructuralEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waypointNo: String,
    val structure: String,
    val azimuth: String,
    val dip: String,
    val dipDirection: String,
    val length: String,
    val thickness: String
)

@Entity(
    tableName = "fault_records",
    foreignKeys = [ForeignKey(
        entity = WaypointEntity::class,
        parentColumns = ["wptNo"],
        childColumns = ["waypointNo"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["waypointNo"])]
)
data class FaultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waypointNo: String,
    val typeFault: String,
    val azimuth: String,
    val dip: String,
    val dipDirection: String,
    val rake: String
)

@Entity(
    tableName = "sample_desc_records",
    foreignKeys = [ForeignKey(
        entity = WaypointEntity::class,
        parentColumns = ["wptNo"],
        childColumns = ["waypointNo"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["waypointNo"]), Index(value = ["sampleId"])]
)
data class SampleDescEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val waypointNo: String,
    val sampleId: String,
    val analysisType: String,
    val property: String,
    val picNum: String,
    val description: String
)

@Entity(tableName = "field_points", indices = [Index(value = ["wptNo"], unique = true)])
data class FieldPointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fid: String = "",
    val wptNo: String,
    val date: String = "",
    val geologist: String = "",
    val profileNo: String = "",
    val xUtm: String = "",
    val yUtm: String = "",
    val zUtm: String = "",
    val lithology: String = "",
    val colour: String = "",
    val colourModifier: String = "",
    val contact: String = "",
    val alteration: String = "",
    val weak: String = "",
    val moderate: String = "",
    val strong: String = "",
    val mineral: String = "",
    val structure: String = "",
    val azimuth: String = "",
    val dip: String = "",
    val dipDirection: String = "",
    val length: String = "",
    val thickness: String = "",
    val typeFault: String = "",
    val faultAzimuth: String = "",
    val faultDip: String = "",
    val faultDipDirection: String = "",
    @ColumnInfo(defaultValue = "''") val rake: String = "",
    val anlz: String = "",
    val anlzTyp: String = "",
    @ColumnInfo(defaultValue = "''") val indexMine: String = "",
    val propBhTr: String = "",
    val picNum: String = "",
    val description: String = "",
    @ColumnInfo(defaultValue = "''") val drillName: String = "",
    @ColumnInfo(defaultValue = "''") val drillAzimuth: String = "",
    @ColumnInfo(defaultValue = "''") val drillDepth: String = "",
    @ColumnInfo(defaultValue = "''") val drillDepthActual: String = "",
    @ColumnInfo(defaultValue = "0") val oldWorks: Boolean = false,
    @ColumnInfo(defaultValue = "''") val drillDip: String = ""
)

@Entity(tableName = "migration_state")
data class MigrationStateEntity(
    @PrimaryKey val migrationKey: String,
    val completedAtEpochMs: Long
)

@Dao
interface FieldixDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWaypoint(point: WaypointEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFieldPoint(record: FieldPointEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertNewFieldPoint(record: FieldPointEntity)

    @Query("SELECT EXISTS(SELECT 1 FROM field_points WHERE CAST(wptNo AS INTEGER) = :number)")
    suspend fun hasWaypointNumber(number: Int): Boolean

    @Query("SELECT * FROM field_points ORDER BY CAST(wptNo AS INTEGER)")
    fun observeFieldPoints(): Flow<List<FieldPointEntity>>

    @Query("SELECT * FROM field_points ORDER BY CAST(wptNo AS INTEGER)")
    suspend fun getAllFieldPoints(): List<FieldPointEntity>

    @Query("SELECT * FROM field_points WHERE wptNo = :number LIMIT 1")
    suspend fun getFieldPoint(number: String): FieldPointEntity?

    @Query("DELETE FROM field_points WHERE wptNo = :number")
    suspend fun deleteFieldPoint(number: String)

    @Query("DELETE FROM field_points")
    suspend fun deleteAllFieldPoints()

    @Query("DELETE FROM waypoints")
    suspend fun deleteAllWaypoints()

    @Query("DELETE FROM lithology_records")
    suspend fun deleteAllLithology()

    @Query("DELETE FROM min_alt_records")
    suspend fun deleteAllMinAlt()

    @Query("DELETE FROM structural_records")
    suspend fun deleteAllStructural()

    @Query("DELETE FROM fault_records")
    suspend fun deleteAllFaults()

    @Query("DELETE FROM sample_desc_records")
    suspend fun deleteAllSampleDesc()

    @Transaction
    suspend fun clearAllFieldData() {
        deleteAllFieldPoints()
        deleteAllLithology()
        deleteAllMinAlt()
        deleteAllStructural()
        deleteAllFaults()
        deleteAllSampleDesc()
        deleteAllWaypoints()
    }

    @Update
    suspend fun updateWaypoint(point: WaypointEntity)

    @Query("SELECT * FROM waypoints ORDER BY CAST(wptNo AS INTEGER)")
    fun observeWaypoints(): Flow<List<WaypointEntity>>

    @Query("SELECT * FROM waypoints ORDER BY CAST(wptNo AS INTEGER)")
    suspend fun getWaypoints(): List<WaypointEntity>

    @Query("SELECT * FROM lithology_records ORDER BY id")
    suspend fun getAllLithology(): List<LithologyEntity>

    @Query("SELECT * FROM min_alt_records ORDER BY id")
    suspend fun getAllMinAlt(): List<MinAltEntity>

    @Query("SELECT * FROM structural_records ORDER BY id")
    suspend fun getAllStructural(): List<StructuralEntity>

    @Query("SELECT * FROM fault_records ORDER BY id")
    suspend fun getAllFaults(): List<FaultEntity>

    @Query("SELECT * FROM sample_desc_records ORDER BY id")
    suspend fun getAllSampleDesc(): List<SampleDescEntity>

    @Query("SELECT * FROM waypoints WHERE wptNo = :number LIMIT 1")
    suspend fun getWaypoint(number: String): WaypointEntity?

    @Query("DELETE FROM waypoints WHERE wptNo = :number")
    suspend fun deleteWaypoint(number: String)

    @Insert
    suspend fun insertLithology(record: LithologyEntity): Long

    @Query("DELETE FROM lithology_records WHERE id = :id")
    suspend fun deleteLithology(id: Long)

    @Update
    suspend fun updateLithology(record: LithologyEntity)

    @Query("SELECT * FROM lithology_records ORDER BY id")
    fun observeLithology(): Flow<List<LithologyEntity>>

    @Query("SELECT * FROM lithology_records WHERE waypointNo = :number ORDER BY id")
    fun observeLithologyForPoint(number: String): Flow<List<LithologyEntity>>

    @Insert
    suspend fun insertMinAlt(record: MinAltEntity): Long

    @Query("DELETE FROM min_alt_records WHERE id = :id")
    suspend fun deleteMinAlt(id: Long)

    @Update
    suspend fun updateMinAlt(record: MinAltEntity)

    @Query("SELECT * FROM min_alt_records ORDER BY id")
    fun observeMinAlt(): Flow<List<MinAltEntity>>

    @Query("SELECT * FROM min_alt_records WHERE waypointNo = :number ORDER BY id")
    fun observeMinAltForPoint(number: String): Flow<List<MinAltEntity>>

    @Insert
    suspend fun insertStructural(record: StructuralEntity): Long

    @Query("DELETE FROM structural_records WHERE id = :id")
    suspend fun deleteStructural(id: Long)

    @Update
    suspend fun updateStructural(record: StructuralEntity)

    @Query("SELECT * FROM structural_records ORDER BY id")
    fun observeStructural(): Flow<List<StructuralEntity>>

    @Query("SELECT * FROM structural_records WHERE waypointNo = :number ORDER BY id")
    fun observeStructuralForPoint(number: String): Flow<List<StructuralEntity>>

    @Insert
    suspend fun insertFault(record: FaultEntity): Long

    @Query("DELETE FROM fault_records WHERE id = :id")
    suspend fun deleteFault(id: Long)

    @Update
    suspend fun updateFault(record: FaultEntity)

    @Query("SELECT * FROM fault_records ORDER BY id")
    fun observeFaults(): Flow<List<FaultEntity>>

    @Query("SELECT * FROM fault_records WHERE waypointNo = :number ORDER BY id")
    fun observeFaultsForPoint(number: String): Flow<List<FaultEntity>>

    @Insert
    suspend fun insertSampleDesc(record: SampleDescEntity): Long

    @Transaction
    suspend fun savePointBundle(
        point: WaypointEntity,
        lithology: List<LithologyEntity>,
        minAlt: List<MinAltEntity>,
        structural: List<StructuralEntity>,
        faults: List<FaultEntity>,
        samples: List<SampleDescEntity>
    ) {
        val lith = lithology.firstOrNull()
        val min = minAlt.firstOrNull()
        val struct = structural.firstOrNull()
        val fault = faults.firstOrNull()
        val sample = samples.firstOrNull()
        upsertFieldPoint(
            FieldPointEntity(
                wptNo = point.wptNo,
                date = point.date,
                geologist = point.geologist,
                profileNo = point.profileNo,
                xUtm = point.xUtm,
                yUtm = point.yUtm,
                zUtm = point.zUtm,
                lithology = lith?.lithology.orEmpty(),
                colour = lith?.colour.orEmpty(),
                colourModifier = lith?.colourModifier.orEmpty(),
                contact = lith?.contact.orEmpty(),
                mineral = min?.mineralization.orEmpty(),
                weak = min?.altWeak.orEmpty(),
                moderate = min?.altModerate.orEmpty(),
                strong = min?.altStrong.orEmpty(),
                structure = struct?.structure.orEmpty(),
                azimuth = struct?.azimuth.orEmpty(),
                dip = struct?.dip.orEmpty(),
                dipDirection = struct?.dipDirection.orEmpty(),
                length = struct?.length.orEmpty(),
                thickness = struct?.thickness.orEmpty(),
                typeFault = fault?.typeFault.orEmpty(),
                faultAzimuth = fault?.azimuth.orEmpty(),
                faultDip = fault?.dip.orEmpty(),
                faultDipDirection = fault?.dipDirection.orEmpty(),
                rake = fault?.rake.orEmpty(),
                anlz = sample?.sampleId.orEmpty(),
                anlzTyp = sample?.analysisType.orEmpty(),
                propBhTr = sample?.property.orEmpty(),
                picNum = sample?.picNum.orEmpty(),
                description = sample?.description.orEmpty()
            )
        )
    }

    @Query("DELETE FROM sample_desc_records WHERE id = :id")
    suspend fun deleteSampleDesc(id: Long)

    @Update
    suspend fun updateSampleDesc(record: SampleDescEntity)

    @Query("SELECT * FROM sample_desc_records ORDER BY id")
    fun observeSampleDesc(): Flow<List<SampleDescEntity>>

    @Query("SELECT * FROM sample_desc_records WHERE waypointNo = :number ORDER BY id")
    fun observeSampleDescForPoint(number: String): Flow<List<SampleDescEntity>>

    @Query("SELECT DISTINCT sampleId FROM sample_desc_records ORDER BY sampleId")
    fun observeSampleIds(): Flow<List<String>>

    @Query("SELECT * FROM migration_state WHERE migrationKey = :key LIMIT 1")
    suspend fun getMigrationState(key: String): MigrationStateEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMigrationState(state: MigrationStateEntity)
}

private val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS field_points (
    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    fid TEXT NOT NULL,
    wptNo TEXT NOT NULL,
    date TEXT NOT NULL,
    geologist TEXT NOT NULL,
    profileNo TEXT NOT NULL,
    xUtm TEXT NOT NULL,
    yUtm TEXT NOT NULL,
    zUtm TEXT NOT NULL,
    lithology TEXT NOT NULL,
    colour TEXT NOT NULL,
    colourModifier TEXT NOT NULL,
    contact TEXT NOT NULL,
    alteration TEXT NOT NULL,
    weak TEXT NOT NULL,
    moderate TEXT NOT NULL,
    strong TEXT NOT NULL,
    mineral TEXT NOT NULL,
    structure TEXT NOT NULL,
    azimuth TEXT NOT NULL,
    dip TEXT NOT NULL,
    dipDirection TEXT NOT NULL,
    length TEXT NOT NULL,
    thickness TEXT NOT NULL,
    typeFault TEXT NOT NULL,
    faultAzimuth TEXT NOT NULL,
    faultDip TEXT NOT NULL,
    faultDipDirection TEXT NOT NULL,
    anlz TEXT NOT NULL,
    anlzTyp TEXT NOT NULL,
    indexMine TEXT NOT NULL,
    propBhTr TEXT NOT NULL,
    picNum TEXT NOT NULL,
    description TEXT NOT NULL
)""")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_field_points_wptNo ON field_points(wptNo)")
        db.execSQL("""INSERT OR IGNORE INTO field_points (fid, wptNo, date, geologist, profileNo, xUtm, yUtm, zUtm, lithology, colour, colourModifier, contact, alteration, weak, moderate, strong, mineral, structure, azimuth, dip, dipDirection, length, thickness, typeFault, faultAzimuth, faultDip, faultDipDirection, anlz, anlzTyp, indexMine, propBhTr, picNum, description)
            SELECT '',
                   w.wptNo,
                   w.date,
                   w.geologist,
                   w.profileNo,
                   w.xUtm,
                   w.yUtm,
                   w.zUtm,
                   COALESCE((SELECT lithology FROM lithology_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT colour FROM lithology_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT colourModifier FROM lithology_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT contact FROM lithology_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   '',
                   COALESCE((SELECT altWeak FROM min_alt_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT altModerate FROM min_alt_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT altStrong FROM min_alt_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT mineralization FROM min_alt_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT structure FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT azimuth FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT dip FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT dipDirection FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT length FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT thickness FROM structural_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT typeFault FROM fault_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT azimuth FROM fault_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT dip FROM fault_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT dipDirection FROM fault_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT sampleId FROM sample_desc_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT analysisType FROM sample_desc_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   '',
                   COALESCE((SELECT property FROM sample_desc_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT picNum FROM sample_desc_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), ''),
                   COALESCE((SELECT description FROM sample_desc_records WHERE waypointNo=w.wptNo ORDER BY id LIMIT 1), '')
            FROM waypoints AS w""")
    }
}

private val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN rake TEXT NOT NULL DEFAULT ''")
        db.execSQL("""UPDATE field_points
            SET rake = COALESCE((
                SELECT rake FROM fault_records
                WHERE waypointNo = field_points.wptNo
                ORDER BY id LIMIT 1
            ), '')""")
    }
}

private val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS field_points_new (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            fid TEXT NOT NULL, wptNo TEXT NOT NULL, date TEXT NOT NULL,
            geologist TEXT NOT NULL, profileNo TEXT NOT NULL,
            xUtm TEXT NOT NULL, yUtm TEXT NOT NULL, zUtm TEXT NOT NULL,
            lithology TEXT NOT NULL, colour TEXT NOT NULL, colourModifier TEXT NOT NULL,
            contact TEXT NOT NULL, alteration TEXT NOT NULL, weak TEXT NOT NULL,
            moderate TEXT NOT NULL, strong TEXT NOT NULL, mineral TEXT NOT NULL,
            structure TEXT NOT NULL, azimuth TEXT NOT NULL, dip TEXT NOT NULL,
            dipDirection TEXT NOT NULL, length TEXT NOT NULL, thickness TEXT NOT NULL,
            typeFault TEXT NOT NULL, faultAzimuth TEXT NOT NULL, faultDip TEXT NOT NULL,
            faultDipDirection TEXT NOT NULL, rake TEXT NOT NULL DEFAULT '',
            anlz TEXT NOT NULL, anlzTyp TEXT NOT NULL, propBhTr TEXT NOT NULL,
            picNum TEXT NOT NULL, description TEXT NOT NULL
        )""")
        db.execSQL("""INSERT INTO field_points_new (
            id, fid, wptNo, date, geologist, profileNo, xUtm, yUtm, zUtm,
            lithology, colour, colourModifier, contact, alteration, weak, moderate,
            strong, mineral, structure, azimuth, dip, dipDirection, length, thickness,
            typeFault, faultAzimuth, faultDip, faultDipDirection, rake,
            anlz, anlzTyp, propBhTr, picNum, description
        ) SELECT
            id, fid, wptNo, date, geologist, profileNo, xUtm, yUtm, zUtm,
            lithology, colour, colourModifier, contact, alteration, weak, moderate,
            strong, mineral, structure, azimuth, dip, dipDirection, length, thickness,
            typeFault, faultAzimuth, faultDip, faultDipDirection, rake,
            anlz, anlzTyp, propBhTr, picNum, description
        FROM field_points""")
        db.execSQL("DROP TABLE field_points")
        db.execSQL("ALTER TABLE field_points_new RENAME TO field_points")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_field_points_wptNo ON field_points(wptNo)")
    }
}

private val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN indexMine TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN drillName TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE field_points ADD COLUMN drillAzimuth TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE field_points ADD COLUMN drillDepth TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN drillDepthActual TEXT NOT NULL DEFAULT ''")
    }
}

private val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN oldWorks INTEGER NOT NULL DEFAULT 0")
    }
}

private val MIGRATION_8_9 = object : Migration(8, 9) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE field_points ADD COLUMN drillDip TEXT NOT NULL DEFAULT ''")
    }
}

@Database(
    entities = [
        WaypointEntity::class,
        LithologyEntity::class,
        MinAltEntity::class,
        StructuralEntity::class,
        FaultEntity::class,
        SampleDescEntity::class,
        MigrationStateEntity::class,
        FieldPointEntity::class
    ],
    version = 9,
    exportSchema = false
)
abstract class FieldixDatabase : RoomDatabase() {
    abstract fun fieldixDao(): FieldixDao

    companion object {
        @Volatile private var INSTANCE: FieldixDatabase? = null
        @Volatile private var OPEN_NAME: String? = null

        /** Returns the database of the active project. Switching project opens that project's own file. */
        fun getInstance(context: Context): FieldixDatabase {
            return synchronized(this) {
                val name = ProjectStore.dbName(ProjectStore.activeId(context))
                val current = INSTANCE
                if (current != null && OPEN_NAME == name) {
                    current
                } else {
                    current?.close()
                    Room.databaseBuilder(
                        context.applicationContext,
                        FieldixDatabase::class.java,
                        name
                    ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9)
                        .build()
                        .also {
                            INSTANCE = it
                            OPEN_NAME = name
                        }
                }
            }
        }

        /** Delete only queued project files that are no longer open or active. */
        fun cleanupDeletedProjects(context: Context) = synchronized(this) {
            for (id in ProjectStore.pendingDeletions(context)) {
                if (id == ProjectStore.DEFAULT_ID || id == ProjectStore.activeId(context)) continue
                val name = ProjectStore.dbName(id)
                if (name == OPEN_NAME) continue
                // A failed deletion is retried at the next app start.
                val removed = runCatching {
                    val path = context.getDatabasePath(name)
                    context.deleteDatabase(name)
                    !path.exists() && listOf("-wal", "-shm", "-journal").none {
                        java.io.File(path.path + it).exists()
                    }
                }.getOrDefault(false)
                if (removed) ProjectStore.finishDeletion(context, id)
            }
        }
    }
}

/**
 * Imports the current SharedPreferences records exactly once.
 * The old preferences are deliberately retained as a safety copy.
 */
suspend fun migrateLegacyFieldData(context: Context, database: FieldixDatabase) {
    val dao = database.fieldixDao()
    val migrationKey = "shared_preferences_to_room_v1"

    database.withTransaction {
        if (dao.getMigrationState(migrationKey) != null) return@withTransaction

        val prefs = context.getSharedPreferences("fieldix_local_data", Context.MODE_PRIVATE)

        prefs.getStringSet("wp_points", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 7 && p[0].isNotBlank()) {
                dao.upsertWaypoint(WaypointEntity(p[0], p[1], p[2], p[3], p[4], p[5], p[6]))
            }
        }

        prefs.getStringSet("lithology_records", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 5 && dao.getWaypoint(p[0]) != null) {
                dao.insertLithology(LithologyEntity(
                    waypointNo = p[0], lithology = p[1], colour = p[2],
                    colourModifier = p[3], contact = p[4]
                ))
            }
        }

        prefs.getStringSet("min_alt_records", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 5 && dao.getWaypoint(p[0]) != null) {
                dao.insertMinAlt(MinAltEntity(
                    waypointNo = p[0], mineralization = p[1], altWeak = p[2],
                    altModerate = p[3], altStrong = p[4]
                ))
            }
        }

        prefs.getStringSet("structural_records", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 7 && dao.getWaypoint(p[0]) != null) {
                dao.insertStructural(StructuralEntity(
                    waypointNo = p[0], structure = p[1], azimuth = p[2], dip = p[3],
                    dipDirection = p[4], length = p[5], thickness = p[6]
                ))
            }
        }

        prefs.getStringSet("fault_records", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 6 && dao.getWaypoint(p[0]) != null) {
                dao.insertFault(FaultEntity(
                    waypointNo = p[0], typeFault = p[1], azimuth = p[2], dip = p[3],
                    dipDirection = p[4], rake = p[5]
                ))
            }
        }

        prefs.getStringSet("sample_desc_records", emptySet()).orEmpty().forEach { raw ->
            val p = raw.split("|")
            if (p.size == 5) {
                try {
                    val decoded = p.map { String(Base64.decode(it, Base64.NO_WRAP), Charsets.UTF_8) }
                    if (decoded.size == 5 && dao.getWaypoint(decoded[0]) != null) {
                        dao.insertSampleDesc(SampleDescEntity(
                            waypointNo = decoded[0],
                            sampleId = decoded[1],
                            analysisType = decoded[2],
                            property = decoded[3],
                            picNum = decoded[0],
                            description = decoded[4]
                        ))
                    }
                } catch (_: IllegalArgumentException) {
                    // Ignore a malformed legacy row; leave its original value in preferences.
                }
            }
        }

        // Build the unified one-row-per-waypoint table after legacy preferences are imported.
        dao.getWaypoints().forEach { point ->
            val lith = dao.getAllLithology().firstOrNull { it.waypointNo == point.wptNo }
            val min = dao.getAllMinAlt().firstOrNull { it.waypointNo == point.wptNo }
            val struct = dao.getAllStructural().firstOrNull { it.waypointNo == point.wptNo }
            val fault = dao.getAllFaults().firstOrNull { it.waypointNo == point.wptNo }
            val sample = dao.getAllSampleDesc().firstOrNull { it.waypointNo == point.wptNo }
            dao.upsertFieldPoint(
                FieldPointEntity(
                    wptNo = point.wptNo,
                    date = point.date,
                    geologist = point.geologist,
                    profileNo = point.profileNo,
                    xUtm = point.xUtm,
                    yUtm = point.yUtm,
                    zUtm = point.zUtm,
                    lithology = lith?.lithology.orEmpty(),
                    colour = lith?.colour.orEmpty(),
                    colourModifier = lith?.colourModifier.orEmpty(),
                    contact = lith?.contact.orEmpty(),
                    mineral = min?.mineralization.orEmpty(),
                    weak = min?.altWeak.orEmpty(),
                    moderate = min?.altModerate.orEmpty(),
                    strong = min?.altStrong.orEmpty(),
                    structure = struct?.structure.orEmpty(),
                    azimuth = struct?.azimuth.orEmpty(),
                    dip = struct?.dip.orEmpty(),
                    dipDirection = struct?.dipDirection.orEmpty(),
                    length = struct?.length.orEmpty(),
                    thickness = struct?.thickness.orEmpty(),
                    typeFault = fault?.typeFault.orEmpty(),
                    faultAzimuth = fault?.azimuth.orEmpty(),
                    faultDip = fault?.dip.orEmpty(),
                    faultDipDirection = fault?.dipDirection.orEmpty(),
                    rake = fault?.rake.orEmpty(),
                    anlz = sample?.sampleId.orEmpty(),
                    anlzTyp = sample?.analysisType.orEmpty(),
                    propBhTr = sample?.property.orEmpty(),
                    picNum = sample?.picNum.orEmpty(),
                    description = sample?.description.orEmpty()
                )
            )
        }

        dao.saveMigrationState(MigrationStateEntity(migrationKey, System.currentTimeMillis()))
    }
}
