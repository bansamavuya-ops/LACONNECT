package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Build
import android.os.Process
import com.example.model.AudioTrackOption
import com.example.model.EqualizerPreset
import com.example.model.PowerProfile
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MultiSpeakerAudioEngine(private val context: Context) {

  companion object {
    private const val SAMPLE_RATE = 48_000
    private const val SPECTRUM_BARS = 18
    val EQ_BAND_LABELS = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

    val BUILT_IN_TRACKS =
      listOf(
        AudioTrackOption(
          id = "horizon_drift",
          title = "Horizon Drift",
          subtitle = "Warm Analog Synth & Sub • 120 BPM",
          bpm = 120,
        ),
        AudioTrackOption(
          id = "sub_harmonic",
          title = "Sub-Harmonic Pulse",
          subtitle = "Deep Bass & Chord Pad • 110 BPM",
          bpm = 110,
        ),
        AudioTrackOption(
          id = "crystal_glass",
          title = "Crystal Glass",
          subtitle = "Spatial Pluck & Shimmer • 96 BPM",
          bpm = 96,
        ),
      )
  }

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  private val audioManager = context.getSystemService(AudioManager::class.java)

  private val _isPlaying = MutableStateFlow(false)
  val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

  private val _selectedTrack = MutableStateFlow(BUILT_IN_TRACKS.first())
  val selectedTrack: StateFlow<AudioTrackOption> = _selectedTrack.asStateFlow()

  private val _spectrumLevels = MutableStateFlow(List(SPECTRUM_BARS) { 0.08f })
  val spectrumLevels: StateFlow<List<Float>> = _spectrumLevels.asStateFlow()

  private val _positionMs = MutableStateFlow(0L)
  val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

  private val _durationMs = MutableStateFlow(0L)
  val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

  @Volatile private var masterVolume: Float = 0.85f
  @Volatile private var bassTrim: Float = 0.5f
  @Volatile private var clarityTrim: Float = 0.55f
  @Volatile private var eqBandsDb: List<Float> = EqualizerPreset.FLAT.bandsDb
  @Volatile private var volumeBoostEnabled: Boolean = false
  @Volatile private var volumeBoostStrength: Float = 0.35f
  @Volatile private var routeOutputMultiplier: Float = 1.0f
  @Volatile private var currentPowerProfile: PowerProfile = PowerProfile.LOW_LATENCY

  private var synthThreadJob: Job? = null
  private var mediaPlayer: MediaPlayer? = null
  private var progressJob: Job? = null
  private var audioFocusRequest: AudioFocusRequest? = null
  private var hardwareEqualizer: Equalizer? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null

  private val audioFocusListener =
    AudioManager.OnAudioFocusChangeListener { focusChange ->
      if (
        focusChange == AudioManager.AUDIOFOCUS_LOSS ||
          focusChange == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT
      ) {
        pause()
      }
    }

  fun setPowerProfile(profile: PowerProfile) {
    currentPowerProfile = profile
  }

  fun setMasterVolume(volume: Float) {
    masterVolume = volume.coerceIn(0f, 1f)
    applyMediaPlayerVolume()
  }

  fun setToneTrim(bass: Float, clarity: Float) {
    bassTrim = bass.coerceIn(0f, 1f)
    clarityTrim = clarity.coerceIn(0f, 1f)
  }

  fun setEqualizerBands(bandsDb: List<Float>) {
    if (bandsDb.size == 5) {
      eqBandsDb = bandsDb.map { it.coerceIn(-12f, 12f) }
      applyHardwareEqualizer()
    }
  }

  fun setVolumeBooster(enabled: Boolean, strength: Float) {
    volumeBoostEnabled = enabled
    volumeBoostStrength = strength.coerceIn(0f, 1f)
    applyHardwareLoudnessEnhancer()
  }

  fun setPlaybackRouteGain(multiplier: Float) {
    routeOutputMultiplier = multiplier.coerceIn(0f, 1f)
    applyMediaPlayerVolume()
  }

  fun selectBuiltInTrack(trackId: String) {
    val track = BUILT_IN_TRACKS.firstOrNull { it.id == trackId } ?: BUILT_IN_TRACKS.first()
    val wasPlaying = _isPlaying.value
    stopInternal()
    _selectedTrack.value = track
    _positionMs.value = 0L
    _durationMs.value = 0L
    if (wasPlaying) play()
  }

  fun selectLocalAudioFile(uri: Uri, displayName: String) {
    val wasPlaying = _isPlaying.value
    stopInternal()
    _selectedTrack.value =
      AudioTrackOption(
        id = "local_${uri.hashCode()}",
        title = displayName,
        subtitle = "Local Audio File • Multi-Speaker Route",
        bpm = 115,
        isLocalFile = true,
        localUri = uri,
      )
    _positionMs.value = 0L
    if (wasPlaying) play()
  }

  fun togglePlayPause(): Boolean {
    return if (_isPlaying.value) {
      pause()
      false
    } else {
      play()
      true
    }
  }

  fun play() {
    if (_isPlaying.value) return
    requestAudioFocus()
    val track = _selectedTrack.value
    if (track.isLocalFile && track.localUri != null) {
      startLocalMediaPlayer(track.localUri)
    } else {
      startLowLatencySynthEngine(track)
    }
  }

  fun pause() {
    if (!_isPlaying.value) return
    _isPlaying.value = false
    synthThreadJob?.cancel()
    synthThreadJob = null
    mediaPlayer?.let { player ->
      if (player.isPlaying) player.pause()
    }
    progressJob?.cancel()
    _spectrumLevels.value = List(SPECTRUM_BARS) { 0.06f }
  }

  fun seekTo(positionMs: Long) {
    val player = mediaPlayer ?: return
    try {
      player.seekTo(positionMs.toInt())
      _positionMs.value = positionMs
    } catch (_: IllegalStateException) {}
  }

  fun playSyncCalibrationPulse() {
    scope.launch(Dispatchers.Default) {
      val durationSamples = (SAMPLE_RATE * 0.22).toInt()
      val buffer = ShortArray(durationSamples * 2)
      for (i in 0 until durationSamples) {
        val t = i.toDouble() / SAMPLE_RATE
        val env = sin(PI * i / durationSamples).toFloat()
        val freq = if (i < durationSamples / 2) 880.0 else 1320.0
        val sample = (sin(2.0 * PI * freq * t) * env * masterVolume * 0.55f * 32767.0).toInt()
          .coerceIn(-32767, 32767)
          .toShort()
        buffer[i * 2] = sample
        buffer[i * 2 + 1] = sample
      }

      val track = createAudioTrack(buffer.size * 2) ?: return@launch
      try {
        track.play()
        track.write(buffer, 0, buffer.size)
        delay(240)
        track.stop()
      } catch (_: Throwable) {
      } finally {
        track.release()
      }
    }
  }

  private fun startLocalMediaPlayer(uri: Uri) {
    try {
      val player =
        mediaPlayer
          ?: MediaPlayer().apply {
            setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            )
            setDataSource(context, uri)
            isLooping = true
            prepare()
          }
      mediaPlayer = player
      applyMediaPlayerVolume()
      attachAudioEffects(player.audioSessionId)
      _durationMs.value = player.duration.toLong().coerceAtLeast(0L)
      player.start()
      _isPlaying.value = true

      progressJob?.cancel()
      progressJob =
        scope.launch {
          var tick = 0
          while (isActive && _isPlaying.value) {
            try {
              _positionMs.value = player.currentPosition.toLong()
            } catch (_: IllegalStateException) {}
            tick++
            val boostScale =
              if (volumeBoostEnabled) 1f + volumeBoostStrength * 0.35f else 1f
            val bars =
              List(SPECTRUM_BARS) { idx ->
                val bandWeight = bandGainForVisualizerBar(idx)
                val wave =
                  abs(sin((tick * 0.28 + idx * 0.45))).toFloat() *
                    (0.42f + 0.5f * masterVolume * routeOutputMultiplier) *
                    bandWeight *
                    boostScale
                wave.coerceIn(0.06f, 1.0f)
              }
            _spectrumLevels.value = bars
            delay(45L)
          }
        }
    } catch (_: Throwable) {
      _selectedTrack.value = BUILT_IN_TRACKS.first()
      startLowLatencySynthEngine(_selectedTrack.value)
    }
  }

  private fun startLowLatencySynthEngine(track: AudioTrackOption) {
    synthThreadJob?.cancel()
    _isPlaying.value = true

    synthThreadJob =
      scope.launch(Dispatchers.Default) {
        Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO)
        val minBufBytes =
          AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_STEREO,
            AudioFormat.ENCODING_PCM_16BIT,
          )
        val frameScale = if (currentPowerProfile == PowerProfile.LOW_LATENCY) 1 else 2
        val bufferBytes = (minBufBytes.coerceAtLeast(2048)) * frameScale
        val audioTrack = createAudioTrack(bufferBytes)
        if (audioTrack == null) {
          _isPlaying.value = false
          return@launch
        }

        attachAudioEffects(audioTrack.audioSessionId)

        val stereoShorts = ShortArray(1024 * 2)
        var sampleIndex = 0L
        var uiThrottleCounter = 0

        val chordProgression =
          when (track.id) {
            "sub_harmonic" ->
              arrayOf(
                doubleArrayOf(65.41, 130.81, 196.00, 233.08),
                doubleArrayOf(58.27, 116.54, 174.61, 207.65),
                doubleArrayOf(51.91, 103.83, 155.56, 196.00),
                doubleArrayOf(49.00, 98.00, 146.83, 185.00),
              )
            "crystal_glass" ->
              arrayOf(
                doubleArrayOf(110.0, 220.0, 329.63, 440.0),
                doubleArrayOf(87.31, 174.61, 261.63, 349.23),
                doubleArrayOf(130.81, 261.63, 329.63, 493.88),
                doubleArrayOf(98.00, 196.00, 293.66, 392.00),
              )
            else ->
              arrayOf(
                doubleArrayOf(73.42, 146.83, 220.00, 261.63),
                doubleArrayOf(98.00, 196.00, 246.94, 329.63),
                doubleArrayOf(65.41, 130.81, 196.00, 246.94),
                doubleArrayOf(55.00, 110.00, 164.81, 220.00),
              )
          }

        val samplesPerBeat = (SAMPLE_RATE * 60.0 / track.bpm).toLong()

        try {
          audioTrack.play()
          while (isActive && _isPlaying.value) {
            val bands = eqBandsDb
            val subEqGain = dbToLinear(bands.getOrElse(0) { 0f })
            val lowMidEqGain = dbToLinear(bands.getOrElse(1) { 0f })
            val midEqGain = dbToLinear(bands.getOrElse(2) { 0f })
            val presenceEqGain = dbToLinear(bands.getOrElse(3) { 0f })
            val airEqGain = dbToLinear(bands.getOrElse(4) { 0f })

            val boostGain =
              if (volumeBoostEnabled) 1.0 + volumeBoostStrength * 1.45 else 1.0
            val vol = masterVolume * routeOutputMultiplier * 0.42f
            val bassWeight = (0.55 + bassTrim * 0.85) * subEqGain
            val clarityWeight = (0.25 + clarityTrim * 0.65) * presenceEqGain

            var rmsAccum = 0.0
            for (frame in 0 until 1024) {
              val globalBeat = (sampleIndex / samplesPerBeat).toInt()
              val beatPhase = (sampleIndex % samplesPerBeat).toDouble() / samplesPerBeat
              val chord = chordProgression[(globalBeat / 2) % chordProgression.size]
              val t = sampleIndex.toDouble() / SAMPLE_RATE

              val kickEnv = kotlin.math.exp(-beatPhase * 5.5)
              val subBass = sin(2.0 * PI * chord[0] * t) * bassWeight * (0.55 + 0.45 * kickEnv)

              val pad =
                (sin(2.0 * PI * chord[1] * t) * lowMidEqGain +
                  0.65 * sin(2.0 * PI * chord[2] * t) * midEqGain +
                  0.45 * sin(2.0 * PI * chord[3] * t) * clarityWeight) * 0.30

              val shimmer =
                sin(2.0 * PI * (chord[3] * 2.0) * t) *
                  clarityWeight *
                  airEqGain *
                  0.16 *
                  kotlin.math.exp(-((beatPhase * 2.0) % 1.0) * 4.0)

              val rawLeft = (subBass + pad + shimmer) * vol * boostGain
              val rawRight = (subBass + pad * 0.96 - shimmer * 0.85) * vol * boostGain

              // Soft-clipping limiter keeps boosted volume clean without harsh distortion
              val left = if (volumeBoostEnabled) tanh(rawLeft) * 0.95 else rawLeft.coerceIn(-0.95, 0.95)
              val right = if (volumeBoostEnabled) tanh(rawRight) * 0.95 else rawRight.coerceIn(-0.95, 0.95)

              rmsAccum += (left * left + right * right) * 0.5
              stereoShorts[frame * 2] = (left * 32767.0).toInt().toShort()
              stereoShorts[frame * 2 + 1] = (right * 32767.0).toInt().toShort()
              sampleIndex++
            }

            audioTrack.write(stereoShorts, 0, stereoShorts.size)

            uiThrottleCounter++
            if (uiThrottleCounter % 2 == 0) {
              val rms = kotlin.math.sqrt(rmsAccum / 1024.0).toFloat().coerceIn(0.05f, 1f)
              val phase = (sampleIndex.toDouble() / SAMPLE_RATE) * 4.0
              _spectrumLevels.value =
                List(SPECTRUM_BARS) { bar ->
                  val eqWeight = bandGainForVisualizerBar(bar)
                  val shape =
                    (0.42f + 0.58f * abs(sin(phase + bar * 0.52)).toFloat()) *
                      (rms * 2.2f).coerceIn(0.12f, 1.0f) *
                      eqWeight
                  shape.coerceIn(0.06f, 1.0f)
                }
              _positionMs.value = (sampleIndex * 1000L) / SAMPLE_RATE
            }
          }
        } catch (_: Throwable) {
        } finally {
          releaseAudioEffects()
          try {
            audioTrack.stop()
          } catch (_: IllegalStateException) {}
          audioTrack.release()
        }
      }
  }

  private fun attachAudioEffects(sessionId: Int) {
    releaseAudioEffects()
    if (sessionId == AudioManager.ERROR) return
    try {
      hardwareEqualizer =
        Equalizer(0, sessionId).apply {
          enabled = true
        }
      applyHardwareEqualizer()
    } catch (_: Throwable) {
      hardwareEqualizer = null
    }
    try {
      loudnessEnhancer =
        LoudnessEnhancer(sessionId).apply {
          enabled = volumeBoostEnabled
        }
      applyHardwareLoudnessEnhancer()
    } catch (_: Throwable) {
      loudnessEnhancer = null
    }
  }

  private fun applyHardwareEqualizer() {
    val eq = hardwareEqualizer ?: return
    try {
      val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)
      val range = eq.bandLevelRange
      val minMb = range[0].toInt()
      val maxMb = range[1].toInt()
      for (b in 0 until bandCount) {
        val mappedIdx = ((b.toFloat() / bandCount.coerceAtLeast(1)) * eqBandsDb.size).toInt().coerceIn(0, 4)
        val millibels = (eqBandsDb[mappedIdx] * 100f).toInt().coerceIn(minMb, maxMb)
        eq.setBandLevel(b.toShort(), millibels.toShort())
      }
    } catch (_: Throwable) {}
  }

  private fun applyHardwareLoudnessEnhancer() {
    val enhancer = loudnessEnhancer ?: return
    try {
      enhancer.enabled = volumeBoostEnabled
      enhancer.setTargetGain(
        if (volumeBoostEnabled) (volumeBoostStrength * 1200f).toInt() else 0
      )
    } catch (_: Throwable) {}
  }

  private fun releaseAudioEffects() {
    try {
      hardwareEqualizer?.release()
    } catch (_: Throwable) {}
    hardwareEqualizer = null
    try {
      loudnessEnhancer?.release()
    } catch (_: Throwable) {}
    loudnessEnhancer = null
  }

  private fun applyMediaPlayerVolume() {
    val effective = (masterVolume * routeOutputMultiplier).coerceIn(0f, 1f)
    try {
      mediaPlayer?.setVolume(effective, effective)
    } catch (_: IllegalStateException) {}
  }

  private fun dbToLinear(db: Float): Double = 10.0.pow((db / 20.0)).coerceIn(0.25, 3.2)

  private fun bandGainForVisualizerBar(barIndex: Int): Float {
    val bandIdx = (barIndex * 5 / SPECTRUM_BARS).coerceIn(0, 4)
    val db = eqBandsDb.getOrElse(bandIdx) { 0f }
    return (1f + db / 24f).coerceIn(0.55f, 1.45f)
  }

  private fun createAudioTrack(bufferBytes: Int): AudioTrack? {
    return try {
      val builder =
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setSampleRate(SAMPLE_RATE)
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()
          )
          .setTransferMode(AudioTrack.MODE_STREAM)
          .setBufferSizeInBytes(bufferBytes)

      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        builder.setPerformanceMode(
          if (currentPowerProfile == PowerProfile.LOW_LATENCY) {
            AudioTrack.PERFORMANCE_MODE_LOW_LATENCY
          } else {
            AudioTrack.PERFORMANCE_MODE_POWER_SAVING
          }
        )
      }
      builder.build()
    } catch (_: Throwable) {
      null
    }
  }

  private fun requestAudioFocus() {
    val am = audioManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val req =
        audioFocusRequest
          ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
              AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            )
            .setOnAudioFocusChangeListener(audioFocusListener)
            .build()
            .also { audioFocusRequest = it }
      am.requestAudioFocus(req)
    } else {
      @Suppress("DEPRECATION")
      am.requestAudioFocus(
        audioFocusListener,
        AudioManager.STREAM_MUSIC,
        AudioManager.AUDIOFOCUS_GAIN,
      )
    }
  }

  private fun stopInternal() {
    _isPlaying.value = false
    synthThreadJob?.cancel()
    synthThreadJob = null
    progressJob?.cancel()
    progressJob = null
    releaseAudioEffects()
    mediaPlayer?.let {
      try {
        if (it.isPlaying) it.stop()
      } catch (_: IllegalStateException) {}
      it.release()
    }
    mediaPlayer = null
    _spectrumLevels.value = List(SPECTRUM_BARS) { 0.06f }
  }

  fun release() {
    stopInternal()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      audioFocusRequest?.let { audioManager?.abandonAudioFocusRequest(it) }
    } else {
      @Suppress("DEPRECATION")
      audioManager?.abandonAudioFocus(audioFocusListener)
    }
    scope.cancel()
  }
}
