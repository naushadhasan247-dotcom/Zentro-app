package com.example.data.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.config.AppConfig

@Entity(tableName = "users")
data class User(
    @PrimaryKey val id: String,
    val email: String,
    val fullName: String,
    val username: String,
    val bio: String,
    val avatarUrl: String,
    val isVerified: Boolean = false,
    val followersDisplay: String = "0",
    val followingDisplay: String = "0",
    val postsDisplay: String = "0",
    val rawFollowers: Long = 0,
    val rawFollowing: Long = 0,
    val rawPosts: Long = 0,
    val isVipAdmin: Boolean = false,
    val isPrivate: Boolean = false,
    val isFollowing: Boolean = false,
    val mobileNumber: String = "",
    val deviceId: String = "",
    val passwordHash: String = "",
    val securityQuestion: String = "",
    val securityAnswer: String = "",
    @ColumnInfo(defaultValue = "0") val isPro: Boolean = false,
    @ColumnInfo(defaultValue = "0") val isGoldVip: Boolean = false
) {
    companion object {
        fun formatFollowers(raw: Long): String {
            return when {
                raw >= 100_000_000L -> "100M"
                raw >= 1_000_000L -> "${raw / 1_000_000L}M"
                raw >= 1_000L -> "${raw / 1_000L}K"
                else -> raw.toString()
            }
        }

        fun createProfile(
            email: String,
            customName: String? = null,
            verified: Boolean = false,
            avatarUrl: String = "",
            authId: String? = null
        ): User {
            val normalized = email.trim().lowercase()
            val handle = normalized.substringBefore("@").replace(".", "_")
            val isAdmin = verified && AppConfig.isAdminEmail(normalized)
            return User(
                id = authId ?: "user_${System.currentTimeMillis()}",
                email = normalized,
                fullName = customName?.takeIf { it.isNotBlank() }
                    ?: handle.replaceFirstChar { it.uppercase() },
                username = handle,
                bio = "",
                avatarUrl = avatarUrl,
                isVerified = verified,
                followersDisplay = "0",
                followingDisplay = "0",
                postsDisplay = "0",
                rawFollowers = 0L,
                rawFollowing = 0L,
                rawPosts = 0L,
                isVipAdmin = isAdmin,
                isPrivate = false,
                isPro = false,
                isGoldVip = false
            )
        }

        fun createUsernameProfile(
            username: String,
            fullName: String,
            passwordHash: String,
            deviceId: String,
            securityQuestion: String,
            securityAnswer: String
        ): User {
            val cleanUsername = username.trim().lowercase().replace(" ", "_")
            return User(
                id = "usr_${cleanUsername}_${System.currentTimeMillis() % 10000}",
                email = "$cleanUsername@nestroflox.local",
                fullName = fullName.trim().ifEmpty { cleanUsername },
                username = cleanUsername,
                bio = "Verified Nestroflox Creator • Hardware Guard 🛡️",
                avatarUrl = "",
                isVerified = false,
                followersDisplay = "0",
                followingDisplay = "0",
                postsDisplay = "0",
                rawFollowers = 0L,
                rawFollowing = 0L,
                rawPosts = 0L,
                isVipAdmin = false,
                isPrivate = false,
                deviceId = deviceId,
                passwordHash = passwordHash,
                securityQuestion = securityQuestion,
                securityAnswer = securityAnswer
            )
        }

        fun createMobileProfile(
            mobileNumber: String,
            fullName: String,
            passwordHash: String,
            deviceId: String,
            securityQuestion: String = "",
            securityAnswer: String = ""
        ): User {
            val cleanPhone = mobileNumber.trim().replace("[^0-9+]".toRegex(), "")
            return User(
                id = "mob_$cleanPhone",
                email = "$cleanPhone@mobile.zentro",
                fullName = fullName.trim().ifEmpty { "User ${cleanPhone.takeLast(4)}" },
                username = cleanPhone,
                bio = "Verified 4K Mobile User 📱 • Hardware Guard",
                avatarUrl = "",
                isVerified = false,
                followersDisplay = "0",
                followingDisplay = "0",
                postsDisplay = "0",
                rawFollowers = 0L,
                rawFollowing = 0L,
                rawPosts = 0L,
                isVipAdmin = false,
                isPrivate = false,
                mobileNumber = cleanPhone,
                deviceId = deviceId,
                passwordHash = passwordHash,
                securityQuestion = securityQuestion,
                securityAnswer = securityAnswer
            )
        }

        fun createGuestProfile(): User {
            return User(
                id = "guest_unauthenticated",
                email = "",
                fullName = "Guest Explorer",
                username = "guest",
                bio = "Nestroflox 4K Studio • Please sign in to authenticate",
                avatarUrl = "",
                isVerified = false,
                followersDisplay = "0",
                followingDisplay = "0",
                postsDisplay = "0",
                rawFollowers = 0L,
                rawFollowing = 0L,
                rawPosts = 0L,
                isVipAdmin = false,
                isPrivate = false
            )
        }
    }
}
