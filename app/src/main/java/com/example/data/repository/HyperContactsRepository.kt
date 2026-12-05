package com.example.data.repository

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ai.GeminiCallRiskClassifier
import com.example.ai.IncomingCallMetadata
import com.example.data.local.CallDirection
import com.example.data.local.CallLogDao
import com.example.data.local.CallLogEntity
import com.example.data.local.CallRecordingDao
import com.example.data.local.CallRecordingEntity
import com.example.data.local.ContactDao
import com.example.data.local.ContactEntity
import com.example.data.local.ReputationStatus
import com.example.data.local.RiskLevel
import com.example.data.local.RuleAction
import com.example.data.local.RuleType
import com.example.data.local.SmartBlockRuleDao
import com.example.data.local.SmartBlockRuleEntity
import com.example.data.local.SpamReputationDao
import com.example.data.local.SpamReputationEntity
import com.example.data.local.StirShakenStatus
import com.example.data.preferences.AutoRecordMode
import com.example.data.preferences.PrivacyPreferences
import com.example.data.preferences.PrivacySettings
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

sealed interface ScreeningVerdict {
  data class Allow(
    val matchedContact: ContactEntity?,
    val reason: String,
    val riskLevel: RiskLevel = RiskLevel.SAFE,
    val source: String = "CONTACTS",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
    val shouldAutoRecord: Boolean = false,
  ) : ScreeningVerdict

  data class WarnMedium(
    val reason: String,
    val riskLevel: RiskLevel = RiskLevel.CAUTION,
    val source: String = "AI_REPUTATION",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
  ) : ScreeningVerdict

  data class Block(
    val reason: String,
    val matchedRuleId: Long? = null,
    val riskLevel: RiskLevel = RiskLevel.HIGH,
    val source: String = "RULE_OR_BLACKLIST",
    val countryRegion: String = "",
    val cnapLabel: String? = null,
  ) : ScreeningVerdict
}

