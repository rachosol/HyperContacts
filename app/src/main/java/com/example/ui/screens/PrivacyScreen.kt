package com.example.ui.screens

import android.app.Activity
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.RuleAction
import com.example.data.local.RuleType
import com.example.data.local.SmartBlockRuleEntity
import com.example.data.local.StirShakenStatus
import com.example.data.preferences.AutoRecordMode
import com.example.data.preferences.PrivacySettings
import com.example.service.CallRecordingAccessibilityService
import com.example.ui.AiDiagnosticUiState
import com.example.ui.components.AiDiagnosticTestDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DeveloperCreditsFooterCard
import com.example.ui.components.HyperCard
import com.example.ui.theme.HyperAmber
import com.example.ui.theme.HyperBlue
import com.example.ui.theme.HyperEmerald
import com.example.ui.theme.HyperRed
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyScreen(
  privacySettings: PrivacySettings,
  rules: List<SmartBlockRuleEntity>,
  aiDiagnosticState: AiDiagnosticUiState,
  onUpdatePrivacy: ((PrivacySettings) -> PrivacySettings) -> Unit,
  onSetAutoRecordMode: (AutoRecordMode) -> Unit,
  onAddRule: (String, String, RuleType, RuleAction) -> Unit,
  onToggleRule: (SmartBlockRuleEntity) -> Unit,
  onDeleteRule: (Long) -> Unit,
  onConfigureVaultPin: (Boolean, String) -> Unit,
  onConfigureVaultBiometric: (Boolean) -> Unit,
  onBiometricUnavailable: () -> Unit,
  onTestAiScreening: (String, String?, StirShakenStatus) -> Unit,
  onClearAiDiagnostic: () -> Unit,
  onOpenFilteredHistory: () -> Unit,
  onSaveSimulatedCall: () -> Unit = {},
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current

  var dialerRoleHeld by remember { mutableStateOf(isRoleHeldCompat(context, RoleManager.ROLE_DIALER)) }
  var screeningRoleHeld by remember {
    mutableStateOf(isRoleHeldCompat(context, RoleManager.ROLE_CALL_SCREENING))
  }
  val accessibilityConnected by
    CallRecordingAccessibilityService.isConnected.collectAsStateWithLifecycle()
  var accessibilitySettingsEnabled by remember {
    mutableStateOf(CallRecordingAccessibilityService.isEnabledInSystemSettings(context))
  }
  val accessibilityRecordingActive = accessibilityConnected || accessibilitySettingsEnabled

  var pendingRequestedRole by remember { mutableStateOf<String?>(null) }
  var roleLaunchTimestampMs by remember { mutableLongStateOf(0L) }

  fun refreshRoleStates() {
    dialerRoleHeld = isRoleHeldCompat(context, RoleManager.ROLE_DIALER)
    screeningRoleHeld = isRoleHeldCompat(context, RoleManager.ROLE_CALL_SCREENING)
    accessibilitySettingsEnabled =
      CallRecordingAccessibilityService.isEnabledInSystemSettings(context)
  }

  DisposableEffect(lifecycleOwner, context) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        refreshRoleStates()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  val roleLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
      refreshRoleStates()
      val requestedRole = pendingRequestedRole
      val elapsed = System.currentTimeMillis() - roleLaunchTimestampMs
      pendingRequestedRole = null
      if (
        requestedRole != null &&
          result.resultCode != Activity.RESULT_OK &&
          !isRoleHeldCompat(context, requestedRole) &&
          elapsed < 300L
      ) {
        openDefaultAppsSettings(context)
      }
    }

  var showAddRuleDialog by remember { mutableStateOf(false) }
  var showPinDialog by remember { mutableStateOf(false) }
  var showAiTestDialog by rememberSaveable { mutableStateOf(false) }
  var showDisableConsentWarning by remember { mutableStateOf(false) }
  var pendingDeleteRule by remember { mutableStateOf<SmartBlockRuleEntity?>(null) }
  var draftGeminiApiKey by remember { mutableStateOf(privacySettings.geminiApiKey) }
  var showGeminiKeyPlain by remember { mutableStateOf(false) }
  LaunchedEffect(privacySettings.geminiApiKey) {
    draftGeminiApiKey = privacySettings.geminiApiKey
  }

  val biometricAvailable =
    remember(context) {
      BiometricManager.from(context)
        .canAuthenticate(
          BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.BIOMETRIC_WEAK
        ) == BiometricManager.BIOMETRIC_SUCCESS
    }

  val preset902Label = stringResource(R.string.privacy_preset_902_label)
  val preset803Label = stringResource(R.string.privacy_preset_803_label)

  LazyColumn(
    modifier = Modifier.fillMaxSize().testTag("privacy_screen"),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text(stringResource(R.string.privacy_title), style = MaterialTheme.typography.displaySmall)
      Text(
        text = stringResource(R.string.privacy_subtitle),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Default Apps Section ("Aplicaciones predeterminadas") for both ROLE_DIALER and ROLE_CALL_SCREENING
    item {
      HyperCard(modifier = Modifier.fillMaxWidth().testTag("default_apps_section")) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Shield, contentDescription = null, tint = HyperBlue)
          Text(
            text = stringResource(R.string.default_apps_section_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(4.dp))
        Text(
          text = stringResource(R.string.default_apps_section_desc),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        DefaultAppRoleRow(
          title = stringResource(R.string.default_app_dialer_title),
          icon = Icons.Filled.Phone,
          isDefault = dialerRoleHeld,
          rowTestTag = "request_dialer_role_button",
          statusTestTag = "dialer_role_status",
          onClick = {
            val held = isRoleHeldCompat(context, RoleManager.ROLE_DIALER)
            dialerRoleHeld = held
            if (!held) {
              requestRoleWithHyperOsFallback(
                context = context,
                role = RoleManager.ROLE_DIALER,
                launcher = roleLauncher,
                onBeforeLaunch = { role ->
                  pendingRequestedRole = role
                  roleLaunchTimestampMs = System.currentTimeMillis()
                },
              )
            }
          },
        )
        Spacer(Modifier.height(10.dp))
        DefaultAppRoleRow(
          title = stringResource(R.string.default_app_screening_title),
          icon = Icons.Filled.VerifiedUser,
          isDefault = screeningRoleHeld,
          rowTestTag = "request_screening_role_button",
          statusTestTag = "screening_role_status",
          onClick = {
            val held = isRoleHeldCompat(context, RoleManager.ROLE_CALL_SCREENING)
            screeningRoleHeld = held
            if (!held) {
              requestRoleWithHyperOsFallback(
                context = context,
                role = RoleManager.ROLE_CALL_SCREENING,
                launcher = roleLauncher,
                onBeforeLaunch = { role ->
                  pendingRequestedRole = role
                  roleLaunchTimestampMs = System.currentTimeMillis()
                },
              )
            }
          },
        )
      }
    }

    // HyperShield Status Hero Banner
    item {
      Box(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))) {
        Image(
          painter = painterResource(id = R.drawable.img_hyper_shield_banner),
          contentDescription = stringResource(R.string.privacy_banner_cd),
          modifier = Modifier.matchParentSize(),
          contentScale = ContentScale.Crop,
        )
        Box(
          modifier =
            Modifier.matchParentSize()
              .background(Brush.verticalGradient(listOf(Color(0xBB0A1224), Color(0xE00A1224))))
        )
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = if (screeningRoleHeld) Icons.Filled.VerifiedUser else Icons.Filled.Shield,
              contentDescription = null,
              tint = if (screeningRoleHeld) HyperEmerald else Color(0xFF69A1FF),
            )
            Text(
              text =
                if (screeningRoleHeld) stringResource(R.string.privacy_role_active)
                else stringResource(R.string.privacy_role_ready),
              style = MaterialTheme.typography.titleMedium,
              color = Color.White,
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              if (screeningRoleHeld) stringResource(R.string.privacy_role_active_desc)
              else stringResource(R.string.privacy_role_ready_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFFDCE4F2),
          )
        }
      }
    }

    // HyperOS Autostart & Battery Optimization Guide
    item {
      HyperCard(modifier = Modifier.fillMaxWidth().testTag("hyperos_guide_card")) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.RocketLaunch, contentDescription = null, tint = HyperAmber)
          Text(
            text = stringResource(R.string.hyperos_guide_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = stringResource(R.string.hyperos_guide_desc),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = { openHyperOsAutostartSettings(context) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("hyperos_autostart_button"),
          ) {
            Icon(Icons.Filled.RocketLaunch, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.hyperos_autostart_btn))
          }
          OutlinedButton(
            onClick = { openBatteryUnrestrictedSettings(context) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("hyperos_battery_button"),
          ) {
            Icon(
              Icons.Filled.BatteryChargingFull,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.hyperos_battery_btn))
          }
        }
      }
    }

    // Smart AI & Reputation Screening Chain
    item {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Psychology, contentDescription = null, tint = HyperBlue)
          Text(
            text = stringResource(R.string.privacy_ai_section_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(10.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_ai_toggle),
          subtitle = stringResource(R.string.privacy_ai_toggle_desc),
          checked = privacySettings.aiScreeningEnabled,
          testTag = "toggle_ai_screening",
          onCheckedChange = { enabled ->
            onUpdatePrivacy { it.copy(aiScreeningEnabled = enabled) }
          },
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_autoblock_high),
          subtitle = stringResource(R.string.privacy_autoblock_high_desc),
          checked = privacySettings.autoBlockHighRisk,
          onCheckedChange = { enabled ->
            onUpdatePrivacy { it.copy(autoBlockHighRisk = enabled) }
          },
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_warn_medium),
          subtitle = stringResource(R.string.privacy_warn_medium_desc),
          checked = privacySettings.warnMediumRisk,
          onCheckedChange = { enabled ->
            onUpdatePrivacy { it.copy(warnMediumRisk = enabled) }
          },
        )
        Spacer(Modifier.height(12.dp))
        GeminiApiKeySettingsPanel(
          savedApiKey = privacySettings.geminiApiKey,
          draftApiKey = draftGeminiApiKey,
          showPlain = showGeminiKeyPlain,
          onDraftChange = { draftGeminiApiKey = it },
          onTogglePlain = { showGeminiKeyPlain = !showGeminiKeyPlain },
          onSave = {
            val cleaned = draftGeminiApiKey.trim()
            draftGeminiApiKey = cleaned
            onUpdatePrivacy { it.copy(geminiApiKey = cleaned) }
          },
          onClear = {
            draftGeminiApiKey = ""
            onUpdatePrivacy { it.copy(geminiApiKey = "") }
          },
        )
        Spacer(Modifier.height(12.dp))
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilledTonalButton(
            onClick = {
              onClearAiDiagnostic()
              showAiTestDialog = true
            },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("privacy_test_ai_button"),
          ) {
            Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.privacy_test_ai_btn))
          }
          OutlinedButton(
            onClick = onOpenFilteredHistory,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.testTag("privacy_open_history_button"),
          ) {
            Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.privacy_open_history_btn))
          }
        }
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Security, contentDescription = null, tint = HyperRed)
          Text(
            stringResource(R.string.privacy_smart_blocking_section),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(10.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_block_hidden),
          subtitle = stringResource(R.string.privacy_block_hidden_desc),
          checked = privacySettings.blockHiddenNumbers,
          testTag = "toggle_block_hidden",
          onCheckedChange = { v -> onUpdatePrivacy { it.copy(blockHiddenNumbers = v) } },
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_block_stir),
          subtitle = stringResource(R.string.privacy_block_stir_desc),
          checked = privacySettings.blockFailedStirShaken,
          testTag = "toggle_block_spoofing",
          onCheckedChange = { v -> onUpdatePrivacy { it.copy(blockFailedStirShaken = v) } },
        )
        Spacer(Modifier.height(8.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_block_intl),
          subtitle = stringResource(R.string.privacy_block_intl_desc),
          checked = privacySettings.blockInternationalUnknown,
          onCheckedChange = { v -> onUpdatePrivacy { it.copy(blockInternationalUnknown = v) } },
        )
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.NightsStay, contentDescription = null, tint = HyperAmber)
          Text(
            stringResource(R.string.privacy_quiet_hours_section),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(8.dp))
        SettingToggleRow(
          title = stringResource(R.string.privacy_quiet_hours_enable),
          subtitle =
            stringResource(
              R.string.privacy_quiet_hours_desc,
              privacySettings.quietHoursStartHour,
              privacySettings.quietHoursEndHour,
            ),
          checked = privacySettings.quietHoursEnabled,
          onCheckedChange = { v -> onUpdatePrivacy { it.copy(quietHoursEnabled = v) } },
        )
        if (privacySettings.quietHoursEnabled) {
          Spacer(Modifier.height(8.dp))
          SettingToggleRow(
            title = stringResource(R.string.privacy_allow_vip_quiet),
            subtitle = stringResource(R.string.privacy_allow_vip_quiet_desc),
            checked = privacySettings.allowVipInQuietHours,
            onCheckedChange = { v -> onUpdatePrivacy { it.copy(allowVipInQuietHours = v) } },
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          pluralStringResource(R.plurals.privacy_custom_rules_title, rules.size, rules.size),
          style = MaterialTheme.typography.titleMedium,
        )
        Button(
          onClick = { showAddRuleDialog = true },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("add_smart_rule_button"),
        ) {
          Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.privacy_new_rule_btn))
        }
      }
    }

    item {
      LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
          AssistChip(
            onClick = { onAddRule(preset902Label, "902", RuleType.PREFIX, RuleAction.REJECT) },
            label = { Text(stringResource(R.string.privacy_preset_902_chip)) },
          )
        }
        item {
          AssistChip(
            onClick = { onAddRule(preset803Label, "803", RuleType.PREFIX, RuleAction.REJECT) },
            label = { Text(stringResource(R.string.privacy_preset_803_chip)) },
          )
        }
      }
    }

    items(rules, key = { it.id }) { rule ->
      HyperCard(modifier = Modifier.fillMaxWidth().testTag("rule_card_${rule.id}")) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(rule.label, style = MaterialTheme.typography.titleMedium)
            val ruleTypeLabel =
              when (rule.ruleType) {
                RuleType.PREFIX -> stringResource(R.string.rule_type_prefix)
                RuleType.EXACT -> stringResource(R.string.rule_type_exact)
                RuleType.INTERNATIONAL -> stringResource(R.string.rule_type_international)
              }
            Text(
              text =
                pluralStringResource(
                  R.plurals.privacy_rule_hits,
                  rule.hitCount,
                  ruleTypeLabel,
                  rule.pattern,
                  rule.hitCount,
                ),
              style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(checked = rule.isEnabled, onCheckedChange = { onToggleRule(rule) })
          IconButton(
            onClick = { pendingDeleteRule = rule },
            modifier = Modifier.testTag("rule_delete_button_${rule.id}"),
          ) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = stringResource(R.string.privacy_delete_rule_cd),
              tint = HyperRed,
            )
          }
        }
      }
    }

    item {
      HyperCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(Icons.Filled.Lock, contentDescription = null, tint = HyperBlue)
          Text(
            stringResource(R.string.privacy_recording_section),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Spacer(Modifier.height(10.dp))
        Text(
          stringResource(R.string.privacy_autorecord_mode_label),
          style = MaterialTheme.typography.labelLarge,
        )
        Spacer(Modifier.height(6.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(AutoRecordMode.entries) { mode ->
            FilterChip(
              selected = privacySettings.autoRecordMode == mode,
              onClick = { onSetAutoRecordMode(mode) },
              label = { Text(stringResource(mode.labelRes)) },
            )
          }
        }
        Spacer(Modifier.height(12.dp))
        AccessibilityRecordingPermissionCard(
          isEnabled = accessibilityRecordingActive,
          onOpenAccessibilitySettings = { openAccessibilitySettings(context) },
          onOpenAppDetailsSettings = { openAppDetailsSettings(context) },
        )
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = HyperBlue)
            Column {
              Text(
                stringResource(R.string.privacy_consent_toggle),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
              )
              Text(
                stringResource(R.string.privacy_consent_toggle_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = privacySettings.recordConsentPrompt,
            onCheckedChange = { wantEnabled ->
              if (wantEnabled) {
                onUpdatePrivacy { it.copy(recordConsentPrompt = true) }
              } else {
                showDisableConsentWarning = true
              }
            },
            modifier = Modifier.testTag("toggle_record_consent"),
          )
        }
        Spacer(Modifier.height(12.dp))
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = HyperAmber.copy(alpha = 0.12f),
          border = BorderStroke(1.dp, HyperAmber.copy(alpha = 0.45f)),
          modifier = Modifier.fillMaxWidth().testTag("recording_legal_permanent_banner"),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top,
          ) {
            Icon(
              imageVector = Icons.Filled.WarningAmber,
              contentDescription = null,
              tint = HyperAmber,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = stringResource(R.string.recording_legal_permanent_notice),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { showPinDialog = true }
              .padding(vertical = 8.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              stringResource(R.string.privacy_vault_pin_title),
              style = MaterialTheme.typography.bodyLarge,
              fontWeight = FontWeight.Medium,
            )
            Text(
              if (privacySettings.vaultPin.isNotEmpty())
                stringResource(R.string.privacy_vault_pin_enabled)
              else stringResource(R.string.privacy_vault_pin_disabled),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            if (privacySettings.vaultPin.isNotEmpty()) stringResource(R.string.privacy_vault_pin_change)
            else stringResource(R.string.privacy_vault_pin_setup),
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelLarge,
          )
        }
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f).padding(end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Filled.Fingerprint, contentDescription = null, tint = HyperBlue)
            Column {
              Text(
                stringResource(R.string.privacy_vault_biometric_title),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
              )
              Text(
                if (biometricAvailable) stringResource(R.string.privacy_vault_biometric_desc)
                else stringResource(R.string.privacy_vault_biometric_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = privacySettings.vaultBiometricEnabled,
            onCheckedChange = { enabled ->
              if (enabled && !biometricAvailable) {
                onBiometricUnavailable()
              } else {
                onConfigureVaultBiometric(enabled)
              }
            },
            modifier = Modifier.testTag("toggle_vault_biometric"),
          )
        }
      }
    }

    item {
      Spacer(Modifier.height(4.dp))
      DeveloperCreditsFooterCard()
    }
  }

  if (showAddRuleDialog) {
    AddSmartRuleDialog(
      onDismiss = { showAddRuleDialog = false },
      onConfirm = { label, pattern, type, action ->
        onAddRule(label, pattern, type, action)
        showAddRuleDialog = false
      },
    )
  }

  if (showPinDialog) {
    ConfigureVaultPinDialog(
      currentlyEnabled = privacySettings.vaultPin.isNotEmpty(),
      onDismiss = { showPinDialog = false },
      onSave = { enabled, pin ->
        onConfigureVaultPin(enabled, pin)
        showPinDialog = false
      },
    )
  }

  if (showAiTestDialog) {
    AiDiagnosticTestDialog(
      diagnosticState = aiDiagnosticState,
      onDismiss = { showAiTestDialog = false },
      onRunEvaluation = onTestAiScreening,
      onSaveToHistory = onSaveSimulatedCall,
      onResetDiagnostic = onClearAiDiagnostic,
    )
  }

  if (showDisableConsentWarning) {
    AlertDialog(
      onDismissRequest = { showDisableConsentWarning = false },
      icon = {
        Icon(
          imageVector = Icons.Filled.WarningAmber,
          contentDescription = null,
          tint = HyperAmber,
          modifier = Modifier.size(28.dp),
        )
      },
      title = { Text(stringResource(R.string.recording_notice_disable_title)) },
      text = {
        Text(
          text = stringResource(R.string.recording_notice_disable_legal_warning),
          style = MaterialTheme.typography.bodyMedium,
          modifier = Modifier.testTag("recording_notice_legal_message"),
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onUpdatePrivacy { it.copy(recordConsentPrompt = false) }
            showDisableConsentWarning = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = HyperRed, contentColor = Color.White),
          modifier = Modifier.testTag("recording_notice_accept_button"),
        ) {
          Text(stringResource(R.string.action_accept_continue))
        }
      },
      dismissButton = {
        OutlinedButton(
          onClick = { showDisableConsentWarning = false },
          modifier = Modifier.testTag("recording_notice_cancel_button"),
        ) {
          Text(stringResource(R.string.action_cancel))
        }
      },
      modifier = Modifier.testTag("recording_notice_legal_dialog"),
    )
  }

  pendingDeleteRule?.let { rule ->
    ConfirmDeleteDialog(
      title = stringResource(R.string.confirm_delete_title),
      message = stringResource(R.string.confirm_delete_rule_msg, rule.label),
      onConfirm = {
        onDeleteRule(rule.id)
        pendingDeleteRule = null
      },
      onDismiss = { pendingDeleteRule = null },
    )
  }
}

