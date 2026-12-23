package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BluetoothConnected
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.core.qr.QrCodeGenerator
import com.example.data.model.ConnectionMode
import com.example.ui.theme.LocalAatifExtras

@Composable
fun AatifLogoMark(
    size: Dp = 40.dp,
    animated: Boolean = false
) {
    val transition = rememberInfiniteTransition(label = "logoPulse")
    val pulse by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (animated) 1.06f else 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseScale"
    )
    val extras = LocalAatifExtras.current
    Surface(
        modifier = Modifier
            .size(size)
            .scale(pulse),
        shape = RoundedCornerShape(size * 0.28f),
        color = Color(0xFF091627),
        border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.45f)),
        shadowElevation = 6.dp
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_app_icon_fg),
            contentDescription = "AATIF CONNECT Logo",
            contentScale = ContentScale.Crop
        )
    }
}

@Composable
fun ConnectionStatusPill(mode: ConnectionMode, pendingCount: Int = 0) {
    val extras = LocalAatifExtras.current
    val (label, color, icon) = when (mode) {
        ConnectionMode.ONLINE -> Triple(
            if (pendingCount > 0) "Syncing $pendingCount" else "Online",
            extras.statusOnline,
            if (pendingCount > 0) Icons.Default.Sync else Icons.Default.Wifi
        )
        ConnectionMode.OFFLINE -> Triple(
            if (pendingCount > 0) "Offline ($pendingCount queued)" else "Offline",
            extras.statusOffline,
            Icons.Default.CloudOff
        )
        ConnectionMode.RECONNECTING -> Triple("Reconnecting", Color(0xFFF59E0B), Icons.Default.Sync)
        ConnectionMode.BLUETOOTH -> Triple("Bluetooth", extras.statusBle, Icons.Default.BluetoothConnected)
    }
    val animColor by animateColorAsState(color, label = "statusColor")
    Surface(
        shape = CircleShape,
        color = animColor.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, animColor.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(icon, contentDescription = label, tint = animColor, modifier = Modifier.size(13.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = animColor,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun UserAvatar(
    name: String,
    photoUrl: String,
    size: Dp = 48.dp,
    online: Boolean = false,
    business: Boolean = false
) {
    val extras = LocalAatifExtras.current
    Box(modifier = Modifier.size(size)) {
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = photoUrl,
                contentDescription = "$name avatar",
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape),
                contentScale = ContentScale.Crop
            )
        } else {
            val initials = remember(name) {
                name.trim().split(" ").filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
                    .ifBlank { "A" }
            }
            Box(
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            if (business) listOf(extras.goldAccent.copy(alpha = 0.85f), MaterialTheme.colorScheme.primary)
                            else listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFF060D1A),
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (online) {
            Box(
                modifier = Modifier
                    .size((size * 0.28f).coerceAtLeast(10.dp))
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(extras.statusOnline)
            )
        } else if (business) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(extras.goldAccent),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.VerifiedUser, contentDescription = "Business account", tint = Color(0xFF060D1A), modifier = Modifier.size(10.dp))
            }
        }
    }
}

@Composable
fun PremiumEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryLabel: String? = null,
    onPrimaryClick: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondaryClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val extras = LocalAatifExtras.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(76.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.30f))
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            }
        }
        Spacer(Modifier.height(18.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (primaryLabel != null && onPrimaryClick != null) {
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onPrimaryClick,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .height(50.dp)
                    .testTag("empty_primary_action")
            ) {
                Text(primaryLabel, fontWeight = FontWeight.SemiBold)
            }
        }
        if (secondaryLabel != null && onSecondaryClick != null) {
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onSecondaryClick,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(secondaryLabel)
            }
        }
    }
}

@Composable
fun ProfileQrDialog(
    displayName: String,
    username: String,
    onShareLink: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val deepLink = "aatifconnect://u/$username"
    val bitmap = remember(deepLink) { QrCodeGenerator.generate(deepLink, 512) }
    val extras = LocalAatifExtras.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.35f)),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Connect by QR", style = MaterialTheme.typography.titleLarge)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Close QR dialog")
                    }
                }
                Spacer(Modifier.height(12.dp))
                if (bitmap != null) {
                    Surface(shape = RoundedCornerShape(20.dp), color = Color.White, shadowElevation = 4.dp) {
                        Image(
                            bitmap = bitmap.asImageBitmap(),
                            contentDescription = "Profile QR Code for @$username",
                            modifier = Modifier
                                .size(210.dp)
                                .padding(12.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("@$username", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(6.dp))
                Text(
                    "No phone number shared — friends can add you directly with this QR code or link.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = { onShareLink(deepLink) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_profile_link_button"),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share Profile Link")
                }
            }
        }
    }
}
