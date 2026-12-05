package com.example.data.repository

import com.example.data.local.CallLogEntity
import com.example.data.local.ContactEntity
import com.example.data.local.StirShakenStatus

enum class ContactSourceCategory {
  GOOGLE,
  PHONE_LOCAL,
  SIM,
  WHATSAPP,
  OTHER,
}

data class ContactSourceAccount(
  val accountKey: String,
  val accountName: String?,
  val accountType: String?,
  val category: ContactSourceCategory,
  val contactCount: Int = 0,
) {
  companion object {
    const val LOCAL_ACCOUNT_KEY = "__local__"

    fun keyFor(accountType: String?, accountName: String?): String {
      val cleanType = accountType?.trim().orEmpty()
      val cleanName = accountName?.trim().orEmpty()
      return if (cleanType.isEmpty() && cleanName.isEmpty()) {
        LOCAL_ACCOUNT_KEY
      } else {
        "$cleanType|$cleanName"
      }
    }

    fun keyFor(contact: ContactEntity): String =
      keyFor(contact.accountType, contact.accountName)

    fun classifyCategory(accountType: String?, accountName: String?): ContactSourceCategory {
      val typeLower = accountType?.trim()?.lowercase().orEmpty()
      val nameLower = accountName?.trim()?.lowercase().orEmpty()
      return when {
        typeLower == "com.google" || typeLower.contains("google") -> ContactSourceCategory.GOOGLE
        typeLower.contains("whatsapp") -> ContactSourceCategory.WHATSAPP
        typeLower.contains("sim") ||
          typeLower.contains("icc") ||
          typeLower.contains("usim") ||
          nameLower == "sim" ||
          nameLower.startsWith("sim ") -> ContactSourceCategory.SIM
        typeLower.isEmpty() ||
          typeLower.contains("local") ||
          typeLower.contains("phone") ||
          typeLower.contains("device") ||
          typeLower.contains("xiaomi") ||
          typeLower.contains("miui") ||
          nameLower == "phone" ||
          nameLower == "local" -> ContactSourceCategory.PHONE_LOCAL
        else -> ContactSourceCategory.OTHER
      }
    }
  }
}

data class ContactDeleteResult(
  val deletedLocal: Boolean,
  val deletedFromSystem: Boolean,
)

enum class ScreeningStepOutcome {
  PASSED,
  MATCHED_ALLOW,
  MATCHED_CAUTION,
  MATCHED_BLOCK,
  SKIPPED,
  ERROR,
}

data class ScreeningTraceStep(
  val stageKey: String,
  val title: String,
  val detail: String,
  val outcome: ScreeningStepOutcome,
)

data class ScreeningSimulationResult(
  val phoneNumber: String,
  val cnapDisplayName: String?,
  val stirShakenStatus: StirShakenStatus,
  val countryRegion: String,
  val steps: List<ScreeningTraceStep>,
  val geminiSummary: String?,
  val verdict: ScreeningVerdict,
  val timestamp: Long = System.currentTimeMillis(),
)

data class FilteredHistoryGroup(
  val groupKey: String,
  val phoneNumber: String,
  val displayName: String?,
  val countryRegion: String?,
  val latestEvent: CallLogEntity,
  val latestTimestamp: Long,
  val events: List<CallLogEntity>,
) {
  val attemptCount: Int
    get() = events.size
}

fun groupFilteredHistoryLogs(logs: List<CallLogEntity>): List<FilteredHistoryGroup> {
  if (logs.isEmpty()) return emptyList()
  return logs
    .groupBy { log ->
      HyperContactsRepository.normalizePhone(log.phoneNumber).ifEmpty {
        log.phoneNumber.trim().lowercase()
      }
    }
    .map { (groupKey, groupLogs) ->
      val sortedEvents =
        groupLogs.sortedWith(
          compareByDescending<CallLogEntity> { it.timestamp }.thenByDescending { it.id }
        )
      val latest = sortedEvents.first()
      val displayName =
        sortedEvents.firstNotNullOfOrNull { it.contactName?.trim()?.takeIf(String::isNotEmpty) }
          ?: sortedEvents.firstNotNullOfOrNull { it.cnapLabel?.trim()?.takeIf(String::isNotEmpty) }
      val region =
        sortedEvents.firstNotNullOfOrNull { it.countryRegion?.trim()?.takeIf(String::isNotEmpty) }
      FilteredHistoryGroup(
        groupKey = groupKey,
        phoneNumber = latest.phoneNumber,
        displayName = displayName,
        countryRegion = region,
        latestEvent = latest,
        latestTimestamp = latest.timestamp,
        events = sortedEvents,
      )
    }
    .sortedWith(
      compareByDescending<FilteredHistoryGroup> { it.latestTimestamp }
        .thenByDescending { it.latestEvent.id }
    )
}
