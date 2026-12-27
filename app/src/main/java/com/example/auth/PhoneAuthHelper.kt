package com.example.auth

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val PHONE_AUTH_TAG = "PhoneAuth"

fun sendPhoneVerificationCode(
    context: Context,
    rawPhoneNumber: String,
    scope: CoroutineScope,
    onCodeSent: (verificationId: String) -> Unit,
    onInstantVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Could not launch phone verification without an Activity context.")
        return
    }
    val cleaned = rawPhoneNumber.trim().replace(Regex("[\\s-]"), "")
    val formatted = when {
        cleaned.startsWith("+") -> cleaned
        cleaned.startsWith("01") && cleaned.length == 11 -> "+88$cleaned"
        cleaned.startsWith("880") -> "+$cleaned"
        else -> cleaned
    }
    if (!formatted.matches(Regex("^\\+[1-9][0-9]{7,14}$"))) {
        onError("Enter a valid number with country code, e.g. +8801712345678")
        return
    }

    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onInstantVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    onError(friendlyPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w(PHONE_AUTH_TAG, "Phone verification failed", e)
            onError(friendlyPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId)
        }
    }

    val options = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(formatted)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
        .build()

    try {
        PhoneAuthProvider.verifyPhoneNumber(options)
    } catch (e: Exception) {
        Log.w(PHONE_AUTH_TAG, "Phone verification could not start", e)
        onError(friendlyPhoneAuthError(e))
    }
}

fun verifySmsCodeAndSignIn(
    verificationId: String,
    smsCode: String,
    scope: CoroutineScope,
    onSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = smsCode.trim()
    if (cleanCode.length != 6 || !cleanCode.all { it.isDigit() }) {
        onError("Please enter the 6-digit SMS code.")
        return
    }
    val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
    scope.launch {
        try {
            Firebase.auth.signInWithCredential(credential).await()
            onSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(PHONE_AUTH_TAG, "SMS OTP sign-in failed", e)
            onError(friendlyPhoneAuthError(e))
        }
    }
}

private fun friendlyPhoneAuthError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode
    val msg = e.message.orEmpty()
    return when {
        code == "ERROR_OPERATION_NOT_ALLOWED" || msg.contains("OPERATION_NOT_ALLOWED", true) ->
            "Phone Login is not enabled yet on Firebase Console. Enable Phone under Authentication → Sign-in method, or use Login with Google."
        code == "ERROR_CAPTCHA_CHECK_FAILED" ||
            code == "ERROR_MISSING_CLIENT_IDENTIFIER" ||
            msg.contains("recaptcha", true) ||
            msg.contains("siteKey", true) ||
            msg.contains("Play Integrity", true) ->
            "Phone verification needs reCAPTCHA Enterprise / Play Integrity configured for this app (or add a test phone number in Firebase Console). You can use Login with Google right now."
        code == "ERROR_APP_NOT_AUTHORIZED" || msg.contains("not authorized", true) ->
            "This app signing key is not authorized for Phone Auth yet. Add your SHA-1 & SHA-256 in Firebase Console → Project settings, or use Login with Google."
        code == "ERROR_INVALID_PHONE_NUMBER" ->
            "Invalid phone number format. Include country code (e.g. +8801XXXXXXXXX)."
        code == "ERROR_INVALID_VERIFICATION_CODE" ->
            "Wrong OTP code. Please check the SMS and try again."
        code == "ERROR_SESSION_EXPIRED" ->
            "OTP expired. Request a new code."
        code == "ERROR_TOO_MANY_REQUESTS" ->
            "Too many attempts. Please wait a moment and try again."
        else -> e.localizedMessage ?: "Phone verification failed. Try Login with Google."
    }
}
