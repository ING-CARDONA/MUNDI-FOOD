package com.example.core.local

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
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_establishments")
data class CachedEstablishmentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val city: String,
    val averagePriceCop: Long,
    val rating: Double,
    val latitude: Double,
    val longitude: Double,
    val cachedAtMillis: Long
)

@Entity(tableName = "recent_searches")
data class RecentSearchEntity(
    @PrimaryKey val queryText: String,
    val searchedAtMillis: Long
)

@Dao
interface MundiDao {
    @Query("SELECT * FROM cached_establishments ORDER BY rating DESC")
    fun observeCachedEstablishments(): Flow<List<CachedEstablishmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEstablishments(items: List<CachedEstablishmentEntity>)

    @Query("DELETE FROM cached_establishments")
    suspend fun clearCachedEstablishments()

    @Transaction
    suspend fun replaceEstablishments(items: List<CachedEstablishmentEntity>) {
        clearCachedEstablishments()
        if (items.isNotEmpty()) {
            upsertEstablishments(items)
        }
    }

    @Query("SELECT * FROM recent_searches ORDER BY searchedAtMillis DESC LIMIT 10")
    fun observeRecentSearches(): Flow<List<RecentSearchEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecentSearch(item: RecentSearchEntity)

    @Query("DELETE FROM recent_searches")
    suspend fun clearRecentSearches()
}

@Database(
    entities = [CachedEstablishmentEntity::class, RecentSearchEntity::class],
    version = 1,
    exportSchema = false
)
abstract class MundiRoomDatabase : RoomDatabase() {
    abstract fun mundiDao(): MundiDao

    companion object {
        @Volatile
        private var INSTANCE: MundiRoomDatabase? = null

        fun getInstance(context: Context): MundiRoomDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MundiRoomDatabase::class.java,
                    "mundi_food_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
