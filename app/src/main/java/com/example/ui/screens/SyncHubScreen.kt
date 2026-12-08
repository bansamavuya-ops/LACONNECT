package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BluetoothEnvironmentState
import com.example.model.PowerProfile
import com.example.ui.PulseSyncUiState
import com.example.ui.components.MultiBrandSlotStrip
import com.example.ui.components.OneClickMusicDeck
import com.example.ui.components.PulseTopStatusBar
import com.example.ui.components.SpeakerNodeCard
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseAmberDim
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.StudioObsidian

@Composable
fun SyncHubScreen(
  uiState: PulseSyncUiState,
  isCloudSignedIn: Boolean,
  userDisplayName: String,
  onRequestGoogleSignIn: () -> Unit,
  onSignOut: () -> Unit,
  onTogglePowerProfile: () -> Unit,
  onTogglePlay: () -> Unit,
  onSelectBuiltInTrack: (String) -> Unit,
  onPickAudioFile: () -> Unit,
  onVolumeChange: (Float) -> Unit,
  onSeekTo: (Long) -> Unit,
  onToggleScan: () -> Unit,
  onRequestBluetoothPermissions: () -> Unit,
  onRequestEnableBluetooth: () -> Unit,
  onOpenSystemBluetoothSettings: () -> Unit,
  onConnectNode: (String) -> Unit,
  onDisconnectNode: (String) -> Unit,
  onDismissBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BoxWithConstraints(modifier = modifier.fillMaxSize()) {
    val isWideScreen = maxWidth >= 720.dp

    if (isWideScreen) {
      Row(
        modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
      ) {
        // Left Studio Console Column
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(16.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          item {
            PulseTopStatusBar(
              activeSlotCount = uiState.activeSlots.size,
              distinctBrandsCount = uiState.distinctBrandsCount,
              averageLatencyMs = uiState.averageLatencyMs,
              powerProfile = uiState.powerProfile,
              isCloudSignedIn = isCloudSignedIn,
              userDisplayName = userDisplayName,
              onTogglePowerProfile = onTogglePowerProfile,
              onRequestGoogleSignIn = onRequestGoogleSignIn,
              onSignOut = onSignOut,
            )
          }
          item {
            OneClickMusicDeck(
              isPlaying = uiState.isPlaying,
              selectedTrack = uiState.selectedTrack,
              builtInTracks = uiState.builtInTracks,
              spectrumLevels = uiState.spectrumLevels,
              positionMs = uiState.positionMs,
              durationMs = uiState.durationMs,
              masterVolume = uiState.masterVolume,
              audioRoutes = uiState.audioRoutes,
              activeSlotCount = uiState.activeSlots.size,
              selectedPlaybackCount = uiState.selectedPlaybackCount,
              totalPlaybackCandidates = uiState.playbackCandidates.size,
              volumeBoostEnabled = uiState.volumeBoostEnabled,
              volumeBoostStrength = uiState.volumeBoostStrength,
              eqPresetLabel = uiState.eqPreset.label,
              onTogglePlay = onTogglePlay,
              onSelectBuiltInTrack = onSelectBuiltInTrack,
              onPickAudioFile = onPickAudioFile,
              onVolumeChange = onVolumeChange,
              onSeekTo = onSeekTo,
            )
          }
          item {
            MultiBrandSlotStrip(
              activeSlots = uiState.activeSlots,
              onDisconnectNode = onDisconnectNode,
            )
          }
        }

        // Right Hardware Discovery Column
        LazyColumn(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(12.dp),
          contentPadding = PaddingValues(bottom = 24.dp),
        ) {
          item {
            HardwareDiscoveryHeader(
              uiState = uiState,
              onToggleScan = onToggleScan,
              onRequestBluetoothPermissions = onRequestBluetoothPermissions,
              onRequestEnableBluetooth = onRequestEnableBluetooth,
              onOpenSystemBluetoothSettings = onOpenSystemBluetoothSettings,
              onDismissBanner = onDismissBanner,
            )
          }
          if (uiState.nodes.isEmpty()) {
            item { EmptyNodesCard() }
          } else {
            items(uiState.nodes, key = { it.address }) { node ->
              SpeakerNodeCard(
                node = node,
                onConnect = { onConnectNode(node.address) },
                onDisconnect = { onDisconnectNode(node.address) },
              )
            }
          }
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        item {
          PulseTopStatusBar(
            activeSlotCount = uiState.activeSlots.size,
            distinctBrandsCount = uiState.distinctBrandsCount,
            averageLatencyMs = uiState.averageLatencyMs,
            powerProfile = uiState.powerProfile,
            isCloudSignedIn = isCloudSignedIn,
            userDisplayName = userDisplayName,
            onTogglePowerProfile = onTogglePowerProfile,
            onRequestGoogleSignIn = onRequestGoogleSignIn,
            onSignOut = onSignOut,
          )
        }

        item {
          OneClickMusicDeck(
            isPlaying = uiState.isPlaying,
            selectedTrack = uiState.selectedTrack,
            builtInTracks = uiState.builtInTracks,
            spectrumLevels = uiState.spectrumLevels,
            positionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            masterVolume = uiState.masterVolume,
            audioRoutes = uiState.audioRoutes,
            activeSlotCount = uiState.activeSlots.size,
            selectedPlaybackCount = uiState.selectedPlaybackCount,
            totalPlaybackCandidates = uiState.playbackCandidates.size,
            volumeBoostEnabled = uiState.volumeBoostEnabled,
            volumeBoostStrength = uiState.volumeBoostStrength,
            eqPresetLabel = uiState.eqPreset.label,
            onTogglePlay = onTogglePlay,
            onSelectBuiltInTrack = onSelectBuiltInTrack,
            onPickAudioFile = onPickAudioFile,
            onVolumeChange = onVolumeChange,
            onSeekTo = onSeekTo,
          )
        }

        item {
          MultiBrandSlotStrip(
            activeSlots = uiState.activeSlots,
            onDisconnectNode = onDisconnectNode,
          )
        }

        item {
          HardwareDiscoveryHeader(
            uiState = uiState,
            onToggleScan = onToggleScan,
            onRequestBluetoothPermissions = onRequestBluetoothPermissions,
            onRequestEnableBluetooth = onRequestEnableBluetooth,
            onOpenSystemBluetoothSettings = onOpenSystemBluetoothSettings,
            onDismissBanner = onDismissBanner,
          )
        }

        if (uiState.nodes.isEmpty()) {
          item { EmptyNodesCard() }
        } else {
          items(uiState.nodes, key = { it.address }) { node ->
            SpeakerNodeCard(
              node = node,
              onConnect = { onConnectNode(node.address) },
              onDisconnect = { onDisconnectNode(node.address) },
            )
          }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
      }
    }
  }
}

@Composable
private fun HardwareDiscoveryHeader(
  uiState: PulseSyncUiState,
  onToggleScan: () -> Unit,
  onRequestBluetoothPermissions: () -> Unit,
  onRequestEnableBluetooth: () -> Unit,
  onOpenSystemBluetoothSettings: () -> Unit,
  onDismissBanner: () -> Unit,
) {
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    AnimatedVisibility(visible = uiState.statusBanner != null) {
      uiState.statusBanner?.let { bannerText ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = PulseAmberDim,
          border = BorderStroke(1.dp, PulseAmber.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = bannerText,
              style = MaterialTheme.typography.bodyMedium,
              color = PulseAmber,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = onDismissBanner,
              modifier = Modifier.minimumInteractiveComponentSize(),
            ) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = "Dismiss banner",
                tint = PulseAmber,
              )
            }
          }
        }
      }
    }

    when (uiState.environmentState) {
      BluetoothEnvironmentState.PERMISSION_REQUIRED -> {
        EnvironmentActionCard(
          icon = Icons.Rounded.Security,
          accent = AcousticCyan,
          title = stringResource(R.string.permission_rationale_title),
          body = stringResource(R.string.permission_rationale_body),
          actionLabel = stringResource(R.string.grant_bluetooth_permission),
          testTag = "grant_bluetooth_button",
          onAction = onRequestBluetoothPermissions,
        )
      }
      BluetoothEnvironmentState.DISABLED -> {
        EnvironmentActionCard(
          icon = Icons.Rounded.BluetoothDisabled,
          accent = PulseAmber,
          title = stringResource(R.string.bluetooth_off_title),
          body = stringResource(R.string.bluetooth_off_body),
          actionLabel = stringResource(R.string.turn_on_bluetooth),
          testTag = "turn_on_bluetooth_button",
          onAction = onRequestEnableBluetooth,
        )
      }
      BluetoothEnvironmentState.UNSUPPORTED -> {
        EnvironmentActionCard(
          icon = Icons.Rounded.BluetoothDisabled,
          accent = SignalCoral,
          title = stringResource(R.string.bluetooth_unavailable_title),
          body = stringResource(R.string.bluetooth_unavailable_body),
          actionLabel = stringResource(R.string.open_bluetooth_settings),
          testTag = "system_bluetooth_button",
          onAction = onOpenSystemBluetoothSettings,
        )
      }
      BluetoothEnvironmentState.READY -> {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Button(
            onClick = onToggleScan,
            modifier =
              Modifier.weight(1f).minimumInteractiveComponentSize().testTag("scan_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (uiState.isScanning) PulseAmber else AcousticCyan,
                contentColor = StudioObsidian,
              ),
          ) {
            if (uiState.isScanning) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = StudioObsidian,
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = stringResource(R.string.stop_scan),
                style = MaterialTheme.typography.labelLarge,
              )
            } else {
              Icon(
                imageVector = Icons.Rounded.Radar,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stringResource(R.string.scan_devices),
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }

          OutlinedButton(
            onClick = onOpenSystemBluetoothSettings,
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("system_bluetooth_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, SlateBorder),
          ) {
            Icon(
              imageVector = Icons.Rounded.SettingsBluetooth,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Pair",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Nearby & Paired Hardware (${uiState.nodes.size})",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text =
          if (uiState.powerProfile == PowerProfile.LOW_LATENCY) "High-Speed GATT"
          else "Eco Duty Cycle",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun EnvironmentActionCard(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: androidx.compose.ui.graphics.Color,
  title: String,
  body: String,
  actionLabel: String,
  testTag: String,
  onAction: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(22.dp),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = body,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(12.dp))
      Button(
        onClick = onAction,
        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = StudioObsidian),
      ) {
        Text(text = actionLabel, style = MaterialTheme.typography.labelLarge)
      }
    }
  }
}

@Composable
private fun EmptyNodesCard() {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
    border = BorderStroke(1.dp, SlateBorder),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(18.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Image(
        painter = painterResource(id = R.drawable.img_speaker_radar_1796689491190),
        contentDescription = "Multi-brand wireless speaker constellation",
        contentScale = ContentScale.Crop,
        modifier =
          Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(14.dp)),
      )
      Spacer(modifier = Modifier.height(14.dp))
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = Icons.Rounded.BluetoothSearching,
          contentDescription = null,
          tint = AcousticCyan,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.empty_devices_title),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = stringResource(R.string.empty_devices_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}
