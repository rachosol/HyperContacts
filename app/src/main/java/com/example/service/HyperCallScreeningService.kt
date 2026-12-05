package com.example.service

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.telecom.Call
import android.telecom.CallScreeningService
import android.telecom.Connection
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.HyperContactsApp
import com.example.MainActivity
import com.example.R
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.RiskLevel
import com.example.data.local.StirShakenStatus
import com.example.data.repository.ScreeningVerdict
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class SuspiciousCallAlert(
  val phoneNumber: String,
  val cnapLabel: String?,
  val countryRegion: String,
  val reason: String,
  val source: String,
  val stirShakenStatus: StirShakenStatus,
  val timestamp: Long = System.currentTimeMillis(),
)

object ScreeningEventBus {
  private val _suspiciousAlert = MutableStateFlow<SuspiciousCallAlert?>(null)
  val suspiciousAlert: StateFlow<SuspiciousCallAlert?> = _suspiciousAlert.asStateFlow()

  fun postSuspiciousAlert(alert: SuspiciousCallAlert) {
    _suspiciousAlert.value = alert
  }

  fun clearAlert() {
    _suspiciousAlert.value = null
  }
}

class HyperCallScreeningService : CallScreeningService() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onScreenCall(callDetails: Call.Details) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
        shouldSkipCallScreening(callDetails.callDirection)
    ) {
      respondToCall(
        callDetails,
        CallResponse.Builder()
          .setDisallowCall(false)
          .setRejectCall(false)
          .setSilenceCall(false)
          .setSkipCallLog(false)
          .setSkipNotification(false)
          .build(),
      )
      return
    }

    val rawNumber =
      callDetails.handle?.schemeSpecificPart?.trim().orEmpty().ifBlank {
        getString(R.string.hidden_number_label)
      }
    val cnapDisplay = callDetails.callerDisplayName?.trim()?.takeIf { it.isNotBlank() }
    val stirStatus =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        when (callDetails.callerNumberVerificationStatus) {
          Connection.VERIFICATION_STATUS_PASSED -> StirShakenStatus.PASSED
          Connection.VERIFICATION_STATUS_FAILED -> StirShakenStatus.FAILED
          else -> StirShakenStatus.NOT_VERIFIED
        }
      } else {
        StirShakenStatus.NOT_VERIFIED
      }

    val app = application as HyperContactsApp
    val repository = app.repository

    serviceScope.launch {
      val verdict =
        try {
          repository.evaluateIncomingCall(
            phoneNumber = rawNumber,
            stirShakenStatus = stirStatus,
            cnapDisplayName = cnapDisplay,
          )
        } catch (ce: CancellationException) {
          throw ce
        } catch (_: Exception) {
          ScreeningVerdict.Allow(
            matchedContact = null,
            reason = getString(R.string.ai_reason_low_default),
            riskLevel = RiskLevel.SAFE,
            source = "FALLBACK_ALLOW",
          )
        }

      when (verdict) {
        is ScreeningVerdict.Block -> {
          respondToCall(
            callDetails,
            CallResponse.Builder()
              .setDisallowCall(true)
              .setRejectCall(true)
              .setSilenceCall(true)
              .setSkipCallLog(false)
              .setSkipNotification(true)
              .build(),
          )
          repository.logCall(
            CallLogEntity(
              phoneNumber = rawNumber,
              contactName = null,
              direction = CallDirection.BLOCKED,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion,
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirStatus,
              riskLevel = RiskLevel.HIGH,
              blockReason = verdict.reason,
            )
          )
        }
        is ScreeningVerdict.WarnMedium -> {
          respondToCall(
            callDetails,
            CallResponse.Builder()
              .setDisallowCall(false)
              .setRejectCall(false)
              .setSilenceCall(false)
              .setSkipCallLog(false)
              .setSkipNotification(false)
              .build(),
          )
          val alert =
            SuspiciousCallAlert(
              phoneNumber = rawNumber,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion,
              reason = verdict.reason,
              source = verdict.source,
              stirShakenStatus = stirStatus,
            )
          ScreeningEventBus.postSuspiciousAlert(alert)
          postSuspiciousHeadsUpNotification(alert)
          repository.logCall(
            CallLogEntity(
              phoneNumber = rawNumber,
              contactName = verdict.cnapLabel,
              direction = CallDirection.SCREENED_CAUTION,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion,
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirStatus,
              riskLevel = RiskLevel.CAUTION,
            )
          )
        }
        is ScreeningVerdict.Allow -> {
          respondToCall(
            callDetails,
            CallResponse.Builder()
              .setDisallowCall(false)
              .setRejectCall(false)
              .setSilenceCall(false)
              .build(),
          )
          val logDirection =
            if (verdict.matchedContact != null) CallDirection.INCOMING
            else CallDirection.SCREENED_ALLOWED
          repository.logCall(
            CallLogEntity(
              phoneNumber = rawNumber,
              contactName = verdict.matchedContact?.name ?: verdict.cnapLabel,
              direction = logDirection,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion,
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirStatus,
              riskLevel = RiskLevel.SAFE,
            )
          )
        }
      }
    }
  }

  private fun postSuspiciousHeadsUpNotification(alert: SuspiciousCallAlert) {
    if (
      Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
          PackageManager.PERMISSION_GRANTED
    ) {
      return
    }
    val openIntent =
      Intent(this, MainActivity::class.java).apply {
        flags =
          Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_SINGLE_TOP or
            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        putExtra(EXTRA_OPEN_FILTERED_HISTORY, true)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        this,
        NOTIFICATION_ID_SUSPICIOUS_ALERT,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    val callerLabel =
      if (!alert.cnapLabel.isNullOrBlank()) "${alert.phoneNumber} (${alert.cnapLabel})"
      else alert.phoneNumber
    val title = getString(R.string.notif_suspicious_title)
    val body = getString(R.string.notif_suspicious_body, callerLabel, alert.reason)

    val notification =
      NotificationCompat.Builder(this, HyperContactsApp.CHANNEL_SUSPICIOUS_ALERT)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_CALL)
        .setAutoCancel(true)
        .setTimeoutAfter(45_000L)
        .setContentIntent(pendingIntent)
        .build()

    getSystemService(NotificationManager::class.java)
      ?.notify(NOTIFICATION_ID_SUSPICIOUS_ALERT, notification)
  }

  override fun onDestroy() {
    super.onDestroy()
    serviceScope.cancel()
  }

  companion object {
    const val EXTRA_OPEN_FILTERED_HISTORY = "extra_open_filtered_history"
    const val NOTIFICATION_ID_SUSPICIOUS_ALERT = 301

    internal fun shouldSkipCallScreening(callDirection: Int): Boolean =
      callDirection == Call.Details.DIRECTION_OUTGOING ||
        callDirection != Call.Details.DIRECTION_INCOMING
  }
}
