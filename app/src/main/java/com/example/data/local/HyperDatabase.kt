package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class HyperTypeConverters {
  @TypeConverter fun fromCallDirection(value: CallDirection): String = value.name

  @TypeConverter fun toCallDirection(value: String): CallDirection = CallDirection.valueOf(value)

  @TypeConverter fun fromStirShakenStatus(value: StirShakenStatus): String = value.name

  @TypeConverter
  fun toStirShakenStatus(value: String): StirShakenStatus = StirShakenStatus.valueOf(value)

  @TypeConverter fun fromRiskLevel(value: RiskLevel): String = value.name

  @TypeConverter fun toRiskLevel(value: String): RiskLevel = RiskLevel.valueOf(value)

  @TypeConverter fun fromRuleType(value: RuleType): String = value.name

  @TypeConverter fun toRuleType(value: String): RuleType = RuleType.valueOf(value)

  @TypeConverter fun fromRuleAction(value: RuleAction): String = value.name

  @TypeConverter fun toRuleAction(value: String): RuleAction = RuleAction.valueOf(value)

  @TypeConverter fun fromReputationStatus(value: ReputationStatus): String = value.name

  @TypeConverter
  fun toReputationStatus(value: String): ReputationStatus = ReputationStatus.valueOf(value)
}

@Database(
  entities = [
    ContactEntity::class,
    CallLogEntity::class,
    CallRecordingEntity::class,
    SmartBlockRuleEntity::class,
    SpamReputationEntity::class,
  ],
  version = 2,
  exportSchema = false,
)
@TypeConverters(HyperTypeConverters::class)
abstract class HyperDatabase : RoomDatabase() {
  abstract fun contactDao(): ContactDao

  abstract fun callLogDao(): CallLogDao

  abstract fun callRecordingDao(): CallRecordingDao

  abstract fun smartBlockRuleDao(): SmartBlockRuleDao

  abstract fun spamReputationDao(): SpamReputationDao

  companion object {
    @Volatile private var INSTANCE: HyperDatabase? = null

    @Suppress("DEPRECATION")
    fun getInstance(context: Context): HyperDatabase {
      return INSTANCE
        ?: synchronized(this) {
          INSTANCE
            ?: Room.databaseBuilder(
                context.applicationContext,
                HyperDatabase::class.java,
                "hypercontacts_db",
              )
              .fallbackToDestructiveMigration()
              .build()
              .also { INSTANCE = it }
        }
    }
  }
}
