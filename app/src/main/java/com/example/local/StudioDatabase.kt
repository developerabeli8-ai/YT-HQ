package com.example.local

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

@Entity(tableName = "execution_checkpoints")
data class ExecutionCheckpointEntity(
    @PrimaryKey val taskId: String,
    val projectId: String,
    val userId: String,
    val nodeKey: String,
    val executionId: String,
    val status: String,
    val idempotencyKey: String,
    val lastOutputSnippet: String,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface ExecutionCheckpointDao {
    @Query("SELECT * FROM execution_checkpoints WHERE userId = :userId AND projectId = :projectId")
    fun observeProjectCheckpoints(userId: String, projectId: String): Flow<List<ExecutionCheckpointEntity>>

    @Query("SELECT * FROM execution_checkpoints WHERE userId = :userId AND status = 'RUNNING'")
    suspend fun findInterruptedRunningTasks(userId: String): List<ExecutionCheckpointEntity>

    @Query("SELECT * FROM execution_checkpoints WHERE idempotencyKey = :idempotencyKey LIMIT 1")
    suspend fun findByIdempotencyKey(idempotencyKey: String): ExecutionCheckpointEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckpoint(checkpoint: ExecutionCheckpointEntity)

    @Query("DELETE FROM execution_checkpoints WHERE userId = :userId AND projectId = :projectId")
    suspend fun clearProjectCheckpoints(userId: String, projectId: String)
}

@Database(entities = [ExecutionCheckpointEntity::class], version = 1, exportSchema = false)
abstract class StudioRoomDatabase : RoomDatabase() {
    abstract fun checkpointDao(): ExecutionCheckpointDao

    companion object {
        @Volatile
        private var INSTANCE: StudioRoomDatabase? = null

        fun getInstance(context: Context): StudioRoomDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    StudioRoomDatabase::class.java,
                    "yt_agent_studio_checkpoints.db"
                ).build().also { INSTANCE = it }
            }
    }
}
