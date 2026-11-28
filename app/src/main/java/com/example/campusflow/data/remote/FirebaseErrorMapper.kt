package com.example.campusflow.data.remote

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.storage.StorageException

object FirebaseErrorMapper {

    fun map(throwable: Throwable): String {
        return when (throwable) {
            is FirebaseAuthWeakPasswordException ->
                "Password is too weak. Use at least 6 characters."
            is FirebaseAuthInvalidCredentialsException ->
                "Invalid email or password. Please check your credentials and try again."
            is FirebaseAuthUserCollisionException ->
                "An account with this email address already exists. Please sign in instead."
            is FirebaseAuthInvalidUserException ->
                "No account found with this email address or the account has been disabled."
            is FirebaseTooManyRequestsException ->
                "Too many attempts. Please wait a few minutes and try again."
            is FirebaseNetworkException ->
                "Network unavailable. Please check your internet connection and try again."
            is FirebaseAuthException -> {
                val code = throwable.errorCode.lowercase()
                when {
                    code.contains("invalid-email") || code.contains("invalid_email") ->
                        "Please enter a valid email address."
                    code.contains("user-not-found") || code.contains("user_not_found") ->
                        "No account found with this email address."
                    code.contains("wrong-password") || code.contains("wrong_password") || code.contains("invalid-credential") ->
                        "Incorrect password or credentials. Please try again."
                    code.contains("email-already-in-use") || code.contains("email_already_in_use") || code.contains("collision") ->
                        "An account with this email address already exists. Please sign in instead."
                    code.contains("user-disabled") || code.contains("user_disabled") ->
                        "This account has been disabled."
                    code.contains("weak-password") || code.contains("weak_password") ->
                        "Password is too weak. Use at least 6 characters."
                    code.contains("operation-not-allowed") || code.contains("operation_not_allowed") ->
                        "Email/Password sign-in is disabled in your Firebase console under Authentication > Sign-in method."
                    code.contains("requires-recent-login") ->
                        "Your session has expired. Please sign in again."
                    else -> throwable.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: throwable.message?.takeIf { it.isNotBlank() }
                        ?: "Authentication error (${throwable.errorCode}). Please check your details."
                }
            }
            is FirebaseFirestoreException -> when (throwable.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "Cloud database permission denied. Check your Firestore security rules."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Your session has expired. Please sign in again."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "Cloud database is temporarily unavailable."
                FirebaseFirestoreException.Code.NOT_FOUND ->
                    "The requested record could not be found."
                FirebaseFirestoreException.Code.ALREADY_EXISTS ->
                    "A record with this identifier already exists."
                else -> throwable.message ?: "Database synchronization error."
            }
            is StorageException -> when (throwable.errorCode) {
                StorageException.ERROR_NOT_AUTHENTICATED,
                StorageException.ERROR_NOT_AUTHORIZED ->
                    "You are not authorized to upload or access this file."
                StorageException.ERROR_RETRY_LIMIT_EXCEEDED ->
                    "Upload timed out. Please check your network and retry."
                StorageException.ERROR_OBJECT_NOT_FOUND ->
                    "File not found in cloud storage."
                else -> throwable.message ?: "Storage upload error."
            }
            is IllegalArgumentException,
            is IllegalStateException -> throwable.message ?: "Invalid request."
            else -> throwable.localizedMessage?.takeIf { it.isNotBlank() && !it.contains("Exception") }
                ?: throwable.message?.takeIf { it.isNotBlank() && !it.contains("Exception") }
                ?: "Something went wrong. Please try again."
        }
    }
}
