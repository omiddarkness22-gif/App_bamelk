package com.example.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest

object AuthHelper {
    private const val TAG = "Auth"

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }

    @Suppress("DEPRECATION")
    fun getSigningSha1(context: Context): String? {
        return try {
            val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val info = context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return null
                if (signingInfo.hasMultipleSigners()) signingInfo.apkContentsSigners else signingInfo.signingCertificateHistory
            } else {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.GET_SIGNATURES
                ).signatures
            } ?: return null
            val certBytes = signatures.firstOrNull()?.toByteArray() ?: return null
            val digest = MessageDigest.getInstance("SHA-1").digest(certBytes)
            digest.joinToString(":") { "%02X".format(it) }
        } catch (_: Throwable) {
            null
        }
    }

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        val hasCurrentUser = try {
            Firebase.auth.currentUser != null
        } catch (_: Throwable) {
            false
        }
        if (hasCurrentUser) {
            onAuthSuccess()
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Throwable) {
            onUnauthenticated()
            return
        }
        val activityContext = context.findActivity() ?: context
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()
        scope.launch {
            try {
                val cred = credentialManager.getCredential(activityContext, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                onUnauthenticated()
            }
        }
    }

    fun onGoogleSignInClicked(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope,
        onAuthCancelled: () -> Unit = {}
    ) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("پیکربندی ورود گوگل (default_web_client_id) یافت نشد.")
            return
        }
        val activityContext = context.findActivity()
        if (activityContext == null) {
            onAuthError("امکان باز کردن پنجره ورود گوگل در این صفحه وجود ندارد.")
            return
        }
        val projectId = try {
            com.google.firebase.FirebaseApp.getInstance().options.projectId ?: "نامشخص"
        } catch (_: Throwable) {
            "نامشخص"
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
        scope.launch {
            try {
                val cred = try {
                    credentialManager.getCredential(activityContext, request).credential
                } catch (e: GetCredentialCancellationException) {
                    Log.w(TAG, "Primary Sign-In cancelled/aborted: ${e.errorMessage}", e)
                    throw e
                } catch (e: GetCredentialException) {
                    // Fallback to GetGoogleIdOption with filter disabled if SignInWithGoogle fails on device
                    val fallbackOption = GetGoogleIdOption.Builder()
                        .setFilterByAuthorizedAccounts(false)
                        .setServerClientId(clientId)
                        .setAutoSelectEnabled(false)
                        .build()
                    val fallbackRequest = GetCredentialRequest.Builder()
                        .addCredentialOption(fallbackOption)
                        .build()
                    try {
                        credentialManager.getCredential(activityContext, fallbackRequest).credential
                    } catch (fallbackCancel: GetCredentialCancellationException) {
                        Log.w(TAG, "Fallback Sign-In cancelled/aborted: ${fallbackCancel.errorMessage}", fallbackCancel)
                        throw fallbackCancel
                    } catch (fallbackErr: Exception) {
                        Log.e(TAG, "Both Sign-In flows failed: primary=${e.type}:${e.errorMessage}, fallback=${fallbackErr.message}")
                        throw e
                    }
                }

                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("نوع اعتبار گوگل معتبر نیست.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled: ${e.message}", e)
                val sha1 = getSigningSha1(activityContext)
                val detail = e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: "لغو یا خطای تایید امضای برنامه"
                onAuthError(
                    buildString {
                        append("ورود با گوگل انجام نشد: $detail")
                        append("\nپروژه: $projectId")
                        if (!sha1.isNullOrBlank()) {
                            append("\nSHA-1 برنامه: $sha1")
                        }
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialException) {
                Log.e(TAG, "CredentialManager failed: ${e.type} - ${e.errorMessage}", e)
                val detail = e.errorMessage?.toString() ?: e.localizedMessage ?: e.type
                val sha1 = getSigningSha1(activityContext)
                onAuthError(
                    buildString {
                        append("خطا در ورود گوگل: $detail")
                        append("\nپروژه: $projectId")
                        if (!sha1.isNullOrBlank()) {
                            append("\nSHA-1 برنامه: $sha1")
                        }
                    }
                )
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                val sha1 = getSigningSha1(activityContext)
                onAuthError(
                    buildString {
                        append(e.localizedMessage ?: "ورود با حساب گوگل ناموفق بود.")
                        append("\nپروژه: $projectId")
                        if (!sha1.isNullOrBlank()) {
                            append("\nSHA-1 برنامه: $sha1")
                        }
                    }
                )
            }
        }
    }

    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onSignOutComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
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
}
