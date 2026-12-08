package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.EqualizerPreset
import com.example.model.PowerProfile
import com.example.model.SpeakerPlaybackSelectionMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.syncDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "pulsesync_prefs")

data class StoredSyncSettings(
  val powerProfile: PowerProfile = PowerProfile.LOW_LATENCY,
  val selectedTrackId: String = "horizon_drift",
  val masterVolume: Float = 0.85f,
  val bassTrim: Float = 0.5f,
  val clarityTrim: Float = 0.55f,
  val eqPreset: EqualizerPreset = EqualizerPreset.FLAT,
  val eqBandsDb: List<Float> = EqualizerPreset.FLAT.bandsDb,
  val volumeBoostEnabled: Boolean = false,
  val volumeBoostStrength: Float = 0.35f,
  val playbackSelectionMode: SpeakerPlaybackSelectionMode =
    SpeakerPlaybackSelectionMode.ALL_CONNECTED,
  val excludedSpeakerAddresses: Set<String> = emptySet(),
  val phaseOffsets: Map<String, Int> = emptyMap(),
  val nodeGains: Map<String, Float> = emptyMap(),
)

class SyncPreferencesRepository(private val context: Context) {

  private object Keys {
    val POWER_PROFILE = stringPreferencesKey("power_profile")
    val SELECTED_TRACK_ID = stringPreferencesKey("selected_track_id")
    val MASTER_VOLUME = floatPreferencesKey("master_volume")
    val BASS_TRIM = floatPreferencesKey("bass_trim")
    val CLARITY_TRIM = floatPreferencesKey("clarity_trim")
    val EQ_PRESET = stringPreferencesKey("eq_preset")
    val EQ_BAND_0 = floatPreferencesKey("eq_band_0")
    val EQ_BAND_1 = floatPreferencesKey("eq_band_1")
    val EQ_BAND_2 = floatPreferencesKey("eq_band_2")
    val EQ_BAND_3 = floatPreferencesKey("eq_band_3")
    val EQ_BAND_4 = floatPreferencesKey("eq_band_4")
    val VOLUME_BOOST_ENABLED = booleanPreferencesKey("volume_boost_enabled")
    val VOLUME_BOOST_STRENGTH = floatPreferencesKey("volume_boost_strength")
    val SELECTION_MODE = stringPreferencesKey("speaker_selection_mode")
    val EXCLUDED_SPEAKERS = stringSetPreferencesKey("excluded_speaker_addresses")
    val OFFLINE_MODE_SKIPPED = booleanPreferencesKey("offline_mode_skipped")
  }

  private fun offsetKey(address: String) = intPreferencesKey("offset_${address.replace(":", "_")}")

  private fun gainKey(address: String) = floatPreferencesKey("gain_${address.replace(":", "_")}")

  val offlineModeSkippedFlow: Flow<Boolean> =
    context.syncDataStore.data.map { prefs -> prefs[Keys.OFFLINE_MODE_SKIPPED] ?: false }

  val settingsFlow: Flow<StoredSyncSettings> =
    context.syncDataStore.data.map { prefs ->
      val profile =
        prefs[Keys.POWER_PROFILE]?.let { name ->
          PowerProfile.entries.firstOrNull { it.name == name }
        } ?: PowerProfile.LOW_LATENCY

      val eqPreset =
        prefs[Keys.EQ_PRESET]?.let { name ->
          EqualizerPreset.entries.firstOrNull { it.name == name }
        } ?: EqualizerPreset.FLAT

      val eqBands =
        listOf(
          (prefs[Keys.EQ_BAND_0] ?: eqPreset.bandsDb[0]).coerceIn(-12f, 12f),
          (prefs[Keys.EQ_BAND_1] ?: eqPreset.bandsDb[1]).coerceIn(-12f, 12f),
          (prefs[Keys.EQ_BAND_2] ?: eqPreset.bandsDb[2]).coerceIn(-12f, 12f),
          (prefs[Keys.EQ_BAND_3] ?: eqPreset.bandsDb[3]).coerceIn(-12f, 12f),
          (prefs[Keys.EQ_BAND_4] ?: eqPreset.bandsDb[4]).coerceIn(-12f, 12f),
        )

      val selectionMode =
        prefs[Keys.SELECTION_MODE]?.let { name ->
          SpeakerPlaybackSelectionMode.entries.firstOrNull { it.name == name }
        } ?: SpeakerPlaybackSelectionMode.ALL_CONNECTED

      val offsets = mutableMapOf<String, Int>()
      val gains = mutableMapOf<String, Float>()
      prefs.asMap().forEach { (key, value) ->
        when {
          key.name.startsWith("offset_") && value is Int -> {
            val addr = key.name.removePrefix("offset_").replace("_", ":")
            offsets[addr] = value.coerceIn(-50, 50)
          }
          key.name.startsWith("gain_") && value is Float -> {
            val addr = key.name.removePrefix("gain_").replace("_", ":")
            gains[addr] = value.coerceIn(0f, 1f)
          }
        }
      }

      StoredSyncSettings(
        powerProfile = profile,
        selectedTrackId = prefs[Keys.SELECTED_TRACK_ID] ?: "horizon_drift",
        masterVolume = (prefs[Keys.MASTER_VOLUME] ?: 0.85f).coerceIn(0f, 1f),
        bassTrim = (prefs[Keys.BASS_TRIM] ?: 0.5f).coerceIn(0f, 1f),
        clarityTrim = (prefs[Keys.CLARITY_TRIM] ?: 0.55f).coerceIn(0f, 1f),
        eqPreset = eqPreset,
        eqBandsDb = eqBands,
        volumeBoostEnabled = prefs[Keys.VOLUME_BOOST_ENABLED] ?: false,
        volumeBoostStrength = (prefs[Keys.VOLUME_BOOST_STRENGTH] ?: 0.35f).coerceIn(0f, 1f),
        playbackSelectionMode = selectionMode,
        excludedSpeakerAddresses = prefs[Keys.EXCLUDED_SPEAKERS] ?: emptySet(),
        phaseOffsets = offsets,
        nodeGains = gains,
      )
    }

