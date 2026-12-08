package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CloudSyncRepository
import com.example.data.SavedEqPreset
import com.example.data.SpeakerCalibrationProfile
import com.example.data.UserProfile
import com.example.model.PowerProfile
import com.example.model.SpeakerNode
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

sealed interface CloudResourceState<out T> {
  data object Loading : CloudResourceState<Nothing>
  data class Success<T>(val data: T) : CloudResourceState<T>
  data class Error(val message: String) : CloudResourceState<Nothing>
}

class CloudSyncViewModel(
  private val repository: CloudSyncRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _cloudActionMessage = MutableStateFlow<String?>(null)
  val cloudActionMessage: StateFlow<String?> = _cloudActionMessage.asStateFlow()

  private val _isSaving = MutableStateFlow(false)
  val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  val userProfile: StateFlow<CloudResourceState<UserProfile?>> =
    repository
      .observeUserProfile(currentUserId)
      .map<UserProfile?, CloudResourceState<UserProfile?>> { CloudResourceState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing user profile", rootError)
        emit(CloudResourceState.Error(rootError.localizedMessage ?: "Failed to load profile"))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudResourceState.Loading,
      )

  val speakerProfiles: StateFlow<CloudResourceState<List<SpeakerCalibrationProfile>>> =
    repository
      .observeSpeakerProfiles(currentUserId)
      .map<List<SpeakerCalibrationProfile>, CloudResourceState<List<SpeakerCalibrationProfile>>> {
        CloudResourceState.Success(it)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing speaker profiles", rootError)
        emit(
          CloudResourceState.Error(
            rootError.localizedMessage ?: "Failed to load cloud speaker profiles"
          )
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudResourceState.Loading,
      )

  val eqPresets: StateFlow<CloudResourceState<List<SavedEqPreset>>> =
    repository
      .observeEqPresets(currentUserId)
      .map<List<SavedEqPreset>, CloudResourceState<List<SavedEqPreset>>> {
        CloudResourceState.Success(it)
      }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing EQ presets", rootError)
        emit(
          CloudResourceState.Error(rootError.localizedMessage ?: "Failed to load cloud EQ presets")
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CloudResourceState.Loading,
      )

  fun ensureProfileInitialized(
    displayName: String,
    photoUrl: String?,
    preferredPowerProfile: PowerProfile,
  ) {
    viewModelScope.launch {
      repository
        .ensureUserProfile(currentUserId, displayName, photoUrl, preferredPowerProfile)
        .onFailure { e ->
          _cloudActionMessage.value = e.localizedMessage ?: "Unable to sync user profile"
        }
    }
  }

  fun syncPowerProfilePreference(powerProfile: PowerProfile) {
    viewModelScope.launch {
      repository.updatePreferredPowerProfile(currentUserId, powerProfile)
    }
  }

  fun saveSpeakerCalibration(node: SpeakerNode, pinned: Boolean = true) {
    viewModelScope.launch {
      _isSaving.value = true
      repository
        .saveSpeakerProfile(currentUserId, node, pinned)
        .onSuccess { _cloudActionMessage.value = "Saved ${node.name} calibration to cloud." }
        .onFailure { e ->
          _cloudActionMessage.value = e.localizedMessage ?: "Failed to save speaker calibration."
        }
      _isSaving.value = false
    }
  }

  fun syncAllSpeakers(nodes: List<SpeakerNode>) {
    if (nodes.isEmpty()) {
      _cloudActionMessage.value = "No connected or paired speakers to back up yet."
      return
    }
    viewModelScope.launch {
      _isSaving.value = true
      var successCount = 0
      var lastError: Throwable? = null
      nodes.forEach { node ->
        repository
          .saveSpeakerProfile(currentUserId, node, pinned = node.isSelectedForPlayback)
          .onSuccess { successCount++ }
          .onFailure { lastError = it }
      }
      _cloudActionMessage.value =
        if (lastError == null) {
          "Backed up $successCount speaker calibration(s) to cloud."
        } else {
          lastError?.localizedMessage ?: "Some speaker backups failed."
        }
      _isSaving.value = false
    }
  }

  fun deleteSpeakerCalibration(profileId: String) {
    viewModelScope.launch {
      repository
        .deleteSpeakerProfile(currentUserId, profileId)
        .onFailure { e ->
          _cloudActionMessage.value = e.localizedMessage ?: "Failed to remove speaker profile."
        }
    }
  }

  fun saveEqPresetToCloud(
    name: String,
    bandsDb: List<Float>,
    boostEnabled: Boolean,
    boostStrength: Float,
    bassTrim: Float,
    clarityTrim: Float,
    aiGenerated: Boolean,
    explanation: String?,
  ) {
    viewModelScope.launch {
      _isSaving.value = true
      repository
        .saveEqPreset(
          userId = currentUserId,
          name = name,
          bandsDb = bandsDb,
          boostEnabled = boostEnabled,
          boostStrength = boostStrength,
          bassTrim = bassTrim,
          clarityTrim = clarityTrim,
          aiGenerated = aiGenerated,
          explanation = explanation,
        )
        .onSuccess { _cloudActionMessage.value = "Saved EQ preset \"$name\" to cloud." }
        .onFailure { e ->
          _cloudActionMessage.value = e.localizedMessage ?: "Failed to save EQ preset."
        }
      _isSaving.value = false
    }
  }

  fun deleteEqPreset(presetId: String) {
    viewModelScope.launch {
      repository
        .deleteEqPreset(currentUserId, presetId)
        .onFailure { e ->
          _cloudActionMessage.value = e.localizedMessage ?: "Failed to delete EQ preset."
        }
    }
  }

  fun clearCloudMessage() {
    _cloudActionMessage.value = null
  }

  private companion object {
    const val TAG = "CloudSyncVM"
    const val STOP_TIMEOUT_MILLIS = 5_000L
  }
}