private fun isRoleHeldCompat(context: Context, role: String): Boolean {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
  val rm = context.getSystemService(RoleManager::class.java) ?: return false
  return runCatching { rm.isRoleHeld(role) }.getOrDefault(false)
}

internal fun requestRoleWithHyperOsFallback(
  context: Context,
  role: String,
  launcher: ManagedActivityResultLauncher<Intent, ActivityResult>,
  onBeforeLaunch: (String) -> Unit,
) {
  if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
    openDefaultAppsSettings(context)
    return
  }
  val rm = context.getSystemService(RoleManager::class.java)
  val roleAvailable = rm != null && runCatching { rm.isRoleAvailable(role) }.getOrDefault(false)
  if (!roleAvailable) {
    openDefaultAppsSettings(context)
    return
  }
  val intent = runCatching { rm!!.createRequestRoleIntent(role) }.getOrNull()
  if (intent == null || intent.resolveActivity(context.packageManager) == null) {
    openDefaultAppsSettings(context)
    return
  }
  onBeforeLaunch(role)
  runCatching { launcher.launch(intent) }.onFailure { openDefaultAppsSettings(context) }
}

internal fun openDefaultAppsSettings(context: Context): Boolean {
  val candidates =
    listOf(
      Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
      Intent(Settings.ACTION_SETTINGS),
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      ),
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return true
  }
  return false
}

