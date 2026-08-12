package com.example.callloggenerator

import android.content.Context
import com.example.callloggenerator.data.backup.BackupManager
import com.example.callloggenerator.data.database.CallLogDatabase
import com.example.callloggenerator.data.repository.CallLogRepository
import com.example.callloggenerator.data.repository.OfflineCallLogRepository
import com.example.callloggenerator.data.repository.GenerationPresetRepository
import com.example.callloggenerator.data.repository.OfflineGenerationPresetRepository
import com.example.callloggenerator.domain.generator.CallLogGeneratorService
import com.example.callloggenerator.domain.generator.GeneratedPreviewStore
import com.example.callloggenerator.data.systemcalllog.AndroidSystemCallLogRepository
import com.example.callloggenerator.data.systemcalllog.SystemCallLogRepository
import com.example.callloggenerator.domain.systemcalllog.SystemCallLogSyncService
import com.example.callloggenerator.domain.systemcalllog.BatchSystemCallLogService
import com.example.callloggenerator.security.AndroidKeystoreProtector
import com.example.callloggenerator.security.AndroidPinValueStore
import com.example.callloggenerator.security.PinRepository
import com.example.callloggenerator.security.PrivacyPreferences
import com.example.callloggenerator.security.SecurePinRepository
import com.example.callloggenerator.security.SessionLockManager

interface AppContainer {
    val callLogRepository: CallLogRepository
    val backupManager: BackupManager
    val generatorService: CallLogGeneratorService
    val generationPresetRepository: GenerationPresetRepository
    val generatedPreviewStore: GeneratedPreviewStore
    val systemCallLogRepository: SystemCallLogRepository
    val systemCallLogSyncService: SystemCallLogSyncService
    val batchSystemCallLogService: BatchSystemCallLogService
    val pinRepository: PinRepository
    val sessionLockManager: SessionLockManager
    val privacyPreferences: PrivacyPreferences
}

class DefaultAppContainer(context: Context) : AppContainer {
    override val privacyPreferences = PrivacyPreferences(context.applicationContext)
    override val sessionLockManager = SessionLockManager(
        initialTimeoutMillis = privacyPreferences.lockTimeoutMillis
    )
    override val pinRepository: PinRepository by lazy {
        SecurePinRepository(
            AndroidPinValueStore(context.applicationContext),
            AndroidKeystoreProtector()
        )
    }
    private val database by lazy { CallLogDatabase.getInstance(context) }
    override val callLogRepository: CallLogRepository by lazy {
        OfflineCallLogRepository(database.callLogDao())
    }
    override val backupManager by lazy { BackupManager(context.contentResolver, database) }
    override val generatorService by lazy { CallLogGeneratorService() }
    override val generationPresetRepository: GenerationPresetRepository by lazy {
        OfflineGenerationPresetRepository(database.generationPresetDao())
    }
    override val generatedPreviewStore by lazy { GeneratedPreviewStore() }
    override val systemCallLogRepository: SystemCallLogRepository by lazy {
        AndroidSystemCallLogRepository(context.applicationContext)
    }
    override val systemCallLogSyncService by lazy {
        SystemCallLogSyncService(systemCallLogRepository, database.systemCallLogSyncDao())
    }
    override val batchSystemCallLogService by lazy {
        BatchSystemCallLogService(systemCallLogRepository)
    }
}
