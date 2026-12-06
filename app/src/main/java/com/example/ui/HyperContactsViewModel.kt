package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.HyperContactsApp
import com.example.R
import com.example.audio.ActiveRecordingState
import com.example.audio.CallAudioManager
import com.example.audio.PlaybackState
import com.example.data.local.CallDirection
import com.example.data.local.CallLogEntity
import com.example.data.local.CallRecordingEntity
import com.example.data.local.ContactEntity
import com.example.data.local.RiskLevel
import com.example.data.local.RuleAction
import com.example.data.local.RuleType
import com.example.data.local.SmartBlockRuleEntity
import com.example.data.local.SpamReputationEntity
import com.example.data.local.StirShakenStatus
import com.example.data.preferences.AutoRecordMode
import com.example.data.preferences.PrivacySettings
import com.example.data.repository.ContactSourceAccount
import com.example.data.repository.FilteredHistoryGroup
import com.example.data.repository.ScreeningSimulationResult
import com.example.data.repository.ScreeningVerdict
import com.example.data.repository.groupFilteredHistoryLogs
import com.example.service.ScreeningEventBus
import com.example.service.SuspiciousCallAlert
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class CallLogFilter(@StringRes val labelRes: Int) {
  ALL(R.string.filter_all),
  BLOCKED(R.string.filter_blocked),
  CAUTION(R.string.filter_caution),
  MISSED(R.string.filter_missed),
}

enum class FilteredHistoryTab(@StringRes val labelRes: Int) {
  ALERTS(R.string.filtered_tab_alerts),
  BLOCKED(R.string.filtered_tab_blocked),
  SUSPICIOUS(R.string.filtered_tab_suspicious),
  SAFE(R.string.filtered_tab_safe),
  ALL(R.string.filter_all),
}

sealed interface AiDiagnosticUiState {
  data object Idle : AiDiagnosticUiState

  data object Loading : AiDiagnosticUiState

  data class Success(
    val result: ScreeningSimulationResult,
    val savedToHistory: Boolean = false,
  ) : AiDiagnosticUiState

  data class Error(val message: String) : AiDiagnosticUiState
}

sealed interface ContactDetailUiState {
  data object Loading : ContactDetailUiState

  data class Success(val contact: ContactEntity) : ContactDetailUiState

  data object NotFound : ContactDetailUiState
}

internal fun observeContactDetailUiState(
  source: Flow<ContactEntity?>,
  initialCached: ContactEntity? = null,
): Flow<ContactDetailUiState> =
  flow {
      var lastValid: ContactEntity? = initialCached
      if (lastValid != null) {
        emit(ContactDetailUiState.Success(lastValid))
      } else {
        emit(ContactDetailUiState.Loading)
      }
      source.collect { latest ->
        if (latest != null) {
          lastValid = latest
          emit(ContactDetailUiState.Success(latest))
        } else if (lastValid == null) {
          emit(ContactDetailUiState.NotFound)
        } else {
          // Retain last valid contact during transient sync updates or exit animations
          emit(ContactDetailUiState.Success(lastValid!!))
        }
      }
    }
    .distinctUntilChanged()

internal fun filterScreenedCallLogs(
  logs: List<CallLogEntity>,
  tab: FilteredHistoryTab,
): List<CallLogEntity> {
  val screenedOnly =
    logs.filter {
      it.direction == CallDirection.BLOCKED ||
        it.direction == CallDirection.SCREENED_CAUTION ||
        it.direction == CallDirection.SCREENED_ALLOWED ||
        it.riskLevel != RiskLevel.SAFE ||
        !it.blockReason.isNullOrBlank()
    }
  return when (tab) {
    FilteredHistoryTab.ALERTS ->
      screenedOnly.filter {
        it.direction == CallDirection.BLOCKED ||
          it.direction == CallDirection.SCREENED_CAUTION ||
          it.riskLevel == RiskLevel.HIGH ||
          it.riskLevel == RiskLevel.CAUTION
      }
    FilteredHistoryTab.BLOCKED ->
      screenedOnly.filter { it.direction == CallDirection.BLOCKED || it.riskLevel == RiskLevel.HIGH }
    FilteredHistoryTab.SUSPICIOUS ->
      screenedOnly.filter {
        it.direction == CallDirection.SCREENED_CAUTION || it.riskLevel == RiskLevel.CAUTION
      }
    FilteredHistoryTab.SAFE ->
      screenedOnly.filter { it.direction == CallDirection.SCREENED_ALLOWED }
    FilteredHistoryTab.ALL -> screenedOnly
  }
}

class HyperContactsViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as HyperContactsApp
  private val repository = app.repository
  val audioManager: CallAudioManager = app.callAudioManager

  val contacts: StateFlow<List<ContactEntity>> =
    repository.contacts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val callLogs: StateFlow<List<CallLogEntity>> =
    repository.callLogs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recordings: StateFlow<List<CallRecordingEntity>> =
    repository.recordings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val blockRules: StateFlow<List<SmartBlockRuleEntity>> =
    repository.blockRules.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val spamReputations: StateFlow<List<SpamReputationEntity>> =
    repository.spamReputations.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val privacySettings: StateFlow<PrivacySettings> =
    repository.privacySettings.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      PrivacySettings(),
    )

  val recordingState: StateFlow<ActiveRecordingState> = audioManager.recordingState
  val playbackState: StateFlow<PlaybackState> = audioManager.playbackState
  val suspiciousAlert: StateFlow<SuspiciousCallAlert?> = ScreeningEventBus.suspiciousAlert

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  private val _contactSources = MutableStateFlow<List<ContactSourceAccount>>(emptyList())
  val contactSources: StateFlow<List<ContactSourceAccount>> = _contactSources.asStateFlow()

  private val _activeContactSourceKey = MutableStateFlow<String?>(null)
  val activeContactSourceKey: StateFlow<String?> = _activeContactSourceKey.asStateFlow()

  private val _logFilter = MutableStateFlow(CallLogFilter.ALL)
  val logFilter: StateFlow<CallLogFilter> = _logFilter.asStateFlow()

  private val _historyTab = MutableStateFlow(FilteredHistoryTab.ALERTS)
  val historyTab: StateFlow<FilteredHistoryTab> = _historyTab.asStateFlow()

  private val _aiDiagnosticState = MutableStateFlow<AiDiagnosticUiState>(AiDiagnosticUiState.Idle)
  val aiDiagnosticState: StateFlow<AiDiagnosticUiState> = _aiDiagnosticState.asStateFlow()

  private val _vaultUnlocked = MutableStateFlow(false)
  val vaultUnlocked: StateFlow<Boolean> = _vaultUnlocked.asStateFlow()

  private val _statusMessage = MutableStateFlow<String?>(null)
  val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

  private val _hasAudioPermission = MutableStateFlow(false)
  private val _hasContactsPermission = MutableStateFlow(false)

  private val _selectedContactId = MutableStateFlow<Long?>(null)

  @OptIn(ExperimentalCoroutinesApi::class)
  val contactDetailUiState: StateFlow<ContactDetailUiState> =
    _selectedContactId
      .flatMapLatest { id ->
        when {
          id == null -> flowOf(ContactDetailUiState.Loading)
          id <= 0L -> flowOf(ContactDetailUiState.NotFound)
          else -> {
            val cached = contacts.value.firstOrNull { it.id == id }
            observeContactDetailUiState(
              source = repository.observeContact(id),
              initialCached = cached,
            )
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ContactDetailUiState.Loading)

  @OptIn(ExperimentalCoroutinesApi::class)
  val contactDetailLogs: StateFlow<List<CallLogEntity>> =
    contactDetailUiState
      .map { (it as? ContactDetailUiState.Success)?.contact?.phoneNumber.orEmpty() }
      .distinctUntilChanged()
      .flatMapLatest { number ->
        if (number.isBlank()) flowOf(emptyList()) else repository.observeLogsForNumber(number)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  @OptIn(ExperimentalCoroutinesApi::class)
  val contactDetailRecordings: StateFlow<List<CallRecordingEntity>> =
    contactDetailUiState
      .map { (it as? ContactDetailUiState.Success)?.contact?.phoneNumber.orEmpty() }
      .distinctUntilChanged()
      .flatMapLatest { number ->
        if (number.isBlank()) flowOf(emptyList()) else repository.observeRecordingsForNumber(number)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredContacts: StateFlow<List<ContactEntity>> =
    combine(contacts, _searchQuery, _activeContactSourceKey) { list, query, sourceKey ->
        val bySource =
          if (sourceKey == null) list
          else list.filter { ContactSourceAccount.keyFor(it) == sourceKey }
        val q = query.trim().lowercase()
        if (q.isEmpty()) bySource
        else
          bySource.filter {
            it.name.lowercase().contains(q) ||
              it.phoneNumber.lowercase().contains(q) ||
              it.company.lowercase().contains(q) ||
              it.notes.lowercase().contains(q)
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredLogs: StateFlow<List<CallLogEntity>> =
    combine(callLogs, _logFilter) { logs, filter ->
        when (filter) {
          CallLogFilter.ALL -> logs
          CallLogFilter.BLOCKED -> logs.filter { it.direction == CallDirection.BLOCKED }
          CallLogFilter.CAUTION -> logs.filter { it.direction == CallDirection.SCREENED_CAUTION }
          CallLogFilter.MISSED -> logs.filter { it.direction == CallDirection.MISSED }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val filteredScreeningLogs: StateFlow<List<CallLogEntity>> =
    combine(callLogs, _historyTab) { logs, tab -> filterScreenedCallLogs(logs, tab) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val totalBlockedCount: StateFlow<Int> =
    callLogs
      .map { logs ->
        logs.count { it.direction == CallDirection.BLOCKED || it.riskLevel == RiskLevel.HIGH }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val totalCautionCount: StateFlow<Int> =
    callLogs
      .map { logs ->
        logs.count {
          it.direction == CallDirection.SCREENED_CAUTION || it.riskLevel == RiskLevel.CAUTION
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val groupedFilteredLogs: StateFlow<List<FilteredHistoryGroup>> =
    filteredScreeningLogs
      .map { groupFilteredHistoryLogs(it) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  init {
    viewModelScope.launch {
      val settings = repository.privacyPreferences.getCurrentSettings()
      val hasAuthFactor = settings.vaultPin.isNotEmpty() || settings.vaultBiometricEnabled
      if (!settings.vaultLockEnabled || !hasAuthFactor) {
        _vaultUnlocked.value = true
      }
      if (settings.autoDeleteDays > 0) {
        repository.purgeExpiredRecordings(settings.autoDeleteDays)
      }
      _contactSources.value = runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
    }
    viewModelScope.launch {
      app.localeTag.drop(1).collect {
        _statusMessage.value = null
        _aiDiagnosticState.value = AiDiagnosticUiState.Idle
      }
    }
  }

  fun updatePermissionFlags(contactsGranted: Boolean, audioGranted: Boolean) {
    _hasContactsPermission.value = contactsGranted
    _hasAudioPermission.value = audioGranted
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun setLogFilter(filter: CallLogFilter) {
    _logFilter.value = filter
  }

  fun setHistoryTab(tab: FilteredHistoryTab) {
    _historyTab.value = tab
  }

  fun clearStatusMessage() {
    _statusMessage.value = null
  }

  fun dismissSuspiciousAlert() {
    ScreeningEventBus.clearAlert()
  }

  fun refreshContactSources() {
    viewModelScope.launch {
      _contactSources.value =
        runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
    }
  }

  fun setActiveContactSourceFilter(accountKey: String?) {
    _activeContactSourceKey.value = accountKey
  }

  fun updateSelectedSyncAccountsAndSync(selectedKeys: Set<String>) {
    viewModelScope.launch {
      repository.privacyPreferences.updateSettings {
        it.copy(selectedContactSyncAccounts = selectedKeys)
      }
      val count = runCatching { repository.syncDeviceContacts(selectedKeys) }.getOrDefault(0)
      _contactSources.value =
        runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
      _statusMessage.value =
        if (count > 0) app.resources.getQuantityString(R.plurals.msg_synced_contacts, count, count)
        else app.getString(R.string.msg_synced_none)
    }
  }

  fun syncDeviceContacts() {
    viewModelScope.launch {
      val count = runCatching { repository.syncDeviceContacts() }.getOrDefault(0)
      _contactSources.value =
        runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
      _statusMessage.value =
        if (count > 0) app.resources.getQuantityString(R.plurals.msg_synced_contacts, count, count)
        else app.getString(R.string.msg_synced_none)
    }
  }

  fun saveContact(contact: ContactEntity) {
    viewModelScope.launch {
      repository.saveContact(contact, writeToSystemIfPermitted = _hasContactsPermission.value)
      _contactSources.value =
        runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
      _statusMessage.value = app.getString(R.string.msg_contact_saved)
    }
  }

  fun toggleFavorite(contact: ContactEntity) {
    viewModelScope.launch {
      repository.updateContact(contact.copy(isFavorite = !contact.isFavorite))
    }
  }

  fun toggleVipBypass(contact: ContactEntity) {
    viewModelScope.launch {
      repository.updateContact(contact.copy(isVipBypassDnd = !contact.isVipBypassDnd))
    }
  }

  fun toggleContactAutoRecord(contact: ContactEntity) {
    viewModelScope.launch {
      repository.updateContact(contact.copy(autoRecord = !contact.autoRecord))
    }
  }

  fun toggleContactBlocked(contact: ContactEntity) {
    viewModelScope.launch {
      val nextBlocked = !contact.isBlocked
      repository.updateContact(contact.copy(isBlocked = nextBlocked))
      _statusMessage.value =
        if (nextBlocked) app.getString(R.string.msg_contact_blocked, contact.name)
        else app.getString(R.string.msg_contact_unblocked, contact.name)
    }
  }

  fun deleteContact(id: Long) {
    viewModelScope.launch {
      val result = repository.deleteContact(id)
      _contactSources.value =
        runCatching { repository.queryDeviceContactSources() }.getOrDefault(emptyList())
      _statusMessage.value =
        when {
          result.deletedFromSystem -> app.getString(R.string.msg_contact_deleted_system)
          _hasContactsPermission.value -> app.getString(R.string.msg_contact_deleted)
          else -> app.getString(R.string.msg_contact_deleted_local_only)
        }
    }
  }

  fun selectContactDetail(id: Long) {
    if (_selectedContactId.value != id) {
      _selectedContactId.value = id
    }
  }

  fun launchDialerOrCall(phoneNumber: String, hasCallPermission: Boolean) {
    val clean = phoneNumber.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      val contact = repository.findContactByNumber(clean)
      repository.logCall(
        CallLogEntity(
          phoneNumber = clean,
          contactName = contact?.name,
          direction = CallDirection.OUTGOING,
          durationSeconds = 0,
          stirShakenStatus = StirShakenStatus.PASSED,
          riskLevel = RiskLevel.SAFE,
        )
      )
    }
    val telUri = Uri.parse("tel:${Uri.encode(clean)}")
    val action = if (hasCallPermission) Intent.ACTION_CALL else Intent.ACTION_DIAL
    val intent =
      Intent(action, telUri).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    runCatching { app.startActivity(intent) }
      .onFailure { _statusMessage.value = app.getString(R.string.msg_no_telephony) }
  }

  fun markNumberAsSafe(phoneNumber: String) {
    viewModelScope.launch {
      repository.markNumberAsSafe(phoneNumber)
      ScreeningEventBus.clearAlert()
      _statusMessage.value = app.getString(R.string.msg_marked_safe, phoneNumber)
    }
  }

  fun reportNumberAsSpam(phoneNumber: String, reason: String? = null) {
    viewModelScope.launch {
      repository.reportNumberAsSpam(phoneNumber, reason)
      ScreeningEventBus.clearAlert()
      _statusMessage.value = app.getString(R.string.msg_reported_spam, phoneNumber)
    }
  }

  fun testAiCallScreening(
    phoneNumber: String,
    cnapLabel: String?,
    stirShakenStatus: StirShakenStatus,
  ) {
    val clean = phoneNumber.trim()
    if (clean.isEmpty()) return
    viewModelScope.launch {
      _aiDiagnosticState.value = AiDiagnosticUiState.Loading
      try {
        val simulation =
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            repository.simulateIncomingCallEvaluation(
              phoneNumber = clean,
              stirShakenStatus = stirShakenStatus,
              cnapDisplayName = cnapLabel?.takeIf { it.isNotBlank() },
            )
          }
        val persisted =
          try {
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
              repository.persistScreeningVerdict(
                phoneNumber = simulation.phoneNumber,
                stirShakenStatus = simulation.stirShakenStatus,
                verdict = simulation.verdict,
                timestamp = System.currentTimeMillis(),
                forceScreenedDirection = true,
              )
            }
            true
          } catch (ce: CancellationException) {
            throw ce
          } catch (t: Throwable) {
            Log.e(TAG, "Failed to auto-persist simulated screening verdict", t)
            false
          }
        _aiDiagnosticState.value =
          AiDiagnosticUiState.Success(simulation, savedToHistory = persisted)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Log.e(TAG, "Screening simulator evaluation failed", t)
        _aiDiagnosticState.value =
          AiDiagnosticUiState.Error(
            t.localizedMessage ?: app.getString(R.string.ai_error_generic)
          )
      }
    }
  }

  fun saveSimulatedCallToHistory() {
    val current = _aiDiagnosticState.value as? AiDiagnosticUiState.Success ?: return
    if (current.savedToHistory) return
    viewModelScope.launch {
      try {
        val sim = current.result
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
          repository.persistScreeningVerdict(
            phoneNumber = sim.phoneNumber,
            stirShakenStatus = sim.stirShakenStatus,
            verdict = sim.verdict,
            timestamp = System.currentTimeMillis(),
            forceScreenedDirection = true,
          )
        }
        _aiDiagnosticState.value = current.copy(savedToHistory = true)
        _statusMessage.value = app.getString(R.string.msg_sim_saved_history)
      } catch (ce: CancellationException) {
        throw ce
      } catch (t: Throwable) {
        Log.e(TAG, "Manual save of simulated call failed", t)
        _statusMessage.value = t.localizedMessage ?: app.getString(R.string.ai_error_generic)
      }
    }
  }

  fun clearAiDiagnosticState() {
    _aiDiagnosticState.value = AiDiagnosticUiState.Idle
  }

  fun startRecordingForActiveCall(phoneNumber: String, contactName: String?) {
    if (!_hasAudioPermission.value) {
      _statusMessage.value = app.getString(R.string.msg_need_mic_record)
      return
    }
    val announce = privacySettings.value.recordConsentPrompt
    viewModelScope.launch {
      audioManager.startRecording(phoneNumber, contactName, announceNotice = announce).onFailure {
        _statusMessage.value =
          app.getString(R.string.msg_record_failed, it.localizedMessage ?: "")
      }
    }
  }

  fun stopAudioRecording(notesTranscript: String = "") {
    val completed = audioManager.stopRecording() ?: return
    viewModelScope.launch {
      val settings = repository.privacyPreferences.getCurrentSettings()
      val recId =
        repository.saveRecording(
          CallRecordingEntity(
            phoneNumber = completed.phoneNumber,
            contactName = completed.contactName,
            filePath = completed.filePath,
            durationSeconds = completed.durationSeconds,
            fileSizeBytes = completed.fileSizeBytes,
            transcript = notesTranscript,
            isProtected = settings.vaultLockEnabled,
            consentAnnounced = settings.recordConsentPrompt,
          )
        )
      repository.logCall(
        CallLogEntity(
          phoneNumber = completed.phoneNumber,
          contactName = completed.contactName,
          direction = if (completed.isOutgoing) CallDirection.OUTGOING else CallDirection.INCOMING,
          durationSeconds = completed.durationSeconds,
          recordingId = recId,
        )
      )
      _statusMessage.value =
        app.getString(R.string.msg_recording_saved, completed.durationSeconds)
    }
  }

  fun toggleRecordingPlayback(recording: CallRecordingEntity) {
    audioManager.togglePlayback(recording.id, recording.filePath)
  }

  fun togglePlaybackAudioOutput() = audioManager.togglePlaybackAudioOutput()

  fun togglePlaybackVoiceBoost() = audioManager.togglePlaybackVoiceBoost()

  fun stopPlaybackAndRestoreAudio() = audioManager.stopPlaybackAndResetAudio()

  fun cyclePlaybackSpeed() = audioManager.cyclePlaybackSpeed()

  fun seekPlayback(positionMs: Int) = audioManager.seekTo(positionMs)

  fun deleteRecording(recording: CallRecordingEntity) {
    viewModelScope.launch {
      if (playbackState.value.playingRecordingId == recording.id) {
        audioManager.stopPlayback()
      }
      repository.deleteRecording(recording)
      _statusMessage.value = app.getString(R.string.msg_recording_deleted)
    }
  }

  fun deleteRecordings(recordings: List<CallRecordingEntity>) {
    if (recordings.isEmpty()) return
    viewModelScope.launch {
      val playingId = playbackState.value.playingRecordingId
      if (playingId != null && recordings.any { it.id == playingId }) {
        audioManager.stopPlayback()
      }
      repository.deleteRecordings(recordings)
      _statusMessage.value =
        app.resources.getQuantityString(
          R.plurals.msg_recordings_deleted_count,
          recordings.size,
          recordings.size,
        )
    }
  }

  fun deleteReputation(normalizedNumber: String) {
    viewModelScope.launch {
      repository.deleteReputation(normalizedNumber)
      _statusMessage.value = app.getString(R.string.msg_reputation_removed)
    }
  }

  fun deleteCallLog(id: Long) {
    viewModelScope.launch { repository.deleteCallLog(id) }
  }

  fun deleteCallLogs(ids: List<Long>) {
    viewModelScope.launch { repository.deleteCallLogs(ids) }
  }

  fun clearAllLogs() {
    viewModelScope.launch {
      repository.clearAllLogs()
      _statusMessage.value = app.getString(R.string.msg_logs_cleared)
    }
  }

  fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
    viewModelScope.launch { repository.privacyPreferences.updateSettings(transform) }
  }

  fun setAutoRecordMode(mode: AutoRecordMode) {
    updatePrivacy { it.copy(autoRecordMode = mode) }
  }

  fun addSmartRule(label: String, pattern: String, type: RuleType, action: RuleAction) {
    if (label.isBlank() || pattern.isBlank()) return
    viewModelScope.launch {
      repository.addRule(
        SmartBlockRuleEntity(
          label = label.trim(),
          pattern = pattern.trim(),
          ruleType = type,
          action = action,
        )
      )
      _statusMessage.value = app.getString(R.string.msg_rule_activated)
    }
  }

  fun toggleRuleEnabled(rule: SmartBlockRuleEntity) {
    viewModelScope.launch { repository.updateRule(rule.copy(isEnabled = !rule.isEnabled)) }
  }

  fun deleteRule(id: Long) {
    viewModelScope.launch { repository.deleteRule(id) }
  }

  fun unlockVault(pinInput: String): Boolean {
    val currentPin = privacySettings.value.vaultPin
    val ok = currentPin.isNotEmpty() && pinInput == currentPin
    if (ok) _vaultUnlocked.value = true
    return ok
  }

  fun unlockVaultWithBiometric() {
    _vaultUnlocked.value = true
  }

  fun lockVault() {
    val settings = privacySettings.value
    if (settings.vaultLockEnabled && (settings.vaultPin.isNotEmpty() || settings.vaultBiometricEnabled)) {
      _vaultUnlocked.value = false
    }
  }

  fun configureVaultPin(enabled: Boolean, pin: String) {
    updatePrivacy { current ->
      val nextPin = if (enabled) pin else ""
      val nextLockEnabled = enabled || current.vaultBiometricEnabled
      current.copy(vaultLockEnabled = nextLockEnabled, vaultPin = nextPin)
    }
    val stillLocked = enabled || privacySettings.value.vaultBiometricEnabled
    _vaultUnlocked.value = !stillLocked
  }

  fun configureVaultBiometric(enabled: Boolean) {
    updatePrivacy { current ->
      val nextLockEnabled = enabled || current.vaultPin.isNotEmpty()
      current.copy(vaultBiometricEnabled = enabled, vaultLockEnabled = nextLockEnabled)
    }
    val stillLocked = enabled || privacySettings.value.vaultPin.isNotEmpty()
    _vaultUnlocked.value = !stillLocked
  }

  fun showMessage(message: String) {
    _statusMessage.value = message
  }

  override fun onCleared() {
    super.onCleared()
    audioManager.stopPlayback()
  }

  companion object {
    private const val TAG = "HyperContactsVM"
  }
}