@Composable
private fun DefaultAppRoleRow(
  title: String,
  icon: ImageVector,
  isDefault: Boolean,
  rowTestTag: String,
  statusTestTag: String,
  onClick: () -> Unit,
) {
  val statusColor = if (isDefault) HyperEmerald else HyperAmber
  val statusText =
    if (isDefault) stringResource(R.string.default_app_status_default)
    else stringResource(R.string.default_app_status_not_default)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.4f)),
    modifier =
      Modifier.fillMaxWidth()
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(16.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .testTag(rowTestTag),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier.size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(statusColor.copy(alpha = 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.SemiBold,
        )
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = statusColor.copy(alpha = 0.14f),
          modifier = Modifier.testTag(statusTestTag),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            if (isDefault) {
              Icon(
                imageVector = Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = HyperEmerald,
                modifier = Modifier.size(14.dp),
              )
            }
            Text(
              text = statusText,
              style = MaterialTheme.typography.labelSmall,
              color = statusColor,
              fontWeight = FontWeight.SemiBold,
            )
          }
        }
      }
      if (!isDefault) {
        Icon(
          imageVector = Icons.Filled.ChevronRight,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

private fun openHyperOsAutostartSettings(context: Context) {
  val candidates =
    listOf(
      Intent().apply {
        component =
          ComponentName(
            "com.miui.securitycenter",
            "com.miui.permcenter.autostart.AutoStartManagementActivity",
          )
      },
      Intent("miui.intent.action.APP_PERM_EDITOR").apply {
        putExtra("extra_pkgname", context.packageName)
      },
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      ),
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return
  }
}

private fun openBatteryUnrestrictedSettings(context: Context) {
  val candidates =
    listOf(
      Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
      Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      ),
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return
  }
}

