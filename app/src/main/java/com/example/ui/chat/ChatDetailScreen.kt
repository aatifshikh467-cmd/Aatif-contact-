package com.example.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.ChatSummary
import com.example.data.model.MessageStatus
import com.example.data.model.MessageType
import com.example.ui.components.UserAvatar
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaperId
import com.example.ui.theme.LocalAatifExtras
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

private val QUICK_REACTIONS = listOf("👍", "❤️", "😂", "👏", "🔥", "🙏")

@Composable
fun ChatDetailScreen(
    chat: ChatSummary,
    messages: List<ChatMessage>,
    currentUserId: String,
    isOnline: Boolean,
    onBack: () -> Unit,
    onSend: (text: String, type: MessageType, mediaUri: String, mediaLabel: String, replyToId: String, replyToText: String) -> Unit,
    onEdit: (messageId: String, newText: String) -> Unit,
    onDelete: (messageId: String) -> Unit,
    onReact: (ChatMessage, String) -> Unit,
    onPin: (ChatMessage) -> Unit,
    onStar: (ChatMessage) -> Unit,
    onToggleFlag: (String) -> Unit,
    onTyping: (Boolean) -> Unit,
    onCall: (targetUid: String, targetName: String, CallType) -> Unit,
    onBlock: (targetUid: String, name: String) -> Unit,
    onReport: (targetUid: String, reason: String) -> Unit
) {
    val context = LocalContext.current
    val extras = LocalAatifExtras.current
    var draft by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var editingTarget by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMsg by remember { mutableStateOf<ChatMessage?>(null) }
    var showSearch by remember { mutableStateOf(false) }
    var searchTerm by remember { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showAttachRow by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var isRecording by remember { mutableStateOf(false) }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var voiceFile by remember { mutableStateOf<File?>(null) }

    val otherUid = remember(chat, currentUserId) {
        chat.memberUids.firstOrNull { it != currentUserId } ?: ""
    }
    val otherName = remember(chat, currentUserId) {
        if (chat.groupChat) chat.title
        else chat.memberNames[otherUid] ?: chat.title
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }

    BackHandler(onBack = onBack)

    // Zero-permission Android Photo Picker (Play Policy compliant!)
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            onSend("Shared image", MessageType.IMAGE, uri.toString(), "Photo", replyTarget?.id ?: "", replyTarget?.text ?: "")
            replyTarget = null
        }
    }
    val documentPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            onSend("Shared document", MessageType.DOCUMENT, uri.toString(), uri.lastPathSegment ?: "Document", replyTarget?.id ?: "", replyTarget?.text ?: "")
            replyTarget = null
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            try {
                val out = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
                val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) MediaRecorder(context) else @Suppress("DEPRECATION") MediaRecorder()
                rec.setAudioSource(MediaRecorder.AudioSource.MIC)
                rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                rec.setOutputFile(out.absolutePath)
                rec.prepare()
                rec.start()
                recorder = rec
                voiceFile = out
                isRecording = true
            } catch (_: Exception) {
                isRecording = false
            }
        }
    }

    val displayed = remember(messages, searchTerm) {
        if (searchTerm.isBlank()) messages
        else messages.filter { it.text.contains(searchTerm, true) }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Wallpaper Background
        when (extras.wallpaperId) {
            ChatWallpaperId.NAVY_LATTICE -> {
                Image(
                    painter = painterResource(id = R.drawable.img_chat_wallpaper_navy),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            ChatWallpaperId.AMBIENT_GLOW -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(MaterialTheme.colorScheme.background, MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), MaterialTheme.colorScheme.background)))
                )
            }
            else -> Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background))
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Top Chat Bar
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f), tonalElevation = 4.dp) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                        UserAvatar(otherName, chat.photoUrl, size = 40.dp, online = isOnline && !chat.groupChat, business = chat.businessChat)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(otherName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = when {
                                    chat.typingUid.isNotBlank() && chat.typingUid != currentUserId -> "Typing…"
                                    chat.groupChat -> "${chat.memberUids.size} members"
                                    !isOnline -> "Offline · messages queued"
                                    else -> "Active"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (!chat.groupChat && otherUid.isNotBlank()) {
                            IconButton(onClick = { onCall(otherUid, otherName, CallType.VOICE) }, modifier = Modifier.testTag("start_voice_call_button")) {
                                Icon(Icons.Default.Call, contentDescription = "Start voice call")
                            }
                            IconButton(onClick = { onCall(otherUid, otherName, CallType.VIDEO) }, modifier = Modifier.testTag("start_video_call_button")) {
                                Icon(Icons.Default.Videocam, contentDescription = "Start video call")
                            }
                        }
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Chat options")
                            }
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(text = { Text("Search messages") }, leadingIcon = { Icon(Icons.Default.Search, null) }, onClick = { showMenu = false; showSearch = !showSearch })
                                DropdownMenuItem(text = { Text(if (currentUserId in chat.mutedBy) "Unmute" else "Mute") }, leadingIcon = { Icon(Icons.Default.NotificationsOff, null) }, onClick = { showMenu = false; onToggleFlag("mutedBy") })
                                DropdownMenuItem(text = { Text(if (currentUserId in chat.favoriteBy) "Remove Favorite" else "Add Favorite") }, leadingIcon = { Icon(Icons.Default.Star, null) }, onClick = { showMenu = false; onToggleFlag("favoriteBy") })
                                if (!chat.groupChat && otherUid.isNotBlank()) {
                                    DropdownMenuItem(text = { Text("Block User") }, leadingIcon = { Icon(Icons.Default.Block, null) }, onClick = { showMenu = false; onBlock(otherUid, otherName) })
                                    DropdownMenuItem(text = { Text("Report User") }, leadingIcon = { Icon(Icons.Default.Report, null) }, onClick = { showMenu = false; showReportDialog = true })
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = showSearch) {
                        OutlinedTextField(
                            value = searchTerm,
                            onValueChange = { searchTerm = it },
                            placeholder = { Text("Search inside conversation") },
                            trailingIcon = { IconButton(onClick = { showSearch = false; searchTerm = "" }) { Icon(Icons.Default.Close, "Close") } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    if (chat.pinnedMessageText.isNotBlank()) {
                        Surface(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.PushPin, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(chat.pinnedMessageText, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Messages list (NO ads ever inside private conversations!)
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(displayed, key = { it.id.ifBlank { it.clientMessageId } }) { msg ->
                    MessageBubble(
                        message = msg,
                        outgoing = msg.senderId == currentUserId,
                        bubbleStyle = extras.bubbleStyle,
                        onClick = { selectedMsg = msg }
                    )
                }
            }

            // Reply / Edit Banner
            AnimatedVisibility(visible = replyTarget != null || editingTarget != null) {
                Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(if (editingTarget != null) Icons.Default.Edit else Icons.AutoMirrored.Filled.Reply, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = editingTarget?.text ?: replyTarget?.text ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { replyTarget = null; editingTarget = null; draft = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel")
                        }
                    }
                }
            }

            // Attachment quick bar
            AnimatedVisibility(visible = showAttachRow) {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        AttachOption(Icons.Default.Image, "Photo") {
                            showAttachRow = false
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        AttachOption(Icons.Default.Description, "Document") {
                            showAttachRow = false
                            documentPicker.launch(arrayOf("*/*"))
                        }
                        AttachOption(Icons.Default.Schedule, "Disappear") {
                            showAttachRow = false
                            onSend("⏱ Disappearing mode active for new messages", MessageType.SYSTEM, "", "", "", "")
                        }
                    }
                }
            }

            // Composer
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f), tonalElevation = 6.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { showAttachRow = !showAttachRow }, modifier = Modifier.testTag("attach_media_button")) {
                        Icon(Icons.Default.AttachFile, contentDescription = "Attach media or document")
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            draft = it
                            onTyping(it.isNotBlank())
                        },
                        placeholder = { Text(if (isRecording) "Recording voice note…" else "Message securely…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).testTag("message_composer_input")
                    )
                    if (draft.isNotBlank()) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val textToSend = draft.trim()
                                    if (editingTarget != null) {
                                        onEdit(editingTarget!!.id, textToSend)
                                        editingTarget = null
                                    } else {
                                        onSend(textToSend, MessageType.TEXT, "", "", replyTarget?.id ?: "", replyTarget?.text ?: "")
                                        replyTarget = null
                                    }
                                    draft = ""
                                    onTyping(false)
                                },
                                modifier = Modifier.testTag("send_message_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color(0xFF041016))
                            }
                        }
                    } else {
                        Surface(
                            shape = CircleShape,
                            color = if (isRecording) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    if (isRecording) {
                                        try { recorder?.stop() } catch (_: Exception) {}
                                        recorder?.release()
                                        recorder = null
                                        isRecording = false
                                        voiceFile?.let { f ->
                                            onSend("🎤 Voice message", MessageType.VOICE, f.absolutePath, f.name, "", "")
                                        }
                                    } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                    } else {
                                        micPermission.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                },
                                modifier = Modifier.testTag("record_voice_button")
                            ) {
                                Icon(
                                    if (isRecording) Icons.Default.Stop else Icons.Default.Mic,
                                    contentDescription = if (isRecording) "Stop recording" else "Record voice message",
                                    tint = Color(0xFF041016)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Dialog (Reply, React, Pin, Star, Edit, Delete)
    selectedMsg?.let { msg ->
        AlertDialog(
            onDismissRequest = { selectedMsg = null },
            title = { Text("Message Options") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        QUICK_REACTIONS.forEach { emoji ->
                            Text(
                                text = emoji,
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier
                                    .clickable { onReact(msg, emoji); selectedMsg = null }
                                    .padding(4.dp)
                            )
                        }
                    }
                    TextButton(onClick = { replyTarget = msg; selectedMsg = null }) {
                        Icon(Icons.AutoMirrored.Filled.Reply, null); Spacer(Modifier.width(8.dp)); Text("Reply")
                    }
                    TextButton(onClick = { onPin(msg); selectedMsg = null }) {
                        Icon(Icons.Default.PushPin, null); Spacer(Modifier.width(8.dp)); Text("Pin message")
                    }
                    TextButton(onClick = { onStar(msg); selectedMsg = null }) {
                        Icon(Icons.Default.Star, null); Spacer(Modifier.width(8.dp)); Text("Star / Unstar")
                    }
                    if (msg.senderId == currentUserId && !msg.deleted) {
                        TextButton(onClick = { editingTarget = msg; draft = msg.text; selectedMsg = null }) {
                            Icon(Icons.Default.Edit, null); Spacer(Modifier.width(8.dp)); Text("Edit")
                        }
                        TextButton(onClick = { onDelete(msg.id); selectedMsg = null }) {
                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(8.dp)); Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedMsg = null }) { Text("Done") } }
        )
    }

    if (showReportDialog && otherUid.isNotBlank()) {
        var reason by remember { mutableStateOf("Spam or abuse") }
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text("Report $otherName") },
            text = {
                OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason") }, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = { onReport(otherUid, reason); showReportDialog = false }) { Text("Submit Report") }
            },
            dismissButton = { TextButton(onClick = { showReportDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AttachOption(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.clickable(onClick = onClick).padding(8.dp)
    ) {
        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f), modifier = Modifier.size(48.dp)) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun MessageBubble(
    message: ChatMessage,
    outgoing: Boolean,
    bubbleStyle: BubbleStyle,
    onClick: () -> Unit
) {
    val extras = LocalAatifExtras.current
    val shape = when (bubbleStyle) {
        BubbleStyle.ROUNDED -> RoundedCornerShape(18.dp)
        BubbleStyle.CLASSIC -> RoundedCornerShape(
            topStart = 18.dp,
            topEnd = 18.dp,
            bottomStart = if (outgoing) 18.dp else 4.dp,
            bottomEnd = if (outgoing) 4.dp else 18.dp
        )
        BubbleStyle.PILL -> RoundedCornerShape(24.dp)
    }
    val timeText = remember(message.createdAt) {
        message.createdAt?.toDate()?.let { SimpleDateFormat("HH:mm", Locale.getDefault()).format(it) } ?: ""
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = if (outgoing) extras.bubbleOutgoing else extras.bubbleIncoming,
            border = BorderStroke(0.8.dp, if (outgoing) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else extras.cardStroke),
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clickable(onClick = onClick)
        ) {
            Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                if (message.replyToText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.Black.copy(alpha = 0.16f),
                        modifier = Modifier.padding(bottom = 6.dp)
                    ) {
                        Text(
                            message.replyToText,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    fontStyle = if (message.deleted) FontStyle.Italic else FontStyle.Normal,
                    color = if (outgoing) extras.bubbleOnOutgoing else extras.bubbleOnIncoming
                )
                if (message.reactions.isNotEmpty()) {
                    Spacer(Modifier.height(4.dp))
                    Text(message.reactions.values.distinct().joinToString(" "), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.align(Alignment.End)
                ) {
                    if (message.edited) Text("edited", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(timeText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (outgoing) {
                        val icon = when (message.status) {
                            MessageStatus.PENDING.name -> Icons.Default.Schedule
                            MessageStatus.SENT.name -> Icons.Default.Done
                            else -> Icons.Default.DoneAll
                        }
                        Icon(
                            icon,
                            contentDescription = message.status,
                            modifier = Modifier.size(13.dp),
                            tint = if (message.status == MessageStatus.READ.name) extras.softCyan else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
