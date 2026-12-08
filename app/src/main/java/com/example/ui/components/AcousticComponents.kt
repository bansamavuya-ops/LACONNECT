package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.EnergySavingsLeaf
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AudioOutputRoute
import com.example.model.AudioTrackOption
import com.example.model.NodeConnectionState
import com.example.model.PowerProfile
import com.example.model.SpeakerNode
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
import java.util.Locale

@Composable
fun PulseTopStatusBar(
  activeSlotCount: Int,
  distinctBrandsCount: Int,
  averageLatencyMs: Int,
  powerProfile: PowerProfile,
  isCloudSignedIn: Boolean,
  userDisplayName: String,
  onTogglePowerProfile: () -> Unit,
  onRequestGoogleSignIn: () -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
          modifier =
            Modifier.size(10.dp)
              .clip(CircleShape)
              .background(if (activeSlotCount > 0) SyncEmerald else AcousticCyan)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
          text = stringResource(R.string.app_name),
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
          shape = RoundedCornerShape(50),
          color = if (isCloudSignedIn) SyncEmeraldDim else PulseAmberDim,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              imageVector =
                if (isCloudSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
              contentDescription =
                if (isCloudSignedIn) "Cloud sync active" else "Offline mode active",
              tint = if (isCloudSignedIn) SyncEmerald else PulseAmber,
              modifier = Modifier.size(12.dp),
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              text =
                if (isCloudSignedIn) userDisplayName.substringBefore(" ").take(12)
                else stringResource(R.string.offline_mode_label),
              style = MaterialTheme.typography.labelSmall,
              color = if (isCloudSignedIn) SyncEmerald else PulseAmber,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      val statusSummary =
        if (activeSlotCount > 0) {
          "$activeSlotCount/3 Nodes • $distinctBrandsCount Brand(s) • ${averageLatencyMs}ms RTT"
        } else {
          stringResource(R.string.tagline)
        }
      Text(
        text = statusSummary,
        style = MonoTelemetryStyle,
        color = if (activeSlotCount > 0) SyncEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Spacer(modifier = Modifier.width(8.dp))

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      val isLowLatency = powerProfile == PowerProfile.LOW_LATENCY
      Surface(
        shape = RoundedCornerShape(50),
        color = if (isLowLatency) AcousticCyanDim else SyncEmeraldDim,
        border =
          BorderStroke(
            1.dp,
            if (isLowLatency) AcousticCyan.copy(alpha = 0.5f) else SyncEmerald.copy(alpha = 0.5f),
          ),
        modifier =
          Modifier.minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onTogglePowerProfile)
            .testTag("power_profile_toggle"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector =
              if (isLowLatency) Icons.Rounded.Bolt else Icons.Rounded.EnergySavingsLeaf,
            contentDescription = powerProfile.label,
            tint = if (isLowLatency) AcousticCyan else SyncEmerald,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(5.dp))
          Text(
            text = powerProfile.label,
            style = MaterialTheme.typography.labelLarge,
            color = if (isLowLatency) AcousticCyan else SyncEmerald,
          )
        }
      }

      if (isCloudSignedIn) {
        IconButton(
          onClick = onSignOut,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("sign_out_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.Logout,
            contentDescription = stringResource(R.string.auth_sign_out),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        IconButton(
          onClick = onRequestGoogleSignIn,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("top_sign_in_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.AccountCircle,
            contentDescription = stringResource(R.string.auth_sign_in_google),
            tint = AcousticCyan,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OneClickMusicDeck(
  isPlaying: Boolean,
  selectedTrack: AudioTrackOption,
  builtInTracks: List<AudioTrackOption>,
  spectrumLevels: List<Float>,
  positionMs: Long,
  durationMs: Long,
  masterVolume: Float,
  audioRoutes: List<AudioOutputRoute>,
  activeSlotCount: Int,
  selectedPlaybackCount: Int,
  totalPlaybackCandidates: Int,
  volumeBoostEnabled: Boolean,
  volumeBoostStrength: Float,
  eqPresetLabel: String,
  onTogglePlay: () -> Unit,
  onSelectBuiltInTrack: (String) -> Unit,
  onPickAudioFile: () -> Unit,
  onVolumeChange: (Float) -> Unit,
  onSeekTo: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val buttonScale by
    animateFloatAsState(
      targetValue = if (isPlaying) 1.015f else 1f,
      animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
      label = "playButtonScale",
    )
  val buttonColor by
    animateColorAsState(
      targetValue = if (isPlaying) PulseAmber else AcousticCyan,
      label = "playButtonColor",
    )

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    colors = CardDefaults.cardColors(containerColor = CarbonSurface),
    border = BorderStroke(1.dp, SlateBorder),
  ) {
    Box(modifier = Modifier.fillMaxWidth()) {
      Image(
        painter = painterResource(id = R.drawable.img_studio_wave_1796689478806),
        contentDescription = "Studio acoustic wave backdrop",
        contentScale = ContentScale.Crop,
        alpha = 0.28f,
        modifier = Modifier.matchParentSize(),
      )
      Box(
        modifier =
          Modifier.matchParentSize()
            .background(
              Brush.verticalGradient(
                colors =
                  listOf(
                    StudioObsidian.copy(alpha = 0.45f),
                    CarbonSurface.copy(alpha = 0.92f),
                  )
              )
            )
      )

      Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
        val btRoutes = audioRoutes.filter { it.isBluetooth }
        val routeLabel =
          when {
            btRoutes.isNotEmpty() ->
              "${btRoutes.size} BT Audio Route: ${btRoutes.joinToString(" + ") { it.productName }}"
            audioRoutes.isNotEmpty() -> "System Route: ${audioRoutes.first().productName}"
            else -> "Ready for Audio Routing"
          }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Surface(
            shape = RoundedCornerShape(50),
            color = SlateElevated.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, SlateBorder),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Icon(
                imageVector =
                  if (btRoutes.isNotEmpty()) Icons.Rounded.BluetoothConnected
                  else Icons.Rounded.Speaker,
                contentDescription = null,
                tint = if (btRoutes.isNotEmpty()) AcousticCyan else PulseAmber,
                modifier = Modifier.size(14.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = routeLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (volumeBoostEnabled) {
              Surface(
                shape = RoundedCornerShape(50),
                color = com.example.ui.theme.PulseAmberDim,
              ) {
                Text(
                  text = "+${String.format(Locale.US, "%.1f", volumeBoostStrength * 12f)}dB",
                  style = MaterialTheme.typography.labelSmall,
                  color = PulseAmber,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
            if (eqPresetLabel != "Flat") {
              Surface(
                shape = RoundedCornerShape(50),
                color = AcousticCyanDim,
              ) {
                Text(
                  text = eqPresetLabel.uppercase(Locale.US),
                  style = MaterialTheme.typography.labelSmall,
                  color = AcousticCyan,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
            if (activeSlotCount > 0) {
              Surface(
                shape = RoundedCornerShape(50),
                color = SyncEmeraldDim,
              ) {
                Text(
                  text = "$activeSlotCount SYNCED",
                  style = MaterialTheme.typography.labelSmall,
                  color = SyncEmerald,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = selectedTrack.title,
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = selectedTrack.subtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Text(
            text = formatDuration(positionMs),
            style = MonoTelemetryStyle,
            color = AcousticCyan,
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        SpectrumVisualizerCanvas(
          levels = spectrumLevels,
          isPlaying = isPlaying,
          modifier = Modifier.fillMaxWidth().height(42.dp),
        )

        if (selectedTrack.isLocalFile && durationMs > 0L) {
          Spacer(modifier = Modifier.height(6.dp))
          Slider(
            value = positionMs.coerceIn(0L, durationMs).toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..durationMs.toFloat(),
            colors =
              SliderDefaults.colors(
                thumbColor = AcousticCyan,
                activeTrackColor = AcousticCyan,
                inactiveTrackColor = SlateBorder,
              ),
          )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Track Chips + Local File Picker
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          builtInTracks.forEach { track ->
            val selected = selectedTrack.id == track.id
            FilterChip(
              selected = selected,
              onClick = { onSelectBuiltInTrack(track.id) },
              label = {
                Text(
                  text = track.title,
                  style = MaterialTheme.typography.labelLarge,
                  maxLines = 1,
                )
              },
              colors =
                FilterChipDefaults.filterChipColors(
                  selectedContainerColor = AcousticCyanDim,
                  selectedLabelColor = AcousticCyan,
                  containerColor = SlateElevated.copy(alpha = 0.75f),
                  labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
              border =
                FilterChipDefaults.filterChipBorder(
                  enabled = true,
                  selected = selected,
                  borderColor = SlateBorder,
                  selectedBorderColor = AcousticCyan.copy(alpha = 0.6f),
                ),
            )
          }
          FilterChip(
            selected = selectedTrack.isLocalFile,
            onClick = onPickAudioFile,
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = {
              Text(
                text = stringResource(R.string.pick_audio_file),
                style = MaterialTheme.typography.labelLarge,
              )
            },
            modifier = Modifier.testTag("pick_audio_button"),
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = AcousticCyanDim,
                selectedLabelColor = AcousticCyan,
                containerColor = SlateElevated.copy(alpha = 0.75f),
                labelColor = MaterialTheme.colorScheme.onSurface,
              ),
          )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // ONE-CLICK PLAY ACROSS ALL SPEAKERS BUTTON
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onTogglePlay()
          },
          modifier =
            Modifier.fillMaxWidth()
              .height(56.dp)
              .scale(buttonScale)
              .testTag("one_click_play_button"),
          shape = RoundedCornerShape(16.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = buttonColor,
              contentColor = StudioObsidian,
            ),
          contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = null,
            modifier = Modifier.size(26.dp),
          )
          Spacer(modifier = Modifier.width(10.dp))
          val playLabel =
            when {
              isPlaying -> stringResource(R.string.one_click_pause)
              totalPlaybackCandidates > 0 && selectedPlaybackCount < totalPlaybackCandidates ->
                stringResource(R.string.one_click_play_selected, selectedPlaybackCount)
              else -> stringResource(R.string.one_click_play)
            }
          Text(
            text = playLabel,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
          )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Master Volume Row
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
            contentDescription = "Master volume",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Slider(
            value = masterVolume,
            onValueChange = onVolumeChange,
            modifier = Modifier.weight(1f).testTag("master_volume_slider"),
            colors =
              SliderDefaults.colors(
                thumbColor = AcousticCyan,
                activeTrackColor = AcousticCyan,
                inactiveTrackColor = SlateBorder,
              ),
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = "${(masterVolume * 100).toInt()}%",
            style = MonoTelemetryStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

@Composable
fun SpectrumVisualizerCanvas(
  levels: List<Float>,
  isPlaying: Boolean,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val count = levels.size.coerceAtLeast(1)
    val gap = 5.dp.toPx()
    val totalGaps = gap * (count - 1)
    val barWidth = ((size.width - totalGaps) / count).coerceAtLeast(4f)
    val centerY = size.height / 2f

    levels.forEachIndexed { index, rawLevel ->
      val level = rawLevel.coerceIn(0.06f, 1f)
      val barHeight = (size.height * level).coerceAtLeast(4.dp.toPx())
      val x = index * (barWidth + gap)
      val top = centerY - barHeight / 2f
      val fraction = index.toFloat() / (count - 1).coerceAtLeast(1)
      val color =
        if (!isPlaying) {
          SlateBorder
        } else if (fraction < 0.65f) {
          AcousticCyan
        } else {
          PulseAmber
        }

      drawRoundRect(
        color = color.copy(alpha = if (isPlaying) 0.92f else 0.5f),
        topLeft = Offset(x, top),
        size = Size(barWidth, barHeight),
        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
      )
    }
  }
}

@Composable
fun MultiBrandSlotStrip(
  activeSlots: List<SpeakerNode>,
  onDisconnectNode: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Multi-Brand Sync Array (3 Slots)",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )
      Text(
        text = "${activeSlots.size}/3 Linked",
        style = MonoTelemetryStyle,
        color = if (activeSlots.size >= 2) SyncEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    Spacer(modifier = Modifier.height(10.dp))

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      for (slot in 0 until 3) {
        val node = activeSlots.firstOrNull { it.slotIndex == slot } ?: activeSlots.getOrNull(slot)
        SlotCard(
          slotNumber = slot + 1,
          node = node,
          onDisconnect = { node?.let { onDisconnectNode(it.address) } },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun SlotCard(
  slotNumber: Int,
  node: SpeakerNode?,
  onDisconnect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val borderColor =
    if (node != null) node.brand.accentColor.copy(alpha = 0.65f) else SlateBorder

  Surface(
    modifier =
      modifier
        .height(108.dp)
        .clip(RoundedCornerShape(16.dp))
        .then(
          if (node != null) Modifier.clickable(onClick = onDisconnect) else Modifier
        ),
    shape = RoundedCornerShape(16.dp),
    color = if (node != null) SlateElevated else CarbonSurface.copy(alpha = 0.6f),
    border = BorderStroke(1.dp, borderColor),
  ) {
    if (node == null) {
      Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Icon(
          imageVector = Icons.Rounded.Bluetooth,
          contentDescription = null,
          tint = SlateBorder,
          modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Slot $slotNumber",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "Open",
          style = MaterialTheme.typography.labelSmall,
          color = SlateBorder,
        )
      }
    } else {
      Column(
        modifier = Modifier.fillMaxSize().padding(10.dp),
        verticalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            modifier = Modifier.size(8.dp).clip(CircleShape).background(node.brand.accentColor)
          )
          Text(
            text =
              if (node.connectionState == NodeConnectionState.CONNECTING) "SYNCING"
              else "${node.gattLatencyMs}ms",
            style = MonoTelemetryStyle,
            color =
              if (node.connectionState == NodeConnectionState.CONNECTING) PulseAmber
              else SyncEmerald,
          )
        }

        Column {
          Text(
            text = node.brand.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = node.brand.accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = node.name,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val offsetLabel =
            if (node.phaseOffsetMs >= 0) "+${node.phaseOffsetMs}ms" else "${node.phaseOffsetMs}ms"
          Text(
            text = offsetLabel,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Icon(
            imageVector = Icons.Rounded.LinkOff,
            contentDescription = "Disconnect ${node.name}",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(14.dp),
          )
        }
      }
    }
  }
}

@Composable
fun SpeakerNodeCard(
  node: SpeakerNode,
  onConnect: () -> Unit,
  onDisconnect: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val isConnected =
    node.connectionState == NodeConnectionState.SYNC_LOCKED ||
      node.connectionState == NodeConnectionState.CONNECTING
  val isConnecting = node.connectionState == NodeConnectionState.CONNECTING

  Card(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors =
      CardDefaults.cardColors(
        containerColor = if (isConnected) SlateElevated else CarbonSurface
      ),
    border =
      BorderStroke(
        1.dp,
        if (isConnected) node.brand.accentColor.copy(alpha = 0.6f) else SlateBorder,
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Brand Emblem Circle
      Box(
        modifier =
          Modifier.size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(node.brand.accentColor.copy(alpha = 0.16f))
            .border(1.dp, node.brand.accentColor.copy(alpha = 0.4f), RoundedCornerShape(14.dp)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector =
            if (isConnected) Icons.Rounded.GraphicEq else Icons.Rounded.Bluetooth,
          contentDescription = node.brand.displayName,
          tint = node.brand.accentColor,
          modifier = Modifier.size(22.dp),
        )
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(
            text = node.name,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = node.brand.accentColor.copy(alpha = 0.16f),
          ) {
            Text(
              text = node.brand.displayName,
              style = MaterialTheme.typography.labelSmall,
              color = node.brand.accentColor,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = node.transport.badge,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.SignalCellularAlt,
              contentDescription = null,
              tint = if (node.rssiDbm > -70) SyncEmerald else PulseAmber,
              modifier = Modifier.size(13.dp),
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
              text = "${node.rssiDbm} dBm",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (node.batteryPercent != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.BatteryChargingFull,
                contentDescription = null,
                tint = if (node.batteryPercent < 20) SignalCoral else SyncEmerald,
                modifier = Modifier.size(13.dp),
              )
              Text(
                text = "${node.batteryPercent}%",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        if (node.statusDetail.isNotBlank()) {
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = node.statusDetail,
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (node.connectionState == NodeConnectionState.ERROR) SignalCoral
              else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Spacer(modifier = Modifier.width(10.dp))

      if (isConnecting) {
        CircularProgressIndicator(
          modifier = Modifier.size(28.dp),
          color = AcousticCyan,
          strokeWidth = 2.5.dp,
        )
      } else if (isConnected) {
        OutlinedButton(
          onClick = onDisconnect,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("node_disconnect_${node.address}"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.6f)),
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Text(
            text = "Unlink",
            style = MaterialTheme.typography.labelLarge,
            color = SignalCoral,
          )
        }
      } else {
        Button(
          onClick = onConnect,
          modifier =
            Modifier.minimumInteractiveComponentSize()
              .testTag("node_connect_${node.address}"),
          shape = RoundedCornerShape(12.dp),
          colors =
            ButtonDefaults.buttonColors(
              containerColor = AcousticCyan,
              contentColor = StudioObsidian,
            ),
          contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        ) {
          Text(
            text = "Sync",
            style = MaterialTheme.typography.labelLarge,
          )
        }
      }
    }
  }
}

private fun formatDuration(ms: Long): String {
  val totalSec = (ms / 1000L).coerceAtLeast(0L)
  val min = totalSec / 60L
  val sec = totalSec % 60L
  return String.format(Locale.US, "%02d:%02d", min, sec)
}
