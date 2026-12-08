package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SpeakerCalibrationProfile
import com.example.model.SpeakerNode
import com.example.model.SpeakerPlaybackSelectionMode
import com.example.ui.CloudResourceState
import com.example.ui.PulseSyncUiState
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.AcousticCyanDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseAmberDim
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.SyncEmeraldDim

@Composable
fun SpeakersSelectionScreen(
  uiState: PulseSyncUiState,
  isCloudSignedIn: Boolean,
  cloudSpeakerProfilesState: CloudResourceState<List<SpeakerCalibrationProfile>>,
  isCloudSaving: Boolean,
  cloudActionMessage: String?,
  onSelectMode: (SpeakerPlaybackSelectionMode) -> Unit,
  onToggleSpeakerPlayback: (String) -> Unit,
  onSoloSpeaker: (String) -> Unit,
  onSelectAllSpeakers: () -> Unit,
  onPhaseOffsetChange: (String, Int) -> Unit,
  onNodeGainChange: (String, Float) -> Unit,
  onToggleNodeMute: (String) -> Unit,
  onOpenSystemBluetooth: () -> Unit,
  onRequestGoogleSignIn: () -> Unit,
  onSyncAllSpeakersToCloud: () -> Unit,
  onApplyCloudSpeakerProfile: (SpeakerCalibrationProfile) -> Unit,
  onDeleteCloudSpeakerProfile: (String) -> Unit,
  onDismissCloudMessage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val candidates = uiState.playbackCandidates

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
        Text(
          text = "Speaker Playback Routing",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "Choose which connected or paired speakers play audio right now",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Mode Switcher & Live Routing Summary Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.4f)),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.SpeakerGroup,
                contentDescription = null,
                tint = AcousticCyan,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Active Output Mode",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Surface(
              shape = RoundedCornerShape(50),
              color =
                if (uiState.selectedPlaybackCount > 0) SyncEmeraldDim else PulseAmberDim,
            ) {
              Text(
                text =
                  if (candidates.isEmpty()) "System Output"
                  else "${uiState.selectedPlaybackCount}/${candidates.size} Playing",
                style = MonoTelemetryStyle,
                color =
                  if (uiState.selectedPlaybackCount > 0) SyncEmerald else PulseAmber,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          // 3-way Routing Mode Selector
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SpeakerPlaybackSelectionMode.entries.forEach { mode ->
              val selected = uiState.playbackSelectionMode == mode
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) AcousticCyanDim else SlateElevated,
                border =
                  BorderStroke(
                    1.dp,
                    if (selected) AcousticCyan else SlateBorder,
                  ),
                modifier =
                  Modifier.weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectMode(mode) }
                    .testTag("speaker_mode_${mode.name}"),
              ) {
                Box(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge,
                    color =
                      if (selected) AcousticCyan
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          val activeNames =
            candidates
              .filter { it.isSelectedForPlayback && !it.isMuted }
              .map { it.name }

          Text(
            text =
              when {
                candidates.isEmpty() ->
                  "No Bluetooth speakers linked yet. Music plays on your active system speaker route."
                activeNames.isEmpty() ->
                  "All connected speakers are toggled off. Enable at least one speaker below to hear audio."
                else -> "Currently routed to: ${activeNames.joinToString(" • ")}"
              },
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (candidates.isNotEmpty() && activeNames.isEmpty()) PulseAmber
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    if (candidates.isEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = CarbonSurface),
          border = BorderStroke(1.dp, SlateBorder),
        ) {
          Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.BluetoothAudio,
                contentDescription = null,
                tint = AcousticCyan,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Connect Speakers to Choose Playback Targets",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
              text =
                "Once you sync or pair 2–3 speaker brands on Sync Hub or System Bluetooth, each speaker appears here with individual Play/Mute switches, Solo mode, and delay tuning.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
              onClick = onOpenSystemBluetooth,
              modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize(),
              shape = RoundedCornerShape(12.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = AcousticCyan,
                  contentColor = StudioObsidian,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.SettingsBluetooth,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Open System Bluetooth Pairing",
                style = MaterialTheme.typography.labelLarge,
              )
            }
          }
        }
      }
    } else {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Connected & Paired Speakers (${candidates.size})",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          OutlinedButton(
            onClick = onSelectAllSpeakers,
            modifier = Modifier.minimumInteractiveComponentSize(),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.5f)),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckCircle,
              contentDescription = null,
              tint = AcousticCyan,
              modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Play All",
              style = MaterialTheme.typography.labelLarge,
              color = AcousticCyan,
            )
          }
        }
      }

      items(candidates, key = { it.address }) { node ->
        SpeakerRoutingCard(
          node = node,
          isPlaying = uiState.isPlaying,
          onTogglePlayback = { onToggleSpeakerPlayback(node.address) },
          onSolo = { onSoloSpeaker(node.address) },
          onPhaseOffsetChange = { offset -> onPhaseOffsetChange(node.address, offset) },
          onGainChange = { gain -> onNodeGainChange(node.address, gain) },
          onToggleMute = { onToggleNodeMute(node.address) },
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        )
      }
    }

    // Active AudioManager Routes card
    if (uiState.audioRoutes.isNotEmpty()) {
      item {
        Card(
          modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
          shape = RoundedCornerShape(18.dp),
          colors = CardDefaults.cardColors(containerColor = CarbonSurface),
          border = BorderStroke(1.dp, SlateBorder),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "System Audio Routes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              OutlinedButton(
                onClick = onOpenSystemBluetooth,
                modifier = Modifier.minimumInteractiveComponentSize(),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, SlateBorder),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
              ) {
                Text(
                  text = "Switch BT Output",
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }

            uiState.audioRoutes.forEach { route ->
              Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Box(
                    modifier =
                      Modifier.size(8.dp)
                        .clip(CircleShape)
                        .background(if (route.isBluetooth) AcousticCyan else SyncEmerald)
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(
                    text = route.productName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
                Text(
                  text = route.typeLabel,
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }

    // Cloud Speaker Calibrations Card
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border =
          BorderStroke(
            1.dp,
            if (isCloudSignedIn) SyncEmerald.copy(alpha = 0.45f)
            else PulseAmber.copy(alpha = 0.45f),
          ),
      ) {
        Column(
          modifier = Modifier.padding(16.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector =
                  if (isCloudSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = if (isCloudSignedIn) SyncEmerald else PulseAmber,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text =
                  if (isCloudSignedIn) "Cloud Speaker Calibrations"
                  else "Local Calibrations (Offline Mode)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
            if (isCloudSignedIn && isCloudSaving) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = SyncEmerald,
                strokeWidth = 2.dp,
              )
            }
          }

          if (!isCloudSignedIn) {
            Text(
              text = "Per-speaker delays and volume trims are saved locally on this device. Sign in with Google anytime to back up and sync across devices.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = onRequestGoogleSignIn,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("speakers_sign_in_button"),
              shape = RoundedCornerShape(12.dp),
              border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.6f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.AccountCircle,
                contentDescription = null,
                tint = AcousticCyan,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Sign in with Google to Sync",
                style = MaterialTheme.typography.labelLarge,
                color = AcousticCyan,
              )
            }
          } else {
          Text(
            text = "Back up per-speaker phase delays and volume trims to your Google account for instant multi-device recall.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )

          Button(
            onClick = onSyncAllSpeakersToCloud,
            enabled = !isCloudSaving && candidates.isNotEmpty(),
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("sync_speakers_cloud_button"),
            shape = RoundedCornerShape(12.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = SyncEmerald,
                contentColor = StudioObsidian,
              ),
          ) {
            Icon(
              imageVector = Icons.Rounded.CloudUpload,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Back Up Connected Calibrations (${candidates.size})",
              style = MaterialTheme.typography.labelLarge,
            )
          }

          if (cloudActionMessage != null) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = SyncEmeraldDim,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = cloudActionMessage,
                  style = MaterialTheme.typography.bodyMedium,
                  color = SyncEmerald,
                  modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                  onClick = onDismissCloudMessage,
                  modifier = Modifier.minimumInteractiveComponentSize(),
                  contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                  border = BorderStroke(1.dp, SyncEmerald.copy(alpha = 0.4f)),
                ) {
                  Text("OK", style = MaterialTheme.typography.labelSmall, color = SyncEmerald)
                }
              }
            }
          }

          when (cloudSpeakerProfilesState) {
            CloudResourceState.Loading -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  color = AcousticCyan,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Loading saved speaker profiles…",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            is CloudResourceState.Error -> {
              Text(
                text = cloudSpeakerProfilesState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = SignalCoral,
              )
            }
            is CloudResourceState.Success -> {
              val saved = cloudSpeakerProfilesState.data
              if (saved.isEmpty()) {
                Text(
                  text = "No speaker calibrations backed up yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                saved.forEach { profile ->
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SlateElevated,
                    border = BorderStroke(1.dp, SlateBorder),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      Column(modifier = Modifier.weight(1f)) {
                        Text(
                          text = profile.speakerName,
                          style = MaterialTheme.typography.titleMedium,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        val offsetLabel =
                          if (profile.phaseOffsetMs >= 0) "+${profile.phaseOffsetMs}ms"
                          else "${profile.phaseOffsetMs}ms"
                        Text(
                          text = "${profile.brandName} • $offsetLabel • ${(profile.gainPercent * 100).toInt()}%",
                          style = MonoTelemetryStyle,
                          color = AcousticCyan,
                        )
                      }
                      OutlinedButton(
                        onClick = { onApplyCloudSpeakerProfile(profile) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text("Apply", style = MaterialTheme.typography.labelLarge, color = AcousticCyan)
                      }
                      IconButton(
                        onClick = { onDeleteCloudSpeakerProfile(profile.id) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete ${profile.speakerName}",
                          tint = SignalCoral,
                        )
                      }
                    }
                  }
                }
              }
            }
          }
          }
        }
      }
    }
  }
}

