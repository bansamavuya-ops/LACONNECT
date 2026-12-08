package com.example

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Equalizer
import androidx.compose.material.icons.outlined.Speaker
import androidx.compose.material.icons.outlined.SpeakerGroup
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.configureAppCheck
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOutPulseSync
import com.example.data.CloudSyncRepository
import com.example.data.SavedEqPreset
import com.example.data.SpeakerCalibrationProfile
import com.example.data.SyncPreferencesRepository
import com.example.model.PowerProfile
import com.example.ui.CloudResourceState
import com.example.ui.CloudSyncViewModel
import com.example.ui.PulseSyncViewModel
import com.example.ui.screens.EqualizerBoosterScreen
import com.example.ui.screens.SpeakersSelectionScreen
import com.example.ui.screens.SyncHubScreen
import com.example.ui.screens.TelemetryScreen
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.AcousticCyanDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.PulseSyncTheme
import com.example.ui.theme.StudioObsidian
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

private enum class PulseDestination(
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
) {
  SYNC_HUB(
    labelRes = R.string.nav_sync_hub,
    selectedIcon = Icons.Rounded.SpeakerGroup,
    unselectedIcon = Icons.Outlined.SpeakerGroup,
    testTag = "nav_sync_hub",
  ),
  SPEAKERS(
    labelRes = R.string.nav_speakers,
    selectedIcon = Icons.Rounded.Speaker,
    unselectedIcon = Icons.Outlined.Speaker,
    testTag = "nav_speakers",
  ),
  EQUALIZER(
    labelRes = R.string.nav_equalizer,
    selectedIcon = Icons.Rounded.Equalizer,
    unselectedIcon = Icons.Outlined.Equalizer,
    testTag = "nav_equalizer",
  ),
  TELEMETRY(
    labelRes = R.string.nav_diagnostics,
    selectedIcon = Icons.Rounded.Analytics,
    unselectedIcon = Icons.Outlined.Analytics,
    testTag = "nav_telemetry",
  ),
}

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureAppCheck(this, intent)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(StudioObsidian.toArgb()),
      navigationBarStyle = SystemBarStyle.dark(CarbonSurface.toArgb()),
    )
    setContent {
      PulseSyncTheme {
        PulseSyncRoot()
      }
    }
  }
}

@Composable
fun PulseSyncRoot(
  auth: FirebaseAuth = Firebase.auth,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  val preferencesRepo = remember(context) { SyncPreferencesRepository(context.applicationContext) }

  val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
  val offlineModeSkipped by
    preferencesRepo.offlineModeSkippedFlow.collectAsStateWithLifecycle(initialValue = null)

  val user = currentUser
  if (user == null) {
    when (offlineModeSkipped) {
      null -> {
        Box(modifier = Modifier.fillMaxSize().background(StudioObsidian))
      }
      false -> {
        AuthScreen(
          onContinueOffline = {
            coroutineScope.launch { preferencesRepo.setOfflineModeSkipped(true) }
          }
        )
      }
      true -> {
        PulseSyncApp(
          isCloudSignedIn = false,
          userId = null,
          userDisplayName = "Offline",
          userPhotoUrl = null,
          cloudViewModel = null,
          onRequestGoogleSignIn = {
            coroutineScope.launch { preferencesRepo.setOfflineModeSkipped(false) }
          },
        )
      }
    }
  } else {
    LaunchedEffect(user.uid) {
      preferencesRepo.setOfflineModeSkipped(false)
    }
    key(user.uid) {
      val cloudViewModel: CloudSyncViewModel =
        viewModel(
          key = user.uid,
          factory =
            viewModelFactory {
              initializer {
                val app =
                  checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                  }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                CloudSyncViewModel(
                  repository = CloudSyncRepository(db),
                  currentUserId = user.uid,
                )
              }
            },
        )
      PulseSyncApp(
        isCloudSignedIn = true,
        userId = user.uid,
        userDisplayName = user.displayName?.takeIf { it.isNotBlank() } ?: "Studio User",
        userPhotoUrl = user.photoUrl?.toString(),
        cloudViewModel = cloudViewModel,
        onRequestGoogleSignIn = {},
      )
    }
  }
}

