package com.example.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AcousticAiRepository
import com.example.ai.SmartEqRecommendation
import com.example.audio.MultiSpeakerAudioEngine
import com.example.bluetooth.BluetoothSyncManager
import com.example.data.StoredSyncSettings
import com.example.data.SyncPreferencesRepository
import com.example.model.AudioOutputRoute
import com.example.model.AudioTrackOption
import com.example.model.BluetoothEnvironmentState
import com.example.model.EqualizerPreset
import com.example.model.HardwareCapabilities
import com.example.model.NodeConnectionState
import com.example.model.PowerProfile
import com.example.model.SpeakerNode
import com.example.model.SpeakerPlaybackSelectionMode
import com.example.model.TelemetryEvent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "PulseSyncViewModel"

sealed interface AiEqUiState {
  data object Idle : AiEqUiState
  data object Loading : AiEqUiState
  data class Success(val recommendation: SmartEqRecommendation) : AiEqUiState
  data class Error(val message: String) : AiEqUiState
}

sealed interface AiCoachUiState {
  data object Idle : AiCoachUiState
  data object Loading : AiCoachUiState
  data class Streaming(val text: String) : AiCoachUiState
  data class Success(val text: String) : AiCoachUiState
  data class Error(val message: String) : AiCoachUiState
}

data class PulseSyncUiState(
  val environmentState: BluetoothEnvironmentState = BluetoothEnvironmentState.PERMISSION_REQUIRED,
  val isScanning: Boolean = false,
  val powerProfile: PowerProfile = PowerProfile.LOW_LATENCY,
  val nodes: List<SpeakerNode> = emptyList(),
  val activeSlots: List<SpeakerNode> = emptyList(),
  val playbackCandidates: List<SpeakerNode> = emptyList(),
  val selectedPlaybackCount: Int = 0,
  val playbackSelectionMode: SpeakerPlaybackSelectionMode =
    SpeakerPlaybackSelectionMode.ALL_CONNECTED,
  val distinctBrandsCount: Int = 0,
  val averageLatencyMs: Int = 0,
  val audioRoutes: List<AudioOutputRoute> = emptyList(),
  val capabilities: HardwareCapabilities = HardwareCapabilities(),
  val telemetryEvents: List<TelemetryEvent> = emptyList(),
  val isPlaying: Boolean = false,
  val selectedTrack: AudioTrackOption = MultiSpeakerAudioEngine.BUILT_IN_TRACKS.first(),
  val builtInTracks: List<AudioTrackOption> = MultiSpeakerAudioEngine.BUILT_IN_TRACKS,
  val spectrumLevels: List<Float> = List(18) { 0.08f },
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val masterVolume: Float = 0.85f,
  val bassTrim: Float = 0.5f,
  val clarityTrim: Float = 0.55f,
  val eqPreset: EqualizerPreset = EqualizerPreset.FLAT,
  val eqBandsDb: List<Float> = EqualizerPreset.FLAT.bandsDb,
  val volumeBoostEnabled: Boolean = false,
  val volumeBoostStrength: Float = 0.35f,
  val aiEqState: AiEqUiState = AiEqUiState.Idle,
  val aiCoachState: AiCoachUiState = AiCoachUiState.Idle,
  val statusBanner: String? = null,
)

class PulseSyncViewModel(application: Application) : AndroidViewModel(application) {

  private val preferences = SyncPreferencesRepository(application)
  private val bluetoothManager = BluetoothSyncManager(application)
  private val audioEngine = MultiSpeakerAudioEngine(application)
  private val aiRepository = AcousticAiRepository()

  private val mutedAddresses = MutableStateFlow<Set<String>>(emptySet())
  private val statusBanner = MutableStateFlow<String?>(null)
  private val aiEqState = MutableStateFlow<AiEqUiState>(AiEqUiState.Idle)
  private val aiCoachState = MutableStateFlow<AiCoachUiState>(AiCoachUiState.Idle)

