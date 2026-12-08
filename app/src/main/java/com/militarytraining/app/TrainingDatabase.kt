package com.militarytraining.app

import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "sessions")
data class TrainingSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val day: String,
    val completedAt: Long,
    val durationSeconds: Long,
    val completedSets: Int,
    val completedReps: Int
)

@Dao
interface SessionDao {
    @Insert suspend fun insert(session: TrainingSession)
    @Query("SELECT * FROM sessions ORDER BY completedAt DESC")
    fun observeAll(): Flow<List<TrainingSession>>
    @Query("SELECT COUNT(*) FROM sessions")
    fun count(): Flow<Int>
    @Query("DELETE FROM sessions")
    suspend fun clear()
}

@Database(entities = [TrainingSession::class], version = 1, exportSchema = false)
abstract class TrainingDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao
    companion object {
        @Volatile private var INSTANCE: TrainingDatabase? = null
        fun get(context: Context): TrainingDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(context.applicationContext,
                TrainingDatabase::class.java, "military_training.db").build().also { INSTANCE = it }
        }
    }
}
