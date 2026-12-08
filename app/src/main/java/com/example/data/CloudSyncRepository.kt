package com.example.data

import android.content.Context
import com.example.R
import com.example.model.PowerProfile
import com.example.model.SpeakerNode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class CloudSyncRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {

  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireSignedInUser(expectedUserId: String): String {
    val uid = auth.currentUser?.uid
      ?: error("User must be signed in with Google before accessing cloud storage.")
    check(uid == expectedUserId) { "Signed-in user changed; refusing cross-user write." }
    return uid
  }

  fun observeUserProfile(userId: String): Flow<UserProfile?> =
    db.collection("users")
      .document(userId)
      .snapshots()
      .map { snapshot ->
        if (snapshot.exists()) {
          snapshot.toObject(
            UserProfile::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        } else {
          null
        }
      }

  fun observeSpeakerProfiles(userId: String): Flow<List<SpeakerCalibrationProfile>> =
    db.collection("users")
      .document(userId)
      .collection("speaker_profiles")
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snapshot ->
        snapshot.toObjects(
          SpeakerCalibrationProfile::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }

  fun observeEqPresets(userId: String): Flow<List<SavedEqPreset>> =
    db.collection("users")
      .document(userId)
      .collection("eq_presets")
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snapshot ->
        snapshot.toObjects(
          SavedEqPreset::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }

  suspend fun ensureUserProfile(
    userId: String,
    displayName: String,
    photoUrl: String?,
    preferredPowerProfile: PowerProfile,
  ): Result<Unit> =
    try {
      val uid = requireSignedInUser(userId)
      val safeName = displayName.trim().ifBlank { "Studio User" }.take(100)
      val safePhoto = photoUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500)
      val docRef = db.collection("users").document(uid)
      val existing = docRef.get().await()

      if (!existing.exists()) {
        val createPayload =
          mapOf(
            "userId" to uid,
            "displayName" to safeName,
            "photoUrl" to safePhoto,
            "preferredPowerProfile" to preferredPowerProfile.name,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.set(createPayload).await()
      } else {
        val updatePayload =
          mapOf(
            "displayName" to safeName,
            "photoUrl" to safePhoto,
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        docRef.update(updatePayload).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$userId")
      Result.failure(e)
    }

  suspend fun updatePreferredPowerProfile(
    userId: String,
    preferredPowerProfile: PowerProfile,
  ): Result<Unit> =
    try {
      val uid = requireSignedInUser(userId)
      val docRef = db.collection("users").document(uid)
      docRef
        .update(
          mapOf(
            "preferredPowerProfile" to preferredPowerProfile.name,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$userId")
      Result.failure(e)
    }

  suspend fun saveSpeakerProfile(
    userId: String,
    node: SpeakerNode,
    pinned: Boolean,
  ): Result<Unit> {
    val profileId = sanitizeDocumentId(node.address)
    val path = "users/$userId/speaker_profiles/$profileId"
    return try {
      val uid = requireSignedInUser(userId)
      val docRef =
        db.collection("users")
          .document(uid)
          .collection("speaker_profiles")
          .document(profileId)
      val existing = docRef.get().await()
      val safeOffset = node.phaseOffsetMs.coerceIn(-50, 50).toLong()
      val safeGain = node.gainPercent.coerceIn(0f, 1f).toDouble()
      val safeAddress = node.address.trim().ifBlank { profileId }.take(64)
      val safeName = node.name.trim().ifBlank { "Bluetooth Speaker" }.take(100)
      val safeBrand = node.brand.displayName.trim().ifBlank { "Generic" }.take(60)

      if (!existing.exists()) {
        docRef
          .set(
            mapOf(
              "userId" to uid,
              "speakerAddress" to safeAddress,
              "speakerName" to safeName,
              "brandName" to safeBrand,
              "phaseOffsetMs" to safeOffset,
              "gainPercent" to safeGain,
              "pinned" to pinned,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      } else {
        docRef
          .update(
            mapOf(
              "speakerAddress" to safeAddress,
              "speakerName" to safeName,
              "brandName" to safeBrand,
              "phaseOffsetMs" to safeOffset,
              "gainPercent" to safeGain,
              "pinned" to pinned,
              "updatedAt" to FieldValue.serverTimestamp(),
            )
          )
          .await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteSpeakerProfile(userId: String, profileId: String): Result<Unit> {
    val safeId = sanitizeDocumentId(profileId)
    val path = "users/$userId/speaker_profiles/$safeId"
    return try {
      val uid = requireSignedInUser(userId)
      db.collection("users")
        .document(uid)
        .collection("speaker_profiles")
        .document(safeId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveEqPreset(
    userId: String,
    name: String,
    bandsDb: List<Float>,
    boostEnabled: Boolean,
    boostStrength: Float,
    bassTrim: Float,
    clarityTrim: Float,
    aiGenerated: Boolean,
    explanation: String?,
  ): Result<Unit> {
    val safeName = name.trim().ifBlank { "Custom EQ Preset" }.take(80)
    val normalizedBands =
      List(5) { idx ->
        bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f).toDouble()
      }
    val safeExplanation = explanation?.trim()?.takeIf { it.isNotEmpty() }?.take(400)
    val colRef = db.collection("users").document(userId).collection("eq_presets")
    val docRef = colRef.document()

    return try {
      val uid = requireSignedInUser(userId)
      val payload =
        mapOf(
          "userId" to uid,
          "name" to safeName,
          "bandsDb" to normalizedBands,
          "boostEnabled" to boostEnabled,
          "boostStrength" to boostStrength.coerceIn(0f, 1f).toDouble(),
          "bassTrim" to bassTrim.coerceIn(0f, 1f).toDouble(),
          "clarityTrim" to clarityTrim.coerceIn(0f, 1f).toDouble(),
          "aiGenerated" to aiGenerated,
          "explanation" to safeExplanation,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }

      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "users/$userId/eq_presets/${docRef.id}")
      Result.failure(e)
    }
  }

  suspend fun deleteEqPreset(userId: String, presetId: String): Result<Unit> {
    val safeId = sanitizeDocumentId(presetId)
    val path = "users/$userId/eq_presets/$safeId"
    return try {
      val uid = requireSignedInUser(userId)
      db.collection("users")
        .document(uid)
        .collection("eq_presets")
        .document(safeId)
        .delete()
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  companion object {
    private val INVALID_ID_CHARS = Regex("[^a-zA-Z0-9_-]")

    fun sanitizeDocumentId(raw: String): String {
      val cleaned = raw.trim().replace(INVALID_ID_CHARS, "_")
      return cleaned.ifBlank { "node_default" }.take(64)
    }
  }
}
