package com.example.data.local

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

@Entity(tableName = "cached_chats")
data class CachedChatEntity(
    @PrimaryKey val chatId: String,
    val ownerUid: String,
    val title: String,
    val lastMessage: String,
    val lastMessageType: String,
    val unreadCount: Long,
    val groupChat: Boolean,
    val businessChat: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_messages")
data class CachedMessageEntity(
    @PrimaryKey val clientMessageId: String,
    val chatId: String,
    val ownerUid: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val type: String,
    val mediaUri: String,
    val replyToId: String,
    val replyToText: String,
    val status: String,
    val pendingSync: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "nearby_messages")
data class NearbyMessageEntity(
    @PrimaryKey val messageId: String,
    val peerAlias: String,
    val senderToken: String,
    val encryptedPayload: String,
    val plainPreview: String,
    val outgoing: Boolean,
    val status: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "nearby_blocked_tokens")
data class NearbyBlockedEntity(
    @PrimaryKey val token: String,
    val alias: String,
    val blockedAtMillis: Long
)

@Dao
interface OfflineDao {
    @Query("SELECT * FROM cached_chats WHERE ownerUid = :ownerUid ORDER BY updatedAtMillis DESC")
    fun observeChats(ownerUid: String): Flow<List<CachedChatEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertChats(chats: List<CachedChatEntity>)

    @Query("SELECT * FROM cached_messages WHERE chatId = :chatId AND ownerUid = :ownerUid ORDER BY createdAtMillis ASC")
    fun observeMessages(ownerUid: String, chatId: String): Flow<List<CachedMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: CachedMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<CachedMessageEntity>)

    @Query("SELECT * FROM cached_messages WHERE ownerUid = :ownerUid AND pendingSync = 1 ORDER BY createdAtMillis ASC")
    suspend fun getPendingOutbox(ownerUid: String): List<CachedMessageEntity>

    @Query("UPDATE cached_messages SET pendingSync = 0, status = :status WHERE clientMessageId = :clientMessageId")
    suspend fun markSynced(clientMessageId: String, status: String)

    @Query("SELECT COUNT(*) FROM cached_messages WHERE ownerUid = :ownerUid AND pendingSync = 1")
    fun observePendingCount(ownerUid: String): Flow<Int>

    @Query("SELECT * FROM nearby_messages ORDER BY createdAtMillis ASC")
    fun observeNearbyMessages(): Flow<List<NearbyMessageEntity>>

    @Query("SELECT * FROM nearby_messages WHERE peerAlias = :peerAlias ORDER BY createdAtMillis ASC")
    fun observeNearbyMessagesForPeer(peerAlias: String): Flow<List<NearbyMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNearbyMessage(message: NearbyMessageEntity)

    @Query("UPDATE nearby_messages SET status = :status WHERE messageId = :messageId")
    suspend fun updateNearbyStatus(messageId: String, status: String)

    @Query("UPDATE nearby_messages SET syncedToCloud = 1 WHERE messageId = :messageId")
    suspend fun markNearbySynced(messageId: String)

    @Query("SELECT * FROM nearby_messages WHERE syncedToCloud = 0")
    suspend fun getUnsyncedNearbyMessages(): List<NearbyMessageEntity>

    @Query("SELECT * FROM nearby_blocked_tokens")
    fun observeBlockedTokens(): Flow<List<NearbyBlockedEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun blockToken(entity: NearbyBlockedEntity)

    @Query("DELETE FROM nearby_blocked_tokens WHERE token = :token")
    suspend fun unblockToken(token: String)

    @Query("DELETE FROM cached_chats WHERE ownerUid = :ownerUid")
    suspend fun clearUserChats(ownerUid: String)

    @Query("DELETE FROM cached_messages WHERE ownerUid = :ownerUid")
    suspend fun clearUserMessages(ownerUid: String)
}

@Database(
    entities = [
        CachedChatEntity::class,
        CachedMessageEntity::class,
        NearbyMessageEntity::class,
        NearbyBlockedEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun offlineDao(): OfflineDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "aatif_connect_offline.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
