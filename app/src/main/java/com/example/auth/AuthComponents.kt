package com.example.auth

import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SpeakerGroup
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.example.ui.theme.AcousticCyan
import com.example.ui.theme.AcousticCyanDim
import com.example.ui.theme.CarbonSurface
import com.example.ui.theme.PulseAmber
import com.example.ui.theme.PulseAmberDim
import com.example.ui.theme.SignalCoral
import com.example.ui.theme.SignalCoralDim
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.SyncEmerald
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "PulseAuth"

sealed interface GoogleSignInOutcome {
  data object Success : GoogleSignInOutcome
  data object Cancelled : GoogleSignInOutcome
  data class Error(val message: String) : GoogleSignInOutcome
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
  val listener = FirebaseAuth.AuthStateListener { auth -> trySend(auth.currentUser) }
  addAuthStateListener(listener)
  awaitClose { removeAuthStateListener(listener) }
}

suspend fun attemptSilentGoogleSignIn(context: Context): GoogleSignInOutcome {
  val credentialManager = CredentialManager.create(context)
  val webClientId = context.getString(R.string.default_web_client_id)
  val googleIdOption =
    GetGoogleIdOption.Builder()
      .setFilterByAuthorizedAccounts(true)
      .setServerClientId(webClientId)
      .setAutoSelectEnabled(true)
      .build()

  val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()

  return try {
    val result = credentialManager.getCredential(request = request, context = context)
    signInWithGoogleCredential(result.credential)
  } catch (e: CancellationException) {
    throw e
  } catch (_: NoCredentialException) {
    GoogleSignInOutcome.Cancelled
  } catch (e: GetCredentialCancellationException) {
    Log.w(TAG, "Silent Google sign-in cancelled", e)
    GoogleSignInOutcome.Cancelled
  } catch (e: GetCredentialException) {
    Log.w(TAG, "Silent Google sign-in unavailable: ${e.type}", e)
    GoogleSignInOutcome.Cancelled
  } catch (e: Exception) {
    Log.w(TAG, "Silent Google sign-in failed", e)
    GoogleSignInOutcome.Cancelled
  }
}

suspend fun launchInteractiveGoogleSignIn(context: Context): GoogleSignInOutcome {
  val credentialManager = CredentialManager.create(context)
  val webClientId = context.getString(R.string.default_web_client_id)
  val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
  val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()

  return try {
    val result = credentialManager.getCredential(request = request, context = context)
    signInWithGoogleCredential(result.credential)
  } catch (e: CancellationException) {
    throw e
  } catch (e: GetCredentialCancellationException) {
    Log.w(TAG, "User cancelled Google Sign-In", e)
    GoogleSignInOutcome.Cancelled
  } catch (e: NoCredentialException) {
    Log.w(TAG, "No Google credential found on device", e)
    GoogleSignInOutcome.Error(
      "No Google account is configured on this device. Add a Google account in Android Settings and try again."
    )
  } catch (e: GetCredentialException) {
    Log.e(TAG, "Credential Manager error: ${e.type}", e)
    GoogleSignInOutcome.Error(e.errorMessage?.toString() ?: "Google Sign-In failed.")
  } catch (e: Exception) {
    Log.e(TAG, "Unexpected Google Sign-In error", e)
    GoogleSignInOutcome.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
  }
}

private suspend fun signInWithGoogleCredential(
  credential: androidx.credentials.Credential
): GoogleSignInOutcome {
  if (credential !is CustomCredential ||
    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
  ) {
    return GoogleSignInOutcome.Error("Unsupported credential type returned.")
  }
  return try {
    val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
    val firebaseCredential = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
    Firebase.auth.signInWithCredential(firebaseCredential).await()
    GoogleSignInOutcome.Success
  } catch (e: CancellationException) {
    throw e
  } catch (e: GoogleIdTokenParsingException) {
    Log.e(TAG, "Invalid Google ID token", e)
    GoogleSignInOutcome.Error("Invalid Google ID token response.")
  } catch (e: Exception) {
    Log.e(TAG, "Firebase credential sign-in failed", e)
    GoogleSignInOutcome.Error(e.localizedMessage ?: "Firebase authentication failed.")
  }
}

