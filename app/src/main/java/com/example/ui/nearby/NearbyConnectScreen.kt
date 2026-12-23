package com.example.ui.nearby

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.bluetooth.NearbyConnectManager
import com.example.core.bluetooth.NearbyLinkState
import com.example.core.bluetooth.NearbyPeer
import com.example.data.local.NearbyMessageEntity
import com.example.ui.theme.LocalAatifExtras

@Composable
fun NearbyConnectScreen(
    nearbyManager: NearbyConnectManager,
    messages: List<NearbyMessageEntity>,
    invisibleMode: Boolean,
    aliasSeed: String,
    onToggleInvisible: (Boolean) -> Unit,
    onSendOfflineMessage: (String) -> Unit,
    onBlockPeer: (NearbyPeer) -> Unit
) {
    val isAvailable by nearbyManager.isBluetoothAvailable.collectAsStateWithLifecycle()
    val isEnabled by nearbyManager.isBluetoothEnabled.collectAsStateWithLifecycle()
    val linkState by nearbyManager.linkState.collectAsStateWithLifecycle()
    val localToken by nearbyManager.localToken.collectAsStateWithLifecycle()
    val peers by nearbyManager.discoveredPeers.collectAsStateWithLifecycle()
    val connectedPeer by nearbyManager.connectedPeer.collectAsStateWithLifecycle()
    val pendingFrom by nearbyManager.pendingRequestFrom.collectAsStateWithLifecycle()
    val statusMsg by nearbyManager.statusMessage.collectAsStateWithLifecycle()
    val isTalking by nearbyManager.isTransmittingVoice.collectAsStateWithLifecycle()
    val isMuted by nearbyManager.isMicMuted.collectAsStateWithLifecycle()
    val extras = LocalAatifExtras.current

    var offlineDraft by remember { mutableStateOf("") }

    val btPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_ADVERTISE,
                Manifest.permission.BLUETOOTH_CONNECT
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    val btPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (nearbyManager.hasRequiredPermissions()) {
            nearbyManager.startDiscovery(aliasSeed)
        }
    }
    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }

    val pulse by rememberInfiniteTransition(label = "radar").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(1700), RepeatMode.Reverse),
        label = "radarScale"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(modifier = Modifier.size(156.dp), contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(id = R.drawable.img_nearby_radar),
                            contentDescription = "Bluetooth Nearby Radar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(150.dp)
                                .scale(if (linkState == NearbyLinkState.ADVERTISING_SCANNING) pulse else 1f)
                                .clip(CircleShape)
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (linkState == NearbyLinkState.CONNECTED) Icons.Default.BluetoothConnected else Icons.Default.Bluetooth,
                                    contentDescription = "Bluetooth status",
                                    tint = Color(0xFF041016)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("NEARBY CONNECT", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "Anonymous Token: $localToken · Gmail Never Shared",
                        style = MaterialTheme.typography.labelSmall,
                        color = extras.softCyan
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        statusMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                if (linkState == NearbyLinkState.ADVERTISING_SCANNING) {
                                    nearbyManager.stopDiscovery()
                                } else if (!nearbyManager.hasRequiredPermissions()) {
                                    btPermLauncher.launch(btPermissions)
                                } else {
                                    nearbyManager.startDiscovery(aliasSeed)
                                }
                            },
                            enabled = isAvailable,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("nearby_scan_button")
                        ) {
                            Text(if (linkState == NearbyLinkState.ADVERTISING_SCANNING) "Stop Scan" else "Scan Nearby")
                        }
                        if (connectedPeer != null) {
                            OutlinedButton(
                                onClick = { nearbyManager.disconnect() },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Default.Close, null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Disconnect")
                            }
                        }
                    }
                    if (!isAvailable || !isEnabled) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            if (!isAvailable) "Bluetooth hardware unavailable in this environment — physical Android devices required."
                            else "Turn on Bluetooth in device settings to scan for peers (~10m range).",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.goldAccent,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, extras.cardStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.VisibilityOff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Invisible Mode", style = MaterialTheme.typography.titleMedium)
                        Text("Stop BLE advertising while keeping control", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = invisibleMode, onCheckedChange = { onToggleInvisible(it); nearbyManager.setInvisibleMode(it) })
                }
            }
        }

        // Incoming Connection Request Approval Card
        if (pendingFrom != null) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Connection request from $pendingFrom", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = { nearbyManager.acceptIncomingConnection() }, modifier = Modifier.weight(1f)) { Text("Accept") }
                            OutlinedButton(onClick = { nearbyManager.rejectIncomingConnection() }, modifier = Modifier.weight(1f)) { Text("Decline") }
                        }
                    }
                }
            }
        }

        // Active Connected Peer Offline Chat + Experimental Push-to-Talk
        if (connectedPeer != null) {
            item {
                val peer = connectedPeer!!
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.softCyan.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Column {
                                Text("Connected: ${peer.alias}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text("AES-256-GCM Encrypted RFCOMM Link", style = MaterialTheme.typography.labelSmall, color = extras.softCyan)
                            }
                            IconButton(onClick = { onBlockPeer(peer) }) {
                                Icon(Icons.Default.Block, contentDescription = "Block peer", tint = MaterialTheme.colorScheme.error)
                            }
                        }

                        // Experimental Push-to-Talk Hold Button
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isTalking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onPress = {
                                            micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                            nearbyManager.startPushToTalk()
                                            tryAwaitRelease()
                                            nearbyManager.stopPushToTalk()
                                        }
                                    )
                                }
                        ) {
                            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (isMuted) Icons.Default.MicOff else Icons.Default.Mic, null, tint = if (isTalking) Color(0xFF041016) else MaterialTheme.colorScheme.onSurface)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    if (isTalking) "Transmitting PCM Audio…" else "Hold to Talk (Experimental BT Voice)",
                                    color = if (isTalking) Color(0xFF041016) else MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Text(
                            "Experimental: Bluetooth voice requires two paired physical Android devices. Video over Bluetooth is not supported.",
                            style = MaterialTheme.typography.labelSmall,
                            color = extras.goldAccent
                        )

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = offlineDraft,
                                onValueChange = { offlineDraft = it },
                                placeholder = { Text("Send offline text…") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            Button(
                                onClick = {
                                    if (offlineDraft.isNotBlank()) {
                                        onSendOfflineMessage(offlineDraft.trim())
                                        offlineDraft = ""
                                    }
                                },
                                shape = CircleShape,
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send offline message")
                            }
                        }
                    }
                }
            }
        }

        // Discovered Peers List
        if (peers.isNotEmpty()) {
            item { Text("Nearby Devices (${peers.size})", style = MaterialTheme.typography.titleMedium) }
            items(peers, key = { it.address }) { peer ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, extras.cardStroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Default.Bluetooth, null, tint = extras.softCyan)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(peer.alias, style = MaterialTheme.typography.titleMedium)
                            Text("Approx. ~${"%.1f".format(peer.estimatedMeters)}m · RSSI ${peer.rssi} dBm", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Button(onClick = { nearbyManager.requestConnect(peer) }, shape = RoundedCornerShape(12.dp)) {
                            Text("Connect")
                        }
                    }
                }
            }
        }

        // Stored Offline Messages Log
        if (messages.isNotEmpty()) {
            item { Text("Offline Message History", style = MaterialTheme.typography.titleMedium) }
            items(messages, key = { it.messageId }) { m ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = if (m.outgoing) Arrangement.End else Arrangement.Start) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (m.outgoing) extras.bubbleOutgoing else extras.bubbleIncoming,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                            Text(m.plainPreview, style = MaterialTheme.typography.bodyMedium)
                            Text("${m.status} · Encrypted Local", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}
