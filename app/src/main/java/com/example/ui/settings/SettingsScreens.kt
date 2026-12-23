package com.example.ui.settings

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsEthernet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricLockManager
import com.example.data.local.LocalAppPreferences
import com.example.data.model.BlockedUserDoc
import com.example.data.model.DeviceSession
import com.example.data.model.UserProfile
import com.example.ui.components.AatifLogoMark
import com.example.ui.components.UserAvatar
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AppThemeId
import com.example.ui.theme.BubbleStyle
import com.example.ui.theme.ChatWallpaperId
import com.example.ui.theme.FontScaleOption
import com.example.ui.theme.LocalAatifExtras
import kotlinx.coroutines.launch

private enum class SettingsSection(val title: String) {
    ROOT("Settings"),
    APPEARANCE("Themes & Appearance"),
    PRIVACY("Privacy"),
    SECURITY("Security & Biometric Lock"),
    ACCOUNT("Account & Devices"),
    NOTIFICATIONS("Notifications"),
    LANGUAGE("Language"),
    WEBRTC_TURN("WebRTC Calling Servers"),
    ADMOB("AdMob Monetization"),
    HELP_ABOUT("Help & About")
}

@Composable
fun SettingsScreen(
    profile: UserProfile?,
    prefs: LocalAppPreferences,
    devices: List<DeviceSession>,
    blockedUsers: List<BlockedUserDoc>,
    onOpenQr: () -> Unit,
    onSelectTheme: (AppThemeId) -> Unit,
    onSelectAccent: (AccentPreset?) -> Unit,
    onToggleAmoled: (Boolean) -> Unit,
    onSelectWallpaper: (ChatWallpaperId) -> Unit,
    onSelectBubbleStyle: (BubbleStyle) -> Unit,
    onSelectFontScale: (FontScaleOption) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSaveSecurity: suspend (Boolean, Long, Boolean, Boolean, Boolean) -> Unit,
    onSaveNotifications: suspend (Boolean, Boolean, Boolean) -> Unit,
    onSaveAdMob: suspend (Boolean, Boolean, Boolean, String) -> Unit,
    onSaveTurn: suspend (String, String, String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onExportData: ((String) -> Unit) -> Unit,
    onDeleteAccount: () -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val extras = LocalAatifExtras.current
    var section by remember { mutableStateOf(SettingsSection.ROOT) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    BackHandler(enabled = section != SettingsSection.ROOT) { section = SettingsSection.ROOT }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (section != SettingsSection.ROOT) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    IconButton(onClick = { section = SettingsSection.ROOT }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Settings")
                    }
                    Text(section.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        when (section) {
            SettingsSection.ROOT -> {
                // Profile Card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.35f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            UserAvatar(profile?.displayName ?: "Aatif", profile?.photoUrl ?: "", 58.dp, online = true, business = profile?.accountType == "BUSINESS")
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile?.displayName ?: "AATIF CONNECT User", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                Text("@${profile?.username ?: "user"}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(profile?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = onOpenQr, modifier = Modifier.testTag("settings_qr_button")) {
                                Icon(Icons.Default.QrCode2, contentDescription = "My QR Code", tint = extras.goldAccent)
                            }
                        }
                    }
                }

                item { SettingsRowItem(Icons.Default.Palette, "Appearance & Theme Store", "8 themes, accents, AMOLED, wallpapers, font size") { section = SettingsSection.APPEARANCE } }
                item { SettingsRowItem(Icons.Default.Lock, "Privacy", "Last seen, read receipts, blocked users (${blockedUsers.size})") { section = SettingsSection.PRIVACY } }
                item { SettingsRowItem(Icons.Default.Fingerprint, "Security & Biometric Lock", if (prefs.fingerprintEnabled) "Fingerprint Lock Active" else "Configure fingerprint & screenshot lock") { section = SettingsSection.SECURITY } }
                item { SettingsRowItem(Icons.Default.AccountCircle, "Account & Devices", "${devices.size} active device(s), export & delete") { section = SettingsSection.ACCOUNT } }
                item { SettingsRowItem(Icons.Default.Notifications, "Notifications", "Sounds, vibration & privacy previews") { section = SettingsSection.NOTIFICATIONS } }
                item { SettingsRowItem(Icons.Default.Language, "Language", when (prefs.languageCode) { "hi" -> "Hindi (हिन्दी)"; "ur" -> "Urdu (اردو)"; else -> "English" }) { section = SettingsSection.LANGUAGE } }
                item { SettingsRowItem(Icons.Default.SettingsEthernet, "WebRTC STUN/TURN Servers", if (prefs.turnServerUrl.isBlank()) "STUN active (add TURN for cellular)" else "Custom TURN configured") { section = SettingsSection.WEBRTC_TURN } }
                item { SettingsRowItem(Icons.Default.AttachMoney, "AdMob Monetization", if (prefs.adsEnabled && prefs.adsConsentGranted) "Test Ads Enabled" else "Disabled (policy-safe default)") { section = SettingsSection.ADMOB } }
                item { SettingsRowItem(Icons.AutoMirrored.Filled.HelpOutline, "Help, Privacy & About", "AATIF CONNECT v1.0 · Policies & disclosures") { section = SettingsSection.HELP_ABOUT } }

                item {
                    Button(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF1F1F1F)
                        ),
                        border = BorderStroke(1.dp, Color(0xFF747775)),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("switch_google_account_button")
                    ) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(id = com.example.R.drawable.ic_google_logo),
                            contentDescription = "Google logo",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Switch Google Account", fontWeight = FontWeight.SemiBold, color = Color(0xFF1F1F1F))
                    }
                }
                item {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            SettingsSection.APPEARANCE -> {
                item { Text("Theme Store (8 Themes)", style = MaterialTheme.typography.titleMedium) }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppThemeId.entries.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                pair.forEach { themeId ->
                                    val selected = prefs.themeConfig.themeId == themeId
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = themeId.previewBg,
                                        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) themeId.previewPrimary else extras.cardStroke),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(74.dp)
                                            .clickable { onSelectTheme(themeId) }
                                            .testTag("theme_card_${themeId.name}")
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.SpaceBetween) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                Box(Modifier.size(12.dp).clip(CircleShape).background(themeId.previewPrimary))
                                                Box(Modifier.size(12.dp).clip(CircleShape).background(themeId.previewAccent))
                                            }
                                            Text(
                                                themeId.displayName,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (themeId.darkTheme) Color.White else Color(0xFF0B1629),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    SettingsSwitchCard("Pure AMOLED Black Mode", "Override dark themes with #000000 pixels", prefs.themeConfig.amoledOverride) {
                        onToggleAmoled(it)
                    }
                }
                item { Text("Accent Color", style = MaterialTheme.typography.titleMedium) }
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = prefs.themeConfig.accentOverride == null, onClick = { onSelectAccent(null) }, label = { Text("Default") })
                        AccentPreset.entries.forEach { preset ->
                            FilterChip(selected = prefs.themeConfig.accentOverride == preset, onClick = { onSelectAccent(preset) }, label = { Text(preset.displayName) })
                        }
                    }
                }
                item { Text("Chat Wallpaper", style = MaterialTheme.typography.titleMedium) }
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChatWallpaperId.entries.forEach { w ->
                            FilterChip(selected = prefs.themeConfig.wallpaperId == w, onClick = { onSelectWallpaper(w) }, label = { Text(w.displayName) })
                        }
                    }
                }
                item { Text("Bubble Style", style = MaterialTheme.typography.titleMedium) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BubbleStyle.entries.forEach { b ->
                            FilterChip(selected = prefs.themeConfig.bubbleStyle == b, onClick = { onSelectBubbleStyle(b) }, label = { Text(b.displayName) })
                        }
                    }
                }
                item { Text("Font Size", style = MaterialTheme.typography.titleMedium) }
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FontScaleOption.entries.forEach { f ->
                            FilterChip(selected = prefs.themeConfig.fontScale == f, onClick = { onSelectFontScale(f) }, label = { Text(f.displayName) })
                        }
                    }
                }
            }

            SettingsSection.SECURITY -> {
                item {
                    val avail = remember { BiometricLockManager.checkAvailability(context) }
                    SettingsSwitchCard(
                        "Fingerprint / Biometric App Lock",
                        if (avail == BiometricAvailability.AVAILABLE) "Device supports BiometricPrompt + PIN fallback" else "Status: ${avail.name.lowercase()}",
                        prefs.fingerprintEnabled
                    ) { enabled ->
                        scope.launch {
                            onSaveSecurity(enabled, prefs.autoLockSeconds, prefs.hideMessagePreviews, prefs.screenshotProtection, prefs.disappearingDefault)
                        }
                    }
                }
                item { Text("Auto-Lock Delay", style = MaterialTheme.typography.titleMedium) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0L to "Immediate", 30L to "30s", 60L to "1m", 300L to "5m").forEach { (sec, label) ->
                            FilterChip(
                                selected = prefs.autoLockSeconds == sec,
                                onClick = {
                                    scope.launch {
                                        onSaveSecurity(prefs.fingerprintEnabled, sec, prefs.hideMessagePreviews, prefs.screenshotProtection, prefs.disappearingDefault)
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }
                item {
                    SettingsSwitchCard("Hide Notification Previews", "Never expose message content on lock screen", prefs.hideMessagePreviews) {
                        scope.launch { onSaveSecurity(prefs.fingerprintEnabled, prefs.autoLockSeconds, it, prefs.screenshotProtection, prefs.disappearingDefault) }
                    }
                }
                item {
                    SettingsSwitchCard("Screenshot Protection (FLAG_SECURE)", "Block screenshots and screen recording inside app", prefs.screenshotProtection) {
                        scope.launch { onSaveSecurity(prefs.fingerprintEnabled, prefs.autoLockSeconds, prefs.hideMessagePreviews, it, prefs.disappearingDefault) }
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = extras.goldAccent.copy(alpha = 0.1f), border = BorderStroke(1.dp, extras.goldAccent.copy(alpha = 0.35f))) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Encryption Disclosure", style = MaterialTheme.typography.labelLarge, color = extras.goldAccent)
                            Text(
                                "Nearby Connect Bluetooth payloads use AES-256-GCM session encryption. Internet chats use TLS + Firebase Security Rules. Full cross-device Signal/X3DH end-to-end encryption is NOT yet enabled until an audited pre-key server is deployed.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            SettingsSection.PRIVACY -> {
                item {
                    Text("Blocked Users (${blockedUsers.size})", style = MaterialTheme.typography.titleMedium)
                }
                if (blockedUsers.isEmpty()) {
                    item { Text("No blocked users.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                } else {
                    blockedUsers.forEach { b ->
                        item {
                            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extras.cardStroke)) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("@${b.blockedUsername.ifBlank { b.blockedUid.take(8) }}")
                                    TextButton(onClick = { onUnblockUser(b.blockedUid) }) { Text("Unblock") }
                                }
                            }
                        }
                    }
                }
            }

            SettingsSection.ACCOUNT -> {
                item {
                    Text("Active Device Sessions (${devices.size})", style = MaterialTheme.typography.titleMedium)
                }
                devices.forEach { d ->
                    item {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extras.cardStroke)) {
                            Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Icon(Icons.Default.Devices, null, tint = MaterialTheme.colorScheme.primary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(d.deviceName, style = MaterialTheme.typography.titleMedium)
                                    Text(d.platform, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                item {
                    Button(
                        onClick = {
                            onExportData { json ->
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "AATIF CONNECT Data Export")
                                    putExtra(Intent.EXTRA_TEXT, json)
                                }
                                context.startActivity(Intent.createChooser(sendIntent, "Export Personal Data"))
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.Download, null); Spacer(Modifier.width(8.dp)); Text("Export Personal Data (JSON)")
                    }
                }
                item {
                    Button(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Default.DeleteForever, null); Spacer(Modifier.width(8.dp)); Text("Delete Account Permanently")
                    }
                }
            }

            SettingsSection.NOTIFICATIONS -> {
                item {
                    SettingsSwitchCard("Message Notification Sounds", "Play tone on incoming messages", prefs.notifyMessageSounds) {
                        scope.launch { onSaveNotifications(it, prefs.notifyCallSounds, prefs.notifyVibration) }
                    }
                }
                item {
                    SettingsSwitchCard("Incoming Call Ringtone", "Play ringtone for WebRTC voice/video calls", prefs.notifyCallSounds) {
                        scope.launch { onSaveNotifications(prefs.notifyMessageSounds, it, prefs.notifyVibration) }
                    }
                }
                item {
                    SettingsSwitchCard("Vibration Feedback", "Haptic alert for calls and messages", prefs.notifyVibration) {
                        scope.launch { onSaveNotifications(prefs.notifyMessageSounds, prefs.notifyCallSounds, it) }
                    }
                }
            }

            SettingsSection.LANGUAGE -> {
                listOf("en" to "English", "hi" to "Hindi (हिन्दी)", "ur" to "Urdu (اردو)").forEach { (code, label) ->
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (prefs.languageCode == code) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (prefs.languageCode == code) MaterialTheme.colorScheme.primary else extras.cardStroke),
                            modifier = Modifier.fillMaxWidth().clickable { onSelectLanguage(code) }
                        ) {
                            Row(modifier = Modifier.padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(label, style = MaterialTheme.typography.titleMedium)
                                if (prefs.languageCode == code) Text("Active", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }

            SettingsSection.WEBRTC_TURN -> {
                item {
                    var url by remember { mutableStateOf(prefs.turnServerUrl) }
                    var user by remember { mutableStateOf(prefs.turnUsername) }
                    var pass by remember { mutableStateOf(prefs.turnPassword) }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Google STUN servers are configured automatically. Add a TURN relay server below for strict NAT/firewall calling reliability.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("TURN URL (e.g. turn:host:3478)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("TURN Username") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("TURN Credential") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = { scope.launch { onSaveTurn(url, user, pass) } }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Save TURN Config")
                        }
                    }
                }
            }

            SettingsSection.ADMOB -> {
                item {
                    var unitId by remember { mutableStateOf(prefs.bannerAdUnitId) }
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            "AdMob stays disabled by default until valid credentials, privacy consent, and Google Play approvals are configured. Ads never appear inside private chats, voice calls, or video calls.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SettingsSwitchCard("Enable Monetization", "Off by default for compliant launch", prefs.adsEnabled) {
                            scope.launch { onSaveAdMob(it, prefs.adsTestMode, prefs.adsConsentGranted, unitId) }
                        }
                        SettingsSwitchCard("Privacy Consent Granted", "Required before initializing Mobile Ads SDK", prefs.adsConsentGranted) {
                            scope.launch { onSaveAdMob(prefs.adsEnabled, prefs.adsTestMode, it, unitId) }
                        }
                        SettingsSwitchCard("Test Mode Ads", "Use Google test ad unit IDs during development", prefs.adsTestMode) {
                            scope.launch { onSaveAdMob(prefs.adsEnabled, it, prefs.adsConsentGranted, unitId) }
                        }
                        OutlinedTextField(value = unitId, onValueChange = { unitId = it }, label = { Text("Banner Ad Unit ID") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                        Button(onClick = { scope.launch { onSaveAdMob(prefs.adsEnabled, prefs.adsTestMode, prefs.adsConsentGranted, unitId) } }, modifier = Modifier.fillMaxWidth()) {
                            Text("Save AdMob Config")
                        }
                    }
                }
            }

            SettingsSection.HELP_ABOUT -> {
                item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AatifLogoMark(size = 76.dp)
                        Text("AATIF CONNECT", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text("Version 1.0.0 · Connect Freely. Communicate Privately.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                item {
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(1.dp, extras.cardStroke)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Missing External Config Checklist", style = MaterialTheme.typography.titleMedium, color = extras.goldAccent)
                            Text("• Firebase Cloud Storage & FCM push notifications require console setup.", style = MaterialTheme.typography.bodySmall)
                            Text("• Production TURN relay server recommended for cross-network WebRTC calls.", style = MaterialTheme.typography.bodySmall)
                            Text("• Production AdMob App ID & Privacy Consent form required before monetization.", style = MaterialTheme.typography.bodySmall)
                            Text("• Nearby Connect Bluetooth voice must be verified on two physical Android devices.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Account?") },
            text = { Text("This removes your AATIF CONNECT profile, username, and local offline caches permanently.") },
            confirmButton = {
                TextButton(onClick = { showDeleteConfirm = false; onDeleteAccount() }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingsRowItem(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val extras = LocalAatifExtras.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.cardStroke),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsSwitchCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val extras = LocalAatifExtras.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
