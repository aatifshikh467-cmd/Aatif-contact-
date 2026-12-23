package com.example.ui.auth

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.model.AccountType
import com.example.data.model.BusinessProfile
import com.example.data.model.PrivacySettings
import com.example.data.model.SecuritySettings
import com.example.data.model.UserProfile
import com.example.data.model.VisibilityScope
import com.example.data.remote.AuthSignInState
import com.example.data.remote.PlayServicesStatus
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.checkGooglePlayServicesStatus
import com.example.data.remote.findActivity
import com.example.data.remote.launchPlayServicesResolution
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.onGoogleSignInWithButtonOptionClicked
import com.example.data.remote.openAddGoogleAccountSettings
import com.example.ui.components.AatifLogoMark
import com.example.ui.theme.LocalAatifExtras
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import androidx.compose.material3.OutlinedButton

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var authState by remember { mutableStateOf<AuthSignInState>(AuthSignInState.Idle) }
    val extras = LocalAatifExtras.current

    LaunchedEffect(Unit) {
        val playStatus = checkGooglePlayServicesStatus(context)
        if (playStatus is PlayServicesStatus.Unavailable) {
            authState = AuthSignInState.PlayServicesUnavailable(
                message = playStatus.message,
                statusCode = playStatus.statusCode,
                isResolvable = playStatus.isResolvable
            )
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = { },
            scope = scope
        )
    }

    AuthScreenContent(
        authState = authState,
        extrasGold = extras.goldAccent,
        extrasCardStroke = extras.cardStroke,
        onPrimarySignIn = {
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onStateChanged = { authState = it },
                scope = scope
            )
        },
        onManualFallbackSignIn = {
            onGoogleSignInWithButtonOptionClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onStateChanged = { authState = it },
                scope = scope
            )
        },
        onOpenAddAccount = {
            val opened = openAddGoogleAccountSettings(context)
            if (!opened) {
                authState = AuthSignInState.Error(
                    message = "Unable to open Android Settings. Open Settings → Passwords & accounts manually to add a Google account.",
                    canUseManualFallback = true
                )
            }
        },
        onFixPlayServices = { statusCode ->
            val activity = context.findActivity()
            if (activity != null && launchPlayServicesResolution(activity, statusCode)) {
                authState = AuthSignInState.Idle
            } else {
                authState = AuthSignInState.PlayServicesUnavailable(
                    message = "Could not open the Play Services updater. Please use an Android device or emulator image with Google Play Services installed.",
                    statusCode = statusCode,
                    isResolvable = false
                )
            }
        }
    )
}

