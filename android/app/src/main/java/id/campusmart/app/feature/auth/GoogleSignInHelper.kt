package id.campusmart.app.feature.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import id.campusmart.app.BuildConfig

class GoogleSignInHelper(private val context: Context) {
    suspend fun signIn(): String? {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            throw IllegalStateException("missing-client-id")
        }

        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        val result: GetCredentialResponse = CredentialManager.create(context).getCredential(context, request)
        val credential = result.credential
        if (credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) return null

        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }
}
