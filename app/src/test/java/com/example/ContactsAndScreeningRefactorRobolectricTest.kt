package com.example

import android.Manifest
import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.telecom.CallScreeningService
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiCallRiskClassifier
import com.example.ai.IncomingCallMetadata
import com.example.ai.NoGeminiApiKeyException
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.HyperDatabase
import com.example.data.local.RiskLevel
import com.example.data.local.RuleAction
import com.example.data.local.RuleType
import com.example.data.local.SmartBlockRuleEntity
import com.example.data.local.StirShakenStatus
import com.example.data.preferences.PrivacyPreferences
import com.example.data.preferences.PrivacySettings
import com.example.data.repository.ContactSourceAccount
import com.example.data.repository.ContactSourceCategory
import com.example.data.repository.HyperContactsRepository
import com.example.data.repository.ScreeningSimulationResult
import com.example.data.repository.ScreeningStepOutcome
import com.example.data.repository.ScreeningTraceStep
import com.example.data.repository.ScreeningVerdict
import com.example.data.repository.groupFilteredHistoryLogs
import com.example.service.HyperCallScreeningService
import com.example.ui.AiDiagnosticUiState
import com.example.ui.FilteredHistoryTab
import com.example.ui.components.AiDiagnosticTestDialog
import com.example.ui.filterScreenedCallLogs
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.FilteredHistoryScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.theme.HyperContactsTheme
import kotlinx.coroutines.flow.first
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
import org.robolectric.shadows.ShadowContentResolver

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ContactsAndScreeningRefactorRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  private lateinit var context: Context
  private lateinit var db: HyperDatabase
  private lateinit var repository: HyperContactsRepository

  @Before
  fun setUp() {
    context = ApplicationProvider.getApplicationContext()
    db =
      Room.inMemoryDatabaseBuilder(context, HyperDatabase::class.java)
        .allowMainThreadQueries()
        .build()
    repository =
      HyperContactsRepository(
        context = context,
        contactDao = db.contactDao(),
        callLogDao = db.callLogDao(),
        recordingDao = db.callRecordingDao(),
        ruleDao = db.smartBlockRuleDao(),
        reputationDao = db.spamReputationDao(),
        privacyPreferences = PrivacyPreferences(context),
      )
  }

  @After
  fun tearDown() {
    db.close()
  }

  private class FakeContactsProvider : ContentProvider() {
    data class RawRow(
      val rawId: Long,
      val contactId: Long,
      val accountName: String?,
      val accountType: String?,
    )

    data class PhoneRow(
      val contactId: Long,
      val displayName: String,
      val number: String,
      val starred: Int = 0,
    )

    val rawRows = mutableListOf<RawRow>()
    val phoneRows = mutableListOf<PhoneRow>()
    val deletedUris = mutableListOf<Pair<Uri, String?>>()

    override fun onCreate(): Boolean = true

    override fun query(
      uri: Uri,
      projection: Array<out String>?,
      selection: String?,
      selectionArgs: Array<out String>?,
      sortOrder: String?,
    ): Cursor {
      val uriStr = uri.toString()
      return when {
        uriStr.startsWith(ContactsContract.RawContacts.CONTENT_URI.toString()) -> {
          val cols =
            arrayOf(
              ContactsContract.RawContacts.CONTACT_ID,
              ContactsContract.RawContacts.ACCOUNT_NAME,
              ContactsContract.RawContacts.ACCOUNT_TYPE,
            )
          MatrixCursor(cols).apply {
            rawRows.forEach { row ->
              addRow(arrayOf<Any?>(row.contactId, row.accountName, row.accountType))
            }
          }
        }
        uriStr.startsWith(ContactsContract.CommonDataKinds.Phone.CONTENT_URI.toString()) -> {
          val cols =
            arrayOf(
              ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
              ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
              ContactsContract.CommonDataKinds.Phone.NUMBER,
              ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
              ContactsContract.CommonDataKinds.Phone.STARRED,
            )
          MatrixCursor(cols).apply {
            phoneRows.forEach { row ->
              addRow(arrayOf<Any?>(row.contactId, row.displayName, row.number, null, row.starred))
            }
          }
        }
        else -> MatrixCursor(arrayOf("_id"))
      }
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int {
      deletedUris += uri to selection
      if (uri.toString().startsWith(ContactsContract.RawContacts.CONTENT_URI.toString())) {
        val targetId = selectionArgs?.firstOrNull()?.toLongOrNull()
        if (targetId != null) {
          val removedRaw = rawRows.removeAll { it.contactId == targetId }
          phoneRows.removeAll { it.contactId == targetId }
          return if (removedRaw) 1 else 0
        }
      }
      return 0
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun update(
      uri: Uri,
      values: ContentValues?,
      selection: String?,
      selectionArgs: Array<out String>?,
    ): Int = 0
  }

  @Test
  fun deleteContactPerformsBidirectionalSystemAndRoomDeleteWhenWriteContactsGranted() = runTest {
    val provider = FakeContactsProvider()
    provider.rawRows += FakeContactsProvider.RawRow(1L, 501L, "user@example.com", "com.google")
    provider.phoneRows += FakeContactsProvider.PhoneRow(501L, "Elena Ruiz", "+34600112233")
    ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, provider)
    Shadows.shadowOf(context.applicationContext as Application)
      .grantPermissions(Manifest.permission.READ_CONTACTS, Manifest.permission.WRITE_CONTACTS)

    val id =
      db.contactDao()
        .insertContact(
          ContactEntity(
            systemContactId = 501L,
            name = "Elena Ruiz",
            phoneNumber = "+34600112233",
            accountName = "user@example.com",
            accountType = "com.google",
          )
        )

    val result = repository.deleteContact(id)

    assertTrue(result.deletedLocal)
    assertTrue(result.deletedFromSystem)
    assertEquals(0, db.contactDao().observeAllContacts().first().size)
    assertTrue(provider.rawRows.isEmpty())
    assertTrue(
      provider.deletedUris.any { (uri, _) ->
        uri.toString().startsWith(ContactsContract.RawContacts.CONTENT_URI.toString())
      }
    )

    // Re-syncing must NOT bring back the deleted contact
    val resynced = repository.syncDeviceContacts()
    assertEquals(0, resynced)
    assertTrue(db.contactDao().observeAllContacts().first().isEmpty())
  }

  @Test
  fun queryDeviceContactSourcesAndSelectiveSyncRespectsChosenAccounts() = runTest {
    val provider = FakeContactsProvider()
    provider.rawRows += FakeContactsProvider.RawRow(1L, 101L, "work@example.com", "com.google")
    provider.rawRows += FakeContactsProvider.RawRow(2L, 102L, "SIM", "com.android.sim")
    provider.rawRows += FakeContactsProvider.RawRow(3L, 103L, "WhatsApp", "com.whatsapp")
    provider.phoneRows += FakeContactsProvider.PhoneRow(101L, "Ana Google", "+34611111111")
    provider.phoneRows += FakeContactsProvider.PhoneRow(102L, "Luis SIM", "+34622222222")
    provider.phoneRows += FakeContactsProvider.PhoneRow(103L, "Marta WA", "+34633333333")
    ShadowContentResolver.registerProviderInternal(ContactsContract.AUTHORITY, provider)
    Shadows.shadowOf(context.applicationContext as Application)
      .grantPermissions(Manifest.permission.READ_CONTACTS)

    val sources = repository.queryDeviceContactSources()
    assertTrue(sources.any { it.category == ContactSourceCategory.GOOGLE && it.contactCount == 1 })
    assertTrue(sources.any { it.category == ContactSourceCategory.SIM && it.contactCount == 1 })
    assertTrue(sources.any { it.category == ContactSourceCategory.WHATSAPP && it.contactCount == 1 })

    val googleKey = ContactSourceAccount.keyFor("com.google", "work@example.com")
    val importedCount = repository.syncDeviceContacts(selectedAccountKeys = setOf(googleKey))

    assertEquals(1, importedCount)
    val contacts = db.contactDao().observeAllContacts().first()
    assertEquals(1, contacts.size)
    assertEquals("Ana Google", contacts.first().name)
    assertEquals("com.google", contacts.first().accountType)
    assertEquals("work@example.com", contacts.first().accountName)
  }

  @Test
  fun handleIncomingCallScreeningPersistsBlockedLogStrictlyBeforeRespondToCall() = runTest {
    val prefs = PrivacyPreferences(context)
    prefs.updateSettings {
      it.copy(
        aiScreeningEnabled = false,
        blockHiddenNumbers = true,
        blockFailedStirShaken = true,
        blockInternationalUnknown = true,
      )
    }

    db.spamReputationDao()
      .upsert(
        com.example.data.local.SpamReputationEntity(
          normalizedNumber = HyperContactsRepository.normalizePhone("+34902000111"),
          phoneNumber = "+34902000111",
          status = com.example.data.local.ReputationStatus.SPAM_REPORTED,
          reason = "Lista negra prueba",
        )
      )
    db.smartBlockRuleDao()
      .insertRule(
        SmartBlockRuleEntity(
          label = "Prefijo 807",
          pattern = "807",
          ruleType = RuleType.PREFIX,
          action = RuleAction.REJECT,
          isEnabled = true,
        )
      )

    data class BlockCase(
      val number: String,
      val stir: StirShakenStatus,
      val expectedSource: String,
    )

    val cases =
      listOf(
        BlockCase("+34902000111", StirShakenStatus.NOT_VERIFIED, "REPUTATION_DB"),
        BlockCase("Private", StirShakenStatus.NOT_VERIFIED, "HIDDEN_SHIELD"),
        BlockCase("+34699000111", StirShakenStatus.FAILED, "STIR_SHAKEN"),
        BlockCase("+34807123456", StirShakenStatus.NOT_VERIFIED, "RULE_BLOCK"),
        BlockCase("+442079460958", StirShakenStatus.NOT_VERIFIED, "INTERNATIONAL_SHIELD"),
      )

    for (testCase in cases) {
      val logsBefore = db.callLogDao().observeAllLogs().first().size
      var logCountAtRespondTime = -1
      var capturedResponse: CallScreeningService.CallResponse? = null

      HyperCallScreeningService.handleIncomingCallScreening(
        repository = repository,
        rawNumber = testCase.number,
        stirStatus = testCase.stir,
        cnapDisplay = null,
        fallbackAllowReason = "OK",
        onPostSuspiciousAlert = {},
        onRespond = { response ->
          capturedResponse = response
          // Synchronous check inside onRespond proves DB write ALREADY completed!
          logCountAtRespondTime =
            kotlinx.coroutines.runBlocking { db.callLogDao().observeAllLogs().first().size }
        },
      )

      assertNotNull("Expected CallResponse for ${testCase.expectedSource}", capturedResponse)
      val response = capturedResponse!!
      assertTrue(
        "Expected rejectCall=true for ${testCase.expectedSource}",
        response.rejectCall,
      )
      assertTrue(
        "Expected disallowCall=true for ${testCase.expectedSource}",
        response.disallowCall,
      )
      assertEquals(
        "Log MUST be persisted to Room BEFORE respondToCall() for ${testCase.expectedSource}",
        logsBefore + 1,
        logCountAtRespondTime,
      )

      val latestLog = db.callLogDao().observeAllLogs().first().first()
      assertEquals(CallDirection.BLOCKED, latestLog.direction)
      assertEquals(testCase.expectedSource, latestLog.classificationSource)
      assertFalse(latestLog.blockReason.isNullOrBlank())
    }
  }

  @Test
  fun simulateIncomingCallEvaluationTracesStepsAndDoesNotAutoSaveUntilRequested() = runTest {
    val prefs = PrivacyPreferences(context)
    prefs.updateSettings {
      it.copy(
        aiScreeningEnabled = false,
        blockHiddenNumbers = true,
        blockFailedStirShaken = true,
        blockInternationalUnknown = true,
      )
    }

    val intlSim =
      repository.simulateIncomingCallEvaluation(
        phoneNumber = "+442079460958",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "London Promo",
      )
    assertTrue(intlSim.verdict is ScreeningVerdict.Block)
    assertEquals("INTERNATIONAL_SHIELD", (intlSim.verdict as ScreeningVerdict.Block).source)
    assertTrue(
      intlSim.steps.any {
        it.stageKey == "INTERNATIONAL_SHIELD" && it.outcome == ScreeningStepOutcome.MATCHED_BLOCK
      }
    )

    val spoofSim =
      repository.simulateIncomingCallEvaluation(
        phoneNumber = "+34612345678",
        stirShakenStatus = StirShakenStatus.FAILED,
        cnapDisplayName = "Bank Alert",
      )
    assertTrue(spoofSim.verdict is ScreeningVerdict.Block)
    assertEquals("STIR_SHAKEN", (spoofSim.verdict as ScreeningVerdict.Block).source)

    // Simulation must NOT pollute call_logs until user explicitly saves
    assertTrue(db.callLogDao().observeAllLogs().first().isEmpty())

    repository.persistScreeningVerdict(
      phoneNumber = intlSim.phoneNumber,
      stirShakenStatus = intlSim.stirShakenStatus,
      verdict = intlSim.verdict,
      timestamp = intlSim.timestamp,
    )

    val savedLogs = db.callLogDao().observeAllLogs().first()
    assertEquals(1, savedLogs.size)
    assertEquals(CallDirection.BLOCKED, savedLogs.first().direction)
    assertEquals("INTERNATIONAL_SHIELD", savedLogs.first().classificationSource)
  }

  @Test
  fun groupFilteredHistoryLogsCollapsesSameNumberAndOrdersDescendingByLatestAttempt() {
    val logs =
      listOf(
        CallLogEntity(
          id = 1L,
          phoneNumber = "+34 902 111 222",
          direction = CallDirection.BLOCKED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Lista negra",
          classificationSource = "BLACKLIST",
          timestamp = 1_000L,
        ),
        CallLogEntity(
          id = 2L,
          phoneNumber = "+34902111222",
          direction = CallDirection.BLOCKED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Regla 902",
          classificationSource = "CUSTOM_RULE",
          timestamp = 5_000L,
        ),
        CallLogEntity(
          id = 3L,
          phoneNumber = "+442079460958",
          direction = CallDirection.SCREENED_CAUTION,
          riskLevel = RiskLevel.CAUTION,
          blockReason = "Internacional",
          classificationSource = "GEMINI_AI",
          timestamp = 3_000L,
        ),
        CallLogEntity(
          id = 4L,
          phoneNumber = "+34600111222",
          direction = CallDirection.SCREENED_ALLOWED,
          riskLevel = RiskLevel.SAFE,
          blockReason = "Contacto en agenda",
          classificationSource = "WHITELIST_CONTACTS",
          timestamp = 9_000L,
        ),
      )

    // Default ALERTS tab excludes normal allowed agenda calls
    val alertLogs = filterScreenedCallLogs(logs, FilteredHistoryTab.ALERTS)
    assertEquals(3, alertLogs.size)
    assertTrue(alertLogs.none { it.direction == CallDirection.SCREENED_ALLOWED })

    val grouped = groupFilteredHistoryLogs(alertLogs)
    assertEquals(2, grouped.size)
    // First group MUST be +34902111222 because MAX(timestamp) = 5_000L > 3_000L
    assertEquals("34902111222", grouped[0].groupKey)
    assertEquals(2, grouped[0].attemptCount)
    assertEquals(5_000L, grouped[0].latestTimestamp)
    assertEquals(listOf(2L, 1L), grouped[0].events.map { it.id })

    assertEquals("442079460958", grouped[1].groupKey)
    assertEquals(1, grouped[1].attemptCount)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun filteredHistoryScreenDisplaysGroupedCardWithAttemptBadgeAndOpensChronologicalBottomSheet() {
    val logs =
      listOf(
        CallLogEntity(
          id = 101L,
          phoneNumber = "+34 902 555 888",
          direction = CallDirection.BLOCKED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Bloqueo por regla 902",
          classificationSource = "CUSTOM_RULE",
          timestamp = 1_710_000_000_000L,
        ),
        CallLogEntity(
          id = 102L,
          phoneNumber = "+34902555888",
          direction = CallDirection.BLOCKED,
          riskLevel = RiskLevel.HIGH,
          blockReason = "Bloqueo por lista negra",
          classificationSource = "BLACKLIST",
          timestamp = 1_710_003_600_000L,
        ),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        FilteredHistoryScreen(
          logs = logs,
          reputations = emptyList(),
          activeTab = FilteredHistoryTab.ALERTS,
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    // Collapsed into single card keyed by latest event (id = 102) with attempts badge
    composeTestRule.onNodeWithTag("filtered_log_card_102").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("filtered_attempts_badge_34902555888", useUnmergedTree = true)
      .assertIsDisplayed()

    // Tapping opens the chronological BottomSheet with both events
    composeTestRule.onNodeWithTag("filtered_log_card_102").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("filtered_history_detail_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filtered_timeline_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("timeline_event_102").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("filtered_timeline_list")
      .performScrollToNode(androidx.compose.ui.test.hasTestTag("timeline_event_101"))
    composeTestRule.onNodeWithTag("timeline_event_101").assertIsDisplayed()
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun aiDiagnosticTestDialogDisplaysTraceVerdictAndTriggersSaveToHistory() {
    var saveClicked = false
    val simResult =
      ScreeningSimulationResult(
        phoneNumber = "+442079460958",
        cnapDisplayName = "Promo UK",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        countryRegion = "United Kingdom (+44)",
        steps =
          listOf(
            ScreeningTraceStep(
              stageKey = "WHITELIST_CONTACTS",
              title = "Agenda & Whitelist",
              detail = "No match",
              outcome = ScreeningStepOutcome.PASSED,
            ),
            ScreeningTraceStep(
              stageKey = "INTERNATIONAL_SHIELD",
              title = "International unknown filter",
              detail = "Unknown international caller blocked",
              outcome = ScreeningStepOutcome.MATCHED_BLOCK,
            ),
          ),
        geminiSummary = null,
        verdict =
          ScreeningVerdict.Block(
            reason = "Unknown international caller blocked",
            source = "INTERNATIONAL_SHIELD",
          ),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        AiDiagnosticTestDialog(
          diagnosticState = AiDiagnosticUiState.Success(result = simResult, savedToHistory = false),
          onDismiss = {},
          onRunEvaluation = { _, _, _ -> },
          onSaveToHistory = { saveClicked = true },
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("ai_simulator_dialog").assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("sim_preset_intl")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("sim_result_banner")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("sim_step_INTERNATIONAL_SHIELD")
      .performScrollTo()
      .assertIsDisplayed()
    composeTestRule
      .onNodeWithTag("sim_save_history_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()

    assertTrue(saveClicked)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun contactsScreenShowsSourceSelectorButtonAndOpensAccountsSheet() {
    val sources =
      listOf(
        ContactSourceAccount(
          accountKey = ContactSourceAccount.keyFor("com.google", "alice@example.com"),
          accountName = "alice@example.com",
          accountType = "com.google",
          category = ContactSourceCategory.GOOGLE,
          contactCount = 12,
        ),
        ContactSourceAccount(
          accountKey = ContactSourceAccount.LOCAL_ACCOUNT_KEY,
          accountName = null,
          accountType = null,
          category = ContactSourceCategory.PHONE_LOCAL,
          contactCount = 3,
        ),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        ContactsScreen(
          contacts =
            listOf(
              ContactEntity(
                id = 1L,
                name = "Alice",
                phoneNumber = "+34600123456",
                accountName = "alice@example.com",
                accountType = "com.google",
              )
            ),
          searchQuery = "",
          onSearchQueryChange = {},
          onSyncDeviceContacts = {},
          onSelectContact = {},
          onCallContact = {},
          onSaveContact = {},
          contactSources = sources,
          activeSourceKey = null,
          selectedSyncAccountKeys = emptySet(),
          onSelectSourceFilter = {},
          onApplySyncAccounts = {},
          onOpenSourcesSheet = {},
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contacts_sources_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("contact_sources_sheet").assertIsDisplayed()
    composeTestRule
      .onAllNodesWithText("alice@example.com", substring = true)
      .onFirst()
      .assertIsDisplayed()
  }

  @Test
  fun offlineSimulatorRunsLocalHeuristicWhenNoApiKeyConfiguredAndMarksGeminiSkipped() = runTest {
    val prefs = PrivacyPreferences(context)
    prefs.updateSettings {
      it.copy(
        aiScreeningEnabled = true,
        warnMediumRisk = true,
        geminiApiKey = "",
      )
    }
    val classifier = GeminiCallRiskClassifier(context)
    val repoWithAi =
      HyperContactsRepository(
        context = context,
        contactDao = db.contactDao(),
        callLogDao = db.callLogDao(),
        recordingDao = db.callRecordingDao(),
        ruleDao = db.smartBlockRuleDao(),
        reputationDao = db.spamReputationDao(),
        privacyPreferences = prefs,
        aiClassifier = classifier,
      )

    val metadata =
      IncomingCallMetadata(
        phoneNumber = "+34902104820",
        countryRegion = "Spain (+34)",
        hourOfDay = 12,
        recentCallCount24h = 0,
        cnapDisplayName = "Ofertas Fibra Telecom",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
      )
    assertEquals(null, classifier.classifyForCallScreening(metadata, customApiKey = ""))
    val diag = classifier.evaluateForDiagnostics(metadata, customApiKey = "")
    assertTrue(diag.exceptionOrNull() is NoGeminiApiKeyException)

    val sim =
      repoWithAi.simulateIncomingCallEvaluation(
        phoneNumber = "+34 902 104 820",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        cnapDisplayName = "Ofertas Fibra Telecom",
      )
    assertTrue(sim.verdict is ScreeningVerdict.WarnMedium)
    val geminiStep = sim.steps.firstOrNull { it.stageKey == "GEMINI_AI" }
    assertNotNull(geminiStep)
    assertEquals(ScreeningStepOutcome.SKIPPED, geminiStep!!.outcome)
    assertTrue(
      sim.steps.any {
        it.stageKey == "LOCAL_HEURISTIC" && it.outcome == ScreeningStepOutcome.MATCHED_CAUTION
      }
    )

    // Saving with forceScreenedDirection ensures every simulated verdict appears in Filtered History
    repoWithAi.persistScreeningVerdict(
      phoneNumber = sim.phoneNumber,
      stirShakenStatus = sim.stirShakenStatus,
      verdict = sim.verdict,
      timestamp = sim.timestamp,
      forceScreenedDirection = true,
    )
    val stored = db.callLogDao().observeAllLogs().first()
    assertEquals(1, stored.size)
    assertEquals(CallDirection.SCREENED_CAUTION, stored.first().direction)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun simulatorDialogStaysOpenOnEvaluateAndResetsOnTryAnotherUntilExplicitClose() {
    var dismissCount = 0
    var evaluateCount = 0
    var resetCount = 0
    val simResult =
      ScreeningSimulationResult(
        phoneNumber = "+34 902 104 820",
        cnapDisplayName = "Ofertas Fibra Telecom",
        stirShakenStatus = StirShakenStatus.NOT_VERIFIED,
        countryRegion = "Spain (+34)",
        steps =
          listOf(
            ScreeningTraceStep(
              stageKey = "GEMINI_AI",
              title = "Gemini AI",
              detail = "Offline local rule engine",
              outcome = ScreeningStepOutcome.SKIPPED,
            ),
            ScreeningTraceStep(
              stageKey = "LOCAL_HEURISTIC",
              title = "Local heuristic",
              detail = "Suspicious commercial prefix 902",
              outcome = ScreeningStepOutcome.MATCHED_CAUTION,
            ),
          ),
        geminiSummary = null,
        verdict =
          ScreeningVerdict.WarnMedium(
            reason = "Suspicious commercial prefix 902",
            source = "LOCAL_HEURISTIC",
          ),
      )

    composeTestRule.setContent {
      HyperContactsTheme {
        AiDiagnosticTestDialog(
          diagnosticState = AiDiagnosticUiState.Success(result = simResult, savedToHistory = true),
          onDismiss = { dismissCount++ },
          onRunEvaluation = { _, _, _ -> evaluateCount++ },
          onResetDiagnostic = { resetCount++ },
        )
      }
    }
    composeTestRule.waitForIdle()

    // Clicking Evaluate must NOT dismiss the dialog
    composeTestRule.onNodeWithTag("ai_test_run_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, evaluateCount)
    assertEquals(0, dismissCount)
    composeTestRule.onNodeWithTag("ai_simulator_dialog").assertIsDisplayed()

    // Try another number resets state without closing
    composeTestRule
      .onNodeWithTag("sim_try_another_button")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, resetCount)
    assertEquals(0, dismissCount)

    // Only explicit Close invokes onDismiss
    composeTestRule.onNodeWithTag("ai_test_close_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(1, dismissCount)
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun filteredHistoryScreenPreservesReactiveGlobalCountersAcrossTabs() {
    composeTestRule.setContent {
      HyperContactsTheme {
        FilteredHistoryScreen(
          logs = emptyList(),
          reputations = emptyList(),
          activeTab = FilteredHistoryTab.SAFE,
          onSelectTab = {},
          onMarkSafe = {},
          onReportSpam = {},
          onDeleteLog = {},
          totalBlockedCount = 4,
          totalCautionCount = 2,
        )
      }
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("filtered_stat_blocked_value").assertTextEquals("4")
    composeTestRule.onNodeWithTag("filtered_stat_caution_value").assertTextEquals("2")
  }

  @Test
  @Config(qualifiers = "w411dp-h915dp")
  fun privacyScreenRendersOptionalGeminiApiKeyPanelAndSavesOrClearsKey() {
    var settingsState = PrivacySettings(geminiApiKey = "")

    composeTestRule.setContent {
      HyperContactsTheme {
        var currentSettings by androidx.compose.runtime.remember {
          androidx.compose.runtime.mutableStateOf(settingsState)
        }
        PrivacyScreen(
          privacySettings = currentSettings,
          rules = emptyList(),
          aiDiagnosticState = AiDiagnosticUiState.Idle,
          onUpdatePrivacy = { transform ->
            currentSettings = transform(currentSettings)
            settingsState = currentSettings
          },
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
      .performScrollToNode(hasTestTag("gemini_api_key_section"))
    composeTestRule.onNodeWithTag("gemini_api_key_section").assertIsDisplayed()
    composeTestRule.onNodeWithTag("gemini_api_key_offline_note").assertIsDisplayed()

    composeTestRule.onNodeWithTag("gemini_api_key_input").performTextInput("AIzaTestKey12345")
    composeTestRule.onNodeWithTag("gemini_api_key_save_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("AIzaTestKey12345", settingsState.geminiApiKey)

    composeTestRule.onNodeWithTag("gemini_api_key_clear_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals("", settingsState.geminiApiKey)
  }
}
