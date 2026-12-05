package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.InCallService
import android.telecom.VideoProfile
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.HyperContactsApp
import com.example.InCallActivity
import com.example.MainActivity
import com.example.R
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.CallRecordingEntity
import com.example.data.local.ContactEntity
import com.example.data.preferences.AutoRecordMode
import com.example.data.preferences.PrivacySettings
import java.lang.ref.WeakReference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class InCallPhase {
  RINGING,
  DIALING,
  CONNECTING,
  ACTIVE,
  HOLDING,
  DISCONNECTED,
}

enum class AudioRouteOption(val telecomRoute: Int) {
  BLUETOOTH(CallAudioState.ROUTE_BLUETOOTH),
  WIRED_HEADSET(CallAudioState.ROUTE_WIRED_HEADSET),
  EARPIECE(CallAudioState.ROUTE_EARPIECE),
  SPEAKER(CallAudioState.ROUTE_SPEAKER),
}

data class ActiveInCallUiState(
  val phoneNumber: String,
  val callerDisplayName: String?,
  val phase: InCallPhase,
  val isOutgoing: Boolean = false,
  val isMuted: Boolean = false,
  val currentAudioRoute: Int = CallAudioState.ROUTE_EARPIECE,
  val supportedAudioRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
  val connectedAtMillis: Long? = null,
  val dtmfDigits: String = "",
  val hasSecondCall: Boolean = false,
  val secondaryCallLabel: String? = null,
  val isConference: Boolean = false,
  val canMergeConference: Boolean = false,
) {
  val isSpeakerOn: Boolean
    get() = currentAudioRoute == CallAudioState.ROUTE_SPEAKER

  val isHolding: Boolean
    get() = phase == InCallPhase.HOLDING

  val hasExternalAudioRoute: Boolean
    get() = hasExternalAudioRouteMask(supportedAudioRoutes)

  val availableAudioRoutes: List<AudioRouteOption>
    get() = availableAudioRoutesFromMask(supportedAudioRoutes)
}

internal fun hasExternalAudioRouteMask(supportedRouteMask: Int): Boolean =
  (supportedRouteMask and (CallAudioState.ROUTE_BLUETOOTH or CallAudioState.ROUTE_WIRED_HEADSET)) != 0

