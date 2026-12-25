package com.krealoop.loopsmith.ui.login

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.credentials.CredentialManagerCallback
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest

/**
 * Google sign-in through Credential Manager, matching the reference app. The returned Google ID
 * token is sent to `/kbyjotdyhuz` with login_type=1 as the third-party login token.
 */
object GoogleSignIn {

    interface Listener {
        fun onIdToken(idToken: String)
        fun onCancelled()
        fun onError(message: String?)
    }

    fun signIn(context: Context, webClientId: String, listener: Listener) {
        val activity = context.findActivity()
        if (activity == null) {
            listener.onError("Google Sign-In is unavailable.")
            return
        }
        if (webClientId.isBlank()) {
            listener.onError("Google Sign-In needs a Web Client ID.")
            return
        }
        val option = GetSignInWithGoogleOption.Builder(webClientId).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        CredentialManager.create(activity).getCredentialAsync(
            activity,
            request,
            CancellationSignal(),
            ContextCompat.getMainExecutor(activity),
            object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    parseIdToken(result.credential, listener)
                }

                override fun onError(e: GetCredentialException) {
                    when {
                        isUserCancellation(e) -> listener.onCancelled()
                        isConfigFailure(e) -> listener.onError(configMessage(activity))
                        e is NoCredentialException ->
                            listener.onError("No Google account on this device. Add one in Settings.")
                        else -> listener.onError(e.message?.takeIf { it.isNotBlank() } ?: e.type)
                    }
                }
            },
        )
    }

    private fun parseIdToken(credential: androidx.credentials.Credential, listener: Listener) {
        val custom = credential as? CustomCredential
        if (custom == null || custom.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            listener.onError("Unexpected credential type")
            return
        }
        runCatching {
            val token = GoogleIdTokenCredential.createFrom(custom.data).idToken
            if (token.isBlank()) listener.onError("Missing Google ID token") else listener.onIdToken(token)
        }.onFailure { listener.onError(it.message) }
    }

    private fun isUserCancellation(e: GetCredentialException): Boolean {
        if (e is GetCredentialCancellationException) return true
        val lower = e.message.orEmpty().lowercase()
        return lower.contains("cancel") || lower.contains("canceled") || lower.contains("cancelled") ||
            lower.contains("user denied") || lower.contains("user closed")
    }

    private fun isConfigFailure(e: GetCredentialException): Boolean {
        if (isUserCancellation(e)) return false
        val lower = e.message.orEmpty().lowercase()
        return lower.contains("[16]") || lower.contains("account reauth failed") ||
            lower.contains("developer console") || lower.contains("not set up")
    }

    private fun configMessage(activity: Activity): String {
        val sha1 = readSha1(activity) ?: "-"
        return "Google sign-in is not configured for this build.\n" +
            "Package: ${activity.packageName}\nSHA-1: $sha1\n" +
            "Add this package + SHA-1 to the OAuth client in Google Cloud Console."
    }

    private fun readSha1(activity: Activity): String? = runCatching {
        val pm = activity.packageManager
        val pkg = activity.packageName
        val signatures = if (Build.VERSION.SDK_INT >= 28) {
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
                ?.apkContentsSigners.orEmpty()
        } else {
            @Suppress("DEPRECATION")
            pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures.orEmpty()
        }
        if (signatures.isEmpty()) return@runCatching null
        val digest = MessageDigest.getInstance("SHA-1").digest(signatures[0].toByteArray())
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrNull()
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
