package com.example.auth

import com.google.firebase.Firebase
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthRecentLoginRequiredException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

data class AccountSecuritySnapshot(
    val email: String?,
    val phoneNumber: String?,
    val isEmailVerified: Boolean,
    val hasPasswordProvider: Boolean,
    val hasGoogleProvider: Boolean,
    val hasPhoneProvider: Boolean
)

fun getAccountSecuritySnapshot(): AccountSecuritySnapshot {
    val user = Firebase.auth.currentUser
    val providers = user?.providerData?.map { it.providerId }.orEmpty().toSet()
    return AccountSecuritySnapshot(
        email = user?.email,
        phoneNumber = user?.phoneNumber,
        isEmailVerified = user?.isEmailVerified == true,
        hasPasswordProvider = "password" in providers,
        hasGoogleProvider = "google.com" in providers,
        hasPhoneProvider = "phone" in providers
    )
}

fun sendRealEmailVerificationLink(
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    val email = user?.email
    if (user == null || email.isNullOrBlank()) {
        onError("No email address linked to this account.")
        return
    }
    scope.launch {
        try {
            user.sendEmailVerification().await()
            onSuccess("Verification link sent to $email. Open your Gmail to confirm.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(friendlyAccountError(e))
        }
    }
}

fun sendRealPasswordResetToGmail(
    email: String,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val cleanEmail = email.trim()
    if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
        onError("Enter a valid email address.")
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onSuccess("Password update link sent to $cleanEmail.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            onError(friendlyAccountError(e))
        }
    }
}

fun updateOrLinkAccountPassword(
    email: String?,
    newPassword: String,
    hasPasswordProvider: Boolean,
    scope: CoroutineScope,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit
) {
    val user = Firebase.auth.currentUser
    if (user == null) {
        onError("Please sign in first.")
        return
    }
    if (newPassword.length < 6) {
        onError("Password must be at least 6 characters.")
        return
    }
    scope.launch {
        try {
            if (hasPasswordProvider) {
                user.updatePassword(newPassword).await()
                onSuccess("Account password updated successfully.")
            } else {
                val targetEmail = email?.trim().orEmpty()
                if (targetEmail.isBlank() || !targetEmail.contains("@")) {
                    onError("Enter a valid email address to set a password.")
                    return@launch
                }
                val credential = EmailAuthProvider.getCredential(targetEmail, newPassword)
                user.linkWithCredential(credential).await()
                onSuccess("Password added for $targetEmail.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: FirebaseAuthRecentLoginRequiredException) {
            onError("For security, please sign out and log back in before changing your password (or send a reset link to Gmail).")
        } catch (_: FirebaseAuthUserCollisionException) {
            onError("That email is already linked to another account.")
        } catch (e: Exception) {
            onError(friendlyAccountError(e))
        }
    }
}

private fun friendlyAccountError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode
    return when (code) {
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Email/Password login is not enabled in Firebase Console yet. Enable it under Authentication → Sign-in method."
        "ERROR_WEAK_PASSWORD" ->
            "Password is too weak. Use at least 6 characters."
        "ERROR_INVALID_EMAIL" ->
            "Please enter a valid email address."
        "ERROR_TOO_MANY_REQUESTS" ->
            "Too many requests. Please wait a moment and try again."
        else -> e.localizedMessage ?: "Security update failed. Please try again."
    }
}
