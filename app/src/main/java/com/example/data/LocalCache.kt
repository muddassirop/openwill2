package com.example.data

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

@Entity(tableName = "cached_workspaces")
data class CachedWorkspaceEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val name: String,
    val description: String,
    val language: String,
    val branch: String,
    val inviteCode: String,
    val memberUidsCsv: String,
    val memberEmailsCsv: String,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_files")
data class CachedFileEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val ownerId: String,
    val memberUidsCsv: String,
    val path: String,
    val name: String,
    val language: String,
    val content: String,
    val lastEditedBy: String,
    val lastEditedByName: String,
    val version: Long,
    val pendingSync: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_tasks")
data class CachedTaskEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val notes: String,
    val status: String,
    val priority: String,
    val workspaceId: String,
    val pendingSync: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_threads")
data class CachedThreadEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val preview: String,
    val modelLabel: String,
    val pinned: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_thread_messages")
data class CachedThreadMessageEntity(
    @PrimaryKey val id: String,
    val threadId: String,
    val userId: String,
    val role: String,
    val content: String,
    val modelLabel: String,
    val attachmentsJoined: String,
    val createdAtMillis: Long
)

@Entity(tableName = "cached_providers")
data class CachedProviderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val baseUrl: String,
    val modelId: String,
    val modelsJoined: String,
    val protocol: String,
    val enabled: Boolean,
    val updatedAtMillis: Long
)

@Dao
interface VeloCacheDao {
    @Query("SELECT * FROM cached_workspaces ORDER BY updatedAtMillis DESC")
    fun observeWorkspaces(): Flow<List<CachedWorkspaceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaces(items: List<CachedWorkspaceEntity>)

    @Query("DELETE FROM cached_workspaces WHERE id = :id")
    suspend fun deleteWorkspace(id: String)

    @Query("SELECT * FROM cached_files WHERE workspaceId = :workspaceId ORDER BY path ASC")
    fun observeFiles(workspaceId: String): Flow<List<CachedFileEntity>>

    @Query("SELECT * FROM cached_files WHERE pendingSync = 1")
    suspend fun getPendingFiles(): List<CachedFileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFiles(items: List<CachedFileEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFile(item: CachedFileEntity)

    @Query("DELETE FROM cached_files WHERE id = :fileId")
    suspend fun deleteFile(fileId: String)

    @Query("SELECT * FROM cached_tasks WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeTasks(userId: String): Flow<List<CachedTaskEntity>>

    @Query("SELECT * FROM cached_tasks WHERE userId = :userId AND pendingSync = 1")
    suspend fun getPendingTasks(userId: String): List<CachedTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTasks(items: List<CachedTaskEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTask(item: CachedTaskEntity)

    @Query("DELETE FROM cached_tasks WHERE id = :taskId")
    suspend fun deleteTask(taskId: String)

    @Query("SELECT COUNT(*) FROM cached_files WHERE pendingSync = 1")
    fun observePendingFileCount(): Flow<Int>

    // --- CHAT HISTORY THREADS ---
    @Query("SELECT * FROM cached_threads WHERE userId = :userId ORDER BY pinned DESC, updatedAtMillis DESC")
    fun observeThreads(userId: String): Flow<List<CachedThreadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThread(item: CachedThreadEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreads(items: List<CachedThreadEntity>)

    @Query("DELETE FROM cached_threads WHERE id = :threadId")
    suspend fun deleteThread(threadId: String)

    @Query("SELECT * FROM cached_thread_messages WHERE threadId = :threadId ORDER BY createdAtMillis ASC")
    fun observeThreadMessages(threadId: String): Flow<List<CachedThreadMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreadMessage(item: CachedThreadMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertThreadMessages(items: List<CachedThreadMessageEntity>)

    @Query("DELETE FROM cached_thread_messages WHERE threadId = :threadId")
    suspend fun deleteMessagesForThread(threadId: String)

    @Query(
        "SELECT DISTINCT threadId FROM cached_thread_messages " +
            "WHERE userId = :userId AND LOWER(content) LIKE '%' || LOWER(:query) || '%'"
    )
    suspend fun searchThreadIds(userId: String, query: String): List<String>

    // --- LOCAL PROVIDERS & DISCOVERED MODELS ---
    @Query("SELECT * FROM cached_providers WHERE userId = :userId ORDER BY name ASC")
    fun observeProviders(userId: String): Flow<List<CachedProviderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProvider(item: CachedProviderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProviders(items: List<CachedProviderEntity>)

    @Query("DELETE FROM cached_providers WHERE id = :providerId")
    suspend fun deleteProvider(providerId: String)
}

@Database(
    entities = [
        CachedWorkspaceEntity::class,
        CachedFileEntity::class,
        CachedTaskEntity::class,
        CachedThreadEntity::class,
        CachedThreadMessageEntity::class,
        CachedProviderEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VeloCodeDatabase : RoomDatabase() {
    abstract fun cacheDao(): VeloCacheDao

    companion object {
        @Volatile
        private var instance: VeloCodeDatabase? = null

        fun getInstance(context: Context): VeloCodeDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VeloCodeDatabase::class.java,
                    "openwill_local_db.db"
                ).fallbackToDestructiveMigration().build().also { instance = it }
            }
    }
}
