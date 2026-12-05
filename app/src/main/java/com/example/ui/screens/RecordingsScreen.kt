package com.example.ui.screens

import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.audio.ActiveRecordingState
import com.example.audio.CallAudioManager
import com.example.audio.PlaybackState
import com.example.data.local.CallRecordingEntity
import com.example.data.preferences.PrivacySettings
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.HyperCard
import com.example.ui.components.formatDuration
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono
import java.io.File
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun RecordingsScreen(
  recordings: List<CallRecordingEntity>,
  recordingState: ActiveRecordingState,
  playbackState: PlaybackState,
  privacySettings: PrivacySettings,
  vaultUnlocked: Boolean,
  onUnlockVault: (String) -> Boolean,
  onUnlockVaultWithBiometric: () -> Unit,
  onLockVault: () -> Unit,
  onStartRecording: (String, String?) -> Unit,
  onStopRecording: () -> Unit,
  onTogglePlay: (CallRecordingEntity) -> Unit,
  onTogglePlaybackOutput: () -> Unit = {},
  onToggleVoiceBoost: () -> Unit = {},
  onDisposeRecordingsScreen: () -> Unit = {},
  onCycleSpeed: () -> Unit,
  onSeek: (Int) -> Unit,
  onDeleteRecording: (CallRecordingEntity) -> Unit,
  onDeleteRecordings: (List<CallRecordingEntity>) -> Unit = { items -> items.forEach(onDeleteRecording) },
  onShowMessage: (String) -> Unit = {},
) {
  val context = LocalContext.current
  var pinInput by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf(false) }

  DisposableEffect(Unit) {
    onDispose { onDisposeRecordingsScreen() }
  }

  var isSelectionMode by remember { mutableStateOf(false) }
  var selectedIds by remember { mutableStateOf(setOf<Long>()) }
  var pendingDeleteSingle by remember { mutableStateOf<CallRecordingEntity?>(null) }
  var showBulkDeleteConfirm by remember { mutableStateOf(false) }

  LaunchedEffect(recordings) {
    val validIds = recordings.map { it.id }.toSet()
    val filtered = selectedIds.intersect(validIds)
    if (filtered.size != selectedIds.size) {
      selectedIds = filtered
    }
    if (recordings.isEmpty() && isSelectionMode) {
      isSelectionMode = false
    }
  }

  BackHandler(enabled = isSelectionMode) {
    isSelectionMode = false
    selectedIds = emptySet()
  }

  val hasPin = privacySettings.vaultPin.isNotEmpty()
  val biometricAvailable =
    remember(context) {
      BiometricManager.from(context)
        .canAuthenticate(
          BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

  val bioTitle = stringResource(R.string.vault_biometric_title)
  val bioSubtitle = stringResource(R.string.vault_biometric_subtitle)
  val bioNegativePin = stringResource(R.string.vault_biometric_negative)

  fun triggerBiometricUnlock() {
    val activity = context.findFragmentActivity() ?: return
    val executor = ContextCompat.getMainExecutor(activity)
    val prompt =
      BiometricPrompt(
        activity,
        executor,
        object : BiometricPrompt.AuthenticationCallback() {
          override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
            super.onAuthenticationSucceeded(result)
            onUnlockVaultWithBiometric()
          }
        },
      )
    val infoBuilder =
      BiometricPrompt.PromptInfo.Builder()
        .setTitle(bioTitle)
        .setSubtitle(bioSubtitle)
    if (hasPin) {
      infoBuilder
        .setAllowedAuthenticators(
          BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        )
        .setNegativeButtonText(bioNegativePin)
    } else {
      infoBuilder.setAllowedAuthenticators(
        BiometricManager.Authenticators.BIOMETRIC_STRONG or
          BiometricManager.Authenticators.BIOMETRIC_WEAK or
          BiometricManager.Authenticators.DEVICE_CREDENTIAL
      )
    }
    prompt.authenticate(infoBuilder.build())
  }

  LaunchedEffect(
    privacySettings.vaultLockEnabled,
    vaultUnlocked,
    privacySettings.vaultBiometricEnabled,
  ) {
    if (
      privacySettings.vaultLockEnabled &&
        !vaultUnlocked &&
        privacySettings.vaultBiometricEnabled &&
        biometricAvailable
    ) {
      triggerBiometricUnlock()
    }
  }

  if (privacySettings.vaultLockEnabled && !vaultUnlocked) {
    Box(
      modifier = Modifier.fillMaxSize().padding(24.dp).testTag("vault_lock_screen"),
      contentAlignment = Alignment.Center,
    ) {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Icon(
            imageVector =
              if (privacySettings.vaultBiometricEnabled && !hasPin) Icons.Filled.Fingerprint
              else Icons.Filled.Lock,
            contentDescription = stringResource(R.string.vault_protected),
            tint = HyperBlue,
            modifier = Modifier.size(48.dp),
          )
          Spacer(Modifier.height(12.dp))
          Text(stringResource(R.string.vault_title), style = MaterialTheme.typography.headlineSmall)
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              when {
                privacySettings.vaultBiometricEnabled && hasPin ->
                  stringResource(R.string.vault_biometric_pin_or_finger_desc)
                privacySettings.vaultBiometricEnabled ->
                  stringResource(R.string.vault_biometric_only_desc)
                else -> stringResource(R.string.vault_pin_desc)
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          if (hasPin) {
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(
              value = pinInput,
              onValueChange = {
                pinInput = it
                pinError = false
              },
              label = { Text(stringResource(R.string.vault_pin_label)) },
              visualTransformation = PasswordVisualTransformation(),
              isError = pinError,
              singleLine = true,
              modifier = Modifier.fillMaxWidth().testTag("vault_pin_input"),
            )
            if (pinError) {
              Text(
                stringResource(R.string.vault_pin_error),
                color = HyperRed,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 4.dp),
              )
            }
            Spacer(Modifier.height(14.dp))
            Button(
              onClick = {
                if (!onUnlockVault(pinInput)) {
                  pinError = true
                } else {
                  pinInput = ""
                }
              },
              modifier = Modifier.fillMaxWidth().height(50.dp).testTag("vault_unlock_button"),
            ) {
              Text(stringResource(R.string.vault_unlock))
            }
          }
          if (privacySettings.vaultBiometricEnabled) {
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(
              onClick = { triggerBiometricUnlock() },
              enabled = biometricAvailable,
              modifier =
                Modifier.fillMaxWidth().height(50.dp).testTag("vault_biometric_button"),
            ) {
              Icon(Icons.Filled.Fingerprint, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(stringResource(R.string.vault_fingerprint_btn))
            }
          }
        }
      }
    }
    return
  }

  val manualRecordingLabel = stringResource(R.string.recordings_manual_label)
  val noShareableFilesMsg = stringResource(R.string.msg_share_no_files)
  val shareChooserTitle = stringResource(R.string.recordings_share_chooser_title)
  val selectedRecordings =
    remember(recordings, selectedIds) { recordings.filter { it.id in selectedIds } }
  val allSelected = recordings.isNotEmpty() && selectedIds.size == recordings.size

  fun toggleItemSelection(id: Long) {
    selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("recordings_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      if (isSelectionMode) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
          tonalElevation = 2.dp,
          modifier = Modifier.fillMaxWidth().testTag("recordings_selection_bar"),
        ) {
          Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
              ) {
                IconButton(
                  onClick = {
                    isSelectionMode = false
                    selectedIds = emptySet()
                  },
                  modifier = Modifier.testTag("selection_close_button"),
                ) {
                  Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(R.string.action_cancel),
                  )
                }
                Text(
                  text =
                    pluralStringResource(
                      R.plurals.recordings_selected_count,
                      selectedIds.size,
                      selectedIds.size,
                    ),
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.testTag("selection_count_text"),
                )
              }

              Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                  onClick = {
                    val intent = createShareIntentForRecordings(context, selectedRecordings)
                    if (intent == null) {
                      onShowMessage(noShareableFilesMsg)
                    } else {
                      val chooser =
                        Intent.createChooser(intent, shareChooserTitle).apply {
                          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                      runCatching { context.startActivity(chooser) }
                        .onFailure { onShowMessage(noShareableFilesMsg) }
                    }
                  },
                  enabled = selectedIds.isNotEmpty(),
                  modifier = Modifier.testTag("selection_share_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Share,
                    contentDescription = stringResource(R.string.action_share),
                    tint =
                      if (selectedIds.isNotEmpty()) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                IconButton(
                  onClick = { showBulkDeleteConfirm = true },
                  enabled = selectedIds.isNotEmpty(),
                  modifier = Modifier.testTag("selection_delete_button"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = stringResource(R.string.action_delete),
                    tint =
                      if (selectedIds.isNotEmpty()) HyperRed
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
              horizontalArrangement = Arrangement.End,
            ) {
              TextButton(
                onClick = {
                  selectedIds =
                    if (allSelected) emptySet() else recordings.map { it.id }.toSet()
                },
                modifier = Modifier.testTag("selection_toggle_all_button"),
              ) {
                Icon(
                  imageVector = if (allSelected) Icons.Filled.Deselect else Icons.Filled.SelectAll,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    if (allSelected) stringResource(R.string.action_deselect_all)
                    else stringResource(R.string.action_select_all)
                )
              }
            }
          }
        }
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.recordings_title), style = MaterialTheme.typography.displaySmall)
            Text(
              text =
                pluralStringResource(
                  R.plurals.recordings_local_count,
                  recordings.size,
                  recordings.size,
                ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (recordings.isNotEmpty()) {
              IconButton(
                onClick = onTogglePlaybackOutput,
                modifier = Modifier.testTag("recordings_header_output_toggle"),
              ) {
                Icon(
                  imageVector =
                    if (playbackState.isSpeakerOutput) Icons.Filled.VolumeUp
                    else Icons.Filled.PhoneInTalk,
                  contentDescription =
                    if (playbackState.isSpeakerOutput)
                      stringResource(R.string.playback_output_speaker_cd)
                    else stringResource(R.string.playback_output_earpiece_cd),
                  tint = if (playbackState.isSpeakerOutput) HyperBlue else HyperEmerald,
                )
              }
              OutlinedButton(
                onClick = {
                  isSelectionMode = true
                  selectedIds = emptySet()
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("recordings_enter_selection_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.action_select))
              }
            }
            if (privacySettings.vaultLockEnabled) {
              IconButton(onClick = onLockVault, modifier = Modifier.testTag("lock_vault_button")) {
                Icon(Icons.Filled.LockOpen, contentDescription = stringResource(R.string.vault_lock_cd))
              }
            }
          }
        }
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text =
                if (recordingState.isRecording) stringResource(R.string.recordings_active_title)
                else stringResource(R.string.recordings_idle_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                when {
                  recordingState.isRecording ->
                    stringResource(
                      R.string.recordings_elapsed,
                      formatDuration(recordingState.elapsedSeconds),
                    )
                  privacySettings.recordConsentPrompt ->
                    stringResource(R.string.recordings_with_consent)
                  else -> stringResource(R.string.recordings_silent)
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Button(
            onClick = {
              if (recordingState.isRecording) onStopRecording()
              else onStartRecording(manualRecordingLabel, null)
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = if (recordingState.isRecording) HyperRed else HyperBlue
              ),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.testTag("toggle_manual_recording_button"),
          ) {
            Icon(
              imageVector =
                if (recordingState.isRecording) Icons.Filled.Stop
                else Icons.Filled.FiberManualRecord,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              if (recordingState.isRecording) stringResource(R.string.recordings_save_btn)
              else stringResource(R.string.recordings_record_btn)
            )
          }
        }

        if (recordingState.isRecording) {
          Spacer(Modifier.height(12.dp))
          Row(
            modifier = Modifier.fillMaxWidth().height(34.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val bars = recordingState.amplitudes.ifEmpty { List(22) { 0.15f } }
            bars.forEach { amp ->
              Box(
                modifier =
                  Modifier.width(4.dp)
                    .height((6 + amp * 26).dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(HyperRed)
              )
            }
          }
        }
      }
    }

    if (recordings.isEmpty()) {
      item {
        HyperCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Image(
              painter = painterResource(id = R.drawable.img_empty_vault),
              contentDescription = stringResource(R.string.recordings_empty_cd),
              modifier =
                Modifier.fillMaxWidth()
                  .height(170.dp)
                  .clip(RoundedCornerShape(18.dp)),
              contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.height(14.dp))
            Text(
              stringResource(R.string.recordings_empty_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.recordings_empty_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(recordings, key = { it.id }) { rec ->
        val isActiveItem = playbackState.playingRecordingId == rec.id
        val isSelected = rec.id in selectedIds
        HyperCard(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(22.dp))
              .combinedClickable(
                onClick = {
                  if (isSelectionMode) {
                    toggleItemSelection(rec.id)
                  }
                },
                onLongClick = {
                  if (!isSelectionMode) {
                    isSelectionMode = true
                    selectedIds = setOf(rec.id)
                  } else {
                    toggleItemSelection(rec.id)
                  }
                },
              )
              .testTag("recording_card_${rec.id}")
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (isSelectionMode) {
              Checkbox(
                checked = isSelected,
                onCheckedChange = { toggleItemSelection(rec.id) },
                modifier = Modifier.testTag("recording_checkbox_${rec.id}"),
              )
              Spacer(Modifier.width(4.dp))
            } else {
              Surface(
                shape = CircleShape,
                color =
                  (if (isActiveItem && playbackState.isPlaying) HyperEmerald else HyperBlue).copy(
                    alpha = 0.15f
                  ),
                modifier = Modifier.size(46.dp),
              ) {
                IconButton(onClick = { onTogglePlay(rec) }) {
                  Icon(
                    imageVector =
                      if (isActiveItem && playbackState.isPlaying) Icons.Filled.Pause
                      else Icons.Filled.PlayArrow,
                    contentDescription = stringResource(R.string.recordings_play_pause_cd),
                    tint = if (isActiveItem && playbackState.isPlaying) HyperEmerald else HyperBlue,
                  )
                }
              }
              Spacer(Modifier.width(12.dp))
            }

            val diagnostics =
              remember(rec.id, rec.filePath, rec.fileSizeBytes, rec.durationSeconds) {
                resolveRecordingDiagnostics(rec)
              }
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = rec.contactName ?: rec.phoneNumber,
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text =
                  stringResource(
                    R.string.recording_diagnostics_format,
                    formatRecordingFileSize(diagnostics.fileSizeBytes),
                    formatDuration(diagnostics.durationSeconds),
                  ),
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("recording_diagnostics_${rec.id}"),
              )
              Text(
                text = formatTimestamp(rec.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (rec.consentAnnounced) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier.padding(top = 3.dp),
                ) {
                  Icon(
                    Icons.Filled.VerifiedUser,
                    contentDescription = null,
                    tint = HyperEmerald,
                    modifier = Modifier.size(13.dp),
                  )
                  Text(
                    stringResource(R.string.recordings_legal_badge),
                    style = MaterialTheme.typography.labelSmall,
                    color = HyperEmerald,
                  )
                }
              }
            }
            if (!isSelectionMode) {
              IconButton(
                onClick = { pendingDeleteSingle = rec },
                modifier = Modifier.testTag("recording_delete_button_${rec.id}"),
              ) {
                Icon(
                  imageVector = Icons.Filled.DeleteOutline,
                  contentDescription = stringResource(R.string.recordings_delete_cd),
                  tint = HyperRed,
                )
              }
            }
          }

          if (isActiveItem && !isSelectionMode) {
            Spacer(Modifier.height(10.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Slider(
                value = playbackState.currentPositionMs.toFloat(),
                onValueChange = { onSeek(it.toInt()) },
                valueRange = 0f..playbackState.durationMs.coerceAtLeast(1).toFloat(),
                modifier = Modifier.weight(1f).testTag("playback_progress_slider"),
              )
              Text(
                text =
                  "${formatDuration(playbackState.currentPositionMs / 1000)} / ${formatDuration(playbackState.durationMs / 1000)}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilledTonalButton(
                onClick = onTogglePlaybackOutput,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor =
                      if (playbackState.isSpeakerOutput) HyperBlue.copy(alpha = 0.18f)
                      else HyperEmerald.copy(alpha = 0.20f),
                    contentColor =
                      if (playbackState.isSpeakerOutput) HyperBlue else HyperEmerald,
                  ),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("playback_speaker_toggle_button"),
              ) {
                Icon(
                  imageVector =
                    if (playbackState.isSpeakerOutput) Icons.Filled.VolumeUp
                    else Icons.Filled.PhoneInTalk,
                  contentDescription =
                    if (playbackState.isSpeakerOutput)
                      stringResource(R.string.playback_output_speaker_cd)
                    else stringResource(R.string.playback_output_earpiece_cd),
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    if (playbackState.isSpeakerOutput)
                      stringResource(R.string.playback_output_speaker)
                    else stringResource(R.string.playback_output_earpiece),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }

              FilledTonalButton(
                onClick = onToggleVoiceBoost,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                shape = RoundedCornerShape(14.dp),
                colors =
                  ButtonDefaults.filledTonalButtonColors(
                    containerColor =
                      if (playbackState.isVoiceBoostEnabled) HyperAmber.copy(alpha = 0.26f)
                      else MaterialTheme.colorScheme.surfaceVariant,
                    contentColor =
                      if (playbackState.isVoiceBoostEnabled) HyperAmber
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                modifier =
                  Modifier.minimumInteractiveComponentSize()
                    .testTag("playback_voice_boost_button"),
              ) {
                Icon(
                  imageVector = Icons.Filled.GraphicEq,
                  contentDescription = stringResource(R.string.playback_voice_boost_cd),
                  modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                  text =
                    if (playbackState.isVoiceBoostEnabled)
                      stringResource(R.string.playback_voice_boost_on)
                    else stringResource(R.string.playback_voice_boost_off),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }

              FilledTonalButton(
                onClick = onCycleSpeed,
                contentPadding = PaddingValues(horizontal = 10.dp),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.minimumInteractiveComponentSize().testTag("playback_speed_button"),
              ) {
                Text(
                  stringResource(R.string.playback_speed_format, playbackState.speed),
                  style = MaterialTheme.typography.labelMedium,
                )
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteSingle?.let { rec ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_single_msg),
      onConfirm = {
        onDeleteRecording(rec)
        pendingDeleteSingle = null
      },
      onDismiss = { pendingDeleteSingle = null },
    )
  }

  if (showBulkDeleteConfirm && selectedRecordings.isNotEmpty()) {
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message =
        pluralStringResource(
          R.plurals.confirm_delete_multiple_msg,
          selectedRecordings.size,
          selectedRecordings.size,
        ),
      onConfirm = {
        onDeleteRecordings(selectedRecordings)
        showBulkDeleteConfirm = false
        isSelectionMode = false
        selectedIds = emptySet()
      },
      onDismiss = { showBulkDeleteConfirm = false },
    )
  }
}

internal fun createShareIntentForRecordings(
  context: Context,
  recordings: List<CallRecordingEntity>,
): Intent? {
  val authority = "${context.packageName}.fileprovider"
  val uris: List<Uri> =
    recordings.mapNotNull { rec ->
      val file = File(rec.filePath)
      if (!file.exists()) return@mapNotNull null
      runCatching { FileProvider.getUriForFile(context, authority, file) }.getOrNull()
    }
  if (uris.isEmpty()) return null

  return if (uris.size == 1) {
    val uri = uris.first()
    Intent(Intent.ACTION_SEND).apply {
      type = "audio/*"
      putExtra(Intent.EXTRA_STREAM, uri)
      clipData = ClipData.newRawUri("recording", uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  } else {
    Intent(Intent.ACTION_SEND_MULTIPLE).apply {
      type = "audio/*"
      putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
      val clip = ClipData.newRawUri("recordings", uris.first())
      uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
      clipData = clip
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
  }
}

internal data class RecordingFileDiagnostics(
  val fileSizeBytes: Long,
  val durationSeconds: Int,
)

internal fun formatRecordingFileSize(bytes: Long): String {
  if (bytes <= 0L) return "0 KB"
  val kb = bytes / 1024.0
  return when {
    bytes < 1024L -> String.format(Locale.US, "%.1f KB", kb)
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
  }
}

internal fun resolveRecordingDiagnostics(recording: CallRecordingEntity): RecordingFileDiagnostics {
  val file = File(recording.filePath)
  val actualSize =
    if (file.exists()) file.length() else recording.fileSizeBytes.coerceAtLeast(0L)
  val actualDuration =
    if (file.exists()) {
      CallAudioManager.probeAudioDurationSeconds(file) ?: recording.durationSeconds.coerceAtLeast(0)
    } else {
      recording.durationSeconds.coerceAtLeast(0)
    }
  return RecordingFileDiagnostics(
    fileSizeBytes = actualSize,
    durationSeconds = actualDuration,
  )
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? =
  when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
  }
