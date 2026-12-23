package com.example.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.ads.CompliantAdBanner
import com.example.data.local.LocalAppPreferences
import com.example.data.model.ChatSummary
import com.example.data.model.PublicUserCard
import com.example.ui.UiState
import com.example.ui.components.PremiumEmptyState
import com.example.ui.components.UserAvatar
import com.example.ui.theme.LocalAatifExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ChatFilter(val label: String) {
    ALL("All"), UNREAD("Unread"), FAVORITES("Favorites"), GROUPS("Groups"), BUSINESS("Business"), ARCHIVED("Archived")
}

@Composable
fun ChatsTabScreen(
    currentUserId: String,
    chatsState: UiState<List<ChatSummary>>,
    prefs: LocalAppPreferences,
    discoveredUser: PublicUserCard?,
    isSearchingUser: Boolean,
    showNewChatDialog: Boolean,
    onDismissNewChat: () -> Unit,
    onOpenNewChat: () -> Unit,
    onOpenQr: () -> Unit,
    onSearchUsername: (String) -> Unit,
    onClearDiscovered: () -> Unit,
    onStartChatWithUser: (PublicUserCard) -> Unit,
    onChatClick: (ChatSummary) -> Unit,
    onToggleChatFlag: (ChatSummary, String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(ChatFilter.ALL) }
    val extras = LocalAatifExtras.current

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search chats, @usernames, groups") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .testTag("chat_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ChatFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = activeFilter == filter,
                        onClick = { activeFilter = filter },
                        label = { Text(filter.label) }
                    )
                }
            }

            // Policy-compliant AdMob banner ONLY on Chats directory (never inside chats or calls)
            CompliantAdBanner(
                enabled = prefs.adsEnabled,
                consentGranted = prefs.adsConsentGranted,
                testMode = prefs.adsTestMode,
                adUnitId = prefs.bannerAdUnitId
            )

            when (chatsState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    PremiumEmptyState(
                        icon = Icons.Default.ChatBubbleOutline,
                        title = "Offline or Sync Paused",
                        subtitle = chatsState.message,
                        primaryLabel = "Find @username",
                        onPrimaryClick = onOpenNewChat
                    )
                }
                is UiState.Success -> {
                    val filtered = remember(chatsState.data, searchQuery, activeFilter, currentUserId) {
                        chatsState.data.filter { c ->
                            val matchesSearch = searchQuery.isBlank() ||
                                c.title.contains(searchQuery, true) ||
                                c.lastMessage.contains(searchQuery, true)
                            val matchesFilter = when (activeFilter) {
                                ChatFilter.ALL -> currentUserId !in c.archivedBy
                                ChatFilter.UNREAD -> (c.unreadCount[currentUserId] ?: 0L) > 0L
                                ChatFilter.FAVORITES -> currentUserId in c.favoriteBy
                                ChatFilter.GROUPS -> c.groupChat
                                ChatFilter.BUSINESS -> c.businessChat
                                ChatFilter.ARCHIVED -> currentUserId in c.archivedBy
                            }
                            matchesSearch && matchesFilter
                        }
                    }

                    if (filtered.isEmpty()) {
                        PremiumEmptyState(
                            icon = Icons.Default.ChatBubbleOutline,
                            title = if (chatsState.data.isEmpty()) "No conversations yet" else "No matching chats",
                            subtitle = "Start a private chat using a unique @username, QR code, or profile link. Zero phone numbers required.",
                            primaryLabel = "New Conversation",
                            onPrimaryClick = onOpenNewChat,
                            secondaryLabel = "Share My QR Code",
                            onSecondaryClick = onOpenQr
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(filtered, key = { it.id }) { chat ->
                                ChatSummaryRow(
                                    chat = chat,
                                    currentUserId = currentUserId,
                                    onClick = { onChatClick(chat) },
                                    onToggleFavorite = { onToggleChatFlag(chat, "favoriteBy") },
                                    onToggleArchive = { onToggleChatFlag(chat, "archivedBy") }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenNewChat,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color(0xFF041016),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("new_chat_fab")
        ) {
            Icon(Icons.Default.AddComment, contentDescription = "Start new conversation")
        }
    }

    if (showNewChatDialog) {
        var usernameInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { onClearDiscovered(); onDismissNewChat() },
            title = { Text("Start New Chat") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Enter a friend or business's unique @username. No phone number needed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = { usernameInput = it.lowercase() },
                        label = { Text("Username") },
                        prefix = { Text("@") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("lookup_username_input"),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = { onSearchUsername(usernameInput) },
                        enabled = usernameInput.trim().length >= 3 && !isSearchingUser,
                        modifier = Modifier.fillMaxWidth().testTag("lookup_username_button")
                    ) {
                        if (isSearchingUser) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        else Text("Find User")
                    }
                    if (discoveredUser != null) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, extras.cardStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onStartChatWithUser(discoveredUser)
                                    onClearDiscovered()
                                    onDismissNewChat()
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                UserAvatar(discoveredUser.displayName, discoveredUser.photoUrl, 44.dp, discoveredUser.online, discoveredUser.accountType == "BUSINESS")
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(discoveredUser.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("@${discoveredUser.username}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text("Chat", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onClearDiscovered(); onDismissNewChat() }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ChatSummaryRow(
    chat: ChatSummary,
    currentUserId: String,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val extras = LocalAatifExtras.current
    val otherName = remember(chat, currentUserId) {
        if (chat.groupChat) chat.title
        else chat.memberNames.entries.firstOrNull { it.key != currentUserId }?.value ?: chat.title
    }
    val unread = chat.unreadCount[currentUserId] ?: 0L
    val fav = currentUserId in chat.favoriteBy
    val muted = currentUserId in chat.mutedBy
    val timeStr = remember(chat.updatedAt) {
        chat.updatedAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: ""
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (unread > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.45f) else extras.cardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("chat_item_${chat.id}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(
                name = otherName,
                photoUrl = chat.photoUrl,
                size = 50.dp,
                online = !chat.groupChat && chat.typingUid.isNotBlank(),
                business = chat.businessChat
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (chat.groupChat) Icon(Icons.Default.Group, contentDescription = "Group", modifier = Modifier.size(14.dp), tint = extras.softCyan)
                    if (chat.businessChat) Icon(Icons.Default.BusinessCenter, contentDescription = "Business", modifier = Modifier.size(14.dp), tint = extras.goldAccent)
                    if (fav) Icon(Icons.Default.Star, contentDescription = "Favorite", modifier = Modifier.size(14.dp), tint = extras.goldAccent)
                    if (muted) Icon(Icons.Default.NotificationsOff, contentDescription = "Muted", modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (chat.pinnedMessageId.isNotBlank()) Icon(Icons.Default.PushPin, contentDescription = "Pinned", modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = chat.lastMessage.ifBlank { "Tap to start chatting securely" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(timeStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (unread > 0) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                        Text(
                            text = unread.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF041016),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
