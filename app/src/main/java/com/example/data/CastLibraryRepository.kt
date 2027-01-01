package com.example.data

import com.example.core.CastContentType
import kotlinx.coroutines.flow.Flow

/**
 * Repositorio local de favoritos e historial respaldado exclusivamente por Room.
 */
class CastLibraryRepository(
    private val dao: CastItemDao
) {
    val favorites: Flow<List<CastItemEntity>> = dao.observeFavorites()
    val history: Flow<List<CastItemEntity>> = dao.observeHistory()
    val allItems: Flow<List<CastItemEntity>> = dao.observeAll()

    suspend fun recordCast(
        url: String,
        title: String,
        contentType: CastContentType,
        isLocal: Boolean = false,
        mimeType: String? = null
    ) {
        val now = System.currentTimeMillis()
        val existing = dao.findByUrl(url)
        val entity = if (existing != null) {
            existing.copy(
                title = title.ifBlank { existing.title },
                contentType = contentType.id,
                isLocal = isLocal,
                mimeType = mimeType ?: existing.mimeType,
                playCount = existing.playCount + 1,
                lastPlayedAt = now
            )
        } else {
            CastItemEntity(
                url = url,
                title = title.ifBlank { contentType.displayLabel },
                contentType = contentType.id,
                isLocal = isLocal,
                mimeType = mimeType,
                isFavorite = false,
                playCount = 1,
                lastPlayedAt = now,
                createdAt = now
            )
        }
        dao.upsert(entity)
    }

    suspend fun toggleFavorite(
        url: String,
        title: String,
        contentType: CastContentType,
        isLocal: Boolean = false,
        mimeType: String? = null
    ): Boolean {
        val existing = dao.findByUrl(url)
        return if (existing != null) {
            val nextFav = !existing.isFavorite
            dao.setFavorite(existing.id, nextFav)
            nextFav
        } else {
            dao.upsert(
                CastItemEntity(
                    url = url,
                    title = title.ifBlank { contentType.displayLabel },
                    contentType = contentType.id,
                    isLocal = isLocal,
                    mimeType = mimeType,
                    isFavorite = true,
                    playCount = 0,
                    lastPlayedAt = 0L,
                    createdAt = System.currentTimeMillis()
                )
            )
            true
        }
    }

    suspend fun toggleFavoriteById(item: CastItemEntity): Boolean {
        val nextFav = !item.isFavorite
        dao.setFavorite(item.id, nextFav)
        return nextFav
    }

    suspend fun deleteById(id: Long) {
        dao.deleteById(id)
    }

    suspend fun clearHistory() {
        dao.clearNonFavoriteHistory()
        dao.resetHistoryTimestampsOnFavorites()
    }
}
