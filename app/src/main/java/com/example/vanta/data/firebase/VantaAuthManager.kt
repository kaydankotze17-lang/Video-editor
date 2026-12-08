package com.example.vanta.data.firebase

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class VantaAuthState(
  val uid: String? = null,
  val displayName: String? = null,
  val email: String? = null,
  val photoUrl: String? = null,
  val isSigningIn: Boolean = false,
  val errorMessage: String? = null,
) {
  val isSignedIn: Boolean get() = uid != null
}

/**
 * Manages optional Google Sign-In via Jetpack CredentialManager (no anonymous auth).
 * Local editing works 100% offline; Google Sign-In unlocks cloud Community Sync & Collaboration.
 */
class VantaAuthManager(context: Context) {

  private val appContext: Context = context.applicationContext

  private val authOrNull: FirebaseAuth? by lazy {
    runCatching {
      if (com.google.firebase.FirebaseApp.getApps(appContext).isEmpty()) {
        com.google.firebase.FirebaseApp.initializeApp(appContext)
      }
      Firebase.auth
    }.onFailure { t ->
      Log.w("VantaAuth", "FirebaseAuth unavailable; running offline", t)
    }.getOrNull()
  }

  private val credentialManagerOrNull: CredentialManager? by lazy {
    runCatching { CredentialManager.create(appContext) }
      .onFailure { t -> Log.w("VantaAuth", "CredentialManager unavailable", t) }
      .getOrNull()
  }

  private val _authState = MutableStateFlow(VantaAuthState())
  val authState: StateFlow<VantaAuthState> = _authState.asStateFlow()

  @Volatile
  private var listenerRegistered = false

  private val authListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
    runCatching { _authState.value = fromFirebaseUser(firebaseAuth.currentUser) }
  }

  fun initializeIfAvailable() {
    if (listenerRegistered) return
    runCatching {
      val auth = authOrNull ?: return@runCatching
      _authState.value = fromFirebaseUser(auth.currentUser)
      if (!listenerRegistered) {
        listenerRegistered = true
        auth.addAuthStateListener(authListener)
      }
    }.onFailure { t ->
      Log.w("VantaAuth", "Auth listener registration skipped; offline mode active", t)
    }
  }

  suspend fun signInWithGoogle(activityContext: Context): Result<VantaAuthState> {
    val auth = authOrNull
    val credentialManager = credentialManagerOrNull
    if (auth == null || credentialManager == null) {
      val err = IllegalStateException("Cloud sign-in is unavailable on this device. Local editing remains available offline.")
      _authState.value = _authState.value.copy(isSigningIn = false, errorMessage = err.message)
      return Result.failure(err)
    }
    _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)
    return try {
      val webClientId = resolveDefaultWebClientId(activityContext)
      if (webClientId == null) {
        val err = IllegalStateException(
          "Google Sign-In is unavailable in this build (missing OAuth web client ID). Local editing remains available offline.",
        )
        _authState.value = _authState.value.copy(isSigningIn = false, errorMessage = err.message)
        return Result.failure(err)
      }
      val option = GetSignInWithGoogleOption.Builder(webClientId).build()
      val request = GetCredentialRequest.Builder()
        .addCredentialOption(option)
        .build()

      val response = credentialManager.getCredential(activityContext, request)
      val cred = response.credential
      if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
        val result = auth.signInWithCredential(firebaseCred).await()
        val signedState = fromFirebaseUser(result.user)
        _authState.value = signedState
        Result.success(signedState)
      } else {
        val err = IllegalStateException("Unexpected credential type received")
        _authState.value = _authState.value.copy(isSigningIn = false, errorMessage = err.message)
        Result.failure(err)
      }
    } catch (t: Throwable) {
      Log.w("VantaAuth", "Google sign-in failed", t)
      _authState.value = _authState.value.copy(
        isSigningIn = false,
        errorMessage = t.localizedMessage ?: "Sign-in cancelled or unavailable",
      )
      Result.failure(t)
    }
  }

  companion object {
    internal fun resolveDefaultWebClientId(targetContext: Context): String? {
      val resId = targetContext.resources.getIdentifier(
        "default_web_client_id",
        "string",
        targetContext.packageName,
      )
      if (resId == 0) return null
      return runCatching { targetContext.getString(resId).trim() }
        .getOrNull()
        ?.takeIf { it.isNotEmpty() }
    }
  }

  suspend fun signOut() {
    runCatching { authOrNull?.signOut() }
    runCatching { credentialManagerOrNull?.clearCredentialState(ClearCredentialStateRequest()) }
    _authState.value = VantaAuthState()
  }

  private fun fromFirebaseUser(user: FirebaseUser?): VantaAuthState {
    if (user == null) return VantaAuthState()
    return VantaAuthState(
      uid = user.uid,
      displayName = user.displayName ?: "Nerd Motion Creator",
      email = user.email,
      photoUrl = user.photoUrl?.toString(),
    )
  }
}
