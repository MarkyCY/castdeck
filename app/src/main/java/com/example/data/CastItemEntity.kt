package com.example.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cast_items",
    indices = [Index(value = ["url"], unique = true)]
)
data class CastItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val url: String,
    val title: String,
    val contentType: String,
    val isLocal: Boolean = false,
    val mimeType: String? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)
