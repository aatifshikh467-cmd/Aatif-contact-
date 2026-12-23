package com.example.ui.communities

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AccountType
import com.example.data.model.GroupInfo
import com.example.data.model.UserProfile
import com.example.ui.UiState
import com.example.ui.components.PremiumEmptyState
import com.example.ui.theme.LocalAatifExtras

@Composable
fun CommunitiesScreen(
    groupsState: UiState<List<GroupInfo>>,
    profile: UserProfile?,
    onCreateGroup: (name: String, desc: String, community: Boolean) -> Unit,
    onPostAnnouncement: (GroupInfo, String) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }
    var announceGroup by remember { mutableStateOf<GroupInfo?>(null) }
    val extras = LocalAatifExtras.current

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (profile?.accountType == AccountType.BUSINESS.name) {
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(modifier = Modifier.fillMaxWidth().height(104.dp)) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_business_banner),
                                    contentDescription = "Business Profile Banner",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                )
                                Row(
                                    modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(Icons.Default.BusinessCenter, null, tint = extras.goldAccent)
                                    Text(
                                        profile.business.businessName.ifBlank { profile.displayName },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    "${profile.business.category.ifBlank { "Business" }} · Hours: ${profile.business.workingHours}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extras.goldAccent
                                )
                                if (profile.business.description.isNotBlank()) {
                                    Text(profile.business.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text(
                                    "Share link: aatifconnect://u/${profile.username}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            when (groupsState) {
                UiState.Loading -> item { Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                is UiState.Error -> item { PremiumEmptyState(Icons.Default.Groups, "Unable to sync groups", groupsState.message) }
                is UiState.Success -> {
                    if (groupsState.data.isEmpty()) {
                        item {
                            PremiumEmptyState(
                                icon = Icons.Default.Groups,
                                title = "No groups or communities yet",
                                subtitle = "Create private groups, assign admins, share invite codes, and post community announcements.",
                                primaryLabel = "Create Group / Community",
                                onPrimaryClick = { showCreate = true }
                            )
                        }
                    } else {
                        items(groupsState.data, key = { it.id }) { g ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, extras.cardStroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(
                                            if (g.community) Icons.Default.Campaign else Icons.Default.Group,
                                            contentDescription = null,
                                            tint = if (g.community) extras.goldAccent else MaterialTheme.colorScheme.primary
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                            Text("${g.memberUids.size} members · Invite: ${g.inviteCode}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                        }
                                        TextButton(onClick = { announceGroup = g }) { Text("Announce") }
                                    }
                                    if (g.description.isNotBlank()) {
                                        Text(g.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    if (g.announcements.isNotEmpty()) {
                                        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)) {
                                            Text(
                                                "📣 ${g.announcements.first()}",
                                                style = MaterialTheme.typography.bodySmall,
                                                modifier = Modifier.padding(10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreate = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = Color(0xFF041016),
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp).testTag("create_group_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = "Create group or community")
        }
    }

    if (showCreate) {
        var name by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var isCommunity by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("New Group / Community") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Community with Announcements")
                        Switch(checked = isCommunity, onCheckedChange = { isCommunity = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = { onCreateGroup(name, desc, isCommunity); showCreate = false }, enabled = name.trim().length >= 2) {
                    Text("Create")
                }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }

    announceGroup?.let { group ->
        var text by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { announceGroup = null },
            title = { Text("Post Announcement") },
            text = {
                OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Announcement to ${group.name}") }, maxLines = 3, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                Button(onClick = { onPostAnnouncement(group, text); announceGroup = null }, enabled = text.isNotBlank()) { Text("Post") }
            },
            dismissButton = { TextButton(onClick = { announceGroup = null }) { Text("Cancel") } }
        )
    }
}