internal fun availableAudioRoutesFromMask(supportedRouteMask: Int): List<AudioRouteOption> {
  val list = mutableListOf<AudioRouteOption>()
  if ((supportedRouteMask and CallAudioState.ROUTE_BLUETOOTH) != 0) {
    list.add(AudioRouteOption.BLUETOOTH)
  }
  if ((supportedRouteMask and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
    list.add(AudioRouteOption.WIRED_HEADSET)
  }
  if ((supportedRouteMask and CallAudioState.ROUTE_EARPIECE) != 0) {
    list.add(AudioRouteOption.EARPIECE)
  }
  if ((supportedRouteMask and CallAudioState.ROUTE_SPEAKER) != 0) {
    list.add(AudioRouteOption.SPEAKER)
  }
  if (list.isEmpty()) {
    list.add(AudioRouteOption.EARPIECE)
    list.add(AudioRouteOption.SPEAKER)
  }
  return list
}

internal fun shouldAutoRecordCall(
  settings: PrivacySettings,
  matchedContact: ContactEntity?,
): Boolean =
  when (settings.autoRecordMode) {
    AutoRecordMode.OFF -> false
    AutoRecordMode.ALL -> true
    AutoRecordMode.UNKNOWN_ONLY -> matchedContact == null
    AutoRecordMode.SELECTED_CONTACTS -> matchedContact?.autoRecord == true
  }

internal fun isCallStateRecordable(callState: Int): Boolean = callState == Call.STATE_ACTIVE

internal fun isPhaseRecordable(phase: InCallPhase): Boolean = phase == InCallPhase.ACTIVE

internal enum class CallNotificationActionType {
  ANSWER,
  REJECT,
  OPEN_CALL,
  HANGUP,
}

internal data class CallNotificationSpec(
  val title: String,
  val contentText: String,
  val channelId: String,
  val priority: Int,
  val actions: List<CallNotificationActionType>,
)

internal fun resolveCallNotificationSpec(
  context: Context,
  callState: Int,
  isOutgoing: Boolean,
  callerLabel: String,
  isRecording: Boolean,
): CallNotificationSpec? =
  when (callState) {
    Call.STATE_DISCONNECTED, Call.STATE_DISCONNECTING -> null
    Call.STATE_RINGING ->
      if (!isOutgoing) {
        CallNotificationSpec(
          title = context.getString(R.string.notif_incoming_call_title),
          contentText = callerLabel,
          channelId = HyperContactsApp.CHANNEL_INCOMING_CALL,
          priority = NotificationCompat.PRIORITY_MAX,
          actions = listOf(CallNotificationActionType.ANSWER, CallNotificationActionType.REJECT),
        )
      } else {
        CallNotificationSpec(
          title = context.getString(R.string.notif_call_outgoing_title),
          contentText =
            context.getString(
              R.string.notif_call_outgoing_body,
              callerLabel,
              context.getString(R.string.notif_call_dialing_title),
            ),
          channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
          priority = NotificationCompat.PRIORITY_DEFAULT,
          actions = listOf(CallNotificationActionType.HANGUP),
        )
      }
    Call.STATE_DIALING, Call.STATE_CONNECTING, Call.STATE_SELECT_PHONE_ACCOUNT ->
      CallNotificationSpec(
        title = context.getString(R.string.notif_call_outgoing_title),
        contentText =
          context.getString(
            R.string.notif_call_outgoing_body,
            callerLabel,
            context.getString(R.string.notif_call_dialing_title),
          ),
        channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
        priority = NotificationCompat.PRIORITY_DEFAULT,
        actions = listOf(CallNotificationActionType.HANGUP),
      )
    Call.STATE_ACTIVE ->
      CallNotificationSpec(
        title =
          if (isRecording) context.getString(R.string.notif_call_active_recording_title)
          else context.getString(R.string.notif_call_active_title),
        contentText = callerLabel,
        channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
        priority = NotificationCompat.PRIORITY_LOW,
        actions = listOf(CallNotificationActionType.OPEN_CALL, CallNotificationActionType.HANGUP),
      )
    Call.STATE_HOLDING ->
      CallNotificationSpec(
        title =
          if (isRecording) context.getString(R.string.notif_call_holding_recording_title)
          else context.getString(R.string.notif_call_holding_title),
        contentText = callerLabel,
        channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
        priority = NotificationCompat.PRIORITY_LOW,
        actions = listOf(CallNotificationActionType.OPEN_CALL, CallNotificationActionType.HANGUP),
      )
    else ->
      if (isOutgoing) {
        CallNotificationSpec(
          title = context.getString(R.string.notif_call_outgoing_title),
          contentText =
            context.getString(
              R.string.notif_call_outgoing_body,
              callerLabel,
              context.getString(R.string.notif_call_dialing_title),
            ),
          channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
          priority = NotificationCompat.PRIORITY_DEFAULT,
          actions = listOf(CallNotificationActionType.HANGUP),
        )
      } else {
        CallNotificationSpec(
          title =
            if (isRecording) context.getString(R.string.notif_call_active_recording_title)
            else context.getString(R.string.notif_call_active_title),
          contentText = callerLabel,
          channelId = HyperContactsApp.CHANNEL_ONGOING_CALL,
          priority = NotificationCompat.PRIORITY_LOW,
          actions = listOf(CallNotificationActionType.OPEN_CALL, CallNotificationActionType.HANGUP),
        )
      }
  }

class CallNotificationActionReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    when (intent?.action) {
      HyperInCallService.ACTION_ANSWER_CALL -> InCallStateHolder.answerCall()
      HyperInCallService.ACTION_REJECT_CALL,
      HyperInCallService.ACTION_HANGUP_CALL -> InCallStateHolder.rejectOrDisconnectCall()
    }
  }
}

object InCallStateHolder {
  private val _activeCall = MutableStateFlow<ActiveInCallUiState?>(null)
  val activeCall: StateFlow<ActiveInCallUiState?> = _activeCall.asStateFlow()

  private val holderScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private var dtmfStopJob: Job? = null

  private var serviceRef: WeakReference<HyperInCallService>? = null
  private var primaryCallRef: WeakReference<Call>? = null
  private var secondaryCallRef: WeakReference<Call>? = null

  internal fun updateSnapshot(
    service: HyperInCallService,
    primaryCall: Call?,
    secondaryCall: Call?,
    state: ActiveInCallUiState?,
  ) {
    serviceRef = WeakReference(service)
    primaryCallRef = primaryCall?.let { WeakReference(it) }
    secondaryCallRef = secondaryCall?.let { WeakReference(it) }
    _activeCall.value = state
  }

  internal fun updateState(transform: (ActiveInCallUiState) -> ActiveInCallUiState) {
    val current = _activeCall.value ?: return
    _activeCall.value = transform(current)
  }

  internal fun clear() {
    dtmfStopJob?.cancel()
    primaryCallRef = null
    secondaryCallRef = null
    _activeCall.value = null
  }

  fun answerCall() {
    primaryCallRef?.get()?.answer(VideoProfile.STATE_AUDIO_ONLY)
  }

  fun rejectOrDisconnectCall() {
    val call = primaryCallRef?.get() ?: return
    val currentState = callStateCompat(call)
    if (currentState == Call.STATE_RINGING) {
      call.reject(false, null)
    } else {
      call.disconnect()
    }
  }