@Composable
internal fun AuthScreenContent(
    authState: AuthSignInState,
    extrasGold: Color,
    extrasCardStroke: Color,
    onPrimarySignIn: () -> Unit,
    onManualFallbackSignIn: () -> Unit,
    onOpenAddAccount: () -> Unit,
    onFixPlayServices: (Int) -> Unit
) {
    val isLoading = authState is AuthSignInState.Loading
    val hasIssue = authState is AuthSignInState.Error ||
        authState is AuthSignInState.Cancelled ||
        authState is AuthSignInState.NoAccountsAvailable

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF040914), MaterialTheme.colorScheme.background, Color(0xFF081A24))
                )
            )
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_welcome_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alpha = 0.55f,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, MaterialTheme.colorScheme.background.copy(alpha = 0.85f), MaterialTheme.colorScheme.background)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                AatifLogoMark(size = 44.dp, animated = true)
                Column {
                    Text(
                        "AATIF CONNECT",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        "Private Communication Super App",
                        style = MaterialTheme.typography.labelSmall,
                        color = extrasGold
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Connect Freely.\nCommunicate Privately.",
                    style = MaterialTheme.typography.displayLarge,
                    color = Color.White
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "No phone number. No SIM card. Sign in exclusively with your Google account for encrypted messaging, HD WebRTC calls, and offline Bluetooth Nearby Connect.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color(0xFFCBD5E1)
                )
                Spacer(Modifier.height(22.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureBadge(Icons.Default.Shield, "No Phone #", Modifier.weight(1f))
                    FeatureBadge(Icons.Default.Videocam, "HD WebRTC", Modifier.weight(1f))
                    FeatureBadge(Icons.Default.Bluetooth, "BLE Offline", Modifier.weight(1f))
                }

                Spacer(Modifier.height(24.dp))

                AuthStatusBanner(
                    authState = authState,
                    extrasGold = extrasGold,
                    onManualFallbackSignIn = onManualFallbackSignIn,
                    onOpenAddAccount = onOpenAddAccount,
                    onFixPlayServices = onFixPlayServices
                )

                // Official Google Sign-In branding: white surface, hairline #747775 stroke, 4-color G mark, #1F1F1F text
                Button(
                    onClick = onPrimarySignIn,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(28.dp),
                    border = BorderStroke(1.dp, Color(0xFF747775)),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF1F1F1F),
                        disabledContainerColor = Color(0xFFE2E8F0),
                        disabledContentColor = Color(0xFF475569)
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp, pressedElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag("google_sign_in_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF1F1F1F)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Verifying with Google…",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1F1F1F)
                        )
                    } else {
                        Image(
                            painter = painterResource(id = R.drawable.ic_google_logo),
                            contentDescription = "Google logo",
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (hasIssue) "Retry — Continue with Google" else "Continue with Google",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF1F1F1F)
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    "Shows available Google/Gmail accounts on your device · Verified securely via Firebase Authentication · No phone number or SIM required",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF94A3B8),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun AuthStatusBanner(
    authState: AuthSignInState,
    extrasGold: Color,
    onManualFallbackSignIn: () -> Unit,
    onOpenAddAccount: () -> Unit,
    onFixPlayServices: (Int) -> Unit
) {
    when (authState) {
        AuthSignInState.Idle, AuthSignInState.Loading -> Unit
        is AuthSignInState.NoAccountsAvailable -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = extrasGold.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, extrasGold.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("auth_no_accounts_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = authState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFEF3C7)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onOpenAddAccount,
                            border = BorderStroke(1.dp, extrasGold.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_google_account_button")
                        ) {
                            Text(
                                text = "Add Account",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1
                            )
                        }
                        if (authState.canUseManualFallback) {
                            Button(
                                onClick = onManualFallbackSignIn,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = Color.White
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("google_signin_fallback_button")
                            ) {
                                Text(
                                    text = "Sign-In Fallback",
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
        is AuthSignInState.PlayServicesUnavailable -> {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("auth_play_services_banner")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = authState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDA4AF)
                    )
                    if (authState.isResolvable && authState.statusCode != null) {
                        Button(
                            onClick = { onFixPlayServices(authState.statusCode) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("fix_play_services_button")
                        ) {
                            Text("Update Google Play Services", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
        is AuthSignInState.Cancelled -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFF1E293B).copy(alpha = 0.9f),
                border = BorderStroke(1.dp, Color(0xFF475569)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("auth_error_banner")
            ) {
                Text(
                    text = authState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFE2E8F0),
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        is AuthSignInState.Error -> {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
                    .testTag("auth_error_banner")
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = authState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFDA4AF)
                    )
                    if (authState.canUseManualFallback) {
                        TextButton(
                            onClick = onManualFallbackSignIn,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("google_signin_fallback_button")
                        ) {
                            Text(
                                text = "Use Google Sign-In Fallback",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureBadge(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier) {
    val extras = LocalAatifExtras.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF0C1A2F).copy(alpha = 0.85f),
        border = BorderStroke(1.dp, extras.cardStroke)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
        }
    }
}

@Composable
fun OnboardingWizardScreen(
    uid: String,
    existingProfile: UserProfile?,
    onComplete: (UserProfile) -> Unit
) {
    val firebaseUser = Firebase.auth.currentUser
    var step by remember { mutableIntStateOf(0) } // 0: Account Type, 1: Setup (Ind/Biz), 2: Privacy, 3: Security
    var accountType by remember { mutableStateOf(AccountType.INDIVIDUAL) }
    var displayName by remember { mutableStateOf(existingProfile?.displayName?.ifBlank { null } ?: firebaseUser?.displayName ?: "") }
    var username by remember {
        mutableStateOf(
            existingProfile?.username?.ifBlank { null }
                ?: (firebaseUser?.email?.substringBefore("@")?.lowercase()?.replace(Regex("[^a-z0-9_.]"), "") ?: "user_${uid.take(5)}")
        )
    }
    var bio by remember { mutableStateOf(existingProfile?.bio ?: "") }
    var country by remember { mutableStateOf(existingProfile?.country ?: "") }
    var language by remember { mutableStateOf(existingProfile?.language ?: "en") }

    // Business fields
    var bizName by remember { mutableStateOf(existingProfile?.business?.businessName ?: "") }
    var bizCategory by remember { mutableStateOf(existingProfile?.business?.category ?: "") }
    var bizDesc by remember { mutableStateOf(existingProfile?.business?.description ?: "") }
    var bizEmail by remember { mutableStateOf(existingProfile?.business?.businessEmail ?: firebaseUser?.email ?: "") }
    var bizWebsite by remember { mutableStateOf(existingProfile?.business?.website ?: "") }
    var bizLocation by remember { mutableStateOf(existingProfile?.business?.location ?: "") }
    var bizHours by remember { mutableStateOf(existingProfile?.business?.workingHours ?: "09:00 - 18:00") }
    var bizSupport by remember { mutableStateOf(existingProfile?.business?.supportDetails ?: "") }

    // Privacy
    var photoVis by remember { mutableStateOf(VisibilityScope.EVERYONE.name) }
    var onlineVis by remember { mutableStateOf(VisibilityScope.EVERYONE.name) }
    var lastSeenVis by remember { mutableStateOf(VisibilityScope.CONTACTS.name) }
    var whoMsg by remember { mutableStateOf(VisibilityScope.EVERYONE.name) }
    var readReceipts by remember { mutableStateOf(true) }

    // Security
    var fingerprintEnabled by remember { mutableStateOf(false) }
    var autoLockSec by remember { mutableStateOf(60L) }
    var hidePreviews by remember { mutableStateOf(false) }
    var disappearing by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val extras = LocalAatifExtras.current
    BackHandler(enabled = step > 0) { step -= 1 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (step > 0) {
                IconButton(onClick = { step -= 1 }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            Text("Step ${step + 1} of 4", style = MaterialTheme.typography.labelLarge, color = extras.goldAccent)
            if (step >= 2) {
                TextButton(onClick = {
                    if (step < 3) step += 1
                    else {
                        isSaving = true
                        onComplete(
                            buildProfile(
                                uid, firebaseUser?.email ?: "", firebaseUser?.photoUrl?.toString() ?: "",
                                accountType, displayName, username, bio, country, language,
                                bizName, bizCategory, bizDesc, bizEmail, bizWebsite, bizLocation, bizHours, bizSupport,
                                photoVis, onlineVis, lastSeenVis, whoMsg, readReceipts,
                                fingerprintEnabled, autoLockSec, hidePreviews, disappearing
                            )
                        )
                    }
                }) { Text("Skip") }
            } else {
                Spacer(Modifier.size(48.dp))
            }
        }

        LinearProgressIndicator(
            progress = { (step + 1) / 4f },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .height(6.dp)
                .clip(CircleShape),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )

        AnimatedContent(
            targetState = step,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            label = "onboardingStep"
        ) { currentStep ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                when (currentStep) {
                    0 -> {
                        Text("Choose Account Type", style = MaterialTheme.typography.headlineLarge)
                        Text(
                            "Tailor AATIF CONNECT for personal chats or your business brand.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        AccountTypeCard(
                            selected = accountType == AccountType.INDIVIDUAL,
                            title = "Individual Account",
                            subtitle = "Private messaging, HD voice/video calls, groups & offline Bluetooth Nearby Connect.",
                            icon = Icons.Default.Person,
                            onClick = { accountType = AccountType.INDIVIDUAL }
                        )
                        AccountTypeCard(
                            selected = accountType == AccountType.BUSINESS,
                            title = "Business Account",
                            subtitle = "Verified brand profile, working hours, product catalogue, quick replies & customer inbox.",
                            icon = Icons.Default.BusinessCenter,
                            onClick = { accountType = AccountType.BUSINESS }
                        )
                    }
                    1 -> {
                        if (accountType == AccountType.INDIVIDUAL) {
                            Text("Personal Profile", style = MaterialTheme.typography.headlineLarge)
                            Text("Set up your unique identity — no phone number needed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(value = displayName, onValueChange = { displayName = it }, label = { Text("Full Display Name") }, modifier = Modifier.fillMaxWidth().testTag("onboarding_name"), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = username, onValueChange = { username = it.lowercase() }, label = { Text("Unique @username") }, prefix = { Text("@") }, modifier = Modifier.fillMaxWidth().testTag("onboarding_username"), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Short Biography") }, modifier = Modifier.fillMaxWidth(), maxLines = 3, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Country") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            Text("Preferred Language", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("en" to "English", "hi" to "Hindi", "ur" to "Urdu").forEach { (code, lbl) ->
                                    FilterChip(selected = language == code, onClick = { language = code }, label = { Text(lbl) })
                                }
                            }
                        } else {
                            Text("Business Setup", style = MaterialTheme.typography.headlineLarge)
                            Text("Present your shop, brand, or service professionally.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            OutlinedTextField(value = bizName, onValueChange = { bizName = it; displayName = it }, label = { Text("Business Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = username, onValueChange = { username = it.lowercase() }, label = { Text("Unique Business @username") }, prefix = { Text("@") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizCategory, onValueChange = { bizCategory = it }, label = { Text("Category (e.g. Retail, Tech, Clinic)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizDesc, onValueChange = { bizDesc = it; bio = it }, label = { Text("Business Description") }, modifier = Modifier.fillMaxWidth(), maxLines = 3, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizEmail, onValueChange = { bizEmail = it }, label = { Text("Business Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizHours, onValueChange = { bizHours = it }, label = { Text("Working Hours") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizWebsite, onValueChange = { bizWebsite = it }, label = { Text("Website (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizLocation, onValueChange = { bizLocation = it }, label = { Text("Location (Optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                            OutlinedTextField(value = bizSupport, onValueChange = { bizSupport = it }, label = { Text("Customer Support Details") }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(14.dp))
                        }
                    }
                    2 -> {
                        Text("Privacy Preferences", style = MaterialTheme.typography.headlineLarge)
                        Text("Control who can see your profile and reach you.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ScopeSelector("Profile Photo Visibility", photoVis) { photoVis = it }
                        ScopeSelector("Online Status Visibility", onlineVis) { onlineVis = it }
                        ScopeSelector("Last Seen Visibility", lastSeenVis) { lastSeenVis = it }
                        ScopeSelector("Who Can Message You", whoMsg) { whoMsg = it }
                        ToggleSettingCard("Read Receipts", "Show blue ticks when you read messages", readReceipts) { readReceipts = it }
                    }
                    3 -> {
                        Text("Security Lock", style = MaterialTheme.typography.headlineLarge)
                        Text("Protect private chats with biometrics and auto-lock.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ToggleSettingCard("Fingerprint / Biometric Lock", "Use Android BiometricPrompt with device PIN fallback", fingerprintEnabled, Icons.Default.Fingerprint) { fingerprintEnabled = it }
                        if (fingerprintEnabled) {
                            Text("Auto-lock Timeout", style = MaterialTheme.typography.labelLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(0L to "Now", 30L to "30s", 60L to "1m", 300L to "5m").forEach { (sec, label) ->
                                    FilterChip(selected = autoLockSec == sec, onClick = { autoLockSec = sec }, label = { Text(label) })
                                }
                            }
                        }
                        ToggleSettingCard("Hide Message Previews", "Keep notification text private on lock screen", hidePreviews, Icons.Default.Security) { hidePreviews = it }
                        ToggleSettingCard("Disappearing Messages Default", "Auto-expire new chats after 24 hours", disappearing, Icons.Default.Shield) { disappearing = it }
                    }
                }
            }
        }

        Surface(tonalElevation = 4.dp, color = MaterialTheme.colorScheme.surface) {
            Button(
                onClick = {
                    if (step < 3) {
                        step += 1
                    } else {
                        isSaving = true
                        onComplete(
                            buildProfile(
                                uid, firebaseUser?.email ?: "", firebaseUser?.photoUrl?.toString() ?: "",
                                accountType, displayName, username, bio, country, language,
                                bizName, bizCategory, bizDesc, bizEmail, bizWebsite, bizLocation, bizHours, bizSupport,
                                photoVis, onlineVis, lastSeenVis, whoMsg, readReceipts,
                                fingerprintEnabled, autoLockSec, hidePreviews, disappearing
                            )
                        )
                    }
                },
                enabled = !isSaving && (step != 1 || (username.trim().length >= 3 && (displayName.isNotBlank() || bizName.isNotBlank()))),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .height(54.dp)
                    .testTag("onboarding_next_button")
            ) {
                if (isSaving) CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                else Text(if (step < 3) "Continue" else "Launch AATIF CONNECT", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AccountTypeCard(
    selected: Boolean,
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit
) {
    val extras = LocalAatifExtras.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) MaterialTheme.colorScheme.primary else extras.cardStroke),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("account_type_${title.lowercase().replace(" ", "_")}")
    ) {
        Row(modifier = Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (selected) Color(0xFF05131E) else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (selected) {
                Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
private fun ScopeSelector(label: String, selected: String, onSelect: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            VisibilityScope.entries.forEach { scope ->
                FilterChip(
                    selected = selected == scope.name,
                    onClick = { onSelect(scope.name) },
                    label = { Text(scope.name.lowercase().replaceFirstChar { it.uppercase() }) }
                )
            }
        }
    }
}

@Composable
private fun ToggleSettingCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    val extras = LocalAatifExtras.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, extras.cardStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

private fun buildProfile(
    uid: String, email: String, photoUrl: String, accountType: AccountType,
    displayName: String, username: String, bio: String, country: String, language: String,
    bizName: String, bizCategory: String, bizDesc: String, bizEmail: String,
    bizWebsite: String, bizLocation: String, bizHours: String, bizSupport: String,
    photoVis: String, onlineVis: String, lastSeenVis: String, whoMsg: String, readReceipts: Boolean,
    fingerprint: Boolean, autoLockSec: Long, hidePreviews: Boolean, disappearing: Boolean
): UserProfile = UserProfile(
    userId = uid,
    displayName = displayName.ifBlank { bizName.ifBlank { username } },
    username = username,
    email = email,
    photoUrl = photoUrl,
    bio = bio,
    country = country,
    language = language,
    accountType = accountType.name,
    onboardingComplete = true,
    online = true,
    privacy = PrivacySettings(photoVis, onlineVis, lastSeenVis, whoMsg, VisibilityScope.EVERYONE.name, VisibilityScope.EVERYONE.name, readReceipts, if (disappearing) 86400L else 0L),
    security = SecuritySettings(fingerprint, autoLockSec, hidePreviews, false, disappearing),
    business = BusinessProfile(bizName, bizCategory, bizDesc, bizEmail, bizWebsite, bizLocation, bizHours, bizSupport)
)
