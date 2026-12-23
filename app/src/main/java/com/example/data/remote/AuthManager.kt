package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.MutableContextWrapper
import android.provider.Settings
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.net.UnknownHostException

private const val TAG = "AuthManager"

sealed interface PlayServicesStatus {
    data object Available : PlayServicesStatus
    data class Unavailable(
        val statusCode: Int,
        val message: String,
        val isResolvable: Boolean
    ) : PlayServicesStatus
}

sealed interface AuthSignInState {
    data object Idle : AuthSignInState
    data object Loading : AuthSignInState
    data class Cancelled(val message: String) : AuthSignInState
    data class NoAccountsAvailable(
        val message: String,
        val canUseManualFallback: Boolean = true
    ) : AuthSignInState
    data class PlayServicesUnavailable(
        val message: String,
        val statusCode: Int? = null,
        val isResolvable: Boolean = false
    ) : AuthSignInState
    data class Error(
        val message: String,
        val canUseManualFallback: Boolean = false
    ) : AuthSignInState
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

/**
 * Pure mapper converting a GoogleApiAvailability status code into a structured status.
 */
internal fun mapPlayServicesStatus(
    statusCode: Int,
    isResolvable: Boolean
): PlayServicesStatus {
    if (statusCode == ConnectionResult.SUCCESS) return PlayServicesStatus.Available
    val message = when (statusCode) {
        ConnectionResult.SERVICE_MISSING ->
            "Google Play Services is not installed on this device or emulator. Use an emulator image with Google Play (or a compatible Android device) to sign in with Google."
        ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
        ConnectionResult.SERVICE_UPDATING ->
            "Google Play Services needs to be updated before Google Sign-In can show your accounts. Update it via the Play Store and try again."
        ConnectionResult.SERVICE_DISABLED ->
            "Google Play Services is disabled on this device. Enable Google Play Services in Android Settings and retry."
        ConnectionResult.SERVICE_INVALID ->
            "The Google Play Services installation on this device is invalid. Reinstall or use a Google Play emulator image."
        else ->
            "Google Play Services is currently unavailable (code $statusCode). Verify this device or emulator includes Google Play Services and retry."
    }
    return PlayServicesStatus.Unavailable(
        statusCode = statusCode,
        message = message,
        isResolvable = isResolvable
    )
}

/**
 * Checks whether Google Play Services is available and up to date before calling Credential Manager.
 */
fun checkGooglePlayServicesStatus(context: Context): PlayServicesStatus {
    return try {
        val api = GoogleApiAvailability.getInstance()
        val code = api.isGooglePlayServicesAvailable(context)
        val resolvable = code != ConnectionResult.SUCCESS && api.isUserResolvableError(code)
        mapPlayServicesStatus(code, resolvable)
    } catch (e: Exception) {
        Log.w(TAG, "Unable to query Google Play Services availability", e)
        PlayServicesStatus.Unavailable(
            statusCode = ConnectionResult.SERVICE_MISSING,
            message = "Google Play Services is unavailable on this device or emulator.",
            isResolvable = false
        )
    }
}

/**
 * Displays the official Google Play Services resolution dialog when the error is user-resolvable.
 */
fun launchPlayServicesResolution(activity: Activity, statusCode: Int, requestCode: Int = 9001): Boolean {
    return try {
        val api = GoogleApiAvailability.getInstance()
        if (api.isUserResolvableError(statusCode)) {
            api.getErrorDialog(activity, statusCode, requestCode)?.show()
            true
        } else {
            false
        }
    } catch (e: Exception) {
        Log.w(TAG, "Unable to display Play Services resolution dialog", e)
        false
    }
}

/**
 * Opens Android Settings so the user can add a Google/Gmail account directly.
 */
fun openAddGoogleAccountSettings(context: Context): Boolean {
    val addGoogleIntent = Intent(Settings.ACTION_ADD_ACCOUNT).apply {
        putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return try {
        if (addGoogleIntent.resolveActivity(context.packageManager) != null) {
            context.startActivity(addGoogleIntent)
            true
        } else {
            val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
            true
        }
    } catch (e: Exception) {
        Log.w(TAG, "Unable to launch Add Google Account settings", e)
        false
    }
}

/**
 * Builds the Credential Manager request that displays all Google/Gmail accounts on the device
 * via the native bottom-sheet chooser WITHOUT unnecessarily launching the manual "Email or phone" screen.
 * Throws NoCredentialException if no Google account is available on the device/emulator.
 */
internal fun buildGoogleAccountChooserRequest(serverClientId: String): GetCredentialRequest {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(false)
        .setServerClientId(serverClientId)
        .setAutoSelectEnabled(false)
        .build()
    return GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
}

/**
 * Builds the explicit Credential Manager button-flow request using GetSignInWithGoogleOption.
 * Used as the supported fallback when the user explicitly opts to sign in manually or when
 * bottom-sheet prompts are disabled in Google Account settings.
 */
internal fun buildSignInWithGoogleFallbackRequest(serverClientId: String): GetCredentialRequest {
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = serverClientId).build()
    return GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
}

/**
 * Pure mapper converting Credential Manager / Firebase Auth exceptions into actionable UI states.
 */
internal fun classifyAuthException(
    e: Throwable,
    fromManualFallback: Boolean
): AuthSignInState {
    return when (e) {
        is GetCredentialCancellationException ->
            AuthSignInState.Cancelled(
                "Sign-in cancelled. Tap Continue with Google whenever you're ready to choose an account."
            )
        is NoCredentialException -> {
            val msg = if (fromManualFallback) {
                "No Google account could be used for sign-in. Add a Google/Gmail account in Android Settings → Passwords & accounts, then retry."
            } else {
                "No Google account is available on this device or emulator. Add a Google/Gmail account in Settings → Passwords & accounts (or enable Sign in with Google prompts), or use the Google Sign-In fallback below."
            }
            AuthSignInState.NoAccountsAvailable(
                message = msg,
                canUseManualFallback = !fromManualFallback
            )
        }
        is GetCredentialUnsupportedException ->
            AuthSignInState.PlayServicesUnavailable(
                message = "Credential Manager is not supported on this device or emulator image. Update Android / Google Play Services or use a device with Google Play.",
                isResolvable = false
            )
        is GetCredentialProviderConfigurationException ->
            AuthSignInState.PlayServicesUnavailable(
                message = "Google credential provider is unavailable on this device. Make sure Google Play Services is installed and updated.",
                isResolvable = false
            )
        is GetCredentialInterruptedException ->
            AuthSignInState.Error(
                message = "Google Sign-In was interrupted. Please tap retry.",
                canUseManualFallback = !fromManualFallback
            )
        is GoogleIdTokenParsingException ->
            AuthSignInState.Error(
                message = "Received an invalid Google ID token response. Please update Google Play Services and retry.",
                canUseManualFallback = false
            )
        is FirebaseNetworkException, is UnknownHostException ->
            AuthSignInState.Error(
                message = "Network error while verifying with Firebase. Check your internet connection and retry.",
                canUseManualFallback = false
            )
        else -> {
            val cause = e.cause
            val msg = when {
                cause is UnknownHostException || e.message?.contains("network", ignoreCase = true) == true ->
                    "Network unavailable. Connect to the internet and tap Continue with Google."
                else ->
                    e.localizedMessage ?: "Google Sign-In failed. Please try again."
            }
            AuthSignInState.Error(
                message = msg,
                canUseManualFallback = !fromManualFallback
            )
        }
    }
}

/**
 * Shared credential validation: verifies the Google ID token via Firebase Authentication
 * and explicitly verifies the Firebase ID token before granting access.
 */
private suspend fun authenticateGoogleCredentialResponse(
    response: GetCredentialResponse
): Result<FirebaseUser> {
    val cred = response.credential
    if (cred !is CustomCredential || cred.type != TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        return Result.failure(IllegalStateException("Unexpected credential type returned by Google. Please try again."))
    }
    val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
    val authResult = Firebase.auth.signInWithCredential(
        GoogleAuthProvider.getCredential(googleCred.idToken, null)
    ).await()
    val verifiedUser = authResult.user
        ?: return Result.failure(IllegalStateException("Firebase did not return an authenticated user."))
    // Verify the Firebase ID token explicitly (never rely on email string alone)
    verifiedUser.getIdToken(false).await()
    return Result.success(verifiedUser)
}

/**
 * Silent Google Sign-In attempt on startup using GetGoogleIdOption (authorized accounts only).
 * Checks Google Play Services first so emulators/devices without Play Services exit cleanly.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    val existing = Firebase.auth.currentUser
    if (existing != null) {
        onAuthSuccess()
        return
    }
    if (checkGooglePlayServicesStatus(context) !is PlayServicesStatus.Available) {
        onUnauthenticated()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    val mutableContext = MutableContextWrapper(activity)
    scope.launch {
        try {
            val response = credentialManager.getCredential(mutableContext, request)
            val result = authenticateGoogleCredentialResponse(response)
            if (result.isSuccess) onAuthSuccess() else onUnauthenticated()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Primary "Continue with Google" flow:
 * 1. Verifies Google Play Services availability first.
 * 2. Launches Credential Manager with GetGoogleIdOption (filterByAuthorizedAccounts = false)
 *    so devices/emulators with Google accounts display the native account chooser bottom sheet
 *    instead of jumping directly to the manual "Email or phone" screen.
 * 3. On NoCredentialException, reports NoAccountsAvailable so the user can choose to add an
 *    account in Android Settings OR explicitly invoke the GetSignInWithGoogleOption fallback.
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onStateChanged: (AuthSignInState) -> Unit,
    scope: CoroutineScope
) {
    executeCredentialFlow(
        context = context,
        credentialManager = credentialManager,
        requestBuilder = ::buildGoogleAccountChooserRequest,
        fromManualFallback = false,
        onAuthSuccess = onAuthSuccess,
        onStateChanged = onStateChanged,
        scope = scope
    )
}

/**
 * Explicit fallback using Android Credential Manager's GetSignInWithGoogleOption.
 * Invoked ONLY when the user explicitly selects the fallback option (e.g., no account shown
 * by the bottom sheet, account needs reauthentication, or Sign in with Google prompts are disabled).
 */
fun onGoogleSignInWithButtonOptionClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onStateChanged: (AuthSignInState) -> Unit,
    scope: CoroutineScope
) {
    executeCredentialFlow(
        context = context,
        credentialManager = credentialManager,
        requestBuilder = ::buildSignInWithGoogleFallbackRequest,
        fromManualFallback = true,
        onAuthSuccess = onAuthSuccess,
        onStateChanged = onStateChanged,
        scope = scope
    )
}

