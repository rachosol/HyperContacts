package com.example.audio

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ActiveRecordingState(
  val isRecording: Boolean = false,
  val phoneNumber: String = "",
  val contactName: String? = null,
  val isOutgoing: Boolean = false,
  val elapsedSeconds: Int = 0,
  val amplitudes: List<Float> = emptyList(),
  val filePath: String = "",
  val activeAudioSource: Int = MediaRecorder.AudioSource.UNPROCESSED,
  val capturedViaAccessibility: Boolean = false,
)

data class PlaybackState(
  val playingRecordingId: Long? = null,
  val isPlaying: Boolean = false,
  val currentPositionMs: Int = 0,
  val durationMs: Int = 0,
  val speed: Float = 1f,
  val isSpeakerOutput: Boolean = true,
  val isVoiceBoostEnabled: Boolean = false,
)

internal interface RecorderBackend {
  fun start(audioSource: Int, outputFile: File)

  fun maxAmplitude(): Int

  fun stopAndRelease()
}

internal class AndroidMediaRecorderBackend(private val recorderContext: Context) : RecorderBackend {
  private var mediaRecorder: MediaRecorder? = null

  override fun start(audioSource: Int, outputFile: File) {
    val mr =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        MediaRecorder(recorderContext)
      } else {
        @Suppress("DEPRECATION") MediaRecorder()
      }

    try {
      mr.setAudioSource(audioSource)
      mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
      mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
      mr.setAudioSamplingRate(SAMPLE_RATE_HZ)
      mr.setAudioEncodingBitRate(BIT_RATE_BPS)
      mr.setOutputFile(outputFile.absolutePath)
    } catch (e: Exception) {
      Log.e(
        TAG,
        "MediaRecorder configuration failed for source=${CallAudioManager.audioSourceName(audioSource)}",
        e,
      )
      runCatching { mr.release() }
      throw e
    }

    try {
      mr.prepare()
    } catch (e: Exception) {
      Log.e(
        TAG,
        "MediaRecorder.prepare() failed for source=${CallAudioManager.audioSourceName(audioSource)}",
        e,
      )
      runCatching { mr.reset() }
      runCatching { mr.release() }
      throw e
    }

    try {
      mr.start()
    } catch (e: Exception) {
      Log.e(
        TAG,
        "MediaRecorder.start() failed for source=${CallAudioManager.audioSourceName(audioSource)}",
        e,
      )
      runCatching { mr.reset() }
      runCatching { mr.release() }
      throw e
    }

    mediaRecorder = mr
    Log.i(
      TAG,
      "MediaRecorder started cleanly (ctx=${recorderContext.javaClass.simpleName}, source=${CallAudioManager.audioSourceName(audioSource)}) -> ${outputFile.name}",
    )
  }

  override fun maxAmplitude(): Int =
    try {
      mediaRecorder?.maxAmplitude ?: 0
    } catch (e: Exception) {
      Log.w(TAG, "Failed reading maxAmplitude()", e)
      0
    }

  override fun stopAndRelease() {
    val mr = mediaRecorder ?: return
    mediaRecorder = null
    try {
      mr.stop()
    } catch (e: Exception) {
      Log.w(TAG, "MediaRecorder.stop() threw exception (short or interrupted capture)", e)
    } finally {
      try {
        mr.reset()
      } catch (e: Exception) {
        Log.w(TAG, "MediaRecorder.reset() threw exception", e)
      }
      try {
        mr.release()
      } catch (e: Exception) {
        Log.e(TAG, "MediaRecorder.release() threw exception", e)
      }
    }
  }

  companion object {
    private const val TAG = "CallAudioManager"
    const val SAMPLE_RATE_HZ = 44100
    const val BIT_RATE_BPS = 128000
  }
}