  fun toggleMute() {
    val service = serviceRef?.get()
    val nextMuted = !(_activeCall.value?.isMuted ?: false)
    service?.setMuted(nextMuted)
    updateState { it.copy(isMuted = nextMuted) }
  }

  @Suppress("DEPRECATION")
  fun selectAudioRoute(route: Int) {
    serviceRef?.get()?.setAudioRoute(route)
    updateState { it.copy(currentAudioRoute = route) }
  }

  @Suppress("DEPRECATION")
  fun toggleSpeakerOrEarpiece() {
    val current = _activeCall.value ?: return
    val nextRoute =
      if (current.currentAudioRoute == CallAudioState.ROUTE_SPEAKER) {
        if ((current.supportedAudioRoutes and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
          CallAudioState.ROUTE_WIRED_HEADSET
        } else {
          CallAudioState.ROUTE_EARPIECE
        }
      } else {
        CallAudioState.ROUTE_SPEAKER
      }
    selectAudioRoute(nextRoute)
  }

  fun sendDtmfTone(digit: Char) {
    val call = primaryCallRef?.get()
    dtmfStopJob?.cancel()
    if (call != null) {
      runCatching {
        call.stopDtmfTone()
        call.playDtmfTone(digit)
      }
      dtmfStopJob =
        holderScope.launch {
          delay(180L)
          runCatching { call.stopDtmfTone() }
        }
    }
    updateState { it.copy(dtmfDigits = (it.dtmfDigits + digit).takeLast(32)) }
  }

  fun toggleHold() {
    val call = primaryCallRef?.get() ?: return
    val currentState = callStateCompat(call)
    if (currentState == Call.STATE_HOLDING) {
      call.unhold()
    } else if (currentState == Call.STATE_ACTIVE) {
      call.hold()
    }
  }

  fun prepareAddCall(context: Context) {
    val call = primaryCallRef?.get()
    if (call != null && callStateCompat(call) == Call.STATE_ACTIVE) {
      runCatching { call.hold() }
    }
    val intent =
      Intent(context, MainActivity::class.java).apply {
        action = Intent.ACTION_DIAL
        putExtra(EXTRA_ADD_CALL_MODE, true)
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        )
      }
    runCatching { context.startActivity(intent) }
  }

  fun mergeCalls() {
    val primary = primaryCallRef?.get() ?: return
    val secondary = secondaryCallRef?.get() ?: return
    runCatching { primary.conference(secondary) }
  }

  fun swapCalls() {
    val secondary = secondaryCallRef?.get() ?: return
    runCatching { secondary.unhold() }
  }

