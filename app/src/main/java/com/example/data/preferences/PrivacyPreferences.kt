package com.example.data.preferences

import android.content.Context
import androidx.annotation.StringRes
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.privacyDataStore: DataStore<Preferences> by
  preferencesDataStore(name = "hyper_privacy_prefs")

enum class AutoRecordMode(@StringRes val labelRes: Int) {
  OFF(R.string.autorecord_off),
  UNKNOWN_ONLY(R.string.autorecord_unknown),
  ALL(R.string.autorecord_all),
  SELECTED_CONTACTS(R.string.autorecord_selected),
}

data class PrivacySettings(
  val aiScreeningEnabled: Boolean = true,
  val autoBlockHighRisk: Boolean = true,
  val warnMediumRisk: Boolean = true,
  val blockHiddenNumbers: Boolean = true,
  val blockFailedStirShaken: Boolean = true,
  val blockInternationalUnknown: Boolean = false,
  val quietHoursEnabled: Boolean = false,
  val quietHoursStartHour: Int = 22,
  val quietHoursEndHour: Int = 7,
  val allowVipInQuietHours: Boolean = true,
  val autoRecordMode: AutoRecordMode = AutoRecordMode.OFF,
  val recordConsentPrompt: Boolean = true,
  val autoDeleteDays: Int = 30,
  val vaultLockEnabled: Boolean = false,
  val vaultPin: String = "",
  val vaultBiometricEnabled: Boolean = false,
  val selectedContactSyncAccounts: Set<String> = emptySet(),
  val geminiApiKey: String = "",
)

class PrivacyPreferences(private val context: Context) {

  private object Keys {
    val AI_SCREENING_ENABLED = booleanPreferencesKey("ai_screening_enabled")
    val AUTO_BLOCK_HIGH_RISK = booleanPreferencesKey("auto_block_high_risk")
    val WARN_MEDIUM_RISK = booleanPreferencesKey("warn_medium_risk")
    val BLOCK_HIDDEN = booleanPreferencesKey("block_hidden")
    val BLOCK_FAILED_STIR = booleanPreferencesKey("block_failed_stir")
    val BLOCK_INTERNATIONAL = booleanPreferencesKey("block_international")
    val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
    val QUIET_START_HOUR = intPreferencesKey("quiet_start_hour")
    val QUIET_END_HOUR = intPreferencesKey("quiet_end_hour")
    val ALLOW_VIP_QUIET = booleanPreferencesKey("allow_vip_quiet")
    val AUTO_RECORD_MODE = stringPreferencesKey("auto_record_mode")
    val RECORD_CONSENT_PROMPT = booleanPreferencesKey("record_consent_prompt")
    val AUTO_DELETE_DAYS = intPreferencesKey("auto_delete_days")
    val VAULT_LOCK_ENABLED = booleanPreferencesKey("vault_lock_enabled")
    val VAULT_PIN = stringPreferencesKey("vault_pin")
    val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
    val SELECTED_CONTACT_SYNC_ACCOUNTS = stringSetPreferencesKey("selected_contact_sync_accounts")
    val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
  }

  val settingsFlow: Flow<PrivacySettings> =
    context.privacyDataStore.data.map { prefs ->
      val modeName = prefs[Keys.AUTO_RECORD_MODE] ?: AutoRecordMode.OFF.name
      val mode =
        runCatching { AutoRecordMode.valueOf(modeName) }.getOrDefault(AutoRecordMode.OFF)
      PrivacySettings(
        aiScreeningEnabled = prefs[Keys.AI_SCREENING_ENABLED] ?: true,
        autoBlockHighRisk = prefs[Keys.AUTO_BLOCK_HIGH_RISK] ?: true,
        warnMediumRisk = prefs[Keys.WARN_MEDIUM_RISK] ?: true,
        blockHiddenNumbers = prefs[Keys.BLOCK_HIDDEN] ?: true,
        blockFailedStirShaken = prefs[Keys.BLOCK_FAILED_STIR] ?: true,
        blockInternationalUnknown = prefs[Keys.BLOCK_INTERNATIONAL] ?: false,
        quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
        quietHoursStartHour = prefs[Keys.QUIET_START_HOUR] ?: 22,
        quietHoursEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
        allowVipInQuietHours = prefs[Keys.ALLOW_VIP_QUIET] ?: true,
        autoRecordMode = mode,
        recordConsentPrompt = prefs[Keys.RECORD_CONSENT_PROMPT] ?: true,
        autoDeleteDays = prefs[Keys.AUTO_DELETE_DAYS] ?: 30,
        vaultLockEnabled = prefs[Keys.VAULT_LOCK_ENABLED] ?: false,
        vaultPin = prefs[Keys.VAULT_PIN] ?: "",
        vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: false,
        selectedContactSyncAccounts = prefs[Keys.SELECTED_CONTACT_SYNC_ACCOUNTS] ?: emptySet(),
        geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
      )
    }