internal fun openAccessibilitySettings(context: Context): Boolean {
  val candidates =
    listOf(
      Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS),
      Intent(Settings.ACTION_SETTINGS),
    )
  for (intent in candidates) {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (runCatching { context.startActivity(intent) }.isSuccess) return true
  }
  return false
}

internal fun openAppDetailsSettings(context: Context): Boolean {
  val intent =
    Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null),
      )
      .apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
  return runCatching { context.startActivity(intent) }.isSuccess
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccessibilityRecordingPermissionCard(
  isEnabled: Boolean,
  onOpenAccessibilitySettings: () -> Unit,
  onOpenAppDetailsSettings: () -> Unit,
) {
  val statusColor = if (isEnabled) HyperEmerald else HyperAmber
  val statusText =
    if (isEnabled) stringResource(R.string.accessibility_recording_status_active)
    else stringResource(R.string.accessibility_recording_status_inactive)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.45f)),
    modifier = Modifier.fillMaxWidth().testTag("accessibility_recording_card"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier =
            Modifier.size(38.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(statusColor.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Filled.AccessibilityNew,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = stringResource(R.string.accessibility_recording_title),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
          )
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = statusColor.copy(alpha = 0.14f),
            modifier = Modifier.testTag("accessibility_recording_status"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (isEnabled) {
                Icon(
                  imageVector = Icons.Filled.CheckCircle,
                  contentDescription = null,
                  tint = HyperEmerald,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = statusColor,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }

      Text(
        text = stringResource(R.string.accessibility_recording_desc),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Surface(
        shape = RoundedCornerShape(12.dp),
        color = HyperBlue.copy(alpha = 0.10f),
        border = BorderStroke(1.dp, HyperBlue.copy(alpha = 0.30f)),
        modifier = Modifier.fillMaxWidth().testTag("hyperos_restricted_settings_note"),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.Top,
        ) {
          Icon(
            imageVector = Icons.Filled.WarningAmber,
            contentDescription = null,
            tint = HyperBlue,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = stringResource(R.string.hyperos_restricted_settings_guide),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onOpenAccessibilitySettings,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("accessibility_recording_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.AccessibilityNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(
            text =
              if (isEnabled) stringResource(R.string.accessibility_recording_manage_btn)
              else stringResource(R.string.accessibility_recording_enable_btn)
          )
        }
        OutlinedButton(
          onClick = onOpenAppDetailsSettings,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.testTag("accessibility_app_info_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Settings,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(stringResource(R.string.accessibility_open_app_info_btn))
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GeminiApiKeySettingsPanel(
  savedApiKey: String,
  draftApiKey: String,
  showPlain: Boolean,
  onDraftChange: (String) -> Unit,
  onTogglePlain: () -> Unit,
  onSave: () -> Unit,
  onClear: () -> Unit,
) {
  val hasSavedKey = savedApiKey.isNotBlank()
  val isDirty = draftApiKey.trim() != savedApiKey.trim()
  val statusColor = if (hasSavedKey) HyperBlue else HyperEmerald
  val statusText =
    if (hasSavedKey) stringResource(R.string.privacy_gemini_api_key_status_configured)
    else stringResource(R.string.privacy_gemini_api_key_status_offline)

  Surface(
    shape = RoundedCornerShape(16.dp),
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_section"),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Key,
          contentDescription = null,
          tint = statusColor,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = stringResource(R.string.privacy_gemini_api_key_title),
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
        )
      }

      Surface(
        shape = RoundedCornerShape(8.dp),
        color = statusColor.copy(alpha = 0.14f),
        modifier = Modifier.testTag("gemini_api_key_status_badge"),
      ) {
        Text(
          text = statusText,
          style = MaterialTheme.typography.labelSmall,
          color = statusColor,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
      }

      OutlinedTextField(
        value = draftApiKey,
        onValueChange = onDraftChange,
        label = { Text(stringResource(R.string.privacy_gemini_api_key_hint)) },
        singleLine = true,
        visualTransformation =
          if (showPlain) VisualTransformation.None else PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
        trailingIcon = {
          IconButton(
            onClick = onTogglePlain,
            modifier = Modifier.testTag("gemini_api_key_toggle_visibility"),
          ) {
            Icon(
              imageVector = if (showPlain) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
              contentDescription = stringResource(R.string.cd_toggle_api_key_visibility),
            )
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("gemini_api_key_input"),
      )

      Text(
        text = stringResource(R.string.privacy_gemini_api_key_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.testTag("gemini_api_key_offline_note"),
      )

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onSave,
          enabled = isDirty,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.testTag("gemini_api_key_save_button"),
        ) {
          Text(stringResource(R.string.action_save))
        }
        if (hasSavedKey || draftApiKey.isNotBlank()) {
          OutlinedButton(
            onClick = onClear,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.testTag("gemini_api_key_clear_button"),
          ) {
            Text(stringResource(R.string.privacy_gemini_api_key_clear_btn))
          }
        }
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String? = null,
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
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}

@Composable
private fun AddSmartRuleDialog(
  onDismiss: () -> Unit,
  onConfirm: (String, String, RuleType, RuleAction) -> Unit,
) {
  var label by remember { mutableStateOf("") }
  var pattern by remember { mutableStateOf("") }
  var selectedType by remember { mutableStateOf(RuleType.PREFIX) }
  var selectedAction by remember { mutableStateOf(RuleAction.REJECT) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.rule_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = label,
          onValueChange = { label = it },
          label = { Text(stringResource(R.string.rule_name_label)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_label_input"),
        )
        OutlinedTextField(
          value = pattern,
          onValueChange = { pattern = it },
          label = {
            Text(
              when (selectedType) {
                RuleType.PREFIX -> stringResource(R.string.rule_pattern_prefix)
                RuleType.EXACT -> stringResource(R.string.rule_pattern_exact)
                RuleType.INTERNATIONAL -> stringResource(R.string.rule_pattern_intl)
              }
            )
          },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("rule_pattern_input"),
        )
        Text(stringResource(R.string.rule_match_type), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(RuleType.entries) { type ->
            FilterChip(
              selected = selectedType == type,
              onClick = { selectedType = type },
              label = {
                Text(
                  when (type) {
                    RuleType.PREFIX -> stringResource(R.string.rule_type_prefix)
                    RuleType.EXACT -> stringResource(R.string.rule_type_exact)
                    RuleType.INTERNATIONAL -> stringResource(R.string.rule_type_international)
                  }
                )
              },
            )
          }
        }
        Text(stringResource(R.string.rule_action_label), style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(RuleAction.entries) { action ->
            FilterChip(
              selected = selectedAction == action,
              onClick = { selectedAction = action },
              label = {
                Text(
                  when (action) {
                    RuleAction.REJECT -> stringResource(R.string.rule_action_reject)
                    RuleAction.SCREEN_CAUTION -> stringResource(R.string.rule_action_caution)
                    RuleAction.ALLOW -> stringResource(R.string.rule_action_allow)
                  }
                )
              },
            )
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onConfirm(label, pattern, selectedType, selectedAction) },
        enabled = label.isNotBlank() && pattern.isNotBlank(),
        modifier = Modifier.testTag("rule_save_button"),
      ) {
        Text(stringResource(R.string.rule_save_btn))
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )
}

@Composable
private fun ConfigureVaultPinDialog(
  currentlyEnabled: Boolean,
  onDismiss: () -> Unit,
  onSave: (Boolean, String) -> Unit,
) {
  var pin by remember { mutableStateOf("") }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(stringResource(R.string.pin_dialog_title)) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.pin_dialog_desc), style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
          value = pin,
          onValueChange = { if (it.length <= 8) pin = it.filter(Char::isDigit) },
          label = { Text(stringResource(R.string.pin_dialog_input)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("configure_pin_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onSave(true, pin) },
        enabled = pin.length >= 4,
        modifier = Modifier.testTag("save_pin_button"),
      ) {
        Text(stringResource(R.string.pin_dialog_activate))
      }
    },
    dismissButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (currentlyEnabled) {
          OutlinedButton(onClick = { onSave(false, "") }) {
            Text(stringResource(R.string.action_disable))
          }
        }
        OutlinedButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
      }
    },
  )
}
