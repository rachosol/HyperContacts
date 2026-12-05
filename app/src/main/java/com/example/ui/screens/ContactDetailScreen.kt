package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.CallRecordingEntity
import com.example.data.local.ContactEntity
import com.example.ui.ContactDetailUiState
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ContactAvatar
import com.example.ui.components.HyperCard
import com.example.ui.components.formatDuration
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperCyan
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono

@Composable
fun ContactDetailScreen(
  uiState: ContactDetailUiState,
  logs: List<CallLogEntity>,
  recordings: List<CallRecordingEntity>,
  onBack: () -> Unit,
  onCall: (String) -> Unit,
  onSaveContact: (ContactEntity) -> Unit,
  onToggleFavorite: (ContactEntity) -> Unit,
  onToggleVip: (ContactEntity) -> Unit,
  onToggleAutoRecord: (ContactEntity) -> Unit,
  onToggleBlocked: (ContactEntity) -> Unit,
  onDelete: (Long) -> Unit,
  onPlayRecording: (CallRecordingEntity) -> Unit,
) {
  BackHandler { onBack() }
  val context = LocalContext.current
  var showEditDialog by remember { mutableStateOf(false) }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val contact =
    when (uiState) {
      is ContactDetailUiState.Loading -> {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .statusBarsPadding()
              .testTag("contact_detail_loading"),
        ) {
          IconButton(
            onClick = onBack,
            modifier =
              Modifier.align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("detail_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
          CircularProgressIndicator(
            modifier = Modifier.align(Alignment.Center).size(36.dp),
            strokeWidth = 3.dp,
            color = HyperBlue,
          )
        }
        return
      }
      is ContactDetailUiState.NotFound -> {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .statusBarsPadding()
              .testTag("contact_detail_not_found"),
        ) {
          IconButton(
            onClick = onBack,
            modifier =
              Modifier.align(Alignment.TopStart)
                .padding(horizontal = 16.dp, vertical = 14.dp)
                .testTag("detail_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }
          Text(
            text = stringResource(R.string.detail_not_found),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        return
      }
      is ContactDetailUiState.Success -> uiState.contact
    }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("contact_detail_screen"),
    contentPadding = PaddingValues(bottom = 48.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Box(
        modifier =
          Modifier.fillMaxWidth()
            .background(
              Brush.verticalGradient(listOf(Color(0xFF0E1B3A), HyperBlue, HyperCyan.copy(alpha = 0.85f)))
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp)
      ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
              Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.action_back),
                tint = Color.White,
              )
            }
            Row {
              IconButton(
                onClick = { onToggleFavorite(contact) },
                modifier = Modifier.testTag("detail_favorite_button"),
              ) {
                Icon(
                  imageVector =
                    if (contact.isFavorite) Icons.Filled.Star else Icons.Filled.StarOutline,
                  contentDescription = stringResource(R.string.detail_favorite),
                  tint = if (contact.isFavorite) HyperAmber else Color.White,
                )
              }
              IconButton(
                onClick = { showEditDialog = true },
                modifier = Modifier.testTag("detail_edit_button"),
              ) {
                Icon(
                  Icons.Filled.Edit,
                  contentDescription = stringResource(R.string.action_edit),
                  tint = Color.White,
                )
              }
            }
          }

          Spacer(Modifier.height(6.dp))
          ContactAvatar(
            name = contact.name,
            avatarUri = contact.avatarUri,
            accentIndex = contact.avatarAccentIndex,
            size = 86.dp,
            isVip = contact.isVipBypassDnd,
          )
          Spacer(Modifier.height(12.dp))
          Text(
            text = contact.name,
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
          )
          if (contact.company.isNotBlank()) {
            Text(
              text = contact.company,
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White.copy(alpha = 0.82f),
            )
          }
          Spacer(Modifier.height(16.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
          ) {
            QuickDetailAction(
              icon = Icons.Filled.Call,
              label = stringResource(R.string.action_call),
              onClick = { onCall(contact.phoneNumber) },
            )
            QuickDetailAction(
              icon = Icons.AutoMirrored.Filled.Message,
              label = stringResource(R.string.action_message),
              onClick = { openSmsIntent(context, contact.phoneNumber) },
            )
            QuickDetailAction(
              icon = Icons.Filled.Shield,
              label =
                if (contact.isBlocked) stringResource(R.string.action_unblock)
                else stringResource(R.string.action_block),
              onClick = { onToggleBlocked(contact) },
            )
          }
          Spacer(Modifier.height(6.dp))
        }
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.detail_info_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Text(
          text = stringResource(R.string.detail_mobile_phone),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = contact.phoneNumber,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
        )
        if (contact.secondaryPhone.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.detail_secondary_phone),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(
            text = contact.secondaryPhone,
            style = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
          )
        }
        if (contact.email.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.detail_email),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(text = contact.email, style = MaterialTheme.typography.bodyLarge)
        }
        if (contact.notes.isNotBlank()) {
          Spacer(Modifier.height(8.dp))
          Text(
            text = stringResource(R.string.detail_notes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Text(text = contact.notes, style = MaterialTheme.typography.bodyMedium)
        }
        val sourceCategoryLabel =
          when (
            com.example.data.repository.ContactSourceAccount.classifyCategory(
              contact.accountType,
              contact.accountName,
            )
          ) {
            com.example.data.repository.ContactSourceCategory.GOOGLE ->
              stringResource(R.string.contacts_source_google)
            com.example.data.repository.ContactSourceCategory.WHATSAPP ->
              stringResource(R.string.contacts_source_whatsapp)
            com.example.data.repository.ContactSourceCategory.SIM ->
              stringResource(R.string.contacts_source_sim)
            com.example.data.repository.ContactSourceCategory.PHONE_LOCAL ->
              stringResource(R.string.contacts_source_phone_local)
            com.example.data.repository.ContactSourceCategory.OTHER ->
              stringResource(R.string.contacts_source_other)
          }
        val sourceDisplay =
          if (!contact.accountName.isNullOrBlank()) {
            stringResource(
              R.string.contacts_source_badge_format,
              sourceCategoryLabel,
              contact.accountName,
            )
          } else {
            sourceCategoryLabel
          }
        Spacer(Modifier.height(8.dp))
        Text(
          text = stringResource(R.string.detail_source_account),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = sourceDisplay,
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("detail_contact_source"),
        )
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.detail_privacy_title), style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        PrivacySwitchRow(
          title = stringResource(R.string.detail_vip_title),
          subtitle = stringResource(R.string.detail_vip_desc),
          checked = contact.isVipBypassDnd,
          onCheckedChange = { onToggleVip(contact) },
        )
        Spacer(Modifier.height(8.dp))
        PrivacySwitchRow(
          title = stringResource(R.string.detail_autorecord_title),
          subtitle = stringResource(R.string.detail_autorecord_desc),
          checked = contact.autoRecord,
          onCheckedChange = { onToggleAutoRecord(contact) },
        )
        Spacer(Modifier.height(8.dp))
        PrivacySwitchRow(
          title = stringResource(R.string.detail_block_title),
          subtitle = stringResource(R.string.detail_block_desc),
          checked = contact.isBlocked,
          onCheckedChange = { onToggleBlocked(contact) },
        )
      }
    }

    if (recordings.isNotEmpty()) {
      item {
        Text(
          text = pluralStringResource(R.plurals.detail_recordings_count, recordings.size, recordings.size),
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
      }
      items(recordings, key = { "rec_${it.id}" }) { rec ->
        HyperCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
          onClick = { onPlayRecording(rec) },
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = HyperBlue)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(formatTimestamp(rec.timestamp), style = MaterialTheme.typography.titleMedium)
              Text(
                stringResource(R.string.detail_duration, formatDuration(rec.durationSeconds)),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Icon(
              Icons.Filled.PlayArrow,
              contentDescription = stringResource(R.string.cd_play),
              tint = HyperEmerald,
            )
          }
        }
      }
    }

    if (logs.isNotEmpty()) {
      item {
        Text(
          text = pluralStringResource(R.plurals.detail_history_count, logs.size, logs.size),
          style = MaterialTheme.typography.titleMedium,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
      }
      items(logs.take(5), key = { "log_${it.id}" }) { log ->
        val dirLabel =
          when (log.direction) {
            CallDirection.INCOMING -> stringResource(R.string.dir_incoming)
            CallDirection.OUTGOING -> stringResource(R.string.dir_outgoing)
            CallDirection.MISSED -> stringResource(R.string.dir_missed)
            CallDirection.SCREENED_ALLOWED -> stringResource(R.string.dir_screened_allowed)
            CallDirection.SCREENED_CAUTION -> stringResource(R.string.dir_screened_caution)
            CallDirection.BLOCKED -> stringResource(R.string.dir_blocked)
          }
        HyperCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(dirLabel, style = MaterialTheme.typography.labelLarge)
            Text(
              formatTimestamp(log.timestamp),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          if (!log.screeningReason.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(log.screeningReason, style = MaterialTheme.typography.bodyMedium)
          }
        }
      }
    }

    item {
      OutlinedButton(
        onClick = { showDeleteConfirm = true },
        colors = ButtonDefaults.outlinedButtonColors(contentColor = HyperRed),
        modifier =
          Modifier.fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(50.dp)
            .testTag("detail_delete_contact_button"),
        shape = RoundedCornerShape(16.dp),
      ) {
        Icon(Icons.Filled.DeleteOutline, contentDescription = null)
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.detail_delete_contact))
      }
    }
  }

  if (showEditDialog) {
    ContactEditorDialog(
      initial = contact,
      onDismiss = { showEditDialog = false },
      onSave = { updated ->
        onSaveContact(updated)
        showEditDialog = false
      },
    )
  }

  if (showDeleteConfirm) {
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_contact_system_msg, contact.name),
      onConfirm = {
        showDeleteConfirm = false
        onDelete(contact.id)
        onBack()
      },
      onDismiss = { showDeleteConfirm = false },
    )
  }
}

@Composable
private fun QuickDetailAction(
  icon: ImageVector,
  label: String,
  onClick: () -> Unit,
) {
  Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Surface(
      modifier = Modifier.size(52.dp).clip(CircleShape).clickable(onClick = onClick),
      shape = CircleShape,
      color = Color.White.copy(alpha = 0.2f),
    ) {
      Box(contentAlignment = Alignment.Center) {
        Icon(imageVector = icon, contentDescription = label, tint = Color.White)
      }
    }
    Spacer(Modifier.height(6.dp))
    Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
  }
}

@Composable
private fun PrivacySwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange)
  }
}

private fun openSmsIntent(context: Context, number: String) {
  val intent =
    Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(number)}")).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
  runCatching { context.startActivity(intent) }
}
