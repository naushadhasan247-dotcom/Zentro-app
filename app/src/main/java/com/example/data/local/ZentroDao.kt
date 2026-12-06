package com.example.data.local

import androidx.room.*
import com.example.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface ZentroDao {
    // User Queries
    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    fun getUserByEmail(email: String): Flow<User?>

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun findUserByEmail(email: String): User?

    @Query("SELECT * FROM users WHERE username = :username LIMIT 1")
    suspend fun getUserByUsername(username: String): User?

    @Query("SELECT * FROM users WHERE mobileNumber = :mobileNumber OR username = :mobileNumber OR id = :mobileNumber LIMIT 1")
    suspend fun getUserByMobile(mobileNumber: String): User?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun getUserById(userId: String): User?

    @Query("SELECT COUNT(*) FROM users WHERE deviceId = :deviceId AND deviceId != ''")
    suspend fun getAccountCountForDevice(deviceId: String): Int

    @Query("SELECT * FROM users WHERE isVipAdmin = 1 LIMIT 1")
    fun getVipAdminUser(): Flow<User?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    @Update
    suspend fun updateUser(user: User)

    @Query("SELECT * FROM users WHERE username LIKE '%' || :query || '%' OR fullName LIKE '%' || :query || '%' OR email LIKE '%' || :query || '%'")
    fun searchUsers(query: String): Flow<List<User>>

    @Query("SELECT * FROM users")
    fun getAllUsers(): Flow<List<User>>

    // Chat Queries
    @Query("SELECT * FROM chat_sessions ORDER BY timestamp DESC")
    fun getAllChatSessions(): Flow<List<ChatSession>>

    @Query("SELECT * FROM chat_sessions WHERE id = :sessionId LIMIT 1")
    suspend fun getChatSessionById(sessionId: String): ChatSession?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatSession(session: ChatSession)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatSessions(sessions: List<ChatSession>)

    @Update
    suspend fun updateChatSession(session: ChatSession)

    @Query("SELECT * FROM chat_messages WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    fun getMessagesForSession(sessionId: String): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChatMessage(message: ChatMessage)

    @Query("DELETE FROM chat_messages WHERE sessionId = :sessionId")
    suspend fun deleteMessagesForSession(sessionId: String)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteChatMessage(messageId: String)

    @Query("DELETE FROM chat_sessions WHERE id = :sessionId")
    suspend fun deleteChatSession(sessionId: String)

    // Reels Queries
    @Query("SELECT * FROM reels ORDER BY timestamp DESC")
    fun getAllReels(): Flow<List<Reel>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReels(reels: List<Reel>)

    @Update
    suspend fun updateReel(reel: Reel)

    @Query("DELETE FROM reels WHERE id = :id")
    suspend fun deleteReel(id: String)

    // Stories Queries
    @Query("SELECT * FROM stories ORDER BY timestamp DESC")
    fun getAllStories(): Flow<List<Story>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStories(stories: List<Story>)

    // One-time cleanup of demo rows from older builds
    @Query("DELETE FROM chat_messages WHERE sessionId IN ('chat_shehzadi','chat_kashish','chat_mr_qaish','chat_ncc_girl','chat_mohammad_sheikh','chat_gemini_ai','chat_naushad_vip','chat_faceswap_ai')")
    suspend fun deleteDemoMessages()

    @Query("DELETE FROM chat_sessions WHERE id IN ('chat_shehzadi','chat_kashish','chat_mr_qaish','chat_ncc_girl','chat_mohammad_sheikh','chat_gemini_ai','chat_naushad_vip','chat_faceswap_ai')")
    suspend fun deleteDemoChats()

    @Query("DELETE FROM reels WHERE id IN ('reel_1','reel_2','reel_3')")
    suspend fun deleteDemoReels()

    @Query("DELETE FROM stories WHERE id IN ('story_vip','story_faceswap','story_elena')")
    suspend fun deleteDemoStories()

    @Query("DELETE FROM follows WHERE followerId IN ('usr_kashish','usr_zoya','usr_karan','usr_mohammad','usr_shehzadi','usr_ncc','usr_qaish') OR followeeId IN ('usr_kashish','usr_zoya','usr_karan','usr_mohammad','usr_shehzadi','usr_ncc','usr_qaish')")
    suspend fun deleteDemoFollows()

    @Query("DELETE FROM users WHERE id IN ('usr_kashish','usr_zoya','usr_karan','usr_mohammad','usr_shehzadi','usr_ncc','usr_qaish','vip_admin_naushad')")
    suspend fun deleteDemoUsers()

    // Follow graph
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFollow(follow: Follow)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFollows(follows: List<Follow>)

    @Query("DELETE FROM follows WHERE followerId = :userId")
    suspend fun deleteFollowingEdges(userId: String)

    @Query("DELETE FROM follows WHERE followeeId = :userId")
    suspend fun deleteFollowerEdges(userId: String)

    @Query("DELETE FROM follows WHERE followerId = :followerId AND followeeId = :followeeId")
    suspend fun deleteFollow(followerId: String, followeeId: String)

    @Query("SELECT COUNT(*) FROM follows WHERE followerId = :followerId AND followeeId = :followeeId")
    suspend fun followExists(followerId: String, followeeId: String): Int

    @Query("SELECT followeeId FROM follows WHERE followerId = :userId")
    fun getFollowingIds(userId: String): Flow<List<String>>

    @Query("SELECT followerId FROM follows WHERE followeeId = :userId")
    fun getFollowerIds(userId: String): Flow<List<String>>

    @Query("SELECT u.* FROM users u INNER JOIN follows f ON f.followerId = u.id WHERE f.followeeId = :userId ORDER BY f.timestamp DESC")
    fun getFollowers(userId: String): Flow<List<User>>

    @Query("SELECT u.* FROM users u INNER JOIN follows f ON f.followeeId = u.id WHERE f.followerId = :userId ORDER BY f.timestamp DESC")
    fun getFollowing(userId: String): Flow<List<User>>
}