  private val bluetoothSnapshotFlow =
    combine(
      bluetoothManager.environmentState,
      bluetoothManager.isScanning,
      bluetoothManager.nodes,
      bluetoothManager.audioRoutes,
      bluetoothManager.capabilities,
    ) { env, scanning, nodes, routes, caps ->
      BluetoothSnapshot(env, scanning, nodes, routes, caps)
    }

  private val audioSnapshotFlow =
    combine(
      audioEngine.isPlaying,
      audioEngine.selectedTrack,
      audioEngine.spectrumLevels,
      audioEngine.positionMs,
      audioEngine.durationMs,
    ) { playing, track, spectrum, pos, dur ->
      AudioSnapshot(playing, track, spectrum, pos, dur)
    }

  private val aiSnapshotFlow =
    combine(aiEqState, aiCoachState, statusBanner) { eqState, coachState, banner ->
      Triple(eqState, coachState, banner)
    }

  val uiState: StateFlow<PulseSyncUiState> =
    combine(
        bluetoothSnapshotFlow,
        audioSnapshotFlow,
        preferences.settingsFlow,
        bluetoothManager.telemetryEvents,
        mutedAddresses,
        aiSnapshotFlow,
      ) { values ->
        val bt = values[0] as BluetoothSnapshot
        val audio = values[1] as AudioSnapshot
        val prefs = values[2] as StoredSyncSettings
        @Suppress("UNCHECKED_CAST")
        val events = values[3] as List<TelemetryEvent>
        @Suppress("UNCHECKED_CAST")
        val muted = values[4] as Set<String>
        @Suppress("UNCHECKED_CAST")
        val aiTriple = values[5] as Triple<AiEqUiState, AiCoachUiState, String?>

        bluetoothManager.setPowerProfile(prefs.powerProfile)
        audioEngine.setPowerProfile(prefs.powerProfile)
        audioEngine.setMasterVolume(prefs.masterVolume)
        audioEngine.setToneTrim(prefs.bassTrim, prefs.clarityTrim)
        audioEngine.setEqualizerBands(prefs.eqBandsDb)
        audioEngine.setVolumeBooster(prefs.volumeBoostEnabled, prefs.volumeBoostStrength)

        val mergedNodes =
          bt.nodes.map { node ->
            val isSelected =
              when (prefs.playbackSelectionMode) {
                SpeakerPlaybackSelectionMode.ALL_CONNECTED -> true
                SpeakerPlaybackSelectionMode.CUSTOM_MIX,
                SpeakerPlaybackSelectionMode.SOLO ->
                  node.address !in prefs.excludedSpeakerAddresses
              }
            node.copy(
              phaseOffsetMs = prefs.phaseOffsets[node.address] ?: node.phaseOffsetMs,
              gainPercent = prefs.nodeGains[node.address] ?: node.gainPercent,
              isMuted = node.address in muted,
              isSelectedForPlayback = isSelected,
            )
          }

        val activeSlots =
          mergedNodes
            .filter {
              it.slotIndex != null ||
                it.connectionState == NodeConnectionState.SYNC_LOCKED ||
                it.connectionState == NodeConnectionState.CONNECTING
            }
            .sortedBy { it.slotIndex ?: Int.MAX_VALUE }
            .take(BluetoothSyncManager.MAX_SIMULTANEOUS_SLOTS)

        val playbackCandidates =
          mergedNodes.filter {
            it.connectionState == NodeConnectionState.SYNC_LOCKED ||
              it.connectionState == NodeConnectionState.BONDED ||
              it.isAudioRouted
          }

        val activeSelected = playbackCandidates.filter { it.isSelectedForPlayback && !it.isMuted }
        val routeGain =
          if (playbackCandidates.isEmpty()) 1.0f
          else if (activeSelected.isEmpty()) 0.0f
          else activeSelected.maxOf { it.gainPercent }
        audioEngine.setPlaybackRouteGain(routeGain)

        val distinctBrands =
          activeSlots.map { it.brand.id }.distinct().count().let { activeCount ->
            if (activeCount > 0) activeCount
            else mergedNodes.filter { it.isAudioRouted }.map { it.brand.id }.distinct().count()
          }

        val measuredLatencies = activeSlots.map { it.gattLatencyMs }.filter { it > 0 }
        val avgLatency =
          if (measuredLatencies.isNotEmpty()) measuredLatencies.average().toInt() else 0

        PulseSyncUiState(
          environmentState = bt.env,
          isScanning = bt.scanning,
          powerProfile = prefs.powerProfile,
          nodes = mergedNodes,
          activeSlots = activeSlots,
          playbackCandidates = playbackCandidates,
          selectedPlaybackCount = activeSelected.size,
          playbackSelectionMode = prefs.playbackSelectionMode,
          distinctBrandsCount = distinctBrands,
          averageLatencyMs = avgLatency,
          audioRoutes = bt.routes,
          capabilities = bt.caps,
          telemetryEvents = events,
          isPlaying = audio.playing,
          selectedTrack = audio.track,
          spectrumLevels = audio.spectrum,
          positionMs = audio.pos,
          durationMs = audio.dur,
          masterVolume = prefs.masterVolume,
          bassTrim = prefs.bassTrim,
          clarityTrim = prefs.clarityTrim,
          eqPreset = prefs.eqPreset,
          eqBandsDb = prefs.eqBandsDb,
          volumeBoostEnabled = prefs.volumeBoostEnabled,
          volumeBoostStrength = prefs.volumeBoostStrength,
          aiEqState = aiTriple.first,
          aiCoachState = aiTriple.second,
          statusBanner = aiTriple.third,
        )
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PulseSyncUiState(),
      )

