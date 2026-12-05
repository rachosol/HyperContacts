package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PhoneCallback
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.preferences.PrivacySettings
import com.example.ui.CallLogFilter
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ContactAvatar
import com.example.ui.components.HyperCard
import com.example.ui.components.formatDuration
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed

@Composable
fun RecentsScreen(
  logs: List<CallLogEntity>,
  activeFilter: CallLogFilter,
  privacySettings: PrivacySettings,
  onSelectFilter: (CallLogFilter) -> Unit,
  onCallNumber: (String) -> Unit,
  onOpenDialpad: () -> Unit,
  onOpenFilteredHistory: () -> Unit,
  onDeleteLog: (Long) -> Unit,
  onClearAllLogs: () -> Unit,
) {
  var pendingDeleteLog by remember { mutableStateOf<CallLogEntity?>(null) }
  var showClearAllConfirm by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("recents_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.recents_title),
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              if (privacySettings.aiScreeningEnabled)
                stringResource(R.string.recents_shield_active)
              else stringResource(R.string.recents_shield_paused),
            style = MaterialTheme.typography.bodyMedium,
            color =
              if (privacySettings.aiScreeningEnabled) HyperEmerald
              else HyperAmber,
            modifier = Modifier.testTag("recents_shield_status_subtitle"),
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = onOpenFilteredHistory,
            modifier = Modifier.testTag("open_filtered_history_header_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = stringResource(R.string.filtered_history_title),
              tint = if (privacySettings.aiScreeningEnabled) HyperEmerald else HyperAmber,
            )
          }
          if (logs.isNotEmpty()) {
            IconButton(
              onClick = { showClearAllConfirm = true },
              modifier = Modifier.testTag("clear_logs_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = stringResource(R.string.recents_clear_logs),
              )
            }
          }
          IconButton(
            onClick = onOpenDialpad,
            modifier = Modifier.testTag("open_dialpad_header_button"),
          ) {
            Icon(
              imageVector = Icons.Filled.Dialpad,
              contentDescription = stringResource(R.string.recents_open_dialpad),
              tint = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(CallLogFilter.entries) { filter ->
          FilterChip(
            selected = filter == activeFilter,
            onClick = { onSelectFilter(filter) },
            label = { Text(stringResource(filter.labelRes)) },
            modifier = Modifier.testTag("log_filter_${filter.name.lowercase()}"),
          )
        }
      }
    }

    if (logs.isEmpty()) {
      item {
        HyperCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Filled.PhoneCallback,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.recents_empty_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.recents_empty_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(logs, key = { it.id }) { log ->
        CallLogCard(
          log = log,
          onCall = { onCallNumber(log.phoneNumber) },
          onDelete = { pendingDeleteLog = log },
        )
      }
    }
  }

  pendingDeleteLog?.let { log ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_single_msg),
      onConfirm = {
        onDeleteLog(log.id)
        pendingDeleteLog = null
      },
      onDismiss = { pendingDeleteLog = null },
    )
  }

  if (showClearAllConfirm) {
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = pluralStringResource(R.plurals.confirm_delete_multiple_msg, logs.size, logs.size),
      onConfirm = {
        onClearAllLogs()
        showClearAllConfirm = false
      },
      onDismiss = { showClearAllConfirm = false },
    )
  }
}

@Composable
private fun CallLogCard(
  log: CallLogEntity,
  onCall: () -> Unit,
  onDelete: () -> Unit,
) {
  val (dirIcon, dirColor, dirLabel) =
    when (log.direction) {
      CallDirection.INCOMING ->
        Triple(Icons.AutoMirrored.Filled.CallReceived, HyperEmerald, stringResource(R.string.dir_incoming))
      CallDirection.OUTGOING ->
        Triple(Icons.AutoMirrored.Filled.CallMade, HyperBlue, stringResource(R.string.dir_outgoing))
      CallDirection.MISSED ->
        Triple(Icons.AutoMirrored.Filled.CallMissed, HyperRed, stringResource(R.string.dir_missed))
      CallDirection.SCREENED_ALLOWED ->
        Triple(Icons.Filled.Shield, HyperEmerald, stringResource(R.string.dir_screened_allowed))
      CallDirection.SCREENED_CAUTION ->
        Triple(Icons.Filled.GppMaybe, HyperAmber, stringResource(R.string.dir_screened_caution))
      CallDirection.BLOCKED ->
        Triple(Icons.Filled.Block, HyperRed, stringResource(R.string.dir_blocked))
    }

  HyperCard(modifier = Modifier.fillMaxWidth().clickable(onClick = onCall)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      ContactAvatar(
        name = log.contactName ?: log.cnapLabel ?: log.phoneNumber,
        size = 44.dp,
      )
      Spacer(Modifier.width(12.dp))
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = log.contactName ?: log.cnapLabel ?: log.phoneNumber,
          style = MaterialTheme.typography.titleMedium,
          color =
            if (log.direction == CallDirection.BLOCKED || log.direction == CallDirection.MISSED)
              HyperRed
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Icon(
            imageVector = dirIcon,
            contentDescription = dirLabel,
            tint = dirColor,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text =
              if (log.durationSeconds > 0) {
                stringResource(
                  R.string.recents_dir_with_duration,
                  dirLabel,
                  formatDuration(log.durationSeconds),
                )
              } else {
                dirLabel
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (log.recordingId != null) {
            Icon(
              imageVector = Icons.Filled.GraphicEq,
              contentDescription = stringResource(R.string.cd_has_recording),
              tint = HyperBlue,
              modifier = Modifier.size(14.dp),
            )
          }
        }
        val extraInfo = log.screeningReason ?: log.blockReason
        if (!extraInfo.isNullOrBlank()) {
          Spacer(Modifier.height(4.dp))
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = extraInfo,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = formatTimestamp(log.timestamp),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row {
          IconButton(onClick = onCall, modifier = Modifier.size(38.dp)) {
            Icon(
              imageVector = Icons.Filled.Call,
              contentDescription = stringResource(R.string.cd_call_number, log.phoneNumber),
              tint = HyperEmerald,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(
            onClick = onDelete,
            modifier = Modifier.size(38.dp).testTag("recents_delete_log_button_${log.id}"),
          ) {
            Icon(
              imageVector = Icons.Filled.DeleteOutline,
              contentDescription = stringResource(R.string.cd_delete_log),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}
