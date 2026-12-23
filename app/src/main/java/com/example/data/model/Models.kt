package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AccountType { INDIVIDUAL, BUSINESS }
enum class VisibilityScope { EVERYONE, CONTACTS, NOBODY }
enum class MessageType { TEXT, VOICE, IMAGE, VIDEO, DOCUMENT, STICKER, GIF, SYSTEM }
enum class MessageStatus { PENDING, SENT, DELIVERED, READ }
enum class CallType { VOICE, VIDEO }
enum class CallState { RINGING, CONNECTING, CONNECTED, ENDED, REJECTED, MISSED }
enum class ConnectionMode { ONLINE, OFFLINE, RECONNECTING, BLUETOOTH }

@Keep
@IgnoreExtraProperties
data class PrivacySettings(
    val profilePhotoVisibility: String = VisibilityScope.EVERYONE.name,
    val onlineStatusVisibility: String = VisibilityScope.EVERYONE.name,
    val lastSeenVisibility: String = VisibilityScope.CONTACTS.name,
    val whoCanMessage: String = VisibilityScope.EVERYONE.name,
    val whoCanCall: String = VisibilityScope.EVERYONE.name,
    val whoCanAddToGroups: String = VisibilityScope.EVERYONE.name,
    val readReceipts: Boolean = true,
    val disappearingSeconds: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class SecuritySettings(
    val fingerprintEnabled: Boolean = false,
    val autoLockSeconds: Long = 60L,
    val hideMessagePreviews: Boolean = false,
    val screenshotProtection: Boolean = false,
    val disappearingDefault: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class BusinessProfile(
    val businessName: String = "",
    val category: String = "",
    val description: String = "",
    val businessEmail: String = "",
    val website: String = "",
    val location: String = "",
    val workingHours: String = "09:00 - 18:00",
    val supportDetails: String = "",
    val welcomeMessage: String = "",
    val awayMessage: String = "",
    val quickReplies: List<String> = emptyList(),
    val catalogue: List<String> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val bio: String = "",
    val country: String = "",
    val language: String = "en",
    val accountType: String = AccountType.INDIVIDUAL.name,
    val onboardingComplete: Boolean = false,
    val online: Boolean = true,
    val privacy: PrivacySettings = PrivacySettings(),
    val security: SecuritySettings = SecuritySettings(),
    val business: BusinessProfile = BusinessProfile(),
    val themeId: String = "MIDNIGHT_NAVY",
    val accentPreset: String = "EMERALD",
    val wallpaperId: String = "NAVY_LATTICE",
    val fontScale: String = "MEDIUM",
    val bubbleStyle: String = "ROUNDED",
    val amoledOverride: Boolean = false,
    val notifySounds: Boolean = true,
    val notifyCallSounds: Boolean = true,
    val notifyVibration: Boolean = true,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicUserCard(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val bio: String = "",
    val accountType: String = AccountType.INDIVIDUAL.name,
    val businessCategory: String = "",
    val workingHours: String = "",
    val online: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatSummary(
    @DocumentId val id: String = "",
    val title: String = "",
    val photoUrl: String = "",
    val groupChat: Boolean = false,
    val businessChat: Boolean = false,
    val memberUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val lastMessage: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastSenderId: String = "",
    val lastSenderName: String = "",
    val unreadCount: Map<String, Long> = emptyMap(),
    val favoriteBy: List<String> = emptyList(),
    val archivedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    val pinnedMessageId: String = "",
    val pinnedMessageText: String = "",
    val disappearingSeconds: Long = 0L,
    val typingUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val memberUids: List<String> = emptyList(),
    val text: String = "",
    val type: String = MessageType.TEXT.name,
    val mediaUri: String = "",
    val mediaLabel: String = "",
    val replyToId: String = "",
    val replyToText: String = "",
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    val pinned: Boolean = false,
    val starredBy: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val status: String = MessageStatus.SENT.name,
    val readBy: List<String> = emptyList(),
    val clientMessageId: String = "",
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GroupInfo(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val photoUrl: String = "",
    val ownerId: String = "",
    val adminUids: List<String> = emptyList(),
    val memberUids: List<String> = emptyList(),
    val community: Boolean = false,
    val inviteCode: String = "",
    val mutedBy: List<String> = emptyList(),
    val announcements: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallRecord(
    @DocumentId val id: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val memberUids: List<String> = emptyList(),
    val callType: String = CallType.VOICE.name,
    val state: String = CallState.RINGING.name,
    val sdpOffer: String = "",
    val sdpAnswer: String = "",
    val durationSeconds: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateDoc(
    @DocumentId val id: String = "",
    val callId: String = "",
    val senderId: String = "",
    val memberUids: List<String> = emptyList(),
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val sdp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DeviceSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceName: String = "",
    val platform: String = "Android",
    val active: Boolean = true,
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BlockedUserDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val blockedUid: String = "",
    val blockedUsername: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUid: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdMobSettings(
    val adsEnabled: Boolean = false,
    val testMode: Boolean = true,
    val bannerUnitId: String = "ca-app-pub-3940256099942544/6300978111",
    val nativeUnitId: String = "ca-app-pub-3940256099942544/2247696110",
    val consentGranted: Boolean = false
)
