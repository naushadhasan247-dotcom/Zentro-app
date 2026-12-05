package com.example.data.model

import androidx.room.Entity

/**
 * One row = "followerId follows followeeId".
 * Mutual follow (A->B and B->A) is what unlocks chat and calls.
 */
@Entity(tableName = "follows", primaryKeys = ["followerId", "followeeId"])
data class Follow(
    val followerId: String,
    val followeeId: String,
    val timestamp: Long = System.currentTimeMillis()
)
