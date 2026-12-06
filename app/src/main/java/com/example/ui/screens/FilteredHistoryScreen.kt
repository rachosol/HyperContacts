package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.ReputationStatus
import com.example.data.local.RiskLevel
import com.example.data.local.SpamReputationEntity
import com.example.data.repository.FilteredHistoryGroup
import com.example.data.repository.HyperContactsRepository
import com.example.data.repository.groupFilteredHistoryLogs
import com.example.ui.FilteredHistoryTab
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.HyperCard
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilteredHistoryScreen(
  logs: List<CallLogEntity>,
  reputations: List<SpamReputationEntity>,
  activeTab: FilteredHistoryTab,
  onSelectTab: (FilteredHistoryTab) -> Unit,
  onMarkSafe: (String) -> Unit,
  onReportSpam: (String) -> Unit,
  onDeleteLog: (Long) -> Unit,
  onDeleteReputation: (String) -> Unit = {},
  onDeleteGroupLogs: (List<Long>) -> Unit = { ids -> ids.forEach(onDeleteLog) },
  totalBlockedCount: Int? = null,
  totalCautionCount: Int? = null,
) {
  var selectedGroupKey by remember { mutableStateOf<String?>(null) }
  var pendingDeleteGroup by remember { mutableStateOf<FilteredHistoryGroup?>(null) }
  var pendingDeleteSingleLog by remember { mutableStateOf<CallLogEntity?>(null) }
  var pendingDeleteReputation by remember { mutableStateOf<SpamReputationEntity?>(null) }

  val repByNormalized =
    remember(reputations) { reputations.associateBy { it.normalizedNumber } }

  val groupedEntries = remember(logs) { groupFilteredHistoryLogs(logs) }
  val selectedGroup =
    remember(selectedGroupKey, groupedEntries) {
      selectedGroupKey?.let { key -> groupedEntries.firstOrNull { it.groupKey == key } }
    }

  val blockedCount =
    totalBlockedCount
      ?: remember(logs) {
        logs.count { it.direction == CallDirection.BLOCKED || it.riskLevel == RiskLevel.HIGH }
      }
  val cautionCount =
    totalCautionCount
      ?: remember(logs) {
        logs.count {
          it.direction == CallDirection.SCREENED_CAUTION || it.riskLevel == RiskLevel.CAUTION
        }
      }

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("filtered_history_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(
        text = stringResource(R.string.filtered_history_title),
        style = MaterialTheme.typography.displaySmall,
      )
      Text(
        text = stringResource(R.string.filtered_history_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          color = HyperRed.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, HyperRed.copy(alpha = 0.35f)),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = blockedCount.toString(),
              style = MaterialTheme.typography.headlineSmall,
              color = HyperRed,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("filtered_stat_blocked_value"),
            )
            Text(
              text = stringResource(R.string.filtered_stat_blocked),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
        Surface(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          color = HyperAmber.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.35f)),
        ) {
          Column(modifier = Modifier.padding(14.dp)) {
            Text(
              text = cautionCount.toString(),
              style = MaterialTheme.typography.headlineSmall,
              color = HyperAmber,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.testTag("filtered_stat_caution_value"),
            )
            Text(
              text = stringResource(R.string.filtered_stat_suspicious),
              style = MaterialTheme.typography.labelMedium,
            )
          }
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(FilteredHistoryTab.entries) { tab ->
          FilterChip(
            selected = tab == activeTab,
            onClick = { onSelectTab(tab) },
            label = { Text(stringResource(tab.labelRes)) },
            modifier = Modifier.testTag("history_tab_${tab.name.lowercase()}"),
          )
        }
      }
    }

    if (groupedEntries.isEmpty()) {
      item {
        HyperCard(modifier = Modifier.fillMaxWidth()) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Filled.Shield,
              contentDescription = null,
              tint = HyperEmerald,
              modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.height(10.dp))
            Text(
              text = stringResource(R.string.filtered_empty_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(4.dp))
            Text(
              text = stringResource(R.string.filtered_empty_desc),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(groupedEntries, key = { it.groupKey }) { group ->
        val latest = group.latestEvent
        val normalized =
          HyperContactsRepository.normalizePhone(group.phoneNumber).ifEmpty {
            group.phoneNumber.trim()
          }
        val rep = repByNormalized[normalized]
        val (badgeLabel, badgeColor, badgeIcon) = resolveEventVisuals(latest)

        HyperCard(
          modifier =
            Modifier.fillMaxWidth()
              .testTag("filtered_log_card_${latest.id}"),
          onClick = { selectedGroupKey = group.groupKey },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  shape = RoundedCornerShape(50),
                  color = badgeColor.copy(alpha = 0.14f),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Icon(
                      imageVector = badgeIcon,
                      contentDescription = badgeLabel,
                      tint = badgeColor,
                      modifier = Modifier.size(13.dp),
                    )
                    Text(
                      text = badgeLabel,
                      style = MaterialTheme.typography.labelSmall,
                      color = badgeColor,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                }

                if (group.attemptCount > 1) {
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = HyperBlue.copy(alpha = 0.14f),
                    modifier = Modifier.testTag("filtered_attempts_badge_${group.groupKey}"),
                  ) {
                    Row(
                      modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = null,
                        tint = HyperBlue,
                        modifier = Modifier.size(12.dp),
                      )
                      Text(
                        text =
                          pluralStringResource(
                            R.plurals.filtered_attempts_count,
                            group.attemptCount,
                            group.attemptCount,
                          ),
                        style = MaterialTheme.typography.labelSmall,
                        color = HyperBlue,
                        fontWeight = FontWeight.SemiBold,
                      )
                    }
                  }
                }

                if (rep != null) {
                  val repText =
                    if (rep.status == ReputationStatus.WHITELISTED)
                      stringResource(R.string.reputation_whitelist_badge)
                    else stringResource(R.string.reputation_blacklist_badge)
                  val repColor =
                    if (rep.status == ReputationStatus.WHITELISTED) HyperEmerald else HyperRed
                  Surface(
                    shape = RoundedCornerShape(50),
                    color = repColor.copy(alpha = 0.12f),
                  ) {
                    Text(
                      text = repText,
                      style = MaterialTheme.typography.labelSmall,
                      color = repColor,
                      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                  }
                }
              }

              Spacer(Modifier.height(8.dp))
              Text(
                text = group.phoneNumber,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.testTag("filtered_group_number_${group.groupKey}"),
              )
              if (!group.displayName.isNullOrBlank() || !group.countryRegion.isNullOrBlank()) {
                Text(
                  text = listOfNotNull(group.displayName, group.countryRegion).joinToString(" • "),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            Column(horizontalAlignment = Alignment.End) {
              Text(
                text = formatTimestamp(group.latestTimestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              IconButton(
                onClick = { pendingDeleteGroup = group },
                modifier = Modifier.size(36.dp).testTag("filtered_delete_log_button_${latest.id}"),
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

          val reason = latest.blockReason ?: latest.screeningReason
          if (!reason.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = reason,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(10.dp),
              )
            }
          }

          Spacer(Modifier.height(8.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = stringResource(R.string.filtered_tap_for_timeline),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Icon(
              imageVector = Icons.Filled.ChevronRight,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(16.dp),
            )
          }

          Spacer(Modifier.height(8.dp))
          FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            FilledTonalButton(
              onClick = { onMarkSafe(group.phoneNumber) },
              colors =
                ButtonDefaults.filledTonalButtonColors(
                  containerColor = HyperEmerald.copy(alpha = 0.14f),
                  contentColor = HyperEmerald,
                ),
              modifier = Modifier.testTag("history_mark_safe_button_${latest.id}"),
            ) {
              Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_mark_safe))
            }

            OutlinedButton(
              onClick = { onReportSpam(group.phoneNumber) },
              colors = ButtonDefaults.outlinedButtonColors(contentColor = HyperRed),
              modifier = Modifier.testTag("history_report_spam_button_${latest.id}"),
            ) {
              Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.action_report_spam))
            }
          }
        }
      }
    }

    if (reputations.isNotEmpty()) {
      item {
        Spacer(Modifier.height(6.dp))
        Text(
          text = pluralStringResource(R.plurals.reputation_lists_title, reputations.size, reputations.size),
          style = MaterialTheme.typography.titleMedium,
        )
      }
      items(reputations, key = { "rep_${it.normalizedNumber}" }) { rep ->
        val isSafe = rep.status == ReputationStatus.WHITELISTED
        val repColor = if (isSafe) HyperEmerald else HyperRed
        HyperCard(
          modifier =
            Modifier.fillMaxWidth().testTag("reputation_card_${rep.normalizedNumber}")
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = rep.phoneNumber,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
                fontWeight = FontWeight.Bold,
              )
              Text(
                text =
                  if (isSafe) stringResource(R.string.reputation_whitelist_badge)
                  else stringResource(R.string.reputation_blacklist_badge),
                style = MaterialTheme.typography.labelMedium,
                color = repColor,
              )
              if (rep.reason.isNotBlank()) {
                Text(
                  text = rep.reason,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            IconButton(
              onClick = { pendingDeleteReputation = rep },
              modifier =
                Modifier.testTag("reputation_delete_button_${rep.normalizedNumber}"),
            ) {
              Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = stringResource(R.string.action_delete),
                tint = HyperRed,
              )
            }
          }
        }
      }
    }
  }

  selectedGroup?.let { group ->
    FilteredHistoryTimelineSheet(
      group = group,
      onMarkSafe = { onMarkSafe(group.phoneNumber) },
      onReportSpam = { onReportSpam(group.phoneNumber) },
      onRequestDeleteSingle = { event -> pendingDeleteSingleLog = event },
      onDismiss = { selectedGroupKey = null },
    )
  }

  pendingDeleteGroup?.let { group ->
    val msg =
      if (group.attemptCount > 1) {
        stringResource(R.string.filtered_delete_group_msg, group.attemptCount, group.phoneNumber)
      } else {
        stringResource(R.string.confirm_delete_single_msg)
      }
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = msg,
      onConfirm = {
        onDeleteGroupLogs(group.events.map { it.id })
        if (selectedGroupKey == group.groupKey) selectedGroupKey = null
        pendingDeleteGroup = null
      },
      onDismiss = { pendingDeleteGroup = null },
    )
  }

  pendingDeleteSingleLog?.let { log ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_single_msg),
      onConfirm = {
        onDeleteLog(log.id)
        pendingDeleteSingleLog = null
      },
      onDismiss = { pendingDeleteSingleLog = null },
    )
  }

  pendingDeleteReputation?.let { rep ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_reputation_msg, rep.phoneNumber),
      onConfirm = {
        onDeleteReputation(rep.normalizedNumber)
        pendingDeleteReputation = null
      },
      onDismiss = { pendingDeleteReputation = null },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilteredHistoryTimelineSheet(
  group: FilteredHistoryGroup,
  onMarkSafe: () -> Unit,
  onReportSpam: () -> Unit,
  onRequestDeleteSingle: (CallLogEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.testTag("filtered_history_detail_sheet"),
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.filtered_sheet_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = group.phoneNumber,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
            fontWeight = FontWeight.Bold,
          )
          if (!group.displayName.isNullOrBlank() || !group.countryRegion.isNullOrBlank()) {
            Text(
              text = listOfNotNull(group.displayName, group.countryRegion).joinToString(" • "),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(50),
          color = HyperBlue.copy(alpha = 0.14f),
        ) {
          Text(
            text =
              pluralStringResource(
                R.plurals.filtered_attempts_count,
                group.attemptCount,
                group.attemptCount,
              ),
            style = MaterialTheme.typography.labelMedium,
            color = HyperBlue,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onMarkSafe,
          colors =
            ButtonDefaults.filledTonalButtonColors(
              containerColor = HyperEmerald.copy(alpha = 0.14f),
              contentColor = HyperEmerald,
            ),
          modifier = Modifier.testTag("sheet_mark_safe_button"),
        ) {
          Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.action_mark_safe))
        }
        OutlinedButton(
          onClick = onReportSpam,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = HyperRed),
          modifier = Modifier.testTag("sheet_report_spam_button"),
        ) {
          Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.action_report_spam))
        }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp).testTag("filtered_timeline_list"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        itemsIndexed(group.events, key = { _, event -> event.id }) { index, event ->
          val (actionLabel, accentColor, actionIcon) = resolveActionVisuals(event)
          val reason = event.blockReason ?: event.screeningReason
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .testTag("timeline_event_${event.id}"),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(top = 4.dp),
            ) {
              Box(
                modifier =
                  Modifier.size(12.dp)
                    .clip(CircleShape)
                    .background(accentColor)
              )
              if (index < group.events.lastIndex) {
                Box(
                  modifier =
                    Modifier.width(2.dp)
                      .height(48.dp)
                      .background(MaterialTheme.colorScheme.outlineVariant)
                )
              }
            }
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
              modifier = Modifier.weight(1f),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Icon(
                      imageVector = actionIcon,
                      contentDescription = actionLabel,
                      tint = accentColor,
                      modifier = Modifier.size(15.dp),
                    )
                    Text(
                      text = actionLabel,
                      style = MaterialTheme.typography.labelLarge,
                      color = accentColor,
                      fontWeight = FontWeight.Bold,
                    )
                  }
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                      text = formatTimestamp(event.timestamp),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(
                      onClick = { onRequestDeleteSingle(event) },
                      modifier = Modifier.size(28.dp).testTag("timeline_delete_${event.id}"),
                    ) {
                      Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_log),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
                if (!reason.isNullOrBlank()) {
                  Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                  )
                }
                if (!event.classificationSource.isNullOrBlank()) {
                  Text(
                    text = stringResource(R.string.filtered_source_label, event.classificationSource),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun resolveEventVisuals(log: CallLogEntity): Triple<String, Color, ImageVector> =
  when {
    log.direction == CallDirection.BLOCKED || log.riskLevel == RiskLevel.HIGH ->
      Triple(stringResource(R.string.risk_high_badge), HyperRed, Icons.Filled.Block)
    log.direction == CallDirection.SCREENED_CAUTION || log.riskLevel == RiskLevel.CAUTION ->
      Triple(stringResource(R.string.risk_medium_badge), HyperAmber, Icons.Filled.GppMaybe)
    else ->
      Triple(stringResource(R.string.risk_low_badge), HyperEmerald, Icons.Filled.CheckCircle)
  }

@Composable
private fun resolveActionVisuals(log: CallLogEntity): Triple<String, Color, ImageVector> =
  when {
    log.direction == CallDirection.BLOCKED || log.riskLevel == RiskLevel.HIGH ->
      Triple(stringResource(R.string.filtered_action_blocked), HyperRed, Icons.Filled.Block)
    log.direction == CallDirection.SCREENED_CAUTION || log.riskLevel == RiskLevel.CAUTION ->
      Triple(stringResource(R.string.filtered_action_alerted), HyperAmber, Icons.Filled.GppMaybe)
    else ->
      Triple(stringResource(R.string.filtered_action_allowed), HyperEmerald, Icons.Filled.CheckCircle)
  }
