package com.deeli.ai

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialInterruptedException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import kotlinx.coroutines.CancellationException

/**
 * Google sign-in via Android Credential Manager.
 *
 * Primary flow is GetSignInWithGoogleOption — the explicit "Sign in with
 * Google" button flow, which always shows the full account picker. The
 * one-tap GetGoogleIdOption flow is only a fallback: on some phones it
 * returns NoCredentialException even when a Google account is signed in
 * (seen on Adeel's itel P55, v0.5.1), which must not be reported as
 * "no Google account on this phone".
 *
 * Needs the Web OAuth client ID in res/values/strings.xml
 * (google_web_client_id) plus an Android OAuth client (package com.deeli.ai
 * + release SHA-1) in the same Google Cloud project. The ID token is
 * verified on the Deeli server.
 */
object GoogleAuth {

    sealed interface Result {
        data class Success(val idToken: String) : Result
        data class Failure(val message: String) : Result
        data object Cancelled : Result
        data object NotSetUp : Result
    }

    fun isSetUp(context: Context): Boolean =
        context.getString(R.string.google_web_client_id).isNotBlank()

    suspend fun signIn(context: Context): Result {
        val webClientId = context.getString(R.string.google_web_client_id).trim()
        if (webClientId.isBlank()) return Result.NotSetUp

        // 1) Button flow first — full account picker, works even when the
        //    account has never authorized this app before.
        val buttonOption = GetSignInWithGoogleOption.Builder(webClientId).build()
        val first = runFlow(context, buttonOption)
        if (first.result !is Result.Failure || !first.retryable) return first.result

        // 2) Fallback: one-tap flow with no authorized-account filter.
        val oneTapOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()
        val second = runFlow(context, oneTapOption)
        return second.result
    }

    private class FlowOutcome(val result: Result, val retryable: Boolean)

    private suspend fun runFlow(
        context: Context,
        option: androidx.credentials.CredentialOption
    ): FlowOutcome {
        return try {
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = CredentialManager.create(context).getCredential(context, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                try {
                    val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    FlowOutcome(Result.Success(googleCredential.idToken), retryable = false)
                } catch (e: GoogleIdTokenParsingException) {
                    FlowOutcome(
                        Result.Failure("Google sign-in failed: could not read the Google token (${e.message})."),
                        retryable = false
                    )
                }
            } else {
                FlowOutcome(
                    Result.Failure("Google sign-in returned an unexpected credential (${credential.type})."),
                    retryable = false
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            FlowOutcome(Result.Cancelled, retryable = false)
        } catch (e: NoCredentialException) {
            // Not proof the phone has no Google account — this also fires
            // when the credential provider cannot surface the account to
            // this flow. Retry with the other flow; only the final message
            // mentions the account, with the real detail attached.
            FlowOutcome(
                Result.Failure(
                    "Google could not show an account picker on this phone " +
                        "(${detail(e)}). Make sure a Google account is added in " +
                        "phone Settings > Accounts, then try again. " +
                        "Email login also works."
                ),
                retryable = true
            )
        } catch (e: GetCredentialProviderConfigurationException) {
            FlowOutcome(
                Result.Failure(
                    "Google sign-in is not configured on this phone yet " +
                        "(${detail(e)}). Update Google Play services, then try again."
                ),
                retryable = true
            )
        } catch (e: GetCredentialUnsupportedException) {
            FlowOutcome(
                Result.Failure(
                    "This phone does not support Google sign-in (${detail(e)}). " +
                        "Please use email login."
                ),
                retryable = false
            )
        } catch (e: GetCredentialInterruptedException) {
            FlowOutcome(
                Result.Failure("Google sign-in was interrupted (${detail(e)}). Please try again."),
                retryable = true
            )
        } catch (e: GetCredentialException) {
            FlowOutcome(
                Result.Failure("Google sign-in failed (${detail(e)}). Check internet and try again."),
                retryable = true
            )
        } catch (e: Throwable) {
            FlowOutcome(
                Result.Failure(
                    "Google sign-in failed (${e.javaClass.simpleName}: ${e.message}). " +
                        "Check internet and try again."
                ),
                retryable = true
            )
        }
    }

    private fun detail(e: GetCredentialException): String {
        val msg = e.message?.takeIf { it.isNotBlank() }
        return if (msg != null) "${e.type}: $msg" else e.type
    }
}
