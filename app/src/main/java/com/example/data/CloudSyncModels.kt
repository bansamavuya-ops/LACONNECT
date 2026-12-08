package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val photoUrl: String? = null,
  val preferredPowerProfile: String = "LOW_LATENCY",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SpeakerCalibrationProfile(
  @DocumentId val id: String = "",
  val userId: String = "",
  val speakerAddress: String = "",
  val speakerName: String = "",
  val brandName: String = "",
  val phaseOffsetMs: Long = 0L,
  val gainPercent: Double = 1.0,
  val pinned: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SavedEqPreset(
  @DocumentId val id: String = "",
  val userId: String = "",
  val name: String = "",
  val bandsDb: List<Double> = listOf(0.0, 0.0, 0.0, 0.0, 0.0),
  val boostEnabled: Boolean = false,
  val boostStrength: Double = 0.35,
  val bassTrim: Double = 0.5,
  val clarityTrim: Double = 0.55,
  val aiGenerated: Boolean = false,
  val explanation: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)