  fun requiredBluetoothPermissions(): Array<String> = bluetoothManager.requiredPermissions()

  fun refreshEnvironment() {
    bluetoothManager.refreshEnvironment()
  }

  fun setForegroundActive(active: Boolean) {
    bluetoothManager.setForegroundActive(active)
  }

  fun toggleScan() {
    bluetoothManager.toggleScan()
  }

  fun connectNode(address: String) {
    val currentConnected = uiState.value.activeSlots.size
    if (currentConnected >= BluetoothSyncManager.MAX_SIMULTANEOUS_SLOTS) {
      statusBanner.value = "Maximum 3 simultaneous brand slots active. Disconnect one first."
      return
    }
    statusBanner.value = null
    bluetoothManager.connectNode(address)
  }

  fun disconnectNode(address: String) {
    bluetoothManager.disconnectNode(address)
  }

  fun toggleOneClickPlay() {
    val nowPlaying = audioEngine.togglePlayPause()
    bluetoothManager.broadcastPlaybackSyncMarker(nowPlaying, uiState.value.selectedTrack.title)
  }

  fun selectBuiltInTrack(trackId: String) {
    viewModelScope.launch { preferences.setSelectedTrackId(trackId) }
    audioEngine.selectBuiltInTrack(trackId)
    if (uiState.value.isPlaying) {
      bluetoothManager.broadcastPlaybackSyncMarker(true, uiState.value.selectedTrack.title)
    }
  }

  fun selectLocalAudioUri(uri: Uri) {
    val name = resolveDisplayName(uri) ?: "Custom Audio Track"
    audioEngine.selectLocalAudioFile(uri, name)
    if (uiState.value.isPlaying) {
      bluetoothManager.broadcastPlaybackSyncMarker(true, name)
    }
  }

  fun seekTo(positionMs: Long) {
    audioEngine.seekTo(positionMs)
  }

  fun setMasterVolume(volume: Float) {
    val clamped = volume.coerceIn(0f, 1f)
    audioEngine.setMasterVolume(clamped)
    viewModelScope.launch { preferences.setMasterVolume(clamped) }
  }

  fun setToneTrim(bass: Float, clarity: Float) {
    audioEngine.setToneTrim(bass, clarity)
    viewModelScope.launch {
      preferences.setBassTrim(bass)
      preferences.setClarityTrim(clarity)
    }
  }

  fun selectEqualizerPreset(preset: EqualizerPreset) {
    if (preset != EqualizerPreset.CUSTOM) {
      audioEngine.setEqualizerBands(preset.bandsDb)
    }
    viewModelScope.launch { preferences.setEqualizerPreset(preset) }
  }

