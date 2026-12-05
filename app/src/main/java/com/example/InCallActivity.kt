package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.InCallStateHolder
import com.example.ui.screens.InCallScreen
import com.example.ui.theme.HyperContactsTheme

class InCallActivity : FragmentActivity() {

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    configureLockScreenDisplay()
    enableEdgeToEdge()

    val app = application as HyperContactsApp

    setContent {
      HyperContactsTheme(darkTheme = true) {
        val activeCall by InCallStateHolder.activeCall.collectAsStateWithLifecycle()
        val recordingState by app.callAudioManager.recordingState.collectAsStateWithLifecycle()

        val micPermissionLauncher =
          rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
              InCallStateHolder.toggleRecording(this@InCallActivity)
            } else {
              Toast.makeText(
                  this@InCallActivity,
                  getString(R.string.msg_need_mic_record),
                  Toast.LENGTH_SHORT,
                )
                .show()
            }
          }

        LaunchedEffect(activeCall) {
          if (activeCall == null) {
            finish()
          }
        }

        val currentCall = activeCall ?: return@HyperContactsTheme

        InCallScreen(
          callState = currentCall,
          recordingState = recordingState,
          onAnswer = InCallStateHolder::answerCall,
          onHangup = InCallStateHolder::rejectOrDisconnectCall,
          onToggleMute = InCallStateHolder::toggleMute,
          onToggleSpeakerOrEarpiece = InCallStateHolder::toggleSpeakerOrEarpiece,
          onSelectAudioRoute = InCallStateHolder::selectAudioRoute,
          onSendDtmf = InCallStateHolder::sendDtmfTone,
          onToggleHold = InCallStateHolder::toggleHold,
          onAddCall = { InCallStateHolder.prepareAddCall(this@InCallActivity) },
          onMergeConference = InCallStateHolder::mergeCalls,
          onSwapCalls = InCallStateHolder::swapCalls,
          onToggleRecording = {
            val hasMic =
              ContextCompat.checkSelfPermission(
                this@InCallActivity,
                Manifest.permission.RECORD_AUDIO,
              ) == PackageManager.PERMISSION_GRANTED
            if (!hasMic && !recordingState.isRecording) {
              micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            } else {
              InCallStateHolder.toggleRecording(this@InCallActivity).onFailure { err ->
                Toast.makeText(
                    this@InCallActivity,
                    err.localizedMessage ?: getString(R.string.msg_need_mic_record),
                    Toast.LENGTH_SHORT,
                  )
                  .show()
              }
            }
          },
        )
      }
    }
  }

  override fun onConfigurationChanged(newConfig: Configuration) {
    super.onConfigurationChanged(newConfig)
    (application as? HyperContactsApp)?.onLocaleConfigurationChanged(newConfig)
  }

  private fun configureLockScreenDisplay() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
      setShowWhenLocked(true)
      setTurnScreenOn(true)
    } else {
      @Suppress("DEPRECATION")
      window.addFlags(
        WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
          WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
      )
    }
    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
  }
}
