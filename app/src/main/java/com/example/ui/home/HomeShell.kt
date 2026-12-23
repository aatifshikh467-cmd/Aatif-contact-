package com.example.ui.home

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallState
import com.example.ui.MainViewModel
import com.example.ui.UiState
import com.example.ui.calls.ActiveCallScreen
import com.example.ui.calls.CallsTabScreen
import com.example.ui.calls.IncomingCallBanner
import com.example.ui.chat.ChatDetailScreen
import com.example.ui.communities.CommunitiesScreen
import com.example.ui.components.AatifLogoMark
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.ProfileQrDialog
import com.example.ui.components.UserAvatar
import com.example.ui.nearby.NearbyConnectScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.LocalAatifExtras

enum class HomeTab(val label: String, val selectedIcon: ImageVector, val icon: ImageVector) {
    CHATS("Chats", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    CALLS("Calls", Icons.Filled.Call, Icons.Outlined.Call),
    NEARBY("Nearby", Icons.Filled.Bluetooth, Icons.Outlined.Bluetooth),
    COMMUNITIES("Groups", Icons.Filled.Groups, Icons.Outlined.Groups),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun HomeShell(
    viewModel: MainViewModel,
    initialDeepLinkUsername: String?,
    onConsumeDeepLink: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = LocalAatifExtras.current

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val groupsState by viewModel.groupsState.collectAsStateWithLifecycle()
    val callsState by viewModel.callsState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val devices by viewModel.deviceSessions.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val nearbyMessages by viewModel.nearbyMessages.collectAsStateWithLifecycle()
    val connMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val pendingCount by viewModel.pendingOutboxCount.collectAsStateWithLifecycle()
    val activeChat by viewModel.activeChat.collectAsStateWithLifecycle()
    val activeMessages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val activeCall by viewModel.activeCall.collectAsStateWithLifecycle()
    val callDuration by viewModel.callDurationSeconds.collectAsStateWithLifecycle()
    val discoveredUser by viewModel.discoveredUser.collectAsStateWithLifecycle()
    val isSearching by viewModel.isSearchingUser.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val toast by viewModel.toastMessage.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    var selectedTab by remember { mutableStateOf(HomeTab.CHATS) }
    var showNewChatDialog by remember { mutableStateOf(false) }
    var showQrDialog by remember { mutableStateOf(false) }

    LaunchedEffect(toast) {
        if (!toast.isNullOrBlank()) {
            snackbarHostState.showSnackbar(toast!!)
            viewModel.clearToast()
        }
    }

    LaunchedEffect(initialDeepLinkUsername) {
        if (!initialDeepLinkUsername.isNullOrBlank()) {
            selectedTab = HomeTab.CHATS
            showNewChatDialog = true
            viewModel.searchByUsername(initialDeepLinkUsername)
            onConsumeDeepLink()
        }
    }

    // Active WebRTC Call takes full screen
    activeCall?.let { call ->
        ActiveCallScreen(
            call = call,
            currentUserId = viewModel.currentUserId,
            durationSeconds = callDuration,
            webRtcManager = viewModel.webRtcManager,
            onHangUp = { viewModel.endActiveCall() }
        )
        return
    }

    // Active Private / Group Chat takes full screen (no ads, focused UX)
    activeChat?.let { chat ->
        ChatDetailScreen(
            chat = chat,
            messages = activeMessages,
            currentUserId = viewModel.currentUserId,
            isOnline = isOnline,
            onBack = { viewModel.closeChat() },
            onSend = { text, type, uri, label, replyId, replyText ->
                viewModel.sendChatMessage(text, type, uri, label, replyId, replyText)
            },
            onEdit = { id, text -> viewModel.editChatMessage(id, text) },
            onDelete = { id -> viewModel.deleteChatMessage(id) },
            onReact = { m, e -> viewModel.reactToMessage(m, e) },
            onPin = { m -> viewModel.pinMessage(m) },
            onStar = { m -> viewModel.toggleStarMessage(m) },
            onToggleFlag = { field -> viewModel.toggleChatFlag(chat, field) },
            onTyping = { t -> viewModel.setTyping(t) },
            onCall = { uid, name, type -> viewModel.startCall(uid, name, type) },
            onBlock = { uid, name -> viewModel.blockUser(uid, name) },
            onReport = { uid, reason -> viewModel.reportUser(uid, reason, "") }
        )
        return
    }

    // Incoming WebRTC call listener
    val incomingCall = remember(callsState, viewModel.currentUserId) {
        (callsState as? UiState.Success)?.data?.firstOrNull {
            it.calleeId == viewModel.currentUserId && it.state == CallState.RINGING.name
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        HomeTab.entries.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(if (selectedTab == tab) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.padding(top = 12.dp))
                        AatifLogoMark(size = 38.dp)
                        Spacer(Modifier.padding(top = 16.dp))
                        HomeTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                                icon = { Icon(if (selectedTab == tab) tab.selectedIcon else tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Branded Top Dashboard Header
                    Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AatifLogoMark(size = 36.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("AATIF CONNECT", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                ConnectionStatusPill(connMode, pendingCount)
                            }
                            IconButton(onClick = { showQrDialog = true }, modifier = Modifier.testTag("header_qr_button")) {
                                Icon(Icons.Default.QrCode2, contentDescription = "My QR Code", tint = extras.goldAccent)
                            }
                            UserAvatar(
                                name = profile?.displayName ?: "A",
                                photoUrl = profile?.photoUrl ?: "",
                                size = 36.dp,
                                online = isOnline,
                                business = profile?.accountType == "BUSINESS"
                            )
                        }
                    }

                    AnimatedVisibility(visible = incomingCall != null) {
                        incomingCall?.let { call ->
                            IncomingCallBanner(
                                call = call,
                                onAccept = { viewModel.acceptIncomingCall(call) },
                                onReject = { viewModel.rejectIncomingCall(call) }
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (selectedTab) {
                            HomeTab.CHATS -> ChatsTabScreen(
                                currentUserId = viewModel.currentUserId,
                                chatsState = chatsState,
                                prefs = prefs,
                                discoveredUser = discoveredUser,
                                isSearchingUser = isSearching,
                                showNewChatDialog = showNewChatDialog,
                                onDismissNewChat = { showNewChatDialog = false },
                                onOpenNewChat = { showNewChatDialog = true },
                                onOpenQr = { showQrDialog = true },
                                onSearchUsername = { viewModel.searchByUsername(it) },
                                onClearDiscovered = { viewModel.clearDiscoveredUser() },
                                onStartChatWithUser = { viewModel.openChatWithUser(it) },
                                onChatClick = { viewModel.openChat(it) },
                                onToggleChatFlag = { chat, field -> viewModel.toggleChatFlag(chat, field) }
                            )
                            HomeTab.CALLS -> CallsTabScreen(
                                currentUserId = viewModel.currentUserId,
                                callsState = callsState,
                                turnConfigured = prefs.turnServerUrl.isNotBlank(),
                                onStartCallFromHistory = { uid, name, type -> viewModel.startCall(uid, name, type) },
                                onOpenNewChat = { selectedTab = HomeTab.CHATS; showNewChatDialog = true }
                            )
                            HomeTab.NEARBY -> NearbyConnectScreen(
                                nearbyManager = viewModel.nearbyManager,
                                messages = nearbyMessages,
                                invisibleMode = prefs.nearbyInvisible,
                                aliasSeed = viewModel.currentUserId,
                                onToggleInvisible = { inv ->
                                    viewModel.setNearbyInvisible(inv)
                                },
                                onSendOfflineMessage = { viewModel.sendNearbyMessage(it) },
                                onBlockPeer = { viewModel.blockNearbyPeer(it) }
                            )
                            HomeTab.COMMUNITIES -> CommunitiesScreen(
                                groupsState = groupsState,
                                profile = profile,
                                onCreateGroup = { n, d, c -> viewModel.createGroup(n, d, c) },
                                onPostAnnouncement = { g, t -> viewModel.postAnnouncement(g, t) }
                            )
                            HomeTab.SETTINGS -> SettingsScreen(
                                profile = profile,
                                prefs = prefs,
                                devices = devices,
                                blockedUsers = blockedUsers,
                                onOpenQr = { showQrDialog = true },
                                onSelectTheme = { viewModel.setTheme(it) },
                                onSelectAccent = { viewModel.setAccent(it) },
                                onToggleAmoled = { viewModel.setAmoled(it) },
                                onSelectWallpaper = { viewModel.setWallpaper(it) },
                                onSelectBubbleStyle = { viewModel.setBubbleStyle(it) },
                                onSelectFontScale = { viewModel.setFontScale(it) },
                                onSelectLanguage = { viewModel.setLanguage(it) },
                                onSaveSecurity = { f, sec, hide, shot, dis ->
                                    viewModel.prefsStore.updateSecurity(f, sec, hide, shot, dis)
                                },
                                onSaveNotifications = { msg, call, vib ->
                                    viewModel.prefsStore.updateNotifications(msg, call, vib)
                                },
                                onSaveAdMob = { en, test, consent, unit ->
                                    viewModel.prefsStore.updateAdMob(en, test, consent, unit)
                                },
                                onSaveTurn = { url, u, p ->
                                    viewModel.prefsStore.updateTurnServer(url, u, p)
                                    viewModel.showMessage("TURN server saved")
                                },
                                onUnblockUser = { viewModel.unblockUser(it) },
                                onExportData = { cb -> viewModel.exportData(cb) },
                                onDeleteAccount = { viewModel.deleteAccount(onSignOut) },
                                onSignOut = onSignOut
                            )
                        }
                    }
                }
            }
        }
    }

    if (showQrDialog && profile != null) {
        ProfileQrDialog(
            displayName = profile.displayName,
            username = profile.username.ifBlank { profile.userId.take(8) },
            onShareLink = { link ->
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "Connect with me privately on AATIF CONNECT: $link")
                }
                context.startActivity(Intent.createChooser(share, "Share Profile Link"))
            },
            onDismiss = { showQrDialog = false }
        )
    }
}
