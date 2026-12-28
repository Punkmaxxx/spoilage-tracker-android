package com.grocerysuite.core.data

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
import org.json.JSONObject

@Entity(tableName = "cache_entries")
data class CacheEntity(
    @PrimaryKey @androidx.room.ColumnInfo(name = "cache_key") val key: String,
    val json: String,
    val updatedAt: Long
)

@Entity(tableName = "outbox_ops")
data class OutboxEntity(
    @PrimaryKey val opId: String,
    val method: String,
    val path: String,
    val bodyJson: String,
    val createdAt: Long,
    val attempts: Int = 0,
    val lastError: String = ""
)

@Dao
interface CacheDao {
    @Query("SELECT json FROM cache_entries WHERE cache_key = :key")
    suspend fun get(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(entity: CacheEntity)

    @Query("DELETE FROM cache_entries WHERE cache_key = :key")
    suspend fun remove(key: String)

    @Query("DELETE FROM cache_entries")
    suspend fun clear()
}

@Dao
interface OutboxDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(op: OutboxEntity)

    @Query("SELECT * FROM outbox_ops ORDER BY createdAt ASC, opId ASC")
    suspend fun listAll(): List<OutboxEntity>

    @Query("DELETE FROM outbox_ops WHERE opId = :opId")
    suspend fun delete(opId: String)

    @Query("UPDATE outbox_ops SET attempts = attempts + 1, lastError = :error WHERE opId = :opId")
    suspend fun bumpAttempt(opId: String, error: String)

    @Query("SELECT COUNT(*) FROM outbox_ops")
    fun observeCount(): Flow<Int>

    @Query("DELETE FROM outbox_ops")
    suspend fun clear()
}

@Database(entities = [CacheEntity::class, OutboxEntity::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun cacheDao(): CacheDao
    abstract fun outboxDao(): OutboxDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "grocery_core.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}

class CacheStore(private val db: AppDatabase) {
    suspend fun getJson(key: String): JSONObject? {
        val raw = db.cacheDao().get(key) ?: return null
        return try {
            JSONObject(raw)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun putJson(key: String, raw: JSONObject) {
        db.cacheDao().put(CacheEntity(key, raw.toString(), System.currentTimeMillis()))
    }

    suspend fun remove(key: String) = db.cacheDao().remove(key)

    suspend fun clear() = db.cacheDao().clear()
}
