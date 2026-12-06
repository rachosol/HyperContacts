package com.example.ui.components

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFocusManager
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ContactEntity
import com.example.data.local.StirShakenStatus
import com.example.data.repository.ScreeningStepOutcome
import com.example.data.repository.ScreeningVerdict
import com.example.service.SuspiciousCallAlert
import com.example.ui.AiDiagnosticUiState
import com.example.ui.theme.AvatarAccents
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono
import java.text.DateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HyperCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  Surface(
    modifier =
      modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    shape = RoundedCornerShape(22.dp),
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(modifier = Modifier.padding(16.dp), content = content)
  }
}

@Composable
fun ContactAvatar(
  name: String,
  avatarUri: String? = null,
  accentIndex: Int = 0,
  size: Dp = 46.dp,
  isVip: Boolean = false,
) {
  val accentColor = AvatarAccents[accentIndex.mod(AvatarAccents.size)]
  val initials =
    remember(name) {
      name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercaseChar().toString() }
        .ifEmpty { "?" }
    }

  Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
    if (!avatarUri.isNullOrBlank()) {
      AsyncImage(
        model = Uri.parse(avatarUri),
        contentDescription = stringResource(R.string.cd_contact_photo, name),
        modifier = Modifier.fillMaxSize().clip(CircleShape),
        contentScale = ContentScale.Crop,
      )
    } else {
      Box(
        modifier =
          Modifier.fillMaxSize()
            .clip(CircleShape)
            .background(
              Brush.linearGradient(
                listOf(accentColor, accentColor.copy(alpha = 0.72f))
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = initials,
          color = Color.White,
          fontWeight = FontWeight.Bold,
          fontSize = (size.value * 0.36f).sp,
        )
      }
    }
    if (isVip) {
      Box(
        modifier =
          Modifier.align(Alignment.BottomEnd)
            .size(18.dp)
            .clip(CircleShape)
            .background(HyperAmber)
            .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = Icons.Filled.Star,
          contentDescription = stringResource(R.string.cd_vip_contact),
          tint = Color.White,
          modifier = Modifier.size(11.dp),
        )
      }
    }
  }
}

