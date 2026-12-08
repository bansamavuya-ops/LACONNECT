package com.example.model

import android.net.Uri
import androidx.compose.ui.graphics.Color

enum class PowerProfile(
  val label: String,
  val gattIntervalMs: Long,
  val scanDurationMs: Long,
  val description: String,
) {
  LOW_LATENCY(
    label = "Low-Latency",
    gattIntervalMs = 1500L,
    scanDurationMs = 12_000L,
    description = "High-priority BLE intervals (7.5–15ms) & low-latency PCM audio buffer",
  ),
  BATTERY_SAVER(
    label = "Eco Sync",
    gattIntervalMs = 5000L,
    scanDurationMs = 8_000L,
    description = "Balanced BLE duty cycle & extended sleep windows for all-day playback",
  ),
}

enum class BluetoothEnvironmentState {
  UNSUPPORTED,
  PERMISSION_REQUIRED,
  DISABLED,
  READY,
}

enum class HardwareTransport(val badge: String) {
  LE_AUDIO("LE Audio"),
  CLASSIC_A2DP("A2DP Audio"),
  BLE_GATT("BLE GATT"),
  DUAL_MODE("Dual-Mode"),
}

enum class NodeConnectionState {
  DISCOVERED,
  BONDED,
  CONNECTING,
  SYNC_LOCKED,
  DISCONNECTED,
  ERROR,
}

enum class SpeakerPlaybackSelectionMode(val label: String) {
  ALL_CONNECTED("All Speakers"),
  CUSTOM_MIX("Custom Mix"),
  SOLO("Solo"),
}

enum class EqualizerPreset(
  val label: String,
  val bandsDb: List<Float>,
) {
  FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f)),
  BASS_BOOST("Bass Boost", listOf(7.5f, 4.5f, 0f, 1.5f, 2.5f)),
  VOCAL_STUDIO("Vocal", listOf(-2f, 1f, 5.5f, 4.5f, 1.5f)),
  CLUB_PULSE("Club", listOf(6.5f, 3.5f, -1f, 3.5f, 5.5f)),
  ACOUSTIC("Acoustic", listOf(3.5f, 2f, 1.5f, 3.5f, 4f)),
  CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f)),
}

data class SpeakerBrand(
  val id: String,
  val displayName: String,
  val accentColor: Color,
  val chipFamily: String,
)

data class SpeakerNode(
  val address: String,
  val name: String,
  val brand: SpeakerBrand,
  val transport: HardwareTransport,
  val rssiDbm: Int,
  val batteryPercent: Int? = null,
  val gattLatencyMs: Int = 0,
  val phaseOffsetMs: Int = 0,
  val gainPercent: Float = 1.0f,
  val isMuted: Boolean = false,
  val isSelectedForPlayback: Boolean = true,
  val connectionState: NodeConnectionState = NodeConnectionState.DISCOVERED,
  val slotIndex: Int? = null,
  val manufacturerName: String? = null,
  val discoveredServicesCount: Int = 0,
  val isAudioRouted: Boolean = false,
  val lastSyncTimestampMs: Long = 0L,
  val statusDetail: String = "",
)

data class AudioOutputRoute(
  val id: Int,
  val productName: String,
  val typeLabel: String,
  val isBluetooth: Boolean,
  val isLeAudio: Boolean,
  val sampleRates: List<Int>,
  val channelCounts: List<Int>,
)

data class AudioTrackOption(
  val id: String,
  val title: String,
  val subtitle: String,
  val bpm: Int,
  val isLocalFile: Boolean = false,
  val localUri: Uri? = null,
  val durationMs: Long = 0L,
)

data class TelemetryEvent(
  val id: Long,
  val timestampLabel: String,
  val tag: String,
  val message: String,
  val isWarning: Boolean = false,
)

data class HardwareCapabilities(
  val hasClassicBluetooth: Boolean = false,
  val hasBle: Boolean = false,
  val isLeAudioSupported: Boolean = false,
  val isLeAudioBroadcastSupported: Boolean = false,
  val audioOutputBufferFrames: Int = 0,
  val audioSampleRateHz: Int = 48_000,
)
