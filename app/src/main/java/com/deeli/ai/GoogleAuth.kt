package com.deeli.ai

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.CancellationException

/**
 * One-tap Google sign-in via Android Credential Manager.
 * Needs the Web OAuth client ID in res/values/strings.xml (google_web_client_id)
 * plus an Android OAuth client (package com.deeli.ai + release SHA-1) in the
 * same Google Cloud project. The ID token is verified on the Deeli server.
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
        return try {
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = CredentialManager.create(context).getCredential(context, request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCredential = GoogleIdTokenCredential.createFrom(credential.data)
                Result.Success(googleCredential.idToken)
            } else {
                Result.Failure("Google sign-in returned an unexpected credential.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            Result.Cancelled
        } catch (_: NoCredentialException) {
            Result.Failure("No Google account found on this phone. Add one in phone Settings, then try again.")
        } catch (e: GetCredentialException) {
            Result.Failure("Google sign-in failed: ${e.message ?: e.type}")
        } catch (_: Throwable) {
            Result.Failure("Google sign-in failed. Check internet and try again.")
        }
    }
}