  fun updateEqualizerBand(bandIndex: Int, gainDb: Float) {
    val updated =
      uiState.value.eqBandsDb.toMutableList().apply {
        if (bandIndex in 0..4) set(bandIndex, gainDb.coerceIn(-12f, 12f))
      }
    audioEngine.setEqualizerBands(updated)
    viewModelScope.launch { preferences.setEqualizerBand(bandIndex, gainDb) }
  }

  fun setVolumeBoostEnabled(enabled: Boolean) {
    audioEngine.setVolumeBooster(enabled, uiState.value.volumeBoostStrength)
    viewModelScope.launch { preferences.setVolumeBoostEnabled(enabled) }
  }

  fun setVolumeBoostStrength(strength: Float) {
    val clamped = strength.coerceIn(0f, 1f)
    audioEngine.setVolumeBooster(uiState.value.volumeBoostEnabled, clamped)
    viewModelScope.launch { preferences.setVolumeBoostStrength(clamped) }
  }

  fun generateAndApplyAiEq(userPrompt: String) {
    val trimmed = userPrompt.trim().ifBlank { "Balanced multi-brand room sound" }
    val state = uiState.value
    val speakersDesc =
      if (state.playbackCandidates.isNotEmpty()) {
        state.playbackCandidates.joinToString(", ") {
          "${it.name} (${it.brand.displayName}, ${it.transport.badge})"
        }
      } else {
        state.audioRoutes.joinToString(", ") { "${it.productName} (${it.typeLabel})" }
          .ifBlank { "Device Speaker Output" }
      }

    viewModelScope.launch {
      aiEqState.value = AiEqUiState.Loading
      try {
        val rec =
          aiRepository.generateSmartEqProfile(
            userRequest = trimmed,
            connectedSpeakersSummary = speakersDesc,
            currentTrackTitle = state.selectedTrack.title,
          )
        val boostStrength = (rec.boostPercent / 100f).coerceIn(0f, 1f)
        val bassTrim = (rec.bassTrimPercent / 100f).coerceIn(0f, 1f)
        val clarityTrim = (rec.clarityTrimPercent / 100f).coerceIn(0f, 1f)

        audioEngine.setEqualizerBands(rec.bandsDb)
        audioEngine.setVolumeBooster(rec.boostEnabled, boostStrength)
        audioEngine.setToneTrim(bassTrim, clarityTrim)

        preferences.applyCustomEqProfile(
          bandsDb = rec.bandsDb,
          boostEnabled = rec.boostEnabled,
          boostStrength = boostStrength,
          bassTrim = bassTrim,
          clarityTrim = clarityTrim,
        )
        aiEqState.value = AiEqUiState.Success(rec)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "AI EQ generation timed out after fallback attempt", e)
        aiEqState.value =
          AiEqUiState.Error("Gemini EQ tuning timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "AI EQ generation failed", e)
        aiEqState.value =
          AiEqUiState.Error(e.localizedMessage ?: "Failed to generate AI EQ profile.")
      }
    }
  }

