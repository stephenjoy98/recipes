package io.github.stephenjoy98.recipes.cloud

import io.github.stephenjoy98.common.settings.forgetAccountPicture
import android.app.Activity
import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MemoryCacheSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.tasks.await

/** Google sign-in through Firebase Auth (as in heat-map), for the backup. */
object Account {
    private val _user = MutableStateFlow<FirebaseUser?>(null)
    val user: StateFlow<FirebaseUser?> = _user

    private var initialized = false

    fun init(context: Context) {
        if (initialized || !FirebaseGate.isConfigured(context)) return
        initialized = true
        // The backup holds pictures; keep Firestore's cache in memory so they aren't stored twice on the phone.
        FirebaseFirestore.getInstance().firestoreSettings = FirebaseFirestoreSettings.Builder()
            .setLocalCacheSettings(MemoryCacheSettings.newBuilder().build())
            .build()
        val auth = FirebaseAuth.getInstance()
        _user.value = auth.currentUser
        auth.addAuthStateListener { _user.value = it.currentUser }
    }

    suspend fun signIn(activity: Activity) {
        val clientId = FirebaseGate.webClientId(activity)
            ?: error("Firebase isn't set up in this build (missing web client id)")
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(clientId).build())
            .build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        check(credential is CustomCredential) { "Unexpected credential type" }
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        FirebaseAuth.getInstance()
            .signInWithCredential(GoogleAuthProvider.getCredential(google.idToken, null))
            .await()
    }

    suspend fun signOut(context: Context) {
        FirebaseAuth.getInstance().signOut()
        forgetAccountPicture(context)
        runCatching { CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest()) }
    }
}