@Composable
private fun SpeakerRoutingCard(
  node: SpeakerNode,
  isPlaying: Boolean,
  onTogglePlayback: () -> Unit,
  onSolo: () -> Unit,
  onPhaseOffsetChange: (Int) -> Unit,
  onGainChange: (Float) -> Unit,
  onToggleMute: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val activeForPlay = node.isSelectedForPlayback && !node.isMuted
  val borderColor =
    if (activeForPlay) node.brand.accentColor.copy(alpha = 0.7f) else SlateBorder

  Card(
    modifier = modifier,
    shape = RoundedCornerShape(20.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = if (activeForPlay) SlateElevated else CarbonSurface
      ),
    border = BorderStroke(1.dp, borderColor),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
              modifier =
                Modifier.size(10.dp)
                  .clip(CircleShape)
                  .background(
                    if (activeForPlay) node.brand.accentColor else SlateBorder
                  )
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = node.name,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text =
              "${node.brand.displayName} • ${node.transport.badge} • " +
                if (activeForPlay && isPlaying) "PLAYING NOW"
                else if (activeForPlay) "SELECTED FOR PLAYBACK"
                else "STANDBY",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (activeForPlay) node.brand.accentColor
              else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Switch(
          checked = node.isSelectedForPlayback,
          onCheckedChange = { onTogglePlayback() },
          modifier = Modifier.testTag("speaker_play_switch_${node.address}"),
          colors =
            SwitchDefaults.colors(
              checkedThumbColor = StudioObsidian,
              checkedTrackColor = node.brand.accentColor,
              uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
              uncheckedTrackColor = SlateBorder,
            ),
        )
      }

      Spacer(modifier = Modifier.height(10.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = onSolo,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("speaker_solo_${node.address}"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, PulseAmber.copy(alpha = 0.6f)),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Headphones,
            contentDescription = null,
            tint = PulseAmber,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = "Solo This Speaker",
            style = MaterialTheme.typography.labelLarge,
            color = PulseAmber,
          )
        }

        Spacer(modifier = Modifier.weight(1f))

        FilledTonalIconButton(
          onClick = onToggleMute,
          modifier = Modifier.minimumInteractiveComponentSize(),
          colors =
            IconButtonDefaults.filledTonalIconButtonColors(
              containerColor =
                if (node.isMuted) SignalCoral.copy(alpha = 0.2f) else CarbonSurface,
              contentColor = if (node.isMuted) SignalCoral else AcousticCyan,
            ),
        ) {
          Icon(
            imageVector =
              if (node.isMuted) Icons.AutoMirrored.Rounded.VolumeOff
              else Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = if (node.isMuted) "Unmute speaker" else "Mute speaker",
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Gain & Phase Offset Quick Controls
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Speaker Level",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = if (node.isMuted) "MUTED" else "${(node.gainPercent * 100).toInt()}%",
          style = MonoTelemetryStyle,
          color = if (node.isMuted) SignalCoral else SyncEmerald,
        )
      }
      Slider(
        value = if (node.isMuted) 0f else node.gainPercent,
        onValueChange = onGainChange,
        enabled = !node.isMuted,
        colors =
          SliderDefaults.colors(
            thumbColor = SyncEmerald,
            activeTrackColor = SyncEmerald,
            inactiveTrackColor = SlateBorder,
          ),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Delay",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(8.dp))
        FilledTonalIconButton(
          onClick = { onPhaseOffsetChange((node.phaseOffsetMs - 1).coerceIn(-50, 50)) },
          modifier = Modifier.minimumInteractiveComponentSize(),
          colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = CarbonSurface),
        ) {
          Icon(
            imageVector = Icons.Rounded.Remove,
            contentDescription = "Decrease delay by 1 ms",
          )
        }
        Slider(
          value = node.phaseOffsetMs.toFloat(),
          onValueChange = { onPhaseOffsetChange(it.toInt()) },
          valueRange = -50f..50f,
          modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
          colors =
            SliderDefaults.colors(
              thumbColor = node.brand.accentColor,
              activeTrackColor = node.brand.accentColor,
              inactiveTrackColor = SlateBorder,
            ),
        )
        FilledTonalIconButton(
          onClick = { onPhaseOffsetChange((node.phaseOffsetMs + 1).coerceIn(-50, 50)) },
          modifier = Modifier.minimumInteractiveComponentSize(),
          colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = CarbonSurface),
        ) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Increase delay by 1 ms",
          )
        }
        val offsetText =
          if (node.phaseOffsetMs >= 0) "+${node.phaseOffsetMs}ms" else "${node.phaseOffsetMs}ms"
        Text(
          text = offsetText,
          style = MonoTelemetryStyle,
          color = AcousticCyan,
        )
      }
    }
  }
}
