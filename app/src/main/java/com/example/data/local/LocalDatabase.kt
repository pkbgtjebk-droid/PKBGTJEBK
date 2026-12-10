package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.core.i18n.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "kas_organisasi_prefs")

data class AppPreferences(
    val language: AppLanguage = AppLanguage.ID,
    val darkTheme: Boolean = false,
    val selectedOrgId: String = "",
    val autoBackupEnabled: Boolean = true,
    val lastAutoBackupMillis: Long = 0L
)

class UserPrefsStore(private val context: Context) {
    private val keyLang = stringPreferencesKey("language")
    private val keyDark = booleanPreferencesKey("dark_theme")
    private val keyOrgId = stringPreferencesKey("selected_org_id")
    private val keyAutoBackup = booleanPreferencesKey("auto_backup_enabled")
    private val keyLastBackup = longPreferencesKey("last_auto_backup_millis")

    val preferencesFlow: Flow<AppPreferences> = context.dataStore.data.map { prefs ->
        AppPreferences(
            language = AppLanguage.fromCode(prefs[keyLang]),
            darkTheme = prefs[keyDark] ?: false,
            selectedOrgId = prefs[keyOrgId] ?: "",
            autoBackupEnabled = prefs[keyAutoBackup] ?: true,
            lastAutoBackupMillis = prefs[keyLastBackup] ?: 0L
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[keyLang] = language.code }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[keyDark] = enabled }
    }

    suspend fun setSelectedOrgId(orgId: String) {
        context.dataStore.edit { it[keyOrgId] = orgId }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { it[keyAutoBackup] = enabled }
    }

    suspend fun setLastAutoBackupMillis(millis: Long) {
        context.dataStore.edit { it[keyLastBackup] = millis }
    }
}

@Entity(tableName = "offline_queue")
data class OfflineQueueEntity(
    @PrimaryKey val clientUuid: String,
    val orgId: String,
    val userId: String,
    val entityKind: String, // TRANSACTION_DRAFT | REQUEST_DRAFT
    val title: String,
    val amount: Long,
    val payloadJson: String,
    val syncStatus: String, // PENDING | CONFLICT | SYNCED
    val conflictReason: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_records")
data class BackupRecordEntity(
    @PrimaryKey val backupId: String,
    val orgId: String,
    val orgName: String,
    val fileName: String,
    val filePath: String,
    val itemCount: Int,
    val backupType: String, // AUTO_DAILY | MANUAL
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface OfflineQueueDao {
    @Query("SELECT * FROM offline_queue WHERE orgId = :orgId AND userId = :userId ORDER BY createdAtMillis DESC")
    fun observeForOrg(orgId: String, userId: String): Flow<List<OfflineQueueEntity>>

    @Query("SELECT * FROM offline_queue WHERE orgId = :orgId AND userId = :userId AND syncStatus = 'PENDING' ORDER BY createdAtMillis ASC")
    suspend fun getPendingForOrg(orgId: String, userId: String): List<OfflineQueueEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: OfflineQueueEntity)

    @Query("UPDATE offline_queue SET syncStatus = :status, conflictReason = :reason WHERE clientUuid = :uuid")
    suspend fun updateStatus(uuid: String, status: String, reason: String = "")

    @Query("DELETE FROM offline_queue WHERE clientUuid = :uuid")
    suspend fun deleteById(uuid: String)
}

@Dao
interface BackupRecordDao {
    @Query("SELECT * FROM backup_records WHERE orgId = :orgId ORDER BY createdAtMillis DESC LIMIT 30")
    fun observeForOrg(orgId: String): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: BackupRecordEntity)
}

@Database(
    entities = [OfflineQueueEntity::class, BackupRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KasLocalDatabase : RoomDatabase() {
    abstract fun offlineQueueDao(): OfflineQueueDao
    abstract fun backupRecordDao(): BackupRecordDao

    companion object {
        @Volatile
        private var instance: KasLocalDatabase? = null

        fun getInstance(context: Context): KasLocalDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KasLocalDatabase::class.java,
                    "kas_organisasi_local.db"
                ).build().also { instance = it }
            }
        }
    }
}