  fun toggleRecording(context: Context): Result<Boolean> {
    val app = context.applicationContext as? HyperContactsApp
      ?: return Result.failure(IllegalStateException("App unavailable"))
    val audioManager = app.callAudioManager
    if (audioManager.recordingState.value.isRecording) {
      stopAndPersistRecording(app)
      return Result.success(false)
    }
    val callState = _activeCall.value
    val primaryCall = primaryCallRef?.get()
    val isActiveCall =
      if (primaryCall != null) {
        isCallStateRecordable(callStateCompat(primaryCall))
      } else {
        callState != null && isPhaseRecordable(callState.phase)
      }
    if (!isActiveCall) {
      Log.w(
        HyperInCallService.TAG,
        "Blocked manual recording start: call is not in STATE_ACTIVE (phase=${callState?.phase})",
      )
      return Result.failure(IllegalStateException(context.getString(R.string.msg_record_wait_active)))
    }
    val hasMic =
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      Log.e(HyperInCallService.TAG, "Cannot start manual call recording: RECORD_AUDIO not granted")
      return Result.failure(SecurityException(context.getString(R.string.msg_need_mic_record)))
    }
    val number =
      callState?.phoneNumber.orEmpty().ifBlank {
        context.getString(R.string.recordings_manual_label)
      }
    val contactName = callState?.callerDisplayName
    val callerLabel = contactName?.takeIf { it.isNotBlank() } ?: number
    val isOutgoing = callState?.isOutgoing ?: false
    var result: Result<Boolean> = Result.success(true)
    holderScope.launch {
      val settings = app.privacyPreferences.getCurrentSettings()
      val currentPrimary = primaryCallRef?.get()
      val stillActive =
        if (currentPrimary != null) {
          isCallStateRecordable(callStateCompat(currentPrimary))
        } else {
          _activeCall.value?.let { isPhaseRecordable(it.phase) } == true
        }
      if (!stillActive) {
        Log.w(
          HyperInCallService.TAG,
          "Aborting manual recording start because call left STATE_ACTIVE before recorder init",
        )
        return@launch
      }
      val service = serviceRef?.get()
      val request =
        AccessibilityRecordRequest(
          phoneNumber = number,
          contactName = contactName,
          callerLabel = callerLabel,
          announceNotice = settings.recordConsentPrompt,
          isOutgoing = isOutgoing,
        )
      val accessibilityResult = CallRecordingAccessibilityService.startCallRecording(request)
      val startRes =
        if (accessibilityResult != null) {
          Log.i(HyperInCallService.TAG, "Manual recording delegated to CallRecordingAccessibilityService")
          accessibilityResult
        } else {
          Log.w(
            HyperInCallService.TAG,
            "CallRecordingAccessibilityService is not active; falling back to HyperInCallService FGS (HyperOS may mute call audio)",
          )
          service?.promoteToMicrophoneForeground(callerLabel)
          audioManager.startRecording(
            phoneNumber = number,
            contactName = contactName,
            announceNotice = settings.recordConsentPrompt,
            isOutgoing = isOutgoing,
          )
        }
      if (startRes.isFailure) {
        Log.e(
          HyperInCallService.TAG,
          "Manual call recording failed to start",
          startRes.exceptionOrNull(),
        )
        CallRecordingAccessibilityService.demoteActiveForeground(removeNotification = false)
        service?.demoteRecordingForeground(removeNotification = false)
        service?.refreshOngoingCallNotification()
        result = Result.failure(startRes.exceptionOrNull() ?: IllegalStateException("Record error"))
      } else {
        service?.refreshOngoingCallNotification()
      }
    }
    return result
  }

  internal fun stopAndPersistRecording(
    app: HyperContactsApp,
    removeNotification: Boolean = false,
  ) {
    val completed =
      if (CallRecordingAccessibilityService.isRunning()) {
        CallRecordingAccessibilityService.stopCallRecording(removeNotification = removeNotification)
          ?: app.callAudioManager.stopRecording()
      } else {
        app.callAudioManager.stopRecording()
      }
    CallRecordingAccessibilityService.demoteActiveForeground(removeNotification = removeNotification)
    val service = serviceRef?.get()
    service?.demoteRecordingForeground(removeNotification = removeNotification)
    if (!removeNotification) {
      service?.refreshOngoingCallNotification()
    }
    if (completed == null) return
    app.applicationScope.launch(Dispatchers.IO) {
      val settings = app.privacyPreferences.getCurrentSettings()
      val recId =
        app.repository.saveRecording(
          CallRecordingEntity(
            phoneNumber = completed.phoneNumber,
            contactName = completed.contactName,
            filePath = completed.filePath,
            durationSeconds = completed.durationSeconds,
            fileSizeBytes = completed.fileSizeBytes,
            isProtected = settings.vaultLockEnabled,
            consentAnnounced = settings.recordConsentPrompt,
          )
        )
      app.repository.logCall(
        CallLogEntity(
          phoneNumber = completed.phoneNumber,
          contactName = completed.contactName,
          direction = if (completed.isOutgoing) CallDirection.OUTGOING else CallDirection.INCOMING,
          durationSeconds = completed.durationSeconds,
          recordingId = recId,
        )
      )
    }
  }

  private fun callStateCompat(call: Call): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) call.details.state
    else @Suppress("DEPRECATION") call.state

  const val EXTRA_ADD_CALL_MODE = "extra_add_call_mode"
}

