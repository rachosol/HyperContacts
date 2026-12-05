package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "contacts")
data class ContactEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val systemContactId: Long? = null,
  val name: String,
  val phoneNumber: String,
  val secondaryPhone: String = "",
  val email: String = "",
  val company: String = "",
  val notes: String = "",
  val avatarUri: String? = null,
  val avatarAccentIndex: Int = 0,
  val isFavorite: Boolean = false,
  val isVipBypassDnd: Boolean = false,
  val autoRecord: Boolean = false,
  val isBlocked: Boolean = false,
  val accountName: String? = null,
  val accountType: String? = null,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

enum class CallDirection {
  INCOMING,
  OUTGOING,
  MISSED,
  SCREENED_ALLOWED,
  SCREENED_CAUTION,
  BLOCKED,
}

enum class StirShakenStatus {
  PASSED,
  FAILED,
  NOT_VERIFIED,
}

enum class RiskLevel {
  SAFE,
  CAUTION,
  HIGH,
}

enum class ReputationStatus {
  WHITELISTED,
  SPAM_REPORTED,
}

@Entity(tableName = "spam_reputation")
data class SpamReputationEntity(
  @PrimaryKey val normalizedNumber: String,
  val phoneNumber: String,
  val status: ReputationStatus,
  val reason: String,
  val reportCount: Int = 1,
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "call_logs")
data class CallLogEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val contactName: String? = null,
  val direction: CallDirection,
  val timestamp: Long = System.currentTimeMillis(),
  val durationSeconds: Int = 0,
  val cnapLabel: String? = null,
  val countryRegion: String? = null,
  val classificationSource: String? = null,
  val screeningReason: String? = null,
  val stirShakenStatus: StirShakenStatus = StirShakenStatus.NOT_VERIFIED,
  val riskLevel: RiskLevel = RiskLevel.SAFE,
  val blockReason: String? = null,
  val recordingId: Long? = null,
)

@Entity(tableName = "call_recordings")
data class CallRecordingEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val phoneNumber: String,
  val contactName: String? = null,
  val filePath: String,
  val durationSeconds: Int,
  val fileSizeBytes: Long,
  val timestamp: Long = System.currentTimeMillis(),
  val transcript: String = "",
  val isProtected: Boolean = true,
  val consentAnnounced: Boolean = false,
)

enum class RuleType {
  EXACT,
  PREFIX,
  INTERNATIONAL,
}

enum class RuleAction {
  REJECT,
  SCREEN_CAUTION,
  ALLOW,
}

@Entity(tableName = "smart_block_rules")
data class SmartBlockRuleEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val label: String,
  val pattern: String,
  val ruleType: RuleType,
  val action: RuleAction = RuleAction.REJECT,
  val isEnabled: Boolean = true,
  val hitCount: Int = 0,
  val createdAt: Long = System.currentTimeMillis(),
)
