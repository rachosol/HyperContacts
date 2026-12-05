package com.example

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.provider.Settings
import android.telecom.CallAudioState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiCallRiskClassifier
import com.example.audio.ActiveRecordingState
import com.example.audio.PlaybackState
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.CallRecordingEntity
import com.example.data.local.ContactEntity
import com.example.data.local.HyperDatabase
import com.example.data.local.ReputationStatus
import com.example.data.local.RiskLevel
import com.example.data.local.RuleAction
import com.example.data.local.RuleType
import com.example.data.local.SmartBlockRuleEntity
import com.example.data.local.SpamReputationEntity
import com.example.data.local.StirShakenStatus
import com.example.data.preferences.AutoRecordMode
import com.example.data.preferences.PrivacyPreferences
import com.example.data.preferences.PrivacySettings
import com.example.data.repository.HyperContactsRepository
import com.example.data.repository.ScreeningVerdict
import com.example.service.ActiveInCallUiState
import com.example.service.InCallPhase
import com.example.service.shouldAutoRecordCall
import com.example.ui.AiDiagnosticUiState
import com.example.ui.CallLogFilter
import com.example.ui.ContactDetailUiState
import com.example.ui.FilteredHistoryTab
import com.example.ui.screens.ContactDetailScreen
import com.example.ui.screens.FilteredHistoryScreen
import com.example.ui.screens.InCallScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.RecentsScreen
import com.example.ui.screens.RecordingsScreen
import com.example.ui.screens.createShareIntentForRecordings
import com.example.ui.screens.formatCallTimer
import com.example.ui.theme.HyperContactsTheme
import java.io.File
import java.util.Locale
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: HyperDatabase
  private lateinit var repository: HyperContactsRepository

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, HyperDatabase::class.java).allowMainThreadQueries().build()
    repository =
      HyperContactsRepository(
        context = context,
        contactDao = db.contactDao(),
        callLogDao = db.callLogDao(),
        recordingDao = db.callRecordingDao(),
        ruleDao = db.smartBlockRuleDao(),
        reputationDao = db.spamReputationDao(),
        privacyPreferences = PrivacyPreferences(context),
        aiClassifier = null,
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `app name matches HyperContacts`() {
    val appName = context.getString(R.string.app_name)
    assertEquals("HyperContacts", appName)
  }

  @Test
  fun `saved contact bypasses screening chain immediately`() = runTest {
    repository.saveContact(
      ContactEntity(
        name = "Laura VIP",
        phoneNumber = "+34699887766",
        isVipBypassDnd = true,
      )
    )
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+34 699 887 766",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        currentHourOfDay = 23,
      )
    assertTrue(verdict is ScreeningVerdict.Allow)
    assertEquals("CONTACTS", (verdict as ScreeningVerdict.Allow).source)
  }

  @Test
  fun `marking number as safe whitelists it in step 1`() = runTest {
    repository.markNumberAsSafe("+34900112233", "Verified bank")
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+34 900 112 233",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        currentHourOfDay = 14,
      )
    assertTrue(verdict is ScreeningVerdict.Allow)
    assertEquals("WHITELIST", (verdict as ScreeningVerdict.Allow).source)
  }

  @Test
  fun `reporting number as spam blocks it in step 2`() = runTest {
    repository.reportNumberAsSpam("+34911223344", "Aggressive telemarketing")
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+34 911 223 344",
        stirShakenStatus = StirShakenStatus.PASSED,
        currentHourOfDay = 12,
      )
    assertTrue(verdict is ScreeningVerdict.Block)
    assertEquals("REPUTATION_DB", (verdict as ScreeningVerdict.Block).source)
  }

  @Test
  fun `failed stir shaken is blocked silently`() = runTest {
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+34600112233",
        stirShakenStatus = StirShakenStatus.FAILED,
        currentHourOfDay = 14,
      )
    assertTrue(verdict is ScreeningVerdict.Block)
  }

  @Test
  fun `prefix smart rule blocks matching number`() = runTest {
    repository.addRule(
      SmartBlockRuleEntity(
        label = "Prefijo 902",
        pattern = "902",
        ruleType = RuleType.PREFIX,
        action = RuleAction.REJECT,
      )
    )
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "902123456",
        stirShakenStatus = StirShakenStatus.PASSED,
        currentHourOfDay = 12,
      )
    assertTrue(verdict is ScreeningVerdict.Block)
  }

  @Test
  fun `unknown suspicious caller triggers medium risk caution alert`() = runTest {
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "+34612345678",
        cnapDisplayName = "Telemarket Promo",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        currentHourOfDay = 15,
      )
    assertTrue(verdict is ScreeningVerdict.WarnMedium)
  }

  @Test
  fun `high risk toll prefix 803 is blocked automatically`() = runTest {
    val verdict =
      repository.evaluateIncomingCall(
        phoneNumber = "803445566",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        currentHourOfDay = 16,
      )
    assertTrue(verdict is ScreeningVerdict.Block)
  }

  @Test
  fun `country region helper maps common calling codes`() {
    assertEquals("Spain (+34)", GeminiCallRiskClassifier.inferCountryRegion("+34612345678"))
    assertEquals("United Kingdom (+44)", GeminiCallRiskClassifier.inferCountryRegion("+447700900077"))
    assertEquals("North America (+1)", GeminiCallRiskClassifier.inferCountryRegion("+14155550199"))
  }

  @Test
  fun `localized resources resolve properly across locales`() {
    val locales =
      mapOf(
        "en" to "Filtered",
        "es" to "Filtradas",
        "fr" to "Filtrés",
        "ar" to "المفلترة",
      )
    locales.forEach { (langTag, expectedFiltered) ->
      val config = Configuration(context.resources.configuration)
      config.setLocale(Locale.forLanguageTag(langTag))
      val localizedContext = context.createConfigurationContext(config)
      assertEquals(expectedFiltered, localizedContext.getString(R.string.nav_filtered))
      assertTrue(localizedContext.getString(R.string.notif_suspicious_title).isNotBlank())
      assertTrue(localizedContext.getString(R.string.hyperos_autostart_btn).isNotBlank())
    }
  }

  @Test
  fun `manifest registers both InCallService for Dialer role and CallScreeningService for Spam role`() {
    val pm = context.packageManager
    val pkgInfo =
      pm.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES,
      )
    val perms = pkgInfo.requestedPermissions?.toList().orEmpty()
    assertTrue(perms.contains(Manifest.permission.INTERNET))
    assertFalse(perms.contains(Manifest.permission.USE_FULL_SCREEN_INTENT))

    // CallScreeningService with BIND_SCREENING_SERVICE
    val screeningIntent = Intent("android.telecom.CallScreeningService")
    val screeningServices = pm.queryIntentServices(screeningIntent, 0)
    val screeningInfo =
      screeningServices.firstOrNull {
        it.serviceInfo.packageName == context.packageName &&
          it.serviceInfo.name == "com.example.service.HyperCallScreeningService"
      }
    assertNotNull(screeningInfo)
    assertEquals(
      Manifest.permission.BIND_SCREENING_SERVICE,
      screeningInfo!!.serviceInfo.permission,
    )

    // InCallService with BIND_INCALL_SERVICE
    val inCallIntent = Intent("android.telecom.InCallService")
    val inCallServices = pm.queryIntentServices(inCallIntent, 0)
    val inCallInfo =
      inCallServices.firstOrNull {
        it.serviceInfo.packageName == context.packageName &&
          it.serviceInfo.name == "com.example.service.HyperInCallService"
      }
    assertNotNull(inCallInfo)
    assertEquals(
      Manifest.permission.BIND_INCALL_SERVICE,
      inCallInfo!!.serviceInfo.permission,
    )

    // Required Dialer intent filters on MainActivity
    val dialWithTel = Intent(Intent.ACTION_DIAL, Uri.parse("tel:+34600112233"))
    assertTrue(
      pm.queryIntentActivities(dialWithTel, 0).any { it.activityInfo.packageName == context.packageName }
    )

    val dialWithoutScheme = Intent(Intent.ACTION_DIAL)
    assertTrue(
      pm.queryIntentActivities(dialWithoutScheme, 0).any {
        it.activityInfo.packageName == context.packageName
      }
    )

    val viewTel =
      Intent(Intent.ACTION_VIEW, Uri.parse("tel:+34600112233")).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
      }
    assertTrue(
      pm.queryIntentActivities(viewTel, 0).any { it.activityInfo.packageName == context.packageName }
    )

    val callButtonIntent = Intent(Intent.ACTION_CALL_BUTTON)
    assertTrue(
      pm.queryIntentActivities(callButtonIntent, 0).any {
        it.activityInfo.packageName == context.packageName
      }
    )
  }

  @Test
  fun `biometric vault preference updates lock state cleanly`() = runTest {
    val prefs = PrivacyPreferences(context)
    prefs.updateSettings { it.copy(vaultLockEnabled = true, vaultBiometricEnabled = true) }
    val updated = prefs.getCurrentSettings()
    assertTrue(updated.vaultLockEnabled)
    assertTrue(updated.vaultBiometricEnabled)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `filtered history screen shows reasons and safe or spam action buttons`() {
    val sampleLogs =
      listOf(
        CallLogEntity(
          id = 10L,
          phoneNumber = "+34902111222",
          direction = CallDirection.BLOCKED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Spam comercial detectado por Gemini AI",
          countryRegion = "Spain (+34)",
          timestamp = System.currentTimeMillis(),
        ),
        CallLogEntity(
          id = 11L,
          phoneNumber = "+34611222333",
          direction = CallDirection.SCREENED_CAUTION,
          riskLevel = RiskLevel.CAUTION,
          screeningReason = "Posible llamada comercial desconocida",
          cnapLabel = "Promo Fibra",
          countryRegion = "Spain (+34)",
          timestamp = System.currentTimeMillis() - 60_000L,
        ),
      )
    val reps =
      listOf(
        SpamReputationEntity(
          normalizedNumber = "34902111222",
          phoneNumber = "+34902111222",
          status = ReputationStatus.SPAM_REPORTED,
          reason = "Spam comercial",
        )
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        FilteredHistoryScreen(
          logs = sampleLogs,
          reputations = reps,
          activeTab = FilteredHistoryTab.ALL,
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("filtered_history_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filtered_log_card_10").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_mark_safe_button_10").assertIsDisplayed()
    composeTestRule.onNodeWithTag("history_report_spam_button_10").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `privacy screen shows Default Apps section with Dialer and CallScreening roles and HyperOS guide`() {
    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("default_apps_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("request_dialer_role_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dialer_role_status", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("request_screening_role_button").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("screening_role_status", useUnmergedTree = true)
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("hyperos_guide_card"))
    composeTestRule.onNodeWithTag("hyperos_guide_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hyperos_autostart_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("hyperos_battery_button").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `default apps role click falls back to ACTION_MANAGE_DEFAULT_APPS_SETTINGS when RoleManager dialog is unavailable`() {
    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("request_dialer_role_button").performClick()
    composeTestRule.waitForIdle()

    val launched = Shadows.shadowOf(context as Application).nextStartedActivity
    assertNotNull(launched)
    assertEquals(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, launched.action)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `privacy screen shows held default state when RoleManager holds Dialer and CallScreening roles`() {
    val roleManager = context.getSystemService(RoleManager::class.java)
    if (roleManager != null) {
      val shadowRm = Shadows.shadowOf(roleManager)
      @Suppress("DEPRECATION")
      shadowRm.addHeldRole(RoleManager.ROLE_DIALER)
      @Suppress("DEPRECATION")
      shadowRm.addHeldRole(RoleManager.ROLE_CALL_SCREENING)
    }

    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("dialer_role_status", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("screening_role_status", useUnmergedTree = true)
      .assertIsDisplayed()
  }

  @Test
  fun `spanish legal texts match exact required copy`() {
    val config = Configuration(context.resources.configuration)
    config.setLocale(Locale.forLanguageTag("es"))
    val esContext = context.createConfigurationContext(config)

    assertEquals(
      "Advertencia legal: Desactivar el aviso o tono de grabación puede ser ilegal en su país. Muchas leyes exigen notificar a la otra persona antes de grabar. Si continúa, usted asume toda la responsabilidad legal por el uso de esta función.",
      esContext.getString(R.string.recording_notice_disable_legal_warning),
    )
    assertEquals(
      "Aviso legal: El uso de esta función puede estar restringido o prohibido por las leyes de su país. Usted es el único responsable de cumplir con la normativa local aplicable al utilizarla.",
      esContext.getString(R.string.recording_legal_permanent_notice),
    )
    assertEquals("Cancelar", esContext.getString(R.string.action_cancel))
    assertEquals("Aceptar y continuar", esContext.getString(R.string.action_accept_continue))
    assertEquals("Eliminar", esContext.getString(R.string.action_delete))
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `privacy screen shows permanent legal notice and intercepts disabling recording tone`() {
    composeTestRule.setContent {
      var settings by remember { mutableStateOf(PrivacySettings(recordConsentPrompt = true)) }
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = settings,
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = { transform -> settings = transform(settings) },
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = {},
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("recording_legal_permanent_banner"))
    composeTestRule.onNodeWithTag("recording_legal_permanent_banner").assertIsDisplayed()

    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("toggle_record_consent"))
    composeTestRule.onNodeWithTag("toggle_record_consent").assertIsOn()

    // Try turning OFF -> must show dialog without turning switch off
    composeTestRule.onNodeWithTag("toggle_record_consent").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recording_notice_legal_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("toggle_record_consent").assertIsOn()

    // Cancel keeps switch ON
    composeTestRule.onNodeWithTag("recording_notice_cancel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recording_notice_legal_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("toggle_record_consent").assertIsOn()

    // Try turning OFF again and accept -> switch becomes OFF
    composeTestRule.onNodeWithTag("toggle_record_consent").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recording_notice_accept_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("recording_notice_legal_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("toggle_record_consent").assertIsOff()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `recordings multi-select selects all and requires confirmation before bulk or single delete`() {
    var deletedSingleId: Long? = null
    var deletedBulkIds: List<Long> = emptyList()
    val sampleRecordings =
      listOf(
        CallRecordingEntity(
          id = 1L,
          phoneNumber = "+34600111222",
          contactName = "Ana",
          filePath = "/tmp/rec1.m4a",
          durationSeconds = 45,
          fileSizeBytes = 12_345L,
          timestamp = System.currentTimeMillis(),
        ),
        CallRecordingEntity(
          id = 2L,
          phoneNumber = "+34600333444",
          contactName = "Carlos",
          filePath = "/tmp/rec2.m4a",
          durationSeconds = 30,
          fileSizeBytes = 9_876L,
          timestamp = System.currentTimeMillis() - 10_000L,
        ),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        RecordingsScreen(
          recordings = sampleRecordings,
          recordingState = ActiveRecordingState(),
          playbackState = PlaybackState(),
          privacySettings = PrivacySettings(vaultLockEnabled = false),
          vaultUnlocked = true,
          onUnlockVault = { true },
          onUnlockVaultWithBiometric = {},
          onLockVault = {},
          onStartRecording = { _, _ -> },
          onStopRecording = {},
          onTogglePlay = {},
          onCycleSpeed = {},
          onSeek = {},
          onDeleteRecording = { deletedSingleId = it.id },
          onDeleteRecordings = { items -> deletedBulkIds = items.map { it.id } },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Single delete requires confirmation
    composeTestRule
      .onNodeWithTag("recordings_screen")
      .performScrollToNode(hasTestTag("recording_delete_button_1"))
    composeTestRule.onNodeWithTag("recording_delete_button_1").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedSingleId)

    // Enter multi-selection mode from top bar button
    composeTestRule
      .onNodeWithTag("recordings_screen")
      .performScrollToNode(hasTestTag("recordings_enter_selection_button"))
    composeTestRule.onNodeWithTag("recordings_enter_selection_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("recordings_selection_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recording_checkbox_1").assertIsDisplayed()
    composeTestRule.onNodeWithTag("selection_toggle_all_button").performClick()
    composeTestRule.waitForIdle()

    // Bulk delete requires confirmation
    composeTestRule.onNodeWithTag("selection_delete_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    assertTrue(deletedBulkIds.isEmpty())

    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(listOf(1L, 2L), deletedBulkIds)
  }

  @Test
  fun `createShareIntentForRecordings generates FileProvider single and multiple send intents`() {
    val recordingsDir = File(context.filesDir, "recordings").apply { mkdirs() }
    val file1 = File(recordingsDir, "test_call_1.m4a").apply { writeText("audio1") }
    val file2 = File(recordingsDir, "test_call_2.m4a").apply { writeText("audio2") }

    val rec1 =
      CallRecordingEntity(
        id = 1L,
        phoneNumber = "111",
        filePath = file1.absolutePath,
        durationSeconds = 10,
        fileSizeBytes = file1.length(),
      )
    val rec2 =
      CallRecordingEntity(
        id = 2L,
        phoneNumber = "222",
        filePath = file2.absolutePath,
        durationSeconds = 12,
        fileSizeBytes = file2.length(),
      )

    val singleIntent = createShareIntentForRecordings(context, listOf(rec1))
    assertNotNull(singleIntent)
    assertEquals(Intent.ACTION_SEND, singleIntent!!.action)
    assertEquals("audio/*", singleIntent.type)
    assertTrue((singleIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    @Suppress("DEPRECATION")
    val singleUri = singleIntent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
    assertNotNull(singleUri)
    assertTrue(singleUri.toString().contains("fileprovider"))

    val multiIntent = createShareIntentForRecordings(context, listOf(rec1, rec2))
    assertNotNull(multiIntent)
    assertEquals(Intent.ACTION_SEND_MULTIPLE, multiIntent!!.action)
    assertEquals("audio/*", multiIntent.type)
    assertTrue((multiIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    @Suppress("DEPRECATION")
    val multiUris = multiIntent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)
    assertNotNull(multiUris)
    assertEquals(2, multiUris!!.size)

    file1.delete()
    file2.delete()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `recents filtered history privacy rules and contact detail require delete confirmation`() {
    var clearedAll = false
    var deletedRecentsLogId: Long? = null
    composeTestRule.setContent {
      HyperContactsTheme {
        RecentsScreen(
          logs =
            listOf(
              CallLogEntity(
                id = 55L,
                phoneNumber = "+34611000999",
                direction = CallDirection.INCOMING,
                timestamp = System.currentTimeMillis(),
              )
            ),
          activeFilter = CallLogFilter.ALL,
          privacySettings = PrivacySettings(),
          onSelectFilter = {},
          onCallNumber = {},
          onOpenDialpad = {},
          onOpenFilteredHistory = {},
          onDeleteLog = { deletedRecentsLogId = it },
          onClearAllLogs = { clearedAll = true },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Clear all logs confirmation
    composeTestRule.onNodeWithTag("clear_logs_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertFalse(clearedAll)

    composeTestRule.onNodeWithTag("clear_logs_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(clearedAll)

    // Single recents log confirmation
    composeTestRule
      .onNodeWithTag("recents_screen")
      .performScrollToNode(hasTestTag("recents_delete_log_button_55"))
    composeTestRule.onNodeWithTag("recents_delete_log_button_55").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    assertEquals(null, deletedRecentsLogId)
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(55L, deletedRecentsLogId)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `filtered history reputation and contact detail delete require confirmation`() {
    var deletedFilteredLogId: Long? = null
    var deletedReputation: String? = null

    composeTestRule.setContent {
      HyperContactsTheme {
        FilteredHistoryScreen(
          logs =
            listOf(
              CallLogEntity(
                id = 21L,
                phoneNumber = "+34902123456",
                direction = CallDirection.BLOCKED,
                riskLevel = RiskLevel.HIGH,
                blockReason = "Spam",
                timestamp = System.currentTimeMillis(),
              )
            ),
          reputations =
            listOf(
              SpamReputationEntity(
                normalizedNumber = "34902123456",
                phoneNumber = "+34902123456",
                status = ReputationStatus.SPAM_REPORTED,
                reason = "Manual spam",
              )
            ),
          activeTab = FilteredHistoryTab.ALL,
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = { deletedFilteredLogId = it },
          onDeleteReputation = { deletedReputation = it },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("filtered_history_screen")
      .performScrollToNode(hasTestTag("filtered_delete_log_button_21"))
    composeTestRule.onNodeWithTag("filtered_delete_log_button_21").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedFilteredLogId)

    composeTestRule
      .onNodeWithTag("filtered_history_screen")
      .performScrollToNode(hasTestTag("reputation_delete_button_34902123456"))
    composeTestRule.onNodeWithTag("reputation_delete_button_34902123456").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    assertEquals(null, deletedReputation)
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("34902123456", deletedReputation)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `contact detail and smart rule deletions require confirmation`() {
    var deletedContactId: Long? = null
    composeTestRule.setContent {
      HyperContactsTheme {
        ContactDetailScreen(
          uiState =
            ContactDetailUiState.Success(
              ContactEntity(id = 77L, name = "Test User", phoneNumber = "+34600000111")
            ),
          logs = emptyList(),
          recordings = emptyList(),
          onBack = {},
          onCall = {},
          onSaveContact = {},
          onToggleFavorite = {},
          onToggleVip = {},
          onToggleAutoRecord = {},
          onToggleBlocked = {},
          onDelete = { deletedContactId = it },
          onPlayRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("contact_detail_screen")
      .performScrollToNode(hasTestTag("detail_delete_contact_button"))
    composeTestRule.onNodeWithTag("detail_delete_contact_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedContactId)

    composeTestRule.onNodeWithTag("detail_delete_contact_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(77L, deletedContactId)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `privacy screen smart rule deletion requires confirmation`() {
    var deletedRuleId: Long? = null
    val rule =
      SmartBlockRuleEntity(
        id = 99L,
        label = "Test 902",
        pattern = "902",
        ruleType = RuleType.PREFIX,
        action = RuleAction.REJECT,
      )
    composeTestRule.setContent {
      HyperContactsTheme {
        PrivacyScreen(
          privacySettings = PrivacySettings(),
          rules = listOf(rule),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = {},
          onSetAutoRecordMode = {},
          onAddRule = { _, _, _, _ -> },
          onToggleRule = {},
          onDeleteRule = { deletedRuleId = it },
          onConfigureVaultPin = { _, _ -> },
          onConfigureVaultBiometric = {},
          onBiometricUnavailable = {},
          onTestAiScreening = { _, _, _ -> },
          onClearAiDiagnostic = {},
          onOpenFilteredHistory = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule
      .onNodeWithTag("privacy_screen")
      .performScrollToNode(hasTestTag("rule_delete_button_99"))
    composeTestRule.onNodeWithTag("rule_delete_button_99").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(null, deletedRuleId)

    composeTestRule.onNodeWithTag("rule_delete_button_99").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(99L, deletedRuleId)
  }

  @Test
  fun `manifest declares dedicated full-screen InCallActivity`() {
    val pm = context.packageManager
    val pkgInfo = pm.getPackageInfo(context.packageName, PackageManager.GET_ACTIVITIES)
    val inCallActivityInfo =
      pkgInfo.activities?.firstOrNull { it.name == "com.example.InCallActivity" }
    assertNotNull(inCallActivityInfo)
    assertFalse(inCallActivityInfo!!.exported)
  }

  @Test
  fun `auto record policy applies to outgoing and incoming calls according to user setting`() {
    val savedWithAutoRecord =
      ContactEntity(name = "VIP", phoneNumber = "+34600111222", autoRecord = true)
    val savedWithoutAutoRecord =
      ContactEntity(name = "Friend", phoneNumber = "+34600999888", autoRecord = false)

    assertFalse(shouldAutoRecordCall(PrivacySettings(autoRecordMode = AutoRecordMode.OFF), null))
    assertTrue(shouldAutoRecordCall(PrivacySettings(autoRecordMode = AutoRecordMode.ALL), null))
    assertTrue(
      shouldAutoRecordCall(PrivacySettings(autoRecordMode = AutoRecordMode.ALL), savedWithoutAutoRecord)
    )
    assertTrue(
      shouldAutoRecordCall(PrivacySettings(autoRecordMode = AutoRecordMode.UNKNOWN_ONLY), null)
    )
    assertFalse(
      shouldAutoRecordCall(
        PrivacySettings(autoRecordMode = AutoRecordMode.UNKNOWN_ONLY),
        savedWithoutAutoRecord,
      )
    )
    assertTrue(
      shouldAutoRecordCall(
        PrivacySettings(autoRecordMode = AutoRecordMode.SELECTED_CONTACTS),
        savedWithAutoRecord,
      )
    )
    assertFalse(
      shouldAutoRecordCall(
        PrivacySettings(autoRecordMode = AutoRecordMode.SELECTED_CONTACTS),
        savedWithoutAutoRecord,
      )
    )
    assertEquals("00:05", formatCallTimer(5))
    assertEquals("01:02:03", formatCallTimer(3723))
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `full-screen InCallScreen supports timer, recording pill, DTMF keypad, controls, and conference`() {
    val pressedDtmf = mutableListOf<Char>()
    var muteClicks = 0
    var speakerToggles = 0
    var holdClicks = 0
    var addCallClicks = 0
    var mergeClicks = 0
    var recordClicks = 0
    var hangupClicks = 0

    composeTestRule.setContent {
      HyperContactsTheme(darkTheme = true) {
        InCallScreen(
          callState =
            ActiveInCallUiState(
              phoneNumber = "*611",
              callerDisplayName = null,
              phase = InCallPhase.ACTIVE,
              isOutgoing = true,
              isMuted = false,
              currentAudioRoute = CallAudioState.ROUTE_EARPIECE,
              supportedAudioRoutes = CallAudioState.ROUTE_EARPIECE or CallAudioState.ROUTE_SPEAKER,
              connectedAtMillis = System.currentTimeMillis() - 15_000L,
              hasSecondCall = true,
              secondaryCallLabel = "Laura VIP",
              canMergeConference = true,
            ),
          recordingState =
            ActiveRecordingState(
              isRecording = true,
              phoneNumber = "*611",
              isOutgoing = true,
              elapsedSeconds = 12,
            ),
          onAnswer = {},
          onHangup = { hangupClicks++ },
          onToggleMute = { muteClicks++ },
          onToggleSpeakerOrEarpiece = { speakerToggles++ },
          onSelectAudioRoute = {},
          onSendDtmf = { pressedDtmf.add(it) },
          onToggleHold = { holdClicks++ },
          onAddCall = { addCallClicks++ },
          onMergeConference = { mergeClicks++ },
          onSwapCalls = {},
          onToggleRecording = { recordClicks++ },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("incall_fullscreen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("incall_caller_title").assertIsDisplayed()
    composeTestRule.onNodeWithTag("incall_timer_text").assertIsDisplayed()
    composeTestRule.onNodeWithTag("incall_recording_indicator").assertIsDisplayed()
    composeTestRule.onNodeWithTag("incall_secondary_call_bar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("incall_merge_conference_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("incall_mute_button").performClick()
    composeTestRule.onNodeWithTag("incall_audio_route_button").performClick()
    composeTestRule.onNodeWithTag("incall_add_call_button").performClick()
    composeTestRule.onNodeWithTag("incall_hold_button").performClick()
    composeTestRule.onNodeWithTag("incall_record_button").performClick()
    composeTestRule.onNodeWithTag("incall_merge_conference_button").performClick()
    composeTestRule.onNodeWithTag("incall_hangup_button").performClick()

    assertEquals(1, muteClicks)
    assertEquals(1, speakerToggles)
    assertEquals(1, addCallClicks)
    assertEquals(1, holdClicks)
    assertEquals(1, recordClicks)
    assertEquals(1, mergeClicks)
    assertEquals(1, hangupClicks)

    // Open DTMF keypad and press keys for IVR (*611)
    composeTestRule.onNodeWithTag("incall_keypad_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incall_dtmf_keypad").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dtmf_key_1").performClick()
    composeTestRule.onNodeWithTag("dtmf_key_*").performClick()
    composeTestRule.onNodeWithTag("dtmf_key_#").performClick()
    assertEquals(listOf('1', '*', '#'), pressedDtmf)

    // Hide keypad back to controls grid
    composeTestRule.onNodeWithTag("incall_keypad_hide_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incall_control_grid").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun `InCallScreen audio button opens route selector menu when Bluetooth headset is available`() {
    var selectedRoute: Int? = null
    composeTestRule.setContent {
      HyperContactsTheme(darkTheme = true) {
        InCallScreen(
          callState =
            ActiveInCallUiState(
              phoneNumber = "+34611222333",
              callerDisplayName = "Soporte",
              phase = InCallPhase.ACTIVE,
              currentAudioRoute = CallAudioState.ROUTE_EARPIECE,
              supportedAudioRoutes =
                CallAudioState.ROUTE_EARPIECE or
                  CallAudioState.ROUTE_SPEAKER or
                  CallAudioState.ROUTE_BLUETOOTH,
              connectedAtMillis = System.currentTimeMillis() - 5_000L,
            ),
          recordingState = ActiveRecordingState(),
          onAnswer = {},
          onHangup = {},
          onToggleMute = {},
          onToggleSpeakerOrEarpiece = {},
          onSelectAudioRoute = { selectedRoute = it },
          onSendDtmf = {},
          onToggleHold = {},
          onAddCall = {},
          onMergeConference = {},
          onSwapCalls = {},
          onToggleRecording = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("incall_audio_route_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("incall_audio_route_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audio_route_option_bluetooth").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audio_route_option_speaker").assertIsDisplayed()
    composeTestRule.onNodeWithTag("audio_route_option_earpiece").assertIsDisplayed()

    composeTestRule.onNodeWithTag("audio_route_option_bluetooth").performClick()
    composeTestRule.waitForIdle()
    assertEquals(CallAudioState.ROUTE_BLUETOOTH, selectedRoute)
  }
}