  suspend fun setPowerProfile(profile: PowerProfile) {
    context.syncDataStore.edit { it[Keys.POWER_PROFILE] = profile.name }
  }

  suspend fun setSelectedTrackId(trackId: String) {
    context.syncDataStore.edit { it[Keys.SELECTED_TRACK_ID] = trackId }
  }

  suspend fun setMasterVolume(volume: Float) {
    context.syncDataStore.edit { it[Keys.MASTER_VOLUME] = volume.coerceIn(0f, 1f) }
  }

  suspend fun setBassTrim(trim: Float) {
    context.syncDataStore.edit { it[Keys.BASS_TRIM] = trim.coerceIn(0f, 1f) }
  }

  suspend fun setClarityTrim(trim: Float) {
    context.syncDataStore.edit { it[Keys.CLARITY_TRIM] = trim.coerceIn(0f, 1f) }
  }

  suspend fun setEqualizerPreset(preset: EqualizerPreset) {
    context.syncDataStore.edit { prefs ->
      prefs[Keys.EQ_PRESET] = preset.name
      if (preset != EqualizerPreset.CUSTOM) {
        prefs[Keys.EQ_BAND_0] = preset.bandsDb[0]
        prefs[Keys.EQ_BAND_1] = preset.bandsDb[1]
        prefs[Keys.EQ_BAND_2] = preset.bandsDb[2]
        prefs[Keys.EQ_BAND_3] = preset.bandsDb[3]
        prefs[Keys.EQ_BAND_4] = preset.bandsDb[4]
      }
    }
  }

  suspend fun setEqualizerBand(index: Int, gainDb: Float) {
    val clamped = gainDb.coerceIn(-12f, 12f)
    context.syncDataStore.edit { prefs ->
      prefs[Keys.EQ_PRESET] = EqualizerPreset.CUSTOM.name
      when (index) {
        0 -> prefs[Keys.EQ_BAND_0] = clamped
        1 -> prefs[Keys.EQ_BAND_1] = clamped
        2 -> prefs[Keys.EQ_BAND_2] = clamped
        3 -> prefs[Keys.EQ_BAND_3] = clamped
        4 -> prefs[Keys.EQ_BAND_4] = clamped
      }
    }
  }

  suspend fun applyCustomEqProfile(
    bandsDb: List<Float>,
    boostEnabled: Boolean,
    boostStrength: Float,
    bassTrim: Float,
    clarityTrim: Float,
  ) {
    if (bandsDb.size != 5) return
    context.syncDataStore.edit { prefs ->
      prefs[Keys.EQ_PRESET] = EqualizerPreset.CUSTOM.name
      prefs[Keys.EQ_BAND_0] = bandsDb[0].coerceIn(-12f, 12f)
      prefs[Keys.EQ_BAND_1] = bandsDb[1].coerceIn(-12f, 12f)
      prefs[Keys.EQ_BAND_2] = bandsDb[2].coerceIn(-12f, 12f)
      prefs[Keys.EQ_BAND_3] = bandsDb[3].coerceIn(-12f, 12f)
      prefs[Keys.EQ_BAND_4] = bandsDb[4].coerceIn(-12f, 12f)
      prefs[Keys.VOLUME_BOOST_ENABLED] = boostEnabled
      prefs[Keys.VOLUME_BOOST_STRENGTH] = boostStrength.coerceIn(0f, 1f)
      prefs[Keys.BASS_TRIM] = bassTrim.coerceIn(0f, 1f)
      prefs[Keys.CLARITY_TRIM] = clarityTrim.coerceIn(0f, 1f)
    }
  }

  suspend fun setVolumeBoostEnabled(enabled: Boolean) {
    context.syncDataStore.edit { it[Keys.VOLUME_BOOST_ENABLED] = enabled }
  }

  suspend fun setVolumeBoostStrength(strength: Float) {
    context.syncDataStore.edit { it[Keys.VOLUME_BOOST_STRENGTH] = strength.coerceIn(0f, 1f) }
  }

  suspend fun setPlaybackSelectionMode(mode: SpeakerPlaybackSelectionMode) {
    context.syncDataStore.edit { it[Keys.SELECTION_MODE] = mode.name }
  }

  suspend fun setExcludedSpeakers(addresses: Set<String>) {
    context.syncDataStore.edit { it[Keys.EXCLUDED_SPEAKERS] = addresses }
  }

  suspend fun setNodePhaseOffset(address: String, offsetMs: Int) {
    context.syncDataStore.edit { it[offsetKey(address)] = offsetMs.coerceIn(-50, 50) }
  }

  suspend fun setNodeGain(address: String, gain: Float) {
    context.syncDataStore.edit { it[gainKey(address)] = gain.coerceIn(0f, 1f) }
  }

  suspend fun setOfflineModeSkipped(skipped: Boolean) {
    context.syncDataStore.edit { it[Keys.OFFLINE_MODE_SKIPPED] = skipped }
  }
}
