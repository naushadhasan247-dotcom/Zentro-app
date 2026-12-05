package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "reels")
data class Reel(
    @PrimaryKey val id: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatar: String,
    val isAuthorVerified: Boolean,
    val caption: String,
    val audioTitle: String,
    val mediaDrawable: String,
    val likesCount: Long,
    val commentsCount: Long,
    val sharesCount: Long,
    val isLiked: Boolean = false,
    val isSaved: Boolean = false,
    val resolutionLabel: String = "4K UHD • 60FPS",
    val videoDurationSeconds: Int = 15,
    val timestamp: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "''") val videoUrl: String = "",
    @ColumnInfo(defaultValue = "0") val viewsCount: Long = 0
)