@Composable
fun StirShakenBadge(status: StirShakenStatus) {
  val (label, color) =
    when (status) {
      StirShakenStatus.PASSED -> stringResource(R.string.stir_badge_passed) to HyperEmerald
      StirShakenStatus.FAILED -> stringResource(R.string.stir_badge_failed) to HyperRed
      StirShakenStatus.NOT_VERIFIED -> stringResource(R.string.stir_badge_unverified) to HyperAmber
    }
  Surface(
    shape = RoundedCornerShape(50),
    color = color.copy(alpha = 0.14f),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.VerifiedUser,
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.SemiBold,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HyperDialpadSheet(
  contacts: List<ContactEntity>,
  initialNumber: String = "",
  onDismiss: () -> Unit,
  onCallNumber: (String) -> Unit,
) {
  var dialedNumber by remember(initialNumber) { mutableStateOf(initialNumber) }
  val matches =
    remember(dialedNumber, contacts) {
      if (dialedNumber.length < 2) emptyList()
      else
        contacts.filter {
          it.phoneNumber.filter(Char::isDigit).contains(dialedNumber.filter(Char::isDigit)) ||
            it.name.contains(dialedNumber, ignoreCase = true)
        }
    }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      if (matches.isNotEmpty()) {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().height(92.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          items(matches.take(3), key = { it.id }) { contact ->
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .clickable { dialedNumber = contact.phoneNumber }
                  .padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              ContactAvatar(name = contact.name, avatarUri = contact.avatarUri, size = 34.dp)
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text(contact.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                  contact.phoneNumber,
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
        Spacer(Modifier.height(8.dp))
      }

      Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Spacer(Modifier.size(48.dp))
        Text(
          text = dialedNumber.ifEmpty { stringResource(R.string.dialpad_placeholder) },
          style =
            if (dialedNumber.isEmpty()) MaterialTheme.typography.titleMedium
            else MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMono),
          color =
            if (dialedNumber.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant
            else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        IconButton(
          onClick = { if (dialedNumber.isNotEmpty()) dialedNumber = dialedNumber.dropLast(1) },
          modifier = Modifier.size(48.dp).testTag("dialpad_backspace"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Backspace,
            contentDescription = stringResource(R.string.dialpad_backspace),
          )
        }
      }

      Spacer(Modifier.height(10.dp))

      val keys =
        listOf(
          listOf("1" to "", "2" to "ABC", "3" to "DEF"),
          listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
          listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
          listOf("*" to "", "0" to "+", "#" to ""),
        )
      keys.forEach { row ->
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
          row.forEach { (digit, letters) ->
            Surface(
              modifier =
                Modifier.padding(vertical = 5.dp)
                  .size(width = 84.dp, height = 58.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .clickable { dialedNumber += digit }
                  .testTag("dialpad_key_$digit"),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
              Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
              ) {
                Text(
                  text = digit,
                  style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
                  fontWeight = FontWeight.Bold,
                )
                if (letters.isNotEmpty()) {
                  Text(
                    text = letters,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 9.sp,
                  )
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.height(14.dp))

      Button(
        onClick = {
          if (dialedNumber.isNotBlank()) {
            onCallNumber(dialedNumber)
            onDismiss()
          }
        },
        enabled = dialedNumber.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("dialpad_call_button"),
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = HyperEmerald),
      ) {
        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.action_call))
      }
    }
  }
}

@Composable
fun SuspiciousCallAlertDialog(
  alert: SuspiciousCallAlert,
  onMarkSafe: () -> Unit,
  onReportSpam: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    modifier = Modifier.testTag("suspicious_call_alert_dialog"),
    icon = {
      Icon(
        imageVector = Icons.Filled.GppMaybe,
        contentDescription = null,
        tint = HyperAmber,
        modifier = Modifier.size(34.dp),
      )
    },
    title = {
      Text(
        text = stringResource(R.string.notif_suspicious_title),
        color = HyperAmber,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = alert.phoneNumber,
          style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMono),
          fontWeight = FontWeight.Bold,
        )
        if (!alert.cnapLabel.isNullOrBlank()) {
          Text(
            text = stringResource(R.string.alert_cnap_label, alert.cnapLabel),
            style = MaterialTheme.typography.bodyMedium,
          )
        }
        if (alert.countryRegion.isNotBlank()) {
          Text(
            text = stringResource(R.string.alert_region_label, alert.countryRegion),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        StirShakenBadge(status = alert.stirShakenStatus)
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = HyperAmber.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.4f)),
        ) {
          Text(
            text = alert.reason,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(12.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = onMarkSafe,
        colors = ButtonDefaults.buttonColors(containerColor = HyperEmerald),
        modifier = Modifier.testTag("alert_mark_safe_button"),
      ) {
        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(stringResource(R.string.action_mark_safe))
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedButton(
          onClick = onReportSpam,
          colors = ButtonDefaults.outlinedButtonColors(contentColor = HyperRed),
          modifier = Modifier.testTag("alert_report_spam_button"),
        ) {
          Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.action_report_spam))
        }
        OutlinedButton(onClick = onDismiss) {
          Text(stringResource(R.string.action_close))
        }
      }
    },
  )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiDiagnosticTestDialog(
  diagnosticState: AiDiagnosticUiState,
  onDismiss: () -> Unit,
  onRunEvaluation: (String, String?, StirShakenStatus) -> Unit,
  onSaveToHistory: () -> Unit = {},
  onResetDiagnostic: () -> Unit = {},
) {
  var number by remember { mutableStateOf("+34 902 104 820") }
  var cnap by remember { mutableStateOf("Ofertas Fibra Telecom") }
  var selectedStir by remember { mutableStateOf(StirShakenStatus.NOT_VERIFIED) }
  val scrollState = rememberScrollState()
  val focusManager = LocalFocusManager.current
  val coroutineScope = rememberCoroutineScope()

  LaunchedEffect(diagnosticState) {
    if (diagnosticState is AiDiagnosticUiState.Success || diagnosticState is AiDiagnosticUiState.Error) {
      scrollState.animateScrollTo(scrollState.maxValue)
    }
  }

  AlertDialog(
    onDismissRequest = {
      if (diagnosticState !is AiDiagnosticUiState.Loading) {
        onDismiss()
      }
    },
    properties =
      DialogProperties(
        dismissOnBackPress = diagnosticState !is AiDiagnosticUiState.Loading,
        dismissOnClickOutside = false,
        usePlatformDefaultWidth = false,
      ),
    modifier =
      Modifier.fillMaxWidth()
        .padding(horizontal = 20.dp)
        .testTag("ai_simulator_dialog"),
    icon = {
      Icon(Icons.Filled.Psychology, contentDescription = null, tint = HyperBlue)
    },
    title = { Text(stringResource(R.string.sim_dialog_title)) },
    text = {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .heightIn(max = 500.dp)
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(
          text = stringResource(R.string.sim_dialog_desc),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
          text = stringResource(R.string.sim_presets_label),
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          AssistChip(
            onClick = {
              number = "+44 20 7946 0958"
              cnap = ""
              selectedStir = StirShakenStatus.NOT_VERIFIED
            },
            label = { Text(stringResource(R.string.sim_preset_intl)) },
            modifier = Modifier.testTag("sim_preset_intl"),
          )
          AssistChip(
            onClick = {
              number = "Private"
              cnap = ""
              selectedStir = StirShakenStatus.NOT_VERIFIED
            },
            label = { Text(stringResource(R.string.sim_preset_hidden)) },
            modifier = Modifier.testTag("sim_preset_hidden"),
          )
          AssistChip(
            onClick = {
              number = "+34 902 104 820"
              cnap = "Ofertas Fibra Telecom"
              selectedStir = StirShakenStatus.NOT_VERIFIED
            },
            label = { Text(stringResource(R.string.sim_preset_commercial)) },
            modifier = Modifier.testTag("sim_preset_commercial"),
          )
          AssistChip(
            onClick = {
              number = "+34 611 223 344"
              cnap = ""
              selectedStir = StirShakenStatus.FAILED
            },
            label = { Text(stringResource(R.string.sim_preset_spoofing)) },
            modifier = Modifier.testTag("sim_preset_spoofing"),
          )
        }

        OutlinedTextField(
          value = number,
          onValueChange = { number = it },
          label = { Text(stringResource(R.string.pre_ring_dialog_number_label)) },
          singleLine = true,
          textStyle = MaterialTheme.typography.bodyLarge.copy(fontFamily = JetBrainsMono),
          modifier = Modifier.fillMaxWidth().testTag("ai_test_number_input"),
        )
        OutlinedTextField(
          value = cnap,
          onValueChange = { cnap = it },
          label = { Text(stringResource(R.string.ai_test_cnap_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("ai_test_cnap_input"),
        )
        Text(
          stringResource(R.string.pre_ring_dialog_stir_label),
          style = MaterialTheme.typography.labelLarge,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = selectedStir == StirShakenStatus.PASSED,
            onClick = { selectedStir = StirShakenStatus.PASSED },
            label = { Text(stringResource(R.string.stir_chip_verified)) },
          )
          FilterChip(
            selected = selectedStir == StirShakenStatus.NOT_VERIFIED,
            onClick = { selectedStir = StirShakenStatus.NOT_VERIFIED },
            label = { Text(stringResource(R.string.stir_chip_unknown)) },
          )
          FilterChip(
            selected = selectedStir == StirShakenStatus.FAILED,
            onClick = { selectedStir = StirShakenStatus.FAILED },
            label = { Text(stringResource(R.string.stir_chip_spoofing)) },
          )
        }

        when (diagnosticState) {
          is AiDiagnosticUiState.Loading -> {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
              Text(
                stringResource(R.string.ai_evaluating_status),
                style = MaterialTheme.typography.bodyMedium,
              )
            }
          }
          is AiDiagnosticUiState.Success -> {
            val sim = diagnosticState.result
            val (verdictLabel, verdictColor, verdictIcon, verdictReason, verdictSource) =
              when (val v = sim.verdict) {
                is ScreeningVerdict.Block ->
                  SimVerdictVisual(
                    stringResource(R.string.sim_verdict_blocked),
                    HyperRed,
                    Icons.Filled.Block,
                    v.reason,
                    v.source,
                  )
                is ScreeningVerdict.WarnMedium ->
                  SimVerdictVisual(
                    stringResource(R.string.sim_verdict_caution),
                    HyperAmber,
                    Icons.Filled.GppMaybe,
                    v.reason,
                    v.source,
                  )
                is ScreeningVerdict.Allow ->
                  SimVerdictVisual(
                    stringResource(R.string.sim_verdict_allowed),
                    HyperEmerald,
                    Icons.Filled.CheckCircle,
                    v.reason,
                    v.source,
                  )
              }

            Surface(
              shape = RoundedCornerShape(14.dp),
              color = verdictColor.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, verdictColor.copy(alpha = 0.45f)),
              modifier = Modifier.fillMaxWidth().testTag("sim_result_banner"),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = verdictIcon,
                    contentDescription = verdictLabel,
                    tint = verdictColor,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = verdictLabel,
                    color = verdictColor,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                  )
                }
                Text(verdictReason, style = MaterialTheme.typography.bodyMedium)
                Text(
                  text = stringResource(R.string.filtered_source_label, verdictSource),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (!sim.geminiSummary.isNullOrBlank()) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = HyperBlue.copy(alpha = 0.10f),
                border = BorderStroke(1.dp, HyperBlue.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth().testTag("sim_gemini_box"),
              ) {
                Column(modifier = Modifier.padding(10.dp)) {
                  Text(
                    text = stringResource(R.string.sim_gemini_response_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = HyperBlue,
                    fontWeight = FontWeight.SemiBold,
                  )
                  Spacer(Modifier.height(2.dp))
                  Text(sim.geminiSummary, style = MaterialTheme.typography.bodySmall)
                }
              }
            }

            Text(
              text = stringResource(R.string.sim_steps_title),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Column(
              modifier = Modifier.fillMaxWidth().testTag("sim_steps_list"),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              sim.steps.forEachIndexed { idx, step ->
                val stepColor =
                  when (step.outcome) {
                    ScreeningStepOutcome.MATCHED_BLOCK -> HyperRed
                    ScreeningStepOutcome.MATCHED_CAUTION -> HyperAmber
                    ScreeningStepOutcome.MATCHED_ALLOW -> HyperEmerald
                    ScreeningStepOutcome.ERROR -> HyperAmber
                    ScreeningStepOutcome.PASSED -> MaterialTheme.colorScheme.onSurfaceVariant
                    ScreeningStepOutcome.SKIPPED -> MaterialTheme.colorScheme.outline
                  }
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                  modifier = Modifier.fillMaxWidth().testTag("sim_step_${step.stageKey}"),
                ) {
                  Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                    Text(
                      text = "${idx + 1}. ${step.title}",
                      style = MaterialTheme.typography.labelMedium,
                      color = stepColor,
                      fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                      text = step.detail,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }

            if (diagnosticState.savedToHistory) {
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = HyperEmerald.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().testTag("sim_saved_badge"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = HyperEmerald,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = stringResource(R.string.sim_saved_to_history_badge),
                    style = MaterialTheme.typography.labelMedium,
                    color = HyperEmerald,
                    fontWeight = FontWeight.SemiBold,
                  )
                }
              }
            } else {
              FilledTonalButton(
                onClick = onSaveToHistory,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("sim_save_history_button"),
              ) {
                Text(stringResource(R.string.sim_save_to_history_btn))
              }
            }
            OutlinedButton(
              onClick = {
                number = ""
                cnap = ""
                selectedStir = StirShakenStatus.NOT_VERIFIED
                onResetDiagnostic()
                coroutineScope.launch { scrollState.animateScrollTo(0) }
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().testTag("sim_try_another_button"),
            ) {
              Icon(
                imageVector = Icons.Filled.Refresh,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(stringResource(R.string.sim_try_another_btn))
            }
          }
          is AiDiagnosticUiState.Error -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = HyperRed.copy(alpha = 0.12f),
              border = BorderStroke(1.dp, HyperRed.copy(alpha = 0.45f)),
            ) {
              Text(
                text = diagnosticState.message,
                color = HyperRed,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(10.dp),
              )
            }
          }
          AiDiagnosticUiState.Idle -> Unit
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          focusManager.clearFocus()
          onRunEvaluation(number.trim(), cnap.trim().ifBlank { null }, selectedStir)
        },
        enabled = number.isNotBlank() && diagnosticState !is AiDiagnosticUiState.Loading,
        modifier = Modifier.testTag("ai_test_run_button"),
      ) {
        Text(stringResource(R.string.ai_test_run_btn))
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("ai_test_close_button"),
      ) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
}

private data class SimVerdictVisual(
  val label: String,
  val color: Color,
  val icon: ImageVector,
  val reason: String,
  val source: String,
)

@Composable
fun ConfirmDeleteDialog(
  title: String,
  message: String,
  confirmLabel: String = stringResource(R.string.action_delete),
  cancelLabel: String = stringResource(R.string.action_cancel),
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Filled.DeleteOutline,
        contentDescription = null,
        tint = HyperRed,
        modifier = Modifier.size(28.dp),
      )
    },
    title = { Text(text = title) },
    text = {
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.testTag("confirm_delete_message"),
      )
    },
    confirmButton = {
      Button(
        onClick = onConfirm,
        colors =
          ButtonDefaults.buttonColors(
            containerColor = HyperRed,
            contentColor = Color.White,
          ),
        modifier = Modifier.testTag("confirm_delete_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("cancel_delete_button"),
      ) {
        Text(cancelLabel)
      }
    },
    modifier = Modifier.testTag("confirm_delete_dialog"),
  )
}

fun formatDuration(totalSeconds: Int): String {
  val m = totalSeconds / 60
  val s = totalSeconds % 60
  return String.format(Locale.getDefault(), "%02d:%02d", m, s)
}

fun formatTimestamp(timestamp: Long): String {
  val fmt = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, Locale.getDefault())
  return fmt.format(Date(timestamp))
}
