package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.res.Configuration
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.ai.GeminiCallRiskClassifier
import com.example.audio.CallAudioManager
import com.example.data.local.HyperDatabase
import com.example.data.preferences.PrivacyPreferences
import com.example.data.repository.HyperContactsRepository
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class HyperContactsApp : Application() {

  private val _localeTag = MutableStateFlow(Locale.getDefault().toLanguageTag())
  val localeTag: StateFlow<String> = _localeTag.asStateFlow()

  val applicationScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  val database: HyperDatabase by lazy { HyperDatabase.getInstance(this) }
  val privacyPreferences: PrivacyPreferences by lazy { PrivacyPreferences(this) }
  val aiClassifier: GeminiCallRiskClassifier by lazy { GeminiCallRiskClassifier(this) }
  val callAudioManager: CallAudioManager by lazy { CallAudioManager(this, applicationScope) }
  val repository: HyperContactsRepository by lazy {
    HyperContactsRepository(
      context = this,
      contactDao = database.contactDao(),
      callLogDao = database.callLogDao(),
      recordingDao = database.callRecordingDao(),
      ruleDao = database.smartBlockRuleDao(),
      reputationDao = database.spamReputationDao(),
      privacyPreferences = privacyPreferences,
      aiClassifier = aiClassifier,
    )
  }

  override fun onCreate() {
    super.onCreate()
    _localeTag.value = extractLocaleTag(resources.configuration)
    createNotificationChannels()
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    onLocaleConfigurationChanged(newConfig)
  }

  fun onLocaleConfigurationChanged(newConfig: Configuration) {
    val nextTag = extractLocaleTag(newConfig)
    if (nextTag != _localeTag.value) {
      _localeTag.value = nextTag
    }
    createNotificationChannels()
  }

  private fun extractLocaleTag(config: Configuration): String {
    val primaryLocale =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        config.locales.takeIf { !it.isEmpty }?.get(0)
      } else {
        @Suppress("DEPRECATION") config.locale
      }
    return (primaryLocale ?: Locale.getDefault()).toLanguageTag()
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java) ?: return
      // Remove legacy InCallService / screening / recording channels
      manager.deleteNotificationChannel("hyper_screening_channel")
      manager.deleteNotificationChannel("hyper_screening_channel_v2")
      manager.deleteNotificationChannel("hyper_incoming_call_channel")
      manager.deleteNotificationChannel("hyper_incoming_call_channel_v2")
      manager.deleteNotificationChannel("hyper_call_recording_fgs_v1")

      val alertSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      val alertAttrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_NOTIFICATION)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()

      val warningChannel =
        NotificationChannel(
            CHANNEL_SUSPICIOUS_ALERT,
            getString(R.string.channel_suspicious_name),
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            description = getString(R.string.channel_suspicious_desc)
            setSound(alertSoundUri, alertAttrs)
            enableVibration(true)
            setShowBadge(true)
          }
      manager.createNotificationChannel(warningChannel)

      val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
      val ringtoneAttrs =
        AudioAttributes.Builder()
          .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
          .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
          .build()
      val incomingCallChannel =
        NotificationChannel(
            CHANNEL_INCOMING_CALL,
            getString(R.string.channel_incoming_call_name),
            NotificationManager.IMPORTANCE_HIGH,
          )
          .apply {
            setSound(ringtoneUri, ringtoneAttrs)
            enableVibration(true)
            setShowBadge(true)
          }
      manager.createNotificationChannel(incomingCallChannel)

      val ongoingCallChannel =
        NotificationChannel(
            CHANNEL_ONGOING_CALL,
            getString(R.string.channel_ongoing_call_name),
            NotificationManager.IMPORTANCE_LOW,
          )
          .apply {
            description = getString(R.string.channel_ongoing_call_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
          }
      manager.createNotificationChannel(ongoingCallChannel)

      val recordingChannel =
        NotificationChannel(
            CHANNEL_CALL_RECORDING,
            getString(R.string.channel_recording_name),
            NotificationManager.IMPORTANCE_MIN,
          )
          .apply {
            description = getString(R.string.channel_recording_desc)
            setSound(null, null)
            enableVibration(false)
            setShowBadge(false)
          }
      manager.createNotificationChannel(recordingChannel)
    }
  }

  companion object {
    const val CHANNEL_SUSPICIOUS_ALERT = "hyper_suspicious_call_alert_v1"
    const val CHANNEL_INCOMING_CALL = "hyper_incoming_call_channel_v3"
    const val CHANNEL_ONGOING_CALL = "hyper_ongoing_call_channel_v1"
    const val CHANNEL_CALL_RECORDING = "hyper_call_recording_fgs_v2"
  }
}
