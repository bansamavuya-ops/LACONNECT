package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.MultiSpeakerAudioEngine
import com.example.data.SavedEqPreset
import com.example.model.EqualizerPreset
import com.example.ui.AiCoachUiState
import com.example.ui.AiEqUiState
import com.example.ui.CloudResourceState
import com.example.ui.PulseSyncUiState
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.AcousticCyanDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.MonoTelemetryStyle
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseAmberDim
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCoralDim
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.SyncEmerald
import com.example.ui.theme.SyncEmeraldDim
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerBoosterScreen(
  uiState: PulseSyncUiState,
  isCloudSignedIn: Boolean,
  cloudEqPresetsState: CloudResourceState<List<SavedEqPreset>>,
  isCloudSaving: Boolean,
  cloudActionMessage: String?,
  onSelectPreset: (EqualizerPreset) -> Unit,
  onBandChange: (Int, Float) -> Unit,
  onVolumeBoostToggle: (Boolean) -> Unit,
  onVolumeBoostStrengthChange: (Float) -> Unit,
  onToneTrimChange: (Float, Float) -> Unit,
  onAutoAlign: () -> Unit,
  onPlaySyncPulse: () -> Unit,
  onGenerateAiEq: (String) -> Unit,
  onAskAcousticCoach: (String) -> Unit,
  onRequestGoogleSignIn: () -> Unit,
  onSaveEqPresetToCloud: (presetName: String, aiGenerated: Boolean, explanation: String?) -> Unit,
  onApplyCloudEqPreset: (SavedEqPreset) -> Unit,
  onDeleteCloudEqPreset: (String) -> Unit,
  onDismissCloudMessage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var aiRoomPrompt by rememberSaveable { mutableStateOf("") }
  var coachQuestion by rememberSaveable { mutableStateOf("") }
  var cloudPresetName by rememberSaveable { mutableStateOf("") }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    item {
      Column(modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp)) {
        Text(
          text = "Equalizer & Volume Booster",
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = "5-band mastering EQ, loudness boost, phase lock & AI acoustic tuning",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // GEMINI AI SMART EQ TUNER CARD
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp).testTag("ai_eq_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.55f)),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = AcousticCyanDim,
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = AcousticCyan,
                modifier = Modifier.padding(8.dp).size(20.dp),
              )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column {
              Text(
                text = "AI Smart EQ Tuner",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Tailor EQ & boost to your room, music & speaker brands",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          Spacer(modifier = Modifier.height(10.dp))

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            listOf(
              "Living Room Party",
              "Deep Bass Night",
              "Clear Podcast Vocals",
              "Outdoor Patio Boost",
            ).forEach { quickVibe ->
              SuggestionChip(
                onClick = {
                  aiRoomPrompt = quickVibe
                  onGenerateAiEq(quickVibe)
                },
                label = { Text(quickVibe, style = MaterialTheme.typography.labelLarge) },
                colors =
                  SuggestionChipDefaults.suggestionChipColors(
                    containerColor = SlateElevated,
                    labelColor = MaterialTheme.colorScheme.onSurface,
                  ),
                border = BorderStroke(1.dp, SlateBorder),
              )
            }
          }

          Spacer(modifier = Modifier.height(8.dp))

          OutlinedTextField(
            value = aiRoomPrompt,
            onValueChange = { aiRoomPrompt = it },
            placeholder = { Text("Describe your room or vibe (e.g. Echoey loft, warm jazz)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_eq_input"),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AcousticCyan,
                unfocusedBorderColor = SlateBorder,
                focusedContainerColor = SlateElevated,
                unfocusedContainerColor = SlateElevated,
              ),
          )

          Spacer(modifier = Modifier.height(10.dp))

          Button(
            onClick = { onGenerateAiEq(aiRoomPrompt) },
            enabled = uiState.aiEqState !is AiEqUiState.Loading,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("ai_tune_button"),
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = AcousticCyan,
                contentColor = StudioObsidian,
              ),
          ) {
            if (uiState.aiEqState is AiEqUiState.Loading) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = StudioObsidian,
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Tuning Acoustic Curve…", style = MaterialTheme.typography.labelLarge)
            } else {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Auto-Tune EQ with AI", style = MaterialTheme.typography.labelLarge)
            }
          }

          when (val eqResult = uiState.aiEqState) {
            is AiEqUiState.Success -> {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SyncEmeraldDim,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Column(modifier = Modifier.padding(12.dp)) {
                  Text(
                    text = "Applied: ${eqResult.recommendation.profileName}",
                    style = MaterialTheme.typography.labelLarge,
                    color = SyncEmerald,
                  )
                  Spacer(modifier = Modifier.height(4.dp))
                  Text(
                    text = eqResult.recommendation.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
            is AiEqUiState.Error -> {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalCoralDim,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = eqResult.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = SignalCoral,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            else -> Unit
          }
        }
      }
    }

    // VOLUME BOOSTER CARD
    item {
      val boostDb = if (uiState.volumeBoostEnabled) uiState.volumeBoostStrength * 12f else 0f
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border =
          BorderStroke(
            1.dp,
            if (uiState.volumeBoostEnabled) PulseAmber.copy(alpha = 0.7f) else SlateBorder,
          ),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (uiState.volumeBoostEnabled) PulseAmberDim else SlateElevated,
              ) {
                Icon(
                  imageVector = Icons.Rounded.VolumeUp,
                  contentDescription = null,
                  tint = if (uiState.volumeBoostEnabled) PulseAmber else AcousticCyan,
                  modifier = Modifier.padding(8.dp).size(22.dp),
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Column {
                Text(
                  text = "Volume Booster",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (uiState.volumeBoostEnabled) {
                      String.format(Locale.US, "+%.1f dB • Soft-Clip Limiter Active", boostDb)
                    } else {
                      "Bypassed (Unity Gain)"
                    },
                  style = MonoTelemetryStyle,
                  color =
                    if (uiState.volumeBoostEnabled) PulseAmber
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Switch(
              checked = uiState.volumeBoostEnabled,
              onCheckedChange = onVolumeBoostToggle,
              modifier = Modifier.testTag("volume_booster_switch"),
              colors =
                SwitchDefaults.colors(
                  checkedThumbColor = StudioObsidian,
                  checkedTrackColor = PulseAmber,
                  uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  uncheckedTrackColor = SlateBorder,
                ),
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Boost Intensity",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = if (uiState.volumeBoostEnabled) PulseAmberDim else SlateElevated,
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Bolt,
                  contentDescription = null,
                  tint = if (uiState.volumeBoostEnabled) PulseAmber else AcousticCyan,
                  modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                  text =
                    "${(uiState.volumeBoostStrength * 100).toInt()}% (+${String.format(Locale.US, "%.1f", uiState.volumeBoostStrength * 12f)} dB)",
                  style = MonoTelemetryStyle,
                  color =
                    if (uiState.volumeBoostEnabled) PulseAmber
                    else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          Slider(
            value = uiState.volumeBoostStrength,
            onValueChange = onVolumeBoostStrengthChange,
            modifier = Modifier.testTag("volume_booster_slider"),
            colors =
              SliderDefaults.colors(
                thumbColor = if (uiState.volumeBoostEnabled) PulseAmber else AcousticCyan,
                activeTrackColor = if (uiState.volumeBoostEnabled) PulseAmber else AcousticCyan,
                inactiveTrackColor = SlateBorder,
              ),
          )
        }
      }
    }

    // 5-BAND GRAPHIC EQUALIZER CARD
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.45f)),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                imageVector = Icons.Rounded.Equalizer,
                contentDescription = null,
                tint = AcousticCyan,
                modifier = Modifier.size(22.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "5-Band Equalizer",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }

            OutlinedButton(
              onClick = { onSelectPreset(EqualizerPreset.FLAT) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("eq_reset_flat"),
              shape = RoundedCornerShape(10.dp),
              border = BorderStroke(1.dp, SlateBorder),
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.RestartAlt,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(
                text = "Flat",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          Spacer(modifier = Modifier.height(12.dp))

          EqCurveCanvas(
            bandsDb = uiState.eqBandsDb,
            modifier = Modifier.fillMaxWidth().height(92.dp),
          )

          Spacer(modifier = Modifier.height(12.dp))

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            EqualizerPreset.entries.forEach { preset ->
              val selected = uiState.eqPreset == preset
              FilterChip(
                selected = selected,
                onClick = { onSelectPreset(preset) },
                label = { Text(preset.label, style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.testTag("eq_preset_${preset.name}"),
                colors =
                  FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AcousticCyanDim,
                    selectedLabelColor = AcousticCyan,
                    containerColor = SlateElevated,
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
          }

          Spacer(modifier = Modifier.height(14.dp))

          MultiSpeakerAudioEngine.EQ_BAND_LABELS.forEachIndexed { index, freqLabel ->
            val dbValue = uiState.eqBandsDb.getOrElse(index) { 0f }
            val formattedDb =
              if (dbValue >= 0f) String.format(Locale.US, "+%.1f dB", dbValue)
              else String.format(Locale.US, "%.1f dB", dbValue)

            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = freqLabel,
                  style = MaterialTheme.typography.labelLarge,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text = formattedDb,
                  style = MonoTelemetryStyle,
                  color =
                    when {
                      dbValue > 0.5f -> AcousticCyan
                      dbValue < -0.5f -> PulseAmber
                      else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
              }
              Slider(
                value = dbValue,
                onValueChange = { onBandChange(index, it) },
                valueRange = -12f..12f,
                modifier = Modifier.testTag("eq_band_$index"),
                colors =
                  SliderDefaults.colors(
                    thumbColor = AcousticCyan,
                    activeTrackColor = AcousticCyan,
                    inactiveTrackColor = SlateBorder,
                  ),
              )
            }
          }
        }
      }
    }

    // STUDIO TONE & PHASE SYNC CARD
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, SlateBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
              imageVector = Icons.Rounded.Tune,
              contentDescription = null,
              tint = SyncEmerald,
              modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "Spatial Tone & Phase Lock",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Spacer(modifier = Modifier.height(12.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Sub-Bass Depth",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${(uiState.bassTrim * 100).toInt()}%",
              style = MonoTelemetryStyle,
              color = AcousticCyan,
            )
          }
          Slider(
            value = uiState.bassTrim,
            onValueChange = { onToneTrimChange(it, uiState.clarityTrim) },
            colors =
              SliderDefaults.colors(
                thumbColor = AcousticCyan,
                activeTrackColor = AcousticCyan,
                inactiveTrackColor = SlateBorder,
              ),
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Harmonic Clarity",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${(uiState.clarityTrim * 100).toInt()}%",
              style = MonoTelemetryStyle,
              color = PulseAmber,
            )
          }
          Slider(
            value = uiState.clarityTrim,
            onValueChange = { onToneTrimChange(uiState.bassTrim, it) },
            colors =
              SliderDefaults.colors(
                thumbColor = PulseAmber,
                activeTrackColor = PulseAmber,
                inactiveTrackColor = SlateBorder,
              ),
          )

          Spacer(modifier = Modifier.height(8.dp))

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = onAutoAlign,
              modifier =
                Modifier.weight(1f)
                  .minimumInteractiveComponentSize()
                  .testTag("auto_align_button"),
              shape = RoundedCornerShape(14.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = AcousticCyan,
                  contentColor = StudioObsidian,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(text = "Auto-Align Phase", style = MaterialTheme.typography.labelLarge)
            }

            OutlinedButton(
              onClick = onPlaySyncPulse,
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("sync_pulse_button"),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, PulseAmber.copy(alpha = 0.6f)),
            ) {
              Icon(
                imageVector = Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = PulseAmber,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "Test Pulse",
                style = MaterialTheme.typography.labelLarge,
                color = PulseAmber,
              )
            }
          }

          if (uiState.statusBanner != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(shape = RoundedCornerShape(10.dp), color = SyncEmeraldDim) {
              Text(
                text = uiState.statusBanner,
                style = MonoTelemetryStyle,
                color = SyncEmerald,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              )
            }
          }
        }
      }
    }

    // STREAMING AI ACOUSTIC ADVISOR CARD
    item {
      Card(
        modifier = Modifier.fillMaxWidth().widthIn(max = 720.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CarbonSurface),
        border = BorderStroke(1.dp, SlateBorder),
      ) {
        Column(modifier = Modifier.padding(16.dp)) {
          Text(
            text = "Acoustic & Speaker Placement Advisor",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = "Ask for placement tips, echo reduction, or multi-brand codec advice",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(modifier = Modifier.height(10.dp))

          OutlinedTextField(
            value = coachQuestion,
            onValueChange = { coachQuestion = it },
            placeholder = { Text("e.g. How should I place 3 speakers in a corner?") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("ai_coach_input"),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AcousticCyan,
                unfocusedBorderColor = SlateBorder,
                focusedContainerColor = SlateElevated,
                unfocusedContainerColor = SlateElevated,
              ),
          )
          Spacer(modifier = Modifier.height(10.dp))
          OutlinedButton(
            onClick = { onAskAcousticCoach(coachQuestion) },
            enabled =
              coachQuestion.isNotBlank() && uiState.aiCoachState !is AiCoachUiState.Loading,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("ai_coach_button"),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.6f)),
          ) {
            if (uiState.aiCoachState is AiCoachUiState.Loading) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                color = AcousticCyan,
                strokeWidth = 2.dp,
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text("Analyzing Setup…", color = AcousticCyan)
            } else {
              Text(
                text = "Ask Acoustic Advisor",
                style = MaterialTheme.typography.labelLarge,
                color = AcousticCyan,
              )
            }
          }

          when (val coach = uiState.aiCoachState) {
            is AiCoachUiState.Streaming -> {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateElevated,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = coach.text,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            is AiCoachUiState.Success -> {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SlateElevated,
                border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = coach.text,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            is AiCoachUiState.Error -> {
              Spacer(modifier = Modifier.height(10.dp))
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalCoralDim,
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = coach.message,
                  style = MaterialTheme.typography.bodyMedium,
                  color = SignalCoral,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }
            else -> Unit
          }
        }
      }
    }

    // CLOUD EQ PRESETS CARD
    item {
      val activeAiSuccess = uiState.aiEqState as? AiEqUiState.Success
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
                  if (isCloudSignedIn) "Cloud EQ Presets"
                  else "Local EQ Persistence (Offline Mode)",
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
              text = "Your active 5-band Equalizer, Volume Booster, and spatial trims are stored locally on this device. Sign in with Google to save named cloud presets.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
              onClick = onRequestGoogleSignIn,
              modifier =
                Modifier.fillMaxWidth()
                  .minimumInteractiveComponentSize()
                  .testTag("eq_sign_in_button"),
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

          OutlinedTextField(
            value = cloudPresetName,
            onValueChange = { cloudPresetName = it },
            placeholder = {
              Text(
                activeAiSuccess?.recommendation?.profileName
                  ?: "Name your EQ curve (e.g. Patio Bass)"
              )
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("cloud_eq_name_input"),
            shape = RoundedCornerShape(14.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedBorderColor = SyncEmerald,
                unfocusedBorderColor = SlateBorder,
                focusedContainerColor = SlateElevated,
                unfocusedContainerColor = SlateElevated,
              ),
          )

          Button(
            onClick = {
              val resolvedName =
                cloudPresetName.trim().ifBlank {
                  activeAiSuccess?.recommendation?.profileName
                    ?: "${uiState.eqPreset.label} Mix"
                }
              onSaveEqPresetToCloud(
                resolvedName,
                activeAiSuccess != null,
                activeAiSuccess?.recommendation?.explanation,
              )
              cloudPresetName = ""
            },
            enabled = !isCloudSaving,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("save_eq_cloud_button"),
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
              text = "Save Current EQ & Boost to Cloud",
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

          when (cloudEqPresetsState) {
            CloudResourceState.Loading -> {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(
                  modifier = Modifier.size(16.dp),
                  color = AcousticCyan,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = "Syncing EQ presets…",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            is CloudResourceState.Error -> {
              Text(
                text = cloudEqPresetsState.message,
                style = MaterialTheme.typography.bodyMedium,
                color = SignalCoral,
              )
            }
            is CloudResourceState.Success -> {
              val presets = cloudEqPresetsState.data
              if (presets.isEmpty()) {
                Text(
                  text = "No cloud EQ presets saved yet.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              } else {
                presets.forEach { preset ->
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
                          text = preset.name,
                          style = MaterialTheme.typography.titleMedium,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        val boostSummary =
                          if (preset.boostEnabled) "+${(preset.boostStrength * 12).toInt()}dB Boost"
                          else "Unity Gain"
                        Text(
                          text = "${if (preset.aiGenerated) "AI Tuned • " else ""}$boostSummary",
                          style = MonoTelemetryStyle,
                          color = AcousticCyan,
                        )
                      }
                      OutlinedButton(
                        onClick = { onApplyCloudEqPreset(preset) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, AcousticCyan.copy(alpha = 0.55f)),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                      ) {
                        Text("Apply", style = MaterialTheme.typography.labelLarge, color = AcousticCyan)
                      }
                      IconButton(
                        onClick = { onDeleteCloudEqPreset(preset.id) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.DeleteOutline,
                          contentDescription = "Delete ${preset.name}",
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
private fun EqCurveCanvas(
  bandsDb: List<Float>,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val midY = h / 2f

    drawLine(
      color = SlateBorder,
      start = Offset(0f, midY),
      end = Offset(w, midY),
      strokeWidth = 1.dp.toPx(),
    )
    drawLine(
      color = SlateBorder.copy(alpha = 0.45f),
      start = Offset(0f, h * 0.25f),
      end = Offset(w, h * 0.25f),
      strokeWidth = 0.8.dp.toPx(),
    )
    drawLine(
      color = SlateBorder.copy(alpha = 0.45f),
      start = Offset(0f, h * 0.75f),
      end = Offset(w, h * 0.75f),
      strokeWidth = 0.8.dp.toPx(),
    )

    val padX = 16.dp.toPx()
    val usableW = (w - padX * 2).coerceAtLeast(1f)
    val points =
      List(5) { idx ->
        val db = bandsDb.getOrElse(idx) { 0f }.coerceIn(-12f, 12f)
        val x = padX + (usableW * idx / 4f)
        val y = midY - (db / 12f) * (h * 0.42f)
        Offset(x, y)
      }

    val curvePath = Path().apply {
      moveTo(points.first().x, points.first().y)
      for (i in 0 until points.size - 1) {
        val p0 = points[i]
        val p1 = points[i + 1]
        val ctrlX = (p0.x + p1.x) / 2f
        cubicTo(ctrlX, p0.y, ctrlX, p1.y, p1.x, p1.y)
      }
    }

    drawPath(
      path = curvePath,
      brush = Brush.horizontalGradient(listOf(AcousticCyan, PulseAmber)),
      style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
    )

    points.forEach { pt ->
      drawCircle(color = StudioObsidian, radius = 6.dp.toPx(), center = pt)
      drawCircle(color = AcousticCyan, radius = 4.dp.toPx(), center = pt)
    }
  }
}
