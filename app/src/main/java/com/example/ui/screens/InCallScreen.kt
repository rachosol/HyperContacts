package com.example.ui.screens

import android.telecom.CallAudioState
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddIcCall
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.HeadsetMic
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.audio.ActiveRecordingState
import com.example.service.ActiveInCallUiState
import com.example.service.AudioRouteOption
import com.example.service.InCallPhase
import com.example.ui.components.ContactAvatar
import com.example.ui.components.formatDuration
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InCallScreen(
  callState: ActiveInCallUiState,
  recordingState: ActiveRecordingState,
  onAnswer: () -> Unit,
  onHangup: () -> Unit,
  onToggleMute: () -> Unit,
  onToggleSpeakerOrEarpiece: () -> Unit,
  onSelectAudioRoute: (Int) -> Unit,
  onSendDtmf: (Char) -> Unit,
  onToggleHold: () -> Unit,
  onAddCall: () -> Unit,
  onMergeConference: () -> Unit,
  onSwapCalls: () -> Unit,
  onToggleRecording: () -> Unit,
) {
  var showKeypad by remember { mutableStateOf(false) }
  var showAudioRouteSheet by remember { mutableStateOf(false) }
  var callElapsedSeconds by remember { mutableIntStateOf(0) }

  LaunchedEffect(callState.phase, callState.connectedAtMillis) {
    val startMs = callState.connectedAtMillis
    if (startMs == null) {
      callElapsedSeconds = 0
      return@LaunchedEffect
    }
    while (true) {
      callElapsedSeconds = ((System.currentTimeMillis() - startMs) / 1000L).toInt().coerceAtLeast(0)
      if (callState.phase != InCallPhase.ACTIVE) break
      delay(1000L)
    }
  }

  val accentGlow =
    when (callState.phase) {
      InCallPhase.ACTIVE -> HyperEmerald
      InCallPhase.HOLDING -> HyperAmber
      else -> HyperBlue
    }

  val primaryTitle =
    callState.callerDisplayName?.takeIf { it.isNotBlank() } ?: callState.phoneNumber
  val showSubNumber =
    !callState.callerDisplayName.isNullOrBlank() &&
      callState.callerDisplayName != callState.phoneNumber &&
      !callState.isConference

  val statusLabel =
    when (callState.phase) {
      InCallPhase.RINGING -> stringResource(R.string.incall_status_ringing)
      InCallPhase.DIALING -> stringResource(R.string.incall_status_dialing)
      InCallPhase.CONNECTING -> stringResource(R.string.incall_status_connecting)
      InCallPhase.ACTIVE -> stringResource(R.string.incall_status_active)
      InCallPhase.HOLDING -> stringResource(R.string.incall_status_holding)
      InCallPhase.DISCONNECTED -> stringResource(R.string.incall_status_ended)
    }

  val audioRouteIcon =
    when (callState.currentAudioRoute) {
      CallAudioState.ROUTE_BLUETOOTH -> Icons.Filled.BluetoothAudio
      CallAudioState.ROUTE_WIRED_HEADSET -> Icons.Filled.HeadsetMic
      CallAudioState.ROUTE_SPEAKER -> Icons.Filled.VolumeUp
      else -> Icons.Filled.PhoneInTalk
    }

  val audioRouteLabel =
    when (callState.currentAudioRoute) {
      CallAudioState.ROUTE_BLUETOOTH -> stringResource(R.string.incall_audio_bluetooth)
      CallAudioState.ROUTE_WIRED_HEADSET -> stringResource(R.string.incall_audio_wired)
      CallAudioState.ROUTE_SPEAKER -> stringResource(R.string.incall_speaker)
      else -> stringResource(R.string.incall_audio_earpiece)
    }

  val isAudioHighlighted =
    callState.currentAudioRoute == CallAudioState.ROUTE_SPEAKER ||
      callState.currentAudioRoute == CallAudioState.ROUTE_BLUETOOTH

  Box(
    modifier =
      Modifier.fillMaxSize()
        .background(
          Brush.verticalGradient(
            listOf(
              Color(0xFF070C18),
              Color(0xFF0D1831),
              Color(0xFF070B14),
            )
          )
        )
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .testTag("incall_fullscreen"),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .widthIn(max = 520.dp)
          .padding(horizontal = 24.dp, vertical = 20.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.SpaceBetween,
    ) {
      // TOP: Secondary call bar + Caller identity + Status + Timer + Recording pill
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (callState.hasSecondCall && !callState.secondaryCallLabel.isNullOrBlank()) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color.White.copy(alpha = 0.09f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
            modifier =
              Modifier.fillMaxWidth()
                .padding(bottom = 14.dp)
                .clickable(role = Role.Button, onClick = onSwapCalls)
                .testTag("incall_secondary_call_bar"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Filled.Pause,
                  contentDescription = null,
                  tint = HyperAmber,
                  modifier = Modifier.size(16.dp),
                )
                Column {
                  Text(
                    text = callState.secondaryCallLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = stringResource(R.string.incall_status_holding),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFB3C0D9),
                  )
                }
              }
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.SwapCalls,
                  contentDescription = stringResource(R.string.incall_swap_call),
                  tint = HyperBlue,
                  modifier = Modifier.size(18.dp),
                )
                Text(
                  text = stringResource(R.string.incall_swap_call),
                  style = MaterialTheme.typography.labelMedium,
                  color = Color(0xFF8AB8FF),
                )
              }
            }
          }
        }

        Spacer(Modifier.height(10.dp))

        Box(
          modifier =
            Modifier.size(92.dp)
              .clip(CircleShape)
              .background(accentGlow.copy(alpha = 0.16f)),
          contentAlignment = Alignment.Center,
        ) {
          ContactAvatar(name = primaryTitle, size = 78.dp)
        }

        Spacer(Modifier.height(16.dp))

        Text(
          text = primaryTitle,
          style = MaterialTheme.typography.headlineMedium,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          textAlign = TextAlign.Center,
          modifier = Modifier.testTag("incall_caller_title"),
        )

        if (showSubNumber) {
          Spacer(Modifier.height(4.dp))
          Text(
            text = callState.phoneNumber,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            color = Color(0xFFAEBCD6),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.testTag("incall_caller_number"),
          )
        }

        Spacer(Modifier.height(8.dp))

        if (callState.phase == InCallPhase.ACTIVE && callState.connectedAtMillis != null) {
          Text(
            text = formatCallTimer(callElapsedSeconds),
            style =
              MaterialTheme.typography.titleLarge.copy(
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.SemiBold,
              ),
            color = HyperEmerald,
            modifier = Modifier.testTag("incall_timer_text"),
          )
        } else {
          Text(
            text = statusLabel,
            style = MaterialTheme.typography.titleMedium,
            color =
              when (callState.phase) {
                InCallPhase.HOLDING -> HyperAmber
                else -> Color(0xFF9FB8E6)
              },
            fontWeight = FontWeight.Medium,
            modifier = Modifier.testTag("incall_status_text"),
          )
          if (callState.phase == InCallPhase.HOLDING && callState.connectedAtMillis != null) {
            Spacer(Modifier.height(2.dp))
            Text(
              text = formatCallTimer(callElapsedSeconds),
              style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
              color = Color(0xFF9FAEC8),
              modifier = Modifier.testTag("incall_timer_text"),
            )
          }
        }

        AnimatedVisibility(visible = recordingState.isRecording) {
          RecordingActivePill(
            elapsedSeconds = recordingState.elapsedSeconds,
            modifier = Modifier.padding(top = 14.dp),
          )
        }

        AnimatedVisibility(visible = callState.canMergeConference) {
          Button(
            onClick = onMergeConference,
            shape = RoundedCornerShape(20.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = HyperBlue,
                contentColor = Color.White,
              ),
            modifier = Modifier.padding(top = 12.dp).testTag("incall_merge_conference_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.CallMerge,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.incall_merge_conference))
          }
        }
      }

      // MIDDLE + BOTTOM: Controls or DTMF Keypad + Hang Up
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (callState.phase == InCallPhase.RINGING) {
          Spacer(Modifier.height(24.dp))
          Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = HyperRed,
                shadowElevation = 6.dp,
                modifier =
                  Modifier.size(72.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onHangup)
                    .testTag("incall_hangup_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.CallEnd,
                    contentDescription = stringResource(R.string.incall_hangup),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                  )
                }
              }
              Spacer(Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.incall_hangup),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFD8E0F0),
              )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              Surface(
                shape = CircleShape,
                color = HyperEmerald,
                shadowElevation = 6.dp,
                modifier =
                  Modifier.size(72.dp)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onAnswer)
                    .testTag("incall_answer_button"),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Call,
                    contentDescription = stringResource(R.string.incall_answer),
                    tint = Color.White,
                    modifier = Modifier.size(32.dp),
                  )
                }
              }
              Spacer(Modifier.height(8.dp))
              Text(
                text = stringResource(R.string.incall_answer),
                style = MaterialTheme.typography.labelLarge,
                color = Color(0xFFD8E0F0),
              )
            }
          }
        } else {
          AnimatedContent(targetState = showKeypad, label = "incall_controls_or_keypad") { keypadOpen ->
            if (keypadOpen) {
              InCallDtmfKeypad(
                digits = callState.dtmfDigits,
                onPressDigit = onSendDtmf,
                onHide = { showKeypad = false },
              )
            } else {
              Column(
                modifier = Modifier.fillMaxWidth().testTag("incall_control_grid"),
                verticalArrangement = Arrangement.spacedBy(18.dp),
              ) {
                // Row 1: Mute | Keypad | Audio Route
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                  InCallActionTile(
                    icon = if (callState.isMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                    label = stringResource(R.string.incall_mute),
                    active = callState.isMuted,
                    activeColor = Color.White,
                    activeContentColor = Color(0xFF0A1429),
                    testTag = "incall_mute_button",
                    onClick = onToggleMute,
                  )
                  InCallActionTile(
                    icon = Icons.Filled.Dialpad,
                    label = stringResource(R.string.incall_keypad),
                    active = false,
                    testTag = "incall_keypad_button",
                    onClick = { showKeypad = true },
                  )
                  InCallActionTile(
                    icon = audioRouteIcon,
                    label = audioRouteLabel,
                    active = isAudioHighlighted,
                    activeColor = Color.White,
                    activeContentColor = Color(0xFF0A1429),
                    testTag = "incall_audio_route_button",
                    onClick = {
                      if (callState.hasExternalAudioRoute) {
                        showAudioRouteSheet = true
                      } else {
                        onToggleSpeakerOrEarpiece()
                      }
                    },
                  )
                }

                // Row 2: Add Call | Hold | Record
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                  InCallActionTile(
                    icon = Icons.Filled.AddIcCall,
                    label = stringResource(R.string.incall_add_call),
                    active = false,
                    testTag = "incall_add_call_button",
                    onClick = onAddCall,
                  )
                  InCallActionTile(
                    icon = if (callState.isHolding) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                    label = stringResource(R.string.incall_hold),
                    active = callState.isHolding,
                    activeColor = HyperAmber,
                    activeContentColor = Color(0xFF1A1200),
                    enabled =
                      callState.phase == InCallPhase.ACTIVE ||
                        callState.phase == InCallPhase.HOLDING,
                    testTag = "incall_hold_button",
                    onClick = onToggleHold,
                  )
                  InCallActionTile(
                    icon =
                      if (recordingState.isRecording) Icons.Filled.Stop
                      else Icons.Filled.FiberManualRecord,
                    label =
                      if (recordingState.isRecording) stringResource(R.string.incall_stop_record)
                      else stringResource(R.string.incall_record),
                    active = recordingState.isRecording,
                    activeColor = HyperRed,
                    activeContentColor = Color.White,
                    enabled = recordingState.isRecording || callState.phase == InCallPhase.ACTIVE,
                    testTag = "incall_record_button",
                    onClick = onToggleRecording,
                  )
                }
              }
            }
          }

          Spacer(Modifier.height(26.dp))

          // Centered Red Hang Up Button
          Surface(
            shape = CircleShape,
            color = HyperRed,
            shadowElevation = 8.dp,
            modifier =
              Modifier.size(72.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onHangup)
                .testTag("incall_hangup_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.CallEnd,
                contentDescription = stringResource(R.string.incall_hangup),
                tint = Color.White,
                modifier = Modifier.size(32.dp),
              )
            }
          }
          Spacer(Modifier.height(8.dp))
        }
      }
    }
  }

  if (showAudioRouteSheet) {
    ModalBottomSheet(
      onDismissRequest = { showAudioRouteSheet = false },
      sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
      containerColor = Color(0xFF111A2E),
      contentColor = Color.White,
      modifier = Modifier.testTag("incall_audio_route_sheet"),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = stringResource(R.string.incall_audio_selector_title),
          style = MaterialTheme.typography.titleMedium,
          color = Color.White,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(bottom = 6.dp),
        )
        callState.availableAudioRoutes.forEach { option ->
          val selected = callState.currentAudioRoute == option.telecomRoute
          val (icon, label, tag) =
            when (option) {
              AudioRouteOption.BLUETOOTH ->
                Triple(
                  Icons.Filled.BluetoothAudio,
                  stringResource(R.string.incall_audio_bluetooth),
                  "audio_route_option_bluetooth",
                )
              AudioRouteOption.WIRED_HEADSET ->
                Triple(
                  Icons.Filled.HeadsetMic,
                  stringResource(R.string.incall_audio_wired),
                  "audio_route_option_wired",
                )
              AudioRouteOption.EARPIECE ->
                Triple(
                  Icons.Filled.PhoneInTalk,
                  stringResource(R.string.incall_audio_earpiece),
                  "audio_route_option_earpiece",
                )
              AudioRouteOption.SPEAKER ->
                Triple(
                  Icons.Filled.VolumeUp,
                  stringResource(R.string.incall_speaker),
                  "audio_route_option_speaker",
                )
            }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color =
              if (selected) HyperBlue.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
            border =
              if (selected) BorderStroke(1.dp, HyperBlue) else null,
            modifier =
              Modifier.fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(16.dp))
                .clickable(role = Role.Button) {
                  onSelectAudioRoute(option.telecomRoute)
                  showAudioRouteSheet = false
                }
                .testTag(tag),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = icon,
                  contentDescription = null,
                  tint = if (selected) Color(0xFF7CB2FF) else Color(0xFFD5DEF0),
                )
                Text(
                  text = label,
                  style = MaterialTheme.typography.bodyLarge,
                  color = Color.White,
                  fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                )
              }
              if (selected) {
                Icon(
                  imageVector = Icons.Filled.Check,
                  contentDescription = null,
                  tint = HyperEmerald,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun RecordingActivePill(
  elapsedSeconds: Int,
  modifier: Modifier = Modifier,
) {
  val infiniteTransition = rememberInfiniteTransition(label = "recording_pulse")
  val dotAlpha by
    infiniteTransition.animateFloat(
      initialValue = 0.25f,
      targetValue = 1f,
      animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
      label = "recording_dot_alpha",
    )

  Surface(
    shape = RoundedCornerShape(50),
    color = HyperRed.copy(alpha = 0.20f),
    border = BorderStroke(1.dp, HyperRed.copy(alpha = 0.7f)),
    modifier = modifier.testTag("incall_recording_indicator"),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier.size(10.dp)
            .alpha(dotAlpha)
            .clip(CircleShape)
            .background(HyperRed)
      )
      Text(
        text = stringResource(R.string.incall_recording_badge),
        style = MaterialTheme.typography.labelLarge,
        color = Color(0xFFFFD8DD),
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = formatDuration(elapsedSeconds),
        style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
        color = Color.White,
        fontWeight = FontWeight.Bold,
      )
    }
  }
}

