package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.firebase.CloudKbSnapshot
import com.example.firebase.CloudRulesetEntry
import com.example.firebase.FirestoreSyncRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface CloudStreamState<out T> {
    data object Loading : CloudStreamState<Nothing>
    data class Success<T>(val data: T) : CloudStreamState<T>
    data class Error(val message: String) : CloudStreamState<Nothing>
}

class CloudSyncViewModel(
    private val repository: FirestoreSyncRepository,
    private val currentUserId: String
) : ViewModel() {

    val snapshotsState: StateFlow<CloudStreamState<List<CloudKbSnapshot>>> =
        repository.observeSnapshots(currentUserId)
            .map<List<CloudKbSnapshot>, CloudStreamState<List<CloudKbSnapshot>>> {
                CloudStreamState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud snapshots", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Failed to observe cloud snapshots"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudStreamState.Loading
            )

    val rulesetsState: StateFlow<CloudStreamState<List<CloudRulesetEntry>>> =
        repository.observeRulesets(currentUserId)
            .map<List<CloudRulesetEntry>, CloudStreamState<List<CloudRulesetEntry>>> {
                CloudStreamState.Success(it)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing cloud rulesets", rootError)
                emit(CloudStreamState.Error(rootError.message ?: "Failed to observe cloud rulesets"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = CloudStreamState.Loading
            )

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun uploadSnapshot(
        title: String,
        summary: String,
        cycleCount: Int,
        revisionCount: Int,
        rulesCount: Int,
        automataCount: Int,
        formationsCount: Int,
        kbJson: JSONObject
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveKbSnapshot(
                userId = currentUserId,
                title = title,
                summary = summary,
                cycleCount = cycleCount,
                revisionCount = revisionCount,
                rulesCount = rulesCount,
                automataCount = automataCount,
                formationsCount = formationsCount,
                kbJson = kbJson
            )
            _isMutating.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Synced Knowledge Base snapshot to Firestore" },
                onFailure = { "Cloud sync failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun deleteSnapshot(snapshotId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.deleteKbSnapshot(currentUserId, snapshotId)
            _isMutating.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Deleted cloud snapshot" },
                onFailure = { "Delete failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun uploadRuleset(
        title: String,
        ruleText: String,
        modality: String,
        epistemicStatus: String,
        confidence: Double,
        tags: List<String>
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveRuleset(
                userId = currentUserId,
                title = title,
                ruleText = ruleText,
                modality = modality,
                epistemicStatus = epistemicStatus,
                confidence = confidence,
                tags = tags
            )
            _isMutating.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Saved ruleset to Firestore" },
                onFailure = { "Failed to save ruleset: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    fun deleteRuleset(rulesetId: String) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.deleteRuleset(currentUserId, rulesetId)
            _isMutating.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Removed cloud ruleset" },
                onFailure = { "Delete ruleset failed: ${it.localizedMessage ?: "Unknown error"}" }
            )
        }
    }

    private companion object {
        const val TAG = "CloudSyncVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