class HyperContactsRepository(
  private val context: Context,
  private val contactDao: ContactDao,
  private val callLogDao: CallLogDao,
  private val recordingDao: CallRecordingDao,
  private val ruleDao: SmartBlockRuleDao,
  private val reputationDao: SpamReputationDao,
  val privacyPreferences: PrivacyPreferences,
  private val aiClassifier: GeminiCallRiskClassifier? = null,
) {

  val contacts: Flow<List<ContactEntity>> = contactDao.observeAllContacts()
  val callLogs: Flow<List<CallLogEntity>> = callLogDao.observeAllLogs()
  val recordings: Flow<List<CallRecordingEntity>> = recordingDao.observeAllRecordings()
  val blockRules: Flow<List<SmartBlockRuleEntity>> = ruleDao.observeAllRules()
  val spamReputations: Flow<List<SpamReputationEntity>> = reputationDao.observeAllReputation()
  val privacySettings: Flow<PrivacySettings> = privacyPreferences.settingsFlow

  fun observeContact(id: Long): Flow<ContactEntity?> = contactDao.observeContactById(id)

  fun observeLogsForNumber(number: String): Flow<List<CallLogEntity>> =
    callLogDao.observeLogsForNumber(number)

  fun observeRecordingsForNumber(number: String): Flow<List<CallRecordingEntity>> =
    recordingDao.observeRecordingsForNumber(number)

  suspend fun saveContact(contact: ContactEntity, writeToSystemIfPermitted: Boolean = false): Long {
    val now = System.currentTimeMillis()
    val toSave = contact.copy(updatedAt = now, createdAt = if (contact.id == 0L) now else contact.createdAt)
    val localId =
      if (toSave.id > 0L) {
        contactDao.updateContact(toSave)
        toSave.id
      } else {
        contactDao.insertContact(toSave)
      }
    if (writeToSystemIfPermitted && toSave.systemContactId == null) {
      runCatching { insertIntoSystemContacts(toSave) }
    }
    return localId
  }

  suspend fun updateContact(contact: ContactEntity) {
    contactDao.updateContact(contact.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun deleteContact(id: Long) {
    contactDao.deleteContactById(id)
  }

  suspend fun findContactByNumber(phoneNumber: String): ContactEntity? {
    val normalizedTarget = normalizePhone(phoneNumber)
    if (normalizedTarget.isEmpty()) return null
    val all = contactDao.getAllContactsOnce()
    val localMatch =
      all.firstOrNull { contact ->
        val p1 = normalizePhone(contact.phoneNumber)
        val p2 = normalizePhone(contact.secondaryPhone)
        matchesNormalized(p1, normalizedTarget) || matchesNormalized(p2, normalizedTarget)
      }
    if (localMatch != null) return localMatch

    if (
      ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
        PackageManager.PERMISSION_GRANTED
    ) {
      return lookupSystemContactByNumber(phoneNumber)
    }
    return null
  }

  private fun matchesNormalized(candidate: String, target: String): Boolean {
    if (candidate.isEmpty()) return false
    if (candidate == target) return true
    return minOf(candidate.length, target.length) >= 6 &&
      (candidate.endsWith(target) || target.endsWith(candidate))
  }

  private suspend fun lookupSystemContactByNumber(phoneNumber: String): ContactEntity? =
    withContext(Dispatchers.IO) {
      runCatching {
          val uri =
            Uri.withAppendedPath(
              ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
              Uri.encode(phoneNumber),
            )
          val projection =
            arrayOf(
              ContactsContract.PhoneLookup.CONTACT_ID,
              ContactsContract.PhoneLookup.DISPLAY_NAME,
              ContactsContract.PhoneLookup.STARRED,
              ContactsContract.PhoneLookup.PHOTO_URI,
            )
          context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
              val sysId =
                cursor.getLong(
                  cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.CONTACT_ID)
                )
              val existing = contactDao.findBySystemId(sysId)
              if (existing != null) return@runCatching existing
              val name =
                cursor
                  .getString(
                    cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.DISPLAY_NAME)
                  )
                  ?.trim()
                  .orEmpty()
              val starred =
                cursor.getInt(cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.STARRED)) ==
                  1
              val photoUri =
                cursor.getString(
                  cursor.getColumnIndexOrThrow(ContactsContract.PhoneLookup.PHOTO_URI)
                )
              if (name.isNotBlank()) {
                return@runCatching ContactEntity(
                  systemContactId = sysId,
                  name = name,
                  phoneNumber = phoneNumber,
                  avatarUri = photoUri,
                  avatarAccentIndex = (name.hashCode().let { if (it < 0) -it else it }) % 6,
                  isFavorite = starred,
                )
              }
            }
            null
          }
        }
        .getOrNull()
    }

  suspend fun syncDeviceContacts(): Int =
    withContext(Dispatchers.IO) {
      var importedCount = 0
      val resolver = context.contentResolver
      val projection =
        arrayOf(
          ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
          ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
          ContactsContract.CommonDataKinds.Phone.NUMBER,
          ContactsContract.CommonDataKinds.Phone.STARRED,
          ContactsContract.CommonDataKinds.Phone.PHOTO_URI,
        )
      resolver
        .query(
          ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
          projection,
          null,
          null,
          "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC",
        )
        ?.use { cursor ->
          val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
          val nameIdx =
            cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
          val numIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
          val starIdx = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.STARRED)
          val photoIdx =
            cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.PHOTO_URI)

          while (cursor.moveToNext()) {
            val sysId = cursor.getLong(idIdx)
            val name = cursor.getString(nameIdx)?.trim().orEmpty()
            val number = cursor.getString(numIdx)?.trim().orEmpty()
            val starred = cursor.getInt(starIdx) == 1
            val photoUri = cursor.getString(photoIdx)
            if (name.isBlank() || number.isBlank()) continue

            val existing = contactDao.findBySystemId(sysId)
            if (existing == null) {
              contactDao.insertContact(
                ContactEntity(
                  systemContactId = sysId,
                  name = name,
                  phoneNumber = number,
                  avatarUri = photoUri,
                  avatarAccentIndex = (name.hashCode().let { if (it < 0) -it else it }) % 6,
                  isFavorite = starred,
                )
              )
              importedCount++
            }
          }
        }
      importedCount
    }

  private fun insertIntoSystemContacts(contact: ContactEntity) {
    val rawValues = ContentValues()
    val rawContactUri =
      context.contentResolver.insert(ContactsContract.RawContacts.CONTENT_URI, rawValues) ?: return
    val rawContactId = rawContactUri.lastPathSegment?.toLongOrNull() ?: return

    val nameValues =
      ContentValues().apply {
        put(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
        put(
          ContactsContract.Data.MIMETYPE,
          ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
        )
        put(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, contact.name)
      }
    context.contentResolver.insert(ContactsContract.Data.CONTENT_URI, nameValues)

    val phoneValues =
      ContentValues().apply {
        put(ContactsContract.Data.RAW_CONTACT_ID, rawContactId)
        put(
          ContactsContract.Data.MIMETYPE,
          ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
        )
        put(ContactsContract.CommonDataKinds.Phone.NUMBER, contact.phoneNumber)
        put(
          ContactsContract.CommonDataKinds.Phone.TYPE,
          ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE,
        )
      }
    context.contentResolver.insert(ContactsContract.Data.CONTENT_URI, phoneValues)
  }

  suspend fun logCall(log: CallLogEntity): Long = callLogDao.insertLog(log)

  suspend fun deleteCallLog(id: Long) = callLogDao.deleteLogById(id)

  suspend fun clearAllLogs() = callLogDao.clearAllLogs()

  suspend fun markNumberAsSafe(phoneNumber: String, reason: String? = null) {
    val clean = phoneNumber.trim()
    val normalized = normalizePhone(clean).ifEmpty { clean }
    val safeReason = reason ?: context.getString(R.string.reputation_marked_safe)
    reputationDao.upsert(
      SpamReputationEntity(
        normalizedNumber = normalized,
        phoneNumber = clean,
        status = ReputationStatus.WHITELISTED,
        reason = safeReason,
        reportCount = 1,
        updatedAt = System.currentTimeMillis(),
      )
    )
    findContactByNumber(clean)?.let { contact ->
      if (contact.id > 0L && contact.isBlocked) {
        updateContact(contact.copy(isBlocked = false))
      }
    }
    callLogDao.updateReputationForNumber(
      number = clean,
      newDirection = CallDirection.SCREENED_ALLOWED,
      newRisk = RiskLevel.SAFE,
      reason = safeReason,
    )
  }

  suspend fun reportNumberAsSpam(phoneNumber: String, reason: String? = null) {
    val clean = phoneNumber.trim()
    val normalized = normalizePhone(clean).ifEmpty { clean }
    val existing = reputationDao.findByNormalized(normalized)
    val nextCount =
      if (existing?.status == ReputationStatus.SPAM_REPORTED) existing.reportCount + 1 else 1
    val spamReason = reason ?: context.getString(R.string.reputation_reported_spam)
    reputationDao.upsert(
      SpamReputationEntity(
        normalizedNumber = normalized,
        phoneNumber = clean,
        status = ReputationStatus.SPAM_REPORTED,
        reason = spamReason,
        reportCount = nextCount,
        updatedAt = System.currentTimeMillis(),
      )
    )
    callLogDao.updateReputationForNumber(
      number = clean,
      newDirection = CallDirection.BLOCKED,
      newRisk = RiskLevel.HIGH,
      reason = spamReason,
    )
  }

  suspend fun saveRecording(recording: CallRecordingEntity): Long =
    recordingDao.insertRecording(recording)

  suspend fun deleteRecording(recording: CallRecordingEntity) {
    withContext(Dispatchers.IO) {
      runCatching { File(recording.filePath).delete() }
    }
    recordingDao.deleteRecordingById(recording.id)
  }

  suspend fun deleteRecordings(recordings: List<CallRecordingEntity>) {
    if (recordings.isEmpty()) return
    withContext(Dispatchers.IO) {
      recordings.forEach { rec -> runCatching { File(rec.filePath).delete() } }
    }
    recordings.forEach { rec -> recordingDao.deleteRecordingById(rec.id) }
  }

  suspend fun deleteReputation(normalizedNumber: String) {
    reputationDao.deleteByNormalized(normalizedNumber)
  }

  suspend fun purgeExpiredRecordings(days: Int): Int {
    if (days <= 0) return 0
    val cutoff = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
    val expired = recordingDao.getRecordingsOlderThan(cutoff)
    expired.forEach { deleteRecording(it) }
    return expired.size
  }

  suspend fun addRule(rule: SmartBlockRuleEntity): Long = ruleDao.insertRule(rule)

  suspend fun updateRule(rule: SmartBlockRuleEntity) = ruleDao.updateRule(rule)

  suspend fun deleteRule(id: Long) = ruleDao.deleteRuleById(id)

  suspend fun evaluateIncomingCall(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String? = null,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
  ): ScreeningVerdict {
    val settings = privacyPreferences.getCurrentSettings()
    val cleanNumber = phoneNumber.trim()
    val normalized = normalizePhone(cleanNumber)
    val countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)

    // 1. CHAIN STEP 1: Whitelist / Contacts
    val reputation =
      if (normalized.isNotEmpty()) reputationDao.findByNormalized(normalized)
      else reputationDao.findByNormalized(cleanNumber)
    val contact = findContactByNumber(cleanNumber)

    if (reputation?.status == ReputationStatus.WHITELISTED) {
      return ScreeningVerdict.Allow(
        matchedContact = contact,
        reason = reputation.reason,
        riskLevel = RiskLevel.SAFE,
        source = "WHITELIST",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
        shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = contact != null),
      )
    }

    if (contact != null && !contact.isBlocked) {
      return ScreeningVerdict.Allow(
        matchedContact = contact,
        reason = context.getString(R.string.verdict_contact_allowed),
        riskLevel = RiskLevel.SAFE,
        source = "CONTACTS",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName ?: contact.name,
        shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = true),
      )
    }

    // 2. CHAIN STEP 2: Blacklist / Reported Spam / Smart Blocking Patterns
    if (contact?.isBlocked == true) {
      return ScreeningVerdict.Block(
        reason = context.getString(R.string.verdict_manual_block),
        riskLevel = RiskLevel.HIGH,
        source = "BLOCKED_CONTACT",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
      )
    }

    if (reputation?.status == ReputationStatus.SPAM_REPORTED) {
      return ScreeningVerdict.Block(
        reason = reputation.reason,
        riskLevel = RiskLevel.HIGH,
        source = "REPUTATION_DB",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
      )
    }

    val isHidden =
      cleanNumber.isBlank() ||
        cleanNumber.equals("private", ignoreCase = true) ||
        cleanNumber.equals("anonymous", ignoreCase = true) ||
        cleanNumber.equals("unknown", ignoreCase = true) ||
        normalized.isEmpty()
    if (isHidden && settings.blockHiddenNumbers) {
      return ScreeningVerdict.Block(
        reason = context.getString(R.string.verdict_hidden_block),
        riskLevel = RiskLevel.HIGH,
        source = "HIDDEN_SHIELD",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
      )
    }

    if (stirShakenStatus == StirShakenStatus.FAILED && settings.blockFailedStirShaken) {
      return ScreeningVerdict.Block(
        reason = context.getString(R.string.verdict_stir_block),
        riskLevel = RiskLevel.HIGH,
        source = "STIR_SHAKEN",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
      )
    }

    val rules = ruleDao.getEnabledRulesOnce()
    for (rule in rules) {
      val matched =
        when (rule.ruleType) {
          RuleType.EXACT -> normalizePhone(rule.pattern) == normalized && normalized.isNotEmpty()
          RuleType.PREFIX -> {
            val pat = rule.pattern.trim().replace(" ", "")
            cleanNumber.replace(" ", "").startsWith(pat, ignoreCase = true) ||
              normalized.startsWith(normalizePhone(pat))
          }
          RuleType.INTERNATIONAL -> {
            val pat = rule.pattern.trim()
            cleanNumber.startsWith("+") && !cleanNumber.startsWith(pat)
          }
        }
      if (matched) {
        ruleDao.incrementHitCount(rule.id)
        return when (rule.action) {
          RuleAction.ALLOW ->
            ScreeningVerdict.Allow(
              matchedContact = contact,
              reason = context.getString(R.string.verdict_rule_allow, rule.label),
              riskLevel = RiskLevel.SAFE,
              source = "RULE_ALLOW",
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
              shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = contact != null),
            )
          RuleAction.SCREEN_CAUTION ->
            ScreeningVerdict.WarnMedium(
              reason = context.getString(R.string.verdict_rule_caution, rule.label),
              riskLevel = RiskLevel.CAUTION,
              source = "RULE_CAUTION",
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
          RuleAction.REJECT ->
            ScreeningVerdict.Block(
              reason = context.getString(R.string.verdict_rule_block, rule.label),
              matchedRuleId = rule.id,
              riskLevel = RiskLevel.HIGH,
              source = "RULE_BLOCK",
              countryRegion = countryRegion,
              cnapLabel = cnapDisplayName,
            )
        }
      }
    }

    // Quiet hours for unknown callers
    if (
      settings.quietHoursEnabled &&
        isWithinQuietHours(
          currentHourOfDay,
          settings.quietHoursStartHour,
          settings.quietHoursEndHour,
        )
    ) {
      return ScreeningVerdict.Block(
        reason = context.getString(R.string.verdict_quiet_hours),
        riskLevel = RiskLevel.HIGH,
        source = "QUIET_HOURS",
        countryRegion = countryRegion,
        cnapLabel = cnapDisplayName,
      )
    }

    // 3. CHAIN STEP 3: Smart Evaluation (Gemini AI <= 1.5s + Metadata / Reputation Heuristic)
    val recent24hCount =
      callLogDao.countRecentCallsSince(cleanNumber, System.currentTimeMillis() - 24L * 3600_000L)

    val metadata =
      IncomingCallMetadata(
        phoneNumber = cleanNumber,
        countryRegion = countryRegion,
        hourOfDay = currentHourOfDay,
        recentCallCount24h = recent24hCount,
        cnapDisplayName = cnapDisplayName,
        stirShakenStatus = stirShakenStatus,
      )

    if (settings.aiScreeningEnabled && aiClassifier != null) {
      val aiResult = aiClassifier.classifyForCallScreening(metadata)
      if (aiResult != null) {
        return mapClassificationToVerdict(
          riskLevel = aiResult.riskLevel,
          reason = aiResult.reason,
          source = "GEMINI_AI",
          countryRegion = countryRegion,
          cnapDisplayName = cnapDisplayName,
          settings = settings,
        )
      }
    }

    // Deterministic fallback if offline or >1.5s Gemini timeout
    val fallbackVerdict = evaluateHeuristicFallback(metadata, settings)
    return fallbackVerdict
  }

  suspend fun runDiagnosticAiEvaluation(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String?,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
  ): Result<ScreeningVerdict> {
    val settings = privacyPreferences.getCurrentSettings()
    val cleanNumber = phoneNumber.trim()
    val countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)
    val recent24hCount =
      callLogDao.countRecentCallsSince(cleanNumber, System.currentTimeMillis() - 24L * 3600_000L)

    val metadata =
      IncomingCallMetadata(
        phoneNumber = cleanNumber,
        countryRegion = countryRegion,
        hourOfDay = currentHourOfDay,
        recentCallCount24h = recent24hCount,
        cnapDisplayName = cnapDisplayName,
        stirShakenStatus = stirShakenStatus,
      )
    val classifier =
      aiClassifier
        ?: return Result.failure(IllegalStateException("Gemini classifier is not initialized."))

    return classifier.evaluateForDiagnostics(metadata).map { aiResult ->
      mapClassificationToVerdict(
        riskLevel = aiResult.riskLevel,
        reason = aiResult.reason,
        source = "GEMINI_AI",
        countryRegion = countryRegion,
        cnapDisplayName = cnapDisplayName,
        settings = settings,
      )
    }
  }

  private fun mapClassificationToVerdict(
    riskLevel: RiskLevel,
    reason: String,
    source: String,
    countryRegion: String,
    cnapDisplayName: String?,
    settings: PrivacySettings,
  ): ScreeningVerdict {
    return when (riskLevel) {
      RiskLevel.HIGH ->
        if (settings.autoBlockHighRisk) {
          ScreeningVerdict.Block(
            reason = reason,
            riskLevel = RiskLevel.HIGH,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        } else {
          ScreeningVerdict.WarnMedium(
            reason = reason,
            riskLevel = RiskLevel.CAUTION,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        }
      RiskLevel.CAUTION ->
        if (settings.warnMediumRisk) {
          ScreeningVerdict.WarnMedium(
            reason = reason,
            riskLevel = RiskLevel.CAUTION,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
          )
        } else {
          ScreeningVerdict.Allow(
            matchedContact = null,
            reason = reason,
            riskLevel = RiskLevel.SAFE,
            source = source,
            countryRegion = countryRegion,
            cnapLabel = cnapDisplayName,
            shouldAutoRecord = shouldAutoRecord(settings, null, isKnown = false),
          )
        }
      RiskLevel.SAFE ->
        ScreeningVerdict.Allow(
          matchedContact = null,
          reason = reason,
          riskLevel = RiskLevel.SAFE,
          source = source,
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
          shouldAutoRecord = shouldAutoRecord(settings, null, isKnown = false),
        )
    }
  }

  private fun evaluateHeuristicFallback(
    metadata: IncomingCallMetadata,
    settings: PrivacySettings,
  ): ScreeningVerdict {
    val normalized = normalizePhone(metadata.phoneNumber)
    val cnapLower = metadata.cnapDisplayName.orEmpty().lowercase()
    val suspiciousCnap =
      listOf("spam", "telemarket", "oferta", "promo", "survey", "encuesta", "ventas", "scam")
        .any { cnapLower.contains(it) }
    val highRiskTollPrefixes = listOf("803", "806", "807", "905")
    val suspiciousCommercialPrefixes = listOf("900", "901", "902", "800", "+34900", "+34902")

    return when {
      highRiskTollPrefixes.any { normalized.startsWith(it) } ||
        metadata.recentCallCount24h >= 5 ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.HIGH,
          reason = context.getString(R.string.verdict_spam_pattern),
          source = "LOCAL_REPUTATION",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      settings.blockInternationalUnknown &&
        metadata.phoneNumber.startsWith("+") &&
        !metadata.phoneNumber.startsWith("+34") &&
        !metadata.phoneNumber.startsWith("+1") ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.CAUTION,
          reason = context.getString(R.string.verdict_intl_unknown),
          source = "LOCAL_HEURISTIC",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      suspiciousCnap ||
        suspiciousCommercialPrefixes.any {
          metadata.phoneNumber.startsWith(it) || normalized.startsWith(it)
        } ||
        (metadata.stirShakenStatus == StirShakenStatus.NOT_VERIFIED && settings.warnMediumRisk) ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.CAUTION,
          reason = context.getString(R.string.verdict_medium_suspicious),
          source = "LOCAL_HEURISTIC",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      else ->
        ScreeningVerdict.Allow(
          matchedContact = null,
          reason = context.getString(R.string.ai_reason_low_default),
          riskLevel = RiskLevel.SAFE,
          source = "LOCAL_HEURISTIC",
          countryRegion = metadata.countryRegion,
          cnapLabel = metadata.cnapDisplayName,
          shouldAutoRecord = shouldAutoRecord(settings, null, isKnown = false),
        )
    }
  }

  private fun shouldAutoRecord(
    settings: PrivacySettings,
    contact: ContactEntity?,
    isKnown: Boolean,
  ): Boolean {
    return when (settings.autoRecordMode) {
      AutoRecordMode.OFF -> false
      AutoRecordMode.ALL -> true
      AutoRecordMode.UNKNOWN_ONLY -> !isKnown || contact?.autoRecord == true
      AutoRecordMode.SELECTED_CONTACTS -> contact?.autoRecord == true
    }
  }

  private fun isWithinQuietHours(hour: Int, start: Int, end: Int): Boolean {
    return if (start <= end) {
      hour in start until end
    } else {
      hour >= start || hour < end
    }
  }

  companion object {
    fun normalizePhone(phone: String): String {
      return phone.filter { it.isDigit() }
    }
  }
}