class CallAudioManager internal constructor(
  private val context: Context,
  private val scope: CoroutineScope,
  private val backendFactory: (Context) -> RecorderBackend,
  private val amplitudeVerifyWindowMs: Long = AMPLITUDE_VERIFY_WINDOW_MS,
  private val pollIntervalMs: Long = AMPLITUDE_POLL_INTERVAL_MS,
) {

  constructor(context: Context, scope: CoroutineScope) : this(
    context = context,
    scope = scope,
    backendFactory = { recorderCtx -> HybridCallRecorderBackend(recorderCtx) },
  )

  private var activeBackend: RecorderBackend? = null
  private var activeRecorderContext: Context = context
  private var activeSourcePriority: List<Int> = AUDIO_SOURCE_PRIORITY
  private var recordingMonitorJob: Job? = null
  private var recordingStartMs: Long = 0L
  private var currentSourceIndex: Int = 0
  private val recorderLock = Any()

  private var player: MediaPlayer? = null
  private var loudnessEnhancer: LoudnessEnhancer? = null
  private var activePlaybackFilePath: String? = null
  private var playbackTimerJob: Job? = null

  private val _recordingState = MutableStateFlow(ActiveRecordingState())
  val recordingState: StateFlow<ActiveRecordingState> = _recordingState.asStateFlow()

  private val _playbackState = MutableStateFlow(PlaybackState())
  val playbackState: StateFlow<PlaybackState> = _playbackState.asStateFlow()

  fun startRecording(
    phoneNumber: String,
    contactName: String?,
    announceNotice: Boolean = true,
    isOutgoing: Boolean = false,
    recorderContext: Context = context,
    sourcePriority: List<Int> = AUDIO_SOURCE_PRIORITY,
  ): Result<String> {
    if (_recordingState.value.isRecording) {
      return Result.failure(
        IllegalStateException(context.getString(com.example.R.string.msg_already_recording))
      )
    }

    // Explicit runtime RECORD_AUDIO verification before touching MediaRecorder
    val hasRecordAudio =
      ContextCompat.checkSelfPermission(recorderContext, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasRecordAudio) {
      val msg = context.getString(com.example.R.string.msg_need_mic_record)
      Log.e(TAG, "Cannot start recording: Manifest.permission.RECORD_AUDIO is not granted")
      return Result.failure(SecurityException(msg))
    }

    if (announceNotice) {
      playRecordingNoticeTone()
    }

    activeRecorderContext = recorderContext
    activeSourcePriority = sourcePriority.ifEmpty { AUDIO_SOURCE_PRIORITY }
    val viaAccessibility = recorderContext is AccessibilityService

    val startAttempt =
      startWithSourceFallback(
        startIndex = 0,
        recorderContext = activeRecorderContext,
        sourcePriority = activeSourcePriority,
      )
    if (startAttempt.isFailure) {
      return Result.failure(
        startAttempt.exceptionOrNull()
          ?: IllegalStateException("All MediaRecorder audio sources failed")
      )
    }

    val (startedIndex, startedSource, outputFile) = startAttempt.getOrThrow()
    currentSourceIndex = startedIndex
    recordingStartMs = System.currentTimeMillis()
    _recordingState.value =
      ActiveRecordingState(
        isRecording = true,
        phoneNumber = phoneNumber,
        contactName = contactName,
        isOutgoing = isOutgoing,
        elapsedSeconds = 0,
        amplitudes = emptyList(),
        filePath = outputFile.absolutePath,
        activeAudioSource = startedSource,
        capturedViaAccessibility = viaAccessibility,
      )

    launchRecordingMonitorAndAmplitudeWatchdog()
    return Result.success(outputFile.absolutePath)
  }

  private fun startWithSourceFallback(
    startIndex: Int,
    recorderContext: Context,
    sourcePriority: List<Int>,
  ): Result<Triple<Int, Int, File>> {
    val dir = File(context.filesDir, "recordings").apply { mkdirs() }
    var lastError: Throwable? = null

    for (idx in startIndex until sourcePriority.size) {
      val source = sourcePriority[idx]
      val candidateFile = File(dir, "rec_${System.currentTimeMillis()}_src$idx.m4a")
      val backend = backendFactory(recorderContext)
      try {
        synchronized(recorderLock) {
          backend.start(source, candidateFile)
          activeBackend = backend
        }
        return Result.success(Triple(idx, source, candidateFile))
      } catch (e: Exception) {
        lastError = e
        Log.e(
          TAG,
          "AudioSource ${audioSourceName(source)} failed during prepare/start; trying next fallback",
          e,
        )
        runCatching { backend.stopAndRelease() }
        runCatching { if (candidateFile.exists()) candidateFile.delete() }
      }
    }

    return Result.failure(
      lastError ?: IllegalStateException("Unable to initialize MediaRecorder with any AudioSource")
    )
  }

  private fun launchRecordingMonitorAndAmplitudeWatchdog() {
    recordingMonitorJob?.cancel()
    recordingMonitorJob =
      scope.launch {
        var sourceVerifyElapsedMs = 0L
        var peakRawAmplitudeForCurrentSource = 0

        while (isActive && _recordingState.value.isRecording) {
          delay(pollIntervalMs)
          if (!isActive || !_recordingState.value.isRecording) break

          val rawAmp = synchronized(recorderLock) { activeBackend?.maxAmplitude() ?: 0 }
          if (rawAmp > peakRawAmplitudeForCurrentSource) {
            peakRawAmplitudeForCurrentSource = rawAmp
          }
          sourceVerifyElapsedMs += pollIntervalMs

          // If amplitude remains 0 during the first 1.5s, fall back to the next AudioSource
          if (
            peakRawAmplitudeForCurrentSource == 0 &&
              sourceVerifyElapsedMs >= amplitudeVerifyWindowMs &&
              currentSourceIndex + 1 < activeSourcePriority.size
          ) {
            val failedSource = activeSourcePriority[currentSourceIndex]
            val nextStartIndex = currentSourceIndex + 1
            Log.w(
              TAG,
              "AudioSource ${audioSourceName(failedSource)} captured 0 amplitude for " +
                "${amplitudeVerifyWindowMs}ms; restarting with fallback ${audioSourceName(activeSourcePriority[nextStartIndex])}",
            )
            val oldFilePath = _recordingState.value.filePath
            synchronized(recorderLock) {
              activeBackend?.stopAndRelease()
              activeBackend = null
            }
            runCatching {
              val oldFile = File(oldFilePath)
              if (oldFile.exists()) oldFile.delete()
            }

            val fallbackAttempt =
              startWithSourceFallback(
                startIndex = nextStartIndex,
                recorderContext = activeRecorderContext,
                sourcePriority = activeSourcePriority,
              )
            if (fallbackAttempt.isSuccess) {
              val (nextIdx, nextSource, nextFile) = fallbackAttempt.getOrThrow()
              currentSourceIndex = nextIdx
              sourceVerifyElapsedMs = 0L
              peakRawAmplitudeForCurrentSource = 0
              _recordingState.value =
                _recordingState.value.copy(
                  filePath = nextFile.absolutePath,
                  activeAudioSource = nextSource,
                )
              continue
            } else {
              Log.e(
                TAG,
                "All fallback AudioSources failed after silent capture",
                fallbackAttempt.exceptionOrNull(),
              )
              _recordingState.value = ActiveRecordingState()
              break
            }
          }

          val normalizedAmp = (rawAmp / 32767f).coerceIn(0.08f, 1f)
          val elapsed = ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt()
          val nextAmps = (_recordingState.value.amplitudes + normalizedAmp).takeLast(32)
          _recordingState.value =
            _recordingState.value.copy(elapsedSeconds = elapsed, amplitudes = nextAmps)
        }
      }
  }

  private fun playRecordingNoticeTone() {
    runCatching {
      val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
      tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 260)
      scope.launch {
        delay(350L)
        runCatching { tone.release() }
      }
    }
  }

  fun stopRecording(): CompletedRecording? {
    val current = _recordingState.value
    if (!current.isRecording) return null
    recordingMonitorJob?.cancel()
    recordingMonitorJob = null

    synchronized(recorderLock) {
      activeBackend?.stopAndRelease()
      activeBackend = null
    }

    val file = File(current.filePath)
    val wallDurationSec =
      ((System.currentTimeMillis() - recordingStartMs) / 1000L).toInt().coerceAtLeast(1)
    _recordingState.value = ActiveRecordingState()
    if (!file.exists()) {
      Log.w(TAG, "Stopped recording but output file does not exist: ${current.filePath}")
      return null
    }

    val realDurationSec = probeAudioDurationSeconds(file) ?: wallDurationSec
    val sizeBytes = file.length()
    Log.i(
      TAG,
      "Saved call recording: file=${file.name}, size=${sizeBytes}B (${sizeBytes / 1024} KB), " +
        "duration=${realDurationSec}s, source=${audioSourceName(current.activeAudioSource)}, " +
        "viaAccessibility=${current.capturedViaAccessibility}",
    )
    return CompletedRecording(
      phoneNumber = current.phoneNumber,
      contactName = current.contactName,
      isOutgoing = current.isOutgoing,
      filePath = file.absolutePath,
      durationSeconds = realDurationSec,
      fileSizeBytes = sizeBytes,
    )
  }

  fun togglePlayback(recordingId: Long, filePath: String) {
    val current = _playbackState.value
    if (current.playingRecordingId == recordingId && player != null) {
      if (current.isPlaying) {
        runCatching { player?.pause() }
        playbackTimerJob?.cancel()
        restoreNormalAudioRouting()
        _playbackState.value = current.copy(isPlaying = false)
      } else {
        applyPlaybackAudioRouting(current.isSpeakerOutput)
        runCatching { player?.start() }
        _playbackState.value = current.copy(isPlaying = true)
        startPlaybackTicker()
      }
      return
    }

    startPlaybackInternal(
      recordingId = recordingId,
      filePath = filePath,
      useSpeaker = current.isSpeakerOutput,
      voiceBoostEnabled = current.isVoiceBoostEnabled,
      speed = current.speed,
      startPositionMs = 0,
      autoPlay = true,
    )
  }

  fun togglePlaybackAudioOutput() {
    val current = _playbackState.value
    val nextSpeaker = !current.isSpeakerOutput
    _playbackState.value = current.copy(isSpeakerOutput = nextSpeaker)

    val activeId = current.playingRecordingId
    val activePath = activePlaybackFilePath
    if (activeId != null && activePath != null && player != null) {
      val resumePos = runCatching { player?.currentPosition ?: current.currentPositionMs }
        .getOrDefault(current.currentPositionMs)
      val wasPlaying = current.isPlaying
      startPlaybackInternal(
        recordingId = activeId,
        filePath = activePath,
        useSpeaker = nextSpeaker,
        voiceBoostEnabled = current.isVoiceBoostEnabled,
        speed = current.speed,
        startPositionMs = resumePos,
        autoPlay = wasPlaying,
      )
    }
  }

  fun togglePlaybackVoiceBoost() {
    val current = _playbackState.value
    val nextBoost = !current.isVoiceBoostEnabled
    _playbackState.value = current.copy(isVoiceBoostEnabled = nextBoost)
    val targetGainMb = playbackLoudnessGainMb(nextBoost)
    loudnessEnhancer?.let { enhancer ->
      runCatching {
          enhancer.setTargetGain(targetGainMb)
          enhancer.enabled = true
          Log.i(TAG, "Updated LoudnessEnhancer live gain to +${targetGainMb}mB (boost=$nextBoost)")
        }
        .onFailure { e -> Log.w(TAG, "Failed updating LoudnessEnhancer gain", e) }
    }
  }

  private fun startPlaybackInternal(
    recordingId: Long,
    filePath: String,
    useSpeaker: Boolean,
    voiceBoostEnabled: Boolean,
    speed: Float,
    startPositionMs: Int,
    autoPlay: Boolean,
  ) {
    stopPlaybackInternal(restoreAudio = false, resetSpeakerPreference = false)
    val file = File(filePath)
    if (!file.exists()) {
      Log.w(TAG, "Cannot play recording id=$recordingId: file missing ($filePath)")
      restoreNormalAudioRouting()
      return
    }
    if (autoPlay) {
      applyPlaybackAudioRouting(useSpeaker)
    } else {
      restoreNormalAudioRouting()
    }
    Log.i(
      TAG,
      "Starting playback id=$recordingId file=${file.name} size=${file.length()}B " +
        "output=${if (useSpeaker) "SPEAKER (USAGE_MEDIA + CONTENT_TYPE_MUSIC)" else "EARPIECE (USAGE_VOICE_COMMUNICATION)"} " +
        "loudness=+${playbackLoudnessGainMb(voiceBoostEnabled)}mB",
    )
    runCatching {
        val attributes = buildPlaybackAudioAttributes(useSpeaker = useSpeaker)
        val mp =
          MediaPlayer().apply {
            setAudioAttributes(attributes)
            setDataSource(file.absolutePath)
            setVolume(1.0f, 1.0f)
            setOnErrorListener { _, what, extra ->
              Log.e(TAG, "MediaPlayer playback error id=$recordingId what=$what extra=$extra")
              stopPlayback()
              true
            }
            prepare()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
              playbackParams = playbackParams.setSpeed(speed)
            }
            if (startPositionMs > 0) {
              seekTo(startPositionMs.coerceAtMost(duration.coerceAtLeast(1)))
            }
            setOnCompletionListener { stopPlayback() }
          }
        attachPlaybackLoudnessEnhancer(mp.audioSessionId, voiceBoostEnabled)
        if (autoPlay) {
          mp.start()
        } else if (mp.isPlaying) {
          mp.pause()
        }
        player = mp
        activePlaybackFilePath = file.absolutePath
        val totalMs = mp.duration.coerceAtLeast(1)
        _playbackState.value =
          PlaybackState(
            playingRecordingId = recordingId,
            isPlaying = autoPlay,
            currentPositionMs = startPositionMs.coerceIn(0, totalMs),
            durationMs = totalMs,
            speed = speed,
            isSpeakerOutput = useSpeaker,
            isVoiceBoostEnabled = voiceBoostEnabled,
          )
        if (autoPlay) {
          startPlaybackTicker()
        }
      }
      .onFailure { e ->
        Log.e(TAG, "MediaPlayer failed to play recording id=$recordingId ($filePath)", e)
        releasePlaybackLoudnessEnhancer()
        restoreNormalAudioRouting()
      }
  }

  private fun attachPlaybackLoudnessEnhancer(audioSessionId: Int, voiceBoostEnabled: Boolean) {
    releasePlaybackLoudnessEnhancer()
    val gainMb = playbackLoudnessGainMb(voiceBoostEnabled)
    runCatching {
        loudnessEnhancer =
          LoudnessEnhancer(audioSessionId).apply {
            setTargetGain(gainMb)
            enabled = true
          }
        Log.i(
          TAG,
          "LoudnessEnhancer attached (session=$audioSessionId, targetGain=+${gainMb}mB, boost=$voiceBoostEnabled)",
        )
      }
      .onFailure { e ->
        Log.w(TAG, "Could not attach LoudnessEnhancer on session=$audioSessionId", e)
      }
  }

  private fun releasePlaybackLoudnessEnhancer() {
    val enhancer = loudnessEnhancer ?: return
    loudnessEnhancer = null
    runCatching {
      enhancer.enabled = false
      enhancer.release()
    }
  }

  @Suppress("DEPRECATION")
  internal fun applyPlaybackAudioRouting(useSpeaker: Boolean) {
    val audioManager = context.getSystemService(AudioManager::class.java) ?: return
    runCatching {
        if (useSpeaker) {
          // HyperOS 4 / Android 12+: release communication route lock and switch to MODE_NORMAL
          // so USAGE_MEDIA + CONTENT_TYPE_MUSIC plays cleanly through the bottom loudspeaker.
          audioManager.mode = AudioManager.MODE_NORMAL
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audioManager.clearCommunicationDevice()
          }
          audioManager.isSpeakerphoneOn = true
          Log.i(
            TAG,
            "Playback audio routed to SPEAKER (MODE_NORMAL, clearCommunicationDevice, isSpeakerphoneOn=true, USAGE_MEDIA+CONTENT_TYPE_MUSIC)",
          )
        } else {
          // Private earpiece listening: MODE_IN_COMMUNICATION + TYPE_BUILTIN_EARPIECE
          audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val earpieceDevice =
              audioManager.availableCommunicationDevices.firstOrNull {
                it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
              }
            if (earpieceDevice != null) {
              audioManager.setCommunicationDevice(earpieceDevice)
            }
          }
          audioManager.isSpeakerphoneOn = false
          Log.i(
            TAG,
            "Playback audio routed to EARPIECE (MODE_IN_COMMUNICATION, TYPE_BUILTIN_EARPIECE, USAGE_VOICE_COMMUNICATION)",
          )
        }
      }
      .onFailure { e ->
        Log.w(TAG, "Error configuring playback audio routing (useSpeaker=$useSpeaker)", e)
      }
  }

  @Suppress("DEPRECATION")
  fun restoreNormalAudioRouting() {
    val audioManager = context.getSystemService(AudioManager::class.java) ?: return
    runCatching {
        audioManager.mode = AudioManager.MODE_NORMAL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          audioManager.clearCommunicationDevice()
        }
        audioManager.isSpeakerphoneOn = false
        Log.i(TAG, "Restored AudioManager to MODE_NORMAL and cleared communication device")
      }
      .onFailure { e ->
        Log.w(TAG, "Error restoring normal audio routing", e)
      }
  }

  fun cyclePlaybackSpeed() {
    val nextSpeed =
      when (_playbackState.value.speed) {
        1f -> 1.5f
        1.5f -> 2f
        else -> 1f
      }
    _playbackState.value = _playbackState.value.copy(speed = nextSpeed)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
      runCatching {
        player?.let { mp ->
          val wasPlaying = mp.isPlaying
          mp.playbackParams = mp.playbackParams.setSpeed(nextSpeed)
          if (!wasPlaying) mp.pause()
        }
      }
    }
  }

  fun seekTo(positionMs: Int) {
    runCatching {
      player?.seekTo(positionMs)
      _playbackState.value = _playbackState.value.copy(currentPositionMs = positionMs)
    }
  }

  fun stopPlayback() {
    stopPlaybackInternal(restoreAudio = true, resetSpeakerPreference = false)
  }

  fun stopPlaybackAndResetAudio() {
    stopPlaybackInternal(restoreAudio = true, resetSpeakerPreference = true)
  }

  private fun stopPlaybackInternal(restoreAudio: Boolean, resetSpeakerPreference: Boolean) {
    playbackTimerJob?.cancel()
    releasePlaybackLoudnessEnhancer()
    runCatching {
      player?.stop()
      player?.release()
    }
    player = null
    activePlaybackFilePath = null
    if (restoreAudio) {
      restoreNormalAudioRouting()
    }
    _playbackState.value =
      PlaybackState(
        speed = _playbackState.value.speed,
        isSpeakerOutput = if (resetSpeakerPreference) true else _playbackState.value.isSpeakerOutput,
        isVoiceBoostEnabled =
          if (resetSpeakerPreference) false else _playbackState.value.isVoiceBoostEnabled,
      )
  }

  private fun startPlaybackTicker() {
    playbackTimerJob?.cancel()
    playbackTimerJob =
      scope.launch(Dispatchers.Main) {
        while (isActive && _playbackState.value.isPlaying) {
          val pos = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
          _playbackState.value = _playbackState.value.copy(currentPositionMs = pos)
          delay(150L)
        }
      }
  }

  fun release() {
    recordingMonitorJob?.cancel()
    playbackTimerJob?.cancel()
    synchronized(recorderLock) {
      activeBackend?.stopAndRelease()
      activeBackend = null
    }
    releasePlaybackLoudnessEnhancer()
    runCatching { player?.release() }
    player = null
    activePlaybackFilePath = null
    restoreNormalAudioRouting()
  }

  companion object {
    private const val TAG = "CallAudioManager"
    const val AMPLITUDE_VERIFY_WINDOW_MS = 1500L
    const val AMPLITUDE_POLL_INTERVAL_MS = 150L
    const val PLAYBACK_LOUDNESS_GAIN_MB = 1200
    const val PLAYBACK_LOUDNESS_BOOST_GAIN_MB = 1800

    fun playbackLoudnessGainMb(boostEnabled: Boolean): Int =
      if (boostEnabled) PLAYBACK_LOUDNESS_BOOST_GAIN_MB else PLAYBACK_LOUDNESS_GAIN_MB

    /**
     * Standard fallback priority chain: UNPROCESSED first to bypass hardware AEC/NS echo
     * suppression on HyperOS/Xiaomi, with automatic fallback to VOICE_RECOGNITION, then
     * VOICE_COMMUNICATION / MIC (never uses restricted VOICE_CALL).
     */
    val AUDIO_SOURCE_PRIORITY: List<Int> =
      listOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        MediaRecorder.AudioSource.MIC,
      )

    /**
     * Priority chain used inside [com.example.service.CallRecordingAccessibilityService]:
     * UNPROCESSED primary, with automatic fallback to VOICE_RECOGNITION if unsupported or silent.
     */
    val ACCESSIBILITY_AUDIO_SOURCE_PRIORITY: List<Int> =
      listOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        MediaRecorder.AudioSource.MIC,
      )

    fun buildPlaybackAudioAttributes(useSpeaker: Boolean = true): AudioAttributes =
      AudioAttributes.Builder()
        .setUsage(
          if (useSpeaker) AudioAttributes.USAGE_MEDIA
          else AudioAttributes.USAGE_VOICE_COMMUNICATION
        )
        .setContentType(
          if (useSpeaker) AudioAttributes.CONTENT_TYPE_MUSIC
          else AudioAttributes.CONTENT_TYPE_SPEECH
        )
        .build()

    fun probeAudioDurationSeconds(file: File): Int? {
      if (!file.exists() || file.length() <= 0L) return null
      val retriever = MediaMetadataRetriever()
      return try {
        retriever.setDataSource(file.absolutePath)
        val durationMs =
          retriever
            .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
            ?.toLongOrNull()
        if (durationMs != null && durationMs > 0L) {
          ((durationMs + 500L) / 1000L).toInt().coerceAtLeast(1)
        } else {
          null
        }
      } catch (_: Exception) {
        null
      } finally {
        runCatching { retriever.release() }
      }
    }

    fun audioSourceName(source: Int): String =
      when (source) {
        MediaRecorder.AudioSource.VOICE_RECOGNITION -> "VOICE_RECOGNITION"
        MediaRecorder.AudioSource.UNPROCESSED -> "UNPROCESSED"
        MediaRecorder.AudioSource.VOICE_COMMUNICATION -> "VOICE_COMMUNICATION"
        MediaRecorder.AudioSource.MIC -> "MIC"
        else -> "UNKNOWN($source)"
      }
  }
}

data class CompletedRecording(
  val phoneNumber: String,
  val contactName: String?,
  val isOutgoing: Boolean = false,
  val filePath: String,
  val durationSeconds: Int,
  val fileSizeBytes: Long,
)
