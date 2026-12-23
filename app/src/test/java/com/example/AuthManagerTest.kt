package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.remote.AuthSignInState
import com.example.data.remote.PlayServicesStatus
import com.example.data.remote.buildGoogleAccountChooserRequest
import com.example.data.remote.buildSignInWithGoogleFallbackRequest
import com.example.data.remote.classifyAuthException
import com.example.data.remote.mapPlayServicesStatus
import com.example.ui.auth.AuthScreenContent
import com.example.ui.theme.AatifConnectTheme
import com.google.android.gms.common.ConnectionResult
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.UnknownHostException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthManagerTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `account chooser request uses single GetGoogleIdOption with unfiltered accounts and no auto-select`() {
        val request = buildGoogleAccountChooserRequest("test-client-id.apps.googleusercontent.com")
        assertEquals(1, request.credentialOptions.size)
        val option = GetGoogleIdOption.createFrom(request.credentialOptions.first().requestData)
        assertEquals("test-client-id.apps.googleusercontent.com", option.serverClientId)
        assertFalse(option.filterByAuthorizedAccounts)
        assertFalse(option.autoSelectEnabled)
    }

    @Test
    fun `fallback request uses single GetSignInWithGoogleOption`() {
        val request = buildSignInWithGoogleFallbackRequest("test-client-id.apps.googleusercontent.com")
        assertEquals(1, request.credentialOptions.size)
        val option = GetSignInWithGoogleOption.createFrom(request.credentialOptions.first().requestData)
        assertEquals("test-client-id.apps.googleusercontent.com", option.serverClientId)
    }

    @Test
    fun `mapPlayServicesStatus distinguishes success and missing or outdated states`() {
        assertTrue(mapPlayServicesStatus(ConnectionResult.SUCCESS, false) is PlayServicesStatus.Available)

        val missing = mapPlayServicesStatus(ConnectionResult.SERVICE_MISSING, false) as PlayServicesStatus.Unavailable
        assertTrue(missing.message.contains("not installed", ignoreCase = true))
        assertFalse(missing.isResolvable)

        val update = mapPlayServicesStatus(ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED, true) as PlayServicesStatus.Unavailable
        assertTrue(update.message.contains("updated", ignoreCase = true))
        assertTrue(update.isResolvable)

        val disabled = mapPlayServicesStatus(ConnectionResult.SERVICE_DISABLED, true) as PlayServicesStatus.Unavailable
        assertTrue(disabled.message.contains("disabled", ignoreCase = true))

        val invalid = mapPlayServicesStatus(ConnectionResult.SERVICE_INVALID, false) as PlayServicesStatus.Unavailable
        assertTrue(invalid.message.contains("invalid", ignoreCase = true))
    }

    @Test
    fun `classifyAuthException maps NoCredentialException without forcing manual flow`() {
        val primary = classifyAuthException(NoCredentialException("none"), fromManualFallback = false)
        assertTrue(primary is AuthSignInState.NoAccountsAvailable)
        primary as AuthSignInState.NoAccountsAvailable
        assertTrue(primary.canUseManualFallback)
        assertTrue(primary.message.contains("No Google account", ignoreCase = true))

        val afterFallback = classifyAuthException(NoCredentialException("none"), fromManualFallback = true)
        assertTrue(afterFallback is AuthSignInState.NoAccountsAvailable)
        assertFalse((afterFallback as AuthSignInState.NoAccountsAvailable).canUseManualFallback)
    }

    @Test
    fun `classifyAuthException maps cancellation, unsupported, provider, interrupted, token, and network errors`() {
        assertTrue(classifyAuthException(GetCredentialCancellationException("cancel"), false) is AuthSignInState.Cancelled)
        assertTrue(classifyAuthException(GetCredentialUnsupportedException("unsupported"), false) is AuthSignInState.PlayServicesUnavailable)
        assertTrue(classifyAuthException(GetCredentialProviderConfigurationException("no provider"), false) is AuthSignInState.PlayServicesUnavailable)

        val interrupted = classifyAuthException(GetCredentialInterruptedException("interrupted"), false) as AuthSignInState.Error
        assertTrue(interrupted.message.contains("interrupted", ignoreCase = true))

        val badToken = classifyAuthException(GoogleIdTokenParsingException(IllegalArgumentException("bad token")), false) as AuthSignInState.Error
        assertTrue(badToken.message.contains("invalid Google ID token", ignoreCase = true))
        assertFalse(badToken.canUseManualFallback)

        val offline = classifyAuthException(UnknownHostException("no dns"), false) as AuthSignInState.Error
        assertTrue(offline.message.contains("network", ignoreCase = true))
        assertFalse(offline.canUseManualFallback)
    }

    @Test
    fun `AuthScreenContent shows clear no-accounts guidance and explicit fallback buttons`() {
        var addAccountClicked = false
        var fallbackClicked = false
        var primaryClicked = false

        composeRule.setContent {
            AatifConnectTheme {
                AuthScreenContent(
                    authState = AuthSignInState.NoAccountsAvailable(
                        message = "No Google account is available on this device or emulator.",
                        canUseManualFallback = true
                    ),
                    extrasGold = Color(0xFFD4AF37),
                    extrasCardStroke = Color(0xFF1E3A5F),
                    onPrimarySignIn = { primaryClicked = true },
                    onManualFallbackSignIn = { fallbackClicked = true },
                    onOpenAddAccount = { addAccountClicked = true },
                    onFixPlayServices = {}
                )
            }
        }

        composeRule.onNodeWithTag("auth_no_accounts_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("add_google_account_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("google_signin_fallback_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed().performClick()

        assertTrue(addAccountClicked)
        assertTrue(fallbackClicked)
        assertTrue(primaryClicked)
    }

    @Test
    fun `AuthScreenContent shows Play Services error and fix button only when resolvable`() {
        var resolvedCode: Int? = null

        composeRule.setContent {
            AatifConnectTheme {
                AuthScreenContent(
                    authState = AuthSignInState.PlayServicesUnavailable(
                        message = "Google Play Services needs to be updated.",
                        statusCode = ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
                        isResolvable = true
                    ),
                    extrasGold = Color(0xFFD4AF37),
                    extrasCardStroke = Color(0xFF1E3A5F),
                    onPrimarySignIn = {},
                    onManualFallbackSignIn = {},
                    onOpenAddAccount = {},
                    onFixPlayServices = { resolvedCode = it }
                )
            }
        }

        composeRule.onNodeWithTag("auth_play_services_banner").assertIsDisplayed()
        composeRule.onNodeWithText("Google Play Services needs to be updated.").assertIsDisplayed()
        composeRule.onNodeWithTag("fix_play_services_button").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("google_signin_fallback_button").assertDoesNotExist()
        assertEquals(ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED, resolvedCode)
    }
}