class HyperInCallService : InCallService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val trackedCalls = mutableListOf<Call>()
  private val connectedAtByCall = mutableMapOf<Call, Long>()
  private val outgoingByCall = mutableMapOf<Call, Boolean>()
  private val resolvedContactNameByCall = mutableMapOf<Call, String?>()
  private val autoRecordedCalls = mutableSetOf<Call>()

  private var latestMuted: Boolean = false
  private var latestAudioRoute: Int = CallAudioState.ROUTE_EARPIECE
  private var latestSupportedRoutes: Int = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER
  @Volatile private var isMicrophoneForeground: Boolean = false

  override fun onCreate() {
    super.onCreate()
    val app = application as? HyperContactsApp
    if (app != null) {
      serviceScope.launch {
        app.callAudioManager.recordingState
          .map { it.isRecording }
          .distinctUntilChanged()
          .collect {
            if (trackedCalls.isNotEmpty()) {
              withContext(Dispatchers.Main.immediate) { refreshOngoingCallNotification() }
            }
          }
      }
    }
  }

  private val callCallback =
    object : Call.Callback() {
      override fun onStateChanged(call: Call, state: Int) {
        super.onStateChanged(call, state)
        if (state == Call.STATE_ACTIVE && !connectedAtByCall.containsKey(call)) {
          connectedAtByCall[call] = System.currentTimeMillis()
          maybeAutoRecordConnectedCall(call)
        }
        publishCurrentSnapshot()
        if (
          state == Call.STATE_DISCONNECTED &&
            trackedCalls.none { it != call && callStateCompat(it) != Call.STATE_DISCONNECTED }
        ) {
          stopActiveCallRecordingIfNeeded(removeNotification = true)
          cancelAllCallNotifications()
        } else {
          refreshOngoingCallNotification()
        }
      }

      override fun onDetailsChanged(call: Call, details: Call.Details) {
        super.onDetailsChanged(call, details)
        detectDirection(call, details)
        publishCurrentSnapshot()
        refreshOngoingCallNotification()
      }
    }

  override fun onCallAdded(call: Call) {
    super.onCallAdded(call)
    if (call !in trackedCalls) {
      trackedCalls.add(call)
    }
    call.registerCallback(callCallback)
    detectDirection(call, call.details)
    if (callStateCompat(call) == Call.STATE_ACTIVE) {
      connectedAtByCall.putIfAbsent(call, System.currentTimeMillis())
      maybeAutoRecordConnectedCall(call)
    }

    val currentAudio = @Suppress("DEPRECATION") callAudioState
    if (currentAudio != null) {
      latestMuted = currentAudio.isMuted
      latestAudioRoute = currentAudio.route
      latestSupportedRoutes = currentAudio.supportedRouteMask
    }

    publishCurrentSnapshot()
    resolveContactNameAsync(call)
    launchFullScreenInCallUi()
    refreshOngoingCallNotification()
  }

  override fun onCallRemoved(call: Call) {
    super.onCallRemoved(call)
    call.unregisterCallback(callCallback)
    trackedCalls.remove(call)
    connectedAtByCall.remove(call)
    outgoingByCall.remove(call)
    resolvedContactNameByCall.remove(call)
    autoRecordedCalls.remove(call)

    if (trackedCalls.isEmpty()) {
      stopActiveCallRecordingIfNeeded(removeNotification = true)
      InCallStateHolder.clear()
      cancelAllCallNotifications()
    } else {
      publishCurrentSnapshot()
      refreshOngoingCallNotification()
    }
  }

  @Suppress("DEPRECATION")
  override fun onCallAudioStateChanged(audioState: CallAudioState?) {
    super.onCallAudioStateChanged(audioState)
    if (audioState != null) {
      latestMuted = audioState.isMuted
      latestAudioRoute = audioState.route
      latestSupportedRoutes = audioState.supportedRouteMask
      InCallStateHolder.updateState {
        it.copy(
          isMuted = audioState.isMuted,
          currentAudioRoute = audioState.route,
          supportedAudioRoutes = audioState.supportedRouteMask,
        )
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    (application as? HyperContactsApp)?.onLocaleConfigurationChanged(newConfig)
    if (trackedCalls.isNotEmpty()) {
      publishCurrentSnapshot()
      refreshOngoingCallNotification()
    }
  }

  override fun onDestroy() {
    stopActiveCallRecordingIfNeeded(removeNotification = true)
    cancelAllCallNotifications()
    super.onDestroy()
    serviceScope.cancel()
  }

  private fun detectDirection(call: Call, details: Call.Details) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
      when (details.callDirection) {
        Call.Details.DIRECTION_OUTGOING -> {
          outgoingByCall[call] = true
          return
        }
        Call.Details.DIRECTION_INCOMING -> {
          outgoingByCall[call] = false
          return
        }
      }
    }
    if (outgoingByCall.containsKey(call)) return
    val st = callStateCompat(call)
    outgoingByCall[call] =
      st == Call.STATE_DIALING || st == Call.STATE_CONNECTING || st == Call.STATE_SELECT_PHONE_ACCOUNT
  }

  private fun resolveContactNameAsync(call: Call) {
    val rawNumber = call.details.handle?.schemeSpecificPart?.trim().orEmpty()
    if (rawNumber.isBlank()) return
    val app = application as? HyperContactsApp ?: return
    serviceScope.launch {
      val contact = runCatching { app.repository.findContactByNumber(rawNumber) }.getOrNull()
      if (contact != null) {
        resolvedContactNameByCall[call] = contact.name
        withContext(Dispatchers.Main.immediate) {
          publishCurrentSnapshot()
          refreshOngoingCallNotification()
        }
      }
    }
  }

  internal fun promoteToMicrophoneForeground(callerLabel: String): Boolean {
    val hasMic =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      Log.e(TAG, "Cannot promote to MICROPHONE foreground service: RECORD_AUDIO not granted")
      return false
    }
    val notification =
      buildRecordingForegroundNotification(context = this, callerLabel = callerLabel)

    return try {
      val fgsType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
          0
        }
      ServiceCompat.startForeground(this, NOTIFICATION_ID_ONGOING_CALL, notification, fgsType)
      isMicrophoneForeground = true
      Log.i(TAG, "Started foreground service with FOREGROUND_SERVICE_TYPE_MICROPHONE (shared id=$NOTIFICATION_ID_ONGOING_CALL)")
      true
    } catch (e: Exception) {
      Log.e(TAG, "Failed to start foreground service with FOREGROUND_SERVICE_TYPE_MICROPHONE", e)
      false
    }
  }

  internal fun demoteRecordingForeground(removeNotification: Boolean = false) {
    if (!isMicrophoneForeground) return
    isMicrophoneForeground = false
    runCatching {
      val flag =
        if (removeNotification || trackedCalls.isEmpty()) ServiceCompat.STOP_FOREGROUND_REMOVE
        else ServiceCompat.STOP_FOREGROUND_DETACH
      ServiceCompat.stopForeground(this, flag)
    }.onFailure { e ->
      Log.e(TAG, "Error stopping microphone foreground service", e)
    }
  }

  private fun maybeAutoRecordConnectedCall(call: Call) {
    if (!isCallStateRecordable(callStateCompat(call))) {
      Log.d(TAG, "Skipping auto-record: call is not in STATE_ACTIVE (state=${callStateCompat(call)})")
      return
    }
    if (call in autoRecordedCalls) return
    val app = application as? HyperContactsApp ?: return
    if (app.callAudioManager.recordingState.value.isRecording) return
    val hasMic =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      Log.e(TAG, "Skipping auto-record: RECORD_AUDIO runtime permission not granted")
      return
    }

    val rawNumber =
      call.details.handle?.schemeSpecificPart?.trim().orEmpty().ifBlank {
        getString(R.string.hidden_number_label)
      }
    val isOutgoing = outgoingByCall[call] ?: false
    serviceScope.launch {
      val settings = app.privacyPreferences.getCurrentSettings()
      val matchedContact = runCatching { app.repository.findContactByNumber(rawNumber) }.getOrNull()
      if (matchedContact != null) {
        resolvedContactNameByCall[call] = matchedContact.name
      }
      if (!shouldAutoRecordCall(settings, matchedContact)) return@launch
      if (!isCallStateRecordable(callStateCompat(call))) {
        Log.w(TAG, "Aborting auto-record: call left STATE_ACTIVE before MediaRecorder init")
        return@launch
      }
      autoRecordedCalls.add(call)
      val displayName =
        matchedContact?.name ?: call.details.callerDisplayName?.trim()?.takeIf { it.isNotBlank() }
      val callerLabel = displayName ?: rawNumber
      val request =
        AccessibilityRecordRequest(
          phoneNumber = rawNumber,
          contactName = displayName,
          callerLabel = callerLabel,
          announceNotice = settings.recordConsentPrompt,
          isOutgoing = isOutgoing,
        )
      val startResult =
        withContext(Dispatchers.Main.immediate) {
          val accessibilityResult = CallRecordingAccessibilityService.startCallRecording(request)
          if (accessibilityResult != null) {
            Log.i(TAG, "Auto-record delegated to CallRecordingAccessibilityService on STATE_ACTIVE")
            accessibilityResult
          } else {
            Log.w(
              TAG,
              "CallRecordingAccessibilityService not connected; falling back to HyperInCallService FGS (HyperOS may mute call audio)",
            )
            promoteToMicrophoneForeground(callerLabel)
            app.callAudioManager.startRecording(
              phoneNumber = rawNumber,
              contactName = displayName,
              announceNotice = settings.recordConsentPrompt,
              isOutgoing = isOutgoing,
            )
          }
        }
      if (startResult.isFailure) {
        Log.e(TAG, "Auto-record start failed", startResult.exceptionOrNull())
        withContext(Dispatchers.Main.immediate) {
          CallRecordingAccessibilityService.demoteActiveForeground(removeNotification = false)
          demoteRecordingForeground(removeNotification = false)
          refreshOngoingCallNotification()
        }
      } else {
        withContext(Dispatchers.Main.immediate) { refreshOngoingCallNotification() }
      }
    }
  }

  private fun stopActiveCallRecordingIfNeeded(removeNotification: Boolean = false) {
    val app = application as? HyperContactsApp
    if (app != null && app.callAudioManager.recordingState.value.isRecording) {
      InCallStateHolder.stopAndPersistRecording(app, removeNotification = removeNotification)
    }
    CallRecordingAccessibilityService.demoteActiveForeground(removeNotification = removeNotification)
    demoteRecordingForeground(removeNotification = removeNotification)
  }

  private fun selectPrimaryCall(): Call? {
    if (trackedCalls.isEmpty()) return null
    val priority =
      listOf(
        Call.STATE_ACTIVE,
        Call.STATE_RINGING,
        Call.STATE_DIALING,
        Call.STATE_CONNECTING,
        Call.STATE_SELECT_PHONE_ACCOUNT,
        Call.STATE_HOLDING,
      )
    for (st in priority) {
      trackedCalls.firstOrNull { callStateCompat(it) == st }?.let { return it }
    }
    return trackedCalls.firstOrNull()
  }

  private fun publishCurrentSnapshot() {
    val primary = selectPrimaryCall()
    if (primary == null) {
      InCallStateHolder.clear()
      return
    }
    val secondary = trackedCalls.firstOrNull { it != primary }
    val primaryState = callStateCompat(primary)
    val isConference =
      primary.details.hasProperty(Call.Details.PROPERTY_CONFERENCE) || primary.children.isNotEmpty()

    val number =
      if (isConference) {
        getString(R.string.incall_conference_title)
      } else {
        primary.details.handle?.schemeSpecificPart?.trim().orEmpty().ifBlank {
          getString(R.string.hidden_number_label)
        }
      }
    val displayName =
      if (isConference) {
        getString(R.string.incall_conference_title)
      } else {
        resolvedContactNameByCall[primary]
          ?: primary.details.callerDisplayName?.trim()?.takeIf { it.isNotBlank() }
      }
    val phase =
      when (primaryState) {
        Call.STATE_RINGING -> InCallPhase.RINGING
        Call.STATE_DIALING, Call.STATE_SELECT_PHONE_ACCOUNT -> InCallPhase.DIALING
        Call.STATE_CONNECTING -> InCallPhase.CONNECTING
        Call.STATE_ACTIVE -> InCallPhase.ACTIVE
        Call.STATE_HOLDING -> InCallPhase.HOLDING
        else -> InCallPhase.DISCONNECTED
      }

    val secondaryLabel =
      secondary?.let { sec ->
        resolvedContactNameByCall[sec]
          ?: sec.details.callerDisplayName?.trim()?.takeIf { it.isNotBlank() }
          ?: sec.details.handle?.schemeSpecificPart?.trim()?.takeIf { it.isNotBlank() }
          ?: getString(R.string.hidden_number_label)
      }

    val previousDigits = InCallStateHolder.activeCall.value?.dtmfDigits.orEmpty()
    val canMerge =
      secondary != null &&
        (primaryState == Call.STATE_ACTIVE || primaryState == Call.STATE_HOLDING)

    InCallStateHolder.updateSnapshot(
      service = this,
      primaryCall = primary,
      secondaryCall = secondary,
      state =
        ActiveInCallUiState(
          phoneNumber = number,
          callerDisplayName = displayName,
          phase = phase,
          isOutgoing = outgoingByCall[primary] ?: false,
          isMuted = latestMuted,
          currentAudioRoute = latestAudioRoute,
          supportedAudioRoutes = latestSupportedRoutes,
          connectedAtMillis = connectedAtByCall[primary],
          dtmfDigits = previousDigits,
          hasSecondCall = secondary != null,
          secondaryCallLabel = secondaryLabel,
          isConference = isConference,
          canMergeConference = canMerge,
        ),
    )
  }

  private fun launchFullScreenInCallUi() {
    val intent =
      Intent(this, InCallActivity::class.java).apply {
        addFlags(
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        )
      }
    runCatching { startActivity(intent) }
  }

  internal fun refreshOngoingCallNotification() {
    val primary = selectPrimaryCall()
    if (primary == null) {
      cancelAllCallNotifications()
      return
    }
    postOngoingCallNotification(primary)
  }

  private fun postOngoingCallNotification(call: Call) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val callState = callStateCompat(call)
    val isOutgoing = outgoingByCall[call] ?: false
    val caller =
      resolvedContactNameByCall[call]
        ?: call.details.callerDisplayName?.takeIf { it.isNotBlank() }
        ?: call.details.handle?.schemeSpecificPart
        ?: getString(R.string.hidden_number_label)
    val isRecording = (application as? HyperContactsApp)?.callAudioManager?.recordingState?.value?.isRecording == true

    val spec =
      resolveCallNotificationSpec(
        context = this,
        callState = callState,
        isOutgoing = isOutgoing,
        callerLabel = caller,
        isRecording = isRecording,
      )
    if (spec == null) {
      cancelAllCallNotifications()
      return
    }

    val notification = buildCallNotification(this, spec)
    getSystemService(NotificationManager::class.java)
      ?.notify(NOTIFICATION_ID_ONGOING_CALL, notification)
  }

  private fun cancelAllCallNotifications() {
    val nm = getSystemService(NotificationManager::class.java) ?: return
    nm.cancel(NOTIFICATION_ID_ONGOING_CALL)
    for (legacyId in LEGACY_NOTIFICATION_IDS) {
      nm.cancel(legacyId)
    }
  }

  private fun callStateCompat(call: Call): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) call.details.state
    else @Suppress("DEPRECATION") call.state

  companion object {
    const val TAG = "HyperInCallService"
    const val NOTIFICATION_ID_ONGOING_CALL = 302
    const val NOTIFICATION_ID_INCOMING_CALL = NOTIFICATION_ID_ONGOING_CALL
    const val NOTIFICATION_ID_RECORDING = NOTIFICATION_ID_ONGOING_CALL
    private val LEGACY_NOTIFICATION_IDS = intArrayOf(303, 304)

    const val ACTION_ANSWER_CALL = "com.example.action.ANSWER_CALL"
    const val ACTION_REJECT_CALL = "com.example.action.REJECT_CALL"
    const val ACTION_HANGUP_CALL = "com.example.action.HANGUP_CALL"

    private const val REQ_OPEN_CALL = 3020
    private const val REQ_ANSWER_CALL = 3021
    private const val REQ_REJECT_CALL = 3022
    private const val REQ_HANGUP_CALL = 3023

    internal fun buildCallNotification(
      context: Context,
      spec: CallNotificationSpec,
    ): Notification {
      val openIntent =
        Intent(context, InCallActivity::class.java).apply {
          flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_SINGLE_TOP or
              Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
      val openPendingIntent =
        PendingIntent.getActivity(
          context,
          REQ_OPEN_CALL,
          openIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

      val isRinging = spec.channelId == HyperContactsApp.CHANNEL_INCOMING_CALL
      val builder =
        NotificationCompat.Builder(context, spec.channelId)
          .setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle(spec.title)
          .setContentText(spec.contentText)
          .setPriority(spec.priority)
          .setCategory(NotificationCompat.CATEGORY_CALL)
          .setOngoing(true)
          .setAutoCancel(false)
          .setOnlyAlertOnce(!isRinging)
          .setSilent(!isRinging)
          .setContentIntent(openPendingIntent)

      for (action in spec.actions) {
        when (action) {
          CallNotificationActionType.ANSWER -> {
            val pi = buildActionBroadcastPendingIntent(context, ACTION_ANSWER_CALL, REQ_ANSWER_CALL)
            builder.addAction(0, context.getString(R.string.action_answer), pi)
          }
          CallNotificationActionType.REJECT -> {
            val pi = buildActionBroadcastPendingIntent(context, ACTION_REJECT_CALL, REQ_REJECT_CALL)
            builder.addAction(0, context.getString(R.string.action_reject), pi)
          }
          CallNotificationActionType.OPEN_CALL -> {
            builder.addAction(0, context.getString(R.string.notif_action_open_call), openPendingIntent)
          }
          CallNotificationActionType.HANGUP -> {
            val pi = buildActionBroadcastPendingIntent(context, ACTION_HANGUP_CALL, REQ_HANGUP_CALL)
            builder.addAction(0, context.getString(R.string.notif_action_hangup), pi)
          }
        }
      }

      return builder.build()
    }

    internal fun buildRecordingForegroundNotification(
      context: Context,
      callerLabel: String,
    ): Notification {
      val activeState = InCallStateHolder.activeCall.value
      if (activeState != null) {
        val mappedCallState =
          when (activeState.phase) {
            InCallPhase.HOLDING -> Call.STATE_HOLDING
            InCallPhase.ACTIVE -> Call.STATE_ACTIVE
            InCallPhase.DIALING -> Call.STATE_DIALING
            InCallPhase.CONNECTING -> Call.STATE_CONNECTING
            InCallPhase.RINGING -> Call.STATE_RINGING
            InCallPhase.DISCONNECTED -> Call.STATE_ACTIVE
          }
        val resolvedLabel =
          activeState.callerDisplayName?.takeIf { it.isNotBlank() }
            ?: activeState.phoneNumber.ifBlank { callerLabel }
        val spec =
          resolveCallNotificationSpec(
            context = context,
            callState = mappedCallState,
            isOutgoing = activeState.isOutgoing,
            callerLabel = resolvedLabel,
            isRecording = true,
          )
        if (spec != null) {
          return buildCallNotification(context, spec)
        }
      }

      val openIntent =
        Intent(context, InCallActivity::class.java).apply {
          flags =
            Intent.FLAG_ACTIVITY_NEW_TASK or
              Intent.FLAG_ACTIVITY_SINGLE_TOP or
              Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
      val pendingIntent =
        PendingIntent.getActivity(
          context,
          REQ_OPEN_CALL,
          openIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
      return NotificationCompat.Builder(context, HyperContactsApp.CHANNEL_CALL_RECORDING)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(context.getString(R.string.notif_recording_title))
        .setContentText(context.getString(R.string.notif_recording_body, callerLabel))
        .setPriority(NotificationCompat.PRIORITY_MIN)
        .setCategory(NotificationCompat.CATEGORY_SERVICE)
        .setOngoing(true)
        .setSilent(true)
        .setAutoCancel(false)
        .setContentIntent(pendingIntent)
        .build()
    }

    private fun buildActionBroadcastPendingIntent(
      context: Context,
      action: String,
      requestCode: Int,
    ): PendingIntent {
      val intent =
        Intent(context, CallNotificationActionReceiver::class.java).apply {
          this.action = action
        }
      return PendingIntent.getBroadcast(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }
  }
}
