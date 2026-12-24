package com.example.core.data

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import android.util.Patterns
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.UserProfileChangeRequest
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

object AuthManager {
    private const val TAG = "Auth"

    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        onAuthSuccess: () -> Unit,
        onUnauthenticated: () -> Unit,
        scope: CoroutineScope
    ) {
        if (Firebase.auth.currentUser != null) {
            onAuthSuccess()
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

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: NoCredentialException) {
                onUnauthenticated()
            } catch (_: Exception) {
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
        val activity = context.findActivity() ?: run {
            onAuthError("No se pudo iniciar Google Sign-In sin una actividad activa.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Falta configuración de Google Sign-In (default_web_client_id).")
            return
        }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    onAuthSuccess()
                } else {
                    onAuthError("Tipo de credencial inesperado.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google credential available: ${e.message}", e)
                onAuthError("No se encontró ninguna cuenta de Google disponible en este dispositivo.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GetCredentialException) {
                Log.e(TAG, "Google Sign-In credential error: type=${e.type}, message=${e.message}", e)
                onAuthError(
                    "Google Sign-In (${e.type}): ${e.message ?: "verifica el SHA-1 del certificado en Firebase y que Google esté activado"}"
                )
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-In failed", e)
                onAuthError(e.localizedMessage ?: "No se pudo completar el inicio de sesión.")
            }
        }
    }

    fun registerWithEmail(
        displayName: String,
        email: String,
        password: String,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        val cleanName = displayName.trim()
        val cleanEmail = email.trim().lowercase()
        when {
            cleanName.length < 2 -> {
                onAuthError("Ingresa tu nombre completo (mínimo 2 caracteres).")
                return
            }
            !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                onAuthError("Ingresa un correo electrónico válido.")
                return
            }
            password.length < 6 -> {
                onAuthError("La contraseña debe tener al menos 6 caracteres.")
                return
            }
        }

        scope.launch {
            try {
                val result = Firebase.auth.createUserWithEmailAndPassword(cleanEmail, password).await()
                val user = result.user
                    ?: throw IllegalStateException("No se pudo crear el usuario.")
                user.updateProfile(
                    UserProfileChangeRequest.Builder().setDisplayName(cleanName).build()
                ).await()
                runCatching { user.sendEmailVerification().await() }
                Log.i(TAG, "Email account created: ${user.uid}")
                onAuthSuccess()
            } catch (e: Exception) {
                Log.e(TAG, "Email registration failed", e)
                onAuthError(friendlyAuthError(e))
            }
        }
    }

    fun signInWithEmail(
        email: String,
        password: String,
        onAuthSuccess: () -> Unit,
        onAuthError: (String) -> Unit,
        scope: CoroutineScope
    ) {
        val cleanEmail = email.trim().lowercase()
        when {
            !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches() -> {
                onAuthError("Ingresa un correo electrónico válido.")
                return
            }
            password.isEmpty() -> {
                onAuthError("Ingresa tu contraseña.")
                return
            }
        }

        scope.launch {
            try {
                Firebase.auth.signInWithEmailAndPassword(cleanEmail, password).await()
                Log.i(TAG, "Email sign-in succeeded")
                onAuthSuccess()
            } catch (e: Exception) {
                Log.e(TAG, "Email sign-in failed", e)
                onAuthError(friendlyAuthError(e))
            }
        }
    }

    fun sendPasswordResetEmail(
        email: String,
        onResult: (Result<String>) -> Unit,
        scope: CoroutineScope
    ) {
        val cleanEmail = email.trim().lowercase()
        if (!Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            onResult(Result.failure(IllegalArgumentException("Ingresa un correo electrónico válido.")))
            return
        }
        scope.launch {
            runCatching {
                Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
                "Te enviamos un enlace para restablecer tu contraseña a $cleanEmail"
            }.fold(
                onSuccess = { msg -> onResult(Result.success(msg)) },
                onFailure = { e ->
                    val exception = e as? Exception ?: IllegalStateException(e.message)
                    onResult(Result.failure(IllegalStateException(friendlyAuthError(exception))))
                }
            )
        }
    }

    private fun friendlyAuthError(e: Exception): String {
        if (e !is FirebaseAuthException) {
            return e.localizedMessage ?: "No se pudo completar la operación."
        }
        return when (e.errorCode) {
            "ERROR_EMAIL_ALREADY_IN_USE" -> "Ya existe una cuenta con ese correo. Inicia sesión o usa otro correo."
            "ERROR_WEAK_PASSWORD" -> "La contraseña es muy débil (mínimo 6 caracteres)."
            "ERROR_INVALID_EMAIL", "ERROR_INVALID_CREDENTIAL" -> "Correo o contraseña inválidos."
            "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND" -> "Correo o contraseña incorrectos."
            "ERROR_USER_DISABLED" -> "Esta cuenta está desactivada; contacta a soporte."
            "ERROR_TOO_MANY_REQUESTS" -> "Demasiados intentos. Espera unos minutos e inténtalo de nuevo."
            "ERROR_OPERATION_NOT_ALLOWED" -> "Activa el inicio de sesión con correo/contraseña en Firebase Console → Authentication → Sign-in method."
            "ERROR_NETWORK_REQUEST_FAILED" -> "Sin conexión. Revisa tu internet e inténtalo de nuevo."
            else -> e.localizedMessage ?: "Error de autenticación (${e.errorCode})."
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