@Composable
private fun InCallActionTile(
  icon: ImageVector,
  label: String,
  active: Boolean,
  activeColor: Color = Color.White,
  activeContentColor: Color = Color(0xFF0A1429),
  enabled: Boolean = true,
  testTag: String,
  onClick: () -> Unit,
) {
  val containerColor =
    when {
      !enabled -> Color.White.copy(alpha = 0.05f)
      active -> activeColor
      else -> Color.White.copy(alpha = 0.12f)
    }
  val contentColor =
    when {
      !enabled -> Color.White.copy(alpha = 0.35f)
      active -> activeContentColor
      else -> Color.White
    }

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    modifier = Modifier.width(96.dp),
  ) {
    Surface(
      shape = CircleShape,
      color = containerColor,
      border =
        if (!active && enabled) BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)) else null,
      modifier =
        Modifier.size(64.dp)
          .minimumInteractiveComponentSize()
          .clip(CircleShape)
          .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
          .testTag(testTag),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = contentColor,
          modifier = Modifier.size(26.dp),
        )
      }
    }
    Spacer(Modifier.height(7.dp))
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (enabled) Color(0xFFE0E8F7) else Color(0xFF6B778F),
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
private fun InCallDtmfKeypad(
  digits: String,
  onPressDigit: (Char) -> Unit,
  onHide: () -> Unit,
) {
  val rows =
    remember {
      listOf(
        listOf('1' to "", '2' to "ABC", '3' to "DEF"),
        listOf('4' to "GHI", '5' to "JKL", '6' to "MNO"),
        listOf('7' to "PQRS", '8' to "TUV", '9' to "WXYZ"),
        listOf('*' to "", '0' to "+", '#' to ""),
      )
    }

  Column(
    modifier = Modifier.fillMaxWidth().testTag("incall_dtmf_keypad"),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(14.dp),
      color = Color.White.copy(alpha = 0.08f),
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
    ) {
      Text(
        text = digits.ifEmpty { " " },
        style =
          MaterialTheme.typography.titleLarge.copy(
            fontFamily = JetBrainsMono,
            letterSpacing = 2.sp,
          ),
        color = Color.White,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 12.dp).testTag("incall_dtmf_digits"),
      )
    }

    rows.forEach { row ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
      ) {
        row.forEach { (digit, sub) ->
          Surface(
            shape = CircleShape,
            color = Color.White.copy(alpha = 0.12f),
            modifier =
              Modifier.size(66.dp)
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(role = Role.Button) { onPressDigit(digit) }
                .testTag("dtmf_key_$digit"),
          ) {
            Column(
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = digit.toString(),
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMono),
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
              )
              if (sub.isNotEmpty()) {
                Text(
                  text = sub,
                  style = MaterialTheme.typography.labelSmall,
                  color = Color(0xFF9FB0D1),
                  fontSize = 9.sp,
                )
              }
            }
          }
        }
      }
    }

    TextButton(
      onClick = onHide,
      modifier = Modifier.testTag("incall_keypad_hide_button"),
    ) {
      Icon(
        imageVector = Icons.Filled.KeyboardArrowDown,
        contentDescription = null,
        tint = Color(0xFFB5C7E8),
      )
      Spacer(Modifier.width(4.dp))
      Text(
        text = stringResource(R.string.incall_hide_keypad),
        color = Color(0xFFB5C7E8),
      )
    }
  }
}

internal fun formatCallTimer(totalSeconds: Int): String {
  val safe = totalSeconds.coerceAtLeast(0)
  val h = safe / 3600
  val m = (safe % 3600) / 60
  val s = safe % 60
  return if (h > 0) {
    String.format(Locale.getDefault(), "%02d:%02d:%02d", h, m, s)
  } else {
    String.format(Locale.getDefault(), "%02d:%02d", m, s)
  }
}