  fun askAcousticCoach(question: String) {
    val trimmed = question.trim()
    if (trimmed.isBlank()) return
    val state = uiState.value
    val hardwareSummary =
      buildString {
        append("Active slots: ${state.activeSlots.size}/3. ")
        if (state.playbackCandidates.isNotEmpty()) {
          append(
            "Speakers: " +
              state.playbackCandidates.joinToString("; ") {
                "${it.name} [${it.brand.displayName}, ${it.gattLatencyMs}ms RTT, ${it.phaseOffsetMs}ms offset]"
              }
          )
        } else {
          append("Audio routes: " + state.audioRoutes.joinToString { it.productName })
        }
        append(" Power profile: ${state.powerProfile.label}.")
      }

    viewModelScope.launch {
      aiCoachState.value = AiCoachUiState.Loading
      try {
        val fullText =
          aiRepository.streamAcousticAdvice(
            question = trimmed,
            hardwareContext = hardwareSummary,
            onPartialText = { partial ->
              aiCoachState.value = AiCoachUiState.Streaming(partial)
            },
          )
        aiCoachState.value = AiCoachUiState.Success(fullText)
      } catch (e: TimeoutCancellationException) {
        Log.e(TAG, "Acoustic coach timed out after fallback attempt", e)
        aiCoachState.value =
          AiCoachUiState.Error("Gemini Acoustic Coach timed out. Please try again.")
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "Acoustic coach failed", e)
        aiCoachState.value =
          AiCoachUiState.Error(e.localizedMessage ?: "Acoustic Coach request failed.")
      }
    }
  }

  fun setPlaybackSelectionMode(mode: SpeakerPlaybackSelectionMode) {
    val candidates = uiState.value.playbackCandidates
    viewModelScope.launch {
      preferences.setPlaybackSelectionMode(mode)
      when (mode) {
        SpeakerPlaybackSelectionMode.ALL_CONNECTED -> {
          preferences.setExcludedSpeakers(emptySet())
          bluetoothManager.logSpeakerRoutingSelection(
            candidates.map { it.name },
            mode.label,
          )
        }
        SpeakerPlaybackSelectionMode.SOLO -> {
          val first = candidates.firstOrNull()
          val excluded =
            if (first != null) {
              candidates.filter { it.address != first.address }.map { it.address }.toSet()
            } else {
              emptySet()
            }
          preferences.setExcludedSpeakers(excluded)
          bluetoothManager.logSpeakerRoutingSelection(
            listOfNotNull(first?.name),
            mode.label,
          )
        }
        SpeakerPlaybackSelectionMode.CUSTOM_MIX -> {
          val active = candidates.filter { it.isSelectedForPlayback }.map { it.name }
          bluetoothManager.logSpeakerRoutingSelection(active, mode.label)
        }
      }
    }
  }

  fun toggleSpeakerForPlayback(address: String) {
    val candidates = uiState.value.playbackCandidates
    val currentlyExcluded =
      candidates.filter { !it.isSelectedForPlayback }.map { it.address }.toMutableSet()
    if (address in currentlyExcluded) {
      currentlyExcluded.remove(address)
    } else {
      currentlyExcluded.add(address)
    }
    val nextActive = candidates.filter { it.address !in currentlyExcluded }.map { it.name }
    val nextMode =
      if (currentlyExcluded.isEmpty()) SpeakerPlaybackSelectionMode.ALL_CONNECTED
      else if (nextActive.size == 1 && candidates.size > 1) SpeakerPlaybackSelectionMode.SOLO
      else SpeakerPlaybackSelectionMode.CUSTOM_MIX

    viewModelScope.launch {
      preferences.setPlaybackSelectionMode(nextMode)
      preferences.setExcludedSpeakers(currentlyExcluded)
      bluetoothManager.logSpeakerRoutingSelection(nextActive, nextMode.label)
    }
  }

  fun soloSpeakerForPlayback(address: String) {
    val candidates = uiState.value.playbackCandidates
    val excluded = candidates.filter { it.address != address }.map { it.address }.toSet()
    val targetName = candidates.firstOrNull { it.address == address }?.name
    viewModelScope.launch {
      preferences.setPlaybackSelectionMode(SpeakerPlaybackSelectionMode.SOLO)
      preferences.setExcludedSpeakers(excluded)
      bluetoothManager.logSpeakerRoutingSelection(listOfNotNull(targetName), "Solo")
    }
  }

  fun selectAllSpeakersForPlayback() {
    setPlaybackSelectionMode(SpeakerPlaybackSelectionMode.ALL_CONNECTED)
  }

  fun setPowerProfile(profile: PowerProfile) {
    bluetoothManager.setPowerProfile(profile)
    audioEngine.setPowerProfile(profile)
    viewModelScope.launch { preferences.setPowerProfile(profile) }
  }

  fun updateNodePhaseOffset(address: String, offsetMs: Int) {
    viewModelScope.launch { preferences.setNodePhaseOffset(address, offsetMs) }
  }

  fun updateNodeGain(address: String, gain: Float) {
    viewModelScope.launch { preferences.setNodeGain(address, gain) }
  }

  fun toggleNodeMute(address: String) {
    val current = mutedAddresses.value
    mutedAddresses.value = if (address in current) current - address else current + address
  }

  fun autoAlignConnectedNodes() {
    val targets =
      uiState.value.activeSlots.ifEmpty {
        uiState.value.nodes.filter { it.isAudioRouted }
      }
    if (targets.isEmpty()) {
      statusBanner.value = "Connect or route at least 1 speaker to run phase alignment."
      return
    }
    val maxLatency = targets.maxOf { it.gattLatencyMs.coerceAtLeast(8) }
    viewModelScope.launch {
      targets.forEach { node ->
        val nodeLatency = node.gattLatencyMs.coerceAtLeast(8)
        val compensated = (maxLatency - nodeLatency).coerceIn(-50, 50)
        preferences.setNodePhaseOffset(node.address, compensated)
      }
      statusBanner.value =
        "Aligned ${targets.size} node(s) across ${targets.map { it.brand.displayName }.distinct().size} brand(s)."
    }
    audioEngine.playSyncCalibrationPulse()
  }

  fun playSyncPulse() {
    audioEngine.playSyncCalibrationPulse()
    bluetoothManager.broadcastPlaybackSyncMarker(true, "Acoustic Sync Pulse")
  }

  fun dismissBanner() {
    statusBanner.value = null
  }

  fun applyCloudEqPreset(
    name: String,
    bandsDb: List<Double>,
    boostEnabled: Boolean,
    boostStrength: Double,
    bassTrim: Double,
    clarityTrim: Double,
  ) {
    val floatBands = List(5) { idx -> (bandsDb.getOrElse(idx) { 0.0 }).toFloat().coerceIn(-12f, 12f) }
    val safeBoost = boostStrength.toFloat().coerceIn(0f, 1f)
    val safeBass = bassTrim.toFloat().coerceIn(0f, 1f)
    val safeClarity = clarityTrim.toFloat().coerceIn(0f, 1f)

    audioEngine.setEqualizerBands(floatBands)
    audioEngine.setVolumeBooster(boostEnabled, safeBoost)
    audioEngine.setToneTrim(safeBass, safeClarity)
    viewModelScope.launch {
      preferences.applyCustomEqProfile(
        bandsDb = floatBands,
        boostEnabled = boostEnabled,
        boostStrength = safeBoost,
        bassTrim = safeBass,
        clarityTrim = safeClarity,
      )
      statusBanner.value = "Applied cloud EQ preset \"$name\"."
    }
  }

  fun applyCloudSpeakerProfile(
    speakerAddress: String,
    speakerName: String,
    phaseOffsetMs: Long,
    gainPercent: Double,
  ) {
    val safeOffset = phaseOffsetMs.toInt().coerceIn(-50, 50)
    val safeGain = gainPercent.toFloat().coerceIn(0f, 1f)
    viewModelScope.launch {
      preferences.setNodePhaseOffset(speakerAddress, safeOffset)
      preferences.setNodeGain(speakerAddress, safeGain)
      statusBanner.value = "Applied cloud calibration for $speakerName (${safeOffset}ms)."
    }
  }

  private fun resolveDisplayName(uri: Uri): String? {
    val cr = getApplication<Application>().contentResolver
    return try {
      cr.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
      }
    } catch (_: Throwable) {
      null
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioEngine.release()
    bluetoothManager.release()
  }

  private data class BluetoothSnapshot(
    val env: BluetoothEnvironmentState,
    val scanning: Boolean,
    val nodes: List<SpeakerNode>,
    val routes: List<AudioOutputRoute>,
    val caps: HardwareCapabilities,
  )

  private data class AudioSnapshot(
    val playing: Boolean,
    val track: AudioTrackOption,
    val spectrum: List<Float>,
    val pos: Long,
    val dur: Long,
  )
}
