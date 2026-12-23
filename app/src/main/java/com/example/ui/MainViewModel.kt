package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.bluetooth.IncomingNearbyMessage
import com.example.core.bluetooth.NearbyConnectManager
import com.example.core.bluetooth.NearbyLinkState
import com.example.core.bluetooth.NearbyPeer
import com.example.core.connectivity.NetworkMonitor
import com.example.core.webrtc.WebRtcCallManager
import com.example.data.local.CachedChatEntity
import com.example.data.local.LocalAppPreferences
import com.example.data.local.NearbyBlockedEntity
import com.example.data.local.NearbyMessageEntity
import com.example.data.local.OfflineDao
import com.example.data.local.PreferencesStore
import com.example.data.model.BlockedUserDoc
import com.example.data.model.CallRecord
import com.example.data.model.CallState
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSummary
import com.example.data.model.ConnectionMode
import com.example.data.model.DeviceSession
import com.example.data.model.GroupInfo
import com.example.data.model.MessageType
import com.example.data.model.PublicUserCard
import com.example.data.model.UserProfile
import com.example.data.remote.ChatRepository
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaperId
import com.example.ui.theme.FontScaleOption
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MainViewModel(
    val currentUserId: String,
    private val repository: ChatRepository,
    private val offlineDao: OfflineDao,
    val prefsStore: PreferencesStore,
    private val networkMonitor: NetworkMonitor,
    val nearbyManager: NearbyConnectManager,
    val webRtcManager: WebRtcCallManager
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline

    val preferences: StateFlow<LocalAppPreferences> = prefsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), LocalAppPreferences())

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeMyProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "Failed to load profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val chatsState: StateFlow<UiState<List<ChatSummary>>> = repository.observeChats(currentUserId)
        .map<List<ChatSummary>, UiState<List<ChatSummary>>> { UiState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "Unable to sync chats"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val cachedChats: StateFlow<List<CachedChatEntity>> = repository.observeCachedChats(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val pendingOutboxCount: StateFlow<Int> = repository.observePendingOutboxCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val groupsState: StateFlow<UiState<List<GroupInfo>>> = repository.observeGroups(currentUserId)
        .map<List<GroupInfo>, UiState<List<GroupInfo>>> { UiState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "Unable to load communities"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val callsState: StateFlow<UiState<List<CallRecord>>> = repository.observeCalls(currentUserId)
        .map<List<CallRecord>, UiState<List<CallRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
            if (fe == null && error is CancellationException) throw error
            emit(UiState.Error((fe ?: error).localizedMessage ?: "Unable to load calls"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val deviceSessions: StateFlow<List<DeviceSession>> = repository.observeDeviceSessions(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val blockedUsers: StateFlow<List<BlockedUserDoc>> = repository.observeBlockedUsers(currentUserId)
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val nearbyMessages: StateFlow<List<NearbyMessageEntity>> = offlineDao.observeNearbyMessages()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val nearbyBlocked: StateFlow<List<NearbyBlockedEntity>> = offlineDao.observeBlockedTokens()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val connectionMode: StateFlow<ConnectionMode> = combine(
        isOnline,
        nearbyManager.linkState
    ) { online, bleState ->
        when {
            bleState == NearbyLinkState.CONNECTED && !online -> ConnectionMode.BLUETOOTH
            bleState == NearbyLinkState.RECONNECTING -> ConnectionMode.RECONNECTING
            online -> ConnectionMode.ONLINE
            else -> ConnectionMode.OFFLINE
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ConnectionMode.ONLINE)

    private val _activeChat = MutableStateFlow<ChatSummary?>(null)
    val activeChat: StateFlow<ChatSummary?> = _activeChat.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val activeMessages: StateFlow<List<ChatMessage>> = _activeMessages.asStateFlow()
    private var messageJob: Job? = null

    private val _activeCall = MutableStateFlow<CallRecord?>(null)
    val activeCall: StateFlow<CallRecord?> = _activeCall.asStateFlow()
    private val _callDurationSeconds = MutableStateFlow(0L)
    val callDurationSeconds: StateFlow<Long> = _callDurationSeconds.asStateFlow()
    private var callTimerJob: Job? = null
    private var iceJob: Job? = null
    private val seenIceIds = mutableSetOf<String>()

    private val _discoveredUser = MutableStateFlow<PublicUserCard?>(null)
    val discoveredUser: StateFlow<PublicUserCard?> = _discoveredUser.asStateFlow()

    private val _isSearchingUser = MutableStateFlow(false)
    val isSearchingUser: StateFlow<Boolean> = _isSearchingUser.asStateFlow()

    init {
        networkMonitor.start()
        viewModelScope.launch {
            repository.ensureUserProfileExists()
        }
        viewModelScope.launch {
            isOnline.collect { online ->
                if (online) {
                    repository.updatePresence(true)
                    repository.syncPendingOutbox(currentUserId)
                }
            }
        }
    }

    fun setNearbyInvisible(invisible: Boolean) {
        nearbyManager.setInvisibleMode(invisible)
        viewModelScope.launch {
            prefsStore.updateNearbyInvisible(invisible)
        }
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showMessage(msg: String) {
        _toastMessage.value = msg
    }

    // Profile & Onboarding
    fun saveProfile(profile: UserProfile, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.saveProfileAndCompleteOnboarding(profile)
            result.onSuccess {
                prefsStore.updateSecurity(
                    fingerprint = profile.security.fingerprintEnabled,
                    autoLockSeconds = profile.security.autoLockSeconds,
                    hidePreviews = profile.security.hideMessagePreviews,
                    screenshotProtection = profile.security.screenshotProtection,
                    disappearingDefault = profile.security.disappearingDefault
                )
                showMessage("Profile saved successfully")
                onDone()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Could not save profile")
            }
        }
    }

    // Discovery without phone numbers
    fun searchByUsername(raw: String) {
        viewModelScope.launch {
            _isSearchingUser.value = true
            _discoveredUser.value = null
            repository.findUserByUsername(raw)
                .onSuccess { card ->
                    _discoveredUser.value = card
                    if (card == null) showMessage("No user found for @${raw.removePrefix("@")}")
                }
                .onFailure { showMessage(it.localizedMessage ?: "Search failed") }
            _isSearchingUser.value = false
        }
    }

    fun clearDiscoveredUser() {
        _discoveredUser.value = null
    }

    fun openChatWithUser(target: PublicUserCard, onOpened: (ChatSummary) -> Unit = {}) {
        val myProfile = (profileState.value as? UiState.Success)?.data ?: UserProfile(userId = currentUserId, displayName = "Me")
        viewModelScope.launch {
            repository.getOrCreateDirectChat(myProfile, target)
                .onSuccess { chat ->
                    openChat(chat)
                    onOpened(chat)
                }
                .onFailure { showMessage(it.localizedMessage ?: "Unable to start conversation") }
        }
    }

    fun openChat(chat: ChatSummary) {
        _activeChat.value = chat
        messageJob?.cancel()
        messageJob = viewModelScope.launch {
            repository.observeMessages(currentUserId, chat.id)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    showMessage("Offline cache active — unable to sync live messages.")
                }
                .collect { _activeMessages.value = it }
        }
    }

    fun closeChat() {
        messageJob?.cancel()
        _activeChat.value = null
        _activeMessages.value = emptyList()
    }

    fun sendChatMessage(
        text: String,
        type: MessageType = MessageType.TEXT,
        mediaUri: String = "",
        mediaLabel: String = "",
        replyToId: String = "",
        replyToText: String = "",
        forwarded: Boolean = false
    ) {
        val chat = _activeChat.value ?: return
        val myProfile = (profileState.value as? UiState.Success)?.data
        val senderName = myProfile?.displayName?.ifBlank { myProfile.username } ?: "User"
        viewModelScope.launch {
            repository.sendMessage(
                chat = chat,
                senderName = senderName,
                text = text,
                type = type,
                mediaUri = mediaUri,
                mediaLabel = mediaLabel,
                replyToId = replyToId,
                replyToText = replyToText,
                forwarded = forwarded,
                isOnline = isOnline.value
            ).onFailure { showMessage("Queued offline — will send automatically when online.") }
        }
    }

    fun editChatMessage(messageId: String, newText: String) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch {
            repository.editMessage(chatId, messageId, newText)
                .onFailure { showMessage(it.localizedMessage ?: "Could not edit message") }
        }
    }

    fun deleteChatMessage(messageId: String) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
                .onFailure { showMessage(it.localizedMessage ?: "Could not delete message") }
        }
    }

    fun reactToMessage(message: ChatMessage, emoji: String) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch {
            repository.toggleReaction(chatId, message, emoji)
        }
    }

    fun pinMessage(message: ChatMessage) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch {
            repository.pinMessage(chatId, message)
                .onSuccess { showMessage("Message pinned") }
        }
    }

    fun toggleStarMessage(message: ChatMessage) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch {
            repository.toggleStarMessage(chatId, message)
        }
    }

    fun toggleChatFlag(chat: ChatSummary, field: String) {
        viewModelScope.launch {
            repository.toggleChatFlag(chat, field)
        }
    }

    fun setTyping(typing: Boolean) {
        val chatId = _activeChat.value?.id ?: return
        viewModelScope.launch { repository.setTypingIndicator(chatId, typing) }
    }

    // Communities & Groups
    fun createGroup(name: String, description: String, community: Boolean) {
        viewModelScope.launch {
            repository.createGroup(name, description, community)
                .onSuccess { showMessage("${if (community) "Community" else "Group"} created") }
                .onFailure { showMessage(it.localizedMessage ?: "Could not create group") }
        }
    }

    fun postAnnouncement(group: GroupInfo, text: String) {
        viewModelScope.launch {
            repository.postAnnouncement(group, text)
                .onSuccess { showMessage("Announcement posted") }
                .onFailure { showMessage(it.localizedMessage ?: "Failed to post announcement") }
        }
    }

    // Real WebRTC Calling
    fun startCall(targetUid: String, targetName: String, callType: CallType) {
        val myProfile = (profileState.value as? UiState.Success)?.data
        val myName = myProfile?.displayName?.ifBlank { myProfile.username } ?: "User"
        val prefs = preferences.value
        seenIceIds.clear()

        webRtcManager.startPeerConnection(
            callType = callType,
            turnUrl = prefs.turnServerUrl,
            turnUser = prefs.turnUsername,
            turnPass = prefs.turnPassword,
            onIceCandidate = { cand ->
                val call = _activeCall.value ?: return@startPeerConnection
                viewModelScope.launch {
                    repository.pushIceCandidate(call.id, call.memberUids, cand.sdpMid ?: "", cand.sdpMLineIndex, cand.sdp)
                }
            },
            onConnected = { startCallTimer() },
            onDisconnected = { }
        )

        webRtcManager.createOffer { sdpOffer ->
            viewModelScope.launch {
                repository.createOutgoingCall(myName, targetUid, targetName, callType, sdpOffer)
                    .onSuccess { call ->
                        _activeCall.value = call
                        listenForIceCandidates(call.id)
                    }
                    .onFailure {
                        webRtcManager.endCall()
                        showMessage("Could not place call: ${it.localizedMessage}")
                    }
            }
        }
    }

    fun acceptIncomingCall(call: CallRecord) {
        val prefs = preferences.value
        seenIceIds.clear()
        val type = if (call.callType == CallType.VIDEO.name) CallType.VIDEO else CallType.VOICE
        _activeCall.value = call
        webRtcManager.startPeerConnection(
            callType = type,
            turnUrl = prefs.turnServerUrl,
            turnUser = prefs.turnUsername,
            turnPass = prefs.turnPassword,
            onIceCandidate = { cand ->
                viewModelScope.launch {
                    repository.pushIceCandidate(call.id, call.memberUids, cand.sdpMid ?: "", cand.sdpMLineIndex, cand.sdp)
                }
            },
            onConnected = { startCallTimer() },
            onDisconnected = { }
        )
        webRtcManager.handleRemoteOfferAndCreateAnswer(call.sdpOffer) { answer ->
            viewModelScope.launch {
                repository.answerCall(call.id, answer)
                listenForIceCandidates(call.id)
            }
        }
    }

    fun rejectIncomingCall(call: CallRecord) {
        viewModelScope.launch {
            repository.updateCallState(call.id, CallState.REJECTED)
        }
    }

    fun endActiveCall() {
        val call = _activeCall.value
        val dur = _callDurationSeconds.value
        callTimerJob?.cancel()
        iceJob?.cancel()
        _callDurationSeconds.value = 0L
        _activeCall.value = null
        webRtcManager.endCall()
        if (call != null) {
            viewModelScope.launch {
                repository.updateCallState(call.id, CallState.ENDED, mapOf("durationSeconds" to dur))
            }
        }
    }

    private fun listenForIceCandidates(callId: String) {
        iceJob?.cancel()
        iceJob = viewModelScope.launch {
            repository.observeIceCandidates(currentUserId, callId)
                .catch { }
                .collect { candidates ->
                    candidates.filter { it.senderId != currentUserId && seenIceIds.add(it.id) }
                        .forEach { c -> webRtcManager.addRemoteIceCandidate(c.sdpMid, c.sdpMLineIndex.toInt(), c.sdp) }
                }
        }
    }

    private fun startCallTimer() {
        callTimerJob?.cancel()
        callTimerJob = viewModelScope.launch {
            while (isActive) {
                delay(1000L)
                _callDurationSeconds.value += 1L
            }
        }
    }

    // Nearby Connect Bluetooth
    fun sendNearbyMessage(text: String) {
        val peer = nearbyManager.connectedPeer.value ?: return
        val msgId = UUID.randomUUID().toString()
        viewModelScope.launch {
            val result = nearbyManager.sendOfflineText(msgId, text)
            val cipher = result.getOrElse { "" }
            val status = if (result.isSuccess) "DELIVERED" else "PENDING"
            offlineDao.insertNearbyMessage(
                NearbyMessageEntity(
                    messageId = msgId,
                    peerAlias = peer.alias,
                    senderToken = nearbyManager.localToken.value,
                    encryptedPayload = cipher,
                    plainPreview = text,
                    outgoing = true,
                    status = status,
                    syncedToCloud = false,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
            if (result.isFailure) showMessage("Message queued locally — Bluetooth link interrupted.")
        }
    }

    fun handleIncomingNearbyMessage(msg: IncomingNearbyMessage) {
        viewModelScope.launch {
            offlineDao.insertNearbyMessage(
                NearbyMessageEntity(
                    messageId = msg.messageId,
                    peerAlias = msg.peerAlias,
                    senderToken = msg.senderToken,
                    encryptedPayload = msg.encryptedPayload,
                    plainPreview = msg.plainText,
                    outgoing = false,
                    status = "DELIVERED",
                    syncedToCloud = false,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    fun blockNearbyPeer(peer: NearbyPeer) {
        viewModelScope.launch {
            offlineDao.blockToken(NearbyBlockedEntity(peer.anonymousToken, peer.alias, System.currentTimeMillis()))
            nearbyManager.disconnect()
            showMessage("Blocked ${peer.alias}")
        }
    }

    // Theme & Preferences Sync
    fun setTheme(themeId: AppThemeId) {
        viewModelScope.launch {
            prefsStore.updateTheme(themeId)
            val p = preferences.value.themeConfig
            repository.updateThemePreferences(themeId.name, p.accentOverride?.name ?: "", p.wallpaperId.name, p.fontScale.name, p.bubbleStyle.name, p.amoledOverride)
        }
    }

    fun setAccent(preset: AccentPreset?) {
        viewModelScope.launch {
            prefsStore.updateAccent(preset)
            val p = preferences.value.themeConfig
            repository.updateThemePreferences(p.themeId.name, preset?.name ?: "", p.wallpaperId.name, p.fontScale.name, p.bubbleStyle.name, p.amoledOverride)
        }
    }

    fun setAmoled(enabled: Boolean) {
        viewModelScope.launch { prefsStore.updateAmoled(enabled) }
    }

    fun setWallpaper(wallpaper: ChatWallpaperId) {
        viewModelScope.launch { prefsStore.updateWallpaper(wallpaper) }
    }

    fun setBubbleStyle(style: BubbleStyle) {
        viewModelScope.launch { prefsStore.updateBubbleStyle(style) }
    }

    fun setFontScale(scale: FontScaleOption) {
        viewModelScope.launch { prefsStore.updateFontScale(scale) }
    }

    fun setLanguage(code: String) {
        viewModelScope.launch { prefsStore.updateLanguage(code) }
    }

    // Safety & Account
    fun blockUser(targetUid: String, username: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, username).onSuccess { showMessage("User blocked") }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch { repository.unblockUser(targetUid) }
    }

    fun reportUser(targetUid: String, reason: String, details: String) {
        viewModelScope.launch {
            repository.reportUser(targetUid, reason, details)
                .onSuccess { showMessage("Report submitted safely") }
        }
    }

    fun exportData(onReady: (String) -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            onReady(repository.exportPersonalDataJson(profile))
        }
    }

    fun deleteAccount(onDeleted: () -> Unit) {
        val profile = (profileState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.deleteAccountData(profile)
                .onSuccess { onDeleted() }
                .onFailure { showMessage(it.localizedMessage ?: "Account deletion requires recent sign-in.") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkMonitor.stop()
        nearbyManager.release()
        webRtcManager.release()
    }
}