  suspend fun getCurrentSettings(): PrivacySettings = settingsFlow.first()

  suspend fun updateSettings(transform: (PrivacySettings) -> PrivacySettings) {
    context.privacyDataStore.edit { prefs ->
      val current =
        PrivacySettings(
          aiScreeningEnabled = prefs[Keys.AI_SCREENING_ENABLED] ?: true,
          autoBlockHighRisk = prefs[Keys.AUTO_BLOCK_HIGH_RISK] ?: true,
          warnMediumRisk = prefs[Keys.WARN_MEDIUM_RISK] ?: true,
          blockHiddenNumbers = prefs[Keys.BLOCK_HIDDEN] ?: true,
          blockFailedStirShaken = prefs[Keys.BLOCK_FAILED_STIR] ?: true,
          blockInternationalUnknown = prefs[Keys.BLOCK_INTERNATIONAL] ?: false,
          quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
          quietHoursStartHour = prefs[Keys.QUIET_START_HOUR] ?: 22,
          quietHoursEndHour = prefs[Keys.QUIET_END_HOUR] ?: 7,
          allowVipInQuietHours = prefs[Keys.ALLOW_VIP_QUIET] ?: true,
          autoRecordMode =
            runCatching {
                AutoRecordMode.valueOf(
                  prefs[Keys.AUTO_RECORD_MODE] ?: AutoRecordMode.OFF.name
                )
              }
              .getOrDefault(AutoRecordMode.OFF),
          autoDeleteDays = prefs[Keys.AUTO_DELETE_DAYS] ?: 30,
          recordConsentPrompt = prefs[Keys.RECORD_CONSENT_PROMPT] ?: true,
          vaultLockEnabled = prefs[Keys.VAULT_LOCK_ENABLED] ?: false,
          vaultPin = prefs[Keys.VAULT_PIN] ?: "",
          vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: false,
          selectedContactSyncAccounts = prefs[Keys.SELECTED_CONTACT_SYNC_ACCOUNTS] ?: emptySet(),
          geminiApiKey = prefs[Keys.GEMINI_API_KEY] ?: "",
        )
      val next = transform(current)
      prefs[Keys.AI_SCREENING_ENABLED] = next.aiScreeningEnabled
      prefs[Keys.AUTO_BLOCK_HIGH_RISK] = next.autoBlockHighRisk
      prefs[Keys.WARN_MEDIUM_RISK] = next.warnMediumRisk
      prefs[Keys.BLOCK_HIDDEN] = next.blockHiddenNumbers
      prefs[Keys.BLOCK_FAILED_STIR] = next.blockFailedStirShaken
      prefs[Keys.BLOCK_INTERNATIONAL] = next.blockInternationalUnknown
      prefs[Keys.QUIET_HOURS_ENABLED] = next.quietHoursEnabled
      prefs[Keys.QUIET_START_HOUR] = next.quietHoursStartHour
      prefs[Keys.QUIET_END_HOUR] = next.quietHoursEndHour
      prefs[Keys.ALLOW_VIP_QUIET] = next.allowVipInQuietHours
      prefs[Keys.AUTO_RECORD_MODE] = next.autoRecordMode.name
      prefs[Keys.RECORD_CONSENT_PROMPT] = next.recordConsentPrompt
      prefs[Keys.AUTO_DELETE_DAYS] = next.autoDeleteDays
      prefs[Keys.VAULT_LOCK_ENABLED] = next.vaultLockEnabled
      prefs[Keys.VAULT_PIN] = next.vaultPin
      prefs[Keys.VAULT_BIOMETRIC_ENABLED] = next.vaultBiometricEnabled
      prefs[Keys.SELECTED_CONTACT_SYNC_ACCOUNTS] = next.selectedContactSyncAccounts
      prefs[Keys.GEMINI_API_KEY] = next.geminiApiKey.trim()
    }
  }
}