suspend fun signOutPulseSync(context: Context) {
  withContext(NonCancellable) {
    Firebase.auth.signOut()
    try {
      CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
    } catch (e: Exception) {
      Log.w(TAG, "Failed to clear credential state on sign-out", e)
    }
  }
}

private enum class AuthEntryTab {
  GOOGLE_LOGIN,
  OFFLINE_SKIP,
}

@Composable
fun AuthScreen(
  onContinueOffline: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val coroutineScope = rememberCoroutineScope()
  var selectedTab by rememberSaveable { mutableStateOf(AuthEntryTab.GOOGLE_LOGIN) }
  var isSigningIn by remember { mutableStateOf(false) }
  var errorMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    isSigningIn = true
    val outcome = attemptSilentGoogleSignIn(context)
    isSigningIn = false
    if (outcome is GoogleSignInOutcome.Error) {
      errorMessage = outcome.message
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(StudioObsidian)
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp, vertical = 24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier.fillMaxWidth().widthIn(max = 520.dp),
      shape = RoundedCornerShape(26.dp),
      colors = CardDefaults.cardColors(containerColor = CarbonSurface),
      border =
        BorderStroke(
          1.dp,
          if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) {
            AcousticCyan.copy(alpha = 0.45f)
          } else {
            PulseAmber.copy(alpha = 0.45f)
          },
        ),
    ) {
      Column(modifier = Modifier.fillMaxWidth()) {
        Box(modifier = Modifier.fillMaxWidth().height(164.dp)) {
          Image(
            painter = painterResource(id = R.drawable.img_studio_wave_1796689478806),
            contentDescription = "PulseSync acoustic wave header",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)),
          )
          Box(
            modifier =
              Modifier.fillMaxSize()
                .background(
                  Brush.verticalGradient(
                    colors =
                      listOf(
                        StudioObsidian.copy(alpha = 0.25f),
                        CarbonSurface,
                      )
                  )
                )
          )
          Column(
            modifier = Modifier.align(Alignment.BottomStart).padding(20.dp)
          ) {
            Surface(
              shape = RoundedCornerShape(50),
              color =
                if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) AcousticCyanDim else PulseAmberDim,
              border =
                BorderStroke(
                  1.dp,
                  if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) {
                    AcousticCyan.copy(alpha = 0.5f)
                  } else {
                    PulseAmber.copy(alpha = 0.5f)
                  },
                ),
            ) {
              Text(
                text =
                  if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) "CLOUD STUDIO SYNC"
                  else "LOCAL OFFLINE MODE",
                style = MaterialTheme.typography.labelSmall,
                color =
                  if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) AcousticCyan else PulseAmber,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
              )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }

        // Google Login vs Offline / Skip Tab Selector
        TabRow(
          selectedTabIndex = selectedTab.ordinal,
          containerColor = SlateElevated,
          contentColor = AcousticCyan,
          indicator = { tabPositions ->
            TabRowDefaults.SecondaryIndicator(
              modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab.ordinal]),
              color =
                if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) AcousticCyan else PulseAmber,
            )
          },
        ) {
          Tab(
            selected = selectedTab == AuthEntryTab.GOOGLE_LOGIN,
            onClick = { selectedTab = AuthEntryTab.GOOGLE_LOGIN },
            text = {
              Text(
                text = stringResource(R.string.auth_tab_google),
                style = MaterialTheme.typography.labelLarge,
              )
            },
            selectedContentColor = AcousticCyan,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("auth_tab_google"),
          )
          Tab(
            selected = selectedTab == AuthEntryTab.OFFLINE_SKIP,
            onClick = { selectedTab = AuthEntryTab.OFFLINE_SKIP },
            text = {
              Text(
                text = stringResource(R.string.auth_tab_offline),
                style = MaterialTheme.typography.labelLarge,
              )
            },
            selectedContentColor = PulseAmber,
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("auth_tab_offline"),
          )
        }

        if (selectedTab == AuthEntryTab.GOOGLE_LOGIN) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Sign in to synchronize your multi-brand speaker calibrations, phase delays, and custom EQ presets across Android devices.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = SlateElevated,
              border = BorderStroke(1.dp, SlateBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                AuthFeatureRow(
                  icon = Icons.Rounded.SpeakerGroup,
                  tint = AcousticCyan,
                  label = "Sync 2–3 speaker brands in real time with saved per-speaker phase offsets",
                )
                AuthFeatureRow(
                  icon = Icons.Rounded.Equalizer,
                  tint = SyncEmerald,
                  label = "Save 5-band Equalizer, Volume Booster & AI Smart EQ curves to the cloud",
                )
                AuthFeatureRow(
                  icon = Icons.Rounded.CloudSync,
                  tint = AcousticCyan,
                  label = "Private per-account storage protected by Firebase Security Rules",
                )
              }
            }

            if (errorMessage != null) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalCoralDim,
                border = BorderStroke(1.dp, SignalCoral.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = errorMessage.orEmpty(),
                  style = MaterialTheme.typography.bodyMedium,
                  color = SignalCoral,
                  modifier = Modifier.padding(12.dp),
                )
              }
            }

            Button(
              onClick = {
                coroutineScope.launch {
                  isSigningIn = true
                  errorMessage = null
                  val outcome = launchInteractiveGoogleSignIn(context)
                  isSigningIn = false
                  if (outcome is GoogleSignInOutcome.Error) {
                    errorMessage = outcome.message
                  }
                }
              },
              enabled = !isSigningIn,
              modifier =
                Modifier.fillMaxWidth()
                  .height(54.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("google_sign_in_button"),
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = AcousticCyan,
                  contentColor = StudioObsidian,
                ),
            ) {
              if (isSigningIn) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  color = StudioObsidian,
                  strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.auth_signing_in),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
              } else {
                Icon(
                  imageVector = Icons.Rounded.AccountCircle,
                  contentDescription = null,
                  modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = stringResource(R.string.auth_sign_in_google),
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
              }
            }
          }
        } else {
          Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "Use PulseSync immediately without a Google account. Bluetooth speaker sync, playback routing, Equalizer, and Volume Booster run directly on your phone.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = SlateElevated,
              border = BorderStroke(1.dp, SlateBorder),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                AuthFeatureRow(
                  icon = Icons.Rounded.BluetoothAudio,
                  tint = PulseAmber,
                  label = "Real-time multi-brand Bluetooth speaker sync & one-click playback",
                )
                AuthFeatureRow(
                  icon = Icons.Rounded.Equalizer,
                  tint = SyncEmerald,
                  label = "Full 5-band Equalizer, Volume Booster & per-speaker delay controls",
                )
                AuthFeatureRow(
                  icon = Icons.Rounded.Save,
                  tint = AcousticCyan,
                  label = "Settings saved locally on this device (you can sign in later anytime)",
                )
              }
            }

            Button(
              onClick = onContinueOffline,
              modifier =
                Modifier.fillMaxWidth()
                  .height(54.dp)
                  .minimumInteractiveComponentSize()
                  .testTag("continue_offline_button"),
              shape = RoundedCornerShape(16.dp),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = PulseAmber,
                  contentColor = StudioObsidian,
                ),
            ) {
              Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
              )
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = stringResource(R.string.auth_continue_offline),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun AuthFeatureRow(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  tint: androidx.compose.ui.graphics.Color,
  label: String,
) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(18.dp),
    )
    Spacer(modifier = Modifier.width(10.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}
