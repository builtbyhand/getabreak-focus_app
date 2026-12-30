package com.getabreak.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SocialDao {
    @Query("SELECT * FROM friend_connections ORDER BY updatedAtMs DESC")
    fun observeAllConnections(): Flow<List<FriendConnection>>

    @Query("SELECT * FROM friend_connections WHERE user_id = :userId LIMIT 1")
    suspend fun getByUserId(userId: String): FriendConnection?

    @Query("SELECT * FROM friend_connections WHERE username = :username LIMIT 1")
    suspend fun getByUsername(username: String): FriendConnection?

    @Query("SELECT * FROM friend_connections WHERE friendCode = :friendCode LIMIT 1")
    suspend fun getByFriendCode(friendCode: String): FriendConnection?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConnection(connection: FriendConnection)

    @Query("DELETE FROM friend_connections WHERE user_id = :userId")
    suspend fun deleteConnection(userId: String)

    @Query("SELECT * FROM accountability_challenges ORDER BY createdAtMs DESC")
    fun observeChallenges(): Flow<List<AccountabilityChallenge>>

    @Query("SELECT * FROM accountability_challenges WHERE challenge_id = :challengeId LIMIT 1")
    suspend fun getChallenge(challengeId: String): AccountabilityChallenge?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChallenge(challenge: AccountabilityChallenge)

    @Query("DELETE FROM accountability_challenges WHERE challenge_id = :challengeId")
    suspend fun deleteChallenge(challengeId: String)
}
