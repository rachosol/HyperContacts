package com.example

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaRecorder
import android.provider.Settings
import android.telecom.Call
import android.telecom.CallAudioState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.audio.ActiveRecordingState
import com.example.audio.AndroidMediaRecorderBackend
import com.example.audio.CallAudioManager
import com.example.audio.PlaybackState
import com.example.audio.RecorderBackend
import com.example.audio.VoiceBandPassFilter
import com.example.audio.VoiceGainCompressor
import com.example.data.local.CallRecordingEntity
import com.example.data.preferences.PrivacySettings
import android.app.NotificationManager
import com.example.service.ActiveInCallUiState
import com.example.service.CallNotificationActionType
import com.example.service.CallRecordingAccessibilityService
import com.example.service.HyperCallScreeningService
import com.example.service.HyperInCallService
import com.example.service.InCallPhase
import com.example.service.isCallStateRecordable
import com.example.service.isPhaseRecordable
import com.example.service.resolveCallNotificationSpec
import com.example.ui.AiDiagnosticUiState
import com.example.ui.CallLogFilter
import com.example.ui.screens.InCallScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.formatRecordingFileSize
import com.example.ui.theme.HyperContactsTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CallRecordingEngineRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var testScope: CoroutineScope

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    testScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  }

  @After
  fun tearDown() {
    testScope.cancel()
  }

  @Test
  fun `manifest declares microphone foreground service permissions, HyperInCallService, and CallRecordingAccessibilityService`() {
    val pm = context.packageManager
    val permInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
    val requested = permInfo.requestedPermissions?.toSet().orEmpty()

    assertTrue(Manifest.permission.FOREGROUND_SERVICE in requested)
    assertTrue(Manifest.permission.FOREGROUND_SERVICE_MICROPHONE in requested)
    assertTrue(Manifest.permission.FOREGROUND_SERVICE_PHONE_CALL in requested)
    assertTrue(Manifest.permission.RECORD_AUDIO in requested)
    assertTrue(Manifest.permission.MODIFY_AUDIO_SETTINGS in requested)

    val servicePkg =
      pm.getPackageInfo(
        context.packageName,
        PackageManager.GET_SERVICES or PackageManager.GET_META_DATA,
      )
    val inCallService =
      servicePkg.services?.firstOrNull { it.name == "com.example.service.HyperInCallService" }
    assertNotNull(inCallService)
    assertTrue((inCallService!!.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0)
    assertTrue((inCallService.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL) != 0)

    val a11yService =
      servicePkg.services?.firstOrNull {
        it.name == "com.example.service.CallRecordingAccessibilityService"
      }
    assertNotNull(a11yService)
    assertEquals(Manifest.permission.BIND_ACCESSIBILITY_SERVICE, a11yService!!.permission)
    assertTrue((a11yService.foregroundServiceType and ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) != 0)
    assertNotNull(a11yService.metaData)
    assertTrue(a11yService.metaData.containsKey("android.accessibilityservice.accessibilityservice"))
  }

  @Test
  fun `audio source priority chain starts with UNPROCESSED and falls back to VOICE_RECOGNITION excluding VOICE_CALL`() {
    val expected =
      listOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
        MediaRecorder.AudioSource.VOICE_COMMUNICATION,
        MediaRecorder.AudioSource.MIC,
      )
    assertEquals(expected, CallAudioManager.AUDIO_SOURCE_PRIORITY)
    assertEquals(expected, CallAudioManager.ACCESSIBILITY_AUDIO_SOURCE_PRIORITY)
    assertFalse(MediaRecorder.AudioSource.VOICE_CALL in CallAudioManager.AUDIO_SOURCE_PRIORITY)
    assertEquals(1500L, CallAudioManager.AMPLITUDE_VERIFY_WINDOW_MS)
    assertEquals(44100, AndroidMediaRecorderBackend.SAMPLE_RATE_HZ)
    assertEquals(128000, AndroidMediaRecorderBackend.BIT_RATE_BPS)
  }

  @Test
  fun `MediaPlayer playback AudioAttributes switch between USAGE_MEDIA+CONTENT_TYPE_MUSIC speaker and USAGE_VOICE_COMMUNICATION earpiece and LoudnessEnhancer uses +1200 or +1800 mB`() {
    val speakerAttrs = CallAudioManager.buildPlaybackAudioAttributes(useSpeaker = true)
    assertEquals(AudioAttributes.USAGE_MEDIA, speakerAttrs.usage)
    assertEquals(AudioAttributes.CONTENT_TYPE_MUSIC, speakerAttrs.contentType)

    val earpieceAttrs = CallAudioManager.buildPlaybackAudioAttributes(useSpeaker = false)
    assertEquals(AudioAttributes.USAGE_VOICE_COMMUNICATION, earpieceAttrs.usage)
    assertEquals(AudioAttributes.CONTENT_TYPE_SPEECH, earpieceAttrs.contentType)

    assertEquals(1200, CallAudioManager.PLAYBACK_LOUDNESS_GAIN_MB)
    assertEquals(1800, CallAudioManager.PLAYBACK_LOUDNESS_BOOST_GAIN_MB)
    assertEquals(1200, CallAudioManager.playbackLoudnessGainMb(boostEnabled = false))
    assertEquals(1800, CallAudioManager.playbackLoudnessGainMb(boostEnabled = true))
  }

  @Test
  fun `VoiceBandPassFilter attenuates 60 Hz rumble and 10 kHz hiss while passing 1 kHz speech`() {
    val sampleRate = 44100.0
    fun measureSteadyStatePeak(freqHz: Double): Float {
      val filter = VoiceBandPassFilter(sampleRateHz = sampleRate)
      var peak = 0f
      for (n in 0 until 8820) { // 200 ms
        val x = (1000.0 * kotlin.math.sin(2.0 * kotlin.math.PI * freqHz * n / sampleRate)).toFloat()
        val y = filter.processSample(x)
        if (n >= 4410) {
          peak = maxOf(peak, kotlin.math.abs(y))
        }
      }
      return peak
    }

    val peak60Hz = measureSteadyStatePeak(60.0)
    val peak1kHz = measureSteadyStatePeak(1000.0)
    val peak10kHz = measureSteadyStatePeak(10000.0)

    assertTrue("Expected 60 Hz rumble strongly attenuated (< 100), got $peak60Hz", peak60Hz < 100f)
    assertTrue("Expected 1 kHz speech near unity (> 850), got $peak1kHz", peak1kHz > 850f)
    assertTrue("Expected 10 kHz hiss strongly attenuated (< 200), got $peak10kHz", peak10kHz < 200f)
  }

  @Test
  fun `VoiceGainCompressor applies 8x-12x remote boost, 1_2x-1_5x near-end gain, and 85 percent tanh soft-clipping`() {
    assertEquals(0.85f, VoiceGainCompressor.SOFT_KNEE_RATIO, 0.001f)
    val compressor = VoiceGainCompressor(sampleRateHz = 44100)

    // Verify dual-threshold gain curve directly
    assertEquals(1.0f, compressor.computeDesiredGain(25f), 0.001f)
    val remoteLowGain = compressor.computeDesiredGain(100f)
    val remoteMidGain = compressor.computeDesiredGain(1200f)
    val nearGain = compressor.computeDesiredGain(5000f)
    assertTrue("Expected remote low gain in 8x..12x, got $remoteLowGain", remoteLowGain in 8.0f..12.0f)
    assertTrue("Expected remote mid gain in 8x..12x, got $remoteMidGain", remoteMidGain in 8.0f..12.0f)
    assertTrue("Expected near-end voice gain in 1.2x..1.5x, got $nearGain", nearGain in 1.2f..1.5f)

    // Helper generating a 1 kHz in-band voice sine wave (44.1 kHz sample rate)
    fun sineVoiceBlock(amplitude: Int, startSample: Int, length: Int = 2048): ShortArray =
      ShortArray(length) { i ->
        val sampleIdx = startSample + i
        (amplitude * kotlin.math.sin(2.0 * kotlin.math.PI * 1000.0 * sampleIdx / 44100.0))
          .toInt()
          .toShort()
      }

    // 1. Quiet remote voice (~800 peak -> ~565 RMS) gets boosted aggressively (~8x-11x) after release ramp
    var boostedRemotePeak = 0
    var cursor = 0
    repeat(12) { // ~550 ms so smooth 150 ms release converges
      val block = sineVoiceBlock(amplitude = 800, startSample = cursor)
      cursor += block.size
      val rawPeak = compressor.processPcm16InPlace(block, block.size)
      assertTrue(rawPeak in 780..800)
      boostedRemotePeak = maxOf(boostedRemotePeak, block.maxOf { kotlin.math.abs(it.toInt()) })
    }
    assertTrue(
      "Expected quiet remote speech (~800) boosted aggressively (>= 6000), got $boostedRemotePeak",
      boostedRemotePeak >= 6000,
    )

    // 2. Sudden loud near-end voice (~26000 peak -> ~18380 RMS) attacks fast (~10 ms) & stays under Short.MAX_VALUE via tanh limiter
    var lastLoudMax = 0
    repeat(3) {
      val loudBlock = sineVoiceBlock(amplitude = 26000, startSample = cursor)
      cursor += loudBlock.size
      compressor.processPcm16InPlace(loudBlock, loudBlock.size)
      assertTrue(loudBlock.all { kotlin.math.abs(it.toInt()) < Short.MAX_VALUE })
      lastLoudMax = loudBlock.maxOf { kotlin.math.abs(it.toInt()) }
    }
    assertTrue(
      "Expected loud near-end voice smoothly limited below Short.MAX_VALUE, got $lastLoudMax",
      lastLoudMax in 25000 until Short.MAX_VALUE.toInt(),
    )
  }

  @Test
  fun `CallAudioManager applies speaker and earpiece routing modes, toggles voice boost, and restores MODE_NORMAL on cleanup`() {
    val audioManager = context.getSystemService(AudioManager::class.java)
    assertNotNull(audioManager)
    val callAudio =
      CallAudioManager(
        context = context,
        scope = testScope,
        backendFactory = { FakeRecorderBackend(amplitudeBySource = emptyMap()) },
      )

    // Defaults: speaker output ON, extra voice boost OFF
    assertTrue(callAudio.playbackState.value.isSpeakerOutput)
    assertFalse(callAudio.playbackState.value.isVoiceBoostEnabled)

    callAudio.applyPlaybackAudioRouting(useSpeaker = true)
    assertEquals(AudioManager.MODE_NORMAL, audioManager!!.mode)
    @Suppress("DEPRECATION")
    assertTrue(audioManager.isSpeakerphoneOn)

    callAudio.applyPlaybackAudioRouting(useSpeaker = false)
    assertEquals(AudioManager.MODE_IN_COMMUNICATION, audioManager.mode)
    @Suppress("DEPRECATION")
    assertFalse(audioManager.isSpeakerphoneOn)

    callAudio.restoreNormalAudioRouting()
    assertEquals(AudioManager.MODE_NORMAL, audioManager.mode)
    @Suppress("DEPRECATION")
    assertFalse(audioManager.isSpeakerphoneOn)

    // Toggling output & voice boost updates PlaybackState
    callAudio.togglePlaybackAudioOutput()
    assertFalse(callAudio.playbackState.value.isSpeakerOutput)
    callAudio.togglePlaybackVoiceBoost()
    assertTrue(callAudio.playbackState.value.isVoiceBoostEnabled)
    callAudio.stopPlaybackAndResetAudio()
    assertTrue(callAudio.playbackState.value.isSpeakerOutput)
    assertFalse(callAudio.playbackState.value.isVoiceBoostEnabled)
    assertEquals(AudioManager.MODE_NORMAL, audioManager.mode)
  }

  @Test
  fun `formatRecordingFileSize formats exact KB and MB sizes`() {
    assertEquals("0 KB", formatRecordingFileSize(0L))
    assertEquals("0.5 KB", formatRecordingFileSize(512L))
    assertEquals("45 KB", formatRecordingFileSize(45L * 1024L))
    assertEquals("1.50 MB", formatRecordingFileSize(1536L * 1024L))
  }

  @Test
  fun `call recording is strictly gated to Call STATE_ACTIVE`() {
    assertTrue(isCallStateRecordable(Call.STATE_ACTIVE))
    assertFalse(isCallStateRecordable(Call.STATE_DIALING))
    assertFalse(isCallStateRecordable(Call.STATE_CONNECTING))
    assertFalse(isCallStateRecordable(Call.STATE_SELECT_PHONE_ACCOUNT))
    assertFalse(isCallStateRecordable(Call.STATE_RINGING))
    assertFalse(isCallStateRecordable(Call.STATE_HOLDING))
    assertFalse(isCallStateRecordable(Call.STATE_DISCONNECTED))

    assertTrue(isPhaseRecordable(InCallPhase.ACTIVE))
    assertFalse(isPhaseRecordable(InCallPhase.DIALING))
    assertFalse(isPhaseRecordable(InCallPhase.CONNECTING))
    assertFalse(isPhaseRecordable(InCallPhase.RINGING))
    assertFalse(isPhaseRecordable(InCallPhase.HOLDING))
    assertFalse(isPhaseRecordable(InCallPhase.DISCONNECTED))
  }

  @Test
  fun `CallRecordingAccessibilityService detects enabled state from Secure settings`() {
    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      "",
    )
    assertFalse(CallRecordingAccessibilityService.isEnabledInSystemSettings(context))

    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      "${context.packageName}/com.example.service.CallRecordingAccessibilityService",
    )
    assertTrue(CallRecordingAccessibilityService.isEnabledInSystemSettings(context))

    Settings.Secure.putString(
      context.contentResolver,
      Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
      "",
    )
  }

  @Test
  fun `CallAudioManager rejects startRecording when RECORD_AUDIO permission is denied`() {
    Shadows.shadowOf(context as Application).denyPermissions(Manifest.permission.RECORD_AUDIO)
    val manager =
      CallAudioManager(
        context = context,
        scope = testScope,
        backendFactory = { FakeRecorderBackend(amplitudeBySource = emptyMap()) },
      )

    val result =
      manager.startRecording(
        phoneNumber = "+34600123456",
        contactName = "Test",
        announceNotice = false,
      )
    assertTrue(result.isFailure)
    assertTrue(result.exceptionOrNull() is SecurityException)
    assertFalse(manager.recordingState.value.isRecording)
  }

  @Test
  fun `CallAudioManager falls back immediately from UNPROCESSED to VOICE_RECOGNITION on prepare failure`() {
    Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val attemptedSources = mutableListOf<Int>()

    val manager =
      CallAudioManager(
        context = context,
        scope = testScope,
        backendFactory = {
          FakeRecorderBackend(
            failingSources = setOf(MediaRecorder.AudioSource.UNPROCESSED),
            amplitudeBySource = mapOf(MediaRecorder.AudioSource.VOICE_RECOGNITION to 8200),
            onStartAttempt = { attemptedSources.add(it) },
          )
        },
        amplitudeVerifyWindowMs = 80L,
        pollIntervalMs = 20L,
      )

    val result =
      manager.startRecording(
        phoneNumber = "*611",
        contactName = null,
        announceNotice = false,
        isOutgoing = true,
      )

    assertTrue(result.isSuccess)
    assertEquals(
      listOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
      ),
      attemptedSources,
    )
    assertEquals(
      MediaRecorder.AudioSource.VOICE_RECOGNITION,
      manager.recordingState.value.activeAudioSource,
    )
    val completed = manager.stopRecording()
    assertNotNull(completed)
    File(completed!!.filePath).delete()
  }

  @Test
  fun `CallAudioManager detects zero amplitude during verify window and restarts with VOICE_RECOGNITION fallback`() {
    Shadows.shadowOf(context as Application).grantPermissions(Manifest.permission.RECORD_AUDIO)
    val attemptedSources = mutableListOf<Int>()

    val manager =
      CallAudioManager(
        context = context,
        scope = testScope,
        backendFactory = {
          FakeRecorderBackend(
            amplitudeBySource =
              mapOf(
                MediaRecorder.AudioSource.UNPROCESSED to 0,
                MediaRecorder.AudioSource.VOICE_RECOGNITION to 11400,
              ),
            onStartAttempt = { attemptedSources.add(it) },
          )
        },
        amplitudeVerifyWindowMs = 60L,
        pollIntervalMs = 20L,
      )

    val startResult =
      manager.startRecording(
        phoneNumber = "+34611222333",
        contactName = "Ana",
        announceNotice = false,
      )
    assertTrue(startResult.isSuccess)
    val firstSilentFile = File(startResult.getOrThrow())
    assertEquals(
      MediaRecorder.AudioSource.UNPROCESSED,
      manager.recordingState.value.activeAudioSource,
    )

    val deadline = System.currentTimeMillis() + 1500L
    while (
      manager.recordingState.value.activeAudioSource != MediaRecorder.AudioSource.VOICE_RECOGNITION &&
        System.currentTimeMillis() < deadline
    ) {
      Thread.sleep(20L)
    }

    assertEquals(
      MediaRecorder.AudioSource.VOICE_RECOGNITION,
      manager.recordingState.value.activeAudioSource,
    )
    assertEquals(
      listOf(
        MediaRecorder.AudioSource.UNPROCESSED,
        MediaRecorder.AudioSource.VOICE_RECOGNITION,
      ),
      attemptedSources,
    )
    assertFalse(firstSilentFile.exists())

    val completed = manager.stopRecording()
    assertNotNull(completed)
    assertTrue(completed!!.fileSizeBytes > 0L)
    File(completed.filePath).delete()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `RecordingsScreen displays exact file size in KB and real duration diagnostic`() {
    val rec =
      CallRecordingEntity(
        id = 10L,
        phoneNumber = "+34600111222",
        contactName = "Carlos",
        filePath = "/nonexistent/rec_diag.m4a",
        durationSeconds = 12,
        fileSizeBytes = 45L * 1024L,
        timestamp = System.currentTimeMillis(),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        RecordingsScreen(
          recordings = listOf(rec),
          recordingState = ActiveRecordingState(),
          playbackState = PlaybackState(),
          privacySettings = PrivacySettings(vaultLockEnabled = false),
          vaultUnlocked = true,
          onUnlockVault = { true },
          onUnlockVaultWithBiometric = {},
          onLockVault = {},
          onStartRecording = { _, _ -> },
          onStopRecording = {},
          onTogglePlay = {},
          onCycleSpeed = {},
          onSeek = {},
          onDeleteRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("recordings_screen")
      .performScrollToNode(hasTestTag("recording_card_10"))
    composeTestRule
      .onNodeWithTag("recording_diagnostics_10", useUnmergedTree = true)
      .assertTextEquals("45 KB • 00:12")
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `PrivacyScreen displays Accessibility recording card, HyperOS 4 note, and opens Accessibility settings`() {
    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("accessibility_recording_card"))
    composeTestRule.onNodeWithTag("accessibility_recording_card").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("accessibility_recording_status", useUnmergedTree = true)
      .assertIsDisplayed()
    composeTestRule.onNodeWithTag("hyperos_restricted_settings_note").assertIsDisplayed()

    composeTestRule.onNodeWithTag("accessibility_recording_button").performClick()
    composeTestRule.waitForIdle()

    val launched = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(launched)
    assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, launched.action)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `InCallScreen disables manual record while dialing and enables it when active`() {
    composeTestRule.setContent {
      HyperContactsTheme(darkTheme = true) {
        InCallScreen(
          callState =
            ActiveInCallUiState(
              phoneNumber = "*611",
              callerDisplayName = null,
              phase = InCallPhase.DIALING,
              isOutgoing = true,
              currentAudioRoute = CallAudioState.ROUTE_EARPIECE,
            ),
          recordingState = ActiveRecordingState(),
          onAnswer = {},
          onHangup = {},
          onToggleMute = {},
          onToggleSpeakerOrEarpiece = {},
          onSelectAudioRoute = {},
          onSendDtmf = {},
          onToggleHold = {},
          onAddCall = {},
          onMergeConference = {},
          onSwapCalls = {},
          onToggleRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incall_record_button").assertIsNotEnabled()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `InCallScreen enables manual record when call reaches ACTIVE`() {
    composeTestRule.setContent {
      HyperContactsTheme(darkTheme = true) {
        InCallScreen(
          callState =
            ActiveInCallUiState(
              phoneNumber = "*611",
              callerDisplayName = null,
              phase = InCallPhase.ACTIVE,
              isOutgoing = true,
              currentAudioRoute = CallAudioState.ROUTE_EARPIECE,
              connectedAtMillis = System.currentTimeMillis() - 3_000L,
            ),
          recordingState = ActiveRecordingState(),
          onAnswer = {},
          onHangup = {},
          onToggleMute = {},
          onToggleSpeakerOrEarpiece = {},
          onSelectAudioRoute = {},
          onSendDtmf = {},
          onToggleHold = {},
          onAddCall = {},
          onMergeConference = {},
          onSwapCalls = {},
          onToggleRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incall_record_button").assertIsEnabled()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `RecordingsScreen shows Speaker-Earpiece and Voice Boost (+dB) toggle buttons next to playback slider`() {
    var toggleOutputClicks = 0
    var toggleBoostClicks = 0
    val rec =
      CallRecordingEntity(
        id = 15L,
        phoneNumber = "+34600111222",
        contactName = "Elena",
        filePath = "/nonexistent/rec_play.m4a",
        durationSeconds = 30,
        fileSizeBytes = 120L * 1024L,
        timestamp = System.currentTimeMillis(),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        RecordingsScreen(
          recordings = listOf(rec),
          recordingState = ActiveRecordingState(),
          playbackState =
            PlaybackState(
              playingRecordingId = 15L,
              isPlaying = true,
              currentPositionMs = 5000,
              durationMs = 30000,
              speed = 1f,
              isSpeakerOutput = true,
              isVoiceBoostEnabled = false,
            ),
          privacySettings = PrivacySettings(vaultLockEnabled = false),
          vaultUnlocked = true,
          onUnlockVault = { true },
          onUnlockVaultWithBiometric = {},
          onLockVault = {},
          onStartRecording = { _, _ -> },
          onStopRecording = {},
          onTogglePlay = {},
          onTogglePlaybackOutput = { toggleOutputClicks++ },
          onToggleVoiceBoost = { toggleBoostClicks++ },
          onCycleSpeed = {},
          onSeek = {},
          onDeleteRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("recordings_screen")
      .performScrollToNode(hasTestTag("recording_card_15"))
    composeTestRule.onNodeWithTag("playback_progress_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_speaker_toggle_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_speaker_toggle_button").performClick()
    composeTestRule.onNodeWithTag("playback_voice_boost_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("playback_voice_boost_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, toggleOutputClicks)
    assertEquals(1, toggleBoostClicks)
  }

  @Test
  @Config(qualifiers = "es-rES-w411dp-h915dp")
  fun `RecentsScreen displays updated Spanish HyperShield subtitle for active and inactive states`() {
    var screeningEnabled = true
    composeTestRule.setContent {
      HyperContactsTheme {
        RecentsScreen(
          logs = emptyList(),
          activeFilter = CallLogFilter.ALL,
          privacySettings = PrivacySettings(aiScreeningEnabled = screeningEnabled),
          onSelectFilter = {},
          onCallNumber = {},
          onOpenDialpad = {},
          onOpenFilteredHistory = {},
          onDeleteLog = {},
          onClearAllLogs = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("recents_shield_status_subtitle")
      .assertTextEquals("HyperShield activo • Filtro inteligente y bloqueo de spam")
  }

  @Test
  @Config(qualifiers = "es-rES-w411dp-h915dp")
  fun `RecentsScreen displays inactive HyperShield Spanish subtitle when filter is disabled`() {
    composeTestRule.setContent {
      HyperContactsTheme {
        RecentsScreen(
          logs = emptyList(),
          activeFilter = CallLogFilter.ALL,
          privacySettings = PrivacySettings(aiScreeningEnabled = false),
          onSelectFilter = {},
          onCallNumber = {},
          onOpenDialpad = {},
          onOpenFilteredHistory = {},
          onDeleteLog = {},
          onClearAllLogs = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("recents_shield_status_subtitle")
      .assertTextEquals("HyperShield inactivo • Filtro desactivado")
  }

  @Test
  @Config(qualifiers = "es-rES")
  fun `resolveCallNotificationSpec adapts title, channel, and actions by call direction, state, and recording`() {
    // Incoming ringing -> Llamada entrante + Answer/Reject
    val ringing =
      resolveCallNotificationSpec(
        context = context,
        callState = Call.STATE_RINGING,
        isOutgoing = false,
        callerLabel = "Marta",
        isRecording = false,
      )
    assertNotNull(ringing)
    assertEquals("Llamada entrante", ringing!!.title)
    assertEquals("Marta", ringing.contentText)
    assertEquals(HyperContactsApp.CHANNEL_INCOMING_CALL, ringing.channelId)
    assertEquals(
      listOf(CallNotificationActionType.ANSWER, CallNotificationActionType.REJECT),
      ringing.actions,
    )

    // Outgoing dialing/connecting -> Llamada saliente + Hang up on silent channel
    val dialing =
      resolveCallNotificationSpec(
        context = context,
        callState = Call.STATE_DIALING,
        isOutgoing = true,
        callerLabel = "*611",
        isRecording = false,
      )
    assertNotNull(dialing)
    assertEquals("Llamada saliente", dialing!!.title)
    assertTrue(dialing.contentText.contains("*611"))
    assertEquals(HyperContactsApp.CHANNEL_ONGOING_CALL, dialing.channelId)
    assertEquals(listOf(CallNotificationActionType.HANGUP), dialing.actions)

    // Active (not recording) -> Llamada en curso + Open/Hang up
    val active =
      resolveCallNotificationSpec(
        context = context,
        callState = Call.STATE_ACTIVE,
        isOutgoing = true,
        callerLabel = "*611",
        isRecording = false,
      )
    assertNotNull(active)
    assertEquals("Llamada en curso", active!!.title)
    assertEquals(
      listOf(CallNotificationActionType.OPEN_CALL, CallNotificationActionType.HANGUP),
      active.actions,
    )

    // Active (recording) -> Llamada en curso • Grabando
    val activeRec =
      resolveCallNotificationSpec(
        context = context,
        callState = Call.STATE_ACTIVE,
        isOutgoing = false,
        callerLabel = "Marta",
        isRecording = true,
      )
    assertNotNull(activeRec)
    assertEquals("Llamada en curso • Grabando", activeRec!!.title)
    assertEquals(
      listOf(CallNotificationActionType.OPEN_CALL, CallNotificationActionType.HANGUP),
      activeRec.actions,
    )

    // Disconnected -> null (cancel notification immediately)
    val disconnected =
      resolveCallNotificationSpec(
        context = context,
        callState = Call.STATE_DISCONNECTED,
        isOutgoing = true,
        callerLabel = "*611",
        isRecording = false,
      )
    assertEquals(null, disconnected)
  }

  @Test
  fun `InCallService and CallRecordingAccessibilityService share NOTIFICATION_ID, use IMPORTANCE_MIN recording channel, and CallScreeningService skips outgoing calls`() {
    assertEquals(
      HyperInCallService.NOTIFICATION_ID_ONGOING_CALL,
      CallRecordingAccessibilityService.NOTIFICATION_ID_ACCESSIBILITY_RECORDING,
    )
    assertEquals(
      HyperInCallService.NOTIFICATION_ID_ONGOING_CALL,
      HyperInCallService.NOTIFICATION_ID_RECORDING,
    )

    val nm = context.getSystemService(NotificationManager::class.java)
    assertNotNull(nm)
    val recordingChannel = nm!!.getNotificationChannel(HyperContactsApp.CHANNEL_CALL_RECORDING)
    assertNotNull(recordingChannel)
    assertEquals(NotificationManager.IMPORTANCE_MIN, recordingChannel!!.importance)

    val ongoingChannel = nm.getNotificationChannel(HyperContactsApp.CHANNEL_ONGOING_CALL)
    assertNotNull(ongoingChannel)
    assertEquals(NotificationManager.IMPORTANCE_LOW, ongoingChannel!!.importance)

    assertTrue(HyperCallScreeningService.shouldSkipCallScreening(Call.Details.DIRECTION_OUTGOING))
    assertFalse(HyperCallScreeningService.shouldSkipCallScreening(Call.Details.DIRECTION_INCOMING))
  }

  @Test
  @Config(qualifiers = "es-rES-w411dp-h915dp")
  fun `PrivacyScreen displays DeveloperCreditsFooterCard with localized title, dynamic version, and GitHub ACTION_VIEW link`() {
    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("developer_credits_footer_card"))
    composeTestRule.onNodeWithTag("developer_credits_footer_card").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("developer_credits_title", useUnmergedTree = true)
      .assertTextEquals("Creado por Ramiro Choperena")
    composeTestRule
      .onNodeWithTag("developer_credits_version", useUnmergedTree = true)
      .assertTextEquals("HyperContacts · v${BuildConfig.VERSION_NAME}")

    composeTestRule.onNodeWithTag("developer_credits_github_link").performClick()
    composeTestRule.waitForIdle()

    val launched = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(launched)
    assertEquals(Intent.ACTION_VIEW, launched.action)
    assertEquals("https://github.com/rachosol/HyperContacts", launched.dataString)
  }

  private class FakeRecorderBackend(
    private val failingSources: Set<Int> = emptySet(),
    private val amplitudeBySource: Map<Int, Int>,
    private val onStartAttempt: (Int) -> Unit = {},
  ) : RecorderBackend {
    private var activeSource: Int = -1
    private var started: Boolean = false

    override fun start(audioSource: Int, outputFile: File) {
      onStartAttempt(audioSource)
      if (audioSource in failingSources) {
        throw IllegalStateException("Simulated prepare/start failure for source=$audioSource")
      }
      activeSource = audioSource
      started = true
      outputFile.writeBytes(byteArrayOf(0x01, 0x02, 0x03, 0x04))
    }

    override fun maxAmplitude(): Int = if (started) amplitudeBySource[activeSource] ?: 0 else 0

    override fun stopAndRelease() {
      started = false
    }
  }
}