private fun executeCredentialFlow(
    context: Context,
    credentialManager: CredentialManager,
    requestBuilder: (String) -> GetCredentialRequest,
    fromManualFallback: Boolean,
    onAuthSuccess: () -> Unit,
    onStateChanged: (AuthSignInState) -> Unit,
    scope: CoroutineScope
) {
    val playStatus = checkGooglePlayServicesStatus(context)
    if (playStatus is PlayServicesStatus.Unavailable) {
        onStateChanged(
            AuthSignInState.PlayServicesUnavailable(
                message = playStatus.message,
                statusCode = playStatus.statusCode,
                isResolvable = playStatus.isResolvable
            )
        )
        return
    }
    val activity = context.findActivity() ?: run {
        onStateChanged(AuthSignInState.Error("Unable to launch Google Sign-In without an Activity context."))
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onStateChanged(AuthSignInState.Error("Google Sign-In configuration missing: default_web_client_id not found."))
        return
    }

    onStateChanged(AuthSignInState.Loading)
    val request = requestBuilder(clientId)
    val mutableContext = MutableContextWrapper(activity)

    scope.launch {
        try {
            val response = credentialManager.getCredential(mutableContext, request)
            val result = authenticateGoogleCredentialResponse(response)
            result.fold(
                onSuccess = {
                    onStateChanged(AuthSignInState.Idle)
                    onAuthSuccess()
                },
                onFailure = { error ->
                    onStateChanged(classifyAuthException(error, fromManualFallback))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Google Sign-In (fallback=$fromManualFallback) returned error: ${e.javaClass.simpleName}", e)
            onStateChanged(classifyAuthException(e, fromManualFallback))
        }
    }
}

/**
 * Secure sign-out wrapped in NonCancellable so teardown finishes cleanly before AuthScreen mounts.
 * Clearing Credential Manager state ensures the next sign-in shows the full account chooser.
 */
fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(TAG, "Pre-signout cleanup warning: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
