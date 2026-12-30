package com.draftforge.mlcounter.data.sync

import android.app.Activity
import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.draftforge.mlcounter.data.model.DraftSide
import com.draftforge.mlcounter.data.model.UserProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

sealed interface CloudSyncState {
    data object NotConfigured : CloudSyncState
    data object SignedOut : CloudSyncState
    data class SignedIn(
        val email: String,
        val displayName: String,
        val lastSyncedEpochMs: Long
    ) : CloudSyncState
    data object Syncing : CloudSyncState
    data class Error(val message: String) : CloudSyncState
}

data class SyncResult(
    val masteredHeroIds: Set<Int>,
    val preferredLanes: Set<String>,
    val draftSide: DraftSide,
    val syncedAtEpochMs: Long
)

class CloudSyncManager(private val context: Context) {

    private val _state = MutableStateFlow<CloudSyncState>(computeInitialState())
    val state: StateFlow<CloudSyncState> = _state.asStateFlow()

    fun isConfigured(): Boolean = runCatching {
        FirebaseApp.getApps(context).isNotEmpty()
    }.getOrDefault(false)

    private fun computeInitialState(): CloudSyncState {
        if (!isConfigured()) return CloudSyncState.NotConfigured
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        return if (user != null) {
            CloudSyncState.SignedIn(
                email = user.email.orEmpty(),
                displayName = user.displayName ?: "Player",
                lastSyncedEpochMs = 0L
            )
        } else {
            CloudSyncState.SignedOut
        }
    }

    suspend fun signInWithGoogle(activity: Activity): Result<Unit> {
        if (!isConfigured()) {
            val msg = "Firebase not configured yet. Add app/google-services.json to enable Google sync."
            _state.value = CloudSyncState.NotConfigured
            return Result.failure(IllegalStateException(msg))
        }
        val webClientIdRes = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (webClientIdRes == 0) {
            val msg = "Missing default_web_client_id string. See docs/FIREBASE_SETUP.md."
            _state.value = CloudSyncState.Error(msg)
            return Result.failure(IllegalStateException(msg))
        }

        return runCatching {
            _state.value = CloudSyncState.Syncing
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(context.getString(webClientIdRes))
                .setAutoSelectEnabled(false)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(activity, request)
            val credential = result.credential
            require(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                "Unexpected credential type returned by Google Sign-In."
            }
            val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
            val authCred = GoogleAuthProvider.getCredential(googleIdToken, null)
            val authResult = FirebaseAuth.getInstance().signInWithCredential(authCred).await()
            val user = requireNotNull(authResult.user) { "Firebase user was null after sign-in." }
            _state.value = CloudSyncState.SignedIn(
                email = user.email.orEmpty(),
                displayName = user.displayName ?: "Player",
                lastSyncedEpochMs = 0L
            )
        }.onFailure { err ->
            _state.value = CloudSyncState.Error(err.localizedMessage ?: "Google Sign-In failed.")
        }
    }

    suspend fun syncNow(localProfile: UserProfile): Result<SyncResult> {
        if (!isConfigured()) {
            _state.value = CloudSyncState.NotConfigured
            return Result.failure(IllegalStateException("Firebase not configured."))
        }
        val user = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        if (user == null) {
            _state.value = CloudSyncState.SignedOut
            return Result.failure(IllegalStateException("Sign in with Google first."))
        }

        return runCatching {
            _state.value = CloudSyncState.Syncing
            val docRef = FirebaseFirestore.getInstance()
                .collection("users")
                .document(user.uid)
                .collection("profile")
                .document("draftforge")

            val snapshot = docRef.get().await()
            val now = System.currentTimeMillis()

            val remoteMastered = (snapshot.get("masteredHeroIds") as? List<*>)
                ?.mapNotNull { (it as? Number)?.toInt() }
                ?.toSet()
                ?: emptySet()
            val remoteLanes = (snapshot.get("preferredLanes") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.toSet()
                ?: emptySet()
            val remoteUpdatedMs = (snapshot.get("updatedAtEpochMs") as? Number)?.toLong() ?: 0L
            val remoteSide = (snapshot.get("draftSide") as? String)
                ?.let { runCatching { DraftSide.valueOf(it) }.getOrNull() }
                ?: localProfile.draftSide

            // Merge mastered heroes & preferred lanes safely; prefer newer side setting.
            val mergedMastered = (localProfile.masteredHeroIds + remoteMastered).take(300).toSet()
            val mergedLanes = (localProfile.preferredLanes + remoteLanes).take(10).toSet()
            val mergedSide = if (remoteUpdatedMs > localProfile.lastCloudSyncEpochMs) remoteSide else localProfile.draftSide

            val payload = hashMapOf(
                "masteredHeroIds" to mergedMastered.sorted(),
                "preferredLanes" to mergedLanes.sorted(),
                "draftSide" to mergedSide.name,
                "updatedAtEpochMs" to now,
                "email" to user.email.orEmpty().take(254),
                "displayName" to (user.displayName ?: "Player").take(120)
            )
            docRef.set(payload).await()

            _state.value = CloudSyncState.SignedIn(
                email = user.email.orEmpty(),
                displayName = user.displayName ?: "Player",
                lastSyncedEpochMs = now
            )

            SyncResult(
                masteredHeroIds = mergedMastered,
                preferredLanes = mergedLanes,
                draftSide = mergedSide,
                syncedAtEpochMs = now
            )
        }.onFailure { err ->
            _state.value = CloudSyncState.Error(err.localizedMessage ?: "Cloud sync failed.")
        }
    }

    fun signOut() {
        if (isConfigured()) {
            runCatching { FirebaseAuth.getInstance().signOut() }
            _state.value = CloudSyncState.SignedOut
        } else {
            _state.value = CloudSyncState.NotConfigured
        }
    }
}