@Composable
fun PulseSyncApp(
  isCloudSignedIn: Boolean,
  userId: String?,
  userDisplayName: String,
  userPhotoUrl: String?,
  cloudViewModel: CloudSyncViewModel?,
  onRequestGoogleSignIn: () -> Unit,
  viewModel: PulseSyncViewModel = viewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()

  val emptySpeakersFlow = remember {
    MutableStateFlow<CloudResourceState<List<SpeakerCalibrationProfile>>>(
      CloudResourceState.Success(emptyList())
    )
  }
  val emptyEqPresetsFlow = remember {
    MutableStateFlow<CloudResourceState<List<SavedEqPreset>>>(
      CloudResourceState.Success(emptyList())
    )
  }
  val emptyMessageFlow = remember { MutableStateFlow<String?>(null) }
  val emptySavingFlow = remember { MutableStateFlow(false) }

  val cloudSpeakerProfiles by
    (cloudViewModel?.speakerProfiles ?: emptySpeakersFlow).collectAsStateWithLifecycle()
  val cloudEqPresets by
    (cloudViewModel?.eqPresets ?: emptyEqPresetsFlow).collectAsStateWithLifecycle()
  val cloudActionMessage by
    (cloudViewModel?.cloudActionMessage ?: emptyMessageFlow).collectAsStateWithLifecycle()
  val isCloudSaving by
    (cloudViewModel?.isSaving ?: emptySavingFlow).collectAsStateWithLifecycle()

  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val coroutineScope = rememberCoroutineScope()
  var currentDestination by rememberSaveable { mutableStateOf(PulseDestination.SYNC_HUB) }

  LaunchedEffect(isCloudSignedIn, userId, cloudViewModel) {
    if (isCloudSignedIn && userId != null && cloudViewModel != null) {
      cloudViewModel.ensureProfileInitialized(
        displayName = userDisplayName,
        photoUrl = userPhotoUrl,
        preferredPowerProfile = uiState.powerProfile,
      )
    }
  }

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_RESUME -> {
          viewModel.setForegroundActive(true)
          viewModel.refreshEnvironment()
        }
        Lifecycle.Event.ON_STOP -> {
          viewModel.setForegroundActive(false)
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  BackHandler(enabled = currentDestination != PulseDestination.SYNC_HUB) {
    currentDestination = PulseDestination.SYNC_HUB
  }

  val permissionLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
      viewModel.refreshEnvironment()
    }

  val enableBluetoothLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) {
      viewModel.refreshEnvironment()
    }

  val audioFilePickerLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
      if (uri != null) {
        viewModel.selectLocalAudioUri(uri)
      }
    }

  val onSignOutAction: () -> Unit = {
    coroutineScope.launch { signOutPulseSync(context) }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavRail = maxWidth >= 720.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (!useNavRail) {
          NavigationBar(
            containerColor = CarbonSurface,
            windowInsets = WindowInsets.navigationBars,
          ) {
            PulseDestination.entries.forEach { destination ->
              val selected = currentDestination == destination
              NavigationBarItem(
                selected = selected,
                onClick = { currentDestination = destination },
                icon = {
                  Icon(
                    imageVector =
                      if (selected) destination.selectedIcon else destination.unselectedIcon,
                    contentDescription = stringResource(destination.labelRes),
                  )
                },
                label = {
                  Text(
                    text = stringResource(destination.labelRes),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                colors =
                  NavigationBarItemDefaults.colors(
                    selectedIconColor = AcousticCyan,
                    selectedTextColor = AcousticCyan,
                    indicatorColor = AcousticCyanDim,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                modifier = Modifier.testTag(destination.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useNavRail) {
          NavigationRail(
            containerColor = CarbonSurface,
            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
          ) {
            PulseDestination.entries.forEach { destination ->
              val selected = currentDestination == destination
              NavigationRailItem(
                selected = selected,
                onClick = { currentDestination = destination },
                icon = {
                  Icon(
                    imageVector =
                      if (selected) destination.selectedIcon else destination.unselectedIcon,
                    contentDescription = stringResource(destination.labelRes),
                  )
                },
                label = { Text(text = stringResource(destination.labelRes)) },
                colors =
                  NavigationRailItemDefaults.colors(
                    selectedIconColor = AcousticCyan,
                    selectedTextColor = AcousticCyan,
                    indicatorColor = AcousticCyanDim,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                modifier = Modifier.testTag(destination.testTag),
              )
            }
          }
        }

        when (currentDestination) {
          PulseDestination.SYNC_HUB -> {
            SyncHubScreen(
              uiState = uiState,
              isCloudSignedIn = isCloudSignedIn,
              userDisplayName = userDisplayName,
              onRequestGoogleSignIn = onRequestGoogleSignIn,
              onSignOut = onSignOutAction,
              onTogglePowerProfile = {
                val next =
                  if (uiState.powerProfile == PowerProfile.LOW_LATENCY) {
                    PowerProfile.BATTERY_SAVER
                  } else {
                    PowerProfile.LOW_LATENCY
                  }
                viewModel.setPowerProfile(next)
                cloudViewModel?.syncPowerProfilePreference(next)
              },
              onTogglePlay = { viewModel.toggleOneClickPlay() },
              onSelectBuiltInTrack = { viewModel.selectBuiltInTrack(it) },
              onPickAudioFile = { audioFilePickerLauncher.launch(arrayOf("audio/*")) },
              onVolumeChange = { viewModel.setMasterVolume(it) },
              onSeekTo = { viewModel.seekTo(it) },
              onToggleScan = { viewModel.toggleScan() },
              onRequestBluetoothPermissions = {
                permissionLauncher.launch(viewModel.requiredBluetoothPermissions())
              },
              onRequestEnableBluetooth = {
                try {
                  enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                } catch (_: Throwable) {
                  context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                }
              },
              onOpenSystemBluetoothSettings = {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
              },
              onConnectNode = { viewModel.connectNode(it) },
              onDisconnectNode = { viewModel.disconnectNode(it) },
              onDismissBanner = { viewModel.dismissBanner() },
            )
          }
          PulseDestination.SPEAKERS -> {
            SpeakersSelectionScreen(
              uiState = uiState,
              isCloudSignedIn = isCloudSignedIn,
              cloudSpeakerProfilesState = cloudSpeakerProfiles,
              isCloudSaving = isCloudSaving,
              cloudActionMessage = cloudActionMessage,
              onSelectMode = { viewModel.setPlaybackSelectionMode(it) },
              onToggleSpeakerPlayback = { viewModel.toggleSpeakerForPlayback(it) },
              onSoloSpeaker = { viewModel.soloSpeakerForPlayback(it) },
              onSelectAllSpeakers = { viewModel.selectAllSpeakersForPlayback() },
              onPhaseOffsetChange = { addr, offset ->
                viewModel.updateNodePhaseOffset(addr, offset)
              },
              onNodeGainChange = { addr, gain -> viewModel.updateNodeGain(addr, gain) },
              onToggleNodeMute = { addr -> viewModel.toggleNodeMute(addr) },
              onOpenSystemBluetooth = {
                context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
              },
              onRequestGoogleSignIn = onRequestGoogleSignIn,
              onSyncAllSpeakersToCloud = {
                cloudViewModel?.syncAllSpeakers(uiState.playbackCandidates)
              },
              onApplyCloudSpeakerProfile = { profile ->
                viewModel.applyCloudSpeakerProfile(
                  speakerAddress = profile.speakerAddress,
                  speakerName = profile.speakerName,
                  phaseOffsetMs = profile.phaseOffsetMs,
                  gainPercent = profile.gainPercent,
                )
              },
              onDeleteCloudSpeakerProfile = { profileId ->
                cloudViewModel?.deleteSpeakerCalibration(profileId)
              },
              onDismissCloudMessage = { cloudViewModel?.clearCloudMessage() },
            )
          }
          PulseDestination.EQUALIZER -> {
            EqualizerBoosterScreen(
              uiState = uiState,
              isCloudSignedIn = isCloudSignedIn,
              cloudEqPresetsState = cloudEqPresets,
              isCloudSaving = isCloudSaving,
              cloudActionMessage = cloudActionMessage,
              onSelectPreset = { viewModel.selectEqualizerPreset(it) },
              onBandChange = { idx, db -> viewModel.updateEqualizerBand(idx, db) },
              onVolumeBoostToggle = { viewModel.setVolumeBoostEnabled(it) },
              onVolumeBoostStrengthChange = { viewModel.setVolumeBoostStrength(it) },
              onToneTrimChange = { bass, clarity -> viewModel.setToneTrim(bass, clarity) },
              onAutoAlign = { viewModel.autoAlignConnectedNodes() },
              onPlaySyncPulse = { viewModel.playSyncPulse() },
              onGenerateAiEq = { prompt -> viewModel.generateAndApplyAiEq(prompt) },
              onAskAcousticCoach = { question -> viewModel.askAcousticCoach(question) },
              onRequestGoogleSignIn = onRequestGoogleSignIn,
              onSaveEqPresetToCloud = { presetName, aiGenerated, explanation ->
                cloudViewModel?.saveEqPresetToCloud(
                  name = presetName,
                  bandsDb = uiState.eqBandsDb,
                  boostEnabled = uiState.volumeBoostEnabled,
                  boostStrength = uiState.volumeBoostStrength,
                  bassTrim = uiState.bassTrim,
                  clarityTrim = uiState.clarityTrim,
                  aiGenerated = aiGenerated,
                  explanation = explanation,
                )
              },
              onApplyCloudEqPreset = { preset ->
                viewModel.applyCloudEqPreset(
                  name = preset.name,
                  bandsDb = preset.bandsDb,
                  boostEnabled = preset.boostEnabled,
                  boostStrength = preset.boostStrength,
                  bassTrim = preset.bassTrim,
                  clarityTrim = preset.clarityTrim,
                )
              },
              onDeleteCloudEqPreset = { presetId ->
                cloudViewModel?.deleteEqPreset(presetId)
              },
              onDismissCloudMessage = { cloudViewModel?.clearCloudMessage() },
            )
          }
          PulseDestination.TELEMETRY -> {
            TelemetryScreen(uiState = uiState)
          }
        }
      }
    }
  }
}
