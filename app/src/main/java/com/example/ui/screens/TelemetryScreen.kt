package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.PulseSyncUiState
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.SyncEmerald

@Composable
fun TelemetryScreen(
  uiState: PulseSyncUiState,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
        Text(
          text = "Hardware & Sync Telemetry",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Live radio capabilities, AudioManager routes & GATT timing frames",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Hardware & Battery Efficiency Matrix
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, SlateBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Memory,
              contentDescription = null,
              tint = AcousticCyan,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Radio & Audio Hardware Profile",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          TelemetryMetricRow(
            label = "Bluetooth Low Energy (BLE)",
            value = if (uiState.capabilities.hasBle) "Supported" else "Unavailable",
            isPositive = uiState.capabilities.hasBle,
          )
          TelemetryMetricRow(
            label = "LE Audio / Auracast Broadcast",
            value =
              when {
                uiState.capabilities.isLeAudioBroadcastSupported -> "Broadcast + Unicast"
                uiState.capabilities.isLeAudioSupported -> "LE Unicast Ready"
                else -> "Classic A2DP + BLE GATT"
              },
            isPositive = uiState.capabilities.isLeAudioSupported,
          )
          TelemetryMetricRow(
            label = "Native DSP Output Pipeline",
            value =
              "${uiState.capabilities.audioSampleRateHz} Hz • ${uiState.capabilities.audioOutputBufferFrames} frames",
            isPositive = true,
          )
          TelemetryMetricRow(
            label = "Power & Duty Cycle",
            value =
              "${uiState.powerProfile.label} (${uiState.powerProfile.gattIntervalMs}ms poll)",
            isPositive = true,
          )
        }
      }
    }

    // Active Audio Output Routes
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, SlateBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.SpeakerGroup,
              contentDescription = null,
              tint = PulseAmber,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Active AudioManager Output Sinks (${uiState.audioRoutes.size})",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          if (uiState.audioRoutes.isEmpty()) {
            Text(
              text = "No active audio output devices reported.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            uiState.audioRoutes.forEach { route ->
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateElevated,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.padding(12.dp),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = route.productName,
                      style = MaterialTheme.typography.labelLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                      text = route.typeLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = if (route.isBluetooth) AcousticCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  val rateText =
                    route.sampleRates.maxOrNull()?.let { "${it / 1000} kHz" } ?: "Auto"
                  Text(
                    text = rateText,
                    style = MonoTelemetryStyle,
                    color = SyncEmerald,
                  )
                }
              }
            }
          }
        }
      }
    }

    // Battery Efficiency Notes + Event Stream
    item {
      Row(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Router,
            contentDescription = null,
            tint = AcousticCyan,
            modifier = Modifier.size(18.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Real-Time GATT & Audio Event Log",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
        }
        Icon(
          imageVector = Icons.Rounded.BatteryChargingFull,
          contentDescription = "Battery-efficient polling active",
          tint = SyncEmerald,
          modifier = Modifier.size(18.dp),
        )
      }
    }

    if (uiState.telemetryEvents.isEmpty()) {
      item {
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
          shape = RoundedCornerShape(14.dp),
          color = CarbonSurface,
          border = BorderStroke(1.dp, SlateBorder),
        ) {
          Text(
            text = "Events appear here as BLE scans, GATT links, and synced playbacks occur.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      }
    } else {
      items(uiState.telemetryEvents, key = { it.id }) { event ->
        Surface(
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
          shape = RoundedCornerShape(12.dp),
          color = CarbonSurface,
          border =
            BorderStroke(
              1.dp,
              if (event.isWarning) SignalCoral.copy(alpha = 0.45f) else SlateBorder,
            ),
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = event.tag,
                style = MaterialTheme.typography.labelSmall,
                color = if (event.isWarning) SignalCoral else AcousticCyan,
              )
              Text(
                text = event.timestampLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
              text = event.message,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun TelemetryMetricRow(
  label: String,
  value: String,
  isPositive: Boolean,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(1f),
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = value,
      style = MonoTelemetryStyle,
      color = if (isPositive) SyncEmerald else PulseAmber,
    )
  }
}
