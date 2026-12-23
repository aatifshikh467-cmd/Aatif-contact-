package com.example.data.remote

import android.os.Build
import com.example.data.local.CachedChatEntity
import com.example.data.local.CachedMessageEntity
import com.example.data.local.OfflineDao
import com.example.data.model.AccountType
import com.example.data.model.BlockedUserDoc
import com.example.data.model.CallRecord
import com.example.data.model.CallState
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSummary
import com.example.data.model.DeviceSession
import com.example.data.model.GroupInfo
import com.example.data.model.IceCandidateDoc
import com.example.data.model.MessageStatus
import com.example.data.model.MessageType
import com.example.data.model.PublicUserCard
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Primary Firestore + Room Offline Sync Repository.
 * Always receives a FirebaseFirestore instance configured with R.string.firestore_database_id.
 */
class ChatRepository(
    private val db: FirebaseFirestore,
    private val offlineDao: OfflineDao
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    // region Profile & Onboarding
    fun observeMyProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    /**
     * Retrieves or creates the user's AATIF CONNECT profile keyed strictly by Firebase Auth UID.
     * Never overwrites or duplicates an existing user document.
     */
    suspend fun ensureUserProfileExists(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not authenticated"))
        val uid = user.uid
        val userRef = db.collection("users").document(uid)
        return try {
            val snap = userRef.get().await()
            if (snap.exists()) {
                // Existing user: preserve all data, update presence/lastSeen only
                registerDeviceSession()
                return Result.success(Unit)
            }
            val safeHandle = (user.email?.substringBefore("@")?.lowercase()?.replace(Regex("[^a-z0-9_.]"), "") ?: "user_${uid.take(6)}")
                .take(26)
                .let { if (it.length < 3) "user_${uid.take(5)}" else it }
            val bootstrap = hashMapOf<String, Any>(
                "userId" to uid,
                "displayName" to (user.displayName ?: safeHandle).take(80),
                "username" to safeHandle,
                "email" to (user.email ?: "").take(120),
                "photoUrl" to (user.photoUrl?.toString() ?: "").take(500),
                "bio" to "",
                "country" to "",
                "language" to "en",
                "accountType" to AccountType.INDIVIDUAL.name,
                "onboardingComplete" to false,
                "online" to true,
                "lastSeen" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            userRef.set(bootstrap).await()
            registerDeviceSession()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveProfileAndCompleteOnboarding(profile: UserProfile): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val normalizedUsername = profile.username.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "")
        if (normalizedUsername.length < 3 || normalizedUsername.length > 30) {
            return Result.failure(IllegalArgumentException("Username must be 3–30 characters (letters, numbers, _ or .)."))
        }
        val userRef = db.collection("users").document(uid)
        val publicRef = db.collection("publicProfiles").document(uid)
        val usernameRef = db.collection("usernames").document(normalizedUsername)

        return try {
            val existingUsername = usernameRef.get().await()
            if (existingUsername.exists() && existingUsername.getString("userId") != uid) {
                return Result.failure(IllegalStateException("Username @$normalizedUsername is already taken."))
            }

            val existingUserSnap = userRef.get().await()
            val createdAtValue: Any = existingUserSnap.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()

            val userMap = hashMapOf<String, Any>(
                "userId" to uid,
                "displayName" to profile.displayName.trim().take(80),
                "username" to normalizedUsername,
                "email" to (auth.currentUser?.email ?: profile.email).take(120),
                "photoUrl" to profile.photoUrl.take(500),
                "bio" to profile.bio.trim().take(240),
                "country" to profile.country.trim().take(60),
                "language" to profile.language.take(10),
                "accountType" to profile.accountType,
                "onboardingComplete" to true,
                "online" to true,
                "privacy" to mapOf(
                    "profilePhotoVisibility" to profile.privacy.profilePhotoVisibility,
                    "onlineStatusVisibility" to profile.privacy.onlineStatusVisibility,
                    "lastSeenVisibility" to profile.privacy.lastSeenVisibility,
                    "whoCanMessage" to profile.privacy.whoCanMessage,
                    "whoCanCall" to profile.privacy.whoCanCall,
                    "whoCanAddToGroups" to profile.privacy.whoCanAddToGroups,
                    "readReceipts" to profile.privacy.readReceipts,
                    "disappearingSeconds" to profile.privacy.disappearingSeconds
                ),
                "security" to mapOf(
                    "fingerprintEnabled" to profile.security.fingerprintEnabled,
                    "autoLockSeconds" to profile.security.autoLockSeconds,
                    "hideMessagePreviews" to profile.security.hideMessagePreviews,
                    "screenshotProtection" to profile.security.screenshotProtection,
                    "disappearingDefault" to profile.security.disappearingDefault
                ),
                "business" to mapOf(
                    "businessName" to profile.business.businessName.trim().take(100),
                    "category" to profile.business.category.trim().take(60),
                    "description" to profile.business.description.trim().take(400),
                    "businessEmail" to profile.business.businessEmail.trim().take(120),
                    "website" to profile.business.website.trim().take(200),
                    "location" to profile.business.location.trim().take(120),
                    "workingHours" to profile.business.workingHours.trim().take(80),
                    "supportDetails" to profile.business.supportDetails.trim().take(200),
                    "welcomeMessage" to profile.business.welcomeMessage.trim().take(240),
                    "awayMessage" to profile.business.awayMessage.trim().take(240),
                    "quickReplies" to profile.business.quickReplies.take(10),
                    "catalogue" to profile.business.catalogue.take(20)
                ),
                "themeId" to profile.themeId,
                "accentPreset" to profile.accentPreset,
                "wallpaperId" to profile.wallpaperId,
                "fontScale" to profile.fontScale,
                "bubbleStyle" to profile.bubbleStyle,
                "amoledOverride" to profile.amoledOverride,
                "notifySounds" to profile.notifySounds,
                "notifyCallSounds" to profile.notifyCallSounds,
                "notifyVibration" to profile.notifyVibration,
                "lastSeen" to FieldValue.serverTimestamp(),
                "createdAt" to createdAtValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val publicMap = hashMapOf<String, Any>(
                "userId" to uid,
                "displayName" to (if (profile.accountType == AccountType.BUSINESS.name && profile.business.businessName.isNotBlank()) profile.business.businessName else profile.displayName).trim().take(80),
                "username" to normalizedUsername,
                "photoUrl" to profile.photoUrl.take(500),
                "bio" to profile.bio.trim().take(240),
                "accountType" to profile.accountType,
                "businessCategory" to profile.business.category.trim().take(60),
                "workingHours" to profile.business.workingHours.trim().take(80),
                "online" to true,
                "lastSeen" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val batch = db.batch()
            batch.set(userRef, userMap, SetOptions.merge())
            batch.set(publicRef, publicMap, SetOptions.merge())
            if (!existingUsername.exists()) {
                batch.set(
                    usernameRef,
                    mapOf(
                        "userId" to uid,
                        "username" to normalizedUsername,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            registerDeviceSession()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, userRef.path)
            Result.failure(e)
        }
    }

    suspend fun updatePresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("publicProfiles").document(uid)
                .update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(Unit)
        }
    }

    suspend fun updateThemePreferences(
        themeId: String,
        accentPreset: String,
        wallpaperId: String,
        fontScale: String,
        bubbleStyle: String,
        amoledOverride: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "themeId" to themeId,
                    "accentPreset" to accentPreset,
                    "wallpaperId" to wallpaperId,
                    "fontScale" to fontScale,
                    "bubbleStyle" to bubbleStyle,
                    "amoledOverride" to amoledOverride,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun findUserByUsername(rawUsername: String): Result<PublicUserCard?> {
        val clean = rawUsername.trim().removePrefix("@").lowercase()
        if (clean.length < 3) return Result.failure(IllegalArgumentException("Enter at least 3 characters."))
        return try {
            val unameSnap = db.collection("usernames").document(clean).get().await()
            val targetUid = unameSnap.getString("userId") ?: return Result.success(null)
            val card = db.collection("publicProfiles").document(targetUid).get().await()
                .toObject(PublicUserCard::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(card)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "usernames/$clean")
            Result.failure(e)
        }
    }

    private suspend fun registerDeviceSession() {
        val uid = auth.currentUser?.uid ?: return
        val deviceId = "${Build.MANUFACTURER}_${Build.MODEL}".replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40)
        try {
            val ref = db.collection("users").document(uid).collection("devices").document(deviceId)
            ref.set(
                mapOf(
                    "userId" to uid,
                    "deviceName" to "${Build.MANUFACTURER} ${Build.MODEL}".take(80),
                    "platform" to "Android ${Build.VERSION.RELEASE}",
                    "active" to true,
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp()
                ),
                SetOptions.merge()
            ).await()
        } catch (_: Exception) {
        }
    }

    fun observeDeviceSessions(uid: String): Flow<List<DeviceSession>> =
        db.collection("users").document(uid).collection("devices")
            .snapshots()
            .map { it.toObjects(DeviceSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    // endregion

    // region Chats & Messages
    fun observeChats(uid: String): Flow<List<ChatSummary>> = flow {
        val path = "chats"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(ChatSummary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    // Mirror to Room offline cache
                    offlineDao.upsertChats(
                        list.map { c ->
                            CachedChatEntity(
                                chatId = c.id,
                                ownerUid = uid,
                                title = c.title,
                                lastMessage = c.lastMessage,
                                lastMessageType = c.lastMessageType,
                                unreadCount = c.unreadCount[uid] ?: 0L,
                                groupChat = c.groupChat,
                                businessChat = c.businessChat,
                                updatedAtMillis = (c.updatedAt ?: c.createdAt)?.toDate()?.time ?: 0L
                            )
                        }
                    )
                    list
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeCachedChats(uid: String): Flow<List<CachedChatEntity>> = offlineDao.observeChats(uid)
    fun observePendingOutboxCount(uid: String): Flow<Int> = offlineDao.observePendingCount(uid)

    fun observeMessages(uid: String, chatId: String): Flow<List<ChatMessage>> = flow {
        val path = "chats/$chatId/messages"
        emitAll(
            db.collection("chats").document(chatId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    val list = snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                    offlineDao.upsertMessages(
                        list.map { m ->
                            CachedMessageEntity(
                                clientMessageId = m.clientMessageId.ifBlank { m.id },
                                chatId = chatId,
                                ownerUid = uid,
                                senderId = m.senderId,
                                senderName = m.senderName,
                                text = m.text,
                                type = m.type,
                                mediaUri = m.mediaUri,
                                replyToId = m.replyToId,
                                replyToText = m.replyToText,
                                status = m.status,
                                pendingSync = false,
                                createdAtMillis = (m.createdAt)?.toDate()?.time ?: System.currentTimeMillis()
                            )
                        }
                    )
                    list
                }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(fe ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun getOrCreateDirectChat(myProfile: UserProfile, target: PublicUserCard): Result<ChatSummary> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val sorted = listOf(uid, target.userId).sorted()
        val chatId = "dm_${sorted[0]}_${sorted[1]}".take(100)
        val chatRef = db.collection("chats").document(chatId)
        return try {
            val snap = chatRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(ChatSummary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val memberNames = mapOf(
                uid to myProfile.displayName.ifBlank { myProfile.username },
                target.userId to target.displayName.ifBlank { target.username }
            )
            val payload = hashMapOf<String, Any>(
                "title" to target.displayName.ifBlank { target.username },
                "photoUrl" to target.photoUrl,
                "groupChat" to false,
                "businessChat" to (target.accountType == AccountType.BUSINESS.name),
                "memberUids" to sorted,
                "memberNames" to memberNames,
                "lastMessage" to "",
                "lastMessageType" to MessageType.TEXT.name,
                "lastSenderId" to "",
                "lastSenderName" to "",
                "unreadCount" to mapOf(uid to 0L, target.userId to 0L),
                "favoriteBy" to emptyList<String>(),
                "archivedBy" to emptyList<String>(),
                "mutedBy" to emptyList<String>(),
                "pinnedMessageId" to "",
                "pinnedMessageText" to "",
                "disappearingSeconds" to myProfile.privacy.disappearingSeconds,
                "typingUid" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            chatRef.set(payload).await()
            val created = chatRef.get().await().toObject(ChatSummary::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: ChatSummary(id = chatId, title = target.displayName, memberUids = sorted, memberNames = memberNames)
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, chatRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        chat: ChatSummary,
        senderName: String,
        text: String,
        type: MessageType = MessageType.TEXT,
        mediaUri: String = "",
        mediaLabel: String = "",
        replyToId: String = "",
        replyToText: String = "",
        forwarded: Boolean = false,
        isOnline: Boolean = true
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val clientMsgId = UUID.randomUUID().toString()
        val expiresAt = if (chat.disappearingSeconds > 0L) System.currentTimeMillis() + (chat.disappearingSeconds * 1000L) else 0L

        // Always persist locally first for offline durability & deduplication
        offlineDao.upsertMessage(
            CachedMessageEntity(
                clientMessageId = clientMsgId,
                chatId = chat.id,
                ownerUid = uid,
                senderId = uid,
                senderName = senderName,
                text = text,
                type = type.name,
                mediaUri = mediaUri,
                replyToId = replyToId,
                replyToText = replyToText,
                status = if (isOnline) MessageStatus.SENT.name else MessageStatus.PENDING.name,
                pendingSync = !isOnline,
                createdAtMillis = System.currentTimeMillis()
            )
        )
        if (!isOnline) {
            return Result.success(Unit)
        }

        return pushMessageToCloud(
            chatId = chat.id,
            memberUids = chat.memberUids,
            clientMsgId = clientMsgId,
            senderId = uid,
            senderName = senderName,
            text = text,
            type = type.name,
            mediaUri = mediaUri,
            mediaLabel = mediaLabel,
            replyToId = replyToId,
            replyToText = replyToText,
            forwarded = forwarded,
            expiresAtMillis = expiresAt
        )
    }

    private suspend fun pushMessageToCloud(
        chatId: String,
        memberUids: List<String>,
        clientMsgId: String,
        senderId: String,
        senderName: String,
        text: String,
        type: String,
        mediaUri: String,
        mediaLabel: String,
        replyToId: String,
        replyToText: String,
        forwarded: Boolean,
        expiresAtMillis: Long
    ): Result<Unit> {
        val msgRef = db.collection("chats").document(chatId).collection("messages").document(clientMsgId)
        val chatRef = db.collection("chats").document(chatId)
        return try {
            val payload = hashMapOf<String, Any>(
                "chatId" to chatId,
                "senderId" to senderId,
                "senderName" to senderName.take(80),
                "memberUids" to memberUids,
                "text" to text.take(4000),
                "type" to type,
                "mediaUri" to mediaUri.take(500),
                "mediaLabel" to mediaLabel.take(120),
                "replyToId" to replyToId,
                "replyToText" to replyToText.take(200),
                "forwarded" to forwarded,
                "edited" to false,
                "deleted" to false,
                "pinned" to false,
                "starredBy" to emptyList<String>(),
                "reactions" to emptyMap<String, String>(),
                "status" to MessageStatus.SENT.name,
                "readBy" to listOf(senderId),
                "clientMessageId" to clientMsgId,
                "expiresAtMillis" to expiresAtMillis,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(msgRef, payload)
            batch.update(
                chatRef,
                mapOf(
                    "lastMessage" to text.take(180).ifBlank { "[$type]" },
                    "lastMessageType" to type,
                    "lastSenderId" to senderId,
                    "lastSenderName" to senderName.take(80),
                    "typingUid" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            offlineDao.markSynced(clientMsgId, MessageStatus.SENT.name)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, msgRef.path)
            // Keep queued in Room outbox for retry when network recovers
            Result.failure(e)
        }
    }

    suspend fun syncPendingOutbox(uid: String) {
        val pending = offlineDao.getPendingOutbox(uid)
        for (item in pending) {
            val chatSnap = try { db.collection("chats").document(item.chatId).get().await() } catch (_: Exception) { continue }
            val members = (chatSnap.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: continue
            pushMessageToCloud(
                chatId = item.chatId,
                memberUids = members,
                clientMsgId = item.clientMessageId,
                senderId = item.senderId,
                senderName = item.senderName,
                text = item.text,
                type = item.type,
                mediaUri = item.mediaUri,
                mediaLabel = "",
                replyToId = item.replyToId,
                replyToText = item.replyToText,
                forwarded = false,
                expiresAtMillis = 0L
            )
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        return try {
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to newText.trim().take(4000),
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(chatId: String, messageId: String): Result<Unit> {
        return try {
            db.collection("chats").document(chatId).collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to "This message was deleted",
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chatId: String, message: ChatMessage, emoji: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val next = message.reactions.toMutableMap()
        if (next[uid] == emoji) next.remove(uid) else next[uid] = emoji
        return try {
            db.collection("chats").document(chatId).collection("messages").document(message.id)
                .update(mapOf("reactions" to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun pinMessage(chatId: String, message: ChatMessage): Result<Unit> {
        return try {
            db.collection("chats").document(chatId)
                .update(
                    mapOf(
                        "pinnedMessageId" to message.id,
                        "pinnedMessageText" to message.text.take(140),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: ChatMessage): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val next = if (uid in message.starredBy) message.starredBy - uid else message.starredBy + uid
        return try {
            db.collection("chats").document(chatId).collection("messages").document(message.id)
                .update(mapOf("starredBy" to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleChatFlag(chat: ChatSummary, field: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val current = when (field) {
            "favoriteBy" -> chat.favoriteBy
            "archivedBy" -> chat.archivedBy
            "mutedBy" -> chat.mutedBy
            else -> return Result.failure(IllegalArgumentException("Invalid flag"))
        }
        val next = if (uid in current) current - uid else current + uid
        return try {
            db.collection("chats").document(chat.id)
                .update(mapOf(field to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setTypingIndicator(chatId: String, typing: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("chats").document(chatId)
                .update(mapOf("typingUid" to if (typing) uid else "", "updatedAt" to FieldValue.serverTimestamp()))
        } catch (_: Exception) {
        }
    }
    // endregion

    // region Groups & Communities
    fun observeGroups(uid: String): Flow<List<GroupInfo>> =
        db.collection("groups")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { it.toObjects(GroupInfo::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, "groups")
                throw error
            }

    suspend fun createGroup(name: String, description: String, community: Boolean): Result<GroupInfo> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim().take(80)
        if (cleanName.length < 2) return Result.failure(IllegalArgumentException("Group name must be at least 2 characters."))
        val groupRef = db.collection("groups").document()
        val inviteCode = UUID.randomUUID().toString().take(8).uppercase()
        return try {
            val payload = hashMapOf<String, Any>(
                "name" to cleanName,
                "description" to description.trim().take(300),
                "photoUrl" to "",
                "ownerId" to uid,
                "adminUids" to listOf(uid),
                "memberUids" to listOf(uid),
                "community" to community,
                "inviteCode" to inviteCode,
                "mutedBy" to emptyList<String>(),
                "announcements" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            groupRef.set(payload).await()
            val chatRef = db.collection("chats").document(groupRef.id)
            chatRef.set(
                hashMapOf<String, Any>(
                    "title" to cleanName,
                    "photoUrl" to "",
                    "groupChat" to true,
                    "businessChat" to false,
                    "memberUids" to listOf(uid),
                    "memberNames" to mapOf(uid to (auth.currentUser?.displayName ?: "Admin")),
                    "lastMessage" to if (community) "Community created" else "Group created",
                    "lastMessageType" to MessageType.SYSTEM.name,
                    "lastSenderId" to uid,
                    "lastSenderName" to "System",
                    "unreadCount" to mapOf(uid to 0L),
                    "favoriteBy" to emptyList<String>(),
                    "archivedBy" to emptyList<String>(),
                    "mutedBy" to emptyList<String>(),
                    "pinnedMessageId" to "",
                    "pinnedMessageText" to "",
                    "disappearingSeconds" to 0L,
                    "typingUid" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(GroupInfo(id = groupRef.id, name = cleanName, description = description, ownerId = uid, adminUids = listOf(uid), memberUids = listOf(uid), community = community, inviteCode = inviteCode))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, groupRef.path)
            Result.failure(e)
        }
    }

    suspend fun postAnnouncement(group: GroupInfo, text: String): Result<Unit> {
        val clean = text.trim().take(280)
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Announcement cannot be empty."))
        val next = (listOf(clean) + group.announcements).take(20)
        return try {
            db.collection("groups").document(group.id)
                .update(mapOf("announcements" to next, "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    // endregion

    // region WebRTC Calls Signaling
    fun observeCalls(uid: String): Flow<List<CallRecord>> =
        db.collection("calls")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CallRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                if (fe == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == uid) handleFirestoreError(fe ?: error, OperationType.LIST, "calls")
                throw error
            }

    suspend fun createOutgoingCall(
        callerName: String,
        calleeId: String,
        calleeName: String,
        callType: CallType,
        sdpOffer: String
    ): Result<CallRecord> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val callRef = db.collection("calls").document()
        val members = listOf(uid, calleeId)
        return try {
            callRef.set(
                hashMapOf<String, Any>(
                    "callerId" to uid,
                    "callerName" to callerName.take(80),
                    "calleeId" to calleeId,
                    "calleeName" to calleeName.take(80),
                    "memberUids" to members,
                    "callType" to callType.name,
                    "state" to CallState.RINGING.name,
                    "sdpOffer" to sdpOffer,
                    "sdpAnswer" to "",
                    "durationSeconds" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(CallRecord(id = callRef.id, callerId = uid, callerName = callerName, calleeId = calleeId, calleeName = calleeName, memberUids = members, callType = callType.name, state = CallState.RINGING.name, sdpOffer = sdpOffer))
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, callRef.path)
            Result.failure(e)
        }
    }

    suspend fun answerCall(callId: String, sdpAnswer: String): Result<Unit> =
        updateCallState(callId, CallState.CONNECTED, mapOf("sdpAnswer" to sdpAnswer))

    suspend fun updateCallState(callId: String, state: CallState, extra: Map<String, Any> = emptyMap()): Result<Unit> {
        return try {
            val map = extra.toMutableMap()
            map["state"] = state.name
            map["updatedAt"] = FieldValue.serverTimestamp()
            db.collection("calls").document(callId).update(map).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun pushIceCandidate(callId: String, memberUids: List<String>, sdpMid: String, sdpMLineIndex: Int, sdp: String) {
        val uid = auth.currentUser?.uid ?: return
        try {
            db.collection("calls").document(callId).collection("candidates").document()
                .set(
                    mapOf(
                        "callId" to callId,
                        "senderId" to uid,
                        "memberUids" to memberUids,
                        "sdpMid" to sdpMid,
                        "sdpMLineIndex" to sdpMLineIndex.toLong(),
                        "sdp" to sdp,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } catch (_: Exception) {
        }
    }

    fun observeIceCandidates(uid: String, callId: String): Flow<List<IceCandidateDoc>> =
        db.collection("calls").document(callId).collection("candidates")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { it.toObjects(IceCandidateDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    // endregion

    // region Safety: Block, Report, Export, Delete
    fun observeBlockedUsers(uid: String): Flow<List<BlockedUserDoc>> =
        db.collection("users").document(uid).collection("blocked")
            .snapshots()
            .map { it.toObjects(BlockedUserDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun blockUser(targetUid: String, targetUsername: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("blocked").document(targetUid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "blockedUid" to targetUid,
                        "blockedUsername" to targetUsername.take(40),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun unblockUser(targetUid: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("users").document(uid).collection("blocked").document(targetUid).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reportUser(reportedUid: String, reason: String, details: String): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            db.collection("reports").document()
                .set(
                    mapOf(
                        "reporterId" to uid,
                        "reportedUid" to reportedUid,
                        "reason" to reason.take(80),
                        "details" to details.take(500),
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun exportPersonalDataJson(profile: UserProfile?): String {
        val uid = auth.currentUser?.uid ?: return "{}"
        val chats = try {
            db.collection("chats").whereArrayContains("memberUids", uid).get().await().documents.map { it.data }
        } catch (_: Exception) { emptyList() }
        return JSONObject().apply {
            put("app", "AATIF CONNECT")
            put("exportedAt", System.currentTimeMillis())
            put("uid", uid)
            put("displayName", profile?.displayName ?: "")
            put("username", profile?.username ?: "")
            put("email", profile?.email ?: "")
            put("accountType", profile?.accountType ?: "")
            put("chatCount", chats.size)
            put("chats", JSONArray(chats.map { c -> JSONObject().apply { put("title", c?.get("title") ?: "") } }))
        }.toString(2)
    }

    suspend fun deleteAccountData(profile: UserProfile?): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        return try {
            offlineDao.clearUserChats(uid)
            offlineDao.clearUserMessages(uid)
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid))
            batch.delete(db.collection("publicProfiles").document(uid))
            if (!profile?.username.isNullOrBlank()) {
                batch.delete(db.collection("usernames").document(profile!!.username))
            }
            batch.commit().await()
            auth.currentUser?.delete()?.await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
    // endregion
}
