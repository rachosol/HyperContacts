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
import com.example.ai.NoGeminiApiKeyException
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
      val createdSystemId = runCatching { insertIntoSystemContacts(toSave) }.getOrNull()
      if (createdSystemId != null) {
        contactDao.updateContact(toSave.copy(id = localId, systemContactId = createdSystemId))
      }
    }
    return localId
  }

  suspend fun updateContact(contact: ContactEntity) {
    contactDao.updateContact(contact.copy(updatedAt = System.currentTimeMillis()))
  }

  suspend fun deleteContact(id: Long): ContactDeleteResult {
    val existing = contactDao.getContactById(id)
    contactDao.deleteContactById(id)
    val deletedFromSystem =
      if (
        existing != null &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
      ) {
        deleteFromSystemContacts(existing)
      } else {
        false
      }
    return ContactDeleteResult(deletedLocal = existing != null, deletedFromSystem = deletedFromSystem)
  }

  private suspend fun deleteFromSystemContacts(contact: ContactEntity): Boolean =
    withContext(Dispatchers.IO) {
      runCatching {
          val resolver = context.contentResolver
          var totalDeleted = 0

          val sysId = contact.systemContactId
          if (sysId != null) {
            totalDeleted +=
              resolver.delete(
                ContactsContract.RawContacts.CONTENT_URI,
                "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                arrayOf(sysId.toString()),
              )
            if (totalDeleted == 0) {
              resolver
                .query(
                  ContactsContract.Contacts.CONTENT_URI,
                  arrayOf(ContactsContract.Contacts.LOOKUP_KEY),
                  "${ContactsContract.Contacts._ID} = ?",
                  arrayOf(sysId.toString()),
                  null,
                )
                ?.use { cursor ->
                  if (cursor.moveToFirst()) {
                    val lookupKey = cursor.getString(0)
                    if (!lookupKey.isNullOrBlank()) {
                      val lookupUri = ContactsContract.Contacts.getLookupUri(sysId, lookupKey)
                      totalDeleted += resolver.delete(lookupUri, null, null)
                    }
                  }
                }
            }
          } else if (contact.phoneNumber.isNotBlank()) {
            val lookupUri =
              Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(contact.phoneNumber),
              )
            val matchedIds = linkedSetOf<Long>()
            resolver
              .query(
                lookupUri,
                arrayOf(
                  ContactsContract.PhoneLookup.CONTACT_ID,
                  ContactsContract.PhoneLookup.DISPLAY_NAME,
                ),
                null,
                null,
                null,
              )
              ?.use { cursor ->
                val idIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.CONTACT_ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                while (cursor.moveToNext()) {
                  if (idIdx < 0) continue
                  val candidateId = cursor.getLong(idIdx)
                  val candidateName = if (nameIdx >= 0) cursor.getString(nameIdx)?.trim() else null
                  if (
                    candidateName.isNullOrBlank() ||
                      candidateName.equals(contact.name.trim(), ignoreCase = true)
                  ) {
                    matchedIds.add(candidateId)
                  }
                }
              }
            matchedIds.forEach { matchedId ->
              totalDeleted +=
                resolver.delete(
                  ContactsContract.RawContacts.CONTENT_URI,
                  "${ContactsContract.RawContacts.CONTACT_ID} = ?",
                  arrayOf(matchedId.toString()),
                )
            }
          }

          totalDeleted > 0
        }
        .getOrDefault(false)
    }

  suspend fun queryDeviceContactSources(): List<ContactSourceAccount> =
    withContext(Dispatchers.IO) {
      val contactIdsByKey = linkedMapOf<String, MutableSet<Long>>()
      val metaByKey = linkedMapOf<String, Pair<String?, String?>>()

      if (
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
          PackageManager.PERMISSION_GRANTED
      ) {
        runCatching {
          val resolver = context.contentResolver
          resolver
            .query(
              ContactsContract.RawContacts.CONTENT_URI,
              arrayOf(
                ContactsContract.RawContacts.CONTACT_ID,
                ContactsContract.RawContacts.ACCOUNT_NAME,
                ContactsContract.RawContacts.ACCOUNT_TYPE,
              ),
              "${ContactsContract.RawContacts.DELETED} = 0",
              null,
              null,
            )
            ?.use { cursor ->
              val idIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
              val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
              val typeIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
              while (cursor.moveToNext()) {
                val contactId = if (idIdx >= 0) cursor.getLong(idIdx) else continue
                val accountName =
                  if (nameIdx >= 0) cursor.getString(nameIdx)?.trim()?.takeIf(String::isNotEmpty)
                  else null
                val accountType =
                  if (typeIdx >= 0) cursor.getString(typeIdx)?.trim()?.takeIf(String::isNotEmpty)
                  else null
                val key = ContactSourceAccount.keyFor(accountType, accountName)
                contactIdsByKey.getOrPut(key) { linkedSetOf() }.add(contactId)
                metaByKey.putIfAbsent(key, accountType to accountName)
              }
            }
        }
      }

      // Include locally stored Room contacts (e.g., created inside HyperContacts without system sync)
      val localContacts = contactDao.getAllContactsOnce()
      localContacts.forEach { contact ->
        val key = ContactSourceAccount.keyFor(contact)
        val syntheticId = contact.systemContactId ?: -contact.id
        contactIdsByKey.getOrPut(key) { linkedSetOf() }.add(syntheticId)
        metaByKey.putIfAbsent(key, contact.accountType to contact.accountName)
      }

      contactIdsByKey
        .map { (key, ids) ->
          val (type, name) = metaByKey[key] ?: (null to null)
          ContactSourceAccount(
            accountKey = key,
            accountName = name,
            accountType = type,
            category = ContactSourceAccount.classifyCategory(type, name),
            contactCount = ids.size,
          )
        }
        .sortedWith(
          compareBy<ContactSourceAccount> { it.category.ordinal }
            .thenBy { it.accountName.orEmpty().lowercase() }
        )
    }

  private fun loadRawContactAccountMap(): Map<Long, List<Pair<String?, String?>>> {
    val result = linkedMapOf<Long, MutableList<Pair<String?, String?>>>()
    runCatching {
      context.contentResolver
        .query(
          ContactsContract.RawContacts.CONTENT_URI,
          arrayOf(
            ContactsContract.RawContacts.CONTACT_ID,
            ContactsContract.RawContacts.ACCOUNT_NAME,
            ContactsContract.RawContacts.ACCOUNT_TYPE,
          ),
          "${ContactsContract.RawContacts.DELETED} = 0",
          null,
          null,
        )
        ?.use { cursor ->
          val idIdx = cursor.getColumnIndex(ContactsContract.RawContacts.CONTACT_ID)
          val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
          val typeIdx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_TYPE)
          while (cursor.moveToNext()) {
            if (idIdx < 0) continue
            val contactId = cursor.getLong(idIdx)
            val accountName =
              if (nameIdx >= 0) cursor.getString(nameIdx)?.trim()?.takeIf(String::isNotEmpty)
              else null
            val accountType =
              if (typeIdx >= 0) cursor.getString(typeIdx)?.trim()?.takeIf(String::isNotEmpty)
              else null
            val pair = accountType to accountName
            val list = result.getOrPut(contactId) { mutableListOf() }
            if (pair !in list) list.add(pair)
          }
        }
    }
    return result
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

  suspend fun syncDeviceContacts(selectedAccountKeys: Set<String>? = null): Int =
    withContext(Dispatchers.IO) {
      val effectiveKeys =
        selectedAccountKeys ?: privacyPreferences.getCurrentSettings().selectedContactSyncAccounts
      val rawAccountsByContactId = loadRawContactAccountMap()
      var importedCount = 0
      val seenSystemIds = hashSetOf<Long>()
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
            if (!seenSystemIds.add(sysId)) continue
            val name = cursor.getString(nameIdx)?.trim().orEmpty()
            val number = cursor.getString(numIdx)?.trim().orEmpty()
            val starred = cursor.getInt(starIdx) == 1
            val photoUri = cursor.getString(photoIdx)
            if (name.isBlank() || number.isBlank()) continue

            val accounts =
              rawAccountsByContactId[sysId].orEmpty().ifEmpty { listOf(null to null) }
            val matchedAccounts =
              if (effectiveKeys.isEmpty()) accounts
              else
                accounts.filter { (type, acctName) ->
                  ContactSourceAccount.keyFor(type, acctName) in effectiveKeys
                }
            if (matchedAccounts.isEmpty()) continue

            val (preferredType, preferredName) =
              matchedAccounts.minByOrNull { (type, acctName) ->
                ContactSourceAccount.classifyCategory(type, acctName).ordinal
              } ?: (null to null)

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
                  accountName = preferredName,
                  accountType = preferredType,
                )
              )
              importedCount++
            } else if (
              existing.accountName != preferredName || existing.accountType != preferredType
            ) {
              contactDao.updateContact(
                existing.copy(accountName = preferredName, accountType = preferredType)
              )
            }
          }
        }
      importedCount
    }

  private fun insertIntoSystemContacts(contact: ContactEntity): Long? {
    val rawValues = ContentValues()
    val rawContactUri =
      context.contentResolver.insert(ContactsContract.RawContacts.CONTENT_URI, rawValues)
        ?: return null
    val rawContactId = rawContactUri.lastPathSegment?.toLongOrNull() ?: return null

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

    return context.contentResolver
      .query(
        ContactsContract.RawContacts.CONTENT_URI,
        arrayOf(ContactsContract.RawContacts.CONTACT_ID),
        "${ContactsContract.RawContacts._ID} = ?",
        arrayOf(rawContactId.toString()),
        null,
      )
      ?.use { cursor ->
        if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
      }
  }

  suspend fun logCall(log: CallLogEntity): Long = callLogDao.insertLog(log)

  suspend fun persistScreeningVerdict(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    verdict: ScreeningVerdict,
    timestamp: Long = System.currentTimeMillis(),
    forceScreenedDirection: Boolean = false,
  ): Long =
    withContext(Dispatchers.IO) {
      val entity =
        when (verdict) {
          is ScreeningVerdict.Block ->
            CallLogEntity(
              phoneNumber = phoneNumber,
              contactName = verdict.cnapLabel,
              direction = CallDirection.BLOCKED,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = RiskLevel.HIGH,
              blockReason = verdict.reason,
            )
          is ScreeningVerdict.WarnMedium ->
            CallLogEntity(
              phoneNumber = phoneNumber,
              contactName = verdict.cnapLabel,
              direction = CallDirection.SCREENED_CAUTION,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = RiskLevel.CAUTION,
            )
          is ScreeningVerdict.Allow -> {
            val logDirection =
              if (!forceScreenedDirection && verdict.matchedContact != null) CallDirection.INCOMING
              else CallDirection.SCREENED_ALLOWED
            CallLogEntity(
              phoneNumber = phoneNumber,
              contactName = verdict.matchedContact?.name ?: verdict.cnapLabel,
              direction = logDirection,
              timestamp = timestamp,
              cnapLabel = verdict.cnapLabel,
              countryRegion = verdict.countryRegion.ifBlank { null },
              classificationSource = verdict.source,
              screeningReason = verdict.reason,
              stirShakenStatus = stirShakenStatus,
              riskLevel = RiskLevel.SAFE,
            )
          }
        }
      callLogDao.insertLog(entity)
    }

  suspend fun deleteCallLog(id: Long) = callLogDao.deleteLogById(id)

  suspend fun deleteCallLogs(ids: List<Long>) {
    if (ids.isEmpty()) return
    callLogDao.deleteLogsByIds(ids)
  }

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
  ): ScreeningVerdict =
    evaluateIncomingCallDetailed(
        phoneNumber = phoneNumber,
        stirShakenStatus = stirShakenStatus,
        cnapDisplayName = cnapDisplayName,
        currentHourOfDay = currentHourOfDay,
        incrementRuleHits = true,
        useDiagnosticAi = false,
      )
      .verdict

  suspend fun simulateIncomingCallEvaluation(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String? = null,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
  ): ScreeningSimulationResult =
    withContext(Dispatchers.IO) {
      evaluateIncomingCallDetailed(
        phoneNumber = phoneNumber,
        stirShakenStatus = stirShakenStatus,
        cnapDisplayName = cnapDisplayName,
        currentHourOfDay = currentHourOfDay,
        incrementRuleHits = false,
        useDiagnosticAi = true,
      )
    }

  suspend fun evaluateIncomingCallDetailed(
    phoneNumber: String,
    stirShakenStatus: StirShakenStatus,
    cnapDisplayName: String? = null,
    currentHourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY),
    incrementRuleHits: Boolean = true,
    useDiagnosticAi: Boolean = false,
  ): ScreeningSimulationResult {
    val settings = privacyPreferences.getCurrentSettings()
    val cleanNumber = phoneNumber.trim()
    val normalized = normalizePhone(cleanNumber)
    val countryRegion = GeminiCallRiskClassifier.inferCountryRegion(cleanNumber, context)
    val steps = mutableListOf<ScreeningTraceStep>()
    val notMatchedText = context.getString(R.string.sim_detail_not_matched)
    val disabledText = context.getString(R.string.sim_detail_disabled)

    fun finish(verdict: ScreeningVerdict, geminiSummary: String? = null) =
      ScreeningSimulationResult(
        phoneNumber = cleanNumber,
        cnapDisplayName = cnapDisplayName,
        stirShakenStatus = stirShakenStatus,
        countryRegion = countryRegion,
        steps = steps.toList(),
        geminiSummary = geminiSummary,
        verdict = verdict,
      )

    // 1. CHAIN STEP 1: Whitelist / Contacts
    val reputation =
      if (normalized.isNotEmpty()) reputationDao.findByNormalized(normalized)
      else reputationDao.findByNormalized(cleanNumber)
    val contact = findContactByNumber(cleanNumber)

    if (reputation?.status == ReputationStatus.WHITELISTED) {
      val verdict =
        ScreeningVerdict.Allow(
          matchedContact = contact,
          reason = reputation.reason,
          riskLevel = RiskLevel.SAFE,
          source = "WHITELIST",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
          shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = contact != null),
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "WHITELIST_CONTACTS",
          title = context.getString(R.string.sim_stage_whitelist),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_ALLOW,
        )
      )
      return finish(verdict)
    }

    if (contact != null && !contact.isBlocked) {
      val verdict =
        ScreeningVerdict.Allow(
          matchedContact = contact,
          reason = context.getString(R.string.verdict_contact_allowed),
          riskLevel = RiskLevel.SAFE,
          source = "CONTACTS",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName ?: contact.name,
          shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = true),
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "WHITELIST_CONTACTS",
          title = context.getString(R.string.sim_stage_whitelist),
          detail = "${contact.name} — ${verdict.reason}",
          outcome = ScreeningStepOutcome.MATCHED_ALLOW,
        )
      )
      return finish(verdict)
    }

    steps.add(
      ScreeningTraceStep(
        stageKey = "WHITELIST_CONTACTS",
        title = context.getString(R.string.sim_stage_whitelist),
        detail = notMatchedText,
        outcome = ScreeningStepOutcome.PASSED,
      )
    )

    // 2. CHAIN STEP 2: Blacklist / Reported Spam
    if (contact?.isBlocked == true) {
      val verdict =
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_manual_block),
          riskLevel = RiskLevel.HIGH,
          source = "BLOCKED_CONTACT",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "BLACKLIST",
          title = context.getString(R.string.sim_stage_blacklist),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    }

    if (reputation?.status == ReputationStatus.SPAM_REPORTED) {
      val verdict =
        ScreeningVerdict.Block(
          reason = reputation.reason,
          riskLevel = RiskLevel.HIGH,
          source = "REPUTATION_DB",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "BLACKLIST",
          title = context.getString(R.string.sim_stage_blacklist),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    }

    steps.add(
      ScreeningTraceStep(
        stageKey = "BLACKLIST",
        title = context.getString(R.string.sim_stage_blacklist),
        detail = notMatchedText,
        outcome = ScreeningStepOutcome.PASSED,
      )
    )

    // 3. Hidden / Private Number Shield
    val hiddenLabel = context.getString(R.string.hidden_number_label)
    val isHidden =
      cleanNumber.isBlank() ||
        cleanNumber.equals("private", ignoreCase = true) ||
        cleanNumber.equals("privado", ignoreCase = true) ||
        cleanNumber.equals("anonymous", ignoreCase = true) ||
        cleanNumber.equals("unknown", ignoreCase = true) ||
        cleanNumber.equals(hiddenLabel, ignoreCase = true) ||
        normalized.isEmpty()

    if (!settings.blockHiddenNumbers) {
      steps.add(
        ScreeningTraceStep(
          stageKey = "HIDDEN_SHIELD",
          title = context.getString(R.string.sim_stage_hidden),
          detail = disabledText,
          outcome = ScreeningStepOutcome.SKIPPED,
        )
      )
    } else if (isHidden) {
      val verdict =
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_hidden_block),
          riskLevel = RiskLevel.HIGH,
          source = "HIDDEN_SHIELD",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "HIDDEN_SHIELD",
          title = context.getString(R.string.sim_stage_hidden),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    } else {
      steps.add(
        ScreeningTraceStep(
          stageKey = "HIDDEN_SHIELD",
          title = context.getString(R.string.sim_stage_hidden),
          detail = notMatchedText,
          outcome = ScreeningStepOutcome.PASSED,
        )
      )
    }

    // 4. STIR/SHAKEN Anti-Spoofing
    if (!settings.blockFailedStirShaken) {
      steps.add(
        ScreeningTraceStep(
          stageKey = "STIR_SHAKEN",
          title = context.getString(R.string.sim_stage_stir),
          detail = disabledText,
          outcome = ScreeningStepOutcome.SKIPPED,
        )
      )
    } else if (stirShakenStatus == StirShakenStatus.FAILED) {
      val verdict =
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_stir_block),
          riskLevel = RiskLevel.HIGH,
          source = "STIR_SHAKEN",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "STIR_SHAKEN",
          title = context.getString(R.string.sim_stage_stir),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    } else {
      steps.add(
        ScreeningTraceStep(
          stageKey = "STIR_SHAKEN",
          title = context.getString(R.string.sim_stage_stir),
          detail = notMatchedText,
          outcome = ScreeningStepOutcome.PASSED,
        )
      )
    }

    // 5. Custom Smart Block Rules
    val rules = ruleDao.getEnabledRulesOnce()
    for (rule in rules) {
      val matched =
        when (rule.ruleType) {
          RuleType.EXACT -> normalizePhone(rule.pattern) == normalized && normalized.isNotEmpty()
          RuleType.PREFIX -> {
            val pat = rule.pattern.trim().replace(" ", "")
            val normalizedPat = normalizePhone(pat)
            val compactClean = cleanNumber.replace(" ", "")
            val directMatch =
              compactClean.startsWith(pat, ignoreCase = true) ||
                (normalizedPat.isNotEmpty() && normalized.startsWith(normalizedPat))
            val nationalMatch =
              if (!directMatch && !pat.startsWith("+") && normalizedPat.length >= 2 && compactClean.startsWith("+")) {
                val nationalDigits = stripCommonCountryCode(normalized)
                nationalDigits != null && nationalDigits.startsWith(normalizedPat)
              } else {
                false
              }
            directMatch || nationalMatch
          }
          RuleType.INTERNATIONAL -> {
            val pat = rule.pattern.trim()
            cleanNumber.startsWith("+") && !cleanNumber.startsWith(pat)
          }
        }
      if (matched) {
        if (incrementRuleHits) {
          ruleDao.incrementHitCount(rule.id)
        }
        val (verdict, stepOutcome) =
          when (rule.action) {
            RuleAction.ALLOW ->
              ScreeningVerdict.Allow(
                matchedContact = contact,
                reason = context.getString(R.string.verdict_rule_allow, rule.label),
                riskLevel = RiskLevel.SAFE,
                source = "RULE_ALLOW",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
                shouldAutoRecord = shouldAutoRecord(settings, contact, isKnown = contact != null),
              ) to ScreeningStepOutcome.MATCHED_ALLOW
            RuleAction.SCREEN_CAUTION ->
              ScreeningVerdict.WarnMedium(
                reason = context.getString(R.string.verdict_rule_caution, rule.label),
                riskLevel = RiskLevel.CAUTION,
                source = "RULE_CAUTION",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              ) to ScreeningStepOutcome.MATCHED_CAUTION
            RuleAction.REJECT ->
              ScreeningVerdict.Block(
                reason = context.getString(R.string.verdict_rule_block, rule.label),
                matchedRuleId = rule.id,
                riskLevel = RiskLevel.HIGH,
                source = "RULE_BLOCK",
                countryRegion = countryRegion,
                cnapLabel = cnapDisplayName,
              ) to ScreeningStepOutcome.MATCHED_BLOCK
          }
        val detailReason =
          when (verdict) {
            is ScreeningVerdict.Allow -> verdict.reason
            is ScreeningVerdict.WarnMedium -> verdict.reason
            is ScreeningVerdict.Block -> verdict.reason
          }
        steps.add(
          ScreeningTraceStep(
            stageKey = "CUSTOM_RULES",
            title = context.getString(R.string.sim_stage_rules),
            detail = detailReason,
            outcome = stepOutcome,
          )
        )
        return finish(verdict)
      }
    }

    steps.add(
      ScreeningTraceStep(
        stageKey = "CUSTOM_RULES",
        title = context.getString(R.string.sim_stage_rules),
        detail = notMatchedText,
        outcome = ScreeningStepOutcome.PASSED,
      )
    )

    // 6. International Unknown Prefix Filter
    if (!settings.blockInternationalUnknown) {
      steps.add(
        ScreeningTraceStep(
          stageKey = "INTERNATIONAL_SHIELD",
          title = context.getString(R.string.sim_stage_international),
          detail = disabledText,
          outcome = ScreeningStepOutcome.SKIPPED,
        )
      )
    } else if (isUnknownInternationalNumber(cleanNumber)) {
      val verdict =
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_intl_unknown),
          riskLevel = RiskLevel.HIGH,
          source = "INTERNATIONAL_SHIELD",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "INTERNATIONAL_SHIELD",
          title = context.getString(R.string.sim_stage_international),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    } else {
      steps.add(
        ScreeningTraceStep(
          stageKey = "INTERNATIONAL_SHIELD",
          title = context.getString(R.string.sim_stage_international),
          detail = notMatchedText,
          outcome = ScreeningStepOutcome.PASSED,
        )
      )
    }

    // 7. Quiet Hours for Unknown Callers
    if (!settings.quietHoursEnabled) {
      steps.add(
        ScreeningTraceStep(
          stageKey = "QUIET_HOURS",
          title = context.getString(R.string.sim_stage_quiet_hours),
          detail = disabledText,
          outcome = ScreeningStepOutcome.SKIPPED,
        )
      )
    } else if (
      isWithinQuietHours(
        currentHourOfDay,
        settings.quietHoursStartHour,
        settings.quietHoursEndHour,
      )
    ) {
      val verdict =
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_quiet_hours),
          riskLevel = RiskLevel.HIGH,
          source = "QUIET_HOURS",
          countryRegion = countryRegion,
          cnapLabel = cnapDisplayName,
        )
      steps.add(
        ScreeningTraceStep(
          stageKey = "QUIET_HOURS",
          title = context.getString(R.string.sim_stage_quiet_hours),
          detail = verdict.reason,
          outcome = ScreeningStepOutcome.MATCHED_BLOCK,
        )
      )
      return finish(verdict)
    } else {
      steps.add(
        ScreeningTraceStep(
          stageKey = "QUIET_HOURS",
          title = context.getString(R.string.sim_stage_quiet_hours),
          detail = context.getString(R.string.sim_detail_quiet_outside),
          outcome = ScreeningStepOutcome.PASSED,
        )
      )
    }

    // 8. Smart Evaluation (Gemini AI <= 1.5s + Local Metadata / Reputation Heuristic)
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
      if (useDiagnosticAi) {
        val diagnosticResult =
          try {
            aiClassifier.evaluateForDiagnostics(metadata, settings.geminiApiKey)
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (t: Throwable) {
            Result.failure(if (t is Exception) t else RuntimeException(t.message ?: t.javaClass.simpleName, t))
          }
        val aiResult = diagnosticResult.getOrNull()
        if (aiResult != null) {
          val verdict =
            mapClassificationToVerdict(
              riskLevel = aiResult.riskLevel,
              reason = aiResult.reason,
              source = "GEMINI_AI",
              countryRegion = countryRegion,
              cnapDisplayName = cnapDisplayName,
              settings = settings,
            )
          val summary = "${aiResult.category} • ${aiResult.reason}"
          steps.add(
            ScreeningTraceStep(
              stageKey = "GEMINI_AI",
              title = context.getString(R.string.sim_stage_gemini),
              detail = summary,
              outcome = outcomeForVerdict(verdict),
            )
          )
          return finish(verdict, geminiSummary = summary)
        } else {
          val err = diagnosticResult.exceptionOrNull()
          if (err is NoGeminiApiKeyException) {
            steps.add(
              ScreeningTraceStep(
                stageKey = "GEMINI_AI",
                title = context.getString(R.string.sim_stage_gemini),
                detail = context.getString(R.string.sim_detail_gemini_no_key_offline),
                outcome = ScreeningStepOutcome.SKIPPED,
              )
            )
          } else {
            val errDetail = err?.localizedMessage ?: context.getString(R.string.ai_error_generic)
            steps.add(
              ScreeningTraceStep(
                stageKey = "GEMINI_AI",
                title = context.getString(R.string.sim_stage_gemini),
                detail = context.getString(R.string.sim_detail_gemini_fallback, errDetail),
                outcome = ScreeningStepOutcome.ERROR,
              )
            )
          }
        }
      } else {
        val aiResult =
          try {
            aiClassifier.classifyForCallScreening(metadata, settings.geminiApiKey)
          } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
          } catch (t: Throwable) {
            null
          }
        if (aiResult != null) {
          val verdict =
            mapClassificationToVerdict(
              riskLevel = aiResult.riskLevel,
              reason = aiResult.reason,
              source = "GEMINI_AI",
              countryRegion = countryRegion,
              cnapDisplayName = cnapDisplayName,
              settings = settings,
            )
          val summary = "${aiResult.category} • ${aiResult.reason}"
          steps.add(
            ScreeningTraceStep(
              stageKey = "GEMINI_AI",
              title = context.getString(R.string.sim_stage_gemini),
              detail = summary,
              outcome = outcomeForVerdict(verdict),
            )
          )
          return finish(verdict, geminiSummary = summary)
        }
      }
    } else {
      steps.add(
        ScreeningTraceStep(
          stageKey = "GEMINI_AI",
          title = context.getString(R.string.sim_stage_gemini),
          detail = context.getString(R.string.sim_detail_gemini_disabled),
          outcome = ScreeningStepOutcome.SKIPPED,
        )
      )
    }

    // Deterministic fallback if offline, disabled, or >1.5s Gemini timeout
    val fallbackVerdict = evaluateHeuristicFallback(metadata, settings)
    val fallbackDetail =
      when (fallbackVerdict) {
        is ScreeningVerdict.Allow -> fallbackVerdict.reason
        is ScreeningVerdict.WarnMedium -> fallbackVerdict.reason
        is ScreeningVerdict.Block -> fallbackVerdict.reason
      }
    steps.add(
      ScreeningTraceStep(
        stageKey = "LOCAL_HEURISTIC",
        title = context.getString(R.string.sim_stage_heuristic),
        detail = fallbackDetail,
        outcome = outcomeForVerdict(fallbackVerdict),
      )
    )
    return finish(fallbackVerdict)
  }

  private fun outcomeForVerdict(verdict: ScreeningVerdict): ScreeningStepOutcome =
    when (verdict) {
      is ScreeningVerdict.Block -> ScreeningStepOutcome.MATCHED_BLOCK
      is ScreeningVerdict.WarnMedium -> ScreeningStepOutcome.MATCHED_CAUTION
      is ScreeningVerdict.Allow -> ScreeningStepOutcome.MATCHED_ALLOW
    }

  private fun isUnknownInternationalNumber(cleanNumber: String): Boolean {
    val compact = cleanNumber.replace(" ", "")
    if (!compact.startsWith("+") && !compact.startsWith("00")) return false
    val normalizedPlus = if (compact.startsWith("00")) "+${compact.drop(2)}" else compact
    return !normalizedPlus.startsWith("+34") && !normalizedPlus.startsWith("+1")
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

    return classifier.evaluateForDiagnostics(metadata, settings.geminiApiKey).map { aiResult ->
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
    val compactPhone = metadata.phoneNumber.trim().replace(" ", "")
    val normalized = normalizePhone(compactPhone)
    val nationalDigits = stripCommonCountryCode(normalized)
    val cnapLower = metadata.cnapDisplayName.orEmpty().lowercase()
    val suspiciousCnap =
      listOf(
          "spam",
          "telemarket",
          "oferta",
          "promo",
          "survey",
          "encuesta",
          "ventas",
          "scam",
          "fibra",
          "telecom",
          "comercial",
          "seguro",
          "prestamo",
          "préstamo",
          "cobro",
          "marketing",
        )
        .any { cnapLower.contains(it) }
    val highRiskTollPrefixes = listOf("803", "806", "807", "905")
    val suspiciousCommercialPrefixes = listOf("900", "901", "902", "800")

    val matchesHighRiskPrefix =
      highRiskTollPrefixes.any { prefix ->
        normalized.startsWith(prefix) || (nationalDigits != null && nationalDigits.startsWith(prefix))
      }
    val matchesCommercialPrefix =
      suspiciousCommercialPrefixes.any { prefix ->
        compactPhone.startsWith(prefix) ||
          normalized.startsWith(prefix) ||
          (nationalDigits != null && nationalDigits.startsWith(prefix))
      }
    val unknownIntl = isUnknownInternationalNumber(compactPhone)

    return when {
      matchesHighRiskPrefix || metadata.recentCallCount24h >= 5 ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.HIGH,
          reason = context.getString(R.string.verdict_spam_pattern),
          source = "LOCAL_REPUTATION",
          countryRegion = metadata.countryRegion,
          cnapDisplayName = metadata.cnapDisplayName,
          settings = settings,
        )
      settings.blockInternationalUnknown && unknownIntl ->
        ScreeningVerdict.Block(
          reason = context.getString(R.string.verdict_intl_unknown),
          riskLevel = RiskLevel.HIGH,
          source = "INTERNATIONAL_SHIELD",
          countryRegion = metadata.countryRegion,
          cnapLabel = metadata.cnapDisplayName,
        )
      unknownIntl ||
        suspiciousCnap ||
        matchesCommercialPrefix ||
        (metadata.stirShakenStatus == StirShakenStatus.NOT_VERIFIED && settings.warnMediumRisk) ->
        mapClassificationToVerdict(
          riskLevel = RiskLevel.CAUTION,
          reason =
            if (unknownIntl) context.getString(R.string.verdict_intl_unknown)
            else context.getString(R.string.verdict_medium_suspicious),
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
    private val COMMON_COUNTRY_CODES =
      listOf(
        "351",
        "353",
        "358",
        "372",
        "380",
        "420",
        "593",
        "598",
        "34",
        "33",
        "39",
        "44",
        "49",
        "31",
        "32",
        "41",
        "43",
        "46",
        "47",
        "48",
        "51",
        "52",
        "54",
        "55",
        "56",
        "57",
        "58",
        "61",
        "81",
        "82",
        "86",
        "91",
        "1",
        "7",
      )

    fun normalizePhone(phone: String): String {
      return phone.filter { it.isDigit() }
    }

    fun stripCommonCountryCode(normalizedDigits: String): String? {
      if (normalizedDigits.length < 8) return null
      val code = COMMON_COUNTRY_CODES.firstOrNull { normalizedDigits.startsWith(it) } ?: return null
      val national = normalizedDigits.removePrefix(code)
      return national.takeIf { it.length >= 6 }
    }
  }
}
