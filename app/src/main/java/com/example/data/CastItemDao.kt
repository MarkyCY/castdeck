package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CastItemDao {

    @Query("SELECT * FROM cast_items WHERE isFavorite = 1 ORDER BY lastPlayedAt DESC, createdAt DESC")
    fun observeFavorites(): Flow<List<CastItemEntity>>

    @Query("SELECT * FROM cast_items WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC")
    fun observeHistory(): Flow<List<CastItemEntity>>

    @Query("SELECT * FROM cast_items ORDER BY lastPlayedAt DESC, createdAt DESC")
    fun observeAll(): Flow<List<CastItemEntity>>

    @Query("SELECT * FROM cast_items WHERE url = :url LIMIT 1")
    suspend fun findByUrl(url: String): CastItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: CastItemEntity): Long

    @Query("UPDATE cast_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM cast_items WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cast_items WHERE isFavorite = 0")
    suspend fun clearNonFavoriteHistory()

    @Query("UPDATE cast_items SET lastPlayedAt = 0, playCount = 0 WHERE isFavorite = 1")
    suspend fun resetHistoryTimestampsOnFavorites()
}
