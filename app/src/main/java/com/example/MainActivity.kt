package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.bluetooth.NearbyConnectManager
import com.example.core.connectivity.NetworkMonitor
import com.example.core.security.BiometricLockManager
import com.example.core.webrtc.WebRtcCallManager
import com.example.data.local.AppDatabase
import com.example.data.local.LocalAppPreferences
import com.example.data.local.PreferencesStore
import com.example.data.remote.ChatRepository
import com.example.data.remote.signOutUser
import com.example.ui.MainViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.OnboardingWizardScreen
import com.example.ui.home.HomeShell
import com.example.ui.security.AppLockScreen
import com.example.ui.theme.AatifConnectTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class MainActivity : FragmentActivity() {
    private var lastBackgroundedAtMillis = 0L
    private var deepLinkUsername by mutableStateOf<String?>(null)
    private var appLocked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)
    private var currentAutoLockSec = 60L
    private var currentFingerprintEnabled = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleDeepLink(intent)

        setContent {
            val prefsStore = remember { PreferencesStore(applicationContext) }
            val prefs by prefsStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = LocalAppPreferences())

            LaunchedEffect(prefs.fingerprintEnabled, prefs.autoLockSeconds) {
                currentFingerprintEnabled = prefs.fingerprintEnabled
                currentAutoLockSec = prefs.autoLockSeconds
            }
            LaunchedEffect(prefs.screenshotProtection) {
                BiometricLockManager.applyScreenshotProtection(this@MainActivity, prefs.screenshotProtection)
            }

            AatifConnectTheme(config = prefs.themeConfig) {
                if (appLocked && currentFingerprintEnabled) {
                    AppLockScreen(
                        errorText = lockError,
                        onUnlockClick = {
                            lockError = null
                            BiometricLockManager.authenticate(
                                activity = this@MainActivity,
                                onSuccess = { appLocked = false },
                                onError = { msg -> lockError = msg }
                            )
                        }
                    )
                } else {
                    AppRoot(
                        deepLinkUsername = deepLinkUsername,
                        onConsumeDeepLink = { deepLinkUsername = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleDeepLink(intent)
    }

    override fun onPause() {
        super.onPause()
        lastBackgroundedAtMillis = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        if (currentFingerprintEnabled && lastBackgroundedAtMillis > 0L) {
            val elapsedSec = (System.currentTimeMillis() - lastBackgroundedAtMillis) / 1000L
            if (elapsedSec >= currentAutoLockSec) {
                appLocked = true
            }
        }
    }

    private fun handleDeepLink(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "aatifconnect" && data.host == "u") {
            val name = data.lastPathSegment?.trim()
            if (!name.isNullOrBlank()) {
                deepLinkUsername = name
            }
        }
    }
}

@Composable
private fun AppRoot(
    deepLinkUsername: String?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        val uid = user.uid
        // Key composition & ViewModel strictly by uid to prevent cross-account listener leaks
        key(uid) {
            val vm: MainViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        val roomDao = AppDatabase.getInstance(app).offlineDao()
                        val repo = ChatRepository(db, roomDao)
                        val prefsStore = PreferencesStore(app)
                        val networkMonitor = NetworkMonitor(app)
                        val btScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
                        lateinit var createdVm: MainViewModel
                        val nearby = NearbyConnectManager(
                            context = app,
                            scope = btScope,
                            onIncomingMessage = { msg -> createdVm.handleIncomingNearbyMessage(msg) }
                        )
                        val rtc = WebRtcCallManager(app)
                        createdVm = MainViewModel(uid, repo, roomDao, prefsStore, networkMonitor, nearby, rtc)
                        createdVm
                    }
                }
            )

            val profileState by vm.profileState.collectAsStateWithLifecycle()
            when (val state = profileState) {
                UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Success, is UiState.Error -> {
                    val profile = (state as? UiState.Success)?.data
                    if (profile == null || !profile.onboardingComplete) {
                        OnboardingWizardScreen(
                            uid = uid,
                            existingProfile = profile,
                            onComplete = { completed -> vm.saveProfile(completed) }
                        )
                    } else {
                        HomeShell(
                            viewModel = vm,
                            initialDeepLinkUsername = deepLinkUsername,
                            onConsumeDeepLink = onConsumeDeepLink,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onBeforeSignOut = { vm.nearbyManager.release() },
                                    onSignOutComplete = { currentUser = null }
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
