package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val configJson: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val configJson: String,
    val customersJson: String,
    val isShopMode: Boolean,
    val totalPages: Int,
    val totalCopies: Int,
    val isRecentPrint: Boolean,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "calibrations")
data class CalibrationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val printerName: String,
    val referenceLengthMm: Double,
    val measuredXMm: Double,
    val measuredYMm: Double,
    val offsetXMm: Double,
    val offsetYMm: Double,
    val isActive: Boolean
)

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PresetEntity>>

    @Query("SELECT COUNT(*) FROM presets")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(preset: PresetEntity): Long

    @Query("DELETE FROM presets WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE isRecentPrint = 1 ORDER BY updatedAt DESC LIMIT 20")
    fun observeRecentPrints(): Flow<List<ProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(project: ProjectEntity): Long

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM projects WHERE isRecentPrint = 1")
    suspend fun clearRecentHistory()
}

@Dao
interface CalibrationDao {
    @Query("SELECT * FROM calibrations ORDER BY id ASC")
    fun observeAll(): Flow<List<CalibrationEntity>>

    @Query("SELECT COUNT(*) FROM calibrations")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: CalibrationEntity): Long

    @Query("UPDATE calibrations SET isActive = 0")
    suspend fun clearActive()

    @Query("UPDATE calibrations SET isActive = 1 WHERE id = :id")
    suspend fun setActive(id: Long)

    @Query("DELETE FROM calibrations WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Database(
    entities = [PresetEntity::class, ProjectEntity::class, CalibrationEntity::class],
    version = 1,
    exportSchema = false
)
abstract class SmartIdDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun projectDao(): ProjectDao
    abstract fun calibrationDao(): CalibrationDao

    companion object {
        @Volatile
        private var instance: SmartIdDatabase? = null

        fun getInstance(context: Context): SmartIdDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SmartIdDatabase::class.java,
                    "smart_id_print.db"
                ).build().also { instance = it }
            }
        }
    }
}
