package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ContactDao {
  @Query("SELECT * FROM contacts ORDER BY name COLLATE NOCASE ASC")
  fun observeAllContacts(): Flow<List<ContactEntity>>

  @Query("SELECT * FROM contacts WHERE id = :id")
  fun observeContactById(id: Long): Flow<ContactEntity?>

  @Query("SELECT * FROM contacts WHERE id = :id")
  suspend fun getContactById(id: Long): ContactEntity?

  @Query("SELECT * FROM contacts")
  suspend fun getAllContactsOnce(): List<ContactEntity>

  @Query("SELECT * FROM contacts WHERE systemContactId = :systemId LIMIT 1")
  suspend fun findBySystemId(systemId: Long): ContactEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertContact(contact: ContactEntity): Long

  @Update
  suspend fun updateContact(contact: ContactEntity)

  @Query("DELETE FROM contacts WHERE id = :id")
  suspend fun deleteContactById(id: Long)
}

@Dao
interface CallLogDao {
  @Query("SELECT * FROM call_logs ORDER BY timestamp DESC")
  fun observeAllLogs(): Flow<List<CallLogEntity>>

  @Query("SELECT * FROM call_logs WHERE phoneNumber = :number ORDER BY timestamp DESC")
  fun observeLogsForNumber(number: String): Flow<List<CallLogEntity>>

  @Query("SELECT COUNT(*) FROM call_logs WHERE phoneNumber = :number AND timestamp >= :sinceMillis")
  suspend fun countRecentCallsSince(number: String, sinceMillis: Long): Int

  @Query(
    "UPDATE call_logs SET direction = :newDirection, riskLevel = :newRisk, blockReason = :reason WHERE phoneNumber = :number"
  )
  suspend fun updateReputationForNumber(
    number: String,
    newDirection: CallDirection,
    newRisk: RiskLevel,
    reason: String,
  )

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertLog(log: CallLogEntity): Long

  @Query("DELETE FROM call_logs WHERE id = :id")
  suspend fun deleteLogById(id: Long)

  @Query("DELETE FROM call_logs WHERE id IN (:ids)")
  suspend fun deleteLogsByIds(ids: List<Long>)

  @Query("DELETE FROM call_logs")
  suspend fun clearAllLogs()
}

@Dao
interface SpamReputationDao {
  @Query("SELECT * FROM spam_reputation ORDER BY updatedAt DESC")
  fun observeAllReputation(): Flow<List<SpamReputationEntity>>

  @Query("SELECT * FROM spam_reputation WHERE normalizedNumber = :normalized LIMIT 1")
  suspend fun findByNormalized(normalized: String): SpamReputationEntity?

  @Query("SELECT * FROM spam_reputation")
  suspend fun getAllOnce(): List<SpamReputationEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsert(entry: SpamReputationEntity)

  @Query("DELETE FROM spam_reputation WHERE normalizedNumber = :normalized")
  suspend fun deleteByNormalized(normalized: String)
}

@Dao
interface CallRecordingDao {
  @Query("SELECT * FROM call_recordings ORDER BY timestamp DESC")
  fun observeAllRecordings(): Flow<List<CallRecordingEntity>>

  @Query("SELECT * FROM call_recordings WHERE phoneNumber = :number ORDER BY timestamp DESC")
  fun observeRecordingsForNumber(number: String): Flow<List<CallRecordingEntity>>

  @Query("SELECT * FROM call_recordings WHERE timestamp < :cutoffMillis")
  suspend fun getRecordingsOlderThan(cutoffMillis: Long): List<CallRecordingEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRecording(recording: CallRecordingEntity): Long

  @Update
  suspend fun updateRecording(recording: CallRecordingEntity)

  @Query("DELETE FROM call_recordings WHERE id = :id")
  suspend fun deleteRecordingById(id: Long)
}

@Dao
interface SmartBlockRuleDao {
  @Query("SELECT * FROM smart_block_rules ORDER BY createdAt DESC")
  fun observeAllRules(): Flow<List<SmartBlockRuleEntity>>

  @Query("SELECT * FROM smart_block_rules WHERE isEnabled = 1")
  suspend fun getEnabledRulesOnce(): List<SmartBlockRuleEntity>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRule(rule: SmartBlockRuleEntity): Long

  @Update
  suspend fun updateRule(rule: SmartBlockRuleEntity)

  @Query("UPDATE smart_block_rules SET hitCount = hitCount + 1 WHERE id = :ruleId")
  suspend fun incrementHitCount(ruleId: Long)

  @Query("DELETE FROM smart_block_rules WHERE id = :id")
  suspend fun deleteRuleById(id: Long)
}
