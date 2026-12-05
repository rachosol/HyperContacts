package com.example.service

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.HyperContactsApp
import com.example.R
import com.example.audio.CallAudioManager
import com.example.audio.CompletedRecording
import java.lang.ref.WeakReference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AccessibilityRecordRequest(
  val phoneNumber: String,
  val contactName: String?,
  val callerLabel: String,
  val announceNotice: Boolean,
  val isOutgoing: Boolean,
)

/**
 * Dedicated AccessibilityService used solely to allow call audio capture during active voice calls
 * on Xiaomi/HyperOS and modern Android versions where MODE_IN_CALL blocks standard app recording.
 * Does not inspect or read any window content (canRetrieveWindowContent = false).
 */
class CallRecordingAccessibilityService : AccessibilityService() {

  @Volatile private var isForegroundActive: Boolean = false

  override fun onServiceConnected() {
    super.onServiceConnected()
    activeServiceRef = WeakReference(this)
    _isConnected.value = true
    Log.i(TAG, "CallRecordingAccessibilityService connected and ready for call audio capture")
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Intentionally empty: this service never reads or processes UI/window content.
  }

  override fun onInterrupt() {
    // Nothing to interrupt.
  }

  override fun onUnbind(intent: Intent?): Boolean {
    stopRecordingFromService(removeNotification = true)
    demoteForeground(removeNotification = true)
    if (activeServiceRef?.get() === this) {
      activeServiceRef = null
    }
    _isConnected.value = false
    Log.i(TAG, "CallRecordingAccessibilityService unbound")
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    stopRecordingFromService(removeNotification = true)
    demoteForeground(removeNotification = true)
    if (activeServiceRef?.get() === this) {
      activeServiceRef = null
    }
    _isConnected.value = false
    super.onDestroy()
  }

  internal fun startRecordingFromService(request: AccessibilityRecordRequest): Result<String> {
    val app =
      application as? HyperContactsApp
        ?: return Result.failure(IllegalStateException("HyperContactsApp unavailable"))

    val hasMic =
      ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasMic) {
      Log.e(TAG, "AccessibilityService cannot start recording: RECORD_AUDIO not granted")
      return Result.failure(SecurityException(getString(R.string.msg_need_mic_record)))
    }

    promoteToMicrophoneForeground(request.callerLabel)

    val result =
      app.callAudioManager.startRecording(
        phoneNumber = request.phoneNumber,
        contactName = request.contactName,
        announceNotice = request.announceNotice,
        isOutgoing = request.isOutgoing,
        recorderContext = this,
        sourcePriority = CallAudioManager.ACCESSIBILITY_AUDIO_SOURCE_PRIORITY,
      )

    if (result.isSuccess) {
      Log.i(
        TAG,
        "Call recording started inside CallRecordingAccessibilityService -> ${result.getOrNull()}",
      )
    } else {
      Log.e(
        TAG,
        "Call recording failed inside CallRecordingAccessibilityService",
        result.exceptionOrNull(),
      )
      demoteForeground()
    }
    return result
  }

  internal fun stopRecordingFromService(removeNotification: Boolean = false): CompletedRecording? {
    val app = application as? HyperContactsApp
    val completed = app?.callAudioManager?.stopRecording()
    demoteForeground(removeNotification = removeNotification)
    if (completed != null) {
      Log.i(
        TAG,
        "Call recording stopped in CallRecordingAccessibilityService: size=${completed.fileSizeBytes}B, duration=${completed.durationSeconds}s, file=${completed.filePath}",
      )
    }
    return completed
  }

  private fun promoteToMicrophoneForeground(callerLabel: String): Boolean {
    val notification =
      HyperInCallService.buildRecordingForegroundNotification(
        context = this,
        callerLabel = callerLabel,
      )

    return try {
      val fgsType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
          0
        }
      ServiceCompat.startForeground(
        this,
        NOTIFICATION_ID_ACCESSIBILITY_RECORDING,
        notification,
        fgsType,
      )
      isForegroundActive = true
      Log.i(TAG, "AccessibilityService promoted to FOREGROUND_SERVICE_TYPE_MICROPHONE (shared id=$NOTIFICATION_ID_ACCESSIBILITY_RECORDING)")
      true
    } catch (e: Exception) {
      Log.e(TAG, "Failed to start microphone foreground service on AccessibilityService", e)
      false
    }
  }

  internal fun demoteForeground(removeNotification: Boolean = false) {
    val shouldRemove = removeNotification || InCallStateHolder.activeCall.value == null
    if (isForegroundActive) {
      isForegroundActive = false
      runCatching {
        val flag =
          if (shouldRemove) ServiceCompat.STOP_FOREGROUND_REMOVE
          else ServiceCompat.STOP_FOREGROUND_DETACH
        ServiceCompat.stopForeground(this, flag)
      }.onFailure { e ->
        Log.e(TAG, "Error stopping microphone foreground service on AccessibilityService", e)
      }
    }
    if (shouldRemove) {
      getSystemService(NotificationManager::class.java)
        ?.cancel(NOTIFICATION_ID_ACCESSIBILITY_RECORDING)
    }
  }

  companion object {
    const val TAG = "CallRecA11yService"
    const val NOTIFICATION_ID_ACCESSIBILITY_RECORDING = HyperInCallService.NOTIFICATION_ID_ONGOING_CALL

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    @Volatile private var activeServiceRef: WeakReference<CallRecordingAccessibilityService>? = null

    fun isRunning(): Boolean = activeServiceRef?.get() != null

    fun startCallRecording(request: AccessibilityRecordRequest): Result<String>? {
      val service = activeServiceRef?.get() ?: return null
      return service.startRecordingFromService(request)
    }

    fun stopCallRecording(removeNotification: Boolean = false): CompletedRecording? {
      val service = activeServiceRef?.get() ?: return null
      return service.stopRecordingFromService(removeNotification = removeNotification)
    }

    fun demoteActiveForeground(removeNotification: Boolean = false) {
      activeServiceRef?.get()?.demoteForeground(removeNotification = removeNotification)
    }

    /**
     * Checks whether [CallRecordingAccessibilityService] is either live-connected or enabled in
     * Android's Secure accessibility settings.
     */
    fun isEnabledInSystemSettings(context: Context): Boolean {
      if (isRunning()) return true
      val enabledServices =
        runCatching {
            Settings.Secure.getString(
              context.contentResolver,
              Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            )
          }
          .getOrNull()
          .orEmpty()
      if (enabledServices.isBlank()) return false

      val expectedComponent =
        ComponentName(context.packageName, CallRecordingAccessibilityService::class.java.name)
      val expectedShort = expectedComponent.flattenToShortString()
      val expectedFull = expectedComponent.flattenToString()

      return enabledServices.split(':').any { entry ->
        val trimmed = entry.trim()
        trimmed.equals(expectedFull, ignoreCase = true) ||
          trimmed.equals(expectedShort, ignoreCase = true) ||
          ComponentName.unflattenFromString(trimmed)?.className == expectedComponent.className
      }
    }
  }
}
